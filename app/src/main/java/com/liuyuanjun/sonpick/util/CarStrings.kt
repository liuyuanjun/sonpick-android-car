package com.liuyuanjun.sonpick.util

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import com.liuyuanjun.sonpick.CarApplication
import java.util.Locale

/**
 * Lightweight, minSdk 21-safe localization helper for non-Composable code
 * (ViewModels, Services, Engines, Scanners, Models, and Repositories).
 *
 * Resolves Android string resources dynamically from the active [AppLanguage]
 * (or system locale when set to [AppLanguage.SYSTEM]) via [CarApplication.safeContext]
 * or an explicitly supplied [Context], and falls back gracefully to [fallback]
 * during pure JVM unit tests where no Android Context is attached.
 */
object CarStrings {

  @Volatile
  private var activeLanguage: AppLanguage = AppLanguage.SYSTEM

  @Volatile
  private var cachedBaseContextHash: Int = 0

  @Volatile
  private var cachedLocalizedLanguage: AppLanguage = AppLanguage.SYSTEM

  @Volatile
  private var cachedLocalizedContext: Context? = null

  fun getLanguage(): AppLanguage = activeLanguage

  fun setLanguage(language: AppLanguage) {
    activeLanguage = language
    cachedLocalizedContext = null
  }

  private fun resolveContext(explicitContext: Context?): Context? {
    val base = explicitContext ?: CarApplication.safeContext ?: return null
    val lang = activeLanguage
    if (lang == AppLanguage.SYSTEM) return base

    val baseHash = System.identityHashCode(base)
    val cached = cachedLocalizedContext
    if (cached != null && cachedBaseContextHash == baseHash && cachedLocalizedLanguage == lang) {
      return cached
    }
    val localized = AppLocaleManager.createLocalizedContext(base, lang)
    cachedBaseContextHash = baseHash
    cachedLocalizedLanguage = lang
    cachedLocalizedContext = localized
    return localized
  }

  fun get(
    @StringRes resId: Int,
    fallback: String = "",
    context: Context? = null
  ): String {
    val ctx = resolveContext(context)
    if (ctx != null) {
      return try {
        ctx.getString(resId)
      } catch (_: Throwable) {
        fallback
      }
    }
    return fallback
  }

  fun format(
    @StringRes resId: Int,
    fallback: String,
    vararg args: Any,
    context: Context? = null
  ): String {
    val ctx = resolveContext(context)
    if (ctx != null) {
      return try {
        ctx.getString(resId, *args)
      } catch (_: Throwable) {
        formatFallback(fallback, *args)
      }
    }
    return formatFallback(fallback, *args)
  }

  fun isChineseLocale(context: Context? = null): Boolean {
    when (activeLanguage) {
      AppLanguage.CHINESE -> return true
      AppLanguage.ENGLISH -> return false
      AppLanguage.SYSTEM -> Unit
    }
    val ctx = context ?: CarApplication.safeContext
    val locale = try {
      val config = ctx?.resources?.configuration
      if (config != null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
          primaryLocaleApi24(config) ?: Locale.getDefault()
        } else {
          @Suppress("DEPRECATION")
          config.locale ?: Locale.getDefault()
        }
      } else {
        Locale.getDefault()
      }
    } catch (_: Throwable) {
      Locale.getDefault()
    }
    return locale.language.equals("zh", ignoreCase = true)
  }

  @RequiresApi(Build.VERSION_CODES.N)
  private fun primaryLocaleApi24(config: Configuration): Locale? {
    val locales = config.locales
    return if (!locales.isEmpty) locales[0] else null
  }

  private fun formatFallback(fallback: String, vararg args: Any): String {
    return if (args.isEmpty()) {
      fallback
    } else {
      try {
        String.format(Locale.US, fallback, *args)
      } catch (_: Throwable) {
        fallback
      }
    }
  }
}
