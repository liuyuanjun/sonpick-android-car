package com.liuyuanjun.sonpick.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.util.Log
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.liuyuanjun.sonpick.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * 车载实时驾驶遥测数据（仅保留高可信度 GPS 指标，杜绝车内金属干扰导致的漂移数据）。
 */
data class CarDrivingTelemetry(
  val speedKmh: Int = 0,
  val bearingDegrees: Float? = null,
  val altitudeMeters: Int? = null,
  val accuracyMeters: Float? = null,
  val hasGpsFix: Boolean = false,
  val hasLocationPermission: Boolean = false
)

/**
 * 车载高可信度 GPS 驾驶遥测提供器（速度 / 动态航向 / 实时海拔）。
 *
 * 工程可信度过滤策略：
 * - 车速：仅采信 `hasSpeed()` 且水平精度 `<= 40m` 的 GPS 速度，并过滤 `< 1.8 km/h` 静态漂移归零。
 * - 行驶航向：不采用易受车内金属/电磁干扰的磁力计，仅在真实行驶（`>= 5.4 km/h`）且精度 `<= 40m`
 *   时采信 GPS `bearing`，红灯停车时保持上一次有效航向，避免罗盘原地乱转。
 * - 海拔高度：仅采信 `hasAltitude()` 且水平精度 `<= 50m` 的 3D 定位海拔。
 * - 严格兼容 minSdk = 21（仅使用标准 API 1+ LocationManager 接口）。
 */
object CarSpeedProvider {
  private const val TAG = "CarSpeedProvider"
  private const val MAX_TRUSTED_SPEED_ACCURACY_M = 40f
  private const val MAX_TRUSTED_ALTITUDE_ACCURACY_M = 50f
  private const val MIN_MOVING_SPEED_FOR_SPEED_MS = 0.5f // < 1.8 km/h 视为静止归零
  private const val MIN_MOVING_SPEED_FOR_BEARING_MS = 1.5f // >= 5.4 km/h 时 GPS 航向角高精度可信

  private val _speedKmh = MutableStateFlow(0)
  val speedKmh: StateFlow<Int> = _speedKmh.asStateFlow()

  private val _telemetry = MutableStateFlow(CarDrivingTelemetry())
  val telemetry: StateFlow<CarDrivingTelemetry> = _telemetry.asStateFlow()

  private var locationManager: LocationManager? = null
  private var isListening = false
  private var lastConfidentBearing: Float? = null

  private val locationListener = object : LocationListener {
    override fun onLocationChanged(location: Location) {
      updateFromLocation(location, isSeed = false)
    }

    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {
      _speedKmh.value = 0
      _telemetry.value = _telemetry.value.copy(
        speedKmh = 0,
        hasGpsFix = false
      )
    }
  }

  private fun updateFromLocation(location: Location, isSeed: Boolean) {
    val prev = _telemetry.value
    val accuracy = if (location.hasAccuracy()) location.accuracy else null
    val isSpeedAccuracyTrusted = accuracy == null || accuracy <= MAX_TRUSTED_SPEED_ACCURACY_M
    val isAltitudeAccuracyTrusted = accuracy == null || accuracy <= MAX_TRUSTED_ALTITUDE_ACCURACY_M

    val rawSpeedMs = if (!isSeed && location.hasSpeed() && isSpeedAccuracyTrusted) {
      location.speed.coerceAtLeast(0f)
    } else {
      0f
    }
    val computedSpeedKmh = if (rawSpeedMs < MIN_MOVING_SPEED_FOR_SPEED_MS) {
      0
    } else {
      (rawSpeedMs * 3.6f).roundToInt().coerceIn(0, 300)
    }

    // 仅在车辆真实移动且精度可信时更新 GPS 航向，红灯停驻时稳定保持上一次可信航向
    val updatedBearing = if (!isSeed &&
      location.hasBearing() &&
      rawSpeedMs >= MIN_MOVING_SPEED_FOR_BEARING_MS &&
      isSpeedAccuracyTrusted
    ) {
      normalizeBearing(location.bearing).also { lastConfidentBearing = it }
    } else {
      lastConfidentBearing ?: prev.bearingDegrees
    }

    // 仅在 3D 定位可信（accuracy <= 50m 且非无意义的 0.0m 假值）时采信海拔
    val updatedAltitude = if (location.hasAltitude() &&
      isAltitudeAccuracyTrusted &&
      !(location.altitude == 0.0 && accuracy != null && accuracy > 25f)
    ) {
      location.altitude.roundToInt()
    } else {
      prev.altitudeMeters
    }

    _speedKmh.value = computedSpeedKmh
    _telemetry.value = prev.copy(
      speedKmh = computedSpeedKmh,
      bearingDegrees = updatedBearing,
      altitudeMeters = updatedAltitude,
      accuracyMeters = accuracy ?: prev.accuracyMeters,
      hasGpsFix = !isSeed || prev.hasGpsFix,
      hasLocationPermission = true
    )
  }

