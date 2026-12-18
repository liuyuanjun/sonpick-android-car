package com.liuyuanjun.sonpick.model

import androidx.annotation.StringRes
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.util.CarStrings
import java.net.URI
import java.net.URLDecoder
import java.util.Locale

enum class LibraryTab(@StringRes val labelRes: Int, private val fallbackLabel: String) {
  SONGS(R.string.library_tab_songs, "Songs"),
  ALBUMS(R.string.library_tab_albums, "Albums"),
  ARTISTS(R.string.library_tab_artists, "Artists"),
  FAVORITES(R.string.library_tab_favorites, "Favorites"),
  RECENT(R.string.library_tab_recent, "History"),
  FOLDERS(R.string.library_tab_folders, "Folders"),
  PLAYLISTS(R.string.library_tab_playlists, "Playlists");

  val label: String
    get() = CarStrings.get(labelRes, fallbackLabel)
}

enum class LibraryQueueType(@StringRes val prefixRes: Int, private val fallbackPrefix: String) {
  ALL_SONGS(R.string.queue_type_all_songs, "All Songs"),
  ALBUM(R.string.queue_type_album, "Album"),
  ARTIST(R.string.queue_type_artist, "Artist"),
  FAVORITES(R.string.queue_type_favorites, "Favorites"),
  RECENT(R.string.queue_type_recent, "Recent"),
  MOST_PLAYED(R.string.queue_type_most_played, "Most Played"),
  FOLDER(R.string.queue_type_folder, "Folder"),
  CUSTOM_PLAYLIST(R.string.queue_type_custom_playlist, "Playlist");

  val prefix: String
    get() = CarStrings.get(prefixRes, fallbackPrefix)
}

data class IndexedSong(
  val item: MediaItem,
  val indexLetter: Char,
  val sortKey: String
)

data class AlbumGroup(
  val id: String,
  val name: String,
  val artist: String,
  val coverUrl: String?,
  val gradientStart: Long,
  val gradientEnd: Long,
  val tracks: List<MediaItem>,
  val totalDurationSec: Int,
  val highlightFormat: String,
  val sources: Set<MediaSource>,
  val indexLetter: Char = '#',
  val sortKey: String = ""
) {
  val trackCount: Int
    get() = tracks.size
}

data class ArtistGroup(
  val id: String,
  val name: String,
  val avatarCoverUrl: String?,
  val gradientStart: Long,
  val gradientEnd: Long,
  val albums: List<AlbumGroup>,
  val tracks: List<MediaItem>,
  val sources: Set<MediaSource>,
  val indexLetter: Char = '#',
  val sortKey: String = ""
) {
  val trackCount: Int
    get() = tracks.size

  val albumCount: Int
    get() = albums.size
}

data class PlaybackQueueContext(
  val label: String,
  val groupType: LibraryQueueType,
  val groupId: String,
  val tracks: List<MediaItem>
)

data class FolderGroup(
  val id: String,
  val name: String,
  val path: String,
  val isUsb: Boolean,
  val coverUrl: String?,
  val gradientStart: Long,
  val gradientEnd: Long,
  val tracks: List<MediaItem>,
  val highlightFormat: String,
  val indexLetter: Char = '#',
  val sortKey: String = ""
) {
  val trackCount: Int
    get() = tracks.size
}

data class CustomPlaylistModel(
  val id: String,
  val name: String,
  val createdAt: Long,
  val trackIds: List<String>
)

data class HistoryTrackItem(
  val track: MediaItem,
  val playCount: Int,
  val lastPlayedAt: Long
)

data class BatchDownloadProgress(
  val label: String,
  val completedCount: Int,
  val totalCount: Int,
  val currentTrackTitle: String,
  val isActive: Boolean
)

data class LibraryGroupingSnapshot(
  val isReady: Boolean = false,
  val mediaById: Map<String, MediaItem> = emptyMap(),
  val allSongs: List<IndexedSong> = emptyList(),
  val allAlbums: List<AlbumGroup> = emptyList(),
  val allArtists: List<ArtistGroup> = emptyList(),
  val allLocalFolders: List<FolderGroup> = emptyList()
)

