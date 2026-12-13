package com.liuyuanjun.sonpick.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Folder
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.LyricFontSize
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.ui.theme.CoverBackdropPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class CoverSwipeCue(
  @StringRes val textRes: Int,
  val isCommitReady: Boolean
) {
  RELEASE_NEXT(R.string.disc_release_next, true),
  RELEASE_PREV(R.string.disc_release_prev, true),
  SWIPE_LEFT_NEXT(R.string.disc_swipe_left_next, false),
  SWIPE_RIGHT_PREV(R.string.disc_swipe_right_prev, false)
}

/**
 * Immersive "Cover Ambience" playback stage:
 * - Landscape (1024x600 car head unit / tablet): Large rounded-square album artwork on the left
 *   with tactile blind-operation swipe/double-tap gestures + editorial title & high-contrast
 *   left-aligned synced lyrics on the right, floating seamlessly over the diffused cover backdrop.
 * - Portrait (phone / vertical head unit): Full-bleed edge-to-edge top artwork melting smoothly
 *   into the cover-extracted bottom backdrop via multi-stop vertical feathering, followed by
 *   bold metadata and synced lyrics.
 */
@Composable
fun CoverAmbienceStage(
  mediaItem: MediaItem,
  backdrop: CoverBackdropPalette,
  isWideLayout: Boolean,
  isPlaying: Boolean,
  currentPositionSec: Float = 0f,
  lyricOffsetMs: Long,
  lyricFontSize: LyricFontSize,
  isLiteMode: Boolean,
  onSeekTo: (Float) -> Unit,
  onAdjustLyricOffset: (Long) -> Unit,
  onResetLyricOffset: () -> Unit,
  onCycleLyricFontSize: () -> Unit,
  onSwipeNext: () -> Unit,
  onSwipePrevious: () -> Unit,
  onDoubleTapPlayPause: () -> Unit,
  modifier: Modifier = Modifier,
  lyricContent: (@Composable () -> Unit)? = null
) {
  if (isWideLayout) {
    LandscapeCoverAmbienceStage(
      mediaItem = mediaItem,
      backdrop = backdrop,
      isPlaying = isPlaying,
      currentPositionSec = currentPositionSec,
      lyricOffsetMs = lyricOffsetMs,
      lyricFontSize = lyricFontSize,
      isLiteMode = isLiteMode,
      onSeekTo = onSeekTo,
      onAdjustLyricOffset = onAdjustLyricOffset,
      onResetLyricOffset = onResetLyricOffset,
      onCycleLyricFontSize = onCycleLyricFontSize,
      onSwipeNext = onSwipeNext,
      onSwipePrevious = onSwipePrevious,
      onDoubleTapPlayPause = onDoubleTapPlayPause,
      lyricContent = lyricContent,
      modifier = modifier
    )
  } else {
    PortraitCoverAmbienceStage(
      mediaItem = mediaItem,
      backdrop = backdrop,
      isPlaying = isPlaying,
      currentPositionSec = currentPositionSec,
      lyricOffsetMs = lyricOffsetMs,
      lyricFontSize = lyricFontSize,
      isLiteMode = isLiteMode,
      onSeekTo = onSeekTo,
      onAdjustLyricOffset = onAdjustLyricOffset,
      onResetLyricOffset = onResetLyricOffset,
      onCycleLyricFontSize = onCycleLyricFontSize,
      onSwipeNext = onSwipeNext,
      onSwipePrevious = onSwipePrevious,
      onDoubleTapPlayPause = onDoubleTapPlayPause,
      lyricContent = lyricContent,
      modifier = modifier
    )
  }
}

