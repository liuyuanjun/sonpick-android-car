package com.liuyuanjun.sonpick.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.ArtistGroup
import com.liuyuanjun.sonpick.model.IndexedSong
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.model.PlaybackQueueContext
import com.liuyuanjun.sonpick.ui.components.AlphabetIndexBar
import com.liuyuanjun.sonpick.ui.components.AlphabetScrubBubble
import com.liuyuanjun.sonpick.ui.components.formatCompactAudioBadge
import com.liuyuanjun.sonpick.ui.components.resolveCoilCoverModel
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarCyan
import com.liuyuanjun.sonpick.ui.theme.CarGreen
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.LocalIsLitePerformanceMode
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import kotlinx.coroutines.launch

private sealed interface SongListRow {
  val key: String

  data class SectionHeader(val letter: Char, val count: Int) : SongListRow {
    override val key: String = "header_$letter"
  }

  data class TrackRow(val indexed: IndexedSong) : SongListRow {
    override val key: String = "song_${indexed.item.id}"
  }
}

/**
 * Full Songs / Favorites list view with top quick-play actions, inline A–Z section dividers,
 * compact lossless badges, favorite toggle, and right-side A–Z quick index rail.
 */
@Composable
internal fun SongsListContent(
  songs: List<IndexedSong>,
  sectionLabel: String,
  listTestTag: String,
  currentMedia: MediaItem,
  isPlaying: Boolean,
  favoriteIds: Set<String>,
  isTrackPreloaded: (String) -> Boolean,
  onPlayAll: () -> Unit,
  onShuffleAll: () -> Unit,
  onPlayTrack: (MediaItem) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onAddToPlaylist: ((MediaItem) -> Unit)? = null,
  uncachedCloudCount: Int = 0,
  onBatchDownload: (() -> Unit)? = null,
  onRequestTrackCover: (MediaItem) -> Unit = {},
  listState: LazyListState = rememberLazyListState(),
  modifier: Modifier = Modifier
) {
  val coroutineScope = rememberCoroutineScope()
  var activeScrubLetter by remember { mutableStateOf<Char?>(null) }

  // Build flat sectioned list + fast O(1) letter -> list index lookup map
  val (rows, letterIndexMap) = remember(songs) {
    val builtRows = ArrayList<SongListRow>(songs.size + 27)
    val indexMap = LinkedHashMap<Char, Int>()
    val countsByLetter = songs.groupingBy { it.indexLetter }.eachCount()
    var lastLetter: Char? = null
    for (entry in songs) {
      if (entry.indexLetter != lastLetter) {
        indexMap[entry.indexLetter] = builtRows.size
        builtRows.add(
          SongListRow.SectionHeader(
            letter = entry.indexLetter,
            count = countsByLetter[entry.indexLetter] ?: 0
          )
        )
        lastLetter = entry.indexLetter
      }
      builtRows.add(SongListRow.TrackRow(entry))
    }
    builtRows to indexMap
  }

  Column(modifier = modifier.fillMaxWidth()) {
    // Quick action bar: play all / shuffle all + song count
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        PrimaryActionButton(
          label = stringResource(R.string.common_play_all),
          icon = Icons.Default.PlayArrow,
          onClick = onPlayAll,
          testTag = "${listTestTag}_play_all_btn"
        )
        SecondaryActionButton(
          label = stringResource(R.string.common_shuffle_play),
          icon = Icons.Default.Shuffle,
          onClick = onShuffleAll,
          testTag = "${listTestTag}_shuffle_all_btn"
        )
        if (onBatchDownload != null && uncachedCloudCount > 0) {
          SecondaryActionButton(
            label = stringResource(R.string.library_offline_batch_btn_full, uncachedCloudCount),
            icon = Icons.Default.CloudDownload,
            onClick = onBatchDownload,
            testTag = "${listTestTag}_batch_download_btn"
          )
        }
      }

      Text(
        text = stringResource(R.string.library_section_count, sectionLabel, songs.size),
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = CarTextSecondary
      )
    }

    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
    ) {
      LazyColumn(
        state = listState,
        contentPadding = PaddingValues(top = 2.dp, bottom = 84.dp, end = 36.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
          .fillMaxSize()
          .testTag(listTestTag)
      ) {
        items(rows, key = { it.key }) { row ->
          when (row) {
            is SongListRow.SectionHeader -> {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(top = 4.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Box(
                  modifier = Modifier
                    .background(CarCyan.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                  Text(
                    text = row.letter.toString(),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = CarCyan
                  )
                }
                HorizontalDivider(
                  modifier = Modifier.weight(1f),
                  thickness = 0.6.dp,
                  color = CarBorder.copy(alpha = 0.45f)
                )
                Text(
                  text = stringResource(R.string.library_letter_count, row.count),
                  fontSize = 10.5.sp,
                  color = CarTextMuted
                )
              }
            }

            is SongListRow.TrackRow -> {
              val track = row.indexed.item
              val isCurrent = track.id == currentMedia.id
              LibrarySongRowCard(
                track = track,
                isCurrent = isCurrent,
                isPlaying = isCurrent && isPlaying,
                isFavorite = favoriteIds.contains(track.id),
                isPreloaded = isTrackPreloaded(track.id),
                onClick = { onPlayTrack(track) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                onAddToPlaylist = onAddToPlaylist?.let { callback -> { callback(track) } },
                onRequestTrackCover = onRequestTrackCover
              )
            }
          }
        }
      }

      if (letterIndexMap.isNotEmpty()) {
        AlphabetIndexBar(
          availableLetters = letterIndexMap.keys,
          activeLetter = activeScrubLetter,
          onSelectLetter = { letter ->
            val targetIndex = letterIndexMap[letter] ?: return@AlphabetIndexBar
            coroutineScope.launch {
              listState.scrollToItem(targetIndex)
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
}

@Composable
private fun LibrarySongRowCard(
  track: MediaItem,
  isCurrent: Boolean,
  isPlaying: Boolean,
  isFavorite: Boolean,
  isPreloaded: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  onAddToPlaylist: (() -> Unit)? = null,
  onRequestTrackCover: (MediaItem) -> Unit = {}
) {
  LaunchedEffect(track.id, track.coverUrl) {
    if (track.source == MediaSource.WEBDAV && !track.isVideo &&
      (track.coverUrl.isNullOrBlank() || track.coverUrl.startsWith("http", ignoreCase = true))
    ) {
      onRequestTrackCover(track)
    }
  }
  val rowShape = RoundedCornerShape(12.dp)
  val audioBadge = remember(track.format, track.audioSpecs) {
    formatCompactAudioBadge(track)
  }
  val isLossless = remember(track.format) {
    track.format.trim().uppercase() in setOf("FLAC", "WAV", "DSD", "DSF", "DFF", "ALAC", "APE", "AIFF", "HI-RES")
  }

  val isLiteMode = LocalIsLitePerformanceMode.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 58.dp)
      .clip(rowShape)
      .background(
        when {
          isCurrent -> CarCyan.copy(alpha = 0.14f)
          isLiteMode -> CarSurface
          else -> CarSurface.copy(alpha = 0.72f)
        }
      )
      .border(
        width = if (isCurrent) 1.dp else 0.6.dp,
        color = if (isCurrent) CarCyan.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.05f),
        shape = rowShape
      )
      .clickable { onClick() }
      .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp)
      .testTag("library_song_row_${track.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    // 44dp rounded square cover thumbnail
    Box(
      modifier = Modifier
        .size(44.dp)
        .clip(RoundedCornerShape(8.dp))
        .border(
          width = if (isCurrent) 1.2.dp else 0.5.dp,
          color = if (isCurrent) CarCyan else Color.White.copy(alpha = 0.1f),
          shape = RoundedCornerShape(8.dp)
        )
    ) {
      AlbumArtThumbnail(
        coverUrl = track.coverUrl,
        gradientStart = track.gradientStart,
        gradientEnd = track.gradientEnd,
        contentDescription = stringResource(R.string.library_playlist_cover_cd, track.title),
        modifier = Modifier.fillMaxSize()
      )
      if (isCurrent) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
            contentDescription = stringResource(if (isPlaying) R.string.common_now_playing else R.string.common_selected),
            tint = CarCyan,
            modifier = Modifier.size(20.dp)
          )
        }
      }
    }

    // Song title + artist • album
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = track.title,
        fontSize = 14.sp,
        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
        color = if (isCurrent) CarCyan else CarTextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Spacer(modifier = Modifier.height(2.dp))
      val unknownArtist = stringResource(R.string.unknown_artist)
      val subtitle = buildString {
        append(track.artist.ifBlank { unknownArtist })
        if (track.album.isNotBlank()) {
          append(" · ")
          append(track.album)
        }
      }
      Text(
        text = subtitle,
        fontSize = 11.5.sp,
        color = CarTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    // Compact audio format/bitrate badge
    if (!audioBadge.isNullOrBlank()) {
      Box(
        modifier = Modifier
          .background(
            if (isLossless) CarAmber.copy(alpha = 0.14f) else CarSurfaceVariant,
            RoundedCornerShape(5.dp)
          )
          .border(
            0.5.dp,
            if (isLossless) CarAmber.copy(alpha = 0.4f) else CarBorder.copy(alpha = 0.5f),
            RoundedCornerShape(5.dp)
          )
          .padding(horizontal = 6.dp, vertical = 2.dp)
      ) {
        Text(
          text = audioBadge,
          fontSize = 10.sp,
          fontWeight = FontWeight.SemiBold,
          color = if (isLossless) CarAmber else CarTextSecondary,
          maxLines = 1
        )
      }
    }

    if (isPreloaded) {
      Icon(
        imageVector = Icons.Default.OfflineBolt,
        contentDescription = stringResource(R.string.library_local_cached_cd),
        tint = CarGreen,
        modifier = Modifier.size(15.dp)
      )
    }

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
          .size(48.dp)
          .testTag("library_song_add_playlist_${track.id}")
      ) {
        Icon(
          imageVector = Icons.Default.PlaylistAdd,
          contentDescription = stringResource(R.string.library_add_song_playlist_cd, track.title),
          tint = CarTextSecondary,
          modifier = Modifier.size(20.dp)
        )
      }
    }

    // 48dp accessible favorite heart button
    IconButton(
      onClick = onToggleFavorite,
      modifier = Modifier
        .size(48.dp)
        .testTag("library_song_fav_${track.id}")
    ) {
      Icon(
        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
        contentDescription = if (isFavorite) {
          stringResource(R.string.library_unfav_song_cd, track.title)
        } else {
          stringResource(R.string.library_fav_song_cd, track.title)
        },
        tint = if (isFavorite) Color(0xFFFF4D6D) else CarTextMuted,
        modifier = Modifier.size(20.dp)
      )
    }
  }
}

