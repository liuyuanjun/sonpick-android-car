package com.liuyuanjun.sonpick

import com.liuyuanjun.sonpick.data.CarAppBackupPayload
import com.liuyuanjun.sonpick.data.CarBackupManager
import com.liuyuanjun.sonpick.data.CustomPlaylistBackup
import com.liuyuanjun.sonpick.data.EqualizerPresetRepository
import com.liuyuanjun.sonpick.engine.CarMediaPlayerEngine
import com.liuyuanjun.sonpick.engine.CarSpeedProvider
import com.liuyuanjun.sonpick.engine.GalaSensitivity
import com.liuyuanjun.sonpick.engine.ReplayGainParser
import com.liuyuanjun.sonpick.engine.SpeedVolumeCompensator
import com.liuyuanjun.sonpick.model.EqualizerPreset
import com.liuyuanjun.sonpick.model.LibraryGroupingEngine
import com.liuyuanjun.sonpick.model.LyricFontSize
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.model.WebDavConfig
import com.liuyuanjun.sonpick.scanner.CueSheetParser
import com.liuyuanjun.sonpick.scanner.FilenameMetadataParser
import androidx.compose.ui.unit.dp
import com.liuyuanjun.sonpick.ui.components.computeLetterIndexForY
import com.liuyuanjun.sonpick.ui.components.shouldUseBottomNavBar
import com.liuyuanjun.sonpick.viewmodel.CarPlayerViewModel
import com.liuyuanjun.sonpick.viewmodel.CarThemeController
import com.liuyuanjun.sonpick.viewmodel.TrackMetadataResolver
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests for P0 (Auto-Resume, Keep-Screen-On, Auto-Night) and
 * P1 (ReplayGain, GALA speed compensation, CUE sheet splitting, custom 5-band EQ & balance).
 */
class DrivingAndAcousticsEngineTest {

  @Test
  fun replayGainParsesStringsAndClampsLinearGain() {
    assertEquals(-6.42f, ReplayGainParser.parseGainDbString("-6.42 dB")!!, 0.001f)
    assertEquals(1.5f, ReplayGainParser.parseGainDbString("+1.5dB")!!, 0.001f)
    assertNull(ReplayGainParser.parseGainDbString("invalid"))
    assertNull(ReplayGainParser.parseGainDbString(null))

    // Disabled returns unity
    assertEquals(1.0f, ReplayGainParser.dbToLinearMultiplier(-8.0f, enabled = false), 0.0001f)
    // Positive gain clamps to 1.0f (no digital clipping)
    assertEquals(1.0f, ReplayGainParser.dbToLinearMultiplier(+4.0f, enabled = true), 0.0001f)
    // Negative gain attenuates smoothly within [0.35, 1.0]
    val attenuated = ReplayGainParser.dbToLinearMultiplier(-7.5f, enabled = true)
    assertTrue("Expected attenuation < 0.7f, got $attenuated", attenuated in 0.45f..0.55f)
    // Extreme negative gain floors at 0.35f so cabin playback stays audible
    val floored = ReplayGainParser.dbToLinearMultiplier(-20.0f, enabled = true)
    assertEquals(0.35f, floored, 0.05f)
  }

  @Test
  fun replayGainExtractsTrackGainFromFlacVorbisCommentAndMp3Id3v2() {
    // 1. Synthetic FLAC header with VORBIS_COMMENT block (type = 4, last = 1 -> 0x84)
    val vendor = "reference libFLAC".toByteArray(Charsets.UTF_8)
    val c1 = "REPLAYGAIN_ALBUM_GAIN=-3.20 dB".toByteArray(Charsets.UTF_8)
    val c2 = "REPLAYGAIN_TRACK_GAIN=-5.80 dB".toByteArray(Charsets.UTF_8)
    val blockBody = ByteArrayOutputStream().apply {
      writeLe32(vendor.size)
      write(vendor)
      writeLe32(2)
      writeLe32(c1.size)
      write(c1)
      writeLe32(c2.size)
      write(c2)
    }.toByteArray()

    val flacBytes = ByteArrayOutputStream().apply {
      write("fLaC".toByteArray(Charsets.ISO_8859_1))
      write(0x84) // last block + type 4 (VORBIS_COMMENT)
      write((blockBody.size shr 16) and 0xFF)
      write((blockBody.size shr 8) and 0xFF)
      write(blockBody.size and 0xFF)
      write(blockBody)
    }.toByteArray()

    val flacGain = ReplayGainParser.extractFromFlacBytes(flacBytes)
    assertNotNull(flacGain)
    assertEquals(-5.80f, flacGain!!, 0.01f)

    // 2. Synthetic MP3 ID3v2.3 TXXX frame with replaygain_track_gain
    val txxxPayload = ByteArrayOutputStream().apply {
      write(0x03) // UTF-8
      write("replaygain_track_gain".toByteArray(Charsets.UTF_8))
      write(0x00)
      write("-4.15 dB".toByteArray(Charsets.UTF_8))
    }.toByteArray()

    val frame = ByteArrayOutputStream().apply {
      write("TXXX".toByteArray(Charsets.ISO_8859_1))
      write((txxxPayload.size shr 24) and 0xFF)
      write((txxxPayload.size shr 16) and 0xFF)
      write((txxxPayload.size shr 8) and 0xFF)
      write(txxxPayload.size and 0xFF)
      write(0x00)
      write(0x00)
      write(txxxPayload)
    }.toByteArray()

    val tagSize = frame.size
    val mp3Bytes = ByteArrayOutputStream().apply {
      write("ID3".toByteArray(Charsets.ISO_8859_1))
      write(3) // ID3v2.3
      write(0)
      write(0)
      // synchsafe size
      write((tagSize shr 21) and 0x7F)
      write((tagSize shr 14) and 0x7F)
      write((tagSize shr 7) and 0x7F)
      write(tagSize and 0x7F)
      write(frame)
    }.toByteArray()

    val mp3Gain = ReplayGainParser.extractFromMp3Bytes(mp3Bytes)
    assertNotNull(mp3Gain)
    assertEquals(-4.15f, mp3Gain!!, 0.01f)
  }

