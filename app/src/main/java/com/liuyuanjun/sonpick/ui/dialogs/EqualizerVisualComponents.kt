package com.liuyuanjun.sonpick.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBg
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarCyan
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.CarUiTokens
import com.liuyuanjun.sonpick.ui.theme.LocalCarTheme
import com.liuyuanjun.sonpick.ui.theme.LocalIsLitePerformanceMode
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Static (zero-animation-loop) Bézier frequency-response curve preview for the 5-band automotive EQ.
 * Redraws only when band gains or bypass state changes, making it 100% friendly to Android 5.1.1 Lite Mode.
 */
@Composable
fun EqResponseCurveCanvas(
  bands: List<Float>,
  isEqEnabled: Boolean,
  modifier: Modifier = Modifier
) {
  val carTheme = LocalCarTheme.current
  val isLiteMode = LocalIsLitePerformanceMode.current
  val curveColor = if (isEqEnabled) carTheme.primary else CarTextMuted
  val nodeHighlight = if (isEqEnabled) CarAmber else CarTextMuted
  val gridColor = CarBorder.copy(alpha = 0.7f)
  val zeroLineColor = CarTextSecondary.copy(alpha = 0.45f)
  val nodeBgColor = CarBg

  val safeBands = remember(bands, isEqEnabled) {
    if (!isEqEnabled) {
      List(5) { 0f }
    } else {
      List(5) { idx -> bands.getOrElse(idx) { 0f }.coerceIn(-12f, 12f) }
    }
  }
  val dash = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }
  val strokePath = remember { Path() }
  val fillPath = remember { Path() }

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(68.dp)
      .background(if (isLiteMode) CarSurface else CarSurface.copy(alpha = 0.72f), CarUiTokens.ChipShape)
      .border(1.dp, CarBorder.copy(alpha = 0.6f), CarUiTokens.ChipShape)
      .testTag("eq_curve_canvas")
  ) {
    val padH = 18.dp.toPx()
    val padV = 10.dp.toPx()
    val plotW = (size.width - padH * 2f).coerceAtLeast(1f)
    val plotH = (size.height - padV * 2f).coerceAtLeast(1f)
    val centerY = padV + plotH * 0.5f

    // +/- 6 dB dashed gridlines and 0 dB center reference
    val upperY = padV + plotH * 0.25f
    val lowerY = padV + plotH * 0.75f
    drawLine(gridColor, Offset(padH, upperY), Offset(size.width - padH, upperY), strokeWidth = 1f, pathEffect = dash)
    drawLine(gridColor, Offset(padH, lowerY), Offset(size.width - padH, lowerY), strokeWidth = 1f, pathEffect = dash)
    drawLine(zeroLineColor, Offset(padH, centerY), Offset(size.width - padH, centerY), strokeWidth = 1.2f)

    // Compute 5 band node points
    val points = safeBands.mapIndexed { idx, gainDb ->
      val x = padH + (idx.toFloat() / (safeBands.size - 1).toFloat()) * plotW
      val normalizedY = (-gainDb / 12f).coerceIn(-1f, 1f)
      val y = centerY + normalizedY * (plotH * 0.48f)
      Offset(x, y)
    }

    // Build smooth cubic Bézier path through the 5 frequency control points
    strokePath.reset()
    strokePath.moveTo(points.first().x, points.first().y)
    for (i in 0 until points.size - 1) {
      val p0 = points[i]
      val p1 = points[i + 1]
      val ctrlX = (p0.x + p1.x) * 0.5f
      strokePath.cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
    }

    // Subtle vertical gradient fill between curve and 0 dB center axis
    fillPath.reset()
    fillPath.addPath(strokePath)
    fillPath.lineTo(points.last().x, centerY)
    fillPath.lineTo(points.first().x, centerY)
    fillPath.close()
    drawPath(
      path = fillPath,
      brush = Brush.verticalGradient(
        colors = listOf(
          curveColor.copy(alpha = if (isEqEnabled) 0.28f else 0.08f),
          curveColor.copy(alpha = 0.02f)
        ),
        startY = padV,
        endY = size.height - padV
      )
    )

    drawPath(
      path = strokePath,
      color = curveColor,
      style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
    )

    // Draw frequency anchor nodes
    points.forEachIndexed { idx, pt ->
      val isBoosted = abs(safeBands[idx]) >= 0.1f
      val nodeColor = if (isBoosted) nodeHighlight else curveColor
      drawCircle(
        color = nodeBgColor,
        radius = 4.6.dp.toPx(),
        center = pt
      )
      drawCircle(
        color = nodeColor,
        radius = 3.2.dp.toPx(),
        center = pt
      )
    }
  }
}

