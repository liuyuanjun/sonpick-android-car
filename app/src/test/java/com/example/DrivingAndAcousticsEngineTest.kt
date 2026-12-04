package com.example

import com.example.engine.GalaSensitivity
import com.example.engine.ReplayGainParser
import com.example.engine.SpeedVolumeCompensator
import com.example.scanner.CueSheetParser
import com.example.viewmodel.CarPlayerViewModel
import com.example.viewmodel.CarThemeController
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
    assertEquals("已关闭", SpeedVolumeCompensator.formatLiveBoostLabel(80, GalaSensitivity.OFF))

    // STANDARD curve: standstill == 30km/h baseline, increases at 75km/h, reaches 1.0f at 120km/h
    val v0 = SpeedVolumeCompensator.computeMultiplier(0, GalaSensitivity.STANDARD)
    val v30 = SpeedVolumeCompensator.computeMultiplier(30, GalaSensitivity.STANDARD)
    val v75 = SpeedVolumeCompensator.computeMultiplier(75, GalaSensitivity.STANDARD)
    val v120 = SpeedVolumeCompensator.computeMultiplier(120, GalaSensitivity.STANDARD)

    assertEquals(v0, v30, 0.0001f)
    assertTrue("Expected v75 ($v75) > v30 ($v30)", v75 > v30)
    assertTrue("Expected v120 ($v120) > v75 ($v75)", v120 > v75)
    assertEquals(1.0f, v120, 0.0001f)

    assertTrue(SpeedVolumeCompensator.formatLiveBoostLabel(100, GalaSensitivity.STRONG).contains("补偿 +"))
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
    assertEquals("original", vm.activeEqualizer.value.id)
    assertTrue(vm.activeEqualizer.value.bands.all { it == 0f })
  }

  private fun ByteArrayOutputStream.writeLe32(value: Int) {
    write(value and 0xFF)
    write((value shr 8) and 0xFF)
    write((value shr 16) and 0xFF)
    write((value shr 24) and 0xFF)
  }
}
