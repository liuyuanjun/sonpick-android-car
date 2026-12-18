package com.liuyuanjun.sonpick.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.STANDBY_EMPTY_MEDIA
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBg
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarRed
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.CarUiTokens
import com.liuyuanjun.sonpick.ui.theme.LocalCarTheme
import com.liuyuanjun.sonpick.viewmodel.ViewMode

/**
 * Determines whether the root shell should place the primary navigation dock at the bottom
 * (portrait phones and vertical head units such as 540x960 or rotated 600x1024 screens)
 * instead of the 76dp left navigation rail (1024x600 landscape car head units, tablets, TV).
 */
internal fun shouldUseBottomNavBar(maxWidth: Dp, maxHeight: Dp): Boolean {
  return maxWidth < 720.dp && maxHeight > maxWidth
}

/**
 * Adaptive Portrait Automotive Bottom Navigation Bar.
 *
 * Symmetrical 5-slot thumb-ergonomic layout:
 * [Music Library] [Private Cloud]  (Centered Now-Playing Orb)  [HUD] [Settings]
 *
 * Features:
 * - Full-bleed dark cockpit surface extending cleanly behind system gesture bars via
 *   `WindowInsets.navigationBars` padding on the inner bar.
 * - Reuses [NavRailNowPlayingOrb] in the center slot with an upward expand chevron when
 *   the controls bar is tucked, preserving one-tap return-to-Now-Playing muscle memory.
 * - Preserves identical item testTags and live Reverse Mute / Sleep Timer status badges.
 */
