package com.liuyuanjun.sonpick

import androidx.test.core.app.ApplicationProvider
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.scanner.LocalMediaScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.io.path.createTempDirectory

@RunWith(RobolectricTestRunner::class)
class LocalMediaScannerTest {

  @Test
  fun classifiesUsbAndLocalPathsAccurately() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val scanner = LocalMediaScanner.getInstance(context)

    assertTrue(scanner.isUDiskPath("/mnt/usb_storage/Music/track.flac"))
    assertTrue(scanner.isUDiskPath("/storage/usbotg/晴天.mp3"))
    assertTrue(scanner.isUDiskPath("/storage/ABCD-1234/Lossless/song.wav"))
    assertTrue(scanner.isUDiskPath("/mnt/media_rw/usb0/album/song.ape"))

    assertFalse(scanner.isUDiskPath("/storage/emulated/0/Music/song.flac"))
    assertFalse(scanner.isUDiskPath("/storage/self/primary/Download/track.mp3"))
  }

  @Test
  fun parsesLocalTrackWithSiblingLyricsAndCoverArt() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val scanner = LocalMediaScanner.getInstance(context)

    val tempDir = createTempDirectory("sonpick_local_scan_test").toFile()
    try {
      val audioFile = File(tempDir, "夜曲.flac").apply { writeBytes(byteArrayOf(0x66, 0x4C, 0x61, 0x43)) }
      val lrcFile = File(tempDir, "夜曲.lrc").apply {
        writeText("[00:01.00]一群嗜血的蚂蚁被腐肉所吸引\n[00:06.50]我面无表情看孤独的风景\n")
      }
      val coverFile = File(tempDir, "cover.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

      val item = scanner.parseMediaFile(audioFile)
      assertNotNull(item)
      assertEquals("夜曲", item!!.title)
      assertEquals("FLAC", item.format)
      assertEquals(MediaSource.LOCAL, item.source)
      assertEquals(coverFile.absolutePath, item.coverUrl)
      assertEquals(2, item.lyrics.size)
      assertEquals("一群嗜血的蚂蚁被腐肉所吸引", item.lyrics[0].text)
      assertTrue(lrcFile.exists())
    } finally {
      tempDir.deleteRecursively()
    }
  }
}
