package com.liuyuanjun.sonpick.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.liuyuanjun.sonpick.MainActivity
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.widget.CarMusicWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Snapshot of current playback metadata & transport state shared between ViewModel and CarPlaybackService.
 */
data class PlaybackSessionState(
  val mediaId: String = "",
  val title: String = com.liuyuanjun.sonpick.util.CarStrings.get(R.string.app_name, "Sonpick"),
  val artist: String = com.liuyuanjun.sonpick.util.CarStrings.get(R.string.service_notif_default_subtitle, "Lossless Automotive Audio"),
  val album: String = "",
  val durationMs: Long = 0L,
  val positionMs: Long = 0L,
  val isPlaying: Boolean = false,
  val coverPath: String? = null
)

/**
 * Callback interface allowing CarPlaybackService (MediaSession / AVRCP / Steering Wheel / Notification)
 * to control active playback in CarPlayerViewModel.
 */
interface PlaybackCommandDelegate {
  fun onMediaPlay()
  fun onMediaPause()
  fun onMediaTogglePlayPause()
  fun onMediaSkipToNext()
  fun onMediaSkipToPrevious()
  fun onMediaSeekTo(positionMs: Long)
  fun onMediaStop()
}

/**
 * Process-wide reactive bridge coordinating CarPlayerViewModel <-> CarPlaybackService.
 */
object CarPlaybackSessionBridge {
  private const val TAG = "CarPlaybackBridge"

  private val _latestState = MutableStateFlow(PlaybackSessionState())
  val latestState: StateFlow<PlaybackSessionState> = _latestState.asStateFlow()

  @Volatile
  private var delegate: PlaybackCommandDelegate? = null

  @Volatile
  internal var activeService: CarPlaybackService? = null

  fun registerDelegate(commandDelegate: PlaybackCommandDelegate) {
    delegate = commandDelegate
  }

  fun unregisterDelegate(commandDelegate: PlaybackCommandDelegate) {
    if (delegate === commandDelegate) {
      delegate = null
    }
  }

  internal fun hasActiveDelegate(): Boolean = delegate != null

  fun updatePlaybackState(context: Context?, state: PlaybackSessionState) {
    val previous = _latestState.value
    _latestState.value = state

    val stateChangedForUi = shouldRebuildNotification(previous, state)
    if (stateChangedForUi) {
      CarMusicWidgetProvider.requestUpdate(context ?: activeService)
    }

    val runningService = activeService
    if (runningService != null) {
      runningService.applySessionState(state, forceNotificationUpdate = stateChangedForUi)
      return
    }

    // Start foreground playback service when playback begins so OS keeps process alive
    // when switching to GPS navigation or turning off the screen.
    if (state.isPlaying && context != null) {
      try {
        val appCtx = context.applicationContext ?: context
        val intent = Intent(appCtx, CarPlaybackService::class.java).apply {
          action = CarPlaybackService.ACTION_START_PLAYBACK
        }
        ContextCompat.startForegroundService(appCtx, intent)
      } catch (e: Throwable) {
        Log.w(TAG, "Unable to start CarPlaybackService in foreground: ${e.message}")
      }
    }
  }

  fun stopPlaybackService(context: Context?) {
    val runningService = activeService
    if (runningService != null) {
      runningService.stopPlaybackAndSelf()
      return
    }
    if (context != null) {
      try {
        val appCtx = context.applicationContext ?: context
        appCtx.stopService(Intent(appCtx, CarPlaybackService::class.java))
      } catch (_: Throwable) {}
    }
  }

  private fun shouldRebuildNotification(prev: PlaybackSessionState, next: PlaybackSessionState): Boolean {
    return prev.mediaId != next.mediaId ||
      prev.title != next.title ||
      prev.artist != next.artist ||
      prev.album != next.album ||
      prev.isPlaying != next.isPlaying ||
      prev.coverPath != next.coverPath
  }

  internal fun dispatchPlay() {
    delegate?.onMediaPlay()
  }

  internal fun dispatchPause() {
    delegate?.onMediaPause()
  }

  internal fun dispatchTogglePlayPause() {
    delegate?.onMediaTogglePlayPause()
  }

  internal fun dispatchNext() {
    delegate?.onMediaSkipToNext()
  }

