package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.CarApplication
import com.example.data.EqualizerPresetRepository
import com.example.data.WebDavConfigRepository
import com.example.lyric.LrcParser
import com.example.model.CarSystemHealth
import com.example.model.EqualizerPreset
import com.example.model.LibraryQueueType
import com.example.model.MediaItem
import com.example.model.MediaSource
import com.example.model.PlaybackMode
import com.example.model.PlaybackQueueContext
import com.example.model.STANDBY_EMPTY_MEDIA
import com.example.model.WebDavConfig
import com.example.model.WebDavConnectivityResult
import com.example.model.WebDavServer
import com.example.ui.theme.CarAccentColor
import com.example.ui.theme.CarThemePreset
import com.example.ui.theme.CarThemePresets
import com.example.ui.theme.CoverThemeExtractor
import com.example.ui.theme.ExtractedCoverPalette
import com.example.webdav.WebDavConnectivityVerifier
import com.example.webdav.WebDavDirectoryResult
import com.example.webdav.WebDavDirectoryService
import com.example.webdav.WebDavEngine
import com.example.webdav.WebDavResource
import com.example.engine.CarDeviceProfile
import com.example.engine.CarGaplessPreloadEngine
import com.example.engine.CarMediaPlayerEngine
import com.example.engine.DevicePerformanceProfile
import com.example.engine.PreloadStatus
import com.example.scanner.LocalMediaScanner
import com.example.scanner.WebDavRecursiveScanner
import com.example.scanner.CloudScanProgress
import com.example.service.CarPlaybackSessionBridge
import com.example.service.PlaybackCommandDelegate
import com.example.service.PlaybackSessionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.min
import kotlin.random.Random
import com.example.engine.CarSystemHealthMonitor
import com.example.engine.CarSpeedProvider
import com.example.data.db.CarMusicDatabase
import com.example.data.db.FavoriteTrackEntity
import com.example.data.db.PlayHistoryEntity
import android.content.SharedPreferences

enum class ViewMode {
  MUSIC,
  VIDEO,
  HUD_DRIVING
}

enum class RemoteMediaFilter(val label: String) {
  ALL("全部媒体"),
  AUDIO("音频"),
  VIDEO("视频"),
  FOLDER("文件夹")
}

sealed class WebDavTestState {
  object Idle : WebDavTestState()
  object Testing : WebDavTestState()
  data class Success(val result: WebDavConnectivityResult) : WebDavTestState()
  data class Error(val result: WebDavConnectivityResult) : WebDavTestState()
}

