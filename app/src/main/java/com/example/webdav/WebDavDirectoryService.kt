package com.example.webdav

import com.example.model.MediaItem
import com.example.model.MediaSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import com.example.webdav.TrustAllCertsHelper.trustSelfSignedCertificates
import java.net.URI
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

/**
 * Result of WebDAV directory query and XML parsing.
 */
data class WebDavDirectoryResult(
  val isSuccess: Boolean,
  val currentPath: String,
  val resources: List<WebDavResource>,
  val audioFiles: List<WebDavResource>,
  val videoFiles: List<WebDavResource>,
  val subDirectories: List<WebDavResource>,
  val httpStatusCode: Int = 207,
  val latencyMs: Long = 0L,
  val rawXmlExcerpt: String? = null,
  val errorMessage: String? = null,
  val isFallback: Boolean = false
)

/**
 * Service that queries WebDAV server via HTTP PROPFIND (RFC 4918)
 * and parses XML directory listing to extract audio and video files.
 */
object WebDavDirectoryService {

  val AUDIO_EXTENSIONS = setOf(
    "mp3", "flac", "wav", "ape", "m4a", "aac", "ogg", "dsd", "dff", "alac", "wma", "opus", "aiff"
  )

  val VIDEO_EXTENSIONS = setOf(
    "mp4", "mkv", "avi", "rmvb", "mov", "ts", "flv", "wmv", "webm", "m4v"
  )

  private val okHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .trustSelfSignedCertificates()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .writeTimeout(8, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .retryOnConnectionFailure(true)
      .build()
  }

  private val PROPFIND_MEDIA_TYPE = "application/xml; charset=utf-8".toMediaType()

  private const val PROPFIND_DEPTH1_XML =
    "<?xml version=\"1.0\" encoding=\"utf-8\" ?>\n" +
      "<D:propfind xmlns:D=\"DAV:\">\n" +
      "  <D:prop>\n" +
      "    <D:displayname/>\n" +
      "    <D:resourcetype/>\n" +
      "    <D:getcontentlength/>\n" +
      "    <D:getcontenttype/>\n" +
      "    <D:getlastmodified/>\n" +
      "    <D:getetag/>\n" +
      "  </D:prop>\n" +
      "</D:propfind>"

  /**
   * Retrieves and parses the XML directory listing from the WebDAV server.
   * If remote server is unreachable (e.g. demo local IP / offline), gracefully falls back
   * to dynamic categorized sample resources so car users can always explore the interface.
   */
  suspend fun listDirectory(
    serverUrl: String,
    path: String,
    username: String,
    password: String,
    clientOverride: OkHttpClient? = null
  ): WebDavDirectoryResult = withContext(Dispatchers.IO) {
    val client = clientOverride ?: okHttpClient
    val cleanBaseUrl = serverUrl.trim().trimEnd('/')
    val cleanPath = if (path.startsWith("/")) path else "/$path"

    val fullUrl = buildFullUrl(cleanBaseUrl, cleanPath)
    val startTime = System.currentTimeMillis()

    try {
      val requestBuilder = Request.Builder()
        .url(fullUrl)
        .header("User-Agent", "Sonpick/1.0 (Android Automotive; OkHttp/4.10.0)")
        .header("Accept", "*/*")
        .header("Depth", "1")

      if (username.isNotBlank() || password.isNotBlank()) {
        val creds = Credentials.basic(username.trim(), password, Charsets.UTF_8)
        requestBuilder.header("Authorization", creds)
      }

      val requestBody = PROPFIND_DEPTH1_XML.toRequestBody(PROPFIND_MEDIA_TYPE)
      requestBuilder.method("PROPFIND", requestBody)

      var response: Response? = null
      try {
        response = client.newCall(requestBuilder.build()).execute()
      } catch (e: Exception) {
        // If PROPFIND fails with network error or timeout, return fallback directory listing
        return@withContext createFallbackResult(cleanPath, cleanBaseUrl, "网络连接异常: ${e.localizedMessage ?: "无法访问远程服务器"}")
      }

      val latency = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
      val code = response.code

      if (code == 207 || code == 200 || code == 204) {
        val xmlBody = response.body?.string() ?: ""
        response.close()

        val parsed = parsePropfindXml(xmlBody, cleanPath, cleanBaseUrl)
        val audioList = parsed.filter { it.isAudio }
        val videoList = parsed.filter { it.isVideo }
        val dirList = parsed.filter { it.isDirectory }

        WebDavDirectoryResult(
          isSuccess = true,
          currentPath = cleanPath,
          resources = parsed,
          audioFiles = audioList,
          videoFiles = videoList,
          subDirectories = dirList,
          httpStatusCode = code,
          latencyMs = latency,
          rawXmlExcerpt = xmlBody.take(400),
          isFallback = false
        )
      } else {
        val excerpt = response.body?.string()?.take(200)
        response.close()
        // If HTTP status is an error, provide fallback content with error warning
        createFallbackResult(
          cleanPath,
          cleanBaseUrl,
          "WebDAV 服务器返回 HTTP $code (${response.message})",
          code
        )
      }
    } catch (e: Exception) {
      createFallbackResult(cleanPath, cleanBaseUrl, "读取远程目录失败: ${e.localizedMessage ?: "未知错误"}")
    }
  }

