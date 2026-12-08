package com.liuyuanjun.sonpick.ui.dialogs

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.ui.theme.CarAccentColor
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarCyan
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.CarThemePreset
import com.liuyuanjun.sonpick.ui.theme.CarThemePresets

@Composable
fun CarThemeDialog(
  currentTheme: CarThemePreset,
  isAutoCoverThemeEnabled: Boolean = false,
  isCoverThemeApplied: Boolean = false,
  isAutoNightModeEnabled: Boolean = false,
  onToggleAutoCoverTheme: () -> Unit = {},
  onToggleAutoNightMode: () -> Unit = {},
  onSelectPreset: (CarThemePreset) -> Unit,
  onToggleStealthNightMode: () -> Unit,
  onSetCustomAccent: (CarAccentColor) -> Unit,
  onResetDefault: () -> Unit,
  onDismiss: () -> Unit
) {
  CarDialogContainer(
    onDismissRequest = onDismiss,
    maxWidth = 600.dp,
    maxHeight = 640.dp,
    modifier = Modifier.testTag("car_theme_dialog"),
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier = Modifier
              .size(32.dp)
              .clip(CircleShape)
              .background(CarCyan.copy(alpha = 0.15f))
              .border(1.dp, CarCyan, CircleShape),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.Palette,
              contentDescription = null,
              tint = CarCyan,
              modifier = Modifier.size(18.dp)
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = "座舱氛围与主题配色",
              fontWeight = FontWeight.Bold,
              fontSize = 18.sp,
              color = CarTextPrimary
            )
            Text(
              text = "车规级光学波长与心理学场景定制 • 实时生效",
              fontSize = 11.sp,
              color = CarTextSecondary
            )
          }
        }
      }
    },
    actions = {
      OutlinedButton(
        onClick = onResetDefault,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, CarBorder),
        colors = ButtonDefaults.outlinedButtonColors(
          contentColor = CarTextSecondary
        ),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("reset_theme_btn")
      ) {
        Icon(
          imageVector = Icons.Default.RestartAlt,
          contentDescription = null,
          modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text("恢复默认", color = CarTextSecondary)
      }
      val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(
          containerColor = CarCyan,
          contentColor = onPrimaryColor
        ),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("confirm_theme_btn")
      ) {
        Text("应用并保存", fontWeight = FontWeight.Bold, color = onPrimaryColor)
      }
    }
  ) {
    CarThemeSettingsContent(
      currentTheme = currentTheme,
      isAutoCoverThemeEnabled = isAutoCoverThemeEnabled,
      isCoverThemeApplied = isCoverThemeApplied,
      isAutoNightModeEnabled = isAutoNightModeEnabled,
      onToggleAutoCoverTheme = onToggleAutoCoverTheme,
      onToggleAutoNightMode = onToggleAutoNightMode,
      onSelectPreset = onSelectPreset,
      onToggleStealthNightMode = onToggleStealthNightMode,
      onSetCustomAccent = onSetCustomAccent,
      modifier = Modifier.fillMaxWidth()
    )
  }
}

