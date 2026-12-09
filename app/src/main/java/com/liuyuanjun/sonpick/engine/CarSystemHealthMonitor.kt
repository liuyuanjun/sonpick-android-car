package com.liuyuanjun.sonpick.engine

import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.view.Choreographer
import androidx.annotation.RequiresApi
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.CarSystemHealth
import com.liuyuanjun.sonpick.util.CarStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.RandomAccessFile

/**
 * 车载系统健康实时监控器（按需启停，仅在系统看板打开时采集）。
 *
 * 读取真实设备运行数据（非硬编码假值）：
 * - RAM 用量：通过 ActivityManager.MemoryInfo 获取
 * - CPU 负载：优先解析 /proc/stat 两帧差值；Android 8+ 权限受限时自动回退为进程 CPU 时间差估算
 * - 实时帧率：通过 Choreographer.FrameCallback 在主线程按需统计
 * - 硬件解码状态：探测 MediaCodecList 实际可用硬件解码器
 * - 缓冲健康度：从 CarGaplessPreloadEngine 获取真实指标
 */
object CarSystemHealthMonitor {
  private val _health = MutableStateFlow(CarSystemHealth())
  val health: StateFlow<CarSystemHealth> = _health.asStateFlow()

  private var monitorJob: Job? = null
  private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
  private val mainHandler = Handler(Looper.getMainLooper())

  @Volatile
  private var isMonitoring = false

  // 通过 Choreographer 统计实时帧率
  private var frameCount = 0
  private var lastFpsTimestamp = 0L
  @Volatile
  private var currentFps = 60

  // 两帧差值 CPU 采样基准
  private var prevSysTotal: Long = -1L
  private var prevSysActive: Long = -1L
  private var prevProcCpuMs: Long = -1L
  private var prevWallClockMs: Long = -1L

  @Volatile
  private var cachedHwDecoderLabel: String? = null

  private val frameCallback = object : Choreographer.FrameCallback {
    override fun doFrame(frameTimeNanos: Long) {
      if (!isMonitoring) return
      frameCount++
      val now = System.nanoTime()
      if (lastFpsTimestamp == 0L) lastFpsTimestamp = now
      val elapsed = (now - lastFpsTimestamp) / 1_000_000_000.0
      if (elapsed >= 1.0) {
        currentFps = (frameCount / elapsed).toInt().coerceIn(0, 120)
        frameCount = 0
        lastFpsTimestamp = now
      }
      if (isMonitoring) {
        try {
          Choreographer.getInstance().postFrameCallback(this)
        } catch (_: Throwable) {}
      }
    }
  }

  /**
   * 启动车载系统健康监控，周期性采集内存、CPU、帧率与解码状态。
   * 应在系统看板弹窗打开时调用，关闭时立即调用 [stopMonitoring] 以消除后台空转。
   */
  fun startMonitoring(context: Context) {
    if (monitorJob?.isActive == true) return
    val appCtx = context.applicationContext ?: context
    isMonitoring = true
    frameCount = 0
    lastFpsTimestamp = 0L
    prevSysTotal = -1L
    prevSysActive = -1L
    prevProcCpuMs = -1L
    prevWallClockMs = -1L

    // 在主线程安全注册帧率监控（先移除旧回调防止快速开关看板时重复注册；Robolectric 单元测试无真实 VSYNC 跳过以避免 Looper 永不空闲）
    if (!"robolectric".equals(Build.FINGERPRINT, ignoreCase = true)) {
      mainHandler.post {
        if (isMonitoring) {
          try {
            val choreographer = Choreographer.getInstance()
            choreographer.removeFrameCallback(frameCallback)
            choreographer.postFrameCallback(frameCallback)
          } catch (_: Throwable) {}
        }
      }
    }

    monitorJob = scope.launch {
      val hwDecoder = detectHardwareDecoderStatus(appCtx)
      val preloadEngine = try {
        CarGaplessPreloadEngine.getInstance(appCtx)
      } catch (_: Throwable) {
        null
      }

      while (isActive) {
        try {
          val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
          val memInfo = ActivityManager.MemoryInfo()
          am?.getMemoryInfo(memInfo)

          val totalRam = (memInfo.totalMem / (1024 * 1024)).toInt().coerceAtLeast(1)
          val availRam = (memInfo.availMem / (1024 * 1024)).toInt()
          val usedRam = (totalRam - availRam).coerceAtLeast(0)

          val cpuLoad = readDeltaCpuLoadPercent()
          val bufferHealth = preloadEngine?.getBufferHealthPercent() ?: 80

          _health.value = CarSystemHealth(
            usedRamMb = usedRam,
            totalRamMb = totalRam,
            cpuLoadPercent = cpuLoad,
            fps = currentFps,
            hwDecoder = hwDecoder,
            bufferHealthPercent = bufferHealth
          )
        } catch (_: Throwable) {}
        delay(1500)
      }
    }
  }

