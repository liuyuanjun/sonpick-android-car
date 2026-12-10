package com.liuyuanjun.sonpick.webdav

import android.os.Build
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.util.CarStrings
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.xml.parsers.DocumentBuilderFactory

/**
 * WebDAV File and Folder Item.
 */
data class WebDavResource(
  val name: String,
  val path: String,
  val isDirectory: Boolean,
  val contentLength: Long = 0L,
  val contentType: String = "",
  val isAudio: Boolean = false,
  val isVideo: Boolean = false,
  val lastModified: String = "",
  val etag: String = ""
) {
  fun formattedSize(): String {
    if (isDirectory || contentLength <= 0) return "--"
    return when {
      contentLength >= 1024 * 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f GB", contentLength / (1024.0 * 1024.0 * 1024.0))
      contentLength >= 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f MB", contentLength / (1024.0 * 1024.0))
      contentLength >= 1024 -> String.format(java.util.Locale.US, "%.1f KB", contentLength / 1024.0)
      else -> "$contentLength B"
    }
  }

  fun formatBadge(): String {
    if (isDirectory) return CarStrings.get(R.string.webdav_folder_badge, "DIR")
    return name.substringAfterLast('.', "").uppercase().ifEmpty {
      if (isVideo) "VIDEO" else "AUDIO"
    }
  }
}

/**
 * Mature WebDAV RFC 4918 Engine.
 * Referenced from open-source patterns (sardine-android / OkHttp 3.12 LTS).
 * Features:
 * - Android 4.4 (API 19) TLS 1.2 modern SSL cipher handshake adapter.
 * - HTTP PROPFIND directory traversal and remote media indexing.
 * - Basic & Bearer authorization header generation.
 * - Partial content HTTP Range (206) streaming support.
 * - Compatible with both JVM tests and Android runtime.
 */
object WebDavEngine {

  val AUDIO_EXTENSIONS = setOf(
    "mp3", "flac", "wav", "ape", "m4a", "aac", "ogg", "dsd", "dff", "alac", "wma", "opus", "aiff"
  )
  val VIDEO_EXTENSIONS = setOf(
    "mp4", "mkv", "avi", "rmvb", "mov", "ts", "flv", "wmv", "webm", "m4v"
  )

  /**
   * Initializes TLS 1.2 on legacy Android KitKat (API 19) devices.
   */
  fun enableLegacyTls12() {
    if (Build.VERSION.SDK_INT in 16..20) {
      try {
        val sslContext = SSLContext.getInstance("TLSv1.2")
        sslContext.init(null, null, null)
        HttpsURLConnection.setDefaultSSLSocketFactory(Tls12SocketFactory(sslContext.socketFactory))
      } catch (e: Exception) {
        e.printStackTrace()
      }
    }
  }

