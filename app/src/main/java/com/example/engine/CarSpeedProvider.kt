package com.example.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 车载实时速度提供器。
 *
 * 通过 GPS LocationManager 获取真实行驶速度，替代模拟假数据。
 * - 优先使用 GPS_PROVIDER 获取高精度速度
 * - 自动将 m/s 转换为 km/h
 * - 无权限或无信号时返回 0
 */
object CarSpeedProvider {
  private const val TAG = "CarSpeedProvider"

  private val _speedKmh = MutableStateFlow(0)
  val speedKmh: StateFlow<Int> = _speedKmh.asStateFlow()

  private var locationManager: LocationManager? = null
  private var isListening = false

  private val locationListener = object : LocationListener {
    override fun onLocationChanged(location: Location) {
      val speedMs = location.speed // 单位：m/s
      _speedKmh.value = (speedMs * 3.6f).toInt().coerceIn(0, 300)
    }

    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {
      _speedKmh.value = 0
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
   * 开始监听 GPS 速度。需要在主线程调用。
   */
  fun startListening(context: Context) {
    if (isListening) return
    if (!hasLocationPermission(context)) {
      Log.w(TAG, "缺少定位权限，无法获取真实车速")
      return
    }

    try {
      locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
      locationManager?.requestLocationUpdates(
        LocationManager.GPS_PROVIDER,
        1000L, // 每秒更新
        5f,    // 最小 5 米移动
        locationListener,
        Looper.getMainLooper()
      )
      isListening = true
      Log.d(TAG, "GPS 速度监听已启动")
    } catch (e: SecurityException) {
      Log.w(TAG, "GPS 权限被拒绝: ${e.message}")
    } catch (e: Throwable) {
      Log.w(TAG, "GPS 监听启动失败: ${e.message}")
    }
  }

  /**
   * 停止监听。
   */
  fun stopListening() {
    if (!isListening) return
    try {
      locationManager?.removeUpdates(locationListener)
    } catch (_: Throwable) {}
    locationManager = null
    isListening = false
    _speedKmh.value = 0
  }
}
