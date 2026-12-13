package com.liuyuanjun.sonpick.scanner

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.util.CarStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Robust In-Car Media Scanner for Local Storage, TF Cards, and USB Disks.
 *
 * Designed for real automotive head units (Feige, Joying, Topway, FYT) and Android phones:
 * 1. Queries Android MediaStore (Audio & Video) for indexed tracks.
 * 2. Enumerates StorageManager volumes + physical directories directly (/sdcard, /storage, /mnt/media_rw, /mnt/usb_storage)
 *    to discover songs copied directly via USB or OTG before system MediaScanner runs.
 * 3. Uses MediaMetadataRetriever to parse ID3 tags (Artist, Album, Title, Duration, Embedded Album Cover).
 */
class LocalMediaScanner(private val context: Context) {

  companion object {
    private const val TAG = "LocalMediaScanner"

    val AUDIO_EXTENSIONS = setOf(
      "mp3", "flac", "wav", "ape", "m4a", "aac", "ogg", "dsd", "dff", "alac", "wma", "opus", "aiff"
    )

    val VIDEO_EXTENSIONS = setOf(
      "mp4", "mkv", "avi", "rmvb", "mov", "ts", "flv", "wmv", "webm"
    )

    // Common mount points on automotive head units & OTG adapters
    private val CAR_USB_PATHS = listOf(
      "/mnt/usb_storage",
      "/storage/usbotg",
      "/mnt/media_rw",
      "/mnt/udisk",
      "/storage/udisk",
      "/mnt/usbhost",
      "/mnt/usb",
      "/mnt/sdcard/usb"
    )

    fun requiredMediaPermissions(): Array<String> {
      return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
          Manifest.permission.READ_MEDIA_AUDIO,
          Manifest.permission.READ_MEDIA_VIDEO
        )
      } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
      }
    }

    fun hasMediaReadPermission(context: Context): Boolean {
      return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
      } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
      }
    }

    fun hasVideoReadPermission(context: Context): Boolean {
      return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
      } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
      }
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

    @Volatile
    private var instance: LocalMediaScanner? = null

    fun getInstance(context: Context): LocalMediaScanner {
      return instance ?: synchronized(this) {
        instance ?: LocalMediaScanner(context.applicationContext).also { instance = it }
      }
    }
  }

  suspend fun scanLocalAndUsbMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
    val items = mutableListOf<MediaItem>()
    val scannedPaths = mutableSetOf<String>()

    // 1. Scan via system MediaStore (Audio & Video)
    scanMediaStoreAudio(items, scannedPaths)
    scanMediaStoreVideo(items, scannedPaths)

    // 2. Scan physical directories & mounted USB OTG volumes directly
    val candidateDirs = linkedSetOf<File>()

    try {
      Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)?.let { candidateDirs.add(it) }
      Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)?.let { candidateDirs.add(it) }
      Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)?.let { candidateDirs.add(it) }

      val primaryRoot = Environment.getExternalStorageDirectory()
      if (primaryRoot != null && primaryRoot.exists()) {
        listOf("Music", "Download", "Downloads", "Audio", "QQMusic/song", "netease/cloudmusic/Music", "kgmusic/download")
          .forEach { rel -> candidateDirs.add(File(primaryRoot, rel)) }
      }

      // Automotive USB mount roots
      CAR_USB_PATHS.forEach { path ->
        val file = File(path)
        if (file.exists() && file.canRead()) {
          candidateDirs.add(file)
        }
      }

      // Enumerate Android StorageVolumes (captures USB OTG & external TF cards on Android 7..15)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        if (storageManager != null) {
          collectStorageVolumesApi24(storageManager, candidateDirs)
        }
      }

      // Android /storage volume directories fallback
      val storageDir = File("/storage")
      if (storageDir.exists() && storageDir.isDirectory) {
        storageDir.listFiles()?.forEach { sub ->
          if (sub.isDirectory && sub.name != "emulated" && sub.name != "self" && sub.canRead()) {
            candidateDirs.add(sub)
          }
        }
      }
    } catch (e: Throwable) {
      Log.w(TAG, "Error enumerating storage directories: ${e.message}")
    }

    // 2a. Discover CUE sheets in candidate directories first so whole-disc files are cleanly split
    val cueConsumedAudioPaths = mutableSetOf<String>()
    val cueItems = mutableListOf<MediaItem>()
    var cueSheetsScanned = 0
    for (dir in candidateDirs) {
      if (!dir.exists() || !dir.isDirectory || !dir.canRead()) continue
      if (cueSheetsScanned >= 80) break
      try {
        dir.walkTopDown()
          .maxDepth(4)
          .onEnter { subDir -> !subDir.name.startsWith(".") && subDir.name != "Android" }
          .filter { it.isFile && it.name.endsWith(".cue", ignoreCase = true) }
          .forEach { cueFile ->
            if (cueSheetsScanned < 80 && scannedPaths.add(cueFile.absolutePath)) {
              cueSheetsScanned++
              val expanded = parseCueSheetFile(cueFile, cueConsumedAudioPaths)
              if (expanded.isNotEmpty()) {
                cueItems.addAll(expanded)
              }
            }
          }
      } catch (e: Throwable) {
        Log.w(TAG, "CUE sheet walk failed on ${dir.absolutePath}: ${e.message}")
      }
    }

    if (cueConsumedAudioPaths.isNotEmpty()) {
      items.removeAll { existing ->
        val url = existing.mediaUrl
        if (url.isBlank() || url.startsWith("content://", ignoreCase = true)) {
          false
        } else {
          cueConsumedAudioPaths.contains(url) ||
            runCatching { cueConsumedAudioPaths.contains(File(url).canonicalPath) }.getOrDefault(false)
        }
      }
      scannedPaths.addAll(cueConsumedAudioPaths)
      items.addAll(cueItems)
    }

    // 2b. Traverse candidate directories (bounded to prevent excessive I/O on startup)
    var physicalFilesScanned = 0
    for (dir in candidateDirs) {
      if (!dir.exists() || !dir.isDirectory || !dir.canRead()) continue
      if (physicalFilesScanned >= 300) break
      try {
        dir.walkTopDown()
          .maxDepth(4)
          .onEnter { subDir -> !subDir.name.startsWith(".") && subDir.name != "Android" }
          .filter { it.isFile && (isAudioFile(it.name) || isVideoFile(it.name)) }
          .forEach { file ->
            if (physicalFilesScanned < 300) {
              val path = file.absolutePath
              val canonical = runCatching { file.canonicalPath }.getOrNull()
              val alreadyConsumedByCue = cueConsumedAudioPaths.contains(path) ||
                (canonical != null && cueConsumedAudioPaths.contains(canonical))
              if (!alreadyConsumedByCue && scannedPaths.add(path)) {
                physicalFilesScanned++
                val parsedItem = parseMediaFile(file, includeLyrics = false)
                if (parsedItem != null) {
                  items.add(parsedItem)
                }
              }
            }
          }
      } catch (e: Throwable) {
        Log.w(TAG, "Directory walk failed on ${dir.absolutePath}: ${e.message}")
      }
    }

    items.sortedBy { it.title }
  }

  internal fun parseCueSheetFile(
    cueFile: File,
    consumedAudioPaths: MutableSet<String>
  ): List<MediaItem> {
    val entries = CueSheetParser.parseFile(cueFile)
    if (entries.isEmpty()) return emptyList()

    val result = mutableListOf<MediaItem>()
    val durationCacheSec = HashMap<String, Float>()
    val coverCache = HashMap<String, String?>()

    for (entry in entries) {
      val audioFile = CueSheetParser.resolveAudioFile(cueFile, entry.referencedAudioFile) ?: continue
      val audioPath = audioFile.absolutePath
      consumedAudioPaths.add(audioPath)
      runCatching { audioFile.canonicalPath }.getOrNull()?.let { consumedAudioPaths.add(it) }

      val totalDurationSec = durationCacheSec.getOrPut(audioPath) {
        extractWholeFileDurationSec(audioFile)
      }
      val trackDurationSec = when {
        entry.endSec != null && entry.endSec > entry.startSec -> (entry.endSec - entry.startSec).toInt()
        totalDurationSec > entry.startSec -> (totalDurationSec - entry.startSec).toInt()
        else -> 210
      }.coerceAtLeast(1)

      val coverUrl = coverCache.getOrPut(audioPath) {
        resolveSiblingCoverArtOnly(audioFile) ?: resolveSiblingCoverArtOnly(cueFile)
      }
      val ext = audioFile.extension.uppercase().ifBlank { "FLAC" }
      val isUDisk = isUDiskPath(audioPath, audioFile)

      result.add(
        MediaItem(
          id = "cue_${sha256Hex16("${cueFile.absolutePath}#${entry.trackNumber}")}",
          title = entry.title,
          artist = entry.performer.ifBlank { CarStrings.get(R.string.unknown_artist, "Unknown Artist") },
          album = entry.album.ifBlank { cueFile.nameWithoutExtension },
          durationSec = trackDurationSec,
          source = if (isUDisk) MediaSource.U_DISK else MediaSource.LOCAL,
          format = ext,
          audioSpecs = CarStrings.get(R.string.spec_cue_lossless, "CUE Track · Lossless Direct"),
          mediaUrl = audioPath,
          coverUrl = coverUrl,
          lyrics = emptyList(),
          gradientStart = if (isUDisk) 0xFF422800 else 0xFF142C44,
          gradientEnd = if (isUDisk) 0xFFB36B00 else 0xFF0288D1,
          cueStartSec = entry.startSec,
          cueEndSec = entry.endSec
        )
      )
    }
    return result
  }

  private fun extractWholeFileDurationSec(audioFile: File): Float {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(audioFile.absolutePath)
      val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
      if (ms > 0L) ms / 1000f else 0f
    } catch (_: Throwable) {
      0f
    } finally {
      try {
        retriever.release()
      } catch (_: Throwable) {}
    }
  }

  @RequiresApi(Build.VERSION_CODES.N)
  private fun collectStorageVolumesApi24(storageManager: StorageManager, candidateDirs: MutableSet<File>) {
    storageManager.storageVolumes.forEach { volume ->
      val volumeDir = extractVolumeDirectoryApi24(volume)
      if (volumeDir != null && volumeDir.exists() && volumeDir.canRead()) {
        if (volume.isRemovable) {
          candidateDirs.add(volumeDir)
        } else {
          candidateDirs.add(File(volumeDir, "Music"))
          candidateDirs.add(File(volumeDir, "Download"))
        }
      }
    }
  }

  @RequiresApi(Build.VERSION_CODES.N)
  private fun extractVolumeDirectoryApi24(volume: android.os.storage.StorageVolume): File? {
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        getVolumeDirectoryApi30(volume)
      } else {
        val method = volume.javaClass.getMethod("getPathFile")
        method.invoke(volume) as? File
      }
    } catch (_: Throwable) {
      try {
        val method = volume.javaClass.getMethod("getPath")
        (method.invoke(volume) as? String)?.let { File(it) }
      } catch (_: Throwable) {
        null
      }
    }
  }

  @RequiresApi(Build.VERSION_CODES.R)
  private fun getVolumeDirectoryApi30(volume: android.os.storage.StorageVolume): File? {
    return volume.directory
  }

  internal fun isUDiskPath(path: String, file: File? = null): Boolean {
    if (CAR_USB_PATHS.any { path.startsWith(it, ignoreCase = true) }) return true
    if (path.startsWith("/storage/") && !path.startsWith("/storage/emulated") && !path.startsWith("/storage/self")) {
      return true
    }
    if (file != null) {
      try {
        if (Environment.isExternalStorageRemovable(file)) return true
      } catch (_: Throwable) {}
    }
    return false
  }

  private fun scanMediaStoreAudio(items: MutableList<MediaItem>, scannedPaths: MutableSet<String>) {
    try {
      val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.ALBUM_ID,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.DATA
      )

      val cursor = context.contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        projection,
        "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 15000",
        null,
        "${MediaStore.Audio.Media.TITLE} ASC"
      )

      cursor?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
        val albumIdCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
        val durationCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        val dataCol = c.getColumnIndex(MediaStore.Audio.Media.DATA)

        while (c.moveToNext()) {
          val id = c.getLong(idCol)
          val path = if (dataCol >= 0) (c.getString(dataCol) ?: "") else ""
          val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString()
          val dedupKey = path.ifBlank { contentUri }
          if (!scannedPaths.add(dedupKey)) continue

          val file = if (path.isNotBlank()) File(path) else null
          val rawTitle = c.getString(titleCol)?.trim()?.ifBlank { null }
          val rawArtist = c.getString(artistCol)?.trim()?.ifBlank { null }
          val parsedFromFilename = file?.nameWithoutExtension?.let { FilenameMetadataParser.parse(it) }
          val title = when {
            rawTitle == null -> parsedFromFilename?.title ?: file?.nameWithoutExtension ?: CarStrings.get(R.string.unknown_track, "Unknown Track")
            file != null && rawTitle.equals(file.nameWithoutExtension, ignoreCase = true) && parsedFromFilename != null ->
              parsedFromFilename.title
            else -> rawTitle
          }
          val artist = when {
            !FilenameMetadataParser.isGenericArtist(rawArtist) -> rawArtist!!
            !parsedFromFilename?.artist.isNullOrBlank() -> parsedFromFilename!!.artist!!
            else -> CarStrings.get(R.string.local_artist_fallback, "Local Artist")
          }
          val album = c.getString(albumCol)?.ifBlank { null } ?: CarStrings.get(R.string.local_media_library, "Local Media")
          val albumId = if (albumIdCol >= 0) c.getLong(albumIdCol) else -1L
          val durationMs = c.getInt(durationCol)
          val ext = path.substringAfterLast('.', "MP3").uppercase()
          val isUDisk = isUDiskPath(path, file)
          val playableUrl = if (file != null && file.exists() && file.canRead()) path else contentUri
          val albumArtUri = file?.let { resolveSiblingCoverArtOnly(it) }
            ?: if (albumId > 0L) {
              ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId).toString()
            } else {
              null
            }

          items.add(
            MediaItem(
              id = "local_${id}_${sha256Hex16(dedupKey)}",
              title = title,
              artist = artist,
              album = album,
              durationSec = (durationMs / 1000).coerceAtLeast(1),
              source = if (isUDisk) MediaSource.U_DISK else MediaSource.LOCAL,
              format = ext,
              audioSpecs = if (ext == "FLAC" || ext == "WAV" || ext == "APE" || ext == "DSD") {
                CarStrings.get(R.string.spec_lossless_direct, "Lossless Hardware Direct")
              } else {
                CarStrings.get(R.string.spec_hifi_audio, "Hi-Fi Audio")
              },
              mediaUrl = playableUrl,
              coverUrl = albumArtUri,
              // Lyrics are lazily loaded on playback selection to keep bulk MediaStore scans fast & low-RAM
              lyrics = emptyList(),
              gradientStart = if (isUDisk) 0xFF422800 else 0xFF142C44,
              gradientEnd = if (isUDisk) 0xFFB36B00 else 0xFF0288D1
            )
          )
        }
      }
    } catch (e: Throwable) {
      Log.w(TAG, "MediaStore audio scan failed: ${e.message}")
    }
  }

  private fun scanMediaStoreVideo(items: MutableList<MediaItem>, scannedPaths: MutableSet<String>) {
    if (!hasVideoReadPermission(context)) return
    try {
      val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.TITLE,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.DATA
      )

      val cursor = context.contentResolver.query(
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        projection,
        null,
        null,
        "${MediaStore.Video.Media.TITLE} ASC"
      )

      cursor?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val titleCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
        val durationCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
        val dataCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)

        while (c.moveToNext()) {
          val id = c.getLong(idCol)
          val path = c.getString(dataCol) ?: ""
          val contentUri = ContentUris.withAppendedId(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            id
          ).toString()
          val dedupKey = if (path.isNotBlank()) path else contentUri
          if (!scannedPaths.add(dedupKey)) continue

          val file = if (path.isNotBlank()) File(path) else null
          val playableUrl = if (file != null && file.exists() && file.canRead()) path else contentUri
          val title = c.getString(titleCol)?.ifBlank { null }
            ?: file?.nameWithoutExtension?.ifBlank { null }
            ?: "Video $id"
          val durationMs = c.getLong(durationCol)
          val ext = path.substringAfterLast('.', "MP4").ifBlank { "MP4" }.uppercase()
          val isUDisk = file != null && isUDiskPath(path, file)

          items.add(
            MediaItem(
              id = "video_${id}_${sha256Hex16(dedupKey)}",
              title = title,
              artist = if (isUDisk) CarStrings.get(R.string.car_video_usb, "Car USB Video") else CarStrings.get(R.string.car_video_local, "Local Video"),
              album = file?.parentFile?.name ?: CarStrings.get(R.string.car_cinema_album, "Car Cinema"),
              durationSec = (durationMs / 1000L).toInt().coerceAtLeast(1),
              source = if (isUDisk) MediaSource.U_DISK else MediaSource.LOCAL,
              format = ext,
              audioSpecs = CarStrings.get(R.string.spec_hw_video, "Hardware Video Decode"),
              mediaUrl = playableUrl,
              isVideo = true,
              coverUrl = file?.let { resolveSiblingCoverArtOnly(it) },
              lyrics = emptyList(),
              gradientStart = if (isUDisk) 0xFF422800 else 0xFF142C44,
              gradientEnd = if (isUDisk) 0xFFB36B00 else 0xFF0288D1
            )
          )
        }
      }
    } catch (e: Throwable) {
      Log.w(TAG, "MediaStore video scan failed: ${e.message}")
    }
  }

  /**
   * Parses audio file metadata with strict Automotive Priority Rules:
   *
   * [Cover Art Priority]:
   * 1. Embedded ID3v2 / FLAC / MP4 album art extracted by AudioCoverExtractor / MediaMetadataRetriever.
   * 2. Sibling image file with exact track name: <SongName>.jpg, .png, .jpeg, .webp.
   * 3. Sibling folder-wide album cover: cover.jpg, folder.jpg, front.jpg, album.jpg.
   * 4. Ambient procedural Vinyl gradient fallback.
   *
   * [Lyrics Priority]:
   * 1. Sibling high-precision timestamped file: <SongName>.lrc.
   * 2. Sibling text lyric file: <SongName>.txt.
   * 3. Clean in-car ambient fallback.
   */
  internal fun parseMediaFile(file: File, includeLyrics: Boolean = true): MediaItem? {
    val retriever = MediaMetadataRetriever()
    val parsedFromFilename = FilenameMetadataParser.parse(file.nameWithoutExtension)
    return try {
      retriever.setDataSource(file.absolutePath)
      val rawTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim()?.ifBlank { null }
      val rawArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.trim()?.ifBlank { null }
      val title = when {
        rawTitle == null -> parsedFromFilename.title
        rawTitle.equals(file.nameWithoutExtension, ignoreCase = true) -> parsedFromFilename.title
        else -> rawTitle
      }
      val artist = when {
        !FilenameMetadataParser.isGenericArtist(rawArtist) -> rawArtist!!
        !parsedFromFilename.artist.isNullOrBlank() -> parsedFromFilename.artist
        else -> CarStrings.get(R.string.car_music_artist, "Car Music")
      }
      val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.ifBlank { null }
        ?: file.parentFile?.name ?: CarStrings.get(R.string.source_usb_full, "Car USB")
      val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 180000L
      val ext = file.extension.uppercase()
      val isVideo = isVideoFile(file.name)
      val isUDisk = isUDiskPath(file.absolutePath, file)

      // Resolve Cover Art based on Priority
      val coverUrl = resolveCoverArt(file, retriever)

      // Resolve Lyrics only when requested (bulk scans load lyrics lazily on playback start)
      val lyrics = if (includeLyrics) resolveLyrics(file) else emptyList()

      MediaItem(
        id = "file_${sha256Hex16(file.absolutePath)}",
        title = title,
        artist = artist,
        album = album,
        durationSec = (durationMs / 1000L).toInt().coerceAtLeast(1),
        source = if (isUDisk) MediaSource.U_DISK else MediaSource.LOCAL,
        format = ext,
        audioSpecs = if (ext == "FLAC" || ext == "WAV" || ext == "APE" || ext == "DSD") {
          CarStrings.get(R.string.spec_lossless_direct, "Lossless Hardware Direct")
        } else {
          CarStrings.get(R.string.spec_local_stereo, "Local Stereo Audio")
        },
        mediaUrl = file.absolutePath,
        isVideo = isVideo,
        coverUrl = coverUrl,
        lyrics = lyrics,
        gradientStart = if (isUDisk) 0xFF422800 else 0xFF142C44,
        gradientEnd = if (isUDisk) 0xFFB36B00 else 0xFF0288D1
      )
    } catch (e: Throwable) {
      val ext = file.extension.uppercase()
      val isUDisk = isUDiskPath(file.absolutePath, file)
      val trackId = "file_${sha256Hex16(file.absolutePath)}"
      val coverUrl = com.liuyuanjun.sonpick.engine.AudioCoverExtractor.extractAndSaveCoverFromLocalFile(
        context.cacheDir,
        trackId,
        file
      ) ?: resolveSiblingCoverArtOnly(file)
      val lyrics = if (includeLyrics) resolveLyrics(file) else emptyList()

      MediaItem(
        id = trackId,
        title = parsedFromFilename.title,
        artist = parsedFromFilename.artist ?: CarStrings.get(R.string.car_track_artist, "Car Track"),
        album = file.parentFile?.name ?: CarStrings.get(R.string.car_storage_album, "Car Storage"),
        durationSec = 200,
        source = if (isUDisk) MediaSource.U_DISK else MediaSource.LOCAL,
        format = ext,
        audioSpecs = CarStrings.get(R.string.spec_local_audio, "Local Audio"),
        mediaUrl = file.absolutePath,
        isVideo = isVideoFile(file.name),
        coverUrl = coverUrl,
        lyrics = lyrics,
        gradientStart = if (isUDisk) 0xFF422800 else 0xFF142C44,
        gradientEnd = if (isUDisk) 0xFFB36B00 else 0xFF0288D1
      )
    } finally {
      try {
        retriever.release()
      } catch (_: Throwable) {}
    }
  }

  private fun resolveCoverArt(file: File, retriever: MediaMetadataRetriever): String? {
    // Priority 1: Embedded Album Art
    val embedded = extractEmbeddedCoverArt(retriever, file.absolutePath)
    if (embedded != null) {
      return embedded.absolutePath
    }
    val pureKotlinEmbedded = com.liuyuanjun.sonpick.engine.AudioCoverExtractor.extractAndSaveCoverFromLocalFile(
      context.cacheDir,
      "file_${sha256Hex16(file.absolutePath)}",
      file
    )
    if (!pureKotlinEmbedded.isNullOrBlank()) {
      return pureKotlinEmbedded
    }

    // Priority 2 & 3: Sibling Images
    return resolveSiblingCoverArtOnly(file)
  }

  private fun resolveSiblingCoverArtOnly(file: File): String? {
    val parent = file.parentFile ?: return null
    val baseName = file.nameWithoutExtension
    val imageExtensions = listOf("jpg", "jpeg", "png", "webp")

    // Priority 2: Same name image in same directory (<SongName>.jpg)
    for (ext in imageExtensions) {
      val candidate = File(parent, "$baseName.$ext")
      if (candidate.exists() && candidate.isFile && candidate.length() > 0) {
        return candidate.absolutePath
      }
    }

    // Priority 3: Sibling common album cover (cover.jpg, folder.jpg, album.jpg, front.jpg)
    val commonNames = listOf("cover", "folder", "album", "front")
    for (common in commonNames) {
      for (ext in imageExtensions) {
        val candidate = File(parent, "$common.$ext")
        if (candidate.exists() && candidate.isFile && candidate.length() > 0) {
          return candidate.absolutePath
        }
      }
    }

    return null
  }

  /**
   * Public on-demand lyric resolver for local / USB files (sibling .lrc -> .txt -> embedded tags).
   */
  fun resolveLyricsForFile(file: File): List<com.liuyuanjun.sonpick.model.LyricLine> = resolveLyrics(file)

  private fun resolveLyrics(file: File): List<com.liuyuanjun.sonpick.model.LyricLine> {
    val parent = file.parentFile
    if (parent != null && parent.exists() && parent.canRead()) {
      // Priority 1: Exact or smart-matched sibling LRC file in same directory (<SongName>.lrc)
      try {
        val directLrc = File(parent, "${file.nameWithoutExtension}.lrc")
        val matchedLrc = if (directLrc.exists() && directLrc.isFile && directLrc.canRead()) {
          directLrc
        } else {
          val siblingLrcs = parent.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".lrc", ignoreCase = true) }
            .orEmpty()
          com.liuyuanjun.sonpick.lyric.LrcParser.findMatchingSiblingLrc(file.name, siblingLrcs) { it.name }
        }
        if (matchedLrc != null && matchedLrc.canRead()) {
          val content = com.liuyuanjun.sonpick.lyric.LrcParser.decodeLrcBytes(matchedLrc.readBytes())
          val parsed = com.liuyuanjun.sonpick.lyric.LrcParser.parse(content)
          if (parsed.isNotEmpty()) {
            return parsed
          }
        }
      } catch (e: Throwable) {
        Log.w(TAG, "Failed to read sibling LRC for ${file.name}: ${e.message}")
      }

      // Priority 2: Sibling TXT lyric file (<SongName>.txt)
      try {
        val txtFile = File(parent, "${file.nameWithoutExtension}.txt")
        if (txtFile.exists() && txtFile.isFile && txtFile.canRead()) {
          val content = com.liuyuanjun.sonpick.lyric.LrcParser.decodeLrcBytes(txtFile.readBytes())
          val parsed = com.liuyuanjun.sonpick.lyric.LrcParser.parse(content)
          if (parsed.isNotEmpty()) {
            return parsed
          }
        }
      } catch (_: Throwable) {}
    }

    // Priority 3: Embedded audio lyrics (MP3 ID3v2 USLT/ULT, FLAC VORBIS_COMMENT LYRICS, M4A ©lyr)
    return try {
      val embeddedText = com.liuyuanjun.sonpick.lyric.LrcParser.extractEmbeddedLyricsFromFile(file)
      if (!embeddedText.isNullOrBlank()) {
        com.liuyuanjun.sonpick.lyric.LrcParser.parse(embeddedText)
      } else {
        emptyList()
      }
    } catch (_: Throwable) {
      emptyList()
    }
  }

  private fun extractEmbeddedCoverArt(retriever: MediaMetadataRetriever, namePrefix: String): File? {
    return try {
      val art = retriever.embeddedPicture ?: return null
      val coverDir = com.liuyuanjun.sonpick.engine.AudioCoverExtractor.getCoverCacheDir(context.cacheDir)
      val cacheFile = File(coverDir, "local_cover_${sha256Hex16(namePrefix)}.jpg")
      if (!cacheFile.exists()) {
        FileOutputStream(cacheFile).use { it.write(art) }
      }
      cacheFile
    } catch (_: Throwable) {
      null
    }
  }

  private fun isAudioFile(name: String): Boolean {
    val ext = name.substringAfterLast('.', "").lowercase()
    return AUDIO_EXTENSIONS.contains(ext)
  }

  private fun isVideoFile(name: String): Boolean {
    val ext = name.substringAfterLast('.', "").lowercase()
    return VIDEO_EXTENSIONS.contains(ext)
  }
}

