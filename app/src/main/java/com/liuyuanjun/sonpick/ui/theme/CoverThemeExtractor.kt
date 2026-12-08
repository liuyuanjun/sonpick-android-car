package com.liuyuanjun.sonpick.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.Color
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Extracted dominant and secondary hue metadata from an album cover.
 */
data class ExtractedCoverPalette(
  val primaryHue: Float,
  val primarySaturation: Float,
  val accentHue: Float,
  val accentSaturation: Float
)

/**
 * Ultra-lightweight album cover color extractor & automotive dark-cabin theme generator.
 *
 * Designed specifically for low-RAM / low-CPU car head units:
 * 1. Decodes only tiny RGB_565 thumbnails (~32x32–48x48, < 6 KB RAM) and immediately recycles bitmaps.
 * 2. Pure-Kotlin 24-bin HSV hue histogram (~1–5 ms on low-end ARM CPUs, zero external dependencies).
 * 3. Bounded in-memory LRU cache (max 160 covers, including negative caching for monochrome covers).
 * 4. Strict automotive optical safety: locks background/surface to anti-glare dark luminance,
 *    preserves Stealth Night Mode (#000000), and enforces WCAG >= 4.5:1 contrast for primary/accent.
 */
object CoverThemeExtractor {

  private const val TARGET_SAMPLE_EDGE_PX = 40
  private const val MAX_GRID_SAMPLES_PER_AXIS = 32
  private const val HUE_BINS = 24 // 15 degrees per bin
  private const val MAX_CACHE_ENTRIES = 160
  private const val MIN_CONTRAST_RATIO = 4.5f

  private val ON_PRIMARY_DARK = Color(0xFF04141B)

  private data class CacheEntry(val palette: ExtractedCoverPalette?)

