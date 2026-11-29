package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.data.WebDavConfigRepository
import com.example.webdav.WebDavEngine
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
      // Initialize TLS 1.2 compatibility layer for Android 4.4+
      WebDavEngine.enableLegacyTls12()
    } catch (_: Throwable) {
    }
  }

  override fun newImageLoader(): ImageLoader {
    val authClient = OkHttpClient.Builder()
      .apply { com.example.webdav.TrustAllCertsHelper.run { trustSelfSignedCertificates() } }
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
        val matchedConfig = repo?.getAllConfigs()?.firstOrNull { cfg ->
          val base = cfg.url.trim().trimEnd('/')
          base.isNotEmpty() && reqUrl.startsWith(base, ignoreCase = true)
        } ?: repo?.getActiveConfig()?.takeIf { cfg ->
          val host = cfg.url.substringAfter("://").substringBefore("/")
          host.isNotEmpty() && original.url.host.equals(host.substringBefore(":"), ignoreCase = true)
        }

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
      .crossfade(true)
      .build()
  }

  companion object {
    @Volatile
    private var fallbackContext: android.content.Context? = null

    lateinit var instance: CarApplication
      private set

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
