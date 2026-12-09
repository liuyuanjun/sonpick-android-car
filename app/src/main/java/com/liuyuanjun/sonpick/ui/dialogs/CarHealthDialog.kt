package com.liuyuanjun.sonpick.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.engine.CarGaplessPreloadEngine
import com.liuyuanjun.sonpick.engine.PreloadStatus
import com.liuyuanjun.sonpick.model.CarSystemHealth
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarCyan
import com.liuyuanjun.sonpick.ui.theme.CarGreen
import com.liuyuanjun.sonpick.ui.theme.CarRed
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CarHealthDialog(
  health: CarSystemHealth,
  isGaplessEnabled: Boolean = true,
  autoCacheWhilePlaying: Boolean = true,
  isLitePerformanceMode: Boolean = false,
  isLegacyHardwareDetected: Boolean = false,
  preloadStatus: PreloadStatus = PreloadStatus.Idle,
  cacheSizeMb: Float = 0f,
  maxCacheSizeMb: Int = CarGaplessPreloadEngine.DEFAULT_MAX_CACHE_SIZE_MB,
  cachedTracksCount: Int = 0,
  totalZeroGapHandoffs: Int = 0,
  totalLatencySavedMs: Long = 0L,
  onToggleGapless: () -> Unit = {},
  onToggleAutoCacheWhilePlaying: () -> Unit = {},
  onToggleLitePerformanceMode: () -> Unit = {},
  onSelectMaxCacheSizeMb: (Int) -> Unit = {},
  onClearCache: () -> Unit = {},
  onDismiss: () -> Unit
) {
  var confirmClearCache by remember { mutableStateOf(false) }
  val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

  CarDialogContainer(
    onDismissRequest = onDismiss,
    maxWidth = 560.dp,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Default.Memory,
          contentDescription = null,
          tint = CarGreen,
          modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.health_dialog_title),
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
      }
    },
    actions = {
      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(
          containerColor = CarCyan,
          contentColor = onPrimaryColor
        ),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("dismiss_health_btn")
      ) {
        Text(stringResource(R.string.health_got_it), fontWeight = FontWeight.Bold, color = onPrimaryColor)
      }
    }
  ) {
    CarPerformanceSettingsContent(
      health = health,
      isGaplessEnabled = isGaplessEnabled,
      autoCacheWhilePlaying = autoCacheWhilePlaying,
      isLitePerformanceMode = isLitePerformanceMode,
      isLegacyHardwareDetected = isLegacyHardwareDetected,
      preloadStatus = preloadStatus,
      cacheSizeMb = cacheSizeMb,
      maxCacheSizeMb = maxCacheSizeMb,
      cachedTracksCount = cachedTracksCount,
      totalZeroGapHandoffs = totalZeroGapHandoffs,
      totalLatencySavedMs = totalLatencySavedMs,
      onToggleGapless = onToggleGapless,
      onToggleAutoCacheWhilePlaying = onToggleAutoCacheWhilePlaying,
      onToggleLitePerformanceMode = onToggleLitePerformanceMode,
      onSelectMaxCacheSizeMb = onSelectMaxCacheSizeMb,
      onClearCache = onClearCache,
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CarPerformanceSettingsContent(
  health: CarSystemHealth,
  isGaplessEnabled: Boolean = true,
  autoCacheWhilePlaying: Boolean = true,
  isLitePerformanceMode: Boolean = false,
  isLegacyHardwareDetected: Boolean = false,
  preloadStatus: PreloadStatus = PreloadStatus.Idle,
  cacheSizeMb: Float = 0f,
  maxCacheSizeMb: Int = CarGaplessPreloadEngine.DEFAULT_MAX_CACHE_SIZE_MB,
  cachedTracksCount: Int = 0,
  totalZeroGapHandoffs: Int = 0,
  totalLatencySavedMs: Long = 0L,
  onToggleGapless: () -> Unit = {},
  onToggleAutoCacheWhilePlaying: () -> Unit = {},
  onToggleLitePerformanceMode: () -> Unit = {},
  onSelectMaxCacheSizeMb: (Int) -> Unit = {},
  onClearCache: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  var confirmClearCache by remember { mutableStateOf(false) }
  val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    // 1. High-Priority In-Car Gapless Relay & Weak-Network Offline Cache Card
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(CarCyan.copy(alpha = 0.08f))
        .border(1.dp, CarCyan.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
        .padding(12.dp)
        .testTag("gapless_preload_card"),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f)
        ) {
          Icon(
            imageVector = Icons.Default.OfflineBolt,
            contentDescription = null,
            tint = CarCyan,
            modifier = Modifier.size(20.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Column {
            Text(
              text = stringResource(R.string.health_gapless_title),
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = CarTextPrimary
            )
            Text(
              text = stringResource(R.string.health_gapless_desc),
              fontSize = 10.sp,
              color = CarTextSecondary
            )
          }
        }

        Switch(
          checked = isGaplessEnabled,
          onCheckedChange = { onToggleGapless() },
          colors = SwitchDefaults.colors(
            checkedThumbColor = onPrimaryColor,
            checkedTrackColor = CarCyan,
            uncheckedThumbColor = CarTextSecondary,
            uncheckedTrackColor = CarSurfaceVariant
          ),
          modifier = Modifier.testTag("gapless_switch_toggle")
        )
      }

      // Auto-cache while playing toggle (边播边存整首曲目)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f)
        ) {
          Icon(
            imageVector = Icons.Default.CloudDownload,
            contentDescription = null,
            tint = CarGreen,
            modifier = Modifier.size(20.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Column {
            Text(
              text = stringResource(R.string.health_auto_cache_title),
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = CarTextPrimary
            )
            Text(
              text = stringResource(R.string.health_auto_cache_desc),
              fontSize = 10.sp,
              color = CarTextSecondary
            )
          }
        }

        Switch(
          checked = autoCacheWhilePlaying,
          onCheckedChange = { onToggleAutoCacheWhilePlaying() },
          colors = SwitchDefaults.colors(
            checkedThumbColor = onPrimaryColor,
            checkedTrackColor = CarGreen,
            uncheckedThumbColor = CarTextSecondary,
            uncheckedTrackColor = CarSurfaceVariant
          ),
          modifier = Modifier.testTag("auto_cache_switch_toggle")
        )
      }

      // Real-time Gapless Relay Status and Latency Saved
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        val statusText = when (preloadStatus) {
          is PreloadStatus.Idle -> if (isGaplessEnabled) {
            stringResource(R.string.health_preload_idle_ready)
          } else {
            stringResource(R.string.health_preload_idle_disabled)
          }
          is PreloadStatus.Preloading -> stringResource(
            R.string.health_preload_caching,
            preloadStatus.trackTitle,
            preloadStatus.progressPercent
          )
          is PreloadStatus.Ready -> stringResource(
            R.string.health_preload_ready,
            preloadStatus.trackTitle
          )
          is PreloadStatus.Error -> stringResource(
            R.string.health_preload_error,
            preloadStatus.reason
          )
        }

        Text(
          text = statusText,
          fontSize = 10.5.sp,
          color = if (preloadStatus is PreloadStatus.Ready) CarGreen else CarCyan,
          fontWeight = FontWeight.Medium,
          modifier = Modifier.weight(1f)
        )

        if (totalLatencySavedMs > 0) {
          val secondsSaved = String.format(Locale.getDefault(), "%.1f", totalLatencySavedMs / 1000f)
          Text(
            text = stringResource(R.string.health_latency_saved, secondsSaved),
            fontSize = 10.sp,
            color = CarAmber,
            fontWeight = FontWeight.SemiBold
          )
        }
      }

      // Configurable Cache Quota Selector (128MB ~ 4GB)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(CarSurfaceVariant.copy(alpha = 0.7f))
          .border(0.8.dp, CarBorder, RoundedCornerShape(8.dp))
          .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.Storage,
              contentDescription = null,
              tint = CarAmber,
              modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
              text = stringResource(R.string.health_cache_quota_label),
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = CarTextPrimary
            )
          }

          val formattedLimit = if (maxCacheSizeMb >= 1024) "${maxCacheSizeMb / 1024} GB" else "$maxCacheSizeMb MB"
          Text(
            text = stringResource(
              R.string.health_cache_usage_value,
              cacheSizeMb.toString(),
              formattedLimit,
              cachedTracksCount
            ),
            fontSize = 10.sp,
            color = CarCyan,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag("cache_usage_summary_text")
          )
        }

        FlowRow(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("cache_size_selector_row"),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          CarGaplessPreloadEngine.CACHE_SIZE_PRESETS_MB.forEach { presetMb ->
            val selected = (maxCacheSizeMb == presetMb)
            val label = if (presetMb >= 1024) "${presetMb / 1024}GB" else "${presetMb}MB"
            Box(
              modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (selected) CarCyan else Color.Transparent)
                .border(
                  width = 1.dp,
                  color = if (selected) CarCyan else CarBorder,
                  shape = RoundedCornerShape(6.dp)
                )
                .clickable { onSelectMaxCacheSizeMb(presetMb) }
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("cache_size_option_${presetMb}"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) onPrimaryColor else CarTextSecondary
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = stringResource(R.string.cloud_cache_lru_hint),
            fontSize = 9.5.sp,
            color = CarTextMuted,
            modifier = Modifier.weight(1f)
          )

          if (!confirmClearCache) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .clickable { confirmClearCache = true }
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .testTag("clear_audio_cache_btn")
            ) {
              Icon(
                imageVector = Icons.Default.DeleteSweep,
                contentDescription = stringResource(R.string.health_clear_cache_btn),
                tint = CarTextSecondary,
                modifier = Modifier.size(13.dp)
              )
              Spacer(modifier = Modifier.width(2.dp))
              Text(
                text = stringResource(R.string.health_clear_cache_btn),
                fontSize = 10.sp,
                color = CarTextSecondary,
                fontWeight = FontWeight.Medium
              )
            }
          } else {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = stringResource(R.string.common_cancel),
                fontSize = 10.sp,
                color = CarTextSecondary,
                modifier = Modifier
                  .clickable { confirmClearCache = false }
                  .padding(horizontal = 6.dp, vertical = 4.dp)
                  .testTag("cancel_clear_cache_btn")
              )
              Text(
                text = stringResource(R.string.cloud_cache_confirm_clear),
                fontSize = 10.sp,
                color = CarRed,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                  .clip(RoundedCornerShape(4.dp))
                  .background(CarRed.copy(alpha = 0.16f))
                  .clickable {
                    confirmClearCache = false
                    onClearCache()
                  }
                  .padding(horizontal = 8.dp, vertical = 4.dp)
                  .testTag("confirm_clear_cache_btn")
              )
            }
          }
        }
      }
    }

    // 2. Legacy Android 5.x / Low-RAM Head-Unit Lite Performance Mode Card
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(if (isLitePerformanceMode) CarAmber.copy(alpha = 0.09f) else CarSurfaceVariant)
        .border(
          width = 1.dp,
          color = if (isLitePerformanceMode) CarAmber.copy(alpha = 0.55f) else CarBorder,
          shape = RoundedCornerShape(10.dp)
        )
        .clickable { onToggleLitePerformanceMode() }
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .testTag("lite_performance_mode_card"),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f)
      ) {
        Icon(
          imageVector = Icons.Default.Speed,
          contentDescription = null,
          tint = if (isLitePerformanceMode) CarAmber else CarTextSecondary,
          modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = stringResource(R.string.health_lite_mode_title),
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = if (isLitePerformanceMode) CarAmber else CarTextPrimary
            )
            Spacer(modifier = Modifier.width(6.dp))
            val badgeText = when {
              isLitePerformanceMode -> stringResource(R.string.health_lite_badge_on)
              isLegacyHardwareDetected -> stringResource(R.string.health_lite_badge_recommended)
              else -> stringResource(R.string.health_lite_badge_standard)
            }
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(3.dp))
                .background(if (isLitePerformanceMode) CarAmber.copy(alpha = 0.2f) else CarBorder.copy(alpha = 0.45f))
                .padding(horizontal = 5.dp, vertical = 1.5.dp)
            ) {
              Text(
                text = badgeText,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = if (isLitePerformanceMode) CarAmber else CarTextSecondary
              )
            }
          }
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = stringResource(R.string.health_lite_mode_desc),
            fontSize = 10.sp,
            color = CarTextSecondary,
            lineHeight = 14.sp
          )
        }
      }

      Spacer(modifier = Modifier.width(8.dp))

      Switch(
        checked = isLitePerformanceMode,
        onCheckedChange = { onToggleLitePerformanceMode() },
        colors = SwitchDefaults.colors(
          checkedThumbColor = onPrimaryColor,
          checkedTrackColor = CarAmber,
          uncheckedThumbColor = CarTextSecondary,
          uncheckedTrackColor = CarSurfaceVariant
        ),
        modifier = Modifier.testTag("lite_performance_mode_switch")
      )
    }

    Text(
      text = stringResource(R.string.health_hw_section_title),
      fontSize = 11.sp,
      color = CarTextSecondary
    )

    OptimizationItem(
      title = stringResource(R.string.health_opt_ram_title),
      value = stringResource(R.string.health_opt_ram_value, health.usedRamMb, health.totalRamMb),
      detail = stringResource(R.string.health_opt_ram_detail),
      color = CarGreen
    )

    OptimizationItem(
      title = stringResource(R.string.health_opt_hw_title),
      value = health.hwDecoder,
      detail = stringResource(R.string.health_opt_hw_detail),
      color = CarCyan
    )

    OptimizationItem(
      title = stringResource(R.string.health_opt_safety_title),
      value = stringResource(R.string.health_opt_safety_value),
      detail = stringResource(R.string.health_opt_safety_detail),
      color = CarTextPrimary
    )
  }
}

@Composable
private fun OptimizationItem(
  title: String,
  value: String,
  detail: String,
  color: Color
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(8.dp))
      .background(CarSurfaceVariant)
      .border(0.8.dp, CarBorder, RoundedCornerShape(8.dp))
      .padding(10.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = CarTextPrimary
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = value,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = color
      )
    }

    Spacer(modifier = Modifier.height(3.dp))

    Text(
      text = detail,
      fontSize = 10.sp,
      color = CarTextMuted,
      lineHeight = 14.sp
    )
  }
}