@Composable
fun CarThemeSettingsContent(
  currentTheme: CarThemePreset,
  isAutoCoverThemeEnabled: Boolean = false,
  isCoverThemeApplied: Boolean = false,
  isAutoNightModeEnabled: Boolean = false,
  onToggleAutoCoverTheme: () -> Unit = {},
  onToggleAutoNightMode: () -> Unit = {},
  onSelectPreset: (CarThemePreset) -> Unit,
  onToggleStealthNightMode: () -> Unit,
  onSetCustomAccent: (CarAccentColor) -> Unit,
  modifier: Modifier = Modifier
) {
  LazyColumn(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(12.dp),
    contentPadding = PaddingValues(vertical = 4.dp)
  ) {
    // Section: Stealth Midnight Mode Toggle
    item {
      StealthNightModeCard(
        isEnabled = currentTheme.isStealthNightMode,
        onToggle = onToggleStealthNightMode
      )
    }

    // Section: Automatic Night Anti-Glare Scheduler
    item {
      AutoNightModeCard(
        isEnabled = isAutoNightModeEnabled,
        onToggle = onToggleAutoNightMode
      )
    }

    // Section: Album Cover Auto-Theme Toggle (Low-Overhead Automotive Engine)
    item {
      AutoCoverThemeCard(
        isEnabled = isAutoCoverThemeEnabled,
        isCoverThemeApplied = isCoverThemeApplied,
        activeTheme = currentTheme,
        onToggle = onToggleAutoCoverTheme
      )
    }

    // Section: Custom Ambient Hue Tuning
    item {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(CarSurfaceVariant)
          .border(1.dp, CarBorder, RoundedCornerShape(10.dp))
          .padding(12.dp)
      ) {
        Text(
          text = "环境光基调微调 (Cabin Ambient Accent)",
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "在当前模式下微调高光色温，适配不同车型内饰与氛围灯",
          fontSize = 10.sp,
          color = CarTextMuted
        )
        Spacer(modifier = Modifier.height(10.dp))

        val scrollState = rememberScrollState()
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          CarThemePresets.customAccents.forEach { accent ->
            val isSelected = currentTheme.primary == accent.color
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier
                .clickable { onSetCustomAccent(accent) }
                .padding(4.dp)
                .testTag("accent_color_${accent.name}")
            ) {
              Box(
                modifier = Modifier
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(accent.color)
                  .border(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color = if (isSelected) Color.White else Color(0x66FFFFFF),
                    shape = CircleShape
                  ),
                contentAlignment = Alignment.Center
              ) {
                if (isSelected) {
                  Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "已选中",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                  )
                }
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = accent.name,
                fontSize = 10.sp,
                color = if (isSelected) CarTextPrimary else CarTextSecondary,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
              )
            }
          }
        }
      }
    }

    // Section Title: Master Designer Presets
    item {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
      ) {
        Text(
          text = "大师场景预置方案 (Curated Scenarios)",
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
        Spacer(modifier = Modifier.width(6.dp))
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(CarCyan.copy(alpha = 0.15f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Text(
            text = "${CarThemePresets.presets.size} 套方案",
            fontSize = 10.sp,
            color = CarCyan,
            fontWeight = FontWeight.Bold
          )
        }
      }
    }

    // List of Presets
    items(CarThemePresets.presets) { preset ->
      val isSelected = !isAutoCoverThemeEnabled && currentTheme.id == preset.id
      ThemePresetCard(
        preset = preset,
        isSelected = isSelected,
        onClick = { onSelectPreset(preset) }
      )
    }
  }
}

@Composable
private fun StealthNightModeCard(
  isEnabled: Boolean,
  onToggle: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(if (isEnabled) Color(0xFF181014) else CarSurfaceVariant)
      .border(
        width = 1.dp,
        color = if (isEnabled) CarAmber else CarBorder,
        shape = RoundedCornerShape(10.dp)
      )
      .clickable { onToggle() }
      .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f)
    ) {
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(if (isEnabled) CarAmber.copy(alpha = 0.2f) else Color(0xFF0C0E14)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.DarkMode,
          contentDescription = null,
          tint = if (isEnabled) CarAmber else CarTextSecondary,
          modifier = Modifier.size(20.dp)
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "夜间极暗防眩光模式",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (isEnabled) CarAmber else CarTextPrimary
          )
          Spacer(modifier = Modifier.width(6.dp))
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(3.dp))
              .background(if (isEnabled) CarAmber.copy(alpha = 0.2f) else Color(0xFF28344A))
              .padding(horizontal = 5.dp, vertical = 1.5.dp)
          ) {
            Text(
              text = if (isEnabled) "已激活" else "推荐夜行",
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              color = if (isEnabled) CarAmber else CarTextSecondary
            )
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "将背景降低至纯黑并压暗边框，彻底杜绝前挡风玻璃夜间眩光倒影",
          fontSize = 10.sp,
          color = CarTextMuted,
          lineHeight = 14.sp
        )
      }
    }

    Spacer(modifier = Modifier.width(10.dp))

    Switch(
      checked = isEnabled,
      onCheckedChange = { onToggle() },
      colors = SwitchDefaults.colors(
        checkedThumbColor = CarAmber,
        checkedTrackColor = CarAmber.copy(alpha = 0.3f),
        uncheckedThumbColor = CarTextSecondary,
        uncheckedTrackColor = Color(0xFF1E2838)
      ),
      modifier = Modifier.testTag("stealth_night_switch")
    )
  }
}

