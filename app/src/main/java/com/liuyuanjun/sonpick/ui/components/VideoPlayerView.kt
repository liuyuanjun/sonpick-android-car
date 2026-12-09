package com.liuyuanjun.sonpick.ui.components

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.annotation.StringRes
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.lyric.LrcParser
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBg
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarCyan
import com.liuyuanjun.sonpick.ui.theme.CarGreen
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary

private enum class VideoAspectMode(@StringRes val labelRes: Int) {
  RATIO_16_9(R.string.video_aspect_16_9),
  FILL(R.string.video_aspect_fill),
  RATIO_4_3(R.string.video_aspect_4_3);

  fun next(): VideoAspectMode = when (this) {
    RATIO_16_9 -> FILL
    FILL -> RATIO_4_3
    RATIO_4_3 -> RATIO_16_9
  }
}

@Composable
fun VideoPlayerView(
  mediaItem: MediaItem,
  isPlaying: Boolean,
  currentPositionSec: Float,
  onPlayPauseToggle: () -> Unit,
  onSeekRelative: (Float) -> Unit,
  onSurfaceChanged: (SurfaceHolder?) -> Unit = {},
  modifier: Modifier = Modifier
) {
  var aspectMode by remember { mutableStateOf(VideoAspectMode.RATIO_16_9) }
  var showSubtitle by remember { mutableStateOf(true) }
  val latestOnSurfaceChanged by rememberUpdatedState(onSurfaceChanged)

  DisposableEffect(Unit) {
    onDispose {
      latestOnSurfaceChanged(null)
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(Color.Black)
      .padding(8.dp)
  ) {
    // Top Video Meta Bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(6.dp))
        .background(CarSurfaceVariant)
        .padding(horizontal = 12.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f)
      ) {
        Icon(
          imageVector = Icons.Default.Hd,
          contentDescription = stringResource(R.string.video_hd_badge),
          tint = CarCyan,
          modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = mediaItem.title,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary,
          maxLines = 1
        )
      }

      // Real media format & spec badge
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(4.dp))
          .background(CarGreen.copy(alpha = 0.14f))
          .border(0.8.dp, CarGreen, RoundedCornerShape(4.dp))
          .padding(horizontal = 6.dp, vertical = 2.dp)
      ) {
        Text(
          text = "${mediaItem.format} • ${mediaItem.audioSpecs}",
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = CarGreen
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Main Video Rendering Surface (Real Android SurfaceView bound to MediaPlayer)
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(CarBg)
        .border(1.dp, CarBorder, RoundedCornerShape(8.dp)),
      contentAlignment = Alignment.Center
    ) {
      val surfaceModifier = when (aspectMode) {
        VideoAspectMode.RATIO_16_9 -> Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
        VideoAspectMode.RATIO_4_3 -> Modifier
          .fillMaxWidth()
          .aspectRatio(4f / 3f, matchHeightConstraintsFirst = true)
        VideoAspectMode.FILL -> Modifier.fillMaxSize()
      }

      AndroidView(
        factory = { context ->
          SurfaceView(context).apply {
            holder.addCallback(object : SurfaceHolder.Callback {
              override fun surfaceCreated(holder: SurfaceHolder) {
                latestOnSurfaceChanged(holder)
              }

              override fun surfaceChanged(
                holder: SurfaceHolder,
                format: Int,
                width: Int,
                height: Int
              ) {
                latestOnSurfaceChanged(holder)
              }

              override fun surfaceDestroyed(holder: SurfaceHolder) {
                latestOnSurfaceChanged(null)
              }
            })
          }
        },
        modifier = surfaceModifier.testTag("video_surface_view")
      )

      // Informative audio-only placeholder when user opens Video stage while playing an audio file
      if (!mediaItem.isVideo) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
          modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CarSurface.copy(alpha = 0.85f))
            .border(1.dp, CarBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
          Icon(
            imageVector = Icons.Default.VideocamOff,
            contentDescription = null,
            tint = CarTextSecondary,
            modifier = Modifier.size(32.dp)
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.video_audio_only_title),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.video_audio_only_desc),
            fontSize = 11.sp,
            color = CarTextSecondary
          )
        }
      }

      // Live Subtitle Overlay
      if (showSubtitle && mediaItem.lyrics.isNotEmpty()) {
        val currentSub = remember(mediaItem.lyrics, currentPositionSec) {
          val idx = LrcParser.findActiveIndex(mediaItem.lyrics, currentPositionSec)
          mediaItem.lyrics.getOrNull(idx)
        }

        if (currentSub != null) {
          Box(
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .padding(bottom = 64.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color.Black.copy(alpha = 0.75f))
              .padding(horizontal = 16.dp, vertical = 6.dp)
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = currentSub.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
              )
              if (!currentSub.translation.isNullOrBlank()) {
                Text(
                  text = currentSub.translation,
                  fontSize = 11.sp,
                  color = CarAmber
                )
              }
            }
          }
        }
      }

      // Video Controls Floating Bar
      Row(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .background(Color.Black.copy(alpha = 0.65f))
          .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          // -10s
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(CarSurfaceVariant)
              .clickable { onSeekRelative(-10f) }
              .testTag("video_replay_10"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.Replay10,
              contentDescription = stringResource(R.string.video_seek_back_cd),
              tint = CarCyan,
              modifier = Modifier.size(22.dp)
            )
          }

          Spacer(modifier = Modifier.width(10.dp))

          // Play/Pause
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(CarCyan)
              .clickable { onPlayPauseToggle() }
              .testTag("video_play_pause"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
              contentDescription = stringResource(if (isPlaying) R.string.controls_pause_cd else R.string.controls_play_cd),
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(26.dp)
            )
          }

          Spacer(modifier = Modifier.width(10.dp))

          // +10s
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(CarSurfaceVariant)
              .clickable { onSeekRelative(10f) }
              .testTag("video_forward_10"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.Forward10,
              contentDescription = stringResource(R.string.video_seek_forward_cd),
              tint = CarCyan,
              modifier = Modifier.size(22.dp)
            )
          }
        }

        // Subtitle & Aspect Ratio
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier = Modifier
              .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(if (showSubtitle) CarCyan.copy(alpha = 0.2f) else CarSurface)
              .border(0.8.dp, if (showSubtitle) CarCyan else CarBorder, RoundedCornerShape(6.dp))
              .clickable { showSubtitle = !showSubtitle }
              .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.Subtitles,
                contentDescription = stringResource(R.string.video_toggle_subtitles_cd),
                tint = if (showSubtitle) CarCyan else CarTextSecondary,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = stringResource(if (showSubtitle) R.string.video_subtitles_on else R.string.video_subtitles_off),
                fontSize = 11.sp,
                color = if (showSubtitle) CarCyan else CarTextSecondary
              )
            }
          }

          Spacer(modifier = Modifier.width(8.dp))

          Box(
            modifier = Modifier
              .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(CarSurface)
              .border(0.8.dp, CarBorder, RoundedCornerShape(6.dp))
              .clickable { aspectMode = aspectMode.next() }
              .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.AspectRatio,
                contentDescription = stringResource(R.string.video_toggle_aspect_cd),
                tint = CarAmber,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = stringResource(aspectMode.labelRes),
                fontSize = 11.sp,
                color = CarAmber
              )
            }
          }
        }
      }
    }

    // Safety Banner
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 4.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        imageVector = Icons.Default.WarningAmber,
        contentDescription = null,
        tint = CarAmber,
        modifier = Modifier.size(13.dp)
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = stringResource(R.string.video_safety_banner),
        fontSize = 10.sp,
        color = CarTextMuted
      )
    }
  }
}
