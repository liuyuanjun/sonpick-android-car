package com.liuyuanjun.sonpick.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.engine.AudioDspHardwareStatus
import com.liuyuanjun.sonpick.engine.GalaSensitivity
import com.liuyuanjun.sonpick.model.EqualizerPreset
import com.liuyuanjun.sonpick.model.LyricFontSize
import com.liuyuanjun.sonpick.ui.components.CarAutoDismissToast
import com.liuyuanjun.sonpick.ui.components.CarHeaderActionButton
import com.liuyuanjun.sonpick.ui.components.CarSubScreenHeader
import com.liuyuanjun.sonpick.ui.components.SettingsGroupCard
import com.liuyuanjun.sonpick.ui.components.SettingsGroupDivider
import com.liuyuanjun.sonpick.ui.components.SettingsSectionHeader
import com.liuyuanjun.sonpick.ui.components.SettingsToggleRow
import com.liuyuanjun.sonpick.ui.dialogs.CarThemeSettingsContent
import com.liuyuanjun.sonpick.ui.dialogs.EqualizerSettingsContent
import com.liuyuanjun.sonpick.ui.dialogs.SleepTimerSettingsContent
import com.liuyuanjun.sonpick.ui.theme.CarAccentColor
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBg
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarGreen
import com.liuyuanjun.sonpick.ui.theme.CarRed
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.CarThemePreset
import com.liuyuanjun.sonpick.ui.theme.CarUiTokens
import com.liuyuanjun.sonpick.ui.theme.LocalCarTheme
import com.liuyuanjun.sonpick.ui.theme.LocalIsLitePerformanceMode
import com.liuyuanjun.sonpick.ui.theme.PlayerSkin
import com.liuyuanjun.sonpick.util.AppLanguage
import com.liuyuanjun.sonpick.util.CarStrings
import com.liuyuanjun.sonpick.viewmodel.SettingsTab

/**
 * Embedded Automotive Settings Center hosted inside the main display stage.
 * Adapts cleanly between 1024x600 car landscape dual-pane and portrait mobile single-pane
 * with equal-width collapsible segmented tabs, grouped Material 3 cards, and floating toast feedback.
 */