/**
 * High-density multi-column circular Avatar grid for Artists, clearly differentiated
 * visually from square rounded-corner Album cards, paired with a right-side A–Z rail.
 */
@Composable
internal fun ArtistCircleGridContent(
  artists: List<ArtistGroup>,
  activeQueueContext: PlaybackQueueContext?,
  isPlaying: Boolean,
  onOpenArtist: (ArtistGroup) -> Unit,
  onQuickPlayArtist: (ArtistGroup) -> Unit,
  onRequestTrackCover: (MediaItem) -> Unit = {},
  gridState: LazyGridState = rememberLazyGridState(),
  modifier: Modifier = Modifier
) {
  val coroutineScope = rememberCoroutineScope()
  var activeScrubLetter by remember { mutableStateOf<Char?>(null) }

  val letterIndexMap = remember(artists) {
    val map = LinkedHashMap<Char, Int>()
    artists.forEachIndexed { idx, artist ->
      if (!map.containsKey(artist.indexLetter)) {
        map[artist.indexLetter] = idx
      }
    }
    map
  }

  Box(modifier = modifier.fillMaxWidth()) {
    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 136.dp),
      state = gridState,
      contentPadding = PaddingValues(top = 4.dp, bottom = 84.dp, end = 36.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .fillMaxSize()
        .testTag("artist_grid")
    ) {
      items(artists, key = { it.id }) { artist ->
        val isActive = activeQueueContext?.groupId == artist.id
        ArtistCircleGridCard(
          artist = artist,
          isActive = isActive,
          isPlaying = isActive && isPlaying,
          onClick = { onOpenArtist(artist) },
          onQuickPlay = { onQuickPlayArtist(artist) },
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
private fun ArtistCircleGridCard(
  artist: ArtistGroup,
  isActive: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onQuickPlay: () -> Unit,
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
  val isLiteMode = LocalIsLitePerformanceMode.current
  val cardShape = RoundedCornerShape(16.dp)
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(cardShape)
      .background(
        when {
          isActive -> CarCyan.copy(alpha = 0.14f)
          isLiteMode -> CarSurface
          else -> CarSurface.copy(alpha = 0.72f)
        }
      )
      .border(
        width = if (isActive) 1.2.dp else 0.7.dp,
        color = if (isActive) CarCyan.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.06f),
        shape = cardShape
      )
      .clickable { onClick() }
      .padding(horizontal = 10.dp, vertical = 12.dp)
      .testTag("artist_card_${artist.id}"),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    // Circular avatar with bottom-right quick play button
    Box(
      modifier = Modifier.size(104.dp),
      contentAlignment = Alignment.Center
    ) {
      ArtistAvatar(
        name = artist.name,
        coverUrl = artist.avatarCoverUrl,
        gradientStart = artist.gradientStart,
        gradientEnd = artist.gradientEnd,
        size = 96.dp,
        highlightBorder = isActive
      )

      Box(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .size(48.dp)
          .clip(CircleShape)
          .background(if (isActive) CarCyan else Color.Black.copy(alpha = 0.68f))
          .border(1.dp, CarCyan.copy(alpha = 0.75f), CircleShape)
          .clickable { onQuickPlay() }
          .testTag("artist_quick_play_${artist.id}"),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
          contentDescription = stringResource(R.string.library_play_artist_cd, artist.name),
          tint = if (isActive) MaterialTheme.colorScheme.onPrimary else CarCyan,
          modifier = Modifier.size(20.dp)
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = artist.name,
      fontSize = 14.sp,
      fontWeight = FontWeight.SemiBold,
      color = if (isActive) CarCyan else CarTextPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(2.dp))

    Text(
      text = stringResource(R.string.library_artist_stats_short, artist.albumCount, artist.trackCount),
      fontSize = 11.5.sp,
      color = CarTextSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth()
    )
  }
}

/**
 * Compact circular floating Now-Playing cover badge displayed over the Music Library
 * while the bottom CarControlsBar is hidden for maximum browse area.
 *
 * - Gently rotates the disc artwork when playing on standard devices.
 * - Completely static (zero continuous animations, no shadows, crossfade disabled) in
 *   Lite Performance Mode for Android 5.1.1 / low-RAM automotive head units.
 */
@Composable
internal fun FloatingMiniPlayerBadge(
  currentMedia: MediaItem,
  isPlaying: Boolean,
  isLiteMode: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val rotationDeg = if (isPlaying && !isLiteMode) {
    val transition = rememberInfiniteTransition(label = "floating_mini_disc_spin")
    val angle by transition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 16000, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "floating_mini_disc_angle"
    )
    angle
  } else {
    0f
  }

  val context = LocalContext.current
  val coverModel = resolveCoilCoverModel(currentMedia.coverUrl)

  Box(
    modifier = modifier
      .size(60.dp)
      .clip(CircleShape)
      .background(CarSurface)
      .border(
        width = 2.dp,
        color = if (isPlaying) CarCyan else CarBorder,
        shape = CircleShape
      )
      .clickable { onClick() }
      .testTag("library_floating_now_playing_btn"),
    contentAlignment = Alignment.Center
  ) {
    // Rotating album artwork inside the circular badge
    Box(
      modifier = Modifier
        .size(52.dp)
        .graphicsLayer { rotationZ = rotationDeg }
        .background(
          Brush.linearGradient(
            colors = listOf(
              Color(currentMedia.gradientStart),
              Color(currentMedia.gradientEnd)
            )
          ),
          CircleShape
        ),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Default.MusicNote,
        contentDescription = null,
        tint = Color.White.copy(alpha = 0.72f),
        modifier = Modifier.size(22.dp)
      )
      if (coverModel != null) {
        val imageRequest = remember(coverModel, isLiteMode) {
          ImageRequest.Builder(context)
            .data(coverModel)
            .size(160)
            .crossfade(!isLiteMode)
            .allowRgb565(isLiteMode)
            .build()
        }
        AsyncImage(
          model = imageRequest,
          contentDescription = stringResource(R.string.library_floating_return_cd, currentMedia.title),
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
        )
      }
      // Subtle vinyl center pinhole
      Box(
        modifier = Modifier
          .size(10.dp)
          .background(CarSurface, CircleShape)
          .border(0.8.dp, Color.White.copy(alpha = 0.35f), CircleShape)
      )
    }

    // Corner live playback indicator badge
    Box(
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(3.dp)
        .size(20.dp)
        .background(if (isPlaying) CarCyan else CarSurfaceVariant, CircleShape)
        .border(1.dp, CarSurface, CircleShape),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
        contentDescription = stringResource(if (isPlaying) R.string.library_floating_playing_cd else R.string.library_floating_paused_cd),
        tint = if (isPlaying) MaterialTheme.colorScheme.onPrimary else CarTextPrimary,
        modifier = Modifier.size(12.dp)
      )
    }
  }
}