@Composable
private fun AutoNightModeCard(
  isEnabled: Boolean,
  onToggle: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(if (isEnabled) CarAmber.copy(alpha = 0.08f) else CarSurfaceVariant)
      .border(
        width = 1.dp,
        color = if (isEnabled) CarAmber.copy(alpha = 0.7f) else CarBorder,
        shape = RoundedCornerShape(10.dp)
      )
      .clickable { onToggle() }
      .padding(horizontal = 14.dp, vertical = 10.dp)
      .testTag("auto_night_mode_card"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f)
    ) {
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(if (isEnabled) CarAmber.copy(alpha = 0.2f) else Color(0xFF0C0E14)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.NightsStay,
          contentDescription = null,
          tint = if (isEnabled) CarAmber else CarTextSecondary,
          modifier = Modifier.size(20.dp)
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "夜间自动防眩光切换",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (isEnabled) CarAmber else CarTextPrimary
          )
          Spacer(modifier = Modifier.width(6.dp))
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(3.dp))
              .background(if (isEnabled) CarAmber.copy(alpha = 0.2f) else Color(0xFF28344A))
              .padding(horizontal = 5.dp, vertical = 1.5.dp)
          ) {
            Text(
              text = if (isEnabled) "自动托管" else "19:00-07:00",
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              color = if (isEnabled) CarAmber else CarTextSecondary
            )
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "日落后（19:00–07:00）或跟随车机系统深色状态自动切入极暗护眼，白天自动恢复原主题",
          fontSize = 10.sp,
          color = CarTextMuted,
          lineHeight = 14.sp
        )
      }
    }

    Spacer(modifier = Modifier.width(10.dp))

    Switch(
      checked = isEnabled,
      onCheckedChange = { onToggle() },
      colors = SwitchDefaults.colors(
        checkedThumbColor = CarAmber,
        checkedTrackColor = CarAmber.copy(alpha = 0.3f),
        uncheckedThumbColor = CarTextSecondary,
        uncheckedTrackColor = Color(0xFF1E2838)
      ),
      modifier = Modifier.testTag("settings_auto_night_toggle")
    )
  }
}

