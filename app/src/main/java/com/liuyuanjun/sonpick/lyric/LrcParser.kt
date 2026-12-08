package com.liuyuanjun.sonpick.lyric

import com.liuyuanjun.sonpick.model.LyricLine
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.regex.Pattern
import kotlin.math.min

/**
 * High-performance LRC & Embedded Audio Lyric Parser.
 * Supports:
 * 1. Sibling `.lrc` file smart matching (exact name, stripped track number, Artist - Title vs Title)
 * 2. Automatic charset detection for `.lrc` files: UTF-8 (with/without BOM), UTF-16LE, UTF-16BE, GB18030/GBK
 * 3. Standard [mm:ss.xx], [mm:ss.xxx], [mm:ss:xx], and [mm:ss] timestamps & multi-timestamp lines
 * 4. Dual-language translation pairing & unsynced plain-text lyric fallback
 * 5. Pure-Kotlin Embedded Lyric Extraction from audio headers:
 *    - MP3 ID3v2.3/v2.4 `USLT` and ID3v2.2 `ULT` frames
 *    - FLAC `VORBIS_COMMENT` (block type 4) `LYRICS` / `UNSYNCEDLYRICS` tags
 *    - M4A / MP4 `©lyr` iTunes metadata atom
 */
object LrcParser {

  // Supports [01:23.45], [01:23.456], [01:23:45], and [01:23]
  private val TIME_TAG_PATTERN = Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
  private val OFFSET_PATTERN = Pattern.compile("\\[offset:\\s*([+-]?\\d+)\\s*]", Pattern.CASE_INSENSITIVE)
  private val METADATA_TAG_PATTERN = Pattern.compile(
    "^\\[(ti|ar|al|by|re|ve|length|id|hash|total|offset|kana|qq|sign|trade):.*]$",
    Pattern.CASE_INSENSITIVE
  )
  private val TRACK_PREFIX_REGEX = Regex("^[0-9]{1,3}(?:\\s*[.\\-_]|\\s+)\\s*")

  data class ParsedLrc(
    val title: String? = null,
    val artist: String? = null,
    val offsetMs: Long = 0L,
    val lines: List<LyricLine> = emptyList()
  )

  /**
   * Automatically detects charset (UTF-8 BOM, UTF-16LE BOM, UTF-16BE BOM, strict UTF-8, or GB18030/GBK)
   * so Chinese .lrc files created on Windows/NAS never fail with mojibake.
   */
  fun decodeLrcBytes(bytes: ByteArray): String {
    if (bytes.isEmpty()) return ""
    // 1. Check BOM
    if (bytes.size >= 3 &&
      (bytes[0].toInt() and 0xFF) == 0xEF &&
      (bytes[1].toInt() and 0xFF) == 0xBB &&
      (bytes[2].toInt() and 0xFF) == 0xBF
    ) {
      return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    }
    if (bytes.size >= 2 &&
      (bytes[0].toInt() and 0xFF) == 0xFF &&
      (bytes[1].toInt() and 0xFF) == 0xFE
    ) {
      return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
    }
    if (bytes.size >= 2 &&
      (bytes[0].toInt() and 0xFF) == 0xFE &&
      (bytes[1].toInt() and 0xFF) == 0xFF
    ) {
      return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
    }

    // 2. Validate strict UTF-8
    if (isValidUtf8(bytes)) {
      return String(bytes, Charsets.UTF_8)
    }

    // 3. Fallback to GB18030 / GBK for Chinese Windows/NAS LRC files
    return try {
      String(bytes, Charset.forName("GB18030"))
    } catch (_: Throwable) {
      try {
        String(bytes, Charset.forName("GBK"))
      } catch (_: Throwable) {
        String(bytes, Charsets.UTF_8)
      }
    }
  }

  private fun isValidUtf8(bytes: ByteArray): Boolean {
    return try {
      val decoder = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
      decoder.decode(ByteBuffer.wrap(bytes))
      true
    } catch (_: CharacterCodingException) {
      false
    } catch (_: Throwable) {
      true
    }
  }

