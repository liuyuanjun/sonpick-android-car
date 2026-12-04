package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.example.ui.dialogs.CarPerformanceSettingsContent
import com.example.ui.dialogs.CarThemeDialog
import com.example.ui.dialogs.EqualizerSheet
import com.example.ui.dialogs.SleepTimerDialog
import com.example.ui.screens.CarSettingsScreen
import com.example.ui.screens.MusicLibraryScreen
import com.example.ui.screens.PrivateCloudScreen
import com.example.ui.screens.WebDavConfigScreen
import com.example.viewmodel.CarPlayerViewModel
import com.example.viewmodel.ViewMode

/**
 * First-Principles 1024x600 Automotive Master Interface.
 *
 * Performance Architecture:
 * - High-frequency flows (`currentPositionSec`, `bufferedPositionSec`, `carHealth`, `simulatedSpeedKmh`)
 *   are collected inside isolated sub-composables so the navigation rail, background, and dialogs
 *   never recompose on every 400ms progress tick or 1.5s telemetry sample.
 * - Uses lifecycle-aware collection (`collectAsStateWithLifecycle`) so backgrounded activities
 *   stop observing UI streams automatically.
 */
@Composable
fun CarPlayerMainScreen(
  viewModel: CarPlayerViewModel,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val currentMedia by viewModel.currentMedia.collectAsStateWithLifecycle()
  val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
  val isReverseMuted by viewModel.isReverseMuted.collectAsStateWithLifecycle()
  val viewMode by viewModel.currentViewMode.collectAsStateWithLifecycle()
  val sourceFilter by viewModel.sourceFilter.collectAsStateWithLifecycle()
  val allMediaList by viewModel.mediaList.collectAsStateWithLifecycle()
  val mediaList = remember(allMediaList, sourceFilter) {
    if (sourceFilter == null) allMediaList else allMediaList.filter { it.source == sourceFilter }
  }
  val cloudMediaList = remember(allMediaList) {
    allMediaList.filter { it.source == MediaSource.WEBDAV }
  }
  val sourceCounts = remember(allMediaList) {
    mapOf(
      null to allMediaList.size,
      MediaSource.U_DISK to allMediaList.count { it.source == MediaSource.U_DISK },
      MediaSource.WEBDAV to allMediaList.count { it.source == MediaSource.WEBDAV },
      MediaSource.LOCAL to allMediaList.count { it.source == MediaSource.LOCAL }
    )
  }

  val mediaPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) { grants ->
    if (grants.values.any { it }) {
      viewModel.scanLocalMedia()
    } else {
      viewModel.setScanWarning("需要存储/音频读取权限才能扫描本地与U盘音乐")
    }
  }

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { /* Service gracefully handles granted or denied state */ }

  val locationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      viewModel.startSpeedMonitorIfPermitted()
    }
  }

  var hasRequestedNotificationPermission by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(isPlaying) {
    if (
      isPlaying &&
      !hasRequestedNotificationPermission &&
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    ) {
      hasRequestedNotificationPermission = true
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  var hasRequestedLocationForHud by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(viewMode) {
    if (viewMode == ViewMode.HUD_DRIVING) {
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
      ) == PackageManager.PERMISSION_GRANTED
      if (granted) {
        viewModel.startSpeedMonitorIfPermitted()
      } else if (!hasRequestedLocationForHud) {
        hasRequestedLocationForHud = true
        locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
      }
    }
  }

  val triggerLocalAndUsbScan = {
    if (LocalMediaScanner.hasMediaReadPermission(context)) {
      viewModel.scanLocalMedia()
    } else {
      mediaPermissionLauncher.launch(LocalMediaScanner.requiredMediaPermissions())
    }
  }

  val showPlaylistDrawer by viewModel.showPlaylistDrawer.collectAsStateWithLifecycle()
  val showMusicLibrary by viewModel.showMusicLibrary.collectAsStateWithLifecycle()
  val showSettingsCenter by viewModel.showSettingsCenter.collectAsStateWithLifecycle()
  val activeSettingsTab by viewModel.activeSettingsTab.collectAsStateWithLifecycle()
  val activeQueueContext by viewModel.activeQueueContext.collectAsStateWithLifecycle()
  val showWebDavSheet by viewModel.showWebDavSheet.collectAsStateWithLifecycle()
  val showWebDavConfigScreen by viewModel.showWebDavConfigScreen.collectAsStateWithLifecycle()
  val savedWebDavConfigs by viewModel.savedWebDavConfigs.collectAsStateWithLifecycle()
  val activeWebDavConfig by viewModel.activeWebDavConfig.collectAsStateWithLifecycle()
  val webDavTestState by viewModel.webDavTestState.collectAsStateWithLifecycle()
  val currentRemotePath by viewModel.currentRemotePath.collectAsStateWithLifecycle()
  val remoteDirectoryResult by viewModel.remoteDirectoryResult.collectAsStateWithLifecycle()
  val isRemoteLoading by viewModel.isRemoteLoading.collectAsStateWithLifecycle()
  val remoteFilter by viewModel.remoteFilter.collectAsStateWithLifecycle()
  val showEqualizerSheet by viewModel.showEqualizerSheet.collectAsStateWithLifecycle()
  val showHealthDialog by viewModel.showCarHealthDialog.collectAsStateWithLifecycle()
  val showThemeDialog by viewModel.showThemeDialog.collectAsStateWithLifecycle()
  val currentTheme by viewModel.currentTheme.collectAsStateWithLifecycle()
  val isAutoCoverThemeEnabled by viewModel.isAutoCoverThemeEnabled.collectAsStateWithLifecycle()
  val isCoverThemeApplied by viewModel.isCoverThemeApplied.collectAsStateWithLifecycle()
  val isLitePerformanceMode by viewModel.isLitePerformanceMode.collectAsStateWithLifecycle()
  val webDavServers by viewModel.webDavServers.collectAsStateWithLifecycle()
  val activeEqualizer by viewModel.activeEqualizer.collectAsStateWithLifecycle()
  val preloadedTrackId by viewModel.currentPreloadedTrackId.collectAsStateWithLifecycle()
  val isScanningLocal by viewModel.isScanningLocal.collectAsStateWithLifecycle()
  val scanMessage by viewModel.scanMessage.collectAsStateWithLifecycle()
  val cloudScanProgress by viewModel.cloudScanProgress.collectAsStateWithLifecycle()
  val autoCacheWhilePlaying by viewModel.autoCacheWhilePlaying.collectAsStateWithLifecycle()
  val maxCacheSizeMb by viewModel.maxCacheSizeMb.collectAsStateWithLifecycle()
  val currentCacheSizeMb by viewModel.currentCacheSizeMb.collectAsStateWithLifecycle()
  val cachedTrackIds by viewModel.cachedTrackIds.collectAsStateWithLifecycle()
  val downloadingTrackId by viewModel.downloadingTrackId.collectAsStateWithLifecycle()
  val downloadProgressPercent by viewModel.downloadProgressPercent.collectAsStateWithLifecycle()
  val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
  val showSleepTimerDialog by viewModel.showSleepTimerDialog.collectAsStateWithLifecycle()
  val isSleepTimerActive by viewModel.isSleepTimerActive.collectAsStateWithLifecycle()
  val sleepTimerRemainingMin by viewModel.sleepTimerRemainingMin.collectAsStateWithLifecycle()

  val isNowPlayingStageActive = viewMode == ViewMode.MUSIC &&
    !showMusicLibrary &&
    !showSettingsCenter &&
    !showPlaylistDrawer &&
    !showWebDavSheet &&
    !showWebDavConfigScreen

  val hasDismissibleOverlayOrSubMode = showSleepTimerDialog ||
    showThemeDialog ||
    showHealthDialog ||
    showEqualizerSheet ||
    showWebDavConfigScreen ||
    showWebDavSheet ||
    showPlaylistDrawer ||
    showSettingsCenter ||
    showMusicLibrary ||
    viewMode != ViewMode.MUSIC

  BackHandler(enabled = hasDismissibleOverlayOrSubMode) {
    viewModel.dismissTopOverlay()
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
      // 1. Streamlined Zero-Scroll Left Navigation Rail (76dp, 4 primary items + monogram Home badge)
      CarSideNavBar(
        currentViewMode = viewMode,
        isNowPlayingActive = isNowPlayingStageActive,
        isMusicLibraryOpen = showMusicLibrary,
        isWebDavOpen = showWebDavSheet || showWebDavConfigScreen,
        isSettingsOpen = showSettingsCenter,
        isReverseMuted = isReverseMuted,
        isSleepTimerActive = isSleepTimerActive,
        sleepTimerMinutes = sleepTimerRemainingMin,
        onReturnToNowPlaying = { viewModel.returnToNowPlaying() },
        onToggleMusicLibrary = { viewModel.toggleMusicLibrary() },
        onOpenWebDav = { viewModel.toggleWebDavSheet(true) },
        onToggleHudDriving = { viewModel.toggleHudDrivingMode() },
        onToggleSettings = { viewModel.toggleSettingsCenter() }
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

          MainPlaybackStage(
            viewModel = viewModel,
            viewMode = viewMode,
            isWideLayout = isWideLayout,
            isPlaying = isPlaying,
            isLitePerformanceMode = isLitePerformanceMode
          )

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
              onClose = { viewModel.toggleMusicLibrary(false) },
              isLiteMode = isLitePerformanceMode,
              onPlayTrackList = { tracks, startTrack, label, groupType, groupId, shuffle ->
                viewModel.playFromQueue(
                  tracks = tracks,
                  startTrack = startTrack,
                  label = label,
                  groupType = groupType,
                  groupId = groupId,
                  shuffle = shuffle
                )
              },
              onReturnToNowPlaying = { viewModel.returnToNowPlaying() }
            )
          }

          // Embedded Automotive Settings Center inside main display stage (keeps rail & bottom bar visible)
          androidx.compose.animation.AnimatedVisibility(
            visible = showSettingsCenter,
            enter = slideInHorizontally(initialOffsetX = { it / 5 }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it / 5 }) + fadeOut(),
            modifier = Modifier.fillMaxSize()
          ) {
            CarSettingsScreen(
              activeTab = activeSettingsTab,
              activeEqualizer = activeEqualizer,
              currentTheme = currentTheme,
              isAutoCoverThemeEnabled = isAutoCoverThemeEnabled,
              isCoverThemeApplied = isCoverThemeApplied,
              isLitePerformanceMode = isLitePerformanceMode,
              isSleepTimerActive = isSleepTimerActive,
              sleepTimerRemainingMin = sleepTimerRemainingMin,
              isReverseMuted = isReverseMuted,
              onSelectTab = { viewModel.selectSettingsTab(it) },
              onSelectEqualizerPreset = { viewModel.setEqualizerPreset(it) },
              onToggleAutoCoverTheme = { viewModel.toggleAutoCoverTheme() },
              onSelectThemePreset = { viewModel.selectThemePreset(it) },
              onToggleStealthNightMode = { viewModel.toggleStealthNightMode() },
              onSetCustomAccent = { viewModel.setCustomAccent(it) },
              onResetDefaultTheme = { viewModel.resetToDefaultTheme() },
              onSetSleepTimer = { viewModel.startSleepTimer(it) },
              onCancelSleepTimer = { viewModel.cancelSleepTimer() },
              onToggleReverseGear = { viewModel.toggleReverseGearMute() },
              onClose = { viewModel.toggleSettingsCenter(false) },
              performanceContent = {
                CarPerformanceSettingsTabHost(viewModel = viewModel)
              }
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

        // Bottom Floating Controls Bar (hidden in HUD Driving & Music Library to maximize browse area)
        if (viewMode != ViewMode.HUD_DRIVING && !showMusicLibrary) {
          BottomControlsHost(
            viewModel = viewModel,
            isNowPlayingStageActive = isNowPlayingStageActive,
            isLitePerformanceMode = isLitePerformanceMode
          )
        }
      }
    }

    // Full-Screen Private Cloud Music Center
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
        cloudMediaList = cloudMediaList,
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

    // Hardware Optimization & Gapless Relay Health Dialog (isolated high-frequency telemetry)
    if (showHealthDialog) {
      CarHealthDialogHost(viewModel = viewModel)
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

@Composable
private fun MainPlaybackStage(
  viewModel: CarPlayerViewModel,
  viewMode: ViewMode,
  isWideLayout: Boolean,
  isPlaying: Boolean,
  isLitePerformanceMode: Boolean
) {
  val currentMedia by viewModel.currentMedia.collectAsStateWithLifecycle()
  val lyricOffsetMs by viewModel.lyricOffsetMs.collectAsStateWithLifecycle()

  when (viewMode) {
    ViewMode.MUSIC -> {
      val currentPos by viewModel.currentPositionSec.collectAsStateWithLifecycle()
      if (isWideLayout) {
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
              onResetOffset = { viewModel.resetLyricOffset() },
              isLiteMode = isLitePerformanceMode
            )
          }
        }
      } else {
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
              onResetOffset = { viewModel.resetLyricOffset() },
              isLiteMode = isLitePerformanceMode
            )
          }
        }
      }
    }

    ViewMode.VIDEO -> {
      val currentPos by viewModel.currentPositionSec.collectAsStateWithLifecycle()
      VideoPlayerView(
        mediaItem = currentMedia,
        isPlaying = isPlaying,
        currentPositionSec = currentPos,
        onPlayPauseToggle = { viewModel.togglePlayPause() },
        onSeekRelative = { delta -> viewModel.seekTo(currentPos + delta) },
        onSurfaceChanged = { holder -> viewModel.playerEngine?.setVideoSurface(holder) }
      )
    }

    ViewMode.HUD_DRIVING -> {
      val speedKmh by viewModel.simulatedSpeedKmh.collectAsStateWithLifecycle()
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
}

