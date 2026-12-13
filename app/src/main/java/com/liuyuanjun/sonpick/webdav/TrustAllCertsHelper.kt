package com.liuyuanjun.sonpick.webdav

import android.os.Build
import okhttp3.OkHttpClient
import java.net.InetAddress
import java.net.Socket
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * WebDAV 自签名 HTTPS 证书信任辅助工具。
 *
 * 针对车载访问家庭私有云 NAS（群晖、威联通、AList/OpenList 等）常见的自签名证书场景，
 * 提供统一的 OkHttpClient SSL 信任配置，避免因自签名证书导致的 SSLHandshakeException；
 * 并在 Android 5.0 / 5.1.1（API 21–22）老旧车机上确保启用 TLSv1.2 握手协议。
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
      val baseFactory = sslContext.socketFactory
      val effectiveFactory = if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.LOLLIPOP_MR1) {
        Tls12CompatSocketFactory(baseFactory)
      } else {
        baseFactory
      }
      this.sslSocketFactory(effectiveFactory, trustManager)
        .hostnameVerifier(trustAllHostnameVerifier)
    } catch (_: Throwable) {
      this
    }
  }

  /**
   * Ensures TLSv1.2 is enabled on legacy Android 5.0 / 5.1.1 (API 21–22) OEM BoringSSL/OpenSSL
   * stacks without dropping any other supported TLS protocols.
   */
  internal class Tls12CompatSocketFactory(
    private val delegate: SSLSocketFactory
  ) : SSLSocketFactory() {

    override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites

    override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

    override fun createSocket(s: Socket, host: String, port: Int, autoClose: Boolean): Socket =
      patch(delegate.createSocket(s, host, port, autoClose))

    override fun createSocket(host: String, port: Int): Socket =
      patch(delegate.createSocket(host, port))

    override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket =
      patch(delegate.createSocket(host, port, localHost, localPort))

    override fun createSocket(host: InetAddress, port: Int): Socket =
      patch(delegate.createSocket(host, port))

    override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket =
      patch(delegate.createSocket(address, port, localAddress, localPort))

    private fun patch(socket: Socket): Socket {
      if (socket is SSLSocket) {
        try {
          val supported = socket.supportedProtocols ?: return socket
          val enabled = socket.enabledProtocols ?: emptyArray()
          if (supported.contains("TLSv1.2") && !enabled.contains("TLSv1.2")) {
            socket.enabledProtocols = (enabled.toList() + "TLSv1.2").distinct().toTypedArray()
          }
        } catch (_: Throwable) {
        }
      }
      return socket
    }
  }
}