/**
 * Pure, non-destructive audio library grouping engine.
 * - Filters out video tracks and blank standby items
 * - Normalizes missing/placeholder album and artist tags
 * - Infers album names from meaningful parent folder paths (local paths & URL-encoded WebDAV URLs)
 * - Aggregates into AlbumGroup and ArtistGroup collections with natural track sorting
 */
object LibraryGroupingEngine {
  val UNKNOWN_ALBUM: String
    get() = CarStrings.get(R.string.unknown_album, "Unknown Album")
  val UNKNOWN_ARTIST: String
    get() = CarStrings.get(R.string.unknown_artist, "Unknown Artist")
  val VARIOUS_ARTISTS: String
    get() = CarStrings.get(R.string.various_artists, "Various Artists")

  private val PLACEHOLDER_ALBUMS = setOf(
    "",
    "unknown",
    "<unknown>",
    "unknown album",
    "single",
    "private cloud",
    "private cloud album",
    "local media",
    "usb / tf",
    "未知",
    "未知专辑",
    "未分类",
    "私有云曲库",
    "私有云专辑",
    "云端曲库",
    "本地音乐",
    "车载u盘",
    "车载u盘/tf",
    "default",
    "music",
    "download",
    "downloads",
    "audio",
    "songs",
    "根目录"
  )

  private val PLACEHOLDER_ARTISTS = setOf(
    "",
    "unknown",
    "<unknown>",
    "unknown artist",
    "various artists",
    "未知",
    "未知歌手",
    "未知艺术家",
    "佚名",
    "群星"
  )

  private val GENERIC_FOLDER_NAMES = setOf(
    "music",
    "download",
    "downloads",
    "audio",
    "songs",
    "media",
    "dav",
    "webdav",
    "alist",
    "openlist",
    "storage",
    "emulated",
    "0",
    "sdcard",
    "external",
    "usb",
    "udisk",
    "mnt",
    "media_rw",
    "documents",
    "recordings",
    "podcasts",
    "ringtones",
    "alarms",
    "notifications",
    "root",
    "files",
    "public",
    "home",
    "根目录",
    "音乐",
    "歌曲",
    "下载",
    "本地音乐",
    "我的音乐",
    "私有云"
  )

  private val FORMAT_PRIORITY = mapOf(
    "DSD" to 100,
    "DSF" to 100,
    "DFF" to 100,
    "WAV" to 90,
    "FLAC" to 85,
    "ALAC" to 82,
    "APE" to 80,
    "AIFF" to 78,
    "HI-RES" to 95,
    "M4A" to 60,
    "AAC" to 55,
    "OGG" to 50,
    "OPUS" to 50,
    "MP3" to 40
  )

  private val NATURAL_TOKEN_REGEX = Regex("(\\d+|\\D+)")

  fun normalizeArtist(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return UNKNOWN_ARTIST
    val lower = trimmed.lowercase(Locale.ROOT)
    if (PLACEHOLDER_ARTISTS.contains(lower)) return UNKNOWN_ARTIST
    return trimmed
  }

  fun resolveAlbumName(item: MediaItem): String {
    val rawAlbum = item.album.trim()
    val lowerAlbum = rawAlbum.lowercase(Locale.ROOT)
    if (rawAlbum.isNotEmpty() && !PLACEHOLDER_ALBUMS.contains(lowerAlbum)) {
      return rawAlbum
    }

    val inferredFolder = extractParentFolderName(item.mediaUrl)
    if (!inferredFolder.isNullOrBlank()) {
      return inferredFolder
    }

    return UNKNOWN_ALBUM
  }