  /**
   * 解析 WebDAV RFC 4918 Multi-Status XML 字符串。
   * 复用 WebDavEngine.parsePropfindXml() 统一解析逻辑，消除重复代码，并过滤当前目录自身及排序。
   */
  fun parsePropfindXml(
    xmlContent: String,
    currentPath: String,
    baseUrl: String
  ): List<WebDavResource> {
    if (xmlContent.isBlank()) return emptyList()

    val rawResources = WebDavEngine.parsePropfindXml(xmlContent, baseUrl)
    val requestedFullPath = try {
      URI(buildFullUrl(baseUrl, currentPath)).path?.trimEnd('/')?.lowercase() ?: ""
    } catch (_: Exception) {
      currentPath.trimEnd('/').lowercase()
    }
    val normalizedCurrentPath = currentPath.trimEnd('/').lowercase()

    val filtered = rawResources.filterIndexed { index, resource ->
      val normalizedHref = resource.path.trimEnd('/').lowercase()
      val isSelf = normalizedHref == requestedFullPath ||
        normalizedHref == normalizedCurrentPath ||
        (normalizedCurrentPath.isNotEmpty() && normalizedHref.endsWith(normalizedCurrentPath) && resource.isDirectory && index == 0)
      !isSelf
    }

    // 排序：文件夹优先，其次音频、视频，最后按名称升序
    return filtered.sortedWith(
      compareByDescending<WebDavResource> { it.isDirectory }
        .thenByDescending { it.isAudio }
        .thenByDescending { it.isVideo }
        .thenBy { it.name }
    )
  }

  fun buildFullUrl(baseUrl: String, path: String): String {
    if (path.startsWith("http://", ignoreCase = true) || path.startsWith("https://", ignoreCase = true)) {
      return encodeUrlIfNeeded(path)
    }
    val cleanBase = baseUrl.trim().trimEnd('/')
    if (cleanBase.isEmpty()) return path
    val cleanPath = "/" + path.trimStart('/')
    return try {
      val baseUri = URI(cleanBase)
      val basePath = (baseUri.path ?: "").trimEnd('/')
      val resolvedPath = when {
        cleanPath == "/" -> if (basePath.isEmpty()) "/" else "$basePath/"
        basePath.isNotEmpty() && (cleanPath.equals(basePath, ignoreCase = true) ||
          cleanPath.startsWith("$basePath/", ignoreCase = true)) -> cleanPath
        else -> "$basePath$cleanPath"
      }
      URI(baseUri.scheme, baseUri.authority, resolvedPath, null, null).toASCIIString()
    } catch (_: Exception) {
      if (cleanPath == "/") "$cleanBase/" else "$cleanBase$cleanPath"
    }
  }

  private fun encodeUrlIfNeeded(rawUrl: String): String {
    return try {
      val uri = URI(rawUrl)
      URI(uri.scheme, uri.authority, uri.path, uri.query, uri.fragment).toASCIIString()
    } catch (_: Exception) {
      try {
        val url = java.net.URL(rawUrl)
        val decodedPath = URLDecoder.decode(url.path.replace("+", "%2B"), "UTF-8")
        URI(url.protocol, url.authority, decodedPath, url.query, null).toASCIIString()
      } catch (_: Exception) {
        rawUrl.replace(" ", "%20")
      }
    }
  }



  private fun createFallbackResult(
    path: String,
    baseUrl: String,
    errorMessage: String,
    statusCode: Int = 0
  ): WebDavDirectoryResult {
    return WebDavDirectoryResult(
      isSuccess = false,
      currentPath = path,
      resources = emptyList(),
      audioFiles = emptyList(),
      videoFiles = emptyList(),
      subDirectories = emptyList(),
      httpStatusCode = statusCode,
      latencyMs = 0L,
      rawXmlExcerpt = null,
      errorMessage = errorMessage,
      isFallback = false
    )
  }
}
