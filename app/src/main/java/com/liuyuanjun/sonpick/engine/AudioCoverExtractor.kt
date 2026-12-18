package com.liuyuanjun.sonpick.engine

import android.media.MediaMetadataRetriever
import android.util.Base64
import com.liuyuanjun.sonpick.model.MediaItem
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest

/**
 * High-reliability Embedded Audio Cover Art & WebDAV Cover Image Extractor.
 *
 * Solves missing cover artwork when playing WebDAV or local MP3/FLAC/M4A files:
 * 1. Pure-Kotlin binary parsers for ID3v2.2 (`PIC`), ID3v2.3 (`APIC`), ID3v2.4 (`APIC`),
 *    FLAC (`METADATA_BLOCK_PICTURE`), and MP4/M4A (`covr` atom) with JPEG/PNG magic-byte recovery.
 * 2. Smart HTTP `Range` header fetching over OkHttp with WebDAV Basic Auth so embedded MP3/FLAC
 *    covers are extracted in milliseconds without downloading the entire audio file.
 * 3. Authenticated download & local caching for sibling WebDAV cover images (`cover.jpg`, `<Song>.jpg`)
 *    so Coil `AsyncImage` never fails with 401 Unauthorized on password-protected WebDAV servers.
 * 4. Android `MediaMetadataRetriever` fallback for full local files.
 */
object AudioCoverExtractor {

  private const val INITIAL_RANGE_BYTES = 256 * 1024 // 256 KB initial probe
  private const val MAX_HEADER_FETCH_BYTES = 5 * 1024 * 1024 // 5 MB cap for hi-res embedded covers
  private const val CACHE_SUBDIR = "offline_cover_cache"
  private val HEX_CHARS = "0123456789abcdef".toCharArray()

  fun getCoverCacheDir(baseCacheDir: File): File {
    return File(baseCacheDir, CACHE_SUBDIR).apply {
      if (!exists()) mkdirs()
    }
  }

  fun getCoverCacheFile(baseCacheDir: File, trackId: String): File {
    val hash = md5Hex(trackId)
    return File(getCoverCacheDir(baseCacheDir), "cover_$hash.jpg")
  }

  fun getExistingCachedCoverPath(baseCacheDir: File, trackId: String): String? {
    if (trackId.isBlank()) return null
    val file = getCoverCacheFile(baseCacheDir, trackId)
    return if (file.exists() && file.length() > 64L) file.absolutePath else null
  }

  fun extractAndSaveCoverFromLocalFile(
    baseCacheDir: File,
    trackId: String,
    audioFile: File
  ): String? {
    if (trackId.isBlank() || !audioFile.exists() || audioFile.length() <= 64L) return null
    getExistingCachedCoverPath(baseCacheDir, trackId)?.let { return it }
    val coverBytes = extractFromLocalAudioFile(audioFile) ?: return null
    if (coverBytes.size <= 64) return null
    val targetFile = getCoverCacheFile(baseCacheDir, trackId)
    return if (writeBytesAtomically(targetFile, coverBytes)) targetFile.absolutePath else null
  }