  /**
   * Smartly matches an audio file's name against sibling `.lrc` candidates in the same folder.
   * Priority:
   * 1. Exact base name match (case-insensitive): `01. 周杰伦 - 晴天` == `01. 周杰伦 - 晴天`
   * 2. Track-number-stripped match: `01. 周杰伦 - 晴天` == `周杰伦 - 晴天` or `01. 晴天` == `晴天`
   * 3. Title-only / Artist-Title match: `周杰伦 - 晴天` <-> `晴天`
   */
  fun <T> findMatchingSiblingLrc(
    audioFileName: String,
    candidates: List<T>,
    nameSelector: (T) -> String
  ): T? {
    if (candidates.isEmpty()) return null
    val audioBase = audioFileName.substringBeforeLast('.').trim()
    if (audioBase.isEmpty()) return null

    val audioCleaned = stripTrackNumber(audioBase)
    val audioTitleOnly = extractTitlePart(audioCleaned)

    // Pass 1: Exact base name match (case-insensitive)
    candidates.find { cand ->
      val candBase = nameSelector(cand).substringBeforeLast('.').trim()
      candBase.equals(audioBase, ignoreCase = true)
    }?.let { return it }

    // Pass 2: Normalized match after stripping leading track numbers ("01. ", "01 - ")
    candidates.find { cand ->
      val candBase = nameSelector(cand).substringBeforeLast('.').trim()
      val candCleaned = stripTrackNumber(candBase)
      candCleaned.equals(audioCleaned, ignoreCase = true)
    }?.let { return it }

    // Pass 3: Title-only match when one side has "Artist - Title" and the other has "Title"
    if (audioTitleOnly.length >= 2) {
      candidates.find { cand ->
        val candBase = nameSelector(cand).substringBeforeLast('.').trim()
        val candCleaned = stripTrackNumber(candBase)
        val candTitleOnly = extractTitlePart(candCleaned)
        candCleaned.equals(audioTitleOnly, ignoreCase = true) ||
          candTitleOnly.equals(audioCleaned, ignoreCase = true) ||
          candTitleOnly.equals(audioTitleOnly, ignoreCase = true)
      }?.let { return it }
    }

    return null
  }

  private fun stripTrackNumber(baseName: String): String {
    return baseName.replace(TRACK_PREFIX_REGEX, "").trim().ifBlank { baseName }
  }

  private fun extractTitlePart(cleanedBaseName: String): String {
    val split = cleanedBaseName.split(" - ", " – ", " — ")
    return if (split.size > 1) {
      split.drop(1).joinToString(" - ").trim().ifBlank { cleanedBaseName }
    } else {
      cleanedBaseName
    }
  }

  /**
   * Parses LRC text (or embedded unsynced lyric text) into sorted LyricLine items.
   */
  fun parse(lrcContent: String): List<LyricLine> {
    val cleanedContent = lrcContent.removePrefix("\uFEFF").trim()
    if (cleanedContent.isBlank()) return emptyList()

    var offsetMs = 0L
    val rawEntriesMs = mutableListOf<Pair<Long, String>>()
    val plainLines = mutableListOf<String>()

    cleanedContent.lineSequence().forEach { line ->
      val trimmed = line.trim().trim('\u0000')
      if (trimmed.isEmpty()) return@forEach

      // Check offset tag (applied globally to all lines after full scan)
      val offsetMatcher = OFFSET_PATTERN.matcher(trimmed)
      if (offsetMatcher.find()) {
        offsetMs = offsetMatcher.group(1)?.toLongOrNull() ?: 0L
        return@forEach
      }

      // Check time tags
      val matcher = TIME_TAG_PATTERN.matcher(trimmed)
      val timeStampsMs = mutableListOf<Long>()
      var lastEnd = 0

      while (matcher.find()) {
        val min = matcher.group(1)?.toLongOrNull() ?: 0L
        val sec = matcher.group(2)?.toLongOrNull() ?: 0L
        val msStr = matcher.group(3)
        val ms = when {
          msStr == null -> 0L
          msStr.length == 1 -> msStr.toLong() * 100L
          msStr.length == 2 -> msStr.toLong() * 10L
          else -> msStr.take(3).toLong()
        }

        timeStampsMs.add(min * 60000L + sec * 1000L + ms)
        lastEnd = matcher.end()
      }

      if (timeStampsMs.isNotEmpty()) {
        val text = trimmed.substring(lastEnd).trim()
        if (text.isNotEmpty()) {
          for (tMs in timeStampsMs) {
            rawEntriesMs.add(tMs to text)
          }
        }
      } else if (!METADATA_TAG_PATTERN.matcher(trimmed).matches()) {
        plainLines.add(trimmed)
      }
    }

    if (rawEntriesMs.isEmpty()) {
      if (plainLines.isNotEmpty()) {
        return plainLines.mapIndexed { idx, text ->
          LyricLine(
            timeSec = idx * 4.0f,
            text = text,
            translation = null
          )
        }
      }
      return emptyList()
    }

    // Apply global [offset:] and sort by timestamp
    val sorted = rawEntriesMs
      .map { (rawMs, text) -> ((rawMs + offsetMs).coerceAtLeast(0L) / 1000f) to text }
      .sortedBy { it.first }

    // Merge translation lines if duplicate timestamps exist
    val result = mutableListOf<LyricLine>()
    var i = 0
    while (i < sorted.size) {
      val current = sorted[i]
      if (i + 1 < sorted.size && Math.abs(sorted[i + 1].first - current.first) < 0.25f) {
        // Paired translation line
        result.add(
          LyricLine(
            timeSec = current.first,
            text = current.second,
            translation = sorted[i + 1].second
          )
        )
        i += 2
      } else {
        result.add(
          LyricLine(
            timeSec = current.first,
            text = current.second,
            translation = null
          )
        )
        i++
      }
    }

    return result
  }

