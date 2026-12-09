package com.liuyuanjun.sonpick.engine

import androidx.annotation.StringRes
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.util.CarStrings
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.pow

/**
 * Sensitivity levels for GPS Speed-Compensated Volume (GALA / Speed-Dependent Volume Control).
 */
enum class GalaSensitivity(
  @StringRes val labelRes: Int,
  private val fallbackLabel: String,
  val maxBoostFraction: Float,
  @StringRes val detailRes: Int,
  private val fallbackDetail: String
) {
  OFF(R.string.settings_gala_off, "Off", 0.00f, R.string.settings_gala_off_detail, "Unity gain"),
  MILD(R.string.settings_gala_mild, "Mild", 0.14f, R.string.settings_gala_mild_detail, "Subtle lift"),
  STANDARD(R.string.settings_gala_standard, "Standard", 0.24f, R.string.settings_gala_standard_detail, "Highway eq"),
  STRONG(R.string.settings_gala_strong, "Strong", 0.36f, R.string.settings_gala_strong_detail, "High noise");

  val label: String
    get() = CarStrings.get(labelRes, fallbackLabel)

  val detail: String
    get() = CarStrings.get(detailRes, fallbackDetail)

  companion object {
    fun fromName(raw: String?): GalaSensitivity {
      if (raw.isNullOrBlank()) return OFF
      return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OFF
    }
  }
}

/**
 * Computes stereo volume multipliers for GPS speed compensation (GALA).
 *
 * Strategy:
 * - When GALA is OFF, returns 1.0f (zero attenuation, bit-transparent unity gain).
 * - When GALA is active, reserves gentle headroom at standstill (e.g. 0.76..0.86) and smoothly
 *   ramps up toward 1.0f between 30 km/h and 120 km/h so road/wind noise at highway speeds is
 *   naturally compensated without clipping Android's MediaPlayer [0.0..1.0] volume range.
 */
object SpeedVolumeCompensator {

  private const val MIN_SPEED_KMH = 30f
  private const val MAX_SPEED_KMH = 120f

  fun computeMultiplier(speedKmh: Int, sensitivity: GalaSensitivity): Float {
    if (sensitivity == GalaSensitivity.OFF) return 1.0f
    val headroom = sensitivity.maxBoostFraction.coerceIn(0f, 0.45f)
    val baseLevel = 1.0f - headroom
    val clampedSpeed = speedKmh.toFloat().coerceIn(MIN_SPEED_KMH, MAX_SPEED_KMH)
    val progress = (clampedSpeed - MIN_SPEED_KMH) / (MAX_SPEED_KMH - MIN_SPEED_KMH)
    // Gentle ease-in curve so city speeds (30-50 km/h) change subtly while highway (80-120 km/h) compensates firmly
    val curved = progress * progress * (3f - 2f * progress)
    return (baseLevel + headroom * curved).coerceIn(0.55f, 1.0f)
  }

  /**
   * Computes human-readable percentage boost relative to standstill baseline (e.g. "+18%").
   */
  fun formatLiveBoostLabel(speedKmh: Int, sensitivity: GalaSensitivity): String {
    if (sensitivity == GalaSensitivity.OFF) {
      return CarStrings.get(R.string.settings_gala_live_off, "Off")
    }
    val base = 1.0f - sensitivity.maxBoostFraction
    val current = computeMultiplier(speedKmh, sensitivity)
    val pct = (((current / base) - 1.0f) * 100f).toInt().coerceAtLeast(0)
    return if (pct == 0) {
      CarStrings.format(R.string.settings_gala_live_standby, "Standby (%d km/h)", speedKmh)
    } else {
      CarStrings.format(R.string.settings_gala_live_boost, "Boost +%d%% (%d km/h)", pct, speedKmh)
    }
  }
}

/**
 * Zero-dependency ReplayGain metadata extractor & loudness normalizer (API 21..36).
 *
 * Supports:
 * - FLAC VORBIS_COMMENT blocks (`REPLAYGAIN_TRACK_GAIN` / `REPLAYGAIN_ALBUM_GAIN`)
 * - MP3 ID3v2.3 / ID3v2.4 `TXXX` frames (`replaygain_track_gain` / `replaygain_album_gain`)
 */
