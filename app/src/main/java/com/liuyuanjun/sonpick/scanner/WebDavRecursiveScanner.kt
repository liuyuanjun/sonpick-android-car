package com.liuyuanjun.sonpick.scanner

import android.content.Context
import android.util.Log
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.data.db.CloudMusicRepository
import com.liuyuanjun.sonpick.data.db.CloudSyncDiffResult
import com.liuyuanjun.sonpick.data.db.IncrementalTrackDiffType
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.util.CarStrings
import com.liuyuanjun.sonpick.webdav.WebDavDirectoryResult
import com.liuyuanjun.sonpick.webdav.WebDavDirectoryService
import com.liuyuanjun.sonpick.webdav.WebDavResource
import android.os.Looper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.URI
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class CloudScanProgress(
  val isScanning: Boolean = false,
  val workerThreads: Int = 6,
  val activeWorkers: Int = 0,
  val scannedFolders: Int = 0,
  val totalSongsFound: Int = 0,
  val currentFolder: String = "",
  val message: String = "",
  val addedCount: Int = 0,
  val updatedCount: Int = 0,
  val deletedCount: Int = 0,
  val unchangedCount: Int = 0,
  val isTruncated: Boolean = false,
  val completionEventId: Long = 0L
)

/**
 * Multi-Threaded Incremental In-Car Private Cloud Media Scanner backed by Room SQLite.
 *
 * Key Capabilities:
 * 1. Multi-Threaded Concurrent PROPFIND Traversal:
 *    Uses a bounded coroutine worker pool (`Semaphore(concurrency)` on `Dispatchers.IO`, default 6 threads)
 *    to traverse artist/album directory trees in parallel waves.
 * 2. Incremental Fingerprint Diffing During Traversal:
 *    Preloads the SQLite snapshot (`etag`, `lastModified`, `contentLength`, `coverUrl`, `lrcUrl`)
 *    and skips redundant database writes for unchanged tracks while immediately inserting new tracks
 *    and updating modified tracks in real time.
 * 3. Post-Scan Atomic SQLite Reconciliation (`@Transaction`):
 *    Automatically compares all discovered remote URLs against the SQLite database upon scan completion,
 *    removing non-existent/deleted media items and inserting newly discovered files so SQLite stays
 *    100% synchronized with the remote WebDAV server.
 */
