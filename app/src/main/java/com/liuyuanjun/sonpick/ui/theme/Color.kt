package com.liuyuanjun.sonpick.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Automotive In-Car Palette (Dynamically bound to the active CarThemePreset)
val CarBg: Color
  @Composable get() = LocalCarTheme.current.background

val CarSurface: Color
  @Composable get() = LocalCarTheme.current.surface

val CarSurfaceVariant: Color
  @Composable get() = LocalCarTheme.current.surfaceVariant

val CarBorder: Color
  @Composable get() = LocalCarTheme.current.border

val CarCyan: Color
  @Composable get() = LocalCarTheme.current.primary

val CarCyanGlow: Color
  @Composable get() = LocalCarTheme.current.primaryGlow

val CarAmber: Color
  @Composable get() = LocalCarTheme.current.accent

val CarAmberGlow: Color
  @Composable get() = LocalCarTheme.current.accentGlow

val CarGreen: Color
  @Composable get() = LocalCarTheme.current.success

val CarRed: Color
  @Composable get() = LocalCarTheme.current.error

val CarTextPrimary: Color
  @Composable get() = LocalCarTheme.current.textPrimary

val CarTextSecondary: Color
  @Composable get() = LocalCarTheme.current.textSecondary

val CarTextMuted: Color
  @Composable get() = LocalCarTheme.current.textMuted

