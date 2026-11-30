package com.example.ui.components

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.MusicNote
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.model.MediaItem
import com.example.model.PlaybackMode
import com.example.model.STANDBY_EMPTY_MEDIA
import com.example.ui.theme.CarAmber
import com.example.ui.theme.CarBg
import com.example.ui.theme.CarBorder
import com.example.ui.theme.CarRed
import com.example.ui.theme.CarSurface
import com.example.ui.theme.CarSurfaceVariant
import com.example.ui.theme.CarTextMuted
import com.example.ui.theme.CarTextPrimary
import com.example.ui.theme.CarTextSecondary
import com.example.ui.theme.LocalCarTheme
import java.util.Locale

/**
 * Modern Frameless Automotive Playback Controls Bar.
 *
 * Includes a persistent left-aligned Now-Playing mini cover + track title entry
 * that returns the driver straight to the Vinyl + Lyrics main stage from any
 * sub-screen (Music Library, Settings Center, or Playlist Drawer).
 */
@Composable
fun CarControlsBar(
  currentMedia: MediaItem = STANDBY_EMPTY_MEDIA,
  isNowPlayingStageActive: Boolean = true,
  isLiteMode: Boolean = false,
  isPlaying: Boolean,
  currentPositionSec: Float,
  bufferedPositionSec: Float,
  durationSec: Int,
  playbackMode: PlaybackMode,
  volume: Float,
  isMuted: Boolean,
  isReverseMuted: Boolean,
  onOpenNowPlaying: () -> Unit = {},
  onPlayPauseToggle: () -> Unit,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onSeek: (Float) -> Unit,
  onTogglePlaybackMode: () -> Unit,
  onVolumeChange: (Float) -> Unit,
  onToggleMute: () -> Unit,
  onTogglePlaylistDrawer: () -> Unit,
  modifier: Modifier = Modifier
) {
  val carTheme = LocalCarTheme.current
  val themePrimary = carTheme.primary

  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            CarSurface.copy(alpha = 0.80f),
            CarBg.copy(alpha = 0.92f)
          )
        )
      )
      .padding(horizontal = 14.dp, vertical = 6.dp)
      .testTag("car_controls_bar")
  ) {
    // Reverse gear warning indicator if triggered
    if (isReverseMuted) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(CarRed.copy(alpha = 0.18f))
          .padding(vertical = 4.dp)
          .testTag("reverse_mute_banner"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = "⚠️ 倒车雷达工作中 • 播放器已自动静音保护行车安全",
          fontSize = 11.sp,
          color = CarRed,
          fontWeight = FontWeight.Bold
        )
      }
      Spacer(modifier = Modifier.height(3.dp))
    }

    // Top progress row: Elapsed Time, Dual-Layer Progress Slider, Total Time
    var draggingPosition by remember { mutableStateOf<Float?>(null) }
    val safeDuration = if (durationSec > 0) durationSec.toFloat() else 1f
    val displayPositionSec = (draggingPosition ?: currentPositionSec).coerceIn(0f, safeDuration)

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = formatDuration(displayPositionSec.toInt()),
        fontSize = 11.5.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        color = CarTextSecondary
      )

      Box(
        modifier = Modifier
          .weight(1f)
          .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
      ) {
        val bufferFraction = (bufferedPositionSec / safeDuration).coerceIn(0f, 1f)

        // Buffer bar representation underneath
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(1.5.dp))
            .background(CarBorder)
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth(fraction = bufferFraction)
              .height(3.dp)
              .background(themePrimary.copy(alpha = 0.35f))
          )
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
        color = CarTextSecondary
      )
    }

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
          // Left Group: Mini Now-Playing Cover + Track Info + Compact Playback Mode
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
          ) {
            NowPlayingMiniEntry(
              mediaItem = currentMedia,
              isNowPlayingStageActive = isNowPlayingStageActive,
              isLiteMode = isLiteMode,
              themePrimary = themePrimary,
              onClick = onOpenNowPlaying,
              modifier = Modifier.widthIn(min = 132.dp, max = 216.dp)
            )

            PlaybackModePill(
              playbackMode = playbackMode,
              themePrimary = themePrimary,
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
              sliderWidth = if (availableWidth >= 740.dp) 76.dp else 56.dp,
              onToggleMute = onToggleMute,
              onVolumeChange = onVolumeChange
            )

            PlaylistDrawerTriggerPill(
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
          NowPlayingMiniEntry(
            mediaItem = currentMedia,
            isNowPlayingStageActive = isNowPlayingStageActive,
            isLiteMode = isLiteMode,
            themePrimary = themePrimary,
            onClick = onOpenNowPlaying,
            modifier = Modifier.fillMaxWidth()
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
          ) {
            TransportButtonsRow(
              isPlaying = isPlaying,
              themePrimary = themePrimary,
              isLiteMode = isLiteMode,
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
              iconOnly = false,
              compact = true,
              onClick = onTogglePlaybackMode
            )

            VolumeSliderPill(
              volume = volume,
              isMuted = isMuted,
              themePrimary = themePrimary,
              sliderWidth = 54.dp,
              onToggleMute = onToggleMute,
              onVolumeChange = onVolumeChange
            )

            PlaylistDrawerTriggerPill(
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
private fun NowPlayingMiniEntry(
  mediaItem: MediaItem,
  isNowPlayingStageActive: Boolean,
  isLiteMode: Boolean,
  themePrimary: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val coverModel = remember(mediaItem.coverUrl) { resolveCoilCoverModel(mediaItem.coverUrl) }
  val borderColor = if (!isNowPlayingStageActive) {
    themePrimary.copy(alpha = 0.55f)
  } else {
    CarBorder.copy(alpha = 0.65f)
  }
  val containerBg = if (!isNowPlayingStageActive) {
    themePrimary.copy(alpha = 0.14f)
  } else {
    CarSurfaceVariant.copy(alpha = 0.72f)
  }

  Row(
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(containerBg)
      .border(1.dp, borderColor, RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 7.dp, vertical = 5.dp)
      .testTag("controls_now_playing_card"),
    verticalAlignment = Alignment.CenterVertically
  ) {
    // Mini Album Artwork Thumbnail
    Box(
      modifier = Modifier
        .size(38.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(
          Brush.linearGradient(
            colors = listOf(
              Color(mediaItem.gradientStart),
              Color(mediaItem.gradientEnd)
            )
          )
        )
        .border(0.8.dp, themePrimary.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Default.MusicNote,
        contentDescription = null,
        tint = themePrimary.copy(alpha = 0.85f),
        modifier = Modifier.size(18.dp)
      )
      if (coverModel != null) {
        val imageRequest = remember(coverModel, isLiteMode) {
          ImageRequest.Builder(context)
            .data(coverModel)
            .crossfade(!isLiteMode)
            .size(128)
            .build()
        }
        AsyncImage(
          model = imageRequest,
          contentDescription = "正在播放封面 ${mediaItem.title}",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
      }
    }

    Spacer(modifier = Modifier.width(8.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.Center
    ) {
      Text(
        text = mediaItem.title,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = CarTextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = if (!isNowPlayingStageActive) "点击返回正在播放" else mediaItem.artist,
        fontSize = 10.sp,
        color = if (!isNowPlayingStageActive) themePrimary else CarTextMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    if (!isNowPlayingStageActive) {
      Spacer(modifier = Modifier.width(2.dp))
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = "返回正在播放",
        tint = themePrimary,
        modifier = Modifier.size(16.dp)
      )
    }
  }
}

@Composable
private fun TransportButtonsRow(
  isPlaying: Boolean,
  themePrimary: Color,
  isLiteMode: Boolean,
  compact: Boolean,
  onPrevious: () -> Unit,
  onPlayPauseToggle: () -> Unit,
  onNext: () -> Unit
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 14.dp)
  ) {
    Box(
      modifier = Modifier
        .size(48.dp)
        .clip(CircleShape)
        .background(CarSurfaceVariant.copy(alpha = 0.85f))
        .clickable { onPrevious() }
        .testTag("prev_track_btn"),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Default.SkipPrevious,
        contentDescription = "上一首",
        tint = CarTextPrimary,
        modifier = Modifier.size(26.dp)
      )
    }

    val playButtonModifier = Modifier
      .size(if (compact) 52.dp else 56.dp)
      .then(
        if (!isLiteMode) Modifier.shadow(14.dp, CircleShape, spotColor = themePrimary)
        else Modifier
      )
      .clip(CircleShape)
      .background(
        Brush.radialGradient(
          colors = listOf(themePrimary, themePrimary.copy(alpha = 0.80f))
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
        contentDescription = if (isPlaying) "暂停" else "播放",
        tint = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.size(30.dp)
      )
    }

    Box(
      modifier = Modifier
        .size(48.dp)
        .clip(CircleShape)
        .background(CarSurfaceVariant.copy(alpha = 0.85f))
        .clickable { onNext() }
        .testTag("next_track_btn"),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Default.SkipNext,
        contentDescription = "下一首",
        tint = CarTextPrimary,
        modifier = Modifier.size(26.dp)
      )
    }
  }
}

@Composable
private fun PlaybackModePill(
  playbackMode: PlaybackMode,
  themePrimary: Color,
  iconOnly: Boolean,
  compact: Boolean,
  onClick: () -> Unit
) {
  Box(
    modifier = Modifier
      .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(CarSurfaceVariant.copy(alpha = 0.75f))
      .clickable(onClick = onClick)
      .padding(horizontal = if (iconOnly) 10.dp else if (compact) 10.dp else 12.dp, vertical = 8.dp)
      .testTag("playback_mode_btn"),
    contentAlignment = Alignment.Center
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = when (playbackMode) {
          PlaybackMode.SEQUENCE -> Icons.Default.Repeat
          PlaybackMode.REPEAT_ONE -> Icons.Default.RepeatOne
          PlaybackMode.SHUFFLE -> Icons.Default.Shuffle
        },
        contentDescription = playbackMode.label,
        tint = themePrimary,
        modifier = Modifier.size(18.dp)
      )
      if (!iconOnly) {
        Spacer(modifier = Modifier.width(if (compact) 4.dp else 6.dp))
        Text(
          text = if (compact) playbackMode.label.take(2) else playbackMode.label,
          fontSize = 11.sp,
          color = CarTextPrimary,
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
  sliderWidth: androidx.compose.ui.unit.Dp,
  onToggleMute: () -> Unit,
  onVolumeChange: (Float) -> Unit
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .defaultMinSize(minHeight = 48.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(CarSurfaceVariant.copy(alpha = 0.75f))
      .padding(end = 8.dp)
  ) {
    IconButton(
      onClick = onToggleMute,
      modifier = Modifier.size(48.dp)
    ) {
      Icon(
        imageVector = if (isMuted || volume == 0f) Icons.AutoMirrored.Filled.VolumeMute else Icons.AutoMirrored.Filled.VolumeUp,
        contentDescription = "静音切换",
        tint = if (isMuted) CarRed else themePrimary,
        modifier = Modifier.size(20.dp)
      )
    }

    Slider(
      value = if (isMuted) 0f else volume,
      onValueChange = onVolumeChange,
      valueRange = 0f..1f,
      colors = SliderDefaults.colors(
        thumbColor = CarAmber,
        activeTrackColor = CarAmber,
        inactiveTrackColor = CarBorder
      ),
      modifier = Modifier
        .width(sliderWidth)
        .testTag("volume_slider")
    )
  }
}

@Composable
private fun PlaylistDrawerTriggerPill(
  compact: Boolean,
  onClick: () -> Unit
) {
  Box(
    modifier = Modifier
      .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(CarSurfaceVariant.copy(alpha = 0.75f))
      .clickable(onClick = onClick)
      .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = 8.dp)
      .testTag("playlist_drawer_btn"),
    contentAlignment = Alignment.Center
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
        contentDescription = "播放列表",
        tint = CarAmber,
        modifier = Modifier.size(16.dp)
      )
      Spacer(modifier = Modifier.width(if (compact) 4.dp else 5.dp))
      Text(
        text = if (compact) "列表" else "播放列表",
        fontSize = 11.sp,
        color = CarTextPrimary,
        fontWeight = FontWeight.Medium,
        maxLines = 1
      )
    }
  }
}

private fun formatDuration(seconds: Int): String {
  val mins = seconds / 60
  val secs = seconds % 60
  return String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
}
