package com.liuyuanjun.sonpick.viewmodel

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.liuyuanjun.sonpick.CarApplication
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.util.AppLanguage
import com.liuyuanjun.sonpick.util.AppLocaleManager
import com.liuyuanjun.sonpick.util.CarStrings
import com.liuyuanjun.sonpick.data.CarAppBackupPayload
import com.liuyuanjun.sonpick.data.CarBackupManager
import com.liuyuanjun.sonpick.data.CustomPlaylistBackup
import com.liuyuanjun.sonpick.data.EqualizerPresetRepository
import com.liuyuanjun.sonpick.data.WebDavConfigRepository
import com.liuyuanjun.sonpick.data.db.CarMusicDatabase
import com.liuyuanjun.sonpick.data.db.CustomPlaylistEntity
import com.liuyuanjun.sonpick.data.db.CustomPlaylistTrackEntity
import com.liuyuanjun.sonpick.data.db.FavoriteTrackEntity
import com.liuyuanjun.sonpick.data.db.PlayHistoryEntity
import com.liuyuanjun.sonpick.engine.AudioDspHardwareStatus
import com.liuyuanjun.sonpick.engine.CarDrivingTelemetry
import com.liuyuanjun.sonpick.engine.CarGaplessPreloadEngine
import com.liuyuanjun.sonpick.engine.CarMediaPlayerEngine
import com.liuyuanjun.sonpick.engine.CarSpeedProvider
import com.liuyuanjun.sonpick.engine.CarSystemHealthMonitor
import com.liuyuanjun.sonpick.engine.GalaSensitivity
import com.liuyuanjun.sonpick.engine.PreloadStatus
import com.liuyuanjun.sonpick.engine.ReplayGainParser
import com.liuyuanjun.sonpick.engine.SpeedVolumeCompensator
import com.liuyuanjun.sonpick.model.BatchDownloadProgress
import com.liuyuanjun.sonpick.model.CarSystemHealth
import com.liuyuanjun.sonpick.model.CustomPlaylistModel
import com.liuyuanjun.sonpick.model.EqualizerPreset
import com.liuyuanjun.sonpick.model.LibraryQueueType
import com.liuyuanjun.sonpick.model.LyricFontSize
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.model.PlaybackMode
import com.liuyuanjun.sonpick.model.PlaybackQueueContext
import com.liuyuanjun.sonpick.model.STANDBY_EMPTY_MEDIA
import com.liuyuanjun.sonpick.model.WebDavConfig
import com.liuyuanjun.sonpick.model.WebDavConnectivityResult
import com.liuyuanjun.sonpick.model.WebDavServer
import com.liuyuanjun.sonpick.scanner.CloudScanProgress
import com.liuyuanjun.sonpick.scanner.LocalMediaScanner
import com.liuyuanjun.sonpick.scanner.WebDavRecursiveScanner
import com.liuyuanjun.sonpick.service.CarPlaybackSessionBridge
import com.liuyuanjun.sonpick.service.PlaybackCommandDelegate
import com.liuyuanjun.sonpick.service.PlaybackSessionState
import com.liuyuanjun.sonpick.ui.theme.CarAccentColor
import com.liuyuanjun.sonpick.ui.theme.CarThemePreset
import com.liuyuanjun.sonpick.webdav.WebDavConnectivityVerifier
import com.liuyuanjun.sonpick.webdav.WebDavDirectoryResult
import com.liuyuanjun.sonpick.webdav.WebDavDirectoryService
import com.liuyuanjun.sonpick.webdav.WebDavEngine
import com.liuyuanjun.sonpick.webdav.WebDavResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.net.URI
import kotlin.math.min
import kotlin.random.Random

enum class ViewMode {
  MUSIC,
  VIDEO,
  HUD_DRIVING
}

enum class SettingsTab(
  @StringRes val labelRes: Int,
  @StringRes val subtitleRes: Int,
  private val fallbackLabel: String,
  private val fallbackSubtitle: String
) {
  EQUALIZER(R.string.settings_tab_audio, R.string.settings_tab_audio_subtitle, "Audio", "5-band hardware EQ & soundstage presets"),
  THEME(R.string.settings_tab_theme, R.string.settings_tab_theme_subtitle, "Theme", "Anti-glare optics, cover ambience & palettes"),
  PERFORMANCE(R.string.settings_tab_system, R.string.settings_tab_system_subtitle, "System", "Gapless preload, offline cache & legacy Lite mode"),
  DRIVING_TIMER(R.string.settings_tab_driving, R.string.settings_tab_driving_subtitle, "Driving", "Sleep fade-out & reverse gear auto-mute");

  val label: String get() = CarStrings.get(labelRes, fallbackLabel)
  val subtitle: String get() = CarStrings.get(subtitleRes, fallbackSubtitle)
}

enum class RemoteMediaFilter(
  @StringRes val labelRes: Int,
  private val fallbackLabel: String
) {
  ALL(R.string.cloud_filter_all, "All"),
  AUDIO(R.string.cloud_filter_audio, "Audio"),
  VIDEO(R.string.cloud_filter_video, "Video"),
  FOLDER(R.string.cloud_filter_folders, "Folders");

  val label: String get() = CarStrings.get(labelRes, fallbackLabel)
}

sealed class WebDavTestState {
  object Idle : WebDavTestState()
  object Testing : WebDavTestState()
  data class Success(val result: WebDavConnectivityResult) : WebDavTestState()
  data class Error(val result: WebDavConnectivityResult) : WebDavTestState()
}

