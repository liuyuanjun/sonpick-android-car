package com.liuyuanjun.sonpick.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.LocalCarTheme
import com.liuyuanjun.sonpick.util.CarStrings
import java.util.Locale

/**
 * Display modes inspired by mature automotive music systems (NIO, Tesla, Li Auto, NetEase Car Edition).
 */
enum class DiscDisplayMode(
  @StringRes val labelRes: Int,
  private val fallbackLabel: String
) {
  VINYL(R.string.disc_mode_vinyl, "Vinyl"),
  POSTER(R.string.disc_mode_poster, "Poster");

  val label: String
    get() = CarStrings.get(labelRes, fallbackLabel)
}

private enum class SwipeDragCue(
  @StringRes val textRes: Int,
  val isCommitReady: Boolean,
  val isNextDirection: Boolean
) {
  RELEASE_NEXT(R.string.disc_release_next, true, true),
  RELEASE_PREV(R.string.disc_release_prev, true, false),
  SWIPE_LEFT_NEXT(R.string.disc_swipe_left_next, false, true),
  SWIPE_RIGHT_PREV(R.string.disc_swipe_right_prev, false, false)
}

/**
 * Authentic Automotive Vinyl Player Visualizer.
 *
 * True Physical Vinyl Optical Model:
 * 1. Pure Obsidian PVC Base: Authentic uniform dark charcoal acrylic, eliminating any chalky/white-ring artifacts ("water scale").
 * 2. Subtle Micro-Grooves: Delicate tonal variations in deep slate and shadow valleys that reflect light naturally.
 * 3. Dynamic Anisotropic Sheen: Two realistic fan-shaped specular reflections that sweep over the disc as it spins.
 * 4. 0.618 Golden Ratio Album Label: Expansive center cover art framed by CNC aluminum spindle clamp.
 */
