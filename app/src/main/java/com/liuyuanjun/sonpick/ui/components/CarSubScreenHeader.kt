package com.liuyuanjun.sonpick.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarGreen
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.CarUiTokens
import com.liuyuanjun.sonpick.ui.theme.LocalCarTheme
import kotlinx.coroutines.delay

/**
 * Unified Single-Row Sub-Screen Header (44dp height, zero redundant subtitle rows).
 *
 * Hierarchy convention:
 * - Primary sub-screens reached directly from CarSideNavBar (Library, Private Cloud, Settings):
 *   set `showBackArrow = false` and show a compact `36dp` close icon (`×`) on the right.
 * - Secondary drill-down screens (WebDAV Config, Album/Artist detail):
 *   set `showBackArrow = true` so users clearly recognize level-up navigation.
 */
@Composable
fun CarSubScreenHeader(
  title: String,
  icon: ImageVector,
  iconTint: Color = LocalCarTheme.current.primary,
  showBackArrow: Boolean = false,
  onBack: (() -> Unit)? = null,
  backButtonTestTag: String? = null,
  showCloseButton: Boolean = !showBackArrow,
  onClose: (() -> Unit)? = null,
  closeButtonTestTag: String? = null,
  closeContentDescription: String? = null,
  leadingAccessory: (@Composable RowScope.() -> Unit)? = null,
  centerContent: (@Composable RowScope.() -> Unit)? = null,
  actions: (@Composable RowScope.() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(CarUiTokens.SubScreenHeaderHeight),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.weight(1f, fill = centerContent != null)
    ) {
      if (showBackArrow && onBack != null) {
        Box(
          modifier = Modifier
            .defaultMinSize(minWidth = CarUiTokens.MinTouchTarget, minHeight = CarUiTokens.SubScreenHeaderHeight)
            .clickable(onClick = onBack)
            .then(if (backButtonTestTag != null) Modifier.testTag(backButtonTestTag) else Modifier),
          contentAlignment = Alignment.CenterStart
        ) {
          Box(
            modifier = Modifier
              .size(CarUiTokens.HeaderActionVisualHeight)
              .clip(CarUiTokens.CardShape)
              .background(CarSurfaceVariant.copy(alpha = 0.88f))
              .border(0.8.dp, CarBorder.copy(alpha = 0.8f), CarUiTokens.CardShape),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.common_back_previous),
              tint = iconTint,
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = title,
          fontSize = CarUiTokens.PageTitleFontSize,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      leadingAccessory?.invoke(this)
      centerContent?.invoke(this)
    }

    if (actions != null || (showCloseButton && onClose != null)) {
      Spacer(modifier = Modifier.width(8.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        actions?.invoke(this)

        if (showCloseButton && onClose != null) {
          Box(
            modifier = Modifier
              .defaultMinSize(minWidth = CarUiTokens.MinTouchTarget, minHeight = CarUiTokens.SubScreenHeaderHeight)
              .clickable(onClick = onClose)
              .then(if (closeButtonTestTag != null) Modifier.testTag(closeButtonTestTag) else Modifier),
            contentAlignment = Alignment.CenterEnd
          ) {
            Box(
              modifier = Modifier
                .size(CarUiTokens.HeaderActionVisualHeight)
                .clip(CarUiTokens.CardShape)
                .background(CarSurfaceVariant.copy(alpha = 0.82f))
                .border(0.8.dp, CarBorder.copy(alpha = 0.75f), CarUiTokens.CardShape),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = closeContentDescription ?: stringResource(R.string.common_close),
                tint = CarTextSecondary,
                modifier = Modifier.size(17.dp)
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Compact header pill button (36dp visual height inside a 48dp accessible touch target).
 */
@Composable
fun CarHeaderActionButton(
  label: String,
  icon: ImageVector,
  containerColor: Color,
  contentColor: Color,
  borderColor: Color = Color.Transparent,
  enabled: Boolean = true,
  isLoading: Boolean = false,
  onClick: () -> Unit,
  testTag: String? = null,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .defaultMinSize(minHeight = CarUiTokens.SubScreenHeaderHeight)
      .clickable(enabled = enabled, onClick = onClick)
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    contentAlignment = Alignment.Center
  ) {
    Row(
      modifier = Modifier
        .height(CarUiTokens.HeaderActionVisualHeight)
        .clip(CarUiTokens.CardShape)
        .background(if (enabled) containerColor else containerColor.copy(alpha = 0.4f))
        .then(
          if (borderColor != Color.Transparent) {
            Modifier.border(0.8.dp, borderColor, CarUiTokens.CardShape)
          } else {
            Modifier
          }
        )
        .padding(horizontal = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      if (isLoading) {
        androidx.compose.material3.CircularProgressIndicator(
          color = contentColor,
          strokeWidth = 2.dp,
          modifier = Modifier.size(14.dp)
        )
      } else {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = contentColor,
          modifier = Modifier.size(15.dp)
        )
      }
      Text(
        text = label,
        fontSize = CarUiTokens.BodyLabelFontSize,
        fontWeight = FontWeight.Bold,
        color = contentColor,
        maxLines = 1
      )
    }
  }
}

/**
 * Auto-dismissing floating toast overlay (3 seconds default, manually dismissible).
 * Never consumes permanent layout height above lists.
 */
@Composable
fun CarAutoDismissToast(
  message: String?,
  accentColor: Color = CarGreen,
  durationMs: Long = 3000L,
  onDismiss: () -> Unit,
  testTag: String? = null,
  modifier: Modifier = Modifier
) {
  LaunchedEffect(message) {
    if (!message.isNullOrBlank()) {
      delay(durationMs)
      onDismiss()
    }
  }

  var retainedMessage by remember { mutableStateOf("") }
  if (!message.isNullOrBlank()) {
    retainedMessage = message
  }

  AnimatedVisibility(
    visible = !message.isNullOrBlank(),
    enter = slideInVertically(animationSpec = tween(180, easing = FastOutSlowInEasing)) { -it / 2 } +
      fadeIn(tween(140, easing = FastOutSlowInEasing)) +
      scaleIn(initialScale = 0.96f, animationSpec = tween(180, easing = FastOutSlowInEasing)),
    exit = slideOutVertically(animationSpec = tween(180, easing = FastOutSlowInEasing)) { -it / 2 } +
      fadeOut(tween(160, easing = FastOutSlowInEasing)) +
      scaleOut(targetScale = 0.96f, animationSpec = tween(180, easing = FastOutSlowInEasing)),
    modifier = modifier
  ) {
    val text = retainedMessage
    if (text.isBlank()) return@AnimatedVisibility
    Row(
      modifier = Modifier
        .clip(CarUiTokens.CardShape)
        .background(CarSurface.copy(alpha = 0.96f))
        .border(1.dp, accentColor.copy(alpha = 0.65f), CarUiTokens.CardShape)
        .padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Icon(
        imageVector = Icons.Default.Check,
        contentDescription = null,
        tint = accentColor,
        modifier = Modifier.size(15.dp)
      )
      Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = CarTextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false)
      )
      Box(
        modifier = Modifier
          .size(28.dp)
          .clip(CarUiTokens.ChipShape)
          .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = stringResource(R.string.common_dismiss_notice),
          tint = CarTextSecondary,
          modifier = Modifier.size(14.dp)
        )
      }
    }
  }
}
