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
import java.io.FileInputStream
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Live hardware AudioEffect capability telemetry reported by the active Android audio session.
 * Lets the UI transparently reflect whether the car head unit supports system DSP effects.
 */
data class AudioDspHardwareStatus(
  val isAttached: Boolean = false,
  val equalizerSupported: Boolean = false,
  val hardwareBandCount: Int = 5,
  val bandCenterFreqHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
  val bassBoostSupported: Boolean = false,
  val virtualizerSupported: Boolean = false,
  val loudnessSupported: Boolean = false
) {
  val hasAnyHardwareDsp: Boolean
    get() = equalizerSupported || bassBoostSupported || virtualizerSupported || loudnessSupported
}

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
    private const val DUCK_VOLUME = 0.38f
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

    /**
     * Smoothly interpolates a 5-band UI EQ curve onto arbitrary hardware DSP band counts
     * (e.g., 5, 7, 10, or 12 bands on different automotive Android head units).
     */
    fun interpolateBandGainDb(bands: List<Float>, hwBandIndex: Int, hwBandCount: Int): Float {
      if (bands.isEmpty()) return 0f
      if (bands.size == 1 || hwBandCount <= 1) return bands.first()
      val normalizedPos = (hwBandIndex.toFloat() / (hwBandCount - 1).toFloat()).coerceIn(0f, 1f)
      val scaled = normalizedPos * (bands.size - 1).toFloat()
      val lowIdx = scaled.toInt().coerceIn(0, bands.size - 1)
      val highIdx = (lowIdx + 1).coerceIn(0, bands.size - 1)
      val fraction = scaled - lowIdx
      return bands[lowIdx] + (bands[highIdx] - bands[lowIdx]) * fraction
    }

    /**
     * Computes smooth anti-clipping preamp attenuation in dB (<= 0 dB) when positive EQ boosts
     * exceed a safe 2.0 dB threshold, protecting automotive door amps from digital clipping.
     */
    fun computeAntiClippingAttenuationDb(
      bands: List<Float>?,
      eqEnabled: Boolean,
      antiClippingEnabled: Boolean
    ): Float {
      if (!eqEnabled || !antiClippingEnabled || bands.isNullOrEmpty()) return 0f
      val peakBoostDb = bands.maxOrNull()?.coerceAtLeast(0f) ?: 0f
      if (peakBoostDb <= 2.0f) return 0f
      return -((peakBoostDb - 2.0f) * 0.65f).coerceIn(0f, 6.0f)
    }

    /**
     * Converts anti-clipping headroom attenuation into a linear MediaPlayer volume multiplier [0.50..1.0].
     */
    fun computeAntiClippingMultiplier(
      bands: List<Float>?,
      eqEnabled: Boolean,
      antiClippingEnabled: Boolean
    ): Float {
      val attenDb = computeAntiClippingAttenuationDb(bands, eqEnabled, antiClippingEnabled)
      if (attenDb >= -0.01f) return 1.0f
      return 10.0.pow(attenDb / 20.0).toFloat().coerceIn(0.50f, 1.0f)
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
  private var replayGainEnabled = false
  private var trackReplayGainDb: Float? = null
  private var speedVolumeMultiplier = 1.0f
  private var currentFadeScale = 1.0f
  @Volatile
  private var isLitePerformanceMode = false
  private val webDavProxy = LocalWebDavStreamProxy()
  private var activeCueStartSec = 0f
  private var activeCueEndSec: Float? = null
  private var onCompletionCallback: (() -> Unit)? = null
  private var onGaplessTransitionCallback: ((handedOffTrackId: String) -> Unit)? = null
  private var onErrorCallback: ((String) -> Unit)? = null
  private var positionTickerJob: Job? = null
  private var volumeFadeJob: Job? = null

  private var equalizer: android.media.audiofx.Equalizer? = null
  private var bassBoostEffect: android.media.audiofx.BassBoost? = null
  private var virtualizerEffect: android.media.audiofx.Virtualizer? = null
  private var loudnessEnhancerEffect: android.media.audiofx.LoudnessEnhancer? = null

  private var isEqEnabled: Boolean = true
  private var isAntiClippingEnabled: Boolean = true
  private var currentEqBands: List<Float>? = null
  private var currentBassBoostStrength: Float = 0f
  private var currentSurroundStrength: Float = 0f
  private var currentLoudnessStrength: Float = 0f

  private val _dspHardwareStatus = MutableStateFlow(AudioDspHardwareStatus())
  val dspHardwareStatus: StateFlow<AudioDspHardwareStatus> = _dspHardwareStatus.asStateFlow()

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
    val result = try {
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
    if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
      // Clear any stale ducking state whenever we explicitly reclaim full audio focus
      isDucked = false
    }
    return result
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
      .setWillPauseWhenDucked(false)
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
   * Pre-warms the WebDAV connection pool, 302 redirect cache, and initial 256 KB audio header
   * for an upcoming remote track so track skips & cover swipes start near-instantly.
   */
  fun prefetchWebDavTrackHead(
    mediaUrl: String,
    serverUsername: String?,
    serverPassword: String?,
    isLiteMode: Boolean = false
  ) {
    if (isLiteMode) return
    if (!mediaUrl.startsWith("http://", ignoreCase = true) &&
      !mediaUrl.startsWith("https://", ignoreCase = true)
    ) return
    webDavProxy.prefetchStreamHead(
      remoteUrl = mediaUrl,
      username = serverUsername,
      password = serverPassword,
      isLiteMode = false
    )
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
    onGaplessTransition: ((handedOffTrackId: String) -> Unit)? = null,
    onError: ((String) -> Unit)? = null
  ) {
    releasePlayer()
    onCompletionCallback = onCompleted
    onGaplessTransitionCallback = onGaplessTransition
    onErrorCallback = onError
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
      onErrorCallback?.invoke("Unsupported format: .${ext.uppercase()}")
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

        // Handle URL types:
        // 1) Remote HTTP/HTTPS WebDAV -> route via OkHttp loopback proxy (handles self-signed TLS,
        //    302 cloud redirects, Basic Auth, Range seeking & accurate MIME on Android 5..15)
        // 2) content:// URI -> open AssetFileDescriptor directly
        // 3) Local / app-cached file -> pass FileInputStream.fd over Binder so mediaserver never
        //    hits SELinux/0700 EACCES on app-private cacheDir or USB mount paths
        if (mediaUrl.startsWith("http://", ignoreCase = true) ||
          mediaUrl.startsWith("https://", ignoreCase = true)
        ) {
          val proxyUrl = webDavProxy.registerStream(
            remoteUrl = mediaUrl,
            username = serverUsername,
            password = serverPassword
          )
          if (proxyUrl != null) {
            setDataSource(proxyUrl)
          } else {
            val headers = mutableMapOf<String, String>()
            headers["User-Agent"] = "Sonpick-CarAudio/2.0"
            if (!serverUsername.isNullOrBlank() || !serverPassword.isNullOrBlank()) {
              val creds = "${serverUsername?.trim().orEmpty()}:${serverPassword.orEmpty()}"
              val auth = "Basic " + Base64.encodeToString(creds.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
              headers["Authorization"] = auth
            }
            setDataSource(context, Uri.parse(mediaUrl), headers)
          }
        } else {
          applyLocalDataSource(this, mediaUrl)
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
      isMainPlayerPrepared = false
      playWhenReady = false
      _isPlaying.value = false
      stopPositionTicker()
      onErrorCallback?.invoke(e.message ?: "Playback initialization failed")
    }
  }

  private fun applyLocalDataSource(mp: MediaPlayer, mediaUrl: String) {
    if (mediaUrl.startsWith("content://", ignoreCase = true)) {
      val uri = Uri.parse(mediaUrl)
      val openedViaAfd = try {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
          if (afd.declaredLength < 0L) {
            mp.setDataSource(afd.fileDescriptor)
          } else {
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.declaredLength)
          }
          true
        } ?: false
      } catch (_: Throwable) {
        false
      }
      if (!openedViaAfd) {
        mp.setDataSource(context, uri)
      }
      return
    }

    val cleanPath = mediaUrl.removePrefix("file://")
    val file = File(cleanPath)
    if (file.exists() && file.isFile && file.canRead()) {
      FileInputStream(file).use { fis ->
        mp.setDataSource(fis.fd)
      }
    } else {
      mp.setDataSource(mediaUrl)
    }
  }

  private fun configureBaseMediaPlayer(mp: MediaPlayer) {
    try {
      mp.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
    } catch (_: Exception) {}

    // On Android 5.0-7.1 car head units, STREAM_MUSIC ensures OEM MCU audio switchers
    // properly route & unmute the Android media channel; on Android 8+ use AudioAttributes.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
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
      onErrorCallback?.invoke("MediaPlayer error ($what/$extra)")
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

  internal fun shouldAttachHardwareDspEffects(): Boolean {
    if (!isEqEnabled) return false
    val hasActiveBands = currentEqBands?.any { kotlin.math.abs(it) >= 0.05f } == true
    return hasActiveBands ||
      currentBassBoostStrength >= 0.01f ||
      currentSurroundStrength >= 0.01f ||
      currentLoudnessStrength >= 0.01f
  }

  private fun initAudioEffectsAndReapply(sessionId: Int) {
    if (sessionId == 0) return
    releaseAudioEffectsOnly()

    // Bit-transparent bypass: when EQ is disabled or flat (0 dB across all sliders),
    // DO NOT instantiate hardware AudioEffects on the session. Many car head-unit AudioFlinger
    // HALs apply -6..-12 dB headroom attenuation or error out whenever AudioEffects are attached.
    if (!shouldAttachHardwareDspEffects()) {
      _dspHardwareStatus.value = AudioDspHardwareStatus(isAttached = false)
      applyEffectiveVolume()
      return
    }

    val bands = currentEqBands ?: listOf(0f, 0f, 0f, 0f, 0f)
    val needEq = bands.any { kotlin.math.abs(it) >= 0.05f }
    val needBass = currentBassBoostStrength >= 0.01f
    val needSurround = currentSurroundStrength >= 0.01f
    val needLoudness = currentLoudnessStrength >= 0.01f

    var eqSupported = false
    var hwBandCount = 5
    var hwBandFreqs = listOf(60, 230, 910, 3600, 14000)
    var bbSupported = false
    var virtSupported = false
    var loudSupported = false

    if (needEq) {
      try {
        val eq = android.media.audiofx.Equalizer(0, sessionId)
        equalizer = eq
        eqSupported = true
        val count = eq.numberOfBands.toInt().coerceAtLeast(1)
        hwBandCount = count
        hwBandFreqs = List(count) { bandIdx ->
          (eq.getCenterFreq(bandIdx.toShort()) / 1000).coerceAtLeast(20)
        }
      } catch (e: Throwable) {
        Log.w(TAG, "Equalizer 初始化失败 (部分车机不支持): ${e.message}")
      }
    }

    if (needBass) {
      try {
        val bb = android.media.audiofx.BassBoost(0, sessionId)
        bassBoostEffect = bb
        bbSupported = bb.strengthSupported
      } catch (e: Throwable) {
        Log.w(TAG, "BassBoost 初始化失败: ${e.message}")
      }
    }

    if (needSurround) {
      try {
        val virt = android.media.audiofx.Virtualizer(0, sessionId)
        virtualizerEffect = virt
        virtSupported = virt.strengthSupported
      } catch (e: Throwable) {
        Log.w(TAG, "Virtualizer 初始化失败: ${e.message}")
      }
    }

    if (needLoudness) {
      try {
        val loud = android.media.audiofx.LoudnessEnhancer(sessionId)
        loudnessEnhancerEffect = loud
        loudSupported = true
      } catch (e: Throwable) {
        Log.w(TAG, "LoudnessEnhancer 初始化失败: ${e.message}")
      }
    }

    _dspHardwareStatus.value = AudioDspHardwareStatus(
      isAttached = eqSupported || bbSupported || virtSupported || loudSupported,
      equalizerSupported = eqSupported,
      hardwareBandCount = hwBandCount,
      bandCenterFreqHz = hwBandFreqs,
      bassBoostSupported = bbSupported,
      virtualizerSupported = virtSupported,
      loudnessSupported = loudSupported
    )

    applyEqualizerToHardware(
      bands = bands,
      bassBoostStrength = currentBassBoostStrength,
      surroundStrength = currentSurroundStrength,
      loudnessStrength = currentLoudnessStrength
    )
    applyEffectiveVolume()
  }

  private fun releaseAudioEffectsOnly() {
    try { equalizer?.release() } catch (_: Throwable) {}
    equalizer = null
    try { bassBoostEffect?.release() } catch (_: Throwable) {}
    bassBoostEffect = null
    try { virtualizerEffect?.release() } catch (_: Throwable) {}
    virtualizerEffect = null
    try { loudnessEnhancerEffect?.release() } catch (_: Throwable) {}
    loudnessEnhancerEffect = null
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
      try {
        val steps = 8
        for (i in 1..steps) {
          currentFadeScale = (i.toFloat() / steps.toFloat()).coerceIn(0.06f, 1.0f)
          applyEffectiveVolume()
          if (i < steps) delay(25L)
        }
      } finally {
        if (playWhenReady) {
          currentFadeScale = 1.0f
          applyEffectiveVolume()
        }
      }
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
    val antiClipMultiplier = computeAntiClippingMultiplier(
      bands = currentEqBands,
      eqEnabled = isEqEnabled,
      antiClippingEnabled = isAntiClippingEnabled
    )
    val base = when {
      isReverseMuted -> 0.0f
      isDucked -> userVolume * DUCK_VOLUME * rgMultiplier * speedVolumeMultiplier * antiClipMultiplier
      else -> userVolume * FULL_VOLUME * rgMultiplier * speedVolumeMultiplier * antiClipMultiplier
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

  fun setLitePerformanceMode(enabled: Boolean) {
    isLitePerformanceMode = enabled
  }

  private fun startPositionTicker() {
    positionTickerJob?.cancel()
    positionTickerJob = scope.launch {
      while (isActive && _isPlaying.value) {
        val pollDelayMs = if (isLitePerformanceMode && activeCueEndSec == null) 600L else 350L
        delay(pollDelayMs)
        try {
          mediaPlayer?.let { mp ->
            if (isMainPlayerPrepared && mp.isPlaying) {
              val absoluteSec = (mp.currentPosition / 1000f).coerceAtLeast(0f)
              val cueEnd = activeCueEndSec
              if (cueEnd != null && absoluteSec >= cueEnd - 0.15f) {
                playWhenReady = false
                _isPlaying.value = false
                runCatching { if (mp.isPlaying) mp.pause() }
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
   * 总音效开关（A/B 干湿直通对比）：关闭时彻底旁路并释放硬件 Equalizer/BassBoost/Virtualizer/LoudnessEnhancer。
   */
  fun setEqualizerEnabled(enabled: Boolean) {
    isEqEnabled = enabled
    val sessionId = if (isMainPlayerPrepared) getAudioSessionId() else 0
    if (sessionId != 0) {
      initAudioEffectsAndReapply(sessionId)
    } else {
      if (!shouldAttachHardwareDspEffects()) {
        releaseAudioEffectsOnly()
        _dspHardwareStatus.value = AudioDspHardwareStatus(isAttached = false)
      }
      applyEffectiveVolume()
    }
  }

  /**
   * 开启/关闭防破音动态余量保护（当 EQ 正增益超过 +2dB 时自动预留数字余量，防止车载功放削波破音）。
   */
  fun setAntiClippingEnabled(enabled: Boolean) {
    isAntiClippingEnabled = enabled
    applyEffectiveVolume()
  }

  /**
   * 应用均衡器与空间/响度 DSP 预设到硬件 AudioEffect，并持久化至引擎内存以便切歌后自动重绑。
   * `bands` 为各频段 dB 偏移值（例如 0.0f 表示 0 dB 平直原音，+4.5f 表示 +4.5 dB 增益）。
   */
  fun applyEqualizerPreset(
    bands: List<Float>,
    bassBoostStrength: Float,
    surroundStrength: Float = 0f,
    loudnessStrength: Float = 0f
  ) {
    currentEqBands = bands.toList()
    currentBassBoostStrength = bassBoostStrength.coerceIn(0f, 1f)
    currentSurroundStrength = surroundStrength.coerceIn(0f, 1f)
    currentLoudnessStrength = loudnessStrength.coerceIn(0f, 1f)
    val sessionId = if (isMainPlayerPrepared) getAudioSessionId() else 0
    if (sessionId != 0) {
      initAudioEffectsAndReapply(sessionId)
    } else {
      if (!shouldAttachHardwareDspEffects()) {
        releaseAudioEffectsOnly()
        _dspHardwareStatus.value = AudioDspHardwareStatus(isAttached = false)
      }
      applyEffectiveVolume()
    }
  }

  private fun applyEqualizerToHardware(
    bands: List<Float>,
    bassBoostStrength: Float,
    surroundStrength: Float,
    loudnessStrength: Float
  ) {
    val hasActiveEqBands = bands.any { kotlin.math.abs(it) >= 0.05f }
    val shouldEnableEq = isEqEnabled && hasActiveEqBands
    val shouldEnableBass = isEqEnabled && bassBoostStrength >= 0.01f
    val shouldEnableSurround = isEqEnabled && surroundStrength >= 0.01f
    val shouldEnableLoudness = isEqEnabled && loudnessStrength >= 0.01f

    try {
      val eq = equalizer
      if (eq != null) {
        if (shouldEnableEq && bands.isNotEmpty()) {
          val numBands = eq.numberOfBands.toInt()
          val bandRange = eq.bandLevelRange
          val minLevel = bandRange[0].toInt()
          val maxLevel = bandRange[1].toInt()

          for (i in 0 until numBands) {
            val interpolatedDb = interpolateBandGainDb(bands, i, numBands)
            val level = mapDbBandToMillibel(interpolatedDb, minLevel, maxLevel)
            eq.setBandLevel(i.toShort(), level)
          }
        }
        eq.enabled = shouldEnableEq
      }
    } catch (e: Throwable) {
      Log.w(TAG, "均衡器频段设置失败: ${e.message}")
    }

    try {
      val bb = bassBoostEffect
      if (bb != null) {
        if (shouldEnableBass) {
          val strength = (bassBoostStrength * 1000f).roundToInt().coerceIn(0, 1000).toShort()
          bb.setStrength(strength)
        }
        bb.enabled = shouldEnableBass
      }
    } catch (e: Throwable) {
      Log.w(TAG, "低音增强设置失败: ${e.message}")
    }

    try {
      val virt = virtualizerEffect
      if (virt != null) {
        if (shouldEnableSurround) {
          val strength = (surroundStrength * 1000f).roundToInt().coerceIn(0, 1000).toShort()
          virt.setStrength(strength)
        }
        virt.enabled = shouldEnableSurround
      }
    } catch (e: Throwable) {
      Log.w(TAG, "3D 环绕声场设置失败: ${e.message}")
    }

    try {
      val loud = loudnessEnhancerEffect
      if (loud != null) {
        if (shouldEnableLoudness) {
          // Cap safely at +6.0 dB (600 mB) to boost low-volume detail without clipping car speakers
          val targetGainMb = (loudnessStrength * 600f).roundToInt().coerceIn(0, 600)
          loud.setTargetGain(targetGainMb)
        }
        loud.enabled = shouldEnableLoudness
      }
    } catch (e: Throwable) {
      Log.w(TAG, "响度增强设置失败: ${e.message}")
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
        FileInputStream(file).use { fis ->
          setDataSource(fis.fd)
        }
        setOnPreparedListener { preparedNext ->
          if (preparedNext !== nextMediaPlayer) return@setOnPreparedListener
          isNextPlayerPrepared = true
          if (isMainPlayerPrepared && activeCueEndSec == null) {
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
    webDavProxy.shutdown()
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
    releaseAudioEffectsOnly()
    _dspHardwareStatus.value = AudioDspHardwareStatus()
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