object ReplayGainParser {

  private const val MAX_HEADER_SCAN_BYTES = 262_144 // 256 KB header read cap for low-RAM head units
  private val GAIN_NUMBER_REGEX = Regex("([+-]?\\d+(?:\\.\\d+)?)\\s*dB?", RegexOption.IGNORE_CASE)

  /**
   * Converts a ReplayGain dB offset into a linear MediaPlayer volume multiplier.
   * Clamps strictly to [0.35f, 1.0f] to prevent distortion/clipping on automotive amps.
   */
  fun dbToLinearMultiplier(gainDb: Float?, enabled: Boolean): Float {
    if (!enabled || gainDb == null || gainDb.isNaN() || gainDb.isInfinite()) return 1.0f
    // Apply slight automotive +1.5dB target preamp so quiet classical tracks stay audible over road noise
    val effectiveDb = (gainDb + 1.5f).coerceIn(-12.0f, 0.0f)
    return 10.0.pow(effectiveDb / 20.0).toFloat().coerceIn(0.35f, 1.0f)
  }

  /**
   * Parses a ReplayGain string such as `"-6.42 dB"` or `"+1.2 dB"` into a Float dB value.
   */
  fun parseGainDbString(raw: String?): Float? {
    if (raw.isNullOrBlank()) return null
    val match = GAIN_NUMBER_REGEX.find(raw.trim()) ?: return null
    return match.groupValues.getOrNull(1)?.toFloatOrNull()?.takeIf { it in -24f..24f }
  }

  /**
   * Extracts track (preferred) or album ReplayGain dB value from a local audio file.
   */
  fun extractFromFile(filePath: String?): Float? {
    if (filePath.isNullOrBlank()) return null
    val cleanPath = filePath.removePrefix("file://")
    val file = File(cleanPath)
    if (!file.exists() || !file.isFile || !file.canRead() || file.length() < 16L) return null

    val ext = file.extension.lowercase()
    return try {
      when (ext) {
        "flac" -> extractFromFlac(file)
        "mp3" -> extractFromMp3Id3(file)
        else -> null
      }
    } catch (_: Throwable) {
      null
    }
  }

  internal fun extractFromFlacBytes(bytes: ByteArray): Float? {
    if (bytes.size < 12) return null
    if (bytes[0] != 'f'.code.toByte() || bytes[1] != 'L'.code.toByte() ||
      bytes[2] != 'a'.code.toByte() || bytes[3] != 'C'.code.toByte()
    ) {
      return null
    }
    var pos = 4
    var albumGain: Float? = null
    while (pos + 4 <= bytes.size) {
      val header = bytes[pos].toInt() and 0xFF
      val isLast = (header and 0x80) != 0
      val blockType = header and 0x7F
      val blockLen = ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
        ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
        (bytes[pos + 3].toInt() and 0xFF)
      pos += 4
      if (blockLen < 0 || pos + blockLen > bytes.size) break

      if (blockType == 4) { // VORBIS_COMMENT
        var cur = pos
        if (cur + 4 > pos + blockLen) break
        val vendorLen = readLeInt32(bytes, cur)
        cur += 4 + vendorLen.coerceAtLeast(0)
        if (cur + 4 > pos + blockLen) break
        val commentCount = readLeInt32(bytes, cur).coerceIn(0, 512)
        cur += 4
        for (i in 0 until commentCount) {
          if (cur + 4 > pos + blockLen) break
          val len = readLeInt32(bytes, cur)
          cur += 4
          if (len <= 0 || cur + len > pos + blockLen) break
          val comment = String(bytes, cur, len, Charsets.UTF_8)
          cur += len
          val eqIdx = comment.indexOf('=')
          if (eqIdx > 0) {
            val key = comment.substring(0, eqIdx).trim().uppercase()
            val value = comment.substring(eqIdx + 1).trim()
            if (key == "REPLAYGAIN_TRACK_GAIN") {
              parseGainDbString(value)?.let { return it }
            } else if (key == "REPLAYGAIN_ALBUM_GAIN" && albumGain == null) {
              albumGain = parseGainDbString(value)
            }
          }
        }
        return albumGain
      }
      pos += blockLen
      if (isLast) break
    }
    return albumGain
  }

