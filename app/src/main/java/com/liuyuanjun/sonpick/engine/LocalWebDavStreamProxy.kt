package com.liuyuanjun.sonpick.engine

import android.util.Base64
import android.util.Log
import com.liuyuanjun.sonpick.CarApplication
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * Lightweight loopback HTTP/1.1 audio streaming proxy (`127.0.0.1:<ephemeralPort>`) backed by
 * [CarApplication.sharedHttpClient] (OkHttp).
 *
 * Solves real-world Android Automotive `MediaPlayer error (1/-2147483648)` failures caused by
 * native Stagefright/NuPlayer HTTP limitations on Android 5.0–15 head units:
 * 1. Self-signed / LAN NAS HTTPS certificates (fnOS, Synology, QNAP, Alist/OpenList).
 * 2. Legacy Android TLS 1.2/1.3 & missing root CA stores.
 * 3. Cross-origin 302/307 cloud storage redirects (strips WebDAV Basic Auth when host changes
 *    so OSS/115/Quark/AliyunDrive endpoints do not reject requests with HTTP 400/403).
 * 4. Proper HTTP Range (`206 Partial Content`) forwarding & accurate audio MIME type inference
 *    when WebDAV servers return `application/octet-stream`.
 * 5. Clean ASCII loopback URL with format extension (prevents Stagefright choking on CJK/space URLs).
 */
