package com.liuyuanjun.sonpick.scanner

import java.io.File
import java.nio.charset.Charset
import java.util.Locale

data class CueTrackEntry(
  val trackNumber: Int,
  val title: String,
  val performer: String,
  val album: String,
  val referencedAudioFile: String,
  val startSec: Float,
  val endSec: Float?
)

/**
 * Lightweight, zero-dependency CUE sheet parser for whole-disc lossless rips
 * (FLAC / WAV / APE / MP3 + `.cue` split sheets).
 *
 * Handles UTF-8 (with or without BOM) and GBK/GB18030 CUE files commonly used in Chinese Hi-Fi libraries.
 */
object CueSheetParser {

  private val FILE_REGEX = Regex("^FILE\\s+\"([^\"]+)\"\\s+\\S+", RegexOption.IGNORE_CASE)
  private val FILE_UNQUOTED_REGEX = Regex("^FILE\\s+(\\S+)\\s+\\S+", RegexOption.IGNORE_CASE)
  private val TRACK_REGEX = Regex("^TRACK\\s+(\\d+)\\s+AUDIO", RegexOption.IGNORE_CASE)
  private val INDEX_01_REGEX = Regex("^INDEX\\s+01\\s+(\\d+):(\\d+):(\\d+)", RegexOption.IGNORE_CASE)

  /**
   * Parses a `.cue` file from disk, resolving its referenced audio file relative to the CUE directory.
   */
  fun parseFile(cueFile: File): List<CueTrackEntry> {
    if (!cueFile.exists() || !cueFile.isFile || !cueFile.canRead()) return emptyList()
    val rawBytes = try {
      if (cueFile.length() > 512_000L) return emptyList()
      cueFile.readBytes()
    } catch (_: Throwable) {
      return emptyList()
    }
    val text = decodeCueBytes(rawBytes)
    return parseContent(text, fallbackAlbum = cueFile.nameWithoutExtension)
  }

  /**
   * Pure parser suitable for JVM unit testing.
   */
  fun parseContent(
    content: String,
    fallbackAlbum: String = com.liuyuanjun.sonpick.util.CarStrings.get(com.liuyuanjun.sonpick.R.string.unknown_album, "Unknown Album")
  ): List<CueTrackEntry> {
    if (content.isBlank()) return emptyList()

    var albumTitle = fallbackAlbum
    var albumPerformer = com.liuyuanjun.sonpick.util.CarStrings.get(com.liuyuanjun.sonpick.R.string.unknown_artist, "Unknown Artist")
    var currentAudioFile = ""

    data class PendingTrack(
      val trackNumber: Int,
      var title: String = "",
      var performer: String = "",
      var audioFile: String = "",
      var startSec: Float? = null
    )

    val tracks = mutableListOf<PendingTrack>()
    var activeTrack: PendingTrack? = null

    content.lineSequence().forEach { rawLine ->
      val line = rawLine.trim().removePrefix("\uFEFF")
      if (line.isEmpty()) return@forEach

      val upper = line.uppercase(Locale.ROOT)
      when {
        upper.startsWith("FILE ") -> {
          val fileName = FILE_REGEX.find(line)?.groupValues?.getOrNull(1)
            ?: FILE_UNQUOTED_REGEX.find(line)?.groupValues?.getOrNull(1)
            ?: ""
          if (fileName.isNotBlank()) {
            currentAudioFile = fileName.trim()
          }
        }

        upper.startsWith("TRACK ") -> {
          val match = TRACK_REGEX.find(line)
          if (match != null) {
            val num = match.groupValues[1].toIntOrNull() ?: (tracks.size + 1)
            activeTrack = PendingTrack(
              trackNumber = num,
              audioFile = currentAudioFile
            ).also { tracks.add(it) }
          } else {
            activeTrack = null
          }
        }

        upper.startsWith("TITLE ") -> {
          val value = extractQuotedOrRest(line.substring(6))
          if (value.isNotBlank()) {
            if (activeTrack == null) {
              albumTitle = value
            } else {
              activeTrack?.title = value
            }
          }
        }

        upper.startsWith("PERFORMER ") -> {
          val value = extractQuotedOrRest(line.substring(10))
          if (value.isNotBlank()) {
            if (activeTrack == null) {
              albumPerformer = value
            } else {
              activeTrack?.performer = value
            }
          }
        }

        upper.startsWith("INDEX 01 ") -> {
          val match = INDEX_01_REGEX.find(line)
          if (match != null && activeTrack != null) {
            val minutes = match.groupValues[1].toIntOrNull() ?: 0
            val seconds = match.groupValues[2].toIntOrNull() ?: 0
            val frames = match.groupValues[3].toIntOrNull() ?: 0 // 75 frames per second in Red Book CD audio
            activeTrack?.startSec = minutes * 60f + seconds + (frames / 75f)
          }
        }
      }
    }

    val valid = tracks.filter { it.startSec != null && it.audioFile.isNotBlank() }
    if (valid.isEmpty()) return emptyList()

    return valid.mapIndexed { idx, pending ->
      val start = pending.startSec ?: 0f
      val nextSameFile = valid.getOrNull(idx + 1)?.takeIf {
        it.audioFile.equals(pending.audioFile, ignoreCase = true)
      }
      val endSec = nextSameFile?.startSec?.takeIf { it > start }
      CueTrackEntry(
        trackNumber = pending.trackNumber,
        title = pending.title.ifBlank { String.format(Locale.ROOT, "Track %02d", pending.trackNumber) },
        performer = pending.performer.ifBlank { albumPerformer },
        album = albumTitle.ifBlank { fallbackAlbum },
        referencedAudioFile = pending.audioFile,
        startSec = start,
        endSec = endSec
      )
    }
  }

