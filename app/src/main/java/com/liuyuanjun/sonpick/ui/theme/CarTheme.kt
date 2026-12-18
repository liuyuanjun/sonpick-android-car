package com.liuyuanjun.sonpick.ui.theme

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness2
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.util.CarStrings

/**
 * Professional Automotive Interior Theme Preset.
 * Designed according to automotive ergonomics, driver optical wave physics,
 * anti-glare requirements, and psychological scene moods.
 */
data class CarThemePreset(
  val id: String,
  val name: String,
  val englishName: String,
  val designerConcept: String,
  val scenarioTag: String,
  val bestScene: String,
  val icon: ImageVector,
  val primary: Color,
  val primaryGlow: Color,
  val accent: Color,
  val accentGlow: Color,
  val background: Color,
  val surface: Color,
  val surfaceVariant: Color,
  val border: Color,
  val textPrimary: Color = Color(0xFFF1F5F9),
  val textSecondary: Color = Color(0xFF94A3B8),
  val textMuted: Color = Color(0xFF64748B),
  val success: Color = Color(0xFF00E676),
  val warning: Color = Color(0xFFFFB300),
  val error: Color = Color(0xFFFF5252),
  val isStealthNightMode: Boolean = false,
  @StringRes val nameRes: Int? = null,
  @StringRes val designerConceptRes: Int? = null,
  @StringRes val scenarioTagRes: Int? = null,
  @StringRes val bestSceneRes: Int? = null
) {
  fun resolvedName(): String = nameRes?.let { CarStrings.get(it, name) } ?: name
  fun resolvedConcept(): String = designerConceptRes?.let { CarStrings.get(it, designerConcept) } ?: designerConcept
  fun resolvedScenarioTag(): String = scenarioTagRes?.let { CarStrings.get(it, scenarioTag) } ?: scenarioTag
  fun resolvedBestScene(): String = bestSceneRes?.let { CarStrings.get(it, bestScene) } ?: bestScene

  fun toColorScheme(): ColorScheme = darkColorScheme(
    primary = primary,
    onPrimary = Color(0xFF04141B),
    primaryContainer = surfaceVariant,
    onPrimaryContainer = primary,
    secondary = accent,
    onSecondary = Color(0xFF241500),
    secondaryContainer = surfaceVariant,
    onSecondaryContainer = accent,
    background = background,
    onBackground = textPrimary,
    surface = surface,
    onSurface = textPrimary,
    surfaceVariant = surfaceVariant,
    onSurfaceVariant = textSecondary,
    outline = border
  )
}

/**
 * Quick Accent Swatch for custom automotive ambient hue tuning.
 */
data class CarAccentColor(
  @StringRes val nameRes: Int,
  private val fallbackName: String,
  val color: Color,
  val glow: Color
) {
  val name: String
    get() = CarStrings.get(nameRes, fallbackName)
}

/**
 * Curated Automotive Palette Presets crafted by top automotive UX designers.
 */
object CarThemePresets {

  val CYBER_AURORA = CarThemePreset(
    id = "cyber_aurora",
    name = "Cyber Aurora",
    englishName = "Cyber Aurora",
    designerConcept = "490nm pure electric cyan with high legibility and crisp digital cockpit clarity all day.",
    scenarioTag = "All-Day Tech",
    bestScene = "Daily Commute • High Contrast • Modern",
    icon = Icons.Default.Speed,
    primary = Color(0xFF00E5FF),
    primaryGlow = Color(0x3300E5FF),
    accent = Color(0xFFFFB300),
    accentGlow = Color(0x33FFB300),
    background = Color(0xFF090C12),
    surface = Color(0xFF131722),
    surfaceVariant = Color(0xFF1B2232),
    border = Color(0xFF28344A),
    nameRes = R.string.theme_preset_cyber_name,
    designerConceptRes = R.string.theme_preset_cyber_concept,
    scenarioTagRes = R.string.theme_preset_cyber_tag,
    bestSceneRes = R.string.theme_preset_cyber_scene
  )

  val TRACK_RED = CarThemePreset(
    id = "track_red",
    name = "Track Spirit Red",
    englishName = "Track Spirit Red",
    designerConcept = "650nm motorsport crimson modeled after aviation night lighting to preserve dark adaptation with zero glare.",
    scenarioTag = "Night Track",
    bestScene = "Night Cruise • Sport Drive • Night Vision",
    icon = Icons.Default.LocalFireDepartment,
    primary = Color(0xFFFF2A4B),
    primaryGlow = Color(0x33FF2A4B),
    accent = Color(0xFFFF9800),
    accentGlow = Color(0x33FF9800),
    background = Color(0xFF0A0507),
    surface = Color(0xFF160B0E),
    surfaceVariant = Color(0xFF241217),
    border = Color(0xFF3F1920),
    textPrimary = Color(0xFFFFF0F2),
    textSecondary = Color(0xFFA88D92),
    nameRes = R.string.theme_preset_red_name,
    designerConceptRes = R.string.theme_preset_red_concept,
    scenarioTagRes = R.string.theme_preset_red_tag,
    bestSceneRes = R.string.theme_preset_red_scene
  )

