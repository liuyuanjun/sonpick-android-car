package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.GalaSensitivity
import com.example.model.EqualizerPreset
import com.example.model.LyricFontSize
import com.example.ui.dialogs.CarThemeSettingsContent
import com.example.ui.dialogs.EqualizerSettingsContent
import com.example.ui.dialogs.SleepTimerSettingsContent
import com.example.ui.theme.CarAccentColor
import com.example.ui.theme.CarAmber
import com.example.ui.theme.CarBg
import com.example.ui.theme.CarBorder
import com.example.ui.theme.CarGreen
import com.example.ui.theme.CarRed
import com.example.ui.theme.CarSurface
import com.example.ui.theme.CarSurfaceVariant
import com.example.ui.theme.CarTextMuted
import com.example.ui.theme.CarTextPrimary
import com.example.ui.theme.CarTextSecondary
import com.example.ui.theme.CarThemePreset
import com.example.ui.theme.LocalCarTheme
import com.example.viewmodel.SettingsTab

/**
 * Embedded Automotive Settings Center hosted inside the main display stage.
 * Preserves the primary left navigation rail and bottom playback controls bar so
 * drivers/passengers can audition EQ presets, preview cabin themes, manage cache,
 * and configure sleep/reverse safety without leaving playback controls.
 */
