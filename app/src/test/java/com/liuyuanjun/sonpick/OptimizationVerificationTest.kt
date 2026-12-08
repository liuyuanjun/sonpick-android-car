package com.liuyuanjun.sonpick

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.liuyuanjun.sonpick.data.EqualizerPresetRepository
import com.liuyuanjun.sonpick.engine.CarGaplessPreloadEngine
import com.liuyuanjun.sonpick.engine.CarMediaPlayerEngine
import com.liuyuanjun.sonpick.lyric.LrcParser
import com.liuyuanjun.sonpick.model.WebDavConfig
import com.liuyuanjun.sonpick.viewmodel.TrackMetadataResolver
import com.liuyuanjun.sonpick.webdav.WebDavEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class OptimizationVerificationTest {

  @Test
  fun equalizerMillibelMappingPreservesZeroNegativeAndClampsToHardwareRange() {
    assertEquals(0.toShort(), CarMediaPlayerEngine.mapDbBandToMillibel(0f, -1500, 1500))
    assertEquals(550.toShort(), CarMediaPlayerEngine.mapDbBandToMillibel(5.5f, -1500, 1500))
    assertEquals((-300).toShort(), CarMediaPlayerEngine.mapDbBandToMillibel(-3.0f, -1500, 1500))
    assertEquals(1500.toShort(), CarMediaPlayerEngine.mapDbBandToMillibel(22f, -1500, 1500))
    assertEquals((-1500).toShort(), CarMediaPlayerEngine.mapDbBandToMillibel(-25f, -1500, 1500))
  }

  @Test
  fun lrcParserAppliesTrailingOffsetGloballyAndStripsTradeTag() {
    val lrc = """
      [trade:demo]
      [00:10.00]第一句歌词
      [00:20.00]第二句歌词
      [offset:500]
    """.trimIndent()

    val lines = LrcParser.parse(lrc)
    assertEquals(2, lines.size)
    assertEquals("第一句歌词", lines[0].text)
    // [offset:500] applies globally to all timestamps even when placed at the end of the file
    assertEquals(10.5f, lines[0].timeSec, 0.01f)
    assertEquals(20.5f, lines[1].timeSec, 0.01f)
  }

  @Test
  fun webDavEngineUnifiedExtensionsAndSha256TrackIds() {
    assertTrue("alac" in WebDavEngine.AUDIO_EXTENSIONS)
    assertTrue("opus" in WebDavEngine.AUDIO_EXTENSIONS)
    assertTrue("wma" in WebDavEngine.AUDIO_EXTENSIONS)
    assertTrue("aiff" in WebDavEngine.AUDIO_EXTENSIONS)
    assertTrue("webm" in WebDavEngine.VIDEO_EXTENSIONS)
    assertTrue("m4v" in WebDavEngine.VIDEO_EXTENSIONS)
    assertFalse("jpg" in WebDavEngine.AUDIO_EXTENSIONS)

    val idA = WebDavEngine.buildTrackId("https://nas.local/music/track_a.flac")
    val idA2 = WebDavEngine.buildTrackId("https://nas.local/music/track_a.flac")
    val idB = WebDavEngine.buildTrackId("https://nas.local/music/track_b.flac")
    assertEquals(idA, idA2)
    assertNotEquals(idA, idB)
    assertTrue(idA.startsWith("cloud_"))
    assertEquals("cloud_".length + 16, idA.length)
  }

  @Test
  fun multiServerCredentialResolverMatchesLongestUrlPrefix() {
    val rootNas = WebDavConfig(
      id = "nas_root",
      name = "家庭 NAS",
      url = "https://nas.example.com/dav",
      username = "rootUser",
      password = "p1",
      isDefault = true
    )
    val subFolderNas = WebDavConfig(
      id = "nas_hires",
      name = "母带专库",
      url = "https://nas.example.com/dav/hires",
      username = "hiresUser",
      password = "p2",
      isDefault = false
    )
    val otherCloud = WebDavConfig(
      id = "alist",
      name = "Alist 云盘",
      url = "https://alist.example.org/dav",
      username = "alistUser",
      password = "p3",
      isDefault = false
    )
    val configs = listOf(rootNas, subFolderNas, otherCloud)

    val resolvedHiRes = TrackMetadataResolver.resolveConfigForUrl(
      targetUrl = "https://nas.example.com/dav/hires/album/01.flac",
      savedConfigs = configs,
      activeConfig = rootNas
    )
    assertEquals("nas_hires", resolvedHiRes?.id)

    val resolvedAlist = TrackMetadataResolver.resolveConfigForUrl(
      targetUrl = "https://alist.example.org/dav/pop/song.mp3",
      savedConfigs = configs,
      activeConfig = rootNas
    )
    assertEquals("alist", resolvedAlist?.id)
  }

  @Test
  fun equalizerPresetRepositoryPersistsSelectedPresetId() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    EqualizerPresetRepository.init(context)

    val target = EqualizerPresetRepository.builtInPresets.last()
    EqualizerPresetRepository.saveSelectedPresetId(target.id)

    val restored = EqualizerPresetRepository.getSelectedPreset()
    assertEquals(target.id, restored.id)
  }

  @Test
  fun gaplessPreloadEngineInMemoryIndexTracksCachedFilesWithoutDiskScan() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val engine = CarGaplessPreloadEngine(context)
    engine.clearCache()

    assertFalse(engine.isTrackReady("track_missing"))

    // Simulate an indexed cached audio file on disk and re-initialize engine to verify startup index hydration
    val cacheDir = File(context.cacheDir, "car_gapless_audio_cache").apply { mkdirs() }
    val fakeAudio = File(cacheDir, "track_test_1.flac").apply {
      writeBytes(ByteArray(8192) { 1 })
    }
    context.getSharedPreferences("car_audio_cache_index", Context.MODE_PRIVATE)
      .edit()
      .putString(fakeAudio.name, "track_test_1")
      .commit()

    val reloadedEngine = CarGaplessPreloadEngine(context)
    assertTrue(reloadedEngine.isTrackReady("track_test_1"))
    assertEquals(fakeAudio.absolutePath, reloadedEngine.getCachedFilePath("track_test_1"))

    reloadedEngine.removeTrackFromCache("track_test_1")
    assertFalse(reloadedEngine.isTrackReady("track_test_1"))
    assertFalse(fakeAudio.exists())
  }
}