class LocalWebDavStreamProxy(
  private val clientProvider: () -> OkHttpClient = {
    CarApplication.sharedHttpClient.newBuilder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .followRedirects(false)
      .followSslRedirects(false)
      .build()
  }
) {

  companion object {
    private const val TAG = "LocalWebDavProxy"
    private const val MAX_REDIRECTS = 6
    private const val STREAM_BUFFER_BYTES = 16 * 1024
    private const val MAX_REGISTERED_TOKENS = 24

    fun inferAudioMimeType(urlOrPath: String, upstreamContentType: String?): String {
      val cleanUpstream = upstreamContentType?.substringBefore(';')?.trim()?.lowercase(Locale.US)
      if (!cleanUpstream.isNullOrBlank() &&
        cleanUpstream != "application/octet-stream" &&
        cleanUpstream != "binary/octet-stream" &&
        (cleanUpstream.startsWith("audio/") || cleanUpstream.startsWith("video/"))
      ) {
        return cleanUpstream
      }
      val ext = urlOrPath
        .substringBefore('?')
        .substringBefore('#')
        .substringAfterLast('.', "")
        .lowercase(Locale.US)
      return when (ext) {
        "mp3" -> "audio/mpeg"
        "flac" -> "audio/flac"
        "wav" -> "audio/wav"
        "m4a", "mp4", "alac" -> "audio/mp4"
        "aac" -> "audio/aac"
        "ogg", "oga" -> "audio/ogg"
        "opus" -> "audio/opus"
        "ape" -> "audio/x-ape"
        "wma" -> "audio/x-ms-wma"
        "aiff", "aif" -> "audio/aiff"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "mov" -> "video/quicktime"
        else -> cleanUpstream?.takeIf { it.isNotBlank() } ?: "audio/mpeg"
      }
    }

    internal fun buildBasicAuthHeader(username: String?, password: String?): String? {
      if (username.isNullOrBlank() && password.isNullOrBlank()) return null
      val creds = "${username?.trim().orEmpty()}:${password.orEmpty()}"
      return "Basic " + Base64.encodeToString(creds.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    internal fun isSameOriginHost(originalUrl: String, targetUrl: String): Boolean {
      val origHttp = originalUrl.toHttpUrlOrNull()
      val tgtHttp = targetUrl.toHttpUrlOrNull()
      if (origHttp != null && tgtHttp != null) {
        return origHttp.host.equals(tgtHttp.host, ignoreCase = true) &&
          origHttp.port == tgtHttp.port
      }
      return try {
        val orig = URI(originalUrl)
        val tgt = URI(targetUrl)
        orig.host.equals(tgt.host, ignoreCase = true) &&
          effectivePort(orig) == effectivePort(tgt)
      } catch (_: Throwable) {
        false
      }
    }

    internal fun resolveRedirectUrl(baseUrl: String, location: String): String {
      val trimmedLocation = location.trim()
      val resolvedViaOkHttp = baseUrl.toHttpUrlOrNull()?.resolve(trimmedLocation)?.toString()
      if (!resolvedViaOkHttp.isNullOrBlank()) return resolvedViaOkHttp
      return try {
        URI(baseUrl).resolve(trimmedLocation).toASCIIString()
      } catch (_: Throwable) {
        trimmedLocation
      }
    }

    private fun effectivePort(uri: URI): Int {
      if (uri.port > 0) return uri.port
      return if (uri.scheme.equals("https", ignoreCase = true)) 443 else 80
    }
  }

  private data class StreamTarget(
    val remoteUrl: String,
    val username: String?,
    val password: String?,
    val ext: String,
    val createdAtMs: Long = System.currentTimeMillis()
  )

  private val targets = ConcurrentHashMap<String, StreamTarget>()
  private val startLock = Any()

  @Volatile
  private var serverSocket: ServerSocket? = null

  @Volatile
  private var port: Int = -1

  @Volatile
  private var running = false

  private var acceptThread: Thread? = null
  private var workerPool: ExecutorService? = null

  private val proxyClient: OkHttpClient by lazy { clientProvider() }

  /**
   * Registers a remote WebDAV HTTP/HTTPS stream and returns an ASCII loopback URL suitable for
   * Android `MediaPlayer.setDataSource(String)`, or `null` if the local socket cannot bind.
   */
  fun registerStream(
    remoteUrl: String,
    username: String?,
    password: String?
  ): String? {
    if (!ensureStarted()) return null
    val cleanExt = remoteUrl
      .substringBefore('?')
      .substringBefore('#')
      .substringAfterLast('.', "mp3")
      .lowercase(Locale.US)
      .filter { it.isLetterOrDigit() }
      .take(6)
      .ifBlank { "mp3" }

    val token = UUID.randomUUID().toString().replace("-", "").take(12)
    pruneOldTargets()
    targets[token] = StreamTarget(
      remoteUrl = remoteUrl,
      username = username,
      password = password,
      ext = cleanExt
    )
    return "http://127.0.0.1:$port/stream/$token.$cleanExt"
  }

  fun shutdown() {
    synchronized(startLock) {
      running = false
      try {
        serverSocket?.close()
      } catch (_: Throwable) {
      }
      serverSocket = null
      port = -1
      try {
        workerPool?.shutdownNow()
      } catch (_: Throwable) {
      }
      workerPool = null
      acceptThread = null
      targets.clear()
    }
  }

  private fun ensureStarted(): Boolean {
    if (running && serverSocket?.isClosed == false && port > 0) return true
    synchronized(startLock) {
      if (running && serverSocket?.isClosed == false && port > 0) return true
      return try {
        val sock = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        serverSocket = sock
        port = sock.localPort
        running = true
        val pool = ThreadPoolExecutor(
          2,
          8,
          30L,
          TimeUnit.SECONDS,
          LinkedBlockingQueue(32),
          { runnable ->
            Thread(runnable, "SonpickProxyWorker").apply { isDaemon = true }
          },
          ThreadPoolExecutor.DiscardOldestPolicy()
        ).apply {
          allowCoreThreadTimeOut(true)
        }
        workerPool = pool
        val thread = Thread({ acceptLoop(sock, pool) }, "SonpickProxyAccept").apply {
          isDaemon = true
          start()
        }
        acceptThread = thread
        Log.d(TAG, "Started loopback WebDAV audio proxy on 127.0.0.1:$port")
        true
      } catch (e: Throwable) {
        Log.w(TAG, "Failed to start loopback WebDAV audio proxy: ${e.message}")
        running = false
        serverSocket = null
        port = -1
        false
      }
    }
  }

  private fun pruneOldTargets() {
    if (targets.size < MAX_REGISTERED_TOKENS) return
    val oldestKeys = targets.entries
      .sortedBy { it.value.createdAtMs }
      .take(targets.size - MAX_REGISTERED_TOKENS + 4)
      .map { it.key }
    oldestKeys.forEach { targets.remove(it) }
  }

  private fun acceptLoop(sock: ServerSocket, pool: ExecutorService) {
    while (running && !sock.isClosed) {
      try {
        val clientSocket = sock.accept()
        pool.execute { handleClientSocket(clientSocket) }
      } catch (_: IOException) {
        if (!running) break
      } catch (e: Throwable) {
        Log.w(TAG, "Proxy accept error: ${e.message}")
      }
    }
  }

  private fun handleClientSocket(socket: Socket) {
    try {
      socket.soTimeout = 15_000
      try {
        socket.tcpNoDelay = true
      } catch (_: Throwable) {}
      val input = BufferedInputStream(socket.getInputStream())
      val output = BufferedOutputStream(socket.getOutputStream())

      val requestLine = readAsciiLine(input) ?: return
      val parts = requestLine.split(' ')
      if (parts.size < 2) {
        writeSimpleError(output, 400, "Bad Request")
        return
      }
      val method = parts[0].uppercase(Locale.US)
      val reqPath = parts[1]

      var rangeHeader: String? = null
      while (true) {
        val headerLine = readAsciiLine(input) ?: break
        if (headerLine.isEmpty()) break
        val colonIdx = headerLine.indexOf(':')
        if (colonIdx > 0) {
          val key = headerLine.substring(0, colonIdx).trim()
          if (key.equals("Range", ignoreCase = true)) {
            rangeHeader = headerLine.substring(colonIdx + 1).trim()
          }
        }
      }

      if (method != "GET" && method != "HEAD") {
        writeSimpleError(output, 405, "Method Not Allowed")
        return
      }

      val token = extractTokenFromPath(reqPath)
      val target = token?.let { targets[it] }
      if (target == null) {
        writeSimpleError(output, 404, "Not Found")
        return
      }

      forwardUpstream(
        method = method,
        target = target,
        rangeHeader = rangeHeader,
        output = output
      )
    } catch (_: IOException) {
      // Client disconnected (normal during seek/track skip)
    } catch (e: Throwable) {
      Log.w(TAG, "Proxy request handling failed: ${e.message}")
    } finally {
      try {
        socket.close()
      } catch (_: Throwable) {
      }
    }
  }

  private fun forwardUpstream(
    method: String,
    target: StreamTarget,
    rangeHeader: String?,
    output: BufferedOutputStream
  ) {
    val authHeader = buildBasicAuthHeader(target.username, target.password)
    var currentUrl = target.remoteUrl
    var redirects = 0

    while (redirects <= MAX_REDIRECTS) {
      val reqBuilder = Request.Builder()
        .url(currentUrl)
        .header("User-Agent", "Sonpick-CarAudio/2.0 (Android Automotive; OkHttp)")
        .header("Accept", "*/*")
        .header("Accept-Encoding", "identity")

      if (rangeHeader != null) {
        reqBuilder.header("Range", rangeHeader)
      }
      if (authHeader != null && isSameOriginHost(target.remoteUrl, currentUrl)) {
        reqBuilder.header("Authorization", authHeader)
      }

      if (method == "HEAD") {
        reqBuilder.head()
      } else {
        reqBuilder.get()
      }

      proxyClient.newCall(reqBuilder.build()).execute().use { response ->
        val code = response.code
        if (code in setOf(301, 302, 303, 307, 308)) {
          val location = response.header("Location")
          if (!location.isNullOrBlank()) {
            currentUrl = resolveRedirectUrl(currentUrl, location)
            redirects++
            return@use
          }
        }

        val statusText = response.message.ifBlank { if (code == 206) "Partial Content" else "OK" }
        val mimeType = inferAudioMimeType(target.remoteUrl, response.header("Content-Type"))
        val contentLength = response.header("Content-Length")
        val contentRange = response.header("Content-Range")
        val acceptRanges = response.header("Accept-Ranges") ?: "bytes"

        val headerBuilder = StringBuilder(256)
        headerBuilder.append("HTTP/1.1 ").append(code).append(' ').append(statusText).append("\r\n")
        headerBuilder.append("Content-Type: ").append(mimeType).append("\r\n")
        headerBuilder.append("Accept-Ranges: ").append(acceptRanges).append("\r\n")
        if (!contentLength.isNullOrBlank()) {
          headerBuilder.append("Content-Length: ").append(contentLength).append("\r\n")
        }
        if (!contentRange.isNullOrBlank()) {
          headerBuilder.append("Content-Range: ").append(contentRange).append("\r\n")
        }
        headerBuilder.append("Connection: close\r\n\r\n")

        output.write(headerBuilder.toString().toByteArray(Charsets.ISO_8859_1))
        output.flush()

        if (method == "GET") {
          val bodyStream = response.body?.byteStream()
          if (bodyStream != null) {
            val buffer = ByteArray(STREAM_BUFFER_BYTES)
            while (true) {
              val read = bodyStream.read(buffer)
              if (read <= 0) break
              output.write(buffer, 0, read)
            }
            output.flush()
          }
        }
        return
      }
    }

    writeSimpleError(output, 502, "Too Many Redirects")
  }

  private fun extractTokenFromPath(reqPath: String): String? {
    val clean = reqPath.substringBefore('?').trimStart('/')
    if (!clean.startsWith("stream/")) return null
    val filePart = clean.removePrefix("stream/")
    val token = filePart.substringBefore('.')
    return token.takeIf { it.isNotBlank() }
  }

  private fun readAsciiLine(input: InputStream): String? {
    val sb = StringBuilder(128)
    var sawAny = false
    while (true) {
      val b = input.read()
      if (b == -1) {
        return if (sawAny) sb.toString() else null
      }
      sawAny = true
      if (b == '\n'.code) break
      if (b != '\r'.code) {
        sb.append(b.toChar())
        if (sb.length > 4096) break
      }
    }
    return sb.toString()
  }

  private fun writeSimpleError(output: BufferedOutputStream, code: Int, message: String) {
    val resp = "HTTP/1.1 $code $message\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
    output.write(resp.toByteArray(Charsets.ISO_8859_1))
    output.flush()
  }
}