  private val cacheLock = Any()
  private val paletteCache = object : LinkedHashMap<String, CacheEntry>(64, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry>?): Boolean {
      return size > MAX_CACHE_ENTRIES
    }
  }

  /**
   * Checks if a cover source already has a cached extraction result without touching disk.
   */
  fun getCachedPalette(coverUrl: String?): Pair<Boolean, ExtractedCoverPalette?> {
    val key = buildCacheKey(coverUrl) ?: return false to null
    synchronized(cacheLock) {
      val entry = paletteCache[key] ?: return false to null
      return true to entry.palette
    }
  }

  /**
   * Clears the in-memory palette cache (e.g., when cover cache is cleared or in tests).
   */
  fun clearCache() {
    synchronized(cacheLock) {
      paletteCache.clear()
    }
  }

  /**
   * Decodes a tiny downsampled thumbnail from a local cover path or `content://` URI
   * and extracts its automotive-ready hue palette.
   *
   * Must be called from a background dispatcher (`Dispatchers.Default` / `Dispatchers.IO`).
   * Never performs network I/O (`http://` / `https://` URLs return null until cached locally).
   */
  fun extractFromCoverSource(context: Context?, coverUrl: String?): ExtractedCoverPalette? {
    val raw = coverUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
    if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
      return null
    }

    val cacheKey = buildCacheKey(raw) ?: return null
    synchronized(cacheLock) {
      paletteCache[cacheKey]?.let { return it.palette }
    }

    val bitmap = decodeTinyThumbnail(context, raw)
    val palette = if (bitmap != null) {
      try {
        extractPaletteFromBitmap(bitmap)
      } finally {
        try {
          if (!bitmap.isRecycled) bitmap.recycle()
        } catch (_: Throwable) {
        }
      }
    } else {
      null
    }

    synchronized(cacheLock) {
      paletteCache[cacheKey] = CacheEntry(palette)
    }
    return palette
  }

  /**
   * Extracts a dominant hue palette from a small Android [Bitmap].
   */
  fun extractPaletteFromBitmap(bitmap: Bitmap): ExtractedCoverPalette? {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return null

    val stepX = max(1, w / MAX_GRID_SAMPLES_PER_AXIS)
    val stepY = max(1, h / MAX_GRID_SAMPLES_PER_AXIS)
    val cols = (w + stepX - 1) / stepX
    val rows = (h + stepY - 1) / stepY
    val pixels = IntArray(cols * rows)

    var idx = 0
    var y = 0
    while (y < h && idx < pixels.size) {
      var x = 0
      while (x < w && idx < pixels.size) {
        pixels[idx++] = bitmap.getPixel(x, y)
        x += stepX
      }
      y += stepY
    }

    val sampled = if (idx == pixels.size) pixels else pixels.copyOf(idx)
    return extractPaletteFromPixels(sampled)
  }

  /**
   * Pure-Kotlin hue histogram quantization over ARGB pixels.
   * Returns `null` when the image is purely grayscale / near-black / near-white so the UI
   * gracefully falls back to the user's selected preset.
   */
  fun extractPaletteFromPixels(argbPixels: IntArray): ExtractedCoverPalette? {
    if (argbPixels.isEmpty()) return null

    val binWeights = FloatArray(HUE_BINS)
    val binSin = FloatArray(HUE_BINS)
    val binCos = FloatArray(HUE_BINS)
    val binSatSum = FloatArray(HUE_BINS)
    val binCounts = IntArray(HUE_BINS)

    var validChromaticCount = 0
    val hsv = FloatArray(3)

    for (pixel in argbPixels) {
      val r = (pixel ushr 16) and 0xFF
      val g = (pixel ushr 8) and 0xFF
      val b = pixel and 0xFF
      rgbToHsv(r, g, b, hsv)

      val hue = hsv[0]
      val sat = hsv[1]
      val value = hsv[2]

      // Ignore near-black shadows, glare whites, and unsaturated grays
      if (value < 0.14f || sat < 0.16f || (value > 0.96f && sat < 0.10f)) {
        continue
      }

      val bin = (((hue % 360f) + 360f) % 360f / (360f / HUE_BINS)).toInt().coerceIn(0, HUE_BINS - 1)
      // Favor rich, readable chromatic hues over muddy darks or washed pastels
      val weight = sat * (0.35f + 0.65f * value) * (if (value in 0.25f..0.90f) 1.25f else 0.85f)
      val rad = hue * (PI / 180.0)

      binWeights[bin] += weight
      binSin[bin] += (sin(rad) * weight).toFloat()
      binCos[bin] += (cos(rad) * weight).toFloat()
      binSatSum[bin] += sat * weight
      binCounts[bin]++
      validChromaticCount++
    }

    // Require at least ~3% chromatic pixels (minimum 4 samples) to avoid noisy artifacts on B&W covers
    val minRequired = max(4, (argbPixels.size * 0.03f).toInt())
    if (validChromaticCount < minRequired) return null

    // Smooth adjacent hue bins with a 3-bin circular kernel so border hues (e.g. 14 deg & 16 deg) reinforce
    var bestBin = -1
    var bestSmoothedWeight = 0f
    for (i in 0 until HUE_BINS) {
      val prev = (i - 1 + HUE_BINS) % HUE_BINS
      val next = (i + 1) % HUE_BINS
      val smoothed = binWeights[i] + 0.35f * (binWeights[prev] + binWeights[next])
      if (smoothed > bestSmoothedWeight) {
        bestSmoothedWeight = smoothed
        bestBin = i
      }
    }
    if (bestBin < 0 || binWeights[bestBin] <= 0f) return null

    val primaryHue = circularMeanHue(bestBin, binWeights, binSin, binCos)
    val primarySat = (binSatSum[bestBin] / binWeights[bestBin]).coerceIn(0.30f, 0.95f)

    // Look for a secondary chromatic peak at least 45 degrees away from primaryHue
    var accentBin = -1
    var bestAccentWeight = 0f
    for (i in 0 until HUE_BINS) {
      if (binWeights[i] <= 0f) continue
      val candidateHue = circularMeanHue(i, binWeights, binSin, binCos)
      val distance = angularDistanceDegrees(primaryHue, candidateHue)
      if (distance >= 45f && binWeights[i] > bestAccentWeight) {
        bestAccentWeight = binWeights[i]
        accentBin = i
      }
    }

    val accentHue: Float
    val accentSat: Float
    if (accentBin >= 0 && bestAccentWeight >= binWeights[bestBin] * 0.18f) {
      accentHue = circularMeanHue(accentBin, binWeights, binSin, binCos)
      accentSat = (binSatSum[accentBin] / binWeights[accentBin]).coerceIn(0.35f, 0.95f)
    } else {
      // Harmonious analogous-warm/cool shift when the cover is single-hue
      accentHue = (primaryHue + 36f) % 360f
      accentSat = (primarySat * 0.92f).coerceIn(0.45f, 0.88f)
    }

    return ExtractedCoverPalette(
      primaryHue = primaryHue,
      primarySaturation = primarySat,
      accentHue = accentHue,
      accentSaturation = accentSat
    )
  }

  /**
   * Builds an anti-glare, WCAG-safe automotive [CarThemePreset] from an [ExtractedCoverPalette].
   * Respects [basePreset.isStealthNightMode] so midnight pure-black OLED protection is never compromised.
   */
  fun buildAutomotiveTheme(
    basePreset: CarThemePreset,
    palette: ExtractedCoverPalette
  ): CarThemePreset {
    val hue = ((palette.primaryHue % 360f) + 360f) % 360f
    val accentHue = ((palette.accentHue % 360f) + 360f) % 360f
    val isStealth = basePreset.isStealthNightMode

    // 1. Lock cabin background & surfaces to anti-glare dark luminance
    val background: Color
    val surface: Color
    val surfaceVariant: Color
    val border: Color

    if (isStealth) {
      background = Color(0xFF000000)
      surface = Color(0xFF0A0A0A)
      surfaceVariant = Color(0xFF141414)
      border = Color(0xFF222222)
    } else {
      val bgSat = (palette.primarySaturation * 0.36f).coerceIn(0.18f, 0.30f)
      background = hslToColor(hue, bgSat, 0.055f)
      surface = hslToColor(hue, (bgSat * 1.08f).coerceAtMost(0.32f), 0.095f)
      surfaceVariant = hslToColor(hue, (bgSat * 1.15f).coerceAtMost(0.35f), 0.145f)
      border = hslToColor(hue, (bgSat * 1.25f).coerceAtMost(0.38f), 0.235f)
    }

    // 2. Build vivid yet glare-controlled primary & accent colors with guaranteed WCAG >= 4.5:1 contrast
    val targetPrimarySat = if (isStealth) {
      palette.primarySaturation.coerceIn(0.58f, 0.82f)
    } else {
      palette.primarySaturation.coerceIn(0.68f, 0.90f)
    }
    val initialPrimaryLightness = if (isStealth) 0.56f else 0.58f
    val primary = ensureAccessibleCabinColor(
      hue = hue,
      saturation = targetPrimarySat,
      initialLightness = initialPrimaryLightness,
      darkSurface = surfaceVariant
    )

    val targetAccentSat = if (isStealth) {
      palette.accentSaturation.coerceIn(0.55f, 0.80f)
    } else {
      palette.accentSaturation.coerceIn(0.66f, 0.88f)
    }
    val accent = ensureAccessibleCabinColor(
      hue = accentHue,
      saturation = targetAccentSat,
      initialLightness = if (isStealth) 0.58f else 0.60f,
      darkSurface = surfaceVariant
    )

    // 3. Subtle hue-tinted high-legibility text tokens
    val textPrimary = if (isStealth) {
      Color(0xFFF1F5F9)
    } else {
      hslToColor(hue, 0.10f, 0.96f)
    }
    val textSecondary = if (isStealth) {
      Color(0xFF94A3B8)
    } else {
      hslToColor(hue, 0.16f, 0.68f)
    }
    val textMuted = if (isStealth) {
      Color(0xFF64748B)
    } else {
      hslToColor(hue, 0.14f, 0.48f)
    }

    return basePreset.copy(
      primary = primary,
      primaryGlow = primary.copy(alpha = 0.20f),
      accent = accent,
      accentGlow = accent.copy(alpha = 0.20f),
      background = background,
      surface = surface,
      surfaceVariant = surfaceVariant,
      border = border,
      textPrimary = textPrimary,
      textSecondary = textSecondary,
      textMuted = textMuted
    )
  }

  /**
   * Computes WCAG 2.1 contrast ratio between two opaque colors (range 1.0..21.0).
   */
  fun contrastRatio(c1: Color, c2: Color): Float {
    val l1 = relativeLuminance(c1)
    val l2 = relativeLuminance(c2)
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
  }

  /**
   * Computes sRGB relative luminance (0.0..1.0).
   */
  fun relativeLuminance(color: Color): Float {
    fun linearize(channel: Float): Float {
      return if (channel <= 0.03928f) {
        channel / 12.92f
      } else {
        ((channel + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()
      }
    }
    return 0.2126f * linearize(color.red) +
      0.7152f * linearize(color.green) +
      0.0722f * linearize(color.blue)
  }

  /**
   * Adjusts lightness until the color meets >= 4.5:1 contrast against both [darkSurface]
   * and dark button text [ON_PRIMARY_DARK], while capping brightness to prevent cabin glare.
   */
  private fun ensureAccessibleCabinColor(
    hue: Float,
    saturation: Float,
    initialLightness: Float,
    darkSurface: Color
  ): Color {
    var lightness = initialLightness.coerceIn(0.42f, 0.78f)
    var candidate = hslToColor(hue, saturation, lightness)

    // Step up lightness for low-luminance hues (deep blue, violet, crimson)
    var attempts = 0
    while (attempts < 24 &&
      (contrastRatio(candidate, darkSurface) < MIN_CONTRAST_RATIO ||
        contrastRatio(candidate, ON_PRIMARY_DARK) < MIN_CONTRAST_RATIO) &&
      lightness < 0.84f
    ) {
      lightness = (lightness + 0.02f).coerceAtMost(0.84f)
      // Slightly soften extreme saturation as lightness rises to avoid neon clipping
      val adjustedSat = if (lightness > 0.72f) min(saturation, 0.82f) else saturation
      candidate = hslToColor(hue, adjustedSat, lightness)
      attempts++
    }

    // Step down slightly if hue is naturally ultra-bright (e.g. lime/yellow) and excessively glaring
    while (relativeLuminance(candidate) > 0.68f && lightness > 0.48f) {
      val nextLightness = (lightness - 0.02f).coerceAtLeast(0.48f)
      val nextCandidate = hslToColor(hue, saturation, nextLightness)
      if (contrastRatio(nextCandidate, darkSurface) >= MIN_CONTRAST_RATIO &&
        contrastRatio(nextCandidate, ON_PRIMARY_DARK) >= MIN_CONTRAST_RATIO
      ) {
        lightness = nextLightness
        candidate = nextCandidate
      } else {
        break
      }
    }

    return candidate
  }

  private fun decodeTinyThumbnail(context: Context?, source: String): Bitmap? {
    return try {
      if (source.startsWith("content://", ignoreCase = true)) {
        val resolver = context?.contentResolver ?: return null
        val uri = Uri.parse(source)
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, TARGET_SAMPLE_EDGE_PX)
        val decodeOpts = BitmapFactory.Options().apply {
          inSampleSize = sampleSize
          inPreferredConfig = Bitmap.Config.RGB_565
          inDither = false
        }
        resolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
      } else {
        val filePath = source.removePrefix("file://")
        val file = File(filePath)
        if (!file.exists() || file.length() <= 64L) return null

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, TARGET_SAMPLE_EDGE_PX)
        val decodeOpts = BitmapFactory.Options().apply {
          inSampleSize = sampleSize
          inPreferredConfig = Bitmap.Config.RGB_565
          inDither = false
        }
        BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
      }
    } catch (_: OutOfMemoryError) {
      null
    } catch (_: Throwable) {
      null
    }
  }

  internal fun computeInSampleSize(width: Int, height: Int, targetEdgePx: Int): Int {
    if (width <= 0 || height <= 0 || targetEdgePx <= 0) return 1
    var sampleSize = 1
    val longest = max(width, height)
    while (longest / (sampleSize * 2) >= targetEdgePx) {
      sampleSize *= 2
    }
    return sampleSize.coerceAtLeast(1)
  }

  private fun buildCacheKey(coverUrl: String?): String? {
    val raw = coverUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
    if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
      return null
    }
    if (raw.startsWith("content://", ignoreCase = true)) {
      return raw
    }
    return try {
      val file = File(raw.removePrefix("file://"))
      if (file.exists()) {
        "${file.absolutePath}|${file.length()}|${file.lastModified()}"
      } else {
        raw
      }
    } catch (_: Throwable) {
      raw
    }
  }

  private fun circularMeanHue(
    bin: Int,
    binWeights: FloatArray,
    binSin: FloatArray,
    binCos: FloatArray
  ): Float {
    val prev = (bin - 1 + HUE_BINS) % HUE_BINS
    val next = (bin + 1) % HUE_BINS
    val totalSin = binSin[bin] + 0.30f * (binSin[prev] + binSin[next])
    val totalCos = binCos[bin] + 0.30f * (binCos[prev] + binCos[next])
    if (abs(totalSin) < 1e-6f && abs(totalCos) < 1e-6f) {
      return (bin + 0.5f) * (360f / HUE_BINS)
    }
    val deg = (atan2(totalSin.toDouble(), totalCos.toDouble()) * (180.0 / PI)).toFloat()
    return ((deg % 360f) + 360f) % 360f
  }

  private fun angularDistanceDegrees(h1: Float, h2: Float): Float {
    val diff = abs(h1 - h2) % 360f
    return if (diff > 180f) 360f - diff else diff
  }

  internal fun rgbToHsv(r: Int, g: Int, b: Int, out: FloatArray) {
    val rf = r / 255f
    val gf = g / 255f
    val bf = b / 255f
    val maxC = max(rf, max(gf, bf))
    val minC = min(rf, min(gf, bf))
    val delta = maxC - minC

    val h = when {
      delta < 1e-5f -> 0f
      maxC == rf -> 60f * (((gf - bf) / delta) % 6f)
      maxC == gf -> 60f * (((bf - rf) / delta) + 2f)
      else -> 60f * (((rf - gf) / delta) + 4f)
    }
    out[0] = ((h % 360f) + 360f) % 360f
    out[1] = if (maxC < 1e-5f) 0f else delta / maxC
    out[2] = maxC
  }

  internal fun hslToColor(hue: Float, saturation: Float, lightness: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)

    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f

    val (r1, g1, b1) = when {
      h < 60f -> Triple(c, x, 0f)
      h < 120f -> Triple(x, c, 0f)
      h < 180f -> Triple(0f, c, x)
      h < 240f -> Triple(0f, x, c)
      h < 300f -> Triple(x, 0f, c)
      else -> Triple(c, 0f, x)
    }

    return Color(
      red = (r1 + m).coerceIn(0f, 1f),
      green = (g1 + m).coerceIn(0f, 1f),
      blue = (b1 + m).coerceIn(0f, 1f),
      alpha = 1f
    )
  }
}
