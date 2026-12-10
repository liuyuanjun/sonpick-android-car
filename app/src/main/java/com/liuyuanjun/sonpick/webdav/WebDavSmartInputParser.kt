package com.liuyuanjun.sonpick.webdav

import java.net.URI
import java.net.URLDecoder
import java.util.Locale

/**
 * Result of smartly parsing clipboard text or pasted WebDAV credentials.
 */
data class ParsedWebDavInput(
  val url: String = "",
  val username: String = "",
  val password: String = "",
  val suggestedName: String = ""
) {
  val hasAnyField: Boolean
    get() = url.isNotBlank() || username.isNotBlank() || password.isNotBlank()
}

/**
 * Smart parser & normalizer for WebDAV addresses and pasted credential snippets.
 *
 * Supports:
 * 1. Embedded-credential URLs: `https://user:pass@nas.example.com:5006/music`
 * 2. Multi-line / key-value notes copied from chat or NAS panels:
 *    `地址: http://192.168.1.10:5244/dav\n账号: admin\n密码: secret`
 * 3. Bare host/IP addresses without scheme: `192.168.1.10:5244/dav` -> `http://192.168.1.10:5244/dav`
 * 4. Quick URL chip insertion (`https://`, `http://192.168.`, `:5006/`, `:5244/dav`).
 */
object WebDavSmartInputParser {

  private const val MAX_INPUT_LENGTH = 4096

  private val URL_WITH_SCHEME_REGEX = Regex("""(?i)\bhttps?://[^\s<>"'`]+""")
  private val BARE_HOST_PORT_REGEX = Regex(
    """(?i)\b(?:(?:\d{1,3}\.){3}\d{1,3}|[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\.[a-z0-9-]+)+)(?::\d{1,5})(?:/[^\s<>"'`]*)?"""
  )
  private val NAME_LINE_REGEX = Regex(
    """(?i)^\s*(?:name|server|title|名称|服务器|备注)\s*[:：=]\s*(.+)$"""
  )
  private val USER_LINE_REGEX = Regex(
    """(?i)^\s*(?:user(?:name)?|account|login|账号|帐号|用户名)\s*[:：=]\s*(.+)$"""
  )
  private val PASS_LINE_REGEX = Regex(
    """(?i)^\s*(?:pass(?:word)?|pwd|secret|token|密码|口令)\s*[:：=]\s*(.+)$"""
  )
  private val URL_LINE_REGEX = Regex(
    """(?i)^\s*(?:url|address|host|server\s*url|webdav|地址|链接|网址)\s*[:：=]\s*(.+)$"""
  )