  @Test
  fun galaSpeedVolumeCompensatorMonotonicallyIncreasesWithSpeed() {
    // OFF stays strictly 1.0f at all speeds
    assertEquals(1.0f, SpeedVolumeCompensator.computeMultiplier(0, GalaSensitivity.OFF), 0.0001f)
    assertEquals(1.0f, SpeedVolumeCompensator.computeMultiplier(120, GalaSensitivity.OFF), 0.0001f)
    assertEquals("Off", SpeedVolumeCompensator.formatLiveBoostLabel(80, GalaSensitivity.OFF))

    // STANDARD curve: standstill == 30km/h baseline, increases at 75km/h, reaches 1.0f at 120km/h
    val v0 = SpeedVolumeCompensator.computeMultiplier(0, GalaSensitivity.STANDARD)
    val v30 = SpeedVolumeCompensator.computeMultiplier(30, GalaSensitivity.STANDARD)
    val v75 = SpeedVolumeCompensator.computeMultiplier(75, GalaSensitivity.STANDARD)
    val v120 = SpeedVolumeCompensator.computeMultiplier(120, GalaSensitivity.STANDARD)

    assertEquals(v0, v30, 0.0001f)
    assertTrue("Expected v75 ($v75) > v30 ($v30)", v75 > v30)
    assertTrue("Expected v120 ($v120) > v75 ($v75)", v120 > v75)
    assertEquals(1.0f, v120, 0.0001f)

    val liveBoostLabel = SpeedVolumeCompensator.formatLiveBoostLabel(100, GalaSensitivity.STRONG)
    assertTrue("Unexpected GALA live boost label: $liveBoostLabel", liveBoostLabel.contains("+") && liveBoostLabel.contains("100 km/h"))
  }

  @Test
  fun cueSheetParserSplitsMultiTrackLosslessImageAccurately() {
    val sampleCue = """
      REM GENRE Classical
      PERFORMER "蔡琴"
      TITLE "民歌蔡琴 XRCD"
      FILE "CaiQin_XRCD.flac" WAVE
        TRACK 01 AUDIO
          TITLE "被遗忘的时光"
          PERFORMER "蔡琴"
          INDEX 01 00:00:00
        TRACK 02 AUDIO
          TITLE "跟我说爱我"
          INDEX 01 03:20:37
        TRACK 03 AUDIO
          TITLE "渡口"
          PERFORMER "蔡琴 (Live)"
          INDEX 01 07:10:00
    """.trimIndent()

    val entries = CueSheetParser.parseContent(sampleCue)
    assertEquals(3, entries.size)

    // Track 1: 0s -> 200.493s (3m 20s + 37/75s)
    assertEquals("被遗忘的时光", entries[0].title)
    assertEquals("蔡琴", entries[0].performer)
    assertEquals("民歌蔡琴 XRCD", entries[0].album)
    assertEquals("CaiQin_XRCD.flac", entries[0].referencedAudioFile)
    assertEquals(0f, entries[0].startSec, 0.01f)
    assertEquals(200f + 37f / 75f, entries[0].endSec!!, 0.02f)

    // Track 2 inherits album performer and ends at Track 3 start (430s)
    assertEquals("跟我说爱我", entries[1].title)
    assertEquals("蔡琴", entries[1].performer)
    assertEquals(200f + 37f / 75f, entries[1].startSec, 0.02f)
    assertEquals(430f, entries[1].endSec!!, 0.01f)

    // Track 3 is the last track -> endSec is null (plays to end of image)
    assertEquals("渡口", entries[2].title)
    assertEquals("蔡琴 (Live)", entries[2].performer)
    assertEquals(430f, entries[2].startSec, 0.01f)
    assertNull(entries[2].endSec)
  }

  @Test
  fun autoNightModeDetectsSunsetAndSystemDarkBoundaries() {
    assertTrue(CarThemeController.isNightTimeHour(hourOfDay = 19, isSystemNight = false))
    assertTrue(CarThemeController.isNightTimeHour(hourOfDay = 23, isSystemNight = false))
    assertTrue(CarThemeController.isNightTimeHour(hourOfDay = 6, isSystemNight = false))
    assertFalse(CarThemeController.isNightTimeHour(hourOfDay = 7, isSystemNight = false))
    assertFalse(CarThemeController.isNightTimeHour(hourOfDay = 12, isSystemNight = false))
    assertFalse(CarThemeController.isNightTimeHour(hourOfDay = 18, isSystemNight = false))
    // System dark mode forces night protection even during daytime
    assertTrue(CarThemeController.isNightTimeHour(hourOfDay = 14, isSystemNight = true))
  }

