package com.liuyuanjun.sonpick.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.PlaybackMode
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
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * Modern Frameless Automotive Playback Controls Bar (Now-Playing Stage).
 *
 * Displays a left-aligned Hi-Fi audio format/bitrate readout badge (no duplicate title/cover),
 * strictly centered primary transport buttons, and right-aligned volume + queue controls.
 */
@Composable
fun CarControlsBar(
  currentMedia: MediaItem = STANDBY_EMPTY_MEDIA,
  isNowPlayingStageActive: Boolean = true,
  isLiteMode: Boolean = false,
  isTranslucentBackdrop: Boolean = false,
  coverHighlightColor: Color? = null,
  isPlaying: Boolean,
  currentPositionSec: Float = 0f,
  bufferedPositionSec: Float = 0f,
  durationSec: Int,
  playbackMode: PlaybackMode,
  volume: Float,
  isMuted: Boolean,
  isReverseMuted: Boolean,
  onOpenNowPlaying: () -> Unit = {},
  onOpenAudioSpecs: () -> Unit = {},
  onPlayPauseToggle: () -> Unit,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onSeek: (Float) -> Unit,
  onTogglePlaybackMode: () -> Unit,
  onVolumeChange: (Float) -> Unit,
  onToggleMute: () -> Unit,
  onTogglePlaylistDrawer: () -> Unit,
  modifier: Modifier = Modifier,
  positionFlow: StateFlow<Float>? = null,
  bufferedFlow: StateFlow<Float>? = null
) {
  val carTheme = LocalCarTheme.current
  val themePrimary = coverHighlightColor ?: carTheme.primary
  val timeTextColor = if (isTranslucentBackdrop) Color.White.copy(alpha = 0.86f) else CarTextSecondary

  Column(
    modifier = modifier
      .fillMaxWidth()
      .then(
        when {
          isTranslucentBackdrop -> Modifier.background(
            Brush.verticalGradient(
              colors = listOf(
                Color.Transparent,
                Color.Black.copy(alpha = 0.26f)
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
      .padding(horizontal = 14.dp, vertical = 6.dp)
      .testTag("car_controls_bar")
  ) {
    // Reverse gear warning indicator if triggered
    if (isReverseMuted) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .background(CarRed.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
          .padding(vertical = 4.dp)
          .testTag("reverse_mute_banner"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = stringResource(R.string.controls_reverse_muted_banner),
          fontSize = 11.sp,
          color = CarRed,
          fontWeight = FontWeight.Bold
        )
      }
      Spacer(modifier = Modifier.height(3.dp))
    }

    // Top progress row isolated into its own scope so 350ms/600ms position updates never recompose transport/volume controls
    PlaybackProgressRow(
      currentMediaId = currentMedia.id,
      durationSec = durationSec,
      currentPositionSec = currentPositionSec,
      bufferedPositionSec = bufferedPositionSec,
      positionFlow = positionFlow,
      bufferedFlow = bufferedFlow,
      timeTextColor = timeTextColor,
      themePrimary = themePrimary,
      isTranslucentBackdrop = isTranslucentBackdrop,
      onSeek = onSeek
    )

    // Responsive Bottom Controls: single wide row on car head units, compact rows on portrait phones
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 2.dp)
    ) {
      val availableWidth = maxWidth
      val isWideControls = availableWidth >= 560.dp

      if (isWideControls) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          // Left Group: Hi-Fi Audio Format/Bitrate Spec Readout + Playback Mode
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
          ) {
            AudioQualitySpecPill(
              mediaItem = currentMedia,
              themePrimary = themePrimary,
              isTranslucentBackdrop = isTranslucentBackdrop,
              onClick = onOpenAudioSpecs,
              modifier = Modifier.widthIn(max = 156.dp)
            )

            PlaybackModePill(
              playbackMode = playbackMode,
              themePrimary = themePrimary,
              isTranslucentBackdrop = isTranslucentBackdrop,
              iconOnly = availableWidth < 740.dp,
              compact = true,
              onClick = onTogglePlaybackMode
            )
          }

          // Center Group: Primary Transport Buttons
          TransportButtonsRow(
            isPlaying = isPlaying,
            themePrimary = themePrimary,
            isLiteMode = isLiteMode,
            isTranslucentBackdrop = isTranslucentBackdrop,
            compact = false,
            onPrevious = onPrevious,
            onPlayPauseToggle = onPlayPauseToggle,
            onNext = onNext
          )

          // Right Group: Volume Slider + Playlist Drawer Trigger
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            modifier = Modifier.weight(1f)
          ) {
            VolumeSliderPill(
              volume = volume,
              isMuted = isMuted,
              themePrimary = themePrimary,
              isTranslucentBackdrop = isTranslucentBackdrop,
              sliderWidth = if (availableWidth >= 740.dp) 76.dp else 56.dp,
              onToggleMute = onToggleMute,
              onVolumeChange = onVolumeChange
            )

            PlaylistDrawerTriggerPill(
              themePrimary = themePrimary,
              isTranslucentBackdrop = isTranslucentBackdrop,
              compact = availableWidth < 700.dp,
              onClick = onTogglePlaylistDrawer
            )
          }
        }
      } else {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            AudioQualitySpecPill(
              mediaItem = currentMedia,
              themePrimary = themePrimary,
              isTranslucentBackdrop = isTranslucentBackdrop,
              onClick = onOpenAudioSpecs,
              modifier = Modifier.weight(1f, fill = false)
            )

            Spacer(modifier = Modifier.width(8.dp))

            TransportButtonsRow(
              isPlaying = isPlaying,
              themePrimary = themePrimary,
              isLiteMode = isLiteMode,
              isTranslucentBackdrop = isTranslucentBackdrop,
              compact = true,
              onPrevious = onPrevious,
              onPlayPauseToggle = onPlayPauseToggle,
              onNext = onNext
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            PlaybackModePill(
              playbackMode = playbackMode,
              themePrimary = themePrimary,
              isTranslucentBackdrop = isTranslucentBackdrop,
              iconOnly = false,
              compact = true,
              onClick = onTogglePlaybackMode
            )

            VolumeSliderPill(
              volume = volume,
              isMuted = isMuted,
              themePrimary = themePrimary,
              isTranslucentBackdrop = isTranslucentBackdrop,
              sliderWidth = 54.dp,
              onToggleMute = onToggleMute,
              onVolumeChange = onVolumeChange
            )

            PlaylistDrawerTriggerPill(
              themePrimary = themePrimary,
              isTranslucentBackdrop = isTranslucentBackdrop,
              compact = true,
              onClick = onTogglePlaylistDrawer
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AudioQualitySpecPill(
  mediaItem: MediaItem,
  themePrimary: Color,
  isTranslucentBackdrop: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val formatBadge = remember(
    mediaItem.id,
    mediaItem.format,
    mediaItem.durationSec,
    mediaItem.contentLength,
    mediaItem.cachedFileSizeBytes
  ) {
    formatCompactAudioBadge(mediaItem)
  }
  val isLossless = remember(mediaItem.format) {
    isLosslessAudioFormat(mediaItem.format)
  }
  val isStandby = mediaItem.id.isBlank() || formatBadge == null
  val accentColor = when {
    isStandby -> if (isTranslucentBackdrop) Color.White.copy(alpha = 0.72f) else CarTextSecondary
    isTranslucentBackdrop -> themePrimary
    isLossless -> CarAmber
    else -> themePrimary
  }
  val pillBackground = when {
    isTranslucentBackdrop -> Color.White.copy(alpha = 0.11f)
    isStandby -> CarSurfaceVariant.copy(alpha = 0.72f)
    else -> accentColor.copy(alpha = 0.14f)
  }
  val pillBorder = when {
    isTranslucentBackdrop && isStandby -> Color.White.copy(alpha = 0.18f)
    isTranslucentBackdrop -> accentColor.copy(alpha = 0.45f)
    isStandby -> CarBorder.copy(alpha = 0.65f)
    else -> accentColor.copy(alpha = 0.45f)
  }
  val primaryLabel = formatBadge ?: "Hi-Fi"

  Box(
    modifier = modifier
      .defaultMinSize(minWidth = CarUiTokens.MinTouchTarget, minHeight = CarUiTokens.MinTouchTarget)
      .clickable(onClick = onClick)
      .testTag("controls_audio_spec_badge"),
    contentAlignment = Alignment.CenterStart
  ) {
    Row(
      modifier = Modifier
        .height(CarUiTokens.ControlsBarPillVisualHeight)
        .background(pillBackground, CarUiTokens.CardShape)
        .border(
          width = if (isTranslucentBackdrop) 0.8.dp else 0.9.dp,
          color = pillBorder,
          shape = CarUiTokens.CardShape
        )
        .padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      Icon(
        imageVector = Icons.Default.GraphicEq,
        contentDescription = stringResource(R.string.controls_audio_specs_cd),
        tint = accentColor,
        modifier = Modifier.size(16.dp)
      )
      Text(
        text = primaryLabel,
        fontSize = 11.5.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        color = if (isStandby) {
          if (isTranslucentBackdrop) Color.White.copy(alpha = 0.78f) else CarTextSecondary
        } else {
          accentColor
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun TransportButtonsRow(
  isPlaying: Boolean,
  themePrimary: Color,
  isLiteMode: Boolean,
  isTranslucentBackdrop: Boolean,
  compact: Boolean,
  onPrevious: () -> Unit,
  onPlayPauseToggle: () -> Unit,
  onNext: () -> Unit
) {
  val skipSurfaceColor = if (isTranslucentBackdrop) {
    Color.White.copy(alpha = 0.12f)
  } else {
    CarSurfaceVariant.copy(alpha = 0.85f)
  }
  val skipIconTint = if (isTranslucentBackdrop) Color.White else CarTextPrimary
  val skipBorderModifier = if (isTranslucentBackdrop) {
    Modifier.border(0.7.dp, Color.White.copy(alpha = 0.18f), CircleShape)
  } else {
    Modifier
  }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 12.dp)
  ) {
    Box(
      modifier = Modifier
        .size(CarUiTokens.MinTouchTarget)
        .clip(CircleShape)
        .clickable { onPrevious() }
        .testTag("prev_track_btn"),
      contentAlignment = Alignment.Center
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .background(skipSurfaceColor, CircleShape)
          .then(skipBorderModifier),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.SkipPrevious,
          contentDescription = stringResource(R.string.controls_prev_cd),
          tint = skipIconTint,
          modifier = Modifier.size(25.dp)
        )
      }
    }

    val playButtonModifier = Modifier
      .size(if (compact) 50.dp else 52.dp)
      .then(
        if (!isLiteMode) Modifier.shadow(14.dp, CircleShape, spotColor = themePrimary)
        else Modifier
      )
      .clip(CircleShape)
      .then(
        if (isLiteMode) Modifier.background(themePrimary, CircleShape)
        else Modifier.background(
          Brush.radialGradient(
            colors = listOf(themePrimary, themePrimary.copy(alpha = 0.80f))
          ),
          CircleShape
        )
      )
      .clickable { onPlayPauseToggle() }
      .testTag("play_pause_btn")

    Box(
      modifier = playButtonModifier,
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
        contentDescription = stringResource(if (isPlaying) R.string.controls_pause_cd else R.string.controls_play_cd),
        tint = if (isTranslucentBackdrop) Color(0xFF0A1018) else MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.size(28.dp)
      )
    }

    Box(
      modifier = Modifier
        .size(CarUiTokens.MinTouchTarget)
        .clip(CircleShape)
        .clickable { onNext() }
        .testTag("next_track_btn"),
      contentAlignment = Alignment.Center
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .background(skipSurfaceColor, CircleShape)
          .then(skipBorderModifier),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.SkipNext,
          contentDescription = stringResource(R.string.controls_next_cd),
          tint = skipIconTint,
          modifier = Modifier.size(25.dp)
        )
      }
    }
  }
}

@Composable
private fun PlaybackModePill(
  playbackMode: PlaybackMode,
  themePrimary: Color,
  isTranslucentBackdrop: Boolean,
  iconOnly: Boolean,
  compact: Boolean,
  onClick: () -> Unit
) {
  Box(
    modifier = Modifier
      .defaultMinSize(minWidth = CarUiTokens.MinTouchTarget, minHeight = CarUiTokens.MinTouchTarget)
      .clickable(onClick = onClick)
      .testTag("playback_mode_btn"),
    contentAlignment = Alignment.Center
  ) {
    Row(
      modifier = Modifier
        .height(CarUiTokens.ControlsBarPillVisualHeight)
        .background(
          if (isTranslucentBackdrop) Color.White.copy(alpha = 0.10f)
          else CarSurfaceVariant.copy(alpha = 0.75f),
          CarUiTokens.CardShape
        )
        .then(
          if (isTranslucentBackdrop) {
            Modifier.border(0.7.dp, Color.White.copy(alpha = 0.16f), CarUiTokens.CardShape)
          } else {
            Modifier
          }
        )
        .padding(horizontal = if (iconOnly) 11.dp else if (compact) 10.dp else 12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        imageVector = when (playbackMode) {
          PlaybackMode.SEQUENCE -> Icons.Default.Repeat
          PlaybackMode.REPEAT_ONE -> Icons.Default.RepeatOne
          PlaybackMode.SHUFFLE -> Icons.Default.Shuffle
        },
        contentDescription = stringResource(playbackMode.labelRes),
        tint = themePrimary,
        modifier = Modifier.size(17.dp)
      )
      if (!iconOnly) {
        Spacer(modifier = Modifier.width(if (compact) 4.dp else 6.dp))
        Text(
          text = stringResource(if (compact) playbackMode.shortLabelRes else playbackMode.labelRes),
          fontSize = 11.5.sp,
          color = if (isTranslucentBackdrop) Color.White.copy(alpha = 0.94f) else CarTextPrimary,
          fontWeight = FontWeight.Medium,
          maxLines = 1
        )
      }
    }
  }
}

@Composable
private fun VolumeSliderPill(
  volume: Float,
  isMuted: Boolean,
  themePrimary: Color,
  isTranslucentBackdrop: Boolean,
  sliderWidth: androidx.compose.ui.unit.Dp,
  onToggleMute: () -> Unit,
  onVolumeChange: (Float) -> Unit
) {
  val sliderAccent = if (isTranslucentBackdrop) themePrimary else CarAmber
  val sliderInactiveTrack = if (isTranslucentBackdrop) Color.White.copy(alpha = 0.24f) else CarBorder

  Box(
    modifier = Modifier.defaultMinSize(minHeight = CarUiTokens.MinTouchTarget),
    contentAlignment = Alignment.Center
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .height(CarUiTokens.ControlsBarPillVisualHeight)
        .background(
          if (isTranslucentBackdrop) Color.White.copy(alpha = 0.10f)
          else CarSurfaceVariant.copy(alpha = 0.75f),
          CarUiTokens.CardShape
        )
        .then(
          if (isTranslucentBackdrop) {
            Modifier.border(0.7.dp, Color.White.copy(alpha = 0.16f), CarUiTokens.CardShape)
          } else {
            Modifier
          }
        )
        .padding(end = 8.dp)
    ) {
      IconButton(
        onClick = onToggleMute,
        modifier = Modifier.size(CarUiTokens.ControlsBarPillVisualHeight)
      ) {
        Icon(
          imageVector = if (isMuted || volume == 0f) Icons.AutoMirrored.Filled.VolumeMute else Icons.AutoMirrored.Filled.VolumeUp,
          contentDescription = stringResource(R.string.controls_mute_toggle_cd),
          tint = if (isMuted) CarRed else themePrimary,
          modifier = Modifier.size(18.dp)
        )
      }

      Slider(
        value = if (isMuted) 0f else volume,
        onValueChange = onVolumeChange,
        valueRange = 0f..1f,
        colors = SliderDefaults.colors(
          thumbColor = sliderAccent,
          activeTrackColor = sliderAccent,
          inactiveTrackColor = sliderInactiveTrack
        ),
        modifier = Modifier
          .width(sliderWidth)
          .testTag("volume_slider")
      )
    }
  }
}

@Composable
private fun PlaylistDrawerTriggerPill(
  themePrimary: Color,
  isTranslucentBackdrop: Boolean,
  compact: Boolean,
  onClick: () -> Unit
) {
  Box(
    modifier = Modifier
      .defaultMinSize(minWidth = CarUiTokens.MinTouchTarget, minHeight = CarUiTokens.MinTouchTarget)
      .clickable(onClick = onClick)
      .testTag("playlist_drawer_btn"),
    contentAlignment = Alignment.CenterEnd
  ) {
    Row(
      modifier = Modifier
        .height(CarUiTokens.ControlsBarPillVisualHeight)
        .background(
          if (isTranslucentBackdrop) Color.White.copy(alpha = 0.10f)
          else CarSurfaceVariant.copy(alpha = 0.75f),
          CarUiTokens.CardShape
        )
        .then(
          if (isTranslucentBackdrop) {
            Modifier.border(0.7.dp, Color.White.copy(alpha = 0.16f), CarUiTokens.CardShape)
          } else {
            Modifier
          }
        )
        .padding(horizontal = if (compact) 10.dp else 12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
        contentDescription = stringResource(R.string.controls_playlist_cd),
        tint = if (isTranslucentBackdrop) themePrimary else CarAmber,
        modifier = Modifier.size(16.dp)
      )
      Spacer(modifier = Modifier.width(if (compact) 4.dp else 5.dp))
      Text(
        text = stringResource(if (compact) R.string.controls_playlist_short else R.string.controls_playlist_cd),
        fontSize = 11.5.sp,
        color = if (isTranslucentBackdrop) Color.White.copy(alpha = 0.94f) else CarTextPrimary,
        fontWeight = FontWeight.Medium,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun PlaybackProgressRow(
  currentMediaId: String,
  durationSec: Int,
  currentPositionSec: Float,
  bufferedPositionSec: Float,
  positionFlow: StateFlow<Float>?,
  bufferedFlow: StateFlow<Float>?,
  timeTextColor: Color,
  themePrimary: Color,
  isTranslucentBackdrop: Boolean,
  onSeek: (Float) -> Unit
) {
  val livePositionSec = positionFlow?.collectAsStateWithLifecycle()?.value ?: currentPositionSec
  val liveBufferedSec = bufferedFlow?.collectAsStateWithLifecycle()?.value ?: bufferedPositionSec
  var draggingPosition by remember(currentMediaId) { mutableStateOf<Float?>(null) }
  val safeDuration = if (durationSec > 0) durationSec.toFloat() else 1f
  val displayPositionSec = (draggingPosition ?: livePositionSec).coerceIn(0f, safeDuration)

  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = formatDuration(displayPositionSec.toInt()),
      fontSize = 11.5.sp,
      fontFamily = FontFamily.Monospace,
      fontWeight = FontWeight.Medium,
      color = timeTextColor
    )

    Box(
      modifier = Modifier
        .weight(1f)
        .padding(horizontal = 10.dp),
      contentAlignment = Alignment.Center
    ) {
      val bufferFraction = (liveBufferedSec / safeDuration).coerceIn(0f, 1f)
      val trackBgColor = if (isTranslucentBackdrop) Color.White.copy(alpha = 0.24f) else CarBorder
      val bufferFillColor = themePrimary.copy(alpha = 0.42f)

      // Zero-layout Canvas buffer bar representation underneath
      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(3.dp)
      ) {
        val radius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
        drawRoundRect(color = trackBgColor, cornerRadius = radius)
        if (bufferFraction > 0.001f) {
          drawRoundRect(
            color = bufferFillColor,
            size = Size(size.width * bufferFraction, size.height),
            cornerRadius = radius
          )
        }
      }

      Slider(
        value = displayPositionSec,
        onValueChange = { draggingPosition = it },
        onValueChangeFinished = {
          draggingPosition?.let { target -> onSeek(target) }
          draggingPosition = null
        },
        valueRange = 0f..safeDuration,
        colors = SliderDefaults.colors(
          thumbColor = themePrimary,
          activeTrackColor = themePrimary,
          inactiveTrackColor = Color.Transparent
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("playback_progress_slider")
      )
    }

    Text(
      text = formatDuration(durationSec),
      fontSize = 11.5.sp,
      fontFamily = FontFamily.Monospace,
      fontWeight = FontWeight.Medium,
      color = timeTextColor
    )
  }
}

private fun formatDuration(seconds: Int): String {
  val mins = seconds / 60
  val secs = seconds % 60
  return String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
}
