package com.liuyuanjun.sonpick.ui.dialogs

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.data.EqualizerPresetRepository
import com.liuyuanjun.sonpick.engine.AudioDspHardwareStatus
import com.liuyuanjun.sonpick.engine.CarMediaPlayerEngine
import com.liuyuanjun.sonpick.engine.GalaSensitivity
import com.liuyuanjun.sonpick.engine.SpeedVolumeCompensator
import com.liuyuanjun.sonpick.model.EqualizerPreset
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBg
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarCyan
import com.liuyuanjun.sonpick.ui.theme.CarGreen
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.CarUiTokens
import com.liuyuanjun.sonpick.ui.theme.LocalCarTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun EqualizerSheet(
  activePreset: EqualizerPreset,
  onSelectPreset: (EqualizerPreset) -> Unit,
  onDismiss: () -> Unit,
  customPresets: List<EqualizerPreset> = emptyList(),
  isEqEnabled: Boolean = true,
  isAntiClippingEnabled: Boolean = true,
  dspHardwareStatus: AudioDspHardwareStatus = AudioDspHardwareStatus(),
  isAudioFadeEnabled: Boolean = true,
  isReplayGainEnabled: Boolean = true,
  stereoBalance: Float = 0f,
  galaSensitivity: GalaSensitivity = GalaSensitivity.OFF,
  currentSpeedKmh: Int = 0,
  onToggleEqEnabled: () -> Unit = {},
  onToggleAntiClipping: () -> Unit = {},
  onUpdateBand: (Int, Float) -> Unit = { _, _ -> },
  onUpdateBassBoost: (Float) -> Unit = {},
  onUpdateSurroundStage: (Float) -> Unit = {},
  onUpdateLoudnessBoost: (Float) -> Unit = {},
  onSaveCustomPreset: (String) -> Unit = {},
  onDeleteCustomPreset: (String) -> Unit = {},
  onResetEqualizer: () -> Unit = {},
  onToggleAudioFade: () -> Unit = {},
  onToggleReplayGain: () -> Unit = {},
  onSetStereoBalance: (Float) -> Unit = {},
  onSetGalaSensitivity: (GalaSensitivity) -> Unit = {}
) {
  val onAccentContent = MaterialTheme.colorScheme.onPrimary

  CarDialogContainer(
    onDismissRequest = onDismiss,
    maxWidth = 660.dp,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Default.Equalizer,
          contentDescription = null,
          tint = CarAmber,
          modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.eq_title),
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
      }
    },
    actions = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = CarUiTokens.MinTouchTarget)
      ) {
        Text(stringResource(R.string.common_close), color = CarTextSecondary, fontSize = 14.sp)
      }
      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(
          containerColor = CarAmber,
          contentColor = onAccentContent
        ),
        shape = CarUiTokens.ChipShape,
        modifier = Modifier
          .heightIn(min = CarUiTokens.MinTouchTarget)
          .testTag("confirm_eq_btn")
      ) {
        Text(stringResource(R.string.eq_save_btn), fontWeight = FontWeight.Bold, color = onAccentContent)
      }
    }
  ) {
    EqualizerSettingsContent(
      activePreset = activePreset,
      onSelectPreset = onSelectPreset,
      customPresets = customPresets,
      isEqEnabled = isEqEnabled,
      isAntiClippingEnabled = isAntiClippingEnabled,
      dspHardwareStatus = dspHardwareStatus,
      isAudioFadeEnabled = isAudioFadeEnabled,
      isReplayGainEnabled = isReplayGainEnabled,
      stereoBalance = stereoBalance,
      galaSensitivity = galaSensitivity,
      currentSpeedKmh = currentSpeedKmh,
      onToggleEqEnabled = onToggleEqEnabled,
      onToggleAntiClipping = onToggleAntiClipping,
      onUpdateBand = onUpdateBand,
      onUpdateBassBoost = onUpdateBassBoost,
      onUpdateSurroundStage = onUpdateSurroundStage,
      onUpdateLoudnessBoost = onUpdateLoudnessBoost,
      onSaveCustomPreset = onSaveCustomPreset,
      onDeleteCustomPreset = onDeleteCustomPreset,
      onResetEqualizer = onResetEqualizer,
      onToggleAudioFade = onToggleAudioFade,
      onToggleReplayGain = onToggleReplayGain,
      onSetStereoBalance = onSetStereoBalance,
      onSetGalaSensitivity = onSetGalaSensitivity,
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
    )
  }
}

