package com.liuyuanjun.sonpick.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun MyApplicationTheme(
  themePreset: CarThemePreset = CarThemePresets.defaultPreset,
  content: @Composable () -> Unit,
) {
  CompositionLocalProvider(LocalCarTheme provides themePreset) {
    MaterialTheme(
      colorScheme = themePreset.toColorScheme(),
      typography = Typography,
      content = content
    )
  }
}

