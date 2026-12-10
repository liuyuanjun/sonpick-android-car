package com.liuyuanjun.sonpick.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Single Source of Truth for Sonpick Automotive UI dimensions, radii, spacing, and typography.
 * Optimized for 1024x600 car head units while scaling gracefully to compact mobile screens.
 */
object CarUiTokens {
  // Primary & Secondary Navigation Rails
  val PrimaryNavRailWidth = 76.dp
  val PrimaryBottomNavHeight = 64.dp
  val SecondaryPaneWidth = 160.dp

  // Page Padding & Grid Spacing (4/8dp rhythm)
  val PageHorizontalPaddingWide = 16.dp
  val PageHorizontalPaddingCompact = 12.dp
  val PageVerticalPadding = 10.dp
  val PaneGap = 12.dp
  val SectionSpacing = 10.dp
  val CardInnerPadding = 12.dp
  val ListItemSpacing = 8.dp

  // Heights & Touch Targets (>= 48dp accessibility touch target on interactive controls)
  val MinTouchTarget = 48.dp
  val SubScreenHeaderHeight = 44.dp
  val HeaderActionVisualHeight = 36.dp
  val ToolbarControlHeight = 38.dp
  val ControlsBarPillVisualHeight = 40.dp
  val SecondaryNavItemHeight = 48.dp
  val TrackRowMinHeight = 56.dp

  // Unified 3-Tier Corner Radii
  val ContainerCornerRadius = 14.dp
  val CardCornerRadius = 10.dp
  val ChipCornerRadius = 8.dp

  val ContainerShape = RoundedCornerShape(ContainerCornerRadius)
  val CardShape = RoundedCornerShape(CardCornerRadius)
  val ChipShape = RoundedCornerShape(ChipCornerRadius)

  // Typography Scale
  val PageTitleFontSize = 16.sp
  val SectionTitleFontSize = 14.sp
  val ListTitleFontSize = 13.5.sp
  val BodyLabelFontSize = 12.sp
  val CaptionFontSize = 11.sp
  val MicroBadgeFontSize = 10.sp
}