data class AdjacentTrackPreview(
  val previous: MediaItem? = null,
  val next: MediaItem? = null
)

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

  private val _volume = MutableStateFlow(1.0f)
  val volume: StateFlow<Float> = _volume.asStateFlow()

  private val _isMuted = MutableStateFlow(false)
  val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

  private val _isReverseMuted = MutableStateFlow(false)
  val isReverseMuted: StateFlow<Boolean> = _isReverseMuted.asStateFlow()

  private val _activeEqualizer = MutableStateFlow(EqualizerPresetRepository.builtInPresets[0])
  val activeEqualizer: StateFlow<EqualizerPreset> = _activeEqualizer.asStateFlow()

  private val _customEqPresets = MutableStateFlow<List<EqualizerPreset>>(emptyList())
  val customEqPresets: StateFlow<List<EqualizerPreset>> = _customEqPresets.asStateFlow()

  private val _isEqEnabled = MutableStateFlow(true)
  val isEqEnabled: StateFlow<Boolean> = _isEqEnabled.asStateFlow()

  private val _isAntiClippingEnabled = MutableStateFlow(true)
  val isAntiClippingEnabled: StateFlow<Boolean> = _isAntiClippingEnabled.asStateFlow()

  private val _audioDspStatus = MutableStateFlow(AudioDspHardwareStatus())
  val audioDspStatus: StateFlow<AudioDspHardwareStatus> = _audioDspStatus.asStateFlow()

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

  private val _announcedCloudSyncEventId = MutableStateFlow(0L)
  val announcedCloudSyncEventId: StateFlow<Long> = _announcedCloudSyncEventId.asStateFlow()

  fun markCloudSyncToastConsumed(eventId: Long) {
    if (eventId > 0L && _announcedCloudSyncEventId.value != eventId) {
      _announcedCloudSyncEventId.value = eventId
    }
  }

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

  private val _showSettingsCenter = MutableStateFlow(false)
  val showSettingsCenter: StateFlow<Boolean> = _showSettingsCenter.asStateFlow()

  private val _activeSettingsTab = MutableStateFlow(SettingsTab.EQUALIZER)
  val activeSettingsTab: StateFlow<SettingsTab> = _activeSettingsTab.asStateFlow()

  private val _showEqualizerSheet = MutableStateFlow(false)
  val showEqualizerSheet: StateFlow<Boolean> = _showEqualizerSheet.asStateFlow()

  private val _showCarHealthDialog = MutableStateFlow(false)
  val showCarHealthDialog: StateFlow<Boolean> = _showCarHealthDialog.asStateFlow()

  private val _showThemeDialog = MutableStateFlow(false)
  val showThemeDialog: StateFlow<Boolean> = _showThemeDialog.asStateFlow()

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

  private val _simulatedSpeedKmh = MutableStateFlow(0)
  val simulatedSpeedKmh: StateFlow<Int> = _simulatedSpeedKmh.asStateFlow()

  private val _drivingTelemetry = MutableStateFlow(CarDrivingTelemetry())
  val drivingTelemetry: StateFlow<CarDrivingTelemetry> = _drivingTelemetry.asStateFlow()

  // === P0: 车载驾驶自动化偏好 ===
  private val _isAutoResumeOnStartEnabled = MutableStateFlow(true)
  val isAutoResumeOnStartEnabled: StateFlow<Boolean> = _isAutoResumeOnStartEnabled.asStateFlow()

  private val _isKeepScreenOnEnabled = MutableStateFlow(true)
  val isKeepScreenOnEnabled: StateFlow<Boolean> = _isKeepScreenOnEnabled.asStateFlow()

  private val _isAutoHideControlsBarEnabled = MutableStateFlow(false)
  val isAutoHideControlsBarEnabled: StateFlow<Boolean> = _isAutoHideControlsBarEnabled.asStateFlow()

  private val _usbStatusBanner = MutableStateFlow<String?>(null)
  val usbStatusBanner: StateFlow<String?> = _usbStatusBanner.asStateFlow()

  // === P1: Hi-Fi 声学与随速音量补偿 (GALA) ===
  private val _isAudioFadeEnabled = MutableStateFlow(true)
  val isAudioFadeEnabled: StateFlow<Boolean> = _isAudioFadeEnabled.asStateFlow()

  private val _isReplayGainEnabled = MutableStateFlow(false)
  val isReplayGainEnabled: StateFlow<Boolean> = _isReplayGainEnabled.asStateFlow()

  private val _stereoBalance = MutableStateFlow(0f)
  val stereoBalance: StateFlow<Float> = _stereoBalance.asStateFlow()

  private val _galaSensitivity = MutableStateFlow(GalaSensitivity.OFF)
  val galaSensitivity: StateFlow<GalaSensitivity> = _galaSensitivity.asStateFlow()

  // === P2: 播放历史 / 自定义歌单 / 批量离线缓存 ===
  private val _recentHistory = MutableStateFlow<List<PlayHistoryEntity>>(emptyList())
  val recentHistory: StateFlow<List<PlayHistoryEntity>> = _recentHistory.asStateFlow()

  private val _mostPlayedHistory = MutableStateFlow<List<PlayHistoryEntity>>(emptyList())
  val mostPlayedHistory: StateFlow<List<PlayHistoryEntity>> = _mostPlayedHistory.asStateFlow()

  private val _customPlaylists = MutableStateFlow<List<CustomPlaylistModel>>(emptyList())
  val customPlaylists: StateFlow<List<CustomPlaylistModel>> = _customPlaylists.asStateFlow()

  private val _batchDownloadProgress = MutableStateFlow<BatchDownloadProgress?>(null)
  val batchDownloadProgress: StateFlow<BatchDownloadProgress?> = _batchDownloadProgress.asStateFlow()

  // === P3: 歌词字号调节与界面语言设置 ===
  private val _lyricFontSize = MutableStateFlow(LyricFontSize.MEDIUM)
  val lyricFontSize: StateFlow<LyricFontSize> = _lyricFontSize.asStateFlow()

  private val _appLanguage = MutableStateFlow(
    AppLocaleManager.loadLanguage(CarApplication.safeContext).also { CarStrings.setLanguage(it) }
  )
  val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

  // === 数据库懒初始化 ===
  private val database: CarMusicDatabase? by lazy {
    try {
      val ctx = CarApplication.safeContext ?: CarApplication.instance
      CarMusicDatabase.getInstance(ctx)
    } catch (_: Throwable) { null }
  }

  // === 播放进度与主题偏好持久化 ===
  private val progressPrefs: SharedPreferences? by lazy {
    try {
      val ctx = CarApplication.safeContext ?: CarApplication.instance
      ctx.getSharedPreferences("sonpick_playback_progress", Context.MODE_PRIVATE)
    } catch (_: Throwable) { null }
  }

  // === 拆分后的领域控制器 ===
  private val metadataResolver = TrackMetadataResolver(
    scope = viewModelScope,
    preloadEngineProvider = { preloadEngine },
    localScannerProvider = { localScanner },
    cloudScannerProvider = { cloudScanner }
  )

  private val themeController = CarThemeController(
    scope = viewModelScope,
    prefsProvider = { progressPrefs },
    onLiteModeEnabled = { metadataResolver.cancelPrefetch() }
  )

  val isLegacyHardwareDetected: Boolean
    get() = themeController.isLegacyHardwareDetected

  val currentTheme: StateFlow<CarThemePreset> = themeController.currentTheme
  val isLitePerformanceMode: StateFlow<Boolean> = themeController.isLitePerformanceMode
  val isAutoCoverThemeEnabled: StateFlow<Boolean> = themeController.isAutoCoverThemeEnabled
  val isCoverThemeApplied: StateFlow<Boolean> = themeController.isCoverThemeApplied
  val isAutoNightModeEnabled: StateFlow<Boolean> = themeController.isAutoNightModeEnabled
  val playerSkin: StateFlow<com.liuyuanjun.sonpick.ui.theme.PlayerSkin> = themeController.playerSkin
  val coverBackdrop: StateFlow<com.liuyuanjun.sonpick.ui.theme.CoverBackdropPalette?> = themeController.coverBackdrop

  private val _adjacentTracks = MutableStateFlow(AdjacentTrackPreview())
  val adjacentTracks: StateFlow<AdjacentTrackPreview> = _adjacentTracks.asStateFlow()

  private var pendingNextShuffleTrackId: String? = null
  private var adjacentObserveJob: Job? = null
  private var sleepTimerJob: Job? = null
  private var healthMonitorJob: Job? = null
  private var speedMonitorJob: Job? = null
  private var usbBannerClearJob: Job? = null
  private var batchDownloadJob: Job? = null
  private var historyObserveJobs = mutableListOf<Job>()
  private var playlistObserveJob: Job? = null
  private var engineObserveJobs = mutableListOf<Job>()
  private var cloudScanJob: Job? = null
  private var cloudDbObserveJob: Job? = null
  private var lastPersistedTenSecBucket: Int = -1
  @Volatile
  private var hasUserInitiatedPlayback: Boolean = false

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
      themeController.restorePreferences()
      themeController.observeCurrentMedia(_currentMedia)
      observeAdjacentTracksForPreload()
      restoreDrivingAndAudioPreferences()
      loadPersistedWebDavConfigs()
      loadFavoriteIds()
      observePlayHistoryAndPlaylists()
      initEqualizerPresetRepo()
      observePlayerEngineFlows()
      restorePlaybackProgress()
      startSpeedMonitorIfPermitted()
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
    } catch (_: Throwable) {
      // Guard ViewModel init against any unexpected device ROM / storage errors
    }
  }

  /**
   * Resolves the matching WebDAV server config for a given track URL (supports multi-server libraries).
   */
  fun resolveConfigForMedia(item: MediaItem): WebDavConfig? {
    if (item.source != MediaSource.WEBDAV) return null
    return TrackMetadataResolver.resolveConfigForUrl(
      targetUrl = item.mediaUrl,
      savedConfigs = _savedWebDavConfigs.value,
      activeConfig = _activeWebDavConfig.value
    )
  }

  /**
   * Subscribes directly to CarMediaPlayerEngine StateFlows instead of running a duplicate polling loop.
   */
  private fun observePlayerEngineFlows() {
    engineObserveJobs.forEach { it.cancel() }
    engineObserveJobs.clear()
    val engine = playerEngine ?: return

    engineObserveJobs += viewModelScope.launch {
      isLitePerformanceMode.collect { lite ->
        engine.setLitePerformanceMode(lite)
      }
    }

    // 1. Duration updates from hardware MediaPlayer (essential for WebDAV streams)
    engineObserveJobs += viewModelScope.launch {
      engine.durationSec.collect { engineDur ->
        val current = _currentMedia.value
        if (current.id.isNotBlank() && engineDur > 0 && current.durationSec != engineDur) {
          val updatedCurrent = current.copy(durationSec = engineDur)
          _currentMedia.value = updatedCurrent
          _mediaList.value = _mediaList.value.map { if (it.id == updatedCurrent.id) updatedCurrent else it }
          if (updatedCurrent.source == MediaSource.WEBDAV) {
            cloudScanner?.updateTrackDuration(updatedCurrent.id, engineDur)
          }
          syncMediaSessionState()
        }
      }
    }

    // 2. External play/pause state changes (e.g. AudioFocus transient loss & auto-resume)
    engineObserveJobs += viewModelScope.launch {
      engine.isPlaying.collect { enginePlaying ->
        val current = _currentMedia.value
        if (current.id.isNotBlank() && current.mediaUrl.isNotBlank() && _isPlaying.value != enginePlaying) {
          _isPlaying.value = enginePlaying
          syncMediaSessionState()
        }
      }
    }

    // 3. Buffered progress updates
    engineObserveJobs += viewModelScope.launch {
      engine.bufferedPositionSec.collect { buffered ->
        if (buffered > 0f) {
          _bufferedPositionSec.value = buffered
        }
      }
    }

    // 3b. Live hardware DSP AudioEffect capability telemetry
    engineObserveJobs += viewModelScope.launch {
      engine.dspHardwareStatus.collect { status ->
        _audioDspStatus.value = status
      }
    }

    // 4. Live playback position updates -> deduplicated 10s persistence + predictive gapless look-ahead
    engineObserveJobs += viewModelScope.launch {
      var lastPreloadTriggerKey = ""
      var lastGaplessBindKey = ""
      engine.currentPositionSec.collect { enginePos ->
        val current = _currentMedia.value
        if (current.id.isBlank() || !_isPlaying.value) return@collect

        _currentPositionSec.value = enginePos
        val effectiveDur = if (engine.durationSec.value > 0) engine.durationSec.value else current.durationSec
        if (effectiveDur > 0 && _bufferedPositionSec.value < enginePos) {
          _bufferedPositionSec.value = min(effectiveDur.toFloat(), enginePos)
        }

        // Persist playback progress at most once per 10-second bucket
        val tenSecBucket = (enginePos.toInt()) / 10
        if (enginePos >= 10f && tenSecBucket != lastPersistedTenSecBucket) {
          lastPersistedTenSecBucket = tenSecBucket
          persistPlaybackProgress(current.id, enginePos)
        }

        val duration = effectiveDur.toFloat()
        // In-Car Predictive Look-Ahead: Preload next song when remaining time <= 18s or progress >= 82%
        if (duration > 0f && (duration - enginePos <= 18f || enginePos / duration >= 0.82f)) {
          val upcoming = _adjacentTracks.value.next ?: getUpcomingNextTrack()
          if (upcoming != null && upcoming.id != current.id) {
            val readyPath = preloadEngine?.getIndexedCachePath(upcoming.id)
              ?: upcoming.localCachedPath
              ?: upcoming.mediaUrl.takeIf { !it.startsWith("http", ignoreCase = true) && !it.startsWith("content://", ignoreCase = true) }
            if (readyPath.isNullOrBlank()) {
              if (!isTrackPreloaded(upcoming.id) &&
                preloadEngine?.downloadingTrackId?.value != upcoming.id
              ) {
                val triggerKey = "${current.id}|${upcoming.id}"
                if (lastPreloadTriggerKey != triggerKey) {
                  lastPreloadTriggerKey = triggerKey
                  triggerGaplessPreloadForNextTrack()
                }
              }
            } else if (!upcoming.isVideo && _playbackMode.value != PlaybackMode.SHUFFLE) {
              // Only bind hardware audio gapless handoff for non-video, deterministic next tracks
              val bindKey = "${current.id}|${upcoming.id}|$readyPath"
              if (lastGaplessBindKey != bindKey) {
                lastGaplessBindKey = bindKey
                engine.prepareNextMedia(readyPath, upcoming.id)
              }
            }
          }
        }
      }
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
          title = media.title.ifBlank { CarStrings.get(R.string.app_name, "Sonpick") },
          artist = media.artist.ifBlank { CarStrings.get(R.string.service_notif_default_subtitle, "Lossless Automotive Audio") },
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
        _scanMessage.value = CarStrings.get(R.string.scanner_local_scanning, "Scanning local storage & USB drive…")
        val scanned = scanner.scanLocalAndUsbMedia()
        val favs = _favoriteIds.value
        val existingById = _mediaList.value.associateBy { it.id }
        val existingCloud = _mediaList.value.filter { it.source == MediaSource.WEBDAV }
        val reconciledLocal = scanned.map { item ->
          val prev = existingById[item.id]
          item.copy(
            isFavorite = favs.contains(item.id) || (prev?.isFavorite == true),
            lyrics = if (item.lyrics.isNotEmpty()) item.lyrics else prev?.lyrics.orEmpty(),
            coverUrl = item.coverUrl ?: prev?.coverUrl,
            replayGainDb = item.replayGainDb ?: prev?.replayGainDb
          )
        }
        val updated = reconciledLocal + existingCloud
        _mediaList.value = updated

        val current = _currentMedia.value
        if (current.id.isBlank() && updated.isNotEmpty()) {
          _currentMedia.value = updated[0]
        } else if (current.id.isNotBlank() && current.source != MediaSource.WEBDAV) {
          val refreshed = reconciledLocal.find { it.id == current.id }
          if (refreshed != null) {
            _currentMedia.value = refreshed
          } else {
            // Currently selected local/USB track was removed (e.g., USB drive ejected)
            if (_isPlaying.value) {
              _isPlaying.value = false
              playerEngine?.pause()
            }
            _currentPositionSec.value = 0f
            _bufferedPositionSec.value = 0f
            _currentMedia.value = updated.firstOrNull() ?: STANDBY_EMPTY_MEDIA
            syncMediaSessionState()
          }
        }

        _scanMessage.value = if (scanned.isNotEmpty()) {
          CarStrings.format(R.string.vm_usb_scan_done, "Local & USB scan finished: %d audio tracks", scanned.size)
        } else {
          CarStrings.get(R.string.scanner_local_done_empty, "Scan finished. No local or USB media files found")
        }
      } catch (_: Throwable) {
        _scanMessage.value = CarStrings.get(R.string.scanner_local_scan_complete, "Local media scan complete")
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

  private fun observeAdjacentTracksForPreload() {
    adjacentObserveJob?.cancel()
    adjacentObserveJob = viewModelScope.launch {
      kotlinx.coroutines.flow.combine(
        _currentMedia,
        _mediaList,
        _activeQueueContext,
        _playbackMode
      ) { _, _, _, _ -> Unit }
        .collect {
          refreshAdjacentTrackPreviews()
        }
    }
  }

  internal fun refreshAdjacentTrackPreviews() {
    val queue = getActivePlaybackQueue()
    val currentId = _currentMedia.value.id
    if (queue.isEmpty() || currentId.isBlank()) {
      pendingNextShuffleTrackId = null
      _adjacentTracks.value = AdjacentTrackPreview()
      return
    }

    val currentIndex = queue.indexOfFirst { it.id == currentId }
    val rawNext = resolveNextTrackInQueue(queue, currentIndex)
    val rawPrev = resolvePreviousTrackInQueue(queue, currentIndex)

    val enrichedNext = rawNext?.let { enrichTrackWithCachedCover(it) }
    val enrichedPrev = rawPrev?.let { enrichTrackWithCachedCover(it) }
    val preview = AdjacentTrackPreview(
      previous = enrichedPrev,
      next = enrichedNext
    )
    if (_adjacentTracks.value != preview) {
      _adjacentTracks.value = preview
    }

    // Proactively prefetch missing covers and initial audio head (256 KB) for upcoming tracks
    enrichedNext?.let { next ->
      if (next.id != currentId && next.source == MediaSource.WEBDAV && !next.isVideo) {
        requestTrackCoverIfMissing(next)
        if (!isLitePerformanceMode.value &&
          next.mediaUrl.startsWith("http", ignoreCase = true) &&
          preloadEngine?.getCachedFilePath(next.id).isNullOrBlank()
        ) {
          val matchedConfig = resolveConfigForMedia(next)
          playerEngine?.prefetchWebDavTrackHead(
            mediaUrl = next.mediaUrl,
            serverUsername = matchedConfig?.username,
            serverPassword = matchedConfig?.password,
            isLiteMode = false
          )
        }
      }
    }
    enrichedPrev?.let { prev ->
      if (prev.id != currentId && prev.id != enrichedNext?.id && prev.source == MediaSource.WEBDAV && !prev.isVideo) {
        requestTrackCoverIfMissing(prev)
      }
    }

    // Pre-warm CoverThemeExtractor spatial backdrop & palette cache so swipe transitions hit in 0ms
    if (!isLitePerformanceMode.value && playerSkin.value == com.liuyuanjun.sonpick.ui.theme.PlayerSkin.COVER_FLOW) {
      val coverUrlsToWarm = listOfNotNull(
        enrichedNext?.coverUrl,
        enrichedPrev?.coverUrl
      )
      if (coverUrlsToWarm.isNotEmpty()) {
        themeController.prewarmCoverBackdrops(coverUrlsToWarm)
      }
    }
  }

  private fun enrichTrackWithCachedCover(item: MediaItem): MediaItem {
    val cachedCover = preloadEngine?.getCachedCoverPath(item.id)
    return if (!cachedCover.isNullOrBlank() && cachedCover != item.coverUrl) {
      item.copy(coverUrl = cachedCover)
    } else {
      item
    }
  }

  private fun resolveNextTrackInQueue(queue: List<MediaItem>, currentIndex: Int): MediaItem? {
    if (queue.isEmpty()) return null
    val nextIndex = when (_playbackMode.value) {
      PlaybackMode.SEQUENCE -> {
        pendingNextShuffleTrackId = null
        (currentIndex + 1) % queue.size
      }
      PlaybackMode.REPEAT_ONE -> {
        pendingNextShuffleTrackId = null
        if (currentIndex >= 0) currentIndex else 0
      }
      PlaybackMode.SHUFFLE -> {
        val currentId = if (currentIndex >= 0) queue[currentIndex].id else _currentMedia.value.id
        val existingIdx = pendingNextShuffleTrackId?.let { targetId ->
          queue.indexOfFirst { it.id == targetId && (queue.size == 1 || it.id != currentId) }
        } ?: -1
        if (existingIdx >= 0) {
          existingIdx
        } else {
          val picked = if (queue.size <= 1) {
            0
          } else {
            val rand = Random.nextInt(queue.size)
            if (rand == currentIndex) (rand + 1) % queue.size else rand
          }
          pendingNextShuffleTrackId = queue.getOrNull(picked)?.id
          picked
        }
      }
    }
    return queue.getOrNull(nextIndex)
  }

  private fun resolvePreviousTrackInQueue(queue: List<MediaItem>, currentIndex: Int): MediaItem? {
    if (queue.isEmpty()) return null
    val prevIndex = if (currentIndex <= 0) queue.size - 1 else currentIndex - 1
    return queue.getOrNull(prevIndex)
  }

  fun getUpcomingNextTrack(): MediaItem? {
    val currentList = getActivePlaybackQueue()
    if (currentList.isEmpty()) return null
    val currentIndex = currentList.indexOfFirst { it.id == _currentMedia.value.id }
    return resolveNextTrackInQueue(currentList, currentIndex)
  }

  fun triggerGaplessPreloadForNextTrack() {
    val nextTrack = getUpcomingNextTrack() ?: return
    val matchedConfig = resolveConfigForMedia(nextTrack)
    preloadEngine?.preloadNextTrack(
      mediaItem = nextTrack,
      serverUsername = matchedConfig?.username,
      serverPassword = matchedConfig?.password,
      onTrackCached = { trackId, localPath, sizeBytes ->
        onTrackCachedLocally(trackId, localPath, sizeBytes)
      },
      onEvictedTrackIds = { evictedIds ->
        onTracksEvictedFromCache(evictedIds)
      }
    )
  }

  fun downloadTrackForOffline(mediaItem: MediaItem) {
    val matchedConfig = resolveConfigForMedia(mediaItem)
    preloadEngine?.downloadTrackForOffline(
      mediaItem = mediaItem,
      serverUsername = matchedConfig?.username,
      serverPassword = matchedConfig?.password,
      onTrackCached = { trackId, localPath, sizeBytes ->
        onTrackCachedLocally(trackId, localPath, sizeBytes)
      },
      onEvictedTrackIds = { evictedIds ->
        onTracksEvictedFromCache(evictedIds)
      }
    )
  }

  fun removeTrackFromOfflineCache(mediaId: String) {
    viewModelScope.launch(Dispatchers.IO) {
      preloadEngine?.removeTrackFromCache(mediaId)
      onTracksEvictedFromCache(listOf(mediaId))
    }
  }

  /**
   * P2.9: One-tap batch offline caching for an Album, Favorites, or Custom Playlist.
   * Sequentially downloads uncached WebDAV tracks while respecting cache quota and cancellation.
   */
  fun downloadTracksBatchForOffline(tracks: List<MediaItem>, label: String) {
    val engine = preloadEngine
    val candidates = tracks.filter {
      it.id.isNotBlank() &&
        !it.isVideo &&
        it.source == MediaSource.WEBDAV &&
        !isTrackPreloaded(it.id)
    }
    if (candidates.isEmpty()) {
      showUsbBanner(CarStrings.format(R.string.vm_batch_all_cached, "All cloud tracks in \"%s\" are already cached offline", label))
      return
    }
    if (engine == null) {
      showUsbBanner(CarStrings.get(R.string.vm_batch_engine_not_ready, "Offline cache engine not ready"))
      return
    }

    batchDownloadJob?.cancel()
    batchDownloadJob = viewModelScope.launch {
      var completed = 0
      val total = candidates.size
      try {
        for (track in candidates) {
          if (!isActive) break
          _batchDownloadProgress.value = BatchDownloadProgress(
            label = label,
            completedCount = completed,
            totalCount = total,
            currentTrackTitle = track.title,
            isActive = true
          )
          val matchedConfig = resolveConfigForMedia(track)
          engine.downloadTrackForOffline(
            mediaItem = track,
            serverUsername = matchedConfig?.username,
            serverPassword = matchedConfig?.password,
            onTrackCached = { trackId, localPath, sizeBytes ->
              onTrackCachedLocally(trackId, localPath, sizeBytes)
            },
            onEvictedTrackIds = { evictedIds ->
              onTracksEvictedFromCache(evictedIds)
            }
          )
          engine.awaitPreloadCompletion()
          if (engine.isTrackReady(track.id)) {
            completed++
          }
          _batchDownloadProgress.value = BatchDownloadProgress(
            label = label,
            completedCount = completed,
            totalCount = total,
            currentTrackTitle = track.title,
            isActive = true
          )
        }
        showUsbBanner(
          CarStrings.format(
            R.string.vm_batch_progress_finished,
            "Offline cache complete for \"%s\": %d / %d tracks",
            label,
            completed,
            total
          )
        )
      } finally {
        _batchDownloadProgress.value = null
      }
    }
  }

  fun cancelBatchDownload() {
    batchDownloadJob?.cancel()
    batchDownloadJob = null
    preloadEngine?.cancelActivePreload()
    _batchDownloadProgress.value = null
    showUsbBanner(CarStrings.get(R.string.vm_batch_download_cancelled, "Cancelled batch offline caching"))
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
      var updatedTrackForCoverRetry: MediaItem? = null
      _mediaList.value = _mediaList.value.map { item ->
        if (item.id == trackId) {
          val updated = item.copy(
            localCachedPath = localPath,
            cachedFileSizeBytes = sizeBytes,
            coverUrl = resolvedCover ?: item.coverUrl
          )
          if (resolvedCover.isNullOrBlank() && !metadataResolver.hasValidLocalCover(updated.coverUrl)) {
            updatedTrackForCoverRetry = updated
          }
          updated
        } else {
          item
        }
      }
      if (!resolvedCover.isNullOrBlank()) {
        applyResolvedTrackCover(trackId, resolvedCover, propagateToSameAlbum = true)
      } else {
        updatedTrackForCoverRetry?.let { requestTrackCoverIfMissing(it) }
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
    metadataResolver.clearAttemptedCovers()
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
    viewModelScope.launch(Dispatchers.IO) {
      preloadEngine?.clearCache()
      cloudScanner?.clearAllLocalCachePaths()
    }
  }

  fun getAudioPreloadCacheSizeMb(): Float {
    return preloadEngine?.currentCacheSizeMb?.value ?: 0f
  }

  fun isTrackPreloaded(mediaId: String): Boolean {
    if (mediaId.isBlank()) return false
    if (preloadEngine?.isTrackReady(mediaId) == true) return true
    val matched = _mediaList.value.find { it.id == mediaId }
    return matched?.isOfflineCached == true
  }

  fun togglePlayPause() {
    hasUserInitiatedPlayback = true
    val current = _currentMedia.value
    if (current.id.isBlank()) {
      val first = getActivePlaybackQueue().firstOrNull() ?: return
      selectMedia(first)
      return
    }
    if (current.mediaUrl.isBlank()) {
      _isPlaying.value = false
      return
    }
    val nextPlaying = !_isPlaying.value
    if (nextPlaying && playerEngine?.hasPreparedSource() == false) {
      // Restored track wasn't prepared yet — prepare and play seamlessly from saved position
      selectMedia(current, initialSeekSec = _currentPositionSec.value)
      return
    }
    _isPlaying.value = nextPlaying
    if (nextPlaying) {
      playerEngine?.play()
    } else {
      playerEngine?.pause()
      persistPlaybackProgress(current.id, _currentPositionSec.value)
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
    hasUserInitiatedPlayback = true
    val currentList = getActivePlaybackQueue()
    if (currentList.isEmpty()) return
    val currentIndex = currentList.indexOfFirst { it.id == _currentMedia.value.id }
    val nextItem = resolveNextTrackInQueue(currentList, currentIndex) ?: return
    pendingNextShuffleTrackId = null
    preloadEngine?.onTrackHandoff(nextItem.id)
    selectMedia(nextItem)
  }

  fun playPrevious() {
    hasUserInitiatedPlayback = true
    val currentList = getActivePlaybackQueue()
    if (currentList.isEmpty()) return
    val currentIndex = currentList.indexOfFirst { it.id == _currentMedia.value.id }
    val prevItem = resolvePreviousTrackInQueue(currentList, currentIndex) ?: return
    pendingNextShuffleTrackId = null
    preloadEngine?.onTrackHandoff(prevItem.id)
    selectMedia(prevItem)
  }

  /**
   * Switch active playback queue to a dedicated Album, Artist, Folder, History, or Playlist scope.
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
    hasUserInitiatedPlayback = true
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
    if (_currentMedia.value.id.isNotBlank()) {
      persistPlaybackProgress(_currentMedia.value.id, _currentPositionSec.value)
    }
  }

  fun selectMediaFromGlobalLibrary(item: MediaItem) {
    _activeQueueContext.value = null
    selectMedia(item)
  }

  /**
   * Handles hardware gapless handoff when Android `setNextMediaPlayer` has already seamlessly
   * started playing `handedOffTrackId` without resetting or re-buffering the active MediaPlayer.
   */
  private fun onHardwareGaplessTransition(handedOffTrackId: String) {
    val nextItem = getActivePlaybackQueue().find { it.id == handedOffTrackId }
      ?: _mediaList.value.find { it.id == handedOffTrackId }
    if (nextItem == null) {
      playNext()
      return
    }
    preloadEngine?.onTrackHandoff(nextItem.id)
    val cachedCover = preloadEngine?.getCachedCoverPath(nextItem.id)
    val updatedItem = nextItem.copy(
      coverUrl = cachedCover ?: nextItem.coverUrl,
      isFavorite = _favoriteIds.value.contains(nextItem.id) || nextItem.isFavorite
    )
    lastPersistedTenSecBucket = -1
    _currentMedia.value = updatedItem
    _currentPositionSec.value = 0f
    _bufferedPositionSec.value = updatedItem.durationSec.toFloat().coerceAtLeast(0f)
    _isPlaying.value = true
    if (updatedItem.isVideo) {
      _currentViewMode.value = ViewMode.VIDEO
    }
    syncMediaSessionState()

    val matchedConfig = resolveConfigForMedia(updatedItem)
    if (!updatedItem.isVideo) {
      fetchTrackCover(updatedItem, matchedConfig)
    }
    if (updatedItem.lyrics.isEmpty()) {
      fetchTrackLyrics(updatedItem, matchedConfig)
    }
    recordPlayHistory(updatedItem)
    persistPlaybackProgress(updatedItem.id, 0f)
  }

  fun selectMedia(item: MediaItem, initialSeekSec: Float = 0f) {
    if (item.id.isBlank()) return
    hasUserInitiatedPlayback = true

    val lowerUrl = item.mediaUrl.lowercase()
    val upperFmt = item.format.trim().uppercase()
    if (upperFmt in setOf("DSD", "DSF", "DFF") ||
      lowerUrl.endsWith(".dsd") ||
      lowerUrl.endsWith(".dsf") ||
      lowerUrl.endsWith(".dff")
    ) {
      _currentMedia.value = item
      _isPlaying.value = false
      playerEngine?.pause()
      syncMediaSessionState()
      setScanWarning(
        CarStrings.format(
          R.string.vm_unsupported_dsd_warning,
          "Unsupported format: %s (Android MediaPlayer does not natively decode DSD/DFF)",
          upperFmt.ifBlank { "DSD" }
        )
      )
      return
    }

    preloadEngine?.onTrackHandoff(item.id)
    val cachedFile = preloadEngine?.getCachedFilePath(item.id)
      ?: item.localCachedPath?.takeIf { path ->
        path.isNotBlank() && File(path).let { it.exists() && it.length() > 0L }
      }
    val cachedCover = preloadEngine?.getCachedCoverPath(item.id)
    val itemWithCache = item.copy(
      localCachedPath = cachedFile ?: item.localCachedPath,
      cachedFileSizeBytes = if (cachedFile != null) File(cachedFile).length() else item.cachedFileSizeBytes,
      coverUrl = cachedCover ?: item.coverUrl,
      isFavorite = _favoriteIds.value.contains(item.id) || item.isFavorite
    )

    lastPersistedTenSecBucket = -1
    _currentMedia.value = itemWithCache
    _currentPositionSec.value = initialSeekSec.coerceAtLeast(0f)
    _bufferedPositionSec.value = if (cachedFile != null || itemWithCache.source != MediaSource.WEBDAV) {
      itemWithCache.durationSec.toFloat().coerceAtLeast(0f)
    } else {
      0f
    }
    _isPlaying.value = true
    if (itemWithCache.isVideo) {
      _currentViewMode.value = ViewMode.VIDEO
    }

    val matchedConfig = resolveConfigForMedia(itemWithCache)
    val effectiveUrl = cachedFile ?: itemWithCache.mediaUrl

    if (effectiveUrl.isNotBlank()) {
      startEnginePlayback(
        item = itemWithCache,
        effectiveUrl = effectiveUrl,
        usedCachedFile = cachedFile,
        matchedConfig = matchedConfig,
        autoPlay = true,
        initialSeekSec = initialSeekSec,
        allowCacheFallback = true
      )
    }
    syncMediaSessionState()

    if (!itemWithCache.isVideo) {
      fetchTrackCover(itemWithCache, matchedConfig)
    }

    if (cachedFile == null &&
      itemWithCache.source == MediaSource.WEBDAV &&
      (preloadEngine?.autoCacheWhilePlaying?.value == true)
    ) {
      downloadTrackForOffline(itemWithCache)
    }

    if (itemWithCache.lyrics.isEmpty()) {
      fetchTrackLyrics(itemWithCache, matchedConfig)
    }

    recordPlayHistory(itemWithCache)
    persistPlaybackProgress(itemWithCache.id, initialSeekSec)
    refreshAdjacentTrackPreviews()
  }

  private fun startEnginePlayback(
    item: MediaItem,
    effectiveUrl: String,
    usedCachedFile: String?,
    matchedConfig: WebDavConfig?,
    autoPlay: Boolean,
    initialSeekSec: Float,
    allowCacheFallback: Boolean
  ) {
    playerEngine?.setDataSource(
      mediaUrl = effectiveUrl,
      estimatedDuration = item.durationSec,
      serverUsername = matchedConfig?.username,
      serverPassword = matchedConfig?.password,
      autoPlay = autoPlay,
      initialSeekSec = initialSeekSec,
      cueStartSec = item.cueStartSec,
      cueEndSec = item.cueEndSec,
      replayGainDb = item.replayGainDb,
      onCompleted = { playNext() },
      onGaplessTransition = { handedOffId -> onHardwareGaplessTransition(handedOffId) },
      onError = { errDetail ->
        handleEnginePlaybackError(
          item = item,
          usedCachedFile = usedCachedFile,
          matchedConfig = matchedConfig,
          errDetail = errDetail,
          initialSeekSec = initialSeekSec,
          allowCacheFallback = allowCacheFallback
        )
      }
    )
    resolveTrackReplayGainAsync(item, effectiveUrl)
  }

  private fun handleEnginePlaybackError(
    item: MediaItem,
    usedCachedFile: String?,
    matchedConfig: WebDavConfig?,
    errDetail: String,
    initialSeekSec: Float,
    allowCacheFallback: Boolean
  ) {
    if (_currentMedia.value.id != item.id) return

    // 1. If a cached local file failed to decode, evict the potentially truncated/corrupt cache entry
    //    and fall back once to live WebDAV streaming via the loopback OkHttp proxy.
    if (!usedCachedFile.isNullOrBlank() &&
      item.source == MediaSource.WEBDAV &&
      item.mediaUrl.startsWith("http", ignoreCase = true)
    ) {
      viewModelScope.launch(Dispatchers.IO) {
        preloadEngine?.removeTrackFromCache(item.id)
        onTracksEvictedFromCache(listOf(item.id))
      }
      if (allowCacheFallback) {
        startEnginePlayback(
          item = item.copy(localCachedPath = null, cachedFileSizeBytes = 0L),
          effectiveUrl = item.mediaUrl,
          usedCachedFile = null,
          matchedConfig = matchedConfig,
          autoPlay = true,
          initialSeekSec = initialSeekSec,
          allowCacheFallback = false
        )
        return
      }
    }

    // 2. If live WebDAV streaming failed on a quirky car head unit / non-seekable server,
    //    automatically download via OkHttp to local cache and play via FileDescriptor once.
    val preloader = preloadEngine
    if (allowCacheFallback &&
      usedCachedFile.isNullOrBlank() &&
      preloader != null &&
      item.source == MediaSource.WEBDAV &&
      item.mediaUrl.startsWith("http", ignoreCase = true)
    ) {
      _isPlaying.value = false
      syncMediaSessionState()
      setScanWarning(
        CarStrings.format(
          R.string.vm_playback_buffering_fallback,
          "Stream limited, auto-caching \"%s\" locally…",
          item.title
        )
      )
      preloader.downloadTrackForOffline(
        mediaItem = item,
        serverUsername = matchedConfig?.username,
        serverPassword = matchedConfig?.password,
        onTrackCached = { trackId, localPath, sizeBytes ->
          onTrackCachedLocally(trackId, localPath, sizeBytes)
          viewModelScope.launch(Dispatchers.Main) {
            if (_currentMedia.value.id == trackId && File(localPath).let { it.exists() && it.length() > 0L }) {
              _isPlaying.value = true
              _scanMessage.value = null
              startEnginePlayback(
                item = _currentMedia.value.copy(localCachedPath = localPath, cachedFileSizeBytes = sizeBytes),
                effectiveUrl = localPath,
                usedCachedFile = localPath,
                matchedConfig = matchedConfig,
                autoPlay = true,
                initialSeekSec = initialSeekSec,
                allowCacheFallback = false
              )
              syncMediaSessionState()
            }
          }
        },
        onEvictedTrackIds = { evictedIds ->
          onTracksEvictedFromCache(evictedIds)
        }
      )
      return
    }

    _isPlaying.value = false
    syncMediaSessionState()
    setScanWarning(
      CarStrings.format(
        R.string.vm_playback_failed_warning,
        "Unable to play \"%s\" (%s)",
        item.title,
        errDetail
      )
    )
  }

  /**
   * Public on-demand cover loader called by visible Music Library / Private Cloud items
   * so fnOS / WebDAV tracks & albums automatically load covers as the user browses.
   */
  fun requestTrackCoverIfMissing(item: MediaItem) {
    if (item.source != MediaSource.WEBDAV || item.isVideo) return
    metadataResolver.enqueueVisibleTrackCover(
      item = item,
      isLiteMode = isLitePerformanceMode.value,
      configResolver = { track -> resolveConfigForMedia(track) },
      onCoverResolved = { trackId, localCoverPath ->
        applyResolvedTrackCover(trackId, localCoverPath, propagateToSameAlbum = true)
      }
    )
  }

  private fun fetchTrackCover(item: MediaItem, config: WebDavConfig?) {
    metadataResolver.fetchAndCacheTrackCoverArt(item, config) { trackId, localCoverPath ->
      applyResolvedTrackCover(trackId, localCoverPath, propagateToSameAlbum = true)
    }
  }

  private fun prefetchMissingCloudCovers() {
    metadataResolver.prefetchMissingCloudCovers(
      isLiteMode = isLitePerformanceMode.value,
      mediaListProvider = { _mediaList.value },
      configResolver = { track -> resolveConfigForMedia(track) },
      onCoverResolved = { trackId, resolvedCover ->
        applyResolvedTrackCover(trackId, resolvedCover, propagateToSameAlbum = true)
      }
    )
  }

  private fun applyResolvedTrackCover(
    trackId: String,
    localCoverPath: String,
    propagateToSameAlbum: Boolean
  ) {
    val currentList = _mediaList.value
    val sourceTrack = currentList.firstOrNull { it.id == trackId }
    val albumKey = if (propagateToSameAlbum && sourceTrack != null) {
      TrackMetadataResolver.buildAlbumCoverGroupKey(sourceTrack)
    } else {
      null
    }

    val siblingIdsToPersist = mutableListOf<String>()
    _mediaList.value = currentList.map { item ->
      when {
        item.id == trackId -> item.copy(coverUrl = localCoverPath)
        albumKey != null &&
          item.source == MediaSource.WEBDAV &&
          !item.isVideo &&
          !metadataResolver.hasValidLocalCover(item.coverUrl) &&
          TrackMetadataResolver.buildAlbumCoverGroupKey(item) == albumKey -> {
          siblingIdsToPersist.add(item.id)
          item.copy(coverUrl = localCoverPath)
        }
        else -> item
      }
    }

    if (_currentMedia.value.id == trackId) {
      _currentMedia.value = _currentMedia.value.copy(coverUrl = localCoverPath)
      syncMediaSessionState()
    } else if (albumKey != null &&
      _currentMedia.value.source == MediaSource.WEBDAV &&
      !metadataResolver.hasValidLocalCover(_currentMedia.value.coverUrl) &&
      TrackMetadataResolver.buildAlbumCoverGroupKey(_currentMedia.value) == albumKey
    ) {
      _currentMedia.value = _currentMedia.value.copy(coverUrl = localCoverPath)
      syncMediaSessionState()
    }

    if (siblingIdsToPersist.isNotEmpty()) {
      viewModelScope.launch(Dispatchers.IO) {
        val scanner = cloudScanner ?: return@launch
        siblingIdsToPersist.forEach { siblingId ->
          try {
            scanner.updateTrackCoverUrl(siblingId, localCoverPath)
          } catch (_: Throwable) {}
        }
      }
    }
  }

  private fun fetchTrackLyrics(item: MediaItem, config: WebDavConfig?) {
    metadataResolver.fetchLyrics(item, config) { trackId, parsedLyrics ->
      _mediaList.value = _mediaList.value.map {
        if (it.id == trackId) it.copy(lyrics = parsedLyrics) else it
      }
      if (_currentMedia.value.id == trackId) {
        _currentMedia.value = _currentMedia.value.copy(lyrics = parsedLyrics)
      }
    }
  }

  fun togglePlaybackMode() {
    _playbackMode.value = when (_playbackMode.value) {
      PlaybackMode.SEQUENCE -> PlaybackMode.REPEAT_ONE
      PlaybackMode.REPEAT_ONE -> PlaybackMode.SHUFFLE
      PlaybackMode.SHUFFLE -> PlaybackMode.SEQUENCE
    }
    try {
      progressPrefs?.edit()?.putString(KEY_LAST_PLAYBACK_MODE, _playbackMode.value.name)?.apply()
    } catch (_: Throwable) {}
    refreshAdjacentTrackPreviews()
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

  fun toggleReverseGearMute() {
    _isReverseMuted.value = !_isReverseMuted.value
    playerEngine?.setReverseMuted(_isReverseMuted.value)
  }

  fun setEqualizerPreset(preset: EqualizerPreset) {
    _activeEqualizer.value = preset
    EqualizerPresetRepository.saveSelectedPresetId(preset.id)
    playerEngine?.applyEqualizerPreset(
      bands = preset.bands,
      bassBoostStrength = preset.bassBoost,
      surroundStrength = preset.surroundStage,
      loudnessStrength = preset.loudnessBoost
    )
  }

  fun toggleEqEnabled(enabled: Boolean? = null) {
    val next = enabled ?: !_isEqEnabled.value
    _isEqEnabled.value = next
    playerEngine?.setEqualizerEnabled(next)
    try {
      progressPrefs?.edit()?.putBoolean(KEY_EQ_ENABLED, next)?.apply()
    } catch (_: Throwable) {}
  }

  fun toggleAntiClipping(enabled: Boolean? = null) {
    val next = enabled ?: !_isAntiClippingEnabled.value
    _isAntiClippingEnabled.value = next
    playerEngine?.setAntiClippingEnabled(next)
    try {
      progressPrefs?.edit()?.putBoolean(KEY_ANTI_CLIPPING_ENABLED, next)?.apply()
    } catch (_: Throwable) {}
  }

  fun updateCustomEqualizerBand(bandIndex: Int, gainDb: Float) {
    if (bandIndex !in 0..4) return
    val current = _activeEqualizer.value
    val nextBands = List(5) { idx ->
      if (idx == bandIndex) {
        gainDb.coerceIn(-12f, 12f)
      } else {
        current.bands.getOrElse(idx) { 0f }
      }
    }
    applyScratchCustomPreset(
      bands = nextBands,
      bassBoost = current.bassBoost,
      vocalClarity = current.vocalClarity,
      surroundStage = current.surroundStage,
      loudnessBoost = current.loudnessBoost
    )
  }

  fun updateCustomBassBoost(strength: Float) {
    val current = _activeEqualizer.value
    applyScratchCustomPreset(
      bands = normalizedFiveBands(current.bands),
      bassBoost = strength.coerceIn(0f, 1f),
      vocalClarity = current.vocalClarity,
      surroundStage = current.surroundStage,
      loudnessBoost = current.loudnessBoost
    )
  }

  fun updateCustomSurroundStage(strength: Float) {
    val current = _activeEqualizer.value
    applyScratchCustomPreset(
      bands = normalizedFiveBands(current.bands),
      bassBoost = current.bassBoost,
      vocalClarity = current.vocalClarity,
      surroundStage = strength.coerceIn(0f, 1f),
      loudnessBoost = current.loudnessBoost
    )
  }

  fun updateCustomLoudnessBoost(strength: Float) {
    val current = _activeEqualizer.value
    applyScratchCustomPreset(
      bands = normalizedFiveBands(current.bands),
      bassBoost = current.bassBoost,
      vocalClarity = current.vocalClarity,
      surroundStage = current.surroundStage,
      loudnessBoost = strength.coerceIn(0f, 1f)
    )
  }

  fun saveCurrentAsCustomPreset(rawName: String): EqualizerPreset? {
    val cleanName = rawName.trim().take(18)
    if (cleanName.isBlank()) return null
    val current = _activeEqualizer.value
    val namedPreset = EqualizerPreset(
      id = "user_${System.currentTimeMillis()}",
      name = cleanName,
      description = CarStrings.get(R.string.eq_custom_saved_desc, "User saved cabin DSP profile"),
      bassBoost = current.bassBoost.coerceIn(0f, 1f),
      vocalClarity = current.vocalClarity.coerceIn(0f, 1f),
      surroundStage = current.surroundStage.coerceIn(0f, 1f),
      loudnessBoost = current.loudnessBoost.coerceIn(0f, 1f),
      bands = normalizedFiveBands(current.bands)
    )
    EqualizerPresetRepository.saveCustomPreset(namedPreset)
    refreshCustomEqPresets()
    setEqualizerPreset(namedPreset)
    return namedPreset
  }

  fun deleteCustomPreset(presetId: String): Boolean {
    if (presetId == CUSTOM_EQ_PRESET_ID) return false
    val removed = EqualizerPresetRepository.deleteCustomPreset(presetId)
    refreshCustomEqPresets()
    if (removed && _activeEqualizer.value.id == presetId) {
      resetCustomEqualizer()
    }
    return removed
  }

  fun resetCustomEqualizer() {
    val flat = EqualizerPresetRepository.builtInPresets.find { it.id == "audiophile_flat" }
      ?: EqualizerPresetRepository.builtInPresets.first()
    setEqualizerPreset(flat)
  }

  private fun normalizedFiveBands(bands: List<Float>): List<Float> {
    return if (bands.size >= 5) bands.take(5) else List(5) { idx -> bands.getOrElse(idx) { 0f } }
  }

  private fun applyScratchCustomPreset(
    bands: List<Float>,
    bassBoost: Float,
    vocalClarity: Float,
    surroundStage: Float,
    loudnessBoost: Float
  ) {
    val customPreset = EqualizerPreset(
      id = CUSTOM_EQ_PRESET_ID,
      name = CarStrings.get(R.string.eq_custom_default_name, "Custom EQ"),
      description = CarStrings.get(R.string.eq_custom_live_desc, "Custom 5-band hardware EQ & spatial DSP saved live"),
      bassBoost = bassBoost,
      vocalClarity = vocalClarity,
      surroundStage = surroundStage,
      loudnessBoost = loudnessBoost,
      bands = bands,
      nameRes = R.string.eq_custom_default_name,
      shortNameRes = R.string.eq_custom_default_name,
      descriptionRes = R.string.eq_custom_live_desc
    )
    EqualizerPresetRepository.saveCustomPreset(customPreset)
    refreshCustomEqPresets()
    setEqualizerPreset(customPreset)
  }

  private fun refreshCustomEqPresets() {
    val saved = EqualizerPresetRepository.getCustomPresets()
      .filterNot { it.id == CUSTOM_EQ_PRESET_ID }
    _customEqPresets.value = saved
  }

  fun toggleAutoResumeOnStart(enabled: Boolean? = null) {
    val next = enabled ?: !_isAutoResumeOnStartEnabled.value
    _isAutoResumeOnStartEnabled.value = next
    try {
      progressPrefs?.edit()?.putBoolean(KEY_AUTO_RESUME_ON_START, next)?.apply()
    } catch (_: Throwable) {}
  }

  fun toggleKeepScreenOn(enabled: Boolean? = null) {
    val next = enabled ?: !_isKeepScreenOnEnabled.value
    _isKeepScreenOnEnabled.value = next
    try {
      progressPrefs?.edit()?.putBoolean(KEY_KEEP_SCREEN_ON, next)?.apply()
    } catch (_: Throwable) {}
  }

  fun toggleAutoHideControlsBar(enabled: Boolean? = null) {
    val next = enabled ?: !_isAutoHideControlsBarEnabled.value
    _isAutoHideControlsBarEnabled.value = next
    try {
      progressPrefs?.edit()?.putBoolean(KEY_AUTO_HIDE_CONTROLS_BAR, next)?.apply()
    } catch (_: Throwable) {}
  }

  fun toggleAutoNightMode(enabled: Boolean? = null) {
    themeController.toggleAutoNightMode(enabled)
  }

  fun toggleAudioFade(enabled: Boolean? = null) {
    val next = enabled ?: !_isAudioFadeEnabled.value
    _isAudioFadeEnabled.value = next
    playerEngine?.setAudioFadeEnabled(next)
    try {
      progressPrefs?.edit()?.putBoolean(KEY_AUDIO_FADE_ENABLED, next)?.apply()
    } catch (_: Throwable) {}
  }

  fun toggleReplayGain(enabled: Boolean? = null) {
    val next = enabled ?: !_isReplayGainEnabled.value
    _isReplayGainEnabled.value = next
    playerEngine?.setReplayGainEnabled(next)
    try {
      progressPrefs?.edit()?.putBoolean(KEY_REPLAY_GAIN_ENABLED, next)?.apply()
    } catch (_: Throwable) {}
  }

  fun setStereoBalance(balance: Float) {
    val clamped = balance.coerceIn(-1f, 1f)
    _stereoBalance.value = clamped
    playerEngine?.setStereoBalance(clamped)
    try {
      progressPrefs?.edit()?.putFloat(KEY_STEREO_BALANCE, clamped)?.apply()
    } catch (_: Throwable) {}
  }

  fun setGalaSensitivity(sensitivity: GalaSensitivity) {
    _galaSensitivity.value = sensitivity
    try {
      progressPrefs?.edit()?.putString(KEY_GALA_SENSITIVITY, sensitivity.name)?.apply()
    } catch (_: Throwable) {}
    applySpeedVolumeCompensation(_simulatedSpeedKmh.value)
    if (sensitivity != GalaSensitivity.OFF) {
      startSpeedMonitorIfPermitted()
    }
  }

  fun onUsbStorageMounted(path: String? = null) {
    showUsbBanner(CarStrings.get(R.string.vm_usb_mounted_scanning, "USB drive mounted. Scanning lossless audio…"))
    scanLocalMedia()
  }

  fun onUsbStorageEjected(path: String? = null) {
    val current = _currentMedia.value
    val isPlayingEjectedUsb = current.source == MediaSource.U_DISK &&
      (path.isNullOrBlank() || current.mediaUrl.startsWith(path, ignoreCase = true))
    if (isPlayingEjectedUsb && _isPlaying.value) {
      _isPlaying.value = false
      playerEngine?.pause()
      syncMediaSessionState()
      showUsbBanner(CarStrings.get(R.string.vm_usb_ejected_paused, "Car USB drive removed. Paused USB track playback"))
    } else {
      showUsbBanner(CarStrings.get(R.string.vm_usb_ejected, "USB drive removed. Updated local library"))
    }
    scanLocalMedia()
  }

  private fun showUsbBanner(message: String) {
    _usbStatusBanner.value = message
    usbBannerClearJob?.cancel()
    usbBannerClearJob = viewModelScope.launch {
      delay(4_500L)
      _usbStatusBanner.value = null
    }
  }

  private fun applySpeedVolumeCompensation(speedKmh: Int) {
    val multiplier = SpeedVolumeCompensator.computeMultiplier(speedKmh, _galaSensitivity.value)
    playerEngine?.setSpeedVolumeMultiplier(multiplier)
  }

  private fun resolveTrackReplayGainAsync(item: MediaItem, effectiveUrl: String) {
    if (item.replayGainDb != null) return
    if (effectiveUrl.startsWith("http://", ignoreCase = true) ||
      effectiveUrl.startsWith("https://", ignoreCase = true) ||
      effectiveUrl.startsWith("content://", ignoreCase = true)
    ) {
      return
    }
    val expectedId = item.id
    viewModelScope.launch(Dispatchers.IO) {
      val gainDb = ReplayGainParser.extractFromFile(effectiveUrl) ?: return@launch
      withContext(Dispatchers.Main) {
        if (_currentMedia.value.id == expectedId) {
          _currentMedia.value = _currentMedia.value.copy(replayGainDb = gainDb)
          playerEngine?.setTrackReplayGainDb(gainDb)
        }
      }
    }
  }

  private fun restoreDrivingAndAudioPreferences() {
    try {
      val prefs = progressPrefs ?: return
      _isAutoResumeOnStartEnabled.value = prefs.getBoolean(KEY_AUTO_RESUME_ON_START, true)
      _isKeepScreenOnEnabled.value = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true)
      _isAutoHideControlsBarEnabled.value = prefs.getBoolean(KEY_AUTO_HIDE_CONTROLS_BAR, false)
      _isAudioFadeEnabled.value = prefs.getBoolean(KEY_AUDIO_FADE_ENABLED, true)
      _isReplayGainEnabled.value = prefs.getBoolean(KEY_REPLAY_GAIN_ENABLED, false)
      _isEqEnabled.value = prefs.getBoolean(KEY_EQ_ENABLED, true)
      _isAntiClippingEnabled.value = prefs.getBoolean(KEY_ANTI_CLIPPING_ENABLED, true)
      _stereoBalance.value = prefs.getFloat(KEY_STEREO_BALANCE, 0f).coerceIn(-1f, 1f)
      _galaSensitivity.value = GalaSensitivity.fromName(prefs.getString(KEY_GALA_SENSITIVITY, null))
      prefs.getString(KEY_LYRIC_FONT_SIZE, null)?.let { savedSize ->
        LyricFontSize.entries.firstOrNull { it.name == savedSize }?.let { size ->
          _lyricFontSize.value = size
        }
      }

      prefs.getString(KEY_LAST_PLAYBACK_MODE, null)?.let { savedMode ->
        PlaybackMode.entries.firstOrNull { it.name == savedMode }?.let { mode ->
          _playbackMode.value = mode
        }
      }

      playerEngine?.setVolume(if (_isMuted.value) 0f else _volume.value)
      playerEngine?.setAudioFadeEnabled(_isAudioFadeEnabled.value)
      playerEngine?.setReplayGainEnabled(_isReplayGainEnabled.value)
      playerEngine?.setEqualizerEnabled(_isEqEnabled.value)
      playerEngine?.setAntiClippingEnabled(_isAntiClippingEnabled.value)
      playerEngine?.setStereoBalance(_stereoBalance.value)
      applySpeedVolumeCompensation(_simulatedSpeedKmh.value)
    } catch (_: Throwable) {}
  }

  fun setLyricFontSize(size: LyricFontSize) {
    _lyricFontSize.value = size
    try {
      progressPrefs?.edit()?.putString(KEY_LYRIC_FONT_SIZE, size.name)?.apply()
    } catch (_: Throwable) {}
  }

  fun cycleLyricFontSize() {
    setLyricFontSize(_lyricFontSize.value.next())
  }

  fun setAppLanguage(language: AppLanguage) {
    AppLocaleManager.saveLanguage(CarApplication.safeContext, language)
    CarStrings.setLanguage(language)
    _appLanguage.value = language
    if (_currentMedia.value.id.isBlank()) {
      _currentMedia.value = STANDBY_EMPTY_MEDIA
    }
    _carHealth.value = _carHealth.value.copy(
      hwDecoder = CarStrings.get(R.string.health_hw_decoder_passthrough, "VPU Hardware Passthrough Active")
    )
    if (_isPlaying.value || _currentMedia.value.id.isNotBlank()) {
      syncMediaSessionState()
    }
  }

  fun setSourceFilter(source: MediaSource?) {
    _sourceFilter.value = source
  }

  fun setViewMode(mode: ViewMode) {
    _currentViewMode.value = mode
    _showMusicLibrary.value = false
    _showSettingsCenter.value = false
    _showWebDavSheet.value = false
    _showWebDavConfigScreen.value = false
    _showPlaylistDrawer.value = false
    if (mode == ViewMode.HUD_DRIVING) {
      startSpeedMonitorIfPermitted()
    }
    syncHealthMonitorLifecycle()
  }

  /**
   * Toggles between HUD Driving mode and standard Now Playing (Music) stage.
   * Ensures drivers can always enter and exit HUD with a single tap on the left rail.
   */
  fun toggleHudDrivingMode() {
    val isPureHudActive = _currentViewMode.value == ViewMode.HUD_DRIVING &&
      !_showMusicLibrary.value &&
      !_showSettingsCenter.value &&
      !_showWebDavSheet.value &&
      !_showWebDavConfigScreen.value &&
      !_showPlaylistDrawer.value
    if (isPureHudActive) {
      setViewMode(ViewMode.MUSIC)
    } else {
      setViewMode(ViewMode.HUD_DRIVING)
    }
  }

  /**
   * One-tap return to the main Vinyl + Lyrics Now Playing stage from any sub-page,
   * settings tab, drawer, or HUD mode.
   */
  fun returnToNowPlaying() {
    _showSleepTimerDialog.value = false
    _showThemeDialog.value = false
    _showCarHealthDialog.value = false
    _showEqualizerSheet.value = false
    _showWebDavConfigScreen.value = false
    _showWebDavSheet.value = false
    _showSettingsCenter.value = false
    _showMusicLibrary.value = false
    _showPlaylistDrawer.value = false
    _currentViewMode.value = ViewMode.MUSIC
    syncHealthMonitorLifecycle()
  }

  fun toggleSettingsCenter(show: Boolean? = null, tab: SettingsTab? = null) {
    val next = show ?: !_showSettingsCenter.value
    if (tab != null) {
      _activeSettingsTab.value = tab
    }
    _showSettingsCenter.value = next
    if (next) {
      _showMusicLibrary.value = false
      _showWebDavSheet.value = false
      _showWebDavConfigScreen.value = false
      _showPlaylistDrawer.value = false
      if (_currentViewMode.value == ViewMode.HUD_DRIVING) {
        _currentViewMode.value = ViewMode.MUSIC
      }
    }
    syncHealthMonitorLifecycle()
  }

  fun selectSettingsTab(tab: SettingsTab) {
    _activeSettingsTab.value = tab
    syncHealthMonitorLifecycle()
  }

  private fun syncHealthMonitorLifecycle() {
    val shouldSampleHealth = _showCarHealthDialog.value ||
      (_showSettingsCenter.value && _activeSettingsTab.value == SettingsTab.PERFORMANCE)
    if (shouldSampleHealth) {
      startHealthMonitor()
    } else {
      stopHealthMonitor()
    }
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
      _showSettingsCenter.value = false
      _showWebDavSheet.value = false
      _showWebDavConfigScreen.value = false
      _showPlaylistDrawer.value = false
      if (_currentViewMode.value == ViewMode.HUD_DRIVING) {
        _currentViewMode.value = ViewMode.MUSIC
      }
      syncHealthMonitorLifecycle()
    }
  }

  fun toggleWebDavSheet(show: Boolean? = null) {
    val next = show ?: !_showWebDavSheet.value
    _showWebDavSheet.value = next
    if (next) {
      _showMusicLibrary.value = false
      _showSettingsCenter.value = false
      _showWebDavConfigScreen.value = false
      _showPlaylistDrawer.value = false
      if (_currentViewMode.value == ViewMode.HUD_DRIVING) {
        _currentViewMode.value = ViewMode.MUSIC
      }
      syncHealthMonitorLifecycle()
    }
  }

  fun toggleEqualizerSheet(show: Boolean? = null) {
    _showEqualizerSheet.value = show ?: !_showEqualizerSheet.value
  }

  fun toggleCarHealthDialog(show: Boolean? = null) {
    val next = show ?: !_showCarHealthDialog.value
    _showCarHealthDialog.value = next
    syncHealthMonitorLifecycle()
  }

  fun toggleWebDavConfigScreen(show: Boolean? = null) {
    val next = show ?: !_showWebDavConfigScreen.value
    _showWebDavConfigScreen.value = next
    if (next) {
      _showMusicLibrary.value = false
      _showSettingsCenter.value = false
      _showWebDavSheet.value = false
      _showPlaylistDrawer.value = false
      if (_currentViewMode.value == ViewMode.HUD_DRIVING) {
        _currentViewMode.value = ViewMode.MUSIC
      }
      syncHealthMonitorLifecycle()
    }
  }

  fun toggleThemeDialog(show: Boolean? = null) {
    _showThemeDialog.value = show ?: !_showThemeDialog.value
  }

  fun toggleSleepTimerDialog(show: Boolean? = null) {
    _showSleepTimerDialog.value = show ?: !_showSleepTimerDialog.value
  }

  /**
   * Dismisses the top-most active dialog, drawer, or full-screen overlay in priority order.
   * Returns `true` if an overlay was dismissed, `false` if already at the main cockpit screen.
   */
  fun dismissTopOverlay(): Boolean {
    return when {
      _showSleepTimerDialog.value -> { toggleSleepTimerDialog(false); true }
      _showThemeDialog.value -> { toggleThemeDialog(false); true }
      _showCarHealthDialog.value -> { toggleCarHealthDialog(false); true }
      _showEqualizerSheet.value -> { toggleEqualizerSheet(false); true }
      _showWebDavConfigScreen.value -> { toggleWebDavConfigScreen(false); true }
      _showWebDavSheet.value -> { toggleWebDavSheet(false); true }
      _showPlaylistDrawer.value -> { togglePlaylistDrawer(false); true }
      _showSettingsCenter.value -> { toggleSettingsCenter(false); true }
      _showMusicLibrary.value -> { toggleMusicLibrary(false); true }
      _currentViewMode.value != ViewMode.MUSIC -> { setViewMode(ViewMode.MUSIC); true }
      else -> false
    }
  }

  // === Theme & Performance Delegation ===

  fun selectThemePreset(preset: CarThemePreset) = themeController.selectThemePreset(preset)
  fun selectPlayerSkin(skin: com.liuyuanjun.sonpick.ui.theme.PlayerSkin) = themeController.selectPlayerSkin(skin)
  fun toggleLitePerformanceMode(enabled: Boolean? = null) = themeController.toggleLitePerformanceMode(enabled)
  fun toggleAutoCoverTheme(enabled: Boolean? = null) = themeController.toggleAutoCoverTheme(enabled)
  fun toggleStealthNightMode() = themeController.toggleStealthNightMode()
  fun setCustomAccent(accent: CarAccentColor) = themeController.setCustomAccent(accent)
  fun resetToDefaultTheme() = themeController.resetToDefaultTheme()

  // === WebDAV Configuration & Browsing ===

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
    viewModelScope.launch(Dispatchers.IO) {
      cloudScanner?.clearCachedLibrarySuspend(id)
      preloadEngine?.refreshCacheMetrics()
    }
  }

  fun deleteWebDavServer(serverId: String) = deleteWebDavConfig(serverId)

  fun clearAllWebDavServers() {
    repo?.clearAllConfigs()
    viewModelScope.launch(Dispatchers.IO) {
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
      name = name.ifBlank { CarStrings.get(R.string.webdav_my_server_default, "My WebDAV") },
      url = url.trim(),
      username = user.trim(),
      password = pass,
      isAutoConnect = true,
      lastTestedLatencyMs = -1,
      lastTestedStatus = CarStrings.get(R.string.webdav_not_tested, "Not Tested"),
      lastTestedSuccess = false
    )
    saveWebDavConfig(newConfig)
    testWebDavConnectivity(url, user, pass)
  }

  fun updateWebDavServer(serverId: String, name: String, url: String, user: String, pass: String = "") {
    val existing = _savedWebDavConfigs.value.find { it.id == serverId } ?: repo?.getConfigById(serverId)
    val updatedConfig = WebDavConfig(
      id = serverId,
      name = name.trim().ifBlank { existing?.name ?: CarStrings.get(R.string.webdav_my_server_default, "My WebDAV") },
      url = url.trim(),
      username = user.trim(),
      password = pass,
      isAutoConnect = existing?.isAutoConnect ?: true,
      prefetchBufferSeconds = existing?.prefetchBufferSeconds ?: 15,
      lastTestedLatencyMs = existing?.lastTestedLatencyMs ?: -1,
      lastTestedStatus = existing?.lastTestedStatus ?: CarStrings.get(R.string.webdav_modified_status, "Modified"),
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
      } catch (_: Throwable) {}
    }
  }

  fun syncCloudMusicLibrary(fullRescan: Boolean = false) {
    val active = _activeWebDavConfig.value ?: _savedWebDavConfigs.value.firstOrNull() ?: return
    val scanner = cloudScanner ?: return
    observeActiveServerDatabase(active.id)

    cloudScanJob?.cancel()
    cloudScanJob = viewModelScope.launch {
      try {
        if (!fullRescan) {
          val cached = scanner.loadCachedLibrarySuspend(active.id)
          if (cached.isNotEmpty()) {
            replaceReconciledCloudMedia(cached)
          }
        }

        val scanConcurrency = if (isLitePerformanceMode.value) 2 else 4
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

        withContext(Dispatchers.IO) {
          preloadEngine?.refreshCacheMetrics()
        }
        if (reconciledItems.isNotEmpty() || _cloudScanProgress.value.deletedCount > 0) {
          replaceReconciledCloudMedia(reconciledItems)
        }
      } catch (_: Throwable) {}
    }
  }

  private fun enrichItemWithLocalCache(item: MediaItem): MediaItem {
    val fav = _favoriteIds.value.contains(item.id) || item.isFavorite
    val cachedPath = item.localCachedPath?.takeIf { it.isNotBlank() } ?: preloadEngine?.getIndexedCachePath(item.id)
    val sizeBytes = if (cachedPath != null) item.cachedFileSizeBytes else 0L
    return if (cachedPath != item.localCachedPath ||
      sizeBytes != item.cachedFileSizeBytes ||
      fav != item.isFavorite
    ) {
      item.copy(
        localCachedPath = cachedPath,
        cachedFileSizeBytes = sizeBytes,
        isFavorite = fav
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
    if (current.id.isBlank() && updated.isNotEmpty()) {
      val first = updated[0]
      _currentMedia.value = first
      val cfg = resolveConfigForMedia(first)
      if (!first.isVideo) {
        fetchTrackCover(first, cfg)
        if (first.lyrics.isEmpty()) {
          fetchTrackLyrics(first, cfg)
        }
      }
    } else if (current.source == MediaSource.WEBDAV) {
      val refreshedCurrent = mergedCloud.find { it.mediaUrl == current.mediaUrl || it.id == current.id }
      if (refreshedCurrent != null) {
        _currentMedia.value = refreshedCurrent
        val cfg = resolveConfigForMedia(refreshedCurrent)
        if (!refreshedCurrent.isVideo) {
          fetchTrackCover(refreshedCurrent, cfg)
          if (refreshedCurrent.lyrics.isEmpty()) {
            fetchTrackLyrics(refreshedCurrent, cfg)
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
          cachedFileSizeBytes = if (incoming.cachedFileSizeBytes > 0L) incoming.cachedFileSizeBytes else prev.cachedFileSizeBytes,
          isFavorite = incoming.isFavorite || prev.isFavorite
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
      if (_currentMedia.value.id.isBlank() && current.isNotEmpty()) {
        val first = current[0]
        _currentMedia.value = first
        val cfg = resolveConfigForMedia(first)
        if (!first.isVideo) {
          fetchTrackCover(first, cfg)
          if (first.lyrics.isEmpty()) {
            fetchTrackLyrics(first, cfg)
          }
        }
      } else if (_currentMedia.value.id.isNotBlank() && _currentMedia.value.lyrics.isEmpty() && !_currentMedia.value.isVideo) {
        fetchTrackLyrics(_currentMedia.value, resolveConfigForMedia(_currentMedia.value))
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
      } finally {
        _isRemoteLoading.value = false
      }
    }
  }

  fun navigateToRemoteFolder(folder: WebDavResource) {
    if (!folder.isDirectory) return
    val folderPath = if (folder.path.startsWith("http://") || folder.path.startsWith("https://")) {
      try {
        URI(folder.path).path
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
    val serverName = active.name.ifBlank { CarStrings.get(R.string.private_cloud_default_name, "Private Cloud") }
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
    val serverName = active.name.ifBlank { CarStrings.get(R.string.private_cloud_default_name, "Private Cloud") }
    val items = resources.filter { it.isAudio || it.isVideo }.map {
      WebDavEngine.toMediaItem(it, serverUrl, serverName, resources)
    }
    integrateDiscoveredCloudMedia(items)
  }

  fun getFilteredMediaList(): List<MediaItem> {
    val filter = _sourceFilter.value ?: return _mediaList.value
    return _mediaList.value.filter { it.source == filter }
  }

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

  private fun loadFavoriteIds() {
    viewModelScope.launch(Dispatchers.IO) {
      try {
        val ids = database?.favoriteTrackDao()?.getAllFavoriteIdsBlocking() ?: emptyList()
        val favSet = ids.toSet()
        _favoriteIds.value = favSet
        if (favSet.isNotEmpty()) {
          _mediaList.value = _mediaList.value.map { item ->
            if (favSet.contains(item.id) && !item.isFavorite) item.copy(isFavorite = true) else item
          }
          if (favSet.contains(_currentMedia.value.id) && !_currentMedia.value.isFavorite) {
            _currentMedia.value = _currentMedia.value.copy(isFavorite = true)
          }
        }
      } catch (_: Throwable) {}
    }
  }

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
        _sleepTimerRemainingMin.value = (remainingSec + 59) / 60

        if (remainingSec <= 30 && remainingSec > 0) {
          val fadeVolume = _volume.value * (remainingSec / 30f)
          playerEngine?.setVolume(fadeVolume.coerceIn(0f, 1f))
        }
      }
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

  fun cancelSleepTimer() {
    sleepTimerJob?.cancel()
    sleepTimerJob = null
    _isSleepTimerActive.value = false
    _sleepTimerRemainingMin.value = 0
    playerEngine?.setVolume(if (_isMuted.value) 0f else _volume.value)
  }

  // ===========================
  // 歌词偏移功能
  // ===========================

  fun adjustLyricOffset(deltaMs: Long) {
    _lyricOffsetMs.value = (_lyricOffsetMs.value + deltaMs).coerceIn(-10000L, 10000L)
  }

  fun resetLyricOffset() {
    _lyricOffsetMs.value = 0L
  }

  // ===========================
  // 播放进度持久化与响应式恢复
  // ===========================

  private fun persistPlaybackProgress(trackId: String, positionSec: Float) {
    if (trackId.isBlank()) return
    try {
      val queue = _activeQueueContext.value
      progressPrefs?.edit()?.apply {
        putString("last_track_id", trackId)
        putFloat("last_position_sec", positionSec)
        putLong("last_saved_at", System.currentTimeMillis())
        putString(KEY_LAST_PLAYBACK_MODE, _playbackMode.value.name)
        if (queue != null && queue.tracks.isNotEmpty()) {
          putString(KEY_LAST_QUEUE_TYPE, queue.groupType.name)
          putString(KEY_LAST_QUEUE_ID, queue.groupId)
          putString(KEY_LAST_QUEUE_LABEL, queue.label)
          putString(KEY_LAST_QUEUE_TRACK_IDS, queue.tracks.take(200).joinToString(",") { it.id })
        } else {
          remove(KEY_LAST_QUEUE_TYPE)
          remove(KEY_LAST_QUEUE_ID)
          remove(KEY_LAST_QUEUE_LABEL)
          remove(KEY_LAST_QUEUE_TRACK_IDS)
        }
        apply()
      }
    } catch (_: Throwable) {}
  }

  private fun restorePlaybackProgress() {
    try {
      val prefs = progressPrefs ?: return
      val trackId = prefs.getString("last_track_id", null) ?: return
      val position = prefs.getFloat("last_position_sec", 0f)
      val savedQueueType = prefs.getString(KEY_LAST_QUEUE_TYPE, null)
      val savedQueueId = prefs.getString(KEY_LAST_QUEUE_ID, null)
      val savedQueueLabel = prefs.getString(KEY_LAST_QUEUE_LABEL, null)
      val savedQueueTrackIds = prefs.getString(KEY_LAST_QUEUE_TRACK_IDS, null)
        ?.split(',')
        ?.filter { it.isNotBlank() }
        .orEmpty()

      if (trackId.isNotBlank() && position >= 0f) {
        viewModelScope.launch {
          val matchedList = withTimeoutOrNull(15_000L) {
            _mediaList.first { list -> list.any { it.id == trackId } }
          } ?: return@launch
          val media = matchedList.find { it.id == trackId } ?: return@launch

          // Restore scoped queue context (Album / Artist / Favorites / All Songs) if still available
          if (_activeQueueContext.value == null &&
            !savedQueueType.isNullOrBlank() &&
            !savedQueueId.isNullOrBlank() &&
            !savedQueueLabel.isNullOrBlank() &&
            savedQueueTrackIds.isNotEmpty()
          ) {
            val queueType = LibraryQueueType.entries.firstOrNull { it.name == savedQueueType }
            if (queueType != null) {
              val byId = matchedList.associateBy { it.id }
              val restoredQueueTracks = savedQueueTrackIds.mapNotNull { byId[it] }
              if (restoredQueueTracks.isNotEmpty()) {
                _activeQueueContext.value = PlaybackQueueContext(
                  label = savedQueueLabel,
                  groupType = queueType,
                  groupId = savedQueueId,
                  tracks = restoredQueueTracks
                )
              }
            }
          }

          if (!hasUserInitiatedPlayback && !_isPlaying.value) {
            val shouldAutoResume = _isAutoResumeOnStartEnabled.value
            _currentMedia.value = media
            _currentPositionSec.value = position
            _isPlaying.value = shouldAutoResume
            val cfg = resolveConfigForMedia(media)
            val cachedRestorePath = preloadEngine?.getCachedFilePath(media.id)
              ?: media.localCachedPath?.takeIf { path ->
                path.isNotBlank() && File(path).let { it.exists() && it.length() > 0L }
              }
            val effectiveUrl = cachedRestorePath ?: media.mediaUrl
            if (effectiveUrl.isNotBlank()) {
              startEnginePlayback(
                item = media,
                effectiveUrl = effectiveUrl,
                usedCachedFile = cachedRestorePath,
                matchedConfig = cfg,
                autoPlay = shouldAutoResume,
                initialSeekSec = position,
                allowCacheFallback = shouldAutoResume
              )
            }
            if (media.lyrics.isEmpty()) {
              fetchTrackLyrics(media, cfg)
            }
            syncMediaSessionState()
          }
        }
      }
    } catch (_: Throwable) {}
  }

  // ===========================
  // 播放历史、自定义歌单与配置备份
  // ===========================

  private fun observePlayHistoryAndPlaylists() {
    val db = database ?: return
    historyObserveJobs.forEach { it.cancel() }
    historyObserveJobs.clear()
    playlistObserveJob?.cancel()

    historyObserveJobs += viewModelScope.launch {
      try {
        db.playHistoryDao().observeRecentHistory(50).collect { list ->
          _recentHistory.value = list
        }
      } catch (_: Throwable) {}
    }

    historyObserveJobs += viewModelScope.launch {
      try {
        db.playHistoryDao().observeMostPlayed(50).collect { list ->
          _mostPlayedHistory.value = list
        }
      } catch (_: Throwable) {}
    }

    playlistObserveJob = viewModelScope.launch {
      try {
        combine(
          db.customPlaylistDao().observeAllPlaylists(),
          db.customPlaylistDao().observeAllPlaylistTracks()
        ) { playlists, tracks ->
          val tracksByPlaylist = tracks.groupBy { it.playlistId }
          playlists.map { pl ->
            CustomPlaylistModel(
              id = pl.id,
              name = pl.name,
              createdAt = pl.createdAt,
              trackIds = tracksByPlaylist[pl.id]
                ?.sortedBy { it.addedAt }
                ?.map { it.trackId }
                .orEmpty()
            )
          }
        }.collect { models ->
          _customPlaylists.value = models
        }
      } catch (_: Throwable) {}
    }
  }

  fun clearPlayHistory() {
    _recentHistory.value = emptyList()
    _mostPlayedHistory.value = emptyList()
    viewModelScope.launch(Dispatchers.IO) {
      try {
        database?.playHistoryDao()?.clearAll()
      } catch (_: Throwable) {}
    }
  }

  fun createCustomPlaylist(name: String): String? {
    val cleanName = name.trim()
    if (cleanName.isBlank()) return null
    val newId = "pl_${System.currentTimeMillis()}_${Random.nextInt(1000, 9999)}"
    val now = System.currentTimeMillis()
    val model = CustomPlaylistModel(id = newId, name = cleanName, createdAt = now, trackIds = emptyList())
    _customPlaylists.value = listOf(model) + _customPlaylists.value
    viewModelScope.launch(Dispatchers.IO) {
      try {
        database?.customPlaylistDao()?.upsertPlaylist(
          CustomPlaylistEntity(id = newId, name = cleanName, createdAt = now)
        )
      } catch (_: Throwable) {}
    }
    return newId
  }

  fun deleteCustomPlaylist(playlistId: String) {
    if (playlistId.isBlank()) return
    _customPlaylists.value = _customPlaylists.value.filterNot { it.id == playlistId }
    if (_activeQueueContext.value?.groupId == playlistId) {
      clearActiveQueueContext()
    }
    viewModelScope.launch(Dispatchers.IO) {
      try {
        database?.customPlaylistDao()?.deletePlaylistWithTracks(playlistId)
      } catch (_: Throwable) {}
    }
  }

  fun addTrackToCustomPlaylist(playlistId: String, trackId: String) {
    addTracksToCustomPlaylist(playlistId, listOf(trackId))
  }

  fun addTracksToCustomPlaylist(playlistId: String, trackIds: List<String>) {
    val validIds = trackIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    if (playlistId.isBlank() || validIds.isEmpty()) return
    val existing = _customPlaylists.value.find { it.id == playlistId } ?: return
    val merged = (existing.trackIds + validIds).distinct()
    _customPlaylists.value = _customPlaylists.value.map {
      if (it.id == playlistId) it.copy(trackIds = merged) else it
    }
    viewModelScope.launch(Dispatchers.IO) {
      try {
        val dao = database?.customPlaylistDao() ?: return@launch
        val baseTime = System.currentTimeMillis()
        val entities = validIds.filterNot { existing.trackIds.contains(it) }.mapIndexed { idx, tid ->
          CustomPlaylistTrackEntity(
            playlistId = playlistId,
            trackId = tid,
            addedAt = baseTime + idx
          )
        }
        if (entities.isNotEmpty()) {
          dao.addTracks(entities)
        }
      } catch (_: Throwable) {}
    }
  }

  fun removeTrackFromCustomPlaylist(playlistId: String, trackId: String) {
    if (playlistId.isBlank() || trackId.isBlank()) return
    _customPlaylists.value = _customPlaylists.value.map {
      if (it.id == playlistId) it.copy(trackIds = it.trackIds.filterNot { id -> id == trackId }) else it
    }
    viewModelScope.launch(Dispatchers.IO) {
      try {
        database?.customPlaylistDao()?.removeTrack(playlistId, trackId)
      } catch (_: Throwable) {}
    }
  }

  fun exportBackupJson(): String {
    val payload = CarAppBackupPayload(
      webDavConfigs = _savedWebDavConfigs.value,
      favoriteTrackIds = _favoriteIds.value.toList().sorted(),
      customPlaylists = _customPlaylists.value.map { pl ->
        CustomPlaylistBackup(
          id = pl.id,
          name = pl.name,
          createdAt = pl.createdAt,
          trackIds = pl.trackIds
        )
      },
      selectedEqPresetId = _activeEqualizer.value.id,
      customEqPresets = EqualizerPresetRepository.getCustomPresets(),
      themePresetId = themeController.getManualBasePresetId(),
      isStealthNightMode = themeController.isManualStealthNightMode(),
      isAutoCoverThemeEnabled = isAutoCoverThemeEnabled.value,
      isAutoNightModeEnabled = isAutoNightModeEnabled.value,
      isLitePerformanceMode = isLitePerformanceMode.value,
      isAutoResumeOnStartEnabled = _isAutoResumeOnStartEnabled.value,
      isKeepScreenOnEnabled = _isKeepScreenOnEnabled.value,
      isAutoHideControlsBarEnabled = _isAutoHideControlsBarEnabled.value,
      isAudioFadeEnabled = _isAudioFadeEnabled.value,
      isReplayGainEnabled = _isReplayGainEnabled.value,
      isEqEnabled = _isEqEnabled.value,
      isAntiClippingEnabled = _isAntiClippingEnabled.value,
      stereoBalance = _stereoBalance.value,
      galaSensitivityName = _galaSensitivity.value.name,
      lyricFontSizeName = _lyricFontSize.value.name,
      appLanguageName = _appLanguage.value.name,
      playerSkinName = playerSkin.value.storageKey
    )
    return CarBackupManager.encodeToJson(payload)
  }

  fun importBackupJson(rawJson: String): Result<String> {
    val parsed = CarBackupManager.decodeFromJson(rawJson)
    val payload = parsed.getOrElse { err ->
      val msg = CarStrings.format(
        R.string.vm_backup_import_failed,
        "Backup import failed: %s",
        err.message ?: CarStrings.get(R.string.vm_backup_invalid_format, "Invalid backup file format")
      )
      showUsbBanner(msg)
      return Result.failure(err)
    }

    // 1. Restore WebDAV configs
    if (payload.webDavConfigs.isNotEmpty()) {
      payload.webDavConfigs.forEach { cfg ->
        try {
          repo?.saveConfig(cfg)
        } catch (_: Throwable) {}
      }
      if (repo != null) {
        loadPersistedWebDavConfigs()
        if (_activeWebDavConfig.value != null) {
          loadRemoteDirectory("/")
          syncCloudMusicLibrary(fullRescan = false)
        }
      } else {
        _savedWebDavConfigs.value = payload.webDavConfigs
        _activeWebDavConfig.value = payload.webDavConfigs.firstOrNull { it.isDefault } ?: payload.webDavConfigs.first()
        syncServersFromConfigs(payload.webDavConfigs)
      }
    }

    // 2. Restore Favorites
    val mergedFavs = (_favoriteIds.value + payload.favoriteTrackIds).toSet()
    _favoriteIds.value = mergedFavs
    _mediaList.value = _mediaList.value.map { item ->
      if (mergedFavs.contains(item.id)) item.copy(isFavorite = true) else item
    }
    if (mergedFavs.contains(_currentMedia.value.id)) {
      _currentMedia.value = _currentMedia.value.copy(isFavorite = true)
    }
    viewModelScope.launch(Dispatchers.IO) {
      try {
        val dao = database?.favoriteTrackDao()
        payload.favoriteTrackIds.forEach { id ->
          dao?.addFavorite(FavoriteTrackEntity(id))
        }
      } catch (_: Throwable) {}
    }

    // 3. Restore Custom Playlists
    if (payload.customPlaylists.isNotEmpty()) {
      val restoredModels = payload.customPlaylists.map { pl ->
        CustomPlaylistModel(id = pl.id, name = pl.name, createdAt = pl.createdAt, trackIds = pl.trackIds)
      }
      val existingIds = _customPlaylists.value.map { it.id }.toSet()
      val mergedPlaylists = _customPlaylists.value.map { existing ->
        restoredModels.find { it.id == existing.id } ?: existing
      } + restoredModels.filterNot { existingIds.contains(it.id) }
      _customPlaylists.value = mergedPlaylists

      viewModelScope.launch(Dispatchers.IO) {
        try {
          val dao = database?.customPlaylistDao() ?: return@launch
          payload.customPlaylists.forEach { pl ->
            dao.upsertPlaylist(CustomPlaylistEntity(id = pl.id, name = pl.name, createdAt = pl.createdAt))
            val baseTime = System.currentTimeMillis()
            val entries = pl.trackIds.mapIndexed { idx, tid ->
              CustomPlaylistTrackEntity(playlistId = pl.id, trackId = tid, addedAt = baseTime + idx)
            }
            if (entries.isNotEmpty()) {
              dao.addTracks(entries)
            }
          }
        } catch (_: Throwable) {}
      }
    }

    // 4. Restore Equalizer presets & active preset
    payload.customEqPresets.forEach { preset ->
      EqualizerPresetRepository.saveCustomPreset(preset)
    }
    refreshCustomEqPresets()
    payload.selectedEqPresetId?.let { targetEqId ->
      val matchedEq = EqualizerPresetRepository.getAllPresets().find { it.id == targetEqId }
        ?: payload.customEqPresets.find { it.id == targetEqId }
      if (matchedEq != null) {
        setEqualizerPreset(matchedEq)
      }
    }

    // 5. Restore Theme & Driving/Audio Preferences
    themeController.applyBackupThemePreferences(
      presetId = payload.themePresetId,
      isStealth = payload.isStealthNightMode,
      isAutoCover = payload.isAutoCoverThemeEnabled,
      isAutoNight = payload.isAutoNightModeEnabled,
      isLite = payload.isLitePerformanceMode,
      playerSkinKey = payload.playerSkinName
    )
    toggleAutoResumeOnStart(payload.isAutoResumeOnStartEnabled)
    toggleKeepScreenOn(payload.isKeepScreenOnEnabled)
    toggleAutoHideControlsBar(payload.isAutoHideControlsBarEnabled)
    toggleAudioFade(payload.isAudioFadeEnabled)
    toggleReplayGain(payload.isReplayGainEnabled)
    toggleEqEnabled(payload.isEqEnabled)
    toggleAntiClipping(payload.isAntiClippingEnabled)
    setStereoBalance(payload.stereoBalance)
    setGalaSensitivity(GalaSensitivity.fromName(payload.galaSensitivityName))
    LyricFontSize.entries.firstOrNull { it.name == payload.lyricFontSizeName }?.let {
      setLyricFontSize(it)
    }
    setAppLanguage(AppLanguage.fromStorageKey(payload.appLanguageName))

    val summary = CarStrings.format(
      R.string.vm_backup_import_success,
      "Backup restored (%d servers, %d favorites, %d playlists)",
      payload.webDavConfigs.size,
      payload.favoriteTrackIds.size,
      payload.customPlaylists.size
    )
    showUsbBanner(summary)
    return Result.success(summary)
  }

  private fun recordPlayHistory(item: MediaItem) {
    if (item.id.isBlank()) return
    viewModelScope.launch(Dispatchers.IO) {
      try {
        val dao = database?.playHistoryDao() ?: return@launch
        val existing = dao.getByTrackId(item.id)
        val newCount = (existing?.playCount ?: 0) + 1
        dao.upsert(
          PlayHistoryEntity(
            trackId = item.id,
            title = item.title,
            artist = item.artist,
            playCount = newCount,
            lastPlayedAt = System.currentTimeMillis()
          )
        )
      } catch (_: Throwable) {}
    }
  }

  // ===========================
  // 系统健康监控集成（按需启停）
  // ===========================

  private fun startHealthMonitor() {
    if (healthMonitorJob?.isActive == true) return
    healthMonitorJob = viewModelScope.launch {
      try {
        val ctx = CarApplication.safeContext ?: CarApplication.instance
        CarSystemHealthMonitor.startMonitoring(ctx)
        CarSystemHealthMonitor.health.collect { health ->
          _carHealth.value = health
        }
      } catch (_: Throwable) {}
    }
  }

  private fun stopHealthMonitor() {
    val job = healthMonitorJob ?: return
    job.cancel()
    healthMonitorJob = null
    try {
      CarSystemHealthMonitor.stopMonitoring()
    } catch (_: Throwable) {}
  }

  // ===========================
  // GPS 车速监控集成
  // ===========================

  fun startSpeedMonitorIfPermitted() {
    if (speedMonitorJob?.isActive == true) return
    speedMonitorJob = viewModelScope.launch {
      try {
        val ctx = CarApplication.safeContext ?: CarApplication.instance
        if (CarSpeedProvider.hasLocationPermission(ctx)) {
          withContext(Dispatchers.Main) {
            CarSpeedProvider.startListening(ctx)
          }
          CarSpeedProvider.telemetry.collect { liveTelemetry ->
            _drivingTelemetry.value = liveTelemetry
            _simulatedSpeedKmh.value = liveTelemetry.speedKmh
            applySpeedVolumeCompensation(liveTelemetry.speedKmh)
          }
        } else {
          _drivingTelemetry.value = _drivingTelemetry.value.copy(hasLocationPermission = false)
        }
      } catch (_: Throwable) {}
    }
  }

  // ===========================
  // 均衡器预设初始化与恢复
  // ===========================

  private fun initEqualizerPresetRepo() {
    try {
      val ctx = CarApplication.safeContext ?: CarApplication.instance
      EqualizerPresetRepository.init(ctx)
      refreshCustomEqPresets()
      val savedPreset = EqualizerPresetRepository.getSelectedPreset()
      _activeEqualizer.value = savedPreset
      playerEngine?.setEqualizerEnabled(_isEqEnabled.value)
      playerEngine?.setAntiClippingEnabled(_isAntiClippingEnabled.value)
      playerEngine?.applyEqualizerPreset(
        bands = savedPreset.bands,
        bassBoostStrength = savedPreset.bassBoost,
        surroundStrength = savedPreset.surroundStage,
        loudnessStrength = savedPreset.loudnessBoost
      )
    } catch (_: Throwable) {}
  }

  override fun onCleared() {
    CarPlaybackSessionBridge.unregisterDelegate(playbackCommandDelegate)
    if (!_isPlaying.value) {
      CarPlaybackSessionBridge.stopPlaybackService(CarApplication.safeContext)
    }
    persistPlaybackProgress(_currentMedia.value.id, _currentPositionSec.value)
    stopHealthMonitor()
    CarSpeedProvider.stopListening()
    cancelSleepTimer()
    usbBannerClearJob?.cancel()
    batchDownloadJob?.cancel()
    historyObserveJobs.forEach { it.cancel() }
    historyObserveJobs.clear()
    playlistObserveJob?.cancel()
    engineObserveJobs.forEach { it.cancel() }
    engineObserveJobs.clear()
    metadataResolver.cancelAll()
    themeController.cancel()
    cloudScanJob?.cancel()
    cloudDbObserveJob?.cancel()
    speedMonitorJob?.cancel()
    super.onCleared()
  }

  companion object {
    const val CUSTOM_EQ_PRESET_ID = "custom"
    private const val KEY_AUTO_RESUME_ON_START = "auto_resume_on_start"
    private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
    private const val KEY_AUTO_HIDE_CONTROLS_BAR = "auto_hide_controls_bar"
    private const val KEY_AUDIO_FADE_ENABLED = "audio_fade_enabled"
    private const val KEY_REPLAY_GAIN_ENABLED = "replay_gain_enabled"
    private const val KEY_EQ_ENABLED = "eq_enabled"
    private const val KEY_ANTI_CLIPPING_ENABLED = "anti_clipping_enabled"
    private const val KEY_STEREO_BALANCE = "stereo_balance"
    private const val KEY_GALA_SENSITIVITY = "gala_sensitivity"
    private const val KEY_LYRIC_FONT_SIZE = "lyric_font_size"
    private const val KEY_LAST_PLAYBACK_MODE = "last_playback_mode"
    private const val KEY_LAST_QUEUE_TYPE = "last_queue_type"
    private const val KEY_LAST_QUEUE_ID = "last_queue_id"
    private const val KEY_LAST_QUEUE_LABEL = "last_queue_label"
    private const val KEY_LAST_QUEUE_TRACK_IDS = "last_queue_track_ids"
  }
}