@Composable
fun CarSettingsScreen(
  activeTab: SettingsTab,
  activeEqualizer: EqualizerPreset,
  currentTheme: CarThemePreset,
  isAutoCoverThemeEnabled: Boolean,
  isCoverThemeApplied: Boolean,
  isLitePerformanceMode: Boolean,
  isSleepTimerActive: Boolean,
  sleepTimerRemainingMin: Int,
  isReverseMuted: Boolean,
  onSelectTab: (SettingsTab) -> Unit,
  onSelectEqualizerPreset: (EqualizerPreset) -> Unit,
  onToggleAutoCoverTheme: () -> Unit,
  onSelectThemePreset: (CarThemePreset) -> Unit,
  onToggleStealthNightMode: () -> Unit,
  onSetCustomAccent: (CarAccentColor) -> Unit,
  onResetDefaultTheme: () -> Unit,
  onSetSleepTimer: (Int) -> Unit,
  onCancelSleepTimer: () -> Unit,
  onToggleReverseGear: () -> Unit,
  onClose: () -> Unit,
  performanceContent: @Composable () -> Unit,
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
  onResetEqualizer: () -> Unit = {},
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

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            CarBg.copy(alpha = 0.97f),
            CarSurface.copy(alpha = 0.96f)
          )
        )
      )
      .padding(horizontal = 14.dp, vertical = 10.dp)
      .testTag("car_settings_screen")
  ) {
    // Top Header Bar
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f)
      ) {
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(themePrimary.copy(alpha = 0.16f))
            .border(1.dp, themePrimary.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.Tune,
            contentDescription = null,
            tint = themePrimary,
            modifier = Modifier.size(18.dp)
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Text(
            text = "系统设置中心",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = activeTab.subtitle,
            fontSize = 11.sp,
            color = CarTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        if (activeTab == SettingsTab.THEME) {
          OutlinedButton(
            onClick = onResetDefaultTheme,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, CarBorder),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CarTextSecondary),
            modifier = Modifier
              .defaultMinSize(minHeight = 48.dp)
              .testTag("settings_reset_theme_btn")
          ) {
            Icon(
              imageVector = Icons.Default.RestartAlt,
              contentDescription = null,
              modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("恢复默认", fontSize = 12.sp)
          }
        }

        Box(
          modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CarSurfaceVariant.copy(alpha = 0.85f))
            .border(1.dp, CarBorder, RoundedCornerShape(10.dp))
            .clickable { onClose() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("settings_close_btn"),
          contentAlignment = Alignment.Center
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "关闭设置中心",
              tint = CarTextPrimary,
              modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "返回",
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
              color = CarTextPrimary
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Responsive Body: Left Vertical Tab Rail (Car Landscape) or Top Horizontal Tab Bar (Compact Phone)
    BoxWithConstraints(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
    ) {
      val isWideSettings = maxWidth >= 520.dp

      if (isWideSettings) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          // Left Group Tab Rail
          Column(
            modifier = Modifier
              .width(156.dp)
              .fillMaxHeight()
              .clip(RoundedCornerShape(14.dp))
              .background(CarSurface.copy(alpha = 0.88f))
              .border(1.dp, CarBorder.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
              .padding(8.dp)
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            SettingsTab.entries.forEach { tab ->
              SettingsVerticalTabItem(
                tab = tab,
                icon = tabIcon(tab),
                badgeText = tabBadgeText(
                  tab = tab,
                  activeEqualizer = activeEqualizer,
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

          // Right Settings Detail Pane
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .clip(RoundedCornerShape(14.dp))
              .background(CarSurface.copy(alpha = 0.76f))
              .border(1.dp, CarBorder.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
              .padding(14.dp)
          ) {
            SettingsTabContentHost(
              activeTab = activeTab,
              activeEqualizer = activeEqualizer,
              currentTheme = currentTheme,
              isAutoCoverThemeEnabled = isAutoCoverThemeEnabled,
              isCoverThemeApplied = isCoverThemeApplied,
              isAutoNightModeEnabled = isAutoNightModeEnabled,
              isSleepTimerActive = isSleepTimerActive,
              sleepTimerRemainingMin = sleepTimerRemainingMin,
              isReverseMuted = isReverseMuted,
              isAutoResumeOnStartEnabled = isAutoResumeOnStartEnabled,
              isKeepScreenOnEnabled = isKeepScreenOnEnabled,
              isAutoHideControlsBarEnabled = isAutoHideControlsBarEnabled,
              isAudioFadeEnabled = isAudioFadeEnabled,
              isReplayGainEnabled = isReplayGainEnabled,
              stereoBalance = stereoBalance,
              galaSensitivity = galaSensitivity,
              currentSpeedKmh = currentSpeedKmh,
              onSelectEqualizerPreset = onSelectEqualizerPreset,
              onUpdateEqualizerBand = onUpdateEqualizerBand,
              onUpdateEqualizerBassBoost = onUpdateEqualizerBassBoost,
              onResetEqualizer = onResetEqualizer,
              onToggleAudioFade = onToggleAudioFade,
              onToggleReplayGain = onToggleReplayGain,
              onSetStereoBalance = onSetStereoBalance,
              onSetGalaSensitivity = onSetGalaSensitivity,
              onToggleAutoCoverTheme = onToggleAutoCoverTheme,
              onToggleAutoNightMode = onToggleAutoNightMode,
              onSelectThemePreset = onSelectThemePreset,
              onToggleStealthNightMode = onToggleStealthNightMode,
              onSetCustomAccent = onSetCustomAccent,
              onSetSleepTimer = onSetSleepTimer,
              onCancelSleepTimer = onCancelSleepTimer,
              onToggleReverseGear = onToggleReverseGear,
              onToggleAutoResumeOnStart = onToggleAutoResumeOnStart,
              onToggleKeepScreenOn = onToggleKeepScreenOn,
              onToggleAutoHideControlsBar = onToggleAutoHideControlsBar,
              lyricFontSize = lyricFontSize,
              onSelectLyricFontSize = onSelectLyricFontSize,
              onExportBackup = onExportBackup,
              onImportBackup = onImportBackup,
              performanceContent = performanceContent
            )
          }
        }
      } else {
        Column(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            SettingsTab.entries.forEach { tab ->
              SettingsCompactTabChip(
                tab = tab,
                icon = tabIcon(tab),
                isSelected = activeTab == tab,
                activeColor = themePrimary,
                onClick = { onSelectTab(tab) }
              )
            }
          }

          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(CarSurface.copy(alpha = 0.76f))
              .border(1.dp, CarBorder.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
              .padding(12.dp)
          ) {
            SettingsTabContentHost(
              activeTab = activeTab,
              activeEqualizer = activeEqualizer,
              currentTheme = currentTheme,
              isAutoCoverThemeEnabled = isAutoCoverThemeEnabled,
              isCoverThemeApplied = isCoverThemeApplied,
              isAutoNightModeEnabled = isAutoNightModeEnabled,
              isSleepTimerActive = isSleepTimerActive,
              sleepTimerRemainingMin = sleepTimerRemainingMin,
              isReverseMuted = isReverseMuted,
              isAutoResumeOnStartEnabled = isAutoResumeOnStartEnabled,
              isKeepScreenOnEnabled = isKeepScreenOnEnabled,
              isAutoHideControlsBarEnabled = isAutoHideControlsBarEnabled,
              isAudioFadeEnabled = isAudioFadeEnabled,
              isReplayGainEnabled = isReplayGainEnabled,
              stereoBalance = stereoBalance,
              galaSensitivity = galaSensitivity,
              currentSpeedKmh = currentSpeedKmh,
              onSelectEqualizerPreset = onSelectEqualizerPreset,
              onUpdateEqualizerBand = onUpdateEqualizerBand,
              onUpdateEqualizerBassBoost = onUpdateEqualizerBassBoost,
              onResetEqualizer = onResetEqualizer,
              onToggleAudioFade = onToggleAudioFade,
              onToggleReplayGain = onToggleReplayGain,
              onSetStereoBalance = onSetStereoBalance,
              onSetGalaSensitivity = onSetGalaSensitivity,
              onToggleAutoCoverTheme = onToggleAutoCoverTheme,
              onToggleAutoNightMode = onToggleAutoNightMode,
              onSelectThemePreset = onSelectThemePreset,
              onToggleStealthNightMode = onToggleStealthNightMode,
              onSetCustomAccent = onSetCustomAccent,
              onSetSleepTimer = onSetSleepTimer,
              onCancelSleepTimer = onCancelSleepTimer,
              onToggleReverseGear = onToggleReverseGear,
              onToggleAutoResumeOnStart = onToggleAutoResumeOnStart,
              onToggleKeepScreenOn = onToggleKeepScreenOn,
              onToggleAutoHideControlsBar = onToggleAutoHideControlsBar,
              lyricFontSize = lyricFontSize,
              onSelectLyricFontSize = onSelectLyricFontSize,
              onExportBackup = onExportBackup,
              onImportBackup = onImportBackup,
              performanceContent = performanceContent
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsTabContentHost(
  activeTab: SettingsTab,
  activeEqualizer: EqualizerPreset,
  currentTheme: CarThemePreset,
  isAutoCoverThemeEnabled: Boolean,
  isCoverThemeApplied: Boolean,
  isAutoNightModeEnabled: Boolean,
  isSleepTimerActive: Boolean,
  sleepTimerRemainingMin: Int,
  isReverseMuted: Boolean,
  isAutoResumeOnStartEnabled: Boolean,
  isKeepScreenOnEnabled: Boolean,
  isAutoHideControlsBarEnabled: Boolean,
  isAudioFadeEnabled: Boolean,
  isReplayGainEnabled: Boolean,
  stereoBalance: Float,
  galaSensitivity: GalaSensitivity,
  currentSpeedKmh: Int,
  onSelectEqualizerPreset: (EqualizerPreset) -> Unit,
  onUpdateEqualizerBand: (Int, Float) -> Unit,
  onUpdateEqualizerBassBoost: (Float) -> Unit,
  onResetEqualizer: () -> Unit,
  onToggleAudioFade: () -> Unit,
  onToggleReplayGain: () -> Unit,
  onSetStereoBalance: (Float) -> Unit,
  onSetGalaSensitivity: (GalaSensitivity) -> Unit,
  onToggleAutoCoverTheme: () -> Unit,
  onToggleAutoNightMode: () -> Unit,
  onSelectThemePreset: (CarThemePreset) -> Unit,
  onToggleStealthNightMode: () -> Unit,
  onSetCustomAccent: (CarAccentColor) -> Unit,
  onSetSleepTimer: (Int) -> Unit,
  onCancelSleepTimer: () -> Unit,
  onToggleReverseGear: () -> Unit,
  onToggleAutoResumeOnStart: () -> Unit,
  onToggleKeepScreenOn: () -> Unit,
  onToggleAutoHideControlsBar: () -> Unit,
  lyricFontSize: LyricFontSize,
  onSelectLyricFontSize: (LyricFontSize) -> Unit,
  onExportBackup: () -> Unit,
  onImportBackup: () -> Unit,
  performanceContent: @Composable () -> Unit
) {
  when (activeTab) {
    SettingsTab.EQUALIZER -> {
      EqualizerSettingsContent(
        activePreset = activeEqualizer,
        onSelectPreset = onSelectEqualizerPreset,
        isAudioFadeEnabled = isAudioFadeEnabled,
        isReplayGainEnabled = isReplayGainEnabled,
        stereoBalance = stereoBalance,
        galaSensitivity = galaSensitivity,
        currentSpeedKmh = currentSpeedKmh,
        onUpdateBand = onUpdateEqualizerBand,
        onUpdateBassBoost = onUpdateEqualizerBassBoost,
        onResetEqualizer = onResetEqualizer,
        onToggleAudioFade = onToggleAudioFade,
        onToggleReplayGain = onToggleReplayGain,
        onSetStereoBalance = onSetStereoBalance,
        onSetGalaSensitivity = onSetGalaSensitivity,
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
      )
    }

    SettingsTab.THEME -> {
      CarThemeSettingsContent(
        currentTheme = currentTheme,
        isAutoCoverThemeEnabled = isAutoCoverThemeEnabled,
        isCoverThemeApplied = isCoverThemeApplied,
        isAutoNightModeEnabled = isAutoNightModeEnabled,
        onToggleAutoCoverTheme = onToggleAutoCoverTheme,
        onToggleAutoNightMode = onToggleAutoNightMode,
        onSelectPreset = onSelectThemePreset,
        onToggleStealthNightMode = onToggleStealthNightMode,
        onSetCustomAccent = onSetCustomAccent,
        modifier = Modifier.fillMaxSize()
      )
    }

    SettingsTab.PERFORMANCE -> {
      performanceContent()
    }

    SettingsTab.DRIVING_TIMER -> {
      DrivingAndTimerSettingsContent(
        isAutoResumeOnStartEnabled = isAutoResumeOnStartEnabled,
        isKeepScreenOnEnabled = isKeepScreenOnEnabled,
        isAutoHideControlsBarEnabled = isAutoHideControlsBarEnabled,
        isReverseMuted = isReverseMuted,
        isSleepTimerActive = isSleepTimerActive,
        sleepTimerRemainingMin = sleepTimerRemainingMin,
        lyricFontSize = lyricFontSize,
        onToggleAutoResumeOnStart = onToggleAutoResumeOnStart,
        onToggleKeepScreenOn = onToggleKeepScreenOn,
        onToggleAutoHideControlsBar = onToggleAutoHideControlsBar,
        onToggleReverseGear = onToggleReverseGear,
        onSetSleepTimer = onSetSleepTimer,
        onCancelSleepTimer = onCancelSleepTimer,
        onSelectLyricFontSize = onSelectLyricFontSize,
        onExportBackup = onExportBackup,
        onImportBackup = onImportBackup,
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
      )
    }
  }
}

@Composable
private fun DrivingAndTimerSettingsContent(
  isAutoResumeOnStartEnabled: Boolean,
  isKeepScreenOnEnabled: Boolean,
  isAutoHideControlsBarEnabled: Boolean,
  isReverseMuted: Boolean,
  isSleepTimerActive: Boolean,
  sleepTimerRemainingMin: Int,
  lyricFontSize: LyricFontSize,
  onToggleAutoResumeOnStart: () -> Unit,
  onToggleKeepScreenOn: () -> Unit,
  onToggleAutoHideControlsBar: () -> Unit,
  onToggleReverseGear: () -> Unit,
  onSetSleepTimer: (Int) -> Unit,
  onCancelSleepTimer: () -> Unit,
  onSelectLyricFontSize: (LyricFontSize) -> Unit,
  onExportBackup: () -> Unit,
  onImportBackup: () -> Unit,
  modifier: Modifier = Modifier
) {
  val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
  val themePrimary = LocalCarTheme.current.primary

  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    // 0A. Auto-Resume on Startup Switch (上车自动续播)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(if (isAutoResumeOnStartEnabled) themePrimary.copy(alpha = 0.12f) else CarSurfaceVariant.copy(alpha = 0.72f))
        .border(
          width = 1.dp,
          color = if (isAutoResumeOnStartEnabled) themePrimary.copy(alpha = 0.55f) else CarBorder,
          shape = RoundedCornerShape(12.dp)
        )
        .clickable { onToggleAutoResumeOnStart() }
        .padding(14.dp)
        .testTag("settings_auto_resume_card"),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f)
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (isAutoResumeOnStartEnabled) themePrimary.copy(alpha = 0.22f) else CarSurface),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.PlayCircle,
            contentDescription = "上车自动续播",
            tint = if (isAutoResumeOnStartEnabled) themePrimary else CarTextSecondary,
            modifier = Modifier.size(20.dp)
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "上车自动续播",
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = if (isAutoResumeOnStartEnabled) themePrimary else CarTextPrimary
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(if (isAutoResumeOnStartEnabled) themePrimary.copy(alpha = 0.2f) else CarSurface)
                .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
              Text(
                text = if (isAutoResumeOnStartEnabled) "已开启" else "仅恢复现场",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isAutoResumeOnStartEnabled) themePrimary else CarTextSecondary
              )
            }
          }
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = "车机通电启动时自动恢复上次曲目、播放进度与队列并开始播放；关闭后仅定位至上次进度待机",
            fontSize = 11.sp,
            color = CarTextSecondary,
            lineHeight = 15.sp
          )
        }
      }

      Spacer(modifier = Modifier.width(10.dp))

      Switch(
        checked = isAutoResumeOnStartEnabled,
        onCheckedChange = { onToggleAutoResumeOnStart() },
        colors = SwitchDefaults.colors(
          checkedThumbColor = onPrimaryColor,
          checkedTrackColor = themePrimary,
          uncheckedThumbColor = CarTextSecondary,
          uncheckedTrackColor = CarSurface
        ),
        modifier = Modifier.testTag("settings_auto_resume_toggle")
      )
    }

    // 0B. Keep Screen On While Driving Switch (行车屏幕常亮)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(if (isKeepScreenOnEnabled) CarAmber.copy(alpha = 0.10f) else CarSurfaceVariant.copy(alpha = 0.72f))
        .border(
          width = 1.dp,
          color = if (isKeepScreenOnEnabled) CarAmber.copy(alpha = 0.55f) else CarBorder,
          shape = RoundedCornerShape(12.dp)
        )
        .clickable { onToggleKeepScreenOn() }
        .padding(14.dp)
        .testTag("settings_keep_screen_on_card"),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f)
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (isKeepScreenOnEnabled) CarAmber.copy(alpha = 0.22f) else CarSurface),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.BrightnessHigh,
            contentDescription = "行车屏幕常亮",
            tint = if (isKeepScreenOnEnabled) CarAmber else CarTextSecondary,
            modifier = Modifier.size(20.dp)
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "行车屏幕常亮",
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = if (isKeepScreenOnEnabled) CarAmber else CarTextPrimary
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(if (isKeepScreenOnEnabled) CarAmber.copy(alpha = 0.2f) else CarSurface)
                .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
              Text(
                text = if (isKeepScreenOnEnabled) "防息屏" else "跟随系统",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isKeepScreenOnEnabled) CarAmber else CarTextSecondary
              )
            }
          }
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = "播放界面保持中控屏幕常亮，避免行车途中黑屏锁屏（HUD 驾驶模式默认保持常亮）",
            fontSize = 11.sp,
            color = CarTextSecondary,
            lineHeight = 15.sp
          )
        }
      }

      Spacer(modifier = Modifier.width(10.dp))

      Switch(
        checked = isKeepScreenOnEnabled,
        onCheckedChange = { onToggleKeepScreenOn() },
        colors = SwitchDefaults.colors(
          checkedThumbColor = onPrimaryColor,
          checkedTrackColor = CarAmber,
          uncheckedThumbColor = CarTextSecondary,
          uncheckedTrackColor = CarSurface
        ),
        modifier = Modifier.testTag("settings_keep_screen_on_toggle")
      )
    }

    // 0C. Immersive Auto-Hide Controls Bar Switch (沉浸播放自动隐藏底栏)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(if (isAutoHideControlsBarEnabled) themePrimary.copy(alpha = 0.12f) else CarSurfaceVariant.copy(alpha = 0.72f))
        .border(
          width = 1.dp,
          color = if (isAutoHideControlsBarEnabled) themePrimary.copy(alpha = 0.55f) else CarBorder,
          shape = RoundedCornerShape(12.dp)
        )
        .clickable { onToggleAutoHideControlsBar() }
        .padding(14.dp)
        .testTag("settings_auto_hide_bar_card"),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f)
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (isAutoHideControlsBarEnabled) themePrimary.copy(alpha = 0.22f) else CarSurface),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.Fullscreen,
            contentDescription = "沉浸播放自动隐藏底栏",
            tint = if (isAutoHideControlsBarEnabled) themePrimary else CarTextSecondary,
            modifier = Modifier.size(20.dp)
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "沉浸播放自动隐藏底栏",
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = if (isAutoHideControlsBarEnabled) themePrimary else CarTextPrimary
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(if (isAutoHideControlsBarEnabled) themePrimary.copy(alpha = 0.2f) else CarSurface)
                .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
              Text(
                text = if (isAutoHideControlsBarEnabled) "12秒隐藏" else "常驻显示",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isAutoHideControlsBarEnabled) themePrimary else CarTextSecondary
              )
            }
          }
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = "播放界面连续 12 秒无操作时自动下滑隐藏底部播放栏并保留极细进度条，轻触屏幕或底部热区即可滑出恢复",
            fontSize = 11.sp,
            color = CarTextSecondary,
            lineHeight = 15.sp
          )
        }
      }

      Spacer(modifier = Modifier.width(10.dp))

      Switch(
        checked = isAutoHideControlsBarEnabled,
        onCheckedChange = { onToggleAutoHideControlsBar() },
        colors = SwitchDefaults.colors(
          checkedThumbColor = onPrimaryColor,
          checkedTrackColor = themePrimary,
          uncheckedThumbColor = CarTextSecondary,
          uncheckedTrackColor = CarSurface
        ),
        modifier = Modifier.testTag("settings_auto_hide_bar_toggle")
      )
    }

    // 1. Reverse Gear Auto-Mute Safety & Simulation Control
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(if (isReverseMuted) CarRed.copy(alpha = 0.12f) else CarSurfaceVariant.copy(alpha = 0.72f))
        .border(
          width = 1.dp,
          color = if (isReverseMuted) CarRed.copy(alpha = 0.55f) else CarBorder,
          shape = RoundedCornerShape(12.dp)
        )
        .clickable { onToggleReverseGear() }
        .padding(14.dp)
        .testTag("settings_reverse_gear_card"),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f)
        ) {
          Box(
            modifier = Modifier
              .size(38.dp)
              .clip(CircleShape)
              .background(if (isReverseMuted) CarRed.copy(alpha = 0.22f) else CarGreen.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = if (isReverseMuted) Icons.Default.Warning else Icons.Default.DirectionsCar,
              contentDescription = "倒车R档静音保护",
              tint = if (isReverseMuted) CarRed else CarGreen,
              modifier = Modifier.size(20.dp)
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = "倒车 R 档防惊吓静音",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (isReverseMuted) CarRed else CarTextPrimary
              )
              Spacer(modifier = Modifier.width(6.dp))
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(4.dp))
                  .background(if (isReverseMuted) CarRed.copy(alpha = 0.22f) else CarGreen.copy(alpha = 0.16f))
                  .padding(horizontal = 6.dp, vertical = 2.dp)
              ) {
                Text(
                  text = if (isReverseMuted) "静音保护中" else "待命监听",
                  fontSize = 9.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (isReverseMuted) CarRed else CarGreen
                )
              }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
              text = "挂入 R 档时瞬时自动静音，优先保障倒车雷达与后方环境听音安全；此处支持手动模拟切换",
              fontSize = 11.sp,
              color = CarTextSecondary,
              lineHeight = 15.sp
            )
          }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Switch(
          checked = isReverseMuted,
          onCheckedChange = { onToggleReverseGear() },
          colors = SwitchDefaults.colors(
            checkedThumbColor = onPrimaryColor,
            checkedTrackColor = CarRed,
            uncheckedThumbColor = CarTextSecondary,
            uncheckedTrackColor = CarSurface
          ),
          modifier = Modifier.testTag("settings_reverse_gear_toggle")
        )
      }
    }

    // 2. Sleep Timer Section
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(CarSurfaceVariant.copy(alpha = 0.55f))
        .border(1.dp, CarBorder, RoundedCornerShape(12.dp))
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Default.Bedtime,
          contentDescription = null,
          tint = CarAmber,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "睡眠定时自动淡出",
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
      }

      SleepTimerSettingsContent(
        remainingMinutes = sleepTimerRemainingMin,
        isTimerActive = isSleepTimerActive,
        onSetTimer = onSetSleepTimer,
        onCancelTimer = onCancelSleepTimer,
        modifier = Modifier.fillMaxWidth()
      )
    }

    // 3. Lyric Font Size Selector (小 / 中 / 大)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(CarSurfaceVariant.copy(alpha = 0.55f))
        .border(1.dp, CarBorder, RoundedCornerShape(12.dp))
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = Icons.Default.FormatSize,
          contentDescription = "歌词字号",
          tint = themePrimary,
          modifier = Modifier.size(18.dp)
        )
        Column {
          Text(
            text = "歌词显示字号",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary
          )
          Text(
            text = "调整驾驶席远距阅读歌词时的主副字号大小，也可在歌词界面顶部一键切换",
            fontSize = 11.sp,
            color = CarTextSecondary
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        LyricFontSize.entries.forEach { size ->
          val isSelected = lyricFontSize == size
          Box(
            modifier = Modifier
              .weight(1f)
              .defaultMinSize(minHeight = 48.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(if (isSelected) themePrimary.copy(alpha = 0.2f) else CarSurface)
              .border(
                width = 1.dp,
                color = if (isSelected) themePrimary else CarBorder,
                shape = RoundedCornerShape(10.dp)
              )
              .clickable { onSelectLyricFontSize(size) }
              .testTag("settings_lyric_font_${size.name.lowercase()}"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "${size.label}字号",
              fontSize = 13.sp,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              color = if (isSelected) themePrimary else CarTextSecondary
            )
          }
        }
      }
    }

    // 4. Local Config & Library JSON Backup / Restore (SAF)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(CarSurfaceVariant.copy(alpha = 0.55f))
        .border(1.dp, CarBorder, RoundedCornerShape(12.dp))
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = "本地配置备份与恢复（JSON）",
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
        Text(
          text = "一键导出或恢复私有云 WebDAV 地址、我喜欢收藏、自定义歌单、均衡器与座舱偏好设置（换车机/重装免重新配置）",
          fontSize = 11.sp,
          color = CarTextSecondary,
          lineHeight = 15.sp
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
          onClick = onExportBackup,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, themePrimary.copy(alpha = 0.65f)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = themePrimary),
          modifier = Modifier
            .weight(1f)
            .defaultMinSize(minHeight = 48.dp)
            .testTag("settings_export_backup_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Upload,
            contentDescription = "导出配置 JSON",
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("导出配置 JSON", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
        }

        OutlinedButton(
          onClick = onImportBackup,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, CarBorder),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = CarTextPrimary),
          modifier = Modifier
            .weight(1f)
            .defaultMinSize(minHeight = 48.dp)
            .testTag("settings_import_backup_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Download,
            contentDescription = "导入恢复备份",
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("导入恢复备份", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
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
  val bgColor by animateColorAsState(
    targetValue = if (isSelected) activeColor.copy(alpha = 0.18f) else Color.Transparent,
    animationSpec = tween(durationMillis = 180),
    label = "settings_tab_bg"
  )
  val borderColor by animateColorAsState(
    targetValue = if (isSelected) activeColor.copy(alpha = 0.50f) else Color.Transparent,
    animationSpec = tween(durationMillis = 180),
    label = "settings_tab_border"
  )
  val contentColor by animateColorAsState(
    targetValue = if (isSelected) activeColor else CarTextSecondary,
    animationSpec = tween(durationMillis = 180),
    label = "settings_tab_content"
  )

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 52.dp)
      .clip(RoundedCornerShape(11.dp))
      .background(bgColor)
      .border(1.dp, borderColor, RoundedCornerShape(11.dp))
      .clickable { onClick() }
      .padding(horizontal = 10.dp, vertical = 10.dp)
      .testTag(tabTestTag(tab)),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = tab.label,
        tint = contentColor,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = tab.label,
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
          maxLines = 1
        )
      }
    }
  }
}