@Composable
fun EqualizerSettingsContent(
  activePreset: EqualizerPreset,
  onSelectPreset: (EqualizerPreset) -> Unit,
  modifier: Modifier = Modifier,
  customPresets: List<EqualizerPreset> = emptyList(),
  isEqEnabled: Boolean = true,
  isAntiClippingEnabled: Boolean = true,
  dspHardwareStatus: AudioDspHardwareStatus = AudioDspHardwareStatus(),
  isAudioFadeEnabled: Boolean = true,
  isReplayGainEnabled: Boolean = true,
  stereoBalance: Float = 0f,
  galaSensitivity: GalaSensitivity = GalaSensitivity.OFF,
  currentSpeedKmh: Int = 0,
  onToggleEqEnabled: () -> Unit = {},
  onToggleAntiClipping: () -> Unit = {},
  onUpdateBand: (Int, Float) -> Unit = { _, _ -> },
  onUpdateBassBoost: (Float) -> Unit = {},
  onUpdateSurroundStage: (Float) -> Unit = {},
  onUpdateLoudnessBoost: (Float) -> Unit = {},
  onSaveCustomPreset: (String) -> Unit = {},
  onDeleteCustomPreset: (String) -> Unit = {},
  onResetEqualizer: () -> Unit = {},
  onToggleAudioFade: () -> Unit = {},
  onToggleReplayGain: () -> Unit = {},
  onSetStereoBalance: (Float) -> Unit = {},
  onSetGalaSensitivity: (GalaSensitivity) -> Unit = {}
) {
  val builtInPresets = EqualizerPresetRepository.builtInPresets
  val carTheme = LocalCarTheme.current
  val themePrimary = carTheme.primary
  val onAccentContent = MaterialTheme.colorScheme.onPrimary
  val isCustomScratchActive = activePreset.id == "custom"
  var showSaveDialog by remember { mutableStateOf(false) }

  val antiClipAttenDb = remember(activePreset.bands, isEqEnabled, isAntiClippingEnabled) {
    CarMediaPlayerEngine.computeAntiClippingAttenuationDb(
      bands = activePreset.bands,
      eqEnabled = isEqEnabled,
      antiClippingEnabled = isAntiClippingEnabled
    )
  }

  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(CarUiTokens.SectionSpacing)
  ) {
    // 1. Master DSP Bypass + Hardware Status + Presets Strip
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f)
        ) {
          Text(
            text = stringResource(R.string.eq_presets_label),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )

          // Hardware DSP live capability badge
          val dspBadgeText = when {
            !isEqEnabled -> stringResource(R.string.eq_master_bypass)
            dspHardwareStatus.isAttached && dspHardwareStatus.equalizerSupported ->
              stringResource(R.string.eq_dsp_hw_active, dspHardwareStatus.hardwareBandCount)
            dspHardwareStatus.isAttached && !dspHardwareStatus.hasAnyHardwareDsp ->
              stringResource(R.string.eq_dsp_hw_limited)
            else -> stringResource(R.string.eq_dsp_hw_standby)
          }
          val dspBadgeColor = when {
            !isEqEnabled -> CarTextMuted
            dspHardwareStatus.isAttached && dspHardwareStatus.equalizerSupported -> CarGreen
            else -> themePrimary
          }
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(5.dp))
              .background(dspBadgeColor.copy(alpha = 0.16f))
              .padding(horizontal = 6.dp, vertical = 2.dp)
              .testTag("eq_dsp_status_badge")
          ) {
            Text(
              text = dspBadgeText,
              fontSize = 9.5.sp,
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Bold,
              color = dspBadgeColor,
              maxLines = 1
            )
          }

          if (isCustomScratchActive && isEqEnabled) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(CarAmber.copy(alpha = 0.2f))
                .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
              Text(
                text = stringResource(R.string.eq_custom_active_badge),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = CarAmber,
                maxLines = 1
              )
            }
          }
        }

        // Right quick actions: Master Bypass Toggle, Save Custom Preset, Reset Flat
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          // Instant Dry/Wet A-B Bypass Pill
          Row(
            modifier = Modifier
              .defaultMinSize(minHeight = 40.dp)
              .clip(CarUiTokens.ChipShape)
              .background(if (isEqEnabled) CarGreen.copy(alpha = 0.16f) else CarSurfaceVariant)
              .border(
                width = 1.dp,
                color = if (isEqEnabled) CarGreen.copy(alpha = 0.55f) else CarBorder,
                shape = CarUiTokens.ChipShape
              )
              .clickable { onToggleEqEnabled() }
              .padding(horizontal = 10.dp, vertical = 6.dp)
              .testTag("eq_master_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Icon(
              imageVector = Icons.Default.PowerSettingsNew,
              contentDescription = stringResource(if (isEqEnabled) R.string.eq_master_enabled else R.string.eq_master_bypass),
              tint = if (isEqEnabled) CarGreen else CarTextMuted,
              modifier = Modifier.size(14.dp)
            )
            Text(
              text = stringResource(if (isEqEnabled) R.string.eq_master_enabled else R.string.eq_master_bypass),
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = if (isEqEnabled) CarGreen else CarTextSecondary,
              maxLines = 1
            )
          }

          OutlinedButton(
            onClick = { showSaveDialog = true },
            shape = CarUiTokens.ChipShape,
            border = BorderStroke(1.dp, CarAmber.copy(alpha = 0.55f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CarAmber),
            modifier = Modifier
              .defaultMinSize(minHeight = 40.dp)
              .testTag("eq_save_custom_btn")
          ) {
            Icon(
              imageVector = Icons.Default.BookmarkAdd,
              contentDescription = stringResource(R.string.eq_custom_save_btn),
              modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.eq_custom_save_btn), fontSize = 11.sp)
          }

          OutlinedButton(
            onClick = onResetEqualizer,
            shape = CarUiTokens.ChipShape,
            border = BorderStroke(1.dp, CarBorder),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CarTextSecondary),
            modifier = Modifier
              .defaultMinSize(minHeight = 40.dp)
              .testTag("eq_reset_flat_btn")
          ) {
            Icon(
              imageVector = Icons.Default.RestartAlt,
              contentDescription = stringResource(R.string.eq_reset_flat),
              modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.eq_reset_flat), fontSize = 11.sp)
          }
        }
      }

      // Horizontally scrollable preset chips (8 built-in automotive/genre presets + saved custom presets)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        builtInPresets.forEach { preset ->
          val isSelected = isEqEnabled && preset.id == activePreset.id
          val shortLabel = preset.shortNameRes?.let { stringResource(it) } ?: preset.resolvedShortName()
          Box(
            modifier = Modifier
              .defaultMinSize(minWidth = 76.dp, minHeight = CarUiTokens.MinTouchTarget)
              .clip(CarUiTokens.ChipShape)
              .background(if (isSelected) CarAmber else CarSurfaceVariant)
              .border(
                width = 1.dp,
                color = if (isSelected) CarAmber else CarBorder.copy(alpha = 0.7f),
                shape = CarUiTokens.ChipShape
              )
              .clickable {
                if (!isEqEnabled) onToggleEqEnabled()
                onSelectPreset(preset)
              }
              .padding(horizontal = 12.dp, vertical = 8.dp)
              .testTag("preset_${preset.id}"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = shortLabel,
              fontSize = 12.sp,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              color = if (isSelected) onAccentContent else CarTextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }

        // User-saved custom named presets with inline delete button
        customPresets.forEach { userPreset ->
          val isSelected = isEqEnabled && userPreset.id == activePreset.id
          Row(
            modifier = Modifier
              .defaultMinSize(minHeight = CarUiTokens.MinTouchTarget)
              .clip(CarUiTokens.ChipShape)
              .background(if (isSelected) themePrimary else CarSurfaceVariant)
              .border(
                width = 1.dp,
                color = if (isSelected) themePrimary else themePrimary.copy(alpha = 0.45f),
                shape = CarUiTokens.ChipShape
              )
              .clickable {
                if (!isEqEnabled) onToggleEqEnabled()
                onSelectPreset(userPreset)
              }
              .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
              .testTag("preset_${userPreset.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Text(
              text = userPreset.name,
              fontSize = 12.sp,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              color = if (isSelected) onAccentContent else CarTextPrimary,
              maxLines = 1
            )
            Box(
              modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable { onDeleteCustomPreset(userPreset.id) }
                .testTag("delete_preset_${userPreset.id}"),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.eq_delete_preset_cd),
                tint = if (isSelected) onAccentContent else CarTextSecondary,
                modifier = Modifier.size(14.dp)
              )
            }
          }
        }
      }

      Text(
        text = if (!isEqEnabled) {
          stringResource(R.string.eq_bypass_hint)
        } else {
          activePreset.descriptionRes?.let { stringResource(it) } ?: activePreset.resolvedDescription()
        },
        fontSize = 11.5.sp,
        color = if (isEqEnabled) themePrimary else CarTextMuted
      )
    }

    // 2. Visual 5-Band EQ Curve + Hardware DSP Effects Console (Responsive 2-Column on Car Landscape)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(CarUiTokens.CardShape)
        .background(CarBg)
        .border(1.dp, CarBorder.copy(alpha = 0.7f), CarUiTokens.CardShape)
        .padding(CarUiTokens.CardInnerPadding),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.GraphicEq,
            contentDescription = null,
            tint = if (isEqEnabled) themePrimary else CarTextMuted,
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.eq_bands_range_title),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (isEqEnabled) CarTextPrimary else CarTextMuted
          )
        }
        Text(
          text = "-12 ~ +12 dB",
          fontSize = 10.sp,
          fontFamily = FontFamily.Monospace,
          color = CarTextMuted
        )
      }

      // Live smooth Bézier frequency-response curve preview
      EqResponseCurveCanvas(
        bands = activePreset.bands,
        isEqEnabled = isEqEnabled
      )

      BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val useSplitConsole = maxWidth >= 520.dp
        if (useSplitConsole) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
          ) {
            EqFiveBandsColumn(
              bands = activePreset.bands,
              isEqEnabled = isEqEnabled,
              accentColor = themePrimary,
              onUpdateBand = onUpdateBand,
              modifier = Modifier.weight(1.25f)
            )
            SpatialDspEffectsColumn(
              activePreset = activePreset,
              isEqEnabled = isEqEnabled,
              onUpdateBassBoost = onUpdateBassBoost,
              onUpdateSurroundStage = onUpdateSurroundStage,
              onUpdateLoudnessBoost = onUpdateLoudnessBoost,
              modifier = Modifier.weight(1f)
            )
          }
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EqFiveBandsColumn(
              bands = activePreset.bands,
              isEqEnabled = isEqEnabled,
              accentColor = themePrimary,
              onUpdateBand = onUpdateBand
            )
            SpatialDspEffectsColumn(
              activePreset = activePreset,
              isEqEnabled = isEqEnabled,
              onUpdateBassBoost = onUpdateBassBoost,
              onUpdateSurroundStage = onUpdateSurroundStage,
              onUpdateLoudnessBoost = onUpdateLoudnessBoost
            )
          }
        }
      }
    }

    // 3. Visual Cabin Listening Position & L/R Soundstage Balance
    CabinSoundstageCard(
      stereoBalance = stereoBalance,
      onSetStereoBalance = onSetStereoBalance
    )

    // 4. Smart Automotive Acoustics Toggles (Anti-Clipping + ReplayGain + Smooth Fade)
    val antiClipBadge = if (!isAntiClippingEnabled) {
      stringResource(R.string.eq_toggle_off)
    } else if (antiClipAttenDb <= -0.1f) {
      stringResource(R.string.eq_anti_clip_active_badge, String.format(Locale.US, "%.1fdB", antiClipAttenDb))
    } else {
      stringResource(R.string.eq_anti_clip_unity_badge)
    }

    AcousticsToggleRow(
      title = stringResource(R.string.eq_anti_clip_title),
      subtitle = stringResource(R.string.eq_anti_clip_desc),
      badge = antiClipBadge,
      checked = isAntiClippingEnabled,
      accentColor = CarAmber,
      onToggle = onToggleAntiClipping,
      switchTag = "eq_anti_clip_toggle"
    )

    AcousticsToggleRow(
      title = stringResource(R.string.settings_replay_gain_title),
      subtitle = stringResource(R.string.settings_replay_gain_desc),
      badge = stringResource(if (isReplayGainEnabled) R.string.eq_toggle_on else R.string.eq_toggle_off),
      checked = isReplayGainEnabled,
      accentColor = themePrimary,
      onToggle = onToggleReplayGain,
      switchTag = "eq_replay_gain_toggle"
    )

    AcousticsToggleRow(
      title = stringResource(R.string.settings_audio_fade_title),
      subtitle = stringResource(R.string.settings_audio_fade_desc),
      badge = stringResource(if (isAudioFadeEnabled) R.string.eq_toggle_on else R.string.eq_toggle_off),
      checked = isAudioFadeEnabled,
      accentColor = themePrimary,
      onToggle = onToggleAudioFade,
      switchTag = "eq_audio_fade_toggle"
    )

    // 5. GPS Speed-Sensitive Volume Compensation (GALA)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(CarUiTokens.CardShape)
        .background(CarSurfaceVariant.copy(alpha = 0.65f))
        .border(
          width = 1.dp,
          color = if (galaSensitivity != GalaSensitivity.OFF) CarGreen.copy(alpha = 0.55f) else CarBorder,
          shape = CarUiTokens.CardShape
        )
        .padding(CarUiTokens.CardInnerPadding),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.Speed,
            contentDescription = null,
            tint = if (galaSensitivity != GalaSensitivity.OFF) CarGreen else CarTextSecondary,
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.settings_gala_title),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary
          )
        }

        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
              if (galaSensitivity != GalaSensitivity.OFF) CarGreen.copy(alpha = 0.16f) else CarBg
            )
            .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
          Text(
            text = SpeedVolumeCompensator.formatLiveBoostLabel(currentSpeedKmh, galaSensitivity),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = if (galaSensitivity != GalaSensitivity.OFF) CarGreen else CarTextMuted
          )
        }
      }

      Text(
        text = stringResource(R.string.settings_gala_desc),
        fontSize = 10.5.sp,
        color = CarTextSecondary,
        lineHeight = 14.sp
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        GalaSensitivity.entries.forEach { level ->
          val isSelected = galaSensitivity == level
          Box(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = CarUiTokens.MinTouchTarget)
              .clip(CarUiTokens.ChipShape)
              .background(if (isSelected) CarGreen else CarBg)
              .border(
                width = 1.dp,
                color = if (isSelected) CarGreen else CarBorder,
                shape = CarUiTokens.ChipShape
              )
              .clickable { onSetGalaSensitivity(level) }
              .padding(horizontal = 4.dp, vertical = 6.dp)
              .testTag("gala_option_${level.name}"),
            contentAlignment = Alignment.Center
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = level.label,
                fontSize = 11.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) onAccentContent else CarTextPrimary
              )
              Text(
                text = level.detail,
                fontSize = 9.sp,
                color = if (isSelected) onAccentContent.copy(alpha = 0.85f) else CarTextMuted,
                maxLines = 1
              )
            }
          }
        }
      }
    }
  }

  if (showSaveDialog) {
    SaveCustomEqPresetDialog(
      onSave = { name -> onSaveCustomPreset(name) },
      onDismiss = { showSaveDialog = false }
    )
  }
}