  val LUXURY_AMBER = CarThemePreset(
    id = "luxury_amber",
    name = "Imperial Amber",
    englishName = "Imperial Amber",
    designerConcept = "585nm warm amber inspired by classic GT gauges and cognac leather, cutting through rain and fog.",
    scenarioTag = "Grand Tour",
    bestScene = "Rain & Fog • Long Highway • Warm Luxury",
    icon = Icons.Default.LightMode,
    primary = Color(0xFFFFB703),
    primaryGlow = Color(0x33FFB703),
    accent = Color(0xFFFB8500),
    accentGlow = Color(0x33FB8500),
    background = Color(0xFF0D0A06),
    surface = Color(0xFF1A140B),
    surfaceVariant = Color(0xFF271D10),
    border = Color(0xFF45341B),
    textPrimary = Color(0xFFFFF7ED),
    textSecondary = Color(0xFFB8A990),
    nameRes = R.string.theme_preset_amber_name,
    designerConceptRes = R.string.theme_preset_amber_concept,
    scenarioTagRes = R.string.theme_preset_amber_tag,
    bestSceneRes = R.string.theme_preset_amber_scene
  )

  val NORDIC_EMERALD = CarThemePreset(
    id = "nordic_emerald",
    name = "Nordic Emerald",
    englishName = "Nordic Emerald",
    designerConcept = "520nm cool forest emerald inspired by Scandinavian minimalism to ease eye strain in heavy traffic.",
    scenarioTag = "Calm Focus",
    bestScene = "Rush Hour • Eye Comfort • Relaxing",
    icon = Icons.Default.DirectionsCar,
    primary = Color(0xFF00E676),
    primaryGlow = Color(0x3300E676),
    accent = Color(0xFF69F0AE),
    accentGlow = Color(0x3369F0AE),
    background = Color(0xFF060D09),
    surface = Color(0xFF0D1C13),
    surfaceVariant = Color(0xFF142B1D),
    border = Color(0xFF1F4830),
    textPrimary = Color(0xFFEDFFF5),
    textSecondary = Color(0xFF8FAFA1),
    nameRes = R.string.theme_preset_emerald_name,
    designerConceptRes = R.string.theme_preset_emerald_concept,
    scenarioTagRes = R.string.theme_preset_emerald_tag,
    bestSceneRes = R.string.theme_preset_emerald_scene
  )

  val PACIFIC_DEEP_BLUE = CarThemePreset(
    id = "deep_blue",
    name = "Pacific Deep Blue",
    englishName = "Pacific Deep Blue",
    designerConcept = "Deep oceanic azure blended with coastal twilight for serene vocals and lossless acoustic sessions.",
    scenarioTag = "Coast Cruise",
    bestScene = "Evening Drive • Coastal Road • Serene",
    icon = Icons.Default.WaterDrop,
    primary = Color(0xFF38BDF8),
    primaryGlow = Color(0x3338BDF8),
    accent = Color(0xFF818CF8),
    accentGlow = Color(0x33818CF8),
    background = Color(0xFF070B14),
    surface = Color(0xFF0E1626),
    surfaceVariant = Color(0xFF16233B),
    border = Color(0xFF223659),
    textPrimary = Color(0xFFF0F6FF),
    textSecondary = Color(0xFF8EA5C6),
    nameRes = R.string.theme_preset_blue_name,
    designerConceptRes = R.string.theme_preset_blue_concept,
    scenarioTagRes = R.string.theme_preset_blue_tag,
    bestSceneRes = R.string.theme_preset_blue_scene
  )