@Composable
private fun LandscapeCoverAmbienceStage(
  mediaItem: MediaItem,
  backdrop: CoverBackdropPalette,
  isPlaying: Boolean,
  currentPositionSec: Float,
  lyricOffsetMs: Long,
  lyricFontSize: LyricFontSize,
  isLiteMode: Boolean,
  onSeekTo: (Float) -> Unit,
  onAdjustLyricOffset: (Long) -> Unit,
  onResetLyricOffset: () -> Unit,
  onCycleLyricFontSize: () -> Unit,
  onSwipeNext: () -> Unit,
  onSwipePrevious: () -> Unit,
  onDoubleTapPlayPause: () -> Unit,
  lyricContent: (@Composable () -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val displayTitle = if (mediaItem.id.isBlank()) stringResource(R.string.standby_title) else mediaItem.title
  val displayArtist = if (mediaItem.id.isBlank()) stringResource(R.string.standby_artist) else mediaItem.artist
  val displayAlbum = if (mediaItem.id.isBlank()) stringResource(R.string.standby_audio_specs) else mediaItem.album

  Row(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 18.dp, vertical = 10.dp)
      .testTag("cover_ambience_landscape_stage"),
    verticalAlignment = Alignment.CenterVertically
  ) {
    // Left 42%: Pure rounded-square album art (no spinning vinyl, no waveform overhead)
    BoxWithConstraints(
      modifier = Modifier
        .weight(0.42f)
        .fillMaxHeight()
        .padding(end = 10.dp),
      contentAlignment = Alignment.Center
    ) {
      val artSize = minOf(maxWidth - 12.dp, maxHeight - 16.dp).coerceIn(160.dp, 340.dp)

      InteractiveCoverArtworkSurface(
        mediaItem = mediaItem,
        highlightColor = backdrop.highlightColor,
        isPlaying = isPlaying,
        isLiteMode = isLiteMode,
        onSwipeNext = onSwipeNext,
        onSwipePrevious = onSwipePrevious,
        onDoubleTapPlayPause = onDoubleTapPlayPause,
        modifier = Modifier
          .size(artSize)
          .then(
            if (!isLiteMode) Modifier.shadow(elevation = 18.dp, shape = RoundedCornerShape(18.dp))
            else Modifier
          )
          .clip(RoundedCornerShape(18.dp))
          .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
          .testTag("cover_ambience_artwork_card")
      )
    }

    // Right 58%: Bold editorial track header + left-aligned high-contrast synced lyrics
    Column(
      modifier = Modifier
        .weight(0.58f)
        .fillMaxHeight()
        .padding(start = 12.dp, top = 4.dp, bottom = 2.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp)
      ) {
        Text(
          text = displayTitle,
          fontSize = 24.sp,
          fontWeight = FontWeight.ExtraBold,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag("track_title_text")
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "$displayArtist · $displayAlbum",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.74f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
              .weight(1f, fill = false)
              .testTag("track_artist_album_text")
          )
          if (mediaItem.id.isNotBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            CoverAmbienceSourcePill(
              source = mediaItem.source,
              tint = backdrop.highlightColor
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
      ) {
        if (lyricContent != null) {
          lyricContent()
        } else {
          LyricView(
            lyrics = mediaItem.lyrics,
            currentPositionSec = currentPositionSec,
            isPlaying = isPlaying,
            onSeekTo = onSeekTo,
            lyricOffsetMs = lyricOffsetMs,
            onAdjustOffset = onAdjustLyricOffset,
            onResetOffset = onResetLyricOffset,
            lyricFontSize = lyricFontSize,
            onCycleLyricFontSize = onCycleLyricFontSize,
            isLiteMode = isLiteMode,
            isCoverAmbienceSkin = true,
            coverHighlightColor = backdrop.highlightColor,
            alignStart = true
          )
        }
      }
    }
  }
}

@Composable
private fun PortraitCoverAmbienceStage(
  mediaItem: MediaItem,
  backdrop: CoverBackdropPalette,
  isPlaying: Boolean,
  currentPositionSec: Float,
  lyricOffsetMs: Long,
  lyricFontSize: LyricFontSize,
  isLiteMode: Boolean,
  onSeekTo: (Float) -> Unit,
  onAdjustLyricOffset: (Long) -> Unit,
  onResetLyricOffset: () -> Unit,
  onCycleLyricFontSize: () -> Unit,
  onSwipeNext: () -> Unit,
  onSwipePrevious: () -> Unit,
  onDoubleTapPlayPause: () -> Unit,
  lyricContent: (@Composable () -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val displayTitle = if (mediaItem.id.isBlank()) stringResource(R.string.standby_title) else mediaItem.title
  val displayArtist = if (mediaItem.id.isBlank()) stringResource(R.string.standby_artist) else mediaItem.artist
  val displayAlbum = if (mediaItem.id.isBlank()) stringResource(R.string.standby_audio_specs) else mediaItem.album

  Column(
    modifier = modifier
      .fillMaxSize()
      .testTag("cover_ambience_portrait_stage")
  ) {
    // Top 46%: Edge-to-edge full-bleed cover art seamlessly melting into backdrop.bottomColor
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .weight(0.48f)
    ) {
      InteractiveCoverArtworkSurface(
        mediaItem = mediaItem,
        highlightColor = backdrop.highlightColor,
        isPlaying = isPlaying,
        isLiteMode = isLiteMode,
        onSwipeNext = onSwipeNext,
        onSwipePrevious = onSwipePrevious,
        onDoubleTapPlayPause = onDoubleTapPlayPause,
        modifier = Modifier
          .fillMaxSize()
          .testTag("cover_ambience_artwork_card")
      )

      // Subtle top status-bar scrim so white system status icons stay crisp on bright sky covers
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.statusBars)
          .height(28.dp)
          .align(Alignment.TopCenter)
          .background(
            Brush.verticalGradient(
              colors = listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent)
            )
          )
      )

      // Seamless multi-stop feather melt from cover art into cover-extracted bottom backdrop
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .fillMaxHeight(0.56f)
          .align(Alignment.BottomCenter)
          .background(
            Brush.verticalGradient(
              0.00f to Color.Transparent,
              0.42f to backdrop.bottomColor.copy(alpha = 0.42f),
              0.78f to backdrop.bottomColor.copy(alpha = 0.88f),
              1.00f to backdrop.bottomColor
            )
          )
      )

      // Track Title & Artist resting right inside the feathered transition band (Reference Image 2 style)
      Column(
        modifier = Modifier
          .align(Alignment.BottomStart)
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 6.dp)
      ) {
        Text(
          text = displayTitle,
          fontSize = 22.sp,
          fontWeight = FontWeight.ExtraBold,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag("track_title_text")
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "$displayArtist · $displayAlbum",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.80f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
              .weight(1f, fill = false)
              .testTag("track_artist_album_text")
          )
          if (mediaItem.id.isNotBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            CoverAmbienceSourcePill(
              source = mediaItem.source,
              tint = backdrop.highlightColor
            )
          }
        }
      }
    }

    // Bottom 52%: Clean, spacious synced lyrics floating over the continuous warm/cool backdrop
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .weight(0.52f)
        .padding(horizontal = 6.dp)
    ) {
      if (lyricContent != null) {
        lyricContent()
      } else {
        LyricView(
          lyrics = mediaItem.lyrics,
          currentPositionSec = currentPositionSec,
          isPlaying = isPlaying,
          onSeekTo = onSeekTo,
          lyricOffsetMs = lyricOffsetMs,
          onAdjustOffset = onAdjustLyricOffset,
          onResetOffset = onResetLyricOffset,
          lyricFontSize = lyricFontSize,
          onCycleLyricFontSize = onCycleLyricFontSize,
          isLiteMode = isLiteMode,
          isCoverAmbienceSkin = true,
          coverHighlightColor = backdrop.highlightColor,
          alignStart = true
        )
      }
    }
  }
}