@Composable
fun CarSettingsScreen(
  activeTab: SettingsTab,
  activeEqualizer: EqualizerPreset,
  currentTheme: CarThemePreset,
  playerSkin: PlayerSkin = PlayerSkin.CLASSIC_COCKPIT,
  isAutoCoverThemeEnabled: Boolean,
  isCoverThemeApplied: Boolean,
  isLitePerformanceMode: Boolean,
  isSleepTimerActive: Boolean,
  sleepTimerRemainingMin: Int,
  isReverseMuted: Boolean,
  onSelectTab: (SettingsTab) -> Unit,
  onSelectEqualizerPreset: (EqualizerPreset) -> Unit,
  onSelectPlayerSkin: (PlayerSkin) -> Unit = {},
  onToggleAutoCoverTheme: () -> Unit,
  onSelectThemePreset: (CarThemePreset) -> Unit,
  onToggleStealthNightMode: () -> Unit,
  onSetCustomAccent: (CarAccentColor) -> Unit,
  onResetDefaultTheme: () -> Unit,
  onSetSleepTimer: (Int) -> Unit,
  onCancelSleepTimer: () -> Unit,
  onToggleReverseGear: () -> Unit,
  onClose: () -> Unit,
  performanceContent: @Composable (ScrollState, (String) -> Unit) -> Unit,
  isAutoResumeOnStartEnabled: Boolean = true,
  isKeepScreenOnEnabled: Boolean = true,
  isAutoHideControlsBarEnabled: Boolean = false,
  isAutoNightModeEnabled: Boolean = false,
  isAudioFadeEnabled: Boolean = true,
  isReplayGainEnabled: Boolean = true,
  stereoBalance: Float = 0f,
  galaSensitivity: GalaSensitivity = GalaSensitivity.OFF,
  currentSpeedKmh: Int = 0,
  onToggleAutoResumeOnStart: () -> Unit = {},
  onToggleKeepScreenOn: () -> Unit = {},
  onToggleAutoHideControlsBar: () -> Unit = {},
  onToggleAutoNightMode: () -> Unit = {},
  onUpdateEqualizerBand: (Int, Float) -> Unit = { _, _ -> },
  onUpdateEqualizerBassBoost: (Float) -> Unit = {},
  onUpdateEqualizerSurround: (Float) -> Unit = {},
  onUpdateEqualizerLoudness: (Float) -> Unit = {},
  onSaveCustomEqualizerPreset: (String) -> Unit = {},
  onDeleteCustomEqualizerPreset: (String) -> Unit = {},
  onResetEqualizer: () -> Unit = {},
  customEqPresets: List<EqualizerPreset> = emptyList(),
  isEqEnabled: Boolean = true,
  isAntiClippingEnabled: Boolean = true,
  audioDspStatus: AudioDspHardwareStatus = AudioDspHardwareStatus(),
  onToggleEqEnabled: () -> Unit = {},
  onToggleAntiClipping: () -> Unit = {},
  onToggleAudioFade: () -> Unit = {},
  onToggleReplayGain: () -> Unit = {},
  onSetStereoBalance: (Float) -> Unit = {},
  onSetGalaSensitivity: (GalaSensitivity) -> Unit = {},
  lyricFontSize: LyricFontSize = LyricFontSize.MEDIUM,
  onSelectLyricFontSize: (LyricFontSize) -> Unit = {},
  onExportBackup: () -> Unit = {},
  onImportBackup: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val carTheme = LocalCarTheme.current
  val themePrimary = carTheme.primary
  var toastMessage by remember { mutableStateOf<String?>(null) }
  var isPortraitTabsCollapsed by remember { mutableStateOf(false) }

  val eqScrollState = rememberScrollState()
  val themeListState = rememberLazyListState()
  val systemScrollState = rememberScrollState()
  val drivingScrollState = rememberScrollState()

  // Observe active tab scroll direction on portrait phones to auto-collapse the top segmented tab strip
  LaunchedEffect(activeTab) {
    isPortraitTabsCollapsed = false
    if (activeTab == SettingsTab.THEME) {
      var prevIdx = themeListState.firstVisibleItemIndex
      var prevOff = themeListState.firstVisibleItemScrollOffset
      snapshotFlow { themeListState.firstVisibleItemIndex to themeListState.firstVisibleItemScrollOffset }
        .collect { (idx, off) ->
          if (idx == 0 && off < 24) {
            isPortraitTabsCollapsed = false
          } else if (idx > prevIdx || (idx == prevIdx && off - prevOff > 18)) {
            if (idx > 0 || off > 48) isPortraitTabsCollapsed = true
          } else if (idx < prevIdx || (idx == prevIdx && prevOff - off > 12)) {
            isPortraitTabsCollapsed = false
          }
          prevIdx = idx
          prevOff = off
        }
    } else {
      val scrollState = when (activeTab) {
        SettingsTab.EQUALIZER -> eqScrollState
        SettingsTab.PERFORMANCE -> systemScrollState
        SettingsTab.DRIVING_TIMER -> drivingScrollState
        SettingsTab.THEME -> return@LaunchedEffect
      }
      var prevVal = scrollState.value
      snapshotFlow { scrollState.value }.collect { cur ->
        if (cur < 24) {
          isPortraitTabsCollapsed = false
        } else if (cur - prevVal > 18 && cur > 56) {
          isPortraitTabsCollapsed = true
        } else if (prevVal - cur > 12) {
          isPortraitTabsCollapsed = false
        }
        prevVal = cur
      }
    }
  }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .then(
        if (isLitePerformanceMode) Modifier.background(CarBg)
        else Modifier.background(
          Brush.verticalGradient(
            colors = listOf(
              CarBg,
              CarSurface
            )
          )
        )
      )
      .testTag("car_settings_screen")
  ) {
    val isWideSettings = maxWidth >= 520.dp

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(
          horizontal = if (isWideSettings) CarUiTokens.PageHorizontalPaddingWide else CarUiTokens.PageHorizontalPaddingCompact,
          vertical = CarUiTokens.PageVerticalPadding
        )
    ) {
      // Unified Single-Row Top Header Bar (44dp)
      CarSubScreenHeader(
        title = stringResource(R.string.settings_title),
        icon = Icons.Default.Tune,
        iconTint = themePrimary,
        showBackArrow = false,
        showCloseButton = true,
        onClose = onClose,
        closeButtonTestTag = "settings_close_btn",
        closeContentDescription = stringResource(R.string.settings_close_cd),
        actions = {
          if (!isWideSettings && isPortraitTabsCollapsed) {
            Box(
              modifier = Modifier
                .size(CarUiTokens.HeaderActionVisualHeight)
                .background(CarSurfaceVariant, CarUiTokens.ChipShape)
                .border(0.8.dp, themePrimary.copy(alpha = 0.55f), CarUiTokens.ChipShape)
                .clickable { isPortraitTabsCollapsed = false }
                .testTag("settings_tabs_expand_btn"),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = stringResource(R.string.cloud_toolbar_expand_cd),
                tint = themePrimary,
                modifier = Modifier.size(18.dp)
              )
            }
          }
          if (activeTab == SettingsTab.THEME) {
            CarHeaderActionButton(
              label = stringResource(R.string.theme_reset_default),
              icon = Icons.Default.RestartAlt,
              containerColor = CarSurfaceVariant.copy(alpha = 0.85f),
              contentColor = CarTextSecondary,
              borderColor = CarBorder,
              onClick = {
                onResetDefaultTheme()
                toastMessage = CarStrings.get(R.string.settings_toast_theme_reset, "Restored default cabin theme")
              },
              testTag = "settings_reset_theme_btn"
            )
          }
        }
      )

      Spacer(modifier = Modifier.height(if (isWideSettings) CarUiTokens.SectionSpacing else 8.dp))

      val tabContentHost: @Composable () -> Unit = {
        AnimatedContent(
          targetState = activeTab,
          transitionSpec = {
            if (isLitePerformanceMode) {
              fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
              fadeIn(tween(150)) togetherWith fadeOut(tween(100))
            }
          },
          label = "settings_tab_crossfade",
          modifier = Modifier.fillMaxSize()
        ) { targetTab ->
          when (targetTab) {
            SettingsTab.EQUALIZER -> {
              EqualizerSettingsContent(
                activePreset = activeEqualizer,
                onSelectPreset = onSelectEqualizerPreset,
                customPresets = customEqPresets,
                isEqEnabled = isEqEnabled,
                isAntiClippingEnabled = isAntiClippingEnabled,
                dspHardwareStatus = audioDspStatus,
                isAudioFadeEnabled = isAudioFadeEnabled,
                isReplayGainEnabled = isReplayGainEnabled,
                stereoBalance = stereoBalance,
                galaSensitivity = galaSensitivity,
                currentSpeedKmh = currentSpeedKmh,
                onToggleEqEnabled = onToggleEqEnabled,
                onToggleAntiClipping = onToggleAntiClipping,
                onUpdateBand = onUpdateEqualizerBand,
                onUpdateBassBoost = onUpdateEqualizerBassBoost,
                onUpdateSurroundStage = onUpdateEqualizerSurround,
                onUpdateLoudnessBoost = onUpdateEqualizerLoudness,
                onSaveCustomPreset = onSaveCustomEqualizerPreset,
                onDeleteCustomPreset = onDeleteCustomEqualizerPreset,
                onResetEqualizer = onResetEqualizer,
                onToggleAudioFade = onToggleAudioFade,
                onToggleReplayGain = onToggleReplayGain,
                onSetStereoBalance = onSetStereoBalance,
                onSetGalaSensitivity = onSetGalaSensitivity,
                modifier = Modifier
                  .fillMaxSize()
                  .verticalScroll(eqScrollState)
              )
            }

            SettingsTab.THEME -> {
              CarThemeSettingsContent(
                currentTheme = currentTheme,
                playerSkin = playerSkin,
                isLitePerformanceMode = isLitePerformanceMode,
                onSelectPlayerSkin = onSelectPlayerSkin,
                isAutoCoverThemeEnabled = isAutoCoverThemeEnabled,
                isCoverThemeApplied = isCoverThemeApplied,
                isAutoNightModeEnabled = isAutoNightModeEnabled,
                onToggleAutoCoverTheme = onToggleAutoCoverTheme,
                onToggleAutoNightMode = onToggleAutoNightMode,
                onSelectPreset = onSelectThemePreset,
                onToggleStealthNightMode = onToggleStealthNightMode,
                onSetCustomAccent = onSetCustomAccent,
                showDisplayControls = true,
                isAutoHideControlsBarEnabled = isAutoHideControlsBarEnabled,
                lyricFontSize = lyricFontSize,
                onToggleAutoHideControlsBar = onToggleAutoHideControlsBar,
                onSelectLyricFontSize = onSelectLyricFontSize,
                listState = themeListState,
                modifier = Modifier.fillMaxSize()
              )
            }

            SettingsTab.PERFORMANCE -> {
              performanceContent(systemScrollState) { msg ->
                toastMessage = msg
              }
            }

            SettingsTab.DRIVING_TIMER -> {
              DrivingAndTimerSettingsContent(
                isAutoResumeOnStartEnabled = isAutoResumeOnStartEnabled,
                isKeepScreenOnEnabled = isKeepScreenOnEnabled,
                isReverseMuted = isReverseMuted,
                isSleepTimerActive = isSleepTimerActive,
                sleepTimerRemainingMin = sleepTimerRemainingMin,
                onToggleAutoResumeOnStart = onToggleAutoResumeOnStart,
                onToggleKeepScreenOn = onToggleKeepScreenOn,
                onToggleReverseGear = onToggleReverseGear,
                onSetSleepTimer = onSetSleepTimer,
                onCancelSleepTimer = onCancelSleepTimer,
                modifier = Modifier
                  .fillMaxSize()
                  .verticalScroll(drivingScrollState)
              )
            }
          }
        }
      }

      if (isWideSettings) {
        // Landscape Car Unit: 160dp Left Tab Rail + Right Detail Pane
        Row(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(CarUiTokens.PaneGap)
        ) {
          Column(
            modifier = Modifier
              .width(CarUiTokens.SecondaryPaneWidth)
              .fillMaxHeight()
              .clip(CarUiTokens.ContainerShape)
              .background(CarSurface.copy(alpha = 0.88f))
              .border(1.dp, CarBorder.copy(alpha = 0.7f), CarUiTokens.ContainerShape)
              .padding(8.dp)
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(CarUiTokens.ListItemSpacing)
          ) {
            SettingsTab.entries.forEach { tab ->
              SettingsVerticalTabItem(
                tab = tab,
                icon = tabIcon(tab),
                badgeText = tabBadgeText(
                  tab = tab,
                  activeEqualizer = activeEqualizer,
                  isEqEnabled = isEqEnabled,
                  currentTheme = currentTheme,
                  isAutoCoverThemeEnabled = isAutoCoverThemeEnabled,
                  isAutoNightModeEnabled = isAutoNightModeEnabled,
                  isLitePerformanceMode = isLitePerformanceMode,
                  isSleepTimerActive = isSleepTimerActive,
                  sleepTimerRemainingMin = sleepTimerRemainingMin,
                  isReverseMuted = isReverseMuted
                ),
                badgeColor = tabBadgeColor(tab, isReverseMuted, isSleepTimerActive, themePrimary),
                isSelected = activeTab == tab,
                activeColor = themePrimary,
                onClick = { onSelectTab(tab) }
              )
            }
          }

          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .clip(CarUiTokens.ContainerShape)
              .background(CarSurface.copy(alpha = 0.76f))
              .border(1.dp, CarBorder.copy(alpha = 0.65f), CarUiTokens.ContainerShape)
              .padding(14.dp)
          ) {
            tabContentHost()
          }
        }
      } else {
        // Portrait Mobile / Vertical Unit: Zero-Nesting Edge-to-Edge Detail + Auto-Collapsible Equal-Width 4-Segment Bar
        AnimatedVisibility(
          visible = !isPortraitTabsCollapsed,
          enter = expandVertically(tween(180)) + fadeIn(tween(140)),
          exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
        ) {
          Column {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(CarUiTokens.CardShape)
                .background(CarSurface)
                .border(0.8.dp, CarBorder, CarUiTokens.CardShape)
                .padding(3.dp)
                .testTag("settings_portrait_tab_bar"),
              horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
              SettingsTab.entries.forEach { tab ->
                val hasStatusDot = tabBadgeText(
                  tab = tab,
                  activeEqualizer = activeEqualizer,
                  isEqEnabled = isEqEnabled,
                  currentTheme = currentTheme,
                  isAutoCoverThemeEnabled = isAutoCoverThemeEnabled,
                  isAutoNightModeEnabled = isAutoNightModeEnabled,
                  isLitePerformanceMode = isLitePerformanceMode,
                  isSleepTimerActive = isSleepTimerActive,
                  sleepTimerRemainingMin = sleepTimerRemainingMin,
                  isReverseMuted = isReverseMuted
                ) != null && tab != SettingsTab.EQUALIZER

                SettingsCompactSegmentTab(
                  tab = tab,
                  icon = tabIcon(tab),
                  isSelected = activeTab == tab,
                  activeColor = themePrimary,
                  statusDotColor = if (hasStatusDot) {
                    tabBadgeColor(tab, isReverseMuted, isSleepTimerActive, themePrimary)
                  } else {
                    null
                  },
                  onClick = { onSelectTab(tab) },
                  modifier = Modifier.weight(1f)
                )
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
          }
        }

        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
        ) {
          tabContentHost()
        }
      }
    }

    // Unified 3s Auto-Dismiss Feedback Toast
    CarAutoDismissToast(
      message = toastMessage,
      accentColor = themePrimary,
      onDismiss = { toastMessage = null },
      testTag = "settings_feedback_toast",
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = 56.dp, start = 20.dp, end = 20.dp)
    )
  }
}