@Composable
private fun SettingsCompactTabChip(
  tab: SettingsTab,
  icon: ImageVector,
  isSelected: Boolean,
  activeColor: Color,
  onClick: () -> Unit
) {
  Row(
    modifier = Modifier
      .defaultMinSize(minHeight = 48.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(if (isSelected) activeColor.copy(alpha = 0.2f) else CarSurfaceVariant.copy(alpha = 0.75f))
      .border(
        width = 1.dp,
        color = if (isSelected) activeColor.copy(alpha = 0.55f) else CarBorder,
        shape = RoundedCornerShape(10.dp)
      )
      .clickable { onClick() }
      .padding(horizontal = 12.dp, vertical = 8.dp)
      .testTag(tabTestTag(tab)),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(
      imageVector = icon,
      contentDescription = tab.label,
      tint = if (isSelected) activeColor else CarTextSecondary,
      modifier = Modifier.size(16.dp)
    )
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = tab.label,
      fontSize = 12.sp,
      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
      color = if (isSelected) CarTextPrimary else CarTextSecondary,
      maxLines = 1
    )
  }
}

private fun tabIcon(tab: SettingsTab): ImageVector = when (tab) {
  SettingsTab.EQUALIZER -> Icons.Default.Equalizer
  SettingsTab.THEME -> Icons.Default.Palette
  SettingsTab.PERFORMANCE -> Icons.Default.Memory
  SettingsTab.DRIVING_TIMER -> Icons.Default.Bedtime
}

