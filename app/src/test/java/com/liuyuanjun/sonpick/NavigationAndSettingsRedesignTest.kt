package com.liuyuanjun.sonpick

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.liuyuanjun.sonpick.ui.CarPlayerMainScreen
import com.liuyuanjun.sonpick.ui.theme.MyApplicationTheme
import com.liuyuanjun.sonpick.viewmodel.CarPlayerViewModel
import com.liuyuanjun.sonpick.viewmodel.SettingsTab
import com.liuyuanjun.sonpick.viewmodel.ViewMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies the 1024x600 car landscape navigation redesign:
 * - Streamlined zero-scroll 4-item left rail + unified brand Home badge
 * - Bottom controls bar left mini Now-Playing card returning to main stage
 * - Embedded 4-tab Settings Center keeping rail & bottom controls bar visible
 * - Live Settings badges for active Sleep Timer & Reverse Gear Mute
 * - HUD toggle & brand badge one-tap exit back to Now Playing
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1024dp-h600dp-mdpi", sdk = [30])
class NavigationAndSettingsRedesignTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun sideNavRailShowsMinimalFourItemsAndUnifiedBrandBadge() {
    val viewModel = CarPlayerViewModel()
    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    // Unified brand monogram Home badge, 4 core nav items, and bottom Now-Playing orb must be displayed
    composeTestRule.onNodeWithTag("nav_brand_home").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_item_library").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_item_webdav").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_item_hud").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_item_settings").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_now_playing_orb").assertIsDisplayed()

    // Removed clutter items must no longer exist in the left navigation rail
    assertEquals(0, composeTestRule.onAllNodesWithTag("nav_item_music").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("nav_item_playlist").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("nav_item_eq").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("nav_item_theme").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("nav_item_health").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("nav_item_sleep_timer").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("nav_item_reverse_gear").fetchSemanticsNodes().size)
  }

  @Test
  fun embeddedSettingsCenterHidesBottomControlsAndNavOrbReturnsToNowPlaying() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val viewModel = CarPlayerViewModel()
    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    try {
      // Open embedded Settings Center -> left rail + orb stay visible, bottom controls bar hides
      composeTestRule.onNodeWithTag("nav_item_settings").performClick()
      composeTestRule.onNodeWithTag("car_settings_screen").assertIsDisplayed()
      composeTestRule.onNodeWithTag("car_side_nav_bar").assertIsDisplayed()
      composeTestRule.onNodeWithTag("nav_now_playing_orb").assertIsDisplayed()
      assertEquals(0, composeTestRule.onAllNodesWithTag("car_controls_bar").fetchSemanticsNodes().size)
      assertEquals(SettingsTab.EQUALIZER, viewModel.activeSettingsTab.value)
      composeTestRule.onNodeWithText(context.getString(R.string.eq_presets_label)).assertIsDisplayed()
      composeTestRule.onNodeWithTag("eq_replay_gain_toggle").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("eq_audio_fade_toggle").performScrollTo().assertIsDisplayed()

      // Switch to Display & Theme tab -> verify grouped optics, display/lyric prefs, 2-col theme grid & reset toast
      composeTestRule.onNodeWithTag("settings_tab_theme").performClick()
      assertEquals(SettingsTab.THEME, viewModel.activeSettingsTab.value)
      composeTestRule.onNodeWithText(context.getString(R.string.theme_stealth_night_title)).assertIsDisplayed()
      composeTestRule.onNodeWithTag("settings_auto_night_toggle").assertIsDisplayed()
      composeTestRule.onNodeWithTag("settings_reset_theme_btn").assertIsDisplayed()
      composeTestRule.onNodeWithTag("settings_theme_list")
        .performScrollToNode(androidx.compose.ui.test.hasTestTag("settings_auto_hide_bar_toggle"))
      composeTestRule.onNodeWithTag("settings_auto_hide_bar_toggle").assertIsDisplayed()
      composeTestRule.onNodeWithTag("settings_theme_list")
        .performScrollToNode(androidx.compose.ui.test.hasTestTag("settings_lyric_font_large"))
      composeTestRule.onNodeWithTag("settings_lyric_font_large").assertIsDisplayed()
      composeTestRule.onNodeWithTag("settings_theme_list")
        .performScrollToNode(androidx.compose.ui.test.hasTestTag("theme_preset_grid_row"))
      composeTestRule.onAllNodesWithTag("theme_preset_grid_row")[0].assertIsDisplayed()
      composeTestRule.onNodeWithTag("settings_reset_theme_btn").performClick()
      composeTestRule.onNodeWithTag("settings_feedback_toast").assertIsDisplayed()

      // Switch to System & Data tab -> verify language, cache, lite mode, compact telemetry strip & JSON backup
      composeTestRule.onNodeWithTag("settings_tab_performance").performClick()
      assertEquals(SettingsTab.PERFORMANCE, viewModel.activeSettingsTab.value)
      composeTestRule.onNodeWithTag("settings_language_card").assertIsDisplayed()
      composeTestRule.onNodeWithText(context.getString(R.string.health_gapless_title)).assertIsDisplayed()
      composeTestRule.onNodeWithTag("lite_performance_mode_card").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("health_hw_telemetry_strip").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("settings_export_backup_btn").performScrollTo().assertIsDisplayed()

      // Switch to Driving & Timer tab -> verify grouped Auto-Resume, Keep Screen On, Reverse Mute & Sleep Timer
      composeTestRule.onNodeWithTag("settings_tab_driving_timer").performClick()
      assertEquals(SettingsTab.DRIVING_TIMER, viewModel.activeSettingsTab.value)
      composeTestRule.onNodeWithTag("settings_auto_resume_toggle").assertIsDisplayed()
      composeTestRule.onNodeWithTag("settings_keep_screen_on_toggle").assertIsDisplayed()
      composeTestRule.onNodeWithTag("sleep_timer_option_15").performScrollTo().performClick()
      assertTrue(viewModel.isSleepTimerActive.value)
      assertEquals(15, viewModel.sleepTimerRemainingMin.value)
      composeTestRule.onNodeWithTag("nav_settings_badge_sleep", useUnmergedTree = true).assertIsDisplayed()

      // Toggle Reverse Gear Mute -> red R badge takes priority on left rail
      composeTestRule.onNodeWithTag("settings_reverse_gear_toggle").performScrollTo().performClick()
      assertTrue(viewModel.isReverseMuted.value)
      composeTestRule.onNodeWithTag("nav_settings_badge_reverse", useUnmergedTree = true).assertIsDisplayed()

      // Tap left-rail Now Playing orb -> closes Settings Center, returns to Now Playing & restores controls bar with reverse mute banner + audio spec pill
      composeTestRule.onNodeWithTag("nav_now_playing_orb").performClick()
      composeTestRule.waitForIdle()
      assertFalse(viewModel.showSettingsCenter.value)
      assertEquals(ViewMode.MUSIC, viewModel.currentViewMode.value)
      composeTestRule.onNodeWithTag("car_controls_bar").assertIsDisplayed()
      composeTestRule.onNodeWithTag("reverse_mute_banner").assertIsDisplayed()
      composeTestRule.onNodeWithTag("controls_audio_spec_badge").assertIsDisplayed()
    } finally {
      // Always clean up timer coroutine so Robolectric looper exits immediately
      viewModel.cancelSleepTimer()
    }
  }

  @Test
  fun hudModeTogglesOffAndBrandBadgeReturnsToNowPlaying() {
    val viewModel = CarPlayerViewModel()
    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    // Enter HUD mode
    composeTestRule.onNodeWithTag("nav_item_hud").performClick()
    assertEquals(ViewMode.HUD_DRIVING, viewModel.currentViewMode.value)

    // Clicking HUD again exits back to Now Playing
    composeTestRule.onNodeWithTag("nav_item_hud").performClick()
    assertEquals(ViewMode.MUSIC, viewModel.currentViewMode.value)

    // Enter HUD again and click top brand monogram badge -> returns to Now Playing
    composeTestRule.onNodeWithTag("nav_item_hud").performClick()
    assertEquals(ViewMode.HUD_DRIVING, viewModel.currentViewMode.value)
    composeTestRule.onNodeWithTag("nav_brand_home").performClick()
    assertEquals(ViewMode.MUSIC, viewModel.currentViewMode.value)

    // Open Music Library -> bottom CarControlsBar hides to maximize browse area;
    // all library tabs & left-rail circular Now-Playing orb are displayed
    composeTestRule.onNodeWithTag("nav_item_library").performClick()
    assertTrue(viewModel.showMusicLibrary.value)
    assertEquals(0, composeTestRule.onAllNodesWithTag("car_controls_bar").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("library_tab_songs").assertIsDisplayed()
    composeTestRule.onNodeWithTag("library_tab_albums").assertIsDisplayed()
    composeTestRule.onNodeWithTag("library_tab_artists").assertIsDisplayed()
    composeTestRule.onNodeWithTag("library_tab_favorites").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_now_playing_orb").assertIsDisplayed()

    // Tap left-rail circular Now-Playing orb -> returns to Now Playing & restores bottom bar
    composeTestRule.onNodeWithTag("nav_now_playing_orb").performClick()
    composeTestRule.waitForIdle()
    assertFalse(viewModel.showMusicLibrary.value)
    assertEquals(ViewMode.MUSIC, viewModel.currentViewMode.value)
    composeTestRule.onNodeWithTag("car_controls_bar").assertIsDisplayed()
  }

  @Test
  fun vinylDiscShowsInlineSourceBadgeWithoutOverlappingDiscAndFormatsAudioSpecs() {
    val flacWithSize = com.liuyuanjun.sonpick.model.MediaItem(
      id = "track_flac_1",
      title = "晴天",
      artist = "周杰伦",
      album = "叶惠美",
      durationSec = 269,
      format = "FLAC",
      audioSpecs = "云端无损母带",
      source = com.liuyuanjun.sonpick.model.MediaSource.WEBDAV,
      contentLength = 32_280_000L, // ~960 kbps
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF007A87
    )
    assertEquals(
      "FLAC · 960k",
      com.liuyuanjun.sonpick.ui.components.formatCompactAudioBadge(flacWithSize)
    )
    assertEquals(
      "FLAC",
      com.liuyuanjun.sonpick.ui.components.formatCompactAudioBadge(flacWithSize.copy(contentLength = 0L))
    )
    assertEquals(
      null,
      com.liuyuanjun.sonpick.ui.components.formatCompactAudioBadge(com.liuyuanjun.sonpick.model.STANDBY_EMPTY_MEDIA)
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        com.liuyuanjun.sonpick.ui.components.VinylDiscView(
          mediaItem = flacWithSize,
          isPlaying = false
        )
      }
    }

    // Source badge now sits inline next to artist • album; audio format/bitrate moved to CarControlsBar
    val context = ApplicationProvider.getApplicationContext<Context>()
    composeTestRule.onNodeWithTag("vinyl_source_badge").assertIsDisplayed()
    composeTestRule.onNodeWithText(context.getString(R.string.source_webdav)).assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("vinyl_format_badge").fetchSemanticsNodes().size)
    // Redundant Vinyl/Poster text badge must be completely absent
    assertEquals(0, composeTestRule.onAllNodesWithTag("disc_mode_badge").fetchSemanticsNodes().size)
  }

  @Test
  fun privateCloudUsesDualPaneWithUnifiedHeaderAndOrbReturnsToNowPlaying() {
    val viewModel = CarPlayerViewModel()
    composeTestRule.setContent {
      MyApplicationTheme {
        CarPlayerMainScreen(viewModel = viewModel)
      }
    }

    // Open Private Cloud from left rail -> embedded dual-pane keeps left nav rail & hides bottom bar
    composeTestRule.onNodeWithTag("nav_item_webdav").performClick()
    composeTestRule.onNodeWithTag("private_cloud_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("car_side_nav_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("private_cloud_close_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("open_cloud_cache_config_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("filter_offline_cached_chip").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("car_controls_bar").fetchSemanticsNodes().size)

    // Tap Now Playing orb -> closes Private Cloud and restores Now Playing + bottom controls bar
    composeTestRule.onNodeWithTag("nav_now_playing_orb").performClick()
    composeTestRule.waitForIdle()
    assertFalse(viewModel.showWebDavSheet.value)
    assertEquals(ViewMode.MUSIC, viewModel.currentViewMode.value)
    composeTestRule.onNodeWithTag("car_controls_bar").assertIsDisplayed()
  }

  @Test
  fun nowPlayingOrbTogglesControlsBarExpandWhenTuckedInImmersiveMode() {
    val viewModel = CarPlayerViewModel()
    viewModel.toggleAutoHideControlsBar(true)
    val sampleTrack = com.liuyuanjun.sonpick.model.MediaItem(
      id = "orb_test_1",
      title = "夜曲",
      artist = "周杰伦",
      album = "十一月的萧邦",
      durationSec = 226,
      format = "FLAC",
      audioSpecs = "960k",
      source = com.liuyuanjun.sonpick.model.MediaSource.LOCAL,
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF007A87
    )
    viewModel.selectMedia(sampleTrack)

    composeTestRule.mainClock.autoAdvance = false
    try {
      composeTestRule.setContent {
        MyApplicationTheme {
          CarPlayerMainScreen(viewModel = viewModel)
        }
      }
      composeTestRule.mainClock.advanceTimeByFrame()

      composeTestRule.onNodeWithTag("car_controls_bar").assertIsDisplayed()
      assertEquals(
        0,
        composeTestRule.onAllNodesWithTag("nav_orb_expand_indicator", useUnmergedTree = true)
          .fetchSemanticsNodes().size
      )

      // Tap bottom-left Now Playing orb -> tucks controls bar left into the orb
      composeTestRule.onNodeWithTag("nav_now_playing_orb").performClick()
      composeTestRule.mainClock.advanceTimeBy(400)
      composeTestRule.onNodeWithTag("nav_orb_expand_indicator", useUnmergedTree = true).assertIsDisplayed()
      composeTestRule.onNodeWithTag("nav_orb_progress_ring", useUnmergedTree = true).assertIsDisplayed()
      composeTestRule.onNodeWithTag("controls_bar_wake_zone").assertIsDisplayed()

      // Tap bottom-left Now Playing orb again -> expands controls bar back out immediately
      composeTestRule.onNodeWithTag("nav_now_playing_orb").performClick()
      composeTestRule.mainClock.advanceTimeBy(400)
      composeTestRule.onNodeWithTag("car_controls_bar").assertIsDisplayed()
      assertEquals(
        0,
        composeTestRule.onAllNodesWithTag("nav_orb_expand_indicator", useUnmergedTree = true)
          .fetchSemanticsNodes().size
      )
    } finally {
      if (viewModel.isPlaying.value) {
        viewModel.togglePlayPause()
      }
      composeTestRule.mainClock.autoAdvance = true
      composeTestRule.mainClock.advanceTimeByFrame()
    }

    // Verify orb only spins on sub-screens (never simultaneously with the main vinyl disc)
    assertFalse(
      com.liuyuanjun.sonpick.ui.components.shouldSpinNowPlayingOrb(
        isPlaying = true,
        isNowPlayingActive = true,
        isLiteMode = false,
        hasTrack = true
      )
    )
    assertTrue(
      com.liuyuanjun.sonpick.ui.components.shouldSpinNowPlayingOrb(
        isPlaying = true,
        isNowPlayingActive = false,
        isLiteMode = false,
        hasTrack = true
      )
    )
    assertFalse(
      com.liuyuanjun.sonpick.ui.components.shouldSpinNowPlayingOrb(
        isPlaying = true,
        isNowPlayingActive = false,
        isLiteMode = true,
        hasTrack = true
      )
    )

    // Verify slim vinyl rim proportion (~80.7% cover diameter, ~19.3% black rim)
    val artToDiscRatio = com.liuyuanjun.sonpick.ui.components.VINYL_ART_RATIO / com.liuyuanjun.sonpick.ui.components.VINYL_BODY_RATIO
    assertTrue("Expected slim vinyl rim with cover >= 78% of disc, got $artToDiscRatio", artToDiscRatio >= 0.78f)
    assertTrue("Expected visible vinyl rim with cover <= 84% of disc, got $artToDiscRatio", artToDiscRatio <= 0.84f)
  }
}
