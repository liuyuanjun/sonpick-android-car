package com.liuyuanjun.sonpick.data

import android.content.Context
import android.content.SharedPreferences
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.WebDavConfig
import com.liuyuanjun.sonpick.util.CarStrings
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persistent repository for WebDAV server configurations.
 * Saves credentials, server URLs, test statistics, and automotive streaming parameters
 * using Android SharedPreferences with instant persistence across reboots.
 */
class WebDavConfigRepository(context: Context) {

  private val appContext: Context = context.applicationContext ?: context
  private val prefs: SharedPreferences =
    appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val cipher: CredentialCipher = CredentialCipher(appContext)

  private val cacheLock = Any()
  @Volatile
  private var cachedRawJson: String? = null
  @Volatile
  private var cachedConfigs: List<WebDavConfig>? = null

  init {
    // Purge any legacy placeholder mock servers ("家用群晖", "Alist") from prior versions
    purgeMockDefaultServers()
    // Transparently migrate any legacy plaintext passwords to AES-256-GCM encrypted form
    migrateLegacyPlaintextPasswordsIfNeeded()
  }

  private fun migrateLegacyPlaintextPasswordsIfNeeded() {
    val rawJson = prefs.getString(KEY_SERVERS_JSON, null) ?: return
    try {
      val jsonArray = JSONArray(rawJson)
      var needsMigration = false
      for (i in 0 until jsonArray.length()) {
        val obj = jsonArray.getJSONObject(i)
        val rawPass = obj.optString("password", "")
        if (rawPass.isNotEmpty() && !cipher.isEncryptedValue(rawPass)) {
          needsMigration = true
          break
        }
      }
      if (needsMigration) {
        val configs = getAllConfigs()
        persistConfigs(configs)
      }
    } catch (_: Throwable) {}
  }

  fun purgeMockDefaultServers() {
    val existing = getAllConfigs()
    val purged = existing.filterNot {
      it.id == "server_synology_default" || it.id == "server_alist_default" ||
        it.id == "server_1" || it.id == "server_2" ||
        it.name.contains("家用群晖") || it.name.contains("Alist 云盘音乐库")
    }
    if (purged.size != existing.size) {
      persistConfigs(purged)
    }
  }

  fun clearAllConfigs() {
    synchronized(cacheLock) {
      cachedRawJson = null
      cachedConfigs = emptyList()
      prefs.edit().remove(KEY_SERVERS_JSON).remove(KEY_ACTIVE_CONFIG_ID).apply()
    }
  }

  fun getAllConfigs(): List<WebDavConfig> {
    val jsonStr = prefs.getString(KEY_SERVERS_JSON, null)
    if (jsonStr == null) {
      synchronized(cacheLock) {
        cachedRawJson = null
        cachedConfigs = emptyList()
      }
      return emptyList()
    }
    // Fast path: return cached decrypted list when raw JSON has not changed
    if (jsonStr == cachedRawJson) {
      cachedConfigs?.let { return it }
    }
    synchronized(cacheLock) {
      if (jsonStr == cachedRawJson) {
        cachedConfigs?.let { return it }
      }
      val list = mutableListOf<WebDavConfig>()
      try {
        val jsonArray = JSONArray(jsonStr)
        for (i in 0 until jsonArray.length()) {
          val obj = jsonArray.getJSONObject(i)
          list.add(fromJsonObject(obj))
        }
      } catch (e: Exception) {
        e.printStackTrace()
      }
      val immutable = list.toList()
      cachedRawJson = jsonStr
      cachedConfigs = immutable
      return immutable
    }
  }

  fun getConfigById(id: String): WebDavConfig? {
    return getAllConfigs().find { it.id == id }
  }

  fun getActiveConfig(): WebDavConfig? {
    val activeId = prefs.getString(KEY_ACTIVE_CONFIG_ID, null)
    val configs = getAllConfigs()
    if (activeId != null) {
      val found = configs.find { it.id == activeId }
      if (found != null) return found
    }
    return configs.firstOrNull { it.isDefault } ?: configs.firstOrNull()
  }

  /**
   * Finds the best matching WebDAV server config for a given remote URL.
   * Prefers longest base URL prefix match, then same-host match, then active config fallback.
   */
  fun findBestConfigForUrl(targetUrl: String, fallbackToActive: Boolean = false): WebDavConfig? {
    if (targetUrl.isBlank()) return if (fallbackToActive) getActiveConfig() else null
    val configs = getAllConfigs()
    if (configs.isEmpty()) return null

    val prefixMatch = configs
      .filter { cfg ->
        val base = cfg.url.trim().trimEnd('/')
        base.isNotEmpty() && targetUrl.startsWith(base, ignoreCase = true)
      }
      .maxByOrNull { it.url.trim().trimEnd('/').length }
    if (prefixMatch != null) return prefixMatch

    val targetHost = extractHost(targetUrl)
    if (targetHost.isNotEmpty()) {
      val active = getActiveConfig()
      if (active != null && extractHost(active.url).equals(targetHost, ignoreCase = true)) {
        return active
      }
      val hostMatch = configs.firstOrNull { extractHost(it.url).equals(targetHost, ignoreCase = true) }
      if (hostMatch != null) return hostMatch
    }
    return if (fallbackToActive) getActiveConfig() else null
  }

  private fun extractHost(url: String): String {
    return url.substringAfter("://", "").substringBefore("/").substringBefore(":").trim()
  }