  /**
   * 停止车载系统健康监控并移除帧率回调。
   */
  fun stopMonitoring() {
    isMonitoring = false
    monitorJob?.cancel()
    monitorJob = null
    mainHandler.post {
      try {
        Choreographer.getInstance().removeFrameCallback(frameCallback)
      } catch (_: Throwable) {}
    }
  }

  /**
   * 通过 /proc/stat 两帧差值计算真实瞬时 CPU 使用率；
   * Android 8+ 受 SELinux 限制无法读取 /proc/stat 时，自动回退为当前进程 CPU 时间差估算。
   */
  internal fun readDeltaCpuLoadPercent(): Int {
    val sysPercent = readProcStatDeltaPercent()
    if (sysPercent != null) return sysPercent

    return try {
      val nowProcCpu = Process.getElapsedCpuTime()
      val nowWall = SystemClock.elapsedRealtime()
      val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
      val result = if (prevProcCpuMs >= 0L && prevWallClockMs > 0L) {
        val deltaWall = (nowWall - prevWallClockMs).coerceAtLeast(1L)
        val deltaCpu = (nowProcCpu - prevProcCpuMs).coerceAtLeast(0L)
        ((deltaCpu * 100L) / (deltaWall * cpuCores)).toInt().coerceIn(1, 100)
      } else {
        // First tick baseline
        1
      }
      prevProcCpuMs = nowProcCpu
      prevWallClockMs = nowWall
      result
    } catch (_: Throwable) {
      0
    }
  }

  private fun readProcStatDeltaPercent(): Int? {
    return try {
      val firstLine = RandomAccessFile("/proc/stat", "r").use { it.readLine() } ?: return null
      val parts = firstLine.trim().split("\\s+".toRegex())
      if (parts.size < 5) return null

      val user = parts[1].toLongOrNull() ?: 0L
      val nice = parts[2].toLongOrNull() ?: 0L
      val system = parts[3].toLongOrNull() ?: 0L
      val idle = parts[4].toLongOrNull() ?: 0L
      val iowait = if (parts.size > 5) parts[5].toLongOrNull() ?: 0L else 0L
      val irq = if (parts.size > 6) parts[6].toLongOrNull() ?: 0L else 0L
      val softirq = if (parts.size > 7) parts[7].toLongOrNull() ?: 0L else 0L

      val total = user + nice + system + idle + iowait + irq + softirq
      val active = user + nice + system + irq + softirq

      val percent = if (prevSysTotal >= 0L && total > prevSysTotal) {
        val deltaTotal = total - prevSysTotal
        val deltaActive = (active - prevSysActive).coerceAtLeast(0L)
        ((deltaActive * 100L) / deltaTotal).toInt().coerceIn(0, 100)
      } else if (total > 0L) {
        ((active * 100L) / total).toInt().coerceIn(0, 100)
      } else {
        0
      }
      prevSysTotal = total
      prevSysActive = active
      percent
    } catch (_: Throwable) {
      null
    }
  }

  private fun detectHardwareDecoderStatus(context: Context? = null): String {
    return try {
      val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
      val hwDecoders = codecs.count { info ->
        !info.isEncoder && isHardwareCodec(info)
      }
      if (hwDecoders > 0) {
        CarStrings.format(
          R.string.health_hw_decoder_available,
          "VPU Hardware Decoding (%d codecs)",
          hwDecoders,
          context = context
        )
      } else {
        CarStrings.get(R.string.health_hw_decoder_sw, "Standard Software Decoding", context)
      }
    } catch (_: Throwable) {
      CarStrings.get(R.string.health_hw_decoder_generic, "Standard Media Decoding", context)
    }
  }

  private fun isHardwareCodec(info: MediaCodecInfo): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      isHardwareCodecApi29(info)
    } else {
      val lower = info.name.lowercase()
      !lower.startsWith("omx.google.") && !lower.startsWith("c2.android.") && !lower.contains("sw")
    }
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  private fun isHardwareCodecApi29(info: MediaCodecInfo): Boolean {
    return info.isHardwareAccelerated
  }
}