@Composable
private fun DrivingAndTimerSettingsContent(
  isAutoResumeOnStartEnabled: Boolean,
  isKeepScreenOnEnabled: Boolean,
  isReverseMuted: Boolean,
  isSleepTimerActive: Boolean,
  sleepTimerRemainingMin: Int,
  onToggleAutoResumeOnStart: () -> Unit,
  onToggleKeepScreenOn: () -> Unit,
  onToggleReverseGear: () -> Unit,
  onSetSleepTimer: (Int) -> Unit,
  onCancelSleepTimer: () -> Unit,
  modifier: Modifier = Modifier
) {
  val themePrimary = LocalCarTheme.current.primary

  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    // 1. Grouped Driving & Safety Switches (noise-free single card with hairline dividers)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      SettingsSectionHeader(title = stringResource(R.string.settings_section_driving_prefs))
      SettingsGroupCard {
        SettingsToggleRow(
          icon = Icons.Default.PlayCircle,
          title = stringResource(R.string.settings_auto_resume_title),
          description = stringResource(R.string.settings_auto_resume_desc),
          checked = isAutoResumeOnStartEnabled,
          accentColor = themePrimary,
          onToggle = onToggleAutoResumeOnStart,
          rowTestTag = "settings_auto_resume_card",
          switchTestTag = "settings_auto_resume_toggle"
        )
        SettingsGroupDivider()
        SettingsToggleRow(
          icon = Icons.Default.BrightnessHigh,
          title = stringResource(R.string.settings_keep_screen_on_title),
          description = stringResource(R.string.settings_keep_screen_on_desc),
          checked = isKeepScreenOnEnabled,
          accentColor = CarAmber,
          onToggle = onToggleKeepScreenOn,
          rowTestTag = "settings_keep_screen_on_card",
          switchTestTag = "settings_keep_screen_on_toggle"
        )
        SettingsGroupDivider()
        SettingsToggleRow(
          icon = if (isReverseMuted) Icons.Default.Warning else Icons.Default.DirectionsCar,
          title = stringResource(R.string.settings_reverse_mute_title),
          description = stringResource(R.string.settings_reverse_mute_desc),
          checked = isReverseMuted,
          accentColor = if (isReverseMuted) CarRed else CarGreen,
          onToggle = onToggleReverseGear,
          rowTestTag = "settings_reverse_gear_card",
          switchTestTag = "settings_reverse_gear_toggle",
          inlineTag = if (isReverseMuted) stringResource(R.string.settings_reverse_badge_on) else null
        )
      }
    }

    // 2. Sleep Timer Section
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      SettingsSectionHeader(
        title = stringResource(R.string.settings_section_sleep_timer),
        trailing = if (isSleepTimerActive) {
          {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(CarAmber.copy(alpha = 0.2f))
                .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
              Text(
                text = "${sleepTimerRemainingMin}m",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = CarAmber
              )
            }
          }
        } else {
          null
        }
      )

      SettingsGroupCard {
        Column(modifier = Modifier.padding(12.dp)) {
          SleepTimerSettingsContent(
            remainingMinutes = sleepTimerRemainingMin,
            isTimerActive = isSleepTimerActive,
            onSetTimer = onSetSleepTimer,
            onCancelTimer = onCancelSleepTimer,
            modifier = Modifier.fillMaxWidth()
          )
        }
      }
    }
  }
}