@Composable
private fun BottomControlsHost(
  viewModel: CarPlayerViewModel,
  isNowPlayingStageActive: Boolean,
  isLitePerformanceMode: Boolean
) {
  val currentMedia by viewModel.currentMedia.collectAsStateWithLifecycle()
  val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
  val currentPos by viewModel.currentPositionSec.collectAsStateWithLifecycle()
  val bufferedPos by viewModel.bufferedPositionSec.collectAsStateWithLifecycle()
  val playbackMode by viewModel.playbackMode.collectAsStateWithLifecycle()
  val volume by viewModel.volume.collectAsStateWithLifecycle()
  val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
  val isReverseMuted by viewModel.isReverseMuted.collectAsStateWithLifecycle()

  CarControlsBar(
    currentMedia = currentMedia,
    isNowPlayingStageActive = isNowPlayingStageActive,
    isLiteMode = isLitePerformanceMode,
    isPlaying = isPlaying,
    currentPositionSec = currentPos,
    bufferedPositionSec = bufferedPos,
    durationSec = currentMedia.durationSec,
    playbackMode = playbackMode,
    volume = volume,
    isMuted = isMuted,
    isReverseMuted = isReverseMuted,
    onOpenNowPlaying = { viewModel.returnToNowPlaying() },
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

@Composable
private fun CarPerformanceSettingsTabHost(
  viewModel: CarPlayerViewModel
) {
  val carHealth by viewModel.carHealth.collectAsStateWithLifecycle()
  val isGaplessEnabled by viewModel.isGaplessPreloadEnabled.collectAsStateWithLifecycle()
  val preloadStatus by viewModel.preloadStatus.collectAsStateWithLifecycle()
  val currentCacheSizeMb by viewModel.currentCacheSizeMb.collectAsStateWithLifecycle()
  val maxCacheSizeMb by viewModel.maxCacheSizeMb.collectAsStateWithLifecycle()
  val cachedTrackIds by viewModel.cachedTrackIds.collectAsStateWithLifecycle()
  val autoCacheWhilePlaying by viewModel.autoCacheWhilePlaying.collectAsStateWithLifecycle()
  val isLitePerformanceMode by viewModel.isLitePerformanceMode.collectAsStateWithLifecycle()
  val totalZeroGapHandoffs by viewModel.totalZeroGapHandoffs.collectAsStateWithLifecycle()
  val totalLatencySavedMs by viewModel.totalLatencySavedMs.collectAsStateWithLifecycle()

  CarPerformanceSettingsContent(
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
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
  )
}

@Composable
private fun CarHealthDialogHost(
  viewModel: CarPlayerViewModel
) {
  val carHealth by viewModel.carHealth.collectAsStateWithLifecycle()
  val isGaplessEnabled by viewModel.isGaplessPreloadEnabled.collectAsStateWithLifecycle()
  val preloadStatus by viewModel.preloadStatus.collectAsStateWithLifecycle()
  val currentCacheSizeMb by viewModel.currentCacheSizeMb.collectAsStateWithLifecycle()
  val maxCacheSizeMb by viewModel.maxCacheSizeMb.collectAsStateWithLifecycle()
  val cachedTrackIds by viewModel.cachedTrackIds.collectAsStateWithLifecycle()
  val autoCacheWhilePlaying by viewModel.autoCacheWhilePlaying.collectAsStateWithLifecycle()
  val isLitePerformanceMode by viewModel.isLitePerformanceMode.collectAsStateWithLifecycle()
  val totalZeroGapHandoffs by viewModel.totalZeroGapHandoffs.collectAsStateWithLifecycle()
  val totalLatencySavedMs by viewModel.totalLatencySavedMs.collectAsStateWithLifecycle()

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
