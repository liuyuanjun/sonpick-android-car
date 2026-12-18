package com.liuyuanjun.sonpick.ui.dialogs

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.LyricFontSize
import com.liuyuanjun.sonpick.ui.components.SettingsGroupCard
import com.liuyuanjun.sonpick.ui.components.SettingsGroupDivider
import com.liuyuanjun.sonpick.ui.components.SettingsSectionHeader
import com.liuyuanjun.sonpick.ui.components.SettingsToggleRow
import com.liuyuanjun.sonpick.ui.theme.CarAccentColor
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarCyan
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.CarThemePreset
import com.liuyuanjun.sonpick.ui.theme.CarThemePresets
import com.liuyuanjun.sonpick.ui.theme.CarUiTokens
import com.liuyuanjun.sonpick.ui.theme.LocalCarTheme
import com.liuyuanjun.sonpick.ui.theme.PlayerSkin

@Composable
fun CarThemeDialog(
  currentTheme: CarThemePreset,
  playerSkin: PlayerSkin = PlayerSkin.CLASSIC_COCKPIT,
  isLitePerformanceMode: Boolean = false,
  onSelectPlayerSkin: (PlayerSkin) -> Unit = {},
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
              text = stringResource(R.string.theme_dialog_title),
              fontWeight = FontWeight.Bold,
              fontSize = 18.sp,
              color = CarTextPrimary
            )
            Text(
              text = stringResource(R.string.theme_dialog_subtitle),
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
        Text(stringResource(R.string.theme_reset_default), color = CarTextSecondary)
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
        Text(stringResource(R.string.theme_apply_save), fontWeight = FontWeight.Bold, color = onPrimaryColor)
      }
    }
  ) {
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
  playerSkin: PlayerSkin = PlayerSkin.CLASSIC_COCKPIT,
  isLitePerformanceMode: Boolean = false,
  onSelectPlayerSkin: (PlayerSkin) -> Unit = {},
  isAutoCoverThemeEnabled: Boolean = false,
  isCoverThemeApplied: Boolean = false,
  isAutoNightModeEnabled: Boolean = false,
  onToggleAutoCoverTheme: () -> Unit = {},
  onToggleAutoNightMode: () -> Unit = {},
  onSelectPreset: (CarThemePreset) -> Unit,
  onToggleStealthNightMode: () -> Unit,
  onSetCustomAccent: (CarAccentColor) -> Unit,
  showDisplayControls: Boolean = false,
  isAutoHideControlsBarEnabled: Boolean = false,
  lyricFontSize: LyricFontSize = LyricFontSize.MEDIUM,
  onToggleAutoHideControlsBar: () -> Unit = {},
  onSelectLyricFontSize: (LyricFontSize) -> Unit = {},
  listState: LazyListState = rememberLazyListState(),
  modifier: Modifier = Modifier
) {
  val themePrimary = LocalCarTheme.current.primary

  BoxWithConstraints(modifier = modifier) {
    val useTwoColumnPresets = maxWidth >= 460.dp
    val presetRows = CarThemePresets.presets.chunked(if (useTwoColumnPresets) 2 else 1)

    LazyColumn(
      state = listState,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("settings_theme_list"),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      contentPadding = PaddingValues(vertical = 2.dp)
    ) {
      // 0. Visual Player Skin Switcher (Classic Cockpit vs Full-Bleed Cover Ambience)
      item(key = "player_skin_section") {
        PlayerSkinSelectorSection(
          selectedSkin = playerSkin,
          isLitePerformanceMode = isLitePerformanceMode,
          accentColor = themePrimary,
          onSelectSkin = onSelectPlayerSkin
        )
      }

      // 1. Grouped Night Optics & Ambience Card (3 switches consolidated cleanly)
      item(key = "optics_section") {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          SettingsSectionHeader(title = stringResource(R.string.settings_section_optics))
          SettingsGroupCard {
            SettingsToggleRow(
              icon = Icons.Default.DarkMode,
              title = stringResource(R.string.theme_stealth_night_title),
              description = stringResource(R.string.theme_stealth_night_desc),
              checked = currentTheme.isStealthNightMode,
              accentColor = CarAmber,
              onToggle = onToggleStealthNightMode,
              switchTestTag = "stealth_night_switch"
            )
            SettingsGroupDivider()
            SettingsToggleRow(
              icon = Icons.Default.NightsStay,
              title = stringResource(R.string.theme_auto_night_title),
              description = stringResource(R.string.theme_auto_night_desc),
              checked = isAutoNightModeEnabled,
              accentColor = CarAmber,
              onToggle = onToggleAutoNightMode,
              rowTestTag = "auto_night_mode_card",
              switchTestTag = "settings_auto_night_toggle",
              inlineTag = if (!isAutoNightModeEnabled) stringResource(R.string.theme_auto_night_badge_hours) else null
            )
            SettingsGroupDivider()
            SettingsToggleRow(
              icon = Icons.Default.AutoAwesome,
              title = stringResource(R.string.theme_auto_cover_title),
              description = stringResource(R.string.theme_auto_cover_desc),
              checked = isAutoCoverThemeEnabled,
              accentColor = CarCyan,
              onToggle = onToggleAutoCoverTheme,
              rowTestTag = "auto_cover_theme_card",
              switchTestTag = "auto_cover_theme_switch",
              titleAccessory = if (isAutoCoverThemeEnabled && isCoverThemeApplied) {
                {
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Box(
                      modifier = Modifier
                        .size(9.dp)
                        .background(currentTheme.primary, CircleShape)
                        .border(0.6.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    )
                    Box(
                      modifier = Modifier
                        .size(9.dp)
                        .background(currentTheme.accent, CircleShape)
                        .border(0.6.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    )
                  }
                }
              } else {
                null
              }
            )
          }
        }
      }

      // 2. Display & Playback UI Preferences (auto-hide controls bar + lyric font size)
      if (showDisplayControls) {
        item(key = "display_prefs_section") {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.settings_section_display_prefs))
            SettingsGroupCard {
              SettingsToggleRow(
                icon = Icons.Default.Fullscreen,
                title = stringResource(R.string.settings_auto_hide_bar_title),
                description = stringResource(R.string.settings_auto_hide_bar_desc),
                checked = isAutoHideControlsBarEnabled,
                accentColor = themePrimary,
                onToggle = onToggleAutoHideControlsBar,
                rowTestTag = "settings_auto_hide_bar_card",
                switchTestTag = "settings_auto_hide_bar_toggle"
              )
              SettingsGroupDivider()
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Box(
                    modifier = Modifier
                      .size(34.dp)
                      .background(themePrimary.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = Icons.Default.FormatSize,
                      contentDescription = stringResource(R.string.settings_lyric_font_title),
                      tint = themePrimary,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = stringResource(R.string.settings_lyric_font_title),
                      fontSize = 13.5.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = CarTextPrimary
                    )
                    Text(
                      text = stringResource(R.string.settings_lyric_font_desc),
                      fontSize = 11.sp,
                      color = CarTextMuted,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis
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
                        .clip(CarUiTokens.ChipShape)
                        .background(if (isSelected) themePrimary.copy(alpha = 0.2f) else CarSurface)
                        .border(
                          width = if (isSelected) 1.2.dp else 0.8.dp,
                          color = if (isSelected) themePrimary else CarBorder,
                          shape = CarUiTokens.ChipShape
                        )
                        .clickable { onSelectLyricFontSize(size) }
                        .testTag("settings_lyric_font_${size.name.lowercase()}"),
                      contentAlignment = Alignment.Center
                    ) {
                      Text(
                        text = stringResource(R.string.settings_lyric_font_option, stringResource(size.labelRes)),
                        fontSize = 12.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) themePrimary else CarTextSecondary,
                        maxLines = 1
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      // 3. Custom Ambient Hue Tuning Strip
      item(key = "accent_hue_strip") {
        SettingsGroupCard {
          Column(modifier = Modifier.padding(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = stringResource(R.string.theme_accents_header),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = CarTextPrimary
              )
              Text(
                text = stringResource(R.string.theme_accent_subtitle),
                fontSize = 10.sp,
                color = CarTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Spacer(modifier = Modifier.height(8.dp))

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
                val accentLabel = stringResource(accent.nameRes)
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  modifier = Modifier
                    .clickable { onSetCustomAccent(accent) }
                    .padding(horizontal = 2.dp, vertical = 2.dp)
                    .testTag("accent_color_${accent.name}")
                ) {
                  Box(
                    modifier = Modifier
                      .size(34.dp)
                      .background(accent.color, CircleShape)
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
                        contentDescription = stringResource(R.string.common_selected),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                      )
                    }
                  }
                  Spacer(modifier = Modifier.height(3.dp))
                  Text(
                    text = accentLabel,
                    fontSize = 10.sp,
                    color = if (isSelected) CarTextPrimary else CarTextSecondary,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                  )
                }
              }
            }
          }
        }
      }

      // 4. Master Designer Presets Header
      item(key = "presets_header") {
        SettingsSectionHeader(
          title = stringResource(R.string.theme_presets_header),
          modifier = Modifier.padding(top = 2.dp),
          trailing = {
            Box(
              modifier = Modifier
                .background(CarCyan.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
              Text(
                text = stringResource(R.string.theme_preset_count_badge, CarThemePresets.presets.size),
                fontSize = 10.sp,
                color = CarCyan,
                fontWeight = FontWeight.Bold
              )
            }
          }
        )
      }

      // 5. Responsive 2-Column Theme Swatch Grid on Landscape Car Units (1-Column on Compact Phone)
      items(
        items = presetRows,
        key = { row -> row.joinToString("_") { it.id } }
      ) { rowPresets ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .then(if (useTwoColumnPresets) Modifier.testTag("theme_preset_grid_row") else Modifier),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          rowPresets.forEach { preset ->
            val isSelected = !isAutoCoverThemeEnabled && currentTheme.id == preset.id
            ThemePresetCard(
              preset = preset,
              isSelected = isSelected,
              compactGridMode = useTwoColumnPresets,
              isLitePerformanceMode = isLitePerformanceMode,
              onClick = { onSelectPreset(preset) },
              modifier = Modifier.weight(1f)
            )
          }
          if (useTwoColumnPresets && rowPresets.size == 1) {
            Spacer(modifier = Modifier.weight(1f))
          }
        }
      }
    }
  }
}

