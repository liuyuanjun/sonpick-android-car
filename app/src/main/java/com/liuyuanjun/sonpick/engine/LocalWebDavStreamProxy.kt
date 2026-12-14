package com.liuyuanjun.sonpick.engine

import android.util.Base64
import android.util.Log
import com.liuyuanjun.sonpick.CarApplication
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.Collections
import java.util.LinkedHashMap
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.ExecutorService
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * Lightweight loopback HTTP/1.1 audio streaming proxy (`127.0.0.1:<ephemeralPort>`) backed by
 * [CarApplication.sharedHttpClient] (OkHttp).
 *
 * Solves real-world Android Automotive `MediaPlayer error (1/-2147483648)` failures and minimizes
 * WebDAV connection latency on Android 5.0–15 head units:
 * 1. Self-signed / LAN NAS HTTPS certificates (fnOS, Synology, QNAP, Alist/OpenList).
 * 2. Legacy Android TLS 1.2/1.3 & missing root CA stores.
 * 3. Cross-origin 302/307 cloud storage redirects (strips WebDAV Basic Auth when host changes
 *    so OSS/115/Quark/AliyunDrive endpoints do not reject requests with HTTP 400/403) plus
 *    short-lived final redirect URL caching with automatic 401/403/404/410 stale-link recovery.
 * 4. Chunked upstream HTTP Range (`206 Partial Content`) fetching (256 KB initial probe chunk +
 *    512 KB streaming chunks) so every completed upstream response body is fully drained and
 *    100% recycled back into OkHttp's TCP/TLS `ConnectionPool` even when Stagefright probes,
 *    seeks, or skips tracks mid-stream.
 * 5. Lightweight bounded in-memory head prefetch cache (up to 4 tracks × 256 KB = 1 MB max) so
 *    next-track audio headers & initial frames serve in <1 ms with zero extra upstream handshakes.
 * 6. Clean ASCII loopback URL with format extension (prevents Stagefright choking on CJK/space URLs).
 */