@Composable
fun VinylDiscView(
  mediaItem: MediaItem,
  isPlaying: Boolean,
  isLiteMode: Boolean = false,
  onSwipeNext: () -> Unit = {},
  onSwipePrevious: () -> Unit = {},
  onDoubleTapPlayPause: () -> Unit = {},
  modifier: Modifier = Modifier,
  previousMedia: MediaItem? = null,
  nextMedia: MediaItem? = null
) {
  val carTheme = LocalCarTheme.current
  val themePrimary = carTheme.primary
  val density = LocalDensity.current
  val swipeThresholdPx = with(density) { 56.dp.toPx() }
  val latestOnSwipeNext by rememberUpdatedState(onSwipeNext)
  val latestOnSwipePrevious by rememberUpdatedState(onSwipePrevious)
  val latestOnDoubleTapPlayPause by rememberUpdatedState(onDoubleTapPlayPause)
  val latestIsPlaying by rememberUpdatedState(isPlaying)
  val latestPreviousMedia by rememberUpdatedState(previousMedia)
  val latestNextMedia by rememberUpdatedState(nextMedia)

  // Display mode state (persists across recompositions)
  var displayMode by rememberSaveable { mutableStateOf(DiscDisplayMode.VINYL) }
  var pendingSingleTapJob by remember { mutableStateOf<Job?>(null) }
  var gestureFeedbackText by remember { mutableStateOf<String?>(null) }

  val displayTitle = if (mediaItem.id.isBlank()) stringResource(R.string.standby_title) else mediaItem.title
  val displayArtist = if (mediaItem.id.isBlank()) stringResource(R.string.standby_artist) else mediaItem.artist
  val displayAlbum = if (mediaItem.id.isBlank()) stringResource(R.string.standby_audio_specs) else mediaItem.album

  LaunchedEffect(gestureFeedbackText) {
    if (gestureFeedbackText != null) {
      delay(900L)
      gestureFeedbackText = null
    }
  }

  // Smooth continuous rotation via InfiniteTransition (test-clock friendly) + non-snapshot holder to freeze on pause.
  // Read animation State strictly inside graphicsLayer{} so spinning never triggers 60fps recomposition of VinylDiscView.
  // In Legacy/Lite Performance Mode, vinyl mode is completely removed (always square poster) to avoid static frozen discs
  // and skip creating the concentric groove Canvas entirely.
  val effectiveDisplayMode = if (isLiteMode) DiscDisplayMode.POSTER else displayMode
  val spinState = remember { VinylSpinState() }
  val shouldSpin = !isLiteMode && isPlaying && effectiveDisplayMode == DiscDisplayMode.VINYL

  if (spinState.wasSpinning && !shouldSpin) {
    spinState.baseAngle = (spinState.baseAngle + spinState.lastDelta) % 360f
    spinState.lastDelta = 0f
  }
  spinState.wasSpinning = shouldSpin

  val spinDeltaState: androidx.compose.runtime.State<Float>? = if (shouldSpin) {
    val infiniteTransition = rememberInfiniteTransition(label = "vinyl_spin_infinite")
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 14000, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "spin_angle_degrees"
    )
  } else {
    null
  }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 8.dp, vertical = 2.dp)
      .testTag("vinyl_disc_view"),
    contentAlignment = Alignment.Center
  ) {
    val stageSize = minOf(maxWidth - 4.dp, maxHeight - 62.dp).coerceIn(148.dp, 344.dp)
    val scale = stageSize / 290.dp
    val vinylBodySize = stageSize * (VINYL_BODY_RATIO)
    val vinylArtSize = stageSize * (VINYL_ART_RATIO)
    val spindleSize = stageSize * (26f / 290f)
    val spindleHoleSize = stageSize * (10f / 290f)
    val posterGlowSize = stageSize * (282f / 290f)
    val posterCardSize = stageSize * (268f / 290f)

    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      // Stage Area: Big Immersive Vinyl Disc / Square Poster + Top-Right Floating Source Pill
      val stageShape = if (effectiveDisplayMode == DiscDisplayMode.VINYL) CircleShape else RoundedCornerShape(20.dp)
      val swipeScope = rememberCoroutineScope()
      val dragOffsetX = remember { Animatable(0f) }
      val maxDragPx = with(density) { (stageSize * 0.48f).toPx().coerceAtLeast(88f) }
      val flyOutPx = with(density) { (stageSize * 0.56f).toPx().coerceAtLeast(110f) }
      var dragDirectionCue by remember { mutableStateOf<SwipeDragCue?>(null) }

      val pausedText = stringResource(R.string.disc_paused)
      val resumeText = stringResource(R.string.disc_resume_play)
      val defaultNextText = stringResource(R.string.disc_next_track)
      val defaultPrevText = stringResource(R.string.disc_prev_track)
      val nextCoverModel = remember(nextMedia?.coverUrl) { resolveCoilCoverModel(nextMedia?.coverUrl) }
      val prevCoverModel = remember(previousMedia?.coverUrl) { resolveCoilCoverModel(previousMedia?.coverUrl) }

      LaunchedEffect(mediaItem.id) {
        if (dragOffsetX.value != 0f) {
          dragOffsetX.snapTo(0f)
        }
      }

      Box(
        modifier = Modifier.size(stageSize),
        contentAlignment = Alignment.Center
      ) {
        // Preloaded incoming track cover peeking smoothly underneath while dragging
        val currentDrag = dragOffsetX.value
        val incomingTrack = when {
          currentDrag < -4f -> nextMedia
          currentDrag > 4f -> previousMedia
          else -> null
        }
        val incomingModel = when {
          currentDrag < -4f -> nextCoverModel
          currentDrag > 4f -> prevCoverModel
          else -> null
        }
        if (incomingTrack != null && incomingTrack.id != mediaItem.id) {
          val revealRatio = (kotlin.math.abs(currentDrag) / maxDragPx).coerceIn(0f, 1f)
          val previewSize = if (effectiveDisplayMode == DiscDisplayMode.VINYL) vinylBodySize else posterCardSize
          val previewShape = if (effectiveDisplayMode == DiscDisplayMode.VINYL) CircleShape else RoundedCornerShape(16.dp)
          val previewContext = LocalContext.current
          Box(
            modifier = Modifier
              .size(previewSize)
              .graphicsLayer {
                val scaleVal = if (isLiteMode) 1f else (0.90f + revealRatio * 0.10f)
                scaleX = scaleVal
                scaleY = scaleVal
                alpha = (0.45f + revealRatio * 0.55f).coerceIn(0.45f, 1f)
              }
              .clip(previewShape)
              .background(Color(0xFF161B24))
              .border(1.dp, themePrimary.copy(alpha = 0.35f), previewShape),
            contentAlignment = Alignment.Center
          ) {
            if (incomingModel != null) {
              val previewRequest = remember(previewContext, incomingModel) {
                ImageRequest.Builder(previewContext)
                  .data(incomingModel)
                  .crossfade(false)
                  .build()
              }
              AsyncImage(
                model = previewRequest,
                contentDescription = incomingTrack.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
              )
            } else {
              Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(36.dp)
              )
            }
          }
        }

        // Entire record/poster area supports single tap (toggle Vinyl/Poster),
        // double tap (blind-operation Play/Pause), and tactile follow-finger horizontal swipe (Previous/Next track)
        Box(
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              val offset = dragOffsetX.value
              val dragRatio = (kotlin.math.abs(offset) / maxDragPx).coerceIn(0f, 1f)
              translationX = offset
              rotationZ = if (isLiteMode) 0f else (offset / 28f).coerceIn(-10f, 10f)
              val scaleFactor = if (isLiteMode) 1f else (1f - dragRatio * 0.045f)
              scaleX = scaleFactor
              scaleY = scaleFactor
              alpha = (1f - dragRatio * 0.28f).coerceIn(0.65f, 1f)
            }
            .clip(stageShape)
            .pointerInput(swipeThresholdPx, isLiteMode, maxDragPx, flyOutPx) {
              var accumulatedDragX = 0f
              var triggeredInLiteMode = false
              detectHorizontalDragGestures(
                onDragStart = {
                  pendingSingleTapJob?.cancel()
                  pendingSingleTapJob = null
                  accumulatedDragX = 0f
                  triggeredInLiteMode = false
                  dragDirectionCue = null
                  swipeScope.launch { dragOffsetX.stop() }
                },
                onDragCancel = {
                  accumulatedDragX = 0f
                  triggeredInLiteMode = false
                  dragDirectionCue = null
                  swipeScope.launch {
                    if (isLiteMode) {
                      dragOffsetX.snapTo(0f)
                    } else {
                      dragOffsetX.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                          dampingRatio = Spring.DampingRatioMediumBouncy,
                          stiffness = Spring.StiffnessMedium
                        )
                      )
                    }
                  }
                },
                onDragEnd = {
                  val finalOffset = accumulatedDragX
                  accumulatedDragX = 0f
                  dragDirectionCue = null
                  if (isLiteMode) {
                    swipeScope.launch { dragOffsetX.snapTo(0f) }
                    return@detectHorizontalDragGestures
                  }
                  when {
                    finalOffset <= -swipeThresholdPx -> {
                      val targetTitle = latestNextMedia?.title?.takeIf { it.isNotBlank() }
                      swipeScope.launch {
                        dragOffsetX.animateTo(
                          targetValue = -flyOutPx,
                          animationSpec = tween(durationMillis = 125)
                        )
                        latestOnSwipeNext()
                        gestureFeedbackText = targetTitle ?: defaultNextText
                        dragOffsetX.snapTo(0f)
                      }
                    }

                    finalOffset >= swipeThresholdPx -> {
                      val targetTitle = latestPreviousMedia?.title?.takeIf { it.isNotBlank() }
                      swipeScope.launch {
                        dragOffsetX.animateTo(
                          targetValue = flyOutPx,
                          animationSpec = tween(durationMillis = 125)
                        )
                        latestOnSwipePrevious()
                        gestureFeedbackText = targetTitle ?: defaultPrevText
                        dragOffsetX.snapTo(0f)
                      }
                    }

                    else -> {
                      swipeScope.launch {
                        dragOffsetX.animateTo(
                          targetValue = 0f,
                          animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                          )
                        )
                      }
                    }
                  }
                },
                onHorizontalDrag = { _, dragAmount ->
                  accumulatedDragX += dragAmount
                  if (isLiteMode) {
                    val clamped = (accumulatedDragX * 0.55f).coerceIn(-maxDragPx * 0.5f, maxDragPx * 0.5f)
                    swipeScope.launch { dragOffsetX.snapTo(clamped) }
                    if (!triggeredInLiteMode) {
                      if (accumulatedDragX <= -swipeThresholdPx) {
                        triggeredInLiteMode = true
                        val targetTitle = latestNextMedia?.title?.takeIf { it.isNotBlank() }
                        latestOnSwipeNext()
                        gestureFeedbackText = targetTitle ?: defaultNextText
                      } else if (accumulatedDragX >= swipeThresholdPx) {
                        triggeredInLiteMode = true
                        val targetTitle = latestPreviousMedia?.title?.takeIf { it.isNotBlank() }
                        latestOnSwipePrevious()
                        gestureFeedbackText = targetTitle ?: defaultPrevText
                      }
                    }
                  } else {
                    val dampedOffset = accumulatedDragX.coerceIn(-maxDragPx, maxDragPx)
                    swipeScope.launch { dragOffsetX.snapTo(dampedOffset) }
                    dragDirectionCue = when {
                      accumulatedDragX <= -swipeThresholdPx -> SwipeDragCue.RELEASE_NEXT
                      accumulatedDragX >= swipeThresholdPx -> SwipeDragCue.RELEASE_PREV
                      accumulatedDragX <= -swipeThresholdPx * 0.35f -> SwipeDragCue.SWIPE_LEFT_NEXT
                      accumulatedDragX >= swipeThresholdPx * 0.35f -> SwipeDragCue.SWIPE_RIGHT_PREV
                      else -> null
                    }
                  }
                }
              )
            }
            .clickable(
              onClick = {
                if (pendingSingleTapJob?.isActive == true) {
                  // Confirmed double-tap: cancel pending single-tap flip and only toggle Play/Pause
                  pendingSingleTapJob?.cancel()
                  pendingSingleTapJob = null
                  val nextFeedback = if (latestIsPlaying) pausedText else resumeText
                  latestOnDoubleTapPlayPause()
                  gestureFeedbackText = nextFeedback
                } else {
                  // Wait briefly to confirm it is not a double-tap before toggling Vinyl/Poster (disabled in Lite Mode)
                  pendingSingleTapJob = swipeScope.launch {
                    delay(DOUBLE_TAP_CONFIRM_WINDOW_MS)
                    if (!isLiteMode) {
                      displayMode = if (displayMode == DiscDisplayMode.VINYL) DiscDisplayMode.POSTER else DiscDisplayMode.VINYL
                    }
                    pendingSingleTapJob = null
                  }
                }
              }
            )
            .testTag("vinyl_disc_clickable_area"),
          contentAlignment = Alignment.Center
        ) {
        Crossfade(
          targetState = effectiveDisplayMode,
          animationSpec = tween(durationMillis = if (isLiteMode) 0 else 350),
          label = "cover_mode_crossfade"
        ) { mode ->
          when (mode) {
            DiscDisplayMode.VINYL -> {
              // ==================== MODE 1: PURE AUTHENTIC OBSIDIAN VINYL ====================
              Box(
                modifier = Modifier.size(stageSize),
                contentAlignment = Alignment.Center
              ) {
                // 1. Soft Ambient Cabin Halo (Subtle backlight separating disc from background)
                Box(
                  modifier = Modifier
                    .size(stageSize * (288f / 290f))
                    .clip(CircleShape)
                    .background(
                      Brush.radialGradient(
                        colors = listOf(
                          themePrimary.copy(alpha = 0.22f),
                          themePrimary.copy(alpha = 0.05f),
                          Color.Transparent
                        ),
                        radius = 360f * scale
                      )
                    )
                )

                // 2. Main Vinyl Disc Body (Pure Obsidian PVC Acrylic)
                Box(
                  modifier = Modifier
                    .size(vinylBodySize)
                    .graphicsLayer {
                      val delta = spinDeltaState?.value ?: 0f
                      if (spinDeltaState != null) {
                        spinState.lastDelta = delta
                      }
                      rotationZ = (spinState.baseAngle + delta) % 360f
                    }
                    .then(if (!isLiteMode) Modifier.shadow(elevation = 20.dp, shape = CircleShape) else Modifier)
                    .clip(CircleShape)
                    .background(
                      Brush.radialGradient(
                        colors = listOf(
                          Color(0xFF131720),
                          Color(0xFF19202C),
                          Color(0xFF0F121A)
                        ),
                        radius = 350f * scale
                      )
                    )
                    .border(1.6.dp, Color(0xFF2E394A), CircleShape)
                    .border(0.6.dp, themePrimary.copy(alpha = 0.35f), CircleShape),
                  contentAlignment = Alignment.Center
                ) {
                  // 3. Physical Vinyl Grooves & Directional Anisotropic Glare
                  Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseRadius = size.width / 2f

                    drawCircle(
                      color = Color(0xFF38465C).copy(alpha = 0.55f),
                      radius = baseRadius * 0.965f,
                      center = center,
                      style = Stroke(width = 1.0f)
                    )
                    drawCircle(
                      color = Color(0xFF080B10),
                      radius = baseRadius * 0.952f,
                      center = center,
                      style = Stroke(width = 1.1f)
                    )

                    OUTER_BAND_GROOVES.forEach { ratio ->
                      drawCircle(
                        color = Color.White.copy(alpha = 0.055f),
                        radius = baseRadius * ratio,
                        center = center,
                        style = Stroke(width = 0.9f)
                      )
                      drawCircle(
                        color = Color(0xFF090C12),
                        radius = baseRadius * (ratio - 0.010f),
                        center = center,
                        style = Stroke(width = 0.9f)
                      )
                    }

                    drawCircle(
                      color = Color(0xFF080B11),
                      radius = baseRadius * 0.878f,
                      center = center,
                      style = Stroke(width = 1.8f)
                    )

                    INNER_BAND_GROOVES.forEach { ratio ->
                      drawCircle(
                        color = Color.White.copy(alpha = 0.055f),
                        radius = baseRadius * ratio,
                        center = center,
                        style = Stroke(width = 0.85f)
                      )
                      drawCircle(
                        color = Color(0xFF090C12),
                        radius = baseRadius * (ratio - 0.008f),
                        center = center,
                        style = Stroke(width = 0.85f)
                      )
                    }

                    drawCircle(
                      color = Color(0xFF38455A).copy(alpha = 0.55f),
                      radius = baseRadius * 0.816f,
                      center = center,
                      style = Stroke(width = 1.2f)
                    )

                    drawCircle(
                      brush = Brush.sweepGradient(
                        0.00f to Color.Transparent,
                        0.08f to Color(0xFFCBD5E1).copy(alpha = 0.05f),
                        0.13f to Color.White.copy(alpha = 0.24f),
                        0.17f to themePrimary.copy(alpha = 0.16f),
                        0.21f to Color(0xFFCBD5E1).copy(alpha = 0.05f),
                        0.27f to Color.Transparent,
                        0.50f to Color.Transparent,
                        0.58f to Color(0xFFCBD5E1).copy(alpha = 0.05f),
                        0.63f to Color.White.copy(alpha = 0.24f),
                        0.67f to themePrimary.copy(alpha = 0.16f),
                        0.71f to Color(0xFFCBD5E1).copy(alpha = 0.05f),
                        0.77f to Color.Transparent,
                        1.00f to Color.Transparent
                      ),
                      radius = baseRadius * 0.98f,
                      center = center
                    )
                  }

                  // 5. Center Vinyl Album Artwork & Label
                  val coverModel = remember(mediaItem.coverUrl) {
                    resolveCoilCoverModel(mediaItem.coverUrl)
                  }
                  var coverLoaded by remember(mediaItem.coverUrl) { mutableStateOf(false) }

                  Box(
                    modifier = Modifier
                      .size(vinylArtSize)
                      .clip(CircleShape)
                      .background(
                        if (coverModel != null) {
                          Brush.linearGradient(listOf(Color(0xFF151A24), Color(0xFF1E2532)))
                        } else {
                          Brush.linearGradient(
                            colors = listOf(
                              Color(mediaItem.gradientStart),
                              Color(mediaItem.gradientEnd)
                            )
                          )
                        }
                      )
                      .border(0.6.dp, Color(0xFF263242).copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                  ) {

                    if (!coverLoaded && coverModel == null) {
                      Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                          .fillMaxSize()
                          .padding(horizontal = 8.dp)
                      ) {
                        if (scale >= 0.72f) {
                          Text(
                            text = "★ HI-RES MASTER ★",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = CarAmber,
                            letterSpacing = 1.sp
                          )
                          Spacer(modifier = Modifier.height(4.dp))
                        }

                        Icon(
                          imageVector = Icons.Default.MusicNote,
                          contentDescription = null,
                          tint = Color.White,
                          modifier = Modifier.size((28 * scale).dp.coerceAtLeast(18.dp))
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                          text = displayTitle.take(12),
                          fontSize = (13f * scale.coerceAtLeast(0.8f)).sp,
                          fontWeight = FontWeight.Bold,
                          color = Color.White,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                          text = displayArtist.take(14),
                          fontSize = (11f * scale.coerceAtLeast(0.8f)).sp,
                          color = Color.White.copy(alpha = 0.85f),
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }
                    }

                    if (coverModel != null) {
                      val context = LocalContext.current
                      val coverRequest = remember(context, coverModel, isLiteMode) {
                        ImageRequest.Builder(context)
                          .data(coverModel)
                          .size(if (isLiteMode) 512 else 768)
                          .crossfade(!isLiteMode)
                          .allowRgb565(isLiteMode)
                          .build()
                      }
                      AsyncImage(
                        model = coverRequest,
                        contentDescription = stringResource(R.string.disc_cover_cd, displayTitle),
                        contentScale = ContentScale.Crop,
                        onSuccess = { coverLoaded = true },
                        onError = { coverLoaded = false },
                        modifier = Modifier
                          .fillMaxSize()
                          .clip(CircleShape)
                      )
                    }

                    // Center CNC-Machined Aluminum Spindle Clamp
                    Box(
                      modifier = Modifier
                        .size(spindleSize)
                        .clip(CircleShape)
                        .background(
                          Brush.radialGradient(
                            colors = listOf(
                              Color(0xFFE2E8F0),
                              Color(0xFF64748B),
                              Color(0xFF334155)
                            )
                          )
                        )
                        .border(1.5.dp, Color(0xFF94A3B8), CircleShape),
                      contentAlignment = Alignment.Center
                    ) {
                      Box(
                        modifier = Modifier
                          .size(spindleHoleSize)
                          .background(Color(0xFF0F172A), CircleShape)
                          .border(1.dp, Color(0xFFCBD5E1), CircleShape)
                      )
                    }
                  }
                }
              }
            }

            DiscDisplayMode.POSTER -> {
              // ==================== MODE 2: MODERN SQUARE HI-RES ALBUM POSTER CARD ====================
              Box(
                modifier = Modifier.size(stageSize),
                contentAlignment = Alignment.Center
              ) {
                // Ambient Backlight Glow (skipped in Lite Mode to save radial gradient overdraw)
                if (!isLiteMode) {
                  Box(
                    modifier = Modifier
                      .size(posterGlowSize)
                      .background(
                        Brush.radialGradient(
                          colors = listOf(
                            Color(mediaItem.gradientStart).copy(alpha = 0.45f),
                            themePrimary.copy(alpha = 0.20f),
                            Color.Transparent
                          ),
                          radius = 340f * scale
                        ),
                        RoundedCornerShape(20.dp)
                      )
                  )
                }

                val posterCoverModel = remember(mediaItem.coverUrl) {
                  resolveCoilCoverModel(mediaItem.coverUrl)
                }
                var posterCoverLoaded by remember(mediaItem.coverUrl) { mutableStateOf(false) }

                // Main Square Poster Card (Rounded Square, NO Circle Clip)
                Box(
                  modifier = Modifier
                    .size(posterCardSize)
                    .then(if (!isLiteMode) Modifier.shadow(elevation = 20.dp, shape = RoundedCornerShape(16.dp)) else Modifier)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                      if (posterCoverModel != null) {
                        Brush.linearGradient(listOf(Color(0xFF151A24), Color(0xFF1E2532)))
                      } else {
                        Brush.linearGradient(
                          colors = listOf(
                            Color(mediaItem.gradientStart),
                            Color(mediaItem.gradientEnd)
                          )
                        )
                      }
                    )
                    .border(1.2.dp, CarBorder, RoundedCornerShape(16.dp))
                    .border(0.8.dp, themePrimary.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .testTag("poster_album_card"),
                  contentAlignment = Alignment.Center
                ) {
                  if (!posterCoverLoaded && posterCoverModel == null) {
                    Column(
                      modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                      verticalArrangement = Arrangement.SpaceBetween,
                      horizontalAlignment = Alignment.Start
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Box(
                          modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                          Text(
                            text = "LOSSLESS",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CarAmber,
                            letterSpacing = 1.sp
                          )
                        }

                        Icon(
                          imageVector = Icons.Default.GraphicEq,
                          contentDescription = null,
                          tint = Color.White.copy(alpha = 0.85f),
                          modifier = Modifier.size(18.dp)
                        )
                      }

                      Column {
                        Icon(
                          imageVector = Icons.Default.MusicNote,
                          contentDescription = null,
                          tint = Color.White,
                          modifier = Modifier.size((36 * scale).dp.coerceAtLeast(24.dp))
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                          text = displayTitle,
                          fontSize = 15.sp,
                          fontWeight = FontWeight.Bold,
                          color = Color.White,
                          maxLines = 2,
                          overflow = TextOverflow.Ellipsis
                        )

                        Text(
                          text = displayArtist,
                          fontSize = 12.sp,
                          color = Color.White.copy(alpha = 0.85f),
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }

                      Text(
                        text = displayAlbum,
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                  }

                  if (posterCoverModel != null) {
                    val context = LocalContext.current
                    val posterRequest = remember(context, posterCoverModel, isLiteMode) {
                      ImageRequest.Builder(context)
                        .data(posterCoverModel)
                        .size(if (isLiteMode) 512 else 768)
                        .allowRgb565(isLiteMode)
                        .crossfade(!isLiteMode)
                        .build()
                    }
                    AsyncImage(
                      model = posterRequest,
                      contentDescription = stringResource(R.string.disc_cover_cd, displayTitle),
                      contentScale = ContentScale.Crop,
                      onSuccess = { posterCoverLoaded = true },
                      onError = { posterCoverLoaded = false },
                      modifier = Modifier.fillMaxSize()
                    )
                  }
                }
              }
            }
          }
        }
        }

        // Transient Blind-Operation & Follow-Finger Swipe Feedback Pill (with preloaded track title)
        val activeOverlayCue = dragDirectionCue?.let { cue ->
          val baseLabel = stringResource(cue.textRes)
          val incomingTitle = (if (cue.isNextDirection) nextMedia else previousMedia)
            ?.title
            ?.takeIf { it.isNotBlank() && it != mediaItem.title }
          if (incomingTitle != null) "$baseLabel · $incomingTitle" else baseLabel
        } ?: gestureFeedbackText
        val isSwipeCommitReady = dragDirectionCue?.isCommitReady == true
        var retainedOverlayCue by remember { mutableStateOf("") }
        var retainedCommitReady by remember { mutableStateOf(false) }
        if (activeOverlayCue != null) {
          retainedOverlayCue = activeOverlayCue
          retainedCommitReady = isSwipeCommitReady
        }
        androidx.compose.animation.AnimatedVisibility(
          visible = activeOverlayCue != null,
          enter = if (isLiteMode) {
            fadeIn(tween(90))
          } else {
            fadeIn(tween(110, easing = FastOutSlowInEasing)) +
              scaleIn(initialScale = 0.88f, animationSpec = tween(150, easing = FastOutSlowInEasing))
          },
          exit = if (isLiteMode) {
            fadeOut(tween(160))
          } else {
            fadeOut(tween(180, easing = FastOutSlowInEasing)) +
              scaleOut(targetScale = 0.94f, animationSpec = tween(180, easing = FastOutSlowInEasing))
          },
          modifier = Modifier
            .align(Alignment.Center)
            .padding(horizontal = 10.dp)
        ) {
          val label = retainedOverlayCue
          val commitStyle = retainedCommitReady
          Box(
            modifier = Modifier
              .background(
                if (commitStyle) themePrimary.copy(alpha = 0.90f)
                else Color.Black.copy(alpha = 0.78f),
                RoundedCornerShape(14.dp)
              )
              .border(
                width = if (commitStyle) 1.4.dp else 1.dp,
                color = if (commitStyle) Color.White.copy(alpha = 0.8f) else themePrimary.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp)
              )
              .padding(horizontal = 14.dp, vertical = 8.dp)
              .testTag("vinyl_gesture_feedback")
          ) {
            Text(
              text = label,
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold,
              color = if (commitStyle) Color(0xFF06101C) else Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              softWrap = false
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Track Title (High-contrast, Large Automotive Typography)
      Text(
        text = displayTitle,
        fontSize = if (scale < 0.78f) 16.sp else 20.sp,
        fontWeight = FontWeight.Bold,
        color = CarTextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .fillMaxWidth(0.94f)
          .testTag("track_title_text")
      )

      Spacer(modifier = Modifier.height(4.dp))

      // Artist • Album + Inline Source Tag (leaves vinyl/poster artwork 100% unobstructed)
      Row(
        modifier = Modifier.fillMaxWidth(0.94f),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "$displayArtist • $displayAlbum",
          fontSize = 13.sp,
          color = CarTextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center,
          modifier = Modifier
            .weight(1f, fill = false)
            .testTag("track_artist_album_text")
        )

        if (mediaItem.id.isNotBlank()) {
          val sourceTint = when (mediaItem.source) {
            MediaSource.WEBDAV -> themePrimary
            MediaSource.U_DISK -> CarAmber
            MediaSource.LOCAL -> CarTextSecondary
          }
          val sourceShortLabel = stringResource(mediaItem.source.shortLabelRes)
          Spacer(modifier = Modifier.width(6.dp))
          Box(
            modifier = Modifier
              .background(sourceTint.copy(alpha = 0.14f), RoundedCornerShape(5.dp))
              .border(0.7.dp, sourceTint.copy(alpha = 0.40f), RoundedCornerShape(5.dp))
              .padding(horizontal = 6.dp, vertical = 2.dp)
              .testTag("vinyl_source_badge")
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = when (mediaItem.source) {
                  MediaSource.WEBDAV -> Icons.Default.Cloud
                  MediaSource.U_DISK -> Icons.Default.Usb
                  MediaSource.LOCAL -> Icons.Default.Folder
                },
                contentDescription = stringResource(mediaItem.source.labelRes),
                tint = sourceTint,
                modifier = Modifier.size(10.5.dp)
              )
              Spacer(modifier = Modifier.width(3.dp))
              Text(
                text = sourceShortLabel,
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = sourceTint,
                maxLines = 1,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
              )
            }
          }
        }
      }
    }
  }
}

