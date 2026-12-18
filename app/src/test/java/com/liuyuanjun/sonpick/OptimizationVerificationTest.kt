package com.liuyuanjun.sonpick

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.liuyuanjun.sonpick.data.EqualizerPresetRepository
import com.liuyuanjun.sonpick.engine.AudioCoverExtractor
import com.liuyuanjun.sonpick.engine.CarGaplessPreloadEngine
import com.liuyuanjun.sonpick.engine.CarMediaPlayerEngine
import com.liuyuanjun.sonpick.lyric.LrcParser
import com.liuyuanjun.sonpick.model.LibraryGroupingEngine
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.model.WebDavConfig
import com.liuyuanjun.sonpick.ui.theme.CoverThemeExtractor
import com.liuyuanjun.sonpick.viewmodel.TrackMetadataResolver
import com.liuyuanjun.sonpick.webdav.WebDavEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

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

  @Test
  fun audioCoverExtractorParsesId3FlacAndMp4WithoutIntermediateTagCopies() {
    val fakeJpeg = ByteArray(128) { idx ->
      when (idx) {
        0 -> 0xFF.toByte()
        1 -> 0xD8.toByte()
        2 -> 0xFF.toByte()
        3 -> 0xE0.toByte()
        else -> (idx and 0x7F).toByte()
      }
    }

    // 1. ID3v2.3 APIC frame
    val apicPayload = ByteArrayOutputStream().apply {
      write(0) // ISO-8859-1 encoding
      write("image/jpeg\u0000".toByteArray(Charsets.ISO_8859_1))
      write(3) // front cover
      write(0) // empty description
      write(fakeJpeg)
    }.toByteArray()
    val apicSize = apicPayload.size
    val id3TagSize = 10 + apicSize
    val id3Buffer = ByteArrayOutputStream().apply {
      write("ID3".toByteArray(Charsets.ISO_8859_1))
      write(3) // v2.3
      write(0)
      write(0) // flags
      write(intArrayOf(
        (id3TagSize ushr 21) and 0x7F,
        (id3TagSize ushr 14) and 0x7F,
        (id3TagSize ushr 7) and 0x7F,
        id3TagSize and 0x7F
      ).fold(ByteArray(0)) { acc, b -> acc + b.toByte() })
      write("APIC".toByteArray(Charsets.ISO_8859_1))
      write(byteArrayOf(
        ((apicSize ushr 24) and 0xFF).toByte(),
        ((apicSize ushr 16) and 0xFF).toByte(),
        ((apicSize ushr 8) and 0xFF).toByte(),
        (apicSize and 0xFF).toByte()
      ))
      write(byteArrayOf(0, 0))
      write(apicPayload)
    }.toByteArray()
    assertArrayEquals(fakeJpeg, AudioCoverExtractor.extractCoverBytesFromBuffer(id3Buffer))

    // 2. FLAC METADATA_BLOCK_PICTURE (block type 6)
    val flacPicPayload = ByteArrayOutputStream().apply {
      fun writeBe32(v: Int) = write(byteArrayOf(
        ((v ushr 24) and 0xFF).toByte(),
        ((v ushr 16) and 0xFF).toByte(),
        ((v ushr 8) and 0xFF).toByte(),
        (v and 0xFF).toByte()
      ))
      writeBe32(3) // front cover
      val mime = "image/jpeg".toByteArray(Charsets.UTF_8)
      writeBe32(mime.size)
      write(mime)
      writeBe32(0) // desc len
      writeBe32(100)
      writeBe32(100)
      writeBe32(24)
      writeBe32(0)
      writeBe32(fakeJpeg.size)
      write(fakeJpeg)
    }.toByteArray()
    val flacLen = flacPicPayload.size
    val flacBuffer = ByteArrayOutputStream().apply {
      write("fLaC".toByteArray(Charsets.ISO_8859_1))
      write(0x86) // last block + type 6 (PICTURE)
      write(byteArrayOf(
        ((flacLen ushr 16) and 0xFF).toByte(),
        ((flacLen ushr 8) and 0xFF).toByte(),
        (flacLen and 0xFF).toByte()
      ))
      write(flacPicPayload)
    }.toByteArray()
    assertArrayEquals(fakeJpeg, AudioCoverExtractor.extractCoverBytesFromBuffer(flacBuffer))

    // 3. MP4/M4A covr atom
    val mp4Buffer = ByteArrayOutputStream().apply {
      write("ftypM4A ".toByteArray(Charsets.ISO_8859_1))
      write("covr".toByteArray(Charsets.ISO_8859_1))
      write(ByteArray(12))
      write(fakeJpeg)
    }.toByteArray()
    assertArrayEquals(fakeJpeg, AudioCoverExtractor.extractCoverBytesFromBuffer(mp4Buffer))
  }

  @Test
  fun coverThemeExtractorCachedLookupResolvesPurelyInMemoryWithoutDiskStat() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    CoverThemeExtractor.clearCache()

    val tempCover = File(context.cacheDir, "test_cached_lookup_cover.png")
    val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(Color.rgb(220, 48, 64))
    FileOutputStream(tempCover).use { out ->
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    bitmap.recycle()

    val extractedPalette = CoverThemeExtractor.extractFromCoverSource(context, tempCover.absolutePath)
    val extractedBackdrop = CoverThemeExtractor.extractBackdropFromCoverSource(context, tempCover.absolutePath)
    assertNotNull(extractedPalette)
    assertNotNull(extractedBackdrop)

    // Delete file to confirm getCachedPalette/getCachedBackdrop no longer depend on disk stat()
    assertTrue(tempCover.delete())
    val (paletteHit, cachedPalette) = CoverThemeExtractor.getCachedPalette("file://${tempCover.absolutePath}")
    val (backdropHit, cachedBackdrop) = CoverThemeExtractor.getCachedBackdrop(tempCover.absolutePath)
    assertTrue(paletteHit)
    assertTrue(backdropHit)
    assertEquals(extractedPalette, cachedPalette)
    assertEquals(extractedBackdrop, cachedBackdrop)
  }

  @Test
  fun libraryGroupingSnapshotAndFilterHelpersMatchFullGrouping() {
    val tracks = listOf(
      MediaItem(
        id = "t1",
        title = "夜曲",
        artist = "周杰伦",
        album = "十一月的萧邦",
        durationSec = 225,
        format = "FLAC",
        audioSpecs = "96kHz / 24bit",
        mediaUrl = "/storage/emulated/0/Music/Chopin/01.flac",
        source = MediaSource.LOCAL,
        gradientStart = 0xFF0F172A,
        gradientEnd = 0xFF1E293B
      ),
      MediaItem(
        id = "t2",
        title = "晴天",
        artist = "周杰伦",
        album = "叶惠美",
        durationSec = 269,
        format = "FLAC",
        audioSpecs = "44.1kHz / 16bit",
        mediaUrl = "https://nas.local/music/晴天.flac",
        source = MediaSource.WEBDAV,
        gradientStart = 0xFF0F172A,
        gradientEnd = 0xFF1E293B
      ),
      MediaItem(
        id = "v1",
        title = "Concert MV",
        artist = "周杰伦",
        album = "Live",
        durationSec = 300,
        format = "MP4",
        audioSpecs = "AAC",
        mediaUrl = "/storage/emulated/0/Movies/mv.mp4",
        source = MediaSource.LOCAL,
        isVideo = true,
        gradientStart = 0xFF0F172A,
        gradientEnd = 0xFF1E293B
      )
    )

    val snapshot = LibraryGroupingEngine.buildBaseSnapshot(tracks)
    assertTrue(snapshot.isReady)
    assertEquals(3, snapshot.mediaById.size)
    assertEquals(LibraryGroupingEngine.buildSongList(tracks), snapshot.allSongs)
    assertEquals(LibraryGroupingEngine.groupByAlbums(tracks), snapshot.allAlbums)
    assertEquals(LibraryGroupingEngine.groupByArtists(tracks), snapshot.allArtists)
    assertEquals(LibraryGroupingEngine.groupByLocalFolders(tracks), snapshot.allLocalFolders)

    val query = "萧邦"
    assertEquals(LibraryGroupingEngine.buildSongList(tracks, query), LibraryGroupingEngine.filterSongs(snapshot.allSongs, query))
    assertEquals(LibraryGroupingEngine.groupByAlbums(tracks, query), LibraryGroupingEngine.filterAlbums(snapshot.allAlbums, query))
    assertEquals(LibraryGroupingEngine.groupByArtists(tracks, query), LibraryGroupingEngine.filterArtists(snapshot.allArtists, query))
    assertEquals(LibraryGroupingEngine.groupByLocalFolders(tracks, "Chopin"), LibraryGroupingEngine.filterLocalFolders(snapshot.allLocalFolders, "Chopin"))
  }
}
