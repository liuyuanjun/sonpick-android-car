package com.liuyuanjun.sonpick.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.data.db.PlayHistoryEntity
import com.liuyuanjun.sonpick.model.AlbumGroup
import com.liuyuanjun.sonpick.model.ArtistGroup
import com.liuyuanjun.sonpick.model.BatchDownloadProgress
import com.liuyuanjun.sonpick.model.CustomPlaylistModel
import com.liuyuanjun.sonpick.model.FolderGroup
import com.liuyuanjun.sonpick.model.LibraryGroupingEngine
import com.liuyuanjun.sonpick.model.LibraryGroupingSnapshot
import com.liuyuanjun.sonpick.model.LibraryQueueType
import com.liuyuanjun.sonpick.model.LibraryTab
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.model.PlaybackQueueContext
import com.liuyuanjun.sonpick.ui.components.AlphabetIndexBar
import com.liuyuanjun.sonpick.ui.components.AlphabetScrubBubble
import com.liuyuanjun.sonpick.ui.components.CarSubScreenHeader
import com.liuyuanjun.sonpick.ui.components.resolveCoilCoverModel
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBg
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarCyan
import com.liuyuanjun.sonpick.ui.theme.CarCyanGlow
import com.liuyuanjun.sonpick.ui.theme.CarGreen
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.CarUiTokens
import com.liuyuanjun.sonpick.ui.theme.LocalIsLitePerformanceMode
import com.liuyuanjun.sonpick.util.CarStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private sealed class LibraryDetailTarget {
  data object Root : LibraryDetailTarget()
  data class Album(val albumId: String) : LibraryDetailTarget()
  data class Artist(val artistId: String) : LibraryDetailTarget()
  data class Folder(val folderId: String) : LibraryDetailTarget()
  data class Playlist(val playlistId: String) : LibraryDetailTarget()
}