@Composable
private fun InteractiveCoverArtworkSurface(
  mediaItem: MediaItem,
  highlightColor: Color,
  isPlaying: Boolean,
  isLiteMode: Boolean,
  onSwipeNext: () -> Unit,
  onSwipePrevious: () -> Unit,
  onDoubleTapPlayPause: () -> Unit,
  modifier: Modifier = Modifier
) {
  val density = LocalDensity.current
  val swipeThresholdPx = with(density) { 56.dp.toPx() }
  val latestOnSwipeNext by rememberUpdatedState(onSwipeNext)
  val latestOnSwipePrevious by rememberUpdatedState(onSwipePrevious)
  val latestOnDoubleTapPlayPause by rememberUpdatedState(onDoubleTapPlayPause)
  val latestIsPlaying by rememberUpdatedState(isPlaying)

  val displayTitle = if (mediaItem.id.isBlank()) stringResource(R.string.standby_title) else mediaItem.title
  val swipeScope = rememberCoroutineScope()
  val dragOffsetX = remember { Animatable(0f) }
  var dragDirectionCue by remember { mutableStateOf<CoverSwipeCue?>(null) }
  var gestureFeedbackRes by remember { mutableStateOf<Int?>(null) }
  var doubleTapWatchJob by remember { mutableStateOf<Job?>(null) }

  LaunchedEffect(gestureFeedbackRes) {
    if (gestureFeedbackRes != null) {
      delay(900L)
      gestureFeedbackRes = null
    }
  }

  val coverModel = remember(mediaItem.coverUrl) { resolveCoilCoverModel(mediaItem.coverUrl) }
  var coverLoaded by remember(mediaItem.coverUrl) { mutableStateOf(false) }

  Box(
    modifier = modifier
      .background(
        Brush.linearGradient(
          colors = listOf(
            Color(mediaItem.gradientStart),
            Color(mediaItem.gradientEnd)
          )
        )
      )
      .graphicsLayer {
        val offset = dragOffsetX.value
        val dragRatio = (kotlin.math.abs(offset) / 140f).coerceIn(0f, 1f)
        translationX = offset
        alpha = (1f - dragRatio * 0.24f).coerceIn(0.72f, 1f)
      }
      .pointerInput(swipeThresholdPx, isLiteMode) {
        var accumulatedDragX = 0f
        var triggeredInLiteMode = false
        detectHorizontalDragGestures(
          onDragStart = {
            doubleTapWatchJob?.cancel()
            doubleTapWatchJob = null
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
              if (isLiteMode) dragOffsetX.snapTo(0f)
              else dragOffsetX.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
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
                swipeScope.launch {
                  dragOffsetX.animateTo(-120f, tween(110))
                  latestOnSwipeNext()
                  gestureFeedbackRes = R.string.disc_next_track
                  dragOffsetX.snapTo(72f)
                  dragOffsetX.animateTo(0f, spring(0.80f, Spring.StiffnessMediumLow))
                }
              }

              finalOffset >= swipeThresholdPx -> {
                swipeScope.launch {
                  dragOffsetX.animateTo(120f, tween(110))
                  latestOnSwipePrevious()
                  gestureFeedbackRes = R.string.disc_prev_track
                  dragOffsetX.snapTo(-72f)
                  dragOffsetX.animateTo(0f, spring(0.80f, Spring.StiffnessMediumLow))
                }
              }

              else -> {
                swipeScope.launch {
                  dragOffsetX.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                }
              }
            }
          },
          onHorizontalDrag = { _, dragAmount ->
            accumulatedDragX += dragAmount
            if (isLiteMode) {
              val clamped = (accumulatedDragX * 0.45f).coerceIn(-48f, 48f)
              swipeScope.launch { dragOffsetX.snapTo(clamped) }
              if (!triggeredInLiteMode) {
                if (accumulatedDragX <= -swipeThresholdPx) {
                  triggeredInLiteMode = true
                  latestOnSwipeNext()
                  gestureFeedbackRes = R.string.disc_next_track
                } else if (accumulatedDragX >= swipeThresholdPx) {
                  triggeredInLiteMode = true
                  latestOnSwipePrevious()
                  gestureFeedbackRes = R.string.disc_prev_track
                }
              }
            } else {
              val damped = accumulatedDragX.coerceIn(-120f, 120f)
              swipeScope.launch { dragOffsetX.snapTo(damped) }
              dragDirectionCue = when {
                accumulatedDragX <= -swipeThresholdPx -> CoverSwipeCue.RELEASE_NEXT
                accumulatedDragX >= swipeThresholdPx -> CoverSwipeCue.RELEASE_PREV
                accumulatedDragX <= -swipeThresholdPx * 0.35f -> CoverSwipeCue.SWIPE_LEFT_NEXT
                accumulatedDragX >= swipeThresholdPx * 0.35f -> CoverSwipeCue.SWIPE_RIGHT_PREV
                else -> null
              }
            }
          }
        )
      }
      .clickable(
        onClick = {
          if (doubleTapWatchJob?.isActive == true) {
            doubleTapWatchJob?.cancel()
            doubleTapWatchJob = null
            val nextFeedbackRes = if (latestIsPlaying) R.string.disc_paused else R.string.disc_resume_play
            latestOnDoubleTapPlayPause()
            gestureFeedbackRes = nextFeedbackRes
          } else {
            doubleTapWatchJob = swipeScope.launch {
              delay(260L)
              doubleTapWatchJob = null
            }
          }
        }
      ),
    contentAlignment = Alignment.Center
  ) {
    if (!coverLoaded) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(16.dp)
      ) {
        Icon(
          imageVector = Icons.Default.MusicNote,
          contentDescription = null,
          tint = Color.White.copy(alpha = 0.85f),
          modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = displayTitle,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    if (coverModel != null) {
      val context = LocalContext.current
      val coverRequest = remember(context, coverModel, isLiteMode) {
        ImageRequest.Builder(context)
          .data(coverModel)
          .crossfade(!isLiteMode)
          .build()
      }
      AsyncImage(
        model = coverRequest,
        contentDescription = stringResource(R.string.disc_cover_cd, displayTitle),
        contentScale = ContentScale.Crop,
        onSuccess = { coverLoaded = true },
        onError = { coverLoaded = false },
        modifier = Modifier.fillMaxSize()
      )
    }

    val activeCueRes = dragDirectionCue?.textRes ?: gestureFeedbackRes
    val isCommitReady = dragDirectionCue?.isCommitReady == true
    val activeCue = activeCueRes?.let { stringResource(it) }
    var retainedCue by remember { mutableStateOf("") }
    var retainedCommit by remember { mutableStateOf(false) }
    if (activeCue != null) {
      retainedCue = activeCue
      retainedCommit = isCommitReady
    }

    AnimatedVisibility(
      visible = activeCue != null,
      enter = if (isLiteMode) fadeIn(tween(90))
      else fadeIn(tween(110, easing = FastOutSlowInEasing)) + scaleIn(initialScale = 0.88f, animationSpec = tween(150)),
      exit = if (isLiteMode) fadeOut(tween(150))
      else fadeOut(tween(160, easing = FastOutSlowInEasing)) + scaleOut(targetScale = 0.94f, animationSpec = tween(160)),
      modifier = Modifier.align(Alignment.Center)
    ) {
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(14.dp))
          .background(if (retainedCommit) highlightColor.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.72f))
          .border(
            width = if (retainedCommit) 1.4.dp else 1.dp,
            color = if (retainedCommit) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.35f),
            shape = RoundedCornerShape(14.dp)
          )
          .padding(horizontal = 16.dp, vertical = 8.dp)
          .testTag("cover_ambience_gesture_feedback")
      ) {
        Text(
          text = retainedCue,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = if (retainedCommit) Color(0xFF0A1018) else Color.White,
          maxLines = 1,
          softWrap = false
        )
      }
    }
  }
}

@Composable
private fun CoverAmbienceSourcePill(
  source: MediaSource,
  tint: Color
) {
  val sourceShortLabel = stringResource(source.shortLabelRes)
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(6.dp))
      .background(Color.Black.copy(alpha = 0.24f))
      .border(0.7.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(6.dp))
      .padding(horizontal = 6.dp, vertical = 2.dp)
      .testTag("vinyl_source_badge")
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = when (source) {
          MediaSource.WEBDAV -> Icons.Default.Cloud
          MediaSource.U_DISK -> Icons.Default.Usb
          MediaSource.LOCAL -> Icons.Default.Folder
        },
        contentDescription = stringResource(source.labelRes),
        tint = tint,
        modifier = Modifier.size(10.5.dp)
      )
      Spacer(modifier = Modifier.width(3.dp))
      Text(
        text = sourceShortLabel,
        fontSize = 9.5.sp,
        lineHeight = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color.White.copy(alpha = 0.92f),
        maxLines = 1,
        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
      )
    }
  }
}
