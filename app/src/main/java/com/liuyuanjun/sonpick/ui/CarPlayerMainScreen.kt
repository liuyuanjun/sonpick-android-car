package com.liuyuanjun.sonpick.ui

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.engine.GalaSensitivity
import com.liuyuanjun.sonpick.model.LibraryQueueType
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.scanner.LocalMediaScanner
import com.liuyuanjun.sonpick.ui.components.CarAmbientWaveBackground
import com.liuyuanjun.sonpick.ui.components.CarBottomNavBar
import com.liuyuanjun.sonpick.ui.components.CarControlsBar
import com.liuyuanjun.sonpick.ui.components.CarCoverAmbienceBackground
import com.liuyuanjun.sonpick.ui.components.CarSideNavBar
import com.liuyuanjun.sonpick.ui.components.CoverAmbienceStage
import com.liuyuanjun.sonpick.ui.components.HudDrivingView
import com.liuyuanjun.sonpick.ui.components.LyricView
import com.liuyuanjun.sonpick.ui.components.PlaylistDrawer
import com.liuyuanjun.sonpick.ui.components.VideoPlayerView
import com.liuyuanjun.sonpick.ui.components.VinylDiscView
import com.liuyuanjun.sonpick.ui.components.shouldUseBottomNavBar
import com.liuyuanjun.sonpick.ui.dialogs.CarHealthDialog
import com.liuyuanjun.sonpick.ui.dialogs.CarPerformanceSettingsContent
import com.liuyuanjun.sonpick.ui.dialogs.CarThemeDialog
import com.liuyuanjun.sonpick.ui.dialogs.EqualizerSheet
import com.liuyuanjun.sonpick.ui.dialogs.SleepTimerDialog
import androidx.compose.ui.res.stringResource
import com.liuyuanjun.sonpick.ui.screens.CarBackupSettingsCard
import com.liuyuanjun.sonpick.ui.screens.CarLanguageSettingsCard
import com.liuyuanjun.sonpick.ui.screens.CarSettingsScreen
import com.liuyuanjun.sonpick.ui.components.SettingsSectionHeader
import com.liuyuanjun.sonpick.util.CarStrings
import com.liuyuanjun.sonpick.ui.screens.MusicLibraryScreen
import com.liuyuanjun.sonpick.ui.screens.PrivateCloudScreen
import com.liuyuanjun.sonpick.ui.screens.WebDavConfigScreen
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CoverBackdropPalette
import com.liuyuanjun.sonpick.ui.theme.CoverThemeExtractor
import com.liuyuanjun.sonpick.ui.theme.LocalCarTheme
import com.liuyuanjun.sonpick.ui.theme.LocalIsLitePerformanceMode
import com.liuyuanjun.sonpick.ui.theme.PlayerSkin
import com.liuyuanjun.sonpick.util.AppLanguage
import com.liuyuanjun.sonpick.util.AppLocaleManager
import com.liuyuanjun.sonpick.viewmodel.CarPlayerViewModel
import com.liuyuanjun.sonpick.viewmodel.ViewMode
import kotlinx.coroutines.delay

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
  val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
  val isLitePerformanceMode by viewModel.isLitePerformanceMode.collectAsStateWithLifecycle()
  ProvideAppLanguage(language = appLanguage) {
    CompositionLocalProvider(LocalIsLitePerformanceMode provides isLitePerformanceMode) {
      CarPlayerMainScreenContent(
        viewModel = viewModel,
        modifier = modifier
      )
    }
  }
}

@Composable
private fun ProvideAppLanguage(
  language: AppLanguage,
  content: @Composable () -> Unit
) {
  val baseContext = LocalContext.current
  val baseConfig = LocalConfiguration.current
  val localizedContext = remember(baseContext, baseConfig, language) {
    AppLocaleManager.createLocalizedContext(baseContext, language)
  }
  val localizedConfig = remember(localizedContext, baseConfig, language) {
    if (language == AppLanguage.SYSTEM) {
      baseConfig
    } else {
      Configuration(localizedContext.resources.configuration)
    }
  }
  CompositionLocalProvider(
    LocalContext provides localizedContext,
    LocalConfiguration provides localizedConfig,
    content = content
  )
}

