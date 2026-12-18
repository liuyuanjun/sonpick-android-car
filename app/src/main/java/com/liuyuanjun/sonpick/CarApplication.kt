package com.liuyuanjun.sonpick

import android.app.Application
import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.liuyuanjun.sonpick.data.WebDavConfigRepository
import com.liuyuanjun.sonpick.engine.CarDeviceProfile
import com.liuyuanjun.sonpick.ui.theme.CoverThemeExtractor
import com.liuyuanjun.sonpick.webdav.WebDavEngine
import okhttp3.Credentials
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class CarApplication : Application(), ImageLoaderFactory {

  override fun attachBaseContext(base: android.content.Context?) {
    super.attachBaseContext(base)
    instance = this
    if (base != null) {
      fallbackContext = base
    }
  }

  override fun onCreate() {
    super.onCreate()
    instance = this
    fallbackContext = applicationContext
    try {
      com.liuyuanjun.sonpick.util.CarStrings.setLanguage(
        com.liuyuanjun.sonpick.util.AppLocaleManager.loadLanguage(this)
      )
    } catch (_: Throwable) {
    }
    try {
      // Initialize TLS 1.2 compatibility layer for legacy Android head units
      WebDavEngine.enableLegacyTls12()
    } catch (_: Throwable) {
    }
  }

  override fun newImageLoader(): ImageLoader {
    val deviceProfile = CarDeviceProfile.detect(this)
    val isLegacy = deviceProfile.isLegacyRecommended

    val authClient = sharedHttpClient.newBuilder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .addInterceptor { chain ->
        val original = chain.request()
        val reqUrl = original.url.toString()
        val repo = try {
          WebDavConfigRepository.getInstance(this)
        } catch (_: Throwable) {
          null
        }
        val matchedConfig = repo?.findBestConfigForUrl(reqUrl)

        val request = if (matchedConfig != null && (matchedConfig.username.isNotBlank() || matchedConfig.password.isNotBlank())) {
          val creds = Credentials.basic(matchedConfig.username.trim(), matchedConfig.password, Charsets.UTF_8)
          original.newBuilder()
            .header("Authorization", creds)
            .build()
        } else {
          original
        }
        chain.proceed(request)
      }
      .build()

    return ImageLoader.Builder(this)
      .okHttpClient(authClient)
      .bitmapConfig(if (isLegacy) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
      .allowHardware(!isLegacy)
      .crossfade(!isLegacy)
      .memoryCache {
        MemoryCache.Builder(this)
          .maxSizePercent(if (isLegacy) 0.12 else 0.20)
          .build()
      }
      .diskCache {
        DiskCache.Builder()
          .directory(cacheDir.resolve("coil_image_cache"))
          .maxSizeBytes(if (isLegacy) 48L * 1024L * 1024L else 128L * 1024L * 1024L)
          .build()
      }
      .build()
  }

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
      level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
    ) {
      releaseTransientUiCaches()
    }
  }

  override fun onLowMemory() {
    super.onLowMemory()
    releaseTransientUiCaches()
  }

  private fun releaseTransientUiCaches() {
    try {
      CoverThemeExtractor.clearCache()
    } catch (_: Throwable) {
    }
    try {
      Coil.imageLoader(this).memoryCache?.clear()
    } catch (_: Throwable) {
    }
    try {
      com.liuyuanjun.sonpick.engine.LocalWebDavStreamProxy.trimMemoryCaches()
    } catch (_: Throwable) {
    }
  }

  companion object {
    @Volatile
    private var fallbackContext: android.content.Context? = null

    lateinit var instance: CarApplication
      private set

    /**
     * Shared base OkHttpClient with a single ConnectionPool & Dispatcher reused across
     * Coil, WebDAV directory browsing, connectivity probing, lyrics, and offline caching.
     */
    val sharedHttpClient: OkHttpClient by lazy {
      OkHttpClient.Builder()
        .apply { com.liuyuanjun.sonpick.webdav.TrustAllCertsHelper.run { trustSelfSignedCertificates() } }
        .connectionPool(okhttp3.ConnectionPool(8, 5, TimeUnit.MINUTES))
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()
    }

    val safeContext: android.content.Context?
      get() = if (::instance.isInitialized) instance else fallbackContext

    fun ensureInitialized(context: android.content.Context) {
      val appCtx = context.applicationContext
      if (appCtx is CarApplication && !::instance.isInitialized) {
        instance = appCtx
      }
      if (fallbackContext == null) {
        fallbackContext = appCtx ?: context
      }
    }
  }
}
