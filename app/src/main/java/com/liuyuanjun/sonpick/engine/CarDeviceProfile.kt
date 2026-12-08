package com.liuyuanjun.sonpick.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.annotation.VisibleForTesting

/**
 * Runtime hardware tier classification for single-APK support across legacy Android 5.x car head units
 * (1-2 GB RAM, quad-core ARM, weak GPU) and modern automotive/mobile devices.
 */
data class DevicePerformanceProfile(
  val sdkInt: Int,
  val totalRamMb: Int,
  val isLowRamDevice: Boolean,
  val isLegacyRecommended: Boolean
)

object CarDeviceProfile {

  const val LEGACY_SDK_THRESHOLD = Build.VERSION_CODES.M // Android 5.x & 6.x (API <= 23)
  const val LEGACY_RAM_THRESHOLD_MB = 2048

  @VisibleForTesting
  internal var sdkIntProvider: () -> Int = { Build.VERSION.SDK_INT }

  fun evaluate(
    sdkInt: Int,
    totalRamMb: Int,
    isLowRamDevice: Boolean
  ): DevicePerformanceProfile {
    val isLegacy = sdkInt <= LEGACY_SDK_THRESHOLD ||
      isLowRamDevice ||
      (totalRamMb in 1..LEGACY_RAM_THRESHOLD_MB)
    return DevicePerformanceProfile(
      sdkInt = sdkInt,
      totalRamMb = totalRamMb,
      isLowRamDevice = isLowRamDevice,
      isLegacyRecommended = isLegacy
    )
  }

  fun detect(context: Context?): DevicePerformanceProfile {
    val sdkInt = sdkIntProvider()
    var totalRamMb = 0
    var lowRam = false

    if (context != null) {
      try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (am != null) {
          lowRam = am.isLowRamDevice
          val memInfo = ActivityManager.MemoryInfo()
          am.getMemoryInfo(memInfo)
          if (memInfo.totalMem > 0L) {
            totalRamMb = (memInfo.totalMem / (1024L * 1024L)).toInt()
          }
        }
      } catch (_: Throwable) {
      }
    }

    return evaluate(
      sdkInt = sdkInt,
      totalRamMb = totalRamMb,
      isLowRamDevice = lowRam
    )
  }
}