  fun setActiveConfig(id: String) {
    synchronized(cacheLock) {
      val configs = getAllConfigs().map {
        it.copy(isDefault = (it.id == id))
      }
      val serialized = serializeList(configs)
      cachedRawJson = serialized
      cachedConfigs = configs
      prefs.edit()
        .putString(KEY_ACTIVE_CONFIG_ID, id)
        .putString(KEY_SERVERS_JSON, serialized)
        .apply()
    }
  }

  fun saveConfig(config: WebDavConfig) {
    synchronized(cacheLock) {
      val current = getAllConfigs().toMutableList()
      val existingIndex = current.indexOfFirst { it.id == config.id }
      if (existingIndex >= 0) {
        current[existingIndex] = config
      } else {
        current.add(0, config)
      }

      // If marked default or only item, ensure activeConfigId points to it
      val shouldBeActive = config.isDefault || current.size == 1
      val updated = if (config.isDefault) {
        current.map { if (it.id == config.id) it.copy(isDefault = true) else it.copy(isDefault = false) }
      } else {
        current.toList()
      }

      val serialized = serializeList(updated)
      cachedRawJson = serialized
      cachedConfigs = updated

      val editor = prefs.edit()
        .putString(KEY_SERVERS_JSON, serialized)

      if (shouldBeActive) {
        editor.putString(KEY_ACTIVE_CONFIG_ID, config.id)
      }
      editor.apply()
    }
  }

  fun deleteConfig(id: String) {
    synchronized(cacheLock) {
      val current = getAllConfigs().filterNot { it.id == id }
      val activeId = prefs.getString(KEY_ACTIVE_CONFIG_ID, null)
      val serialized = serializeList(current)
      cachedRawJson = serialized
      cachedConfigs = current
      val editor = prefs.edit().putString(KEY_SERVERS_JSON, serialized)
      if (activeId == id) {
        val nextActive = current.firstOrNull()?.id
        editor.putString(KEY_ACTIVE_CONFIG_ID, nextActive)
      }
      editor.apply()
    }
  }

  fun updateTestResult(id: String, latencyMs: Int, status: String, success: Boolean) {
    synchronized(cacheLock) {
      val current = getAllConfigs().map {
        if (it.id == id) {
          it.copy(
            lastTestedLatencyMs = latencyMs,
            lastTestedStatus = status,
            lastTestedSuccess = success,
            lastConnectedTime = if (success) System.currentTimeMillis() else it.lastConnectedTime
          )
        } else {
          it
        }
      }
      persistConfigs(current)
    }
  }

  private fun persistConfigs(configs: List<WebDavConfig>) {
    synchronized(cacheLock) {
      val serialized = serializeList(configs)
      cachedRawJson = serialized
      cachedConfigs = configs
      prefs.edit().putString(KEY_SERVERS_JSON, serialized).apply()
    }
  }

  private fun serializeList(list: List<WebDavConfig>): String {
    val jsonArray = JSONArray()
    for (item in list) {
      jsonArray.put(toJsonObject(item))
    }
    return jsonArray.toString()
  }

  private fun toJsonObject(item: WebDavConfig): JSONObject {
    val obj = JSONObject()
    obj.put("id", item.id)
    obj.put("name", item.name)
    obj.put("url", item.url)
    obj.put("username", item.username)
    obj.put("password", cipher.encrypt(item.password))
    obj.put("isAutoConnect", item.isAutoConnect)
    obj.put("prefetchBufferSeconds", item.prefetchBufferSeconds)
    obj.put("lastTestedLatencyMs", item.lastTestedLatencyMs)
    obj.put("lastTestedStatus", item.lastTestedStatus)
    obj.put("lastTestedSuccess", item.lastTestedSuccess)
    obj.put("lastConnectedTime", item.lastConnectedTime)
    obj.put("isDefault", item.isDefault)
    return obj
  }

  private fun fromJsonObject(obj: JSONObject): WebDavConfig {
    val rawPassword = obj.optString("password", "")
    return WebDavConfig(
      id = obj.optString("id", "server_${System.currentTimeMillis()}"),
      name = obj.optString("name", CarStrings.get(R.string.webdav_default_server_name, "WebDAV Music Server", appContext)),
      url = obj.optString("url", "https://"),
      username = obj.optString("username", ""),
      password = cipher.decrypt(rawPassword),
      isAutoConnect = obj.optBoolean("isAutoConnect", true),
      prefetchBufferSeconds = obj.optInt("prefetchBufferSeconds", 15),
      lastTestedLatencyMs = obj.optInt("lastTestedLatencyMs", -1),
      lastTestedStatus = obj.optString("lastTestedStatus", CarStrings.get(R.string.webdav_not_tested, "Not Tested", appContext)),
      lastTestedSuccess = obj.optBoolean("lastTestedSuccess", false),
      lastConnectedTime = obj.optLong("lastConnectedTime", 0L),
      isDefault = obj.optBoolean("isDefault", false)
    )
  }



  companion object {
    private const val PREFS_NAME = "car_webdav_configuration_store"
    private const val KEY_SERVERS_JSON = "saved_webdav_servers_json"
    private const val KEY_ACTIVE_CONFIG_ID = "active_webdav_config_id"

    @Volatile
    private var instance: WebDavConfigRepository? = null

    fun getInstance(context: Context): WebDavConfigRepository {
      return instance ?: synchronized(this) {
        instance ?: WebDavConfigRepository(context.applicationContext).also { instance = it }
      }
    }
  }
}
