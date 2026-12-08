package com.liuyuanjun.sonpick.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.liuyuanjun.sonpick.ui.theme.LocalCarTheme
import kotlin.math.PI
import kotlin.math.sin

/**
 * Subtle, luxury automotive ambient wave backdrop.
 * Draws restrained layered silk-like sine waves and delicate hairline crests
 * synchronized with the active cabin theme without distracting from driving or lyrics.
 */
@Composable
fun CarAmbientWaveBackground(
  isPlaying: Boolean,
  isLiteMode: Boolean = false,
  modifier: Modifier = Modifier
) {
  val carTheme = LocalCarTheme.current
  val primary = carTheme.primary
  val accent = carTheme.accent
  val bg = carTheme.background
  val stealthFactor = if (carTheme.isStealthNightMode) 0.45f else 1f

  if (isLiteMode) {
    // Legacy head-unit Lite Mode: static single-pass atmospheric gradient with 0fps animation overhead
    Box(
      modifier = modifier
        .fillMaxSize()
        .background(bg)
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              primary.copy(alpha = 0.08f * stealthFactor),
              Color.Transparent
            ),
            center = Offset(w * 0.28f, h * 0.44f),
            radius = w * 0.46f
          ),
          radius = w * 0.46f,
          center = Offset(w * 0.28f, h * 0.44f)
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              accent.copy(alpha = 0.05f * stealthFactor),
              Color.Transparent
            ),
            center = Offset(w * 0.78f, h * 0.30f),
            radius = w * 0.40f
          ),
          radius = w * 0.40f,
          center = Offset(w * 0.78f, h * 0.30f)
        )
      }
    }
    return
  }

  // Only run 60fps infinite transition while actively playing; 0fps static backdrop when paused
  val phase = if (isPlaying) {
    val infiniteTransition = rememberInfiniteTransition(label = "ambient_wave_drift")
    val driftPhase by infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 18000, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "wave_phase"
    )
    driftPhase
  } else {
    0.4f
  }

  val waveSpecs = remember(primary, accent, stealthFactor) {
    listOf(
      WaveSpec(
        baseYRatio = 0.72f,
        amplitudeRatio = 0.048f,
        frequency = 1.6f,
        phaseOffset = 0.0f,
        fillAlpha = 0.045f * stealthFactor,
        strokeAlpha = 0.11f * stealthFactor,
        color = primary
      ),
      WaveSpec(
        baseYRatio = 0.79f,
        amplitudeRatio = 0.036f,
        frequency = 2.15f,
        phaseOffset = 1.9f,
        fillAlpha = 0.035f * stealthFactor,
        strokeAlpha = 0.085f * stealthFactor,
        color = accent
      ),
      WaveSpec(
        baseYRatio = 0.86f,
        amplitudeRatio = 0.028f,
        frequency = 1.3f,
        phaseOffset = 3.4f,
        fillAlpha = 0.05f * stealthFactor,
        strokeAlpha = 0.09f * stealthFactor,
        color = primary
      )
    )
  }
  val fillPath = remember { Path() }
  val linePath = remember { Path() }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(bg)
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      if (w <= 0f || h <= 0f) return@Canvas

      // 1. Soft atmospheric radial glow behind stage & controls
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            primary.copy(alpha = 0.08f * stealthFactor),
            Color.Transparent
          ),
          center = Offset(w * 0.28f, h * 0.44f),
          radius = w * 0.48f
        ),
        radius = w * 0.48f,
        center = Offset(w * 0.28f, h * 0.44f)
      )

      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            accent.copy(alpha = 0.055f * stealthFactor),
            Color.Transparent
          ),
          center = Offset(w * 0.78f, h * 0.30f),
          radius = w * 0.42f
        ),
        radius = w * 0.42f,
        center = Offset(w * 0.78f, h * 0.30f)
      )

      // 2. Three gentle layered wave ribbons across lower & mid backdrop
      val step = (w / 48f).coerceAtLeast(10f)
      waveSpecs.forEach { spec ->
        fillPath.reset()
        linePath.reset()
        val baseY = h * spec.baseYRatio
        val amp = h * spec.amplitudeRatio

        var x = 0f
        var started = false
        while (x <= w + step) {
          val clampedX = x.coerceAtMost(w)
          val normX = clampedX / w
          val y = baseY +
            sin(normX * (2.0 * PI) * spec.frequency + phase + spec.phaseOffset).toFloat() * amp +
            sin(normX * (2.0 * PI) * (spec.frequency * 0.5f) - phase * 0.6f).toFloat() * (amp * 0.45f)

          if (!started) {
            fillPath.moveTo(clampedX, h)
            fillPath.lineTo(clampedX, y)
            linePath.moveTo(clampedX, y)
            started = true
          } else {
            fillPath.lineTo(clampedX, y)
            linePath.lineTo(clampedX, y)
          }
          if (clampedX >= w) break
          x += step
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(
          path = fillPath,
          brush = Brush.verticalGradient(
            colors = listOf(
              spec.color.copy(alpha = spec.fillAlpha),
              Color.Transparent
            ),
            startY = baseY - amp,
            endY = h
          )
        )

        drawPath(
          path = linePath,
          color = spec.color.copy(alpha = spec.strokeAlpha),
          style = Stroke(width = 1.4f)
        )
      }
    }
  }
}

private data class WaveSpec(
  val baseYRatio: Float,
  val amplitudeRatio: Float,
  val frequency: Float,
  val phaseOffset: Float,
  val fillAlpha: Float,
  val strokeAlpha: Float,
  val color: Color
)