/**
 * Full-screen automotive Music Library supporting Album Cover Grid and Artist Avatar List,
 * detail drill-down, live source filtering, folder-name album fallback, and dedicated queue playback.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MusicLibraryScreen(
  mediaList: List<MediaItem>,
  currentMedia: MediaItem,
  isPlaying: Boolean,
  selectedSource: MediaSource?,
  sourceCounts: Map<MediaSource?, Int>,
  activeQueueContext: PlaybackQueueContext?,
  favoriteIds: Set<String>,
  isTrackPreloaded: (String) -> Boolean,
  onSelectSource: (MediaSource?) -> Unit,
  onPlayAlbum: (album: AlbumGroup, startTrack: MediaItem?, shuffle: Boolean) -> Unit,
  onPlayArtist: (artist: ArtistGroup, startTrack: MediaItem?, shuffle: Boolean) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onScanLocalMedia: () -> Unit,
  onOpenPrivateCloud: () -> Unit,
  onClose: () -> Unit,
  isLiteMode: Boolean = false,
  onPlayTrackList: (
    tracks: List<MediaItem>,
    startTrack: MediaItem?,
    label: String,
    groupType: LibraryQueueType,
    groupId: String,
    shuffle: Boolean
  ) -> Unit = { _, _, _, _, _, _ -> },
  onReturnToNowPlaying: () -> Unit = onClose,
  recentHistory: List<PlayHistoryEntity> = emptyList(),
  mostPlayedHistory: List<PlayHistoryEntity> = emptyList(),
  customPlaylists: List<CustomPlaylistModel> = emptyList(),
  batchDownloadProgress: BatchDownloadProgress? = null,
  onClearPlayHistory: () -> Unit = {},
  onCreatePlaylist: (String) -> String? = { null },
  onDeletePlaylist: (String) -> Unit = {},
  onAddTrackToPlaylist: (playlistId: String, trackId: String) -> Unit = { _, _ -> },
  onRemoveTrackFromPlaylist: (playlistId: String, trackId: String) -> Unit = { _, _ -> },
  onBatchOfflineDownload: (tracks: List<MediaItem>, label: String) -> Unit = { _, _ -> },
  onCancelBatchDownload: () -> Unit = {},
  onRequestTrackCover: (MediaItem) -> Unit = {},
  modifier: Modifier = Modifier
) {
  var activeTab by rememberSaveable { mutableStateOf(LibraryTab.ALBUMS) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var detailTarget by remember { mutableStateOf<LibraryDetailTarget>(LibraryDetailTarget.Root) }
  var showCreatePlaylistDialog by remember { mutableStateOf(false) }
  var trackPendingAddToPlaylist by remember { mutableStateOf<MediaItem?>(null) }

  // Hoisted scroll states survive Root <-> Detail transitions and tab switches
  val songsListState = rememberLazyListState()
  val favoritesListState = rememberLazyListState()
  val albumGridState = rememberLazyGridState()
  val artistGridState = rememberLazyGridState()
  val folderGridState = rememberLazyGridState()

  // Off-main-thread library grouping so large local/WebDAV catalogs never block UI frames
  val librarySnapshot by produceState(
    initialValue = LibraryGroupingSnapshot(isReady = mediaList.isEmpty()),
    key1 = mediaList
  ) {
    value = withContext(Dispatchers.Default) {
      LibraryGroupingEngine.buildBaseSnapshot(mediaList)
    }
  }

  val mediaById = librarySnapshot.mediaById
  val allSongs = librarySnapshot.allSongs
  val allAlbums = librarySnapshot.allAlbums
  val allArtists = librarySnapshot.allArtists
  val allLocalFolders = librarySnapshot.allLocalFolders
  val allFavorites = remember(allSongs, favoriteIds) {
    if (favoriteIds.isEmpty()) emptyList() else allSongs.filter { favoriteIds.contains(it.item.id) }
  }

  // Filter pre-sorted collections in O(N) without re-grouping or re-sorting Pinyin keys
  val displayedSongs = remember(allSongs, searchQuery) {
    LibraryGroupingEngine.filterSongs(allSongs, searchQuery)
  }
  val displayedAlbums = remember(allAlbums, searchQuery) {
    LibraryGroupingEngine.filterAlbums(allAlbums, searchQuery)
  }
  val displayedArtists = remember(allArtists, searchQuery) {
    LibraryGroupingEngine.filterArtists(allArtists, searchQuery)
  }
  val displayedFavorites = remember(allFavorites, searchQuery) {
    LibraryGroupingEngine.filterSongs(allFavorites, searchQuery)
  }
  val displayedFolders = remember(allLocalFolders, searchQuery) {
    LibraryGroupingEngine.filterLocalFolders(allLocalFolders, searchQuery)
  }
  val displayedPlaylists = remember(customPlaylists, searchQuery) {
    val q = searchQuery.trim()
    if (q.isEmpty()) customPlaylists else customPlaylists.filter { it.name.contains(q, ignoreCase = true) }
  }

  val selectedAlbum = remember(detailTarget, allAlbums) {
    val target = detailTarget as? LibraryDetailTarget.Album ?: return@remember null
    allAlbums.firstOrNull { it.id == target.albumId }
  }
  val selectedArtist = remember(detailTarget, allArtists) {
    val target = detailTarget as? LibraryDetailTarget.Artist ?: return@remember null
    allArtists.firstOrNull { it.id == target.artistId }
  }
  val selectedFolder = remember(detailTarget, allLocalFolders) {
    val target = detailTarget as? LibraryDetailTarget.Folder ?: return@remember null
    allLocalFolders.firstOrNull { it.id == target.folderId }
  }
  val selectedPlaylist = remember(detailTarget, customPlaylists) {
    val target = detailTarget as? LibraryDetailTarget.Playlist ?: return@remember null
    customPlaylists.firstOrNull { it.id == target.playlistId }
  }

  // Safely pop back to root if source filter changed and the open group no longer exists
  LaunchedEffect(librarySnapshot.isReady, detailTarget, selectedAlbum, selectedArtist, selectedFolder, selectedPlaylist) {
    if (!librarySnapshot.isReady) return@LaunchedEffect
    when (detailTarget) {
      is LibraryDetailTarget.Album -> if (selectedAlbum == null) detailTarget = LibraryDetailTarget.Root
      is LibraryDetailTarget.Artist -> if (selectedArtist == null) detailTarget = LibraryDetailTarget.Root
      is LibraryDetailTarget.Folder -> if (selectedFolder == null) detailTarget = LibraryDetailTarget.Root
      is LibraryDetailTarget.Playlist -> if (selectedPlaylist == null) detailTarget = LibraryDetailTarget.Root
      LibraryDetailTarget.Root -> Unit
    }
  }

  BackHandler {
    if (detailTarget != LibraryDetailTarget.Root) {
      detailTarget = LibraryDetailTarget.Root
    } else {
      onClose()
    }
  }

  val isLiteMode = LocalIsLitePerformanceMode.current || isLiteMode
  Box(
    modifier = modifier
      .fillMaxSize()
      .then(
        if (isLiteMode) Modifier.background(CarBg)
        else Modifier.background(
          Brush.verticalGradient(
            colors = listOf(
              CarBg,
              CarSurface
            )
          )
        )
      )
      .testTag("music_library_screen")
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
      if (batchDownloadProgress != null && batchDownloadProgress.isActive) {
        BatchDownloadBanner(
          progress = batchDownloadProgress,
          onCancel = onCancelBatchDownload,
          modifier = Modifier.padding(bottom = 8.dp)
        )
      }

      AnimatedContent(
        targetState = detailTarget,
        transitionSpec = {
          if (isLiteMode) {
            EnterTransition.None togetherWith ExitTransition.None
          } else if (targetState != LibraryDetailTarget.Root) {
            (slideInHorizontally(initialOffsetX = { it / 5 }) + fadeIn()) togetherWith
              (slideOutHorizontally(targetOffsetX = { -it / 6 }) + fadeOut())
          } else {
            (slideInHorizontally(initialOffsetX = { -it / 5 }) + fadeIn()) togetherWith
              (slideOutHorizontally(targetOffsetX = { it / 6 }) + fadeOut())
          }
        },
        label = "library_detail_transition",
        modifier = Modifier.weight(1f)
      ) { target ->
        when (target) {
          LibraryDetailTarget.Root -> {
            Column(modifier = Modifier.fillMaxSize()) {
              LibraryRootHeader(
                activeTab = activeTab,
                songCount = allSongs.size,
                albumCount = allAlbums.size,
                artistCount = allArtists.size,
                favoriteCount = allFavorites.size,
                recentCount = recentHistory.size,
                folderCount = allLocalFolders.size,
                playlistCount = customPlaylists.size,
                searchQuery = searchQuery,
                selectedSource = selectedSource,
                sourceCounts = sourceCounts,
                activeQueueContext = activeQueueContext,
                onSelectTab = { activeTab = it },
                onSearchChange = { searchQuery = it },
                onSelectSource = onSelectSource,
                onClose = onClose
              )

              Spacer(modifier = Modifier.height(10.dp))

              when (activeTab) {
                LibraryTab.SONGS -> {
                  if (displayedSongs.isEmpty()) {
                    LibraryEmptyState(
                      isSearchEmpty = searchQuery.isNotBlank(),
                      selectedSource = selectedSource,
                      tab = LibraryTab.SONGS,
                      onClearSearch = { searchQuery = "" },
                      onScanLocalMedia = onScanLocalMedia,
                      onOpenPrivateCloud = onOpenPrivateCloud,
                      modifier = Modifier.weight(1f)
                    )
                  } else {
                    val queueTracks = remember(displayedSongs) { displayedSongs.map { it.item } }
                    val sourceScopeTag = selectedSource?.name ?: "ALL"
                    val allSongsLabel = stringResource(R.string.queue_type_all_songs)
                    SongsListContent(
                      songs = displayedSongs,
                      sectionLabel = allSongsLabel,
                      listTestTag = "all_songs_list",
                      currentMedia = currentMedia,
                      isPlaying = isPlaying,
                      favoriteIds = favoriteIds,
                      isTrackPreloaded = isTrackPreloaded,
                      onPlayAll = {
                        onPlayTrackList(
                          queueTracks,
                          null,
                          allSongsLabel,
                          LibraryQueueType.ALL_SONGS,
                          "all_songs:$sourceScopeTag",
                          false
                        )
                      },
                      onShuffleAll = {
                        onPlayTrackList(
                          queueTracks,
                          null,
                          allSongsLabel,
                          LibraryQueueType.ALL_SONGS,
                          "all_songs:$sourceScopeTag",
                          true
                        )
                      },
                      onPlayTrack = { track ->
                        onPlayTrackList(
                          queueTracks,
                          track,
                          allSongsLabel,
                          LibraryQueueType.ALL_SONGS,
                          "all_songs:$sourceScopeTag",
                          false
                        )
                      },
                      onToggleFavorite = onToggleFavorite,
                      onAddToPlaylist = { track -> trackPendingAddToPlaylist = track },
                      onRequestTrackCover = onRequestTrackCover,
                      listState = songsListState,
                      modifier = Modifier.weight(1f)
                    )
                  }
                }

                LibraryTab.ALBUMS -> {
                  if (displayedAlbums.isEmpty()) {
                    LibraryEmptyState(
                      isSearchEmpty = searchQuery.isNotBlank(),
                      selectedSource = selectedSource,
                      tab = LibraryTab.ALBUMS,
                      onClearSearch = { searchQuery = "" },
                      onScanLocalMedia = onScanLocalMedia,
                      onOpenPrivateCloud = onOpenPrivateCloud,
                      modifier = Modifier.weight(1f)
                    )
                  } else {
                    AlbumGridContent(
                      albums = displayedAlbums,
                      activeQueueContext = activeQueueContext,
                      isPlaying = isPlaying,
                      onOpenAlbum = { album -> detailTarget = LibraryDetailTarget.Album(album.id) },
                      onQuickPlayAlbum = { album -> onPlayAlbum(album, null, false) },
                      onRequestTrackCover = onRequestTrackCover,
                      gridState = albumGridState,
                      modifier = Modifier.weight(1f)
                    )
                  }
                }

                LibraryTab.ARTISTS -> {
                  if (displayedArtists.isEmpty()) {
                    LibraryEmptyState(
                      isSearchEmpty = searchQuery.isNotBlank(),
                      selectedSource = selectedSource,
                      tab = LibraryTab.ARTISTS,
                      onClearSearch = { searchQuery = "" },
                      onScanLocalMedia = onScanLocalMedia,
                      onOpenPrivateCloud = onOpenPrivateCloud,
                      modifier = Modifier.weight(1f)
                    )
                  } else {
                    ArtistCircleGridContent(
                      artists = displayedArtists,
                      activeQueueContext = activeQueueContext,
                      isPlaying = isPlaying,
                      onOpenArtist = { artist -> detailTarget = LibraryDetailTarget.Artist(artist.id) },
                      onQuickPlayArtist = { artist -> onPlayArtist(artist, null, false) },
                      onRequestTrackCover = onRequestTrackCover,
                      gridState = artistGridState,
                      modifier = Modifier.weight(1f)
                    )
                  }
                }

                LibraryTab.FAVORITES -> {
                  if (displayedFavorites.isEmpty()) {
                    LibraryEmptyState(
                      isSearchEmpty = searchQuery.isNotBlank(),
                      selectedSource = selectedSource,
                      tab = LibraryTab.FAVORITES,
                      onClearSearch = { searchQuery = "" },
                      onScanLocalMedia = onScanLocalMedia,
                      onOpenPrivateCloud = onOpenPrivateCloud,
                      modifier = Modifier.weight(1f)
                    )
                  } else {
                    val favTracks = remember(displayedFavorites) { displayedFavorites.map { it.item } }
                    val uncachedFavCloud = remember(favTracks, isTrackPreloaded) {
                      favTracks.count { it.source == MediaSource.WEBDAV && !it.isVideo && !isTrackPreloaded(it.id) }
                    }
                    val sourceScopeTag = selectedSource?.name ?: "ALL"
                    val favoritesLabel = stringResource(R.string.queue_type_favorites)
                    SongsListContent(
                      songs = displayedFavorites,
                      sectionLabel = favoritesLabel,
                      listTestTag = "favorites_songs_list",
                      currentMedia = currentMedia,
                      isPlaying = isPlaying,
                      favoriteIds = favoriteIds,
                      isTrackPreloaded = isTrackPreloaded,
                      onPlayAll = {
                        onPlayTrackList(
                          favTracks,
                          null,
                          favoritesLabel,
                          LibraryQueueType.FAVORITES,
                          "favorites:$sourceScopeTag",
                          false
                        )
                      },
                      onShuffleAll = {
                        onPlayTrackList(
                          favTracks,
                          null,
                          favoritesLabel,
                          LibraryQueueType.FAVORITES,
                          "favorites:$sourceScopeTag",
                          true
                        )
                      },
                      onPlayTrack = { track ->
                        onPlayTrackList(
                          favTracks,
                          track,
                          favoritesLabel,
                          LibraryQueueType.FAVORITES,
                          "favorites:$sourceScopeTag",
                          false
                        )
                      },
                      onToggleFavorite = onToggleFavorite,
                      onAddToPlaylist = { track -> trackPendingAddToPlaylist = track },
                      uncachedCloudCount = uncachedFavCloud,
                      onBatchDownload = { onBatchOfflineDownload(favTracks, favoritesLabel) },
                      onRequestTrackCover = onRequestTrackCover,
                      listState = favoritesListState,
                      modifier = Modifier.weight(1f)
                    )
                  }
                }

                LibraryTab.RECENT -> {
                  HistoryTabContent(
                    recentHistory = recentHistory,
                    mostPlayedHistory = mostPlayedHistory,
                    mediaById = mediaById,
                    searchQuery = searchQuery,
                    currentMedia = currentMedia,
                    isPlaying = isPlaying,
                    favoriteIds = favoriteIds,
                    isTrackPreloaded = isTrackPreloaded,
                    onPlayQueue = onPlayTrackList,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = { track -> trackPendingAddToPlaylist = track },
                    onClearHistory = onClearPlayHistory,
                    modifier = Modifier.weight(1f)
                  )
                }

                LibraryTab.FOLDERS -> {
                  if (displayedFolders.isEmpty()) {
                    LibraryEmptyState(
                      isSearchEmpty = searchQuery.isNotBlank(),
                      selectedSource = selectedSource,
                      tab = LibraryTab.FOLDERS,
                      onClearSearch = { searchQuery = "" },
                      onScanLocalMedia = onScanLocalMedia,
                      onOpenPrivateCloud = onOpenPrivateCloud,
                      modifier = Modifier.weight(1f)
                    )
                  } else {
                    FolderGridContent(
                      folders = displayedFolders,
                      activeQueueContext = activeQueueContext,
                      isPlaying = isPlaying,
                      onOpenFolder = { folder -> detailTarget = LibraryDetailTarget.Folder(folder.id) },
                      onQuickPlayFolder = { folder ->
                        onPlayTrackList(
                          folder.tracks,
                          null,
                          CarStrings.format(R.string.queue_label_folder, "Folder · %1\$s", folder.name),
                          LibraryQueueType.FOLDER,
                          folder.id,
                          false
                        )
                      },
                      gridState = folderGridState,
                      modifier = Modifier.weight(1f)
                    )
                  }
                }

                LibraryTab.PLAYLISTS -> {
                  CustomPlaylistsTabContent(
                    playlists = displayedPlaylists,
                    mediaById = mediaById,
                    activeQueueContext = activeQueueContext,
                    isPlaying = isPlaying,
                    onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                    onOpenPlaylist = { pl -> detailTarget = LibraryDetailTarget.Playlist(pl.id) },
                    onQuickPlayPlaylist = { pl, tracks ->
                      onPlayTrackList(
                        tracks,
                        null,
                        CarStrings.format(R.string.queue_label_playlist, "Playlist · %1\$s", pl.name),
                        LibraryQueueType.CUSTOM_PLAYLIST,
                        pl.id,
                        false
                      )
                    },
                    onDeletePlaylist = onDeletePlaylist,
                    modifier = Modifier.weight(1f)
                  )
                }
              }
            }
          }

          is LibraryDetailTarget.Album -> {
            val album = selectedAlbum
            if (album != null) {
              val matchingArtist = remember(album.artist, allArtists) {
                allArtists.firstOrNull { it.name.equals(album.artist, ignoreCase = true) }
              }
              AlbumDetailView(
                album = album,
                currentMedia = currentMedia,
                isPlaying = isPlaying,
                isActiveQueue = activeQueueContext?.groupId == album.id,
                favoriteIds = favoriteIds,
                isTrackPreloaded = isTrackPreloaded,
                onBack = { detailTarget = LibraryDetailTarget.Root },
                onOpenArtist = matchingArtist?.let { artist ->
                  { detailTarget = LibraryDetailTarget.Artist(artist.id) }
                },
                onPlayAll = { onPlayAlbum(album, null, false) },
                onShuffleAll = { onPlayAlbum(album, null, true) },
                onBatchDownload = { onBatchOfflineDownload(album.tracks, album.name) },
                onSelectTrack = { track -> onPlayAlbum(album, track, false) },
                onToggleFavorite = onToggleFavorite,
                onAddToPlaylist = { track -> trackPendingAddToPlaylist = track },
                onRequestTrackCover = onRequestTrackCover
              )
            }
          }

          is LibraryDetailTarget.Artist -> {
            val artist = selectedArtist
            if (artist != null) {
              ArtistDetailView(
                artist = artist,
                currentMedia = currentMedia,
                isPlaying = isPlaying,
                isActiveQueue = activeQueueContext?.groupId == artist.id,
                favoriteIds = favoriteIds,
                isTrackPreloaded = isTrackPreloaded,
                onBack = { detailTarget = LibraryDetailTarget.Root },
                onOpenAlbum = { album -> detailTarget = LibraryDetailTarget.Album(album.id) },
                onPlayAll = { onPlayArtist(artist, null, false) },
                onShuffleAll = { onPlayArtist(artist, null, true) },
                onPlaySingleAlbum = { album -> onPlayAlbum(album, null, false) },
                onSelectTrack = { track -> onPlayArtist(artist, track, false) },
                onToggleFavorite = onToggleFavorite,
                onAddToPlaylist = { track -> trackPendingAddToPlaylist = track },
                onRequestTrackCover = onRequestTrackCover
              )
            }
          }

          is LibraryDetailTarget.Folder -> {
            val folder = selectedFolder
            if (folder != null) {
              val folderQueueLabel = stringResource(R.string.queue_label_folder, folder.name)
              FolderDetailView(
                folder = folder,
                currentMedia = currentMedia,
                isPlaying = isPlaying,
                isActiveQueue = activeQueueContext?.groupId == folder.id,
                favoriteIds = favoriteIds,
                isTrackPreloaded = isTrackPreloaded,
                onBack = { detailTarget = LibraryDetailTarget.Root },
                onPlayAll = {
                  onPlayTrackList(
                    folder.tracks,
                    null,
                    folderQueueLabel,
                    LibraryQueueType.FOLDER,
                    folder.id,
                    false
                  )
                },
                onShuffleAll = {
                  onPlayTrackList(
                    folder.tracks,
                    null,
                    folderQueueLabel,
                    LibraryQueueType.FOLDER,
                    folder.id,
                    true
                  )
                },
                onSelectTrack = { track ->
                  onPlayTrackList(
                    folder.tracks,
                    track,
                    folderQueueLabel,
                    LibraryQueueType.FOLDER,
                    folder.id,
                    false
                  )
                },
                onToggleFavorite = onToggleFavorite,
                onAddToPlaylist = { track -> trackPendingAddToPlaylist = track }
              )
            }
          }

          is LibraryDetailTarget.Playlist -> {
            val playlist = selectedPlaylist
            if (playlist != null) {
              val playlistTracks = remember(playlist.trackIds, mediaById) {
                playlist.trackIds.mapNotNull { mediaById[it] }
              }
              val playlistQueueLabel = stringResource(R.string.queue_label_playlist, playlist.name)
              CustomPlaylistDetailView(
                playlist = playlist,
                tracks = playlistTracks,
                currentMedia = currentMedia,
                isPlaying = isPlaying,
                isActiveQueue = activeQueueContext?.groupId == playlist.id,
                favoriteIds = favoriteIds,
                isTrackPreloaded = isTrackPreloaded,
                onBack = { detailTarget = LibraryDetailTarget.Root },
                onPlayAll = {
                  onPlayTrackList(
                    playlistTracks,
                    null,
                    playlistQueueLabel,
                    LibraryQueueType.CUSTOM_PLAYLIST,
                    playlist.id,
                    false
                  )
                },
                onShuffleAll = {
                  onPlayTrackList(
                    playlistTracks,
                    null,
                    playlistQueueLabel,
                    LibraryQueueType.CUSTOM_PLAYLIST,
                    playlist.id,
                    true
                  )
                },
                onBatchDownload = { onBatchOfflineDownload(playlistTracks, playlist.name) },
                onSelectTrack = { track ->
                  onPlayTrackList(
                    playlistTracks,
                    track,
                    playlistQueueLabel,
                    LibraryQueueType.CUSTOM_PLAYLIST,
                    playlist.id,
                    false
                  )
                },
                onToggleFavorite = onToggleFavorite,
                onRemoveTrack = { trackId -> onRemoveTrackFromPlaylist(playlist.id, trackId) }
              )
            }
          }
        }
      }
    }

    if (showCreatePlaylistDialog) {
      CreatePlaylistDialog(
        onDismiss = { showCreatePlaylistDialog = false },
        onCreate = { name -> onCreatePlaylist(name) }
      )
    }

    trackPendingAddToPlaylist?.let { pendingTrack ->
      AddToPlaylistDialog(
        track = pendingTrack,
        playlists = customPlaylists,
        onSelectPlaylist = { plId -> onAddTrackToPlaylist(plId, pendingTrack.id) },
        onCreateAndAdd = { newName ->
          val createdId = onCreatePlaylist(newName)
          if (!createdId.isNullOrBlank()) {
            onAddTrackToPlaylist(createdId, pendingTrack.id)
          }
        },
        onDismiss = { trackPendingAddToPlaylist = null }
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryRootHeader(
  activeTab: LibraryTab,
  songCount: Int,
  albumCount: Int,
  artistCount: Int,
  favoriteCount: Int,
  recentCount: Int,
  folderCount: Int,
  playlistCount: Int,
  searchQuery: String,
  selectedSource: MediaSource?,
  sourceCounts: Map<MediaSource?, Int>,
  activeQueueContext: PlaybackQueueContext?,
  onSelectTab: (LibraryTab) -> Unit,
  onSearchChange: (String) -> Unit,
  onSelectSource: (MediaSource?) -> Unit,
  onClose: () -> Unit
) {
  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val isWide = maxWidth >= 600.dp

    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      // Row 1: Unified Single-Row 44dp Header + 7-Tab Scrollable Segmented Switcher + Search + Compact Close
      CarSubScreenHeader(
        title = stringResource(R.string.library_title),
        icon = Icons.Default.LibraryMusic,
        iconTint = CarCyan,
        showBackArrow = false,
        showCloseButton = true,
        onClose = onClose,
        closeButtonTestTag = "close_music_library_btn",
        closeContentDescription = stringResource(R.string.library_close_cd),
        centerContent = {
          Row(
            modifier = Modifier
              .weight(1f, fill = false)
              .horizontalScroll(rememberScrollState())
              .clip(CarUiTokens.CardShape)
              .background(CarSurfaceVariant.copy(alpha = 0.85f))
              .border(0.8.dp, CarBorder.copy(alpha = 0.7f), CarUiTokens.CardShape)
              .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
          ) {
            LibrarySegmentedTab(
              label = "${stringResource(R.string.library_tab_songs)} $songCount",
              icon = Icons.Default.MusicNote,
              isSelected = activeTab == LibraryTab.SONGS,
              onClick = { onSelectTab(LibraryTab.SONGS) },
              testTag = "library_tab_songs"
            )
            LibrarySegmentedTab(
              label = "${stringResource(R.string.library_tab_albums)} $albumCount",
              icon = Icons.Default.Album,
              isSelected = activeTab == LibraryTab.ALBUMS,
              onClick = { onSelectTab(LibraryTab.ALBUMS) },
              testTag = "library_tab_albums"
            )
            LibrarySegmentedTab(
              label = "${stringResource(R.string.library_tab_artists)} $artistCount",
              icon = Icons.Default.Person,
              isSelected = activeTab == LibraryTab.ARTISTS,
              onClick = { onSelectTab(LibraryTab.ARTISTS) },
              testTag = "library_tab_artists"
            )
            LibrarySegmentedTab(
              label = "${stringResource(R.string.library_tab_favorites)} $favoriteCount",
              icon = Icons.Default.Favorite,
              isSelected = activeTab == LibraryTab.FAVORITES,
              onClick = { onSelectTab(LibraryTab.FAVORITES) },
              testTag = "library_tab_favorites"
            )
            LibrarySegmentedTab(
              label = "${stringResource(R.string.library_tab_recent)} $recentCount",
              icon = Icons.Default.History,
              isSelected = activeTab == LibraryTab.RECENT,
              onClick = { onSelectTab(LibraryTab.RECENT) },
              testTag = "library_tab_recent"
            )
            LibrarySegmentedTab(
              label = "${stringResource(R.string.library_tab_folders)} $folderCount",
              icon = Icons.Default.Folder,
              isSelected = activeTab == LibraryTab.FOLDERS,
              onClick = { onSelectTab(LibraryTab.FOLDERS) },
              testTag = "library_tab_folders"
            )
            LibrarySegmentedTab(
              label = "${stringResource(R.string.library_tab_playlists)} $playlistCount",
              icon = Icons.Default.QueueMusic,
              isSelected = activeTab == LibraryTab.PLAYLISTS,
              onClick = { onSelectTab(LibraryTab.PLAYLISTS) },
              testTag = "library_tab_playlists"
            )
          }
        },
        actions = if (isWide) {
          {
            LibrarySearchInput(
              value = searchQuery,
              onValueChange = onSearchChange,
              modifier = Modifier.width(176.dp)
            )
          }
        } else {
          null
        }
      )

      if (!isWide) {
        LibrarySearchInput(
          value = searchQuery,
          onValueChange = onSearchChange,
          modifier = Modifier.fillMaxWidth()
        )
      }

      // Row 2: Source Filter Bar + Active Queue Indicator
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f, fill = false)
        ) {
          val allCount = sourceCounts[null]
          val uDiskCount = sourceCounts[MediaSource.U_DISK]
          val webDavCount = sourceCounts[MediaSource.WEBDAV]
          val localCount = sourceCounts[MediaSource.LOCAL]
          val filterAllText = stringResource(R.string.library_filter_all)
          val filterUsbText = stringResource(R.string.source_usb_full)
          val filterCloudText = stringResource(R.string.source_webdav)
          val filterLocalText = stringResource(R.string.source_local)

          SourceFilterChip(
            label = if (allCount != null) "$filterAllText $allCount" else filterAllText,
            icon = null,
            isSelected = selectedSource == null,
            onClick = { onSelectSource(null) },
            testTag = "library_source_all"
          )
          SourceFilterChip(
            label = if (uDiskCount != null) "$filterUsbText $uDiskCount" else filterUsbText,
            icon = Icons.Default.Usb,
            isSelected = selectedSource == MediaSource.U_DISK,
            onClick = { onSelectSource(MediaSource.U_DISK) },
            testTag = "library_source_udisk"
          )
          SourceFilterChip(
            label = if (webDavCount != null) "$filterCloudText $webDavCount" else filterCloudText,
            icon = Icons.Default.Cloud,
            isSelected = selectedSource == MediaSource.WEBDAV,
            onClick = { onSelectSource(MediaSource.WEBDAV) },
            testTag = "library_source_webdav"
          )
          SourceFilterChip(
            label = if (localCount != null) "$filterLocalText $localCount" else filterLocalText,
            icon = Icons.Default.Folder,
            isSelected = selectedSource == MediaSource.LOCAL,
            onClick = { onSelectSource(MediaSource.LOCAL) },
            testTag = "library_source_local"
          )
        }

        if (activeQueueContext != null && isWide) {
          Spacer(modifier = Modifier.width(8.dp))
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(CarCyan.copy(alpha = 0.14f))
              .border(0.8.dp, CarCyan.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
              .padding(horizontal = 10.dp, vertical = 5.dp)
              .testTag("library_active_queue_badge")
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.GraphicEq,
                contentDescription = null,
                tint = CarCyan,
                modifier = Modifier.size(13.dp)
              )
              Spacer(modifier = Modifier.width(5.dp))
              Text(
                text = stringResource(R.string.library_active_queue_prefix, activeQueueContext.label),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = CarCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LibrarySegmentedTab(
  label: String,
  icon: ImageVector,
  isSelected: Boolean,
  onClick: () -> Unit,
  testTag: String
) {
  val selectedContentColor = MaterialTheme.colorScheme.onPrimary
  Box(
    modifier = Modifier
      .defaultMinSize(minHeight = 40.dp)
      .clip(RoundedCornerShape(9.dp))
      .background(if (isSelected) CarCyan else Color.Transparent)
      .clickable { onClick() }
      .padding(horizontal = 10.dp, vertical = 7.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (isSelected) selectedContentColor else CarTextSecondary,
        modifier = Modifier.size(15.dp)
      )
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = label,
        fontSize = 12.5.sp,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
        color = if (isSelected) selectedContentColor else CarTextPrimary,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun LibrarySearchInput(
  value: String,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .height(44.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(CarSurfaceVariant.copy(alpha = 0.85f))
      .border(0.8.dp, CarBorder.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
      .padding(start = 10.dp, end = 2.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(
      imageVector = Icons.Default.Search,
      contentDescription = stringResource(R.string.common_search),
      tint = CarCyan,
      modifier = Modifier.size(16.dp)
    )
    Spacer(modifier = Modifier.width(6.dp))
    Box(
      modifier = Modifier.weight(1f),
      contentAlignment = Alignment.CenterStart
    ) {
      if (value.isEmpty()) {
        Text(
          text = stringResource(R.string.library_search_placeholder),
          fontSize = 12.sp,
          color = CarTextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(
          color = CarTextPrimary,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Normal
        ),
        cursorBrush = SolidColor(CarCyan),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("library_search_input")
      )
    }
    if (value.isNotEmpty()) {
      IconButton(
        onClick = { onValueChange("") },
        modifier = Modifier
          .size(40.dp)
          .testTag("library_search_clear_btn")
      ) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = stringResource(R.string.common_clear_search),
          tint = CarTextMuted,
          modifier = Modifier.size(16.dp)
        )
      }
    }
  }
}

@Composable
private fun SourceFilterChip(
  label: String,
  icon: ImageVector?,
  isSelected: Boolean,
  onClick: () -> Unit,
  testTag: String
) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(10.dp))
      .background(if (isSelected) CarCyan.copy(alpha = 0.22f) else CarSurfaceVariant.copy(alpha = 0.55f))
      .border(
        width = 0.8.dp,
        color = if (isSelected) CarCyan.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.06f),
        shape = RoundedCornerShape(10.dp)
      )
      .clickable { onClick() }
      .padding(horizontal = 10.dp, vertical = 6.dp)
      .testTag(testTag)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (isSelected) CarCyan else CarTextSecondary,
          modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
      }
      Text(
        text = label,
        fontSize = 11.5.sp,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
        color = if (isSelected) CarCyan else CarTextPrimary,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun AlbumGridContent(
  albums: List<AlbumGroup>,
  activeQueueContext: PlaybackQueueContext?,
  isPlaying: Boolean,
  onOpenAlbum: (AlbumGroup) -> Unit,
  onQuickPlayAlbum: (AlbumGroup) -> Unit,
  onRequestTrackCover: (MediaItem) -> Unit = {},
  gridState: LazyGridState = rememberLazyGridState(),
  modifier: Modifier = Modifier
) {
  val coroutineScope = rememberCoroutineScope()
  var activeScrubLetter by remember { mutableStateOf<Char?>(null) }

  val letterIndexMap = remember(albums) {
    val map = LinkedHashMap<Char, Int>()
    albums.forEachIndexed { idx, album ->
      if (!map.containsKey(album.indexLetter)) {
        map[album.indexLetter] = idx
      }
    }
    map
  }

  Box(modifier = modifier.fillMaxWidth()) {
    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 156.dp),
      state = gridState,
      contentPadding = PaddingValues(top = 4.dp, bottom = 84.dp, end = 36.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier
        .fillMaxSize()
        .testTag("album_grid")
    ) {
      items(albums, key = { it.id }) { album ->
        val isActive = activeQueueContext?.groupId == album.id
        AlbumGridCard(
          album = album,
          isActive = isActive,
          isPlaying = isActive && isPlaying,
          onClick = { onOpenAlbum(album) },
          onQuickPlay = { onQuickPlayAlbum(album) },
          onRequestTrackCover = onRequestTrackCover
        )
      }
    }

    if (letterIndexMap.isNotEmpty()) {
      AlphabetIndexBar(
        availableLetters = letterIndexMap.keys,
        activeLetter = activeScrubLetter,
        onSelectLetter = { letter ->
          val targetIndex = letterIndexMap[letter] ?: return@AlphabetIndexBar
          coroutineScope.launch {
            gridState.scrollToItem(targetIndex)
          }
        },
        onActiveLetterChanged = { activeScrubLetter = it },
        modifier = Modifier.align(Alignment.CenterEnd)
      )

      AlphabetScrubBubble(
        letter = activeScrubLetter,
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .padding(end = 42.dp)
      )
    }
  }
}

@Composable
private fun AlbumGridCard(
  album: AlbumGroup,
  isActive: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onQuickPlay: () -> Unit,
  onRequestTrackCover: (MediaItem) -> Unit = {}
) {
  val leadCloudTrack = remember(album.id, album.tracks) {
    album.tracks.firstOrNull { it.source == MediaSource.WEBDAV && !it.isVideo }
  }
  LaunchedEffect(leadCloudTrack?.id, album.coverUrl) {
    if (leadCloudTrack != null &&
      (album.coverUrl.isNullOrBlank() || album.coverUrl.startsWith("http", ignoreCase = true))
    ) {
      onRequestTrackCover(leadCloudTrack)
    }
  }
  val cardShape = RoundedCornerShape(14.dp)
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(cardShape)
      .background(if (isActive) CarCyan.copy(alpha = 0.14f) else CarSurface.copy(alpha = 0.78f))
      .border(
        width = if (isActive) 1.2.dp else 0.7.dp,
        color = if (isActive) CarCyan.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.06f),
        shape = cardShape
      )
      .clickable { onClick() }
      .padding(10.dp)
      .testTag("album_card_${album.id}")
  ) {
    // Square Cover Art with format tag & quick-play button
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(1f)
        .clip(RoundedCornerShape(10.dp))
    ) {
      AlbumArtThumbnail(
        coverUrl = album.coverUrl,
        gradientStart = album.gradientStart,
        gradientEnd = album.gradientEnd,
        contentDescription = stringResource(R.string.library_album_cover_cd, album.name),
        modifier = Modifier.fillMaxSize()
      )

      // Top-left format badge
      Box(
        modifier = Modifier
          .align(Alignment.TopStart)
          .padding(6.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(Color.Black.copy(alpha = 0.58f))
          .padding(horizontal = 6.dp, vertical = 2.dp)
      ) {
        Text(
          text = album.highlightFormat,
          fontSize = 9.5.sp,
          fontWeight = FontWeight.Bold,
          color = if (album.highlightFormat in setOf("FLAC", "WAV", "DSD", "ALAC", "APE", "HI-RES")) CarAmber else Color.White
        )
      }

      // Active badge or floating quick-play button (48dp automotive touch target)
      Box(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(6.dp)
          .size(48.dp)
          .clip(CircleShape)
          .background(if (isActive) CarCyan else Color.Black.copy(alpha = 0.65f))
          .border(1.dp, CarCyan.copy(alpha = 0.7f), CircleShape)
          .clickable { onQuickPlay() }
          .testTag("album_quick_play_${album.id}"),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
          contentDescription = stringResource(R.string.library_play_album_cd, album.name),
          tint = if (isActive) MaterialTheme.colorScheme.onPrimary else CarCyan,
          modifier = Modifier.size(22.dp)
        )
      }
    }

    Spacer(modifier = Modifier.height(9.dp))

    Text(
      text = album.name,
      fontSize = 14.sp,
      fontWeight = FontWeight.SemiBold,
      color = if (isActive) CarCyan else CarTextPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )

    Spacer(modifier = Modifier.height(2.dp))

    Text(
      text = stringResource(R.string.library_album_subtitle, album.artist, album.trackCount),
      fontSize = 11.5.sp,
      color = CarTextSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}


@Composable
private fun AlbumDetailView(
  album: AlbumGroup,
  currentMedia: MediaItem,
  isPlaying: Boolean,
  isActiveQueue: Boolean,
  favoriteIds: Set<String>,
  isTrackPreloaded: (String) -> Boolean,
  onBack: () -> Unit,
  onOpenArtist: (() -> Unit)?,
  onPlayAll: () -> Unit,
  onShuffleAll: () -> Unit,
  onBatchDownload: () -> Unit,
  onSelectTrack: (MediaItem) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onAddToPlaylist: (MediaItem) -> Unit,
  onRequestTrackCover: (MediaItem) -> Unit = {}
) {
  val leadCloudTrack = remember(album.id, album.tracks) {
    album.tracks.firstOrNull { it.source == MediaSource.WEBDAV && !it.isVideo }
  }
  LaunchedEffect(leadCloudTrack?.id, album.coverUrl) {
    if (leadCloudTrack != null &&
      (album.coverUrl.isNullOrBlank() || album.coverUrl.startsWith("http", ignoreCase = true))
    ) {
      onRequestTrackCover(leadCloudTrack)
    }
  }

  val uncachedCloud = remember(album.tracks, isTrackPreloaded) {
    album.tracks.count { it.source == MediaSource.WEBDAV && !it.isVideo && !isTrackPreloaded(it.id) }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .testTag("album_detail_view")
  ) {
    // Compact Pinned Hero Header (inline Back Button + Cover + Metadata + Actions on one row)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(CarUiTokens.ContainerShape)
        .background(
          Brush.horizontalGradient(
            colors = listOf(
              Color(album.gradientStart).copy(alpha = 0.48f),
              CarSurface.copy(alpha = 0.94f)
            )
          )
        )
        .border(0.8.dp, Color.White.copy(alpha = 0.08f), CarUiTokens.ContainerShape)
        .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
      ) {
        DetailInlineBackButton(
          contentDescription = stringResource(R.string.library_back_albums_cd),
          onBack = onBack
        )

        Spacer(modifier = Modifier.width(6.dp))

        AlbumArtThumbnail(
          coverUrl = album.coverUrl,
          gradientStart = album.gradientStart,
          gradientEnd = album.gradientEnd,
          contentDescription = stringResource(R.string.library_album_cover_cd, album.name),
          modifier = Modifier
            .size(72.dp)
            .clip(CarUiTokens.CardShape)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
              text = album.name,
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
              color = CarTextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false)
            )
            if (isActiveQueue) {
              DetailActiveQueueBadge()
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Text(
              text = album.artist,
              fontSize = 12.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = if (onOpenArtist != null) CarCyan else CarTextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = if (onOpenArtist != null) {
                Modifier.clickable { onOpenArtist() }
              } else {
                Modifier
              }
            )
            Text(
              text = stringResource(
                R.string.library_album_detail_meta,
                album.trackCount,
                formatDurationLabel(album.totalDurationSec),
                album.highlightFormat
              ),
              fontSize = 11.5.sp,
              color = CarTextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          PrimaryActionButton(
            label = stringResource(R.string.common_play_all),
            icon = Icons.Default.PlayArrow,
            onClick = onPlayAll,
            testTag = "album_detail_play_all_btn"
          )
          SecondaryActionButton(
            label = stringResource(R.string.common_shuffle),
            icon = Icons.Default.Shuffle,
            onClick = onShuffleAll,
            testTag = "album_detail_shuffle_btn"
          )
          if (uncachedCloud > 0) {
            SecondaryActionButton(
              label = stringResource(R.string.library_offline_batch_btn, uncachedCloud),
              icon = Icons.Default.CloudDownload,
              onClick = onBatchDownload,
              testTag = "album_detail_batch_download_btn"
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    LazyColumn(
      contentPadding = PaddingValues(bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(7.dp),
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
    ) {
      itemsIndexed(album.tracks, key = { _, item -> item.id }) { index, track ->
        val isCurrent = track.id == currentMedia.id
        LibraryTrackRow(
          index = index + 1,
          track = track,
          isCurrent = isCurrent,
          isPlaying = isCurrent && isPlaying,
          isFavorite = favoriteIds.contains(track.id) || track.isFavorite,
          isPreloaded = isTrackPreloaded(track.id),
          onClick = { onSelectTrack(track) },
          onToggleFavorite = { onToggleFavorite(track.id) },
          onAddToPlaylist = { onAddToPlaylist(track) }
        )
      }
    }
  }
}

@Composable
private fun ArtistDetailView(
  artist: ArtistGroup,
  currentMedia: MediaItem,
  isPlaying: Boolean,
  isActiveQueue: Boolean,
  favoriteIds: Set<String>,
  isTrackPreloaded: (String) -> Boolean,
  onBack: () -> Unit,
  onOpenAlbum: (AlbumGroup) -> Unit,
  onPlayAll: () -> Unit,
  onShuffleAll: () -> Unit,
  onPlaySingleAlbum: (AlbumGroup) -> Unit,
  onSelectTrack: (MediaItem) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onAddToPlaylist: (MediaItem) -> Unit,
  onRequestTrackCover: (MediaItem) -> Unit = {}
) {
  val leadCloudTrack = remember(artist.id, artist.tracks) {
    artist.tracks.firstOrNull { it.source == MediaSource.WEBDAV && !it.isVideo }
  }
  LaunchedEffect(leadCloudTrack?.id, artist.avatarCoverUrl) {
    if (leadCloudTrack != null &&
      (artist.avatarCoverUrl.isNullOrBlank() || artist.avatarCoverUrl.startsWith("http", ignoreCase = true))
    ) {
      onRequestTrackCover(leadCloudTrack)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .testTag("artist_detail_view")
  ) {
    // Compact Pinned Artist Hero Header (inline Back Button + Avatar + Metadata + Actions)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(CarUiTokens.ContainerShape)
        .background(
          Brush.horizontalGradient(
            colors = listOf(
              CarCyanGlow.copy(alpha = 0.25f),
              CarSurface.copy(alpha = 0.94f)
            )
          )
        )
        .border(0.8.dp, Color.White.copy(alpha = 0.08f), CarUiTokens.ContainerShape)
        .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
      ) {
        DetailInlineBackButton(
          contentDescription = stringResource(R.string.library_back_artists_cd),
          onBack = onBack
        )

        Spacer(modifier = Modifier.width(6.dp))

        ArtistAvatar(
          name = artist.name,
          coverUrl = artist.avatarCoverUrl,
          gradientStart = artist.gradientStart,
          gradientEnd = artist.gradientEnd,
          size = 66.dp,
          highlightBorder = true
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
              text = artist.name,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              color = CarTextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false)
            )
            if (isActiveQueue) {
              DetailActiveQueueBadge()
            }
          }
          Text(
            text = stringResource(R.string.library_artist_stats, artist.albumCount, artist.trackCount),
            fontSize = 12.sp,
            color = CarTextSecondary,
            maxLines = 1
          )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          PrimaryActionButton(
            label = stringResource(R.string.common_play_all),
            icon = Icons.Default.PlayArrow,
            onClick = onPlayAll,
            testTag = "artist_detail_play_all_btn"
          )
          SecondaryActionButton(
            label = stringResource(R.string.common_shuffle),
            icon = Icons.Default.Shuffle,
            onClick = onShuffleAll,
            testTag = "artist_detail_shuffle_btn"
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    LazyColumn(
      contentPadding = PaddingValues(bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(7.dp),
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
    ) {
      // Horizontal Album Strip when Artist has multiple albums
      if (artist.albums.size > 1) {
        item(key = "artist_albums_strip") {
          Text(
            text = stringResource(R.string.library_artist_albums_header, artist.albums.size),
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary,
            modifier = Modifier.padding(bottom = 6.dp)
          )
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            items(artist.albums, key = { "strip_${it.id}" }) { album ->
              val stripCloudTrack = remember(album.id, album.tracks) {
                album.tracks.firstOrNull { it.source == MediaSource.WEBDAV && !it.isVideo }
              }
              LaunchedEffect(stripCloudTrack?.id, album.coverUrl) {
                if (stripCloudTrack != null &&
                  (album.coverUrl.isNullOrBlank() || album.coverUrl.startsWith("http", ignoreCase = true))
                ) {
                  onRequestTrackCover(stripCloudTrack)
                }
              }
              Row(
                modifier = Modifier
                  .width(210.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(CarSurfaceVariant.copy(alpha = 0.72f))
                  .border(0.7.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
                  .clickable { onOpenAlbum(album) }
                  .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                AlbumArtThumbnail(
                  coverUrl = album.coverUrl,
                  gradientStart = album.gradientStart,
                  gradientEnd = album.gradientEnd,
                  contentDescription = album.name,
                  modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = album.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CarTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = stringResource(R.string.library_album_strip_meta, album.trackCount, album.highlightFormat),
                    fontSize = 11.sp,
                    color = CarTextSecondary,
                    maxLines = 1
                  )
                }
              }
            }
          }
        }
      }

      // Grouped Track Sections by Album
      artist.albums.forEach { album ->
        item(key = "section_header_${album.id}") {
          Spacer(modifier = Modifier.height(4.dp))
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .weight(1f)
                .clickable { onOpenAlbum(album) }
            ) {
              Icon(
                imageVector = Icons.Default.Album,
                contentDescription = null,
                tint = CarCyan,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.library_album_section_title, album.name, album.trackCount),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = CarTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }

            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(CarSurfaceVariant.copy(alpha = 0.7f))
                .clickable { onPlaySingleAlbum(album) }
                .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
              Text(
                text = stringResource(R.string.library_play_this_album),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = CarCyan
              )
            }
          }
        }

        itemsIndexed(album.tracks, key = { _, track -> "${album.id}_${track.id}" }) { idx, track ->
          val isCurrent = track.id == currentMedia.id
          LibraryTrackRow(
            index = idx + 1,
            track = track,
            isCurrent = isCurrent,
            isPlaying = isCurrent && isPlaying,
            isFavorite = favoriteIds.contains(track.id) || track.isFavorite,
            isPreloaded = isTrackPreloaded(track.id),
            onClick = { onSelectTrack(track) },
            onToggleFavorite = { onToggleFavorite(track.id) },
            onAddToPlaylist = { onAddToPlaylist(track) }
          )
        }
      }
    }
  }
}

@Composable
internal fun DetailInlineBackButton(
  contentDescription: String,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .size(48.dp)
      .clip(CarUiTokens.CardShape)
      .clickable { onBack() }
      .testTag("library_detail_back_btn"),
    contentAlignment = Alignment.Center
  ) {
    Box(
      modifier = Modifier
        .size(36.dp)
        .clip(CarUiTokens.CardShape)
        .background(CarSurfaceVariant.copy(alpha = 0.88f))
        .border(0.8.dp, CarBorder.copy(alpha = 0.7f), CarUiTokens.CardShape),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
        contentDescription = contentDescription,
        tint = CarTextPrimary,
        modifier = Modifier.size(18.dp)
      )
    }
  }
}

@Composable
internal fun DetailActiveQueueBadge() {
  Box(
    modifier = Modifier
      .clip(CarUiTokens.ChipShape)
      .background(CarCyan.copy(alpha = 0.16f))
      .border(0.8.dp, CarCyan.copy(alpha = 0.45f), CarUiTokens.ChipShape)
      .padding(horizontal = 8.dp, vertical = 3.dp)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = Icons.Default.GraphicEq,
        contentDescription = null,
        tint = CarCyan,
        modifier = Modifier.size(12.dp)
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = stringResource(R.string.library_active_queue_badge),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        color = CarCyan
      )
    }
  }
}

@Composable
internal fun PrimaryActionButton(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  testTag: String
) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(11.dp))
      .background(CarCyan)
      .clickable { onClick() }
      .padding(horizontal = 16.dp, vertical = 9.dp)
      .testTag(testTag)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = Color(0xFF04141B),
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF04141B)
      )
    }
  }
}

@Composable
internal fun SecondaryActionButton(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  testTag: String
) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(11.dp))
      .background(CarSurfaceVariant.copy(alpha = 0.9f))
      .border(0.8.dp, CarCyan.copy(alpha = 0.4f), RoundedCornerShape(11.dp))
      .clickable { onClick() }
      .padding(horizontal = 14.dp, vertical = 9.dp)
      .testTag(testTag)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = CarCyan,
        modifier = Modifier.size(17.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = CarCyan
      )
    }
  }
}

@Composable
internal fun LibraryTrackRow(
  index: Int,
  track: MediaItem,
  isCurrent: Boolean,
  isPlaying: Boolean,
  isFavorite: Boolean,
  isPreloaded: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  onAddToPlaylist: (() -> Unit)? = null,
  onRemoveFromPlaylist: (() -> Unit)? = null,
  extraBadgeText: String? = null
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(11.dp))
      .background(
        if (isCurrent) CarCyan.copy(alpha = 0.16f) else CarSurface.copy(alpha = 0.72f)
      )
      .border(
        width = if (isCurrent) 1.dp else 0.6.dp,
        color = if (isCurrent) CarCyan.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.05f),
        shape = RoundedCornerShape(11.dp)
      )
      .clickable { onClick() }
      .padding(horizontal = 12.dp, vertical = 10.dp)
      .testTag("library_track_${track.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f)
    ) {
      Box(
        modifier = Modifier.width(30.dp),
        contentAlignment = Alignment.Center
      ) {
        if (isPlaying) {
          Icon(
            imageVector = Icons.Default.GraphicEq,
            contentDescription = stringResource(R.string.common_now_playing),
            tint = CarCyan,
            modifier = Modifier.size(18.dp)
          )
        } else {
          Text(
            text = String.format(Locale.ROOT, "%02d", index),
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
            color = if (isCurrent) CarCyan else CarTextMuted
          )
        }
      }

      Spacer(modifier = Modifier.width(8.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = track.title,
          fontSize = 14.sp,
          fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
          color = if (isCurrent) CarCyan else CarTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "${LibraryGroupingEngine.normalizeArtist(track.artist)} · ${track.format} · ${track.audioSpecs}",
          fontSize = 11.sp,
          color = CarTextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      if (!extraBadgeText.isNullOrBlank()) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(CarAmber.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Text(
            text = extraBadgeText,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = CarAmber
          )
        }
      }

      if (isPreloaded) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(CarGreen.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.OfflineBolt,
              contentDescription = stringResource(R.string.library_offline_ready_cd),
              tint = CarGreen,
              modifier = Modifier.size(11.dp)
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(
              text = stringResource(R.string.library_offline_ready_badge),
              fontSize = 9.5.sp,
              fontWeight = FontWeight.Bold,
              color = CarGreen
            )
          }
        }
      }

      SourceMiniBadge(source = track.source)

      if (track.durationSec > 0) {
        Text(
          text = formatTrackTime(track.durationSec),
          fontSize = 11.5.sp,
          fontFamily = FontFamily.Monospace,
          color = CarTextSecondary
        )
      }

      if (onAddToPlaylist != null) {
        IconButton(
          onClick = onAddToPlaylist,
          modifier = Modifier
            .size(44.dp)
            .testTag("library_add_playlist_btn_${track.id}")
        ) {
          Icon(
            imageVector = Icons.Default.PlaylistAdd,
            contentDescription = stringResource(R.string.common_add_to_playlist),
            tint = CarTextSecondary,
            modifier = Modifier.size(19.dp)
          )
        }
      }

      if (onRemoveFromPlaylist != null) {
        IconButton(
          onClick = onRemoveFromPlaylist,
          modifier = Modifier
            .size(44.dp)
            .testTag("library_remove_playlist_btn_${track.id}")
        ) {
          Icon(
            imageVector = Icons.Default.DeleteOutline,
            contentDescription = stringResource(R.string.common_remove_from_playlist),
            tint = CarTextMuted,
            modifier = Modifier.size(18.dp)
          )
        }
      }

      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier
          .size(44.dp)
          .testTag("library_fav_btn_${track.id}")
      ) {
        Icon(
          imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
          contentDescription = stringResource(if (isFavorite) R.string.common_unfavorite else R.string.common_favorite),
          tint = if (isFavorite) Color(0xFFFF4D6D) else CarTextMuted,
          modifier = Modifier.size(18.dp)
        )
      }
    }
  }
}

@Composable
internal fun AlbumArtThumbnail(
  coverUrl: String?,
  gradientStart: Long,
  gradientEnd: Long,
  contentDescription: String,
  modifier: Modifier = Modifier
) {
  val isLiteMode = LocalIsLitePerformanceMode.current
  val context = LocalContext.current
  Box(
    modifier = modifier.background(
      Brush.linearGradient(
        colors = listOf(
          Color(gradientStart),
          Color(gradientEnd)
        )
      )
    ),
    contentAlignment = Alignment.Center
  ) {
    // Subtle vinyl aesthetic placeholder behind AsyncImage
    Box(
      modifier = Modifier
        .fillMaxSize(0.68f)
        .background(Color.Black.copy(alpha = 0.35f), CircleShape)
        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Default.Album,
        contentDescription = null,
        tint = Color.White.copy(alpha = 0.45f),
        modifier = Modifier.size(28.dp)
      )
    }

    val coverModel = resolveCoilCoverModel(coverUrl)
    if (coverModel != null) {
      val imageRequest = remember(context, coverModel, isLiteMode) {
        ImageRequest.Builder(context)
          .data(coverModel)
          .size(256)
          .crossfade(!isLiteMode)
          .allowRgb565(isLiteMode)
          .build()
      }
      AsyncImage(
        model = imageRequest,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
      )
    }
  }
}

@Composable
internal fun ArtistAvatar(
  name: String,
  coverUrl: String?,
  gradientStart: Long,
  gradientEnd: Long,
  size: Dp,
  highlightBorder: Boolean
) {
  val isLiteMode = LocalIsLitePerformanceMode.current
  val context = LocalContext.current
  val initial = remember(name) {
    name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "♪"
  }
  Box(
    modifier = Modifier
      .size(size)
      .background(
        Brush.linearGradient(
          colors = listOf(
            Color(gradientStart),
            Color(gradientEnd)
          )
        ),
        CircleShape
      )
      .border(
        width = if (highlightBorder) 1.5.dp else 1.dp,
        color = if (highlightBorder) CarCyan.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.14f),
        shape = CircleShape
      ),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = initial,
      fontSize = (size.value * 0.38f).sp,
      fontWeight = FontWeight.Bold,
      color = Color.White.copy(alpha = 0.85f)
    )
    val coverModel = resolveCoilCoverModel(coverUrl)
    if (coverModel != null) {
      val imageRequest = remember(context, coverModel, isLiteMode) {
        ImageRequest.Builder(context)
          .data(coverModel)
          .size(256)
          .crossfade(!isLiteMode)
          .allowRgb565(isLiteMode)
          .build()
      }
      AsyncImage(
        model = imageRequest,
        contentDescription = stringResource(R.string.library_artist_avatar_cd, name),
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxSize()
          .clip(CircleShape)
      )
    }
  }
}

@Composable
private fun SourceMiniBadge(source: MediaSource) {
  Box(
    modifier = Modifier
      .background(CarSurfaceVariant, RoundedCornerShape(5.dp))
      .padding(horizontal = 6.dp, vertical = 2.dp)
  ) {
    Text(
      text = stringResource(source.labelRes),
      fontSize = 10.sp,
      color = when (source) {
        MediaSource.WEBDAV -> CarCyan
        MediaSource.U_DISK -> CarAmber
        MediaSource.LOCAL -> CarTextSecondary
      }
    )
  }
}

@Composable
private fun LibraryEmptyState(
  isSearchEmpty: Boolean,
  selectedSource: MediaSource?,
  tab: LibraryTab,
  onClearSearch: () -> Unit,
  onScanLocalMedia: () -> Unit,
  onOpenPrivateCloud: () -> Unit,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(CarSurface.copy(alpha = 0.6f))
      .border(0.7.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
      .padding(24.dp)
      .testTag("library_empty_state"),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Icon(
        imageVector = when (tab) {
          LibraryTab.SONGS -> Icons.Default.MusicNote
          LibraryTab.ALBUMS -> Icons.Default.Album
          LibraryTab.ARTISTS -> Icons.Default.Person
          LibraryTab.FAVORITES -> Icons.Default.FavoriteBorder
          LibraryTab.RECENT -> Icons.Default.History
          LibraryTab.FOLDERS -> Icons.Default.Folder
          LibraryTab.PLAYLISTS -> Icons.Default.QueueMusic
        },
        contentDescription = null,
        tint = CarTextMuted,
        modifier = Modifier.size(44.dp)
      )
      Text(
        text = when {
          isSearchEmpty -> stringResource(R.string.library_empty_search, stringResource(tab.labelRes))
          tab == LibraryTab.FAVORITES -> stringResource(R.string.library_empty_favorites)
          tab == LibraryTab.FOLDERS -> stringResource(R.string.library_empty_folders)
          tab == LibraryTab.RECENT -> stringResource(R.string.library_empty_recent)
          tab == LibraryTab.PLAYLISTS -> stringResource(R.string.library_empty_playlists)
          selectedSource == MediaSource.WEBDAV -> stringResource(R.string.library_empty_cloud)
          selectedSource == MediaSource.U_DISK -> stringResource(R.string.library_empty_usb)
          selectedSource == MediaSource.LOCAL -> stringResource(R.string.library_empty_local)
          else -> stringResource(R.string.library_empty_default)
        },
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = CarTextPrimary
      )
      Text(
        text = when {
          isSearchEmpty -> stringResource(R.string.library_empty_hint_search)
          tab == LibraryTab.FAVORITES -> stringResource(R.string.library_empty_hint_favorites)
          tab == LibraryTab.FOLDERS -> stringResource(R.string.library_empty_hint_folders)
          else -> stringResource(R.string.library_empty_hint_default)
        },
        fontSize = 12.5.sp,
        color = CarTextSecondary
      )

      Spacer(modifier = Modifier.height(4.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (isSearchEmpty) {
          PrimaryActionButton(
            label = stringResource(R.string.common_clear_search),
            icon = Icons.Default.Close,
            onClick = onClearSearch,
            testTag = "library_empty_clear_search_btn"
          )
        } else if (tab != LibraryTab.FAVORITES) {
          PrimaryActionButton(
            label = stringResource(R.string.library_empty_scan_btn),
            icon = Icons.Default.Sync,
            onClick = onScanLocalMedia,
            testTag = "library_empty_scan_btn"
          )
          SecondaryActionButton(
            label = stringResource(R.string.library_empty_cloud_btn),
            icon = Icons.Default.Cloud,
            onClick = onOpenPrivateCloud,
            testTag = "library_empty_cloud_btn"
          )
        }
      }
    }
  }
}

internal fun formatTrackTime(totalSeconds: Int): String {
  val safe = totalSeconds.coerceAtLeast(0)
  val min = safe / 60
  val sec = safe % 60
  return String.format(Locale.ROOT, "%02d:%02d", min, sec)
}

private fun formatDurationLabel(totalSeconds: Int): String {
  val safe = totalSeconds.coerceAtLeast(0)
  if (safe == 0) return "--:--"
  val hours = safe / 3600
  val minutes = (safe % 3600) / 60
  val seconds = safe % 60
  return if (hours > 0) {
    CarStrings.format(R.string.library_duration_hours_mins, "%1\$dh %2\$02dm", hours, minutes)
  } else {
    String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
  }
}