/**
 * Compact DSP slider row for hardware effects (BassBoost / 3D Virtualizer / Loudness Enhancer).
 */
@Composable
fun DspEffectSliderRow(
  label: String,
  valueText: String,
  value: Float,
  enabled: Boolean,
  accentColor: Color,
  sliderTag: String,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier
) {
  val effectiveAccent = if (enabled) accentColor else CarTextMuted
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = label,
      fontSize = 11.sp,
      fontWeight = FontWeight.SemiBold,
      color = if (enabled) CarTextPrimary else CarTextMuted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.width(56.dp)
    )
    Slider(
      value = value.coerceIn(0f, 1f),
      onValueChange = onValueChange,
      enabled = enabled,
      valueRange = 0f..1f,
      colors = SliderDefaults.colors(
        thumbColor = effectiveAccent,
        activeTrackColor = effectiveAccent,
        inactiveTrackColor = CarSurfaceVariant,
        disabledThumbColor = CarTextMuted,
        disabledActiveTrackColor = CarTextMuted.copy(alpha = 0.4f)
      ),
      modifier = Modifier
        .weight(1f)
        .testTag(sliderTag)
    )
    Text(
      text = valueText,
      fontSize = 11.sp,
      fontFamily = FontFamily.Monospace,
      fontWeight = FontWeight.Bold,
      color = if (enabled && value > 0.01f) effectiveAccent else CarTextMuted,
      modifier = Modifier.width(52.dp)
    )
  }
}

/**
 * Mature automotive Cabin Soundstage & Listening Position selector (inspired by Tesla / Li Auto / NIO):
 * - One-tap Driver Focus / Center Balanced / Passenger Focus presets (safe while driving)
 * - Stylized top-down cabin seat map displaying the live acoustic sweet-spot crosshair
 * - Fine L/R balance slider below for ±100% precision
 */