  internal fun extractParentFolderName(mediaUrl: String?): String? {
    val raw = mediaUrl?.trim().orEmpty()
    if (raw.isEmpty()) return null

    // Ignore opaque content:// URIs with no directory segments (e.g. content://media/external/audio/media/42)
    if (raw.startsWith("content://", ignoreCase = true)) {
      return null
    }

    val rawPath = try {
      if (raw.startsWith("http://", ignoreCase = true) ||
        raw.startsWith("https://", ignoreCase = true) ||
        raw.startsWith("file://", ignoreCase = true)
      ) {
        URI(raw).rawPath ?: raw
      } else {
        raw.substringBefore('?').substringBefore('#')
      }
    } catch (_: Throwable) {
      raw.substringAfter("://", raw)
        .substringAfter('/', "")
        .substringBefore('?')
        .substringBefore('#')
    }

    val segments = rawPath
      .replace('\\', '/')
      .split('/')
      .filter { it.isNotBlank() }

    if (segments.size < 2) return null

    // Parent folder is the segment immediately preceding the file name
    val parentRaw = segments[segments.size - 2]
    val decoded = decodePathSegment(parentRaw).trim()
    if (decoded.isEmpty() || decoded == "." || decoded == "..") return null

    val lower = decoded.lowercase(Locale.ROOT)
    if (GENERIC_FOLDER_NAMES.contains(lower) || PLACEHOLDER_ALBUMS.contains(lower)) {
      return null
    }

    // Reject numeric-only or drive-letter-like segments
    if (decoded.all { it.isDigit() } || (decoded.length == 2 && decoded[1] == ':')) {
      return null
    }

    return decoded
  }

  private fun decodePathSegment(segment: String): String {
    return try {
      // Preserve literal '+' characters when decoding URI path segments
      URLDecoder.decode(segment.replace("+", "%2B"), "UTF-8")
    } catch (_: Throwable) {
      segment
    }
  }

  fun buildBaseSnapshot(items: List<MediaItem>): LibraryGroupingSnapshot {
    if (items.isEmpty()) return LibraryGroupingSnapshot(isReady = true)
    return LibraryGroupingSnapshot(
      isReady = true,
      mediaById = items.associateBy { it.id },
      allSongs = buildSongList(items),
      allAlbums = groupByAlbums(items),
      allArtists = groupByArtists(items),
      allLocalFolders = groupByLocalFolders(items)
    )
  }

  fun filterSongs(songs: List<IndexedSong>, query: String): List<IndexedSong> {
    val q = query.trim()
    if (q.isEmpty()) return songs
    return songs.filter { song ->
      val item = song.item
      item.title.contains(q, ignoreCase = true) ||
        item.artist.contains(q, ignoreCase = true) ||
        item.album.contains(q, ignoreCase = true)
    }
  }

  fun filterAlbums(albums: List<AlbumGroup>, query: String): List<AlbumGroup> {
    val q = query.trim()
    if (q.isEmpty()) return albums
    return albums.filter { group ->
      group.name.contains(q, ignoreCase = true) ||
        group.artist.contains(q, ignoreCase = true) ||
        group.tracks.any { track ->
          track.title.contains(q, ignoreCase = true) ||
            track.artist.contains(q, ignoreCase = true)
        }
    }
  }

  fun filterArtists(artists: List<ArtistGroup>, query: String): List<ArtistGroup> {
    val q = query.trim()
    if (q.isEmpty()) return artists
    return artists.filter { group ->
      group.name.contains(q, ignoreCase = true) ||
        group.albums.any { it.name.contains(q, ignoreCase = true) } ||
        group.tracks.any { it.title.contains(q, ignoreCase = true) }
    }
  }

  fun filterLocalFolders(folders: List<FolderGroup>, query: String): List<FolderGroup> {
    val q = query.trim()
    if (q.isEmpty()) return folders
    return folders.filter { folder ->
      folder.name.contains(q, ignoreCase = true) ||
        folder.path.contains(q, ignoreCase = true) ||
        folder.tracks.any { track ->
          track.title.contains(q, ignoreCase = true) ||
            track.artist.contains(q, ignoreCase = true)
        }
    }
  }

