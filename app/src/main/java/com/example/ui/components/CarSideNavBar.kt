package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CarAmber
import com.example.ui.theme.CarBg
import com.example.ui.theme.CarRed
import com.example.ui.theme.CarSurface
import com.example.ui.theme.CarSurfaceVariant
import com.example.ui.theme.CarTextMuted
import com.example.ui.theme.CarTextPrimary
import com.example.ui.theme.CarTextSecondary
import com.example.ui.theme.LocalCarTheme
import com.example.viewmodel.ViewMode
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Streamlined Automotive Left Navigation Rail (1024x600 Zero-Scroll Ergonomics).
 *
 * Design Principles:
 * 1. Compact Monogram Header: Integrates brand symbol + "拾音" typography inside a single
 *    48x42dp automotive badge (also acts as a global one-tap Home / Back-to-Now-Playing trigger).
 * 2. Zero-Scroll 4-Item Primary Dock: Retains only high-frequency domains (Music Library,
 *    Private Cloud, HUD Driving, Settings) so all targets stay >= 58dp tall without vertical scroll.
 * 3. Live Status Badges: Surfaces active Sleep Timer countdown or Reverse Gear Mute alert
 *    directly on the Settings icon badge without cluttering the rail with low-frequency controls.
 */
@Composable
fun CarSideNavBar(
  currentViewMode: ViewMode,
  isNowPlayingActive: Boolean,
  isMusicLibraryOpen: Boolean,
  isWebDavOpen: Boolean,
  isSettingsOpen: Boolean,
  isReverseMuted: Boolean,
  isSleepTimerActive: Boolean = false,
  sleepTimerMinutes: Int = 0,
  onReturnToNowPlaying: () -> Unit,
  onToggleMusicLibrary: () -> Unit,
  onOpenWebDav: () -> Unit,
  onToggleHudDriving: () -> Unit,
  onToggleSettings: () -> Unit,
  modifier: Modifier = Modifier
) {
  val carTheme = LocalCarTheme.current
  val themePrimary = carTheme.primary

  var currentTimeString by remember { mutableStateOf("12:00") }

  LaunchedEffect(Unit) {
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    while (true) {
      currentTimeString = formatter.format(Date())
      delay(10000)
    }
  }

  Column(
    modifier = modifier
      .width(76.dp)
      .fillMaxHeight()
      .background(
        Brush.horizontalGradient(
          colors = listOf(
            CarSurface.copy(alpha = 0.98f),
            CarBg.copy(alpha = 0.95f)
          )
        )
      )
      .padding(vertical = 10.dp, horizontal = 6.dp)
      .testTag("car_side_nav_bar"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.SpaceBetween
  ) {
    // Top Section: Unified Brand Monogram Badge (also Home -> Now Playing) + Compact Clock
    Column(
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      val badgeBorderColor by animateColorAsState(
        targetValue = if (isNowPlayingActive) themePrimary.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.10f),
        animationSpec = tween(durationMillis = 200),
        label = "brand_badge_border"
      )

      Box(
        modifier = Modifier
          .size(width = 50.dp, height = 44.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(
            Brush.linearGradient(
              colors = listOf(
                themePrimary.copy(alpha = if (isNowPlayingActive) 0.34f else 0.22f),
                CarSurfaceVariant
              )
            )
          )
          .border(width = 1.dp, color = badgeBorderColor, shape = RoundedCornerShape(12.dp))
          .clickable { onReturnToNowPlaying() }
          .testTag("nav_brand_home"),
        contentAlignment = Alignment.Center
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center
        ) {
          Icon(
            imageVector = Icons.Default.GraphicEq,
            contentDescription = "拾音 返回正在播放",
            tint = themePrimary,
            modifier = Modifier.size(14.dp)
          )
          Spacer(modifier = Modifier.height(1.dp))
          Text(
            text = "拾音",
            fontSize = 11.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            color = CarTextPrimary,
            letterSpacing = 0.8.sp,
            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
          )
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      Text(
        text = currentTimeString,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = FontFamily.Monospace,
        color = CarTextSecondary,
        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
      )
    }

    // Middle Section: Minimalist 4-Item Primary Automotive Dock (Zero-Scroll on 1024x600)
    Column(
      modifier = Modifier
        .weight(1f, fill = false)
        .padding(vertical = 8.dp)
        .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      // 1. Music Library (Albums, Artists, Favorites)
      NavRailItem(
        icon = Icons.Default.LibraryMusic,
        label = "音乐库",
        isActive = isMusicLibraryOpen,
        activeColor = themePrimary,
        onClick = onToggleMusicLibrary,
        testTag = "nav_item_library"
      )

      // 2. Private Cloud (WebDAV)
      NavRailItem(
        icon = Icons.Default.Cloud,
        label = "私有云",
        isActive = isWebDavOpen,
        activeColor = themePrimary,
        onClick = onOpenWebDav,
        testTag = "nav_item_webdav"
      )

      // 3. HUD Driving Mode (toggle on/off)
      NavRailItem(
        icon = Icons.Default.Speed,
        label = "HUD驾驶",
        isActive = currentViewMode == ViewMode.HUD_DRIVING && !isMusicLibraryOpen && !isSettingsOpen,
        activeColor = themePrimary,
        onClick = onToggleHudDriving,
        testTag = "nav_item_hud"
      )

      // 4. Unified Settings Center (with live Reverse Mute / Sleep Timer status badge)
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

      NavRailItem(
        icon = Icons.Default.Tune,
        label = "设置",
        isActive = isSettingsOpen,
        activeColor = themePrimary,
        badgeText = settingsBadgeText,
        badgeColor = settingsBadgeColor,
        badgeTestTag = settingsBadgeTag,
        onClick = onToggleSettings,
        testTag = "nav_item_settings"
      )
    }

    // Subtle bottom spacer to keep the 4-item dock optically centered
    Spacer(modifier = Modifier.height(6.dp))
  }
}

/**
 * Ergonomic 62x58dp Navigation Rail Pill with optional top-right status badge
 * and left automotive accent indicator.
 */
@Composable
private fun NavRailItem(
  icon: ImageVector,
  label: String,
  isActive: Boolean,
  activeColor: Color,
  onClick: () -> Unit,
  testTag: String,
  badgeText: String? = null,
  badgeColor: Color = CarAmber,
  badgeTestTag: String? = null
) {
  val animatedTopBg by animateColorAsState(
    targetValue = if (isActive) activeColor.copy(alpha = 0.22f) else Color.Transparent,
    animationSpec = tween(durationMillis = 200),
    label = "nav_bg_top_anim"
  )
  val animatedBottomBg by animateColorAsState(
    targetValue = if (isActive) activeColor.copy(alpha = 0.10f) else Color.Transparent,
    animationSpec = tween(durationMillis = 200),
    label = "nav_bg_bottom_anim"
  )
  val animatedBorder by animateColorAsState(
    targetValue = if (isActive) activeColor.copy(alpha = 0.42f) else Color.Transparent,
    animationSpec = tween(durationMillis = 200),
    label = "nav_border_anim"
  )
  val iconTint by animateColorAsState(
    targetValue = if (isActive) activeColor else CarTextSecondary,
    animationSpec = tween(durationMillis = 200),
    label = "nav_tint_anim"
  )
  val labelTint by animateColorAsState(
    targetValue = if (isActive) activeColor else CarTextMuted,
    animationSpec = tween(durationMillis = 200),
    label = "nav_label_tint_anim"
  )

  val pillShape = RoundedCornerShape(15.dp)

  Box(
    modifier = Modifier
      .size(width = 62.dp, height = 58.dp)
      .clip(pillShape)
      .background(
        Brush.verticalGradient(
          colors = listOf(animatedTopBg, animatedBottomBg)
        )
      )
      .border(width = 0.9.dp, color = animatedBorder, shape = pillShape)
      .clickable { onClick() }
      .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    // Sleek left automotive active rail indicator capsule
    if (isActive) {
      Box(
        modifier = Modifier
          .align(Alignment.CenterStart)
          .padding(start = 3.dp)
          .size(width = 3.dp, height = 24.dp)
          .clip(RoundedCornerShape(1.5.dp))
          .background(activeColor)
      )
    }

    // Optional high-contrast top-right status badge (e.g., Reverse Mute "R" or Sleep Timer "15m")
    if (badgeText != null) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(top = 4.dp, end = 4.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(badgeColor)
          .padding(horizontal = 4.dp, vertical = 1.5.dp)
          .then(if (badgeTestTag != null) Modifier.testTag(badgeTestTag) else Modifier),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = badgeText,
          fontSize = 8.sp,
          lineHeight = 9.sp,
          fontWeight = FontWeight.ExtraBold,
          color = MaterialTheme.colorScheme.onPrimary,
          maxLines = 1,
          style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
        )
      }
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(top = 1.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = iconTint,
        modifier = Modifier.size(22.dp)
      )
      Spacer(modifier = Modifier.height(3.dp))
      Text(
        text = label,
        fontSize = 10.sp,
        lineHeight = 11.5.sp,
        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
        color = labelTint,
        maxLines = 1,
        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
      )
    }
  }
}
