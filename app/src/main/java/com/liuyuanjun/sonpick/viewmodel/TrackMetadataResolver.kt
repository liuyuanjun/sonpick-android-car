package com.liuyuanjun.sonpick.viewmodel

import com.liuyuanjun.sonpick.CarApplication
import com.liuyuanjun.sonpick.engine.CarGaplessPreloadEngine
import com.liuyuanjun.sonpick.lyric.LrcParser
import com.liuyuanjun.sonpick.model.LyricLine
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.model.WebDavConfig
import com.liuyuanjun.sonpick.scanner.LocalMediaScanner
import com.liuyuanjun.sonpick.scanner.WebDavRecursiveScanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.Collections
import java.util.concurrent.TimeUnit

/**
 * Resolves per-track WebDAV credentials (supporting multi-server setups), on-demand lyrics
 * (offline LRC cache, WebDAV sibling `.lrc`, local sibling `.lrc`/`.txt`, embedded audio tags),
 * and album cover art extraction/caching.
 */
internal class TrackMetadataResolver(
  private val scope: CoroutineScope,
  private val preloadEngineProvider: () -> CarGaplessPreloadEngine?,
  private val localScannerProvider: () -> LocalMediaScanner?,
  private val cloudScannerProvider: () -> WebDavRecursiveScanner?
) {

  private val lyricHttpClient: OkHttpClient by lazy {
    CarApplication.sharedHttpClient.newBuilder()
      .connectTimeout(6, TimeUnit.SECONDS)
      .readTimeout(8, TimeUnit.SECONDS)
      .build()
  }

  private var lyricFetchJob: Job? = null
  private var coverFetchJob: Job? = null
  private var libraryCoverPrefetchJob: Job? = null
  private var activeCoverFetchTrackId: String? = null
  private val attemptedCoverTrackIds = Collections.synchronizedSet(mutableSetOf<String>())
  private val inFlightCoverTrackIds = Collections.synchronizedSet(mutableSetOf<String>())
  private val standardVisibleCoverSemaphore = kotlinx.coroutines.sync.Semaphore(permits = 3)
  private val liteVisibleCoverSemaphore = kotlinx.coroutines.sync.Semaphore(permits = 1)

  fun clearAttemptedCovers() {
    attemptedCoverTrackIds.clear()
  }

  fun cancelPrefetch() {
    libraryCoverPrefetchJob?.cancel()
  }

  fun cancelAll() {
    lyricFetchJob?.cancel()
    coverFetchJob?.cancel()
    libraryCoverPrefetchJob?.cancel()
  }

  fun hasValidLocalCover(coverUrl: String?): Boolean {
    if (coverUrl.isNullOrBlank()) return false
    if (coverUrl.startsWith("http://", ignoreCase = true) ||
      coverUrl.startsWith("https://", ignoreCase = true) ||
      coverUrl.startsWith("content://", ignoreCase = true)
    ) {
      return false
    }
    return try {
      val file = File(coverUrl.removePrefix("file://"))
      file.exists() && file.length() > 64L
    } catch (_: Throwable) {
      false
    }
  }

  fun fetchAndCacheTrackCoverArt(
    item: MediaItem,
    config: WebDavConfig?,
    onCoverResolved: (trackId: String, localCoverPath: String) -> Unit
  ) {
    if (coverFetchJob?.isActive == true && activeCoverFetchTrackId == item.id) return

    coverFetchJob?.cancel()
    activeCoverFetchTrackId = item.id
    coverFetchJob = scope.launch {
      try {
        val resolvedLocalCover = withContext(Dispatchers.IO) {
          if (hasValidLocalCover(item.coverUrl)) return@withContext null
          preloadEngineProvider()?.resolveAndCacheTrackCover(
            mediaItem = item,
            serverUsername = config?.username,
            serverPassword = config?.password
          )
        }
        attemptedCoverTrackIds.add(item.id)
        if (!resolvedLocalCover.isNullOrBlank()) {
          cloudScannerProvider()?.updateTrackCoverUrl(item.id, resolvedLocalCover)
          onCoverResolved(item.id, resolvedLocalCover)
        }
      } catch (_: Throwable) {
      } finally {
        if (activeCoverFetchTrackId == item.id) {
          activeCoverFetchTrackId = null
        }
      }
    }
  }

  /**
   * Bounded on-demand cover loader triggered when a WebDAV track/album/artist card scrolls
   * into view without a local cached cover. Runs with strict concurrency caps (1 in Lite mode,
   * 3 in Standard mode) and deduplication so scrolling remains fluid on fnOS / WebDAV NAS.
   */
  fun enqueueVisibleTrackCover(
    item: MediaItem,
    isLiteMode: Boolean,
    configResolver: (MediaItem) -> WebDavConfig?,
    onCoverResolved: (trackId: String, localCoverPath: String) -> Unit
  ) {
    if (item.id.isBlank() || item.isVideo || item.source != MediaSource.WEBDAV) return
    if (hasValidLocalCover(item.coverUrl)) return
    if (attemptedCoverTrackIds.contains(item.id)) return
    if (!inFlightCoverTrackIds.add(item.id)) return

    val engine = preloadEngineProvider()
    if (engine == null) {
      inFlightCoverTrackIds.remove(item.id)
      return
    }

    val gate = if (isLiteMode) liteVisibleCoverSemaphore else standardVisibleCoverSemaphore
    scope.launch {
      try {
        gate.acquire()
        try {
          if (attemptedCoverTrackIds.contains(item.id) || hasValidLocalCover(item.coverUrl)) {
            return@launch
          }
          val config = configResolver(item)
          val resolvedCover = withContext(Dispatchers.IO) {
            engine.resolveAndCacheTrackCover(
              mediaItem = item,
              serverUsername = config?.username,
              serverPassword = config?.password
            )
          }
          attemptedCoverTrackIds.add(item.id)
          if (!resolvedCover.isNullOrBlank()) {
            cloudScannerProvider()?.updateTrackCoverUrl(item.id, resolvedCover)
            onCoverResolved(item.id, resolvedCover)
          }
          if (isLiteMode) delay(90)
        } finally {
          gate.release()
        }
      } catch (_: Throwable) {
      } finally {
        inFlightCoverTrackIds.remove(item.id)
      }
    }
  }

  fun prefetchMissingCloudCovers(
    isLiteMode: Boolean,
    mediaListProvider: () -> List<MediaItem>,
    configResolver: (MediaItem) -> WebDavConfig?,
    onCoverResolved: (trackId: String, localCoverPath: String) -> Unit
  ) {
    // In Lite Performance Mode, skip proactive background library prefetching to conserve RAM/flash/network;
    // visible scrolling items and active/next tracks still load covers on demand via enqueueVisibleTrackCover.
    if (isLiteMode) {
      libraryCoverPrefetchJob?.cancel()
      return
    }
    val engine = preloadEngineProvider() ?: return
    if (libraryCoverPrefetchJob?.isActive == true) return

    val maxPrefetchBudget = 60
    val pacingDelayMs = 100L

    libraryCoverPrefetchJob = scope.launch {
      var prefetchedCount = 0
      val attemptedAlbumKeys = mutableSetOf<String>()
      while (isActive && prefetchedCount < maxPrefetchBudget) {
        try {
          val snapshot = mediaListProvider()
          val nextCandidate = withContext(Dispatchers.IO) {
            selectNextAlbumFirstCoverCandidate(snapshot, attemptedAlbumKeys)
          } ?: break

          val albumKey = buildAlbumCoverGroupKey(nextCandidate)
          if (albumKey != null) attemptedAlbumKeys.add(albumKey)

          val config = configResolver(nextCandidate)
          attemptedCoverTrackIds.add(nextCandidate.id)
          prefetchedCount++
          val resolvedCover = withContext(Dispatchers.IO) {
            engine.resolveAndCacheTrackCover(
              mediaItem = nextCandidate,
              serverUsername = config?.username,
              serverPassword = config?.password
            )
          }
          if (!resolvedCover.isNullOrBlank()) {
            cloudScannerProvider()?.updateTrackCoverUrl(nextCandidate.id, resolvedCover)
            onCoverResolved(nextCandidate.id, resolvedCover)
          }
          delay(pacingDelayMs)
        } catch (_: Throwable) {
          break
        }
      }
    }
  }

  private fun selectNextAlbumFirstCoverCandidate(
    snapshot: List<MediaItem>,
    attemptedAlbumKeys: Set<String>
  ): MediaItem? {
    val albumsWithLocalCover = HashSet<String>()
    for (item in snapshot) {
      if (item.source == MediaSource.WEBDAV && !item.isVideo && hasValidLocalCover(item.coverUrl)) {
        buildAlbumCoverGroupKey(item)?.let { albumsWithLocalCover.add(it) }
      }
    }

    // Pass 1: One representative per album that currently has NO local cover at all
    val albumRep = snapshot.firstOrNull { item ->
      if (item.source != MediaSource.WEBDAV || item.isVideo) return@firstOrNull false
      if (attemptedCoverTrackIds.contains(item.id) || inFlightCoverTrackIds.contains(item.id)) return@firstOrNull false
      if (hasValidLocalCover(item.coverUrl)) return@firstOrNull false
      val albumKey = buildAlbumCoverGroupKey(item) ?: return@firstOrNull false
      !albumsWithLocalCover.contains(albumKey) && !attemptedAlbumKeys.contains(albumKey)
    }
    if (albumRep != null) return albumRep

    // Pass 2: Remaining individual WebDAV tracks without local covers
    return snapshot.firstOrNull { item ->
      item.source == MediaSource.WEBDAV &&
        !item.isVideo &&
        !attemptedCoverTrackIds.contains(item.id) &&
        !inFlightCoverTrackIds.contains(item.id) &&
        !hasValidLocalCover(item.coverUrl)
    }
  }



  fun fetchLyrics(
    item: MediaItem,
    config: WebDavConfig?,
    onLyricsResolved: (trackId: String, lyrics: List<LyricLine>) -> Unit
  ) {
    lyricFetchJob?.cancel()
    lyricFetchJob = scope.launch {
      try {
        val preloadEngine = preloadEngineProvider()
        // 1. Check local offline LRC cache first for zero-network / tunnel resilience
        val cachedLrcText = withContext(Dispatchers.IO) { preloadEngine?.getCachedLrc(item.id) }
        if (!cachedLrcText.isNullOrBlank()) {
          val offlineParsed = LrcParser.parse(cachedLrcText)
          if (offlineParsed.isNotEmpty()) {
            onLyricsResolved(item.id, offlineParsed)
            return@launch
          }
        }

        val parsedLyrics = withContext(Dispatchers.IO) {
          // 1b. Local / USB file lazy lyric resolution (sibling .lrc/.txt + embedded tags)
          if (item.source != MediaSource.WEBDAV &&
            item.mediaUrl.isNotBlank() &&
            !item.mediaUrl.startsWith("http://", true) &&
            !item.mediaUrl.startsWith("https://", true) &&
            !item.mediaUrl.startsWith("content://", true)
          ) {
            val localFile = File(item.mediaUrl.removePrefix("file://"))
            val localLyrics = localScannerProvider()?.resolveLyricsForFile(localFile).orEmpty()
            if (localLyrics.isNotEmpty()) {
              return@withContext localLyrics
            }
          }

          // 2. Priority A: Sibling .lrc file indexed in SQLite (lrcUrl) or direct same-name .lrc probe
          val candidateLrcUrls = buildList {
            if (!item.lrcUrl.isNullOrBlank()) add(item.lrcUrl)
            if (item.source == MediaSource.WEBDAV && item.mediaUrl.contains('.')) {
              val fallbackSiblingUrl = item.mediaUrl.substringBeforeLast('.') + ".lrc"
              if (fallbackSiblingUrl != item.lrcUrl) add(fallbackSiblingUrl)
            }
          }

          for (candidateUrl in candidateLrcUrls) {
            try {
              val requestBuilder = Request.Builder()
                .url(candidateUrl)
                .header("User-Agent", "Sonpick/2.0 (Android Automotive)")
              if (config != null && (config.username.isNotBlank() || config.password.isNotBlank())) {
                val creds = Credentials.basic(config.username.trim(), config.password, Charsets.UTF_8)
                requestBuilder.header("Authorization", creds)
              }
              lyricHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                if (response.isSuccessful) {
                  val rawBytes = response.body?.bytes() ?: ByteArray(0)
                  val bodyText = LrcParser.decodeLrcBytes(rawBytes)
                  val parsed = LrcParser.parse(bodyText)
                  if (parsed.isNotEmpty()) {
                    preloadEngine?.saveCachedLrc(item.id, bodyText)
                    return@withContext parsed
                  }
                }
              }
            } catch (_: Throwable) {}
          }

          // 3. Priority B: Pure-Kotlin Embedded Audio Lyrics (MP3 ID3v2 USLT/ULT, FLAC VORBIS_COMMENT, M4A ©lyr)
          val localPath = item.localCachedPath?.takeIf { it.isNotBlank() }
            ?: preloadEngine?.getCachedFilePath(item.id)
            ?: item.mediaUrl.takeIf { !it.startsWith("http://", true) && !it.startsWith("https://", true) && !it.startsWith("content://", true) }
          if (!localPath.isNullOrBlank()) {
            val localFile = File(localPath.removePrefix("file://"))
            val embeddedText = LrcParser.extractEmbeddedLyricsFromFile(localFile)
            if (!embeddedText.isNullOrBlank()) {
              val parsed = LrcParser.parse(embeddedText)
              if (parsed.isNotEmpty()) {
                preloadEngine?.saveCachedLrc(item.id, embeddedText)
                return@withContext parsed
              }
            }
          }

          // 3b. Check remote WebDAV audio header via lightweight HTTP Range (first 256KB)
          if (item.source == MediaSource.WEBDAV &&
            (item.mediaUrl.startsWith("http://", true) || item.mediaUrl.startsWith("https://", true))
          ) {
            try {
              val rangeReq = Request.Builder()
                .url(item.mediaUrl)
                .header("User-Agent", "Sonpick/2.0 (Android Automotive)")
                .header("Range", "bytes=0-262143")
              if (config != null && (config.username.isNotBlank() || config.password.isNotBlank())) {
                val creds = Credentials.basic(config.username.trim(), config.password, Charsets.UTF_8)
                rangeReq.header("Authorization", creds)
              }
              lyricHttpClient.newCall(rangeReq.build()).execute().use { response ->
                if (response.isSuccessful || response.code == 206) {
                  val headerBytes = response.body?.bytes() ?: ByteArray(0)
                  val embeddedText = LrcParser.extractEmbeddedLyricsFromBytes(headerBytes)
                  if (!embeddedText.isNullOrBlank()) {
                    val parsed = LrcParser.parse(embeddedText)
                    if (parsed.isNotEmpty()) {
                      preloadEngine?.saveCachedLrc(item.id, embeddedText)
                      return@withContext parsed
                    }
                  }
                }
              }
            } catch (_: Throwable) {}
          }

          emptyList()
        }

        if (parsedLyrics.isNotEmpty()) {
          onLyricsResolved(item.id, parsedLyrics)
        }
      } catch (_: Throwable) {}
    }
  }

  companion object {
    internal fun buildAlbumCoverGroupKey(item: MediaItem): String? {
      val album = item.album.trim()
      if (album.isBlank() ||
        album.equals("未知专辑", ignoreCase = true) ||
        album.equals("单曲", ignoreCase = true) ||
        album.equals("私有云专辑", ignoreCase = true) ||
        album.equals("Unknown Album", ignoreCase = true) ||
        album.equals("Single", ignoreCase = true) ||
        album.equals("Private Cloud Album", ignoreCase = true)
      ) {
        return null
      }
      val artist = item.artist.trim().lowercase()
      return "$artist||${album.lowercase()}"
    }

    /**
     * Resolves the best matching WebDAV config for `targetUrl` from `savedConfigs`
     * (longest base URL prefix match -> same host match -> active config fallback).
     */
    fun resolveConfigForUrl(
      targetUrl: String,
      savedConfigs: List<WebDavConfig>,
      activeConfig: WebDavConfig?
    ): WebDavConfig? {
      if (targetUrl.isBlank()) return activeConfig ?: savedConfigs.firstOrNull()
      val prefixMatch = savedConfigs
        .filter { cfg ->
          val base = cfg.url.trim().trimEnd('/')
          base.isNotEmpty() && targetUrl.startsWith(base, ignoreCase = true)
        }
        .maxByOrNull { it.url.trim().trimEnd('/').length }
      if (prefixMatch != null) return prefixMatch

      val targetHost = targetUrl.substringAfter("://", "").substringBefore("/").substringBefore(":").trim()
      if (targetHost.isNotEmpty()) {
        if (activeConfig != null &&
          activeConfig.url.substringAfter("://", "").substringBefore("/").substringBefore(":").trim()
            .equals(targetHost, ignoreCase = true)
        ) {
          return activeConfig
        }
        val hostMatch = savedConfigs.firstOrNull {
          it.url.substringAfter("://", "").substringBefore("/").substringBefore(":").trim()
            .equals(targetHost, ignoreCase = true)
        }
        if (hostMatch != null) return hostMatch
      }
      return activeConfig ?: savedConfigs.firstOrNull()
    }
  }
}