  val MONOCHROME_TITANIUM = CarThemePreset(
    id = "monochrome_titanium",
    name = "Titanium Mono",
    englishName = "Titanium Mono",
    designerConcept = "Bauhaus industrial restraint with pure black surfaces and brushed titanium highlights for zero visual clutter.",
    scenarioTag = "Pure Focus",
    bestScene = "Executive • Minimal HUD • Zero Glare",
    icon = Icons.Default.Nightlight,
    primary = Color(0xFFE2E8F0),
    primaryGlow = Color(0x33E2E8F0),
    accent = Color(0xFF94A3B8),
    accentGlow = Color(0x3394A3B8),
    background = Color(0xFF050505),
    surface = Color(0xFF121212),
    surfaceVariant = Color(0xFF1E1E1E),
    border = Color(0xFF333333),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFA1A1AA),
    nameRes = R.string.theme_preset_mono_name,
    designerConceptRes = R.string.theme_preset_mono_concept,
    scenarioTagRes = R.string.theme_preset_mono_tag,
    bestSceneRes = R.string.theme_preset_mono_scene
  )

  val PHANTOM_VIOLET = CarThemePreset(
    id = "phantom_violet",
    name = "Phantom Violet",
    englishName = "Phantom Violet",
    designerConcept = "Synthwave neon violet and magenta highlights crafted for city night drives and electronic grooves.",
    scenarioTag = "Urban Neon",
    bestScene = "City Night • Electronic • Vibrant",
    icon = Icons.Default.Brightness2,
    primary = Color(0xFFC084FC),
    primaryGlow = Color(0x33C084FC),
    accent = Color(0xFFF472B6),
    accentGlow = Color(0x33F472B6),
    background = Color(0xFF0B0714),
    surface = Color(0xFF140D24),
    surfaceVariant = Color(0xFF22163C),
    border = Color(0xFF3B2564),
    textPrimary = Color(0xFFFDF4FF),
    textSecondary = Color(0xFFA995BD),
    nameRes = R.string.theme_preset_violet_name,
    designerConceptRes = R.string.theme_preset_violet_concept,
    scenarioTagRes = R.string.theme_preset_violet_tag,
    bestSceneRes = R.string.theme_preset_violet_scene
  )

  val presets = listOf(
    CYBER_AURORA,
    TRACK_RED,
    LUXURY_AMBER,
    NORDIC_EMERALD,
    PACIFIC_DEEP_BLUE,
    MONOCHROME_TITANIUM,
    PHANTOM_VIOLET
  )

  val defaultPreset = CYBER_AURORA

  val customAccents = listOf(
    CarAccentColor(R.string.accent_electric_cyan, "Cyan", Color(0xFF00E5FF), Color(0x3300E5FF)),
    CarAccentColor(R.string.accent_lemans_red, "Le Mans Red", Color(0xFFFF2A4B), Color(0x33FF2A4B)),
    CarAccentColor(R.string.accent_imperial_amber, "Amber", Color(0xFFFFB703), Color(0x33FFB703)),
    CarAccentColor(R.string.accent_emerald, "Emerald", Color(0xFF00E676), Color(0x3300E676)),
    CarAccentColor(R.string.accent_ocean_blue, "Ocean Blue", Color(0xFF38BDF8), Color(0x3338BDF8)),
    CarAccentColor(R.string.accent_neon_violet, "Violet", Color(0xFFC084FC), Color(0x33C084FC)),
    CarAccentColor(R.string.accent_lava_orange, "Lava Orange", Color(0xFFFF6D00), Color(0x33FF6D00)),
    CarAccentColor(R.string.accent_titanium_white, "Titanium", Color(0xFFE2E8F0), Color(0x33E2E8F0))
  )
}

val LocalCarTheme = compositionLocalOf { CarThemePresets.defaultPreset }

val LocalIsLitePerformanceMode = androidx.compose.runtime.staticCompositionLocalOf { false }

object CarTheme {
  val colors: CarThemePreset
    @Composable
    get() = LocalCarTheme.current
}

/**
 * Player stage visual skin decoupled from cockpit color presets and night-vision modes.
 */
enum class PlayerSkin(
  val storageKey: String,
  @StringRes val nameRes: Int,
  @StringRes val descRes: Int,
  private val fallbackName: String
) {
  CLASSIC_COCKPIT(
    storageKey = "classic_cockpit",
    nameRes = R.string.skin_classic_cockpit_name,
    descRes = R.string.skin_classic_cockpit_desc,
    fallbackName = "Classic Cockpit"
  ),
  COVER_FLOW(
    storageKey = "cover_flow",
    nameRes = R.string.skin_cover_flow_name,
    descRes = R.string.skin_cover_flow_desc,
    fallbackName = "Cover Ambience"
  );

  fun resolvedName(): String = CarStrings.get(nameRes, fallbackName)

  companion object {
    fun fromStorageKey(key: String?): PlayerSkin? {
      if (key.isNullOrBlank()) return null
      return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) || it.name.equals(key, ignoreCase = true) }
    }
  }
}

