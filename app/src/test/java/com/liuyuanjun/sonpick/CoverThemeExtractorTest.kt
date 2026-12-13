package com.liuyuanjun.sonpick

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.ui.theme.CarThemePresets
import com.liuyuanjun.sonpick.ui.theme.CoverThemeExtractor
import com.liuyuanjun.sonpick.ui.theme.ExtractedCoverPalette
import com.liuyuanjun.sonpick.viewmodel.CarPlayerViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.R])
class CoverThemeExtractorTest {

  @Test
  fun `extracts dominant hue and distinct secondary accent from chromatic pixels`() {
    val pixels = IntArray(400) { idx ->
      if (idx < 280) 0xFFE63946.toInt() else 0xFF00B4D8.toInt() // 70% crimson red, 30% bright cyan
    }

    val palette = CoverThemeExtractor.extractPaletteFromPixels(pixels)
    assertNotNull("Chromatic pixels should yield an extracted palette", palette)

    val primaryHue = palette!!.primaryHue
    val redDistance = minOf(abs(primaryHue - 355f), 360f - abs(primaryHue - 355f))
    assertTrue("Primary hue ($primaryHue) should be near crimson red", redDistance < 20f)

    val accentHue = palette.accentHue
    val cyanDistance = minOf(abs(accentHue - 190f), 360f - abs(accentHue - 190f))
    assertTrue("Secondary accent hue ($accentHue) should detect cyan cluster", cyanDistance < 25f)
  }

  @Test
  fun `rejects monochrome pure white and pure black covers for graceful fallback`() {
    val whitePixels = IntArray(256) { 0xFFFFFFFF.toInt() }
    val blackPixels = IntArray(256) { 0xFF0A0A0A.toInt() }
    val grayPixels = IntArray(256) { 0xFF808080.toInt() }

    assertNull(CoverThemeExtractor.extractPaletteFromPixels(whitePixels))
    assertNull(CoverThemeExtractor.extractPaletteFromPixels(blackPixels))
    assertNull(CoverThemeExtractor.extractPaletteFromPixels(grayPixels))
  }

  @Test
  fun `automotive theme enforces anti-glare dark surfaces and WCAG contrast across all 360 hues`() {
    val onPrimaryDark = Color(0xFF04141B)

    for (hueStep in 0 until 360 step 15) {
      val palette = ExtractedCoverPalette(
        primaryHue = hueStep.toFloat(),
        primarySaturation = 0.85f,
        accentHue = ((hueStep + 45) % 360).toFloat(),
        accentSaturation = 0.80f
      )
      val theme = CoverThemeExtractor.buildAutomotiveTheme(CarThemePresets.defaultPreset, palette)

      val bgLum = CoverThemeExtractor.relativeLuminance(theme.background)
      assertTrue(
        "Background luminance ($bgLum) must stay anti-glare dark for hue=$hueStep",
        bgLum < 0.02f
      )

      val primaryVsSurface = CoverThemeExtractor.contrastRatio(theme.primary, theme.surfaceVariant)
      assertTrue(
        "Primary contrast vs surfaceVariant ($primaryVsSurface) must be >= 4.5 for hue=$hueStep",
        primaryVsSurface >= 4.5f
      )

      val primaryVsDarkText = CoverThemeExtractor.contrastRatio(theme.primary, onPrimaryDark)
      assertTrue(
        "Primary contrast vs dark button text ($primaryVsDarkText) must be >= 4.5 for hue=$hueStep",
        primaryVsDarkText >= 4.5f
      )

      val accentVsSurface = CoverThemeExtractor.contrastRatio(theme.accent, theme.surfaceVariant)
      assertTrue(
        "Accent contrast vs surfaceVariant ($accentVsSurface) must be >= 4.5 for hue=$hueStep",
        accentVsSurface >= 4.5f
      )
    }
  }