  @Test
  fun viewModelP0AndP1ControlsUpdateStateAndClampSafely() {
    val vm = CarPlayerViewModel()

    // P0: Auto-Resume & Keep-Screen-On & Auto-Night toggles
    val initialAutoResume = vm.isAutoResumeOnStartEnabled.value
    vm.toggleAutoResumeOnStart()
    assertEquals(!initialAutoResume, vm.isAutoResumeOnStartEnabled.value)

    val initialKeepOn = vm.isKeepScreenOnEnabled.value
    vm.toggleKeepScreenOn()
    assertEquals(!initialKeepOn, vm.isKeepScreenOnEnabled.value)

    val initialAutoNight = vm.isAutoNightModeEnabled.value
    vm.toggleAutoNightMode()
    assertEquals(!initialAutoNight, vm.isAutoNightModeEnabled.value)

    // P1: Fade, ReplayGain, Stereo Balance, GALA, and Custom 5-Band EQ
    val initialFade = vm.isAudioFadeEnabled.value
    vm.toggleAudioFade()
    assertEquals(!initialFade, vm.isAudioFadeEnabled.value)

    val initialRg = vm.isReplayGainEnabled.value
    vm.toggleReplayGain()
    assertEquals(!initialRg, vm.isReplayGainEnabled.value)

    vm.setStereoBalance(-1.8f) // clamps to -1f
    assertEquals(-1f, vm.stereoBalance.value, 0.001f)
    vm.setStereoBalance(0.35f)
    assertEquals(0.35f, vm.stereoBalance.value, 0.001f)

    vm.setGalaSensitivity(GalaSensitivity.STANDARD)
    assertEquals(GalaSensitivity.STANDARD, vm.galaSensitivity.value)

    vm.updateCustomEqualizerBand(0, 18f) // clamps to +12f
    assertEquals("custom", vm.activeEqualizer.value.id)
    assertEquals(12f, vm.activeEqualizer.value.bands[0], 0.001f)

    vm.updateCustomBassBoost(0.75f)
    assertEquals(0.75f, vm.activeEqualizer.value.bassBoost, 0.001f)

    vm.resetCustomEqualizer()
    assertEquals("audiophile_flat", vm.activeEqualizer.value.id)
    assertTrue(vm.activeEqualizer.value.bands.all { it == 0f })
  }

  @Test
  fun filenameMetadataParserExtractsArtistAndTitleFromMessyUsbFilenames() {
    val parsed1 = FilenameMetadataParser.parse("01. 周杰伦 - 晴天 [FLAC 24bit].flac")
    assertEquals("周杰伦", parsed1.artist)
    assertEquals("晴天", parsed1.title)

    val parsed2 = FilenameMetadataParser.parse("【Hi-Res】邓紫棋_光年之外 (母带).wav")
    assertEquals("邓紫棋", parsed2.artist)
    assertEquals("光年之外", parsed2.title)

    val parsed3 = FilenameMetadataParser.parse("03 陈奕迅-富士山下.ape")
    assertEquals("陈奕迅", parsed3.artist)
    assertEquals("富士山下", parsed3.title)

    val parsedSingle = FilenameMetadataParser.parse("09_渡口.flac")
    assertNull(parsedSingle.artist)
    assertEquals("渡口", parsedSingle.title)

    assertTrue(FilenameMetadataParser.isGenericArtist("<unknown>"))
    assertTrue(FilenameMetadataParser.isGenericArtist("未知艺术家"))
    assertTrue(FilenameMetadataParser.isGenericArtist("本地音乐"))
    assertFalse(FilenameMetadataParser.isGenericArtist("周杰伦"))
  }

  @Test
  fun libraryGroupingEngineGroupsLocalAndUsbFoldersAndExcludesWebDav() {
    val tracks = listOf(
      MediaItem(
        id = "u1",
        title = "晴天",
        artist = "周杰伦",
        album = "叶惠美",
        durationSec = 269,
        format = "FLAC",
        audioSpecs = "24bit/96kHz",
        source = MediaSource.U_DISK,
        mediaUrl = "/storage/usbotg/华语无损/01_晴天.flac",
        gradientStart = 0xFF1E293BL,
        gradientEnd = 0xFF0F172AL
      ),
      MediaItem(
        id = "u2",
        title = "东风破",
        artist = "周杰伦",
        album = "叶惠美",
        durationSec = 315,
        format = "FLAC",
        audioSpecs = "24bit/96kHz",
        source = MediaSource.U_DISK,
        mediaUrl = "/storage/usbotg/华语无损/02_东风破.flac",
        gradientStart = 0xFF1E293BL,
        gradientEnd = 0xFF0F172AL
      ),
      MediaItem(
        id = "l1",
        title = "渡口",
        artist = "蔡琴",
        album = "民歌蔡琴",
        durationSec = 210,
        format = "WAV",
        audioSpecs = "16bit/44.1kHz",
        source = MediaSource.LOCAL,
        mediaUrl = "/storage/emulated/0/Music/试音碟/渡口.wav",
        gradientStart = 0xFF1E293BL,
        gradientEnd = 0xFF0F172AL
      ),
      MediaItem(
        id = "c1",
        title = "云端曲目",
        artist = "NAS",
        album = "云盘",
        durationSec = 200,
        format = "FLAC",
        audioSpecs = "16bit/44.1kHz",
        source = MediaSource.WEBDAV,
        mediaUrl = "https://nas.local/music/c1.flac",
        gradientStart = 0xFF1E293BL,
        gradientEnd = 0xFF0F172AL
      )
    )

    val folders = LibraryGroupingEngine.groupByLocalFolders(tracks)
    assertEquals(2, folders.size)
    val usbFolder = folders.find { it.name == "华语无损" }
    assertNotNull(usbFolder)
    assertEquals(2, usbFolder!!.trackCount)
    assertTrue(usbFolder.isUsb)

    val filtered = LibraryGroupingEngine.groupByLocalFolders(tracks, query = "试音")
    assertEquals(1, filtered.size)
    assertEquals("试音碟", filtered[0].name)
  }

