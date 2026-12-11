package com.liuyuanjun.sonpick.data

import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.EqualizerPreset
import com.liuyuanjun.sonpick.model.WebDavConfig
import com.liuyuanjun.sonpick.util.CarStrings
import org.json.JSONArray
import org.json.JSONObject

data class CustomPlaylistBackup(
  val id: String,
  val name: String,
  val createdAt: Long,
  val trackIds: List<String>
)

data class CarAppBackupPayload(
  val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
  val exportedAt: Long = System.currentTimeMillis(),
  val webDavConfigs: List<WebDavConfig> = emptyList(),
  val favoriteTrackIds: List<String> = emptyList(),
  val customPlaylists: List<CustomPlaylistBackup> = emptyList(),
  val selectedEqPresetId: String? = null,
  val customEqPresets: List<EqualizerPreset> = emptyList(),
  val themePresetId: String? = null,
  val isStealthNightMode: Boolean = false,
  val isAutoCoverThemeEnabled: Boolean = false,
  val isAutoNightModeEnabled: Boolean = false,
  val isLitePerformanceMode: Boolean? = null,
  val isAutoResumeOnStartEnabled: Boolean = true,
  val isKeepScreenOnEnabled: Boolean = true,
  val isAutoHideControlsBarEnabled: Boolean = false,
  val isAudioFadeEnabled: Boolean = true,
  val isReplayGainEnabled: Boolean = true,
  val isEqEnabled: Boolean = true,
  val isAntiClippingEnabled: Boolean = true,
  val stereoBalance: Float = 0f,
  val galaSensitivityName: String = "OFF",
  val lyricFontSizeName: String = "MEDIUM",
  val appLanguageName: String = "SYSTEM",
  val playerSkinName: String? = null
) {
  companion object {
    const val CURRENT_SCHEMA_VERSION = 1
  }
}

/**
 * Pure JSON serializer/deserializer for local or USB configuration & library backup/restore.
 * Uses Android's built-in org.json so zero external libraries are required and API 21+ works identically.
 */
object CarBackupManager {

  fun encodeToJson(payload: CarAppBackupPayload): String {
    val root = JSONObject()
    root.put("app", "Sonpick")
    root.put("schemaVersion", payload.schemaVersion)
    root.put("exportedAt", payload.exportedAt)

    val serversArr = JSONArray()
    payload.webDavConfigs.forEach { cfg ->
      serversArr.put(
        JSONObject().apply {
          put("id", cfg.id)
          put("name", cfg.name)
          put("url", cfg.url)
          put("username", cfg.username)
          put("password", cfg.password)
          put("isAutoConnect", cfg.isAutoConnect)
          put("prefetchBufferSeconds", cfg.prefetchBufferSeconds)
          put("isDefault", cfg.isDefault)
        }
      )
    }
    root.put("webDavConfigs", serversArr)

    val favArr = JSONArray()
    payload.favoriteTrackIds.distinct().forEach { favArr.put(it) }
    root.put("favoriteTrackIds", favArr)

    val playlistsArr = JSONArray()
    payload.customPlaylists.forEach { pl ->
      val tracksArr = JSONArray()
      pl.trackIds.distinct().forEach { tracksArr.put(it) }
      playlistsArr.put(
        JSONObject().apply {
          put("id", pl.id)
          put("name", pl.name)
          put("createdAt", pl.createdAt)
          put("trackIds", tracksArr)
        }
      )
    }
    root.put("customPlaylists", playlistsArr)

    val eqObj = JSONObject().apply {
      if (!payload.selectedEqPresetId.isNullOrBlank()) {
        put("selectedPresetId", payload.selectedEqPresetId)
      }
      val customArr = JSONArray()
      payload.customEqPresets.forEach { eq ->
        val bandsArr = JSONArray()
        eq.bands.forEach { bandsArr.put(it.toDouble()) }
        customArr.put(
          JSONObject().apply {
            put("id", eq.id)
            put("name", eq.name)
            put("description", eq.description)
            put("bassBoost", eq.bassBoost.toDouble())
            put("vocalClarity", eq.vocalClarity.toDouble())
            put("surroundStage", eq.surroundStage.toDouble())
            put("loudnessBoost", eq.loudnessBoost.toDouble())
            put("bands", bandsArr)
          }
        )
      }
      put("customPresets", customArr)
    }
    root.put("equalizer", eqObj)

    val prefsObj = JSONObject().apply {
      if (!payload.themePresetId.isNullOrBlank()) put("themePresetId", payload.themePresetId)
      put("isStealthNightMode", payload.isStealthNightMode)
      put("isAutoCoverThemeEnabled", payload.isAutoCoverThemeEnabled)
      put("isAutoNightModeEnabled", payload.isAutoNightModeEnabled)
      payload.isLitePerformanceMode?.let { put("isLitePerformanceMode", it) }
      put("isAutoResumeOnStartEnabled", payload.isAutoResumeOnStartEnabled)
      put("isKeepScreenOnEnabled", payload.isKeepScreenOnEnabled)
      put("isAutoHideControlsBarEnabled", payload.isAutoHideControlsBarEnabled)
      put("isAudioFadeEnabled", payload.isAudioFadeEnabled)
      put("isReplayGainEnabled", payload.isReplayGainEnabled)
      put("isEqEnabled", payload.isEqEnabled)
      put("isAntiClippingEnabled", payload.isAntiClippingEnabled)
      put("stereoBalance", payload.stereoBalance.toDouble())
      put("galaSensitivityName", payload.galaSensitivityName)
      put("lyricFontSizeName", payload.lyricFontSizeName)
      put("appLanguageName", payload.appLanguageName)
      if (!payload.playerSkinName.isNullOrBlank()) put("playerSkinName", payload.playerSkinName)
    }
    root.put("preferences", prefsObj)

    return root.toString(2)
  }