@Composable
private fun EqFiveBandsColumn(
  bands: List<Float>,
  isEqEnabled: Boolean,
  accentColor: Color,
  onUpdateBand: (Int, Float) -> Unit,
  modifier: Modifier = Modifier
) {
  val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(2.dp)
  ) {
    bandLabels.forEachIndexed { idx, label ->
      val gain = bands.getOrElse(idx) { 0f }.coerceIn(-12f, 12f)
      val formattedGain = when {
        gain > 0.05f -> "+${String.format(Locale.US, "%.1f", gain)}dB"
        gain < -0.05f -> "${String.format(Locale.US, "%.1f", gain)}dB"
        else -> "0.0dB"
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = label,
          fontSize = 10.5.sp,
          fontFamily = FontFamily.Monospace,
          color = if (isEqEnabled) CarTextSecondary else CarTextMuted,
          modifier = Modifier.width(44.dp)
        )
        Slider(
          value = gain,
          onValueChange = { raw ->
            val snapped = (raw * 2f).roundToInt() / 2f
            onUpdateBand(idx, snapped)
          },
          enabled = isEqEnabled,
          valueRange = -12f..12f,
          colors = SliderDefaults.colors(
            thumbColor = accentColor,
            activeTrackColor = accentColor,
            inactiveTrackColor = CarSurfaceVariant,
            disabledThumbColor = CarTextMuted,
            disabledActiveTrackColor = CarTextMuted.copy(alpha = 0.35f)
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("eq_band_slider_$idx")
        )
        Text(
          text = formattedGain,
          fontSize = 10.5.sp,
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.Bold,
          color = if (!isEqEnabled || abs(gain) < 0.05f) CarTextMuted else CarAmber,
          modifier = Modifier.width(50.dp)
        )
      }
    }
  }
}