@Composable
fun CabinSoundstageCard(
  stereoBalance: Float,
  onSetStereoBalance: (Float) -> Unit,
  modifier: Modifier = Modifier
) {
  val carTheme = LocalCarTheme.current
  val themePrimary = carTheme.primary
  val onAccentContent = MaterialTheme.colorScheme.onPrimary

  val clampedBalance = stereoBalance.coerceIn(-1f, 1f)
  val balancePercent = (clampedBalance * 100f).roundToInt()
  val balanceLabel = when {
    abs(balancePercent) <= 3 -> stringResource(R.string.settings_stereo_balance_center)
    balancePercent < 0 -> stringResource(R.string.settings_stereo_balance_driver, abs(balancePercent))
    else -> stringResource(R.string.settings_stereo_balance_passenger, balancePercent)
  }

  val isDriverFocus = clampedBalance <= -0.20f
  val isCenterFocus = abs(clampedBalance) < 0.20f
  val isPassengerFocus = clampedBalance >= 0.20f

  val isLiteMode = LocalIsLitePerformanceMode.current
  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(
        if (isLiteMode) CarSurface else CarSurfaceVariant.copy(alpha = 0.65f),
        CarUiTokens.CardShape
      )
      .border(1.dp, CarBorder, CarUiTokens.CardShape)
      .padding(CarUiTokens.CardInnerPadding),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    // Header row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Default.SurroundSound,
          contentDescription = null,
          tint = themePrimary,
          modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = stringResource(R.string.settings_stereo_balance_title),
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = balanceLabel,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = themePrimary
        )
        if (abs(balancePercent) > 3) {
          Spacer(modifier = Modifier.width(8.dp))
          Box(
            modifier = Modifier
              .background(CarSurface, RoundedCornerShape(6.dp))
              .border(1.dp, CarBorder, RoundedCornerShape(6.dp))
              .clickable { onSetStereoBalance(0f) }
              .padding(horizontal = 8.dp, vertical = 4.dp)
              .testTag("eq_balance_center_btn")
          ) {
            Text(
              text = stringResource(R.string.eq_balance_reset_center),
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = CarTextPrimary
            )
          }
        }
      }
    }

    // One-tap Listening Position Presets + Top-Down Cabin Acoustic Focus Map
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      // Stylized compact top-down cabin silhouette showing acoustic focal point
      CabinSweetSpotVisualizer(
        balance = clampedBalance,
        accentColor = themePrimary,
        modifier = Modifier
          .width(96.dp)
          .height(52.dp)
      )

      // 3 One-tap Seat Focus Pills (min 48dp touch height)
      Row(
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        SoundFocusPresetChip(
          label = stringResource(R.string.settings_stereo_driver_preset),
          selected = isDriverFocus,
          accentColor = themePrimary,
          onAccentContent = onAccentContent,
          onClick = { onSetStereoBalance(-0.35f) },
          modifier = Modifier
            .weight(1f)
            .testTag("eq_focus_driver_btn")
        )
        SoundFocusPresetChip(
          label = stringResource(R.string.settings_stereo_center_preset),
          selected = isCenterFocus,
          accentColor = themePrimary,
          onAccentContent = onAccentContent,
          onClick = { onSetStereoBalance(0f) },
          modifier = Modifier
            .weight(1f)
            .testTag("eq_focus_center_btn")
        )
        SoundFocusPresetChip(
          label = stringResource(R.string.settings_stereo_passenger_preset),
          selected = isPassengerFocus,
          accentColor = themePrimary,
          onAccentContent = onAccentContent,
          onClick = { onSetStereoBalance(0.35f) },
          modifier = Modifier
            .weight(1f)
            .testTag("eq_focus_passenger_btn")
        )
      }
    }

    // Fine L/R Balance Slider
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = stringResource(R.string.eq_balance_left_short),
        fontSize = 10.5.sp,
        color = CarTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.width(48.dp)
      )
      Slider(
        value = clampedBalance,
        onValueChange = { raw ->
          val snapped = if (abs(raw) < 0.06f) 0f else raw
          onSetStereoBalance(snapped)
        },
        valueRange = -1f..1f,
        colors = SliderDefaults.colors(
          thumbColor = CarCyan,
          activeTrackColor = CarCyan,
          inactiveTrackColor = CarBg
        ),
        modifier = Modifier
          .weight(1f)
          .testTag("eq_stereo_balance_slider")
      )
      Text(
        text = stringResource(R.string.eq_balance_right_short),
        fontSize = 10.5.sp,
        color = CarTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.width(48.dp)
      )
    }
  }
}