  @Test
  fun viewModelCustomPlaylistsAndLyricFontSizeWorkCleanly() {
    val vm = CarPlayerViewModel()

    // Lyric font size cycles SMALL -> MEDIUM -> LARGE -> SMALL
    vm.setLyricFontSize(LyricFontSize.SMALL)
    assertEquals(LyricFontSize.SMALL, vm.lyricFontSize.value)
    vm.cycleLyricFontSize()
    assertEquals(LyricFontSize.MEDIUM, vm.lyricFontSize.value)
    vm.cycleLyricFontSize()
    assertEquals(LyricFontSize.LARGE, vm.lyricFontSize.value)
    vm.cycleLyricFontSize()
    assertEquals(LyricFontSize.SMALL, vm.lyricFontSize.value)

    // Custom playlists CRUD
    val plId = vm.createCustomPlaylist("高速提神")
    assertNotNull(plId)
    assertTrue(vm.customPlaylists.value.any { it.id == plId && it.name == "高速提神" })

    vm.addTrackToCustomPlaylist(plId!!, "track_a")
    vm.addTrackToCustomPlaylist(plId, "track_b")
    vm.addTrackToCustomPlaylist(plId, "track_a") // deduplicated
    val created = vm.customPlaylists.value.first { it.id == plId }
    assertEquals(listOf("track_a", "track_b"), created.trackIds)

    vm.removeTrackFromCustomPlaylist(plId, "track_a")
    assertEquals(listOf("track_b"), vm.customPlaylists.value.first { it.id == plId }.trackIds)

    vm.deleteCustomPlaylist(plId)
    assertTrue(vm.customPlaylists.value.none { it.id == plId })
  }

  @Test
  fun backupManagerRoundTripsConfigAndPlaylistsWhenOrgJsonAvailable() {
    val payload = CarAppBackupPayload(
      webDavConfigs = listOf(
        WebDavConfig(
          id = "wd_1",
          name = "家用NAS",
          url = "https://nas.example.com/dav",
          username = "driver",
          password = "secret",
          isDefault = true
        )
      ),
      favoriteTrackIds = listOf("fav_1", "fav_2"),
      customPlaylists = listOf(
        CustomPlaylistBackup(
          id = "pl_1",
          name = "深夜独驾",
          createdAt = 1700000000000L,
          trackIds = listOf("fav_1", "t_9")
        )
      ),
      selectedEqPresetId = "custom",
      customEqPresets = listOf(
        EqualizerPreset(
          id = "custom",
          name = "自定义调音",
          description = "座舱微调",
          bassBoost = 0.45f,
          vocalClarity = 0.6f,
          surroundStage = 0.5f,
          loudnessBoost = 0.35f,
          bands = listOf(3.0f, 1.5f, 0f, 2.0f, 4.0f)
        )
      ),
      isEqEnabled = false,
      isAntiClippingEnabled = false,
      themePresetId = "cyber_blue",
      isAutoCoverThemeEnabled = true,
      isAutoNightModeEnabled = true,
      isStealthNightMode = false,
      isLitePerformanceMode = false,
      isAutoResumeOnStartEnabled = false,
      isKeepScreenOnEnabled = true,
      isAudioFadeEnabled = true,
      isReplayGainEnabled = true,
      stereoBalance = -0.2f,
      galaSensitivityName = GalaSensitivity.STANDARD.name,
      lyricFontSizeName = LyricFontSize.LARGE.name,
      isAutoHideControlsBarEnabled = true
    )

    val json = try {
      CarBackupManager.encodeToJson(payload)
    } catch (_: RuntimeException) {
      // Pure JVM stubbed org.json in android.jar without Robolectric
      return
    }
    if (json.isBlank()) return

    val decoded = CarBackupManager.decodeFromJson(json).getOrThrow()
    assertEquals(1, decoded.webDavConfigs.size)
    assertEquals("家用NAS", decoded.webDavConfigs[0].name)
    assertEquals(listOf("fav_1", "fav_2"), decoded.favoriteTrackIds)
    assertEquals(1, decoded.customPlaylists.size)
    assertEquals("深夜独驾", decoded.customPlaylists[0].name)
    assertEquals(listOf("fav_1", "t_9"), decoded.customPlaylists[0].trackIds)
    assertEquals("custom", decoded.selectedEqPresetId)
    assertEquals(3.0f, decoded.customEqPresets[0].bands[0], 0.01f)
    assertEquals(0.35f, decoded.customEqPresets[0].loudnessBoost, 0.01f)
    assertFalse(decoded.isEqEnabled)
    assertFalse(decoded.isAntiClippingEnabled)
    assertEquals(false, decoded.isAutoResumeOnStartEnabled)
    assertEquals(-0.2f, decoded.stereoBalance, 0.01f)
    assertEquals(GalaSensitivity.STANDARD.name, decoded.galaSensitivityName)
    assertEquals(LyricFontSize.LARGE.name, decoded.lyricFontSizeName)
    assertTrue(decoded.isAutoHideControlsBarEnabled)
  }

