package com.liuyuanjun.sonpick.webdav

import okhttp3.OkHttpClient
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * WebDAV 自签名 HTTPS 证书信任辅助工具。
 *
 * 针对车载访问家庭私有云 NAS（群晖、威联通、AList/OpenList 等）常见的自签名证书场景，
 * 提供统一的 OkHttpClient SSL 信任配置，避免因自签名证书导致的 SSLHandshakeException。
 */
object TrustAllCertsHelper {

  private val trustAllCerts: Array<TrustManager> = arrayOf(
    object : X509TrustManager {
      override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
      override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
      override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
    }
  )

  private val trustAllHostnameVerifier = HostnameVerifier { _, _ -> true }

  /**
   * 为 OkHttpClient.Builder 配置兼容自签名证书的 SSLSocketFactory 与 HostnameVerifier。
   */
  fun OkHttpClient.Builder.trustSelfSignedCertificates(): OkHttpClient.Builder {
    return try {
      val sslContext = SSLContext.getInstance("TLS")
      sslContext.init(null, trustAllCerts, SecureRandom())
      val trustManager = trustAllCerts[0] as X509TrustManager
      this.sslSocketFactory(sslContext.socketFactory, trustManager)
        .hostnameVerifier(trustAllHostnameVerifier)
    } catch (_: Throwable) {
      this
    }
  }
}
