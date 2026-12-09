package com.liuyuanjun.sonpick

import android.content.Context
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.liuyuanjun.sonpick.engine.GalaSensitivity
import com.liuyuanjun.sonpick.engine.SpeedVolumeCompensator
import com.liuyuanjun.sonpick.model.LibraryTab
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.model.PlaybackMode
import com.liuyuanjun.sonpick.ui.CarPlayerMainScreen
import com.liuyuanjun.sonpick.ui.theme.MyApplicationTheme
import com.liuyuanjun.sonpick.util.CarStrings
import com.liuyuanjun.sonpick.viewmodel.CarPlayerViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies automatic system-locale switching between English (default: "Sonpick")
 * and Chinese ("拾音") across resources, CarStrings, domain models, and Compose UI.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.R])
class BilingualLocalizationTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  @Config(qualifiers = "en-w1024dp-h600dp-mdpi", sdk = [Build.VERSION_CODES.R])
  fun englishLocaleResolvesSonpickIdentityAndEnglishUi() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    assertEquals("Sonpick", context.getString(R.string.app_name))
    assertEquals("Sonpick", CarStrings.get(R.string.app_name, "fallback"))
    assertEquals(false, CarStrings.isChineseLocale(context))
    assertEquals("Local", MediaSource.LOCAL.label)
    assertEquals("Cloud", MediaSource.WEBDAV.label)
    assertEquals("Loop All", PlaybackMode.SEQUENCE.label)
    assertEquals("Albums", LibraryTab.ALBUMS.label)
    assertEquals("Off", SpeedVolumeCompensator.formatLiveBoostLabel(80, GalaSensitivity.OFF))
    assertTrue(
      SpeedVolumeCompensator.formatLiveBoostLabel(100, GalaSensitivity.STRONG).contains("Boost +")
    )

    val viewModel = CarPlayerViewModel()
    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    composeTestRule.onNodeWithTag("nav_brand_home").assertIsDisplayed()
    composeTestRule.onNodeWithText("Sonpick").assertIsDisplayed()
    composeTestRule.onNodeWithText("Library").assertIsDisplayed()
    composeTestRule.onNodeWithText("Cloud").assertIsDisplayed()
    composeTestRule.onNodeWithText("Settings").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "zh-rCN-w1024dp-h600dp-mdpi", sdk = [Build.VERSION_CODES.R])
  fun chineseLocaleResolvesShiyinIdentityAndChineseUi() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    assertEquals("拾音", context.getString(R.string.app_name))
    assertEquals("拾音", CarStrings.get(R.string.app_name, "fallback"))
    assertEquals(true, CarStrings.isChineseLocale(context))
    assertEquals("本地存储", MediaSource.LOCAL.label)
    assertEquals("私有云", MediaSource.WEBDAV.label)
    assertEquals("列表循环", PlaybackMode.SEQUENCE.label)
    assertEquals("专辑", LibraryTab.ALBUMS.label)
    assertEquals("已关闭", SpeedVolumeCompensator.formatLiveBoostLabel(80, GalaSensitivity.OFF))
    assertTrue(
      SpeedVolumeCompensator.formatLiveBoostLabel(100, GalaSensitivity.STRONG).contains("补偿 +")
    )

    val viewModel = CarPlayerViewModel()
    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    composeTestRule.onNodeWithTag("nav_brand_home").assertIsDisplayed()
    composeTestRule.onNodeWithText("拾音").assertIsDisplayed()
    composeTestRule.onNodeWithText("音乐库").assertIsDisplayed()
    composeTestRule.onNodeWithText("私有云").assertIsDisplayed()
    composeTestRule.onNodeWithText("设置").assertIsDisplayed()
  }
}
