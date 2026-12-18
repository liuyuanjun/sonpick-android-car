package com.liuyuanjun.sonpick.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import com.liuyuanjun.sonpick.ui.theme.CoverBackdropPalette

/**
 * Full-bleed diffused album-cover atmospheric backdrop for the "Cover Ambience" player skin.
 *
 * Performance architecture (API 21+ / legacy head-unit safe):
 * - Zero 60fps continuous animations while playing (0fps GPU idle draw after transition).
 * - Uses hardware-accelerated linear & radial gradient blooms instead of RenderEffect blur
 *   so Android 5.0–15 devices render identically with negligible GPU fill cost.
 * - Normal mode smoothly cross-fades colors over 550ms on track switches; Lite Mode cuts
 *   instantly and collapses to a single-pass pre-darkened linear gradient (1x fill vs 6x overdraw)
 *   for silky frame pacing on low-RAM Mali/PowerVR legacy head units.
 */
@Composable
fun CarCoverAmbienceBackground(
  backdrop: CoverBackdropPalette,
  isPortrait: Boolean = false,
  isStealthNightMode: Boolean = false,
  isLiteMode: Boolean = false,
  previousBackdrop: CoverBackdropPalette? = null,
  nextBackdrop: CoverBackdropPalette? = null,
  swipeProgressProvider: (() -> Float)? = null,
  modifier: Modifier = Modifier
) {
  val animSpec = tween<Color>(durationMillis = 550, easing = FastOutSlowInEasing)
  val baseLeftColor = if (isLiteMode) backdrop.leftColor else animateColorAsState(backdrop.leftColor, animSpec, label = "cover_bg_left").value
  val baseCenterColor = if (isLiteMode) backdrop.centerColor else animateColorAsState(backdrop.centerColor, animSpec, label = "cover_bg_center").value
  val baseRightColor = if (isLiteMode) backdrop.rightColor else animateColorAsState(backdrop.rightColor, animSpec, label = "cover_bg_right").value
  val baseBottomColor = if (isLiteMode) backdrop.bottomColor else animateColorAsState(backdrop.bottomColor, animSpec, label = "cover_bg_bottom").value

  Box(
    modifier = modifier
      .fillMaxSize()
      .testTag("cover_ambience_background")
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      if (w <= 0f || h <= 0f) return@Canvas

      // Lite Mode: single opaque pre-darkened gradient pass (eliminates 5 extra full-screen GPU overdraw passes)
      if (isLiteMode) {
        val topDim = if (isStealthNightMode) 0.42f else 0.12f
        val midDim = if (isStealthNightMode) 0.36f else 0.10f
        val bottomDim = if (isStealthNightMode) 0.56f else 0.22f
        if (isPortrait) {
          drawRect(
            brush = Brush.verticalGradient(
              0.0f to lerp(baseLeftColor, Color.Black, topDim),
              0.48f to lerp(baseBottomColor, Color.Black, midDim),
              1.0f to lerp(baseRightColor, Color.Black, bottomDim)
            )
          )
        } else {
          drawRect(
            brush = Brush.horizontalGradient(
              0.0f to lerp(baseLeftColor, Color.Black, topDim),
              0.46f to lerp(baseCenterColor, Color.Black, midDim),
              1.0f to lerp(baseRightColor, Color.Black, bottomDim)
            )
          )
        }
        return@Canvas
      }

      val swipeProgress = swipeProgressProvider?.invoke() ?: 0f
      val absProgress = kotlin.math.abs(swipeProgress).coerceIn(0f, 1f)
      val targetBackdrop = when {
        absProgress <= 0.02f -> null
        swipeProgress < 0f -> nextBackdrop
        else -> previousBackdrop
      }
      val leftColor = if (targetBackdrop != null) lerp(baseLeftColor, targetBackdrop.leftColor, absProgress) else baseLeftColor
      val centerColor = if (targetBackdrop != null) lerp(baseCenterColor, targetBackdrop.centerColor, absProgress) else baseCenterColor
      val rightColor = if (targetBackdrop != null) lerp(baseRightColor, targetBackdrop.rightColor, absProgress) else baseRightColor
      val bottomColor = if (targetBackdrop != null) lerp(baseBottomColor, targetBackdrop.bottomColor, absProgress) else baseBottomColor

      if (isPortrait) {
        // Portrait vertical canvas: smooth warm/cool cover-bottom dominance with soft upper/lower depth
        drawRect(
          brush = Brush.verticalGradient(
            0.0f to leftColor,
            0.46f to bottomColor,
            0.78f to centerColor,
            1.0f to rightColor
          )
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              centerColor.copy(alpha = 0.48f),
              Color.Transparent
            ),
            center = Offset(w * 0.50f, h * 0.64f),
            radius = maxOf(w, h) * 0.62f
          ),
          radius = maxOf(w, h) * 0.62f,
          center = Offset(w * 0.50f, h * 0.64f)
        )
      } else {
        // Landscape car head-unit canvas: uninterrupted horizontal 3-zone cover diffusion
        drawRect(
          brush = Brush.horizontalGradient(
            0.0f to leftColor,
            0.46f to centerColor,
            1.0f to rightColor
          )
        )

        // Organic radial color blooms that recreate soft wide-radius lens blur without RenderEffect
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              centerColor.copy(alpha = 0.62f),
              Color.Transparent
            ),
            center = Offset(w * 0.44f, h * 0.46f),
            radius = w * 0.48f
          ),
          radius = w * 0.48f,
          center = Offset(w * 0.44f, h * 0.46f)
        )

        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              leftColor.copy(alpha = 0.55f),
              Color.Transparent
            ),
            center = Offset(w * 0.14f, h * 0.30f),
            radius = w * 0.42f
          ),
          radius = w * 0.42f,
          center = Offset(w * 0.14f, h * 0.30f)
        )

        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              rightColor.copy(alpha = 0.58f),
              Color.Transparent
            ),
            center = Offset(w * 0.88f, h * 0.56f),
            radius = w * 0.46f
          ),
          radius = w * 0.46f,
          center = Offset(w * 0.88f, h * 0.56f)
        )
      }

      // Subtle atmospheric scrim for crisp white lyric & icon contrast (stronger in Stealth Night Mode)
      val topScrimAlpha = if (isStealthNightMode) 0.42f else 0.10f
      val bottomScrimAlpha = if (isStealthNightMode) 0.58f else 0.24f
      drawRect(
        brush = Brush.verticalGradient(
          0.0f to Color.Black.copy(alpha = topScrimAlpha),
          0.50f to Color.Black.copy(alpha = if (isStealthNightMode) 0.36f else 0.08f),
          1.0f to Color.Black.copy(alpha = bottomScrimAlpha)
        )
      )
    }
  }
}
