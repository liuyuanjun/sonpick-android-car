package com.example.engine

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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Automotive Media Player Engine.
 *
 * Real hardware audio playback engine for automotive Android systems:
 * - Native MediaPlayer backend with VPU/MediaCodec hardware decoding.
 * - Supports local audio files (file://, /sdcard, USB mount paths) and WebDAV streams (HTTP Basic Auth).
 * - Car AudioFocus management (Navigation speech ducking: volume lowers when GPS speaks).
 * - Automatic Car WakeLock (keeps audio decoding active while display sleeps).
 * - Reverse gear safety mute integration.
 * - Accurate hardware position ticker and completion callbacks.
 */
class CarMediaPlayerEngine(
  private val context: Context,
  private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main)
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
  }

  private var mediaPlayer: MediaPlayer? = null
  private var nextMediaPlayer: MediaPlayer? = null
  private var nextMediaUrl: String? = null
  private var isMainPlayerPrepared = false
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
  private var onCompletionCallback: (() -> Unit)? = null
  private var positionTickerJob: Job? = null
  private var equalizer: android.media.audiofx.Equalizer? = null
  private var bassBoostEffect: android.media.audiofx.BassBoost? = null

  /** 不支持的音频格式（Android MediaPlayer 无法解码） */
  private val UNSUPPORTED_FORMATS = setOf("dsd", "dff", "dsf")
  private var audioFocusRequest: AudioFocusRequest? = null

  // AudioFocus listener for car navigation (Amap/Baidu GPS announcements)
  private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
    when (focusChange) {
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
        Log.d(TAG, "AudioFocus Duck: GPS navigation is speaking, reducing volume")
        isDucked = true
        applyEffectiveVolume()
      }
      AudioManager.AUDIOFOCUS_GAIN -> {
        Log.d(TAG, "AudioFocus Gain: GPS navigation finished, restoring volume")
        isDucked = false
        applyEffectiveVolume()
      }
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
      AudioManager.AUDIOFOCUS_LOSS -> {
        Log.d(TAG, "AudioFocus Loss: Pausing player")
        pause()
      }
    }
  }

  private fun requestAudioFocus(): Boolean {
    val am = audioManager ?: return true
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val playbackAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
      val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(playbackAttributes)
        .setAcceptsDelayedFocusGain(true)
        .setOnAudioFocusChangeListener(audioFocusListener)
        .build()
      audioFocusRequest = req
      am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    } else {
      @Suppress("DEPRECATION")
      am.requestAudioFocus(
        audioFocusListener,
        AudioManager.STREAM_MUSIC,
        AudioManager.AUDIOFOCUS_GAIN
      ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }
  }

  private fun abandonAudioFocus() {
    val am = audioManager ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
      audioFocusRequest = null
    } else {
      @Suppress("DEPRECATION")
      am.abandonAudioFocus(audioFocusListener)
    }
  }

  /**
   * Sets up and prepares real media source (local file or WebDAV stream).
   */
  fun setDataSource(
    mediaUrl: String,
    estimatedDuration: Int = 0,
    serverUsername: String? = null,
    serverPassword: String? = null,
    onCompleted: (() -> Unit)? = null
  ) {
    releasePlayer()
    onCompletionCallback = onCompleted
    _durationSec.value = estimatedDuration
    _currentPositionSec.value = 0f
    _bufferedPositionSec.value = 0f

    if (mediaUrl.isBlank()) {
      Log.d(TAG, "Empty mediaUrl provided, ready for virtual ticker")
      return
    }

    // DSD/DFF 格式检测：Android MediaPlayer 不支持原生 DSD 解码
    val ext = mediaUrl.substringAfterLast('.', "").lowercase().substringBefore('?')
    if (ext in UNSUPPORTED_FORMATS) {
      Log.w(TAG, "不支持的音频格式: .$ext (Android MediaPlayer 不支持原生 DSD 解码)")
      _durationSec.value = 0
      return
    }

    try {
      mediaPlayer = MediaPlayer().apply {
        try {
          setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
        } catch (_: Exception) {}

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
          setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
              .build()
          )
        } else {
          @Suppress("DEPRECATION")
          setAudioStreamType(AudioManager.STREAM_MUSIC)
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

        setOnPreparedListener { mp ->
          isMainPlayerPrepared = true
          val durMs = mp.duration
          if (durMs > 0) {
            _durationSec.value = (durMs / 1000).coerceAtLeast(1)
          }
          if (_isPlaying.value) {
            mp.start()
            startPositionTicker()
          }
          applyEffectiveVolume()
          // 若下一首已预先准备就绪，立即绑定到硬件无缝接力
          nextMediaPlayer?.let { nextMp ->
            try {
              mp.setNextMediaPlayer(nextMp)
            } catch (_: Throwable) {}
          }
          // 初始化硬件均衡器
          try {
            val sessionId = mp.audioSessionId
            if (sessionId != 0) {
              equalizer?.release()
              equalizer = android.media.audiofx.Equalizer(0, sessionId).apply { enabled = true }
              bassBoostEffect?.release()
              bassBoostEffect = android.media.audiofx.BassBoost(0, sessionId).apply { enabled = true }
            }
          } catch (e: Throwable) {
            Log.w(TAG, "AudioEffect 初始化失败 (部分车机不支持): ${e.message}")
          }
        }

        setOnBufferingUpdateListener { _, percent ->
          val dur = _durationSec.value
          if (dur > 0) {
            _bufferedPositionSec.value = (dur * (percent / 100f))
          }
        }

        setOnCompletionListener {
          _isPlaying.value = false
          stopPositionTicker()
          onCompletionCallback?.invoke()
        }

        setOnErrorListener { _, what, extra ->
          Log.w(TAG, "MediaPlayer playback error: what=$what, extra=$extra")
          true
        }

        prepareAsync()
      }
    } catch (e: Exception) {
      Log.w(TAG, "Failed to initialize media player for $mediaUrl: ${e.message}")
    }
  }

  fun play() {
    requestAudioFocus()
    _isPlaying.value = true
    try {
      mediaPlayer?.start()
      startPositionTicker()
    } catch (e: Exception) {
      Log.w(TAG, "MediaPlayer start failed: ${e.message}")
    }
    applyEffectiveVolume()
  }

  fun pause() {
    _isPlaying.value = false
    try {
      mediaPlayer?.pause()
      stopPositionTicker()
    } catch (e: Exception) {
      Log.w(TAG, "MediaPlayer pause failed: ${e.message}")
    }
  }

  fun seekTo(seconds: Float) {
    _currentPositionSec.value = seconds
    try {
      mediaPlayer?.seekTo((seconds * 1000).toInt())
    } catch (e: Exception) {
      Log.w(TAG, "MediaPlayer seek failed: ${e.message}")
    }
  }

  fun setVolume(volume: Float) {
    userVolume = volume.coerceIn(0f, 1f)
    applyEffectiveVolume()
  }

  fun setReverseMuted(muted: Boolean) {
    isReverseMuted = muted
    applyEffectiveVolume()
  }

  private fun applyEffectiveVolume() {
    val effective = when {
      isReverseMuted -> 0.0f
      isDucked -> userVolume * DUCK_VOLUME
      else -> userVolume * FULL_VOLUME
    }
    try {
      mediaPlayer?.setVolume(effective, effective)
    } catch (e: Exception) {
      Log.w(TAG, "Set volume failed: ${e.message}")
    }
  }

  private fun startPositionTicker() {
    positionTickerJob?.cancel()
    positionTickerJob = scope.launch {
      while (isActive && _isPlaying.value) {
        delay(400)
        try {
          mediaPlayer?.let { mp ->
            if (mp.isPlaying) {
              val currentMs = mp.currentPosition
              _currentPositionSec.value = (currentMs / 1000f).coerceAtLeast(0f)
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
   * 应用均衡器预设到硬件 AudioEffect。
   * 将预设中的 5 频段增益值映射到设备实际支持的频段数上。
   */
  fun applyEqualizerPreset(bands: List<Float>, bassBoostStrength: Float) {
    try {
      val eq = equalizer ?: return
      val numBands = eq.numberOfBands.toInt()
      val bandRange = eq.bandLevelRange
      val minLevel = bandRange[0].toInt()
      val maxLevel = bandRange[1].toInt()
      val range = maxLevel - minLevel

      for (i in 0 until numBands) {
        val mappedIndex = (i.toFloat() / numBands * bands.size).toInt().coerceIn(0, bands.size - 1)
        val normalizedGain = bands[mappedIndex] / 10f // 假设输入范围 0-10
        val level = (minLevel + normalizedGain * range).toInt().toShort()
        eq.setBandLevel(i.toShort(), level)
      }
    } catch (e: Throwable) {
      Log.w(TAG, "均衡器频段设置失败: ${e.message}")
    }

    try {
      val bb = bassBoostEffect ?: return
      val strength = (bassBoostStrength * 1000f).toInt().coerceIn(0, 1000).toShort()
      bb.setStrength(strength)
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

  /**
   * 预备下一首本地/已缓存曲目，通过 Android MediaPlayer.setNextMediaPlayer() 实现真正硬件级无缝切换。
   */
  fun prepareNextMedia(localOrCachedPath: String) {
    if (localOrCachedPath.isBlank() || localOrCachedPath == nextMediaUrl) return
    val cleanPath = localOrCachedPath.removePrefix("file://")
    val file = File(cleanPath)
    if (!file.exists() || !file.canRead()) return

    val ext = cleanPath.substringAfterLast('.', "").lowercase()
    if (ext in UNSUPPORTED_FORMATS) return

    releaseNextPlayer()
    nextMediaUrl = localOrCachedPath
    try {
      val nextMp = MediaPlayer().apply {
        try {
          setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
        } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
          setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
              .build()
          )
        } else {
          @Suppress("DEPRECATION")
          setAudioStreamType(AudioManager.STREAM_MUSIC)
        }
        setDataSource(cleanPath)
        setOnPreparedListener { preparedNext ->
          if (isMainPlayerPrepared) {
            try {
              mediaPlayer?.setNextMediaPlayer(preparedNext)
              Log.d(TAG, "已绑定下一首硬件无缝接力 (setNextMediaPlayer): ${file.name}")
            } catch (e: Throwable) {
              Log.w(TAG, "setNextMediaPlayer 绑定失败: ${e.message}")
            }
          }
        }
        setOnErrorListener { _, _, _ ->
          releaseNextPlayer()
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
    isMainPlayerPrepared = false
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