  fun buildSongList(
    items: List<MediaItem>,
    query: String = "",
    favoriteIds: Set<String>? = null
  ): List<IndexedSong> {
    val audioItems = items.filter { item ->
      item.id.isNotBlank() &&
        !item.isVideo &&
        (favoriteIds == null || favoriteIds.contains(item.id))
    }
    if (audioItems.isEmpty()) return emptyList()

    val normalizedQuery = query.trim()
    val filtered = if (normalizedQuery.isEmpty()) {
      audioItems
    } else {
      audioItems.filter { item ->
        item.title.contains(normalizedQuery, ignoreCase = true) ||
          item.artist.contains(normalizedQuery, ignoreCase = true) ||
          item.album.contains(normalizedQuery, ignoreCase = true)
      }
    }

    return filtered
      .map { item ->
        IndexedSong(
          item = item,
          indexLetter = ChinesePinyinIndex.extractInitial(item.title),
          sortKey = ChinesePinyinIndex.buildSortKey(item.title)
        )
      }
      .sortedWith(
        Comparator { a, b ->
          val cmp = ChinesePinyinIndex.compareLibraryNames(a.item.title, b.item.title)
          if (cmp != 0) cmp else a.item.id.compareTo(b.item.id)
        }
      )
  }

  fun groupByAlbums(
    items: List<MediaItem>,
    query: String = ""
  ): List<AlbumGroup> {
    val audioItems = items.filter { it.id.isNotBlank() && !it.isVideo }
    if (audioItems.isEmpty()) return emptyList()

    val grouped = LinkedHashMap<String, MutableList<MediaItem>>()
    val displayNames = HashMap<String, String>()

    for (item in audioItems) {
      val resolvedName = resolveAlbumName(item)
      val key = resolvedName.lowercase(Locale.ROOT)
      grouped.getOrPut(key) { mutableListOf() }.add(item)
      if (!displayNames.containsKey(key)) {
        displayNames[key] = resolvedName
      }
    }

    val normalizedQuery = query.trim()
    val albumGroups = grouped.entries.map { (key, rawTracks) ->
      val displayName = displayNames[key] ?: UNKNOWN_ALBUM
      val sortedTracks = rawTracks.sortedWith(trackNaturalComparator)
      val distinctArtists = sortedTracks
        .map { normalizeArtist(it.artist) }
        .filter { it != UNKNOWN_ARTIST }
        .distinct()

      val albumArtist = when {
        distinctArtists.isEmpty() -> UNKNOWN_ARTIST
        distinctArtists.size == 1 -> distinctArtists[0]
        distinctArtists.size == 2 -> "${distinctArtists[0]} / ${distinctArtists[1]}"
        else -> VARIOUS_ARTISTS
      }

      val bestCover = pickBestCover(sortedTracks)
      val leadTrack = sortedTracks.first()
      val totalDuration = sortedTracks.sumOf { it.durationSec.coerceAtLeast(0) }
      val highlightFormat = pickHighlightFormat(sortedTracks)
      val sources = sortedTracks.map { it.source }.toSet()

      val indexLetter = if (displayName == UNKNOWN_ALBUM) {
        '#'
      } else {
        ChinesePinyinIndex.extractInitial(displayName)
      }
      val sortKey = if (displayName == UNKNOWN_ALBUM) {
        "1#"
      } else {
        ChinesePinyinIndex.buildSortKey(displayName)
      }

      AlbumGroup(
        id = "album:$key",
        name = displayName,
        artist = albumArtist,
        coverUrl = bestCover,
        gradientStart = leadTrack.gradientStart,
        gradientEnd = leadTrack.gradientEnd,
        tracks = sortedTracks,
        totalDurationSec = totalDuration,
        highlightFormat = highlightFormat,
        sources = sources,
        indexLetter = indexLetter,
        sortKey = sortKey
      )
    }

    val filtered = if (normalizedQuery.isEmpty()) {
      albumGroups
    } else {
      albumGroups.filter { group ->
        group.name.contains(normalizedQuery, ignoreCase = true) ||
          group.artist.contains(normalizedQuery, ignoreCase = true) ||
          group.tracks.any { track ->
            track.title.contains(normalizedQuery, ignoreCase = true) ||
              track.artist.contains(normalizedQuery, ignoreCase = true)
          }
      }
    }

    return filtered.sortedWith(
      compareBy<AlbumGroup> { it.name == UNKNOWN_ALBUM }
        .thenComparator { a, b -> ChinesePinyinIndex.compareLibraryNames(a.name, b.name) }
    )
  }

