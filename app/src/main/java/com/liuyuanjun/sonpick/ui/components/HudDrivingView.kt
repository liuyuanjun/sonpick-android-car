package com.liuyuanjun.sonpick.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.engine.CarDrivingTelemetry
import com.liuyuanjun.sonpick.engine.CarSpeedProvider
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBg
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarGreen
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.CarUiTokens
import com.liuyuanjun.sonpick.ui.theme.LocalCarTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 车载 HUD 纯净驾驶座舱视图：
 * 左侧：实时时间 + 高精度动态罗盘速度表盘 + GPS 航向/海拔高可信度双指标卡片
 * 右侧：盲操级超大播控中心（专辑微缩封面 + 歌名 + 超大触控切歌/播停键）
 */
@Composable
fun HudDrivingView(
  mediaItem: MediaItem,
  isPlaying: Boolean,
  simulatedSpeedKmh: Int,
  telemetry: CarDrivingTelemetry = CarDrivingTelemetry(speedKmh = simulatedSpeedKmh),
  isLiteMode: Boolean = false,
  onPlayPauseToggle: () -> Unit,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  modifier: Modifier = Modifier
) {
  val theme = LocalCarTheme.current
  val themePrimary = theme.primary
  val effectiveSpeed = if (telemetry.speedKmh > 0) telemetry.speedKmh else simulatedSpeedKmh
  val bearing = telemetry.bearingDegrees
  val altitude = telemetry.altitudeMeters

  // Live 1-second system clock (100% reliable on every head unit)
  var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(Unit) {
    while (true) {
      nowMillis = System.currentTimeMillis()
      val nextSecondDelay = (1000L - (nowMillis % 1000L)).coerceIn(250L, 1000L)
      delay(nextSecondDelay)
    }
  }
  val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
  val datePattern = stringResource(R.string.hud_date_format)
  val dateFormatter = remember(datePattern) { SimpleDateFormat(datePattern, Locale.getDefault()) }
  val clockTimeText = remember(nowMillis / 1000L) { timeFormatter.format(Date(nowMillis)) }
  val clockDateText = remember(nowMillis / 60000L, datePattern) { dateFormatter.format(Date(nowMillis)) }

  // Continuous unwrapped compass angle so 359° -> 0° rotates smoothly along shortest arc
  var continuousBearingTarget by remember { mutableFloatStateOf(bearing ?: 0f) }
  LaunchedEffect(bearing) {
    if (bearing != null) {
      val delta = CarSpeedProvider.shortestAngleDelta(continuousBearingTarget, bearing)
      continuousBearingTarget += delta
    }
  }
  val targetSpeedFraction = (effectiveSpeed / 140f).coerceIn(0f, 1f)
  val animatedBearing = if (isLiteMode) {
    continuousBearingTarget
  } else {
    animateFloatAsState(
      targetValue = continuousBearingTarget,
      animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
      label = "hud_compass_bearing"
    ).value
  }
  val animatedSpeedFraction = if (isLiteMode) {
    targetSpeedFraction
  } else {
    animateFloatAsState(
      targetValue = targetSpeedFraction,
      animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
      label = "hud_speed_arc"
    ).value
  }

  val gpsStatusText = when {
    telemetry.hasGpsFix && telemetry.accuracyMeters != null ->
      "GPS ±${telemetry.accuracyMeters.roundToInt()}m"
    telemetry.hasGpsFix -> stringResource(R.string.hud_gps_locked)
    telemetry.hasLocationPermission -> stringResource(R.string.hud_gps_searching)
    else -> stringResource(R.string.hud_gps_no_permission)
  }
  val gpsStatusColor = when {
    telemetry.hasGpsFix -> CarGreen
    telemetry.hasLocationPermission -> CarAmber
    else -> CarTextMuted
  }

  Row(
    modifier = modifier
      .fillMaxSize()
      .background(CarBg)
      .padding(horizontal = CarUiTokens.PageHorizontalPaddingWide, vertical = 12.dp)
      .testTag("hud_driving_view"),
    verticalAlignment = Alignment.CenterVertically
  ) {
    // Left Half: Automotive Cockpit Cluster (Clock + Dynamic Compass-Speed Dial + Altitude/Heading)
    Column(
      modifier = Modifier
        .weight(0.50f)
        .fillMaxSize()
        .then(
          if (isLiteMode) Modifier.background(CarSurface, CarUiTokens.ContainerShape)
          else Modifier.background(
            Brush.verticalGradient(colors = listOf(CarSurface, CarBg)),
            CarUiTokens.ContainerShape
          )
        )
        .border(1.dp, CarBorder.copy(alpha = 0.85f), CarUiTokens.ContainerShape)
        .padding(horizontal = 14.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top Row: Crisp Real-Time Clock + GPS Fix Pill
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.Bottom,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.testTag("hud_clock_readout")
        ) {
          Text(
            text = clockTimeText,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            color = CarTextPrimary,
            lineHeight = 24.sp
          )
          Text(
            text = clockDateText,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = CarTextSecondary,
            modifier = Modifier.padding(bottom = 2.dp)
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .background(gpsStatusColor.copy(alpha = 0.14f), CarUiTokens.ChipShape)
            .border(0.7.dp, gpsStatusColor.copy(alpha = 0.45f), CarUiTokens.ChipShape)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("hud_gps_status")
        ) {
          Icon(
            imageVector = if (telemetry.hasGpsFix) Icons.Default.GpsFixed else Icons.Default.GpsNotFixed,
            contentDescription = stringResource(R.string.hud_gps_status_cd),
            tint = gpsStatusColor,
            modifier = Modifier.size(13.dp)
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = gpsStatusText,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = gpsStatusColor,
            maxLines = 1
          )
        }
      }

      // Center Hero: Dynamic Rotating Compass Ring + Speedometer Dial
      BoxWithConstraints(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
      ) {
        val dialSize = minOf(maxWidth, maxHeight).coerceIn(148.dp, 248.dp)
        val hasBearing = bearing != null
        val ringBgColor = CarSurfaceVariant
        val ringTickMuted = CarTextMuted
        val ringTickBright = CarTextSecondary

        Box(
          modifier = Modifier
            .size(dialSize)
            .testTag("hud_compass_dial"),
          contentAlignment = Alignment.Center
        ) {
          val amberColor = CarAmber
          val pointerPath = remember { Path() }
          Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Outer ambient cockpit halo (skipped in Lite Mode to avoid radial gradient fill overhead)
            if (!isLiteMode) {
              drawCircle(
                brush = Brush.radialGradient(
                  colors = listOf(
                    themePrimary.copy(alpha = 0.14f),
                    ringBgColor.copy(alpha = 0.35f),
                    Color.Transparent
                  ),
                  center = center,
                  radius = radius
                ),
                radius = radius,
                center = center
              )
            }

            // Inner dark instrument face
            drawCircle(
              color = if (isLiteMode) ringBgColor else ringBgColor.copy(alpha = 0.72f),
              radius = radius * 0.78f,
              center = center
            )

            // Rotating compass tick ring (-bearing so heading points straight up at 12 o'clock)
            val compassRotation = if (hasBearing) -animatedBearing else 0f
            val outerR = radius * 0.94f
            val innerCardinalR = radius * 0.81f
            val innerMajorR = radius * 0.85f
            val innerMinorR = radius * 0.89f
            val northStrokeW = 3.2.dp.toPx()
            val cardinalStrokeW = 2.4.dp.toPx()
            val majorStrokeW = 1.5.dp.toPx()
            val minorStrokeW = 1.dp.toPx()
            val cardinalColor = themePrimary.copy(alpha = 0.9f)
            val majorColor = ringTickBright.copy(alpha = 0.65f)
            val minorColor = ringTickMuted.copy(alpha = 0.28f)

            rotate(degrees = compassRotation, pivot = center) {
              for (tick in HUD_COMPASS_TICKS) {
                val innerR = when {
                  tick.isCardinal -> innerCardinalR
                  tick.isMajor -> innerMajorR
                  else -> innerMinorR
                }
                val start = Offset(
                  center.x + tick.cosVal * innerR,
                  center.y + tick.sinVal * innerR
                )
                val end = Offset(
                  center.x + tick.cosVal * outerR,
                  center.y + tick.sinVal * outerR
                )
                val tickColor = when {
                  tick.deg == 0 -> amberColor // True North accent
                  tick.isCardinal -> cardinalColor
                  tick.isMajor -> majorColor
                  else -> minorColor
                }
                drawLine(
                  color = tickColor,
                  start = start,
                  end = end,
                  strokeWidth = when {
                    tick.deg == 0 -> northStrokeW
                    tick.isCardinal -> cardinalStrokeW
                    tick.isMajor -> majorStrokeW
                    else -> minorStrokeW
                  },
                  cap = StrokeCap.Round
                )
              }

              // North diamond dot inside outer bezel
              val northPos = Offset(center.x, center.y - radius * 0.75f)
              drawCircle(
                color = amberColor,
                radius = 3.2.dp.toPx(),
                center = northPos
              )
            }

            // Inner speedometer gauge track (240° sweep from 150° to 390°)
            val arcRadius = radius * 0.68f
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
            val arcStroke = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)

            drawArc(
              color = ringTickMuted.copy(alpha = 0.22f),
              startAngle = 150f,
              sweepAngle = 240f,
              useCenter = false,
              topLeft = arcTopLeft,
              size = arcSize,
              style = arcStroke
            )

            if (animatedSpeedFraction > 0.005f) {
              if (isLiteMode) {
                drawArc(
                  color = themePrimary,
                  startAngle = 150f,
                  sweepAngle = 240f * animatedSpeedFraction,
                  useCenter = false,
                  topLeft = arcTopLeft,
                  size = arcSize,
                  style = arcStroke
                )
              } else {
                drawArc(
                  brush = Brush.sweepGradient(
                    colors = listOf(themePrimary.copy(alpha = 0.55f), themePrimary, amberColor),
                    center = center
                  ),
                  startAngle = 150f,
                  sweepAngle = 240f * animatedSpeedFraction,
                  useCenter = false,
                  topLeft = arcTopLeft,
                  size = arcSize,
                  style = arcStroke
                )
              }
            }

            // Fixed 12 o'clock heading-up pointer triangle (car nose direction)
            val pointerTipY = center.y - radius * 0.99f
            val pointerBaseY = center.y - radius * 0.90f
            val pointerHalfW = 5.dp.toPx()
            pointerPath.reset()
            pointerPath.moveTo(center.x, pointerTipY)
            pointerPath.lineTo(center.x - pointerHalfW, pointerBaseY)
            pointerPath.lineTo(center.x + pointerHalfW, pointerBaseY)
            pointerPath.close()
            drawPath(
              path = pointerPath,
              color = if (hasBearing) themePrimary else ringTickMuted.copy(alpha = 0.5f)
            )
          }

          // Center Speed Digits + Heading Micro-Badge
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
          ) {
            Text(
              text = if (bearing != null) CarSpeedProvider.bearingToShortEn(bearing) else "N",
              fontSize = 11.sp,
              fontWeight = FontWeight.ExtraBold,
              fontFamily = FontFamily.Monospace,
              color = if (bearing != null) CarAmber else CarTextMuted
            )
            Text(
              text = when {
                effectiveSpeed > 0 -> "$effectiveSpeed"
                telemetry.hasGpsFix -> "0"
                else -> "--"
              },
              fontSize = 52.sp,
              fontWeight = FontWeight.ExtraBold,
              fontFamily = FontFamily.Monospace,
              color = themePrimary,
              lineHeight = 52.sp,
              modifier = Modifier.testTag("hud_speed_value")
            )
            Text(
              text = "KM / H",
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = CarTextSecondary,
              letterSpacing = 2.sp
            )
          }
        }
      }

      // Bottom High-Confidence Dual Telemetry Strip (GPS Heading + GPS Altitude)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Heading Tile
        Row(
          modifier = Modifier
            .weight(1f)
            .background(
              if (isLiteMode) CarSurfaceVariant else CarSurfaceVariant.copy(alpha = 0.85f),
              CarUiTokens.CardShape
            )
            .border(0.8.dp, CarBorder.copy(alpha = 0.75f), CarUiTokens.CardShape)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("hud_heading_tile"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center
        ) {
          Icon(
            imageVector = Icons.Default.Explore,
            contentDescription = stringResource(R.string.hud_heading_label),
            tint = themePrimary,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(
              text = if (bearing != null) {
                val deg = bearing.roundToInt() % 360
                "${stringResource(CarSpeedProvider.bearingToCardinalRes(bearing))} ${String.format(Locale.US, "%03d°", deg)}"
              } else {
                stringResource(R.string.hud_heading_standby)
              },
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold,
              fontFamily = FontFamily.Monospace,
              color = CarTextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = stringResource(R.string.hud_heading_label),
              fontSize = 10.sp,
              color = CarTextMuted,
              maxLines = 1
            )
          }
        }

        // Altitude Tile
        Row(
          modifier = Modifier
            .weight(1f)
            .background(
              if (isLiteMode) CarSurfaceVariant else CarSurfaceVariant.copy(alpha = 0.85f),
              CarUiTokens.CardShape
            )
            .border(0.8.dp, CarBorder.copy(alpha = 0.75f), CarUiTokens.CardShape)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("hud_altitude_tile"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center
        ) {
          Icon(
            imageVector = Icons.Default.Terrain,
            contentDescription = stringResource(R.string.hud_altitude_label),
            tint = CarAmber,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(
              text = if (altitude != null) "$altitude m" else "-- m",
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold,
              fontFamily = FontFamily.Monospace,
              color = CarTextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = stringResource(R.string.hud_altitude_label),
              fontSize = 10.sp,
              color = CarTextMuted,
              maxLines = 1
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.width(12.dp))

    // Right Half: Oversized Blind-Operation Audio Controller (50% width)
    val context = LocalContext.current
    val coverModel = resolveCoilCoverModel(mediaItem.coverUrl)
    val displayTitle = if (mediaItem.id.isBlank()) stringResource(R.string.standby_title) else mediaItem.title
    val displayArtist = if (mediaItem.id.isBlank()) stringResource(R.string.standby_artist) else mediaItem.artist
    val displayAudioSpecs = if (mediaItem.id.isBlank()) stringResource(R.string.standby_audio_specs) else mediaItem.audioSpecs

    Column(
      modifier = Modifier
        .weight(0.50f)
        .fillMaxSize()
        .background(
          if (isLiteMode) CarSurfaceVariant else CarSurfaceVariant.copy(alpha = 0.9f),
          CarUiTokens.ContainerShape
        )
        .border(1.dp, CarBorder.copy(alpha = 0.85f), CarUiTokens.ContainerShape)
        .padding(18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top Track Info with Compact Cover Thumbnail
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          modifier = Modifier
            .size(56.dp)
            .clip(CarUiTokens.CardShape)
            .background(
              Brush.linearGradient(
                listOf(Color(mediaItem.gradientStart), Color(mediaItem.gradientEnd))
              )
            )
            .border(1.dp, themePrimary.copy(alpha = 0.45f), CarUiTokens.CardShape),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(24.dp)
          )
          if (coverModel != null) {
            val req = remember(coverModel, isLiteMode) {
              ImageRequest.Builder(context)
                .data(coverModel)
                .crossfade(!isLiteMode)
                .allowRgb565(isLiteMode)
                .size(192)
                .build()
            }
            AsyncImage(
              model = req,
              contentDescription = stringResource(R.string.disc_cover_cd, displayTitle),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize()
            )
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = displayTitle,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = "$displayArtist · $displayAudioSpecs",
            fontSize = 12.5.sp,
            color = CarAmber,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      // Giant Blind-Operation Transport Buttons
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
            contentDescription = stringResource(R.string.controls_prev_cd),
            tint = CarTextPrimary,
            modifier = Modifier.size(36.dp)
          )
        }

        // Play / Pause
        Box(
          modifier = Modifier
            .size(88.dp)
            .clip(CircleShape)
            .then(
              if (isLiteMode) Modifier.background(themePrimary, CircleShape)
              else Modifier.background(
                Brush.radialGradient(
                  colors = listOf(themePrimary, themePrimary.copy(alpha = 0.72f))
                ),
                CircleShape
              )
            )
            .clickable { onPlayPauseToggle() }
            .testTag("hud_play_pause_btn"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = stringResource(if (isPlaying) R.string.controls_pause_cd else R.string.controls_play_cd),
            tint = Color.Black,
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
            contentDescription = stringResource(R.string.controls_next_cd),
            tint = CarTextPrimary,
            modifier = Modifier.size(36.dp)
          )
        }
      }

      Text(
        text = stringResource(if (isPlaying) R.string.hud_footer_playing else R.string.hud_footer_standby),
        fontSize = 11.5.sp,
        color = CarTextMuted,
        textAlign = TextAlign.Center
      )
    }
  }
}

private data class HudCompassTick(
  val deg: Int,
  val isCardinal: Boolean,
  val isMajor: Boolean,
  val cosVal: Float,
  val sinVal: Float
)

private val HUD_COMPASS_TICKS: List<HudCompassTick> = (0 until 360 step 5).map { deg ->
  val rad = Math.toRadians((deg - 90).toDouble())
  HudCompassTick(
    deg = deg,
    isCardinal = deg % 90 == 0,
    isMajor = deg % 30 == 0,
    cosVal = cos(rad).toFloat(),
    sinVal = sin(rad).toFloat()
  )
}