  /**
   * Normalizes a user-entered WebDAV URL: trims whitespace/control chars and prepends
   * `http://` when no scheme is provided, while rejecting unsafe non-HTTP(S) schemes.
   */
  fun normalizeUrl(rawUrl: String): String {
    val cleaned = sanitizeSingleLine(rawUrl, 1024)
    if (cleaned.isBlank()) return ""
    val lower = cleaned.lowercase(Locale.ROOT)
    if (lower.startsWith("http://") || lower.startsWith("https://")) {
      return cleaned
    }
    // Reject non-HTTP schemes like javascript:, file:, data:, etc.
    val schemeSep = cleaned.indexOf("://")
    if (schemeSep > 0) {
      return ""
    }
    if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:")) {
      return ""
    }
    return "http://$cleaned"
  }

  /**
   * Parses free-form clipboard text into normalized WebDAV URL, optional username,
   * optional password, and a clean suggested display name.
   */
  fun parseClipboardText(rawText: String?): ParsedWebDavInput {
    if (rawText.isNullOrBlank()) return ParsedWebDavInput()
    val bounded = rawText.take(MAX_INPUT_LENGTH).replace("\r\n", "\n").replace('\r', '\n')

    var extractedUrl = ""
    var extractedUser = ""
    var extractedPass = ""
    var extractedName = ""

    // 1. Scan key-value lines first (common when copying from notes / WeChat / NAS dashboards)
    for (line in bounded.lineSequence()) {
      val trimmed = line.trim()
      if (trimmed.isEmpty()) continue

      URL_LINE_REGEX.matchEntire(trimmed)?.let { m ->
        if (extractedUrl.isBlank()) {
          extractedUrl = m.groupValues[1].trim()
        }
      }
      USER_LINE_REGEX.matchEntire(trimmed)?.let { m ->
        if (extractedUser.isBlank()) {
          extractedUser = sanitizeSingleLine(m.groupValues[1], 128)
        }
      }
      PASS_LINE_REGEX.matchEntire(trimmed)?.let { m ->
        if (extractedPass.isBlank()) {
          extractedPass = sanitizeSingleLine(m.groupValues[1], 256)
        }
      }
      NAME_LINE_REGEX.matchEntire(trimmed)?.let { m ->
        if (extractedName.isBlank()) {
          extractedName = sanitizeSingleLine(m.groupValues[1], 48)
        }
      }
    }

    // 2. Fallback: find first http(s):// URL anywhere in the text, or bare IP/host:port
    if (extractedUrl.isBlank()) {
      extractedUrl = URL_WITH_SCHEME_REGEX.find(bounded)?.value
        ?: BARE_HOST_PORT_REGEX.find(bounded)?.value
        ?: ""
    }

    // Trim common trailing Chinese/ASCII punctuation copied around URLs
    extractedUrl = extractedUrl.trim().trimEnd(',', ';', '。', '，', '；', ')', ']', '}')

    val normalizedUrl = normalizeUrl(extractedUrl)
    var finalUrl = normalizedUrl

    // 3. Extract embedded credentials from `https://user:pass@host:port/path`
    if (normalizedUrl.isNotBlank()) {
      try {
        val uri = URI(normalizedUrl)
        val rawUserInfo = uri.rawUserInfo
        if (!rawUserInfo.isNullOrBlank()) {
          val colonIdx = rawUserInfo.indexOf(':')
          val decodedUser = decodeUriPart(if (colonIdx >= 0) rawUserInfo.substring(0, colonIdx) else rawUserInfo)
          val decodedPass = if (colonIdx >= 0) decodeUriPart(rawUserInfo.substring(colonIdx + 1)) else ""
          if (extractedUser.isBlank() && decodedUser.isNotBlank()) {
            extractedUser = sanitizeSingleLine(decodedUser, 128)
          }
          if (extractedPass.isBlank() && decodedPass.isNotBlank()) {
            extractedPass = sanitizeSingleLine(decodedPass, 256)
          }
          // Strip credentials from the stored URL so OkHttp uses explicit Basic Auth header
          val cleanUri = URI(
            uri.scheme,
            null,
            uri.host,
            uri.port,
            uri.path,
            uri.query,
            uri.fragment
          )
          finalUrl = cleanUri.toASCIIString()
        }
        if (extractedName.isBlank()) {
          extractedName = deriveServerName(uri.host, uri.port, uri.path)
        }
      } catch (_: Throwable) {
        // Keep normalizedUrl as-is if URI contains unencoded characters
      }
    }

    return ParsedWebDavInput(
      url = finalUrl,
      username = extractedUser,
      password = extractedPass,
      suggestedName = extractedName
    )
  }

  /**
   * Smartly applies a quick URL prefix or port/path suffix chip onto the current URL input.
   */
  fun applyQuickToken(currentUrl: String, token: String): String {
    val trimmed = currentUrl.trim()
    val isFullPrefix = token.startsWith("http://", ignoreCase = true) ||
      token.startsWith("https://", ignoreCase = true)

    if (isFullPrefix) {
      if (trimmed.isBlank()) return token
      // Replace existing scheme if user taps `https://` vs `http://192.168.`
      if (token == "https://" || token == "http://") {
        val withoutScheme = trimmed
          .removePrefix("https://")
          .removePrefix("http://")
          .removePrefix("HTTPS://")
          .removePrefix("HTTP://")
        return token + withoutScheme
      }
      // Full template like `https://dav.jianguoyun.com/dav/` or `http://192.168.`
      return token
    }

    // Suffix token like `:5006/`, `:5244/dav`, `/remote.php/dav/files/`
    if (trimmed.isBlank()) {
      return "http://192.168.1.$token".replace(".:", ":")
    }
    val base = trimmed.trimEnd('/')
    if (base.endsWith(token.trimEnd('/'), ignoreCase = true)) {
      return trimmed
    }
    return base + token
  }

  private fun deriveServerName(host: String?, port: Int, path: String?): String {
    val safeHost = host?.trim().orEmpty()
    if (safeHost.isBlank()) return ""
    val lowerHost = safeHost.lowercase(Locale.ROOT)
    val lowerPath = path?.lowercase(Locale.ROOT).orEmpty()
    return when {
      lowerHost.contains("jianguoyun") -> "坚果云"
      port == 5244 || lowerPath.contains("/dav") && port == 5244 -> "Alist ($safeHost)"
      port == 5005 || port == 5006 -> "NAS ($safeHost)"
      lowerPath.contains("remote.php/dav") -> "Nextcloud ($safeHost)"
      else -> safeHost.take(28)
    }
  }

  private fun decodeUriPart(raw: String): String {
    return try {
      URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8")
    } catch (_: Throwable) {
      raw
    }
  }

  internal fun sanitizeSingleLine(input: String, maxLen: Int): String {
    return buildString(input.length.coerceAtMost(maxLen)) {
      for (ch in input) {
        if (length >= maxLen) break
        if (ch >= ' ' && ch != '\u007F') append(ch)
      }
    }.trim()
  }
}