  fun groupByArtists(
    items: List<MediaItem>,
    query: String = ""
  ): List<ArtistGroup> {
    val audioItems = items.filter { it.id.isNotBlank() && !it.isVideo }
    if (audioItems.isEmpty()) return emptyList()

    val grouped = LinkedHashMap<String, MutableList<MediaItem>>()
    val displayNames = HashMap<String, String>()

    for (item in audioItems) {
      val resolvedArtist = normalizeArtist(item.artist)
      val key = resolvedArtist.lowercase(Locale.ROOT)
      grouped.getOrPut(key) { mutableListOf() }.add(item)
      if (!displayNames.containsKey(key)) {
        displayNames[key] = resolvedArtist
      }
    }

    val normalizedQuery = query.trim()
    val artistGroups = grouped.entries.map { (key, rawTracks) ->
      val displayName = displayNames[key] ?: UNKNOWN_ARTIST
      val albums = groupByAlbums(rawTracks)
      val sortedTracks = albums.flatMap { it.tracks }
      val bestCover = pickBestCover(sortedTracks)
      val leadTrack = sortedTracks.first()
      val sources = sortedTracks.map { it.source }.toSet()

      val indexLetter = if (displayName == UNKNOWN_ARTIST) {
        '#'
      } else {
        ChinesePinyinIndex.extractInitial(displayName)
      }
      val sortKey = if (displayName == UNKNOWN_ARTIST) {
        "1#"
      } else {
        ChinesePinyinIndex.buildSortKey(displayName)
      }

      ArtistGroup(
        id = "artist:$key",
        name = displayName,
        avatarCoverUrl = bestCover,
        gradientStart = leadTrack.gradientStart,
        gradientEnd = leadTrack.gradientEnd,
        albums = albums,
        tracks = sortedTracks,
        sources = sources,
        indexLetter = indexLetter,
        sortKey = sortKey
      )
    }

    val filtered = if (normalizedQuery.isEmpty()) {
      artistGroups
    } else {
      artistGroups.filter { group ->
        group.name.contains(normalizedQuery, ignoreCase = true) ||
          group.albums.any { it.name.contains(normalizedQuery, ignoreCase = true) } ||
          group.tracks.any { it.title.contains(normalizedQuery, ignoreCase = true) }
      }
    }

    return filtered.sortedWith(
      compareBy<ArtistGroup> { it.name == UNKNOWN_ARTIST }
        .thenComparator { a, b -> ChinesePinyinIndex.compareLibraryNames(a.name, b.name) }
    )
  }

  /**
   * Groups local & USB/TF audio tracks by their parent directory path.
   * Excludes WebDAV cloud items (which already have a dedicated cloud directory browser) and videos.
   */
  fun groupByLocalFolders(
    items: List<MediaItem>,
    query: String = ""
  ): List<FolderGroup> {
    val localAudioItems = items.filter {
      it.id.isNotBlank() &&
        !it.isVideo &&
        (it.source == MediaSource.LOCAL || it.source == MediaSource.U_DISK)
    }
    if (localAudioItems.isEmpty()) return emptyList()

    val grouped = LinkedHashMap<String, MutableList<MediaItem>>()
    val canonicalPaths = HashMap<String, String>()
    val displayNames = HashMap<String, String>()

    for (item in localAudioItems) {
      val (path, name) = resolveLocalFolderPathAndName(item)
      val key = path.lowercase(Locale.ROOT)
      grouped.getOrPut(key) { mutableListOf() }.add(item)
      if (!canonicalPaths.containsKey(key)) {
        canonicalPaths[key] = path
        displayNames[key] = name
      }
    }

    val normalizedQuery = query.trim()
    val folderGroups = grouped.entries.map { (key, rawTracks) ->
      val sortedTracks = rawTracks.sortedWith(trackNaturalComparator)
      val folderPath = canonicalPaths[key] ?: "/"
      val folderName = displayNames[key] ?: CarStrings.get(R.string.local_media_library, "Local Media")
      val isUsb = sortedTracks.any { it.source == MediaSource.U_DISK }
      val leadTrack = sortedTracks.first()
      val bestCover = pickBestCover(sortedTracks)
      val highlightFormat = pickHighlightFormat(sortedTracks)

      FolderGroup(
        id = "folder:$key",
        name = folderName,
        path = folderPath,
        isUsb = isUsb,
        coverUrl = bestCover,
        gradientStart = leadTrack.gradientStart,
        gradientEnd = leadTrack.gradientEnd,
        tracks = sortedTracks,
        highlightFormat = highlightFormat,
        indexLetter = ChinesePinyinIndex.extractInitial(folderName),
        sortKey = ChinesePinyinIndex.buildSortKey(folderName)
      )
    }

    val filtered = if (normalizedQuery.isEmpty()) {
      folderGroups
    } else {
      folderGroups.filter { folder ->
        folder.name.contains(normalizedQuery, ignoreCase = true) ||
          folder.path.contains(normalizedQuery, ignoreCase = true) ||
          folder.tracks.any { track ->
            track.title.contains(normalizedQuery, ignoreCase = true) ||
              track.artist.contains(normalizedQuery, ignoreCase = true)
          }
      }
    }

    return filtered.sortedWith(
      compareByDescending<FolderGroup> { it.isUsb }
        .thenComparator { a, b -> ChinesePinyinIndex.compareLibraryNames(a.name, b.name) }
        .thenBy { it.path }
    )
  }