  /**
   * Resolves, extracts, and caches the cover art for a [MediaItem] to a local file path.
   * Returns the local file path (or valid existing path) if cover art is available, or null otherwise.
   */
  fun resolveAndCacheCover(
    item: MediaItem,
    baseCacheDir: File,
    httpClient: OkHttpClient,
    serverUsername: String? = null,
    serverPassword: String? = null
  ): String? {
    if (item.id.isBlank() || item.isVideo) return null

    // 1. Check deterministic local cover cache first
    getExistingCachedCoverPath(baseCacheDir, item.id)?.let { return it }

    // 2. If item already has a local coverUrl on disk, verify and return it
    val currentCover = item.coverUrl?.trim()
    if (!currentCover.isNullOrBlank() &&
      !currentCover.startsWith("http://", ignoreCase = true) &&
      !currentCover.startsWith("https://", ignoreCase = true) &&
      !currentCover.startsWith("content://", ignoreCase = true)
    ) {
      val localCoverFile = File(currentCover.removePrefix("file://"))
      if (localCoverFile.exists() && localCoverFile.length() > 64L) {
        return localCoverFile.absolutePath
      }
    }

    val targetCoverFile = getCoverCacheFile(baseCacheDir, item.id)

    // 3. If item has a remote WebDAV sibling coverUrl (e.g. https://.../cover.jpg), download with Basic Auth
    if (!currentCover.isNullOrBlank() &&
      (currentCover.startsWith("http://", ignoreCase = true) || currentCover.startsWith("https://", ignoreCase = true))
    ) {
      val downloadedBytes = fetchRemoteBytesBounded(
        url = currentCover,
        httpClient = httpClient,
        serverUsername = serverUsername,
        serverPassword = serverPassword,
        rangeMaxBytes = null,
        hardCapBytes = MAX_HEADER_FETCH_BYTES
      )
      if (downloadedBytes != null && isLikelyImageBytes(downloadedBytes)) {
        if (writeBytesAtomically(targetCoverFile, downloadedBytes)) {
          return targetCoverFile.absolutePath
        }
      }
    }

    // 4. Try extracting embedded cover art from local/cached audio file if present on disk
    val localAudioCandidates = listOfNotNull(
      item.localCachedPath?.takeIf { it.isNotBlank() },
      item.mediaUrl.takeIf {
        it.isNotBlank() &&
          !it.startsWith("http://", ignoreCase = true) &&
          !it.startsWith("https://", ignoreCase = true) &&
          !it.startsWith("content://", ignoreCase = true)
      }?.removePrefix("file://")
    )

    for (path in localAudioCandidates) {
      val audioFile = File(path)
      if (audioFile.exists() && audioFile.length() > 128L) {
        val coverBytes = extractFromLocalAudioFile(audioFile)
        if (coverBytes != null && coverBytes.size > 64) {
          if (writeBytesAtomically(targetCoverFile, coverBytes)) {
            return targetCoverFile.absolutePath
          }
        }
      }
    }

    // 5. Extract embedded cover art from remote WebDAV audio stream using HTTP Range header fetch
    val mediaUrl = item.mediaUrl
    if (mediaUrl.startsWith("http://", ignoreCase = true) || mediaUrl.startsWith("https://", ignoreCase = true)) {
      val maxProbe = if (item.contentLength in 1L until INITIAL_RANGE_BYTES.toLong()) {
        item.contentLength.toInt()
      } else {
        INITIAL_RANGE_BYTES
      }
      val initialBytes = fetchRemoteBytesBounded(
        url = mediaUrl,
        httpClient = httpClient,
        serverUsername = serverUsername,
        serverPassword = serverPassword,
        rangeMaxBytes = maxProbe,
        hardCapBytes = INITIAL_RANGE_BYTES
      )
      if (initialBytes != null && initialBytes.size > 32) {
        val requiredBytes = detectRequiredHeaderSize(initialBytes)
        val clampedRequired = if (item.contentLength > 0L) {
          minOf(requiredBytes.toLong(), item.contentLength, MAX_HEADER_FETCH_BYTES.toLong()).toInt()
        } else {
          requiredBytes.coerceAtMost(MAX_HEADER_FETCH_BYTES)
        }

        // If the ID3v2 tag or FLAC metadata block is larger than initialBytes (e.g. 500KB-4MB hi-res cover),
        // fetch the complete tag header FIRST so we never extract a half-truncated JPEG/PNG!
        val completeHeaderBytes = if (clampedRequired > initialBytes.size) {
          fetchRemoteBytesBounded(
            url = mediaUrl,
            httpClient = httpClient,
            serverUsername = serverUsername,
            serverPassword = serverPassword,
            rangeMaxBytes = clampedRequired,
            hardCapBytes = MAX_HEADER_FETCH_BYTES
          )?.takeIf { it.size > initialBytes.size } ?: initialBytes
        } else {
          initialBytes
        }

        val extracted = extractCoverBytesFromBuffer(completeHeaderBytes)
        if (extracted != null && extracted.size > 64) {
          if (writeBytesAtomically(targetCoverFile, extracted)) {
            return targetCoverFile.absolutePath
          }
        }
      }
    }

    return null
  }

