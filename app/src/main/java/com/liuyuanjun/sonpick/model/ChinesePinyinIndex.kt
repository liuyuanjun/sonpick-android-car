package com.liuyuanjun.sonpick.model

import java.nio.charset.Charset
import java.text.Collator
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight, zero-dependency Pinyin initial & sort-key engine designed for
 * Android 5.0 (API 21) through Android 16 automotive head units.
 *
 * Strategy used by mature music libraries (Apple Music / Poweramp / Symfonium):
 * 1. Curated overrides for multi-pronunciation Chinese surnames, pop-music characters,
 *    and common Traditional Chinese characters.
 * 2. Deterministic GB2312 Level-1 area-position boundary lookup (covers all 3,755 common
 *    Simplified Hanzi in strict Pinyin A–Z order without relying on buggy legacy ROM ICU tables).
 * 3. English leading article stripping ("The ", "A ", "An ") when computing sort keys.
 * 4. Bounded in-memory cache so repeated grouping/filtering stays O(1) on low-RAM head units.
 */
object ChinesePinyinIndex {

  val ALPHABET_INDEX_LETTERS: List<Char> = ('A'..'Z').toList() + '#'

  private val GBK_CHARSET: Charset? = try {
    Charset.forName("GBK")
  } catch (_: Throwable) {
    null
  }

  private val CHINA_COLLATOR: Collator? = try {
    Collator.getInstance(Locale.CHINA).apply {
      strength = Collator.PRIMARY
    }
  } catch (_: Throwable) {
    null
  }

  // Standard GB2312 Level-1 boundary area-position codes (strict Pinyin order)
  private val GB2312_SEC_POS_LIMITS = intArrayOf(
    1601, 1637, 1833, 2078, 2274, 2302, 2433, 2594, 2787,
    3106, 3212, 3472, 3635, 3722, 3730, 3858, 4027, 4086,
    4390, 4558, 4684, 4925, 5249, 5590
  )

  private val GB2312_INITIALS = charArrayOf(
    'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'J',
    'K', 'L', 'M', 'N', 'O', 'P', 'Q', 'R', 'S',
    'T', 'W', 'X', 'Y', 'Z'
  )

  // Curated overrides: multi-pronunciation surnames, common music/artist GBK-extension & Traditional chars
  private val CHAR_INITIAL_OVERRIDES: Map<Char, Char> = mapOf(
    // Multi-pronunciation surnames & artist names
    '曾' to 'Z', '任' to 'R', '单' to 'S', '乐' to 'Y', '仇' to 'Q', '区' to 'O',
    '查' to 'Z', '解' to 'X', '朴' to 'P', '缪' to 'M', '纪' to 'J', '华' to 'H',
    '尉' to 'Y', '盖' to 'G', '翟' to 'Z', '覃' to 'Q', '褚' to 'C', '郁' to 'Y',
    '阿' to 'A', '重' to 'C', '长' to 'C', '调' to 'D', '藏' to 'C', '晟' to 'S',
    '喆' to 'Z', '奕' to 'Y', '琪' to 'Q', '祎' to 'Y', '偲' to 'S', '茜' to 'Q',
    '筠' to 'Y', '岚' to 'L', '萱' to 'X', '霆' to 'T', '玮' to 'W', '岑' to 'C',
    '宥' to 'Y', '嬅' to 'H', '煊' to 'X', '韬' to 'T', '翊' to 'Y', '睿' to 'R',
    '旻' to 'M', '昊' to 'H', '炫' to 'X', '熙' to 'X', '珺' to 'J', '钰' to 'Y',
    '铠' to 'K', '镕' to 'R', '梓' to 'Z', '宸' to 'C', '沐' to 'M', '妍' to 'Y',
    '嫣' to 'Y', '璐' to 'L', '璟' to 'J', '淼' to 'M', '鑫' to 'X', '麒' to 'Q',
    '麟' to 'L', '鲲' to 'K', '黛' to 'D', '霏' to 'F', '飒' to 'S', '魅' to 'M',
    '默' to 'M', '黎' to 'L', '嗯' to 'E', '呃' to 'E', '喔' to 'O', '哦' to 'O',
    '窦' to 'D', '谭' to 'T', '薛' to 'X', '庾' to 'Y', '甄' to 'Z', '佟' to 'T',
    '滕' to 'T', '窦' to 'D', '濮' to 'P', '芮' to 'R', '靳' to 'J', '晏' to 'Y',
    '瞿' to 'Q', '阙' to 'Q', '窦' to 'D', '岑' to 'C', '斐' to 'F', '翊' to 'Y',
    // Common Traditional Chinese surnames & music title characters
    '陳' to 'C', '張' to 'Z', '鄧' to 'D', '許' to 'X', '葉' to 'Y', '謝' to 'X',
    '趙' to 'Z', '劉' to 'L', '黃' to 'H', '孫' to 'S', '楊' to 'Y', '吳' to 'W',
    '鄭' to 'Z', '馮' to 'F', '衛' to 'W', '蔣' to 'J', '韓' to 'H', '盧' to 'L',
    '蘇' to 'S', '蕭' to 'X', '鍾' to 'Z', '羅' to 'L', '譚' to 'T', '關' to 'G',
    '溫' to 'W', '韋' to 'W', '馬' to 'M', '麥' to 'M', '龍' to 'L', '萬' to 'W',
    '範' to 'F', '華' to 'H', '藍' to 'L', '榮' to 'R', '歐' to 'O', '鳳' to 'F',
    '國' to 'G', '愛' to 'A', '夢' to 'M', '風' to 'F', '雲' to 'Y', '聽' to 'T',
    '說' to 'S', '戀' to 'L', '歲' to 'S', '舊' to 'J', '紅' to 'H', '無' to 'W',
    '盡' to 'J', '雙' to 'S', '單' to 'D', '獨' to 'D', '離' to 'L', '別' to 'B',
    '傷' to 'S', '淚' to 'L', '歡' to 'H', '樂' to 'Y', '聲' to 'S', '飛' to 'F',
    '遠' to 'Y', '開' to 'K', '門' to 'M', '間' to 'J', '時' to 'S', '過' to 'G',
    '後' to 'H', '來' to 'L', '從' to 'C', '對' to 'D', '為' to 'W', '與' to 'Y',
    '給' to 'G', '讓' to 'R', '這' to 'Z', '還' to 'H', '沒' to 'M', '會' to 'H',
    '點' to 'D', '頭' to 'T', '臉' to 'L', '記' to 'J', '憶' to 'Y', '願' to 'Y',
    '難' to 'N', '發' to 'F', '東' to 'D', '齊' to 'Q', '倫' to 'L', '傑' to 'J',
    '偉' to 'W', '凱' to 'K', '麗' to 'L', '靜' to 'J', '潔' to 'J', '儀' to 'Y',
    '韻' to 'Y', '詩' to 'S', '詞' to 'C', '語' to 'Y', '話' to 'H', '誰' to 'S',
    '請' to 'Q', '問' to 'W', '響' to 'X', '號' to 'H', '場' to 'C', '廣' to 'G',
    '島' to 'D', '鐵' to 'T', '銀' to 'Y', '鋼' to 'G', '錯' to 'C', '錄' to 'L'
  )