  private fun resolveLocalFolderPathAndName(item: MediaItem): Pair<String, String> {
    val raw = item.mediaUrl.trim()
    if (raw.isEmpty() || raw.startsWith("content://", ignoreCase = true)) {
      return "content://media" to CarStrings.get(R.string.local_media_library, "Local Media")
    }
    val cleaned = raw
      .removePrefix("file://")
      .replace('\\', '/')
      .substringBefore('?')
      .substringBefore('#')
    val lastSlash = cleaned.lastIndexOf('/')
    if (lastSlash <= 0) {
      val rootName = if (item.source == MediaSource.U_DISK) {
        CarStrings.get(R.string.usb_root_folder, "USB Root")
      } else {
        CarStrings.get(R.string.local_root_folder, "Local Root")
      }
      return "/" to rootName
    }
    val parentPath = cleaned.substring(0, lastSlash)
    val folderName = parentPath.substringAfterLast('/').ifBlank {
      if (item.source == MediaSource.U_DISK) {
        CarStrings.get(R.string.usb_root_folder, "USB Root")
      } else {
        CarStrings.get(R.string.local_root_folder, "Local Root")
      }
    }
    return parentPath to folderName
  }

  private fun pickBestCover(tracks: List<MediaItem>): String? {
    // Prefer local file covers first for instant offline rendering, then any valid URL
    val localCover = tracks.firstOrNull {
      val url = it.coverUrl
      !url.isNullOrBlank() && (url.startsWith("/") || url.startsWith("file://") || url.startsWith("content://"))
    }?.coverUrl
    if (!localCover.isNullOrBlank()) return localCover
    return tracks.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl
  }

  private fun pickHighlightFormat(tracks: List<MediaItem>): String {
    return tracks
      .map { it.format.trim().uppercase(Locale.ROOT) }
      .filter { it.isNotBlank() }
      .maxByOrNull { fmt -> FORMAT_PRIORITY[fmt] ?: 10 }
      ?: "AUDIO"
  }

  private val trackNaturalComparator = Comparator<MediaItem> { a, b ->
    val titleCmp = compareNatural(a.title, b.title)
    if (titleCmp != 0) titleCmp else a.id.compareTo(b.id)
  }

  internal fun compareNatural(a: String, b: String): Int {
    val tokensA = NATURAL_TOKEN_REGEX.findAll(a.trim().lowercase(Locale.ROOT)).map { it.value }.toList()
    val tokensB = NATURAL_TOKEN_REGEX.findAll(b.trim().lowercase(Locale.ROOT)).map { it.value }.toList()
    val minLen = minOf(tokensA.size, tokensB.size)
    for (i in 0 until minLen) {
      val tA = tokensA[i]
      val tB = tokensB[i]
      if (tA == tB) continue
      val numA = tA.toLongOrNull()
      val numB = tB.toLongOrNull()
      if (numA != null && numB != null) {
        val cmp = numA.compareTo(numB)
        if (cmp != 0) return cmp
      } else {
        val cmp = tA.compareTo(tB)
        if (cmp != 0) return cmp
      }
    }
    return tokensA.size.compareTo(tokensB.size)
  }
}