  /**
   * Extracts embedded cover image bytes from a local audio file on disk.
   */
  fun extractFromLocalAudioFile(audioFile: File): ByteArray? {
    if (!audioFile.exists() || audioFile.length() <= 32L) return null

    // 1. Read header prefix (checking required ID3v2 / FLAC header size up to 5 MB) so hi-res covers are never truncated
    try {
      val initialRead = minOf(audioFile.length(), INITIAL_RANGE_BYTES.toLong()).toInt()
      val initialBuf = ByteArray(initialRead)
      RandomAccessFile(audioFile, "r").use { raf ->
        raf.readFully(initialBuf)
      }
      val required = detectRequiredHeaderSize(initialBuf)
      val targetRead = minOf(audioFile.length(), maxOf(initialRead, required).coerceAtMost(MAX_HEADER_FETCH_BYTES).toLong()).toInt()
      val fullBuf = if (targetRead > initialBuf.size) {
        ByteArray(targetRead).also { buf ->
          RandomAccessFile(audioFile, "r").use { raf ->
            raf.readFully(buf)
          }
        }
      } else {
        initialBuf
      }

      val extracted = extractCoverBytesFromBuffer(fullBuf)
      if (extracted != null && extracted.size > 64) return extracted
    } catch (_: Throwable) {
    }

    // 2. Fallback to Android MediaMetadataRetriever for complete local files
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(audioFile.absolutePath)
      retriever.embeddedPicture?.takeIf { it.size > 64 }
    } catch (_: Throwable) {
      null
    } finally {
      try {
        retriever.release()
      } catch (_: Throwable) {
      }
    }
  }

  /**
   * Pure-Kotlin embedded cover art extraction supporting:
   * - ID3v2.2 (`PIC`), ID3v2.3 (`APIC`), ID3v2.4 (`APIC`) in MP3/WAV/AAC files
   * - FLAC `METADATA_BLOCK_PICTURE` (block type 6)
   * - MP4/M4A `covr` atom
   */
  fun extractCoverBytesFromBuffer(data: ByteArray): ByteArray? {
    if (data.size < 16) return null
    return try {
      // 1. Check ID3v2 ("ID3")
      val id3Offset = findId3HeaderOffset(data)
      if (id3Offset >= 0) {
        extractId3v2Cover(data, id3Offset)?.let { return it }
      }

      // 2. Check FLAC ("fLaC")
      if (data[0] == 0x66.toByte() && data[1] == 0x4C.toByte() && data[2] == 0x61.toByte() && data[3] == 0x43.toByte()) {
        extractFlacCover(data)?.let { return it }
      }

      // 3. Check MP4/M4A ("covr" -> "data")
      extractMp4Covr(data)?.let { return it }

      null
    } catch (_: Throwable) {
      null
    }
  }

  /**
   * Determines how many header bytes are needed to encompass the complete ID3v2 tag or FLAC metadata blocks.
   */
  fun detectRequiredHeaderSize(data: ByteArray): Int {
    if (data.size < 10) return INITIAL_RANGE_BYTES

    val id3Offset = findId3HeaderOffset(data)
    if (id3Offset >= 0 && id3Offset + 10 <= data.size) {
      val tagSize = readSynchsafeInt(data, id3Offset + 6)
      if (tagSize > 0) {
        return (id3Offset + 10 + tagSize).coerceAtMost(MAX_HEADER_FETCH_BYTES)
      }
    }

    // Check FLAC metadata blocks
    if (data.size >= 8 &&
      data[0] == 0x66.toByte() && data[1] == 0x4C.toByte() &&
      data[2] == 0x61.toByte() && data[3] == 0x43.toByte()
    ) {
      var pos = 4
      while (pos + 4 <= data.size) {
        val header = data[pos].toInt() and 0xFF
        val isLast = (header and 0x80) != 0
        val blockType = header and 0x7F
        val blockLen = ((data[pos + 1].toInt() and 0xFF) shl 16) or
          ((data[pos + 2].toInt() and 0xFF) shl 8) or
          (data[pos + 3].toInt() and 0xFF)
        val blockEnd = pos + 4 + blockLen
        if (blockType == 6) {
          return blockEnd.coerceAtMost(MAX_HEADER_FETCH_BYTES)
        }
        if (isLast || blockLen <= 0) break
        pos = blockEnd
      }
    }

    return INITIAL_RANGE_BYTES
  }

  private fun findId3HeaderOffset(data: ByteArray): Int {
    val searchLimit = minOf(data.size - 10, 4096)
    for (i in 0..searchLimit) {
      if (data[i] == 0x49.toByte() && data[i + 1] == 0x44.toByte() && data[i + 2] == 0x33.toByte()) {
        val version = data[i + 3].toInt() and 0xFF
        val revision = data[i + 4].toInt() and 0xFF
        if (version in 2..4 && revision != 0xFF) {
          return i
        }
      }
    }
    return -1
  }

  private fun extractId3v2Cover(rawData: ByteArray, id3Start: Int): ByteArray? {
    if (id3Start + 10 > rawData.size) return null
    val version = rawData[id3Start + 3].toInt() and 0xFF
    val flags = rawData[id3Start + 5].toInt() and 0xFF
    val tagSize = readSynchsafeInt(rawData, id3Start + 6)
    val rawTagEnd = minOf(rawData.size, id3Start + 10 + tagSize)
    if (rawTagEnd <= id3Start + 10) return null

    val tagBody: ByteArray
    val tagStart: Int
    val tagEnd: Int
    if ((flags and 0x80) != 0 && version <= 3) {
      tagBody = removeUnsynchronisation(rawData, id3Start + 10, rawTagEnd - (id3Start + 10))
      tagStart = 0
      tagEnd = tagBody.size
    } else {
      tagBody = rawData
      tagStart = id3Start + 10
      tagEnd = rawTagEnd
    }

    var pos = tagStart
    // Skip extended header if present (bit 6)
    if ((flags and 0x40) != 0 && tagEnd - tagStart >= 4) {
      val extSize = if (version == 4) readSynchsafeInt(tagBody, tagStart) else readInt32BE(tagBody, tagStart)
      val bodyLen = tagEnd - tagStart
      if (extSize in 1 until bodyLen) {
        pos = tagStart + (if (version == 3) (4 + extSize) else extSize).coerceIn(0, bodyLen)
      }
    }

    var fallbackCover: ByteArray? = null

    if (version == 2) {
      // ID3v2.2: 3-byte frame ID ("PIC") + 3-byte big-endian size
      while (pos + 6 <= tagEnd) {
        if (tagBody[pos] == 0.toByte()) break
        val frameId = String(tagBody, pos, 3, Charsets.ISO_8859_1)
        val frameSize = ((tagBody[pos + 3].toInt() and 0xFF) shl 16) or
          ((tagBody[pos + 4].toInt() and 0xFF) shl 8) or
          (tagBody[pos + 5].toInt() and 0xFF)
        if (frameSize <= 0 || pos + 6 + frameSize > tagEnd) break
        if (frameId == "PIC") {
          val parsed = parsePicFramePayload(tagBody, pos + 6, frameSize)
          if (parsed != null) return parsed
        }
        pos += 6 + frameSize
      }
    } else {
      // ID3v2.3 / ID3v2.4: 4-byte frame ID ("APIC") + 4-byte size + 2-byte flags
      while (pos + 10 <= tagEnd) {
        if (tagBody[pos] == 0.toByte()) break
        val frameId = String(tagBody, pos, 4, Charsets.ISO_8859_1)
        val frameSize = resolveV23OrV24FrameSize(tagBody, pos, tagEnd, version)
        if (frameSize <= 0) break
        val flag2 = tagBody[pos + 9].toInt() and 0xFF
        val availableSize = minOf(frameSize, tagEnd - (pos + 10))
        if (availableSize <= 4) break

        if (frameId == "APIC") {
          var payloadOffset = pos + 10
          var payloadLen = availableSize

          // Skip 4-byte data length indicator if flag is set
          val hasDataLengthIndicator = if (version == 4) (flag2 and 0x01) != 0 else (flag2 and 0x80) != 0
          if (hasDataLengthIndicator && payloadLen > 4) {
            payloadOffset += 4
            payloadLen -= 4
          }

          val (picType, imgBytes) = if ((flag2 and 0x02) != 0) {
            val unsynced = removeUnsynchronisation(tagBody, payloadOffset, payloadLen)
            parseApicFramePayload(unsynced, 0, unsynced.size)
          } else {
            parseApicFramePayload(tagBody, payloadOffset, payloadLen)
          }

          if (imgBytes != null && imgBytes.size > 64) {
            if (picType == 3) {
              return imgBytes // Front cover preferred
            } else if (fallbackCover == null) {
              fallbackCover = imgBytes
            }
          }
        }

        if (pos + 10 + frameSize > tagEnd) break
        pos += 10 + frameSize
      }
    }

    if (fallbackCover != null) return fallbackCover

    // Direct "APIC" signature scan inside tagBody in case an earlier frame had a non-standard header
    val apicIndex = findAsciiSignature(tagBody, "APIC", tagStart, tagEnd)
    if (apicIndex >= 0 && apicIndex + 10 < tagEnd) {
      val frameSize = resolveV23OrV24FrameSize(tagBody, apicIndex, tagEnd, version)
      val maxLen = if (frameSize > 0) minOf(frameSize, tagEnd - (apicIndex + 10)) else (tagEnd - (apicIndex + 10))
      if (maxLen > 16) {
        val (_, imgBytes) = parseApicFramePayload(tagBody, apicIndex + 10, maxLen)
        if (imgBytes != null && imgBytes.size > 64) return imgBytes
      }
    }

    return null
  }

  private fun resolveV23OrV24FrameSize(tagBody: ByteArray, frameStart: Int, tagEnd: Int, version: Int): Int {
    val stdSize = readInt32BE(tagBody, frameStart + 4)
    if (version != 4) return stdSize

    val syncSize = readSynchsafeInt(tagBody, frameStart + 4)
    if (syncSize == stdSize) return syncSize

    // Some ID3v2.4 taggers write standard 32-bit integers instead of synchsafe integers for large APIC frames.
    // Check which size lands on a valid next frame header or exact tag end.
    val syncNext = frameStart + 10 + syncSize
    val stdNext = frameStart + 10 + stdSize
    val syncValidNext = syncNext == tagEnd || isValidFrameHeaderAt(tagBody, syncNext, tagEnd)
    val stdValidNext = stdNext == tagEnd || isValidFrameHeaderAt(tagBody, stdNext, tagEnd)

    return when {
      syncValidNext && !stdValidNext -> syncSize
      stdValidNext && !syncValidNext -> stdSize
      else -> syncSize
    }
  }

  private fun isValidFrameHeaderAt(tagBody: ByteArray, offset: Int, tagEnd: Int): Boolean {
    if (offset < 0 || offset >= tagEnd) return false
    if (tagBody[offset] == 0.toByte()) return true // Padding
    if (offset + 4 > tagEnd) return false
    for (i in 0..3) {
      val c = tagBody[offset + i].toInt() and 0xFF
      val isUpperAlphaNum = (c in 'A'.code..'Z'.code) || (c in '0'.code..'9'.code)
      if (!isUpperAlphaNum) return false
    }
    return true
  }

  /**
   * Parses an ID3v2.3 / ID3v2.4 `APIC` frame payload within `[offset, offset + length)` without intermediate copies.
   * Returns (pictureType, imageBytes).
   */
  private fun parseApicFramePayload(payload: ByteArray, offset: Int, length: Int): Pair<Int, ByteArray?> {
    val end = minOf(payload.size, offset + length)
    if (offset < 0 || end - offset < 16) return -1 to null
    val encoding = payload[offset].toInt() and 0xFF
    var idx = offset + 1

    // Read null-terminated MIME type (ASCII)
    while (idx < end && payload[idx] != 0.toByte()) {
      idx++
    }
    idx++ // Skip null terminator
    if (idx >= end) return -1 to extractByMagicBytes(payload, offset + 1, end)

    val pictureType = payload[idx].toInt() and 0xFF
    idx++ // Advance to description

    // Skip null-terminated description based on text encoding
    if (encoding == 1 || encoding == 2) {
      // UTF-16 / UTF-16BE: 2-byte null terminator (0x00 0x00)
      while (idx + 1 < end) {
        if (payload[idx] == 0.toByte() && payload[idx + 1] == 0.toByte()) {
          idx += 2
          break
        }
        idx += 2
      }
    } else {
      // ISO-8859-1 (0) or UTF-8 (3): 1-byte null terminator (0x00)
      while (idx < end && payload[idx] != 0.toByte()) {
        idx++
      }
      idx++
    }

    // Skip any extra leading 0x00 byte if UTF-16 alignment left one
    while (idx < end && payload[idx] == 0.toByte()) {
      idx++
    }

    if (idx < end && isLikelyImageBytes(payload, idx, end - idx)) {
      return pictureType to payload.copyOfRange(idx, end)
    }

    // Fallback: scan payload for JPEG (FF D8 FF) or PNG (89 50 4E 47) magic bytes
    return pictureType to extractByMagicBytes(payload, offset + 1, end)
  }

  private fun parsePicFramePayload(tagBody: ByteArray, offset: Int, length: Int): ByteArray? {
    val end = minOf(tagBody.size, offset + length)
    if (offset < 0 || length < 16 || offset + length > tagBody.size) return null
    val encoding = tagBody[offset].toInt() and 0xFF
    // 3 bytes format ("JPG", "PNG"), 1 byte pictureType -> description starts at offset + 5
    var idx = offset + 5
    if (encoding == 1 || encoding == 2) {
      while (idx + 1 < end) {
        if (tagBody[idx] == 0.toByte() && tagBody[idx + 1] == 0.toByte()) {
          idx += 2
          break
        }
        idx += 2
      }
    } else {
      while (idx < end && tagBody[idx] != 0.toByte()) {
        idx++
      }
      idx++
    }
    if (idx < end && isLikelyImageBytes(tagBody, idx, end - idx)) {
      return tagBody.copyOfRange(idx, end)
    }
    return extractByMagicBytes(tagBody, offset + 4, end)
  }

  private fun extractFlacCover(data: ByteArray): ByteArray? {
    var pos = 4
    while (pos + 4 <= data.size) {
      val header = data[pos].toInt() and 0xFF
      val isLast = (header and 0x80) != 0
      val blockType = header and 0x7F
      val blockLen = ((data[pos + 1].toInt() and 0xFF) shl 16) or
        ((data[pos + 2].toInt() and 0xFF) shl 8) or
        (data[pos + 3].toInt() and 0xFF)
      pos += 4
      if (blockLen <= 0 || pos > data.size) break
      val available = minOf(blockLen, data.size - pos)
      val blockEnd = pos + available

      if (blockType == 6 && available > 32) {
        var p = pos + 4 // Skip pictureType (4 bytes)
        if (p + 4 <= blockEnd) {
          val mimeLen = readInt32BE(data, p)
          p += 4 + mimeLen.coerceAtLeast(0)
          if (p + 4 <= blockEnd) {
            val descLen = readInt32BE(data, p)
            p += 4 + descLen.coerceAtLeast(0)
            p += 16 // Skip width(4), height(4), depth(4), colors(4)
            if (p + 4 <= blockEnd) {
              val imgLen = readInt32BE(data, p)
              p += 4
              if (imgLen > 64 && p + imgLen <= blockEnd && isLikelyImageBytes(data, p, imgLen)) {
                return data.copyOfRange(p, p + imgLen)
              }
            }
          }
        }
        // Magic-byte fallback inside FLAC picture block
        extractByMagicBytes(data, pos, blockEnd)?.let { return it }
      }

      if (isLast || pos + blockLen > data.size) break
      pos += blockLen
    }
    return null
  }

  private fun extractMp4Covr(data: ByteArray): ByteArray? {
    val covrPos = findAsciiSignature(data, "covr")
    if (covrPos < 0 || covrPos + 16 >= data.size) return null
    val end = minOf(data.size, covrPos + MAX_HEADER_FETCH_BYTES)
    return extractByMagicBytes(data, covrPos + 4, end)
  }

  private fun extractByMagicBytes(buffer: ByteArray, startOffset: Int, endOffset: Int = buffer.size): ByteArray? {
    val start = startOffset.coerceAtLeast(0)
    val end = minOf(buffer.size, endOffset)
    if (end - start < 8) return null
    for (i in start..(end - 8)) {
      // JPEG magic: FF D8 FF
      if (buffer[i] == 0xFF.toByte() &&
        buffer[i + 1] == 0xD8.toByte() &&
        buffer[i + 2] == 0xFF.toByte()
      ) {
        return buffer.copyOfRange(i, end)
      }
      // PNG magic: 89 50 4E 47
      if (buffer[i] == 0x89.toByte() &&
        buffer[i + 1] == 0x50.toByte() &&
        buffer[i + 2] == 0x4E.toByte() &&
        buffer[i + 3] == 0x47.toByte()
      ) {
        return buffer.copyOfRange(i, end)
      }
    }
    return null
  }

  private fun isLikelyImageBytes(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size - offset): Boolean {
    if (offset < 0 || length < 32 || offset + length > bytes.size) return false
    // JPEG
    if (bytes[offset] == 0xFF.toByte() && bytes[offset + 1] == 0xD8.toByte() && bytes[offset + 2] == 0xFF.toByte()) return true
    // PNG
    if (bytes[offset] == 0x89.toByte() && bytes[offset + 1] == 0x50.toByte() && bytes[offset + 2] == 0x4E.toByte() && bytes[offset + 3] == 0x47.toByte()) return true
    // WebP ("RIFF" ... "WEBP")
    if (bytes[offset] == 'R'.code.toByte() && bytes[offset + 1] == 'I'.code.toByte() && bytes[offset + 2] == 'F'.code.toByte() && bytes[offset + 3] == 'F'.code.toByte()) return true
    // GIF / BMP
    if (bytes[offset] == 'G'.code.toByte() && bytes[offset + 1] == 'I'.code.toByte() && bytes[offset + 2] == 'F'.code.toByte()) return true
    if (bytes[offset] == 'B'.code.toByte() && bytes[offset + 1] == 'M'.code.toByte()) return true
    return false
  }

  private fun removeUnsynchronisation(data: ByteArray, offset: Int, length: Int): ByteArray {
    val out = ByteArrayOutputStream(length)
    val end = minOf(data.size, offset + length)
    var i = offset
    while (i < end) {
      val b = data[i]
      out.write(b.toInt())
      if (b == 0xFF.toByte() && i + 1 < end && data[i + 1] == 0x00.toByte()) {
        i += 2
      } else {
        i++
      }
    }
    return out.toByteArray()
  }

  private fun fetchRemoteBytesBounded(
    url: String,
    httpClient: OkHttpClient,
    serverUsername: String?,
    serverPassword: String?,
    rangeMaxBytes: Int?,
    hardCapBytes: Int
  ): ByteArray? {
    val maxToRead = rangeMaxBytes ?: hardCapBytes
    val authHeader = if (!serverUsername.isNullOrBlank() || !serverPassword.isNullOrBlank()) {
      okhttp3.Credentials.basic(serverUsername?.trim().orEmpty(), serverPassword.orEmpty(), Charsets.UTF_8)
    } else {
      null
    }

    return try {
      val reqBuilder = Request.Builder()
        .url(url)
        .header("User-Agent", "Sonpick-CarAudio/2.0 (Automotive; CoverExtractor)")
      if (rangeMaxBytes != null && rangeMaxBytes > 0) {
        reqBuilder.header("Range", "bytes=0-${rangeMaxBytes - 1}")
      }
      if (authHeader != null) {
        reqBuilder.header("Authorization", authHeader)
      }
      val firstTry = httpClient.newCall(reqBuilder.build()).execute().use { response ->
        if (response.isSuccessful || response.code == 206) {
          val stream = response.body?.byteStream() ?: return@use null
          readUpToBytes(stream, maxToRead)
        } else {
          null
        }
      }
      if (firstTry != null && firstTry.isNotEmpty()) return firstTry

      // Fallback if WebDAV server rejected Range header (e.g. HTTP 416 / 400 / 501)
      if (rangeMaxBytes != null) {
        val fallbackReq = Request.Builder()
          .url(url)
          .header("User-Agent", "Sonpick-CarAudio/2.0 (Automotive; CoverExtractor)")
          .apply {
            if (authHeader != null) header("Authorization", authHeader)
          }
          .build()
        httpClient.newCall(fallbackReq).execute().use { response ->
          if (!response.isSuccessful) return null
          val stream = response.body?.byteStream() ?: return null
          readUpToBytes(stream, maxToRead)
        }
      } else {
        null
      }
    } catch (_: Throwable) {
      null
    }
  }

  private fun readUpToBytes(input: InputStream, maxBytes: Int): ByteArray {
    val out = ByteArrayOutputStream(minOf(maxBytes, 65536))
    val buf = ByteArray(8192)
    var total = 0
    while (total < maxBytes) {
      val toRead = minOf(buf.size, maxBytes - total)
      val read = input.read(buf, 0, toRead)
      if (read <= 0) break
      out.write(buf, 0, read)
      total += read
    }
    return out.toByteArray()
  }

  private fun writeBytesAtomically(targetFile: File, bytes: ByteArray): Boolean {
    return try {
      targetFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
      val temp = File(targetFile.parentFile, "${targetFile.name}.tmp")
      temp.writeBytes(bytes)
      if (targetFile.exists()) targetFile.delete()
      if (!temp.renameTo(targetFile)) {
        temp.copyTo(targetFile, overwrite = true)
        temp.delete()
      }
      targetFile.exists() && targetFile.length() > 64L
    } catch (_: Throwable) {
      false
    }
  }

  private fun readSynchsafeInt(data: ByteArray, offset: Int): Int {
    if (offset + 4 > data.size) return 0
    return ((data[offset].toInt() and 0x7F) shl 21) or
      ((data[offset + 1].toInt() and 0x7F) shl 14) or
      ((data[offset + 2].toInt() and 0x7F) shl 7) or
      (data[offset + 3].toInt() and 0x7F)
  }

  private fun readInt32BE(data: ByteArray, offset: Int): Int {
    if (offset + 4 > data.size) return 0
    return ((data[offset].toInt() and 0xFF) shl 24) or
      ((data[offset + 1].toInt() and 0xFF) shl 16) or
      ((data[offset + 2].toInt() and 0xFF) shl 8) or
      (data[offset + 3].toInt() and 0xFF)
  }

  private fun findAsciiSignature(
    data: ByteArray,
    sig: String,
    startOffset: Int = 0,
    endOffset: Int = data.size
  ): Int {
    val sigBytes = sig.toByteArray(Charsets.ISO_8859_1)
    val start = startOffset.coerceAtLeast(0)
    val end = minOf(data.size, endOffset)
    if (end - start < sigBytes.size) return -1
    outer@ for (i in start..(end - sigBytes.size)) {
      for (j in sigBytes.indices) {
        if (data[i + j] != sigBytes[j]) continue@outer
      }
      return i
    }
    return -1
  }

  private fun md5Hex(input: String): String {
    val bytes = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
    val chars = CharArray(bytes.size * 2)
    for (i in bytes.indices) {
      val v = bytes[i].toInt() and 0xFF
      chars[i * 2] = HEX_CHARS[v ushr 4]
      chars[i * 2 + 1] = HEX_CHARS[v and 0x0F]
    }
    return String(chars)
  }
}
