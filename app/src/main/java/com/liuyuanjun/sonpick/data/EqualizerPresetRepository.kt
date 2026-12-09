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
 * - 内置 4 个车载调音预设（不可删除）
 * - 支持用户创建、编辑、删除自定义预设
 * - 预设持久化到 SharedPreferences
 * - 支持自定义频段参数调节
 */
object EqualizerPresetRepository {

  private const val PREFS_NAME = "car_eq_presets"
  private const val KEY_CUSTOM_PRESETS = "custom_presets"
  private const val KEY_SELECTED_PRESET_ID = "selected_preset_id"

  /**
   * 内置预设（不可删除）。
   */
  val builtInPresets = listOf(
    EqualizerPreset(
      id = "car_bass",
      name = "Car Dynamic Bass",
      description = "Boosts 40–80Hz sub-bass to overcome road noise and enrich door woofers",
      bassBoost = 0.85f,
      vocalClarity = 0.65f,
      surroundStage = 0.70f,
      bands = listOf(5.5f, 3.2f, 0.0f, 2.0f, 4.0f),
      nameRes = R.string.eq_preset_bass_name,
      shortNameRes = R.string.eq_preset_bass_short,
      descriptionRes = R.string.eq_preset_bass_desc
    ),
    EqualizerPreset(
      id = "clear_vocal",
      name = "Clear Vocal Cruise",
      description = "Highlights midrange vocals and detail while cutting cabin road rumble",
      bassBoost = 0.40f,
      vocalClarity = 0.90f,
      surroundStage = 0.55f,
      bands = listOf(1.0f, 2.5f, 4.5f, 3.0f, 1.5f),
      nameRes = R.string.eq_preset_vocal_name,
      shortNameRes = R.string.eq_preset_vocal_short,
      descriptionRes = R.string.eq_preset_vocal_desc
    ),
    EqualizerPreset(
      id = "theater_3d",
      name = "3D Cabin Theater",
      description = "Expands cabin soundstage width and focuses imaging above the dashboard",
      bassBoost = 0.60f,
      vocalClarity = 0.70f,
      surroundStage = 0.95f,
      bands = listOf(3.0f, 1.0f, 2.0f, 3.5f, 5.0f),
      nameRes = R.string.eq_preset_3d_name,
      shortNameRes = R.string.eq_preset_3d_short,
      descriptionRes = R.string.eq_preset_3d_desc
    ),
    EqualizerPreset(
      id = "audiophile_flat",
      name = "Audiophile Flat",
      description = "Zero-coloration flat response preserving 24-bit studio master dynamics",
      bassBoost = 0.0f,
      vocalClarity = 0.50f,
      surroundStage = 0.30f,
      bands = listOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f),
      nameRes = R.string.eq_preset_flat_name,
      shortNameRes = R.string.eq_preset_flat_short,
      descriptionRes = R.string.eq_preset_flat_desc
    )
  )

  /**
   * 兼容旧代码的 presets 属性，返回内置预设列表。
   */
  val presets: List<EqualizerPreset> get() = builtInPresets

  private var prefs: SharedPreferences? = null

  /**
   * 初始化持久化存储（需要 Context，在 Application 或 ViewModel 中调用）。
   */
  fun init(context: Context) {
    prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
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
   * 读取上次持久化的均衡器预设，未设置时返回默认预设。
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
    val json = prefs?.getString(KEY_CUSTOM_PRESETS, null) ?: return emptyList()
    return try {
      val array = JSONArray(json)
      (0 until array.length()).map { i ->
        val obj = array.getJSONObject(i)
        val bandsArray = obj.getJSONArray("bands")
        val bands = (0 until bandsArray.length()).map { bandsArray.getDouble(it).toFloat() }
        EqualizerPreset(
          id = obj.getString("id"),
          name = obj.getString("name"),
          description = obj.optString(
            "description",
            CarStrings.get(R.string.eq_custom_default_desc, "User custom preset")
          ),
          bassBoost = obj.getDouble("bassBoost").toFloat(),
          vocalClarity = obj.getDouble("vocalClarity").toFloat(),
          surroundStage = obj.getDouble("surroundStage").toFloat(),
          bands = bands
        )
      }
    } catch (_: Throwable) {
      emptyList()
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