  @Test
  fun autoHideControlsBarToggleAndUnifiedSubScreenNavigationAreMutuallyExclusive() {
    val vm = CarPlayerViewModel()

    // Auto-hide controls bar defaults to OFF and toggles cleanly
    assertFalse(vm.isAutoHideControlsBarEnabled.value)
    vm.toggleAutoHideControlsBar()
    assertTrue(vm.isAutoHideControlsBarEnabled.value)
    vm.toggleAutoHideControlsBar(false)
    assertFalse(vm.isAutoHideControlsBarEnabled.value)

    // Opening Music Library, then Private Cloud, then Settings, then WebDAV Config are mutually exclusive
    vm.toggleMusicLibrary(true)
    assertTrue(vm.showMusicLibrary.value)
    assertFalse(vm.showWebDavSheet.value)
    assertFalse(vm.showSettingsCenter.value)

    vm.toggleWebDavSheet(true)
    assertTrue(vm.showWebDavSheet.value)
    assertFalse(vm.showMusicLibrary.value)
    assertFalse(vm.showSettingsCenter.value)

    vm.toggleSettingsCenter(true)
    assertTrue(vm.showSettingsCenter.value)
    assertFalse(vm.showWebDavSheet.value)
    assertFalse(vm.showMusicLibrary.value)

    vm.toggleWebDavConfigScreen(true)
    assertTrue(vm.showWebDavConfigScreen.value)
    assertFalse(vm.showSettingsCenter.value)
    assertFalse(vm.showWebDavSheet.value)

    // Returning to Now Playing closes every sub-screen cleanly
    vm.returnToNowPlaying()
    assertFalse(vm.showMusicLibrary.value)
    assertFalse(vm.showWebDavSheet.value)
    assertFalse(vm.showSettingsCenter.value)
    assertFalse(vm.showWebDavConfigScreen.value)
  }

  @Test
  fun hudSpeedProviderMapsBearingsToChineseAndEnglishCardinals() {
    assertEquals(0f, CarSpeedProvider.normalizeBearing(360f), 0.001f)
    assertEquals(315f, CarSpeedProvider.normalizeBearing(-45f), 0.001f)
    assertEquals(45f, CarSpeedProvider.normalizeBearing(405f), 0.001f)

    assertEquals("正北", CarSpeedProvider.bearingToCardinalZh(0f))
    assertEquals("东北", CarSpeedProvider.bearingToCardinalZh(45f))
    assertEquals("正东", CarSpeedProvider.bearingToCardinalZh(90f))
    assertEquals("东南", CarSpeedProvider.bearingToCardinalZh(135f))
    assertEquals("正南", CarSpeedProvider.bearingToCardinalZh(180f))
    assertEquals("西南", CarSpeedProvider.bearingToCardinalZh(225f))
    assertEquals("正西", CarSpeedProvider.bearingToCardinalZh(270f))
    assertEquals("西北", CarSpeedProvider.bearingToCardinalZh(315f))
    assertEquals("正北", CarSpeedProvider.bearingToCardinalZh(355f))

    assertEquals("N", CarSpeedProvider.bearingToShortEn(0f))
    assertEquals("NE", CarSpeedProvider.bearingToShortEn(45f))
    assertEquals("SE", CarSpeedProvider.bearingToShortEn(135f))
    assertEquals("SW", CarSpeedProvider.bearingToShortEn(225f))
    assertEquals("NW", CarSpeedProvider.bearingToShortEn(315f))
  }

  @Test
  fun cloudSyncToastConsumptionTracksEventIdWithoutReplaying() {
    val vm = CarPlayerViewModel()
    assertEquals(0L, vm.announcedCloudSyncEventId.value)
    vm.markCloudSyncToastConsumed(0L)
    assertEquals(0L, vm.announcedCloudSyncEventId.value)
    vm.markCloudSyncToastConsumed(1L)
    assertEquals(1L, vm.announcedCloudSyncEventId.value)
    vm.markCloudSyncToastConsumed(2L)
    assertEquals(2L, vm.announcedCloudSyncEventId.value)
  }

  @Test
  fun hudCompassShortestAngleDeltaWrapsAcrossNorthCleanly() {
    assertEquals(10f, CarSpeedProvider.shortestAngleDelta(355f, 5f), 0.001f)
    assertEquals(-10f, CarSpeedProvider.shortestAngleDelta(5f, 355f), 0.001f)
    assertEquals(90f, CarSpeedProvider.shortestAngleDelta(0f, 90f), 0.001f)
    assertEquals(-90f, CarSpeedProvider.shortestAngleDelta(90f, 0f), 0.001f)
    assertEquals(0f, CarSpeedProvider.shortestAngleDelta(180f, 180f), 0.001f)
  }

