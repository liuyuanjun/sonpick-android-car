package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.model.LibraryQueueType
import com.example.model.MediaSource
import com.example.scanner.LocalMediaScanner
import com.example.ui.components.CarAmbientWaveBackground
import com.example.ui.components.CarControlsBar
import com.example.ui.components.CarSideNavBar
import com.example.ui.components.HudDrivingView
import com.example.ui.components.LyricView
import com.example.ui.components.PlaylistDrawer
import com.example.ui.components.VideoPlayerView
import com.example.ui.components.VinylDiscView
import com.example.ui.dialogs.CarHealthDialog
import com.example.ui.dialogs.CarThemeDialog
import com.example.ui.dialogs.EqualizerSheet
import com.example.ui.dialogs.SleepTimerDialog
import com.example.ui.screens.MusicLibraryScreen
import com.example.ui.screens.PrivateCloudScreen
import com.example.ui.screens.WebDavConfigScreen
import com.example.viewmodel.CarPlayerViewModel
import com.example.viewmodel.ViewMode

/**
 * First-Principles 1024x600 Automotive Master Interface.
 *
 * Architecture:
 * - Left Navigation Rail (76dp): Ergonomic, blind-accessible command center (Music, Playlist, Cloud, EQ, Theme, Health).
 * - Centralized Operations: Frees up vertical height (+64px) on 600px displays by eliminating the bulky TopBar.
 * - Frameless Luxury: No dated rectangular stroke borders; surfaces float on deep ambient gradients.
 * - Stage Ratio: 40% Vinyl with 142dp golden ratio cover + 60% Frameless Lyric stream.
 */
