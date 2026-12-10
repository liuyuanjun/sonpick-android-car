package com.liuyuanjun.sonpick.data

import android.content.Context
import android.content.SharedPreferences
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.EqualizerPreset
import com.liuyuanjun.sonpick.util.CarStrings
import org.json.JSONArray
import org.json.JSONObject

/**
 * 车载 DSP 均衡器预设管理器。
 *
 * 功能：
 * - 内置 8 套车载声学与音乐风格调音预设（不可删除），依据车厢声学特征优化（控制 230Hz 门板共振嗡鸣）
 * - 驱动真实 Android 硬件 AudioEffect：5段均衡器 + 低音增强 + 3D环绕(Virtualizer) + 响度增强(LoudnessEnhancer)
 * - 支持用户创建、编辑、删除命名自定义预设，并持久化至 SharedPreferences
 */
object EqualizerPresetRepository {

  private const val PREFS_NAME = "car_eq_presets"
  private const val KEY_CUSTOM_PRESETS = "custom_presets"
  private const val KEY_SELECTED_PRESET_ID = "selected_preset_id"

  /**
   * 内置 8 套车载声学预设（不可删除）。
   * 频段映射：60Hz (超低音) / 230Hz (中低音/门板共振区) / 910Hz (人声基频) / 3.6kHz (清晰度/齿音) / 14kHz (高频空气感)
   */
  val builtInPresets = listOf(
    EqualizerPreset(
      id = "audiophile_flat",
      name = "Audiophile Flat",
      description = "Zero-coloration flat response bypassing DSP coloration for studio master dynamics",
      bassBoost = 0.0f,
      vocalClarity = 0.50f,
      surroundStage = 0.0f,
      loudnessBoost = 0.0f,
      bands = listOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f),
      nameRes = R.string.eq_preset_flat_name,
      shortNameRes = R.string.eq_preset_flat_short,
      descriptionRes = R.string.eq_preset_flat_desc
    ),
    EqualizerPreset(
      id = "car_bass",
      name = "Car Dynamic Bass",
      description = "Tight 60Hz sub-bass punch with 230Hz cabin anti-boom cut for clean door woofers",
      bassBoost = 0.55f,
      vocalClarity = 0.60f,
      surroundStage = 0.20f,
      loudnessBoost = 0.15f,
      bands = listOf(4.5f, -1.0f, 0.5f, 1.5f, 2.5f),
      nameRes = R.string.eq_preset_bass_name,
      shortNameRes = R.string.eq_preset_bass_short,
      descriptionRes = R.string.eq_preset_bass_desc
    ),
    EqualizerPreset(
      id = "clear_vocal",
      name = "Clear Vocal Cruise",
      description = "Lifts midrange vocals onto the dashboard while trimming low-end road rumble",
      bassBoost = 0.15f,
      vocalClarity = 0.90f,
      surroundStage = 0.15f,
      loudnessBoost = 0.20f,
      bands = listOf(-1.0f, -0.5f, 3.5f, 3.0f, 1.0f),
      nameRes = R.string.eq_preset_vocal_name,
      shortNameRes = R.string.eq_preset_vocal_short,
      descriptionRes = R.string.eq_preset_vocal_desc
    ),
    EqualizerPreset(
      id = "theater_3d",
      name = "3D Cabin Theater",
      description = "Activates hardware Virtualizer widening and airy highs for an elevated soundstage",
      bassBoost = 0.35f,
      vocalClarity = 0.70f,
      surroundStage = 0.75f,
      loudnessBoost = 0.15f,
      bands = listOf(2.5f, -1.0f, 1.5f, 3.0f, 4.0f),
      nameRes = R.string.eq_preset_3d_name,
      shortNameRes = R.string.eq_preset_3d_short,
      descriptionRes = R.string.eq_preset_3d_desc
    ),
    EqualizerPreset(
      id = "highway_noise",
      name = "Highway Anti-Noise",
      description = "Tuned for 80–120 km/h tire & wind noise: cuts cabin boom and lifts clarity & loudness",
      bassBoost = 0.40f,
      vocalClarity = 0.85f,
      surroundStage = 0.25f,
      loudnessBoost = 0.45f,
      bands = listOf(3.5f, -2.0f, 2.5f, 3.5f, 2.0f),
      nameRes = R.string.eq_preset_highway_name,
      shortNameRes = R.string.eq_preset_highway_short,
      descriptionRes = R.string.eq_preset_highway_desc
    ),
    EqualizerPreset(
      id = "night_lounge",
      name = "Late-Night Lounge",
      description = "Warm low-volume loudness contour with softened highs for fatigue-free night driving",
      bassBoost = 0.25f,
      vocalClarity = 0.65f,
      surroundStage = 0.20f,
      loudnessBoost = 0.30f,
      bands = listOf(2.0f, 0.5f, -0.5f, -1.5f, -1.0f),
      nameRes = R.string.eq_preset_night_name,
      shortNameRes = R.string.eq_preset_night_short,
      descriptionRes = R.string.eq_preset_night_desc
    ),
    EqualizerPreset(
      id = "rock_live",
      name = "Rock / Live Stage",
      description = "Energetic kick-drum impact and crisp cymbal presence with wide live atmosphere",
      bassBoost = 0.50f,
      vocalClarity = 0.65f,
      surroundStage = 0.45f,
      loudnessBoost = 0.10f,
      bands = listOf(4.0f, 1.0f, -1.0f, 2.5f, 4.0f),
      nameRes = R.string.eq_preset_rock_name,
      shortNameRes = R.string.eq_preset_rock_short,
      descriptionRes = R.string.eq_preset_rock_desc
    ),
    EqualizerPreset(
      id = "classical_hall",
      name = "Classical Hall",
      description = "Natural orchestral warmth and sparkling concert-hall harmonics with spatial depth",
      bassBoost = 0.15f,
      vocalClarity = 0.60f,
      surroundStage = 0.60f,
      loudnessBoost = 0.0f,
      bands = listOf(1.5f, 0.5f, 0.0f, 2.0f, 3.5f),
      nameRes = R.string.eq_preset_classical_name,
      shortNameRes = R.string.eq_preset_classical_short,
      descriptionRes = R.string.eq_preset_classical_desc
    )
  )

  /**
   * 兼容旧代码的 presets 属性，返回内置预设列表。
   */
  val presets: List<EqualizerPreset> get() = builtInPresets

  private var prefs: SharedPreferences? = null
  private var inMemoryCustomPresets: List<EqualizerPreset> = emptyList()

  /**
   * 初始化持久化存储（需要 Context，在 Application 或 ViewModel 中调用）。
   */
  fun init(context: Context) {
    prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    inMemoryCustomPresets = readCustomPresetsFromPrefs()
  }

  /**
   * 获取所有预设（内置 + 用户自定义）。
   */
  fun getAllPresets(): List<EqualizerPreset> {
    return builtInPresets + getCustomPresets()
  }

  /**
   * 保存当前选中的均衡器预设 ID。
   */
  fun saveSelectedPresetId(presetId: String) {
    prefs?.edit()?.putString(KEY_SELECTED_PRESET_ID, presetId)?.apply()
  }

  /**
   * 读取上次持久化的均衡器预设，未设置时返回默认发烧原音预设。
   */
  fun getSelectedPreset(): EqualizerPreset {
    val savedId = prefs?.getString(KEY_SELECTED_PRESET_ID, null)
    val all = getAllPresets()
    if (!savedId.isNullOrBlank()) {
      all.find { it.id == savedId }?.let { return it }
    }
    return builtInPresets.first()
  }

  /**
   * 获取用户自定义预设列表。
   */
  fun getCustomPresets(): List<EqualizerPreset> {
    if (prefs == null) return inMemoryCustomPresets
    return readCustomPresetsFromPrefs()
  }

  private fun readCustomPresetsFromPrefs(): List<EqualizerPreset> {
    val json = prefs?.getString(KEY_CUSTOM_PRESETS, null) ?: return emptyList()
    return try {
      val array = JSONArray(json)
      (0 until array.length()).map { i ->
        val obj = array.getJSONObject(i)
        val bandsArray = obj.getJSONArray("bands")
        val bands = (0 until bandsArray.length()).map { bandsArray.getDouble(it).toFloat().coerceIn(-12f, 12f) }
        EqualizerPreset(
          id = obj.getString("id"),
          name = obj.getString("name"),
          description = obj.optString(
            "description",
            CarStrings.get(R.string.eq_custom_default_desc, "User custom preset")
          ),
          bassBoost = obj.optDouble("bassBoost", 0.0).toFloat().coerceIn(0f, 1f),
          vocalClarity = obj.optDouble("vocalClarity", 0.5).toFloat().coerceIn(0f, 1f),
          surroundStage = obj.optDouble("surroundStage", 0.0).toFloat().coerceIn(0f, 1f),
          loudnessBoost = obj.optDouble("loudnessBoost", 0.0).toFloat().coerceIn(0f, 1f),
          bands = if (bands.size >= 5) bands.take(5) else List(5) { idx -> bands.getOrElse(idx) { 0f } }
        )
      }
    } catch (_: Throwable) {
      inMemoryCustomPresets
    }
  }

  /**
   * 保存用户自定义预设（新增或更新）。
   */
  fun saveCustomPreset(preset: EqualizerPreset) {
    val current = getCustomPresets().toMutableList()
    val existingIdx = current.indexOfFirst { it.id == preset.id }
    if (existingIdx >= 0) {
      current[existingIdx] = preset
    } else {
      current.add(preset)
    }
    persistCustomPresets(current)
  }

  /**
   * 删除用户自定义预设（内置预设不可删除）。
   */
  fun deleteCustomPreset(id: String): Boolean {
    if (builtInPresets.any { it.id == id }) return false
    val current = getCustomPresets().toMutableList()
    val removed = current.removeAll { it.id == id }
    if (removed) persistCustomPresets(current)
    return removed
  }

  private fun persistCustomPresets(presets: List<EqualizerPreset>) {
    inMemoryCustomPresets = presets.toList()
    val targetPrefs = prefs ?: return
    try {
      val array = JSONArray()
      for (p in presets) {
        val obj = JSONObject().apply {
          put("id", p.id)
          put("name", p.name)
          put("description", p.description)
          put("bassBoost", p.bassBoost.toDouble())
          put("vocalClarity", p.vocalClarity.toDouble())
          put("surroundStage", p.surroundStage.toDouble())
          put("loudnessBoost", p.loudnessBoost.toDouble())
          val bandsArray = JSONArray()
          p.bands.forEach { bandsArray.put(it.toDouble()) }
          put("bands", bandsArray)
        }
        array.put(obj)
      }
      targetPrefs.edit().putString(KEY_CUSTOM_PRESETS, array.toString()).apply()
    } catch (_: Throwable) {}
  }
}