class CarPlayerViewModel(
  private val customRepo: WebDavConfigRepository? = null,
  private val customPreloadEngine: CarGaplessPreloadEngine? = null,
  private val customPlayerEngine: CarMediaPlayerEngine? = null,
  private val customScanner: LocalMediaScanner? = null,
  private val customCloudScanner: WebDavRecursiveScanner? = null
) : ViewModel() {

  private val _mediaList = MutableStateFlow<List<MediaItem>>(emptyList())
  val mediaList: StateFlow<List<MediaItem>> = _mediaList.asStateFlow()

  private val _currentMedia = MutableStateFlow(STANDBY_EMPTY_MEDIA)
  val currentMedia: StateFlow<MediaItem> = _currentMedia.asStateFlow()

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  private val _currentPositionSec = MutableStateFlow(0f)
  val currentPositionSec: StateFlow<Float> = _currentPositionSec.asStateFlow()

  private val _bufferedPositionSec = MutableStateFlow(0f)
  val bufferedPositionSec: StateFlow<Float> = _bufferedPositionSec.asStateFlow()

  private val _playbackMode = MutableStateFlow(PlaybackMode.SEQUENCE)
  val playbackMode: StateFlow<PlaybackMode> = _playbackMode.asStateFlow()

  private val _volume = MutableStateFlow(0.75f)
  val volume: StateFlow<Float> = _volume.asStateFlow()

  private val _isMuted = MutableStateFlow(false)
  val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

  private val _isReverseMuted = MutableStateFlow(false)
  val isReverseMuted: StateFlow<Boolean> = _isReverseMuted.asStateFlow()

  private val _activeEqualizer = MutableStateFlow(EqualizerPresetRepository.presets[0])
  val activeEqualizer: StateFlow<EqualizerPreset> = _activeEqualizer.asStateFlow()

  val playerEngine: CarMediaPlayerEngine? by lazy {
    customPlayerEngine ?: try {
      val ctx = CarApplication.safeContext ?: CarApplication.instance
      CarMediaPlayerEngine.getInstance(ctx)
    } catch (_: Throwable) {
      null
    }
  }

  val localScanner: LocalMediaScanner? by lazy {
    customScanner ?: try {
      val ctx = CarApplication.safeContext ?: CarApplication.instance
      LocalMediaScanner.getInstance(ctx)
    } catch (_: Throwable) {
      null
    }
  }

  val cloudScanner: WebDavRecursiveScanner? by lazy {
    customCloudScanner ?: try {
      val ctx = CarApplication.safeContext ?: CarApplication.instance
      WebDavRecursiveScanner.getInstance(ctx)
    } catch (_: Throwable) {
      null
    }
  }

  private val _cloudScanProgress = MutableStateFlow(CloudScanProgress())
  val cloudScanProgress: StateFlow<CloudScanProgress> = _cloudScanProgress.asStateFlow()

  private val _isScanningLocal = MutableStateFlow(false)
  val isScanningLocal: StateFlow<Boolean> = _isScanningLocal.asStateFlow()

  private val _scanMessage = MutableStateFlow<String?>(null)
  val scanMessage: StateFlow<String?> = _scanMessage.asStateFlow()

  private val repo: WebDavConfigRepository? by lazy {
    customRepo ?: try {
      val ctx = CarApplication.safeContext ?: CarApplication.instance
      WebDavConfigRepository.getInstance(ctx)
    } catch (_: Throwable) {
      null
    }
  }

  val preloadEngine: CarGaplessPreloadEngine? by lazy {
    customPreloadEngine ?: try {
      val ctx = CarApplication.safeContext ?: CarApplication.instance
      CarGaplessPreloadEngine.getInstance(ctx)
    } catch (_: Throwable) {
      null
    }
  }

  val isGaplessPreloadEnabled: StateFlow<Boolean> =
    preloadEngine?.isGaplessEnabled ?: MutableStateFlow(true).asStateFlow()

  val autoCacheWhilePlaying: StateFlow<Boolean> =
    preloadEngine?.autoCacheWhilePlaying ?: MutableStateFlow(true).asStateFlow()

  val maxCacheSizeMb: StateFlow<Int> =
    preloadEngine?.maxCacheSizeMb ?: MutableStateFlow(CarGaplessPreloadEngine.DEFAULT_MAX_CACHE_SIZE_MB).asStateFlow()

  val currentCacheSizeMb: StateFlow<Float> =
    preloadEngine?.currentCacheSizeMb ?: MutableStateFlow(0f).asStateFlow()

  val cachedTrackIds: StateFlow<Set<String>> =
    preloadEngine?.cachedTrackIds ?: MutableStateFlow<Set<String>>(emptySet()).asStateFlow()

  val downloadingTrackId: StateFlow<String?> =
    preloadEngine?.downloadingTrackId ?: MutableStateFlow<String?>(null).asStateFlow()

  val downloadProgressPercent: StateFlow<Int> =
    preloadEngine?.downloadProgressPercent ?: MutableStateFlow(0).asStateFlow()

  val preloadStatus: StateFlow<PreloadStatus> =
    preloadEngine?.preloadStatus ?: MutableStateFlow<PreloadStatus>(PreloadStatus.Idle).asStateFlow()

  val totalZeroGapHandoffs: StateFlow<Int> =
    preloadEngine?.totalZeroGapHandoffs ?: MutableStateFlow(0).asStateFlow()

  val totalLatencySavedMs: StateFlow<Long> =
    preloadEngine?.totalLatencySavedMs ?: MutableStateFlow(0L).asStateFlow()

  val currentPreloadedTrackId: StateFlow<String?> =
    preloadEngine?.currentPreloadedTrackId ?: MutableStateFlow<String?>(null).asStateFlow()

  private val _savedWebDavConfigs = MutableStateFlow<List<WebDavConfig>>(emptyList())
  val savedWebDavConfigs: StateFlow<List<WebDavConfig>> = _savedWebDavConfigs.asStateFlow()

  private val _activeWebDavConfig = MutableStateFlow<WebDavConfig?>(null)
  val activeWebDavConfig: StateFlow<WebDavConfig?> = _activeWebDavConfig.asStateFlow()

  private val _webDavTestState = MutableStateFlow<WebDavTestState>(WebDavTestState.Idle)
  val webDavTestState: StateFlow<WebDavTestState> = _webDavTestState.asStateFlow()

  private val _showWebDavConfigScreen = MutableStateFlow(false)
  val showWebDavConfigScreen: StateFlow<Boolean> = _showWebDavConfigScreen.asStateFlow()

  private val _currentRemotePath = MutableStateFlow("/")
  val currentRemotePath: StateFlow<String> = _currentRemotePath.asStateFlow()

  private val _remoteDirectoryResult = MutableStateFlow<WebDavDirectoryResult?>(null)
  val remoteDirectoryResult: StateFlow<WebDavDirectoryResult?> = _remoteDirectoryResult.asStateFlow()

  private val _isRemoteLoading = MutableStateFlow(false)
  val isRemoteLoading: StateFlow<Boolean> = _isRemoteLoading.asStateFlow()

  private val _remoteFilter = MutableStateFlow(RemoteMediaFilter.ALL)
  val remoteFilter: StateFlow<RemoteMediaFilter> = _remoteFilter.asStateFlow()

  private val _webDavServers = MutableStateFlow<List<WebDavServer>>(emptyList())
  val webDavServers: StateFlow<List<WebDavServer>> = _webDavServers.asStateFlow()

  private val _carHealth = MutableStateFlow(CarSystemHealth())
  val carHealth: StateFlow<CarSystemHealth> = _carHealth.asStateFlow()

  private val _currentViewMode = MutableStateFlow(ViewMode.MUSIC)
  val currentViewMode: StateFlow<ViewMode> = _currentViewMode.asStateFlow()

  private val _sourceFilter = MutableStateFlow<MediaSource?>(null)
  val sourceFilter: StateFlow<MediaSource?> = _sourceFilter.asStateFlow()

  private val _showPlaylistDrawer = MutableStateFlow(false)
  val showPlaylistDrawer: StateFlow<Boolean> = _showPlaylistDrawer.asStateFlow()

  private val _showMusicLibrary = MutableStateFlow(false)
  val showMusicLibrary: StateFlow<Boolean> = _showMusicLibrary.asStateFlow()

  private val _activeQueueContext = MutableStateFlow<PlaybackQueueContext?>(null)
  val activeQueueContext: StateFlow<PlaybackQueueContext?> = _activeQueueContext.asStateFlow()

  private val _showWebDavSheet = MutableStateFlow(false)
  val showWebDavSheet: StateFlow<Boolean> = _showWebDavSheet.asStateFlow()

  private val _showEqualizerSheet = MutableStateFlow(false)
  val showEqualizerSheet: StateFlow<Boolean> = _showEqualizerSheet.asStateFlow()

  private val _showCarHealthDialog = MutableStateFlow(false)
  val showCarHealthDialog: StateFlow<Boolean> = _showCarHealthDialog.asStateFlow()

  private val _showThemeDialog = MutableStateFlow(false)
  val showThemeDialog: StateFlow<Boolean> = _showThemeDialog.asStateFlow()

  private var manualBaseTheme: CarThemePreset = CarThemePresets.defaultPreset
  private var activeCoverPalette: ExtractedCoverPalette? = null

  private val _currentTheme = MutableStateFlow(CarThemePresets.defaultPreset)
  val currentTheme: StateFlow<CarThemePreset> = _currentTheme.asStateFlow()

  private val deviceProfile: DevicePerformanceProfile =
    CarDeviceProfile.detect(CarApplication.safeContext)

  val isLegacyHardwareDetected: Boolean
    get() = deviceProfile.isLegacyRecommended

  private val _isLitePerformanceMode = MutableStateFlow(deviceProfile.isLegacyRecommended)
  val isLitePerformanceMode: StateFlow<Boolean> = _isLitePerformanceMode.asStateFlow()

  private val _isAutoCoverThemeEnabled = MutableStateFlow(false)
  val isAutoCoverThemeEnabled: StateFlow<Boolean> = _isAutoCoverThemeEnabled.asStateFlow()

  private val _isCoverThemeApplied = MutableStateFlow(false)
  val isCoverThemeApplied: StateFlow<Boolean> = _isCoverThemeApplied.asStateFlow()

  private val _simulatedSpeedKmh = MutableStateFlow(0)
  val simulatedSpeedKmh: StateFlow<Int> = _simulatedSpeedKmh.asStateFlow()

  // === 收藏功能 ===
  private val _favoriteIds = MutableStateFlow<Set<String>>(emptySet())
  val favoriteIds: StateFlow<Set<String>> = _favoriteIds.asStateFlow()

  // === 睡眠定时 ===
  private val _sleepTimerRemainingMin = MutableStateFlow(0)
  val sleepTimerRemainingMin: StateFlow<Int> = _sleepTimerRemainingMin.asStateFlow()

  private val _isSleepTimerActive = MutableStateFlow(false)
  val isSleepTimerActive: StateFlow<Boolean> = _isSleepTimerActive.asStateFlow()

  private val _showSleepTimerDialog = MutableStateFlow(false)
  val showSleepTimerDialog: StateFlow<Boolean> = _showSleepTimerDialog.asStateFlow()

  // === 歌词偏移 ===
  private val _lyricOffsetMs = MutableStateFlow(0L)
  val lyricOffsetMs: StateFlow<Long> = _lyricOffsetMs.asStateFlow()

  // === 数据库懒初始化 ===
  private val database: CarMusicDatabase? by lazy {
    try {
      val ctx = CarApplication.safeContext ?: CarApplication.instance
      CarMusicDatabase.getInstance(ctx)
    } catch (_: Throwable) { null }
  }

  // === 播放进度持久化 ===
  private val progressPrefs: SharedPreferences? by lazy {
    try {
      val ctx = CarApplication.safeContext ?: CarApplication.instance
      ctx.getSharedPreferences("sonpick_playback_progress", android.content.Context.MODE_PRIVATE)
    } catch (_: Throwable) { null }
  }

  private var sleepTimerJob: Job? = null
  private var healthMonitorJob: Job? = null
  private var speedMonitorJob: Job? = null
  private var playbackJob: Job? = null
  private var lyricFetchJob: Job? = null
  private var coverFetchJob: Job? = null
  private var libraryCoverPrefetchJob: Job? = null
  private var cloudScanJob: Job? = null
  private var cloudDbObserveJob: Job? = null
  private var coverThemeJob: Job? = null
  private var coverThemeObserverJob: Job? = null

  private val lyricHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .apply { com.example.webdav.TrustAllCertsHelper.run { trustSelfSignedCertificates() } }
      .connectTimeout(6, TimeUnit.SECONDS)
      .readTimeout(8, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()
  }

  private val playbackCommandDelegate = object : PlaybackCommandDelegate {
    override fun onMediaPlay() {
      if (!_isPlaying.value) {
        togglePlayPause()
      }
    }

    override fun onMediaPause() {
      if (_isPlaying.value) {
        togglePlayPause()
      }
    }

    override fun onMediaTogglePlayPause() {
      togglePlayPause()
    }

    override fun onMediaSkipToNext() {
      playNext()
    }

    override fun onMediaSkipToPrevious() {
      playPrevious()
    }

    override fun onMediaSeekTo(positionMs: Long) {
      seekTo((positionMs / 1000f).coerceAtLeast(0f))
    }

    override fun onMediaStop() {
      if (_isPlaying.value) {
        _isPlaying.value = false
        playerEngine?.pause()
        syncMediaSessionState()
      }
    }
  }

  init {
    try {
      CarPlaybackSessionBridge.registerDelegate(playbackCommandDelegate)
      restoreThemePreferences()
      observeCurrentCoverForTheme()
      loadPersistedWebDavConfigs()
      loadFavoriteIds()
      restorePlaybackProgress()
      startHealthMonitor()
      startSpeedMonitor()
      initEqualizerPresetRepo()
      val canAutoScanLocal = customScanner != null || try {
        val ctx = CarApplication.safeContext
        ctx != null && LocalMediaScanner.hasMediaReadPermission(ctx)
      } catch (_: Throwable) {
        false
      }
      if (canAutoScanLocal) {
        scanLocalMedia()
      }
      syncCloudMusicLibrary(fullRescan = false)
      loadRemoteDirectory("/")
      startPlaybackTicker()
    } catch (_: Throwable) {
      // Guard ViewModel init against any unexpected device ROM / storage errors
    }
  }

  private fun syncMediaSessionState() {
    try {
      val media = _currentMedia.value
      val engineDur = playerEngine?.durationSec?.value ?: 0
      val effectiveDurSec = if (media.durationSec > 0) media.durationSec else engineDur
      CarPlaybackSessionBridge.updatePlaybackState(
        context = CarApplication.safeContext,
        state = PlaybackSessionState(
          mediaId = media.id,
          title = media.title.ifBlank { "拾音 Sonpick" },
          artist = media.artist.ifBlank { "车载 Hi-Fi 音乐" },
          album = media.album,
          durationMs = effectiveDurSec.coerceAtLeast(0) * 1000L,
          positionMs = (_currentPositionSec.value.coerceAtLeast(0f) * 1000f).toLong(),
          isPlaying = _isPlaying.value,
          coverPath = media.coverUrl
        )
      )
    } catch (_: Throwable) {}
  }

  fun scanLocalMedia() {
    val scanner = localScanner ?: return
    viewModelScope.launch {
      try {
        _isScanningLocal.value = true
        _scanMessage.value = "正在检索车载存储与U盘曲目..."
        val scanned = scanner.scanLocalAndUsbMedia()
        if (scanned.isNotEmpty()) {
          val currentItems = _mediaList.value
          val existingIds = currentItems.map { it.id }.toSet()
          val newItems = scanned.filterNot { existingIds.contains(it.id) }
          if (newItems.isNotEmpty()) {
            val updated = newItems + currentItems
            _mediaList.value = updated
            if (_currentMedia.value.id.isBlank()) {
              _currentMedia.value = updated[0]
            }
          }
          _scanMessage.value = "扫描完成，发现 ${scanned.size} 首车载本地曲目"
        } else {
          _scanMessage.value = "未发现本地或U盘媒体文件"
        }
      } catch (_: Throwable) {
        _scanMessage.value = "本地媒体扫描完成"
      } finally {
        _isScanningLocal.value = false
      }
      delay(3000)
      _scanMessage.value = null
    }
  }

  fun setScanWarning(message: String) {
    viewModelScope.launch {
      _scanMessage.value = message
      delay(3500)
      _scanMessage.value = null
    }
  }

  private fun startPlaybackTicker() {
    playbackJob?.cancel()
    playbackJob = viewModelScope.launch {
      while (isActive) {
        delay(500)
        val current = _currentMedia.value
        if (current.id.isBlank()) continue

        // Sync real prepared duration from hardware MediaPlayer (important for WebDAV streams)
        val engineDur = playerEngine?.durationSec?.value ?: 0
        if (engineDur > 0 && current.durationSec != engineDur) {
          val updatedCurrent = current.copy(durationSec = engineDur)
          _currentMedia.value = updatedCurrent
          _mediaList.value = _mediaList.value.map { if (it.id == updatedCurrent.id) updatedCurrent else it }
          if (updatedCurrent.source == MediaSource.WEBDAV) {
            cloudScanner?.updateTrackDuration(updatedCurrent.id, engineDur)
          }
          syncMediaSessionState()
        }

        val enginePlaying = playerEngine?.isPlaying?.value ?: false
        // Sync back if AudioFocus loss paused hardware MediaPlayer externally
        if (_isPlaying.value && !enginePlaying && playerEngine != null && current.mediaUrl.isNotBlank()) {
          _isPlaying.value = false
          syncMediaSessionState()
        }

        if (_isPlaying.value) {
          val enginePos = playerEngine?.currentPositionSec?.value ?: 0f
          val effectiveDur = if (engineDur > 0) engineDur else _currentMedia.value.durationSec
          if (enginePlaying) {
            _currentPositionSec.value = enginePos
            val buffered = playerEngine?.bufferedPositionSec?.value ?: 0f
            if (effectiveDur > 0) {
              _bufferedPositionSec.value = if (buffered > 0f) buffered else min(effectiveDur.toFloat(), enginePos)
            }
          }

          // 每 10 秒持久化播放进度（防止意外断电/崩溃丢失）
          val posSec = _currentPositionSec.value
          if (posSec > 0f && (posSec.toInt() % 10 == 0)) {
            persistPlaybackProgress(_currentMedia.value.id, posSec)
          }

          val cur = _currentPositionSec.value
          val duration = effectiveDur.toFloat()
          // In-Car Predictive Look-Ahead: Preload next song when remaining time <= 18s or progress >= 82%
          if (duration > 0f && (duration - cur <= 18f || cur / duration >= 0.82f)) {
            val upcoming = getUpcomingNextTrack()
            if (upcoming != null) {
              if (!isTrackPreloaded(upcoming.id) &&
                preloadEngine?.downloadingTrackId?.value != upcoming.id
              ) {
                triggerGaplessPreloadForNextTrack()
              } else {
                // 若下一首已存在本地或缓存文件，绑定硬件无缝切换 (setNextMediaPlayer)
                val readyPath = preloadEngine?.getCachedFilePath(upcoming.id)
                  ?: upcoming.localCachedPath
                  ?: upcoming.mediaUrl.takeIf { !it.startsWith("http", ignoreCase = true) && !it.startsWith("content://", ignoreCase = true) }
                if (!readyPath.isNullOrBlank()) {
                  playerEngine?.prepareNextMedia(readyPath)
                }
              }
            }
          }
        }
      }
    }
  }

  fun getUpcomingNextTrack(): MediaItem? {
    val currentList = getActivePlaybackQueue()
    if (currentList.isEmpty()) return null
    val currentIndex = currentList.indexOfFirst { it.id == _currentMedia.value.id }
    val nextIndex = when (_playbackMode.value) {
      PlaybackMode.SEQUENCE -> (currentIndex + 1) % currentList.size
      PlaybackMode.REPEAT_ONE -> if (currentIndex >= 0) currentIndex else 0
      PlaybackMode.SHUFFLE -> {
        if (currentList.size > 1) (currentIndex + 1) % currentList.size else 0
      }
    }
    return currentList.getOrNull(nextIndex)
  }

  fun triggerGaplessPreloadForNextTrack() {
    val nextTrack = getUpcomingNextTrack() ?: return
    val activeConfig = _activeWebDavConfig.value ?: _savedWebDavConfigs.value.firstOrNull()
    preloadEngine?.preloadNextTrack(
      mediaItem = nextTrack,
      serverUsername = activeConfig?.username,
      serverPassword = activeConfig?.password,
      onTrackCached = { trackId, localPath, sizeBytes ->
        onTrackCachedLocally(trackId, localPath, sizeBytes)
      },
      onEvictedTrackIds = { evictedIds ->
        onTracksEvictedFromCache(evictedIds)
      }
    )
  }

  fun downloadTrackForOffline(mediaItem: MediaItem) {
    val activeConfig = _activeWebDavConfig.value ?: _savedWebDavConfigs.value.firstOrNull()
    preloadEngine?.downloadTrackForOffline(
      mediaItem = mediaItem,
      serverUsername = activeConfig?.username,
      serverPassword = activeConfig?.password,
      onTrackCached = { trackId, localPath, sizeBytes ->
        onTrackCachedLocally(trackId, localPath, sizeBytes)
      },
      onEvictedTrackIds = { evictedIds ->
        onTracksEvictedFromCache(evictedIds)
      }
    )
  }

  fun removeTrackFromOfflineCache(mediaId: String) {
    preloadEngine?.removeTrackFromCache(mediaId)
    onTracksEvictedFromCache(listOf(mediaId))
  }

  fun setMaxCacheSizeMb(sizeMb: Int) {
    preloadEngine?.setMaxCacheSizeMb(sizeMb) { evictedIds ->
      onTracksEvictedFromCache(evictedIds)
    }
  }

  fun toggleAutoCacheWhilePlaying() {
    val current = preloadEngine?.autoCacheWhilePlaying?.value ?: true
    preloadEngine?.setAutoCacheWhilePlaying(!current)
  }

  private fun onTrackCachedLocally(trackId: String, localPath: String, sizeBytes: Long) {
    viewModelScope.launch {
      val resolvedCover = preloadEngine?.getCachedCoverPath(trackId)
      cloudScanner?.updateTrackLocalCache(trackId, localPath, sizeBytes)
      if (!resolvedCover.isNullOrBlank()) {
        cloudScanner?.updateTrackCoverUrl(trackId, resolvedCover)
      }
      _mediaList.value = _mediaList.value.map { item ->
        if (item.id == trackId) {
          item.copy(
            localCachedPath = localPath,
            cachedFileSizeBytes = sizeBytes,
            coverUrl = resolvedCover ?: item.coverUrl
          )
        } else {
          item
        }
      }
      if (_currentMedia.value.id == trackId) {
        _currentMedia.value = _currentMedia.value.copy(
          localCachedPath = localPath,
          cachedFileSizeBytes = sizeBytes,
          coverUrl = resolvedCover ?: _currentMedia.value.coverUrl
        )
      }
    }
  }

  private fun onTracksEvictedFromCache(evictedIds: List<String>) {
    if (evictedIds.isEmpty()) return
    val evictedSet = evictedIds.toSet()
    viewModelScope.launch {
      for (id in evictedSet) {
        cloudScanner?.updateTrackLocalCache(id, null, 0L)
      }
      _mediaList.value = _mediaList.value.map { item ->
        if (evictedSet.contains(item.id)) {
          item.copy(localCachedPath = null, cachedFileSizeBytes = 0L)
        } else {
          item
        }
      }
      if (evictedSet.contains(_currentMedia.value.id)) {
        _currentMedia.value = _currentMedia.value.copy(
          localCachedPath = null,
          cachedFileSizeBytes = 0L
        )
      }
    }
  }

  fun toggleGaplessPreload() {
    val current = preloadEngine?.isGaplessEnabled?.value ?: true
    preloadEngine?.setGaplessEnabled(!current)
  }

  fun clearAudioPreloadCache() {
    attemptedCoverTrackIds.clear()
    preloadEngine?.clearCache()
    cloudScanner?.clearAllLocalCachePathsBlocking()
    _mediaList.value = _mediaList.value.map { item ->
      if (item.localCachedPath != null || item.cachedFileSizeBytes > 0L) {
        item.copy(localCachedPath = null, cachedFileSizeBytes = 0L)
      } else {
        item
      }
    }
    if (_currentMedia.value.localCachedPath != null) {
      _currentMedia.value = _currentMedia.value.copy(localCachedPath = null, cachedFileSizeBytes = 0L)
    }
  }

  fun getAudioPreloadCacheSizeMb(): Float {
    return preloadEngine?.getCacheSizeMb() ?: 0f
  }

  fun isTrackPreloaded(mediaId: String): Boolean {
    if (mediaId.isBlank()) return false
    if (preloadEngine?.isTrackReady(mediaId) == true) return true
    val matched = _mediaList.value.find { it.id == mediaId }
    return matched?.isOfflineCached == true
  }

  fun togglePlayPause() {
    if (_currentMedia.value.id.isBlank()) {
      val first = getActivePlaybackQueue().firstOrNull() ?: return
      selectMedia(first)
      return
    }
    _isPlaying.value = !_isPlaying.value
    if (_isPlaying.value) {
      playerEngine?.play()
    } else {
      playerEngine?.pause()
    }
    syncMediaSessionState()
  }

  fun seekTo(seconds: Float) {
    val engineDur = playerEngine?.durationSec?.value ?: 0
    val duration = (if (_currentMedia.value.durationSec > 0) _currentMedia.value.durationSec else engineDur).toFloat()
    if (duration <= 0f) return
    _currentPositionSec.value = seconds.coerceIn(0f, duration)
    _bufferedPositionSec.value = maxOf(_bufferedPositionSec.value, _currentPositionSec.value).coerceAtMost(duration)
    playerEngine?.seekTo(_currentPositionSec.value)
    syncMediaSessionState()
  }

  fun playNext() {
    val currentList = getActivePlaybackQueue()
    if (currentList.isEmpty()) return
    val currentIndex = currentList.indexOfFirst { it.id == _currentMedia.value.id }
    val nextIndex = when (_playbackMode.value) {
      PlaybackMode.SEQUENCE -> (currentIndex + 1) % currentList.size
      PlaybackMode.REPEAT_ONE -> if (currentIndex >= 0) currentIndex else 0
      PlaybackMode.SHUFFLE -> {
        val rand = Random.nextInt(currentList.size)
        if (rand == currentIndex && currentList.size > 1) (rand + 1) % currentList.size else rand
      }
    }
    val nextItem = currentList[nextIndex]
    preloadEngine?.onTrackHandoff(nextItem.id)
    selectMedia(nextItem)
  }

  fun playPrevious() {
    val currentList = getActivePlaybackQueue()
    if (currentList.isEmpty()) return
    val currentIndex = currentList.indexOfFirst { it.id == _currentMedia.value.id }
    val prevIndex = if (currentIndex <= 0) currentList.size - 1 else currentIndex - 1
    val prevItem = currentList[prevIndex]
    preloadEngine?.onTrackHandoff(prevItem.id)
    selectMedia(prevItem)
  }

  /**
   * Switch active playback queue to a dedicated Album or Artist scope and start playback.
   */
  fun playFromQueue(
    tracks: List<MediaItem>,
    startTrack: MediaItem? = null,
    label: String,
    groupType: LibraryQueueType,
    groupId: String,
    shuffle: Boolean = false
  ) {
    val validTracks = tracks.filter { it.id.isNotBlank() }
    if (validTracks.isEmpty()) return
    _activeQueueContext.value = PlaybackQueueContext(
      label = label,
      groupType = groupType,
      groupId = groupId,
      tracks = validTracks
    )
    if (shuffle) {
      _playbackMode.value = PlaybackMode.SHUFFLE
    } else if (startTrack == null && _playbackMode.value == PlaybackMode.SHUFFLE) {
      _playbackMode.value = PlaybackMode.SEQUENCE
    }
    val target = startTrack ?: if (shuffle) {
      validTracks[Random.nextInt(validTracks.size)]
    } else {
      validTracks.first()
    }
    selectMedia(target)
  }

  fun clearActiveQueueContext() {
    _activeQueueContext.value = null
  }

  fun selectMediaFromGlobalLibrary(item: MediaItem) {
    _activeQueueContext.value = null
    selectMedia(item)
  }

  fun selectMedia(item: MediaItem) {
    if (item.id.isBlank()) return
    preloadEngine?.onTrackHandoff(item.id)
    val cachedFile = preloadEngine?.getCachedFilePath(item.id)
      ?: item.localCachedPath?.takeIf { path ->
        path.isNotBlank() && java.io.File(path).let { it.exists() && it.length() > 0L }
      }
    val cachedCover = preloadEngine?.getCachedCoverPath(item.id)
    val itemWithCache = item.copy(
      localCachedPath = cachedFile ?: item.localCachedPath,
      cachedFileSizeBytes = if (cachedFile != null) java.io.File(cachedFile).length() else item.cachedFileSizeBytes,
      coverUrl = cachedCover ?: item.coverUrl
    )

    _currentMedia.value = itemWithCache
    _currentPositionSec.value = 0f
    _bufferedPositionSec.value = if (cachedFile != null || itemWithCache.source != MediaSource.WEBDAV) {
      itemWithCache.durationSec.toFloat().coerceAtLeast(0f)
    } else {
      0f
    }
    _isPlaying.value = true
    if (itemWithCache.isVideo) {
      _currentViewMode.value = ViewMode.VIDEO
    }

    val activeConfig = _activeWebDavConfig.value ?: _savedWebDavConfigs.value.firstOrNull()
    val effectiveUrl = cachedFile ?: itemWithCache.mediaUrl

    if (effectiveUrl.isNotBlank()) {
      playerEngine?.setDataSource(
        mediaUrl = effectiveUrl,
        estimatedDuration = itemWithCache.durationSec,
        serverUsername = activeConfig?.username,
        serverPassword = activeConfig?.password,
        onCompleted = {
          playNext()
        }
      )
      playerEngine?.play()
    }
    syncMediaSessionState()

    // Extract & cache embedded MP3/FLAC/M4A cover art or authenticated WebDAV cover image
    if (!itemWithCache.isVideo) {
      fetchAndCacheTrackCoverArt(itemWithCache, activeConfig)
    }

    // If playing a WebDAV track that is not yet cached locally, auto-cache in background if enabled
    if (cachedFile == null &&
      itemWithCache.source == MediaSource.WEBDAV &&
      (preloadEngine?.autoCacheWhilePlaying?.value == true)
    ) {
      downloadTrackForOffline(itemWithCache)
    }

    if (itemWithCache.lyrics.isEmpty()) {
      fetchWebDavLyrics(itemWithCache, activeConfig)
    }

    // 记录播放历史
    recordPlayHistory(itemWithCache)
    // 持久化当前播放进度
    persistPlaybackProgress(itemWithCache.id, 0f)
  }

  private var activeCoverFetchTrackId: String? = null
  private val attemptedCoverTrackIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())

  private fun fetchAndCacheTrackCoverArt(item: MediaItem, config: WebDavConfig?) {
    if (hasValidLocalCover(item.coverUrl)) return
    if (coverFetchJob?.isActive == true && activeCoverFetchTrackId == item.id) return

    coverFetchJob?.cancel()
    activeCoverFetchTrackId = item.id
    coverFetchJob = viewModelScope.launch {
      try {
        val resolvedLocalCover = withContext(Dispatchers.IO) {
          preloadEngine?.resolveAndCacheTrackCover(
            mediaItem = item,
            serverUsername = config?.username,
            serverPassword = config?.password
          )
        }
        attemptedCoverTrackIds.add(item.id)
        if (!resolvedLocalCover.isNullOrBlank()) {
          cloudScanner?.updateTrackCoverUrl(item.id, resolvedLocalCover)
          _mediaList.value = _mediaList.value.map {
            if (it.id == item.id) it.copy(coverUrl = resolvedLocalCover) else it
          }
          if (_currentMedia.value.id == item.id) {
            _currentMedia.value = _currentMedia.value.copy(coverUrl = resolvedLocalCover)
            syncMediaSessionState()
          }
        }
      } catch (_: Throwable) {
        // Ignore cover extraction errors
      } finally {
        if (activeCoverFetchTrackId == item.id) {
          activeCoverFetchTrackId = null
        }
      }
    }
  }

  private fun hasValidLocalCover(coverUrl: String?): Boolean {
    if (coverUrl.isNullOrBlank()) return false
    if (coverUrl.startsWith("http://", ignoreCase = true) ||
      coverUrl.startsWith("https://", ignoreCase = true) ||
      coverUrl.startsWith("content://", ignoreCase = true)
    ) {
      return false
    }
    return try {
      val file = java.io.File(coverUrl.removePrefix("file://"))
      file.exists() && file.length() > 64L
    } catch (_: Throwable) {
      false
    }
  }

  private fun prefetchMissingCloudCovers() {
    if (_isLitePerformanceMode.value) return
    val engine = preloadEngine ?: return
    if (libraryCoverPrefetchJob?.isActive == true) return
    val hasPending = _mediaList.value.any {
      it.source == MediaSource.WEBDAV &&
        !it.isVideo &&
        !hasValidLocalCover(it.coverUrl) &&
        !attemptedCoverTrackIds.contains(it.id)
    }
    if (!hasPending) return

    libraryCoverPrefetchJob = viewModelScope.launch {
      var prefetchedCount = 0
      while (isActive && prefetchedCount < 12) {
        try {
          val config = _activeWebDavConfig.value ?: _savedWebDavConfigs.value.firstOrNull()
          val nextCandidate = _mediaList.value.firstOrNull {
            it.source == MediaSource.WEBDAV &&
              !it.isVideo &&
              !hasValidLocalCover(it.coverUrl) &&
              !attemptedCoverTrackIds.contains(it.id)
          } ?: break

          attemptedCoverTrackIds.add(nextCandidate.id)
          prefetchedCount++
          val resolvedCover = withContext(Dispatchers.IO) {
            engine.resolveAndCacheTrackCover(
              mediaItem = nextCandidate,
              serverUsername = config?.username,
              serverPassword = config?.password
            )
          }
          if (!resolvedCover.isNullOrBlank()) {
            cloudScanner?.updateTrackCoverUrl(nextCandidate.id, resolvedCover)
            _mediaList.value = _mediaList.value.map {
              if (it.id == nextCandidate.id) it.copy(coverUrl = resolvedCover) else it
            }
            if (_currentMedia.value.id == nextCandidate.id) {
              _currentMedia.value = _currentMedia.value.copy(coverUrl = resolvedCover)
            }
          }
          delay(120)
        } catch (_: Throwable) {
          break
        }
      }
    }
  }

  private fun fetchWebDavLyrics(item: MediaItem, config: WebDavConfig?) {
    lyricFetchJob?.cancel()
    lyricFetchJob = viewModelScope.launch {
      try {
        // 1. Check local offline LRC cache first for zero-network / tunnel resilience
        val cachedLrcText = preloadEngine?.getCachedLrc(item.id)
        if (!cachedLrcText.isNullOrBlank()) {
          val offlineParsed = LrcParser.parse(cachedLrcText)
          if (offlineParsed.isNotEmpty()) {
            applyResolvedLyrics(item.id, offlineParsed)
            return@launch
          }
        }

        val parsedLyrics = withContext(Dispatchers.IO) {
          // 2. Priority A: Sibling .lrc file indexed in SQLite (lrcUrl) or direct same-name .lrc probe
          val candidateLrcUrls = buildList {
            if (!item.lrcUrl.isNullOrBlank()) add(item.lrcUrl)
            if (item.source == MediaSource.WEBDAV && item.mediaUrl.contains('.')) {
              val fallbackSiblingUrl = item.mediaUrl.substringBeforeLast('.') + ".lrc"
              if (fallbackSiblingUrl != item.lrcUrl) add(fallbackSiblingUrl)
            }
          }

          for (candidateUrl in candidateLrcUrls) {
            try {
              val requestBuilder = Request.Builder()
                .url(candidateUrl)
                .header("User-Agent", "Sonpick/2.0 (Android Automotive)")
              if (config != null && (config.username.isNotBlank() || config.password.isNotBlank())) {
                val creds = Credentials.basic(config.username.trim(), config.password, Charsets.UTF_8)
                requestBuilder.header("Authorization", creds)
              }
              lyricHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                if (response.isSuccessful) {
                  val rawBytes = response.body?.bytes() ?: ByteArray(0)
                  val bodyText = LrcParser.decodeLrcBytes(rawBytes)
                  val parsed = LrcParser.parse(bodyText)
                  if (parsed.isNotEmpty()) {
                    preloadEngine?.saveCachedLrc(item.id, bodyText)
                    return@withContext parsed
                  }
                }
              }
            } catch (_: Throwable) {
              // Try next candidate or embedded fallback
            }
          }

          // 3. Priority B: Pure-Kotlin Embedded Audio Lyrics (MP3 ID3v2 USLT/ULT, FLAC VORBIS_COMMENT LYRICS, M4A ©lyr)
          // 3a. Check local or offline-cached audio file first
          val localPath = item.localCachedPath?.takeIf { it.isNotBlank() }
            ?: preloadEngine?.getCachedFilePath(item.id)
            ?: item.mediaUrl.takeIf { !it.startsWith("http://", true) && !it.startsWith("https://", true) && !it.startsWith("content://", true) }
          if (!localPath.isNullOrBlank()) {
            val localFile = java.io.File(localPath.removePrefix("file://"))
            val embeddedText = LrcParser.extractEmbeddedLyricsFromFile(localFile)
            if (!embeddedText.isNullOrBlank()) {
              val parsed = LrcParser.parse(embeddedText)
              if (parsed.isNotEmpty()) {
                preloadEngine?.saveCachedLrc(item.id, embeddedText)
                return@withContext parsed
              }
            }
          }

          // 3b. Check remote WebDAV audio header via lightweight HTTP Range (first 256KB)
          if (item.source == MediaSource.WEBDAV &&
            (item.mediaUrl.startsWith("http://", true) || item.mediaUrl.startsWith("https://", true))
          ) {
            try {
              val rangeReq = Request.Builder()
                .url(item.mediaUrl)
                .header("User-Agent", "Sonpick/2.0 (Android Automotive)")
                .header("Range", "bytes=0-262143")
              if (config != null && (config.username.isNotBlank() || config.password.isNotBlank())) {
                val creds = Credentials.basic(config.username.trim(), config.password, Charsets.UTF_8)
                rangeReq.header("Authorization", creds)
              }
              lyricHttpClient.newCall(rangeReq.build()).execute().use { response ->
                if (response.isSuccessful || response.code == 206) {
                  val headerBytes = response.body?.bytes() ?: ByteArray(0)
                  val embeddedText = LrcParser.extractEmbeddedLyricsFromBytes(headerBytes)
                  if (!embeddedText.isNullOrBlank()) {
                    val parsed = LrcParser.parse(embeddedText)
                    if (parsed.isNotEmpty()) {
                      preloadEngine?.saveCachedLrc(item.id, embeddedText)
                      return@withContext parsed
                    }
                  }
                }
              }
            } catch (_: Throwable) {}
          }

          emptyList()
        }

        if (parsedLyrics.isNotEmpty()) {
          applyResolvedLyrics(item.id, parsedLyrics)
        }
      } catch (_: Throwable) {}
    }
  }

  private fun applyResolvedLyrics(trackId: String, parsedLyrics: List<com.example.model.LyricLine>) {
    _mediaList.value = _mediaList.value.map {
      if (it.id == trackId) it.copy(lyrics = parsedLyrics) else it
    }
    if (_currentMedia.value.id == trackId) {
      _currentMedia.value = _currentMedia.value.copy(lyrics = parsedLyrics)
    }
  }

  fun togglePlaybackMode() {
    _playbackMode.value = when (_playbackMode.value) {
      PlaybackMode.SEQUENCE -> PlaybackMode.REPEAT_ONE
      PlaybackMode.REPEAT_ONE -> PlaybackMode.SHUFFLE
      PlaybackMode.SHUFFLE -> PlaybackMode.SEQUENCE
    }
  }

  fun setVolume(vol: Float) {
    _volume.value = vol.coerceIn(0f, 1f)
    if (_volume.value > 0f && _isMuted.value) {
      _isMuted.value = false
    }
    playerEngine?.setVolume(if (_isMuted.value) 0f else _volume.value)
  }

  fun toggleMute() {
    _isMuted.value = !_isMuted.value
    playerEngine?.setVolume(if (_isMuted.value) 0f else _volume.value)
  }

  // Simulated automotive reverse gear mute
  fun toggleReverseGearMute() {
    _isReverseMuted.value = !_isReverseMuted.value
    playerEngine?.setReverseMuted(_isReverseMuted.value)
  }

  fun setEqualizerPreset(preset: EqualizerPreset) {
    _activeEqualizer.value = preset
    // 将预设参数应用到真实硬件 AudioEffect
    playerEngine?.applyEqualizerPreset(preset.bands, preset.bassBoost)
  }

  fun setSourceFilter(source: MediaSource?) {
    _sourceFilter.value = source
  }

  fun setViewMode(mode: ViewMode) {
    _currentViewMode.value = mode
    _showMusicLibrary.value = false
    _showPlaylistDrawer.value = false
  }

  fun togglePlaylistDrawer(show: Boolean? = null) {
    val next = show ?: !_showPlaylistDrawer.value
    _showPlaylistDrawer.value = next
    if (next) {
      _showMusicLibrary.value = false
    }
  }

  fun toggleMusicLibrary(show: Boolean? = null) {
    val next = show ?: !_showMusicLibrary.value
    _showMusicLibrary.value = next
    if (next) {
      _showPlaylistDrawer.value = false
    }
  }

  fun toggleWebDavSheet(show: Boolean? = null) {
    val next = show ?: !_showWebDavSheet.value
    _showWebDavSheet.value = next
    if (next) {
      _showMusicLibrary.value = false
    }
  }

  fun toggleEqualizerSheet(show: Boolean? = null) {
    _showEqualizerSheet.value = show ?: !_showEqualizerSheet.value
  }

  fun toggleCarHealthDialog(show: Boolean? = null) {
    _showCarHealthDialog.value = show ?: !_showCarHealthDialog.value
  }

  fun toggleWebDavConfigScreen(show: Boolean? = null) {
    _showWebDavConfigScreen.value = show ?: !_showWebDavConfigScreen.value
  }

  fun loadPersistedWebDavConfigs() {
    val repository = repo
    if (repository != null) {
      val configs = repository.getAllConfigs()
      _savedWebDavConfigs.value = configs
      _activeWebDavConfig.value = repository.getActiveConfig()
      syncServersFromConfigs(configs)
    } else {
      val configs = _savedWebDavConfigs.value
      _activeWebDavConfig.value = configs.firstOrNull { it.isDefault } ?: configs.firstOrNull()
      syncServersFromConfigs(configs)
    }
  }

  fun testWebDavConnectivity(url: String, username: String, password: String) {
    _webDavTestState.value = WebDavTestState.Testing
    viewModelScope.launch {
      val result = WebDavConnectivityVerifier.verifyConnectivity(url, username, password)
      if (result.isSuccess) {
        _webDavTestState.value = WebDavTestState.Success(result)
        // If this URL is already saved, update its test stats in repository with REAL measured latency
        val matched = _savedWebDavConfigs.value.find { it.url.trim() == url.trim() }
        if (matched != null) {
          repo?.updateTestResult(matched.id, result.latencyMs.toInt(), result.title, true)
          loadPersistedWebDavConfigs()
        }
        loadRemoteDirectory("/")
      } else {
        _webDavTestState.value = WebDavTestState.Error(result)
        val matched = _savedWebDavConfigs.value.find { it.url.trim() == url.trim() }
        if (matched != null) {
          repo?.updateTestResult(matched.id, result.latencyMs.toInt(), result.title, false)
          loadPersistedWebDavConfigs()
        }
      }
    }
  }

  fun resetWebDavTestState() {
    _webDavTestState.value = WebDavTestState.Idle
  }

  fun saveWebDavConfig(config: WebDavConfig) {
    val previousExisting = _savedWebDavConfigs.value.find { it.id == config.id }
    val connectionChanged = previousExisting != null && (
      previousExisting.url.trim() != config.url.trim() ||
        previousExisting.username.trim() != config.username.trim() ||
        previousExisting.password != config.password
      )

    val repository = repo
    if (repository != null) {
      repository.saveConfig(config)
    } else {
      val current = _savedWebDavConfigs.value.toMutableList()
      val existingIndex = current.indexOfFirst { it.id == config.id }
      if (existingIndex >= 0) {
        current[existingIndex] = config
      } else {
        current.add(0, config)
      }
      _savedWebDavConfigs.value = if (config.isDefault) {
        current.map { if (it.id == config.id) it.copy(isDefault = true) else it.copy(isDefault = false) }
      } else {
        current
      }
    }
    loadPersistedWebDavConfigs()
    if (config.isDefault || _activeWebDavConfig.value?.id == config.id) {
      loadRemoteDirectory("/")
      syncCloudMusicLibrary(fullRescan = connectionChanged)
    }
  }

  fun deleteWebDavConfig(id: String) {
    val repository = repo
    if (repository != null) {
      repository.deleteConfig(id)
    } else {
      _savedWebDavConfigs.value = _savedWebDavConfigs.value.filterNot { it.id == id }
    }
    cloudScanner?.clearCachedLibrary(id)
    preloadEngine?.refreshCacheMetrics()
    loadPersistedWebDavConfigs()
    val nextActive = _activeWebDavConfig.value
    if (nextActive == null) {
      _remoteDirectoryResult.value = null
      val remaining = _mediaList.value.filterNot { it.source == MediaSource.WEBDAV }
      _mediaList.value = remaining
      if (_currentMedia.value.source == MediaSource.WEBDAV) {
        playerEngine?.pause()
        _isPlaying.value = false
        _currentPositionSec.value = 0f
        _bufferedPositionSec.value = 0f
        _currentMedia.value = remaining.firstOrNull() ?: STANDBY_EMPTY_MEDIA
      }
    } else {
      syncCloudMusicLibrary(fullRescan = false)
    }
  }

  fun deleteWebDavServer(serverId: String) {
    deleteWebDavConfig(serverId)
  }

  fun clearAllWebDavServers() {
    repo?.clearAllConfigs()
    viewModelScope.launch {
      cloudScanner?.clearAllCachedLibraries()
      preloadEngine?.refreshCacheMetrics()
    }
    _savedWebDavConfigs.value = emptyList()
    loadPersistedWebDavConfigs()
    _remoteDirectoryResult.value = null
    _cloudScanProgress.value = CloudScanProgress()
    val remaining = _mediaList.value.filterNot { it.source == MediaSource.WEBDAV }
    _mediaList.value = remaining
    if (_currentMedia.value.source == MediaSource.WEBDAV) {
      playerEngine?.pause()
      _isPlaying.value = false
      _currentPositionSec.value = 0f
      _bufferedPositionSec.value = 0f
      _currentMedia.value = remaining.firstOrNull() ?: STANDBY_EMPTY_MEDIA
    }
  }

  fun setActiveWebDavConfig(id: String) {
    val repository = repo
    if (repository != null) {
      repository.setActiveConfig(id)
    } else {
      _savedWebDavConfigs.value = _savedWebDavConfigs.value.map {
        it.copy(isDefault = (it.id == id))
      }
    }
    loadPersistedWebDavConfigs()
    loadRemoteDirectory("/")
    syncCloudMusicLibrary(fullRescan = false)
  }

  private fun syncServersFromConfigs(configs: List<WebDavConfig>) {
    val activeId = _activeWebDavConfig.value?.id ?: configs.firstOrNull()?.id
    val cloudCount = _mediaList.value.count { it.source == MediaSource.WEBDAV }
    _webDavServers.value = configs.map { cfg ->
      WebDavServer(
        id = cfg.id,
        name = cfg.name,
        url = cfg.url,
        username = cfg.username,
        isConnected = cfg.lastTestedSuccess,
        latencyMs = cfg.lastTestedLatencyMs,
        cachedTracksCount = if (cfg.id == activeId) cloudCount else 0,
        prefetchBufferSeconds = cfg.prefetchBufferSeconds
      )
    }
  }

  fun addWebDavServer(name: String, url: String, user: String, pass: String = "") {
    val newConfig = WebDavConfig(
      id = "server_${System.currentTimeMillis()}",
      name = name.ifBlank { "我的 WebDAV" },
      url = url.trim(),
      username = user.trim(),
      password = pass,
      isAutoConnect = true,
      lastTestedLatencyMs = -1,
      lastTestedStatus = "待测试",
      lastTestedSuccess = false
    )
    saveWebDavConfig(newConfig)
    testWebDavConnectivity(url, user, pass)
  }

  fun updateWebDavServer(serverId: String, name: String, url: String, user: String, pass: String = "") {
    val existing = _savedWebDavConfigs.value.find { it.id == serverId } ?: repo?.getConfigById(serverId)
    val updatedConfig = WebDavConfig(
      id = serverId,
      name = name.trim().ifBlank { existing?.name ?: "我的 WebDAV" },
      url = url.trim(),
      username = user.trim(),
      password = pass,
      isAutoConnect = existing?.isAutoConnect ?: true,
      prefetchBufferSeconds = existing?.prefetchBufferSeconds ?: 15,
      lastTestedLatencyMs = existing?.lastTestedLatencyMs ?: -1,
      lastTestedStatus = existing?.lastTestedStatus ?: "已修改",
      lastTestedSuccess = existing?.lastTestedSuccess ?: false,
      lastConnectedTime = existing?.lastConnectedTime ?: 0L,
      isDefault = existing?.isDefault ?: (_activeWebDavConfig.value?.id == serverId)
    )
    saveWebDavConfig(updatedConfig)
    testWebDavConnectivity(url, user, pass)
  }

  fun toggleServerConnection(serverId: String) {
    val config = _savedWebDavConfigs.value.find { it.id == serverId } ?: repo?.getConfigById(serverId)
    if (config != null) {
      viewModelScope.launch {
        _isRemoteLoading.value = true
        val result = WebDavConnectivityVerifier.verifyConnectivity(
          config.url,
          config.username,
          config.password
        )
        repo?.updateTestResult(serverId, result.latencyMs.toInt(), result.title, result.isSuccess)
        loadPersistedWebDavConfigs()
        _isRemoteLoading.value = false
        if (result.isSuccess) {
          loadRemoteDirectory(currentRemotePath.value)
        }
      }
    }
  }

  fun toggleThemeDialog(show: Boolean? = null) {
    _showThemeDialog.value = show ?: !_showThemeDialog.value
  }

  fun selectThemePreset(preset: CarThemePreset) {
    coverThemeJob?.cancel()
    activeCoverPalette = null
    _isCoverThemeApplied.value = false
    _isAutoCoverThemeEnabled.value = false
    manualBaseTheme = preset
    _currentTheme.value = preset
    persistThemePreferences()
  }

  fun toggleLitePerformanceMode(enabled: Boolean? = null) {
    val target = enabled ?: !_isLitePerformanceMode.value
    _isLitePerformanceMode.value = target
    if (target) {
      libraryCoverPrefetchJob?.cancel()
    }
    try {
      progressPrefs?.edit()?.putBoolean("lite_performance_mode_enabled", target)?.apply()
    } catch (_: Throwable) {
    }
  }

  fun toggleAutoCoverTheme(enabled: Boolean? = null) {
    val target = enabled ?: !_isAutoCoverThemeEnabled.value
    _isAutoCoverThemeEnabled.value = target
    persistThemePreferences()
    if (target) {
      applyCoverThemeForCurrentTrack(immediate = true)
    } else {
      coverThemeJob?.cancel()
      activeCoverPalette = null
      _isCoverThemeApplied.value = false
      _currentTheme.value = manualBaseTheme
    }
  }

  fun toggleStealthNightMode() {
    val newStealth = !manualBaseTheme.isStealthNightMode
    manualBaseTheme = if (newStealth) {
      manualBaseTheme.copy(
        isStealthNightMode = true,
        background = androidx.compose.ui.graphics.Color(0xFF000000),
        surface = androidx.compose.ui.graphics.Color(0xFF0A0A0A),
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFF141414),
        border = androidx.compose.ui.graphics.Color(0xFF222222)
      )
    } else {
      // Find original preset or restore default surfaces
      val basePreset = CarThemePresets.presets.find { it.id == manualBaseTheme.id } ?: CarThemePresets.defaultPreset
      manualBaseTheme.copy(
        isStealthNightMode = false,
        background = basePreset.background,
        surface = basePreset.surface,
        surfaceVariant = basePreset.surfaceVariant,
        border = basePreset.border
      )
    }

    val palette = activeCoverPalette
    _currentTheme.value = if (_isAutoCoverThemeEnabled.value && palette != null) {
      CoverThemeExtractor.buildAutomotiveTheme(manualBaseTheme, palette)
    } else {
      manualBaseTheme
    }
    persistThemePreferences()
  }

  fun setCustomAccent(accent: CarAccentColor) {
    coverThemeJob?.cancel()
    activeCoverPalette = null
    _isCoverThemeApplied.value = false
    _isAutoCoverThemeEnabled.value = false
    manualBaseTheme = manualBaseTheme.copy(
      primary = accent.color,
      primaryGlow = accent.glow
    )
    _currentTheme.value = manualBaseTheme
    persistThemePreferences()
  }

  fun resetToDefaultTheme() {
    coverThemeJob?.cancel()
    activeCoverPalette = null
    _isCoverThemeApplied.value = false
    _isAutoCoverThemeEnabled.value = false
    manualBaseTheme = CarThemePresets.defaultPreset
    _currentTheme.value = CarThemePresets.defaultPreset
    persistThemePreferences()
  }

  private fun observeCurrentCoverForTheme() {
    coverThemeObserverJob?.cancel()
    coverThemeObserverJob = viewModelScope.launch {
      _currentMedia
        .map { Triple(it.id, it.coverUrl, it.isVideo) }
        .distinctUntilChanged()
        .collect {
          if (_isAutoCoverThemeEnabled.value) {
            applyCoverThemeForCurrentTrack(immediate = false)
          }
        }
    }
  }

  private fun applyCoverThemeForCurrentTrack(immediate: Boolean = false) {
    coverThemeJob?.cancel()
    if (!_isAutoCoverThemeEnabled.value) return

    val media = _currentMedia.value
    val coverUrl = media.coverUrl
    if (media.id.isBlank() || media.isVideo || coverUrl.isNullOrBlank()) {
      activeCoverPalette = null
      _isCoverThemeApplied.value = false
      _currentTheme.value = manualBaseTheme
      return
    }

    // Fast path: 0ms hit from in-memory LRU cache (avoids coroutine & debounce overhead on repeat plays)
    val (cacheHit, cachedPalette) = CoverThemeExtractor.getCachedPalette(coverUrl)
    if (cacheHit) {
      if (cachedPalette != null) {
        activeCoverPalette = cachedPalette
        _isCoverThemeApplied.value = true
        _currentTheme.value = CoverThemeExtractor.buildAutomotiveTheme(manualBaseTheme, cachedPalette)
      } else {
        activeCoverPalette = null
        _isCoverThemeApplied.value = false
        _currentTheme.value = manualBaseTheme
      }
      return
    }

    // Remote http(s) covers will emit again once AudioCoverExtractor caches them locally
    if (coverUrl.startsWith("http://", ignoreCase = true) || coverUrl.startsWith("https://", ignoreCase = true)) {
      activeCoverPalette = null
      _isCoverThemeApplied.value = false
      _currentTheme.value = manualBaseTheme
      return
    }

    val expectedTrackId = media.id
    coverThemeJob = viewModelScope.launch {
      if (!immediate) {
        // Debounce prevents redundant thumbnail decodes when rapidly skipping tracks on low-end head units
        delay(if (_isLitePerformanceMode.value) 150L else 60L)
      }
      val extracted = withContext(Dispatchers.Default) {
        val ctx = try {
          CarApplication.safeContext ?: CarApplication.instance
        } catch (_: Throwable) {
          null
        }
        CoverThemeExtractor.extractFromCoverSource(ctx, coverUrl)
      }
      if (!_isAutoCoverThemeEnabled.value || _currentMedia.value.id != expectedTrackId) return@launch

      if (extracted != null) {
        activeCoverPalette = extracted
        _isCoverThemeApplied.value = true
        _currentTheme.value = CoverThemeExtractor.buildAutomotiveTheme(manualBaseTheme, extracted)
      } else {
        activeCoverPalette = null
        _isCoverThemeApplied.value = false
        _currentTheme.value = manualBaseTheme
      }
    }
  }

  private fun persistThemePreferences() {
    try {
      progressPrefs?.edit()?.apply {
        putString("theme_preset_id", manualBaseTheme.id)
        putBoolean("theme_stealth_night", manualBaseTheme.isStealthNightMode)
        putBoolean("theme_auto_cover_enabled", _isAutoCoverThemeEnabled.value)
        apply()
      }
    } catch (_: Throwable) {
    }
  }

  private fun restoreThemePreferences() {
    try {
      val prefs = progressPrefs ?: return
      val savedPresetId = prefs.getString("theme_preset_id", null)
      val savedStealth = prefs.getBoolean("theme_stealth_night", false)
      val savedAutoCover = prefs.getBoolean("theme_auto_cover_enabled", false)

      val base = CarThemePresets.presets.find { it.id == savedPresetId } ?: CarThemePresets.defaultPreset
      manualBaseTheme = if (savedStealth) {
        base.copy(
          isStealthNightMode = true,
          background = androidx.compose.ui.graphics.Color(0xFF000000),
          surface = androidx.compose.ui.graphics.Color(0xFF0A0A0A),
          surfaceVariant = androidx.compose.ui.graphics.Color(0xFF141414),
          border = androidx.compose.ui.graphics.Color(0xFF222222)
        )
      } else {
        base
      }
      _currentTheme.value = manualBaseTheme
      _isAutoCoverThemeEnabled.value = savedAutoCover
      if (prefs.contains("lite_performance_mode_enabled")) {
        _isLitePerformanceMode.value = prefs.getBoolean("lite_performance_mode_enabled", deviceProfile.isLegacyRecommended)
      } else {
        _isLitePerformanceMode.value = deviceProfile.isLegacyRecommended
      }
    } catch (_: Throwable) {
    }
  }

  private fun observeActiveServerDatabase(serverId: String) {
    val scanner = cloudScanner ?: return
    cloudDbObserveJob?.cancel()
    cloudDbObserveJob = viewModelScope.launch {
      try {
        scanner.observeCachedLibrary(serverId).collect { dbItems ->
          if (dbItems.isNotEmpty() || _cloudScanProgress.value.deletedCount > 0) {
            replaceReconciledCloudMedia(dbItems)
          }
        }
      } catch (_: Throwable) {
        // Guard database Flow observation against unexpected SQLite errors
      }
    }
  }

  fun syncCloudMusicLibrary(fullRescan: Boolean = false) {
    val active = _activeWebDavConfig.value ?: _savedWebDavConfigs.value.firstOrNull() ?: return
    val scanner = cloudScanner ?: return
    observeActiveServerDatabase(active.id)

    cloudScanJob?.cancel()
    cloudScanJob = viewModelScope.launch {
      try {
        // 1. Instant recovery: load cached library from SQLite for immediate offline / zero-lag access
        if (!fullRescan) {
          val cached = withContext(Dispatchers.IO) {
            scanner.loadCachedLibrary(active.id)
          }
          if (cached.isNotEmpty()) {
            replaceReconciledCloudMedia(cached)
          }
        }

        // 2. Multi-threaded incremental traversal + 3-way SQLite diff reconciliation (Insert / Update / Delete)
        val scanConcurrency = if (_isLitePerformanceMode.value) 2 else 4
        val reconciledItems = scanner.scanRecursive(
          serverUrl = active.url,
          rootPath = "/",
          username = active.username,
          password = active.password,
          serverId = active.id,
          concurrency = scanConcurrency
        ) { newBatch, progress ->
          _cloudScanProgress.value = progress
          if (newBatch.isNotEmpty()) {
            integrateDiscoveredCloudMedia(newBatch)
          }
        }

        preloadEngine?.refreshCacheMetrics()
        if (reconciledItems.isNotEmpty() || _cloudScanProgress.value.deletedCount > 0) {
          replaceReconciledCloudMedia(reconciledItems)
        }
      } catch (_: Throwable) {
        // Guard cloud scan coroutine against unexpected network or SQLite exceptions
      }
    }
  }

  private fun enrichItemWithLocalCache(item: MediaItem): MediaItem {
    val cachedPath = item.localCachedPath?.takeIf { it.isNotBlank() } ?: preloadEngine?.getCachedFilePath(item.id)
    val cachedCover = preloadEngine?.getCachedCoverPath(item.id) ?: item.coverUrl
    val sizeBytes = if (cachedPath != null) {
      if (item.cachedFileSizeBytes > 0L) item.cachedFileSizeBytes else try {
        java.io.File(cachedPath).length()
      } catch (_: Exception) {
        0L
      }
    } else {
      0L
    }
    return if (cachedPath != item.localCachedPath || cachedCover != item.coverUrl || sizeBytes != item.cachedFileSizeBytes) {
      item.copy(
        localCachedPath = cachedPath,
        cachedFileSizeBytes = sizeBytes,
        coverUrl = cachedCover
      )
    } else {
      item
    }
  }

  private fun replaceReconciledCloudMedia(reconciledCloudItems: List<MediaItem>) {
    val existingByUrl = _mediaList.value
      .filter { it.source == MediaSource.WEBDAV }
      .associateBy { it.mediaUrl }

    val mergedCloud = reconciledCloudItems.map { rawItem ->
      val item = enrichItemWithLocalCache(rawItem)
      val prev = existingByUrl[item.mediaUrl]
      if (prev != null && item.lyrics.isEmpty() && prev.lyrics.isNotEmpty()) {
        item.copy(lyrics = prev.lyrics)
      } else {
        item
      }
    }

    val nonCloud = _mediaList.value.filterNot { it.source == MediaSource.WEBDAV }
    val updated = nonCloud + mergedCloud
    _mediaList.value = updated

    val current = _currentMedia.value
    val activeCfg = _activeWebDavConfig.value ?: _savedWebDavConfigs.value.firstOrNull()
    if (current.id.isBlank() && updated.isNotEmpty()) {
      _currentMedia.value = updated[0]
      if (!updated[0].isVideo) {
        fetchAndCacheTrackCoverArt(updated[0], activeCfg)
        if (updated[0].lyrics.isEmpty()) {
          fetchWebDavLyrics(updated[0], activeCfg)
        }
      }
    } else if (current.source == MediaSource.WEBDAV) {
      val refreshedCurrent = mergedCloud.find { it.mediaUrl == current.mediaUrl || it.id == current.id }
      if (refreshedCurrent != null) {
        _currentMedia.value = refreshedCurrent
        if (!refreshedCurrent.isVideo) {
          fetchAndCacheTrackCoverArt(refreshedCurrent, activeCfg)
          if (refreshedCurrent.lyrics.isEmpty()) {
            fetchWebDavLyrics(refreshedCurrent, activeCfg)
          }
        }
      } else {
        playerEngine?.pause()
        _isPlaying.value = false
        _currentPositionSec.value = 0f
        _bufferedPositionSec.value = 0f
        _currentMedia.value = updated.firstOrNull() ?: STANDBY_EMPTY_MEDIA
      }
    }
    syncServersFromConfigs(_savedWebDavConfigs.value)
    prefetchMissingCloudCovers()
  }

  private fun integrateDiscoveredCloudMedia(newItems: List<MediaItem>) {
    if (newItems.isEmpty()) return
    val current = _mediaList.value.toMutableList()
    val indexByUrl = current.withIndex()
      .filter { it.value.source == MediaSource.WEBDAV && it.value.mediaUrl.isNotBlank() }
      .associate { it.value.mediaUrl to it.index }
      .toMutableMap()

    var changed = false
    for (rawIncoming in newItems) {
      val incoming = enrichItemWithLocalCache(rawIncoming)
      val existingIdx = indexByUrl[incoming.mediaUrl]
      if (existingIdx != null) {
        val prev = current[existingIdx]
        val merged = incoming.copy(
          durationSec = if (incoming.durationSec > 0) incoming.durationSec else prev.durationSec,
          lyrics = if (incoming.lyrics.isNotEmpty()) incoming.lyrics else prev.lyrics,
          coverUrl = incoming.coverUrl ?: prev.coverUrl,
          localCachedPath = incoming.localCachedPath ?: prev.localCachedPath,
          cachedFileSizeBytes = if (incoming.cachedFileSizeBytes > 0L) incoming.cachedFileSizeBytes else prev.cachedFileSizeBytes
        )
        if (prev != merged) {
          current[existingIdx] = merged
          changed = true
          if (_currentMedia.value.id == prev.id || _currentMedia.value.mediaUrl == prev.mediaUrl) {
            _currentMedia.value = merged
          }
        }
      } else {
        indexByUrl[incoming.mediaUrl] = current.size
        current.add(incoming)
        changed = true
      }
    }

    if (changed) {
      _mediaList.value = current
      val activeCfg = _activeWebDavConfig.value ?: _savedWebDavConfigs.value.firstOrNull()
      if (_currentMedia.value.id.isBlank() && current.isNotEmpty()) {
        _currentMedia.value = current[0]
        if (!current[0].isVideo) {
          fetchAndCacheTrackCoverArt(current[0], activeCfg)
          if (current[0].lyrics.isEmpty()) {
            fetchWebDavLyrics(current[0], activeCfg)
          }
        }
      } else if (_currentMedia.value.id.isNotBlank() && _currentMedia.value.lyrics.isEmpty() && !_currentMedia.value.isVideo) {
        fetchWebDavLyrics(_currentMedia.value, activeCfg)
      }
      syncServersFromConfigs(_savedWebDavConfigs.value)
      prefetchMissingCloudCovers()
    }
  }

  fun loadRemoteDirectory(path: String? = null) {
    val targetPath = path ?: _currentRemotePath.value.ifBlank { "/" }
    _currentRemotePath.value = targetPath
    _isRemoteLoading.value = true

    val active = _activeWebDavConfig.value ?: _savedWebDavConfigs.value.firstOrNull()
    if (active == null) {
      _remoteDirectoryResult.value = null
      _isRemoteLoading.value = false
      return
    }

    viewModelScope.launch {
      try {
        val result = WebDavDirectoryService.listDirectory(active.url, targetPath, active.username, active.password)
        _remoteDirectoryResult.value = result
      } catch (_: Throwable) {
        // Ignore directory listing error
      } finally {
        _isRemoteLoading.value = false
      }
    }
  }

  fun navigateToRemoteFolder(folder: WebDavResource) {
    if (!folder.isDirectory) return
    val folderPath = if (folder.path.startsWith("http://") || folder.path.startsWith("https://")) {
      try {
        java.net.URI(folder.path).path
      } catch (_: Exception) {
        folder.path
      }
    } else {
      folder.path
    }
    loadRemoteDirectory(folderPath)
  }

  fun navigateUpRemoteFolder() {
    val current = _currentRemotePath.value.trimEnd('/')
    val lastSlash = current.lastIndexOf('/')
    val parent = if (lastSlash > 0) current.substring(0, lastSlash) else "/"
    loadRemoteDirectory(parent)
  }

  fun setRemoteFilter(filter: RemoteMediaFilter) {
    _remoteFilter.value = filter
  }

  fun playRemoteResource(resource: WebDavResource) {
    val active = _activeWebDavConfig.value ?: _savedWebDavConfigs.value.firstOrNull() ?: return
    val serverUrl = active.url
    val serverName = active.name.ifBlank { "私有云" }
    val siblings = _remoteDirectoryResult.value?.resources ?: emptyList()
    val mediaItem = enrichItemWithLocalCache(
      WebDavEngine.toMediaItem(resource, serverUrl, serverName, siblings)
    )

    val current = _mediaList.value.toMutableList()
    if (current.none { it.id == mediaItem.id }) {
      current.add(0, mediaItem)
    }
    _mediaList.value = current
    selectMedia(mediaItem)
  }

  fun addAllRemoteMediaToPlaylist(resources: List<WebDavResource>) {
    val active = _activeWebDavConfig.value ?: _savedWebDavConfigs.value.firstOrNull() ?: return
    val serverUrl = active.url
    val serverName = active.name.ifBlank { "私有云" }
    val items = resources.filter { it.isAudio || it.isVideo }.map {
      WebDavEngine.toMediaItem(it, serverUrl, serverName, resources)
    }
    integrateDiscoveredCloudMedia(items)
  }

  fun getFilteredMediaList(): List<MediaItem> {
    val filter = _sourceFilter.value ?: return _mediaList.value
    return _mediaList.value.filter { it.source == filter }
  }

  /**
   * Returns the active playback queue: dedicated Album/Artist queue when active,
   * overlaid with live metadata (favorites/cache/covers) from mediaList,
   * or falls back to the source-filtered global library list.
   */
  fun getActivePlaybackQueue(): List<MediaItem> {
    val ctx = _activeQueueContext.value
    if (ctx != null && ctx.tracks.isNotEmpty()) {
      val latestById = _mediaList.value.associateBy { it.id }
      return ctx.tracks.map { queued -> latestById[queued.id] ?: queued }
    }
    return getFilteredMediaList()
  }

  // ===========================
  // 收藏功能
  // ===========================

  /** 从数据库加载收藏 ID 集合 */
  private fun loadFavoriteIds() {
    viewModelScope.launch(Dispatchers.IO) {
      try {
        val ids = database?.favoriteTrackDao()?.getAllFavoriteIdsBlocking() ?: emptyList()
        _favoriteIds.value = ids.toSet()
      } catch (_: Throwable) {}
    }
  }

  /** 切换曲目收藏状态 */
  fun toggleFavorite(trackId: String) {
    if (trackId.isBlank()) return
    viewModelScope.launch {
      try {
        val dao = database?.favoriteTrackDao() ?: return@launch
        val currentFavs = _favoriteIds.value.toMutableSet()
        if (currentFavs.contains(trackId)) {
          withContext(Dispatchers.IO) { dao.removeFavorite(trackId) }
          currentFavs.remove(trackId)
        } else {
          withContext(Dispatchers.IO) { dao.addFavorite(FavoriteTrackEntity(trackId)) }
          currentFavs.add(trackId)
        }
        _favoriteIds.value = currentFavs
        // 更新 mediaList 和 currentMedia 的 isFavorite 标记
        _mediaList.value = _mediaList.value.map {
          if (it.id == trackId) it.copy(isFavorite = currentFavs.contains(trackId)) else it
        }
        if (_currentMedia.value.id == trackId) {
          _currentMedia.value = _currentMedia.value.copy(isFavorite = currentFavs.contains(trackId))
        }
      } catch (_: Throwable) {}
    }
  }

  // ===========================
  // 睡眠定时功能
  // ===========================

  fun toggleSleepTimerDialog(show: Boolean? = null) {
    _showSleepTimerDialog.value = show ?: !_showSleepTimerDialog.value
  }

  /** 设置睡眠定时（分钟） */
  fun startSleepTimer(minutes: Int) {
    if (minutes <= 0) return
    cancelSleepTimer()
    _isSleepTimerActive.value = true
    _sleepTimerRemainingMin.value = minutes
    _showSleepTimerDialog.value = false

    sleepTimerJob = viewModelScope.launch {
      var remainingSec = minutes * 60
      while (remainingSec > 0 && isActive) {
        delay(1000)
        remainingSec--
        _sleepTimerRemainingMin.value = (remainingSec + 59) / 60 // 向上取整

        // 最后 30 秒淡出音量
        if (remainingSec <= 30 && remainingSec > 0) {
          val fadeVolume = _volume.value * (remainingSec / 30f)
          playerEngine?.setVolume(fadeVolume.coerceIn(0f, 1f))
        }
      }
      // 定时到达：暂停播放并恢复音量
      if (isActive) {
        if (_isPlaying.value) {
          _isPlaying.value = false
          playerEngine?.pause()
          syncMediaSessionState()
        }
        playerEngine?.setVolume(_volume.value)
        _isSleepTimerActive.value = false
        _sleepTimerRemainingMin.value = 0
      }
    }
  }

  /** 取消睡眠定时 */
  fun cancelSleepTimer() {
    sleepTimerJob?.cancel()
    sleepTimerJob = null
    _isSleepTimerActive.value = false
    _sleepTimerRemainingMin.value = 0
    // 恢复正常音量
    playerEngine?.setVolume(if (_isMuted.value) 0f else _volume.value)
  }

  // ===========================
  // 歌词偏移功能
  // ===========================

  /** 调整歌词偏移（正值延后、负值提前），每次 ±500ms */
  fun adjustLyricOffset(deltaMs: Long) {
    _lyricOffsetMs.value = (_lyricOffsetMs.value + deltaMs).coerceIn(-10000L, 10000L)
  }

  /** 重置歌词偏移 */
  fun resetLyricOffset() {
    _lyricOffsetMs.value = 0L
  }

  // ===========================
  // 播放进度持久化
  // ===========================

  /** 保存当前播放进度到 SharedPreferences */
  private fun persistPlaybackProgress(trackId: String, positionSec: Float) {
    try {
      progressPrefs?.edit()?.apply {
        putString("last_track_id", trackId)
        putFloat("last_position_sec", positionSec)
        putLong("last_saved_at", System.currentTimeMillis())
        apply()
      }
    } catch (_: Throwable) {}
  }

  /** 恢复上次播放进度 */
  private fun restorePlaybackProgress() {
    try {
      val prefs = progressPrefs ?: return
      val trackId = prefs.getString("last_track_id", null) ?: return
      val position = prefs.getFloat("last_position_sec", 0f)
      if (trackId.isNotBlank() && position > 0f) {
        // 在媒体列表加载后恢复播放位置（延迟执行）
        viewModelScope.launch {
          delay(2000) // 等待媒体列表加载
          val media = _mediaList.value.find { it.id == trackId }
          if (media != null && _currentMedia.value.id.isBlank()) {
            _currentMedia.value = media
            _currentPositionSec.value = position
          }
        }
      }
    } catch (_: Throwable) {}
  }

  // ===========================
  // 播放历史记录
  // ===========================

  /** 记录播放历史到数据库 */
  private fun recordPlayHistory(item: MediaItem) {
    if (item.id.isBlank()) return
    viewModelScope.launch(Dispatchers.IO) {
      try {
        val dao = database?.playHistoryDao() ?: return@launch
        val existing = dao.getByTrackId(item.id)
        val newCount = (existing?.playCount ?: 0) + 1
        dao.upsert(PlayHistoryEntity(
          trackId = item.id,
          title = item.title,
          artist = item.artist,
          playCount = newCount,
          lastPlayedAt = System.currentTimeMillis()
        ))
      } catch (_: Throwable) {}
    }
  }

  // ===========================
  // 系统健康监控集成
  // ===========================

  /** 启动真实系统健康监控 */
  private fun startHealthMonitor() {
    healthMonitorJob = viewModelScope.launch {
      try {
        val ctx = CarApplication.safeContext ?: CarApplication.instance
        CarSystemHealthMonitor.startMonitoring(ctx)
        // 订阅真实健康数据
        CarSystemHealthMonitor.health.collect { health ->
          _carHealth.value = health
        }
      } catch (_: Throwable) {}
    }
  }

  // ===========================
  // GPS 车速监控集成
  // ===========================

  /** 启动真实 GPS 速度监听 */
  private fun startSpeedMonitor() {
    speedMonitorJob = viewModelScope.launch {
      try {
        val ctx = CarApplication.safeContext ?: CarApplication.instance
        if (CarSpeedProvider.hasLocationPermission(ctx)) {
          withContext(Dispatchers.Main) {
            CarSpeedProvider.startListening(ctx)
          }
          // 订阅真实 GPS 速度
          CarSpeedProvider.speedKmh.collect { speed ->
            _simulatedSpeedKmh.value = speed
          }
        }
      } catch (_: Throwable) {}
    }
  }

  // ===========================
  // 均衡器预设初始化
  // ===========================

  /** 初始化均衡器预设存储 */
  private fun initEqualizerPresetRepo() {
    try {
      val ctx = CarApplication.safeContext ?: CarApplication.instance
      EqualizerPresetRepository.init(ctx)
    } catch (_: Throwable) {}
  }

  override fun onCleared() {
    CarPlaybackSessionBridge.unregisterDelegate(playbackCommandDelegate)
    if (!_isPlaying.value) {
      CarPlaybackSessionBridge.stopPlaybackService(CarApplication.safeContext)
    }
    // 保存最终播放进度
    persistPlaybackProgress(_currentMedia.value.id, _currentPositionSec.value)
    // 停止监控
    CarSystemHealthMonitor.stopMonitoring()
    CarSpeedProvider.stopListening()
    cancelSleepTimer()
    playbackJob?.cancel()
    lyricFetchJob?.cancel()
    coverFetchJob?.cancel()
    libraryCoverPrefetchJob?.cancel()
    cloudScanJob?.cancel()
    cloudDbObserveJob?.cancel()
    coverThemeJob?.cancel()
    coverThemeObserverJob?.cancel()
    healthMonitorJob?.cancel()
    speedMonitorJob?.cancel()
    super.onCleared()
  }
}
