package com.liuyuanjun.sonpick

import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.liuyuanjun.sonpick.engine.CarMediaPlayerEngine
import com.liuyuanjun.sonpick.engine.LocalWebDavStreamProxy
import com.liuyuanjun.sonpick.model.LyricFontSize
import com.liuyuanjun.sonpick.viewmodel.CarPlayerViewModel
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.HttpURLConnection
import java.net.URL

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.R])
class PlaybackStabilityAndAudioTest {

  @Test
  fun localWebDavStreamProxyInfersAudioMimeTypesAndChecksSameOrigin() {
    assertEquals(
      "audio/flac",
      LocalWebDavStreamProxy.inferAudioMimeType("https://nas.local/dav/01.flac", "application/octet-stream")
    )
    assertEquals(
      "audio/mpeg",
      LocalWebDavStreamProxy.inferAudioMimeType("https://nas.local/dav/song.mp3?token=1", null)
    )
    assertEquals(
      "audio/mp4",
      LocalWebDavStreamProxy.inferAudioMimeType("https://nas.local/dav/song.m4a", "binary/octet-stream")
    )
    assertEquals(
      "audio/wav",
      LocalWebDavStreamProxy.inferAudioMimeType("https://nas.local/dav/test.wav", "application/octet-stream")
    )
    assertEquals(
      "audio/ogg",
      LocalWebDavStreamProxy.inferAudioMimeType("https://nas.local/dav/stream.bin", "audio/ogg; charset=utf-8")
    )

    assertTrue(
      LocalWebDavStreamProxy.isSameOriginHost(
        "https://nas.home.local:5244/dav/a.flac",
        "https://nas.home.local:5244/dav/b.flac"
      )
    )
    assertTrue(
      LocalWebDavStreamProxy.isSameOriginHost(
        "https://nas.home.local/dav/a.flac",
        "https://nas.home.local:443/dav/b.flac"
      )
    )
    assertFalse(
      LocalWebDavStreamProxy.isSameOriginHost(
        "https://nas.home.local:5244/dav/a.flac",
        "https://oss.cloud.example/signed/a.flac"
      )
    )
  }

  @Test
  fun localWebDavStreamProxyForwardsRange206AndStripsAuthAcrossCrossOriginRedirect() {
    var firstHopAuth: String? = null
    var secondHopAuth: String? = "NOT_CALLED"
    var secondHopRange: String? = null

    val mockClient = OkHttpClient.Builder()
      .followRedirects(false)
      .followSslRedirects(false)
      .addInterceptor { chain ->
        val req = chain.request()
        val url = req.url.toString()
        if (url.startsWith("https://nas.home.local:5244/")) {
          firstHopAuth = req.header("Authorization")
          Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(302)
            .message("Found")
            .header("Location", "https://cdn.cloud.example/signed/track.flac")
            .body(ByteArray(0).toResponseBody(null))
            .build()
        } else {
          secondHopAuth = req.header("Authorization")
          secondHopRange = req.header("Range")
          val payload = "LaC!".toByteArray(Charsets.ISO_8859_1)
          Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(206)
            .message("Partial Content")
            .header("Content-Type", "application/octet-stream")
            .header("Content-Range", "bytes 2-5/10")
            .header("Content-Length", payload.size.toString())
            .header("Accept-Ranges", "bytes")
            .body(payload.toResponseBody("application/octet-stream".toMediaType()))
            .build()
        }
      }
      .build()

    val proxy = LocalWebDavStreamProxy(clientProvider = { mockClient })
    try {
      val localUrl = proxy.registerStream(
        remoteUrl = "https://nas.home.local:5244/dav/music/test.flac",
        username = "driver",
        password = "secret"
      )
      assertNotNull(localUrl)
      assertTrue(localUrl!!.startsWith("http://127.0.0.1:"))
      assertTrue(localUrl.endsWith(".flac"))

      val conn = URL(localUrl).openConnection() as HttpURLConnection
      conn.connectTimeout = 3000
      conn.readTimeout = 3000
      conn.setRequestProperty("Range", "bytes=2-5")

      assertEquals(206, conn.responseCode)
      assertEquals("audio/flac", conn.getHeaderField("Content-Type"))
      assertEquals("bytes 2-5/10", conn.getHeaderField("Content-Range"))
      val bodyText = conn.inputStream.bufferedReader(Charsets.ISO_8859_1).readText()
      assertEquals("LaC!", bodyText)
      conn.disconnect()

      assertNotNull("Expected Basic auth header on origin NAS hop", firstHopAuth)
      assertTrue(firstHopAuth!!.startsWith("Basic "))
      assertNull("Basic auth header MUST be stripped on cross-origin redirect", secondHopAuth)
      assertEquals("bytes=2-5", secondHopRange)
    } finally {
      proxy.shutdown()
    }
  }

