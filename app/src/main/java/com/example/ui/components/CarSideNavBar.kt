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
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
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
 * Professional Automotive Left Navigation Rail.
 *
 * First-Principles Design Rationale (1024x600 In-Car Display):
 * 1. Height Scarcity: Vertical space on 600px displays is precious. Removing the TopBar
 *    and using a Left Rail frees up +64px vertical space for the vinyl disc and scrolling lyrics.
 * 2. Fitts's Law: For left-hand drive vehicles, the left edge of the center console
 *    is closest to the driver's hand (35-45cm reach), enabling zero-reach blind operation.
 * 3. Centralized Operations: Non-playback operations (Playlist, WebDAV, EQ, Theme, Health, HUD)
 *    are logically consolidated in this single ergonomic touch strip.
 * 4. Optical Alignment: Strips Android default font padding on compact rail labels so icons
 *    have generous top breathing room inside the pill and sit tightly paired with their labels.
 */
@Composable
fun CarSideNavBar(
  currentViewMode: ViewMode,
  isReverseMuted: Boolean,
  isPlaylistOpen: Boolean,
  isMusicLibraryOpen: Boolean = false,
  isSleepTimerActive: Boolean = false,
  sleepTimerMinutes: Int = 0,
  onViewModeChange: (ViewMode) -> Unit,
  onTogglePlaylist: () -> Unit,
  onToggleMusicLibrary: () -> Unit = {},
  onOpenWebDav: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenTheme: () -> Unit,
  onOpenHealthDialog: () -> Unit,
  onOpenSleepTimer: () -> Unit = {},
  onToggleReverseGear: () -> Unit,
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
    // Top Section: Brand Badge & Clean Digital Clock
    Column(
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      // Brand Squircle
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(
            Brush.linearGradient(
              colors = listOf(
                themePrimary.copy(alpha = 0.35f),
                CarSurfaceVariant
              )
            )
          ),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.MusicNote,
          contentDescription = "拾音 Sonpick",
          tint = themePrimary,
          modifier = Modifier.size(20.dp)
        )
      }

      Spacer(modifier = Modifier.height(4.dp))

      Text(
        text = "拾音",
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = CarTextPrimary,
        letterSpacing = 0.5.sp,
        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
      )

      Spacer(modifier = Modifier.height(2.dp))

      Text(
        text = currentTimeString,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = FontFamily.Monospace,
        color = CarTextSecondary,
        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
      )
    }

    // Middle Section: Consolidated Driving Operations (scrollable on compact landscape phones)
    Column(
      modifier = Modifier
        .weight(1f, fill = false)
        .padding(vertical = 4.dp)
        .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      // 1. Music / Now Playing
      NavRailItem(
        icon = Icons.Default.MusicNote,
        label = "正在播放",
        isActive = currentViewMode == ViewMode.MUSIC && !isPlaylistOpen && !isMusicLibraryOpen,
        activeColor = themePrimary,
        onClick = {
          onViewModeChange(ViewMode.MUSIC)
        },
        testTag = "nav_item_music"
      )

      // 2. Music Library (Albums & Artists)
      NavRailItem(
        icon = Icons.Default.LibraryMusic,
        label = "音乐库",
        isActive = isMusicLibraryOpen,
        activeColor = themePrimary,
        onClick = onToggleMusicLibrary,
        testTag = "nav_item_library"
      )

      // 3. Playlist Drawer Toggle
      NavRailItem(
        icon = Icons.AutoMirrored.Filled.QueueMusic,
        label = "播放列表",
        isActive = isPlaylistOpen,
        activeColor = themePrimary,
        onClick = onTogglePlaylist,
        testTag = "nav_item_playlist"
      )

      // 4. HUD Driving Mode
      NavRailItem(
        icon = Icons.Default.Speed,
        label = "HUD驾驶",
        isActive = currentViewMode == ViewMode.HUD_DRIVING && !isPlaylistOpen && !isMusicLibraryOpen,
        activeColor = themePrimary,
        onClick = { onViewModeChange(ViewMode.HUD_DRIVING) },
        testTag = "nav_item_hud"
      )

      // 5. WebDAV Cloud Music Storage
      NavRailItem(
        icon = Icons.Default.Cloud,
        label = "私有云",
        isActive = false,
        activeColor = themePrimary,
        onClick = onOpenWebDav,
        testTag = "nav_item_webdav"
      )

      // 6. Sound Equalizer
      NavRailItem(
        icon = Icons.Default.Equalizer,
        label = "车载音效",
        isActive = false,
        activeColor = themePrimary,
        onClick = onOpenEqualizer,
        testTag = "nav_item_eq"
      )

      // 7. Cabin Atmosphere Theme
      NavRailItem(
        icon = Icons.Default.Palette,
        label = "座舱主题",
        isActive = false,
        activeColor = themePrimary,
        onClick = onOpenTheme,
        testTag = "nav_item_theme"
      )

      // 8. System Health & Performance
      NavRailItem(
        icon = Icons.Default.DirectionsCar,
        label = "性能监控",
        isActive = false,
        activeColor = themePrimary,
        onClick = onOpenHealthDialog,
        testTag = "nav_item_health"
      )

      // 9. 睡眠定时
      NavRailItem(
        icon = Icons.Default.Bedtime,
        label = if (isSleepTimerActive) "${sleepTimerMinutes}分" else "睡眠定时",
        isActive = isSleepTimerActive,
        activeColor = com.example.ui.theme.CarAmber,
        onClick = onOpenSleepTimer,
        testTag = "nav_item_sleep_timer"
      )
    }

    // Bottom Section: Safety Status & Reverse Mute Trigger
    Column(
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      // Reverse Gear Mute Safety Quick Button
      Box(
        modifier = Modifier
          .size(width = 60.dp, height = 48.dp)
          .clip(RoundedCornerShape(13.dp))
          .background(
            if (isReverseMuted) CarRed.copy(alpha = 0.24f)
            else CarSurfaceVariant.copy(alpha = 0.55f)
          )
          .border(
            width = 0.8.dp,
            color = if (isReverseMuted) CarRed.copy(alpha = 0.50f) else Color.White.copy(alpha = 0.05f),
            shape = RoundedCornerShape(13.dp)
          )
          .clickable { onToggleReverseGear() }
          .testTag("nav_item_reverse_gear"),
        contentAlignment = Alignment.Center
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center
        ) {
          Icon(
            imageVector = if (isReverseMuted) Icons.Default.Warning else Icons.Default.DirectionsCar,
            contentDescription = "倒车防惊吓状态",
            tint = if (isReverseMuted) CarRed else CarTextMuted,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = if (isReverseMuted) "静音中" else "R档检测",
            fontSize = 8.5.sp,
            lineHeight = 10.sp,
            color = if (isReverseMuted) CarRed else CarTextMuted,
            fontWeight = FontWeight.Medium,
            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
          )
        }
      }
    }
  }
}

