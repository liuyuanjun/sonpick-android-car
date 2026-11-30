package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EqualizerPresetRepository
import com.example.model.EqualizerPreset
import com.example.ui.theme.CarAmber
import com.example.ui.theme.CarBg
import com.example.ui.theme.CarCyan
import com.example.ui.theme.CarSurfaceVariant
import com.example.ui.theme.CarTextMuted
import com.example.ui.theme.CarTextPrimary
import com.example.ui.theme.CarTextSecondary
import java.util.Locale

@Composable
fun EqualizerSheet(
  activePreset: EqualizerPreset,
  onSelectPreset: (EqualizerPreset) -> Unit,
  onDismiss: () -> Unit
) {
  val presets = EqualizerPresetRepository.getAllPresets()
  val onAccentContent = MaterialTheme.colorScheme.onPrimary

  CarDialogContainer(
    onDismissRequest = onDismiss,
    maxWidth = 540.dp,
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
          text = "车载声学均衡器",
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
  modifier: Modifier = Modifier
) {
  val presets = EqualizerPresetRepository.getAllPresets()
  val onAccentContent = MaterialTheme.colorScheme.onPrimary

  Column(
    modifier = modifier
  ) {
    Text(
      text = "预设音效模式",
      fontSize = 12.sp,
      fontWeight = FontWeight.Bold,
      color = CarTextSecondary
    )

    Spacer(modifier = Modifier.height(8.dp))

    // Presets list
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

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = activePreset.description,
      fontSize = 11.5.sp,
      color = CarCyan
    )

    Spacer(modifier = Modifier.height(16.dp))

    // 5-band Equalizer Visuals (accurate dB offset display)
    Text(
      text = "5段 车载硬件直通频响 (60Hz ~ 14kHz)",
      fontSize = 12.sp,
      fontWeight = FontWeight.Bold,
      color = CarTextSecondary
    )

    Spacer(modifier = Modifier.height(10.dp))

    val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(CarBg)
        .padding(14.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      bandLabels.forEachIndexed { idx, label ->
        val gain = activePreset.bands.getOrElse(idx) { 0f }
        val formattedGain = when {
          gain > 0f -> "+${String.format(Locale.US, "%.1f", gain)}dB"
          gain < 0f -> "${String.format(Locale.US, "%.1f", gain)}dB"
          else -> "0.0dB"
        }
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.weight(1f)
        ) {
          Text(
            text = formattedGain,
            fontSize = 10.5.sp,
            color = CarAmber,
            fontWeight = FontWeight.Bold
          )
          Spacer(modifier = Modifier.height(6.dp))
          Box(
            modifier = Modifier
              .width(8.dp)
              .height(64.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(CarSurfaceVariant),
            contentAlignment = Alignment.BottomCenter
          ) {
            val fillFraction = ((gain + 6f) / 14f).coerceIn(0.15f, 1f)
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height((64 * fillFraction).dp)
                .background(CarCyan)
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = label,
            fontSize = 10.sp,
            color = CarTextMuted
          )
        }
      }
    }
  }
}