@Composable
fun CarBottomNavBar(
  currentViewMode: ViewMode,
  isNowPlayingActive: Boolean,
  isMusicLibraryOpen: Boolean,
  isWebDavOpen: Boolean,
  isSettingsOpen: Boolean,
  isReverseMuted: Boolean,
  isSleepTimerActive: Boolean = false,
  sleepTimerMinutes: Int = 0,
  currentMedia: MediaItem = STANDBY_EMPTY_MEDIA,
  isPlaying: Boolean = false,
  isLiteMode: Boolean = false,
  isControlsBarHidden: Boolean = false,
  isTranslucentBackdrop: Boolean = false,
  accentHighlightColor: Color? = null,
  tuckedProgressArc: (@Composable () -> Unit)? = null,
  onOrbClick: () -> Unit,
  onToggleMusicLibrary: () -> Unit,
  onOpenWebDav: () -> Unit,
  onToggleHudDriving: () -> Unit,
  onToggleSettings: () -> Unit,
  modifier: Modifier = Modifier
) {
  val carTheme = LocalCarTheme.current
  val themePrimary = accentHighlightColor ?: carTheme.primary

  val settingsBadgeText = when {
    isReverseMuted -> "R"
    isSleepTimerActive -> "${sleepTimerMinutes}m"
    else -> null
  }
  val settingsBadgeColor = if (isReverseMuted) CarRed else CarAmber
  val settingsBadgeTag = when {
    isReverseMuted -> "nav_settings_badge_reverse"
    isSleepTimerActive -> "nav_settings_badge_sleep"
    else -> null
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .then(
        when {
          isTranslucentBackdrop -> Modifier.background(
            Brush.verticalGradient(
              colors = listOf(
                Color.Black.copy(alpha = 0.10f),
                Color.Black.copy(alpha = 0.24f)
              )
            )
          )
          isLiteMode -> Modifier.background(CarSurface)
          else -> Modifier.background(
            Brush.verticalGradient(
              colors = listOf(
                CarSurface,
                CarBg
              )
            )
          )
        }
      )
      .testTag("car_bottom_nav_bar")
  ) {
    // Crisp top hairline divider separating stage content from bottom dock
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(if (isTranslucentBackdrop) 0.5.dp else 1.dp)
        .background(if (isTranslucentBackdrop) Color.White.copy(alpha = 0.14f) else CarBorder.copy(alpha = 0.72f))
    )

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.navigationBars)
        .height(CarUiTokens.PrimaryBottomNavHeight)
        .padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      // Slot 1: Music Library
      BottomNavDockItem(
        icon = Icons.Default.LibraryMusic,
        label = stringResource(R.string.nav_library),
        isActive = isMusicLibraryOpen,
        activeColor = themePrimary,
        isTranslucentBackdrop = isTranslucentBackdrop,
        isLiteMode = isLiteMode,
        onClick = onToggleMusicLibrary,
        testTag = "nav_item_library",
        modifier = Modifier.weight(1f)
      )

      // Slot 2: Private Cloud (WebDAV)
      BottomNavDockItem(
        icon = Icons.Default.Cloud,
        label = stringResource(R.string.nav_cloud),
        isActive = isWebDavOpen,
        activeColor = themePrimary,
        isTranslucentBackdrop = isTranslucentBackdrop,
        isLiteMode = isLiteMode,
        onClick = onOpenWebDav,
        testTag = "nav_item_webdav",
        modifier = Modifier.weight(1f)
      )

      // Slot 3 (Center): Circular Now-Playing Orb (Return Home / Expand Controls)
      Box(
        modifier = Modifier
          .weight(1.05f)
          .defaultMinSize(minHeight = CarUiTokens.MinTouchTarget),
        contentAlignment = Alignment.Center
      ) {
        NavRailNowPlayingOrb(
          currentMedia = currentMedia,
          isPlaying = isPlaying,
          isNowPlayingActive = isNowPlayingActive,
          isControlsBarHidden = isControlsBarHidden,
          isLiteMode = isLiteMode,
          isTranslucentBackdrop = isTranslucentBackdrop,
          activeColor = themePrimary,
          outerSize = 54.dp,
          discSize = 46.dp,
          expandIcon = Icons.Default.KeyboardArrowUp,
          tuckedProgressArc = tuckedProgressArc,
          onClick = onOrbClick
        )
      }

      // Slot 4: HUD Driving Mode
      BottomNavDockItem(
        icon = Icons.Default.Speed,
        label = stringResource(R.string.nav_hud),
        isActive = currentViewMode == ViewMode.HUD_DRIVING && !isMusicLibraryOpen && !isSettingsOpen,
        activeColor = themePrimary,
        isTranslucentBackdrop = isTranslucentBackdrop,
        isLiteMode = isLiteMode,
        onClick = onToggleHudDriving,
        testTag = "nav_item_hud",
        modifier = Modifier.weight(1f)
      )

      // Slot 5: Unified Settings Center (with live Reverse Mute / Sleep Timer status badge)
      BottomNavDockItem(
        icon = Icons.Default.Tune,
        label = stringResource(R.string.nav_settings),
        isActive = isSettingsOpen,
        activeColor = themePrimary,
        isTranslucentBackdrop = isTranslucentBackdrop,
        isLiteMode = isLiteMode,
        badgeText = settingsBadgeText,
        badgeColor = settingsBadgeColor,
        badgeTestTag = settingsBadgeTag,
        onClick = onToggleSettings,
        testTag = "nav_item_settings",
        modifier = Modifier.weight(1f)
      )
    }
  }
}

