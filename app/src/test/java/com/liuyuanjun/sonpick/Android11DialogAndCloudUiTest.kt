package com.liuyuanjun.sonpick

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.liuyuanjun.sonpick.data.EqualizerPresetRepository
import com.liuyuanjun.sonpick.model.CarSystemHealth
import com.liuyuanjun.sonpick.ui.CarPlayerMainScreen
import com.liuyuanjun.sonpick.ui.dialogs.CarHealthDialog
import com.liuyuanjun.sonpick.ui.dialogs.CarThemeDialog
import com.liuyuanjun.sonpick.ui.dialogs.EqualizerSheet
import com.liuyuanjun.sonpick.ui.theme.CarThemePresets
import com.liuyuanjun.sonpick.ui.theme.MyApplicationTheme
import com.liuyuanjun.sonpick.viewmodel.CarPlayerViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h780dp-xhdpi", sdk = [30])
class Android11DialogAndCloudUiTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun privateCloudOpensAsFullPageAndNavigatesToConfigOnAndroid11Phone() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val viewModel = CarPlayerViewModel()
    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    // Click Cloud on side rail -> full-screen PrivateCloudScreen appears
    composeTestRule.onNodeWithTag("nav_item_webdav").performClick()
    composeTestRule.onNodeWithTag("private_cloud_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("private_cloud_close_btn").assertIsDisplayed()
    composeTestRule.onNodeWithText(context.getString(R.string.cloud_title)).assertIsDisplayed()
    composeTestRule.onNodeWithTag("open_webdav_config_screen_btn").assertIsDisplayed()

    // Jump from PrivateCloudScreen to full-screen WebDavConfigScreen
    composeTestRule.onNodeWithTag("open_webdav_config_screen_btn").performClick()
    composeTestRule.onNodeWithTag("webdav_config_screen").assertIsDisplayed()
    composeTestRule.onNodeWithText(context.getString(R.string.webdav_config_title)).assertIsDisplayed()

    // Back returns cleanly
    composeTestRule.onNodeWithTag("webdav_config_back_btn").performClick()
    composeTestRule.waitForIdle()
  }

  @Test
  fun equalizerDialogRendersVisibleTextOnAndroid11Phone() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    composeTestRule.setContent {
      MyApplicationTheme {
        EqualizerSheet(
          activePreset = EqualizerPresetRepository.presets[0],
          onSelectPreset = {},
          onDismiss = {}
        )
      }
    }

    composeTestRule.onNodeWithText(context.getString(R.string.eq_title), substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText(context.getString(R.string.eq_presets_label)).assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_eq_btn").assertIsDisplayed()
  }

  @Test
  fun healthDialogRendersVisibleTextOnAndroid11Phone() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    composeTestRule.setContent {
      MyApplicationTheme {
        CarHealthDialog(
          health = CarSystemHealth(usedRamMb = 148, hwDecoder = "MediaCodec AAC/FLAC"),
          onDismiss = {}
        )
      }
    }

    composeTestRule.onNodeWithText(context.getString(R.string.health_dialog_title)).assertIsDisplayed()
    composeTestRule.onNodeWithText(context.getString(R.string.health_gapless_title)).assertIsDisplayed()
    composeTestRule.onNodeWithTag("dismiss_health_btn").assertIsDisplayed()
  }

  @Test
  fun themeDialogRendersVisibleTextOnAndroid11Phone() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    composeTestRule.setContent {
      MyApplicationTheme {
        CarThemeDialog(
          currentTheme = CarThemePresets.defaultPreset,
          onSelectPreset = {},
          onToggleStealthNightMode = {},
          onSetCustomAccent = {},
          onResetDefault = {},
          onDismiss = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("car_theme_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText(context.getString(R.string.theme_dialog_title)).assertIsDisplayed()
    composeTestRule.onNodeWithText(context.getString(R.string.theme_stealth_night_title)).assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_theme_btn").assertIsDisplayed()
  }

  @Test
  fun playlistDrawerSourceFiltersActuallyFilterTracks() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val repo = com.liuyuanjun.sonpick.data.WebDavConfigRepository(context)
    repo.saveConfig(
      com.liuyuanjun.sonpick.model.WebDavConfig(
        id = "filter_test_srv",
        name = "私有云",
        url = "https://192.168.1.9:8443",
        username = "u",
        password = "p",
        isDefault = true
      )
    )
    val viewModel = CarPlayerViewModel(repo)
    val cloudRes = com.liuyuanjun.sonpick.webdav.WebDavResource(
      name = "周杰伦 - 晴天.flac",
      path = "/周杰伦 - 晴天.flac",
      isDirectory = false,
      isAudio = true
    )
    viewModel.playRemoteResource(cloudRes)

    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    // Open PlaylistDrawer
    composeTestRule.onNodeWithTag("playlist_drawer_btn").performClick()
    composeTestRule.onNodeWithTag("playlist_drawer").assertIsDisplayed()
    composeTestRule.onNodeWithTag("filter_webdav").performClick()
    composeTestRule.onNodeWithText(context.getString(R.string.drawer_queue_count, 1)).assertIsDisplayed()
    org.junit.Assert.assertTrue(composeTestRule.onAllNodesWithText("晴天", substring = true).fetchSemanticsNodes().size >= 2)

    // Switch to USB -> drawer list becomes empty
    composeTestRule.onNodeWithTag("filter_udisk").performClick()
    composeTestRule.onNodeWithTag("playlist_empty_state").assertIsDisplayed()
    composeTestRule.onNodeWithText(context.getString(R.string.drawer_queue_count, 0)).assertIsDisplayed()
    composeTestRule.onNodeWithText(context.getString(R.string.drawer_empty_usb)).assertIsDisplayed()

    // Switch to Local -> should show empty local state
    composeTestRule.onNodeWithTag("filter_local").performClick()
    composeTestRule.onNodeWithText(context.getString(R.string.drawer_queue_count, 0)).assertIsDisplayed()
    composeTestRule.onNodeWithText(context.getString(R.string.drawer_empty_local)).assertIsDisplayed()

    // Switch back to All -> cloud track reappears in drawer
    composeTestRule.onNodeWithTag("filter_all").performClick()
    composeTestRule.onNodeWithText(context.getString(R.string.drawer_queue_count, 1)).assertIsDisplayed()
    org.junit.Assert.assertTrue(composeTestRule.onAllNodesWithText("晴天", substring = true).fetchSemanticsNodes().size >= 2)

    // Close drawer and verify inline source badge + bottom audio spec pill, then toggle Vinyl -> Poster
    composeTestRule.onNodeWithTag("close_playlist_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("vinyl_source_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("controls_audio_spec_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("vinyl_disc_clickable_area").performClick()
    composeTestRule.mainClock.advanceTimeBy(500)
    composeTestRule.waitForIdle()
    val posterNode = composeTestRule.onNodeWithTag("poster_album_card", useUnmergedTree = true).fetchSemanticsNode()
    val bounds = posterNode.boundsInRoot
    org.junit.Assert.assertTrue("Expected positive square bounds but got $bounds", bounds.width > 10f && bounds.height > 10f)
    org.junit.Assert.assertEquals(bounds.width, bounds.height, 1.5f)
    composeTestRule.onNodeWithTag("poster_album_card", useUnmergedTree = true).assertIsDisplayed()

    repo.clearAllConfigs()
  }

  @Test
  fun editingWebDavConfigUpdatesInPlaceAndDeleteRequiresConfirmation() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val repo = com.liuyuanjun.sonpick.data.WebDavConfigRepository(context)
    repo.clearAllConfigs()
    repo.saveConfig(
      com.liuyuanjun.sonpick.model.WebDavConfig(
        id = "srv_1",
        name = "旧名称",
        url = "https://192.168.1.9:8443",
        username = "music-ro",
        password = "p1",
        isDefault = true
      )
    )
    val viewModel = CarPlayerViewModel(repo)

    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    // Navigate to PrivateCloudScreen -> WebDavConfigScreen
    composeTestRule.onNodeWithTag("nav_item_webdav").performClick()
    composeTestRule.onNodeWithTag("open_webdav_config_screen_btn").performClick()
    composeTestRule.onNodeWithTag("webdav_config_screen").assertIsDisplayed()

    // List-First UX: when saved configs exist, show saved server list and hide the form
    composeTestRule.onNodeWithTag("saved_server_srv_1").assertIsDisplayed()
    composeTestRule.onAllNodesWithTag("webdav_config_form_card").assertCountEquals(0)
    composeTestRule.onAllNodesWithTag("webdav_config_name_input").assertCountEquals(0)

    // Tap Edit on srv_1 -> opens form pre-filled; modify name and save -> updates in-place and returns to list
    composeTestRule.onNodeWithTag("edit_saved_server_srv_1").performClick()
    composeTestRule.onNodeWithTag("webdav_config_form_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("webdav_config_name_input").performTextReplacement("新名称V1")
    composeTestRule.onNodeWithTag("webdav_config_form_list")
      .performScrollToNode(hasTestTag("webdav_save_config_btn"))
    composeTestRule.onNodeWithTag("webdav_save_config_btn").performClick()
    composeTestRule.waitForIdle()

    // Verify it updated srv_1 in-place, did NOT create a second config, and returned to list mode
    org.junit.Assert.assertEquals(1, repo.getAllConfigs().size)
    org.junit.Assert.assertEquals("srv_1", repo.getAllConfigs()[0].id)
    org.junit.Assert.assertEquals("新名称V1", repo.getAllConfigs()[0].name)
    composeTestRule.onAllNodesWithTag("webdav_config_form_card").assertCountEquals(0)
    composeTestRule.onNodeWithTag("saved_server_srv_1").assertIsDisplayed()

    // Edit srv_1 a second time -> should STILL update srv_1 in-place and return to list
    composeTestRule.onNodeWithTag("edit_saved_server_srv_1").performClick()
    composeTestRule.onNodeWithTag("webdav_config_name_input").performTextReplacement("新名称V2")
    composeTestRule.onNodeWithTag("webdav_config_form_list")
      .performScrollToNode(hasTestTag("webdav_save_config_btn"))
    composeTestRule.onNodeWithTag("webdav_save_config_btn").performClick()
    composeTestRule.waitForIdle()

    org.junit.Assert.assertEquals(1, repo.getAllConfigs().size)
    org.junit.Assert.assertEquals("srv_1", repo.getAllConfigs()[0].id)
    org.junit.Assert.assertEquals("新名称V2", repo.getAllConfigs()[0].name)
    composeTestRule.onAllNodesWithTag("webdav_config_form_card").assertCountEquals(0)

    // Tap "+ New Config" -> opens blank create form; tapping Back-to-List returns to list without leaving screen
    composeTestRule.onNodeWithTag("webdav_new_server_btn").performClick()
    composeTestRule.onNodeWithTag("webdav_config_form_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("webdav_cancel_edit_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithTag("webdav_config_form_card").assertCountEquals(0)
    composeTestRule.onNodeWithTag("saved_server_srv_1").assertIsDisplayed()

    // Click delete on saved server card -> should show secondary confirmation dialog and NOT delete yet
    composeTestRule.onNodeWithTag("webdav_config_scroll_list")
      .performScrollToNode(hasTestTag("delete_saved_server_srv_1"))
    composeTestRule.onNodeWithTag("delete_saved_server_srv_1").performClick()
    composeTestRule.onNodeWithTag("confirm_delete_config_dialog").assertIsDisplayed()
    org.junit.Assert.assertEquals(1, repo.getAllConfigs().size)

    // Cancel deletion -> still 1 config
    composeTestRule.onNodeWithTag("cancel_delete_config_btn").performClick()
    composeTestRule.waitForIdle()
    org.junit.Assert.assertEquals(1, repo.getAllConfigs().size)

    // Click delete again and confirm -> config is deleted and empty-state automatically opens create form
    composeTestRule.onNodeWithTag("webdav_config_scroll_list")
      .performScrollToNode(hasTestTag("delete_saved_server_srv_1"))
    composeTestRule.onNodeWithTag("delete_saved_server_srv_1").performClick()
    composeTestRule.onNodeWithTag("confirm_delete_config_btn").performClick()
    composeTestRule.waitForIdle()
    org.junit.Assert.assertEquals(0, repo.getAllConfigs().size)
    composeTestRule.onNodeWithTag("webdav_config_form_card").assertIsDisplayed()

    repo.clearAllConfigs()
  }

  @Test
  fun offlineCacheConfigAndFilterUiWorksOnAndroid11Phone() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val repo = com.liuyuanjun.sonpick.data.WebDavConfigRepository(context)
    repo.clearAllConfigs()
    val viewModel = CarPlayerViewModel(repo)

    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    // Open PrivateCloudScreen
    composeTestRule.onNodeWithTag("nav_item_webdav").performClick()
    composeTestRule.onNodeWithTag("private_cloud_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("filter_offline_cached_chip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("open_cloud_cache_config_btn").assertIsDisplayed()

    // Open cache quota configuration dialog in PrivateCloudScreen
    composeTestRule.onNodeWithTag("open_cloud_cache_config_btn").performClick()
    composeTestRule.onNodeWithTag("cloud_cache_config_dialog").assertIsDisplayed()

    // Select 2GB (2048MB) cache quota
    composeTestRule.onNodeWithTag("cloud_cache_size_option_2048").performClick()
    composeTestRule.waitForIdle()
    org.junit.Assert.assertEquals(2048, viewModel.maxCacheSizeMb.value)

    // Click clear cache -> must show secondary confirmation buttons instead of closing immediately
    composeTestRule.onNodeWithTag("cloud_clear_cache_btn").performClick()
    composeTestRule.onNodeWithTag("cancel_cloud_clear_cache_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_cloud_clear_cache_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancel_cloud_clear_cache_btn").performClick()
    composeTestRule.waitForIdle()

    // Close dialog
    composeTestRule.onNodeWithTag("close_cloud_cache_config_btn").performClick()
    composeTestRule.waitForIdle()

    // Reset back to 512MB default
    viewModel.setMaxCacheSizeMb(512)
    org.junit.Assert.assertEquals(512, viewModel.maxCacheSizeMb.value)
  }

  @Test
  fun portraitPhoneUsesAdaptiveBottomNavBarWithCenteredOrb() {
    val viewModel = CarPlayerViewModel()
    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    // Portrait 360x780 must render bottom dock instead of left rail
    composeTestRule.onNodeWithTag("car_bottom_nav_bar").assertIsDisplayed()
    org.junit.Assert.assertEquals(
      0,
      composeTestRule.onAllNodes(hasTestTag("car_side_nav_bar")).fetchSemanticsNodes().size
    )

    // All 4 navigation destinations + centered Now-Playing orb must be visible
    composeTestRule.onNodeWithTag("nav_item_library").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_item_webdav").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_now_playing_orb").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_item_hud").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_item_settings").assertIsDisplayed()
    composeTestRule.onNodeWithTag("car_controls_bar").assertIsDisplayed()

    // Navigate to Settings -> bottom dock stays visible, playback controls bar hides
    composeTestRule.onNodeWithTag("nav_item_settings").performClick()
    composeTestRule.onNodeWithTag("car_settings_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("car_bottom_nav_bar").assertIsDisplayed()
    org.junit.Assert.assertEquals(
      0,
      composeTestRule.onAllNodes(hasTestTag("car_controls_bar")).fetchSemanticsNodes().size
    )

    // Tap centered Now-Playing orb -> returns to Now Playing & restores controls bar
    composeTestRule.onNodeWithTag("nav_now_playing_orb").performClick()
    composeTestRule.waitForIdle()
    org.junit.Assert.assertFalse(viewModel.showSettingsCenter.value)
    composeTestRule.onNodeWithTag("car_controls_bar").assertIsDisplayed()
  }

  @Test
  fun privateCloudOnDemandSearchAndWebDavSmartConfigWorkOnPhone() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = com.liuyuanjun.sonpick.data.WebDavConfigRepository(context)
    repo.clearAllConfigs()
    val viewModel = CarPlayerViewModel(repo)

    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    // 1. Open PrivateCloudScreen -> compact toolbar shows filter + count + on-demand search icon
    composeTestRule.onNodeWithTag("nav_item_webdav").performClick()
    composeTestRule.onNodeWithTag("private_cloud_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cloud_search_toggle_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cloud_track_count_pill").assertIsDisplayed()

    // Tap search icon -> expands inline search bar; tap close -> collapses back
    composeTestRule.onNodeWithTag("cloud_search_toggle_btn").performClick()
    composeTestRule.onNodeWithTag("cloud_search_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cloud_search_close_btn").performClick()
    composeTestRule.onNodeWithTag("cloud_search_toggle_btn").assertIsDisplayed()

    // 2. Switch to Directory Browser -> single-row toolbar with on-demand search toggle
    composeTestRule.onNodeWithTag("tab_remote_browser").performClick()
    composeTestRule.onNodeWithTag("remote_search_toggle_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("remote_search_toggle_btn").performClick()
    composeTestRule.onNodeWithTag("remote_search_input").assertIsDisplayed()

    // 3. Open WebDAV Config Screen -> form starts directly at top with Smart Paste, URL Help, Quick Chips & Phone Scan
    composeTestRule.onNodeWithTag("open_webdav_config_screen_btn").performClick()
    composeTestRule.onNodeWithTag("webdav_config_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("webdav_smart_paste_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("webdav_url_help_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("webdav_lan_scan_btn").assertIsDisplayed()

    // Tap quick URL token chips to build address cleanly without manual typing
    composeTestRule.onNodeWithTag("webdav_config_url_input").performTextReplacement("http://192.168.1.9")
    composeTestRule.onNodeWithTag("webdav_quick_token_:5244/dav").performClick()
    composeTestRule.onNodeWithText("http://192.168.1.9:5244/dav", substring = true).assertIsDisplayed()

    // Open Phone Scan LAN Pairing dialog and close it cleanly
    composeTestRule.onNodeWithTag("webdav_lan_scan_btn").performClick()
    composeTestRule.onNodeWithTag("lan_pairing_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("lan_pairing_close_btn").performClick()
    composeTestRule.waitForIdle()

    repo.clearAllConfigs()
  }

  @Test
  fun portraitSettingsCenterShowsEqualWidthFourSegmentBarAndReorganizedTabs() {
    val viewModel = CarPlayerViewModel()
    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    composeTestRule.onNodeWithTag("nav_item_settings").performClick()
    composeTestRule.onNodeWithTag("car_settings_screen").assertIsDisplayed()

    // Portrait 360dp shows equal-width 4-segment tab bar with all 4 tabs visible without horizontal scroll
    composeTestRule.onNodeWithTag("settings_portrait_tab_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_tab_equalizer").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_tab_theme").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_tab_performance").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_tab_driving_timer").assertIsDisplayed()

    // Switch to Display & Theme -> optics & display preferences are grouped cleanly
    composeTestRule.onNodeWithTag("settings_tab_theme").performClick()
    composeTestRule.onNodeWithTag("stealth_night_switch").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_theme_list")
      .performScrollToNode(hasTestTag("settings_lyric_font_large"))
    composeTestRule.onNodeWithTag("settings_lyric_font_large").assertIsDisplayed()

    // Switch to System & Data -> language, telemetry strip & backup card live together
    composeTestRule.onNodeWithTag("settings_tab_performance").performClick()
    composeTestRule.onNodeWithTag("settings_language_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("health_hw_telemetry_strip").assertExists()
    composeTestRule.onNodeWithTag("settings_backup_card").assertExists()

    // Switch to Driving & Timer -> focused driving switches & sleep timer
    composeTestRule.onNodeWithTag("settings_tab_driving_timer").performClick()
    composeTestRule.onNodeWithTag("settings_auto_resume_toggle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_keep_screen_on_toggle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_reverse_gear_toggle").assertIsDisplayed()
  }
}