  @Test
  fun `stealth night mode preserves pure black cabin surfaces when applying cover palette`() {
    val stealthBase = CarThemePresets.defaultPreset.copy(isStealthNightMode = true)
    val palette = ExtractedCoverPalette(
      primaryHue = 35f,
      primarySaturation = 0.90f,
      accentHue = 210f,
      accentSaturation = 0.85f
    )

    val theme = CoverThemeExtractor.buildAutomotiveTheme(stealthBase, palette)
    assertTrue(theme.isStealthNightMode)
    assertEquals(Color(0xFF000000), theme.background)
    assertEquals(Color(0xFF0A0A0A), theme.surface)
    assertTrue(CoverThemeExtractor.contrastRatio(theme.primary, theme.surfaceVariant) >= 4.5f)
  }

  @Test
  fun `computes aggressive power-of-two downsampling for large covers`() {
    assertEquals(64, CoverThemeExtractor.computeInSampleSize(4000, 4000, 40))
    assertEquals(16, CoverThemeExtractor.computeInSampleSize(1000, 1000, 40))
    assertEquals(1, CoverThemeExtractor.computeInSampleSize(32, 32, 40))
  }

  @Test
  fun `extracts from local file with LRU caching and integrates cleanly with ViewModel`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    CoverThemeExtractor.clearCache()

    val coverFile = File(context.cacheDir, "test_warm_amber_cover.png")
    val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(0xFFFF7A00.toInt()) // Warm orange-amber cover
    FileOutputStream(coverFile).use { out ->
      bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
    }
    bmp.recycle()