@Composable
private fun ThemePresetCard(
  preset: CarThemePreset,
  isSelected: Boolean,
  compactGridMode: Boolean = false,
  isLitePerformanceMode: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val targetBorderColor = if (isSelected) preset.primary else CarBorder
  val borderColor = if (isLitePerformanceMode) {
    targetBorderColor
  } else {
    animateColorAsState(
      targetValue = targetBorderColor,
      label = "card_border"
    ).value
  }

  val resolvedName = preset.nameRes?.let { stringResource(it) } ?: preset.name
  val resolvedBestScene = preset.bestSceneRes?.let { stringResource(it) } ?: preset.bestScene
  val resolvedScenarioTag = preset.scenarioTagRes?.let { stringResource(it) } ?: preset.scenarioTag
  val resolvedConcept = preset.designerConceptRes?.let { stringResource(it) } ?: preset.designerConcept

  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(CarUiTokens.CardShape)
      .background(preset.surface)
      .border(
        width = if (isSelected) 1.8.dp else 0.9.dp,
        color = borderColor,
        shape = CarUiTokens.CardShape
      )
      .clickable { onClick() }
      .testTag("theme_preset_${preset.id}")
  ) {
    // Visual 4-color cockpit swatch ribbon across top of card
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(5.dp)
    ) {
      Box(modifier = Modifier.weight(1.4f).height(5.dp).background(preset.primary))
      Box(modifier = Modifier.weight(1.0f).height(5.dp).background(preset.accent))
      Box(modifier = Modifier.weight(0.8f).height(5.dp).background(preset.surfaceVariant))
      Box(modifier = Modifier.weight(0.8f).height(5.dp).background(preset.background))
    }

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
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
              .size(34.dp)
              .then(
                if (isLitePerformanceMode) Modifier.background(preset.primary, CircleShape)
                else Modifier.background(
                  Brush.radialGradient(
                    colors = listOf(preset.primary, preset.background)
                  ),
                  CircleShape
                )
              )
              .border(1.2.dp, preset.primary, CircleShape),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = preset.icon,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(16.dp)
            )
          }

          Spacer(modifier = Modifier.width(8.dp))

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = resolvedName,
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold,
              color = preset.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = resolvedBestScene,
              fontSize = 10.sp,
              color = preset.primary,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Box(
            modifier = Modifier
              .background(preset.primaryGlow, RoundedCornerShape(5.dp))
              .border(0.7.dp, preset.primary.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
              .padding(horizontal = 6.dp, vertical = 2.5.dp)
          ) {
            Text(
              text = resolvedScenarioTag,
              fontSize = 9.5.sp,
              fontWeight = FontWeight.Bold,
              color = preset.primary,
              maxLines = 1
            )
          }

          if (isSelected) {
            Box(
              modifier = Modifier
                .size(20.dp)
                .background(preset.primary, CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Default.Check,
                contentDescription = stringResource(R.string.theme_active_cd),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(13.dp)
              )
            }
          }
        }
      }

      Text(
        text = resolvedConcept,
        fontSize = 10.5.sp,
        color = preset.textSecondary,
        lineHeight = 14.5.sp,
        maxLines = if (compactGridMode) 2 else 3,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun PlayerSkinSelectorSection(
  selectedSkin: PlayerSkin,
  isLitePerformanceMode: Boolean,
  accentColor: Color,
  onSelectSkin: (PlayerSkin) -> Unit
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(6.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("player_skin_selector_section")
  ) {
    SettingsSectionHeader(title = stringResource(R.string.settings_section_player_skin))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      PlayerSkin.entries.forEach { skin ->
        PlayerSkinPreviewCard(
          skin = skin,
          isSelected = selectedSkin == skin,
          isLitePerformanceMode = isLitePerformanceMode,
          accentColor = accentColor,
          onClick = { onSelectSkin(skin) },
          modifier = Modifier.weight(1f)
        )
      }
    }
  }
}