private fun tabTestTag(tab: SettingsTab): String = when (tab) {
  SettingsTab.EQUALIZER -> "settings_tab_equalizer"
  SettingsTab.THEME -> "settings_tab_theme"
  SettingsTab.PERFORMANCE -> "settings_tab_performance"
  SettingsTab.DRIVING_TIMER -> "settings_tab_driving_timer"
}

private fun tabBadgeText(
  tab: SettingsTab,
  activeEqualizer: EqualizerPreset,
  currentTheme: CarThemePreset,
  isAutoCoverThemeEnabled: Boolean,
  isAutoNightModeEnabled: Boolean,
  isLitePerformanceMode: Boolean,
  isSleepTimerActive: Boolean,
  sleepTimerRemainingMin: Int,
  isReverseMuted: Boolean
): String? = when (tab) {
  SettingsTab.EQUALIZER -> activeEqualizer.name.take(2)
  SettingsTab.THEME -> when {
    currentTheme.isStealthNightMode -> "极暗"
    isAutoNightModeEnabled -> "自动夜"
    isAutoCoverThemeEnabled -> "随动"
    else -> null
  }
  SettingsTab.PERFORMANCE -> if (isLitePerformanceMode) "极速" else null
  SettingsTab.DRIVING_TIMER -> when {
    isReverseMuted -> "R档"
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
