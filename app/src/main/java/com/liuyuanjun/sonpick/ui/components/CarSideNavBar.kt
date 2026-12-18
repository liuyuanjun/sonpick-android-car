package com.liuyuanjun.sonpick.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.STANDBY_EMPTY_MEDIA
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBg
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarRed
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.CarUiTokens
import com.liuyuanjun.sonpick.ui.theme.LocalCarTheme
import com.liuyuanjun.sonpick.ui.theme.LocalIsLitePerformanceMode
import com.liuyuanjun.sonpick.viewmodel.ViewMode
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
  currentMedia: MediaItem = STANDBY_EMPTY_MEDIA,
  isPlaying: Boolean = false,
  isLiteMode: Boolean = false,
  isControlsBarHidden: Boolean = false,
  isTranslucentBackdrop: Boolean = false,
  accentHighlightColor: Color? = null,
  tuckedProgressArc: (@Composable () -> Unit)? = null,
  onReturnToNowPlaying: () -> Unit,
  onOrbClick: () -> Unit = onReturnToNowPlaying,
  onToggleMusicLibrary: () -> Unit,
  onOpenWebDav: () -> Unit,
  onToggleHudDriving: () -> Unit,
  onToggleSettings: () -> Unit,
  modifier: Modifier = Modifier
) {
  val carTheme = LocalCarTheme.current
  val themePrimary = accentHighlightColor ?: carTheme.primary

  var currentTimeString by remember {
    mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
  }

  LaunchedEffect(Unit) {
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    while (true) {
      currentTimeString = formatter.format(Date())
      delay(10000)
    }
  }

  BoxWithConstraints(
    modifier = modifier
      .width(CarUiTokens.PrimaryNavRailWidth)
      .fillMaxHeight()
      .then(
        when {
          isTranslucentBackdrop -> Modifier.background(
            Brush.verticalGradient(
              colors = listOf(
                Color.White.copy(alpha = 0.04f),
                Color.Black.copy(alpha = 0.06f)
              )
            )
          )
          isLiteMode -> Modifier.background(CarSurface)
          else -> Modifier.background(
            Brush.horizontalGradient(
              colors = listOf(
                CarSurface,
                CarBg
              )
            )
          )
        }
      )
      .testTag("car_side_nav_bar")
  ) {
    val isUltraCompact = maxHeight < 340.dp
    val isCompact = maxHeight < 410.dp

    val outerVerticalPadding = when {
      isUltraCompact -> 4.dp
      isCompact -> 6.dp
      else -> 10.dp
    }
    val brandBadgeHeight = when {
      isUltraCompact -> 32.dp
      isCompact -> 36.dp
      else -> 44.dp
    }
    val showRailClock = !isUltraCompact
    val middleVerticalPadding = when {
      isUltraCompact -> 2.dp
      isCompact -> 3.dp
      else -> 6.dp
    }
    val navItemSpacing = when {
      isUltraCompact -> 2.dp
      isCompact -> 4.dp
      else -> 8.dp
    }
    val navItemHeight = when {
      isUltraCompact -> ((maxHeight - 98.dp) / 4f).coerceIn(42.dp, 48.dp)
      isCompact -> 48.dp
      else -> 54.dp
    }
    val navIconSize = when {
      isUltraCompact -> 18.dp
      isCompact -> 20.dp
      else -> 22.dp
    }
    val orbOuterSize = when {
      isUltraCompact -> 46.dp
      isCompact -> 48.dp
      else -> 54.dp
    }
    val orbDiscSize = when {
      isUltraCompact -> 38.dp
      isCompact -> 40.dp
      else -> 46.dp
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(vertical = outerVerticalPadding, horizontal = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top Section: Unified Brand Monogram Badge (also Home -> Now Playing) + Compact Clock
      Column(
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        val targetBadgeBorderColor = when {
          isTranslucentBackdrop && isNowPlayingActive -> themePrimary.copy(alpha = 0.65f)
          isTranslucentBackdrop -> Color.White.copy(alpha = 0.22f)
          isNowPlayingActive -> themePrimary.copy(alpha = 0.65f)
          else -> CarBorder
        }
        val badgeBorderColor = if (isLiteMode) {
          targetBadgeBorderColor
        } else {
          animateColorAsState(
            targetValue = targetBadgeBorderColor,
            animationSpec = tween(durationMillis = 200),
            label = "brand_badge_border"
          ).value
        }
        val badgeShape = RoundedCornerShape(if (isCompact) 10.dp else 12.dp)

        Box(
          modifier = Modifier
            .size(width = 50.dp, height = brandBadgeHeight)
            .clip(badgeShape)
            .then(
              when {
                isTranslucentBackdrop -> Modifier.background(
                  Brush.linearGradient(
                    colors = listOf(
                      Color.White.copy(alpha = if (isNowPlayingActive) 0.18f else 0.11f),
                      themePrimary.copy(alpha = if (isNowPlayingActive) 0.20f else 0.08f)
                    )
                  ),
                  badgeShape
                )
                isLiteMode -> Modifier.background(
                  if (isNowPlayingActive) CarSurfaceVariant else CarSurface,
                  badgeShape
                )
                else -> Modifier.background(
                  Brush.linearGradient(
                    colors = listOf(
                      themePrimary.copy(alpha = if (isNowPlayingActive) 0.34f else 0.22f),
                      CarSurfaceVariant
                    )
                  ),
                  badgeShape
                )
              }
            )
            .border(
              width = if (isTranslucentBackdrop) 0.8.dp else 1.dp,
              color = badgeBorderColor,
              shape = badgeShape
            )
            .clickable { onReturnToNowPlaying() }
            .testTag("nav_brand_home"),
          contentAlignment = Alignment.Center
        ) {
          val appName = stringResource(R.string.app_name)
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 2.dp)
          ) {
            Icon(
              imageVector = Icons.Default.GraphicEq,
              contentDescription = stringResource(R.string.nav_brand_return_cd, appName),
              tint = themePrimary,
              modifier = Modifier.size(if (isCompact) 12.dp else 14.dp)
            )
            if (!isUltraCompact) {
              Spacer(modifier = Modifier.height(1.dp))
            }
            Text(
              text = appName,
              fontSize = if (isCompact) 9.5.sp else 10.5.sp,
              lineHeight = if (isCompact) 11.sp else 12.sp,
              fontWeight = FontWeight.ExtraBold,
              color = if (isTranslucentBackdrop) Color.White else CarTextPrimary,
              letterSpacing = 0.2.sp,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
              style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
            )
          }
        }

        if (showRailClock) {
          Spacer(modifier = Modifier.height(if (isCompact) 2.dp else 4.dp))

          Text(
            text = currentTimeString,
            fontSize = if (isCompact) 10.sp else 11.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            color = if (isTranslucentBackdrop) Color.White.copy(alpha = 0.78f) else CarTextSecondary,
            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
          )
        }
      }

      // Middle Section: Minimalist 4-Item Primary Automotive Dock (Adaptive Zero-Scroll)
      Column(
        modifier = Modifier
          .weight(1f, fill = false)
          .padding(vertical = middleVerticalPadding)
          .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(navItemSpacing)
      ) {
        // 1. Music Library (Albums, Artists, Favorites)
        NavRailItem(
          icon = Icons.Default.LibraryMusic,
          label = stringResource(R.string.nav_library),
          isActive = isMusicLibraryOpen,
          activeColor = themePrimary,
          isTranslucentBackdrop = isTranslucentBackdrop,
          itemHeight = navItemHeight,
          iconSize = navIconSize,
          compact = isCompact,
          onClick = onToggleMusicLibrary,
          testTag = "nav_item_library"
        )

        // 2. Private Cloud (WebDAV)
        NavRailItem(
          icon = Icons.Default.Cloud,
          label = stringResource(R.string.nav_cloud),
          isActive = isWebDavOpen,
          activeColor = themePrimary,
          isTranslucentBackdrop = isTranslucentBackdrop,
          itemHeight = navItemHeight,
          iconSize = navIconSize,
          compact = isCompact,
          onClick = onOpenWebDav,
          testTag = "nav_item_webdav"
        )

        // 3. HUD Driving Mode (toggle on/off)
        NavRailItem(
          icon = Icons.Default.Speed,
          label = stringResource(R.string.nav_hud),
          isActive = currentViewMode == ViewMode.HUD_DRIVING && !isMusicLibraryOpen && !isSettingsOpen,
          activeColor = themePrimary,
          isTranslucentBackdrop = isTranslucentBackdrop,
          itemHeight = navItemHeight,
          iconSize = navIconSize,
          compact = isCompact,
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
          label = stringResource(R.string.nav_settings),
          isActive = isSettingsOpen,
          activeColor = themePrimary,
          isTranslucentBackdrop = isTranslucentBackdrop,
          itemHeight = navItemHeight,
          iconSize = navIconSize,
          compact = isCompact,
          badgeText = settingsBadgeText,
          badgeColor = settingsBadgeColor,
          badgeTestTag = settingsBadgeTag,
          onClick = onToggleSettings,
          testTag = "nav_item_settings"
        )
      }

      // Bottom Section: Persistent Driver-Side Circular Now-Playing Orb
      // Spins ONLY on sub-screens; stays calm & static on Now Playing so it never competes with the main VinylDiscView
      NavRailNowPlayingOrb(
        currentMedia = currentMedia,
        isPlaying = isPlaying,
        isNowPlayingActive = isNowPlayingActive,
        isControlsBarHidden = isControlsBarHidden,
        isLiteMode = isLiteMode,
        isTranslucentBackdrop = isTranslucentBackdrop,
        activeColor = themePrimary,
        outerSize = orbOuterSize,
        discSize = orbDiscSize,
        tuckedProgressArc = tuckedProgressArc,
        onClick = onOrbClick
      )
    }

    if (isTranslucentBackdrop) {
      Box(
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .fillMaxHeight()
          .width(0.5.dp)
          .background(Color.White.copy(alpha = 0.14f))
      )
    }
  }
}