@Composable
private fun SoundFocusPresetChip(
  label: String,
  selected: Boolean,
  accentColor: Color,
  onAccentContent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .defaultMinSize(minHeight = CarUiTokens.MinTouchTarget)
      .background(if (selected) accentColor else CarBg, CarUiTokens.ChipShape)
      .border(
        width = 1.dp,
        color = if (selected) accentColor else CarBorder,
        shape = CarUiTokens.ChipShape
      )
      .clickable(onClick = onClick)
      .padding(horizontal = 6.dp, vertical = 6.dp),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = label,
      fontSize = 11.5.sp,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = if (selected) onAccentContent else CarTextPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun CabinSweetSpotVisualizer(
  balance: Float,
  accentColor: Color,
  modifier: Modifier = Modifier
) {
  val seatColor = CarSurfaceVariant
  val outlineColor = CarBorder
  val seatOutline = CarTextMuted.copy(alpha = 0.55f)

  Canvas(
    modifier = modifier
      .background(CarBg, CarUiTokens.ChipShape)
      .border(1.dp, outlineColor, CarUiTokens.ChipShape)
      .testTag("eq_cabin_stage_visualizer")
  ) {
    val w = size.width
    val h = size.height
    val seatW = w * 0.24f
    val seatH = h * 0.54f
    val seatY = h * 0.24f

    // Front dashboard arc line
    drawLine(
      color = seatOutline,
      start = Offset(w * 0.14f, h * 0.12f),
      end = Offset(w * 0.86f, h * 0.12f),
      strokeWidth = 1.4.dp.toPx(),
      cap = StrokeCap.Round
    )

    // Left (Driver) & Right (Passenger) seat silhouettes
    drawRoundRect(
      color = seatColor,
      topLeft = Offset(w * 0.16f, seatY),
      size = Size(seatW, seatH),
      cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
    )
    drawRoundRect(
      color = seatColor,
      topLeft = Offset(w * 0.60f, seatY),
      size = Size(seatW, seatH),
      cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
    )

    // Acoustic sweet-spot glowing crosshair moving smoothly from left (-1) to right (+1)
    val focalX = w * (0.50f + balance.coerceIn(-1f, 1f) * 0.28f)
    val focalY = h * 0.50f
    drawCircle(
      color = accentColor.copy(alpha = 0.18f),
      radius = 16.dp.toPx(),
      center = Offset(focalX, focalY)
    )
    drawCircle(
      color = accentColor.copy(alpha = 0.42f),
      radius = 9.dp.toPx(),
      center = Offset(focalX, focalY),
      style = Stroke(width = 1.2.dp.toPx())
    )
    drawCircle(
      color = accentColor,
      radius = 3.5.dp.toPx(),
      center = Offset(focalX, focalY)
    )
  }
}

/**
 * Modal dialog for naming and saving the current EQ & DSP settings as a reusable custom preset.
 */
@Composable
fun SaveCustomEqPresetDialog(
  onSave: (String) -> Unit,
  onDismiss: () -> Unit
) {
  var presetName by remember { mutableStateOf("") }
  val onAccentContent = MaterialTheme.colorScheme.onPrimary
  val suggestions = listOf(
    stringResource(R.string.eq_save_suggestion_1),
    stringResource(R.string.eq_save_suggestion_2),
    stringResource(R.string.eq_save_suggestion_3)
  )

  CarDialogContainer(
    onDismissRequest = onDismiss,
    maxWidth = 420.dp,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Default.BookmarkAdd,
          contentDescription = null,
          tint = CarAmber,
          modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.eq_save_dialog_title),
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
      }
    },
    actions = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = CarUiTokens.MinTouchTarget)
      ) {
        Text(stringResource(R.string.common_cancel), color = CarTextSecondary)
      }
      Button(
        onClick = {
          val trimmed = presetName.trim()
          if (trimmed.isNotBlank()) {
            onSave(trimmed)
            onDismiss()
          }
        },
        enabled = presetName.trim().isNotBlank(),
        colors = ButtonDefaults.buttonColors(
          containerColor = CarAmber,
          contentColor = onAccentContent
        ),
        shape = CarUiTokens.ChipShape,
        modifier = Modifier
          .heightIn(min = CarUiTokens.MinTouchTarget)
          .testTag("eq_save_dialog_confirm_btn")
      ) {
        Text(stringResource(R.string.common_save), fontWeight = FontWeight.Bold)
      }
    }
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = presetName,
        onValueChange = { presetName = it.take(18) },
        singleLine = true,
        label = { Text(stringResource(R.string.eq_save_dialog_label), fontSize = 12.sp) },
        placeholder = { Text(stringResource(R.string.eq_save_dialog_hint), fontSize = 12.sp) },
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = CarAmber,
          unfocusedBorderColor = CarBorder,
          focusedTextColor = CarTextPrimary,
          unfocusedTextColor = CarTextPrimary,
          focusedLabelColor = CarAmber,
          unfocusedLabelColor = CarTextSecondary
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("eq_save_dialog_name_input")
      )

      Text(
        text = stringResource(R.string.eq_save_suggestions_label),
        fontSize = 11.sp,
        color = CarTextSecondary
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        suggestions.forEach { tag ->
          Box(
            modifier = Modifier
              .weight(1f)
              .defaultMinSize(minHeight = 40.dp)
              .background(CarSurfaceVariant, CarUiTokens.ChipShape)
              .border(BorderStroke(1.dp, CarBorder), CarUiTokens.ChipShape)
              .clickable { presetName = tag }
              .padding(horizontal = 6.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = tag,
              fontSize = 11.sp,
              color = CarTextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    }
  }
}