@Composable
private fun PlayerSkinPreviewCard(
  skin: PlayerSkin,
  isSelected: Boolean,
  isLitePerformanceMode: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val targetBorderColor = if (isSelected) accentColor else CarBorder
  val borderColor = if (isLitePerformanceMode) {
    targetBorderColor
  } else {
    animateColorAsState(
      targetValue = targetBorderColor,
      label = "skin_card_border"
    ).value
  }
  val isCoverFlow = skin == PlayerSkin.COVER_FLOW

  Column(
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .clip(CarUiTokens.CardShape)
      .background(if (isSelected) CarSurfaceVariant else CarSurface)
      .border(
        width = if (isSelected) 1.6.dp else 0.9.dp,
        color = borderColor,
        shape = CarUiTokens.CardShape
      )
      .clickable(onClick = onClick)
      .padding(10.dp)
      .testTag("player_skin_card_${skin.storageKey}"),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    // Visual miniature preview thumbnail of the playback stage
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(62.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(
          if (isCoverFlow) {
            Brush.horizontalGradient(
              colors = listOf(
                Color(0xFF435A5F),
                Color(0xFF7B5B3A),
                Color(0xFF335261)
              )
            )
          } else {
            Brush.horizontalGradient(
              colors = listOf(
                Color(0xFF0A0F1A),
                Color(0xFF131B2A),
                Color(0xFF090D16)
              )
            )
          }
        )
        .border(0.7.dp, Color.White.copy(alpha = if (isCoverFlow) 0.22f else 0.10f), RoundedCornerShape(8.dp))
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
      ) {
        // Miniature left rail hint (translucent in Cover Flow, dark in Classic Cockpit)
        Box(
          modifier = Modifier
            .width(10.dp)
            .height(50.dp)
            .background(
              if (isCoverFlow) Color.Black.copy(alpha = 0.26f)
              else Color(0xFF141B29),
              RoundedCornerShape(4.dp)
            )
        )

        // Miniature artwork: rounded square poster for Cover Flow / Lite Mode, obsidian vinyl disc for Classic Cockpit
        if (isCoverFlow || isLitePerformanceMode) {
          Box(
            modifier = Modifier
              .size(38.dp)
              .background(
                Brush.verticalGradient(
                  colors = listOf(Color(0xFF7BB7F2), Color(0xFFD98B48))
                ),
                RoundedCornerShape(6.dp)
              )
              .border(0.8.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
          )
        } else {
          Box(
            modifier = Modifier
              .size(38.dp)
              .background(Color(0xFF161C27), CircleShape)
              .border(1.dp, accentColor.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
          ) {
            Box(
              modifier = Modifier
                .size(26.dp)
                .background(
                  Brush.linearGradient(listOf(accentColor.copy(alpha = 0.75f), Color(0xFF1B3A57))),
                  CircleShape
                )
            )
          }
        }

        // Miniature lyric lines on right side
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth(0.72f)
              .height(4.dp)
              .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(2.dp))
          )
          Box(
            modifier = Modifier
              .fillMaxWidth(0.92f)
              .height(5.dp)
              .background(
                if (isCoverFlow) Color(0xFFFFB24D) else accentColor,
                RoundedCornerShape(2.5.dp)
              )
          )
          Box(
            modifier = Modifier
              .fillMaxWidth(0.62f)
              .height(3.5.dp)
              .background(Color.White.copy(alpha = 0.42f), RoundedCornerShape(2.dp))
          )
        }
      }

      if (isSelected) {
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(5.dp)
            .size(18.dp)
            .background(accentColor, CircleShape),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.Check,
            contentDescription = stringResource(R.string.theme_active_cd),
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(12.dp)
          )
        }
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Text(
          text = stringResource(skin.nameRes),
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          color = if (isSelected) accentColor else CarTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false)
        )
        if (isCoverFlow) {
          Box(
            modifier = Modifier
              .background(accentColor.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
              .padding(horizontal = 5.dp, vertical = 1.dp)
          ) {
            Text(
              text = stringResource(R.string.skin_cover_flow_badge),
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              color = accentColor,
              maxLines = 1
            )
          }
        }
      }

      Text(
        text = if (!isCoverFlow && isLitePerformanceMode) {
          stringResource(R.string.skin_classic_cockpit_lite_note)
        } else {
          stringResource(skin.descRes)
        },
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        color = CarTextSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

