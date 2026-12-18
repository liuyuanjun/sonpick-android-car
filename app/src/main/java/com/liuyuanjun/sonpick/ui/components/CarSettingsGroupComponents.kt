package com.liuyuanjun.sonpick.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.CarUiTokens
import com.liuyuanjun.sonpick.ui.theme.LocalIsLitePerformanceMode

/**
 * Crisp section heading above grouped settings cards.
 */
@Composable
fun SettingsSectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  trailing: (@Composable () -> Unit)? = null
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = title,
      fontSize = 11.5.sp,
      fontWeight = FontWeight.Bold,
      color = CarTextSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    if (trailing != null) {
      Spacer(modifier = Modifier.width(8.dp))
      trailing()
    }
  }
}

/**
 * Unified Material 3 grouped settings container. Consolidates related rows with subtle dividers
 * to dramatically reduce visual clutter and boost vertical density on car & mobile screens.
 */
@Composable
fun SettingsGroupCard(
  modifier: Modifier = Modifier,
  borderColor: Color = CarBorder.copy(alpha = 0.85f),
  backgroundColor: Color = if (LocalIsLitePerformanceMode.current) CarSurface else CarSurfaceVariant.copy(alpha = 0.62f),
  content: @Composable ColumnScope.() -> Unit
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(CarUiTokens.CardShape)
      .background(backgroundColor)
      .border(0.8.dp, borderColor, CarUiTokens.CardShape),
    content = content
  )
}

/**
 * Hairline divider separating rows inside a [SettingsGroupCard].
 */
@Composable
fun SettingsGroupDivider(modifier: Modifier = Modifier) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp)
      .height(0.6.dp)
      .background(CarBorder.copy(alpha = 0.72f))
  )
}

/**
 * Clean, noise-free grouped switch row with >= 56dp height (exceeding 48dp touch target)
 * and no redundant ON/OFF badge duplicating the Material 3 Switch state.
 */
@Composable
fun SettingsToggleRow(
  icon: ImageVector,
  title: String,
  description: String,
  checked: Boolean,
  accentColor: Color,
  onToggle: () -> Unit,
  rowTestTag: String? = null,
  switchTestTag: String? = null,
  inlineTag: String? = null,
  titleAccessory: (@Composable () -> Unit)? = null
) {
  val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 56.dp)
      .background(if (checked) accentColor.copy(alpha = 0.07f) else Color.Transparent)
      .clickable { onToggle() }
      .padding(horizontal = 12.dp, vertical = 9.dp)
      .then(if (rowTestTag != null) Modifier.testTag(rowTestTag) else Modifier),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f)
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .background(
            if (checked) accentColor.copy(alpha = 0.2f) else CarSurface,
            CircleShape
          ),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = if (checked) accentColor else CarTextSecondary,
          modifier = Modifier.size(18.dp)
        )
      }
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = title,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (checked) accentColor else CarTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          if (!inlineTag.isNullOrBlank()) {
            Box(
              modifier = Modifier
                .background(
                  if (checked) accentColor.copy(alpha = 0.18f) else CarSurface,
                  RoundedCornerShape(4.dp)
                )
                .padding(horizontal = 5.dp, vertical = 1.5.dp)
            ) {
              Text(
                text = inlineTag,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = if (checked) accentColor else CarTextSecondary,
                maxLines = 1
              )
            }
          }
          titleAccessory?.invoke()
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = description,
          fontSize = 11.sp,
          color = CarTextMuted,
          lineHeight = 14.5.sp,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    Spacer(modifier = Modifier.width(10.dp))

    Switch(
      checked = checked,
      onCheckedChange = { onToggle() },
      colors = SwitchDefaults.colors(
        checkedThumbColor = onPrimaryColor,
        checkedTrackColor = accentColor,
        uncheckedThumbColor = CarTextSecondary,
        uncheckedTrackColor = CarSurface
      ),
      modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
    )
  }
}