/**
 * Local Config & Library JSON Backup / Restore Card (SAF), cleanly hosted in System & Data.
 */
@Composable
fun CarBackupSettingsCard(
  onExportBackup: () -> Unit,
  onImportBackup: () -> Unit,
  modifier: Modifier = Modifier
) {
  val themePrimary = LocalCarTheme.current.primary

  SettingsGroupCard(modifier = modifier.testTag("settings_backup_card")) {
    Column(
      modifier = Modifier.padding(CarUiTokens.CardInnerPadding),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = stringResource(R.string.settings_backup_section_title),
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
        Text(
          text = stringResource(R.string.settings_backup_desc),
          fontSize = 11.sp,
          color = CarTextMuted,
          lineHeight = 14.5.sp
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
          onClick = onExportBackup,
          shape = CarUiTokens.ChipShape,
          border = BorderStroke(1.dp, themePrimary.copy(alpha = 0.65f)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = themePrimary),
          modifier = Modifier
            .weight(1f)
            .defaultMinSize(minHeight = 48.dp)
            .testTag("settings_export_backup_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Upload,
            contentDescription = stringResource(R.string.settings_backup_export_btn),
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            stringResource(R.string.settings_backup_export_btn),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        OutlinedButton(
          onClick = onImportBackup,
          shape = CarUiTokens.ChipShape,
          border = BorderStroke(1.dp, CarBorder),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = CarTextPrimary),
          modifier = Modifier
            .weight(1f)
            .defaultMinSize(minHeight = 48.dp)
            .testTag("settings_import_backup_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Download,
            contentDescription = stringResource(R.string.settings_backup_import_btn),
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            stringResource(R.string.settings_backup_import_btn),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}

@Composable
private fun SettingsVerticalTabItem(
  tab: SettingsTab,
  icon: ImageVector,
  badgeText: String?,
  badgeColor: Color,
  isSelected: Boolean,
  activeColor: Color,
  onClick: () -> Unit
) {
  val isLiteMode = LocalIsLitePerformanceMode.current
  val targetBg = if (isSelected) activeColor.copy(alpha = 0.18f) else Color.Transparent
  val targetBorder = if (isSelected) activeColor.copy(alpha = 0.50f) else Color.Transparent
  val targetContent = if (isSelected) activeColor else CarTextSecondary
  val bgColor = if (isLiteMode) targetBg else animateColorAsState(
    targetValue = targetBg,
    animationSpec = tween(durationMillis = 180),
    label = "settings_tab_bg"
  ).value
  val borderColor = if (isLiteMode) targetBorder else animateColorAsState(
    targetValue = targetBorder,
    animationSpec = tween(durationMillis = 180),
    label = "settings_tab_border"
  ).value
  val contentColor = if (isLiteMode) targetContent else animateColorAsState(
    targetValue = targetContent,
    animationSpec = tween(durationMillis = 180),
    label = "settings_tab_content"
  ).value

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = CarUiTokens.SecondaryNavItemHeight)
      .background(bgColor, CarUiTokens.CardShape)
      .border(1.dp, borderColor, CarUiTokens.CardShape)
      .clip(CarUiTokens.CardShape)
      .clickable { onClick() }
      .padding(horizontal = 10.dp, vertical = 9.dp)
      .testTag(tabTestTag(tab)),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f)
    ) {
      val tabLabel = stringResource(tab.labelRes)
      Icon(
        imageVector = icon,
        contentDescription = tabLabel,
        tint = contentColor,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = tabLabel,
        fontSize = 12.5.sp,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
        color = if (isSelected) CarTextPrimary else CarTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    if (badgeText != null) {
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(5.dp))
          .background(badgeColor.copy(alpha = 0.2f))
          .padding(horizontal = 5.dp, vertical = 2.dp)
      ) {
        Text(
          text = badgeText,
          fontSize = 9.sp,
          fontWeight = FontWeight.Bold,
          color = badgeColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
private fun SettingsCompactSegmentTab(
  tab: SettingsTab,
  icon: ImageVector,
  isSelected: Boolean,
  activeColor: Color,
  statusDotColor: Color?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val fullLabel = stringResource(tab.labelRes)
  val compactLabel = stringResource(compactTabLabelRes(tab))

  Box(
    modifier = modifier
      .defaultMinSize(minHeight = 44.dp)
      .clip(CarUiTokens.ChipShape)
      .background(if (isSelected) activeColor.copy(alpha = 0.2f) else Color.Transparent)
      .border(
        width = if (isSelected) 0.9.dp else 0.dp,
        color = if (isSelected) activeColor.copy(alpha = 0.55f) else Color.Transparent,
        shape = CarUiTokens.ChipShape
      )
      .clickable { onClick() }
      .padding(horizontal = 4.dp, vertical = 6.dp)
      .testTag(tabTestTag(tab)),
    contentAlignment = Alignment.Center
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = fullLabel,
        tint = if (isSelected) activeColor else CarTextSecondary,
        modifier = Modifier.size(15.dp)
      )
      Text(
        text = compactLabel,
        fontSize = 11.5.sp,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
        color = if (isSelected) CarTextPrimary else CarTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    if (statusDotColor != null) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(top = 4.dp, end = 4.dp)
          .size(6.dp)
          .clip(CircleShape)
          .background(statusDotColor)
      )
    }
  }
}

private fun tabIcon(tab: SettingsTab): ImageVector = when (tab) {
  SettingsTab.EQUALIZER -> Icons.Default.Equalizer
  SettingsTab.THEME -> Icons.Default.Palette
  SettingsTab.PERFORMANCE -> Icons.Default.Memory
  SettingsTab.DRIVING_TIMER -> Icons.Default.Bedtime
}

private fun compactTabLabelRes(tab: SettingsTab): Int = when (tab) {
  SettingsTab.EQUALIZER -> R.string.settings_tab_audio_compact
  SettingsTab.THEME -> R.string.settings_tab_theme_compact
  SettingsTab.PERFORMANCE -> R.string.settings_tab_system_compact
  SettingsTab.DRIVING_TIMER -> R.string.settings_tab_driving_compact
}

private fun tabTestTag(tab: SettingsTab): String = when (tab) {
  SettingsTab.EQUALIZER -> "settings_tab_equalizer"
  SettingsTab.THEME -> "settings_tab_theme"
  SettingsTab.PERFORMANCE -> "settings_tab_performance"
  SettingsTab.DRIVING_TIMER -> "settings_tab_driving_timer"
}

@Composable
private fun tabBadgeText(
  tab: SettingsTab,
  activeEqualizer: EqualizerPreset,
  isEqEnabled: Boolean,
  currentTheme: CarThemePreset,
  isAutoCoverThemeEnabled: Boolean,
  isAutoNightModeEnabled: Boolean,
  isLitePerformanceMode: Boolean,
  isSleepTimerActive: Boolean,
  sleepTimerRemainingMin: Int,
  isReverseMuted: Boolean
): String? = when (tab) {
  SettingsTab.EQUALIZER -> if (!isEqEnabled) {
    stringResource(R.string.eq_master_bypass)
  } else {
    activeEqualizer.shortNameRes?.let { stringResource(it) } ?: activeEqualizer.resolvedShortName()
  }
  SettingsTab.THEME -> when {
    currentTheme.isStealthNightMode -> stringResource(R.string.settings_badge_dark)
    isAutoNightModeEnabled -> stringResource(R.string.settings_badge_auto_night)
    isAutoCoverThemeEnabled -> stringResource(R.string.settings_badge_cover)
    else -> null
  }
  SettingsTab.PERFORMANCE -> if (isLitePerformanceMode) stringResource(R.string.settings_badge_lite) else null
  SettingsTab.DRIVING_TIMER -> when {
    isReverseMuted -> stringResource(R.string.settings_badge_reverse)
    isSleepTimerActive -> "${sleepTimerRemainingMin}m"
    else -> null
  }
}

@Composable
private fun tabBadgeColor(
  tab: SettingsTab,
  isReverseMuted: Boolean,
  isSleepTimerActive: Boolean,
  themePrimary: Color
): Color = when (tab) {
  SettingsTab.DRIVING_TIMER -> if (isReverseMuted) CarRed else if (isSleepTimerActive) CarAmber else themePrimary
  SettingsTab.PERFORMANCE -> CarAmber
  else -> themePrimary
}

/**
 * In-app Language Selector Card (Follow System / Simplified Chinese / English).
 * Hosted at the top of Settings -> System & Data so users can switch UI language live
 * without restarting playback or impacting Android 5.x legacy head units.
 */
@Composable
fun CarLanguageSettingsCard(
  selectedLanguage: AppLanguage,
  onSelectLanguage: (AppLanguage) -> Unit,
  modifier: Modifier = Modifier
) {
  val themePrimary = LocalCarTheme.current.primary

  SettingsGroupCard(modifier = modifier.testTag("settings_language_card")) {
    Column(
      modifier = Modifier.padding(CarUiTokens.CardInnerPadding),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(
          imageVector = Icons.Default.Language,
          contentDescription = null,
          tint = themePrimary,
          modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.settings_language_title),
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary
          )
          Spacer(modifier = Modifier.height(1.dp))
          Text(
            text = stringResource(R.string.settings_language_desc),
            fontSize = 10.5.sp,
            color = CarTextMuted,
            lineHeight = 14.sp
          )
        }
      }

      val options = listOf(
        Triple(AppLanguage.SYSTEM, R.string.settings_language_system, "settings_language_system"),
        Triple(AppLanguage.CHINESE, R.string.settings_language_zh, "settings_language_zh"),
        Triple(AppLanguage.ENGLISH, R.string.settings_language_en, "settings_language_en")
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        options.forEach { (language, labelRes, tag) ->
          val isSelected = selectedLanguage == language
          Box(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = CarUiTokens.MinTouchTarget)
              .clip(CarUiTokens.ChipShape)
              .background(
                if (isSelected) themePrimary.copy(alpha = 0.16f) else CarBg.copy(alpha = 0.45f)
              )
              .border(
                width = if (isSelected) 1.2.dp else 0.8.dp,
                color = if (isSelected) themePrimary else CarBorder,
                shape = CarUiTokens.ChipShape
              )
              .clickable { onSelectLanguage(language) }
              .padding(horizontal = 8.dp, vertical = 10.dp)
              .testTag(tag),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = stringResource(labelRes),
              fontSize = 12.5.sp,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              color = if (isSelected) themePrimary else CarTextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    }
  }
}