@Composable
private fun SpatialDspEffectsColumn(
  activePreset: EqualizerPreset,
  isEqEnabled: Boolean,
  onUpdateBassBoost: (Float) -> Unit,
  onUpdateSurroundStage: (Float) -> Unit,
  onUpdateLoudnessBoost: (Float) -> Unit,
  modifier: Modifier = Modifier
) {
  val bassPercent = (activePreset.bassBoost.coerceIn(0f, 1f) * 100f).roundToInt()
  val surroundPercent = (activePreset.surroundStage.coerceIn(0f, 1f) * 100f).roundToInt()
  val loudnessDb = activePreset.loudnessBoost.coerceIn(0f, 1f) * 6.0f
  val loudnessLabel = if (loudnessDb < 0.05f) {
    "0.0dB"
  } else {
    "+${String.format(Locale.US, "%.1f", loudnessDb)}dB"
  }

  Column(
    modifier = modifier
      .clip(CarUiTokens.ChipShape)
      .background(CarSurface.copy(alpha = 0.72f))
      .border(1.dp, CarBorder.copy(alpha = 0.6f), CarUiTokens.ChipShape)
      .padding(horizontal = 10.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = Icons.Default.Tune,
        contentDescription = null,
        tint = if (isEqEnabled) CarAmber else CarTextMuted,
        modifier = Modifier.size(14.dp)
      )
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = stringResource(R.string.eq_dsp_effects_title),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = if (isEqEnabled) CarTextPrimary else CarTextMuted
      )
    }

    DspEffectSliderRow(
      label = stringResource(R.string.eq_bass_short),
      valueText = "$bassPercent%",
      value = activePreset.bassBoost,
      enabled = isEqEnabled,
      accentColor = CarAmber,
      sliderTag = "eq_bass_boost_slider",
      onValueChange = onUpdateBassBoost
    )

    DspEffectSliderRow(
      label = stringResource(R.string.eq_surround_stage_label),
      valueText = "$surroundPercent%",
      value = activePreset.surroundStage,
      enabled = isEqEnabled,
      accentColor = CarCyan,
      sliderTag = "eq_surround_slider",
      onValueChange = onUpdateSurroundStage
    )

    DspEffectSliderRow(
      label = stringResource(R.string.eq_loudness_label),
      valueText = loudnessLabel,
      value = activePreset.loudnessBoost,
      enabled = isEqEnabled,
      accentColor = CarGreen,
      sliderTag = "eq_loudness_slider",
      onValueChange = onUpdateLoudnessBoost
    )
  }
}