  @Test
  fun alphabetIndexBarMapsTouchYAccuratelyOnShortCarHeadUnitHeights() {
    val letters = com.liuyuanjun.sonpick.model.ChinesePinyinIndex.ALPHABET_INDEX_LETTERS
    assertEquals(27, letters.size)

    // Simulate a short 1024x600 car head-unit viewport where the index rail is only 225px tall
    val totalHeightPx = 225f
    val verticalPaddingPx = 4f
    val contentHeight = totalHeightPx - verticalPaddingPx * 2f
    val slotHeight = contentHeight / letters.size

    // Every single slot center (including K at index 10 and S at index 18) must map 1:1
    for (expectedIdx in letters.indices) {
      val slotCenterY = verticalPaddingPx + (expectedIdx + 0.5f) * slotHeight
      val mappedIdx = computeLetterIndexForY(
        offsetY = slotCenterY,
        totalHeightPx = totalHeightPx,
        verticalPaddingPx = verticalPaddingPx,
        letterCount = letters.size
      )
      assertEquals("Mismatch at letter ${letters[expectedIdx]}", expectedIdx, mappedIdx)
    }

    // Out-of-bounds clamping at top and bottom padding edges
    assertEquals(0, computeLetterIndexForY(0f, totalHeightPx, verticalPaddingPx, letters.size))
    assertEquals(26, computeLetterIndexForY(totalHeightPx + 10f, totalHeightPx, verticalPaddingPx, letters.size))
  }

  @Test
  fun trackMetadataResolverAlbumKeyExcludesGenericPlaceholders() {
    val base = MediaItem(
      id = "t1",
      title = "怎样",
      artist = "戴佩妮",
      album = "怎样",
      durationSec = 240,
      format = "MP3",
      audioSpecs = "320k",
      source = MediaSource.WEBDAV,
      mediaUrl = "https://nas.local/penny/zenyang.mp3",
      gradientStart = 0xFF1E293BL,
      gradientEnd = 0xFF0F172AL
    )
    assertEquals("戴佩妮||怎样", TrackMetadataResolver.buildAlbumCoverGroupKey(base))
    assertNull(TrackMetadataResolver.buildAlbumCoverGroupKey(base.copy(album = "未知专辑")))
    assertNull(TrackMetadataResolver.buildAlbumCoverGroupKey(base.copy(album = "私有云专辑")))
    assertNull(TrackMetadataResolver.buildAlbumCoverGroupKey(base.copy(album = "   ")))
  }

  @Test
  fun carAcousticsDspInterpolationAndAntiClippingHeadroomWorkAccurately() {
    val bands = listOf(6.0f, -2.0f, 0.0f, 2.0f, 4.0f)
    // Exact 5-band match returns exact UI band gains
    assertEquals(6.0f, CarMediaPlayerEngine.interpolateBandGainDb(bands, 0, 5), 0.001f)
    assertEquals(-2.0f, CarMediaPlayerEngine.interpolateBandGainDb(bands, 1, 5), 0.001f)
    assertEquals(4.0f, CarMediaPlayerEngine.interpolateBandGainDb(bands, 4, 5), 0.001f)

    // Smooth interpolation onto a 9-band head-unit DSP (midpoint between 6.0 and -2.0 is 2.0 dB)
    assertEquals(6.0f, CarMediaPlayerEngine.interpolateBandGainDb(bands, 0, 9), 0.001f)
    assertEquals(2.0f, CarMediaPlayerEngine.interpolateBandGainDb(bands, 1, 9), 0.001f)
    assertEquals(-2.0f, CarMediaPlayerEngine.interpolateBandGainDb(bands, 2, 9), 0.001f)
    assertEquals(4.0f, CarMediaPlayerEngine.interpolateBandGainDb(bands, 8, 9), 0.001f)

    // Anti-clipping headroom: flat / mild boost <= +2.0 dB applies zero attenuation (unity)
    assertEquals(0f, CarMediaPlayerEngine.computeAntiClippingAttenuationDb(listOf(0f, 0f, 0f, 0f, 0f), eqEnabled = true, antiClippingEnabled = true), 0.001f)
    assertEquals(1.0f, CarMediaPlayerEngine.computeAntiClippingMultiplier(listOf(1.5f, 0f, 0f, 1.0f, 0f), eqEnabled = true, antiClippingEnabled = true), 0.001f)

    // Strong boost (+8 dB -> -((8 - 2) * 0.65) = -3.9 dB) reserves smooth digital headroom
    val strongAttenDb = CarMediaPlayerEngine.computeAntiClippingAttenuationDb(
      bands = listOf(8.0f, 0f, 0f, 0f, 4.0f),
      eqEnabled = true,
      antiClippingEnabled = true
    )
    assertTrue("Expected negative headroom attenuation near -3.9 dB, got $strongAttenDb", strongAttenDb in -4.2f..-3.5f)
    val strongMult = CarMediaPlayerEngine.computeAntiClippingMultiplier(
      bands = listOf(8.0f, 0f, 0f, 0f, 4.0f),
      eqEnabled = true,
      antiClippingEnabled = true
    )
    assertTrue("Expected multiplier in [0.55, 0.75], got $strongMult", strongMult in 0.55f..0.75f)

    // Bypassed EQ or disabled anti-clipping returns unity 1.0f
    assertEquals(1.0f, CarMediaPlayerEngine.computeAntiClippingMultiplier(listOf(12f, 12f, 12f, 12f, 12f), eqEnabled = false, antiClippingEnabled = true), 0.001f)
    assertEquals(1.0f, CarMediaPlayerEngine.computeAntiClippingMultiplier(listOf(12f, 12f, 12f, 12f, 12f), eqEnabled = true, antiClippingEnabled = false), 0.001f)
  }

