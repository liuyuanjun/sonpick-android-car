package com.example.ui.components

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
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MediaItem
import com.example.ui.theme.CarAmber
import com.example.ui.theme.CarBg
import com.example.ui.theme.CarBorder
import com.example.ui.theme.CarCyan
import com.example.ui.theme.CarSurface
import com.example.ui.theme.CarSurfaceVariant
import com.example.ui.theme.CarTextMuted
import com.example.ui.theme.CarTextPrimary
import com.example.ui.theme.CarTextSecondary

@Composable
fun HudDrivingView(
  mediaItem: MediaItem,
  isPlaying: Boolean,
  simulatedSpeedKmh: Int,
  onPlayPauseToggle: () -> Unit,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .fillMaxSize()
      .background(CarBg)
      .padding(20.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    // Left side: Digital Speedometer & Automotive Status (45% width)
    Column(
      modifier = Modifier
        .weight(0.45f)
        .fillMaxSize()
        .clip(RoundedCornerShape(12.dp))
        .background(CarSurface)
        .border(1.dp, CarBorder, RoundedCornerShape(12.dp))
        .padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      // HUD Mode & Status
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(CarCyan.copy(alpha = 0.2f))
            .border(1.dp, CarCyan, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
          Text(
            text = "HUD 驾驶模式",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = CarCyan
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.Navigation,
            contentDescription = null,
            tint = CarAmber,
            modifier = Modifier.size(14.dp)
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = "纯净驾驶",
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            color = CarAmber
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Speed Digits (shown only when real telemetry > 0)
      Text(
        text = if (simulatedSpeedKmh > 0) "$simulatedSpeedKmh" else "--",
        fontSize = 64.sp,
        fontWeight = FontWeight.ExtraBold,
        fontFamily = FontFamily.Monospace,
        color = CarCyan,
        lineHeight = 64.sp
      )

      Text(
        text = "KM / H",
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = CarTextSecondary,
        letterSpacing = 2.sp
      )

      Spacer(modifier = Modifier.height(16.dp))

      // Safety focus status
      Text(
        text = if (isPlaying) "媒体播放中 • 专注前方路况" else "当前待机 • 随时轻触播控",
        fontSize = 12.sp,
        color = CarTextMuted
      )
    }

    Spacer(modifier = Modifier.width(16.dp))

    // Right side: Oversized Music Controller Card (55% width)
    Column(
      modifier = Modifier
        .weight(0.55f)
        .fillMaxSize()
        .clip(RoundedCornerShape(12.dp))
        .background(CarSurfaceVariant)
        .border(1.dp, CarBorder, RoundedCornerShape(12.dp))
        .padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top Track Info
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
      ) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(CarSurface)
            .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
          Text(
            text = "HUD 纯净驾驶播放模式",
            fontSize = 11.sp,
            color = CarCyan,
            fontWeight = FontWeight.Medium
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
          text = mediaItem.title,
          fontSize = 22.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
          text = "${mediaItem.artist} — ${mediaItem.audioSpecs}",
          fontSize = 13.sp,
          color = CarAmber,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center
        )
      }

      // Giant Transport Hit Zones (Oversized touch targets for driving)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
      ) {
        // Prev
        Box(
          modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(CarSurface)
            .border(1.5.dp, CarBorder, CircleShape)
            .clickable { onPrevious() }
            .testTag("hud_prev_btn"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.SkipPrevious,
            contentDescription = "Previous",
            tint = CarTextPrimary,
            modifier = Modifier.size(36.dp)
          )
        }

        // Play/Pause
        Box(
          modifier = Modifier
            .size(88.dp)
            .clip(CircleShape)
            .background(
              Brush.radialGradient(
                colors = listOf(CarCyan, Color(0xFF009CB0))
              )
            )
            .clickable { onPlayPauseToggle() }
            .testTag("hud_play_pause_btn"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (isPlaying) "暂停" else "播放",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(46.dp)
          )
        }

        // Next
        Box(
          modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(CarSurface)
            .border(1.5.dp, CarBorder, CircleShape)
            .clickable { onNext() }
            .testTag("hud_next_btn"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.SkipNext,
            contentDescription = "Next",
            tint = CarTextPrimary,
            modifier = Modifier.size(36.dp)
          )
        }
      }

      Text(
        text = "大键位触控 • 视线无需长时间离开路面",
        fontSize = 11.sp,
        color = CarTextMuted
      )
    }
  }
}
