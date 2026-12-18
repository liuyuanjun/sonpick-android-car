package com.liuyuanjun.sonpick.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun MyApplicationTheme(
  themePreset: CarThemePreset = CarThemePresets.defaultPreset,
  isLitePerformanceMode: Boolean = false,
  content: @Composable () -> Unit,
) {
  CompositionLocalProvider(
    LocalCarTheme provides themePreset,
    LocalIsLitePerformanceMode provides isLitePerformanceMode
  ) {
    MaterialTheme(
      colorScheme = themePreset.toColorScheme(),
      typography = Typography,
      content = content
    )
  }
}