@Composable
private fun AcousticsToggleRow(
  title: String,
  subtitle: String,
  badge: String,
  checked: Boolean,
  accentColor: Color,
  onToggle: () -> Unit,
  switchTag: String
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(CarUiTokens.CardShape)
      .background(if (checked) accentColor.copy(alpha = 0.08f) else CarSurfaceVariant.copy(alpha = 0.65f))
      .border(
        width = 1.dp,
        color = if (checked) accentColor.copy(alpha = 0.5f) else CarBorder,
        shape = CarUiTokens.CardShape
      )
      .clickable { onToggle() }
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = title,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Bold,
          color = if (checked) accentColor else CarTextPrimary
        )
        Spacer(modifier = Modifier.width(6.dp))
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (checked) accentColor.copy(alpha = 0.18f) else CarBg)
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
        ) {
          Text(
            text = badge,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (checked) accentColor else CarTextMuted
          )
        }
      }
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = subtitle,
        fontSize = 10.5.sp,
        color = CarTextSecondary,
        lineHeight = 14.sp
      )
    }

    Spacer(modifier = Modifier.width(10.dp))

    Switch(
      checked = checked,
      onCheckedChange = { onToggle() },
      colors = SwitchDefaults.colors(
        checkedThumbColor = accentColor,
        checkedTrackColor = accentColor.copy(alpha = 0.3f),
        uncheckedThumbColor = CarTextSecondary,
        uncheckedTrackColor = CarBg
      ),
      modifier = Modifier.testTag(switchTag)
    )
  }
}