  @Test
  fun equalizerCatalogAndViewModelDspControlsSupportBypassSurroundLoudnessAndCustomPresets() {
    val builtIns = EqualizerPresetRepository.builtInPresets
    assertEquals(8, builtIns.size)
    // Default reference preset is bit-clean Audiophile Flat
    assertEquals("audiophile_flat", builtIns.first().id)
    assertTrue(builtIns.any { it.id == "highway_noise" })
    assertTrue(builtIns.any { it.id == "night_lounge" })
    assertTrue(builtIns.any { it.id == "theater_3d" && it.surroundStage > 0.5f })

    val vm = CarPlayerViewModel()
    assertEquals("audiophile_flat", vm.activeEqualizer.value.id)
    assertTrue(vm.isEqEnabled.value)
    assertTrue(vm.isAntiClippingEnabled.value)

    // Master bypass & anti-clipping toggles
    vm.toggleEqEnabled()
    assertFalse(vm.isEqEnabled.value)
    vm.toggleEqEnabled(true)
    assertTrue(vm.isEqEnabled.value)

    vm.toggleAntiClipping()
    assertFalse(vm.isAntiClippingEnabled.value)
    vm.toggleAntiClipping(true)
    assertTrue(vm.isAntiClippingEnabled.value)

    // Surround & Loudness tuning automatically switches to custom & clamps [0, 1]
    vm.updateCustomSurroundStage(1.4f)
    assertEquals("custom", vm.activeEqualizer.value.id)
    assertEquals(1.0f, vm.activeEqualizer.value.surroundStage, 0.001f)

    vm.updateCustomLoudnessBoost(0.45f)
    assertEquals(0.45f, vm.activeEqualizer.value.loudnessBoost, 0.001f)

    // Saving & deleting named custom presets
    val saved = vm.saveCurrentAsCustomPreset("我的主驾夜听")
    assertNotNull(saved)
    assertEquals("我的主驾夜听", saved!!.name)
    assertEquals(0.45f, saved.loudnessBoost, 0.001f)
    assertEquals(saved.id, vm.activeEqualizer.value.id)
    assertTrue(vm.customEqPresets.value.any { it.id == saved.id })

    vm.deleteCustomPreset(saved.id)
    assertTrue(vm.customEqPresets.value.none { it.id == saved.id })
    assertEquals("audiophile_flat", vm.activeEqualizer.value.id)
  }

  @Test
  fun adaptiveNavBarSwitchesToBottomOnlyOnPortraitPhonesAndVerticalHeadUnits() {
    // Portrait phones & vertical car head units -> Bottom Nav Bar
    assertTrue(shouldUseBottomNavBar(maxWidth = 360.dp, maxHeight = 780.dp))
    assertTrue(shouldUseBottomNavBar(maxWidth = 411.dp, maxHeight = 891.dp))
    assertTrue(shouldUseBottomNavBar(maxWidth = 540.dp, maxHeight = 960.dp))
    assertTrue(shouldUseBottomNavBar(maxWidth = 600.dp, maxHeight = 1024.dp))

    // Landscape car head units, landscape phones, and wide portrait tablets -> Left Nav Rail
    assertFalse(shouldUseBottomNavBar(maxWidth = 1024.dp, maxHeight = 600.dp))
    assertFalse(shouldUseBottomNavBar(maxWidth = 800.dp, maxHeight = 480.dp))
    assertFalse(shouldUseBottomNavBar(maxWidth = 780.dp, maxHeight = 360.dp))
    assertFalse(shouldUseBottomNavBar(maxWidth = 640.dp, maxHeight = 360.dp))
    assertFalse(shouldUseBottomNavBar(maxWidth = 800.dp, maxHeight = 1280.dp))
  }

  @Test
  fun webDavSmartInputParserHandlesEmbeddedCredsMultilineNotesAndSecurity() {
    // 1. Embedded credentials URL with percent encoding
    val embedded = com.liuyuanjun.sonpick.webdav.WebDavSmartInputParser.parseClipboardText(
      "https://music%2Buser:s3cr%40t@nas.home.local:5006/music"
    )
    assertEquals("https://nas.home.local:5006/music", embedded.url)
    assertEquals("music+user", embedded.username)
    assertEquals("s3cr@t", embedded.password)
    assertEquals("NAS (nas.home.local)", embedded.suggestedName)

    // 2. Multi-line Chinese note with bare IP:port
    val note = com.liuyuanjun.sonpick.webdav.WebDavSmartInputParser.parseClipboardText(
      """
      名称：家用Alist
      地址：192.168.1.18:5244/dav
      账号：admin
      密码：pass123
      """.trimIndent()
    )
    assertEquals("http://192.168.1.18:5244/dav", note.url)
    assertEquals("家用Alist", note.suggestedName)
    assertEquals("admin", note.username)
    assertEquals("pass123", note.password)

    // 3. Rejects unsafe non-HTTP(S) schemes
    assertEquals("", com.liuyuanjun.sonpick.webdav.WebDavSmartInputParser.normalizeUrl("javascript:alert(1)"))
    assertEquals("", com.liuyuanjun.sonpick.webdav.WebDavSmartInputParser.normalizeUrl("file:///etc/passwd"))
    assertEquals("", com.liuyuanjun.sonpick.webdav.WebDavSmartInputParser.normalizeUrl("ftp://192.168.1.2/music"))
    assertEquals("http://192.168.1.8:5005/music", com.liuyuanjun.sonpick.webdav.WebDavSmartInputParser.normalizeUrl("192.168.1.8:5005/music"))

    // 4. Quick token completion & scheme switching
    assertEquals(
      "https://192.168.1.8:5006/",
      com.liuyuanjun.sonpick.webdav.WebDavSmartInputParser.applyQuickToken("http://192.168.1.8:5006/", "https://")
    )
    assertEquals(
      "http://192.168.1.8:5244/dav",
      com.liuyuanjun.sonpick.webdav.WebDavSmartInputParser.applyQuickToken("http://192.168.1.8", ":5244/dav")
    )
    assertEquals(
      "http://192.168.1.8:5244/dav",
      com.liuyuanjun.sonpick.webdav.WebDavSmartInputParser.applyQuickToken("http://192.168.1.8:5244/dav", ":5244/dav")
    )
  }

