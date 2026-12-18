package com.liuyuanjun.sonpick

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.liuyuanjun.sonpick.ui.CarPlayerMainScreen
import com.liuyuanjun.sonpick.ui.theme.CarBg
import com.liuyuanjun.sonpick.ui.theme.MyApplicationTheme
import com.liuyuanjun.sonpick.viewmodel.CarPlayerViewModel
import com.liuyuanjun.sonpick.viewmodel.ViewMode

class MainActivity : ComponentActivity() {
  private val viewModel: CarPlayerViewModel by viewModels()
  private var isUsbReceiverRegistered = false

  private val usbMediaMountReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
      val action = intent?.action ?: return
      val path = intent.data?.path
      when (action) {
        Intent.ACTION_MEDIA_MOUNTED -> viewModel.onUsbStorageMounted(path)
        Intent.ACTION_MEDIA_EJECT,
        Intent.ACTION_MEDIA_UNMOUNTED,
        Intent.ACTION_MEDIA_REMOVED,
        Intent.ACTION_MEDIA_BAD_REMOVAL -> viewModel.onUsbStorageEjected(path)
      }
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    CarApplication.ensureInitialized(this)
    super.onCreate(savedInstanceState)
    try {
      enableEdgeToEdge()
    } catch (_: Throwable) {
    }
    setContent {
      val currentTheme by viewModel.currentTheme.collectAsState()
      val isKeepScreenOn by viewModel.isKeepScreenOnEnabled.collectAsState()
      val viewMode by viewModel.currentViewMode.collectAsState()
      val isLitePerformanceMode by viewModel.isLitePerformanceMode.collectAsState()

      LaunchedEffect(isKeepScreenOn, viewMode) {
        val shouldKeepScreenOn = isKeepScreenOn || viewMode == ViewMode.HUD_DRIVING
        if (shouldKeepScreenOn) {
          window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
          window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
      }

      MyApplicationTheme(
        themePreset = currentTheme,
        isLitePerformanceMode = isLitePerformanceMode
      ) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = CarBg
        ) {
          CarPlayerMainScreen(viewModel = viewModel)
        }
      }
    }
  }

  override fun onStart() {
    super.onStart()
    registerUsbMediaReceiver()
  }

  override fun onStop() {
    unregisterUsbMediaReceiver()
    super.onStop()
  }

  /**
   * Hardware steering-wheel & legacy car head-unit physical media key fallback interceptor.
   * Ensures media buttons work reliably even on Android 5.1.1 head units that route keys
   * directly to the foreground Activity instead of MediaSession.
   */
  @SuppressLint("RestrictedApi")
  override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    val keyCode = event.keyCode
    val isHandledMediaKey = when (keyCode) {
      KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
      KeyEvent.KEYCODE_HEADSETHOOK,
      KeyEvent.KEYCODE_MEDIA_PLAY,
      KeyEvent.KEYCODE_MEDIA_PAUSE,
      KeyEvent.KEYCODE_MEDIA_STOP,
      KeyEvent.KEYCODE_MEDIA_NEXT,
      KeyEvent.KEYCODE_MEDIA_PREVIOUS -> true
      else -> false
    }
    if (isHandledMediaKey) {
      if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
        when (keyCode) {
          KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
          KeyEvent.KEYCODE_HEADSETHOOK -> viewModel.togglePlayPause()
          KeyEvent.KEYCODE_MEDIA_PLAY -> {
            if (!viewModel.isPlaying.value) viewModel.togglePlayPause()
          }
          KeyEvent.KEYCODE_MEDIA_PAUSE,
          KeyEvent.KEYCODE_MEDIA_STOP -> {
            if (viewModel.isPlaying.value) viewModel.togglePlayPause()
          }
          KeyEvent.KEYCODE_MEDIA_NEXT -> viewModel.playNext()
          KeyEvent.KEYCODE_MEDIA_PREVIOUS -> viewModel.playPrevious()
        }
      }
      return true
    }
    return super.dispatchKeyEvent(event)
  }

  private fun registerUsbMediaReceiver() {
    if (isUsbReceiverRegistered) return
    try {
      val filter = IntentFilter().apply {
        addAction(Intent.ACTION_MEDIA_MOUNTED)
        addAction(Intent.ACTION_MEDIA_EJECT)
        addAction(Intent.ACTION_MEDIA_UNMOUNTED)
        addAction(Intent.ACTION_MEDIA_REMOVED)
        addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
        addDataScheme("file")
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        registerUsbMediaReceiverApi33(filter)
      } else {
        @Suppress("UnspecifiedRegisterReceiverFlag")
        registerReceiver(usbMediaMountReceiver, filter)
      }
      isUsbReceiverRegistered = true
    } catch (_: Throwable) {
      isUsbReceiverRegistered = false
    }
  }

  @androidx.annotation.RequiresApi(Build.VERSION_CODES.TIRAMISU)
  private fun registerUsbMediaReceiverApi33(filter: IntentFilter) {
    registerReceiver(usbMediaMountReceiver, filter, Context.RECEIVER_EXPORTED)
  }

  private fun unregisterUsbMediaReceiver() {
    if (!isUsbReceiverRegistered) return
    try {
      unregisterReceiver(usbMediaMountReceiver)
    } catch (_: Throwable) {
    } finally {
      isUsbReceiverRegistered = false
    }
  }
}