class LocalWebDavStreamProxy(
  private val clientProvider: () -> OkHttpClient = {
    CarApplication.sharedHttpClient.newBuilder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .followRedirects(false)
      .followSslRedirects(false)
      .build()
  },
  private val nowMsProvider: () -> Long = { System.currentTimeMillis() },
  internal val initialChunkBytes: Int = DEFAULT_INITIAL_CHUNK_BYTES,
  internal val streamChunkBytes: Int = DEFAULT_STREAM_CHUNK_BYTES
) {

  internal data class ParsedClientRange(
    val start: Long,
    val end: Long? // null means open-ended (`bytes=start-`)
  )

  internal data class ParsedContentRange(
    val start: Long,
    val end: Long,
    val totalLength: Long? // null when server returns `bytes start-end/*`
  )

  private data class RedirectCacheEntry(
    val resolvedUrl: String,
    val expiresAtMs: Long
  )

  private data class HeadCacheEntry(
    val bytes: ByteArray,
    val totalLength: Long?,
    val mimeType: String,
    val acceptRanges: Boolean,
    val cachedAtMs: Long
  )

  private data class UpstreamResponseHandle(
    val response: Response,
    val finalUrl: String,
    val usedCachedRedirect: Boolean
  )

  companion object {
    private const val TAG = "LocalWebDavProxy"
    private const val MAX_REDIRECTS = 6
    private const val STREAM_BUFFER_BYTES = 16 * 1024
    private const val MAX_REGISTERED_TOKENS = 24
    private const val MAX_REDIRECT_CACHE_ENTRIES = 24
    private const val REDIRECT_CACHE_TTL_MS = 3 * 60 * 1000L // 3 minutes
    private const val HEAD_CACHE_TTL_MS = 10 * 60 * 1000L // 10 minutes
    private const val MAX_HEAD_CACHE_ENTRIES = 4
    internal const val DEFAULT_INITIAL_CHUNK_BYTES = 256 * 1024 // 256 KB probe/head chunk
    internal const val DEFAULT_STREAM_CHUNK_BYTES = 512 * 1024 // 512 KB steady streaming chunk

    private val activeInstances = CopyOnWriteArraySet<LocalWebDavStreamProxy>()

    /**
     * Releases transient in-memory audio head prefetch buffers across active proxy instances
     * when Android signals memory pressure (`onTrimMemory` / `onLowMemory`).
     */
    fun trimMemoryCaches() {
      activeInstances.forEach { instance ->
        try {
          instance.clearHeadCache()
        } catch (_: Throwable) {
        }
      }
    }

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

    internal fun parseClientRange(rangeHeader: String?): ParsedClientRange? {
      if (rangeHeader.isNullOrBlank()) return null
      val trimmed = rangeHeader.trim()
      if (!trimmed.startsWith("bytes=", ignoreCase = true)) return null
      val spec = trimmed.substring(6).trim()
      // Multi-range requests (comma-separated) or suffix ranges (`bytes=-500`) pass through directly
      if (spec.contains(',') || spec.startsWith("-")) return null
      val dashIdx = spec.indexOf('-')
      if (dashIdx <= 0) return null
      val start = spec.substring(0, dashIdx).trim().toLongOrNull() ?: return null
      if (start < 0L) return null
      val endPart = spec.substring(dashIdx + 1).trim()
      val end = if (endPart.isEmpty()) null else {
        val parsed = endPart.toLongOrNull() ?: return null
        if (parsed < start) return null
        parsed
      }
      return ParsedClientRange(start = start, end = end)
    }

    internal fun parseContentRange(contentRangeHeader: String?): ParsedContentRange? {
      if (contentRangeHeader.isNullOrBlank()) return null
      val trimmed = contentRangeHeader.trim()
      if (!trimmed.startsWith("bytes ", ignoreCase = true)) return null
      val body = trimmed.substring(6).trim()
      val slashIdx = body.indexOf('/')
      if (slashIdx <= 0) return null
      val rangePart = body.substring(0, slashIdx).trim()
      val totalPart = body.substring(slashIdx + 1).trim()
      val dashIdx = rangePart.indexOf('-')
      if (dashIdx <= 0) return null
      val start = rangePart.substring(0, dashIdx).trim().toLongOrNull() ?: return null
      val end = rangePart.substring(dashIdx + 1).trim().toLongOrNull() ?: return null
      if (start < 0L || end < start) return null
      val total = if (totalPart == "*") null else totalPart.toLongOrNull()?.takeIf { it > 0L }
      return ParsedContentRange(start = start, end = end, totalLength = total)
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
  private val redirectCache = ConcurrentHashMap<String, RedirectCacheEntry>()
  private val headCacheLock = Any()
  private val headCache: MutableMap<String, HeadCacheEntry> = object : LinkedHashMap<String, HeadCacheEntry>(8, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, HeadCacheEntry>?): Boolean {
      return size > MAX_HEAD_CACHE_ENTRIES
    }
  }
  private val inFlightPrefetches = Collections.synchronizedSet(mutableSetOf<String>())
  private val startLock = Any()

  @Volatile
  private var serverSocket: ServerSocket? = null

  @Volatile
  private var port: Int = -1

  @Volatile
  private var running = false

  private var acceptThread: Thread? = null
  private var workerPool: ExecutorService? = null
  private var prefetchPool: ExecutorService? = null

  private val proxyClient: OkHttpClient by lazy { clientProvider() }

  init {
    activeInstances.add(this)
  }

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

  /**
   * Asynchronously prefetches the first chunk (default 256 KB) of an upcoming WebDAV track to:
   * 1) Pre-warm OkHttp's TCP/TLS ConnectionPool for the WebDAV host;
   * 2) Resolve and cache any 302/307 cloud storage redirect URL;
   * 3) Populate the bounded in-memory head cache so MediaPlayer header probing & playback start
   *    with near-zero wait when the user swipes or advances to the next track.
   *
   * Skipped automatically when [isLiteMode] is true to conserve RAM & bandwidth on legacy head units.
   */
  fun prefetchStreamHead(
    remoteUrl: String,
    username: String?,
    password: String?,
    isLiteMode: Boolean = false
  ) {
    if (isLiteMode) return
    if (!remoteUrl.startsWith("http://", ignoreCase = true) &&
      !remoteUrl.startsWith("https://", ignoreCase = true)
    ) return
    if (getValidHeadCache(remoteUrl) != null) return
    if (!inFlightPrefetches.add(remoteUrl)) return

    val pool = ensurePrefetchPool()
    try {
      pool.execute {
        try {
          prefetchStreamHeadSync(remoteUrl, username, password)
        } finally {
          inFlightPrefetches.remove(remoteUrl)
        }
      }
    } catch (_: Throwable) {
      inFlightPrefetches.remove(remoteUrl)
    }
  }

  internal fun prefetchStreamHeadSync(
    remoteUrl: String,
    username: String?,
    password: String?
  ): Boolean {
    if (getValidHeadCache(remoteUrl) != null) return true
    val target = StreamTarget(
      remoteUrl = remoteUrl,
      username = username,
      password = password,
      ext = remoteUrl.substringBefore('?').substringAfterLast('.', "mp3")
    )
    val chunkEnd = (initialChunkBytes - 1).coerceAtLeast(0).toLong()
    val handle = executeUpstreamRequest(
      method = "GET",
      target = target,
      rangeHeader = "bytes=0-$chunkEnd"
    ) ?: return false

    return handle.response.use { response ->
      val code = response.code
      if (code != 206 && code != 200) return@use false
      val mimeType = inferAudioMimeType(remoteUrl, response.header("Content-Type"))
      val contentRange = parseContentRange(response.header("Content-Range"))
      val contentLength = response.header("Content-Length")?.toLongOrNull()
      val acceptRanges = code == 206 ||
        response.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true

      // Only cache bounded head bytes (never accidentally buffer an entire 40MB 200 OK file)
      val bodyStream = response.body?.byteStream() ?: return@use false
      if (code == 200 && (contentLength == null || contentLength > initialChunkBytes.toLong())) {
        // Upstream ignored Range and returned full file -> abort prefetch without buffering whole file
        return@use false
      }

      val maxRead = initialChunkBytes
      val baos = ByteArrayOutputStream(minOf(maxRead, contentLength?.toInt() ?: maxRead).coerceAtLeast(1024))
      val buf = ByteArray(STREAM_BUFFER_BYTES)
      while (baos.size() < maxRead) {
        val toRead = minOf(buf.size, maxRead - baos.size())
        val n = bodyStream.read(buf, 0, toRead)
        if (n <= 0) break
        baos.write(buf, 0, n)
      }
      val bytes = baos.toByteArray()
      if (bytes.isEmpty()) return@use false

      val totalLen = contentRange?.totalLength ?: if (code == 200) bytes.size.toLong() else contentLength
      putHeadCache(
        remoteUrl = remoteUrl,
        entry = HeadCacheEntry(
          bytes = bytes,
          totalLength = totalLen,
          mimeType = mimeType,
          acceptRanges = acceptRanges,
          cachedAtMs = nowMsProvider()
        )
      )
      true
    }
  }

  internal fun hasCachedHead(remoteUrl: String): Boolean = getValidHeadCache(remoteUrl) != null

  internal fun getCachedRedirectUrl(remoteUrl: String): String? = getValidRedirect(remoteUrl)?.resolvedUrl

  fun clearHeadCache() {
    synchronized(headCacheLock) {
      headCache.clear()
    }
  }

  fun shutdown() {
    activeInstances.remove(this)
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
      try {
        prefetchPool?.shutdownNow()
      } catch (_: Throwable) {
      }
      prefetchPool = null
      acceptThread = null
      targets.clear()
      redirectCache.clear()
      inFlightPrefetches.clear()
      clearHeadCache()
    }
  }

  private fun ensurePrefetchPool(): ExecutorService {
    prefetchPool?.let { if (!it.isShutdown) return it }
    synchronized(startLock) {
      prefetchPool?.let { if (!it.isShutdown) return it }
      val pool = ThreadPoolExecutor(
        1,
        2,
        20L,
        TimeUnit.SECONDS,
        LinkedBlockingQueue(8),
        { runnable ->
          Thread(runnable, "SonpickProxyPrefetch").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
          }
        },
        ThreadPoolExecutor.DiscardOldestPolicy()
      ).apply {
        allowCoreThreadTimeOut(true)
      }
      prefetchPool = pool
      return pool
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

  private fun pruneRedirectCache() {
    val now = nowMsProvider()
    val expired = redirectCache.entries.filter { it.value.expiresAtMs <= now }.map { it.key }
    expired.forEach { redirectCache.remove(it) }
    if (redirectCache.size < MAX_REDIRECT_CACHE_ENTRIES) return
    val oldest = redirectCache.entries
      .sortedBy { it.value.expiresAtMs }
      .take(redirectCache.size - MAX_REDIRECT_CACHE_ENTRIES + 4)
      .map { it.key }
    oldest.forEach { redirectCache.remove(it) }
  }

  private fun getValidRedirect(originUrl: String): RedirectCacheEntry? {
    val entry = redirectCache[originUrl] ?: return null
    if (entry.expiresAtMs <= nowMsProvider()) {
      redirectCache.remove(originUrl, entry)
      return null
    }
    return entry
  }

  private fun putRedirect(originUrl: String, resolvedUrl: String) {
    if (originUrl == resolvedUrl) return
    pruneRedirectCache()
    redirectCache[originUrl] = RedirectCacheEntry(
      resolvedUrl = resolvedUrl,
      expiresAtMs = nowMsProvider() + REDIRECT_CACHE_TTL_MS
    )
  }

  private fun getValidHeadCache(remoteUrl: String): HeadCacheEntry? {
    synchronized(headCacheLock) {
      val entry = headCache[remoteUrl] ?: return null
      if (nowMsProvider() - entry.cachedAtMs > HEAD_CACHE_TTL_MS) {
        headCache.remove(remoteUrl)
        return null
      }
      return entry
    }
  }

  private fun putHeadCache(remoteUrl: String, entry: HeadCacheEntry) {
    synchronized(headCacheLock) {
      headCache[remoteUrl] = entry
    }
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
    val cachedHead = getValidHeadCache(target.remoteUrl)

    // 1. Instant HEAD answer from prefetched metadata when available
    if (method == "HEAD") {
      if (cachedHead != null && cachedHead.totalLength != null) {
        writeResponseHeaders(
          output = output,
          code = 200,
          statusText = "OK",
          mimeType = cachedHead.mimeType,
          contentLength = cachedHead.totalLength.toString(),
          contentRange = null,
          acceptRanges = if (cachedHead.acceptRanges) "bytes" else "none"
        )
        return
      }
      forwardSinglePassUpstream(method = "HEAD", target = target, rangeHeader = rangeHeader, output = output)
      return
    }

    val parsedRange = parseClientRange(rangeHeader)

    // 2. Suffix / multi-range headers (e.g. `bytes=-128` for ID3v1 tail) -> single pass directly
    if (rangeHeader != null && parsedRange == null) {
      forwardSinglePassUpstream(method = "GET", target = target, rangeHeader = rangeHeader, output = output)
      return
    }

    val reqStart = parsedRange?.start ?: 0L
    val reqEnd = parsedRange?.end // null => open-ended to EOF

    // 3. Small bounded range request (<= streamChunkBytes)
    if (reqEnd != null && (reqEnd - reqStart + 1L) <= streamChunkBytes.toLong()) {
      // Serve directly from head cache in <1ms if completely covered
      if (cachedHead != null &&
        reqStart < cachedHead.bytes.size.toLong() &&
        reqEnd < cachedHead.bytes.size.toLong()
      ) {
        val len = (reqEnd - reqStart + 1L).toInt()
        val totalStr = cachedHead.totalLength?.toString() ?: "*"
        writeResponseHeaders(
          output = output,
          code = 206,
          statusText = "Partial Content",
          mimeType = cachedHead.mimeType,
          contentLength = len.toString(),
          contentRange = "bytes $reqStart-$reqEnd/$totalStr",
          acceptRanges = "bytes"
        )
        output.write(cachedHead.bytes, reqStart.toInt(), len)
        output.flush()
        return
      }
      forwardSinglePassUpstream(method = "GET", target = target, rangeHeader = rangeHeader, output = output)
      return
    }

    // 4. Open-ended or large GET -> chunked Range streaming so every upstream chunk drains to EOF
    //    and OkHttp returns the TCP/TLS connection cleanly to ConnectionPool on seek/skip/probe.
    streamInChunks(
      target = target,
      clientRequestedRange = parsedRange != null,
      reqStart = reqStart,
      reqEnd = reqEnd,
      cachedHead = cachedHead,
      output = output
    )
  }

  private fun streamInChunks(
    target: StreamTarget,
    clientRequestedRange: Boolean,
    reqStart: Long,
    reqEnd: Long?,
    cachedHead: HeadCacheEntry?,
    output: BufferedOutputStream
  ) {
    var nextOffset = reqStart
    var totalLength: Long? = cachedHead?.totalLength
    var headersWritten = false

    // 4a. Fast path: if head cache already covers reqStart AND knows totalLength, emit response
    //     headers + cached bytes immediately (<1ms) before issuing any network chunk request.
    if (cachedHead != null &&
      cachedHead.acceptRanges &&
      cachedHead.totalLength != null &&
      reqStart < cachedHead.bytes.size.toLong() &&
      reqStart < cachedHead.totalLength
    ) {
      val effectiveEnd = minOf(reqEnd ?: (cachedHead.totalLength - 1L), cachedHead.totalLength - 1L)
      val responseLen = (effectiveEnd - reqStart + 1L).coerceAtLeast(0L)
      writeResponseHeaders(
        output = output,
        code = if (clientRequestedRange) 206 else 200,
        statusText = if (clientRequestedRange) "Partial Content" else "OK",
        mimeType = cachedHead.mimeType,
        contentLength = responseLen.toString(),
        contentRange = if (clientRequestedRange) "bytes $reqStart-$effectiveEnd/${cachedHead.totalLength}" else null,
        acceptRanges = "bytes"
      )
      headersWritten = true

      val cachedSliceEnd = minOf(effectiveEnd, cachedHead.bytes.size.toLong() - 1L)
      val cachedSliceLen = (cachedSliceEnd - reqStart + 1L).toInt()
      if (cachedSliceLen > 0) {
        output.write(cachedHead.bytes, reqStart.toInt(), cachedSliceLen)
        output.flush()
        nextOffset = cachedSliceEnd + 1L
      }
      if (nextOffset > effectiveEnd) {
        return
      }
    }

    // 4b. Stream remaining bytes in bounded Range chunks so every chunk completes cleanly
    while (true) {
      val knownTotal = totalLength
      val effectiveEndLimit = when {
        knownTotal != null && reqEnd != null -> minOf(reqEnd, knownTotal - 1L)
        knownTotal != null -> knownTotal - 1L
        else -> reqEnd
      }
      if (effectiveEndLimit != null && nextOffset > effectiveEndLimit) {
        break
      }

      val desiredChunkSize = if (!headersWritten && nextOffset == 0L) {
        initialChunkBytes.toLong()
      } else {
        streamChunkBytes.toLong()
      }
      val chunkEnd = if (effectiveEndLimit != null) {
        minOf(nextOffset + desiredChunkSize - 1L, effectiveEndLimit)
      } else {
        nextOffset + desiredChunkSize - 1L
      }

      val handle = executeUpstreamRequest(
        method = "GET",
        target = target,
        rangeHeader = "bytes=$nextOffset-$chunkEnd"
      )
      if (handle == null) {
        if (!headersWritten) writeSimpleError(output, 502, "Too Many Redirects")
        return
      }

      var shouldContinue = false
      handle.response.use { response ->
        val code = response.code
        val mimeType = inferAudioMimeType(target.remoteUrl, response.header("Content-Type"))

        // Error response before headers were written -> forward status faithfully
        if (code !in 200..299) {
          if (!headersWritten) {
            writeSimpleError(output, code, response.message.ifBlank { "Upstream Error" })
          }
          return
        }

        // Upstream ignored Range and returned 200 OK full body on initial offset -> pass through cleanly
        if (code == 200) {
          if (!headersWritten) {
            val contentLength = response.header("Content-Length")
            writeResponseHeaders(
              output = output,
              code = 200,
              statusText = response.message.ifBlank { "OK" },
              mimeType = mimeType,
              contentLength = contentLength,
              contentRange = null,
              acceptRanges = response.header("Accept-Ranges") ?: "none"
            )
            headersWritten = true
            val bodyStream = response.body?.byteStream()
            if (bodyStream != null) {
              val skipResult = if (nextOffset > 0L) skipFully(bodyStream, nextOffset) else true
              if (skipResult) {
                val maxToCopy = reqEnd?.let { (it - nextOffset + 1L).coerceAtLeast(0L) }
                copyStream(bodyStream, output, maxToCopy)
              }
            }
          }
          return
        }

        // Standard 206 Partial Content chunk
        val contentRange = parseContentRange(response.header("Content-Range"))
        val chunkLengthHeader = response.header("Content-Length")?.toLongOrNull()
        if (totalLength == null && contentRange?.totalLength != null) {
          totalLength = contentRange.totalLength
        }

        if (!headersWritten) {
          val resolvedTotal = totalLength
          val effectiveEnd = when {
            resolvedTotal != null && reqEnd != null -> minOf(reqEnd, resolvedTotal - 1L)
            resolvedTotal != null -> resolvedTotal - 1L
            else -> reqEnd
          }
          val clientContentLength = if (effectiveEnd != null) {
            (effectiveEnd - reqStart + 1L).coerceAtLeast(0L).toString()
          } else {
            null
          }
          val clientContentRange = if (clientRequestedRange && effectiveEnd != null) {
            "bytes $reqStart-$effectiveEnd/${resolvedTotal?.toString() ?: "*"}"
          } else if (clientRequestedRange) {
            response.header("Content-Range")
          } else {
            null
          }
          writeResponseHeaders(
            output = output,
            code = if (clientRequestedRange) 206 else 200,
            statusText = if (clientRequestedRange) "Partial Content" else "OK",
            mimeType = mimeType,
            contentLength = clientContentLength,
            contentRange = clientContentRange,
            acceptRanges = response.header("Accept-Ranges") ?: "bytes"
          )
          headersWritten = true
        }

        val bodyStream = response.body?.byteStream() ?: return
        val captureHead = nextOffset == 0L && getValidHeadCache(target.remoteUrl) == null
        val headBuffer = if (captureHead) ByteArrayOutputStream(initialChunkBytes.coerceAtMost(256 * 1024)) else null

        // Drain chunk completely so OkHttp recycles the underlying TCP/TLS connection into ConnectionPool.
        // If the client socket disconnects mid-chunk during a small 256 KB head probe, finish draining
        // the small remainder into headBuffer so BOTH the head cache AND connection pool benefit!
        var bytesReadInChunk = 0L
        var clientWriteFailed = false
        val buffer = ByteArray(STREAM_BUFFER_BYTES)
        while (true) {
          val read = bodyStream.read(buffer)
          if (read <= 0) break
          bytesReadInChunk += read
          if (headBuffer != null && headBuffer.size() < initialChunkBytes) {
            val keep = minOf(read, initialChunkBytes - headBuffer.size())
            if (keep > 0) headBuffer.write(buffer, 0, keep)
          }
          if (!clientWriteFailed) {
            try {
              output.write(buffer, 0, read)
            } catch (_: IOException) {
              clientWriteFailed = true
              // If this wasn't the initial probe chunk, stop immediately so seek/skip is instant
              if (!captureHead) break
            }
          }
        }
        if (!clientWriteFailed) {
          try {
            output.flush()
          } catch (_: IOException) {
            clientWriteFailed = true
          }
        }

        if (headBuffer != null && headBuffer.size() > 0) {
          putHeadCache(
            remoteUrl = target.remoteUrl,
            entry = HeadCacheEntry(
              bytes = headBuffer.toByteArray(),
              totalLength = totalLength,
              mimeType = mimeType,
              acceptRanges = true,
              cachedAtMs = nowMsProvider()
            )
          )
        }

        if (clientWriteFailed || bytesReadInChunk <= 0L) {
          return
        }

        nextOffset += bytesReadInChunk

        // Stop if we reached known EOF or upstream returned fewer bytes than requested
        val expectedChunkLen = (chunkEnd - (nextOffset - bytesReadInChunk) + 1L)
        val reachedTotal = totalLength != null && nextOffset >= totalLength!!
        val reachedReqEnd = reqEnd != null && nextOffset > reqEnd
        val serverShortRead = chunkLengthHeader != null && chunkLengthHeader < expectedChunkLen
        shouldContinue = !reachedTotal && !reachedReqEnd && !serverShortRead
      }

      if (!shouldContinue) break
    }
  }

  private fun forwardSinglePassUpstream(
    method: String,
    target: StreamTarget,
    rangeHeader: String?,
    output: BufferedOutputStream
  ) {
    val handle = executeUpstreamRequest(
      method = method,
      target = target,
      rangeHeader = rangeHeader
    )
    if (handle == null) {
      writeSimpleError(output, 502, "Too Many Redirects")
      return
    }

    handle.response.use { response ->
      val code = response.code
      val statusText = response.message.ifBlank { if (code == 206) "Partial Content" else "OK" }
      val mimeType = inferAudioMimeType(target.remoteUrl, response.header("Content-Type"))
      val contentLength = response.header("Content-Length")
      val contentRange = response.header("Content-Range")
      val acceptRanges = response.header("Accept-Ranges") ?: "bytes"

      writeResponseHeaders(
        output = output,
        code = code,
        statusText = statusText,
        mimeType = mimeType,
        contentLength = contentLength,
        contentRange = contentRange,
        acceptRanges = acceptRanges
      )

      if (method == "GET") {
        val bodyStream = response.body?.byteStream()
        if (bodyStream != null) {
          copyStream(bodyStream, output, maxBytes = null)
        }
      }
    }
  }

  /**
   * Executes an upstream HTTP request with 302/307 redirect caching and automatic stale-link recovery.
   * Caller is responsible for closing `UpstreamResponseHandle.response`.
   */
  private fun executeUpstreamRequest(
    method: String,
    target: StreamTarget,
    rangeHeader: String?
  ): UpstreamResponseHandle? {
    val cachedRedirect = getValidRedirect(target.remoteUrl)
    if (cachedRedirect != null) {
      val cachedHandle = executeFollowingRedirects(
        method = method,
        originUrl = target.remoteUrl,
        startUrl = cachedRedirect.resolvedUrl,
        username = target.username,
        password = target.password,
        rangeHeader = rangeHeader,
        usedCachedRedirect = true
      )
      if (cachedHandle != null) {
        val code = cachedHandle.response.code
        // If signed cloud URL expired or was rejected, evict cache and transparently re-resolve from origin
        if (code == 401 || code == 403 || code == 404 || code == 410) {
          cachedHandle.response.close()
          redirectCache.remove(target.remoteUrl)
        } else {
          if (cachedHandle.finalUrl != target.remoteUrl) {
            putRedirect(target.remoteUrl, cachedHandle.finalUrl)
          }
          return cachedHandle
        }
      } else {
        redirectCache.remove(target.remoteUrl)
      }
    }

    val freshHandle = executeFollowingRedirects(
      method = method,
      originUrl = target.remoteUrl,
      startUrl = target.remoteUrl,
      username = target.username,
      password = target.password,
      rangeHeader = rangeHeader,
      usedCachedRedirect = false
    )
    if (freshHandle != null &&
      freshHandle.response.code in 200..299 &&
      freshHandle.finalUrl != target.remoteUrl
    ) {
      putRedirect(target.remoteUrl, freshHandle.finalUrl)
    }
    return freshHandle
  }

  private fun executeFollowingRedirects(
    method: String,
    originUrl: String,
    startUrl: String,
    username: String?,
    password: String?,
    rangeHeader: String?,
    usedCachedRedirect: Boolean
  ): UpstreamResponseHandle? {
    val authHeader = buildBasicAuthHeader(username, password)
    var currentUrl = startUrl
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
      if (authHeader != null && isSameOriginHost(originUrl, currentUrl)) {
        reqBuilder.header("Authorization", authHeader)
      }

      if (method == "HEAD") {
        reqBuilder.head()
      } else {
        reqBuilder.get()
      }

      val response = proxyClient.newCall(reqBuilder.build()).execute()
      val code = response.code
      if (code in setOf(301, 302, 303, 307, 308)) {
        val location = response.header("Location")
        if (!location.isNullOrBlank()) {
          response.close()
          currentUrl = resolveRedirectUrl(currentUrl, location)
          redirects++
          continue
        }
      }
      return UpstreamResponseHandle(
        response = response,
        finalUrl = currentUrl,
        usedCachedRedirect = usedCachedRedirect
      )
    }
    return null
  }

  private fun writeResponseHeaders(
    output: BufferedOutputStream,
    code: Int,
    statusText: String,
    mimeType: String,
    contentLength: String?,
    contentRange: String?,
    acceptRanges: String
  ) {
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
  }

  private fun copyStream(input: InputStream, output: BufferedOutputStream, maxBytes: Long?) {
    val buffer = ByteArray(STREAM_BUFFER_BYTES)
    var remaining = maxBytes ?: Long.MAX_VALUE
    while (remaining > 0L) {
      val toRead = minOf(buffer.size.toLong(), remaining).toInt()
      val read = input.read(buffer, 0, toRead)
      if (read <= 0) break
      output.write(buffer, 0, read)
      if (maxBytes != null) remaining -= read
    }
    output.flush()
  }

  private fun skipFully(input: InputStream, bytesToSkip: Long): Boolean {
    var remaining = bytesToSkip
    val discard = ByteArray(STREAM_BUFFER_BYTES)
    while (remaining > 0L) {
      val skipped = input.skip(remaining)
      if (skipped > 0L) {
        remaining -= skipped
      } else {
        val read = input.read(discard, 0, minOf(discard.size.toLong(), remaining).toInt())
        if (read <= 0) return false
        remaining -= read
      }
    }
    return true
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