  @Test
  fun qrCodeMatrixGeneratorProducesValidIso18004MatrixAndFormatBits() {
    // ISO/IEC 18004 Level M format bits verification (mask 0 = 0x5412, mask 1 = 0x5125)
    assertEquals(0x5412, com.liuyuanjun.sonpick.ui.components.QrCodeMatrixGenerator.computeFormatBitsLevelM(0))
    assertEquals(0x5125, com.liuyuanjun.sonpick.ui.components.QrCodeMatrixGenerator.computeFormatBitsLevelM(1))

    val matrix = com.liuyuanjun.sonpick.ui.components.QrCodeMatrixGenerator.encode(
      "http://192.168.1.25:43210/?t=ab3cd5ef7gh9"
    )
    assertNotNull(matrix)
    val qr = matrix!!
    // 41-byte URL fits Version 3 (29x29) at ECC Level M (capacity 42 bytes)
    assertEquals(29, qr.size)
    // Top-left, top-right, bottom-left finder centers must be dark
    assertTrue(qr.get(3, 3))
    assertTrue(qr.get(qr.size - 4, 3))
    assertTrue(qr.get(3, qr.size - 4))
    // Fixed dark module at (8, size - 8)
    assertTrue(qr.get(8, qr.size - 8))
  }

  @Test
  fun lanWebDavPairingServerEnforcesTokenAndDeliversNormalizedConfig() {
    val latch = java.util.concurrent.CountDownLatch(1)
    var received: com.liuyuanjun.sonpick.webdav.LanPairingConfigPayload? = null
    val server = com.liuyuanjun.sonpick.webdav.LanWebDavPairingServer { payload ->
      received = payload
      latch.countDown()
    }
    try {
      val pairingUrl = server.start(hostOverride = "127.0.0.1")
      assertNotNull(pairingUrl)
      val port = server.boundPort
      assertTrue(port > 0)

      // 1. GET without token -> 403 Forbidden
      val connNoToken = java.net.URL("http://127.0.0.1:$port/").openConnection() as java.net.HttpURLConnection
      connNoToken.connectTimeout = 2000
      connNoToken.readTimeout = 2000
      assertEquals(403, connNoToken.responseCode)
      connNoToken.disconnect()

      // 2. GET with valid token -> 200 OK with security headers
      val connValid = java.net.URL(pairingUrl!!).openConnection() as java.net.HttpURLConnection
      connValid.connectTimeout = 2000
      connValid.readTimeout = 2000
      assertEquals(200, connValid.responseCode)
      assertEquals("DENY", connValid.getHeaderField("X-Frame-Options"))
      assertEquals("nosniff", connValid.getHeaderField("X-Content-Type-Options"))
      connValid.disconnect()

      // 3. POST with wrong token -> 403 Forbidden
      val badPost = java.net.URL("http://127.0.0.1:$port/submit").openConnection() as java.net.HttpURLConnection
      badPost.requestMethod = "POST"
      badPost.doOutput = true
      badPost.outputStream.use { it.write("t=wrongtoken12&url=http%3A%2F%2F192.168.1.9%3A5005".toByteArray()) }
      assertEquals(403, badPost.responseCode)
      badPost.disconnect()

      // 4. POST with valid token + quick_paste -> 200 OK and parsed payload delivered
      val goodPost = java.net.URL("http://127.0.0.1:$port/submit").openConnection() as java.net.HttpURLConnection
      goodPost.requestMethod = "POST"
      goodPost.doOutput = true
      val body = "t=${server.sessionToken}&quick_paste=" +
        java.net.URLEncoder.encode("https://alice:pw99@192.168.1.10:5006/music", "UTF-8")
      goodPost.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
      assertEquals(200, goodPost.responseCode)
      goodPost.disconnect()

      assertTrue("Expected pairing callback within 2s", latch.await(2, java.util.concurrent.TimeUnit.SECONDS))
      assertNotNull(received)
      assertEquals("https://192.168.1.10:5006/music", received!!.url)
      assertEquals("alice", received!!.username)
      assertEquals("pw99", received!!.password)
    } finally {
      server.stop()
    }
  }

  private fun ByteArrayOutputStream.writeLe32(value: Int) {
    write(value and 0xFF)
    write((value shr 8) and 0xFF)
    write((value shr 16) and 0xFF)
    write((value shr 24) and 0xFF)
  }
}