@Composable
private fun BottomNavDockItem(
  icon: ImageVector,
  label: String,
  isActive: Boolean,
  activeColor: Color,
  isTranslucentBackdrop: Boolean = false,
  isLiteMode: Boolean = false,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
  badgeText: String? = null,
  badgeColor: Color = CarAmber,
  badgeTestTag: String? = null
) {
  val targetTopBg = when {
    isActive && isTranslucentBackdrop -> Color.White.copy(alpha = 0.16f)
    isActive -> activeColor.copy(alpha = 0.20f)
    else -> Color.Transparent
  }
  val targetBottomBg = when {
    isActive && isTranslucentBackdrop -> activeColor.copy(alpha = 0.10f)
    isActive -> activeColor.copy(alpha = 0.08f)
    else -> Color.Transparent
  }
  val targetBorder = when {
    isActive && isTranslucentBackdrop -> activeColor.copy(alpha = 0.50f)
    isActive -> activeColor.copy(alpha = 0.38f)
    else -> Color.Transparent
  }
  val targetIconTint = when {
    isActive -> activeColor
    isTranslucentBackdrop -> Color.White.copy(alpha = 0.86f)
    else -> CarTextSecondary
  }
  val targetLabelTint = when {
    isActive -> activeColor
    isTranslucentBackdrop -> Color.White.copy(alpha = 0.68f)
    else -> CarTextMuted
  }

  val animatedTopBg = if (isLiteMode) targetTopBg else animateColorAsState(
    targetValue = targetTopBg,
    animationSpec = tween(durationMillis = 180),
    label = "bottom_nav_bg_top"
  ).value
  val animatedBottomBg = if (isLiteMode) targetBottomBg else animateColorAsState(
    targetValue = targetBottomBg,
    animationSpec = tween(durationMillis = 180),
    label = "bottom_nav_bg_bottom"
  ).value
  val animatedBorder = if (isLiteMode) targetBorder else animateColorAsState(
    targetValue = targetBorder,
    animationSpec = tween(durationMillis = 180),
    label = "bottom_nav_border"
  ).value
  val iconTint = if (isLiteMode) targetIconTint else animateColorAsState(
    targetValue = targetIconTint,
    animationSpec = tween(durationMillis = 180),
    label = "bottom_nav_icon_tint"
  ).value
  val labelTint = if (isLiteMode) targetLabelTint else animateColorAsState(
    targetValue = targetLabelTint,
    animationSpec = tween(durationMillis = 180),
    label = "bottom_nav_label_tint"
  ).value

  val pillShape = RoundedCornerShape(12.dp)

  Box(
    modifier = modifier
      .height(54.dp)
      .defaultMinSize(minWidth = CarUiTokens.MinTouchTarget, minHeight = CarUiTokens.MinTouchTarget)
      .clip(pillShape)
      .then(
        when {
          animatedTopBg == Color.Transparent && animatedBottomBg == Color.Transparent -> Modifier
          isLiteMode -> Modifier.background(animatedTopBg, pillShape)
          else -> Modifier.background(
            Brush.verticalGradient(colors = listOf(animatedTopBg, animatedBottomBg)),
            pillShape
          )
        }
      )
      .then(
        if (animatedBorder != Color.Transparent) {
          Modifier.border(width = 0.9.dp, color = animatedBorder, shape = pillShape)
        } else {
          Modifier
        }
      )
      .clickable(onClick = onClick)
      .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    // Sleek top horizontal automotive active indicator bar
    if (isActive) {
      Box(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 3.dp)
          .size(width = 22.dp, height = 2.5.dp)
          .background(activeColor, RoundedCornerShape(1.25.dp))
      )
    }

    // Optional live status badge (Reverse Mute "R" or Sleep Timer "15m")
    if (badgeText != null) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(top = 3.dp, end = 6.dp)
          .then(if (badgeTestTag != null) Modifier.testTag(badgeTestTag) else Modifier)
          .background(badgeColor, RoundedCornerShape(6.dp))
          .padding(horizontal = 4.dp, vertical = 1.5.dp),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = badgeText,
          fontSize = 8.sp,
          lineHeight = 9.sp,
          fontWeight = FontWeight.ExtraBold,
          color = MaterialTheme.colorScheme.onPrimary,
          maxLines = 1,
          softWrap = false,
          style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
        )
      }
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(top = 2.dp, start = 2.dp, end = 2.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = iconTint,
        modifier = Modifier.size(21.dp)
      )
      Spacer(modifier = Modifier.height(3.dp))
      Text(
        text = label,
        fontSize = 10.sp,
        lineHeight = 11.5.sp,
        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
        color = labelTint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
      )
    }
  }
}
