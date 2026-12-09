package com.liuyuanjun.sonpick.util

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.annotation.RequiresApi
import java.util.Locale

/**
 * In-app language preference for Sonpick (拾音).
 *
 * Designed for zero-overhead live switching from Android 5.0 (API 21) head units
 * up to modern Android 15/16 devices without restarting playback or recreating Activities.
 */
enum class AppLanguage(
  val storageKey: String,
  val locale: Locale?
) {
  SYSTEM("system", null),
  CHINESE("zh", Locale.SIMPLIFIED_CHINESE),
  ENGLISH("en", Locale.ENGLISH);

  companion object {
    fun fromStorageKey(raw: String?): AppLanguage {
      if (raw.isNullOrBlank()) return SYSTEM
      val normalized = raw.trim().lowercase(Locale.ROOT)
      return entries.firstOrNull {
        it.storageKey.equals(normalized, ignoreCase = true) ||
          it.name.equals(normalized, ignoreCase = true)
      } ?: when {
        normalized.startsWith("zh") -> CHINESE
        normalized.startsWith("en") -> ENGLISH
        else -> SYSTEM
      }
    }
  }
}

/**
 * Lightweight, minSdk 21-safe locale persistence & Context configuration factory.
 */
object AppLocaleManager {
  private const val PREFS_NAME = "sonpick_locale_prefs"
  private const val KEY_APP_LANGUAGE = "app_language"

  fun loadLanguage(context: Context?): AppLanguage {
    if (context == null) return AppLanguage.SYSTEM
    return try {
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      AppLanguage.fromStorageKey(prefs.getString(KEY_APP_LANGUAGE, AppLanguage.SYSTEM.storageKey))
    } catch (_: Throwable) {
      AppLanguage.SYSTEM
    }
  }

  fun saveLanguage(context: Context?, language: AppLanguage) {
    if (context == null) return
    try {
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_APP_LANGUAGE, language.storageKey)
        .apply()
    } catch (_: Throwable) {
    }
  }

  /**
   * Returns a lightweight ContextWrapper targeting [language]'s Resources while
   * preserving the full [base] ContextWrapper chain (so Activity, Window, Theme,
   * ActivityResultRegistryOwner, and OnBackPressedDispatcherOwner lookups keep working).
   * Returns [base] untouched when [AppLanguage.SYSTEM] is selected.
   *
   * Safe on Android 5.0 / 5.1.1 (API 21–22) with API 24+ [LocaleList] isolated behind [@RequiresApi].
   */
  fun createLocalizedContext(base: Context, language: AppLanguage): Context {
    val targetLocale = language.locale ?: return base
    return try {
      val config = Configuration(base.resources.configuration)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        applyLocaleApi24(config, targetLocale)
      } else {
        @Suppress("DEPRECATION")
        config.setLocale(targetLocale)
      }
      val configContext = base.createConfigurationContext(config)
      LocalizedResourcesContextWrapper(base, configContext.resources)
    } catch (_: Throwable) {
      base
    }
  }

  @RequiresApi(Build.VERSION_CODES.N)
  private fun applyLocaleApi24(config: Configuration, locale: Locale) {
    config.setLocale(locale)
    config.setLocales(LocaleList(locale))
  }

  private class LocalizedResourcesContextWrapper(
    base: Context,
    private val localizedResources: Resources
  ) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
    override fun getAssets(): AssetManager = localizedResources.assets
  }
}