  /**
   * 规范化航向角至 [0, 360) 区间。
   */
  fun normalizeBearing(degrees: Float): Float {
    val mod = degrees % 360f
    return if (mod < 0f) mod + 360f else mod
  }

  /**
   * 计算从 currentAngle 到 targetAngle 的最短旋转增量（用于罗盘平滑跨 0°/360° 旋转）。
   */
  fun shortestAngleDelta(currentAngle: Float, targetAngle: Float): Float {
    var diff = (normalizeBearing(targetAngle) - normalizeBearing(currentAngle)) % 360f
    if (diff > 180f) diff -= 360f
    if (diff < -180f) diff += 360f
    return diff
  }

  /**
   * 将 0–360° 真北航向角转换为中文八方位（正北/东北/正东/东南/正南/西南/正西/西北）。
   */
  fun bearingToCardinalZh(degrees: Float): String {
    val normalized = normalizeBearing(degrees)
    val index = ((normalized + 22.5f) / 45f).toInt() % 8
    return when (index) {
      0 -> "正北"
      1 -> "东北"
      2 -> "正东"
      3 -> "东南"
      4 -> "正南"
      5 -> "西南"
      6 -> "正西"
      else -> "西北"
    }
  }

  /**
   * 将 0–360° 真北航向角转换为英文缩写方位（N/NE/E/SE/S/SW/W/NW）。
   */
  fun bearingToShortEn(degrees: Float): String {
    val normalized = normalizeBearing(degrees)
    val index = ((normalized + 22.5f) / 45f).toInt() % 8
    return when (index) {
      0 -> "N"
      1 -> "NE"
      2 -> "E"
      3 -> "SE"
      4 -> "S"
      5 -> "SW"
      6 -> "W"
      else -> "NW"
    }
  }

  /**
   * Returns localized compass direction string resource for 0–360° bearing.
   */
  @StringRes
  fun bearingToCardinalRes(degrees: Float): Int {
    val normalized = normalizeBearing(degrees)
    val index = ((normalized + 22.5f) / 45f).toInt() % 8
    return when (index) {
      0 -> R.string.hud_compass_n
      1 -> R.string.hud_compass_ne
      2 -> R.string.hud_compass_e
      3 -> R.string.hud_compass_se
      4 -> R.string.hud_compass_s
      5 -> R.string.hud_compass_sw
      6 -> R.string.hud_compass_w
      else -> R.string.hud_compass_nw
    }
  }

  /**
   * 检查是否具有定位权限。
   */
  fun hasLocationPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
      context, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED ||
      ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_COARSE_LOCATION
      ) == PackageManager.PERMISSION_GRANTED
  }

  /**
   * 返回需要请求的权限数组。
   */
  fun requiredPermissions(): Array<String> {
    return arrayOf(
      Manifest.permission.ACCESS_FINE_LOCATION,
      Manifest.permission.ACCESS_COARSE_LOCATION
    )
  }

  /**
   * 开始监听高可信度 GPS 速度、行驶航向与海拔高度。需要在主线程调用。
   */
  fun startListening(context: Context) {
    val permitted = hasLocationPermission(context)
    if (!permitted) {
      _telemetry.value = _telemetry.value.copy(hasLocationPermission = false, hasGpsFix = false)
      Log.w(TAG, "缺少定位权限，无法获取真实车速与海拔")
      return
    }
    if (isListening) return

    _telemetry.value = _telemetry.value.copy(hasLocationPermission = true)

    try {
      val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
      locationManager = lm
      // 用最近一次缓存 GPS 位置预填充高可信度海拔，避免冷启动长时间空白
      try {
        lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { cached ->
          updateFromLocation(cached, isSeed = true)
        }
      } catch (_: SecurityException) {
      }

      // minDistance = 0f 确保停车降速至 0 km/h 时也能及时归零刷新
      lm?.requestLocationUpdates(
        LocationManager.GPS_PROVIDER,
        1000L,
        0f,
        locationListener,
        Looper.getMainLooper()
      )
      isListening = true
      Log.d(TAG, "GPS 高可信度驾驶遥测已启动（速度/航向/海拔）")
    } catch (e: SecurityException) {
      Log.w(TAG, "GPS 权限被拒绝: ${e.message}")
    } catch (e: Throwable) {
      Log.w(TAG, "GPS 监听启动失败: ${e.message}")
    }
  }

  /**
   * 停止监听并释放定位资源。
   */
  fun stopListening() {
    if (!isListening) return
    try {
      locationManager?.removeUpdates(locationListener)
    } catch (_: Throwable) {
    }
    locationManager = null
    lastConfidentBearing = null
    isListening = false
    _speedKmh.value = 0
    _telemetry.value = CarDrivingTelemetry()
  }
}