  /**
   * Extracts embedded lyrics from a local audio file (MP3 ID3v2 USLT/ULT, FLAC VORBIS_COMMENT LYRICS, M4A ©lyr).
   */
  fun extractEmbeddedLyricsFromFile(file: File): String? {
    if (!file.exists() || !file.isFile || !file.canRead() || file.length() <= 16L) return null
    return try {
      val fileLen = file.length()
      val headLen = min(fileLen, 1024 * 1024L).toInt()
      val headBuffer = ByteArray(headLen)
      RandomAccessFile(file, "r").use { raf ->
        raf.readFully(headBuffer)
        val fromHead = extractEmbeddedLyricsFromBytes(headBuffer)
        if (!fromHead.isNullOrBlank()) return fromHead

        // For M4A/MP4 files whose moov/©lyr atom resides at the end of the file, inspect tail 512KB
        val ext = file.extension.lowercase()
        if ((ext == "m4a" || ext == "mp4" || ext == "alac") && fileLen > headLen) {
          val tailLen = min(fileLen - headLen, 512 * 1024L).toInt()
          val tailBuffer = ByteArray(tailLen)
          raf.seek(fileLen - tailLen)
          raf.readFully(tailBuffer)
          return extractMp4LyrAtom(tailBuffer)
        }
      }
      null
    } catch (_: Throwable) {
      null
    }
  }

  /**
   * Pure-Kotlin Embedded Lyric Extractor from an audio byte buffer (MP3 / FLAC / M4A).
   */
  fun extractEmbeddedLyricsFromBytes(data: ByteArray): String? {
    if (data.size < 16) return null
    return try {
      when {
        // 1. MP3 ID3v2 ("ID3")
        data[0] == 'I'.code.toByte() && data[1] == 'D'.code.toByte() && data[2] == '3'.code.toByte() ->
          extractId3v2UsltLyrics(data)

        // 2. FLAC ("fLaC")
        data[0] == 'f'.code.toByte() && data[1] == 'L'.code.toByte() &&
          data[2] == 'a'.code.toByte() && data[3] == 'C'.code.toByte() ->
          extractFlacVorbisLyrics(data)

        // 3. M4A / MP4 ("ftyp" or "©lyr")
        else -> extractMp4LyrAtom(data) ?: extractId3v2UsltLyrics(data)
      }
    } catch (_: Throwable) {
      null
    }
  }