@Composable
private fun CarPlayerMainScreenContent(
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
      viewModel.setScanWarning(context.getString(R.string.main_permission_denied))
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

  val exportBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    if (uri != null) {
      try {
        val json = viewModel.exportBackupJson()
        context.contentResolver.openOutputStream(uri)?.use { stream ->
          stream.write(json.toByteArray(Charsets.UTF_8))
          stream.flush()
        }
        viewModel.setScanWarning(context.getString(R.string.main_backup_exported_ok))
      } catch (e: Throwable) {
        viewModel.setScanWarning(
          context.getString(
            R.string.vm_backup_export_failed,
            e.message ?: context.getString(R.string.main_backup_write_failed)
          )
        )
      }
    }
  }

  val importBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      try {
        val rawJson = context.contentResolver.openInputStream(uri)
          ?.bufferedReader(Charsets.UTF_8)
          ?.use { it.readText() }
        if (!rawJson.isNullOrBlank()) {
          val result = viewModel.importBackupJson(rawJson)
          result.onFailure { err ->
            viewModel.setScanWarning(
              context.getString(
                R.string.vm_backup_import_failed,
                err.message ?: context.getString(R.string.vm_backup_invalid_format)
              )
            )
          }
        } else {
          viewModel.setScanWarning(context.getString(R.string.main_backup_empty_file))
        }
      } catch (e: Throwable) {
        viewModel.setScanWarning(
          context.getString(
            R.string.main_backup_read_failed,
            e.message ?: context.getString(R.string.main_backup_unreadable)
          )
        )
      }
    }
  }

  val onChangeGalaSensitivity: (GalaSensitivity) -> Unit = { sensitivity ->
    viewModel.setGalaSensitivity(sensitivity)
    if (sensitivity != GalaSensitivity.OFF) {
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
      ) == PackageManager.PERMISSION_GRANTED
      if (granted) {
        viewModel.startSpeedMonitorIfPermitted()
      } else {
        locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
      }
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
  val playerSkin by viewModel.playerSkin.collectAsStateWithLifecycle()
  val rawCoverBackdrop by viewModel.coverBackdrop.collectAsStateWithLifecycle()
  val adjacentTracks by viewModel.adjacentTracks.collectAsStateWithLifecycle()
  val webDavServers by viewModel.webDavServers.collectAsStateWithLifecycle()
  val activeEqualizer by viewModel.activeEqualizer.collectAsStateWithLifecycle()
  val customEqPresets by viewModel.customEqPresets.collectAsStateWithLifecycle()
  val isEqEnabled by viewModel.isEqEnabled.collectAsStateWithLifecycle()
  val isAntiClippingEnabled by viewModel.isAntiClippingEnabled.collectAsStateWithLifecycle()
  val audioDspStatus by viewModel.audioDspStatus.collectAsStateWithLifecycle()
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
  val isAutoResumeOnStartEnabled by viewModel.isAutoResumeOnStartEnabled.collectAsStateWithLifecycle()
  val isKeepScreenOnEnabled by viewModel.isKeepScreenOnEnabled.collectAsStateWithLifecycle()
  val isAutoHideControlsBarEnabled by viewModel.isAutoHideControlsBarEnabled.collectAsStateWithLifecycle()
  val isAutoNightModeEnabled by viewModel.isAutoNightModeEnabled.collectAsStateWithLifecycle()
  val usbStatusBanner by viewModel.usbStatusBanner.collectAsStateWithLifecycle()
  val isAudioFadeEnabled by viewModel.isAudioFadeEnabled.collectAsStateWithLifecycle()
  val isReplayGainEnabled by viewModel.isReplayGainEnabled.collectAsStateWithLifecycle()
  val stereoBalance by viewModel.stereoBalance.collectAsStateWithLifecycle()
  val galaSensitivity by viewModel.galaSensitivity.collectAsStateWithLifecycle()
  val recentHistory by viewModel.recentHistory.collectAsStateWithLifecycle()
  val mostPlayedHistory by viewModel.mostPlayedHistory.collectAsStateWithLifecycle()
  val customPlaylists by viewModel.customPlaylists.collectAsStateWithLifecycle()
  val batchDownloadProgress by viewModel.batchDownloadProgress.collectAsStateWithLifecycle()
  val lyricFontSize by viewModel.lyricFontSize.collectAsStateWithLifecycle()

  // Proactively pre-warm Coil's memory cache with upcoming next & previous album covers
  // so swiping reveals the real artwork on the very first frame without any placeholder flash.
  LaunchedEffect(adjacentTracks.next?.coverUrl, adjacentTracks.previous?.coverUrl, isLitePerformanceMode) {
    val decodeSize = if (isLitePerformanceMode) 256 else 512
    val imageLoader = coil.Coil.imageLoader(context)
    val urlsToWarm = if (isLitePerformanceMode) {
      listOfNotNull(adjacentTracks.next?.coverUrl)
    } else {
      listOfNotNull(adjacentTracks.next?.coverUrl, adjacentTracks.previous?.coverUrl).distinct()
    }
    urlsToWarm.forEach { coverUrl ->
      val model = com.liuyuanjun.sonpick.ui.components.resolveCoilCoverModel(coverUrl) ?: return@forEach
      val req = coil.request.ImageRequest.Builder(context)
        .data(model)
        .size(decodeSize)
        .allowRgb565(isLitePerformanceMode)
        .build()
      imageLoader.enqueue(req)
    }
  }

  // Live horizontal swipe preview ratio: -1f..0f (dragging left -> next), 0f..+1f (dragging right -> previous)
  // Stored in MutableFloatState without reading .floatValue in CarPlayerMainScreenContent so drags never trigger root recomposition.
  val swipePreviewProgressState = remember(currentMedia.id) { androidx.compose.runtime.mutableFloatStateOf(0f) }

  val effectiveCoverBackdrop = remember(
    rawCoverBackdrop,
    currentTheme,
    currentMedia.gradientStart,
    currentMedia.gradientEnd
  ) {
    val baseBackdrop = rawCoverBackdrop ?: CoverThemeExtractor.buildFallbackBackdrop(
      theme = currentTheme,
      gradientStart = currentMedia.gradientStart,
      gradientEnd = currentMedia.gradientEnd
    )
    CoverThemeExtractor.applyNightOptics(baseBackdrop, currentTheme.isStealthNightMode)
  }

  val prevEffectiveCoverBackdrop = remember(
    adjacentTracks.previous?.coverUrl,
    currentTheme.isStealthNightMode,
    isLitePerformanceMode
  ) {
    if (isLitePerformanceMode) null
    else CoverThemeExtractor.getCachedBackdrop(adjacentTracks.previous?.coverUrl).second
      ?.let { CoverThemeExtractor.applyNightOptics(it, currentTheme.isStealthNightMode) }
  }

  val nextEffectiveCoverBackdrop = remember(
    adjacentTracks.next?.coverUrl,
    currentTheme.isStealthNightMode,
    isLitePerformanceMode
  ) {
    if (isLitePerformanceMode) null
    else CoverThemeExtractor.getCachedBackdrop(adjacentTracks.next?.coverUrl).second
      ?.let { CoverThemeExtractor.applyNightOptics(it, currentTheme.isStealthNightMode) }
  }

  val isNowPlayingStageActive = viewMode == ViewMode.MUSIC &&
    !showMusicLibrary &&
    !showSettingsCenter &&
    !showPlaylistDrawer &&
    !showWebDavSheet &&
    !showWebDavConfigScreen

  // Controls bar is shown ONLY on the Now-Playing Music stage (sub-screens use left-rail orb instead)
  val shouldHostControlsBar = viewMode == ViewMode.MUSIC &&
    !showMusicLibrary &&
    !showSettingsCenter &&
    !showWebDavSheet &&
    !showWebDavConfigScreen

  // Full-bleed translucent cover ambience merges left/bottom nav & controls bar seamlessly into the cover backdrop
  val isCoverAmbienceSkinActive = playerSkin == PlayerSkin.COVER_FLOW
  val isCoverAmbienceTranslucent = isCoverAmbienceSkinActive && shouldHostControlsBar

  // Immersive Auto-Hide & Manual Orb Tuck state:
  // - Clicking the bottom-left orb manually tucks/expands the bottom controls bar anytime on Now Playing
  // - 12s automatic idle tuck activates when "沉浸播放自动隐藏底栏" is enabled while playing
  var isControlsBarHidden by remember { mutableStateOf(false) }
  var controlsInteractionToken by remember { mutableIntStateOf(0) }
  val canManuallyTuckControlsBar = shouldHostControlsBar &&
    !isReverseMuted &&
    !showPlaylistDrawer &&
    !showEqualizerSheet &&
    !showHealthDialog &&
    !showThemeDialog &&
    !showSleepTimerDialog
  val canAutoHideControlsBar = isAutoHideControlsBarEnabled &&
    canManuallyTuckControlsBar &&
    isPlaying

  LaunchedEffect(
    canManuallyTuckControlsBar,
    canAutoHideControlsBar,
    controlsInteractionToken,
    isControlsBarHidden
  ) {
    if (!canManuallyTuckControlsBar) {
      if (isControlsBarHidden) isControlsBarHidden = false
    } else if (canAutoHideControlsBar && !isControlsBarHidden) {
      delay(12_000L)
      isControlsBarHidden = true
    }
  }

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

  // Full-bleed root BoxWithConstraints with adaptive Landscape Left-Rail / Portrait Bottom-Bar shell
  BoxWithConstraints(
    modifier = modifier.fillMaxSize()
  ) {
    val useBottomNav = shouldUseBottomNavBar(maxWidth = maxWidth, maxHeight = maxHeight)

    val handleOrbClick: () -> Unit = {
      if (!isNowPlayingStageActive) {
        viewModel.returnToNowPlaying()
        isControlsBarHidden = false
        controlsInteractionToken++
      } else if (isControlsBarHidden) {
        isControlsBarHidden = false
        controlsInteractionToken++
      } else if (canManuallyTuckControlsBar) {
        isControlsBarHidden = true
      }
    }

    if (isCoverAmbienceSkinActive && viewMode == ViewMode.MUSIC) {
      CarCoverAmbienceBackground(
        backdrop = effectiveCoverBackdrop,
        isPortrait = useBottomNav,
        isStealthNightMode = currentTheme.isStealthNightMode,
        isLiteMode = isLitePerformanceMode,
        previousBackdrop = prevEffectiveCoverBackdrop,
        nextBackdrop = nextEffectiveCoverBackdrop,
        swipeProgressProvider = { swipePreviewProgressState.floatValue }
      )
    } else {
      CarAmbientWaveBackground(
        isPlaying = isPlaying,
        isLiteMode = isLitePerformanceMode
      )
    }

    val stageContent: @Composable (Modifier) -> Unit = { stageModifier ->
      // 2. Main Display Area: Unified Stage (All sub-screens keep primary nav & hide bottom controls bar)
      Column(
        modifier = stageModifier
      ) {
        BoxWithConstraints(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .clipToBounds()
        ) {
          val isWideLayout = maxWidth >= 580.dp

          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(
                bottom = if (shouldHostControlsBar && (isAutoHideControlsBarEnabled || isControlsBarHidden)) 18.dp else 0.dp
              )
          ) {
            MainPlaybackStage(
              viewModel = viewModel,
              viewMode = viewMode,
              playerSkin = playerSkin,
              coverBackdrop = effectiveCoverBackdrop,
              previousMedia = adjacentTracks.previous,
              nextMedia = adjacentTracks.next,
              isWideLayout = isWideLayout,
              isPlaying = isPlaying,
              isLitePerformanceMode = isLitePerformanceMode,
              onSwipeProgressChanged = { progress -> swipePreviewProgressState.floatValue = progress }
            )
          }

          // Immersive Auto-Hide Overlay Controls Bar: tucks LEFT into left-rail orb (landscape)
          // or slides DOWN into centered bottom-dock orb (portrait)
          if (isAutoHideControlsBarEnabled && shouldHostControlsBar) {
            androidx.compose.animation.AnimatedVisibility(
              visible = !isControlsBarHidden,
              enter = if (isLitePerformanceMode) {
                EnterTransition.None
              } else if (useBottomNav) {
                slideInVertically(tween(240)) { it } + fadeIn(tween(180))
              } else {
                slideInHorizontally(tween(260)) { -it } + fadeIn(tween(180))
              },
              exit = if (isLitePerformanceMode) {
                ExitTransition.None
              } else if (useBottomNav) {
                slideOutVertically(tween(240)) { it } + fadeOut(tween(180))
              } else {
                slideOutHorizontally(tween(260)) { -it } + fadeOut(tween(180))
              },
              modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
            ) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .pointerInput(Unit) {
                    awaitPointerEventScope {
                      while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed }) {
                          controlsInteractionToken++
                        }
                      }
                    }
                  }
              ) {
                BottomControlsHost(
                  viewModel = viewModel,
                  isNowPlayingStageActive = isNowPlayingStageActive,
                  isLitePerformanceMode = isLitePerformanceMode,
                  isTranslucentBackdrop = isCoverAmbienceTranslucent,
                  coverHighlightColor = if (isCoverAmbienceTranslucent) effectiveCoverBackdrop.highlightColor else null
                )
              }
            }
          }

          if (shouldHostControlsBar) {
            androidx.compose.animation.AnimatedVisibility(
              visible = isControlsBarHidden,
              enter = if (isLitePerformanceMode) EnterTransition.None else fadeIn(tween(200)),
              exit = if (isLitePerformanceMode) ExitTransition.None else fadeOut(tween(140)),
              modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
            ) {
              ImmersiveCollapsedProgressBarHost(
                viewModel = viewModel,
                isTranslucentBackdrop = isCoverAmbienceTranslucent,
                coverHighlightColor = if (isCoverAmbienceTranslucent) effectiveCoverBackdrop.highlightColor else null,
                onWakeControls = {
                  isControlsBarHidden = false
                  controlsInteractionToken++
                }
              )
            }
          }

          // Unified Sub-Screen 1: Music Library
          androidx.compose.animation.AnimatedVisibility(
            visible = showMusicLibrary,
            enter = if (isLitePerformanceMode) EnterTransition.None else slideInHorizontally(initialOffsetX = { it / 4 }) + fadeIn(),
            exit = if (isLitePerformanceMode) ExitTransition.None else slideOutHorizontally(targetOffsetX = { it / 4 }) + fadeOut(),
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
                  label = context.getString(R.string.queue_label_album, album.name),
                  groupType = LibraryQueueType.ALBUM,
                  groupId = album.id,
                  shuffle = shuffle
                )
              },
              onPlayArtist = { artist, startTrack, shuffle ->
                viewModel.playFromQueue(
                  tracks = artist.tracks,
                  startTrack = startTrack,
                  label = context.getString(R.string.queue_label_artist, artist.name),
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
              onReturnToNowPlaying = { viewModel.returnToNowPlaying() },
              recentHistory = recentHistory,
              mostPlayedHistory = mostPlayedHistory,
              customPlaylists = customPlaylists,
              batchDownloadProgress = batchDownloadProgress,
              onClearPlayHistory = { viewModel.clearPlayHistory() },
              onCreatePlaylist = { viewModel.createCustomPlaylist(it) },
              onDeletePlaylist = { viewModel.deleteCustomPlaylist(it) },
              onAddTrackToPlaylist = { playlistId, trackId ->
                viewModel.addTrackToCustomPlaylist(playlistId, trackId)
              },
              onRemoveTrackFromPlaylist = { playlistId, trackId ->
                viewModel.removeTrackFromCustomPlaylist(playlistId, trackId)
              },
              onBatchOfflineDownload = { tracks, label ->
                viewModel.downloadTracksBatchForOffline(tracks, label)
              },
              onCancelBatchDownload = { viewModel.cancelBatchDownload() },
              onRequestTrackCover = { viewModel.requestTrackCoverIfMissing(it) }
            )
          }

          // Unified Sub-Screen 2: Private Cloud Music Center (preserves left rail, hides bottom bar)
          androidx.compose.animation.AnimatedVisibility(
            visible = showWebDavSheet,
            enter = if (isLitePerformanceMode) EnterTransition.None else slideInHorizontally(initialOffsetX = { it / 4 }) + fadeIn(),
            exit = if (isLitePerformanceMode) ExitTransition.None else slideOutHorizontally(targetOffsetX = { it / 4 }) + fadeOut(),
            modifier = Modifier.fillMaxSize()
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
              announcedCloudSyncEventId = viewModel.announcedCloudSyncEventId.collectAsStateWithLifecycle().value,
              onCloudSyncToastConsumed = { eventId -> viewModel.markCloudSyncToastConsumed(eventId) },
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
                viewModel.toggleWebDavConfigScreen(true)
              },
              onRequestTrackCover = { viewModel.requestTrackCoverIfMissing(it) },
              onPlayCloudTrackList = { tracks, startTrack, label ->
                viewModel.playFromQueue(
                  tracks = tracks,
                  startTrack = startTrack,
                  label = label,
                  groupType = LibraryQueueType.FOLDER,
                  groupId = "cloud_library"
                )
              },
              onClose = { viewModel.toggleWebDavSheet(false) },
              embeddedInStage = true
            )
          }

          // Unified Sub-Screen 2B: Private Cloud Server Configuration
          androidx.compose.animation.AnimatedVisibility(
            visible = showWebDavConfigScreen,
            enter = if (isLitePerformanceMode) EnterTransition.None else slideInHorizontally(initialOffsetX = { it / 4 }) + fadeIn(),
            exit = if (isLitePerformanceMode) ExitTransition.None else slideOutHorizontally(targetOffsetX = { it / 4 }) + fadeOut(),
            modifier = Modifier.fillMaxSize()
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
                viewModel.toggleWebDavSheet(true)
              },
              onClose = { viewModel.toggleWebDavConfigScreen(false) },
              embeddedInStage = true
            )
          }

          // Unified Sub-Screen 3: Embedded Automotive Settings Center (preserves left rail, hides bottom bar)
          androidx.compose.animation.AnimatedVisibility(
            visible = showSettingsCenter,
            enter = if (isLitePerformanceMode) EnterTransition.None else slideInHorizontally(initialOffsetX = { it / 5 }) + fadeIn(),
            exit = if (isLitePerformanceMode) ExitTransition.None else slideOutHorizontally(targetOffsetX = { it / 5 }) + fadeOut(),
            modifier = Modifier.fillMaxSize()
          ) {
            val currentSpeedKmh by viewModel.simulatedSpeedKmh.collectAsStateWithLifecycle()
            CarSettingsScreen(
              activeTab = activeSettingsTab,
              activeEqualizer = activeEqualizer,
              currentTheme = currentTheme,
              playerSkin = playerSkin,
              isAutoCoverThemeEnabled = isAutoCoverThemeEnabled,
              isCoverThemeApplied = isCoverThemeApplied,
              isLitePerformanceMode = isLitePerformanceMode,
              isSleepTimerActive = isSleepTimerActive,
              sleepTimerRemainingMin = sleepTimerRemainingMin,
              isReverseMuted = isReverseMuted,
              onSelectTab = { viewModel.selectSettingsTab(it) },
              onSelectEqualizerPreset = { viewModel.setEqualizerPreset(it) },
              onSelectPlayerSkin = { viewModel.selectPlayerSkin(it) },
              onToggleAutoCoverTheme = { viewModel.toggleAutoCoverTheme() },
              onSelectThemePreset = { viewModel.selectThemePreset(it) },
              onToggleStealthNightMode = { viewModel.toggleStealthNightMode() },
              onSetCustomAccent = { viewModel.setCustomAccent(it) },
              onResetDefaultTheme = { viewModel.resetToDefaultTheme() },
              onSetSleepTimer = { viewModel.startSleepTimer(it) },
              onCancelSleepTimer = { viewModel.cancelSleepTimer() },
              onToggleReverseGear = { viewModel.toggleReverseGearMute() },
              onClose = { viewModel.toggleSettingsCenter(false) },
              performanceContent = { scrollState, onShowToast ->
                CarPerformanceSettingsTabHost(
                  viewModel = viewModel,
                  scrollState = scrollState,
                  onExportBackup = { exportBackupLauncher.launch("sonpick_backup.json") },
                  onImportBackup = {
                    importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                  },
                  onShowToast = onShowToast
                )
              },
              isAutoResumeOnStartEnabled = isAutoResumeOnStartEnabled,
              isKeepScreenOnEnabled = isKeepScreenOnEnabled,
              isAutoHideControlsBarEnabled = isAutoHideControlsBarEnabled,
              isAutoNightModeEnabled = isAutoNightModeEnabled,
              isAudioFadeEnabled = isAudioFadeEnabled,
              isReplayGainEnabled = isReplayGainEnabled,
              stereoBalance = stereoBalance,
              galaSensitivity = galaSensitivity,
              currentSpeedKmh = currentSpeedKmh,
              onToggleAutoResumeOnStart = { viewModel.toggleAutoResumeOnStart() },
              onToggleKeepScreenOn = { viewModel.toggleKeepScreenOn() },
              onToggleAutoHideControlsBar = { viewModel.toggleAutoHideControlsBar() },
              onToggleAutoNightMode = { viewModel.toggleAutoNightMode() },
              onUpdateEqualizerBand = { bandIdx, gainDb ->
                viewModel.updateCustomEqualizerBand(bandIdx, gainDb)
              },
              onUpdateEqualizerBassBoost = { viewModel.updateCustomBassBoost(it) },
              onUpdateEqualizerSurround = { viewModel.updateCustomSurroundStage(it) },
              onUpdateEqualizerLoudness = { viewModel.updateCustomLoudnessBoost(it) },
              onSaveCustomEqualizerPreset = { viewModel.saveCurrentAsCustomPreset(it) },
              onDeleteCustomEqualizerPreset = { viewModel.deleteCustomPreset(it) },
              onResetEqualizer = { viewModel.resetCustomEqualizer() },
              customEqPresets = customEqPresets,
              isEqEnabled = isEqEnabled,
              isAntiClippingEnabled = isAntiClippingEnabled,
              audioDspStatus = audioDspStatus,
              onToggleEqEnabled = { viewModel.toggleEqEnabled() },
              onToggleAntiClipping = { viewModel.toggleAntiClipping() },
              onToggleAudioFade = { viewModel.toggleAudioFade() },
              onToggleReplayGain = { viewModel.toggleReplayGain() },
              onSetStereoBalance = { viewModel.setStereoBalance(it) },
              onSetGalaSensitivity = onChangeGalaSensitivity,
              lyricFontSize = lyricFontSize,
              onSelectLyricFontSize = { viewModel.setLyricFontSize(it) },
              onExportBackup = { exportBackupLauncher.launch("sonpick_backup.json") },
              onImportBackup = {
                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
              }
            )
          }

          // Slide-in Playlist Drawer from Right
          androidx.compose.animation.AnimatedVisibility(
            visible = showPlaylistDrawer,
            enter = if (isLitePerformanceMode) EnterTransition.None else slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = if (isLitePerformanceMode) ExitTransition.None else slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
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

        // Classic Persistent Bottom Controls Bar (stays shown by default when Auto-Hide is OFF,
        // while still supporting smooth manual tuck into the Now-Playing orb)
        if (!isAutoHideControlsBarEnabled && shouldHostControlsBar) {
          androidx.compose.animation.AnimatedVisibility(
            visible = !isControlsBarHidden,
            enter = if (isLitePerformanceMode) {
              EnterTransition.None
            } else if (useBottomNav) {
              expandVertically(tween(240)) + fadeIn(tween(180))
            } else {
              slideInHorizontally(tween(260)) { -it } + expandVertically(tween(240)) + fadeIn(tween(180))
            },
            exit = if (isLitePerformanceMode) {
              ExitTransition.None
            } else if (useBottomNav) {
              shrinkVertically(tween(240)) + fadeOut(tween(180))
            } else {
              slideOutHorizontally(tween(260)) { -it } + shrinkVertically(tween(240)) + fadeOut(tween(180))
            }
          ) {
            BottomControlsHost(
              viewModel = viewModel,
              isNowPlayingStageActive = isNowPlayingStageActive,
              isLitePerformanceMode = isLitePerformanceMode,
              isTranslucentBackdrop = isCoverAmbienceTranslucent,
              coverHighlightColor = if (isCoverAmbienceTranslucent) effectiveCoverBackdrop.highlightColor else null
            )
          }
        }
      }
    }

    if (useBottomNav) {
      // Portrait Phone & Vertical Head-Unit Shell: Full-width stage above symmetrical 5-slot bottom dock
      // In Cover Ambience Now Playing, allow the top cover to bleed edge-to-edge behind the status bar
      val portraitTopBleed = isCoverAmbienceTranslucent
      Column(
        modifier = Modifier.fillMaxSize()
      ) {
        stageContent(
          Modifier
            .weight(1f)
            .fillMaxWidth()
            .windowInsetsPadding(
              WindowInsets.safeDrawing.only(
                if (portraitTopBleed) WindowInsetsSides.Horizontal
                else WindowInsetsSides.Top + WindowInsetsSides.Horizontal
              )
            )
        )

        CarBottomNavBar(
          currentViewMode = viewMode,
          isNowPlayingActive = isNowPlayingStageActive,
          isMusicLibraryOpen = showMusicLibrary,
          isWebDavOpen = showWebDavSheet || showWebDavConfigScreen,
          isSettingsOpen = showSettingsCenter,
          isReverseMuted = isReverseMuted,
          isSleepTimerActive = isSleepTimerActive,
          sleepTimerMinutes = sleepTimerRemainingMin,
          currentMedia = currentMedia,
          isPlaying = isPlaying,
          isLiteMode = isLitePerformanceMode,
          isControlsBarHidden = shouldHostControlsBar && isControlsBarHidden,
          isTranslucentBackdrop = isCoverAmbienceTranslucent,
          accentHighlightColor = if (isCoverAmbienceSkinActive) effectiveCoverBackdrop.highlightColor else null,
          tuckedProgressArc = {
            NavOrbProgressRingHost(
              viewModel = viewModel,
              isTranslucentBackdrop = isCoverAmbienceTranslucent,
              coverHighlightColor = if (isCoverAmbienceSkinActive) effectiveCoverBackdrop.highlightColor else null
            )
          },
          onOrbClick = handleOrbClick,
          onToggleMusicLibrary = { viewModel.toggleMusicLibrary() },
          onOpenWebDav = { viewModel.toggleWebDavSheet() },
          onToggleHudDriving = { viewModel.toggleHudDrivingMode() },
          onToggleSettings = { viewModel.toggleSettingsCenter() }
        )
      }
    } else {
      // Landscape Car Head-Unit / Tablet / TV Shell: 76dp Left Navigation Rail + Unified Stage
      Row(
        modifier = Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing)
      ) {
        CarSideNavBar(
          currentViewMode = viewMode,
          isNowPlayingActive = isNowPlayingStageActive,
          isMusicLibraryOpen = showMusicLibrary,
          isWebDavOpen = showWebDavSheet || showWebDavConfigScreen,
          isSettingsOpen = showSettingsCenter,
          isReverseMuted = isReverseMuted,
          isSleepTimerActive = isSleepTimerActive,
          sleepTimerMinutes = sleepTimerRemainingMin,
          currentMedia = currentMedia,
          isPlaying = isPlaying,
          isLiteMode = isLitePerformanceMode,
          isControlsBarHidden = shouldHostControlsBar && isControlsBarHidden,
          isTranslucentBackdrop = isCoverAmbienceTranslucent,
          accentHighlightColor = if (isCoverAmbienceSkinActive) effectiveCoverBackdrop.highlightColor else null,
          tuckedProgressArc = {
            NavOrbProgressRingHost(
              viewModel = viewModel,
              isTranslucentBackdrop = isCoverAmbienceTranslucent,
              coverHighlightColor = if (isCoverAmbienceSkinActive) effectiveCoverBackdrop.highlightColor else null
            )
          },
          onReturnToNowPlaying = {
            viewModel.returnToNowPlaying()
            isControlsBarHidden = false
            controlsInteractionToken++
          },
          onOrbClick = handleOrbClick,
          onToggleMusicLibrary = { viewModel.toggleMusicLibrary() },
          onOpenWebDav = { viewModel.toggleWebDavSheet() },
          onToggleHudDriving = { viewModel.toggleHudDrivingMode() },
          onToggleSettings = { viewModel.toggleSettingsCenter() }
        )

        stageContent(
          Modifier
            .weight(1f)
            .fillMaxHeight()
        )
      }
    }

    // Equalizer Tuning Modal Sheet
    if (showEqualizerSheet) {
      val currentSpeedKmh by viewModel.simulatedSpeedKmh.collectAsStateWithLifecycle()
      EqualizerSheet(
        activePreset = activeEqualizer,
        onSelectPreset = { viewModel.setEqualizerPreset(it) },
        onDismiss = { viewModel.toggleEqualizerSheet(false) },
        customPresets = customEqPresets,
        isEqEnabled = isEqEnabled,
        isAntiClippingEnabled = isAntiClippingEnabled,
        dspHardwareStatus = audioDspStatus,
        isAudioFadeEnabled = isAudioFadeEnabled,
        isReplayGainEnabled = isReplayGainEnabled,
        stereoBalance = stereoBalance,
        galaSensitivity = galaSensitivity,
        currentSpeedKmh = currentSpeedKmh,
        onToggleEqEnabled = { viewModel.toggleEqEnabled() },
        onToggleAntiClipping = { viewModel.toggleAntiClipping() },
        onUpdateBand = { bandIdx, gainDb ->
          viewModel.updateCustomEqualizerBand(bandIdx, gainDb)
        },
        onUpdateBassBoost = { viewModel.updateCustomBassBoost(it) },
        onUpdateSurroundStage = { viewModel.updateCustomSurroundStage(it) },
        onUpdateLoudnessBoost = { viewModel.updateCustomLoudnessBoost(it) },
        onSaveCustomPreset = { viewModel.saveCurrentAsCustomPreset(it) },
        onDeleteCustomPreset = { viewModel.deleteCustomPreset(it) },
        onResetEqualizer = { viewModel.resetCustomEqualizer() },
        onToggleAudioFade = { viewModel.toggleAudioFade() },
        onToggleReplayGain = { viewModel.toggleReplayGain() },
        onSetStereoBalance = { viewModel.setStereoBalance(it) },
        onSetGalaSensitivity = onChangeGalaSensitivity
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
        playerSkin = playerSkin,
        isLitePerformanceMode = isLitePerformanceMode,
        onSelectPlayerSkin = { viewModel.selectPlayerSkin(it) },
        isAutoCoverThemeEnabled = isAutoCoverThemeEnabled,
        isCoverThemeApplied = isCoverThemeApplied,
        onToggleAutoCoverTheme = { viewModel.toggleAutoCoverTheme() },
        onSelectPreset = { viewModel.selectThemePreset(it) },
        onToggleStealthNightMode = { viewModel.toggleStealthNightMode() },
        onSetCustomAccent = { viewModel.setCustomAccent(it) },
        onResetDefault = { viewModel.resetToDefaultTheme() },
        onDismiss = { viewModel.toggleThemeDialog(false) },
        isAutoNightModeEnabled = isAutoNightModeEnabled,
        onToggleAutoNightMode = { viewModel.toggleAutoNightMode() }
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

    // Top Floating Automotive Status Banner (USB hot-plug / DSD / Backup / Scan notifications)
    val statusBannerText = usbStatusBanner ?: scanMessage
    var retainedStatusBannerText by remember { mutableStateOf("") }
    if (!statusBannerText.isNullOrBlank()) {
      retainedStatusBannerText = statusBannerText
    }
    AnimatedVisibility(
      visible = !statusBannerText.isNullOrBlank(),
      enter = if (isLitePerformanceMode) {
        fadeIn(tween(110))
      } else {
        fadeIn(tween(150, easing = FastOutSlowInEasing)) +
          slideInVertically(animationSpec = tween(180, easing = FastOutSlowInEasing)) { -it / 3 } +
          scaleIn(initialScale = 0.95f, animationSpec = tween(180, easing = FastOutSlowInEasing))
      },
      exit = if (isLitePerformanceMode) {
        fadeOut(tween(150))
      } else {
        fadeOut(tween(180, easing = FastOutSlowInEasing)) +
          slideOutVertically(animationSpec = tween(180, easing = FastOutSlowInEasing)) { -it / 3 } +
          scaleOut(targetScale = 0.96f, animationSpec = tween(180, easing = FastOutSlowInEasing))
      },
      modifier = Modifier
        .align(Alignment.TopCenter)
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(top = 8.dp, start = if (useBottomNav) 16.dp else 92.dp, end = 16.dp)
    ) {
      val themePrimary = LocalCarTheme.current.primary
      Row(
        modifier = Modifier
          .background(CarSurface, RoundedCornerShape(20.dp))
          .border(1.dp, themePrimary.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
          .padding(horizontal = 14.dp, vertical = 8.dp)
          .testTag("car_status_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = Icons.Default.Info,
          contentDescription = null,
          tint = themePrimary,
          modifier = Modifier.size(16.dp)
        )
        Text(
          text = retainedStatusBannerText,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          color = CarTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
private fun MainPlaybackStage(
  viewModel: CarPlayerViewModel,
  viewMode: ViewMode,
  playerSkin: PlayerSkin,
  coverBackdrop: CoverBackdropPalette,
  previousMedia: MediaItem?,
  nextMedia: MediaItem?,
  isWideLayout: Boolean,
  isPlaying: Boolean,
  isLitePerformanceMode: Boolean,
  onSwipeProgressChanged: (Float) -> Unit
) {
  val currentMedia by viewModel.currentMedia.collectAsStateWithLifecycle()
  val lyricOffsetMs by viewModel.lyricOffsetMs.collectAsStateWithLifecycle()
  val lyricFontSize by viewModel.lyricFontSize.collectAsStateWithLifecycle()

  when (viewMode) {
    ViewMode.MUSIC -> {
      if (playerSkin == PlayerSkin.COVER_FLOW) {
        CoverAmbienceStage(
          mediaItem = currentMedia,
          previousMedia = previousMedia,
          nextMedia = nextMedia,
          backdrop = coverBackdrop,
          isWideLayout = isWideLayout,
          isPlaying = isPlaying,
          lyricOffsetMs = lyricOffsetMs,
          lyricFontSize = lyricFontSize,
          isLiteMode = isLitePerformanceMode,
          onSeekTo = { viewModel.seekTo(it) },
          onAdjustLyricOffset = { viewModel.adjustLyricOffset(it) },
          onResetLyricOffset = { viewModel.resetLyricOffset() },
          onCycleLyricFontSize = { viewModel.cycleLyricFontSize() },
          onSwipeNext = { viewModel.playNext() },
          onSwipePrevious = { viewModel.playPrevious() },
          onDoubleTapPlayPause = { viewModel.togglePlayPause() },
          onSwipeProgressChanged = onSwipeProgressChanged,
          lyricContent = {
            MainStageLyricHost(
              viewModel = viewModel,
              lyrics = currentMedia.lyrics,
              isPlaying = isPlaying,
              lyricOffsetMs = lyricOffsetMs,
              lyricFontSize = lyricFontSize,
              isLiteMode = isLitePerformanceMode,
              isCoverAmbienceSkin = true,
              coverHighlightColor = coverBackdrop.highlightColor,
              alignStart = true
            )
          }
        )
      } else if (isWideLayout) {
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
              previousMedia = previousMedia,
              nextMedia = nextMedia,
              isPlaying = isPlaying,
              isLiteMode = isLitePerformanceMode,
              onSwipeNext = { viewModel.playNext() },
              onSwipePrevious = { viewModel.playPrevious() },
              onDoubleTapPlayPause = { viewModel.togglePlayPause() }
            )
          }

          Box(
            modifier = Modifier
              .weight(0.58f)
              .fillMaxHeight()
              .padding(start = 6.dp)
          ) {
            MainStageLyricHost(
              viewModel = viewModel,
              lyrics = currentMedia.lyrics,
              isPlaying = isPlaying,
              lyricOffsetMs = lyricOffsetMs,
              lyricFontSize = lyricFontSize,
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
              previousMedia = previousMedia,
              nextMedia = nextMedia,
              isPlaying = isPlaying,
              isLiteMode = isLitePerformanceMode,
              onSwipeNext = { viewModel.playNext() },
              onSwipePrevious = { viewModel.playPrevious() },
              onDoubleTapPlayPause = { viewModel.togglePlayPause() }
            )
          }

          Box(
            modifier = Modifier
              .weight(0.55f)
              .fillMaxWidth()
              .padding(top = 8.dp)
          ) {
            MainStageLyricHost(
              viewModel = viewModel,
              lyrics = currentMedia.lyrics,
              isPlaying = isPlaying,
              lyricOffsetMs = lyricOffsetMs,
              lyricFontSize = lyricFontSize,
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
      val drivingTelemetry by viewModel.drivingTelemetry.collectAsStateWithLifecycle()
      HudDrivingView(
        mediaItem = currentMedia,
        isPlaying = isPlaying,
        simulatedSpeedKmh = speedKmh,
        telemetry = drivingTelemetry,
        isLiteMode = isLitePerformanceMode,
        onPlayPauseToggle = { viewModel.togglePlayPause() },
        onPrevious = { viewModel.playPrevious() },
        onNext = { viewModel.playNext() }
      )
    }
  }
}

@Composable
private fun MainStageLyricHost(
  viewModel: CarPlayerViewModel,
  lyrics: List<com.liuyuanjun.sonpick.model.LyricLine>,
  isPlaying: Boolean,
  lyricOffsetMs: Long,
  lyricFontSize: com.liuyuanjun.sonpick.model.LyricFontSize,
  isLiteMode: Boolean,
  isCoverAmbienceSkin: Boolean = false,
  coverHighlightColor: androidx.compose.ui.graphics.Color? = null,
  alignStart: Boolean = false
) {
  val currentPos by viewModel.currentPositionSec.collectAsStateWithLifecycle()
  LyricView(
    lyrics = lyrics,
    currentPositionSec = currentPos,
    isPlaying = isPlaying,
    onSeekTo = { viewModel.seekTo(it) },
    lyricOffsetMs = lyricOffsetMs,
    onAdjustOffset = { viewModel.adjustLyricOffset(it) },
    onResetOffset = { viewModel.resetLyricOffset() },
    lyricFontSize = lyricFontSize,
    onCycleLyricFontSize = { viewModel.cycleLyricFontSize() },
    isLiteMode = isLiteMode,
    isCoverAmbienceSkin = isCoverAmbienceSkin,
    coverHighlightColor = coverHighlightColor,
    alignStart = alignStart
  )
}

@Composable
private fun BottomControlsHost(
  viewModel: CarPlayerViewModel,
  isNowPlayingStageActive: Boolean,
  isLitePerformanceMode: Boolean,
  isTranslucentBackdrop: Boolean = false,
  coverHighlightColor: androidx.compose.ui.graphics.Color? = null
) {
  val currentMedia by viewModel.currentMedia.collectAsStateWithLifecycle()
  val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
  val playbackMode by viewModel.playbackMode.collectAsStateWithLifecycle()
  val volume by viewModel.volume.collectAsStateWithLifecycle()
  val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
  val isReverseMuted by viewModel.isReverseMuted.collectAsStateWithLifecycle()

  CarControlsBar(
    currentMedia = currentMedia,
    isNowPlayingStageActive = isNowPlayingStageActive,
    isLiteMode = isLitePerformanceMode,
    isTranslucentBackdrop = isTranslucentBackdrop,
    coverHighlightColor = coverHighlightColor,
    isPlaying = isPlaying,
    positionFlow = viewModel.currentPositionSec,
    bufferedFlow = viewModel.bufferedPositionSec,
    durationSec = currentMedia.durationSec,
    playbackMode = playbackMode,
    volume = volume,
    isMuted = isMuted,
    isReverseMuted = isReverseMuted,
    onOpenNowPlaying = { viewModel.returnToNowPlaying() },
    onOpenAudioSpecs = { viewModel.toggleEqualizerSheet(true) },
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
private fun ImmersiveCollapsedProgressBarHost(
  viewModel: CarPlayerViewModel,
  isTranslucentBackdrop: Boolean = false,
  coverHighlightColor: androidx.compose.ui.graphics.Color? = null,
  onWakeControls: () -> Unit
) {
  val currentMedia by viewModel.currentMedia.collectAsStateWithLifecycle()
  val currentPos by viewModel.currentPositionSec.collectAsStateWithLifecycle()
  val themePrimary = coverHighlightColor ?: LocalCarTheme.current.primary
  val handleColor = if (isTranslucentBackdrop) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.50f) else CarTextMuted.copy(alpha = 0.45f)
  val trackColor = if (isTranslucentBackdrop) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.22f) else CarBorder.copy(alpha = 0.45f)
  val duration = currentMedia.durationSec.coerceAtLeast(1).toFloat()
  val fraction = (currentPos / duration).coerceIn(0f, 1f)

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .height(48.dp)
      .pointerInput(Unit) {
        detectVerticalDragGestures { _, dragAmount ->
          if (dragAmount < -8f) {
            onWakeControls()
          }
        }
      }
      .clickable(onClick = onWakeControls)
      .testTag("controls_bar_wake_zone"),
    verticalArrangement = Arrangement.Bottom,
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Box(
      modifier = Modifier
        .width(38.dp)
        .height(3.5.dp)
        .background(handleColor, RoundedCornerShape(2.dp))
    )
    Spacer(modifier = Modifier.height(6.dp))
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(3.dp)
    ) {
      drawRect(color = trackColor)
      if (fraction > 0f) {
        drawRect(
          color = themePrimary,
          size = androidx.compose.ui.geometry.Size(size.width * fraction, size.height)
        )
      }
    }
  }
}

@Composable
private fun NavOrbProgressRingHost(
  viewModel: CarPlayerViewModel,
  isTranslucentBackdrop: Boolean = false,
  coverHighlightColor: androidx.compose.ui.graphics.Color? = null
) {
  val currentMedia by viewModel.currentMedia.collectAsStateWithLifecycle()
  val currentPos by viewModel.currentPositionSec.collectAsStateWithLifecycle()
  val themePrimary = coverHighlightColor ?: LocalCarTheme.current.primary
  val trackColor = if (isTranslucentBackdrop) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.26f) else CarBorder.copy(alpha = 0.55f)
  val duration = currentMedia.durationSec.coerceAtLeast(1).toFloat()
  val fraction = (currentPos / duration).coerceIn(0f, 1f)

  Canvas(
    modifier = Modifier
      .fillMaxSize()
      .padding(1.25.dp)
      .testTag("nav_orb_progress_ring")
  ) {
    val strokePx = 2.2.dp.toPx()
    drawArc(
      color = trackColor,
      startAngle = -90f,
      sweepAngle = 360f,
      useCenter = false,
      style = Stroke(width = strokePx)
    )
    if (fraction > 0f) {
      drawArc(
        color = themePrimary,
        startAngle = -90f,
        sweepAngle = (360f * fraction).coerceAtLeast(3f),
        useCenter = false,
        style = Stroke(width = strokePx, cap = StrokeCap.Round)
      )
    }
  }
}

@Composable
private fun CarPerformanceSettingsTabHost(
  viewModel: CarPlayerViewModel,
  scrollState: androidx.compose.foundation.ScrollState,
  onExportBackup: () -> Unit,
  onImportBackup: () -> Unit,
  onShowToast: (String) -> Unit
) {
  val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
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

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(scrollState),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    SettingsSectionHeader(title = stringResource(R.string.settings_section_system_data))

    CarLanguageSettingsCard(
      selectedLanguage = appLanguage,
      onSelectLanguage = { lang ->
        viewModel.setAppLanguage(lang)
        val langLabel = when (lang) {
          AppLanguage.SYSTEM -> CarStrings.get(R.string.settings_language_system, "Follow System")
          AppLanguage.CHINESE -> CarStrings.get(R.string.settings_language_zh, "简体中文")
          AppLanguage.ENGLISH -> CarStrings.get(R.string.settings_language_en, "English")
        }
        onShowToast(
          CarStrings.format(R.string.settings_toast_language_changed, "Language updated: %1\$s", langLabel)
        )
      }
    )

    SettingsSectionHeader(title = stringResource(R.string.settings_section_system_cache))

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
      onClearCache = {
        viewModel.clearAudioPreloadCache()
        onShowToast(
          CarStrings.get(R.string.settings_toast_cache_cleared, "Cleared local audio preload cache")
        )
      },
      modifier = Modifier.fillMaxWidth()
    )

    CarBackupSettingsCard(
      onExportBackup = onExportBackup,
      onImportBackup = onImportBackup
    )
  }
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