@Composable
fun CarPlayerMainScreen(
  viewModel: CarPlayerViewModel,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val currentMedia by viewModel.currentMedia.collectAsState()
  val isPlaying by viewModel.isPlaying.collectAsState()
  val currentPos by viewModel.currentPositionSec.collectAsState()
  val bufferedPos by viewModel.bufferedPositionSec.collectAsState()
  val playbackMode by viewModel.playbackMode.collectAsState()
  val volume by viewModel.volume.collectAsState()
  val isMuted by viewModel.isMuted.collectAsState()
  val isReverseMuted by viewModel.isReverseMuted.collectAsState()
  val carHealth by viewModel.carHealth.collectAsState()
  val viewMode by viewModel.currentViewMode.collectAsState()
  val sourceFilter by viewModel.sourceFilter.collectAsState()
  val allMediaList by viewModel.mediaList.collectAsState()
  val mediaList = remember(allMediaList, sourceFilter) {
    if (sourceFilter == null) allMediaList else allMediaList.filter { it.source == sourceFilter }
  }
  val sourceCounts = remember(allMediaList) {
    mapOf(
      null to allMediaList.size,
      MediaSource.U_DISK to allMediaList.count { it.source == MediaSource.U_DISK },
      MediaSource.WEBDAV to allMediaList.count { it.source == MediaSource.WEBDAV },
      MediaSource.LOCAL to allMediaList.count { it.source == MediaSource.LOCAL }
    )
  }
  val speedKmh by viewModel.simulatedSpeedKmh.collectAsState()

  val mediaPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) { grants ->
    if (grants.values.any { it }) {
      viewModel.scanLocalMedia()
    } else {
      viewModel.setScanWarning("需要存储/音频读取权限才能扫描本地与U盘音乐")
    }
  }

  val triggerLocalAndUsbScan = {
    if (LocalMediaScanner.hasMediaReadPermission(context)) {
      viewModel.scanLocalMedia()
    } else {
      mediaPermissionLauncher.launch(LocalMediaScanner.requiredMediaPermissions())
    }
  }

  val showPlaylistDrawer by viewModel.showPlaylistDrawer.collectAsState()
  val showMusicLibrary by viewModel.showMusicLibrary.collectAsState()
  val activeQueueContext by viewModel.activeQueueContext.collectAsState()
  val showWebDavSheet by viewModel.showWebDavSheet.collectAsState()
  val showWebDavConfigScreen by viewModel.showWebDavConfigScreen.collectAsState()
  val savedWebDavConfigs by viewModel.savedWebDavConfigs.collectAsState()
  val activeWebDavConfig by viewModel.activeWebDavConfig.collectAsState()
  val webDavTestState by viewModel.webDavTestState.collectAsState()
  val currentRemotePath by viewModel.currentRemotePath.collectAsState()
  val remoteDirectoryResult by viewModel.remoteDirectoryResult.collectAsState()
  val isRemoteLoading by viewModel.isRemoteLoading.collectAsState()
  val remoteFilter by viewModel.remoteFilter.collectAsState()
  val showEqualizerSheet by viewModel.showEqualizerSheet.collectAsState()
  val showHealthDialog by viewModel.showCarHealthDialog.collectAsState()
  val showThemeDialog by viewModel.showThemeDialog.collectAsState()
  val currentTheme by viewModel.currentTheme.collectAsState()
  val isAutoCoverThemeEnabled by viewModel.isAutoCoverThemeEnabled.collectAsState()
  val isCoverThemeApplied by viewModel.isCoverThemeApplied.collectAsState()
  val isLitePerformanceMode by viewModel.isLitePerformanceMode.collectAsState()
  val webDavServers by viewModel.webDavServers.collectAsState()
  val activeEqualizer by viewModel.activeEqualizer.collectAsState()
  val isGaplessEnabled by viewModel.isGaplessPreloadEnabled.collectAsState()
  val preloadStatus by viewModel.preloadStatus.collectAsState()
  val totalZeroGapHandoffs by viewModel.totalZeroGapHandoffs.collectAsState()
  val totalLatencySavedMs by viewModel.totalLatencySavedMs.collectAsState()
  val preloadedTrackId by viewModel.currentPreloadedTrackId.collectAsState()
  val isScanningLocal by viewModel.isScanningLocal.collectAsState()
  val scanMessage by viewModel.scanMessage.collectAsState()
  val cloudScanProgress by viewModel.cloudScanProgress.collectAsState()
  val autoCacheWhilePlaying by viewModel.autoCacheWhilePlaying.collectAsState()
  val maxCacheSizeMb by viewModel.maxCacheSizeMb.collectAsState()
  val currentCacheSizeMb by viewModel.currentCacheSizeMb.collectAsState()
  val cachedTrackIds by viewModel.cachedTrackIds.collectAsState()
  val downloadingTrackId by viewModel.downloadingTrackId.collectAsState()
  val downloadProgressPercent by viewModel.downloadProgressPercent.collectAsState()
  val favoriteIds by viewModel.favoriteIds.collectAsState()
  val lyricOffsetMs by viewModel.lyricOffsetMs.collectAsState()
  val showSleepTimerDialog by viewModel.showSleepTimerDialog.collectAsState()
  val isSleepTimerActive by viewModel.isSleepTimerActive.collectAsState()
  val sleepTimerRemainingMin by viewModel.sleepTimerRemainingMin.collectAsState()

  if (showPlaylistDrawer && !showWebDavSheet && !showWebDavConfigScreen) {
    BackHandler { viewModel.togglePlaylistDrawer(false) }
  }

  // Full-bleed root Box with subtle layered automotive wave backdrop
  Box(
    modifier = modifier.fillMaxSize()
  ) {
    CarAmbientWaveBackground(
      isPlaying = isPlaying,
      isLiteMode = isLitePerformanceMode
    )
  Row(
    modifier = Modifier
      .fillMaxSize()
      .windowInsetsPadding(WindowInsets.safeDrawing)
  ) {
    // 1. Left Ergonomic Automotive Side Navigation Rail (76dp)
    CarSideNavBar(
      currentViewMode = viewMode,
      isReverseMuted = isReverseMuted,
      carHealth = carHealth,
      isPlaylistOpen = showPlaylistDrawer,
      isMusicLibraryOpen = showMusicLibrary,
      isSleepTimerActive = isSleepTimerActive,
      sleepTimerMinutes = sleepTimerRemainingMin,
      onViewModeChange = { viewModel.setViewMode(it) },
      onTogglePlaylist = { viewModel.togglePlaylistDrawer() },
      onToggleMusicLibrary = { viewModel.toggleMusicLibrary() },
      onOpenWebDav = { viewModel.toggleWebDavSheet(true) },
      onOpenEqualizer = { viewModel.toggleEqualizerSheet(true) },
      onOpenTheme = { viewModel.toggleThemeDialog(true) },
      onOpenHealthDialog = { viewModel.toggleCarHealthDialog(true) },
      onOpenSleepTimer = { viewModel.toggleSleepTimerDialog(true) },
      onToggleReverseGear = { viewModel.toggleReverseGearMute() }
    )

    // 2. Main Display Area: Stage + Bottom Controls Bar
    Column(
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight()
    ) {
      BoxWithConstraints(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
      ) {
        val isWideLayout = maxWidth >= 580.dp

        when (viewMode) {
          ViewMode.MUSIC -> {
            if (isWideLayout) {
              // Automotive Horizontal Dual-Pane (Vinyl 40% + Frameless Lyrics 60%)
              Row(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(horizontal = 8.dp, vertical = 4.dp)
              ) {
                Box(
                  modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight(),
                  contentAlignment = Alignment.Center
                ) {
                  VinylDiscView(
                    mediaItem = currentMedia,
                    isPlaying = isPlaying,
                    isLiteMode = isLitePerformanceMode
                  )
                }

                Box(
                  modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight()
                    .padding(start = 6.dp)
                ) {
                  LyricView(
                    lyrics = currentMedia.lyrics,
                    currentPositionSec = currentPos,
                    isPlaying = isPlaying,
                    onSeekTo = { viewModel.seekTo(it) },
                    lyricOffsetMs = lyricOffsetMs,
                    onAdjustOffset = { viewModel.adjustLyricOffset(it) },
                    onResetOffset = { viewModel.resetLyricOffset() }
                  )
                }
              }
            } else {
              // Compact Vertical Layout
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(8.dp)
              ) {
                Box(
                  modifier = Modifier
                    .weight(0.45f)
                    .fillMaxWidth(),
                  contentAlignment = Alignment.Center
                ) {
                  VinylDiscView(
                    mediaItem = currentMedia,
                    isPlaying = isPlaying,
                    isLiteMode = isLitePerformanceMode
                  )
                }

                Box(
                  modifier = Modifier
                    .weight(0.55f)
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                ) {
                  LyricView(
                    lyrics = currentMedia.lyrics,
                    currentPositionSec = currentPos,
                    isPlaying = isPlaying,
                    onSeekTo = { viewModel.seekTo(it) },
                    lyricOffsetMs = lyricOffsetMs,
                    onAdjustOffset = { viewModel.adjustLyricOffset(it) },
                    onResetOffset = { viewModel.resetLyricOffset() }
                  )
                }
              }
            }
          }

          ViewMode.VIDEO -> {
            VideoPlayerView(
              mediaItem = currentMedia,
              isPlaying = isPlaying,
              currentPositionSec = currentPos,
              onPlayPauseToggle = { viewModel.togglePlayPause() },
              onSeekRelative = { delta -> viewModel.seekTo(currentPos + delta) }
            )
          }

          ViewMode.HUD_DRIVING -> {
            HudDrivingView(
              mediaItem = currentMedia,
              isPlaying = isPlaying,
              simulatedSpeedKmh = speedKmh,
              onPlayPauseToggle = { viewModel.togglePlayPause() },
              onPrevious = { viewModel.playPrevious() },
              onNext = { viewModel.playNext() }
            )
          }
        }

        // Full-Screen Music Library (Albums & Artists) inside main display stage
        androidx.compose.animation.AnimatedVisibility(
          visible = showMusicLibrary,
          enter = slideInHorizontally(initialOffsetX = { it / 4 }) + fadeIn(),
          exit = slideOutHorizontally(targetOffsetX = { it / 4 }) + fadeOut(),
          modifier = Modifier.fillMaxSize()
        ) {
          MusicLibraryScreen(
            mediaList = mediaList,
            currentMedia = currentMedia,
            isPlaying = isPlaying,
            selectedSource = sourceFilter,
            sourceCounts = sourceCounts,
            activeQueueContext = activeQueueContext,
            favoriteIds = favoriteIds,
            isTrackPreloaded = { viewModel.isTrackPreloaded(it) || it == preloadedTrackId },
            onSelectSource = { viewModel.setSourceFilter(it) },
            onPlayAlbum = { album, startTrack, shuffle ->
              viewModel.playFromQueue(
                tracks = album.tracks,
                startTrack = startTrack,
                label = "专辑 · ${album.name}",
                groupType = LibraryQueueType.ALBUM,
                groupId = album.id,
                shuffle = shuffle
              )
            },
            onPlayArtist = { artist, startTrack, shuffle ->
              viewModel.playFromQueue(
                tracks = artist.tracks,
                startTrack = startTrack,
                label = "艺术家 · ${artist.name}",
                groupType = LibraryQueueType.ARTIST,
                groupId = artist.id,
                shuffle = shuffle
              )
            },
            onToggleFavorite = { viewModel.toggleFavorite(it) },
            onScanLocalMedia = { triggerLocalAndUsbScan() },
            onOpenPrivateCloud = { viewModel.toggleWebDavSheet(true) },
            onClose = { viewModel.toggleMusicLibrary(false) }
          )
        }

        // Slide-in Playlist Drawer from Right
        androidx.compose.animation.AnimatedVisibility(
          visible = showPlaylistDrawer,
          enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
          exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
          modifier = Modifier.align(Alignment.CenterEnd)
        ) {
          PlaylistDrawer(
            mediaList = mediaList,
            currentMedia = currentMedia,
            isPlaying = isPlaying,
            selectedSource = sourceFilter,
            sourceCounts = sourceCounts,
            favoriteIds = favoriteIds,
            isTrackPreloaded = { viewModel.isTrackPreloaded(it) || it == preloadedTrackId },
            isScanning = isScanningLocal,
            scanMessage = scanMessage,
            isCloudScanning = cloudScanProgress.isScanning,
            cloudScanMessage = if (cloudScanProgress.isScanning) cloudScanProgress.message else null,
            onScanMedia = { triggerLocalAndUsbScan() },
            onSyncCloud = { viewModel.syncCloudMusicLibrary(fullRescan = true) },
            onSelectSource = { viewModel.setSourceFilter(it) },
            onSelectTrack = {
              viewModel.selectMediaFromGlobalLibrary(it)
              viewModel.togglePlaylistDrawer(false)
            },
            onToggleFavorite = { viewModel.toggleFavorite(it) },
            activeQueueContext = activeQueueContext,
            onClearActiveQueue = { viewModel.clearActiveQueueContext() },
            onClose = { viewModel.togglePlaylistDrawer(false) },
            modifier = Modifier.width(if (isWideLayout) 360.dp else maxWidth * 0.9f)
          )
        }
      }

      // Bottom Floating Controls Bar (Frameless, Sleek)
      if (viewMode != ViewMode.HUD_DRIVING) {
        CarControlsBar(
          isPlaying = isPlaying,
          currentPositionSec = currentPos,
          bufferedPositionSec = bufferedPos,
          durationSec = currentMedia.durationSec,
          playbackMode = playbackMode,
          volume = volume,
          isMuted = isMuted,
          isReverseMuted = isReverseMuted,
          onPlayPauseToggle = { viewModel.togglePlayPause() },
          onPrevious = { viewModel.playPrevious() },
          onNext = { viewModel.playNext() },
          onSeek = { viewModel.seekTo(it) },
          onTogglePlaybackMode = { viewModel.togglePlaybackMode() },
          onVolumeChange = { viewModel.setVolume(it) },
          onToggleMute = { viewModel.toggleMute() },
          onTogglePlaylistDrawer = { viewModel.togglePlaylistDrawer() }
        )
      }
    }
  }

  // Full-Screen Private Cloud Music Center (replaces modal AlertDialog popup)
  AnimatedVisibility(
    visible = showWebDavSheet,
    enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
    exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
  ) {
    PrivateCloudScreen(
      servers = webDavServers,
      savedConfigs = savedWebDavConfigs,
      onAddServer = { name, url, user, pass ->
        viewModel.addWebDavServer(name, url, user, pass)
      },
      onUpdateServer = { serverId, name, url, user, pass ->
        viewModel.updateWebDavServer(serverId, name, url, user, pass)
      },
      onToggleServer = { serverId ->
        viewModel.toggleServerConnection(serverId)
      },
      onDeleteServer = { serverId ->
        viewModel.deleteWebDavServer(serverId)
      },
      onClearAllServers = {
        viewModel.clearAllWebDavServers()
      },
      onPlayRemoteMedia = { mediaItem ->
        viewModel.selectMedia(mediaItem)
      },
      currentPath = currentRemotePath,
      directoryResult = remoteDirectoryResult,
      isLoading = isRemoteLoading,
      filter = remoteFilter,
      cloudMediaList = allMediaList.filter { it.source == MediaSource.WEBDAV },
      cloudScanProgress = cloudScanProgress,
      onSyncCloudLibrary = { full -> viewModel.syncCloudMusicLibrary(full) },
      onNavigateToFolder = { viewModel.navigateToRemoteFolder(it) },
      onNavigateUp = { viewModel.navigateUpRemoteFolder() },
      onRefreshDirectory = { viewModel.loadRemoteDirectory() },
      onSelectFilter = { viewModel.setRemoteFilter(it) },
      onAddAllToPlaylist = { viewModel.addAllRemoteMediaToPlaylist(it) },
      cachedTrackIds = cachedTrackIds,
      downloadingTrackId = downloadingTrackId,
      downloadProgressPercent = downloadProgressPercent,
      cacheSizeMb = currentCacheSizeMb,
      maxCacheSizeMb = maxCacheSizeMb,
      autoCacheWhilePlaying = autoCacheWhilePlaying,
      onDownloadTrackForOffline = { viewModel.downloadTrackForOffline(it) },
      onRemoveTrackFromCache = { viewModel.removeTrackFromOfflineCache(it) },
      onSelectMaxCacheSizeMb = { viewModel.setMaxCacheSizeMb(it) },
      onToggleAutoCacheWhilePlaying = { viewModel.toggleAutoCacheWhilePlaying() },
      onClearAudioCache = { viewModel.clearAudioPreloadCache() },
      onOpenConfigScreen = {
        viewModel.toggleWebDavSheet(false)
        viewModel.toggleWebDavConfigScreen(true)
      },
      onClose = { viewModel.toggleWebDavSheet(false) }
    )
  }

  // Full-Screen Private Cloud Configuration & Speed Verification Screen
  AnimatedVisibility(
    visible = showWebDavConfigScreen,
    enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
    exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
  ) {
    WebDavConfigScreen(
      savedConfigs = savedWebDavConfigs,
      activeConfig = activeWebDavConfig,
      testState = webDavTestState,
      onVerifyConnectivity = { url, user, pass ->
        viewModel.testWebDavConnectivity(url, user, pass)
      },
      onResetTestState = { viewModel.resetWebDavTestState() },
      onSaveConfig = { config ->
        viewModel.saveWebDavConfig(config)
      },
      onDeleteConfig = { id ->
        viewModel.deleteWebDavConfig(id)
      },
      onSetActiveConfig = { id ->
        viewModel.setActiveWebDavConfig(id)
      },
      onBrowseRemoteFiles = {
        viewModel.toggleWebDavConfigScreen(false)
        viewModel.toggleWebDavSheet(true)
      },
      onClose = { viewModel.toggleWebDavConfigScreen(false) }
    )
  }

  // Equalizer Tuning Modal Sheet
  if (showEqualizerSheet) {
    EqualizerSheet(
      activePreset = activeEqualizer,
      onSelectPreset = { viewModel.setEqualizerPreset(it) },
      onDismiss = { viewModel.toggleEqualizerSheet(false) }
    )
  }

  // Hardware Optimization & Gapless Relay Health Dialog
  if (showHealthDialog) {
    CarHealthDialog(
      health = carHealth,
      isGaplessEnabled = isGaplessEnabled,
      preloadStatus = preloadStatus,
      cacheSizeMb = currentCacheSizeMb,
      maxCacheSizeMb = maxCacheSizeMb,
      cachedTracksCount = cachedTrackIds.size,
      autoCacheWhilePlaying = autoCacheWhilePlaying,
      isLitePerformanceMode = isLitePerformanceMode,
      isLegacyHardwareDetected = viewModel.isLegacyHardwareDetected,
      totalZeroGapHandoffs = totalZeroGapHandoffs,
      totalLatencySavedMs = totalLatencySavedMs,
      onToggleGapless = { viewModel.toggleGaplessPreload() },
      onToggleAutoCacheWhilePlaying = { viewModel.toggleAutoCacheWhilePlaying() },
      onToggleLitePerformanceMode = { viewModel.toggleLitePerformanceMode() },
      onSelectMaxCacheSizeMb = { viewModel.setMaxCacheSizeMb(it) },
      onClearCache = { viewModel.clearAudioPreloadCache() },
      onDismiss = { viewModel.toggleCarHealthDialog(false) }
    )
  }

  // Automotive Cabin Atmosphere & Theme Customization Dialog
  if (showThemeDialog) {
    CarThemeDialog(
      currentTheme = currentTheme,
      isAutoCoverThemeEnabled = isAutoCoverThemeEnabled,
      isCoverThemeApplied = isCoverThemeApplied,
      onToggleAutoCoverTheme = { viewModel.toggleAutoCoverTheme() },
      onSelectPreset = { viewModel.selectThemePreset(it) },
      onToggleStealthNightMode = { viewModel.toggleStealthNightMode() },
      onSetCustomAccent = { viewModel.setCustomAccent(it) },
      onResetDefault = { viewModel.resetToDefaultTheme() },
      onDismiss = { viewModel.toggleThemeDialog(false) }
    )
  }

  // 睡眠定时对话框
  if (showSleepTimerDialog) {
    SleepTimerDialog(
      remainingMinutes = sleepTimerRemainingMin,
      isTimerActive = isSleepTimerActive,
      onSetTimer = { viewModel.startSleepTimer(it) },
      onCancelTimer = { viewModel.cancelSleepTimer() },
      onDismiss = { viewModel.toggleSleepTimerDialog(false) }
    )
  }
  }
}
