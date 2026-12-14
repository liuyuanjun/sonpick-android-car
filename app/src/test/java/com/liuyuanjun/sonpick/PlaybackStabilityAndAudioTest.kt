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

  @Test
  fun localWebDavStreamProxyChunksOpenEndedGetAndCachesRedirectAndPrefetchedHead() {
    val fullPayload = ByteArray(200) { idx -> ((idx * 37) and 0xFF).toByte() }
    val originHits = java.util.concurrent.atomic.AtomicInteger(0)
    val cdnRanges = java.util.Collections.synchronizedList(mutableListOf<String?>())
    var cdnVersion = 1
    var expireV1 = false

    val mockClient = OkHttpClient.Builder()
      .followRedirects(false)
      .followSslRedirects(false)
      .addInterceptor { chain ->
        val req = chain.request()
        val url = req.url.toString()
        if (url.startsWith("https://nas.home.local:5244/")) {
          originHits.incrementAndGet()
          Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(302)
            .message("Found")
            .header("Location", "https://cdn.cloud.example/signed/v$cdnVersion/track.flac")
            .body(ByteArray(0).toResponseBody(null))
            .build()
        } else {
          if (expireV1 && url.contains("/v1/")) {
            return@addInterceptor Response.Builder()
              .request(req)
              .protocol(Protocol.HTTP_1_1)
              .code(403)
              .message("Forbidden")
              .body(ByteArray(0).toResponseBody(null))
              .build()
          }
          val range = req.header("Range")
          cdnRanges.add(range)
          val parsed = LocalWebDavStreamProxy.parseClientRange(range)
          val start = parsed?.start?.toInt() ?: 0
          val end = minOf(parsed?.end?.toInt() ?: (fullPayload.size - 1), fullPayload.size - 1)
          val slice = fullPayload.copyOfRange(start, end + 1)
          Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(206)
            .message("Partial Content")
            .header("Content-Type", "application/octet-stream")
            .header("Content-Range", "bytes $start-$end/${fullPayload.size}")
            .header("Content-Length", slice.size.toString())
            .header("Accept-Ranges", "bytes")
            .body(slice.toResponseBody("application/octet-stream".toMediaType()))
            .build()
        }
      }
      .build()

    val proxy = LocalWebDavStreamProxy(
      clientProvider = { mockClient },
      initialChunkBytes = 64,
      streamChunkBytes = 64
    )
    try {
      val remoteUrl = "https://nas.home.local:5244/dav/music/chunked.flac"

      // 1. Lite Mode must skip background head prefetch completely
      proxy.prefetchStreamHead(remoteUrl, "user", "pass", isLiteMode = true)
      assertFalse(proxy.hasCachedHead(remoteUrl))
      assertEquals(0, originHits.get())

      // 2. Standard prefetch warms head cache (0..63) + caches 302 direct CDN URL
      assertTrue(proxy.prefetchStreamHeadSync(remoteUrl, "user", "pass"))
      assertTrue(proxy.hasCachedHead(remoteUrl))
      assertEquals("https://cdn.cloud.example/signed/v1/track.flac", proxy.getCachedRedirectUrl(remoteUrl))
      assertEquals(1, originHits.get())
      assertEquals(listOf("bytes=0-63"), cdnRanges.toList())

      val localUrl = proxy.registerStream(remoteUrl, "user", "pass")!!

      // 3. HEAD request is answered directly from prefetched metadata with ZERO network calls
      val headConn = URL(localUrl).openConnection() as HttpURLConnection
      headConn.requestMethod = "HEAD"
      assertEquals(200, headConn.responseCode)
      assertEquals("200", headConn.getHeaderField("Content-Length"))
      assertEquals("audio/flac", headConn.getHeaderField("Content-Type"))
      headConn.disconnect()
      assertEquals(1, originHits.get())
      assertEquals(1, cdnRanges.size)

      // 4. Small probe inside prefetched head (bytes=0-31) serves from memory with ZERO network calls
      val probeConn = URL(localUrl).openConnection() as HttpURLConnection
      probeConn.setRequestProperty("Range", "bytes=0-31")
      assertEquals(206, probeConn.responseCode)
      assertEquals("bytes 0-31/200", probeConn.getHeaderField("Content-Range"))
      val probeBytes = probeConn.inputStream.readBytes()
      probeConn.disconnect()
      assertTrue(fullPayload.copyOfRange(0, 32).contentEquals(probeBytes))
      assertEquals(1, originHits.get())
      assertEquals(1, cdnRanges.size)

      // 5. Full open-ended GET streams cached head (0..63) first, then fetches remaining chunks
      //    (64..127, 128..191, 192..199) directly from cached CDN URL without hitting origin NAS again!
      val fullConn = URL(localUrl).openConnection() as HttpURLConnection
      assertEquals(200, fullConn.responseCode)
      assertEquals("200", fullConn.getHeaderField("Content-Length"))
      val streamedAll = fullConn.inputStream.readBytes()
      fullConn.disconnect()
      assertTrue("Full chunked stream must match original payload byte-for-byte", fullPayload.contentEquals(streamedAll))
      assertEquals("Cached 302 redirect should avoid extra origin NAS hops", 1, originHits.get())
      assertEquals(
        listOf("bytes=0-63", "bytes=64-127", "bytes=128-191", "bytes=192-199"),
        cdnRanges.toList()
      )

      // 6. When cached signed v1 CDN URL expires (403), proxy evicts cache and seamlessly re-resolves v2
      expireV1 = true
      cdnVersion = 2
      val seekConn = URL(localUrl).openConnection() as HttpURLConnection
      seekConn.setRequestProperty("Range", "bytes=150-169")
      assertEquals(206, seekConn.responseCode)
      val seekBytes = seekConn.inputStream.readBytes()
      seekConn.disconnect()
      assertTrue(fullPayload.copyOfRange(150, 170).contentEquals(seekBytes))
      assertEquals("Expired signed CDN URL should re-resolve once from origin", 2, originHits.get())
      assertEquals("https://cdn.cloud.example/signed/v2/track.flac", proxy.getCachedRedirectUrl(remoteUrl))
    } finally {
      proxy.shutdown()
    }
  }

  @Test
  fun localWebDavStreamProxyFallsBackCleanlyWhenUpstreamIgnoresRangeWith200Ok() {
    val payload = "RAW-NON-RANGE-FLAC-STREAM-CONTENT".toByteArray(Charsets.ISO_8859_1)
    val mockClient = OkHttpClient.Builder()
      .addInterceptor { chain ->
        Response.Builder()
          .request(chain.request())
          .protocol(Protocol.HTTP_1_1)
          .code(200)
          .message("OK")
          .header("Content-Type", "audio/flac")
          .header("Content-Length", payload.size.toString())
          .body(payload.toResponseBody("audio/flac".toMediaType()))
          .build()
      }
      .build()

    val proxy = LocalWebDavStreamProxy(
      clientProvider = { mockClient },
      initialChunkBytes = 8,
      streamChunkBytes = 8
    )
    try {
      val localUrl = proxy.registerStream("https://legacy-nas.local/music/old.flac", null, null)!!
      val conn = URL(localUrl).openConnection() as HttpURLConnection
      assertEquals(200, conn.responseCode)
      val received = conn.inputStream.readBytes()
      conn.disconnect()
      assertTrue(payload.contentEquals(received))
    } finally {
      proxy.shutdown()
    }
  }
}