internal fun shouldSpinNowPlayingOrb(
  isPlaying: Boolean,
  isNowPlayingActive: Boolean,
  isLiteMode: Boolean,
  hasTrack: Boolean
): Boolean = isPlaying && !isNowPlayingActive && !isLiteMode && hasTrack

@Composable
internal fun NavRailNowPlayingOrb(
  currentMedia: MediaItem,
  isPlaying: Boolean,
  isNowPlayingActive: Boolean,
  isControlsBarHidden: Boolean,
  isLiteMode: Boolean,
  activeColor: Color,
  isTranslucentBackdrop: Boolean = false,
  outerSize: Dp = 54.dp,
  discSize: Dp = 48.dp,
  expandIcon: ImageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
  tuckedProgressArc: (@Composable () -> Unit)? = null,
  onClick: () -> Unit
) {
  val context = LocalContext.current
  val coverModel = remember(currentMedia.coverUrl) { resolveCoilCoverModel(currentMedia.coverUrl) }
  val isBarTucked = isNowPlayingActive && isControlsBarHidden
  val isQuietNowPlaying = isNowPlayingActive && !isBarTucked
  val shouldSpin = shouldSpinNowPlayingOrb(
    isPlaying = isPlaying,
    isNowPlayingActive = isNowPlayingActive,
    isLiteMode = isLiteMode,
    hasTrack = currentMedia.id.isNotBlank()
  )

  val spinAngleState: androidx.compose.runtime.State<Float>? = if (shouldSpin) {
    val infiniteTransition = rememberInfiniteTransition(label = "nav_orb_spin")
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 12000, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "nav_orb_angle"
    )
  } else {
    null
  }

  val orbVisualAlpha = if (isLiteMode) {
    1f
  } else {
    animateFloatAsState(
      targetValue = if (isQuietNowPlaying) 0.56f else 1f,
      animationSpec = tween(durationMillis = 220),
      label = "nav_orb_alpha"
    ).value
  }

  val targetRingColor = when {
    isBarTucked -> activeColor
    !isNowPlayingActive && isPlaying -> activeColor
    !isNowPlayingActive -> activeColor.copy(alpha = 0.65f)
    isTranslucentBackdrop -> Color.White.copy(alpha = 0.34f)
    else -> CarBorder.copy(alpha = 0.72f)
  }
  val ringColor = if (isLiteMode) {
    targetRingColor
  } else {
    animateColorAsState(
      targetValue = targetRingColor,
      animationSpec = tween(durationMillis = 220),
      label = "nav_orb_ring"
    ).value
  }

  val orbDescription = when {
    isBarTucked -> stringResource(R.string.nav_orb_expand_controls)
    isNowPlayingActive -> stringResource(R.string.nav_orb_collapse_controls)
    currentMedia.id.isNotBlank() -> stringResource(R.string.nav_orb_return_playing, currentMedia.title)
    else -> stringResource(R.string.nav_orb_return_default)
  }

  val interactionSource = remember { MutableInteractionSource() }
  val isCompactOrb = outerSize < 52.dp
  val showOrbProgressArc =
    (isBarTucked || (!isNowPlayingActive && currentMedia.id.isNotBlank())) && tuckedProgressArc != null

  Box(
    modifier = Modifier
      .size(outerSize)
      .clickable(
        interactionSource = interactionSource,
        indication = ripple(bounded = false, radius = outerSize / 2),
        onClick = onClick
      )
      .testTag("nav_now_playing_orb"),
    contentAlignment = Alignment.Center
  ) {
    // Single clean outer playback progress ring whenever the bottom controls bar is hidden
    // (tucked into the orb on Now Playing, or while browsing sub-screens with an active track)
    if (showOrbProgressArc) {
      tuckedProgressArc?.invoke()
    }

    // Inner vinyl disc cover orb: no duplicate border when the outer progress ring is active
    Box(
      modifier = Modifier
        .size(discSize)
        .then(
          if (!isLiteMode && orbVisualAlpha < 0.99f) Modifier.alpha(orbVisualAlpha)
          else Modifier
        )
        .then(
          if (spinAngleState != null) {
            Modifier.graphicsLayer { rotationZ = spinAngleState.value }
          } else {
            Modifier
          }
        )
        .clip(CircleShape)
        .background(
          Brush.linearGradient(
            colors = listOf(
              Color(currentMedia.gradientStart),
              Color(currentMedia.gradientEnd)
            )
          )
        )
        .then(
          if (!showOrbProgressArc) {
            Modifier.border(
              width = if (!isNowPlayingActive || isBarTucked) 1.5.dp else 1.dp,
              color = ringColor,
              shape = CircleShape
            )
          } else {
            Modifier
          }
        ),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Default.MusicNote,
        contentDescription = orbDescription,
        tint = activeColor.copy(alpha = 0.85f),
        modifier = Modifier.size(if (isCompactOrb) 16.dp else 18.dp)
      )

      if (coverModel != null) {
        val request = remember(coverModel, isLiteMode) {
          ImageRequest.Builder(context)
            .data(coverModel)
            .crossfade(!isLiteMode)
            .allowRgb565(isLiteMode)
            .size(128)
            .build()
        }
        AsyncImage(
          model = request,
          contentDescription = orbDescription,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
      }

      // Vinyl center spindle dot
      Box(
        modifier = Modifier
          .size(if (isCompactOrb) 8.dp else 10.dp)
          .background(
            if (isTranslucentBackdrop) Color.Black.copy(alpha = 0.55f) else CarBg,
            CircleShape
          )
          .border(
            width = 1.dp,
            color = when {
              isTranslucentBackdrop -> Color.White.copy(alpha = 0.55f)
              showOrbProgressArc -> CarBorder.copy(alpha = 0.7f)
              else -> ringColor.copy(alpha = 0.8f)
            },
            shape = CircleShape
          )
      )
    }

    // Bottom-right micro badge: unclipped by outer circle, sits cleanly on the rim with a cutout border
    val badgeBgColor = when {
      isBarTucked -> activeColor
      !isNowPlayingActive && isPlaying -> activeColor
      isTranslucentBackdrop -> Color.White.copy(alpha = 0.22f)
      else -> CarSurfaceVariant
    }
    val badgeIconTint = when {
      isBarTucked -> if (isTranslucentBackdrop) Color(0xFF0A1018) else MaterialTheme.colorScheme.onPrimary
      !isNowPlayingActive && isPlaying -> if (isTranslucentBackdrop) Color(0xFF0A1018) else MaterialTheme.colorScheme.onPrimary
      isTranslucentBackdrop -> Color.White
      else -> CarTextSecondary
    }
    val badgeRimColor = if (isTranslucentBackdrop) Color.Black.copy(alpha = 0.35f) else CarBg
    val badgeSize = if (isCompactOrb) 16.dp else 18.dp
    Box(
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .size(badgeSize)
        .then(
          if (!isLiteMode && isQuietNowPlaying) Modifier.alpha(0.80f)
          else Modifier
        )
        .background(badgeBgColor, CircleShape)
        .border(1.5.dp, badgeRimColor, CircleShape)
        .then(if (isBarTucked) Modifier.testTag("nav_orb_expand_indicator") else Modifier),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = when {
          isBarTucked -> expandIcon
          isPlaying -> Icons.Default.Pause
          else -> Icons.Default.PlayArrow
        },
        contentDescription = null,
        tint = badgeIconTint,
        modifier = Modifier.size(
          when {
            isBarTucked -> if (isCompactOrb) 11.dp else 12.dp
            else -> if (isCompactOrb) 9.dp else 10.dp
          }
        )
      )
    }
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
  isTranslucentBackdrop: Boolean = false,
  isLiteMode: Boolean = LocalIsLitePerformanceMode.current,
  itemHeight: Dp = 54.dp,
  iconSize: Dp = 22.dp,
  compact: Boolean = false,
  onClick: () -> Unit,
  testTag: String,
  badgeText: String? = null,
  badgeColor: Color = CarAmber,
  badgeTestTag: String? = null
) {
  val targetTopBg = when {
    isActive && isTranslucentBackdrop -> Color.White.copy(alpha = 0.16f)
    isActive -> activeColor.copy(alpha = 0.22f)
    else -> Color.Transparent
  }
  val targetBottomBg = when {
    isActive && isTranslucentBackdrop -> activeColor.copy(alpha = 0.12f)
    isActive -> activeColor.copy(alpha = 0.10f)
    else -> Color.Transparent
  }
  val targetBorder = when {
    isActive && isTranslucentBackdrop -> activeColor.copy(alpha = 0.55f)
    isActive -> activeColor.copy(alpha = 0.42f)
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
    animationSpec = tween(durationMillis = 200),
    label = "nav_bg_top_anim"
  ).value
  val animatedBottomBg = if (isLiteMode) targetBottomBg else animateColorAsState(
    targetValue = targetBottomBg,
    animationSpec = tween(durationMillis = 200),
    label = "nav_bg_bottom_anim"
  ).value
  val animatedBorder = if (isLiteMode) targetBorder else animateColorAsState(
    targetValue = targetBorder,
    animationSpec = tween(durationMillis = 200),
    label = "nav_border_anim"
  ).value
  val iconTint = if (isLiteMode) targetIconTint else animateColorAsState(
    targetValue = targetIconTint,
    animationSpec = tween(durationMillis = 200),
    label = "nav_tint_anim"
  ).value
  val labelTint = if (isLiteMode) targetLabelTint else animateColorAsState(
    targetValue = targetLabelTint,
    animationSpec = tween(durationMillis = 200),
    label = "nav_label_tint_anim"
  ).value

  val pillShape = RoundedCornerShape(if (compact) 12.dp else 15.dp)

  Box(
    modifier = Modifier
      .size(width = 62.dp, height = itemHeight)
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
          .size(width = 3.dp, height = if (compact) 20.dp else 24.dp)
          .background(activeColor, RoundedCornerShape(1.5.dp))
      )
    }

    // Optional high-contrast top-right status badge (e.g., Reverse Mute "R" or Sleep Timer "15m")
    if (badgeText != null) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(top = if (compact) 2.dp else 4.dp, end = 4.dp)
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
      modifier = Modifier.padding(top = 1.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = iconTint,
        modifier = Modifier.size(iconSize)
      )
      Spacer(modifier = Modifier.height(if (compact) 2.dp else 3.dp))
      Text(
        text = label,
        fontSize = if (compact) 9.5.sp else 10.sp,
        lineHeight = if (compact) 10.5.sp else 11.5.sp,
        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
        color = labelTint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
      )
    }
  }
}
