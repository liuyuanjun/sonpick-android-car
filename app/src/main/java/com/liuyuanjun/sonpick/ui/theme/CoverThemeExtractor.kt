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
 * Spatial multi-zone atmospheric backdrop colors extracted from an album cover
 * for the full-bleed "Cover Ambience" player skin (landscape diffusion + portrait feathering).
 */
data class CoverBackdropPalette(
  val leftColor: Color,
  val centerColor: Color,
  val rightColor: Color,
  val bottomColor: Color,
  val highlightColor: Color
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
  private data class BackdropCacheEntry(val backdrop: CoverBackdropPalette?)

  private val cacheLock = Any()
  private val paletteCache = object : LinkedHashMap<String, CacheEntry>(64, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry>?): Boolean {
      return size > MAX_CACHE_ENTRIES
    }
  }
  private val backdropCache = object : LinkedHashMap<String, BackdropCacheEntry>(64, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, BackdropCacheEntry>?): Boolean {
      return size > MAX_CACHE_ENTRIES
    }
  }

  private val resolvedKeyBySource = object : LinkedHashMap<String, String>(64, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean {
      return size > MAX_CACHE_ENTRIES * 2
    }
  }

  /**
   * Checks if a cover source already has a cached extraction result without touching disk.
   */
  fun getCachedPalette(coverUrl: String?): Pair<Boolean, ExtractedCoverPalette?> {
    val raw = normalizeLookupSource(coverUrl) ?: return false to null
    synchronized(cacheLock) {
      val key = resolveCachedLookupKeyLocked(raw)
      val entry = paletteCache[key] ?: return false to null
      return true to entry.palette
    }
  }

  /**
   * Checks if a cover source already has a cached spatial backdrop palette without touching disk.
   */
  fun getCachedBackdrop(coverUrl: String?): Pair<Boolean, CoverBackdropPalette?> {
    val raw = normalizeLookupSource(coverUrl) ?: return false to null
    synchronized(cacheLock) {
      val key = resolveCachedLookupKeyLocked(raw)
      val entry = backdropCache[key] ?: return false to null
      return true to entry.backdrop
    }
  }

  /**
   * Clears the in-memory palette and backdrop caches (e.g., when cover cache is cleared or in tests).
   */
  fun clearCache() {
    synchronized(cacheLock) {
      paletteCache.clear()
      backdropCache.clear()
      resolvedKeyBySource.clear()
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
      recordSourceKeyLocked(raw, cacheKey)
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
      recordSourceKeyLocked(raw, cacheKey)
      paletteCache[cacheKey] = CacheEntry(palette)
    }
    return palette
  }

  /**
   * Decodes a tiny downsampled RGB_565 thumbnail from a local cover path or `content://` URI
   * and extracts its spatial multi-zone atmospheric backdrop palette (left/center/right/bottom + highlight).
   *
   * Designed for 0-fps playback overhead on API 21+ head units (~1–4 ms one-shot cost per track).
   */
  fun extractBackdropFromCoverSource(context: Context?, coverUrl: String?): CoverBackdropPalette? {
    val raw = coverUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
    if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
      return null
    }

    val cacheKey = buildCacheKey(raw) ?: return null
    synchronized(cacheLock) {
      recordSourceKeyLocked(raw, cacheKey)
      backdropCache[cacheKey]?.let { return it.backdrop }
    }

    val bitmap = decodeTinyThumbnail(context, raw)
    var extractedGlobalPalette: ExtractedCoverPalette? = null
    val backdrop = if (bitmap != null) {
      try {
        val (sampledPixels, cols, rows) = sampleGridPixelsFromBitmap(bitmap)
        if (sampledPixels != null) {
          extractedGlobalPalette = extractPaletteFromPixels(sampledPixels)
          extractBackdropFromPixelsInternal(
            argbPixels = sampledPixels,
            width = cols,
            height = rows,
            precomputedPalette = extractedGlobalPalette
          )
        } else {
          null
        }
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
      recordSourceKeyLocked(raw, cacheKey)
      backdropCache[cacheKey] = BackdropCacheEntry(backdrop)
      if (!paletteCache.containsKey(cacheKey)) {
        paletteCache[cacheKey] = CacheEntry(extractedGlobalPalette)
      }
    }
    return backdrop
  }

  /**
   * Extracts a spatial multi-zone [CoverBackdropPalette] from a small Android [Bitmap].
   */
  fun extractBackdropFromBitmap(bitmap: Bitmap): CoverBackdropPalette? {
    val (sampledPixels, cols, rows) = sampleGridPixelsFromBitmap(bitmap)
    if (sampledPixels == null) return null
    return extractBackdropFromPixels(
      argbPixels = sampledPixels,
      width = cols,
      height = rows
    )
  }

  private fun sampleGridPixelsFromBitmap(bitmap: Bitmap): Triple<IntArray?, Int, Int> {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return Triple(null, 0, 0)

    val allPixels = IntArray(w * h)
    bitmap.getPixels(allPixels, 0, w, 0, 0, w, h)

    if (w <= MAX_GRID_SAMPLES_PER_AXIS && h <= MAX_GRID_SAMPLES_PER_AXIS) {
      return Triple(allPixels, w, h)
    }

    val stepX = max(1, w / MAX_GRID_SAMPLES_PER_AXIS)
    val stepY = max(1, h / MAX_GRID_SAMPLES_PER_AXIS)
    val cols = (w + stepX - 1) / stepX
    val rows = (h + stepY - 1) / stepY
    val sampled = IntArray(cols * rows)

    var idx = 0
    var y = 0
    while (y < h && idx < sampled.size) {
      val rowOffset = y * w
      var x = 0
      while (x < w && idx < sampled.size) {
        sampled[idx++] = allPixels[rowOffset + x]
        x += stepX
      }
      y += stepY
    }

    val trimmed = if (idx == sampled.size) sampled else sampled.copyOf(idx)
    return Triple(trimmed, cols, rows)
  }

  /**
   * Pure-Kotlin spatial zone sampler over an ARGB grid.
   * Samples left, center, right, and lower-edge regions to create a velvety diffused atmosphere
   * matching the album art's natural color flow while enforcing legibility for white lyrics & controls.
   */
  fun extractBackdropFromPixels(
    argbPixels: IntArray,
    width: Int,
    height: Int
  ): CoverBackdropPalette? {
    if (argbPixels.isEmpty() || width <= 0 || height <= 0) return null
    return extractBackdropFromPixelsInternal(
      argbPixels = argbPixels,
      width = width,
      height = height,
      precomputedPalette = extractPaletteFromPixels(argbPixels)
    )
  }

  private fun extractBackdropFromPixelsInternal(
    argbPixels: IntArray,
    width: Int,
    height: Int,
    precomputedPalette: ExtractedCoverPalette?
  ): CoverBackdropPalette? {
    if (argbPixels.isEmpty() || width <= 0 || height <= 0) return null

    val globalPalette = precomputedPalette
    val hsv = FloatArray(3)

    // Accumulators: 0=left, 1=center, 2=right, 3=bottom, 4=all
    val rSum = FloatArray(5)
    val gSum = FloatArray(5)
    val bSum = FloatArray(5)
    val wSum = FloatArray(5)

    val maxCount = min(argbPixels.size, width * height)
    for (i in 0 until maxCount) {
      val pixel = argbPixels[i]
      val r = (pixel ushr 16) and 0xFF
      val g = (pixel ushr 8) and 0xFF
      val b = pixel and 0xFF
      rgbToHsv(r, g, b, hsv)

      val sat = hsv[1]
      val value = hsv[2]
      // Gently emphasize chromatic mid-tones while still capturing moody/pastel tones
      val pixelWeight = 0.25f + sat * 1.15f + (if (value in 0.16f..0.88f) 0.35f else 0.10f)

      val col = i % width
      val row = i / width
      val normX = (col + 0.5f) / width.toFloat()
      val normY = (row + 0.5f) / height.toFloat()

      val zone = when {
        normX < 0.34f -> 0
        normX > 0.66f -> 2
        else -> 1
      }
      rSum[zone] += r * pixelWeight
      gSum[zone] += g * pixelWeight
      bSum[zone] += b * pixelWeight
      wSum[zone] += pixelWeight

      if (normY >= 0.62f) {
        rSum[3] += r * pixelWeight
        gSum[3] += g * pixelWeight
        bSum[3] += b * pixelWeight
        wSum[3] += pixelWeight
      }

      rSum[4] += r * pixelWeight
      gSum[4] += g * pixelWeight
      bSum[4] += b * pixelWeight
      wSum[4] += pixelWeight
    }

    if (wSum[4] <= 0f) return null

    fun averageZoneColor(zoneIdx: Int, fallbackHue: Float?, fallbackSat: Float): Color {
      val weight = wSum[zoneIdx]
      val srcIdx = if (weight > 0.01f) zoneIdx else 4
      val w = wSum[srcIdx].coerceAtLeast(1f)
      val avgR = (rSum[srcIdx] / w).coerceIn(0f, 255f)
      val avgG = (gSum[srcIdx] / w).coerceIn(0f, 255f)
      val avgB = (bSum[srcIdx] / w).coerceIn(0f, 255f)
      return clampToAtmosphericBackdrop(
        r = avgR.toInt(),
        g = avgG.toInt(),
        b = avgB.toInt(),
        fallbackHue = fallbackHue,
        fallbackSat = fallbackSat
      )
    }

    // If the entire cover is near-monochrome, return a refined charcoal-slate backdrop
    val primaryHue = globalPalette?.primaryHue
    val accentHue = globalPalette?.accentHue ?: primaryHue?.let { (it + 34f) % 360f }

    val leftRaw = averageZoneColor(0, primaryHue, globalPalette?.primarySaturation ?: 0.14f)
    val centerRaw = averageZoneColor(1, accentHue ?: primaryHue, globalPalette?.accentSaturation ?: 0.16f)
    val rightRaw = averageZoneColor(2, primaryHue?.let { (it + 22f) % 360f }, globalPalette?.primarySaturation ?: 0.14f)
    val bottomRaw = averageZoneColor(3, primaryHue, globalPalette?.primarySaturation ?: 0.16f)

    // Ensure gentle depth variation across the horizontal canvas when the cover is single-hue
    val leftColor = leftRaw
    val centerColor = if (globalPalette != null) {
      blendColors(centerRaw, hslToColor(globalPalette.accentHue, (globalPalette.accentSaturation * 0.55f).coerceIn(0.24f, 0.48f), 0.34f), 0.28f)
    } else {
      centerRaw
    }
    val rightColor = if (globalPalette != null) {
      blendColors(rightRaw, hslToColor(globalPalette.primaryHue, (globalPalette.primarySaturation * 0.50f).coerceIn(0.22f, 0.44f), 0.26f), 0.25f)
    } else {
      rightRaw
    }
    val bottomColor = bottomRaw

    // Highlight accent for active lyrics & progress bar: bright, legible warm/chromatic tone
    val highlightHue = globalPalette?.accentHue ?: globalPalette?.primaryHue ?: 38f
    val highlightSat = (globalPalette?.accentSaturation ?: 0.72f).coerceIn(0.65f, 0.92f)
    val highlightColor = ensureReadableHighlightOverBackdrop(
      hue = highlightHue,
      saturation = highlightSat,
      backdropRef = centerColor
    )

    return CoverBackdropPalette(
      leftColor = leftColor,
      centerColor = centerColor,
      rightColor = rightColor,
      bottomColor = bottomColor,
      highlightColor = highlightColor
    )
  }

  /**
   * Applies strict anti-glare luminance suppression when Stealth Night Mode is engaged,
   * preserving gentle cover tinting without blinding the driver at night.
   */
  fun applyNightOptics(
    backdrop: CoverBackdropPalette,
    isStealthNightMode: Boolean
  ): CoverBackdropPalette {
    if (!isStealthNightMode) return backdrop
    return CoverBackdropPalette(
      leftColor = darkenForStealthNight(backdrop.leftColor, targetLightness = 0.065f),
      centerColor = darkenForStealthNight(backdrop.centerColor, targetLightness = 0.095f),
      rightColor = darkenForStealthNight(backdrop.rightColor, targetLightness = 0.060f),
      bottomColor = darkenForStealthNight(backdrop.bottomColor, targetLightness = 0.075f),
      highlightColor = backdrop.highlightColor
    )
  }

  /**
   * Smoothly interpolates two [CoverBackdropPalette] instances during interactive cover swipes.
   */
  fun lerpBackdrop(
    start: CoverBackdropPalette,
    end: CoverBackdropPalette,
    fraction: Float
  ): CoverBackdropPalette {
    val t = fraction.coerceIn(0f, 1f)
    if (t <= 0f) return start
    if (t >= 1f) return end
    return CoverBackdropPalette(
      leftColor = blendColors(start.leftColor, end.leftColor, t),
      centerColor = blendColors(start.centerColor, end.centerColor, t),
      rightColor = blendColors(start.rightColor, end.rightColor, t),
      bottomColor = blendColors(start.bottomColor, end.bottomColor, t),
      highlightColor = blendColors(start.highlightColor, end.highlightColor, t)
    )
  }

  /**
   * Graceful atmospheric fallback when a track has no embedded/cached cover artwork.
   * Avoids harsh default blue placeholders by using a refined low-saturation charcoal backdrop.
   */
  fun buildFallbackBackdrop(
    theme: CarThemePreset,
    gradientStart: Long = 0L,
    gradientEnd: Long = 0L
  ): CoverBackdropPalette {
    val isGenericPlaceholderBlue = gradientStart == 0L ||
      gradientStart == 0xFF0D324DL ||
      gradientStart == 0xFF142C44L ||
      gradientStart == 0xFF0F172AL

    val rawBackdrop = if (isGenericPlaceholderBlue) {
      CoverBackdropPalette(
        leftColor = Color(0xFF181C24),
        centerColor = Color(0xFF232833),
        rightColor = Color(0xFF151921),
        bottomColor = Color(0xFF1B2029),
        highlightColor = theme.primary
      )
    } else {
      val startColor = Color(gradientStart)
      val endColor = if (gradientEnd != 0L) Color(gradientEnd) else theme.accent
      CoverBackdropPalette(
        leftColor = clampColorToBackdrop(startColor, targetLightness = 0.24f, maxSat = 0.42f),
        centerColor = clampColorToBackdrop(blendColors(startColor, endColor, 0.55f), targetLightness = 0.30f, maxSat = 0.46f),
        rightColor = clampColorToBackdrop(endColor, targetLightness = 0.22f, maxSat = 0.40f),
        bottomColor = clampColorToBackdrop(blendColors(startColor, endColor, 0.35f), targetLightness = 0.26f, maxSat = 0.42f),
        highlightColor = theme.primary
      )
    }
    return applyNightOptics(rawBackdrop, theme.isStealthNightMode)
  }

  /**
   * Extracts a dominant hue palette from a small Android [Bitmap].
   */
  fun extractPaletteFromBitmap(bitmap: Bitmap): ExtractedCoverPalette? {
    val (sampled, _, _) = sampleGridPixelsFromBitmap(bitmap)
    if (sampled == null) return null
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

  private fun normalizeLookupSource(coverUrl: String?): String? {
    val raw = coverUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
    if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
      return null
    }
    return raw
  }

  private fun recordSourceKeyLocked(raw: String, cacheKey: String) {
    resolvedKeyBySource[raw] = cacheKey
    if (!raw.startsWith("content://", ignoreCase = true)) {
      val filePath = raw.removePrefix("file://")
      resolvedKeyBySource[filePath] = cacheKey
    }
  }

  private fun resolveCachedLookupKeyLocked(raw: String): String {
    resolvedKeyBySource[raw]?.let { return it }
    if (!raw.startsWith("content://", ignoreCase = true)) {
      resolvedKeyBySource[raw.removePrefix("file://")]?.let { return it }
    }
    return raw
  }

  private fun buildCacheKey(coverUrl: String?): String? {
    val raw = normalizeLookupSource(coverUrl) ?: return null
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

  private fun rgbToHsl(r: Int, g: Int, b: Int, out: FloatArray) {
    val rf = (r / 255f).coerceIn(0f, 1f)
    val gf = (g / 255f).coerceIn(0f, 1f)
    val bf = (b / 255f).coerceIn(0f, 1f)
    val maxC = max(rf, max(gf, bf))
    val minC = min(rf, min(gf, bf))
    val delta = maxC - minC
    val l = (maxC + minC) / 2f

    val s = if (delta < 1e-5f) {
      0f
    } else {
      delta / (1f - abs(2f * l - 1f)).coerceAtLeast(1e-5f)
    }
    val h = when {
      delta < 1e-5f -> 0f
      maxC == rf -> 60f * (((gf - bf) / delta) % 6f)
      maxC == gf -> 60f * (((bf - rf) / delta) + 2f)
      else -> 60f * (((rf - gf) / delta) + 4f)
    }
    out[0] = ((h % 360f) + 360f) % 360f
    out[1] = s.coerceIn(0f, 1f)
    out[2] = l.coerceIn(0f, 1f)
  }

  private fun clampToAtmosphericBackdrop(
    r: Int,
    g: Int,
    b: Int,
    fallbackHue: Float?,
    fallbackSat: Float
  ): Color {
    val hsl = FloatArray(3)
    rgbToHsl(r, g, b, hsl)
    val rawSat = hsl[1]
    val useHue = if (rawSat < 0.08f && fallbackHue != null) fallbackHue else hsl[0]
    val targetSat = if (rawSat < 0.08f) {
      if (fallbackHue != null) (fallbackSat * 0.35f).coerceIn(0.14f, 0.28f) else 0.08f
    } else {
      (rawSat * 0.72f).coerceIn(0.22f, 0.50f)
    }
    // Keep luminance in velvety mid-dark atmospheric band so white lyrics always exceed WCAG 4.5:1
    val targetLightness = (0.20f + hsl[2] * 0.22f).coerceIn(0.22f, 0.36f)
    return hslToColor(useHue, targetSat, targetLightness)
  }

  private fun clampColorToBackdrop(color: Color, targetLightness: Float, maxSat: Float): Color {
    val hsl = FloatArray(3)
    rgbToHsl(
      (color.red * 255f).toInt(),
      (color.green * 255f).toInt(),
      (color.blue * 255f).toInt(),
      hsl
    )
    val sat = (hsl[1] * 0.65f).coerceIn(0.12f, maxSat)
    return hslToColor(hsl[0], sat, targetLightness.coerceIn(0.18f, 0.36f))
  }

  private fun darkenForStealthNight(color: Color, targetLightness: Float): Color {
    val hsl = FloatArray(3)
    rgbToHsl(
      (color.red * 255f).toInt(),
      (color.green * 255f).toInt(),
      (color.blue * 255f).toInt(),
      hsl
    )
    val mutedSat = (hsl[1] * 0.60f).coerceIn(0.06f, 0.30f)
    return hslToColor(hsl[0], mutedSat, targetLightness.coerceIn(0.04f, 0.11f))
  }

  private fun ensureReadableHighlightOverBackdrop(
    hue: Float,
    saturation: Float,
    backdropRef: Color
  ): Color {
    var lightness = 0.68f
    var candidate = hslToColor(hue, saturation, lightness)
    var attempts = 0
    while (attempts < 16 && contrastRatio(candidate, backdropRef) < MIN_CONTRAST_RATIO && lightness < 0.90f) {
      lightness = (lightness + 0.02f).coerceAtMost(0.90f)
      candidate = hslToColor(hue, saturation.coerceAtMost(0.88f), lightness)
      attempts++
    }
    return candidate
  }

  private fun blendColors(c1: Color, c2: Color, ratio: Float): Color {
    val t = ratio.coerceIn(0f, 1f)
    val inv = 1f - t
    return Color(
      red = (c1.red * inv + c2.red * t).coerceIn(0f, 1f),
      green = (c1.green * inv + c2.green * t).coerceIn(0f, 1f),
      blue = (c1.blue * inv + c2.blue * t).coerceIn(0f, 1f),
      alpha = 1f
    )
  }
}
