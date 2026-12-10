package com.liuyuanjun.sonpick.webdav

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Payload submitted from a phone browser over the local Wi-Fi network.
 */
data class LanPairingConfigPayload(
  val name: String,
  val url: String,
  val username: String,
  val password: String
)

/**
 * Ephemeral, zero-cloud local LAN HTTP server for phone-scan WebDAV configuration pairing.
 *
 * Security & Automotive Design:
 * - Binds on an ephemeral high port ONLY while the pairing dialog is visible, and shuts down
 *   cleanly in [stop].
 * - Requires a per-session 12-character [SecureRandom] token validated via constant-time
 *   [MessageDigest.isEqual] on both GET (form render) and POST (submission).
 * - Enforces strict request size cap (8 KB) and socket timeout (5 seconds) with safe static
 *   HTML responses (zero untrusted HTML reflection, `X-Frame-Options: DENY`, `nosniff`, `no-store`).
 * - Pure standard JVM sockets (`ServerSocket`): 100% compatible down to Android 5.0 (API 21).
 */
class LanWebDavPairingServer(
  private val onConfigReceived: (LanPairingConfigPayload) -> Unit
) {

  private val running = AtomicBoolean(false)
  private var serverSocket: ServerSocket? = null
  private var acceptThread: Thread? = null

  val sessionToken: String = generateSessionToken()

  @Volatile
  var boundPort: Int = -1
    private set

  /**
   * Starts listening on an available ephemeral port on the local network.
   * Returns the full pairing URL (e.g. `http://192.168.1.25:43210/?t=...`), or null if failed.
   */
  fun start(hostOverride: String? = null): String? {
    if (running.get()) {
      val ip = hostOverride ?: detectLocalIpv4Address() ?: return null
      return buildPairingUrl(ip, boundPort, sessionToken)
    }

    val ip = hostOverride ?: detectLocalIpv4Address() ?: return null
    return try {
      val socket = ServerSocket(0).apply {
        reuseAddress = true
      }
      serverSocket = socket
      boundPort = socket.localPort
      running.set(true)

      acceptThread = thread(start = true, isDaemon = true, name = "sonpick-lan-pairing") {
        while (running.get()) {
          val client = try {
            socket.accept()
          } catch (_: Throwable) {
            break
          }
          thread(start = true, isDaemon = true, name = "sonpick-lan-client") {
            handleClient(client)
          }
        }
      }
      buildPairingUrl(ip, boundPort, sessionToken)
    } catch (_: Throwable) {
      stop()
      null
    }
  }

  fun stop() {
    running.set(false)
    try {
      serverSocket?.close()
    } catch (_: Throwable) {}
    serverSocket = null
    acceptThread = null
  }

  private fun handleClient(client: Socket) {
    client.use { socket ->
      try {
        socket.soTimeout = SOCKET_TIMEOUT_MS
        val input = BufferedInputStream(socket.getInputStream())
        val output = socket.getOutputStream()

        val headerBytes = readUntilHeaderEnd(input) ?: return
        val headerText = headerBytes.toString(Charsets.ISO_8859_1)
        val lines = headerText.split("\r\n")
        if (lines.isEmpty()) return

        val requestParts = lines[0].split(' ')
        if (requestParts.size < 2) {
          sendHtmlResponse(output, 400, "Bad Request", errorHtml("Invalid request"))
          return
        }
        val method = requestParts[0].uppercase()
        val fullTarget = requestParts[1]
        val path = fullTarget.substringBefore('?')
        val query = fullTarget.substringAfter('?', "")

        val headers = mutableMapOf<String, String>()
        for (i in 1 until lines.size) {
          val colon = lines[i].indexOf(':')
          if (colon > 0) {
            val k = lines[i].substring(0, colon).trim().lowercase()
            val v = lines[i].substring(colon + 1).trim()
            headers[k] = v
          }
        }

        when {
          method == "GET" && (path == "/" || path == "/index.html") -> {
            val queryParams = parseFormUrlEncoded(query)
            val token = queryParams["t"].orEmpty()
            if (!isTokenValid(token)) {
              sendHtmlResponse(output, 403, "Forbidden", errorHtml("配对码无效或已过期，请重新扫描车机二维码 / Invalid or expired pairing token."))
              return
            }
            sendHtmlResponse(output, 200, "OK", buildMobileFormHtml(sessionToken))
          }

          method == "POST" && path == "/submit" -> {
            val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
            if (contentLength <= 0 || contentLength > MAX_BODY_BYTES) {
              sendHtmlResponse(output, 413, "Payload Too Large", errorHtml("提交内容超出限制 / Request payload too large."))
              return
            }
            val bodyBytes = readExactBytes(input, contentLength) ?: run {
              sendHtmlResponse(output, 400, "Bad Request", errorHtml("请求体不完整 / Incomplete body."))
              return
            }
            val form = parseFormUrlEncoded(bodyBytes.toString(Charsets.UTF_8))
            val token = form["t"].orEmpty()
            if (!isTokenValid(token)) {
              sendHtmlResponse(output, 403, "Forbidden", errorHtml("配对码无效，请重新扫码 / Invalid session token."))
              return
            }

            // Support either pasting a combined snippet OR filling structured fields
            val rawPaste = form["quick_paste"].orEmpty().trim()
            val parsedPaste = if (rawPaste.isNotBlank()) {
              WebDavSmartInputParser.parseClipboardText(rawPaste)
            } else {
              ParsedWebDavInput()
            }

            val rawUrl = form["url"].orEmpty().trim().ifBlank { parsedPaste.url }
            val normalizedUrl = WebDavSmartInputParser.normalizeUrl(rawUrl)
            if (normalizedUrl.isBlank()) {
              sendHtmlResponse(
                output,
                400,
                "Bad Request",
                errorHtml("请输入有效的 http:// 或 https:// WebDAV 地址 / Please enter a valid http(s) URL.")
              )
              return
            }

            val finalName = WebDavSmartInputParser.sanitizeSingleLine(
              form["name"].orEmpty().ifBlank { parsedPaste.suggestedName },
              48
            )
            val finalUser = WebDavSmartInputParser.sanitizeSingleLine(
              form["username"].orEmpty().ifBlank { parsedPaste.username },
              128
            )
            val finalPass = WebDavSmartInputParser.sanitizeSingleLine(
              form["password"].orEmpty().ifBlank { parsedPaste.password },
              256
            )

            onConfigReceived(
              LanPairingConfigPayload(
                name = finalName,
                url = normalizedUrl,
                username = finalUser,
                password = finalPass
              )
            )
            sendHtmlResponse(output, 200, "OK", successHtml())
          }

          else -> {
            sendHtmlResponse(output, 404, "Not Found", errorHtml("Not Found"))
          }
        }
      } catch (_: Throwable) {
        // Ignore transient client disconnects
      }
    }
  }

  private fun isTokenValid(candidate: String): Boolean {
    if (candidate.isEmpty()) return false
    return MessageDigest.isEqual(
      sessionToken.toByteArray(Charsets.UTF_8),
      candidate.toByteArray(Charsets.UTF_8)
    )
  }

  private fun readUntilHeaderEnd(input: BufferedInputStream): ByteArray? {
    val buffer = ByteArrayOutputStream(1024)
    var matched = 0
    while (buffer.size() < MAX_HEADER_BYTES) {
      val b = input.read()
      if (b == -1) return null
      buffer.write(b)
      matched = when (matched) {
        0 -> if (b == '\r'.code) 1 else 0
        1 -> if (b == '\n'.code) 2 else if (b == '\r'.code) 1 else 0
        2 -> if (b == '\r'.code) 3 else 0
        3 -> if (b == '\n'.code) 4 else if (b == '\r'.code) 1 else 0
        else -> 0
      }
      if (matched == 4) return buffer.toByteArray()
    }
    return null
  }

  private fun readExactBytes(input: BufferedInputStream, length: Int): ByteArray? {
    val result = ByteArray(length)
    var offset = 0
    while (offset < length) {
      val count = input.read(result, offset, length - offset)
      if (count <= 0) return null
      offset += count
    }
    return result
  }

  private fun sendHtmlResponse(output: OutputStream, statusCode: Int, statusText: String, html: String) {
    val body = html.toByteArray(Charsets.UTF_8)
    val header = buildString {
      append("HTTP/1.1 $statusCode $statusText\r\n")
      append("Content-Type: text/html; charset=utf-8\r\n")
      append("Content-Length: ${body.size}\r\n")
      append("Cache-Control: no-store, no-cache, must-revalidate\r\n")
      append("X-Content-Type-Options: nosniff\r\n")
      append("X-Frame-Options: DENY\r\n")
      append("Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; form-action 'self'\r\n")
      append("Connection: close\r\n\r\n")
    }
    output.write(header.toByteArray(Charsets.ISO_8859_1))
    output.write(body)
    output.flush()
  }

  companion object {
    private const val SOCKET_TIMEOUT_MS = 5000
    private const val MAX_HEADER_BYTES = 8192
    private const val MAX_BODY_BYTES = 8192
    private const val TOKEN_ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789"

    internal fun generateSessionToken(): String {
      val rng = SecureRandom()
      return buildString(12) {
        repeat(12) {
          append(TOKEN_ALPHABET[rng.nextInt(TOKEN_ALPHABET.length)])
        }
      }
    }

    internal fun buildPairingUrl(ip: String, port: Int, token: String): String {
      return "http://$ip:$port/?t=$token"
    }

    /**
     * Parses `application/x-www-form-urlencoded` key=value pairs safely.
     */
    internal fun parseFormUrlEncoded(raw: String): Map<String, String> {
      if (raw.isBlank()) return emptyMap()
      val result = LinkedHashMap<String, String>()
      for (pair in raw.split('&')) {
        if (pair.isBlank()) continue
        val eq = pair.indexOf('=')
        val rawKey = if (eq >= 0) pair.substring(0, eq) else pair
        val rawVal = if (eq >= 0) pair.substring(eq + 1) else ""
        val key = try { URLDecoder.decode(rawKey, "UTF-8") } catch (_: Throwable) { rawKey }
        val value = try { URLDecoder.decode(rawVal, "UTF-8") } catch (_: Throwable) { rawVal }
        result[key] = value
      }
      return result
    }

    /**
     * Detects the device's local LAN IPv4 address without requiring extra Android permissions.
     * Prefers private RFC1918 addresses (`192.168.x.x`, `10.x.x.x`, `172.16-31.x.x`) on wlan/eth interfaces.
     */
    fun detectLocalIpv4Address(): String? {
      return try {
        val candidates = mutableListOf<Pair<Int, String>>()
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
        while (interfaces.hasMoreElements()) {
          val nif = interfaces.nextElement()
          if (!nif.isUp || nif.isLoopback || nif.isVirtual) continue
          val name = nif.name.orEmpty().lowercase()
          val addresses = nif.inetAddresses
          while (addresses.hasMoreElements()) {
            val addr = addresses.nextElement()
            if (addr !is Inet4Address || addr.isLoopbackAddress || addr.isLinkLocalAddress) continue
            val host = addr.hostAddress ?: continue
            val priority = when {
              (name.startsWith("wlan") || name.startsWith("ap")) && host.startsWith("192.168.") -> 1
              name.startsWith("wlan") || name.startsWith("ap") -> 2
              name.startsWith("eth") && host.startsWith("192.168.") -> 3
              host.startsWith("192.168.") -> 4
              host.startsWith("10.") -> 5
              host.startsWith("172.") -> 6
              else -> 10
            }
            candidates.add(priority to host)
          }
        }
        candidates.minByOrNull { it.first }?.second
      } catch (_: Throwable) {
        null
      }
    }

    private fun buildMobileFormHtml(token: String): String = """
      <!DOCTYPE html>
      <html lang="zh-CN">
      <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
        <title>Sonpick 拾音 · 扫码配置 WebDAV</title>
        <style>
          *{box-sizing:border-box}
          body{margin:0;padding:18px 16px;background:#08101A;color:#EEF4FA;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif}
          .card{max-width:460px;margin:0 auto;background:#101B29;border:1px solid #223449;border-radius:16px;padding:18px}
          h1{margin:0 0 4px;font-size:18px;color:#38D4E8}
          .sub{margin:0 0 16px;font-size:12px;color:#8EA5BD;line-height:1.5}
          label{display:block;font-size:12px;font-weight:600;color:#B8CBE0;margin:10px 0 5px}
          input,textarea{width:100%;padding:11px 12px;border-radius:10px;border:1px solid #294059;background:#09121D;color:#F4F8FC;font-size:14px;outline:none}
          input:focus,textarea:focus{border-color:#38D4E8}
          textarea{min-height:66px;resize:vertical}
          .hint{font-size:11px;color:#7B92AA;margin-top:4px}
          .sep{border:none;border-top:1px dashed #243950;margin:14px 0}
          button{width:100%;margin-top:16px;padding:13px;border:none;border-radius:10px;background:#38D4E8;color:#04141B;font-size:15px;font-weight:700;cursor:pointer}
          .foot{margin-top:12px;text-align:center;font-size:11px;color:#6E859D}
        </style>
      </head>
      <body>
        <div class="card">
          <h1>拾音 Sonpick · WebDAV 推送</h1>
          <p class="sub">仅在当前局域网内直传至车机/播放端，不经过任何云端服务器。</p>
          <form method="POST" action="/submit">
            <input type="hidden" name="t" value="$token">
            <label>快捷整段粘贴（可选，自动识别地址/账号/密码）</label>
            <textarea name="quick_paste" placeholder="例如 https://user:pass@nas.local:5006/music 或多行备忘录"></textarea>
            <hr class="sep">
            <label>WebDAV 服务器地址 (URL)</label>
            <input type="text" name="url" placeholder="https://192.168.1.100:5006/music" autocomplete="url">
            <label>服务名称（可选）</label>
            <input type="text" name="name" placeholder="家用 NAS / Alist">
            <label>用户名（可选）</label>
            <input type="text" name="username" placeholder="admin" autocomplete="username">
            <label>密码 / 应用密码（可选）</label>
            <input type="password" name="password" placeholder="••••••" autocomplete="current-password">
            <button type="submit">推送到拾音表单</button>
          </form>
          <div class="foot">LAN Offline Pairing · Local Wi-Fi Only</div>
        </div>
      </body>
      </html>
    """.trimIndent()

    private fun successHtml(): String = """
      <!DOCTYPE html>
      <html lang="zh-CN">
      <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width,initial-scale=1">
        <title>已推送至拾音</title>
        <style>
          body{margin:0;padding:40px 20px;background:#08101A;color:#EEF4FA;font-family:-apple-system,sans-serif;text-align:center}
          .box{max-width:380px;margin:0 auto;background:#0C251B;border:1px solid #22C55E;border-radius:16px;padding:24px}
          h2{margin:0 0 8px;color:#4ADE80;font-size:18px}
          p{margin:0;color:#CFE8D9;font-size:13px;line-height:1.6}
        </style>
      </head>
      <body>
        <div class="box">
          <h2>已成功推送至车机表单</h2>
          <p>请回到拾音界面点击「测速连接」或「保存配置」，本页面可直接关闭。</p>
        </div>
      </body>
      </html>
    """.trimIndent()

    private fun errorHtml(message: String): String = """
      <!DOCTYPE html>
      <html lang="zh-CN">
      <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width,initial-scale=1">
        <title>Sonpick Pairing</title>
        <style>
          body{margin:0;padding:40px 20px;background:#08101A;color:#EEF4FA;font-family:-apple-system,sans-serif;text-align:center}
          .box{max-width:380px;margin:0 auto;background:#2A1114;border:1px solid #EF4444;border-radius:16px;padding:22px}
          p{margin:0;color:#FECACA;font-size:13px;line-height:1.6}
        </style>
      </head>
      <body>
        <div class="box"><p>$message</p></div>
      </body>
      </html>
    """.trimIndent()
  }
}