  /**
   * Resolves the referenced audio file on disk inside [cueDir], falling back to a sibling
   * lossless file matching the CUE sheet basename if the FILE directive has a mismatched extension.
   */
  fun resolveAudioFile(cueFile: File, referencedAudioFile: String): File? {
    val parent = cueFile.parentFile ?: return null
    val parentCanonical = try {
      parent.canonicalPath
    } catch (_: Throwable) {
      return null
    }

    fun isContainedReadableFile(candidate: File): Boolean {
      return try {
        val candidateCanonical = candidate.canonicalPath
        val insideParent = candidateCanonical.startsWith(parentCanonical + File.separator)
        insideParent && candidate.exists() && candidate.isFile && candidate.canRead()
      } catch (_: Throwable) {
        false
      }
    }

    val direct = File(parent, referencedAudioFile)
    if (isContainedReadableFile(direct)) return direct

    val cleanName = referencedAudioFile.substringAfterLast('/').substringAfterLast('\\')
    if (cleanName.isBlank() || cleanName == "." || cleanName == "..") return null
    val byName = File(parent, cleanName)
    if (isContainedReadableFile(byName)) return byName

    // Fallback: common case where CUE says `.wav` but user transcoded image to `.flac`
    val baseNoExt = cleanName.substringBeforeLast('.')
    if (baseNoExt.isBlank()) return null
    val candidateExts = listOf("flac", "wav", "ape", "m4a", "mp3", "alac")
    for (ext in candidateExts) {
      val sibling = File(parent, "$baseNoExt.$ext")
      if (isContainedReadableFile(sibling)) return sibling
    }
    return null
  }

  private fun extractQuotedOrRest(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.length >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
      trimmed.substring(1, trimmed.length - 1).trim()
    } else {
      trimmed
    }
  }

  private fun decodeCueBytes(bytes: ByteArray): String {
    if (bytes.size >= 3 &&
      bytes[0] == 0xEF.toByte() &&
      bytes[1] == 0xBB.toByte() &&
      bytes[2] == 0xBF.toByte()
    ) {
      return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    }
    val utf8 = String(bytes, Charsets.UTF_8)
    // Replacement char indicates non-UTF-8 legacy GBK encoding
    if (!utf8.contains('\uFFFD')) return utf8
    return try {
      String(bytes, Charset.forName("GBK"))
    } catch (_: Throwable) {
      utf8
    }
  }
}
