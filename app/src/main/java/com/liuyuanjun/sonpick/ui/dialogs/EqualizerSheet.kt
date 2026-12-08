package com.liuyuanjun.sonpick.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SurroundSound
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.data.EqualizerPresetRepository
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
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun EqualizerSheet(
  activePreset: EqualizerPreset,
  onSelectPreset: (EqualizerPreset) -> Unit,
  onDismiss: () -> Unit,
  isAudioFadeEnabled: Boolean = true,
  isReplayGainEnabled: Boolean = true,
  stereoBalance: Float = 0f,
  galaSensitivity: GalaSensitivity = GalaSensitivity.OFF,
  currentSpeedKmh: Int = 0,
  onUpdateBand: (Int, Float) -> Unit = { _, _ -> },
  onUpdateBassBoost: (Float) -> Unit = {},
  onResetEqualizer: () -> Unit = {},
  onToggleAudioFade: () -> Unit = {},
  onToggleReplayGain: () -> Unit = {},
  onSetStereoBalance: (Float) -> Unit = {},
  onSetGalaSensitivity: (GalaSensitivity) -> Unit = {}
) {
  val onAccentContent = MaterialTheme.colorScheme.onPrimary

  CarDialogContainer(
    onDismissRequest = onDismiss,
    maxWidth = 580.dp,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Default.Equalizer,
          contentDescription = null,
          tint = CarAmber,
          modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "车载声学均衡器与座舱音效",
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
      }
    },
    actions = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp)
      ) {
        Text("关闭", color = CarTextSecondary, fontSize = 14.sp)
      }
      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(
          containerColor = CarAmber,
          contentColor = onAccentContent
        ),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("confirm_eq_btn")
      ) {
        Text("保存音效", fontWeight = FontWeight.Bold, color = onAccentContent)
      }
    }
  ) {
    EqualizerSettingsContent(
      activePreset = activePreset,
      onSelectPreset = onSelectPreset,
      isAudioFadeEnabled = isAudioFadeEnabled,
      isReplayGainEnabled = isReplayGainEnabled,
      stereoBalance = stereoBalance,
      galaSensitivity = galaSensitivity,
      currentSpeedKmh = currentSpeedKmh,
      onUpdateBand = onUpdateBand,
      onUpdateBassBoost = onUpdateBassBoost,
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
  isAudioFadeEnabled: Boolean = true,
  isReplayGainEnabled: Boolean = true,
  stereoBalance: Float = 0f,
  galaSensitivity: GalaSensitivity = GalaSensitivity.OFF,
  currentSpeedKmh: Int = 0,
  onUpdateBand: (Int, Float) -> Unit = { _, _ -> },
  onUpdateBassBoost: (Float) -> Unit = {},
  onResetEqualizer: () -> Unit = {},
  onToggleAudioFade: () -> Unit = {},
  onToggleReplayGain: () -> Unit = {},
  onSetStereoBalance: (Float) -> Unit = {},
  onSetGalaSensitivity: (GalaSensitivity) -> Unit = {}
) {
  val presets = EqualizerPresetRepository.getAllPresets()
  val onAccentContent = MaterialTheme.colorScheme.onPrimary
  val isCustomActive = activePreset.id == "custom"

  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    // 1. Presets Row + Reset Flat Button
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "预设音效模式",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextSecondary
          )
          if (isCustomActive) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(CarAmber.copy(alpha = 0.2f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
              Text(
                text = "自定义已激活",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = CarAmber
              )
            }
          }
        }

        OutlinedButton(
          onClick = onResetEqualizer,
          shape = RoundedCornerShape(8.dp),
          border = BorderStroke(1.dp, CarBorder),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = CarTextSecondary),
          modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .testTag("eq_reset_flat_btn")
        ) {
          Icon(
            imageVector = Icons.Default.RestartAlt,
            contentDescription = "重置平直",
            modifier = Modifier.size(14.dp)
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("重置平直", fontSize = 11.sp)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        presets.forEach { preset ->
          val isSelected = preset.id == activePreset.id
          Box(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(if (isSelected) CarAmber else CarSurfaceVariant)
              .clickable { onSelectPreset(preset) }
              .padding(vertical = 8.dp, horizontal = 4.dp)
              .testTag("preset_${preset.id}"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = preset.name.take(4),
              fontSize = 11.5.sp,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              color = if (isSelected) onAccentContent else CarTextPrimary
            )
          }
        }
      }

      Text(
        text = activePreset.description,
        fontSize = 11.5.sp,
        color = CarCyan
      )
    }

    // 2. Interactive 5-Band Custom EQ + Bass Boost
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(CarBg)
        .border(1.dp, CarBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp)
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
            tint = CarCyan,
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "5段 硬件直通频响微调 (60Hz ~ 14kHz)",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary
          )
        }
        Text(
          text = "-12 ~ +12 dB",
          fontSize = 10.sp,
          fontFamily = FontFamily.Monospace,
          color = CarTextMuted
        )
      }

      val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
      bandLabels.forEachIndexed { idx, label ->
        val gain = activePreset.bands.getOrElse(idx) { 0f }.coerceIn(-12f, 12f)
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
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            color = CarTextSecondary,
            modifier = Modifier.width(46.dp)
          )
          Slider(
            value = gain,
            onValueChange = { raw ->
              val snapped = (raw * 2f).roundToInt() / 2f
              onUpdateBand(idx, snapped)
            },
            valueRange = -12f..12f,
            colors = SliderDefaults.colors(
              thumbColor = CarCyan,
              activeTrackColor = CarCyan,
              inactiveTrackColor = CarSurfaceVariant
            ),
            modifier = Modifier
              .weight(1f)
              .testTag("eq_band_slider_$idx")
          )
          Text(
            text = formattedGain,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = if (abs(gain) < 0.05f) CarTextMuted else CarAmber,
            modifier = Modifier.width(54.dp)
          )
        }
      }

      // Bass Boost Slider
      val bassPercent = (activePreset.bassBoost.coerceIn(0f, 1f) * 100f).roundToInt()
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "低音增强",
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          color = CarAmber,
          modifier = Modifier.width(46.dp)
        )
        Slider(
          value = activePreset.bassBoost.coerceIn(0f, 1f),
          onValueChange = { onUpdateBassBoost(it) },
          valueRange = 0f..1f,
          colors = SliderDefaults.colors(
            thumbColor = CarAmber,
            activeTrackColor = CarAmber,
            inactiveTrackColor = CarSurfaceVariant
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("eq_bass_boost_slider")
        )
        Text(
          text = "$bassPercent%",
          fontSize = 11.sp,
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.Bold,
          color = CarAmber,
          modifier = Modifier.width(54.dp)
        )
      }
    }

    // 3. Stereo L/R Cabin Soundstage Balance
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(CarSurfaceVariant.copy(alpha = 0.65f))
        .border(1.dp, CarBorder, RoundedCornerShape(12.dp))
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      val balancePercent = (stereoBalance.coerceIn(-1f, 1f) * 100f).roundToInt()
      val balanceLabel = when {
        abs(balancePercent) <= 3 -> "居中均衡"
        balancePercent < 0 -> "偏主驾(左) ${abs(balancePercent)}%"
        else -> "偏副驾(右) $balancePercent%"
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.SurroundSound,
            contentDescription = null,
            tint = CarCyan,
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "声场左右平衡 (皇帝位偏置)",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = balanceLabel,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = CarCyan
          )
          if (abs(balancePercent) > 3) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(CarSurface)
                .border(1.dp, CarBorder, RoundedCornerShape(6.dp))
                .clickable { onSetStereoBalance(0f) }
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("eq_balance_center_btn")
            ) {
              Text(
                text = "归中",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = CarTextPrimary
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "左/主驾",
          fontSize = 10.5.sp,
          color = CarTextSecondary,
          modifier = Modifier.width(46.dp)
        )
        Slider(
          value = stereoBalance.coerceIn(-1f, 1f),
          onValueChange = { raw ->
            val snapped = if (abs(raw) < 0.06f) 0f else raw
            onSetStereoBalance(snapped)
          },
          valueRange = -1f..1f,
          colors = SliderDefaults.colors(
            thumbColor = CarCyan,
            activeTrackColor = CarCyan,
            inactiveTrackColor = CarBg
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("eq_stereo_balance_slider")
        )
        Text(
          text = "右/副驾",
          fontSize = 10.5.sp,
          color = CarTextSecondary,
          modifier = Modifier.width(46.dp)
        )
      }
    }

    // 4. Hi-Fi Acoustics Toggles (ReplayGain + Smooth Fade-In/Out)
    AcousticsToggleRow(
      title = "响度归一化 (ReplayGain)",
      subtitle = "自动读取 FLAC / MP3 增益标签，消除不同专辑与年代歌曲的音量落差",
      badge = if (isReplayGainEnabled) "已启用" else "已关闭",
      checked = isReplayGainEnabled,
      onToggle = onToggleReplayGain,
      switchTag = "eq_replay_gain_toggle"
    )

    AcousticsToggleRow(
      title = "柔和淡入淡出 (Smooth Fade)",
      subtitle = "播放与暂停时平滑过渡音量，避免大动态无损曲目爆音（倒车 R 档仍瞬时静音）",
      badge = if (isAudioFadeEnabled) "已启用" else "已关闭",
      checked = isAudioFadeEnabled,
      onToggle = onToggleAudioFade,
      switchTag = "eq_audio_fade_toggle"
    )

    // 5. GPS Speed-Sensitive Volume Compensation (GALA)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(CarSurfaceVariant.copy(alpha = 0.65f))
        .border(
          width = 1.dp,
          color = if (galaSensitivity != GalaSensitivity.OFF) CarGreen.copy(alpha = 0.55f) else CarBorder,
          shape = RoundedCornerShape(12.dp)
        )
        .padding(12.dp),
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
            text = "GPS 随速音量补偿 (GALA)",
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
        text = "根据车速动态微调数字增益，低速保持柔和不刺耳，高速巡航自动压制胎噪与风噪",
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
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(if (isSelected) CarGreen else CarBg)
              .border(
                width = 1.dp,
                color = if (isSelected) CarGreen else CarBorder,
                shape = RoundedCornerShape(8.dp)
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
}

@Composable
private fun AcousticsToggleRow(
  title: String,
  subtitle: String,
  badge: String,
  checked: Boolean,
  onToggle: () -> Unit,
  switchTag: String
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(if (checked) CarCyan.copy(alpha = 0.08f) else CarSurfaceVariant.copy(alpha = 0.65f))
      .border(
        width = 1.dp,
        color = if (checked) CarCyan.copy(alpha = 0.5f) else CarBorder,
        shape = RoundedCornerShape(12.dp)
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
          color = if (checked) CarCyan else CarTextPrimary
        )
        Spacer(modifier = Modifier.width(6.dp))
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (checked) CarCyan.copy(alpha = 0.18f) else CarBg)
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
        ) {
          Text(
            text = badge,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (checked) CarCyan else CarTextMuted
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
        checkedThumbColor = CarCyan,
        checkedTrackColor = CarCyan.copy(alpha = 0.3f),
        uncheckedThumbColor = CarTextSecondary,
        uncheckedTrackColor = CarBg
      ),
      modifier = Modifier.testTag(switchTag)
    )
  }
}