  private const val MAX_CACHE_ENTRIES = 4096
  private val sortKeyCache = ConcurrentHashMap<String, String>()
  private val initialCache = ConcurrentHashMap<String, Char>()

  /**
   * Returns the index letter ('A'..'Z' or '#') for any track, album, or artist name.
   */
  fun extractInitial(raw: String?): Char {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return '#'
    initialCache[trimmed]?.let { return it }

    val normalized = stripLeadingEnglishArticle(trimmed)
    val firstChar = normalized.firstOrNull { !it.isWhitespace() && !isIgnoredLeadingPunctuation(it) }
      ?: return '#'
    val initial = charToInitial(firstChar)

    if (initialCache.size < MAX_CACHE_ENTRIES) {
      initialCache[trimmed] = initial
    }
    return initial
  }

  /**
   * Builds a normalized, lexicographically comparable sort key.
   * - Leading A–Z items get prefix `'0'` so they always sort ahead of `'#'` items (`'1'`).
   * - Hanzi characters are converted to their Pinyin initial letter so Chinese names sort A–Z.
   * - Appends lowercase original string as deterministic tie-breaker.
   */
  fun buildSortKey(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return "1#"
    sortKeyCache[trimmed]?.let { return it }

    val normalized = stripLeadingEnglishArticle(trimmed)
    val initial = extractInitial(trimmed)
    val bucketPrefix = if (initial in 'A'..'Z') '0' else '1'

    val sb = StringBuilder(normalized.length + 12)
    sb.append(bucketPrefix)
    sb.append(initial)
    sb.append('|')

    var emitted = 0
    for (ch in normalized) {
      if (ch.isWhitespace() || isIgnoredLeadingPunctuation(ch)) continue
      when {
        ch in 'A'..'Z' -> sb.append(ch.lowercaseChar())
        ch in 'a'..'z' -> sb.append(ch)
        ch in '0'..'9' -> sb.append(ch)
        isCjkIdeograph(ch) -> {
          val py = charToInitial(ch)
          sb.append(if (py in 'A'..'Z') py.lowercaseChar() else '~')
        }
        else -> sb.append(ch.lowercaseChar())
      }
      emitted++
      if (emitted >= 24) break
    }
    sb.append('|')
    sb.append(normalized.lowercase(Locale.ROOT))

    val key = sb.toString()
    if (sortKeyCache.size < MAX_CACHE_ENTRIES) {
      sortKeyCache[trimmed] = key
    }
    return key
  }

