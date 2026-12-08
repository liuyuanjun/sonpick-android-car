package com.liuyuanjun.sonpick

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.liuyuanjun.sonpick.ui.CarPlayerMainScreen
import com.liuyuanjun.sonpick.ui.theme.MyApplicationTheme
import com.liuyuanjun.sonpick.viewmodel.CarPlayerViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun car_player_screenshot() {
    val viewModel = CarPlayerViewModel()
    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/car_player.png")
  }
}