  @Test
  fun defaultAudioSettingsAvoidSoftwareAttenuationAndBypassFlatHardwareDsp() {
    val vm = CarPlayerViewModel()
    assertEquals(1.0f, vm.volume.value, 0.001f)
    assertFalse("ReplayGain should default to OFF so tracks play at full unity volume", vm.isReplayGainEnabled.value)

    val context = ApplicationProvider.getApplicationContext<Context>()
    val engine = CarMediaPlayerEngine(context)
    try {
      // Fresh engine on default flat preset should NOT attach hardware AudioEffects
      assertFalse(engine.shouldAttachHardwareDspEffects())

      // Applying flat 0 dB sliders stays bit-transparent
      engine.applyEqualizerPreset(
        bands = listOf(0f, 0f, 0f, 0f, 0f),
        bassBoostStrength = 0f,
        surroundStrength = 0f,
        loudnessStrength = 0f
      )
      assertFalse(engine.shouldAttachHardwareDspEffects())

      // Boosting any EQ band activates hardware DSP
      engine.applyEqualizerPreset(
        bands = listOf(3.0f, 0f, 0f, 0f, 0f),
        bassBoostStrength = 0f,
        surroundStrength = 0f,
        loudnessStrength = 0f
      )
      assertTrue(engine.shouldAttachHardwareDspEffects())

      // Master EQ bypass disables hardware DSP even when bands are boosted
      engine.setEqualizerEnabled(false)
      assertFalse(engine.shouldAttachHardwareDspEffects())

      // Re-enabling EQ restores DSP demand; resetting to flat bypasses again
      engine.setEqualizerEnabled(true)
      assertTrue(engine.shouldAttachHardwareDspEffects())
      engine.applyEqualizerPreset(
        bands = listOf(0f, 0f, 0f, 0f, 0f),
        bassBoostStrength = 0f,
        surroundStrength = 0f,
        loudnessStrength = 0f
      )
      assertFalse(engine.shouldAttachHardwareDspEffects())
    } finally {
      engine.release()
    }
  }

  @Test
  fun lyricFontSizeTiersAreProportionallySteppedDownWithMediumMatchingPreviousSmall() {
    assertEquals(14.5f, LyricFontSize.SMALL.activeSp, 0.01f)
    assertEquals(11.5f, LyricFontSize.SMALL.inactiveSp, 0.01f)

    assertEquals(17f, LyricFontSize.MEDIUM.activeSp, 0.01f)
    assertEquals(13f, LyricFontSize.MEDIUM.inactiveSp, 0.01f)
    assertEquals(11.5f, LyricFontSize.MEDIUM.translationActiveSp, 0.01f)
    assertEquals(10f, LyricFontSize.MEDIUM.translationInactiveSp, 0.01f)

    assertEquals(20f, LyricFontSize.LARGE.activeSp, 0.01f)
    assertEquals(14.5f, LyricFontSize.LARGE.inactiveSp, 0.01f)

    assertTrue(LyricFontSize.SMALL.activeSp < LyricFontSize.MEDIUM.activeSp)
    assertTrue(LyricFontSize.MEDIUM.activeSp < LyricFontSize.LARGE.activeSp)
    assertTrue(LyricFontSize.SMALL.inactiveSp < LyricFontSize.MEDIUM.inactiveSp)
    assertTrue(LyricFontSize.MEDIUM.inactiveSp < LyricFontSize.LARGE.inactiveSp)
  }

  @Test
  fun localWebDavStreamProxyResolvesRelativeAndCjkSpaceRedirectLocations() {
    val resolvedRelative = LocalWebDavStreamProxy.resolveRedirectUrl(
      "https://nas.home.local:5244/dav/music/01.flac",
      "/d/Lossless Album/01 晴天.flac?sign=abc"
    )
    assertTrue(resolvedRelative.startsWith("https://nas.home.local:5244/d/"))
    assertTrue(resolvedRelative.contains("sign=abc"))
    assertFalse("Resolved URL must percent-encode raw spaces", resolvedRelative.contains(" "))

    val resolvedAbsolute = LocalWebDavStreamProxy.resolveRedirectUrl(
      "https://nas.home.local:5244/dav/01.flac",
      "https://cdn.example.com/audio/My Song.flac"
    )
    assertEquals("https://cdn.example.com/audio/My%20Song.flac", resolvedAbsolute)
  }

  @Test
  fun preloadEngineRejectsHtmlAndXmlErrorPayloadsWhileAcceptingAudioStreams() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val engine = com.liuyuanjun.sonpick.engine.CarGaplessPreloadEngine(context)
    assertTrue(engine.isInvalidAudioErrorContentType("text/html"))
    assertTrue(engine.isInvalidAudioErrorContentType("application/xhtml+xml"))
    assertTrue(engine.isInvalidAudioErrorContentType("application/xml"))
    assertTrue(engine.isInvalidAudioErrorContentType("text/xml"))
    assertTrue(engine.isInvalidAudioErrorContentType("application/json"))
    assertTrue(engine.isInvalidAudioErrorContentType("text/plain"))

    assertFalse(engine.isInvalidAudioErrorContentType("audio/flac"))
    assertFalse(engine.isInvalidAudioErrorContentType("application/octet-stream"))
    assertFalse(engine.isInvalidAudioErrorContentType(null))
  }

  @Test
  fun coverThemeExtractorPopulatesPaletteCacheWhenExtractingBackdropFromFile() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val coverFile = java.io.File(context.cacheDir, "test_backdrop_single_decode.png")
    com.liuyuanjun.sonpick.ui.theme.CoverThemeExtractor.clearCache()
    try {
      val bmp = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888)
      bmp.eraseColor(android.graphics.Color.rgb(30, 144, 255))
      java.io.FileOutputStream(coverFile).use { out ->
        bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
      }
      bmp.recycle()

      val backdrop = com.liuyuanjun.sonpick.ui.theme.CoverThemeExtractor
        .extractBackdropFromCoverSource(context, coverFile.absolutePath)
      assertNotNull(backdrop)

      val (paletteCached, cachedPalette) = com.liuyuanjun.sonpick.ui.theme.CoverThemeExtractor
        .getCachedPalette(coverFile.absolutePath)
      assertTrue("Extracting backdrop should warm paletteCache to prevent duplicate disk decode", paletteCached)
      assertNotNull(cachedPalette)
    } finally {
      coverFile.delete()
      com.liuyuanjun.sonpick.ui.theme.CoverThemeExtractor.clearCache()
    }
  }
}