  internal fun dispatchPrevious() {
    delegate?.onMediaSkipToPrevious()
  }

  internal fun dispatchSeekTo(positionMs: Long) {
    delegate?.onMediaSeekTo(positionMs)
  }

  internal fun dispatchStop() {
    delegate?.onMediaStop()
  }
}

/**
 * Automotive Foreground Media Playback Service (API 21..36).
 *
 * Provides:
 * 1. `foregroundServiceType="mediaPlayback"` foreground execution so audio continues uninterrupted
 *    when switching to navigation apps (Amap/Baidu) or when the screen turns off.
 * 2. Platform `MediaSession` broadcasting live `MediaMetadata` (title, artist, album, duration, cover bitmap)
 *    and `PlaybackState` to Bluetooth AVRCP head units, instrument clusters, and lock screens.
 * 3. Hardware media key / steering wheel button handling (Play, Pause, Next, Previous, Seek, Stop).
 * 4. `ACTION_AUDIO_BECOMING_NOISY` auto-pause when Bluetooth/headset output disconnects.
 * 5. Persistent `Notification.MediaStyle` control bar.
 */
class CarPlaybackService : Service() {

  companion object {
    private const val TAG = "CarPlaybackService"
    const val NOTIFICATION_CHANNEL_ID = "sonpick_media_playback_channel"
    const val NOTIFICATION_ID = 1001

    const val ACTION_START_PLAYBACK = "com.liuyuanjun.sonpick.action.START_PLAYBACK"
    const val ACTION_PLAY_PAUSE = "com.liuyuanjun.sonpick.action.PLAY_PAUSE"
    const val ACTION_NEXT = "com.liuyuanjun.sonpick.action.NEXT"
    const val ACTION_PREVIOUS = "com.liuyuanjun.sonpick.action.PREVIOUS"
    const val ACTION_STOP = "com.liuyuanjun.sonpick.action.STOP"

    private const val SUPPORTED_SESSION_ACTIONS: Long =
      PlaybackState.ACTION_PLAY or
        PlaybackState.ACTION_PAUSE or
        PlaybackState.ACTION_PLAY_PAUSE or
        PlaybackState.ACTION_SKIP_TO_NEXT or
        PlaybackState.ACTION_SKIP_TO_PREVIOUS or
        PlaybackState.ACTION_SEEK_TO or
        PlaybackState.ACTION_STOP
  }

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var mediaSession: MediaSession? = null
  private var notificationManager: NotificationManager? = null
  private var isInForeground = false
  private var isNoisyReceiverRegistered = false

  @Volatile
  private var cachedCoverPath: String? = null
  @Volatile
  private var cachedCoverBitmap: Bitmap? = null
  @Volatile
  private var lastMetadataSignature: String? = null
  private var coverLoadJob: Job? = null

