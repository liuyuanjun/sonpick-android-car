package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CarSystemHealth
import com.example.model.MediaItem
import com.example.ui.theme.CarAmber
import com.example.ui.theme.CarBg
import com.example.ui.theme.CarBorder
import com.example.ui.theme.CarCyan
import com.example.ui.theme.CarGreen
import com.example.ui.theme.CarRed
import com.example.ui.theme.CarSurface
import com.example.ui.theme.CarSurfaceVariant
import com.example.ui.theme.CarTextMuted
import com.example.ui.theme.CarTextPrimary
import com.example.ui.theme.CarTextSecondary
import com.example.viewmodel.ViewMode
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CarTopBar(
  currentMedia: MediaItem,
  currentViewMode: ViewMode,
  carHealth: CarSystemHealth,
  isReverseMuted: Boolean,
  onViewModeChange: (ViewMode) -> Unit,
  onOpenWebDav: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenHealthDialog: () -> Unit,
  onOpenTheme: () -> Unit,
  onToggleReverseGear: () -> Unit,
  modifier: Modifier = Modifier
) {
  var currentTimeString by remember { mutableStateOf("12:00") }

  LaunchedEffect(Unit) {
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    while (true) {
      currentTimeString = formatter.format(Date())
      delay(10000)
    }
  }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(56.dp)
      .background(CarBg)
      .border(width = 1.dp, color = CarBorder, shape = RoundedCornerShape(0.dp))
      .padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    // Left: Automotive Logo & Digital Clock
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier = Modifier
          .size(32.dp)
          .clip(CircleShape)
          .background(CarSurfaceVariant)
          .border(1.dp, CarCyan, CircleShape),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.MusicNote,
          contentDescription = "拾音 Sonpick",
          tint = CarCyan,
          modifier = Modifier.size(18.dp)
        )
      }

      Spacer(modifier = Modifier.width(10.dp))

      Column {
        Text(
          text = "拾音 Sonpick",
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
        Text(
          text = currentTimeString,
          fontSize = 11.sp,
          fontFamily = FontFamily.Monospace,
          color = CarTextSecondary
        )
      }

      Spacer(modifier = Modifier.width(16.dp))

      // Media Format & Specs Chip
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(4.dp))
          .background(CarSurfaceVariant)
          .border(0.8.dp, CarBorder, RoundedCornerShape(4.dp))
          .padding(horizontal = 8.dp, vertical = 4.dp)
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier = Modifier
              .size(6.dp)
              .clip(CircleShape)
              .background(if (currentMedia.format.contains("FLAC") || currentMedia.format.contains("DSD")) CarCyan else CarAmber)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = currentMedia.format,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary
          )
        }
      }

      Spacer(modifier = Modifier.width(10.dp))

      // Low-Memory & Hard-Decode Safe Badge
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(4.dp))
          .background(Color(0xFF0F1E1B))
          .border(0.8.dp, Color(0xFF1E4638), RoundedCornerShape(4.dp))
          .clickable { onOpenHealthDialog() }
          .padding(horizontal = 8.dp, vertical = 4.dp)
          .testTag("car_health_pill")
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.Memory,
            contentDescription = "Memory Optimization",
            tint = CarGreen,
            modifier = Modifier.size(12.dp)
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = "内存 ${carHealth.usedRamMb}M (流畅)",
            fontSize = 11.sp,
            color = CarGreen,
            fontWeight = FontWeight.Medium
          )
        }
      }
    }

    // Center: Mode Switching Pill Tabs (Music, Video, HUD Driving)
    Row(
      modifier = Modifier
        .clip(RoundedCornerShape(20.dp))
        .background(CarSurface)
        .border(1.dp, CarBorder, RoundedCornerShape(20.dp))
        .padding(3.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      ModeTabItem(
        title = "音乐",
        icon = Icons.Default.MusicNote,
        selected = currentViewMode == ViewMode.MUSIC,
        onClick = { onViewModeChange(ViewMode.MUSIC) },
        testTag = "tab_music"
      )
      ModeTabItem(
        title = "视频",
        icon = Icons.Default.Movie,
        selected = currentViewMode == ViewMode.VIDEO,
        onClick = { onViewModeChange(ViewMode.VIDEO) },
        testTag = "tab_video"
      )
      ModeTabItem(
        title = "HUD仪表",
        icon = Icons.Default.Speed,
        selected = currentViewMode == ViewMode.HUD_DRIVING,
        onClick = { onViewModeChange(ViewMode.HUD_DRIVING) },
        testTag = "tab_hud"
      )
    }

    // Right: Action Buttons (Reverse Mute, EQ, WebDAV, Info)
    Row(verticalAlignment = Alignment.CenterVertically) {
      // Reverse Gear Mute Simulation Button
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(6.dp))
          .background(if (isReverseMuted) CarRed.copy(alpha = 0.2f) else CarSurface)
          .border(1.dp, if (isReverseMuted) CarRed else CarBorder, RoundedCornerShape(6.dp))
          .clickable { onToggleReverseGear() }
          .padding(horizontal = 8.dp, vertical = 6.dp)
          .testTag("reverse_gear_btn")
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "R倒车静音",
            fontSize = 11.sp,
            color = if (isReverseMuted) CarRed else CarTextSecondary,
            fontWeight = if (isReverseMuted) FontWeight.Bold else FontWeight.Normal
          )
        }
      }

      Spacer(modifier = Modifier.width(8.dp))

      // WebDAV Status & Config
      IconButton(
        onClick = onOpenWebDav,
        modifier = Modifier
          .size(40.dp)
          .testTag("webdav_top_btn")
      ) {
        Icon(
          imageVector = Icons.Default.CloudDone,
          contentDescription = "WebDAV Servers",
          tint = CarCyan,
          modifier = Modifier.size(22.dp)
        )
      }

      // Equalizer Action
      IconButton(
        onClick = onOpenEqualizer,
        modifier = Modifier
          .size(40.dp)
          .testTag("equalizer_top_btn")
      ) {
        Icon(
          imageVector = Icons.Default.Equalizer,
          contentDescription = "Car Equalizer",
          tint = CarAmber,
          modifier = Modifier.size(22.dp)
        )
      }

      // Theme Atmosphere Palette Action
      IconButton(
        onClick = onOpenTheme,
        modifier = Modifier
          .size(40.dp)
          .testTag("theme_top_btn")
      ) {
        Icon(
          imageVector = Icons.Default.Palette,
          contentDescription = "Theme Color Scheme",
          tint = CarCyan,
          modifier = Modifier.size(22.dp)
        )
      }
    }
  }
}

@Composable
private fun ModeTabItem(
  title: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String
) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(16.dp))
      .background(if (selected) CarCyan else Color.Transparent)
      .clickable { onClick() }
      .padding(horizontal = 12.dp, vertical = 6.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = icon,
        contentDescription = title,
        tint = if (selected) Color(0xFF07141C) else CarTextSecondary,
        modifier = Modifier.size(16.dp)
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = title,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) Color(0xFF07141C) else CarTextSecondary
      )
    }
  }
}