  private fun extractId3v2UsltLyrics(data: ByteArray): String? {
    if (data.size < 14) return null
    if (data[0] != 'I'.code.toByte() || data[1] != 'D'.code.toByte() || data[2] != '3'.code.toByte()) {
      return null
    }
    val version = data[3].toInt() and 0xFF
    val flags = data[5].toInt() and 0xFF
    val tagSize = readSynchsafeInt(data, 6)
    val limit = min(data.size, 10 + tagSize)
    var pos = 10

    if ((flags and 0x40) != 0 && pos + 4 <= limit) {
      val extSize = if (version == 4) readSynchsafeInt(data, pos) else readIntBE(data, pos)
      if (extSize in 4..(limit - pos)) {
        pos += if (version == 3) (4 + extSize) else extSize
      }
    }

    val headerSize = if (version == 2) 6 else 10
    while (pos + headerSize <= limit) {
      if (data[pos].toInt() == 0) break
      val frameId: String
      val frameSize: Int
      var frameFlags2 = 0

      if (version == 2) {
        frameId = String(data, pos, 3, Charsets.ISO_8859_1)
        frameSize = ((data[pos + 3].toInt() and 0xFF) shl 16) or
          ((data[pos + 4].toInt() and 0xFF) shl 8) or
          (data[pos + 5].toInt() and 0xFF)
      } else {
        frameId = String(data, pos, 4, Charsets.ISO_8859_1)
        frameSize = if (version == 4) {
          val syncSize = readSynchsafeInt(data, pos + 4)
          val rawSize = readIntBE(data, pos + 4)
          if (syncSize in 1..(limit - pos - headerSize)) syncSize else rawSize
        } else {
          readIntBE(data, pos + 4)
        }
        frameFlags2 = data[pos + 9].toInt() and 0xFF
      }

      if (frameSize <= 0 || pos + headerSize + frameSize > data.size) break
      val frameStart = pos + headerSize
      val frameEnd = frameStart + frameSize

      if (frameId == "USLT" || frameId == "ULT") {
        var payloadStart = frameStart
        if (version >= 3 && (frameFlags2 and 0x01) != 0 && payloadStart + 4 <= frameEnd) {
          payloadStart += 4
        }
        val parsedText = parseUsltFramePayload(data, payloadStart, frameEnd)
        if (!parsedText.isNullOrBlank()) {
          return parsedText
        }
      }
      pos = frameEnd
    }
    return null
  }

  private fun parseUsltFramePayload(data: ByteArray, start: Int, end: Int): String? {
    // USLT format: [encoding (1 byte)] + [language (3 bytes)] + [descriptor (null-terminated)] + [lyrics text]
    if (start + 5 > end) return null
    val encoding = data[start].toInt() and 0xFF
    var cursor = start + 4 // skip 1-byte encoding + 3-byte language code

    // Skip content descriptor (null-terminated)
    if (encoding == 1 || encoding == 2) {
      // UTF-16 null terminator is 2 zero bytes aligned
      while (cursor + 1 < end) {
        if (data[cursor].toInt() == 0 && data[cursor + 1].toInt() == 0) {
          cursor += 2
          break
        }
        cursor += 2
      }
    } else {
      while (cursor < end) {
        if (data[cursor].toInt() == 0) {
          cursor++
          break
        }
        cursor++
      }
    }

    if (cursor >= end) return null
    val textBytes = data.copyOfRange(cursor, end)
    return when (encoding) {
      1 -> decodeLrcBytes(textBytes) // UTF-16 with BOM
      2 -> String(textBytes, Charsets.UTF_16BE).trim('\u0000').trim()
      3 -> String(textBytes, Charsets.UTF_8).trim('\u0000').trim()
      else -> decodeLrcBytes(textBytes).trim('\u0000').trim()
    }
  }

  private fun extractFlacVorbisLyrics(data: ByteArray): String? {
    if (data.size < 8) return null
    var pos = 4
    var isLast = false
    while (!isLast && pos + 4 <= data.size) {
      val header = data[pos].toInt() and 0xFF
      isLast = (header and 0x80) != 0
      val blockType = header and 0x7F
      val blockLen = ((data[pos + 1].toInt() and 0xFF) shl 16) or
        ((data[pos + 2].toInt() and 0xFF) shl 8) or
        (data[pos + 3].toInt() and 0xFF)
      pos += 4

      if (blockLen < 0 || pos + blockLen > data.size) break
      // Block type 4 == VORBIS_COMMENT
      if (blockType == 4) {
        val commentText = parseVorbisCommentLyrics(data, pos, pos + blockLen)
        if (!commentText.isNullOrBlank()) return commentText
      }
      pos += blockLen
    }
    return null
  }

