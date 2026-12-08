package com.liuyuanjun.sonpick.ui.theme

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
  val isStealthNightMode: Boolean = false
) {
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
  val name: String,
  val color: Color,
  val glow: Color
)

/**
 * Curated Automotive Palette Presets crafted by top automotive UX designers.
 */
object CarThemePresets {

  val CYBER_AURORA = CarThemePreset(
    id = "cyber_aurora",
    name = "极光赛博青",
    englishName = "Cyber Aurora",
    designerConcept = "490nm 纯净电光青色。高透光率与超高对比度，为数字座舱带来深空科技感与通透呼吸感，全天候清晰易读。",
    scenarioTag = "全天候科技",
    bestScene = "日常通勤 • 强光穿透 • 科技动感",
    icon = Icons.Default.Speed,
    primary = Color(0xFF00E5FF),
    primaryGlow = Color(0x3300E5FF),
    accent = Color(0xFFFFB300),
    accentGlow = Color(0x33FFB300),
    background = Color(0xFF090C12),
    surface = Color(0xFF131722),
    surfaceVariant = Color(0xFF1B2232),
    border = Color(0xFF28344A)
  )

  val TRACK_RED = CarThemePreset(
    id = "track_red",
    name = "保时捷GT燃红",
    englishName = "Track Spirit Red",
    designerConcept = "650nm 经典竞技红。航空座舱与军规暗夜照明标准，不分解视网膜暗视紫红质，夜行零眩光，保持瞳孔暗适应，点燃专注驾驶激情。",
    scenarioTag = "暗夜极速",
    bestScene = "深夜巡航 • 赛道驾驶 • 保护暗适应",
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
    textSecondary = Color(0xFFA88D92)
  )

  val LUXURY_AMBER = CarThemePreset(
    id = "luxury_amber",
    name = "豪华暮色暖金",
    englishName = "Imperial Amber",
    designerConcept = "585nm 温润琥珀金。汲取经典GT豪华轿跑机械指针与干邑色真皮氛围，暖光穿透雨雾，极大缓解长途自驾的神经紧绷感。",
    scenarioTag = "长途巡航",
    bestScene = "雨雾天气 • 惬意长途 • 尊贵温润",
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
    textSecondary = Color(0xFFB8A990)
  )

  val NORDIC_EMERALD = CarThemePreset(
    id = "nordic_emerald",
    name = "极星森林翠绿",
    englishName = "Nordic Emerald",
    designerConcept = "520nm 冷调森林翠绿与英国赛车绿交融。源自北欧极简极星（Polestar）治愈美学，天然舒缓心率与神经亢奋，在高峰拥堵中抚平路怒。",
    scenarioTag = "治愈防疲劳",
    bestScene = "高峰拥堵 • 情绪抚平 • 舒缓心境",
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
    textSecondary = Color(0xFF8FAFA1)
  )

  val PACIFIC_DEEP_BLUE = CarThemePreset(
    id = "deep_blue",
    name = "太平洋蔚蓝",
    englishName = "Pacific Deep Blue",
    designerConcept = "深邃辽阔的大洋蔚蓝与加州1号公路暮光交织。如海浪般宁静包容，提供沉着冷静的座舱氛围，发烧人声与无损流行绝配。",
    scenarioTag = "海岸巡游",
    bestScene = "傍晚漫游 • 海滨公路兜风 • 沉着平静",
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
    textSecondary = Color(0xFF8EA5C6)
  )

  val MONOCHROME_TITANIUM = CarThemePreset(
    id = "monochrome_titanium",
    name = "纯粹钛金极简",
    englishName = "Titanium Mono",
    designerConcept = "德系包豪斯工业理性主义。极致纯黑深空搭配冷拉丝钛合金高光，彻底剥离一切浮躁杂色，零光污染，将注意力彻底归还给音乐声波与道路前方。",
    scenarioTag = "纯粹专注",
    bestScene = "商务出行 • 极简HUD • 零光污染",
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
    textSecondary = Color(0xFFA1A1AA)
  )

  val PHANTOM_VIOLET = CarThemePreset(
    id = "phantom_violet",
    name = "魅影霓虹紫",
    englishName = "Phantom Violet",
    designerConcept = "未来派赛博霓虹与电音合成波。独特的深紫与粉紫光晕，散发都市夜行与先锋前卫气息，节奏音乐与电子乐绝佳搭档。",
    scenarioTag = "潮流先锋",
    bestScene = "都市夜行 • 电子摇滚 • 律动派对",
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
    textSecondary = Color(0xFFA995BD)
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
    CarAccentColor("电光青", Color(0xFF00E5FF), Color(0x3300E5FF)),
    CarAccentColor("勒芒红", Color(0xFFFF2A4B), Color(0x33FF2A4B)),
    CarAccentColor("曜金琥珀", Color(0xFFFFB703), Color(0x33FFB703)),
    CarAccentColor("翡翠绿", Color(0xFF00E676), Color(0x3300E676)),
    CarAccentColor("海天蓝", Color(0xFF38BDF8), Color(0x3338BDF8)),
    CarAccentColor("霓虹紫", Color(0xFFC084FC), Color(0x33C084FC)),
    CarAccentColor("熔岩橙", Color(0xFFFF6D00), Color(0x33FF6D00)),
    CarAccentColor("钛金白", Color(0xFFE2E8F0), Color(0x33E2E8F0))
  )
}

val LocalCarTheme = compositionLocalOf { CarThemePresets.defaultPreset }

object CarTheme {
  val colors: CarThemePreset
    @Composable
    get() = LocalCarTheme.current
}