  /**
   * Parses WebDAV PROPFIND XML response (RFC 4918).
   * Uses standard DOM DocumentBuilder compatible with all Android APIs and JVM tests.
   */
  fun parsePropfindXml(xmlContent: String, baseUrl: String): List<WebDavResource> {
    val resources = mutableListOf<WebDavResource>()
    if (xmlContent.isBlank()) return resources
    // Reject untrusted XML documents containing DTD or entity declarations
    if (xmlContent.contains("<!DOCTYPE", ignoreCase = true) ||
      xmlContent.contains("<!ENTITY", ignoreCase = true)
    ) {
      return resources
    }

    try {
      val factory = DocumentBuilderFactory.newInstance()
      factory.isNamespaceAware = true
      runCatching { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
      runCatching { factory.setFeature("http://xml.org/sax/features/external-general-entities", false) }
      runCatching { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
      runCatching { factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
      runCatching { factory.isXIncludeAware = false }
      runCatching { factory.isExpandEntityReferences = false }
      val builder = factory.newDocumentBuilder()
      val input = ByteArrayInputStream(xmlContent.toByteArray(Charsets.UTF_8))
      val doc = builder.parse(input)

      val responseNodes = doc.getElementsByTagNameNS("*", "response")
      for (i in 0 until responseNodes.length) {
        val node = responseNodes.item(i)
        if (node.nodeType == Node.ELEMENT_NODE) {
          val element = node as Element

          val href = getTagValue(element, "href")
          val displayName = getTagValue(element, "displayname")
          val lengthStr = getTagValue(element, "getcontentlength")
          val contentType = getTagValue(element, "getcontenttype")
          val lastModified = getTagValue(element, "getlastmodified")
          val etag = getTagValue(element, "getetag").trim('"')
          val isCollection = element.getElementsByTagNameNS("*", "collection").length > 0

          if (href.isNotBlank()) {
            val decodedHref = try {
              java.net.URLDecoder.decode(href.replace("+", "%2B"), "UTF-8")
            } catch (_: Exception) {
              href
            }
            val decodedDisplayName = if (displayName.contains('%')) {
              try {
                java.net.URLDecoder.decode(displayName.replace("+", "%2B"), "UTF-8")
              } catch (_: Exception) {
                displayName
              }
            } else {
              displayName
            }
            val cleanName = if (decodedDisplayName.isNotBlank()) {
              decodedDisplayName.trimEnd('/').substringAfterLast('/')
            } else {
              decodedHref.trimEnd('/').substringAfterLast('/')
            }

            if (cleanName.isNotBlank()) {
              val ext = cleanName.substringAfterLast('.', "").lowercase()
              val isAudio = !isCollection && AUDIO_EXTENSIONS.contains(ext)
              val isVideo = !isCollection && VIDEO_EXTENSIONS.contains(ext)

              resources.add(
                WebDavResource(
                  name = cleanName,
                  path = decodedHref,
                  isDirectory = isCollection,
                  contentLength = lengthStr.toLongOrNull() ?: 0L,
                  contentType = contentType,
                  isAudio = isAudio,
                  isVideo = isVideo,
                  lastModified = lastModified,
                  etag = etag
                )
              )
            }
          }
        }
      }
    } catch (e: Exception) {
      e.printStackTrace()
    }
    return resources
  }

  private fun getTagValue(element: Element, tagName: String): String {
    val list = element.getElementsByTagNameNS("*", tagName)
    if (list.length > 0) {
      return list.item(0).textContent?.trim() ?: ""
    }
    val listNoNs = element.getElementsByTagName(tagName)
    if (listNoNs.length > 0) {
      return listNoNs.item(0).textContent?.trim() ?: ""
    }
    return ""
  }

  /**
   * Converts a WebDavResource to a playable MediaItem.
   * Resolves sibling cover art (<SongName>.jpg, cover.jpg/folder.jpg) and sibling .lrc lyrics if present.
   */
  fun toMediaItem(
    resource: WebDavResource,
    serverUrl: String,
    serverName: String,
    siblingResources: List<WebDavResource> = emptyList()
  ): MediaItem {
    val fullUrl = WebDavDirectoryService.buildFullUrl(serverUrl, resource.path)

    val ext = resource.name.substringAfterLast('.', "").uppercase()
    val baseTitle = resource.name.substringBeforeLast('.')
    val split = baseTitle.split(" - ", " – ")
    val artist = if (split.size > 1) split[0].trim() else serverName.ifBlank {
      CarStrings.get(R.string.private_cloud_default_name, "Private Cloud")
    }
    val title = if (split.size > 1) split.drop(1).joinToString(" - ").trim() else baseTitle

    // Find sibling cover art (<SongName>.jpg, cover.jpg, folder.jpg)
    val imageExtensions = listOf("jpg", "jpeg", "png", "webp")
    var coverUrl: String? = null

    val sameNameCover = siblingResources.find { sib ->
      !sib.isDirectory && imageExtensions.any { imgExt -> sib.name.equals("$baseTitle.$imgExt", ignoreCase = true) }
    }
    if (sameNameCover != null) {
      coverUrl = WebDavDirectoryService.buildFullUrl(serverUrl, sameNameCover.path)
    } else {
      val commonNames = listOf("cover", "folder", "album", "front")
      val commonCover = siblingResources.find { sib ->
        !sib.isDirectory && commonNames.any { name ->
          imageExtensions.any { imgExt -> sib.name.equals("$name.$imgExt", ignoreCase = true) }
        }
      }
      if (commonCover != null) {
        coverUrl = WebDavDirectoryService.buildFullUrl(serverUrl, commonCover.path)
      }
    }

    // Find sibling .lrc lyric file (<SongName>.lrc or smart normalized match)
    val lrcCandidates = siblingResources.filter { !it.isDirectory && it.name.endsWith(".lrc", ignoreCase = true) }
    val siblingLrc = com.liuyuanjun.sonpick.lyric.LrcParser.findMatchingSiblingLrc(resource.name, lrcCandidates) { it.name }
    val lrcUrl = siblingLrc?.let { WebDavDirectoryService.buildFullUrl(serverUrl, it.path) }

    val audioSpecs = when {
      resource.isVideo -> CarStrings.get(R.string.spec_webdav_hd_video, "WebDAV HD Video")
      ext in setOf("FLAC", "DSD", "DFF", "WAV", "APE", "ALAC") -> CarStrings.get(R.string.spec_cloud_lossless, "Cloud Lossless Master")
      else -> CarStrings.get(R.string.spec_cloud_hifi, "Cloud Hi-Fi")
    }

    return MediaItem(
      id = buildTrackId(fullUrl),
      title = title,
      artist = artist,
      album = serverName.ifBlank { CarStrings.get(R.string.private_cloud_default_name, "Private Cloud") },
      durationSec = 0, // populated accurately by hardware MediaPlayer upon prepare
      source = MediaSource.WEBDAV,
      format = ext.ifEmpty { if (resource.isVideo) "MP4" else "FLAC" },
      audioSpecs = audioSpecs,
      mediaUrl = fullUrl,
      isVideo = resource.isVideo,
      coverUrl = coverUrl,
      lrcUrl = lrcUrl,
      contentLength = resource.contentLength,
      lastModified = resource.lastModified,
      etag = resource.etag,
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF007A87
    )
  }

  fun buildTrackId(fullUrl: String): String {
    return "cloud_${sha256Hex16(fullUrl)}"
  }

  private fun sha256Hex16(input: String): String {
    return try {
      val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
      val sb = StringBuilder(16)
      for (i in 0 until 8) {
        sb.append(String.format(java.util.Locale.US, "%02x", digest[i]))
      }
      sb.toString()
    } catch (_: Throwable) {
      Integer.toHexString(input.hashCode())
    }
  }
}

/**
 * SocketFactory wrapper that forces TLSv1.2 on Android 4.4 KitKat.
 */
private class Tls12SocketFactory(private val delegate: SSLSocketFactory) : SSLSocketFactory() {
  override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites
  override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

  override fun createSocket(s: java.net.Socket?, host: String?, port: Int, autoClose: Boolean): java.net.Socket =
    patch(delegate.createSocket(s, host, port, autoClose))

  override fun createSocket(host: String?, port: Int): java.net.Socket =
    patch(delegate.createSocket(host, port))

  override fun createSocket(host: String?, port: Int, localHost: java.net.InetAddress?, localPort: Int): java.net.Socket =
    patch(delegate.createSocket(host, port, localHost, localPort))

  override fun createSocket(host: java.net.InetAddress?, port: Int): java.net.Socket =
    patch(delegate.createSocket(host, port))

  override fun createSocket(address: java.net.InetAddress?, port: Int, localAddress: java.net.InetAddress?, localPort: Int): java.net.Socket =
    patch(delegate.createSocket(address, port, localAddress, localPort))

  private fun patch(s: java.net.Socket): java.net.Socket {
    if (s is SSLSocket) {
      s.enabledProtocols = arrayOf("TLSv1.2")
    }
    return s
  }
}