  private val becomingNoisyReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
      if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
        Log.d(TAG, "Audio output becoming noisy (Bluetooth/headset disconnected), pausing playback")
        CarPlaybackSessionBridge.dispatchPause()
      }
    }
  }

  override fun onCreate() {
    super.onCreate()
    CarPlaybackSessionBridge.activeService = this
    notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    createNotificationChannelIfNeeded()
    initMediaSession()
    registerBecomingNoisyReceiver()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        CarPlaybackSessionBridge.dispatchStop()
        stopPlaybackAndSelf()
        return START_NOT_STICKY
      }
      ACTION_PLAY_PAUSE -> {
        CarPlaybackSessionBridge.dispatchTogglePlayPause()
      }
      ACTION_NEXT -> {
        CarPlaybackSessionBridge.dispatchNext()
      }
      ACTION_PREVIOUS -> {
        CarPlaybackSessionBridge.dispatchPrevious()
      }
      else -> {
        // ACTION_START_PLAYBACK or system start
      }
    }

    val currentState = CarPlaybackSessionBridge.latestState.value
    val shouldStartForeground = intent?.action == ACTION_START_PLAYBACK || currentState.isPlaying
    applySessionState(
      state = currentState,
      forceNotificationUpdate = true,
      mustStartForeground = shouldStartForeground
    )
    return START_NOT_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onTaskRemoved(rootIntent: Intent?) {
    super.onTaskRemoved(rootIntent)
    if (!CarPlaybackSessionBridge.latestState.value.isPlaying) {
      stopPlaybackAndSelf()
    }
  }

  override fun onDestroy() {
    CarPlaybackSessionBridge.activeService = null
    unregisterBecomingNoisyReceiver()
    coverLoadJob?.cancel()
    coverLoadJob = null
    cachedCoverPath = null
    cachedCoverBitmap = null
    lastMetadataSignature = null
    try {
      mediaSession?.isActive = false
      mediaSession?.release()
    } catch (_: Throwable) {}
    mediaSession = null
    serviceScope.cancel()
    super.onDestroy()
  }

  fun stopPlaybackAndSelf() {
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        stopForegroundApi24(STOP_FOREGROUND_REMOVE)
      } else {
        @Suppress("DEPRECATION")
        stopForeground(true)
      }
    } catch (_: Throwable) {}
    isInForeground = false
    stopSelf()
  }

  internal fun applySessionState(
    state: PlaybackSessionState,
    forceNotificationUpdate: Boolean,
    mustStartForeground: Boolean = false
  ) {
    updateMediaSessionPlaybackState(state)
    val activeBitmap = cachedCoverBitmap.takeIf { cachedCoverPath == state.coverPath }
    val metadataSig = "${state.mediaId}|${state.title}|${state.artist}|${state.album}|${state.durationMs}|${state.coverPath}|${activeBitmap != null}"
    if (metadataSig != lastMetadataSignature) {
      lastMetadataSignature = metadataSig
      updateMediaSessionMetadata(state, activeBitmap)
    }

    if (forceNotificationUpdate || mustStartForeground || (state.isPlaying && !isInForeground)) {
      val notification = buildMediaNotification(state, activeBitmap)
      if (state.isPlaying || mustStartForeground) {
        startForegroundCompat(notification)
      } else {
        if (isInForeground) {
          try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
              stopForegroundApi24(STOP_FOREGROUND_DETACH)
            } else {
              @Suppress("DEPRECATION")
              stopForeground(false)
            }
          } catch (_: Throwable) {}
          isInForeground = false
        }
        try {
          notificationManager?.notify(NOTIFICATION_ID, notification)
        } catch (_: Throwable) {}
      }
    }

    // Asynchronously load local album cover bitmap for Bluetooth AVRCP & MediaStyle notification.
    // Cancel any in-flight decode so rapid track skipping never applies a stale cover.
    val targetCover = state.coverPath
    if (!targetCover.isNullOrBlank() && targetCover != cachedCoverPath) {
      coverLoadJob?.cancel()
      coverLoadJob = serviceScope.launch {
        val loadedBitmap = withContext(Dispatchers.IO) {
          decodeLocalCoverBitmap(targetCover)
        }
        val latest = CarPlaybackSessionBridge.latestState.value
        if (latest.coverPath == targetCover) {
          cachedCoverPath = targetCover
          cachedCoverBitmap = loadedBitmap
          lastMetadataSignature = "${latest.mediaId}|${latest.title}|${latest.artist}|${latest.album}|${latest.durationMs}|${latest.coverPath}|${loadedBitmap != null}"
          updateMediaSessionMetadata(latest, loadedBitmap)
          val updatedNotification = buildMediaNotification(latest, loadedBitmap)
          if (isInForeground) {
            startForegroundCompat(updatedNotification)
          } else {
            try {
              notificationManager?.notify(NOTIFICATION_ID, updatedNotification)
            } catch (_: Throwable) {}
          }
        }
      }
    } else if (targetCover.isNullOrBlank()) {
      coverLoadJob?.cancel()
      coverLoadJob = null
      cachedCoverPath = null
      cachedCoverBitmap = null
    }
  }

  private fun initMediaSession() {
    try {
      mediaSession = MediaSession(this, "SonpickCarMediaSession").apply {
        setCallback(object : MediaSession.Callback() {
          override fun onPlay() {
            CarPlaybackSessionBridge.dispatchPlay()
          }

          override fun onPause() {
            CarPlaybackSessionBridge.dispatchPause()
          }

          override fun onSkipToNext() {
            CarPlaybackSessionBridge.dispatchNext()
          }

          override fun onSkipToPrevious() {
            CarPlaybackSessionBridge.dispatchPrevious()
          }

          override fun onSeekTo(pos: Long) {
            CarPlaybackSessionBridge.dispatchSeekTo(pos)
          }

          override fun onStop() {
            CarPlaybackSessionBridge.dispatchStop()
            stopPlaybackAndSelf()
          }
        })
        isActive = true
      }
    } catch (e: Throwable) {
      Log.w(TAG, "Failed to initialize MediaSession: ${e.message}")
    }
  }

  private fun updateMediaSessionPlaybackState(state: PlaybackSessionState) {
    try {
      val pbState = if (state.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
      val speed = if (state.isPlaying) 1.0f else 0.0f
      val playbackState = PlaybackState.Builder()
        .setActions(SUPPORTED_SESSION_ACTIONS)
        .setState(pbState, state.positionMs.coerceAtLeast(0L), speed)
        .build()
      mediaSession?.setPlaybackState(playbackState)
    } catch (_: Throwable) {}
  }

  private fun updateMediaSessionMetadata(state: PlaybackSessionState, albumArt: Bitmap?) {
    try {
      val builder = MediaMetadata.Builder()
        .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, state.mediaId)
        .putString(
          MediaMetadata.METADATA_KEY_TITLE,
          state.title.ifBlank { com.liuyuanjun.sonpick.util.CarStrings.get(R.string.app_name, "Sonpick", context = this) }
        )
        .putString(
          MediaMetadata.METADATA_KEY_ARTIST,
          state.artist.ifBlank {
            com.liuyuanjun.sonpick.util.CarStrings.get(
              R.string.service_notif_default_subtitle,
              "Hi-Fi Car Audio Player",
              context = this
            )
          }
        )
        .putString(MediaMetadata.METADATA_KEY_ALBUM, state.album)
        .putLong(MediaMetadata.METADATA_KEY_DURATION, state.durationMs.coerceAtLeast(0L))
      if (albumArt != null) {
        builder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, albumArt)
        builder.putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, albumArt)
      }
      mediaSession?.setMetadata(builder.build())
    } catch (_: Throwable) {}
  }

  private fun buildMediaNotification(state: PlaybackSessionState, albumArt: Bitmap?): Notification {
    val pendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    } else {
      PendingIntent.FLAG_UPDATE_CURRENT
    }
    val contentIntent = PendingIntent.getActivity(
      this,
      0,
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      },
      pendingFlags
    )

    val prevAction = Notification.Action.Builder(
      android.R.drawable.ic_media_previous,
      com.liuyuanjun.sonpick.util.CarStrings.get(R.string.service_action_prev, "Previous", context = this),
      createServiceActionIntent(ACTION_PREVIOUS, 101)
    ).build()

    val playPauseAction = Notification.Action.Builder(
      if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
      if (state.isPlaying) {
        com.liuyuanjun.sonpick.util.CarStrings.get(R.string.service_action_pause, "Pause", context = this)
      } else {
        com.liuyuanjun.sonpick.util.CarStrings.get(R.string.service_action_play, "Play", context = this)
      },
      createServiceActionIntent(ACTION_PLAY_PAUSE, 102)
    ).build()

    val nextAction = Notification.Action.Builder(
      android.R.drawable.ic_media_next,
      com.liuyuanjun.sonpick.util.CarStrings.get(R.string.service_action_next, "Next", context = this),
      createServiceActionIntent(ACTION_NEXT, 103)
    ).build()

    val mediaStyle = Notification.MediaStyle()
      .setShowActionsInCompactView(0, 1, 2)
    mediaSession?.sessionToken?.let { token ->
      mediaStyle.setMediaSession(token)
    }

    val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      createNotificationBuilderApi26()
    } else {
      @Suppress("DEPRECATION")
      Notification.Builder(this)
    }

    val subText = listOf(state.artist, state.album).filter { it.isNotBlank() }.joinToString(" · ")
    builder
      .setSmallIcon(R.drawable.ic_notification_music)
      .setContentTitle(
        state.title.ifBlank {
          com.liuyuanjun.sonpick.util.CarStrings.get(R.string.app_name, "Sonpick", context = this)
        }
      )
      .setContentText(
        subText.ifBlank {
          com.liuyuanjun.sonpick.util.CarStrings.get(
            R.string.service_notif_default_subtitle,
            "Hi-Fi Car Audio Player",
            context = this
          )
        }
      )
      .setContentIntent(contentIntent)
      .setVisibility(Notification.VISIBILITY_PUBLIC)
      .setOngoing(state.isPlaying)
      .setShowWhen(false)
      .addAction(prevAction)
      .addAction(playPauseAction)
      .addAction(nextAction)
      .setStyle(mediaStyle)

    if (albumArt != null) {
      builder.setLargeIcon(albumArt)
    }

    return builder.build()
  }

  private fun createServiceActionIntent(action: String, requestCode: Int): PendingIntent {
    val intent = Intent(this, CarPlaybackService::class.java).apply {
      this.action = action
    }
    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    } else {
      PendingIntent.FLAG_UPDATE_CURRENT
    }
    return PendingIntent.getService(
      this,
      requestCode,
      intent,
      flags
    )
  }

  private fun startForegroundCompat(notification: Notification) {
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        startForegroundApi29(notification)
      } else {
        startForeground(NOTIFICATION_ID, notification)
      }
      isInForeground = true
    } catch (e: Throwable) {
      Log.w(TAG, "startForeground failed: ${e.message}")
    }
  }

  private fun createNotificationChannelIfNeeded() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      createNotificationChannelApi26()
    }
  }

  private fun registerBecomingNoisyReceiver() {
    if (isNoisyReceiverRegistered) return
    try {
      val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        registerBecomingNoisyReceiverApi33(filter)
      } else {
        @Suppress("UnspecifiedRegisterReceiverFlag")
        registerReceiver(becomingNoisyReceiver, filter)
      }
      isNoisyReceiverRegistered = true
    } catch (_: Throwable) {}
  }

  @RequiresApi(Build.VERSION_CODES.N)
  private fun stopForegroundApi24(flags: Int) {
    stopForeground(flags)
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private fun createNotificationBuilderApi26(): Notification.Builder {
    return Notification.Builder(this, NOTIFICATION_CHANNEL_ID)
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private fun createNotificationChannelApi26() {
    try {
      val channel = NotificationChannel(
        NOTIFICATION_CHANNEL_ID,
        com.liuyuanjun.sonpick.util.CarStrings.get(R.string.service_channel_name, "Hi-Fi Car Playback", context = this),
        NotificationManager.IMPORTANCE_LOW
      ).apply {
        description = com.liuyuanjun.sonpick.util.CarStrings.get(
          R.string.service_channel_desc,
          "Keeps lossless music playback running in the background with lockscreen and steering-wheel controls",
          context = this@CarPlaybackService
        )
        setShowBadge(false)
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
      }
      notificationManager?.createNotificationChannel(channel)
    } catch (_: Throwable) {}
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  private fun startForegroundApi29(notification: Notification) {
    startForeground(
      NOTIFICATION_ID,
      notification,
      ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
    )
  }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  private fun registerBecomingNoisyReceiverApi33(filter: IntentFilter) {
    registerReceiver(becomingNoisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
  }

  private fun unregisterBecomingNoisyReceiver() {
    if (!isNoisyReceiverRegistered) return
    try {
      unregisterReceiver(becomingNoisyReceiver)
    } catch (_: Throwable) {}
    isNoisyReceiverRegistered = false
  }

  private fun decodeLocalCoverBitmap(coverPath: String): Bitmap? {
    if (coverPath.startsWith("http://", ignoreCase = true) ||
      coverPath.startsWith("https://", ignoreCase = true)
    ) {
      return null
    }
    if (coverPath.startsWith("content://", ignoreCase = true)) {
      return try {
        val uri = Uri.parse(coverPath)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, bounds)
        }
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxDim <= 0) return null
        var sampleSize = 1
        while (maxDim / sampleSize > 512) {
          sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
          inSampleSize = sampleSize
          inPreferredConfig = Bitmap.Config.RGB_565
        }
        contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, opts)
        }
      } catch (_: Throwable) {
        null
      }
    }
    return try {
      val file = File(coverPath.removePrefix("file://"))
      if (!file.exists() || !file.isFile || file.length() <= 64L) return null
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, bounds)
      val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
      var sampleSize = 1
      while (maxDim / sampleSize > 512) {
        sampleSize *= 2
      }
      val opts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.RGB_565
      }
      BitmapFactory.decodeFile(file.absolutePath, opts)
    } catch (_: Throwable) {
      null
    }
  }
}