  private fun parseVorbisCommentLyrics(data: ByteArray, start: Int, end: Int): String? {
    if (start + 8 > end) return null
    var cursor = start
    val vendorLen = readIntLE(data, cursor)
    cursor += 4
    if (vendorLen < 0 || cursor + vendorLen + 4 > end) return null
    cursor += vendorLen

    val commentCount = readIntLE(data, cursor)
    cursor += 4
    if (commentCount <= 0 || commentCount > 10000) return null

    for (i in 0 until commentCount) {
      if (cursor + 4 > end) break
      val len = readIntLE(data, cursor)
      cursor += 4
      if (len < 0 || cursor + len > end) break
      val entry = String(data, cursor, len, Charsets.UTF_8)
      cursor += len

      val eqIdx = entry.indexOf('=')
      if (eqIdx > 0) {
        val key = entry.substring(0, eqIdx).trim().uppercase()
        if (key == "LYRICS" || key == "UNSYNCEDLYRICS") {
          val value = entry.substring(eqIdx + 1).trim()
          if (value.isNotEmpty()) return value
        }
      }
    }
    return null
  }

  private fun extractMp4LyrAtom(data: ByteArray): String? {
    // Search for "©lyr" atom [0xA9, 'l', 'y', 'r']
    val lyr0 = 0xA9.toByte()
    val lyr1 = 'l'.code.toByte()
    val lyr2 = 'y'.code.toByte()
    val lyr3 = 'r'.code.toByte()

    var i = 4
    while (i + 20 <= data.size) {
      if (data[i] == lyr0 && data[i + 1] == lyr1 && data[i + 2] == lyr2 && data[i + 3] == lyr3) {
        val boxSize = readIntBE(data, i - 4)
        val boxEnd = if (boxSize > 8) min(data.size, i - 4 + boxSize) else min(data.size, i + 65536)
        var childPos = i + 4
        while (childPos + 16 <= boxEnd) {
          val childSize = readIntBE(data, childPos)
          if (childSize < 16 || childPos + childSize > data.size) break
          if (data[childPos + 4] == 'd'.code.toByte() &&
            data[childPos + 5] == 'a'.code.toByte() &&
            data[childPos + 6] == 't'.code.toByte() &&
            data[childPos + 7] == 'a'.code.toByte()
          ) {
            val payloadOffset = childPos + 16
            val payloadLen = childSize - 16
            if (payloadLen > 0 && payloadOffset + payloadLen <= data.size) {
              val text = String(data, payloadOffset, payloadLen, Charsets.UTF_8).trim('\u0000').trim()
              if (text.isNotEmpty()) return text
            }
          }
          childPos += childSize
        }
      }
      i++
    }
    return null
  }

  private fun readSynchsafeInt(data: ByteArray, offset: Int): Int {
    if (offset + 4 > data.size) return 0
    return ((data[offset].toInt() and 0x7F) shl 21) or
      ((data[offset + 1].toInt() and 0x7F) shl 14) or
      ((data[offset + 2].toInt() and 0x7F) shl 7) or
      (data[offset + 3].toInt() and 0x7F)
  }

  private fun readIntBE(data: ByteArray, offset: Int): Int {
    if (offset + 4 > data.size) return 0
    return ((data[offset].toInt() and 0xFF) shl 24) or
      ((data[offset + 1].toInt() and 0xFF) shl 16) or
      ((data[offset + 2].toInt() and 0xFF) shl 8) or
      (data[offset + 3].toInt() and 0xFF)
  }

  private fun readIntLE(data: ByteArray, offset: Int): Int {
    if (offset + 4 > data.size) return 0
    return (data[offset].toInt() and 0xFF) or
      ((data[offset + 1].toInt() and 0xFF) shl 8) or
      ((data[offset + 2].toInt() and 0xFF) shl 16) or
      ((data[offset + 3].toInt() and 0xFF) shl 24)
  }

  /**
   * Fast binary search for active lyric line at given playback position in seconds.
   */
  fun findActiveIndex(lines: List<LyricLine>, currentPosSec: Float): Int {
    if (lines.isEmpty()) return -1
    if (currentPosSec < lines[0].timeSec) return 0

    var low = 0
    var high = lines.size - 1
    var candidate = 0

    while (low <= high) {
      val mid = (low + high) ushr 1
      if (lines[mid].timeSec <= currentPosSec) {
        candidate = mid
        low = mid + 1
      } else {
        high = mid - 1
      }
    }
    return candidate
  }
}
