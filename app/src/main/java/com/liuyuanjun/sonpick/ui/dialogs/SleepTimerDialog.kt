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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarCyan
import com.liuyuanjun.sonpick.ui.theme.CarRed
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary

/**
 * 车载睡眠定时器对话框。
 *
 * 允许用户选择倒计时时长，到期后自动淡出暂停播放。
 * 适用于夜间驾驶、停车休息、露营等场景。
 *
 * @param remainingMinutes 当前剩余倒计时分钟数
 * @param isTimerActive 定时器是否处于激活状态
 * @param onSetTimer 选择定时时长（分钟）后的回调
 * @param onCancelTimer 取消当前定时的回调
 * @param onDismiss 关闭对话框的回调
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerDialog(
  remainingMinutes: Int,
  isTimerActive: Boolean,
  onSetTimer: (Int) -> Unit,
  onCancelTimer: () -> Unit,
  onDismiss: () -> Unit
) {
  CarDialogContainer(
    onDismissRequest = onDismiss,
    title = {
      // 标题栏
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.Bedtime,
            contentDescription = null,
            tint = CarCyan,
            modifier = Modifier.padding(end = 8.dp)
          )
          Text(
            text = stringResource(R.string.sleep_dialog_title),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(
            Icons.Default.Close,
            contentDescription = stringResource(R.string.common_close),
            tint = CarTextSecondary
          )
        }
      }
    },
    actions = {}
  ) {
    SleepTimerSettingsContent(
      remainingMinutes = remainingMinutes,
      isTimerActive = isTimerActive,
      onSetTimer = onSetTimer,
      onCancelTimer = onCancelTimer,
      modifier = Modifier.fillMaxWidth()
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSettingsContent(
  remainingMinutes: Int,
  isTimerActive: Boolean,
  onSetTimer: (Int) -> Unit,
  onCancelTimer: () -> Unit,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
  ) {
    // 当前状态
    if (isTimerActive) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(CarAmber.copy(alpha = 0.12f))
          .border(1.dp, CarAmber.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
          .padding(12.dp)
          .testTag("sleep_timer_active_banner"),
        contentAlignment = Alignment.Center
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Timer, contentDescription = null, tint = CarAmber)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.sleep_remaining_minutes, remainingMinutes),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = CarAmber
          )
        }
      }
      Spacer(modifier = Modifier.height(10.dp))

      // 取消按钮
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 48.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(CarRed.copy(alpha = 0.12f))
          .clickable { onCancelTimer() }
          .padding(12.dp)
          .testTag("sleep_timer_cancel_btn"),
        contentAlignment = Alignment.Center
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.TimerOff, contentDescription = null, tint = CarRed)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            stringResource(R.string.sleep_cancel_timer),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = CarRed
          )
        }
      }
    } else {
      Text(
        text = stringResource(R.string.sleep_dialog_subtitle),
        fontSize = 12.sp,
        color = CarTextMuted
      )
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 时长选择按钮
    Text(
      text = stringResource(R.string.sleep_quick_durations),
      fontSize = 12.sp,
      fontWeight = FontWeight.Bold,
      color = CarTextSecondary
    )
    Spacer(modifier = Modifier.height(8.dp))

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      listOf(10, 15, 20, 30, 45, 60, 90, 120).forEach { minutes ->
        val label = when {
          minutes >= 60 && minutes % 60 > 0 -> stringResource(
            R.string.sleep_hours_minutes_full,
            minutes / 60,
            minutes % 60
          )
          minutes >= 60 -> stringResource(R.string.sleep_hours_full, minutes / 60)
          else -> stringResource(R.string.sleep_minutes_full, minutes)
        }
        val isSelected = isTimerActive && remainingMinutes == minutes
        Box(
          modifier = Modifier
            .defaultMinSize(minWidth = 68.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) CarAmber.copy(alpha = 0.22f) else CarSurfaceVariant)
            .border(
              width = 1.dp,
              color = if (isSelected) CarAmber else CarSurfaceVariant,
              shape = RoundedCornerShape(10.dp)
            )
            .clickable { onSetTimer(minutes) }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("sleep_timer_option_$minutes"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) CarAmber else CarTextPrimary
          )
        }
      }
    }
  }
}
