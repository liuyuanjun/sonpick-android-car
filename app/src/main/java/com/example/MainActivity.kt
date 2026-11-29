package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.ui.CarPlayerMainScreen
import com.example.ui.theme.CarBg
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.CarPlayerViewModel

class MainActivity : ComponentActivity() {
  private val viewModel: CarPlayerViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    CarApplication.ensureInitialized(this)
    super.onCreate(savedInstanceState)
    try {
      enableEdgeToEdge()
    } catch (_: Throwable) {
    }
    setContent {
      val currentTheme by viewModel.currentTheme.collectAsState()
      MyApplicationTheme(themePreset = currentTheme) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = CarBg
        ) {
          CarPlayerMainScreen(viewModel = viewModel)
        }
      }
    }
  }
}