internal fun formatCompactAudioBadge(mediaItem: MediaItem): String? {
  if (mediaItem.id.isBlank()) return null
  val rawFormat = mediaItem.format.trim().uppercase(Locale.US)
  if (rawFormat.isBlank() || rawFormat == "待机" || rawFormat == "IDLE") return null

  val sizeBytes = when {
    mediaItem.cachedFileSizeBytes > 0L -> mediaItem.cachedFileSizeBytes
    mediaItem.contentLength > 0L -> mediaItem.contentLength
    else -> 0L
  }
  if (sizeBytes > 0L && mediaItem.durationSec > 0) {
    val kbps = ((sizeBytes * 8L) / mediaItem.durationSec / 1000L).toInt()
    if (kbps in 32..9999) {
      return "$rawFormat · ${kbps}k"
    }
  }
  return rawFormat
}

internal fun isLosslessAudioFormat(format: String): Boolean {
  return when (format.trim().uppercase(Locale.US)) {
    "FLAC", "WAV", "DSD", "DSF", "DFF", "APE", "ALAC", "AIFF", "PCM" -> true
    else -> false
  }
}

private class VinylSpinState(
  var baseAngle: Float = 0f,
  var lastDelta: Float = 0f,
  var wasSpinning: Boolean = false
)

internal const val VINYL_BODY_RATIO = 280f / 290f
internal const val VINYL_ART_RATIO = 226f / 290f
private const val DOUBLE_TAP_CONFIRM_WINDOW_MS = 250L

private val OUTER_BAND_GROOVES = floatArrayOf(0.942f, 0.920f, 0.898f)
private val INNER_BAND_GROOVES = floatArrayOf(0.858f, 0.838f)

fun resolveCoilCoverModel(coverUrl: String?): Any? {
  val trimmed = coverUrl?.trim()
  if (trimmed.isNullOrBlank()) return null
  return when {
    trimmed.startsWith("/") -> java.io.File(trimmed)
    trimmed.startsWith("file://", ignoreCase = true) -> java.io.File(trimmed.removePrefix("file://"))
    else -> trimmed
  }
}
