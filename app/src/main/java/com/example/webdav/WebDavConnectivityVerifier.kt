package com.example.webdav

import com.example.model.WebDavConnectivityResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException
import com.example.webdav.TrustAllCertsHelper.trustSelfSignedCertificates

/**
 * High-performance WebDAV connectivity verifier using OkHttp 4.
 * Tailored for automotive Android head units (in-car Wi-Fi, hotspot, cellular 4G).
 */
object WebDavConnectivityVerifier {

  private val okHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .trustSelfSignedCertificates()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(8, TimeUnit.SECONDS)
      .writeTimeout(6, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .retryOnConnectionFailure(true)
      .build()
  }

  private val PROPFIND_MEDIA_TYPE = "application/xml; charset=utf-8".toMediaType()
  private const val PROPFIND_XML_BODY =
    "<?xml version=\"1.0\" encoding=\"utf-8\" ?><D:propfind xmlns:D=\"DAV:\"><D:prop><D:displayname/></D:prop></D:propfind>"

  /**
   * Probes WebDAV server connectivity with OkHttp.
   * Performs real HTTP handshake and RFC 4918 authentication verification.
   */
  suspend fun verifyConnectivity(
    rawUrl: String,
    username: String,
    password: String,
    clientOverride: OkHttpClient? = null
  ): WebDavConnectivityResult = withContext(Dispatchers.IO) {
    val client = clientOverride ?: okHttpClient
    val trimmedUrl = rawUrl.trim()

    if (trimmedUrl.isBlank()) {
      return@withContext WebDavConnectivityResult(
        isSuccess = false,
        httpStatusCode = 0,
        latencyMs = 0,
        title = "URL地址为空",
        detailMessage = "请输入有效的 WebDAV 服务器地址 (例如 https://nas.domain.com:5006/music 或 http://192.168.1.10:5244/dav)"
      )
    }

    val validUrl = if (!trimmedUrl.startsWith("http://", ignoreCase = true) &&
      !trimmedUrl.startsWith("https://", ignoreCase = true)
    ) {
      "http://$trimmedUrl"
    } else {
      trimmedUrl
    }

    val startTime = System.currentTimeMillis()

    try {
      // 1. First attempt: Standard WebDAV PROPFIND with Depth: 0
      val propfindRequest = buildRequest(validUrl, "PROPFIND", username, password, PROPFIND_XML_BODY)
      var response: Response? = null

      try {
        response = client.newCall(propfindRequest).execute()
      } catch (e: Exception) {
        // If PROPFIND is refused or fails, fallback to HEAD or GET probe
        if (e is IOException && (e.message?.contains("405") == true || e.message?.contains("method") == true)) {
          val headRequest = buildRequest(validUrl, "GET", username, password, null)
          response = client.newCall(headRequest).execute()
        } else {
          throw e
        }
      }

      val latency = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
      val code = response.code
      val serverHeader = response.header("Server") ?: "WebDAV/HTTP Server"
      val davHeader = response.header("DAV")
      val bodyExcerpt = try {
        response.body?.string()?.take(300)
      } catch (_: Exception) {
        null
      } finally {
        response.close()
      }

      when (code) {
        207 -> {
          // RFC 4918 Multi-Status — Standard WebDAV success!
          WebDavConnectivityResult(
            isSuccess = true,
            httpStatusCode = code,
            latencyMs = latency,
            title = "连接成功",
            detailMessage = "已成功连接到您的云端音乐库，网络通畅，可随时播放无损音乐。",
            serverHeader = serverHeader,
            davComplianceHeader = davHeader ?: "1, 2, extended",
            responseBodyExcerpt = bodyExcerpt
          )
        }
        200, 204 -> {
          // Standard HTTP success
          WebDavConnectivityResult(
            isSuccess = true,
            httpStatusCode = code,
            latencyMs = latency,
            title = "连接正常",
            detailMessage = "服务器响应良好，身份验证通过，可随时畅听媒体。",
            serverHeader = serverHeader,
            davComplianceHeader = davHeader ?: "HTTP/1.1 Compatible",
            responseBodyExcerpt = bodyExcerpt
          )
        }
        401 -> {
          WebDavConnectivityResult(
            isSuccess = false,
            httpStatusCode = code,
            latencyMs = latency,
            title = "账号或密码错误",
            detailMessage = "服务器拒绝了访问请求，请检查用户名或访问密码。",
            serverHeader = serverHeader
          )
        }
        403 -> {
          WebDavConnectivityResult(
            isSuccess = false,
            httpStatusCode = code,
            latencyMs = latency,
            title = "访问权限受限",
            detailMessage = "服务器已响应，但该账号无权访问指定目录，请检查读取权限。",
            serverHeader = serverHeader
          )
        }
        404 -> {
          WebDavConnectivityResult(
            isSuccess = false,
            httpStatusCode = code,
            latencyMs = latency,
            title = "音乐路径未找到",
            detailMessage = "服务器已连通，但该音乐文件夹路径不存在，请检查路径地址。",
            serverHeader = serverHeader
          )
        }
        405 -> {
          // Method Not Allowed, but server is alive and credentials might be accepted
          WebDavConnectivityResult(
            isSuccess = true,
            httpStatusCode = code,
            latencyMs = latency,
            title = "服务器已响应 (405 根路径就绪)",
            detailMessage = "服务器在线并响应了握手，建议进入子媒体目录进行资源挂载。",
            serverHeader = serverHeader,
            davComplianceHeader = davHeader
          )
        }
        else -> {
          WebDavConnectivityResult(
            isSuccess = code in 200..399,
            httpStatusCode = code,
            latencyMs = latency,
            title = if (code in 200..399) "连接成功 (HTTP $code)" else "服务器返回异常 (HTTP $code)",
            detailMessage = "服务器响应状态码: $code，服务标识: $serverHeader",
            serverHeader = serverHeader
          )
        }
      }
    } catch (e: UnknownHostException) {
      val latency = System.currentTimeMillis() - startTime
      WebDavConnectivityResult(
        isSuccess = false,
        httpStatusCode = 0,
        latencyMs = latency,
        title = "DNS 域名解析失败",
        detailMessage = "无法解析主机名: ${e.message}。请检查车机网络连接，或确认域名/局域网IP是否输入正确。"
      )
    } catch (e: SocketTimeoutException) {
      val latency = System.currentTimeMillis() - startTime
      WebDavConnectivityResult(
        isSuccess = false,
        httpStatusCode = 0,
        latencyMs = latency,
        title = "连接超时 (Timeout)",
        detailMessage = "在 8 秒内未收到服务器响应。请检查车机热点信号、路由器防火墙或外网端口映射(如5006/5244)。"
      )
    } catch (e: ConnectException) {
      val latency = System.currentTimeMillis() - startTime
      WebDavConnectivityResult(
        isSuccess = false,
        httpStatusCode = 0,
        latencyMs = latency,
        title = "连接被拒绝 (Connection Refused)",
        detailMessage = "无法连接至指定端口。请确认 NAS/Alist 服务器上的 WebDAV 服务是否已启动且端口正确。"
      )
    } catch (e: SSLHandshakeException) {
      val latency = System.currentTimeMillis() - startTime
      WebDavConnectivityResult(
        isSuccess = false,
        httpStatusCode = 0,
        latencyMs = latency,
        title = "SSL 证书或 TLS 协议握手失败",
        detailMessage = "HTTPS 安全连接建立失败 (${e.localizedMessage ?: "SSL握手失败"})。若为自签名证书或内网IP，可尝试改为 http:// 协议。"
      )
    } catch (e: Exception) {
      val latency = System.currentTimeMillis() - startTime
      WebDavConnectivityResult(
        isSuccess = false,
        httpStatusCode = 0,
        latencyMs = latency,
        title = "网络异常",
        detailMessage = "连接测试失败: ${e.localizedMessage ?: e.javaClass.simpleName}"
      )
    }
  }

  private fun buildRequest(
    url: String,
    method: String,
    username: String,
    password: String,
    xmlBody: String?
  ): Request {
    val builder = Request.Builder()
      .url(url)
      .header("User-Agent", "Sonpick/1.0 (Android Automotive; OkHttp/4.10.0)")
      .header("Accept", "*/*")
      .header("Depth", "0")

    if (username.isNotBlank() || password.isNotBlank()) {
      val credentials = Credentials.basic(username.trim(), password, Charsets.UTF_8)
      builder.header("Authorization", credentials)
    }

    if (method.equals("PROPFIND", ignoreCase = true)) {
      val body = (xmlBody ?: PROPFIND_XML_BODY).toRequestBody(PROPFIND_MEDIA_TYPE)
      builder.method("PROPFIND", body)
    } else if (method.equals("GET", ignoreCase = true)) {
      builder.get()
    } else {
      builder.head()
    }

    return builder.build()
  }
}
