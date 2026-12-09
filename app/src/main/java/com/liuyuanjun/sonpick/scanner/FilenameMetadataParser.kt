package com.liuyuanjun.sonpick.scanner

import java.util.Locale

data class ParsedFilenameMetadata(
  val title: String,
  val artist: String?
)

/**
 * Resilient filename parser for automotive USB / local / WebDAV audio collections
 * where ID3 / Vorbis tags are missing, garbled, or generic.
 *
 * Handles common patterns:
 * - "01. 周杰伦 - 晴天" -> artist = "周杰伦", title = "晴天"
 * - "02 - 林俊杰 - 江南 (Live)" -> artist = "林俊杰", title = "江南 (Live)"
 * - "【Hi-Res】邓紫棋_光年之外" -> artist = "邓紫棋", title = "光年之外"
 * - "03 陈奕迅-富士山下 [FLAC]" -> artist = "陈奕迅", title = "富士山下"
 */
object FilenameMetadataParser {

  private val LEADING_TRACK_NO_REGEX = Regex("^\\s*(?:CD\\d+\\s*[-_. ]\\s*)?\\d{1,3}\\s*[.\\-_、\\s]+\\s*", RegexOption.IGNORE_CASE)
  private val BRACKET_TAG_REGEX = Regex("(?:\\[[^\\]]*]|【[^】]*】)")
  private val PARENS_QUALITY_TAG_REGEX = Regex(
    "\\s*[（(]\\s*(?:母带|无损|高品质|SQ|HQ|FLAC|WAV|APE|ALAC|DSD|HI-?RES|24BIT|96KHZ|192KHZ|320K|LOSSLESS)\\s*[)）]",
    RegexOption.IGNORE_CASE
  )
  private val QUALITY_SUFFIX_REGEX = Regex(
    "\\s*[-_\\s]*\\b(?:FLAC|WAV|APE|ALAC|DSD|HI-?RES|SQ|HQ|320K|24BIT|96KHZ|192KHZ|LOSSLESS)\\b\\s*$",
    RegexOption.IGNORE_CASE
  )
  private val GENERIC_ARTISTS = setOf(
    "", "unknown", "<unknown>", "unknown artist", "未知", "未知歌手", "未知艺术家",
    "本地歌手", "本地音乐", "车载音乐", "车载曲目", "佚名", "various artists"
  )

  fun isGenericArtist(artist: String?): Boolean {
    val norm = artist?.trim()?.lowercase(Locale.ROOT).orEmpty()
    return norm.isEmpty() || GENERIC_ARTISTS.contains(norm)
  }

  fun parse(rawFilenameOrStem: String): ParsedFilenameMetadata {
    val withoutExt = stripKnownAudioExtension(rawFilenameOrStem.trim())
    val cleaned = cleanNoiseTokens(withoutExt)
    if (cleaned.isEmpty()) {
      return ParsedFilenameMetadata(
        title = withoutExt.ifBlank {
          com.liuyuanjun.sonpick.util.CarStrings.get(com.liuyuanjun.sonpick.R.string.unknown_track, "Unknown Track")
        },
        artist = null
      )
    }

    // 1. Primary delimiter: " - " / " — " / " – "
    val spacedDashParts = cleaned.split(Regex("\\s+[-–—]\\s+"), limit = 3)
      .map { it.trim() }
      .filter { it.isNotEmpty() }
    if (spacedDashParts.size >= 2) {
      val artist = stripLeadingTrackNumber(spacedDashParts[0])
      val title = spacedDashParts.drop(1).joinToString(" - ").trim()
      if (artist.isNotEmpty() && title.isNotEmpty() && !artist.all { it.isDigit() }) {
        return ParsedFilenameMetadata(title = title, artist = artist)
      }
    }

    // 2. Compact hyphen: "陈奕迅-富士山下" (only split on first hyphen if both sides look valid)
    val compactDashIdx = cleaned.indexOf('-')
    if (compactDashIdx in 1 until cleaned.length - 1) {
      val left = stripLeadingTrackNumber(cleaned.substring(0, compactDashIdx).trim())
      val right = cleaned.substring(compactDashIdx + 1).trim()
      if (left.isNotEmpty() && right.isNotEmpty() && !left.all { it.isDigit() }) {
        return ParsedFilenameMetadata(title = right, artist = left)
      }
    }

    // 3. Underscore pattern: "邓紫棋_光年之外"
    val underscoreParts = cleaned.split('_').map { it.trim() }.filter { it.isNotEmpty() }
    if (underscoreParts.size == 2) {
      val left = stripLeadingTrackNumber(underscoreParts[0])
      val right = underscoreParts[1]
      if (left.isNotEmpty() && right.isNotEmpty() && !left.all { it.isDigit() }) {
        return ParsedFilenameMetadata(title = right, artist = left)
      }
    }

    return ParsedFilenameMetadata(
      title = stripLeadingTrackNumber(cleaned).ifBlank { cleaned },
      artist = null
    )
  }

  private fun stripKnownAudioExtension(name: String): String {
    val dotIdx = name.lastIndexOf('.')
    if (dotIdx <= 0 || dotIdx >= name.length - 1) return name
    val ext = name.substring(dotIdx + 1).lowercase(Locale.ROOT)
    return if (ext in LocalMediaScanner.AUDIO_EXTENSIONS || ext == "cue") {
      name.substring(0, dotIdx)
    } else {
      name
    }
  }

  private fun cleanNoiseTokens(stem: String): String {
    var result = BRACKET_TAG_REGEX.replace(stem, " ").trim()
    result = PARENS_QUALITY_TAG_REGEX.replace(result, " ").trim()
    result = stripLeadingTrackNumber(result)
    result = QUALITY_SUFFIX_REGEX.replace(result, "").trim()
    return result.replace(Regex("\\s{2,}"), " ").trim()
  }

  private fun stripLeadingTrackNumber(value: String): String {
    val stripped = LEADING_TRACK_NO_REGEX.replaceFirst(value, "").trim()
    return stripped.ifBlank { value.trim() }
  }
}