class WebDavRecursiveScanner(
  private val context: Context,
  private val repository: CloudMusicRepository = CloudMusicRepository.getInstance(context),
  private val defaultConcurrency: Int = DEFAULT_SCAN_CONCURRENCY,
  private val maxScanDepth: Int = MAX_SCAN_DEPTH,
  private val maxFoldersLimit: Int = MAX_FOLDERS_LIMIT,
  private val directoryLister: suspend (
    serverUrl: String,
    path: String,
    username: String,
    password: String
  ) -> WebDavDirectoryResult = { url, path, user, pass ->
    WebDavDirectoryService.listDirectory(url, path, user, pass)
  }
) {

  companion object {
    private const val TAG = "WebDavRecursiveScanner"
    private const val LEGACY_CACHE_DIR_NAME = "webdav_cloud_cache"
    const val DEFAULT_SCAN_CONCURRENCY = 6
    private const val MAX_SCAN_DEPTH = 12
    private const val MAX_FOLDERS_LIMIT = 5000
    private val completionEventCounter = java.util.concurrent.atomic.AtomicLong(0L)

    @Volatile
    private var instance: WebDavRecursiveScanner? = null

    fun getInstance(context: Context): WebDavRecursiveScanner {
      return instance ?: synchronized(this) {
        instance ?: WebDavRecursiveScanner(context.applicationContext).also { instance = it }
      }
    }
  }

  fun observeCachedLibrary(serverId: String): Flow<List<MediaItem>> {
    return repository.observeServerTracks(serverId)
  }

  suspend fun scanRecursive(
    serverUrl: String,
    rootPath: String = "/",
    username: String,
    password: String,
    serverId: String,
    concurrency: Int = defaultConcurrency,
    onProgress: (newBatch: List<MediaItem>, progress: CloudScanProgress) -> Unit
  ): List<MediaItem> = withContext(Dispatchers.IO) {
    val cleanBaseUrl = serverUrl.trim().trimEnd('/')
    val workerCount = concurrency.coerceIn(1, 16)
    val semaphore = Semaphore(workerCount)
    val progressMutex = Mutex()

    // 1. Load pre-scan SQLite snapshot for fast O(1) incremental fingerprint comparison
    val baselineSnapshot = repository.getExistingEntityMap(serverId)

    val allDiscoveredMedia = ConcurrentLinkedQueue<MediaItem>()
    val seenUrls: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    val visitedFolders: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())

    val folderCount = AtomicInteger(0)
    val activeWorkers = AtomicInteger(0)
    val addedCounter = AtomicInteger(0)
    val updatedCounter = AtomicInteger(0)
    val unchangedCounter = AtomicInteger(0)
    val hadDirectoryFailure = AtomicBoolean(false)
    val wasTruncated = AtomicBoolean(false)

    val cleanStart = if (rootPath.startsWith("/")) rootPath else "/$rootPath"

    onProgress(
      emptyList(),
      CloudScanProgress(
        isScanning = true,
        workerThreads = workerCount,
        activeWorkers = 0,
        scannedFolders = 0,
        totalSongsFound = 0,
        currentFolder = cleanStart,
        message = CarStrings.format(
          R.string.scanner_webdav_started_threads,
          "Started %d-thread incremental scan (SQLite baseline: %d tracks)…",
          workerCount,
          baselineSnapshot.size
        )
      )
    )

    try {
      var currentFrontier = listOf(cleanStart to 1)

      supervisorScope {
        while (currentFrontier.isNotEmpty() && isActive) {
          if (folderCount.get() >= maxFoldersLimit) {
            wasTruncated.set(true)
            break
          }
          val nextFrontierQueue = ConcurrentLinkedQueue<Pair<String, Int>>()

          val tasks = currentFrontier.mapNotNull { (rawPath, depth) ->
            val normalizedPath = if (rawPath == "/") "/" else rawPath.trimEnd('/')
            if (!visitedFolders.add(normalizedPath)) {
              null
            } else {
              async(Dispatchers.IO) {
                semaphore.withPermit {
                  if (!isActive) return@withPermit
                  val currentFolderNum = folderCount.incrementAndGet()
                  if (currentFolderNum > maxFoldersLimit) {
                    folderCount.decrementAndGet()
                    wasTruncated.set(true)
                    return@withPermit
                  }
                  val currentActive = activeWorkers.incrementAndGet()
                  val folderDisplayName = normalizedPath.trim('/').substringAfterLast('/').ifBlank {
                    CarStrings.get(R.string.webdav_root_folder, "Root")
                  }

                  try {
                    val dirResult = directoryLister(
                      cleanBaseUrl,
                      normalizedPath,
                      username,
                      password
                    )

                    if (dirResult.isSuccess) {
                      val resources = dirResult.resources
                      val imageResources = resources.filter { !it.isDirectory && isImageFile(it.name) }
                      val lyricResources = resources.filter { !it.isDirectory && it.name.endsWith(".lrc", ignoreCase = true) }
                      val audioResources = resources.filter { it.isAudio || it.isVideo }
                      val subDirs = resources.filter { it.isDirectory }

                      // Enqueue child directories for the next parallel wave
                      if (depth < maxScanDepth) {
                        for (sub in subDirs) {
                          val subPath = extractCleanPath(sub.path, cleanBaseUrl)
                          val normSub = if (subPath == "/") "/" else subPath.trimEnd('/')
                          if (normSub != normalizedPath && !visitedFolders.contains(normSub)) {
                            nextFrontierQueue.add(normSub to (depth + 1))
                          }
                        }
                      } else if (subDirs.isNotEmpty()) {
                        // Deeper subdirectories exist beyond maxScanDepth -> mark scan as truncated so we never delete them!
                        wasTruncated.set(true)
                      }

                      // Incremental diff classification for tracks in this folder
                      val changedOrNewBatch = mutableListOf<MediaItem>()
                      val folderAllBatch = mutableListOf<MediaItem>()

                      for (audio in audioResources) {
                        val mediaUrl = buildResourceUrl(cleanBaseUrl, audio.path)
                        if (!seenUrls.add(mediaUrl)) continue

                        val rawScannedItem = parseWebDavAudioItem(
                          resource = audio,
                          folderPath = normalizedPath,
                          serverUrl = cleanBaseUrl,
                          siblingImages = imageResources,
                          siblingLyrics = lyricResources
                        )

                        val existingEntity = baselineSnapshot[mediaUrl]
                        val checkResult = repository.classifyTrackAgainstSnapshot(existingEntity, rawScannedItem)

                        when (checkResult.diffType) {
                          IncrementalTrackDiffType.ADDED -> {
                            addedCounter.incrementAndGet()
                            changedOrNewBatch.add(checkResult.mergedItem)
                          }
                          IncrementalTrackDiffType.UPDATED -> {
                            updatedCounter.incrementAndGet()
                            changedOrNewBatch.add(checkResult.mergedItem)
                          }
                          IncrementalTrackDiffType.UNCHANGED -> {
                            unchangedCounter.incrementAndGet()
                          }
                        }

                        folderAllBatch.add(checkResult.mergedItem)
                        allDiscoveredMedia.add(checkResult.mergedItem)
                      }

                      // Persist only ADDED or UPDATED entities to SQLite during scan
                      if (changedOrNewBatch.isNotEmpty()) {
                        repository.upsertChangedEntities(serverId, changedOrNewBatch)
                      }

                      progressMutex.withLock {
                        val totalNow = allDiscoveredMedia.size
                        val addedNow = addedCounter.get()
                        val updatedNow = updatedCounter.get()
                        val skippedNow = unchangedCounter.get()
                        onProgress(
                          folderAllBatch,
                          CloudScanProgress(
                            isScanning = true,
                            workerThreads = workerCount,
                            activeWorkers = currentActive,
                            scannedFolders = currentFolderNum,
                            totalSongsFound = totalNow,
                            currentFolder = normalizedPath,
                            addedCount = addedNow,
                            updatedCount = updatedNow,
                            unchangedCount = skippedNow,
                            message = CarStrings.format(
                              R.string.scanner_webdav_progress_threads,
                              "[%d threads] Scanning %s • %d folders / %d tracks (+%d new, ~%d upd, %d skip)",
                              workerCount,
                              folderDisplayName,
                              currentFolderNum,
                              totalNow,
                              addedNow,
                              updatedNow,
                              skippedNow
                            )
                          )
                        )
                      }
                    } else {
                      hadDirectoryFailure.set(true)
                    }
                  } catch (ce: CancellationException) {
                    throw ce
                  } catch (e: Exception) {
                    hadDirectoryFailure.set(true)
                    Log.w(TAG, "Worker failed on folder $normalizedPath: ${e.message}")
                  } finally {
                    activeWorkers.decrementAndGet()
                  }
                }
              }
            }
          }

          tasks.awaitAll()
          currentFrontier = nextFrontierQueue.toList()
        }
      }
    } catch (e: CancellationException) {
      Log.i(TAG, "Multi-threaded incremental scan cancelled")
      throw e
    } catch (e: Exception) {
      hadDirectoryFailure.set(true)
      Log.e(TAG, "Multi-threaded scan error: ${e.message}", e)
    }

    // 2. Post-Scan Atomic SQLite Reconciliation (@Transaction):
    // Only delete missing tracks when the traversal completed without network errors AND without truncation
    // (hitting maxFoldersLimit or maxScanDepth must NEVER wipe unscanned library tracks or their offline caches).
    val scannedTotalFolders = folderCount.get()
    val truncated = wasTruncated.get()
    val allowDeletions = !hadDirectoryFailure.get() && !truncated && scannedTotalFolders > 0
    val diffResult = repository.reconcileServerLibrary(
      serverId = serverId,
      scannedItems = allDiscoveredMedia.toList(),
      allowDeletions = allowDeletions,
      baselineSnapshot = baselineSnapshot
    )

    val diffDetails = if (truncated) {
      CarStrings.format(
        R.string.scanner_webdav_done_truncated,
        "SQLite incremental sync complete: %d tracks (+%d / ~%d / -%d / =%d)",
        diffResult.totalCount,
        diffResult.addedCount,
        diffResult.updatedCount,
        diffResult.deletedCount,
        diffResult.unchangedCount
      )
    } else {
      CarStrings.format(
        R.string.scanner_webdav_done_full,
        "SQLite live sync complete: %d tracks (+%d / ~%d / -%d / =%d)",
        diffResult.totalCount,
        diffResult.addedCount,
        diffResult.updatedCount,
        diffResult.deletedCount,
        diffResult.unchangedCount
      )
    }

    onProgress(
      emptyList(),
      CloudScanProgress(
        isScanning = false,
        workerThreads = workerCount,
        activeWorkers = 0,
        scannedFolders = scannedTotalFolders,
        totalSongsFound = diffResult.totalCount,
        currentFolder = "",
        message = diffDetails,
        addedCount = diffResult.addedCount,
        updatedCount = diffResult.updatedCount,
        deletedCount = diffResult.deletedCount,
        unchangedCount = diffResult.unchangedCount,
        isTruncated = truncated,
        completionEventId = completionEventCounter.incrementAndGet()
      )
    )

    diffResult.finalItems
  }

  private fun parseWebDavAudioItem(
    resource: WebDavResource,
    folderPath: String,
    serverUrl: String,
    siblingImages: List<WebDavResource>,
    siblingLyrics: List<WebDavResource>
  ): MediaItem {
    val fullUrl = buildResourceUrl(serverUrl, resource.path)
    val ext = resource.name.substringAfterLast('.', "FLAC").uppercase()
    val baseName = resource.name.substringBeforeLast('.')

    // Path deduction for NAS structures (/Artist/Album/Song.ext)
    val pathSegments = folderPath.trim('/').split('/').filter { it.isNotBlank() }
    val pathAlbum = if (pathSegments.isNotEmpty()) pathSegments.last() else CarStrings.get(R.string.private_cloud_album, "Private Cloud Album")
    val pathArtist = if (pathSegments.size >= 2) pathSegments[pathSegments.size - 2] else CarStrings.get(R.string.cloud_default_artist, "Private Cloud Artist")

    // Filename deduction (e.g. "周杰伦 - 晴天.flac" or "01.晴天.flac")
    val title: String
    val artist: String
    val album: String

    val split = baseName.split(" - ", " – ")
    if (split.size > 1) {
      artist = split[0].trim()
      title = split.drop(1).joinToString(" - ").trim()
      album = pathAlbum
    } else {
      title = cleanTrackNumber(baseName)
      artist = pathArtist
      album = pathAlbum
    }

    val trackId = com.liuyuanjun.sonpick.webdav.WebDavEngine.buildTrackId(fullUrl)
    // Resolve local cached cover first, then fallback to sibling cover art URL
    val coverUrl = com.liuyuanjun.sonpick.engine.AudioCoverExtractor.getExistingCachedCoverPath(context.cacheDir, trackId)
      ?: resolveSiblingCoverUrl(serverUrl, baseName, pathAlbum, siblingImages)

    // Resolve Sibling Lyric (exact match, stripped track number match, or Artist-Title / Title match)
    val lrcResource = com.liuyuanjun.sonpick.lyric.LrcParser.findMatchingSiblingLrc(resource.name, siblingLyrics) { it.name }
    val lrcUrl = lrcResource?.let { buildResourceUrl(serverUrl, it.path) }

    return MediaItem(
      id = trackId,
      title = title,
      artist = artist,
      album = album,
      durationSec = 0, // populated accurately by hardware MediaPlayer upon prepare and persisted to SQLite
      format = ext,
      audioSpecs = if (ext == "FLAC" || ext == "DSD" || ext == "WAV" || ext == "APE") {
        CarStrings.get(R.string.spec_cloud_lossless, "Cloud Lossless Master")
      } else {
        CarStrings.get(R.string.spec_cloud_hifi, "Cloud Hi-Fi")
      },
      source = MediaSource.WEBDAV,
      mediaUrl = fullUrl,
      isVideo = resource.isVideo,
      coverUrl = coverUrl,
      lrcUrl = lrcUrl,
      contentLength = resource.contentLength,
      lastModified = resource.lastModified,
      etag = resource.etag,
      lyrics = emptyList(),
      gradientStart = 0xFF0D324D,
      gradientEnd = 0xFF007A87
    )
  }

  private fun resolveSiblingCoverUrl(
    serverUrl: String,
    trackBaseName: String,
    albumFolderName: String,
    siblingImages: List<WebDavResource>
  ): String? {
    if (siblingImages.isEmpty()) return null
    val imageExtensions = setOf("jpg", "jpeg", "png", "webp")
    val validImages = siblingImages.filter { img ->
      val imgExt = img.name.substringAfterLast('.', "").lowercase()
      imageExtensions.contains(imgExt)
    }
    if (validImages.isEmpty()) return null

    // Priority 1: Same track name image (<SongName>.jpg)
    val sameName = validImages.find { img ->
      img.name.substringBeforeLast('.').equals(trackBaseName, ignoreCase = true)
    }
    if (sameName != null) {
      return buildResourceUrl(serverUrl, sameName.path)
    }

    // Priority 2: Common folder-wide album cover (cover/folder/album/front/artwork)
    val commonNames = setOf("cover", "folder", "album", "front", "artwork", "albumart", "albumartsmall")
    val common = validImages.find { img ->
      commonNames.contains(img.name.substringBeforeLast('.').trim().lowercase())
    }
    if (common != null) {
      return buildResourceUrl(serverUrl, common.path)
    }

    // Priority 3: Folder/album-named cover (<AlbumName>.jpg)
    val cleanFolder = albumFolderName.trim()
    if (cleanFolder.isNotEmpty() &&
      cleanFolder != "私有云专辑" &&
      !cleanFolder.equals("Private Cloud Album", ignoreCase = true)
    ) {
      val folderNamed = validImages.find { img ->
        img.name.substringBeforeLast('.').trim().equals(cleanFolder, ignoreCase = true)
      }
      if (folderNamed != null) {
        return buildResourceUrl(serverUrl, folderNamed.path)
      }
    }

    // Priority 4: Single lone image in the album directory (common on NAS / fnOS rips)
    if (validImages.size == 1) {
      return buildResourceUrl(serverUrl, validImages.first().path)
    }

    return null
  }

  private fun cleanTrackNumber(name: String): String {
    // Strips "01.", "01 - ", "1. " from start of song title
    return name.replace(Regex("^[0-9]{1,2}[.\\s_-]+\\s*"), "").trim().ifBlank { name }
  }

  private fun buildResourceUrl(serverUrl: String, path: String): String {
    return WebDavDirectoryService.buildFullUrl(serverUrl, path)
  }

  private fun extractCleanPath(rawPath: String, baseUrl: String): String {
    return if (rawPath.startsWith("http://") || rawPath.startsWith("https://")) {
      try {
        URI(rawPath).path ?: rawPath
      } catch (_: Exception) {
        rawPath
      }
    } else {
      rawPath
    }
  }

  private fun isImageFile(name: String): Boolean {
    val ext = name.substringAfterLast('.', "").lowercase()
    return ext in setOf("jpg", "jpeg", "png", "webp")
  }

  // --- SQLite Library Storage & 3-Way Diff Reconciliation ---

  private fun <T> runOffMainThread(block: () -> T): T {
    val isMain = try {
      Looper.myLooper() != null && Looper.myLooper() == Looper.getMainLooper()
    } catch (_: Throwable) {
      false
    }
    return if (isMain) {
      runBlocking(Dispatchers.IO) { block() }
    } else {
      block()
    }
  }

  /**
   * Reconciles `items` against SQLite for `serverId` (Insert new, Update changed, Delete removed).
   */
  fun reconcileCachedLibrary(
    serverId: String,
    items: List<MediaItem>,
    allowDeletions: Boolean = true
  ): CloudSyncDiffResult {
    return try {
      runOffMainThread {
        repository.reconcileServerLibraryBlocking(
          serverId = serverId,
          scannedItems = items,
          allowDeletions = allowDeletions
        )
      }
    } catch (e: Exception) {
      Log.w(TAG, "Failed to reconcile cloud library in SQLite: ${e.message}")
      CloudSyncDiffResult(finalItems = items, totalCount = items.size)
    }
  }

  fun saveCachedLibrary(serverId: String, items: List<MediaItem>) {
    reconcileCachedLibrary(serverId = serverId, items = items, allowDeletions = true)
  }

  suspend fun loadCachedLibrarySuspend(serverId: String): List<MediaItem> = withContext(Dispatchers.IO) {
    try {
      val dbTracks = repository.getServerTracks(serverId)
      if (dbTracks.isNotEmpty()) {
        return@withContext dbTracks
      }
      val migrated = migrateLegacyJsonCacheIfPresent(serverId)
      if (migrated.isNotEmpty()) {
        repository.reconcileServerLibrary(serverId, migrated, allowDeletions = true)
        return@withContext repository.getServerTracks(serverId)
      }
      emptyList()
    } catch (e: Exception) {
      Log.w(TAG, "Failed to load cached cloud library from SQLite: ${e.message}")
      emptyList()
    }
  }

  fun loadCachedLibrary(serverId: String): List<MediaItem> {
    return try {
      runOffMainThread {
        val dbTracks = repository.getServerTracksBlocking(serverId)
        if (dbTracks.isNotEmpty()) {
          return@runOffMainThread dbTracks
        }
        // One-time seamless migration if a legacy JSON cache exists on disk
        val migrated = migrateLegacyJsonCacheIfPresent(serverId)
        if (migrated.isNotEmpty()) {
          repository.reconcileServerLibraryBlocking(serverId, migrated, allowDeletions = true)
          return@runOffMainThread repository.getServerTracksBlocking(serverId)
        }
        emptyList()
      }
    } catch (e: Exception) {
      Log.w(TAG, "Failed to load cached cloud library from SQLite: ${e.message}")
      emptyList()
    }
  }

  suspend fun updateTrackDuration(trackId: String, durationSec: Int) {
    try {
      repository.updateTrackDuration(trackId, durationSec)
    } catch (e: Exception) {
      Log.w(TAG, "Failed to update track duration in SQLite: ${e.message}")
    }
  }

  suspend fun updateTrackCoverUrl(trackId: String, coverUrl: String?) {
    try {
      repository.updateTrackCoverUrl(trackId, coverUrl)
    } catch (e: Exception) {
      Log.w(TAG, "Failed to update track coverUrl in SQLite: ${e.message}")
    }
  }

  suspend fun updateTrackLocalCache(trackId: String, localPath: String?, sizeBytes: Long) {
    try {
      repository.updateTrackLocalCache(trackId, localPath, sizeBytes)
    } catch (e: Exception) {
      Log.w(TAG, "Failed to update track local cache in SQLite: ${e.message}")
    }
  }

  fun updateTrackLocalCacheBlocking(trackId: String, localPath: String?, sizeBytes: Long) {
    try {
      runOffMainThread {
        repository.updateTrackLocalCacheBlocking(trackId, localPath, sizeBytes)
      }
    } catch (e: Exception) {
      Log.w(TAG, "Failed to update track local cache in SQLite: ${e.message}")
    }
  }

  suspend fun clearAllLocalCachePaths() {
    try {
      repository.clearAllLocalCachePaths()
    } catch (e: Exception) {
      Log.w(TAG, "Failed to clear local cache paths in SQLite: ${e.message}")
    }
  }

  fun clearAllLocalCachePathsBlocking() {
    try {
      runOffMainThread {
        repository.clearAllLocalCachePathsBlocking()
      }
    } catch (e: Exception) {
      Log.w(TAG, "Failed to clear local cache paths in SQLite: ${e.message}")
    }
  }

  suspend fun clearCachedLibrarySuspend(serverId: String) = withContext(Dispatchers.IO) {
    try {
      repository.deleteServerLibrary(serverId)
      val cacheDir = File(context.filesDir, LEGACY_CACHE_DIR_NAME)
      val cacheFile = File(cacheDir, "lib_${serverId.hashCode()}.json")
      if (cacheFile.exists()) cacheFile.delete()
    } catch (e: Exception) {
      Log.w(TAG, "Failed to clear cached cloud library: ${e.message}")
    }
  }

  fun clearCachedLibrary(serverId: String) {
    try {
      runOffMainThread {
        repository.deleteServerLibraryBlocking(serverId)
        val cacheDir = File(context.filesDir, LEGACY_CACHE_DIR_NAME)
        val cacheFile = File(cacheDir, "lib_${serverId.hashCode()}.json")
        if (cacheFile.exists()) cacheFile.delete()
      }
    } catch (e: Exception) {
      Log.w(TAG, "Failed to clear cached cloud library: ${e.message}")
    }
  }

  suspend fun clearAllCachedLibraries() {
    try {
      repository.clearAllLibraries()
      val cacheDir = File(context.filesDir, LEGACY_CACHE_DIR_NAME)
      if (cacheDir.exists()) cacheDir.deleteRecursively()
    } catch (_: Exception) {}
  }

  private fun migrateLegacyJsonCacheIfPresent(serverId: String): List<MediaItem> {
    return try {
      val cacheDir = File(context.filesDir, LEGACY_CACHE_DIR_NAME)
      val cacheFile = File(cacheDir, "lib_${serverId.hashCode()}.json")
      if (!cacheFile.exists() || !cacheFile.canRead()) return emptyList()

      val jsonStr = cacheFile.readText(Charsets.UTF_8)
      val jsonArray = JSONArray(jsonStr)
      val list = mutableListOf<MediaItem>()

      for (i in 0 until jsonArray.length()) {
        val obj = jsonArray.getJSONObject(i)
        val cover = obj.optString("coverUrl", "")
        val lrc = obj.optString("lrcUrl", "")
        list.add(
          MediaItem(
            id = obj.getString("id"),
            title = obj.getString("title"),
            artist = obj.getString("artist"),
            album = obj.getString("album"),
            durationSec = obj.optInt("durationSec", 0),
            format = obj.optString("format", "FLAC"),
            audioSpecs = obj.optString("audioSpecs", CarStrings.get(R.string.spec_cloud_lossless, "Cloud Lossless Master")),
            source = MediaSource.WEBDAV,
            mediaUrl = obj.getString("mediaUrl"),
            isVideo = obj.optBoolean("isVideo", false),
            coverUrl = if (cover.isNotBlank()) cover else null,
            lrcUrl = if (lrc.isNotBlank()) lrc else null,
            gradientStart = 0xFF0D324D,
            gradientEnd = 0xFF007A87
          )
        )
      }
      cacheFile.delete()
      Log.i(TAG, "Migrated ${list.size} legacy JSON cached items to Room SQLite")
      list
    } catch (_: Exception) {
      emptyList()
    }
  }
}
