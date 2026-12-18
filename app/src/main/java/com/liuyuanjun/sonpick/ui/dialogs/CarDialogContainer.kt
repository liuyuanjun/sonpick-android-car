package com.liuyuanjun.sonpick.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.LocalIsLitePerformanceMode

/**
 * Android 11+ Safe Custom Dialog Shell.
 *
 * Replaces Material3 AlertDialog default platform-width & theme-inherited foreground colors
 * with an explicit opaque dark Surface, CompositionLocalProvider(LocalContentColor),
 * and bounded scrollable body area so text never becomes invisible or clipped on Android 11 phones.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CarDialogContainer(
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  maxWidth: Dp = 560.dp,
  maxHeight: Dp = 620.dp,
  title: @Composable () -> Unit,
  actions: @Composable () -> Unit,
  content: @Composable BoxScope.() -> Unit
) {
  val isLiteMode = LocalIsLitePerformanceMode.current
  Dialog(
    onDismissRequest = onDismissRequest,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = true
    )
  ) {
    Surface(
      modifier = modifier
        .padding(horizontal = 16.dp, vertical = 20.dp)
        .imePadding()
        .widthIn(max = maxWidth)
        .fillMaxWidth()
        .heightIn(max = maxHeight),
      shape = RoundedCornerShape(16.dp),
      color = CarSurface,
      contentColor = CarTextPrimary,
      border = BorderStroke(1.dp, CarBorder),
      tonalElevation = 0.dp,
      shadowElevation = if (isLiteMode) 0.dp else 12.dp
    ) {
      CompositionLocalProvider(LocalContentColor provides CarTextPrimary) {
        ProvideTextStyle(value = TextStyle(color = CarTextPrimary)) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(20.dp)
          ) {
            Box(modifier = Modifier.fillMaxWidth()) {
              title()
            }

            Spacer(modifier = Modifier.height(14.dp))

            Box(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
            ) {
              content()
            }

            Spacer(modifier = Modifier.height(16.dp))

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              actions()
            }
          }
        }
      }
    }
  }
}
