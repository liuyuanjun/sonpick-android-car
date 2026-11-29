package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MediaItem
import com.example.ui.theme.CarAmber
import com.example.ui.theme.CarBorder
import com.example.ui.theme.CarCyan
import com.example.ui.theme.CarGreen
import com.example.ui.theme.CarRed
import com.example.ui.theme.CarSurface
import com.example.ui.theme.CarSurfaceVariant
import com.example.ui.theme.CarTextMuted
import com.example.ui.theme.CarTextPrimary
import com.example.ui.theme.CarTextSecondary

@Composable
fun VideoPlayerView(
  mediaItem: MediaItem,
  isPlaying: Boolean,
  currentPositionSec: Float,
  onPlayPauseToggle: () -> Unit,
  onSeekRelative: (Float) -> Unit,
  modifier: Modifier = Modifier
) {
  var aspectMode by remember { mutableStateOf("16:9") }
  var showSubtitle by remember { mutableStateOf(true) }

  // Animated perspective road simulation for video canvas
  val infiniteTransition = rememberInfiniteTransition(label = "video_road")
  val roadOffset by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(800, easing = LinearEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "road_offset"
  )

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
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Default.Hd,
          contentDescription = "HD Video",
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

      // Hard decoding pill
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(4.dp))
          .background(Color(0xFF0D251C))
          .border(0.8.dp, CarGreen, RoundedCornerShape(4.dp))
          .padding(horizontal = 6.dp, vertical = 2.dp)
      ) {
        Text(
          text = "硬件解码加速开启 (60 FPS)",
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = CarGreen
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Main Video Canvas with animated cockpit / driving camera perspective
    val laneMarkingColor = CarAmber
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(Color(0xFF080B10))
        .border(1.dp, CarBorder, RoundedCornerShape(8.dp)),
      contentAlignment = Alignment.Center
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val horizonY = h * 0.45f

        // Sky gradient
        drawRect(
          brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF0F172A), Color(0xFF1E293B)),
            startY = 0f,
            endY = horizonY
          ),
          topLeft = Offset.Zero,
          size = androidx.compose.ui.geometry.Size(w, horizonY)
        )

        // Road gradient
        drawRect(
          brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF1E293B), Color(0xFF090D16)),
            startY = horizonY,
            endY = h
          ),
          topLeft = Offset(0f, horizonY),
          size = androidx.compose.ui.geometry.Size(w, h - horizonY)
        )

        // Perspective road edges
        val roadTopLeft = Offset(w * 0.42f, horizonY)
        val roadTopRight = Offset(w * 0.58f, horizonY)
        val roadBottomLeft = Offset(w * 0.05f, h)
        val roadBottomRight = Offset(w * 0.95f, h)

        drawLine(Color(0xFF475569), roadTopLeft, roadBottomLeft, strokeWidth = 3f)
        drawLine(Color(0xFF475569), roadTopRight, roadBottomRight, strokeWidth = 3f)

        // Animated dashed center lane marking
        if (isPlaying) {
          for (i in 0..5) {
            val progress = ((i / 5f) + roadOffset * 0.2f) % 1f
            val y = horizonY + (h - horizonY) * progress
            val x = w * 0.5f
            val dashLength = 12f * (progress * 2.5f + 0.5f)
            val dashWidth = 3f * (progress * 2f + 0.8f)

            drawLine(
              color = laneMarkingColor,
              start = Offset(x, y),
              end = Offset(x, (y + dashLength).coerceAtMost(h)),
              strokeWidth = dashWidth
            )
          }
        }
      }

      // Live Subtitle Overlay
      if (showSubtitle && mediaItem.lyrics.isNotEmpty()) {
        val currentSub = mediaItem.lyrics.indexOfLast { currentPositionSec >= it.timeSec }
          .takeIf { it >= 0 }?.let { mediaItem.lyrics[it] }

        if (currentSub != null) {
          Box(
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .padding(bottom = 54.dp)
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
              .size(38.dp)
              .clip(CircleShape)
              .background(CarSurfaceVariant)
              .clickable { onSeekRelative(-10f) }
              .testTag("video_replay_10"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.Replay10,
              contentDescription = "Rewind 10s",
              tint = CarCyan,
              modifier = Modifier.size(20.dp)
            )
          }

          Spacer(modifier = Modifier.width(10.dp))

          // Play/Pause
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(CarCyan)
              .clickable { onPlayPauseToggle() }
              .testTag("video_play_pause"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
              contentDescription = "Play/Pause",
              tint = Color(0xFF07141C),
              modifier = Modifier.size(26.dp)
            )
          }

          Spacer(modifier = Modifier.width(10.dp))

          // +10s
          Box(
            modifier = Modifier
              .size(38.dp)
              .clip(CircleShape)
              .background(CarSurfaceVariant)
              .clickable { onSeekRelative(10f) }
              .testTag("video_forward_10"),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.Forward10,
              contentDescription = "Forward 10s",
              tint = CarCyan,
              modifier = Modifier.size(20.dp)
            )
          }
        }

        // Subtitle & Aspect Ratio
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(4.dp))
              .background(if (showSubtitle) CarCyan.copy(alpha = 0.2f) else CarSurface)
              .border(0.8.dp, if (showSubtitle) CarCyan else CarBorder, RoundedCornerShape(4.dp))
              .clickable { showSubtitle = !showSubtitle }
              .padding(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.Subtitles,
                contentDescription = null,
                tint = if (showSubtitle) CarCyan else CarTextSecondary,
                modifier = Modifier.size(14.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = if (showSubtitle) "字幕开" else "字幕关",
                fontSize = 11.sp,
                color = if (showSubtitle) CarCyan else CarTextSecondary
              )
            }
          }

          Spacer(modifier = Modifier.width(8.dp))

          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(4.dp))
              .background(CarSurface)
              .border(0.8.dp, CarBorder, RoundedCornerShape(4.dp))
              .clickable {
                aspectMode = when (aspectMode) {
                  "16:9" -> "全屏铺满"
                  "全屏铺满" -> "4:3"
                  else -> "16:9"
                }
              }
              .padding(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.AspectRatio,
                contentDescription = null,
                tint = CarAmber,
                modifier = Modifier.size(14.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = aspectMode,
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
        text = "行车安全提示：汽车行驶中请副驾乘客观看，驾驶员请专心观察前方路况",
        fontSize = 10.sp,
        color = CarTextMuted
      )
    }
  }
}