    try {
      // 1. Direct extraction + LRU cache verification
      assertFalse(CoverThemeExtractor.getCachedPalette(coverFile.absolutePath).first)
      val palette = CoverThemeExtractor.extractFromCoverSource(context, coverFile.absolutePath)
      assertNotNull(palette)
      val (hit, cached) = CoverThemeExtractor.getCachedPalette(coverFile.absolutePath)
      assertTrue("Second lookup should hit in-memory LRU cache", hit)
      assertEquals(palette, cached)

      // 2. ViewModel integration (cache hit applies synchronously)
      val viewModel = CarPlayerViewModel()
      viewModel.resetToDefaultTheme()
      val basePrimary = viewModel.currentTheme.value.primary

      val track = MediaItem(
        id = "cover_theme_track_1",
        title = "日落大道",
        artist = "测试歌手",
        album = "暖金专辑",
        durationSec = 210,
        source = MediaSource.LOCAL,
        format = "FLAC",
        audioSpecs = "本地无损",
        mediaUrl = "",
        coverUrl = coverFile.absolutePath,
        gradientStart = 0xFF0D324D,
        gradientEnd = 0xFF007A87
      )
      viewModel.selectMedia(track)

      // Auto cover theme starts OFF -> theme stays default
      assertFalse(viewModel.isAutoCoverThemeEnabled.value)
      assertEquals(basePrimary, viewModel.currentTheme.value.primary)

      // Toggle ON -> theme updates immediately to warm amber cover hue
      viewModel.toggleAutoCoverTheme(true)
      assertTrue(viewModel.isAutoCoverThemeEnabled.value)
      assertTrue(viewModel.isCoverThemeApplied.value)
      assertNotEquals(basePrimary, viewModel.currentTheme.value.primary)

      // Toggling Stealth Night Mode keeps auto cover theme active while forcing pure black background
      viewModel.toggleStealthNightMode()
      assertTrue(viewModel.isAutoCoverThemeEnabled.value)
      assertEquals(Color(0xFF000000), viewModel.currentTheme.value.background)

      // Selecting a manual preset disables auto cover theme and applies that preset immediately
      viewModel.selectThemePreset(CarThemePresets.TRACK_RED)
      assertFalse(viewModel.isAutoCoverThemeEnabled.value)
      assertFalse(viewModel.isCoverThemeApplied.value)
      assertEquals(CarThemePresets.TRACK_RED.primary, viewModel.currentTheme.value.primary)

      // Switching to COVER_FLOW skin extracts & caches spatial backdrop synchronously on cache hit
      val preExtractedBackdrop = CoverThemeExtractor.extractBackdropFromCoverSource(context, coverFile.absolutePath)
      assertNotNull(preExtractedBackdrop)
      viewModel.selectPlayerSkin(com.liuyuanjun.sonpick.ui.theme.PlayerSkin.COVER_FLOW)
      assertEquals(com.liuyuanjun.sonpick.ui.theme.PlayerSkin.COVER_FLOW, viewModel.playerSkin.value)
      assertEquals(preExtractedBackdrop, viewModel.coverBackdrop.value)
    } finally {
      coverFile.delete()
      CoverThemeExtractor.clearCache()
    }
  }

  @Test
  fun `spatial cover backdrop preserves distinct left-center-right tones and white lyric legibility`() {
    val w = 30
    val h = 20
    val pixels = IntArray(w * h) { idx ->
      val col = idx % w
      when {
        col < 10 -> 0xFF3E8E9E.toInt() // Cool teal left
        col < 20 -> 0xFFD98B3A.toInt() // Warm sandstone center
        else -> 0xFF285575.toInt() // Deep azure right
      }
    }

    val backdrop = CoverThemeExtractor.extractBackdropFromPixels(pixels, w, h)
    assertNotNull(backdrop)
    val b = backdrop!!
    assertNotEquals("Left and center zones should reflect distinct album hues", b.leftColor, b.centerColor)

    // White lyrics must stay comfortably legible over every spatial backdrop zone
    val white = Color.White
    assertTrue(
      "White lyric contrast vs left backdrop should be >= 4.5",
      CoverThemeExtractor.contrastRatio(white, b.leftColor) >= 4.5f
    )
    assertTrue(
      "White lyric contrast vs center backdrop should be >= 4.5",
      CoverThemeExtractor.contrastRatio(white, b.centerColor) >= 4.5f
    )
    assertTrue(
      "Highlight lyric color contrast vs center backdrop should be >= 4.5",
      CoverThemeExtractor.contrastRatio(b.highlightColor, b.centerColor) >= 4.5f
    )

    // Stealth Night Mode strictly suppresses backdrop luminance for night driving
    val nightBackdrop = CoverThemeExtractor.applyNightOptics(b, isStealthNightMode = true)
    assertTrue(
      "Night backdrop center luminance must stay ultra-low anti-glare",
      CoverThemeExtractor.relativeLuminance(nightBackdrop.centerColor) < 0.025f
    )
  }

  @Test
  fun `lerpBackdrop interpolates colors smoothly and fallback avoids generic blue placeholder`() {
    val start = CoverThemeExtractor.buildFallbackBackdrop(
      theme = CarThemePresets.defaultPreset,
      gradientStart = 0xFF8C2D19,
      gradientEnd = 0xFF3E1912
    )
    val end = CoverThemeExtractor.buildFallbackBackdrop(
      theme = CarThemePresets.defaultPreset,
      gradientStart = 0xFF1E5E42,
      gradientEnd = 0xFF113626
    )

    assertEquals(start, CoverThemeExtractor.lerpBackdrop(start, end, 0f))
    assertEquals(end, CoverThemeExtractor.lerpBackdrop(start, end, 1f))

    val mid = CoverThemeExtractor.lerpBackdrop(start, end, 0.5f)
    assertNotEquals(start.centerColor, mid.centerColor)
    assertNotEquals(end.centerColor, mid.centerColor)

    // Generic default placeholder blue (0xFF0D324D) should fall back to neutral dark charcoal, not vivid blue
    val neutral = CoverThemeExtractor.buildFallbackBackdrop(
      theme = CarThemePresets.defaultPreset,
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF1B4965
    )
    assertTrue(
      "Neutral fallback should not be strongly blue-dominant (b=${neutral.centerColor.blue}, r=${neutral.centerColor.red})",
      (neutral.centerColor.blue - neutral.centerColor.red) < 0.08f
    )
  }

  @Test
  fun `adjacentTracks preloads previous and next deterministically and retains backdrop across unresolved cover transitions`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    CoverThemeExtractor.clearCache()

    val coverFile = File(context.cacheDir, "test_swipe_preload_cover.png")
    val bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(0xFFC85A32.toInt())
    FileOutputStream(coverFile).use { out ->
      bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
    }
    bmp.recycle()

    try {
      val preExtracted = CoverThemeExtractor.extractBackdropFromCoverSource(context, coverFile.absolutePath)
      assertNotNull(preExtracted)

      val viewModel = CarPlayerViewModel()
      viewModel.selectPlayerSkin(com.liuyuanjun.sonpick.ui.theme.PlayerSkin.COVER_FLOW)

      val tracks = listOf(
        MediaItem(
          id = "swipe_track_1",
          title = "第一首",
          artist = "歌手A",
          album = "专辑1",
          durationSec = 180,
          source = MediaSource.LOCAL,
          format = "FLAC",
          audioSpecs = "16bit/44.1kHz",
          mediaUrl = "",
          coverUrl = coverFile.absolutePath,
          gradientStart = 0xFF0D324D,
          gradientEnd = 0xFF007A87
        ),
        MediaItem(
          id = "swipe_track_2",
          title = "第二首",
          artist = "歌手B",
          album = "专辑2",
          durationSec = 200,
          source = MediaSource.WEBDAV,
          format = "FLAC",
          audioSpecs = "24bit/96kHz",
          mediaUrl = "",
          coverUrl = null, // Simulates uncached cover still loading
          gradientStart = 0xFF0D324D,
          gradientEnd = 0xFF007A87
        ),
        MediaItem(
          id = "swipe_track_3",
          title = "第三首",
          artist = "歌手C",
          album = "专辑3",
          durationSec = 220,
          source = MediaSource.LOCAL,
          format = "FLAC",
          audioSpecs = "16bit/44.1kHz",
          mediaUrl = "",
          coverUrl = coverFile.absolutePath,
          gradientStart = 0xFF0D324D,
          gradientEnd = 0xFF007A87
        )
      )

      viewModel.playFromQueue(
        tracks = tracks,
        startTrack = tracks[0],
        label = "测试列表",
        groupType = com.liuyuanjun.sonpick.model.LibraryQueueType.CUSTOM_PLAYLIST,
        groupId = "test_swipe_queue"
      )
      assertEquals(preExtracted, viewModel.coverBackdrop.value)
      assertEquals("swipe_track_3", viewModel.adjacentTracks.value.previous?.id)
      assertEquals("swipe_track_2", viewModel.adjacentTracks.value.next?.id)

      // Switching to track 2 (unresolved coverUrl == null) must retain the previous warm backdrop instead of flashing null/blue
      viewModel.playNext()
      assertEquals("swipe_track_2", viewModel.currentMedia.value.id)
      assertEquals(
        "Backdrop should hold previous cover palette while next track cover is resolving",
        preExtracted,
        viewModel.coverBackdrop.value
      )
      assertEquals("swipe_track_1", viewModel.adjacentTracks.value.previous?.id)
      assertEquals("swipe_track_3", viewModel.adjacentTracks.value.next?.id)

      // In SHUFFLE mode, playNext() must switch to the exact preloaded adjacentTracks.next
      viewModel.togglePlaybackMode() // SEQUENCE -> REPEAT_ONE
      viewModel.togglePlaybackMode() // REPEAT_ONE -> SHUFFLE
      val preloadedShuffleNext = viewModel.adjacentTracks.value.next
      assertNotNull("Shuffle mode should pre-resolve a deterministic next track", preloadedShuffleNext)
      assertNotEquals("swipe_track_2", preloadedShuffleNext?.id)
      viewModel.playNext()
      assertEquals(
        "playNext() in shuffle mode must match the preloaded swipe preview track",
        preloadedShuffleNext?.id,
        viewModel.currentMedia.value.id
      )
    } finally {
      coverFile.delete()
      CoverThemeExtractor.clearCache()
    }
  }
}