/**
 * Ergonomic Navigation Rail Item with optical vertical balance:
 * - Generous top breathing space above the icon inside the 52dp pill
 * - Tight 2dp icon-to-label proximity (PlatformTextStyle includeFontPadding = false eliminates artificial text gap)
 * - Automotive gradient highlight capsule + sleek left accent bar when selected
 */
@Composable
private fun NavRailItem(
  icon: ImageVector,
  label: String,
  isActive: Boolean,
  activeColor: Color,
  onClick: () -> Unit,
  testTag: String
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
    targetValue = if (isActive) activeColor.copy(alpha = 0.38f) else Color.Transparent,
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

  val pillShape = RoundedCornerShape(14.dp)

  Box(
    modifier = Modifier
      .size(width = 62.dp, height = 52.dp)
      .clip(pillShape)
      .background(
        Brush.verticalGradient(
          colors = listOf(animatedTopBg, animatedBottomBg)
        )
      )
      .border(width = 0.8.dp, color = animatedBorder, shape = pillShape)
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
          .size(width = 3.dp, height = 22.dp)
          .clip(RoundedCornerShape(1.5.dp))
          .background(activeColor)
      )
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
        modifier = Modifier.size(20.dp)
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = label,
        fontSize = 9.5.sp,
        lineHeight = 11.sp,
        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
        color = labelTint,
        maxLines = 1,
        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
      )
    }
  }
}
