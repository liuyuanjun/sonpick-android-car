package com.liuyuanjun.sonpick.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.util.Base64
import android.util.Log
import android.view.SurfaceHolder
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

/**
 * Automotive Media Player Engine.
 *
 * Real hardware audio/video playback engine for automotive Android systems (API 21..36):
 * - Native MediaPlayer backend with VPU/MediaCodec hardware decoding and SurfaceView video output.
 * - Supports local audio/video files (file://, /sdcard, USB mount paths, content://) and WebDAV streams.
 * - True hardware gapless handoff via `setNextMediaPlayer()` with automatic AudioEffect re-binding.
 * - Car AudioFocus management (navigation speech ducking + automatic resume after transient focus loss).
 * - Proper Equalizer millibel (dB * 100) mapping persisted across track transitions.
 * - Automatic Car WakeLock & reverse gear safety mute integration.
 */
class CarMediaPlayerEngine(
  private val context: Context,
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
) {

  companion object {
    private const val TAG = "CarMediaPlayerEngine"
    private const val DUCK_VOLUME = 0.2f
    private const val FULL_VOLUME = 1.0f

    @Volatile
    private var instance: CarMediaPlayerEngine? = null

    fun getInstance(context: Context): CarMediaPlayerEngine {
      return instance ?: synchronized(this) {
        instance ?: CarMediaPlayerEngine(context.applicationContext).also { instance = it }
      }
    }

    /**
     * Converts a dB band offset (e.g. `0.0f` = flat 0 dB, `+5.5f` = +5.5 dB, `-2.0f` = -2.0 dB)
     * into Android Equalizer millibels (`1 dB = 100 mB`), clamped to the hardware `[minLevel, maxLevel]`.
     */
    fun mapDbBandToMillibel(gainDb: Float, minLevel: Int, maxLevel: Int): Short {
      val millibels = (gainDb * 100f).roundToInt()
      return millibels.coerceIn(minLevel, maxLevel).toShort()
    }
  }

  private var mediaPlayer: MediaPlayer? = null
  private var nextMediaPlayer: MediaPlayer? = null
  private var nextMediaUrl: String? = null
  private var nextMediaItemId: String? = null
  private var isMainPlayerPrepared = false
  private var isNextPlayerPrepared = false
  private var playWhenReady = false
  private var pendingSeekMs: Long? = null
  private var pausedByTransientFocusLoss = false
  private var videoSurfaceHolder: SurfaceHolder? = null

  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  private val _currentPositionSec = MutableStateFlow(0f)
  val currentPositionSec: StateFlow<Float> = _currentPositionSec.asStateFlow()

  private val _durationSec = MutableStateFlow(0)
  val durationSec: StateFlow<Int> = _durationSec.asStateFlow()

  private val _bufferedPositionSec = MutableStateFlow(0f)
  val bufferedPositionSec: StateFlow<Float> = _bufferedPositionSec.asStateFlow()

  private var isDucked = false
  private var isReverseMuted = false
  private var userVolume = 1.0f
  private var stereoBalance = 0.0f // -1.0f (left/driver) .. 0.0f (center) .. +1.0f (right)
  private var audioFadeEnabled = true
  private var replayGainEnabled = true
  private var trackReplayGainDb: Float? = null
  private var speedVolumeMultiplier = 1.0f
  private var currentFadeScale = 1.0f
  private var activeCueStartSec = 0f
  private var activeCueEndSec: Float? = null
  private var onCompletionCallback: (() -> Unit)? = null
  private var onGaplessTransitionCallback: ((handedOffTrackId: String) -> Unit)? = null
  private var positionTickerJob: Job? = null
  private var volumeFadeJob: Job? = null

  private var equalizer: android.media.audiofx.Equalizer? = null
  private var bassBoostEffect: android.media.audiofx.BassBoost? = null
  private var currentEqBands: List<Float>? = null
  private var currentBassBoostStrength: Float = 0f

  /** 不支持的音频格式（Android MediaPlayer 无法解码） */
  private val UNSUPPORTED_FORMATS = setOf("dsd", "dff", "dsf")

  // Stored as Any? to keep AudioFocusRequest (API 26) completely isolated from API 21-22 class verification
  private var audioFocusRequestObj: Any? = null

  // AudioFocus listener for car navigation (Amap/Baidu GPS announcements) and phone calls
  private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
    when (focusChange) {
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
        Log.d(TAG, "AudioFocus Duck: GPS navigation is speaking, reducing volume")
        isDucked = true
        applyEffectiveVolume()
      }
      AudioManager.AUDIOFOCUS_GAIN -> {
        Log.d(TAG, "AudioFocus Gain: restoring volume and resuming if transiently paused")
        isDucked = false
        applyEffectiveVolume()
        if (pausedByTransientFocusLoss) {
          pausedByTransientFocusLoss = false
          play()
        }
      }
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
        Log.d(TAG, "AudioFocus Transient Loss: pausing player (will auto-resume on gain)")
        val wasActive = _isPlaying.value || playWhenReady
        pauseInternal(fromTransientFocusLoss = wasActive)
      }
      AudioManager.AUDIOFOCUS_LOSS -> {
        Log.d(TAG, "AudioFocus Permanent Loss: pausing player")
        pauseInternal(fromTransientFocusLoss = false)
        abandonAudioFocus()
      }
    }
  }

  private fun requestAudioFocus(): Int {
    val am = audioManager ?: return AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        requestAudioFocusApi26(am)
      } else {
        @Suppress("DEPRECATION")
        am.requestAudioFocus(
          audioFocusListener,
          AudioManager.STREAM_MUSIC,
          AudioManager.AUDIOFOCUS_GAIN
        )
      }
    } catch (_: Throwable) {
      AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private fun requestAudioFocusApi26(am: AudioManager): Int {
    val playbackAttributes = AudioAttributes.Builder()
      .setUsage(AudioAttributes.USAGE_MEDIA)
      .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
      .build()
    val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
      .setAudioAttributes(playbackAttributes)
      .setAcceptsDelayedFocusGain(true)
      .setOnAudioFocusChangeListener(audioFocusListener)
      .build()
    audioFocusRequestObj = req
    return am.requestAudioFocus(req)
  }

  private fun abandonAudioFocus() {
    val am = audioManager ?: return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        abandonAudioFocusApi26(am)
      } else {
        @Suppress("DEPRECATION")
        am.abandonAudioFocus(audioFocusListener)
      }
    } catch (_: Throwable) {}
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private fun abandonAudioFocusApi26(am: AudioManager) {
    (audioFocusRequestObj as? AudioFocusRequest)?.let { am.abandonAudioFocusRequest(it) }
    audioFocusRequestObj = null
  }

  /**
   * Attaches or clears the SurfaceHolder for hardware video rendering.
   */
  fun setVideoSurface(holder: SurfaceHolder?) {
    videoSurfaceHolder = holder
    try {
      mediaPlayer?.setDisplay(holder)
    } catch (e: Throwable) {
      Log.w(TAG, "setDisplay failed: ${e.message}")
    }
  }

  /**
   * Sets up and prepares real media source (local file or WebDAV stream).
   *
   * @param autoPlay If true, playback starts automatically once async preparation completes.
   * @param initialSeekSec Optional starting position in seconds applied once prepared (e.g. session restore).
   * @param onGaplessTransition Invoked when Android `setNextMediaPlayer` seamlessly promotes the preloaded next track.
   */
  fun setDataSource(
    mediaUrl: String,
    estimatedDuration: Int = 0,
    serverUsername: String? = null,
    serverPassword: String? = null,
    autoPlay: Boolean = false,
    initialSeekSec: Float = 0f,
    cueStartSec: Float = 0f,
    cueEndSec: Float? = null,
    replayGainDb: Float? = null,
    onCompleted: (() -> Unit)? = null,
    onGaplessTransition: ((handedOffTrackId: String) -> Unit)? = null
  ) {
    releasePlayer()
    onCompletionCallback = onCompleted
    onGaplessTransitionCallback = onGaplessTransition
    playWhenReady = autoPlay
    pausedByTransientFocusLoss = false
    activeCueStartSec = cueStartSec.coerceAtLeast(0f)
    activeCueEndSec = cueEndSec?.takeIf { it > activeCueStartSec }
    trackReplayGainDb = replayGainDb
    currentFadeScale = if (autoPlay && audioFadeEnabled && !isReverseMuted) 0.06f else 1.0f
    val absoluteStartSec = activeCueStartSec + initialSeekSec.coerceAtLeast(0f)
    pendingSeekMs = if (absoluteStartSec > 0f) (absoluteStartSec * 1000f).toLong() else null
    val initialDur = when {
      activeCueEndSec != null -> (activeCueEndSec!! - activeCueStartSec).roundToInt().coerceAtLeast(1)
      else -> estimatedDuration
    }
    _durationSec.value = initialDur
    _currentPositionSec.value = initialSeekSec.coerceAtLeast(0f)
    _bufferedPositionSec.value = 0f
    _isPlaying.value = autoPlay

    if (autoPlay) {
      val focusResult = requestAudioFocus()
      if (focusResult == AudioManager.AUDIOFOCUS_REQUEST_FAILED) {
        playWhenReady = false
        _isPlaying.value = false
      }
    }

    if (mediaUrl.isBlank()) {
      Log.d(TAG, "Empty mediaUrl provided, ready for standby")
      return
    }

    // DSD/DFF 格式检测：Android MediaPlayer 不支持原生 DSD 解码
    val ext = mediaUrl.substringAfterLast('.', "").lowercase().substringBefore('?')
    if (ext in UNSUPPORTED_FORMATS) {
      Log.w(TAG, "不支持的音频格式: .$ext (Android MediaPlayer 不支持原生 DSD 解码)")
      _durationSec.value = 0
      playWhenReady = false
      _isPlaying.value = false
      return
    }

    try {
      mediaPlayer = MediaPlayer().apply {
        configureBaseMediaPlayer(this)

        videoSurfaceHolder?.let { holder ->
          try {
            setDisplay(holder)
          } catch (_: Throwable) {}
        }

        // Handle URL types
        if (mediaUrl.startsWith("http://") || mediaUrl.startsWith("https://")) {
          val headers = mutableMapOf<String, String>()
          headers["User-Agent"] = "Sonpick-CarAudio/2.0"
          if (!serverUsername.isNullOrBlank() || !serverPassword.isNullOrBlank()) {
            val creds = "${serverUsername?.trim().orEmpty()}:${serverPassword.orEmpty()}"
            val auth = "Basic " + Base64.encodeToString(creds.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            headers["Authorization"] = auth
          }
          setDataSource(context, Uri.parse(mediaUrl), headers)
        } else if (mediaUrl.startsWith("content://")) {
          setDataSource(context, Uri.parse(mediaUrl))
        } else {
          val cleanPath = mediaUrl.removePrefix("file://")
          val file = File(cleanPath)
          if (file.exists() && file.canRead()) {
            setDataSource(cleanPath)
          } else {
            setDataSource(mediaUrl)
          }
        }

        attachActivePlayerListeners(this)

        setOnPreparedListener { mp ->
          if (mp !== mediaPlayer) return@setOnPreparedListener
          isMainPlayerPrepared = true
          val durMs = mp.duration
          if (durMs > 0) {
            val fileDurSec = durMs / 1000f
            val effectiveTrackDur = when {
              activeCueEndSec != null -> (activeCueEndSec!! - activeCueStartSec).roundToInt().coerceAtLeast(1)
              activeCueStartSec > 0f -> (fileDurSec - activeCueStartSec).roundToInt().coerceAtLeast(1)
              else -> (durMs / 1000).coerceAtLeast(1)
            }
            _durationSec.value = effectiveTrackDur
          }
          pendingSeekMs?.let { seekMs ->
            val clampedMs = if (durMs > 0) seekMs.coerceIn(0L, durMs.toLong()) else seekMs.coerceAtLeast(0L)
            try {
              mp.seekTo(clampedMs.toInt())
              _currentPositionSec.value = ((clampedMs / 1000f) - activeCueStartSec).coerceAtLeast(0f)
            } catch (_: Throwable) {}
            pendingSeekMs = null
          }
          applyEffectiveVolume()
          initAudioEffectsAndReapply(mp.audioSessionId)

          // 若下一首已预先准备就绪且当前非 CUE 分轨，立即绑定到硬件无缝接力
          val preparedNext = nextMediaPlayer
          if (preparedNext != null && isNextPlayerPrepared && activeCueEndSec == null) {
            try {
              mp.setNextMediaPlayer(preparedNext)
            } catch (_: Throwable) {}
          }

          if (playWhenReady || _isPlaying.value) {
            try {
              if (audioFadeEnabled && !isReverseMuted) {
                currentFadeScale = 0.06f
                applyEffectiveVolume()
                mp.start()
                startFadeIn()
              } else {
                currentFadeScale = 1.0f
                applyEffectiveVolume()
                mp.start()
              }
              _isPlaying.value = true
              startPositionTicker()
            } catch (e: Exception) {
              Log.w(TAG, "MediaPlayer start in onPrepared failed: ${e.message}")
            }
          }
        }

        prepareAsync()
      }
    } catch (e: Exception) {
      Log.w(TAG, "Failed to initialize media player for $mediaUrl: ${e.message}")
    }
  }

  private fun configureBaseMediaPlayer(mp: MediaPlayer) {
    try {
      mp.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
    } catch (_: Exception) {}

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
      mp.setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
          .build()
      )
    } else {
      @Suppress("DEPRECATION")
      mp.setAudioStreamType(AudioManager.STREAM_MUSIC)
    }
  }

  private fun attachActivePlayerListeners(mp: MediaPlayer) {
    mp.setOnBufferingUpdateListener { player, percent ->
      if (player !== mediaPlayer) return@setOnBufferingUpdateListener
      val dur = _durationSec.value
      if (dur > 0) {
        _bufferedPositionSec.value = (dur * (percent / 100f))
      }
    }

    mp.setOnCompletionListener { completedPlayer ->
      if (completedPlayer !== mediaPlayer) return@setOnCompletionListener
      handleMainPlayerCompletion(completedPlayer)
    }

    mp.setOnErrorListener { player, what, extra ->
      if (player !== mediaPlayer) return@setOnErrorListener true
      Log.w(TAG, "MediaPlayer playback error: what=$what, extra=$extra")
      isMainPlayerPrepared = false
      playWhenReady = false
      _isPlaying.value = false
      stopPositionTicker()
      true
    }
  }

  private fun handleMainPlayerCompletion(completedPlayer: MediaPlayer) {
    val promoted = nextMediaPlayer
    val handedOffId = nextMediaItemId
    if (promoted != null && isNextPlayerPrepared && !handedOffId.isNullOrBlank()) {
      // Hardware gapless handoff: Android has already started playing `promoted` seamlessly!
      nextMediaPlayer = null
      nextMediaUrl = null
      nextMediaItemId = null
      isNextPlayerPrepared = false

      // Release ONLY the finished player without touching the newly promoted active player
      try {
        completedPlayer.reset()
        completedPlayer.release()
      } catch (_: Throwable) {}

      mediaPlayer = promoted
      isMainPlayerPrepared = true
      playWhenReady = true
      _isPlaying.value = true
      _currentPositionSec.value = 0f
      try {
        if (!promoted.isPlaying) {
          promoted.start()
        }
      } catch (_: Throwable) {}
      try {
        val durMs = promoted.duration
        if (durMs > 0) {
          _durationSec.value = (durMs / 1000).coerceAtLeast(1)
        }
      } catch (_: Throwable) {}

      attachActivePlayerListeners(promoted)
      applyEffectiveVolume()
      initAudioEffectsAndReapply(promoted.audioSessionId)
      startPositionTicker()

      val gaplessCb = onGaplessTransitionCallback
      if (gaplessCb != null) {
        gaplessCb.invoke(handedOffId)
      } else {
        onCompletionCallback?.invoke()
      }
      return
    }

    playWhenReady = false
    _isPlaying.value = false
    stopPositionTicker()
    onCompletionCallback?.invoke()
  }

  private fun initAudioEffectsAndReapply(sessionId: Int) {
    if (sessionId == 0) return
    try {
      equalizer?.release()
      equalizer = android.media.audiofx.Equalizer(0, sessionId).apply { enabled = true }
      bassBoostEffect?.release()
      bassBoostEffect = android.media.audiofx.BassBoost(0, sessionId).apply { enabled = true }
      currentEqBands?.let { savedBands ->
        applyEqualizerToHardware(savedBands, currentBassBoostStrength)
      }
    } catch (e: Throwable) {
      Log.w(TAG, "AudioEffect 初始化失败 (部分车机不支持): ${e.message}")
    }
  }

  fun play() {
    val focusResult = requestAudioFocus()
    if (focusResult == AudioManager.AUDIOFOCUS_REQUEST_FAILED) {
      Log.w(TAG, "AudioFocus request denied, skipping playback start")
      return
    }
    volumeFadeJob?.cancel()
    pausedByTransientFocusLoss = false
    playWhenReady = true
    _isPlaying.value = true
    if (isMainPlayerPrepared) {
      try {
        if (audioFadeEnabled && !isReverseMuted) {
          currentFadeScale = 0.06f
          applyEffectiveVolume()
          mediaPlayer?.start()
          startFadeIn()
        } else {
          currentFadeScale = 1.0f
          applyEffectiveVolume()
          mediaPlayer?.start()
        }
        startPositionTicker()
      } catch (e: Exception) {
        Log.w(TAG, "MediaPlayer start failed: ${e.message}")
      }
    }
  }

  fun pause() {
    pauseInternal(fromTransientFocusLoss = false)
  }

  private fun pauseInternal(fromTransientFocusLoss: Boolean) {
    pausedByTransientFocusLoss = fromTransientFocusLoss
    playWhenReady = false
    _isPlaying.value = false
    stopPositionTicker()
    volumeFadeJob?.cancel()
    if (isMainPlayerPrepared) {
      val mp = mediaPlayer
      if (audioFadeEnabled && !isReverseMuted && !fromTransientFocusLoss && mp != null) {
        val targetPlayer = mp
        volumeFadeJob = scope.launch {
          val steps = 6
          for (i in steps - 1 downTo 0) {
            currentFadeScale = i.toFloat() / steps.toFloat()
            applyEffectiveVolume()
            delay(26L)
          }
          try {
            if (targetPlayer === mediaPlayer && !playWhenReady) {
              targetPlayer.pause()
            }
          } catch (e: Exception) {
            Log.w(TAG, "MediaPlayer fade-out pause failed: ${e.message}")
          } finally {
            currentFadeScale = 1.0f
          }
        }
      } else {
        try {
          mp?.pause()
        } catch (e: Exception) {
          Log.w(TAG, "MediaPlayer pause failed: ${e.message}")
        }
      }
    }
  }

  private fun startFadeIn() {
    volumeFadeJob?.cancel()
    volumeFadeJob = scope.launch {
      val steps = 8
      for (i in 1..steps) {
        currentFadeScale = (i.toFloat() / steps.toFloat()).coerceIn(0.06f, 1.0f)
        applyEffectiveVolume()
        if (i < steps) delay(25L)
      }
      currentFadeScale = 1.0f
      applyEffectiveVolume()
    }
  }

  fun seekTo(seconds: Float) {
    val clamped = seconds.coerceAtLeast(0f)
    _currentPositionSec.value = clamped
    val absoluteTargetMs = ((activeCueStartSec + clamped) * 1000f).toLong()
    if (isMainPlayerPrepared) {
      try {
        mediaPlayer?.seekTo(absoluteTargetMs.toInt())
      } catch (e: Exception) {
        Log.w(TAG, "MediaPlayer seek failed: ${e.message}")
      }
    } else {
      pendingSeekMs = absoluteTargetMs
    }
  }

  fun setVolume(volume: Float) {
    userVolume = volume.coerceIn(0f, 1f)
    applyEffectiveVolume()
  }

  fun setReverseMuted(muted: Boolean) {
    isReverseMuted = muted
    if (muted) {
      volumeFadeJob?.cancel()
      currentFadeScale = 1.0f
    }
    applyEffectiveVolume()
  }

  fun setAudioFadeEnabled(enabled: Boolean) {
    audioFadeEnabled = enabled
    if (!enabled) {
      volumeFadeJob?.cancel()
      currentFadeScale = 1.0f
      applyEffectiveVolume()
    }
  }

  fun setReplayGainEnabled(enabled: Boolean) {
    replayGainEnabled = enabled
    applyEffectiveVolume()
  }

  fun setTrackReplayGainDb(gainDb: Float?) {
    trackReplayGainDb = gainDb
    applyEffectiveVolume()
  }

  fun setStereoBalance(balance: Float) {
    stereoBalance = balance.coerceIn(-1f, 1f)
    applyEffectiveVolume()
  }

  fun setSpeedVolumeMultiplier(multiplier: Float) {
    val clamped = multiplier.coerceIn(0.55f, 1.0f)
    if (kotlin.math.abs(clamped - speedVolumeMultiplier) >= 0.005f) {
      speedVolumeMultiplier = clamped
      applyEffectiveVolume()
    }
  }

  private fun applyEffectiveVolume() {
    val rgMultiplier = ReplayGainParser.dbToLinearMultiplier(trackReplayGainDb, replayGainEnabled)
    val base = when {
      isReverseMuted -> 0.0f
      isDucked -> userVolume * DUCK_VOLUME * rgMultiplier * speedVolumeMultiplier
      else -> userVolume * FULL_VOLUME * rgMultiplier * speedVolumeMultiplier
    } * currentFadeScale

    val leftScale = if (stereoBalance > 0f) (1f - stereoBalance).coerceIn(0f, 1f) else 1f
    val rightScale = if (stereoBalance < 0f) (1f + stereoBalance).coerceIn(0f, 1f) else 1f
    val leftVol = (base * leftScale).coerceIn(0f, 1f)
    val rightVol = (base * rightScale).coerceIn(0f, 1f)

    try {
      mediaPlayer?.setVolume(leftVol, rightVol)
    } catch (e: Exception) {
      Log.w(TAG, "Set volume failed: ${e.message}")
    }
  }

  private fun startPositionTicker() {
    positionTickerJob?.cancel()
    positionTickerJob = scope.launch {
      while (isActive && _isPlaying.value) {
        delay(350)
        try {
          mediaPlayer?.let { mp ->
            if (isMainPlayerPrepared && mp.isPlaying) {
              val absoluteSec = (mp.currentPosition / 1000f).coerceAtLeast(0f)
              val cueEnd = activeCueEndSec
              if (cueEnd != null && absoluteSec >= cueEnd - 0.15f) {
                playWhenReady = false
                _isPlaying.value = false
                stopPositionTicker()
                onCompletionCallback?.invoke()
                return@launch
              }
              _currentPositionSec.value = (absoluteSec - activeCueStartSec).coerceAtLeast(0f)
            }
          }
        } catch (_: Exception) {}
      }
    }
  }

  private fun stopPositionTicker() {
    positionTickerJob?.cancel()
    positionTickerJob = null
  }

  /**
   * 应用均衡器预设到硬件 AudioEffect，并持久化至引擎内存以便切歌后自动重绑。
   * `bands` 为各频段 dB 偏移值（例如 0.0f 表示 0 dB 平直原音，+5.5f 表示 +5.5 dB 增益）。
   */
  fun applyEqualizerPreset(bands: List<Float>, bassBoostStrength: Float) {
    currentEqBands = bands.toList()
    currentBassBoostStrength = bassBoostStrength.coerceIn(0f, 1f)
    applyEqualizerToHardware(currentEqBands!!, currentBassBoostStrength)
  }

  private fun applyEqualizerToHardware(bands: List<Float>, bassBoostStrength: Float) {
    if (bands.isEmpty()) return
    try {
      val eq = equalizer
      if (eq != null) {
        val numBands = eq.numberOfBands.toInt()
        val bandRange = eq.bandLevelRange
        val minLevel = bandRange[0].toInt()
        val maxLevel = bandRange[1].toInt()

        for (i in 0 until numBands) {
          val mappedIndex = (i.toFloat() / numBands * bands.size).toInt().coerceIn(0, bands.size - 1)
          val level = mapDbBandToMillibel(bands[mappedIndex], minLevel, maxLevel)
          eq.setBandLevel(i.toShort(), level)
        }
      }
    } catch (e: Throwable) {
      Log.w(TAG, "均衡器频段设置失败: ${e.message}")
    }

    try {
      val bb = bassBoostEffect
      if (bb != null) {
        val strength = (bassBoostStrength * 1000f).roundToInt().coerceIn(0, 1000).toShort()
        bb.setStrength(strength)
      }
    } catch (e: Throwable) {
      Log.w(TAG, "低音增强设置失败: ${e.message}")
    }
  }

  /**
   * 获取当前 MediaPlayer 的 AudioSessionId（用于外部音效绑定）。
   */
  fun getAudioSessionId(): Int {
    return try {
      mediaPlayer?.audioSessionId ?: 0
    } catch (_: Throwable) {
      0
    }
  }

  fun hasPreparedSource(): Boolean = mediaPlayer != null

  /**
   * 预备下一首本地/已缓存曲目，通过 Android MediaPlayer.setNextMediaPlayer() 实现真正硬件级无缝切换。
   */
  fun prepareNextMedia(localOrCachedPath: String, trackId: String? = null) {
    if (localOrCachedPath.isBlank() || (localOrCachedPath == nextMediaUrl && trackId == nextMediaItemId)) return
    val cleanPath = localOrCachedPath.removePrefix("file://")
    val file = File(cleanPath)
    if (!file.exists() || !file.canRead()) return

    val ext = cleanPath.substringAfterLast('.', "").lowercase()
    if (ext in UNSUPPORTED_FORMATS) return

    releaseNextPlayer()
    nextMediaUrl = localOrCachedPath
    nextMediaItemId = trackId
    isNextPlayerPrepared = false
    try {
      val nextMp = MediaPlayer().apply {
        configureBaseMediaPlayer(this)
        setDataSource(cleanPath)
        setOnPreparedListener { preparedNext ->
          if (preparedNext !== nextMediaPlayer) return@setOnPreparedListener
          isNextPlayerPrepared = true
          if (isMainPlayerPrepared) {
            try {
              mediaPlayer?.setNextMediaPlayer(preparedNext)
              Log.d(TAG, "已绑定下一首硬件无缝接力 (setNextMediaPlayer): ${file.name}")
            } catch (e: Throwable) {
              Log.w(TAG, "setNextMediaPlayer 绑定失败: ${e.message}")
            }
          }
        }
        setOnErrorListener { failedNext, _, _ ->
          if (failedNext === nextMediaPlayer) {
            releaseNextPlayer()
          }
          true
        }
        prepareAsync()
      }
      nextMediaPlayer = nextMp
    } catch (e: Throwable) {
      Log.w(TAG, "预备下一首播放器失败: ${e.message}")
      releaseNextPlayer()
    }
  }

  private fun releaseNextPlayer() {
    nextMediaUrl = null
    nextMediaItemId = null
    isNextPlayerPrepared = false
    try {
      mediaPlayer?.setNextMediaPlayer(null)
    } catch (_: Throwable) {}
    try {
      nextMediaPlayer?.reset()
      nextMediaPlayer?.release()
    } catch (_: Throwable) {}
    nextMediaPlayer = null
  }

  fun release() {
    releasePlayer()
    abandonAudioFocus()
  }

  private fun releasePlayer() {
    stopPositionTicker()
    volumeFadeJob?.cancel()
    volumeFadeJob = null
    currentFadeScale = 1.0f
    activeCueStartSec = 0f
    activeCueEndSec = null
    isMainPlayerPrepared = false
    playWhenReady = false
    pendingSeekMs = null
    releaseNextPlayer()
    try {
      equalizer?.release()
      equalizer = null
      bassBoostEffect?.release()
      bassBoostEffect = null
    } catch (_: Throwable) {}
    try {
      mediaPlayer?.stop()
      mediaPlayer?.reset()
      mediaPlayer?.release()
    } catch (e: Exception) {
      Log.w(TAG, "Release player failed: ${e.message}")
    } finally {
      mediaPlayer = null
    }
  }
}