@Composable
private fun AutoCoverThemeCard(
  isEnabled: Boolean,
  isCoverThemeApplied: Boolean,
  activeTheme: CarThemePreset,
  onToggle: () -> Unit
) {
  val statusBadgeText = when {
    isEnabled && isCoverThemeApplied -> "已取色生效"
    isEnabled -> "等待封面"
    else -> "轻量低耗"
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(if (isEnabled) CarCyan.copy(alpha = 0.08f) else CarSurfaceVariant)
      .border(
        width = 1.dp,
        color = if (isEnabled) CarCyan else CarBorder,
        shape = RoundedCornerShape(10.dp)
      )
      .clickable { onToggle() }
      .padding(horizontal = 14.dp, vertical = 10.dp)
      .testTag("auto_cover_theme_card"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f)
    ) {
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(if (isEnabled) CarCyan.copy(alpha = 0.2f) else Color(0xFF0C0E14)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.AutoAwesome,
          contentDescription = null,
          tint = if (isEnabled) CarCyan else CarTextSecondary,
          modifier = Modifier.size(20.dp)
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "封面色彩自动随动",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (isEnabled) CarCyan else CarTextPrimary
          )
          Spacer(modifier = Modifier.width(6.dp))
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(3.dp))
              .background(if (isEnabled) CarCyan.copy(alpha = 0.2f) else Color(0xFF28344A))
              .padding(horizontal = 5.dp, vertical = 1.5.dp)
          ) {
            Text(
              text = statusBadgeText,
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              color = if (isEnabled) CarCyan else CarTextSecondary
            )
          }
          if (isEnabled && isCoverThemeApplied) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
              modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(activeTheme.primary)
                .border(0.6.dp, Color.White.copy(alpha = 0.4f), CircleShape)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Box(
              modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(activeTheme.accent)
                .border(0.6.dp, Color.White.copy(alpha = 0.4f), CircleShape)
            )
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "极简缩略图异步取色并强制暗色防眩光校验，老旧车机流畅运行",
          fontSize = 10.sp,
          color = CarTextMuted,
          lineHeight = 14.sp
        )
      }
    }

    Spacer(modifier = Modifier.width(10.dp))

    Switch(
      checked = isEnabled,
      onCheckedChange = { onToggle() },
      colors = SwitchDefaults.colors(
        checkedThumbColor = CarCyan,
        checkedTrackColor = CarCyan.copy(alpha = 0.3f),
        uncheckedThumbColor = CarTextSecondary,
        uncheckedTrackColor = Color(0xFF1E2838)
      ),
      modifier = Modifier.testTag("auto_cover_theme_switch")
    )
  }
}

@Composable
private fun ThemePresetCard(
  preset: CarThemePreset,
  isSelected: Boolean,
  onClick: () -> Unit
) {
  val borderColor by animateColorAsState(
    targetValue = if (isSelected) preset.primary else CarBorder,
    label = "card_border"
  )

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(preset.surface)
      .border(
        width = if (isSelected) 1.8.dp else 1.dp,
        color = borderColor,
        shape = RoundedCornerShape(12.dp)
      )
      .clickable { onClick() }
      .padding(14.dp)
      .testTag("theme_preset_${preset.id}")
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f)
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(
              Brush.radialGradient(
                colors = listOf(preset.primary, preset.background)
              )
            )
            .border(1.2.dp, preset.primary, CircleShape),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = preset.icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
          )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = preset.name,
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = preset.textPrimary
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = preset.englishName,
              fontSize = 10.sp,
              color = preset.textSecondary
            )
          }
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "推荐：${preset.bestScene}",
            fontSize = 10.sp,
            color = preset.primary,
            fontWeight = FontWeight.Medium
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(preset.primaryGlow)
            .border(0.8.dp, preset.primary.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
          Text(
            text = preset.scenarioTag,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = preset.primary
          )
        }

        if (isSelected) {
          Spacer(modifier = Modifier.width(8.dp))
          Box(
            modifier = Modifier
              .size(22.dp)
              .clip(CircleShape)
              .background(preset.primary),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.Check,
              contentDescription = "当前启用",
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(14.dp)
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = preset.designerConcept,
      fontSize = 11.sp,
      color = preset.textSecondary,
      lineHeight = 15.sp
    )

    Spacer(modifier = Modifier.height(8.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      ColorChip(label = "主光", color = preset.primary)
      ColorChip(label = "点缀", color = preset.accent)
      ColorChip(label = "面板", color = preset.surfaceVariant)
      ColorChip(label = "底色", color = preset.background)
    }
  }
}

@Composable
private fun ColorChip(
  label: String,
  color: Color
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .clip(RoundedCornerShape(4.dp))
      .background(Color(0x22000000))
      .border(0.6.dp, Color(0x33FFFFFF), RoundedCornerShape(4.dp))
      .padding(horizontal = 6.dp, vertical = 2.dp)
  ) {
    Box(
      modifier = Modifier
        .size(8.dp)
        .clip(CircleShape)
        .background(color)
        .border(0.5.dp, Color.White.copy(alpha = 0.3f), CircleShape)
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = label,
      fontSize = 9.sp,
      color = Color(0xFFCBD5E1)
    )
  }
}