  /**
   * Compares two display strings using Pinyin A–Z ordering (with `#` after `Z`),
   * falling back to Locale.CHINA Collator and natural order for fine-grained ties.
   */
  fun compareLibraryNames(a: String, b: String): Int {
    val keyA = buildSortKey(a)
    val keyB = buildSortKey(b)
    val primaryA = keyA.substringBeforeLast('|')
    val primaryB = keyB.substringBeforeLast('|')
    val primaryCmp = primaryA.compareTo(primaryB)
    if (primaryCmp != 0) return primaryCmp

    val collatorCmp = CHINA_COLLATOR?.compare(a, b) ?: 0
    if (collatorCmp != 0) return collatorCmp

    return LibraryGroupingEngine.compareNatural(a, b)
  }

  internal fun charToInitial(ch: Char): Char {
    if (ch in 'A'..'Z') return ch
    if (ch in 'a'..'z') return ch.uppercaseChar()

    // Full-width ASCII letters (Ａ..Ｚ, ａ..ｚ)
    if (ch in '\uFF21'..'\uFF3A') return (ch.code - 0xFEE0).toChar()
    if (ch in '\uFF41'..'\uFF5A') return (ch.code - 0xFEE0).toChar().uppercaseChar()

    CHAR_INITIAL_OVERRIDES[ch]?.let { return it }

    if (isCjkIdeograph(ch)) {
      val gbInitial = lookupGb2312Initial(ch)
      if (gbInitial != null) return gbInitial

      // Fallback for rare CJK Extension / non-GB2312 characters via China Collator
      val collatorInitial = lookupCollatorInitial(ch)
      if (collatorInitial != null) return collatorInitial
    }

    return '#'
  }

  private fun lookupGb2312Initial(ch: Char): Char? {
    val charset = GBK_CHARSET ?: return null
    val bytes = try {
      ch.toString().toByteArray(charset)
    } catch (_: Throwable) {
      return null
    }
    if (bytes.size != 2) return null

    val b1 = bytes[0].toInt() and 0xFF
    val b2 = bytes[1].toInt() and 0xFF
    if (b1 < 0xB0 || b1 > 0xD7 || b2 < 0xA1 || b2 > 0xFE) return null

    val secPos = (b1 - 160) * 100 + (b2 - 160)
    if (secPos < GB2312_SEC_POS_LIMITS[0] || secPos >= GB2312_SEC_POS_LIMITS.last()) {
      return null
    }

    for (i in GB2312_INITIALS.indices) {
      if (secPos >= GB2312_SEC_POS_LIMITS[i] && secPos < GB2312_SEC_POS_LIMITS[i + 1]) {
        return GB2312_INITIALS[i]
      }
    }
    return null
  }

  // Reference anchor characters for Collator fallback (GB2312 Level-1 initial boundaries)
  private val COLLATOR_ANCHORS: List<Pair<Char, String>> = listOf(
    'A' to "阿", 'B' to "芭", 'C' to "擦", 'D' to "搭", 'E' to "蛾", 'F' to "发",
    'G' to "噶", 'H' to "哈", 'J' to "击", 'K' to "喀", 'L' to "拉", 'M' to "妈",
    'N' to "拿", 'O' to "哦", 'P' to "啪", 'Q' to "期", 'R' to "然", 'S' to "撒",
    'T' to "塌", 'W' to "挖", 'X' to "昔", 'Y' to "压", 'Z' to "匝"
  )

  private fun lookupCollatorInitial(ch: Char): Char? {
    val collator = CHINA_COLLATOR ?: return null
    val str = ch.toString()
    if (collator.compare(str, COLLATOR_ANCHORS.first().second) < 0) return null
    var matched: Char? = null
    for ((letter, anchor) in COLLATOR_ANCHORS) {
      if (collator.compare(str, anchor) >= 0) {
        matched = letter
      } else {
        break
      }
    }
    return matched
  }

  private fun stripLeadingEnglishArticle(text: String): String {
    val lower = text.lowercase(Locale.ROOT)
    val stripped = when {
      lower.startsWith("the ") && text.length > 4 -> text.substring(4)
      lower.startsWith("an ") && text.length > 3 -> text.substring(3)
      lower.startsWith("a ") && text.length > 2 -> text.substring(2)
      else -> text
    }.trimStart()
    return if (stripped.isNotEmpty()) stripped else text
  }

  private fun isIgnoredLeadingPunctuation(ch: Char): Boolean {
    return ch in setOf(
      '(', ')', '[', ']', '{', '}', '【', '】', '（', '）', '《', '》',
      '「', '」', '『', '』', '"', '\'', '“', '”', '‘', '’', '.', '-', '_', '·', '•'
    )
  }

  private fun isCjkIdeograph(ch: Char): Boolean {
    val code = ch.code
    return code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF
  }
}
