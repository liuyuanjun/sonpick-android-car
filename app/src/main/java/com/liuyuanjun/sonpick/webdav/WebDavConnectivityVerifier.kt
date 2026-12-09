package com.liuyuanjun.sonpick.webdav

import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.WebDavConnectivityResult
import com.liuyuanjun.sonpick.util.CarStrings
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
import com.liuyuanjun.sonpick.webdav.TrustAllCertsHelper.trustSelfSignedCertificates

/**
 * High-performance WebDAV connectivity verifier using OkHttp 4.
 * Tailored for automotive Android head units (in-car Wi-Fi, hotspot, cellular 4G).
 */
object WebDavConnectivityVerifier {

  private val okHttpClient: OkHttpClient by lazy {
    com.liuyuanjun.sonpick.CarApplication.sharedHttpClient.newBuilder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(8, TimeUnit.SECONDS)
      .writeTimeout(6, TimeUnit.SECONDS)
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
        title = CarStrings.get(R.string.webdav_err_blank_url_title, "Server URL is Empty"),
        detailMessage = CarStrings.get(
          R.string.webdav_err_blank_url_detail,
          "Enter a valid WebDAV server URL (e.g. https://nas.domain.com:5006/music or http://192.168.1.10:5244/dav)"
        )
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
            title = CarStrings.get(R.string.webdav_ok_207_title, "Connected"),
            detailMessage = CarStrings.get(
              R.string.webdav_ok_207_detail,
              "Connected to your WebDAV music library. Network is healthy for lossless streaming."
            ),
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
            title = CarStrings.get(R.string.webdav_ok_200_title, "Connection OK"),
            detailMessage = CarStrings.get(
              R.string.webdav_ok_200_detail,
              "Server responded normally and authentication succeeded."
            ),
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
            title = CarStrings.get(R.string.webdav_err_401_title, "Invalid Username or Password"),
            detailMessage = CarStrings.get(
              R.string.webdav_err_401_detail,
              "Access denied by server. Please check your credentials."
            ),
            serverHeader = serverHeader
          )
        }
        403 -> {
          WebDavConnectivityResult(
            isSuccess = false,
            httpStatusCode = code,
            latencyMs = latency,
            title = CarStrings.get(R.string.webdav_err_403_title, "Permission Denied"),
            detailMessage = CarStrings.get(
              R.string.webdav_err_403_detail,
              "Server reachable, but this account lacks read permission for the folder."
            ),
            serverHeader = serverHeader
          )
        }
        404 -> {
          WebDavConnectivityResult(
            isSuccess = false,
            httpStatusCode = code,
            latencyMs = latency,
            title = CarStrings.get(R.string.webdav_err_404_title, "Music Path Not Found"),
            detailMessage = CarStrings.get(
              R.string.webdav_err_404_detail,
              "Server reachable, but the specified folder path does not exist."
            ),
            serverHeader = serverHeader
          )
        }
        405 -> {
          // Method Not Allowed, but server is alive and credentials might be accepted
          WebDavConnectivityResult(
            isSuccess = true,
            httpStatusCode = code,
            latencyMs = latency,
            title = CarStrings.get(R.string.webdav_ok_405_title, "Server Online (HTTP 405)"),
            detailMessage = CarStrings.get(
              R.string.webdav_ok_405_detail,
              "Server responded to handshake. Browse into a media subfolder to mount tracks."
            ),
            serverHeader = serverHeader,
            davComplianceHeader = davHeader
          )
        }
        else -> {
          WebDavConnectivityResult(
            isSuccess = code in 200..399,
            httpStatusCode = code,
            latencyMs = latency,
            title = if (code in 200..399) {
              CarStrings.format(R.string.webdav_status_ok_generic, "Connected (HTTP %d)", code)
            } else {
              CarStrings.format(R.string.webdav_status_err_generic, "Server Error (HTTP %d)", code)
            },
            detailMessage = CarStrings.format(
              R.string.webdav_status_detail_generic,
              "HTTP status: %d, Server: %s",
              code,
              serverHeader
            ),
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
        title = CarStrings.get(R.string.webdav_err_dns_title, "DNS Resolution Failed"),
        detailMessage = CarStrings.format(
          R.string.webdav_err_dns_detail,
          "Unable to resolve host: %s. Check car network connection or server address.",
          e.message ?: ""
        )
      )
    } catch (e: SocketTimeoutException) {
      val latency = System.currentTimeMillis() - startTime
      WebDavConnectivityResult(
        isSuccess = false,
        httpStatusCode = 0,
        latencyMs = latency,
        title = CarStrings.get(R.string.webdav_err_timeout_title, "Connection Timeout"),
        detailMessage = CarStrings.get(
          R.string.webdav_err_timeout_detail,
          "No response within 8 seconds. Check hotspot signal, firewall, or port forwarding (e.g. 5006/5244)."
        )
      )
    } catch (e: ConnectException) {
      val latency = System.currentTimeMillis() - startTime
      WebDavConnectivityResult(
        isSuccess = false,
        httpStatusCode = 0,
        latencyMs = latency,
        title = CarStrings.get(R.string.webdav_err_refused_title, "Connection Refused"),
        detailMessage = CarStrings.get(
          R.string.webdav_err_refused_detail,
          "Unable to connect to the port. Verify that WebDAV is running on your NAS/Alist server."
        )
      )
    } catch (e: SSLHandshakeException) {
      val latency = System.currentTimeMillis() - startTime
      WebDavConnectivityResult(
        isSuccess = false,
        httpStatusCode = 0,
        latencyMs = latency,
        title = CarStrings.get(R.string.webdav_err_ssl_title, "SSL / TLS Handshake Failed"),
        detailMessage = CarStrings.format(
          R.string.webdav_err_ssl_detail,
          "HTTPS handshake failed (%s). For self-signed certificates or LAN IPs, try http://.",
          e.localizedMessage ?: CarStrings.get(R.string.webdav_err_ssl_fallback, "SSL handshake failed")
        )
      )
    } catch (e: Exception) {
      val latency = System.currentTimeMillis() - startTime
      WebDavConnectivityResult(
        isSuccess = false,
        httpStatusCode = 0,
        latencyMs = latency,
        title = CarStrings.get(R.string.webdav_err_network_title, "Network Error"),
        detailMessage = CarStrings.format(
          R.string.webdav_err_network_detail,
          "Connectivity test failed: %s",
          e.localizedMessage ?: e.javaClass.simpleName
        )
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