  fun decodeFromJson(rawJson: String): Result<CarAppBackupPayload> {
    return runCatching {
      val trimmed = rawJson.trim()
      require(trimmed.startsWith("{")) {
        CarStrings.get(R.string.vm_backup_invalid_format, "Invalid backup file format")
      }
      val root = JSONObject(trimmed)

      val servers = mutableListOf<WebDavConfig>()
      val serversArr = root.optJSONArray("webDavConfigs")
      if (serversArr != null) {
        for (i in 0 until serversArr.length()) {
          val obj = serversArr.optJSONObject(i) ?: continue
          val url = obj.optString("url").trim()
          if (url.isBlank()) continue
          servers.add(
            WebDavConfig(
              id = obj.optString("id").ifBlank { "server_restored_$i" },
              name = obj.optString("name").ifBlank {
                CarStrings.get(R.string.private_cloud_default_name, "Private Cloud")
              },
              url = url,
              username = obj.optString("username"),
              password = obj.optString("password"),
              isAutoConnect = obj.optBoolean("isAutoConnect", true),
              prefetchBufferSeconds = obj.optInt("prefetchBufferSeconds", 15).coerceIn(5, 60),
              isDefault = obj.optBoolean("isDefault", i == 0)
            )
          )
        }
      }

      val favs = mutableListOf<String>()
      val favArr = root.optJSONArray("favoriteTrackIds")
      if (favArr != null) {
        for (i in 0 until favArr.length()) {
          val id = favArr.optString(i).trim()
          if (id.isNotBlank()) favs.add(id)
        }
      }

      val playlists = mutableListOf<CustomPlaylistBackup>()
      val playlistsArr = root.optJSONArray("customPlaylists")
      if (playlistsArr != null) {
        for (i in 0 until playlistsArr.length()) {
          val obj = playlistsArr.optJSONObject(i) ?: continue
          val name = obj.optString("name").trim()
          if (name.isBlank()) continue
          val ids = mutableListOf<String>()
          val tArr = obj.optJSONArray("trackIds")
          if (tArr != null) {
            for (j in 0 until tArr.length()) {
              val tid = tArr.optString(j).trim()
              if (tid.isNotBlank()) ids.add(tid)
            }
          }
          playlists.add(
            CustomPlaylistBackup(
              id = obj.optString("id").ifBlank { "pl_restored_$i" },
              name = name,
              createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
              trackIds = ids
            )
          )
        }
      }

      val eqObj = root.optJSONObject("equalizer")
      val selectedEqId = eqObj?.optString("selectedPresetId")?.takeIf { it.isNotBlank() }
      val customEqs = mutableListOf<EqualizerPreset>()
      val customEqArr = eqObj?.optJSONArray("customPresets")
      if (customEqArr != null) {
        for (i in 0 until customEqArr.length()) {
          val obj = customEqArr.optJSONObject(i) ?: continue
          val id = obj.optString("id").trim()
          if (id.isBlank()) continue
          val bandsArr = obj.optJSONArray("bands")
          val bands = if (bandsArr != null && bandsArr.length() > 0) {
            List(5) { idx ->
              if (idx < bandsArr.length()) bandsArr.optDouble(idx, 0.0).toFloat().coerceIn(-12f, 12f) else 0f
            }
          } else {
            listOf(0f, 0f, 0f, 0f, 0f)
          }
          customEqs.add(
            EqualizerPreset(
              id = id,
              name = obj.optString("name").ifBlank {
                CarStrings.get(R.string.eq_custom_default_name, "Custom EQ")
              },
              description = obj.optString(
                "description",
                CarStrings.get(R.string.eq_custom_default_desc, "User custom preset")
              ),
              bassBoost = obj.optDouble("bassBoost", 0.0).toFloat().coerceIn(0f, 1f),
              vocalClarity = obj.optDouble("vocalClarity", 0.5).toFloat().coerceIn(0f, 1f),
              surroundStage = obj.optDouble("surroundStage", 0.0).toFloat().coerceIn(0f, 1f),
              loudnessBoost = obj.optDouble("loudnessBoost", 0.0).toFloat().coerceIn(0f, 1f),
              bands = bands
            )
          )
        }
      }

      val prefsObj = root.optJSONObject("preferences")
      CarAppBackupPayload(
        schemaVersion = root.optInt("schemaVersion", 1),
        exportedAt = root.optLong("exportedAt", 0L),
        webDavConfigs = servers,
        favoriteTrackIds = favs.distinct(),
        customPlaylists = playlists,
        selectedEqPresetId = selectedEqId,
        customEqPresets = customEqs,
        themePresetId = prefsObj?.optString("themePresetId")?.takeIf { it.isNotBlank() },
        isStealthNightMode = prefsObj?.optBoolean("isStealthNightMode", false) ?: false,
        isAutoCoverThemeEnabled = prefsObj?.optBoolean("isAutoCoverThemeEnabled", false) ?: false,
        isAutoNightModeEnabled = prefsObj?.optBoolean("isAutoNightModeEnabled", false) ?: false,
        isLitePerformanceMode = if (prefsObj != null && prefsObj.has("isLitePerformanceMode")) {
          prefsObj.optBoolean("isLitePerformanceMode")
        } else {
          null
        },
        isAutoResumeOnStartEnabled = prefsObj?.optBoolean("isAutoResumeOnStartEnabled", true) ?: true,
        isKeepScreenOnEnabled = prefsObj?.optBoolean("isKeepScreenOnEnabled", true) ?: true,
        isAutoHideControlsBarEnabled = prefsObj?.optBoolean("isAutoHideControlsBarEnabled", false) ?: false,
        isAudioFadeEnabled = prefsObj?.optBoolean("isAudioFadeEnabled", true) ?: true,
        isReplayGainEnabled = prefsObj?.optBoolean("isReplayGainEnabled", true) ?: true,
        isEqEnabled = prefsObj?.optBoolean("isEqEnabled", true) ?: true,
        isAntiClippingEnabled = prefsObj?.optBoolean("isAntiClippingEnabled", true) ?: true,
        stereoBalance = prefsObj?.optDouble("stereoBalance", 0.0)?.toFloat()?.coerceIn(-1f, 1f) ?: 0f,
        galaSensitivityName = prefsObj?.optString("galaSensitivityName", "OFF") ?: "OFF",
        lyricFontSizeName = prefsObj?.optString("lyricFontSizeName", "MEDIUM") ?: "MEDIUM",
        appLanguageName = prefsObj?.optString("appLanguageName", "SYSTEM") ?: "SYSTEM",
        playerSkinName = prefsObj?.optString("playerSkinName")?.takeIf { it.isNotBlank() }
      )
    }
  }
}