  internal fun extractFromMp3Bytes(bytes: ByteArray): Float? {
    if (bytes.size < 10) return null
    if (bytes[0] != 'I'.code.toByte() || bytes[1] != 'D'.code.toByte() || bytes[2] != '3'.code.toByte()) {
      return null
    }
    val majorVersion = bytes[3].toInt() and 0xFF
    if (majorVersion != 3 && majorVersion != 4) return null

    val tagSize = ((bytes[6].toInt() and 0x7F) shl 21) or
      ((bytes[7].toInt() and 0x7F) shl 14) or
      ((bytes[8].toInt() and 0x7F) shl 7) or
      (bytes[9].toInt() and 0x7F)
    val end = minOf(bytes.size, 10 + tagSize)
    var pos = 10
    var albumGain: Float? = null

    while (pos + 10 <= end) {
      val frameId = String(bytes, pos, 4, Charsets.ISO_8859_1)
      if (frameId[0] == '\u0000') break
      val frameSize = if (majorVersion == 4) {
        ((bytes[pos + 4].toInt() and 0x7F) shl 21) or
          ((bytes[pos + 5].toInt() and 0x7F) shl 14) or
          ((bytes[pos + 6].toInt() and 0x7F) shl 7) or
          (bytes[pos + 7].toInt() and 0x7F)
      } else {
        ((bytes[pos + 4].toInt() and 0xFF) shl 24) or
          ((bytes[pos + 5].toInt() and 0xFF) shl 16) or
          ((bytes[pos + 6].toInt() and 0xFF) shl 8) or
          (bytes[pos + 7].toInt() and 0xFF)
      }
      pos += 10
      if (frameSize <= 0 || pos + frameSize > end) break

      if (frameId == "TXXX" && frameSize > 2) {
        val encoding = bytes[pos].toInt() and 0xFF
        val payload = decodeId3Text(bytes, pos + 1, frameSize - 1, encoding)
        val parts = payload.split('\u0000')
        if (parts.size >= 2) {
          val desc = parts[0].trim().uppercase()
          val value = parts[1].trim()
          if (desc == "REPLAYGAIN_TRACK_GAIN") {
            parseGainDbString(value)?.let { return it }
          } else if (desc == "REPLAYGAIN_ALBUM_GAIN" && albumGain == null) {
            albumGain = parseGainDbString(value)
          }
        }
      }
      pos += frameSize
    }
    return albumGain
  }

  private fun extractFromFlac(file: File): Float? {
    val buffer = readHeaderBytes(file) ?: return null
    return extractFromFlacBytes(buffer)
  }

  private fun extractFromMp3Id3(file: File): Float? {
    val buffer = readHeaderBytes(file) ?: return null
    return extractFromMp3Bytes(buffer)
  }

  private fun readHeaderBytes(file: File): ByteArray? {
    return try {
      RandomAccessFile(file, "r").use { raf ->
        val toRead = minOf(file.length(), MAX_HEADER_SCAN_BYTES.toLong()).toInt()
        if (toRead <= 0) return null
        val buf = ByteArray(toRead)
        val read = raf.read(buf)
        if (read <= 0) null else if (read == toRead) buf else buf.copyOf(read)
      }
    } catch (_: Throwable) {
      null
    }
  }

  private fun readLeInt32(bytes: ByteArray, offset: Int): Int {
    return (bytes[offset].toInt() and 0xFF) or
      ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
      ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
      ((bytes[offset + 3].toInt() and 0xFF) shl 24)
  }

  private fun decodeId3Text(bytes: ByteArray, offset: Int, length: Int, encoding: Int): String {
    val charset = when (encoding) {
      1 -> Charsets.UTF_16
      2 -> Charsets.UTF_16BE
      3 -> Charsets.UTF_8
      else -> Charsets.ISO_8859_1
    }
    return try {
      String(bytes, offset, length, charset)
    } catch (_: Throwable) {
      String(bytes, offset, length, Charsets.ISO_8859_1)
    }
  }
}
