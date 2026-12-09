package com.liuyuanjun.sonpick

import android.content.Context
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.liuyuanjun.sonpick.data.CarAppBackupPayload
import com.liuyuanjun.sonpick.data.CarBackupManager
import com.liuyuanjun.sonpick.engine.GalaSensitivity
import com.liuyuanjun.sonpick.engine.SpeedVolumeCompensator
import com.liuyuanjun.sonpick.model.LibraryTab
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.model.PlaybackMode
import com.liuyuanjun.sonpick.ui.CarPlayerMainScreen
import com.liuyuanjun.sonpick.ui.theme.MyApplicationTheme
import com.liuyuanjun.sonpick.util.AppLanguage
import com.liuyuanjun.sonpick.util.AppLocaleManager
import com.liuyuanjun.sonpick.util.CarStrings
import com.liuyuanjun.sonpick.viewmodel.CarPlayerViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies automatic system-locale switching and in-app language switching
 * (Follow System / Simplified Chinese / English) across resources, CarStrings,
 * domain models, backup serialization, and Compose UI.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.R])
class BilingualLocalizationTest {

  @get:Rule val composeTestRule = createComposeRule()

  @After
  fun resetLanguageState() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    AppLocaleManager.saveLanguage(context, AppLanguage.SYSTEM)
    CarStrings.setLanguage(AppLanguage.SYSTEM)
  }

  @Test
  @Config(qualifiers = "en-w1024dp-h600dp-mdpi", sdk = [Build.VERSION_CODES.R])
  fun englishLocaleResolvesSonpickIdentityAndEnglishUi() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    AppLocaleManager.saveLanguage(context, AppLanguage.SYSTEM)
    CarStrings.setLanguage(AppLanguage.SYSTEM)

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
    AppLocaleManager.saveLanguage(context, AppLanguage.SYSTEM)
    CarStrings.setLanguage(AppLanguage.SYSTEM)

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

  @Test
  @Config(qualifiers = "en-w1024dp-h600dp-mdpi", sdk = [Build.VERSION_CODES.R])
  fun inAppLanguageSwitcherUpdatesUiAndCarStringsLive() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    AppLocaleManager.saveLanguage(context, AppLanguage.SYSTEM)
    CarStrings.setLanguage(AppLanguage.SYSTEM)

    val viewModel = CarPlayerViewModel()
    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    // Open Settings -> System tab
    composeTestRule.onNodeWithTag("nav_item_settings").performClick()
    composeTestRule.onNodeWithTag("settings_tab_performance").performClick()
    composeTestRule.onNodeWithTag("settings_language_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Language").assertIsDisplayed()
    composeTestRule.onNodeWithText("Follow System").assertIsDisplayed()

    // Switch live to Simplified Chinese on an English OS device
    composeTestRule.onNodeWithTag("settings_language_zh").performClick()
    composeTestRule.waitForIdle()

    assertEquals(AppLanguage.CHINESE, viewModel.appLanguage.value)
    assertEquals(AppLanguage.CHINESE, AppLocaleManager.loadLanguage(context))
    assertEquals("拾音", CarStrings.get(R.string.app_name, "fallback"))
    assertEquals("私有云", MediaSource.WEBDAV.label)
    composeTestRule.onNodeWithText("语言设置").assertIsDisplayed()
    composeTestRule.onNodeWithText("跟随系统").assertIsDisplayed()
    composeTestRule.onNodeWithText("拾音").assertIsDisplayed()
    composeTestRule.onNodeWithText("音乐库").assertIsDisplayed()

    // Switch live to English
    composeTestRule.onNodeWithTag("settings_language_en").performClick()
    composeTestRule.waitForIdle()

    assertEquals(AppLanguage.ENGLISH, viewModel.appLanguage.value)
    assertEquals(AppLanguage.ENGLISH, AppLocaleManager.loadLanguage(context))
    assertEquals("Sonpick", CarStrings.get(R.string.app_name, "fallback"))
    assertEquals("Cloud", MediaSource.WEBDAV.label)
    composeTestRule.onNodeWithText("Language").assertIsDisplayed()
    composeTestRule.onNodeWithText("Follow System").assertIsDisplayed()
    composeTestRule.onNodeWithText("Sonpick").assertIsDisplayed()

    // Switch back to Follow System (English OS)
    composeTestRule.onNodeWithTag("settings_language_system").performClick()
    composeTestRule.waitForIdle()

    assertEquals(AppLanguage.SYSTEM, viewModel.appLanguage.value)
    assertEquals(AppLanguage.SYSTEM, AppLocaleManager.loadLanguage(context))
    composeTestRule.onNodeWithText("Language").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "en-w1024dp-h600dp-mdpi", sdk = [Build.VERSION_CODES.R])
  fun appLocaleManagerPersistsLanguageAndBackupRoundTrip() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    AppLocaleManager.saveLanguage(context, AppLanguage.CHINESE)
    assertEquals(AppLanguage.CHINESE, AppLocaleManager.loadLanguage(context))

    AppLocaleManager.saveLanguage(context, AppLanguage.ENGLISH)
    assertEquals(AppLanguage.ENGLISH, AppLocaleManager.loadLanguage(context))

    AppLocaleManager.saveLanguage(context, AppLanguage.SYSTEM)
    assertEquals(AppLanguage.SYSTEM, AppLocaleManager.loadLanguage(context))

    val json = CarBackupManager.encodeToJson(
      CarAppBackupPayload(appLanguageName = AppLanguage.CHINESE.name)
    )
    val decoded = CarBackupManager.decodeFromJson(json).getOrThrow()
    assertEquals(AppLanguage.CHINESE.name, decoded.appLanguageName)
  }
}
