package com.liuyuanjun.sonpick.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.data.db.PlayHistoryEntity
import com.liuyuanjun.sonpick.model.BatchDownloadProgress
import com.liuyuanjun.sonpick.model.CustomPlaylistModel
import com.liuyuanjun.sonpick.model.FolderGroup
import com.liuyuanjun.sonpick.model.HistoryTrackItem
import com.liuyuanjun.sonpick.model.LibraryQueueType
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.model.PlaybackQueueContext
import com.liuyuanjun.sonpick.ui.dialogs.CarDialogContainer
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarCyan
import com.liuyuanjun.sonpick.ui.theme.CarGreen
import com.liuyuanjun.sonpick.ui.theme.CarRed
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary

@Composable
internal fun BatchDownloadBanner(
  progress: BatchDownloadProgress,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier
) {
  val fraction = if (progress.totalCount > 0) {
    (progress.completedCount.toFloat() / progress.totalCount.toFloat()).coerceIn(0f, 1f)
  } else {
    0f
  }
  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(CarCyan.copy(alpha = 0.14f))
      .border(0.8.dp, CarCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
      .padding(horizontal = 12.dp, vertical = 8.dp)
      .testTag("batch_download_banner")
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f)
      ) {
        Icon(
          imageVector = Icons.Default.CloudDownload,
          contentDescription = null,
          tint = CarCyan,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(
              R.string.library_batch_caching_title,
              progress.label,
              progress.completedCount,
              progress.totalCount
            ),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = stringResource(R.string.library_batch_caching_current, progress.currentTrackTitle),
            fontSize = 11.sp,
            color = CarTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
      Box(
        modifier = Modifier
          .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(CarRed.copy(alpha = 0.16f))
          .border(0.7.dp, CarRed.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
          .clickable { onCancel() }
          .padding(horizontal = 12.dp, vertical = 6.dp)
          .testTag("batch_download_cancel_btn"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = stringResource(R.string.common_cancel),
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = CarRed
        )
      }
    }
    Spacer(modifier = Modifier.height(6.dp))
    LinearProgressIndicator(
      progress = { fraction },
      modifier = Modifier
        .fillMaxWidth()
        .height(4.dp)
        .clip(RoundedCornerShape(2.dp)),
      color = CarCyan,
      trackColor = CarSurfaceVariant
    )
  }
}

@Composable
internal fun HistoryTabContent(
  recentHistory: List<PlayHistoryEntity>,
  mostPlayedHistory: List<PlayHistoryEntity>,
  mediaById: Map<String, MediaItem>,
  searchQuery: String,
  currentMedia: MediaItem,
  isPlaying: Boolean,
  favoriteIds: Set<String>,
  isTrackPreloaded: (String) -> Boolean,
  onPlayQueue: (List<MediaItem>, MediaItem?, String, LibraryQueueType, String, Boolean) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onAddToPlaylist: (MediaItem) -> Unit,
  onClearHistory: () -> Unit,
  modifier: Modifier = Modifier
) {
  var showMostPlayed by rememberSaveable { mutableStateOf(false) }

  val resolvedItems = remember(recentHistory, mostPlayedHistory, mediaById, searchQuery, showMostPlayed) {
    val sourceEntities = if (showMostPlayed) mostPlayedHistory else recentHistory
    val query = searchQuery.trim()
    sourceEntities.mapNotNull { entity ->
      val track = mediaById[entity.trackId] ?: return@mapNotNull null
      if (track.isVideo) return@mapNotNull null
      if (query.isNotEmpty() &&
        !track.title.contains(query, ignoreCase = true) &&
        !track.artist.contains(query, ignoreCase = true) &&
        !track.album.contains(query, ignoreCase = true)
      ) {
        return@mapNotNull null
      }
      HistoryTrackItem(
        track = track,
        playCount = entity.playCount,
        lastPlayedAt = entity.lastPlayedAt
      )
    }
  }

  val recentLabel = stringResource(R.string.library_history_recent)
  val mostPlayedLabel = stringResource(R.string.library_history_most_played)
  val modeLabel = if (showMostPlayed) mostPlayedLabel else recentLabel
  val queueType = if (showMostPlayed) LibraryQueueType.MOST_PLAYED else LibraryQueueType.RECENT
  val queueId = if (showMostPlayed) "history:most_played" else "history:recent"

  Column(modifier = modifier.fillMaxWidth()) {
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
        HistoryModeChip(
          label = recentLabel,
          icon = Icons.Default.History,
          isSelected = !showMostPlayed,
          onClick = { showMostPlayed = false },
          testTag = "history_mode_recent"
        )
        HistoryModeChip(
          label = mostPlayedLabel,
          icon = Icons.Default.LocalFireDepartment,
          isSelected = showMostPlayed,
          onClick = { showMostPlayed = true },
          testTag = "history_mode_most_played"
        )
        if (resolvedItems.isNotEmpty()) {
          val tracks = remember(resolvedItems) { resolvedItems.map { it.track } }
          PrimaryActionButton(
            label = stringResource(R.string.common_play_all),
            icon = Icons.Default.PlayArrow,
            onClick = { onPlayQueue(tracks, null, modeLabel, queueType, queueId, false) },
            testTag = "history_play_all_btn"
          )
          SecondaryActionButton(
            label = stringResource(R.string.common_shuffle_play),
            icon = Icons.Default.Shuffle,
            onClick = { onPlayQueue(tracks, null, modeLabel, queueType, queueId, true) },
            testTag = "history_shuffle_btn"
          )
        }
      }

      if (recentHistory.isNotEmpty() || mostPlayedHistory.isNotEmpty()) {
        Box(
          modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CarSurfaceVariant.copy(alpha = 0.7f))
            .clickable { onClearHistory() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("history_clear_btn"),
          contentAlignment = Alignment.Center
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.DeleteOutline,
              contentDescription = stringResource(R.string.library_history_clear_cd),
              tint = CarTextSecondary,
              modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = stringResource(R.string.library_history_clear), fontSize = 12.sp, color = CarTextSecondary)
          }
        }
      }
    }

    if (resolvedItems.isEmpty()) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(CarSurface.copy(alpha = 0.6f))
          .border(0.7.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
          .padding(24.dp),
        contentAlignment = Alignment.Center
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = if (showMostPlayed) Icons.Default.LocalFireDepartment else Icons.Default.History,
            contentDescription = null,
            tint = CarTextMuted,
            modifier = Modifier.size(40.dp)
          )
          Text(
            text = if (searchQuery.isNotBlank()) {
              stringResource(R.string.library_history_empty_search)
            } else {
              stringResource(R.string.library_history_empty, modeLabel)
            },
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary
          )
          Text(
            text = stringResource(R.string.library_history_empty_hint),
            fontSize = 12.5.sp,
            color = CarTextSecondary
          )
        }
      }
    } else {
      val tracks = remember(resolvedItems) { resolvedItems.map { it.track } }
      LazyColumn(
        contentPadding = PaddingValues(top = 2.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .testTag("history_track_list")
      ) {
        itemsIndexed(resolvedItems, key = { _, item -> "hist_${item.track.id}" }) { index, entry ->
          val track = entry.track
          val isCurrent = track.id == currentMedia.id
          LibraryTrackRow(
            index = index + 1,
            track = track,
            isCurrent = isCurrent,
            isPlaying = isCurrent && isPlaying,
            isFavorite = favoriteIds.contains(track.id) || track.isFavorite,
            isPreloaded = isTrackPreloaded(track.id),
            onClick = { onPlayQueue(tracks, track, modeLabel, queueType, queueId, false) },
            onToggleFavorite = { onToggleFavorite(track.id) },
            onAddToPlaylist = { onAddToPlaylist(track) },
            extraBadgeText = stringResource(R.string.library_history_play_count, entry.playCount)
          )
        }
      }
    }
  }
}

@Composable
private fun HistoryModeChip(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  isSelected: Boolean,
  onClick: () -> Unit,
  testTag: String
) {
  Box(
    modifier = Modifier
      .defaultMinSize(minHeight = 40.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(if (isSelected) CarCyan.copy(alpha = 0.2f) else CarSurfaceVariant.copy(alpha = 0.7f))
      .border(
        width = 0.8.dp,
        color = if (isSelected) CarCyan.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f),
        shape = RoundedCornerShape(10.dp)
      )
      .clickable { onClick() }
      .padding(horizontal = 12.dp, vertical = 8.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (isSelected) CarCyan else CarTextSecondary,
        modifier = Modifier.size(16.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        fontSize = 12.5.sp,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
        color = if (isSelected) CarCyan else CarTextPrimary
      )
    }
  }
}

@Composable
internal fun FolderGridContent(
  folders: List<FolderGroup>,
  activeQueueContext: PlaybackQueueContext?,
  isPlaying: Boolean,
  onOpenFolder: (FolderGroup) -> Unit,
  onQuickPlayFolder: (FolderGroup) -> Unit,
  gridState: LazyGridState = rememberLazyGridState(),
  modifier: Modifier = Modifier
) {
  LazyVerticalGrid(
    columns = GridCells.Adaptive(minSize = 240.dp),
    state = gridState,
    contentPadding = PaddingValues(top = 4.dp, bottom = 84.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier
      .fillMaxSize()
      .testTag("local_folder_grid")
  ) {
    items(folders, key = { it.id }) { folder ->
      val isActive = activeQueueContext?.groupId == folder.id
      val accent = if (folder.isUsb) CarAmber else CarCyan
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(if (isActive) accent.copy(alpha = 0.14f) else CarSurface.copy(alpha = 0.78f))
          .border(
            width = if (isActive) 1.2.dp else 0.7.dp,
            color = if (isActive) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.06f),
            shape = RoundedCornerShape(14.dp)
          )
          .clickable { onOpenFolder(folder) }
          .padding(12.dp)
          .testTag("folder_card_${folder.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = if (folder.isUsb) Icons.Default.Usb else Icons.Default.Folder,
            contentDescription = folder.name,
            tint = accent,
            modifier = Modifier.size(28.dp)
          )
        }

        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Text(
              text = folder.name,
              fontSize = 14.5.sp,
              fontWeight = FontWeight.Bold,
              color = if (isActive) accent else CarTextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false)
            )
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(accent.copy(alpha = 0.16f))
                .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
              Text(
                text = stringResource(if (folder.isUsb) R.string.source_usb_short else R.string.source_local_short),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = accent
              )
            }
          }
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = stringResource(R.string.library_folder_meta, folder.trackCount, folder.highlightFormat),
            fontSize = 11.5.sp,
            color = CarTextSecondary,
            maxLines = 1
          )
          Text(
            text = folder.path,
            fontSize = 10.5.sp,
            color = CarTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (isActive) accent else CarSurfaceVariant.copy(alpha = 0.85f))
            .clickable { onQuickPlayFolder(folder) }
            .testTag("folder_quick_play_${folder.id}"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = if (isActive && isPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
            contentDescription = stringResource(R.string.library_play_folder_cd, folder.name),
            tint = if (isActive) MaterialTheme.colorScheme.onPrimary else accent,
            modifier = Modifier.size(22.dp)
          )
        }
      }
    }
  }
}

@Composable
internal fun FolderDetailView(
  folder: FolderGroup,
  currentMedia: MediaItem,
  isPlaying: Boolean,
  isActiveQueue: Boolean,
  favoriteIds: Set<String>,
  isTrackPreloaded: (String) -> Boolean,
  onBack: () -> Unit,
  onPlayAll: () -> Unit,
  onShuffleAll: () -> Unit,
  onSelectTrack: (MediaItem) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onAddToPlaylist: (MediaItem) -> Unit
) {
  val accent = if (folder.isUsb) CarAmber else CarCyan
  Column(
    modifier = Modifier
      .fillMaxSize()
      .testTag("folder_detail_view")
  ) {
    // Compact Pinned Folder Hero Header with inline back button
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(
          Brush.horizontalGradient(
            colors = listOf(accent.copy(alpha = 0.22f), CarSurface.copy(alpha = 0.94f))
          )
        )
        .border(0.8.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
        .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
      ) {
        DetailInlineBackButton(
          contentDescription = stringResource(R.string.library_back_folders_cd),
          onBack = onBack
        )
        Spacer(modifier = Modifier.width(6.dp))
        Box(
          modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.18f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = if (folder.isUsb) Icons.Default.Usb else Icons.Default.Folder,
            contentDescription = folder.name,
            tint = accent,
            modifier = Modifier.size(30.dp)
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
              text = folder.name,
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
          val sourceLabel = stringResource(if (folder.isUsb) R.string.source_usb_full else R.string.source_local_dir)
          Text(
            text = stringResource(R.string.library_folder_detail_meta, sourceLabel, folder.trackCount, folder.path),
            fontSize = 11.5.sp,
            color = CarTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PrimaryActionButton(
            label = stringResource(R.string.common_play_all),
            icon = Icons.Default.PlayArrow,
            onClick = onPlayAll,
            testTag = "folder_detail_play_all_btn"
          )
          SecondaryActionButton(
            label = stringResource(R.string.common_shuffle),
            icon = Icons.Default.Shuffle,
            onClick = onShuffleAll,
            testTag = "folder_detail_shuffle_btn"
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
      itemsIndexed(folder.tracks, key = { _, item -> "ft_${item.id}" }) { index, track ->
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
internal fun CustomPlaylistsTabContent(
  playlists: List<CustomPlaylistModel>,
  mediaById: Map<String, MediaItem>,
  activeQueueContext: PlaybackQueueContext?,
  isPlaying: Boolean,
  onCreatePlaylistClick: () -> Unit,
  onOpenPlaylist: (CustomPlaylistModel) -> Unit,
  onQuickPlayPlaylist: (CustomPlaylistModel, List<MediaItem>) -> Unit,
  onDeletePlaylist: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      PrimaryActionButton(
        label = stringResource(R.string.library_playlist_new),
        icon = Icons.Default.Add,
        onClick = onCreatePlaylistClick,
        testTag = "create_playlist_btn"
      )
      Text(
        text = stringResource(R.string.library_playlist_count_label, playlists.size),
        fontSize = 12.sp,
        color = CarTextSecondary
      )
    }

    if (playlists.isEmpty()) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(CarSurface.copy(alpha = 0.6f))
          .border(0.7.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
          .padding(24.dp),
        contentAlignment = Alignment.Center
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.QueueMusic,
            contentDescription = null,
            tint = CarTextMuted,
            modifier = Modifier.size(42.dp)
          )
          Text(
            text = stringResource(R.string.library_playlist_empty_title),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary
          )
          Text(
            text = stringResource(R.string.library_playlist_empty_hint),
            fontSize = 12.5.sp,
            color = CarTextSecondary
          )
        }
      }
    } else {
      LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 240.dp),
        contentPadding = PaddingValues(top = 2.dp, bottom = 84.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .weight(1f)
          .fillMaxSize()
          .testTag("custom_playlist_grid")
      ) {
        items(playlists, key = { it.id }) { playlist ->
          val resolvedTracks = remember(playlist.trackIds, mediaById) {
            playlist.trackIds.mapNotNull { mediaById[it] }
          }
          val leadTrack = resolvedTracks.firstOrNull()
          val isActive = activeQueueContext?.groupId == playlist.id
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(if (isActive) CarCyan.copy(alpha = 0.14f) else CarSurface.copy(alpha = 0.78f))
              .border(
                width = if (isActive) 1.2.dp else 0.7.dp,
                color = if (isActive) CarCyan.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.06f),
                shape = RoundedCornerShape(14.dp)
              )
              .clickable { onOpenPlaylist(playlist) }
              .padding(12.dp)
              .testTag("custom_playlist_card_${playlist.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            AlbumArtThumbnail(
              coverUrl = leadTrack?.coverUrl,
              gradientStart = leadTrack?.gradientStart ?: 0xFF142C44,
              gradientEnd = leadTrack?.gradientEnd ?: 0xFF0288D1,
              contentDescription = stringResource(R.string.library_playlist_cover_cd, playlist.name),
              modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(10.dp))
            )

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = playlist.name,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isActive) CarCyan else CarTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Spacer(modifier = Modifier.height(3.dp))
              Text(
                text = stringResource(R.string.library_playlist_playable_count, resolvedTracks.size),
                fontSize = 12.sp,
                color = CarTextSecondary,
                maxLines = 1
              )
            }

            if (resolvedTracks.isNotEmpty()) {
              Box(
                modifier = Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .background(if (isActive) CarCyan else CarSurfaceVariant.copy(alpha = 0.85f))
                  .clickable { onQuickPlayPlaylist(playlist, resolvedTracks) }
                  .testTag("playlist_quick_play_${playlist.id}"),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = if (isActive && isPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
                  contentDescription = stringResource(R.string.library_playlist_play_cd, playlist.name),
                  tint = if (isActive) MaterialTheme.colorScheme.onPrimary else CarCyan,
                  modifier = Modifier.size(22.dp)
                )
              }
            }

            IconButton(
              onClick = { onDeletePlaylist(playlist.id) },
              modifier = Modifier
                .size(48.dp)
                .testTag("playlist_delete_${playlist.id}")
            ) {
              Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = stringResource(R.string.library_playlist_delete_cd, playlist.name),
                tint = CarTextMuted,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun CustomPlaylistDetailView(
  playlist: CustomPlaylistModel,
  tracks: List<MediaItem>,
  currentMedia: MediaItem,
  isPlaying: Boolean,
  isActiveQueue: Boolean,
  favoriteIds: Set<String>,
  isTrackPreloaded: (String) -> Boolean,
  onBack: () -> Unit,
  onPlayAll: () -> Unit,
  onShuffleAll: () -> Unit,
  onBatchDownload: () -> Unit,
  onSelectTrack: (MediaItem) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onRemoveTrack: (String) -> Unit
) {
  val uncachedCloudCount = remember(tracks, isTrackPreloaded) {
    tracks.count { it.source == MediaSource.WEBDAV && !it.isVideo && !isTrackPreloaded(it.id) }
  }
  val lead = tracks.firstOrNull()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .testTag("custom_playlist_detail_view")
  ) {
    // Compact Pinned Custom Playlist Hero Header with inline back button
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(
          Brush.horizontalGradient(
            colors = listOf(CarCyan.copy(alpha = 0.22f), CarSurface.copy(alpha = 0.94f))
          )
        )
        .border(0.8.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
        .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        DetailInlineBackButton(
          contentDescription = stringResource(R.string.library_back_playlists_cd),
          onBack = onBack
        )
        Spacer(modifier = Modifier.width(6.dp))
        AlbumArtThumbnail(
          coverUrl = lead?.coverUrl,
          gradientStart = lead?.gradientStart ?: 0xFF142C44,
          gradientEnd = lead?.gradientEnd ?: 0xFF0288D1,
          contentDescription = stringResource(R.string.library_playlist_cover_cd, playlist.name),
          modifier = Modifier
            .size(66.dp)
            .clip(RoundedCornerShape(10.dp))
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
              text = playlist.name,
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
          Text(
            text = stringResource(R.string.library_count_songs, tracks.size),
            fontSize = 12.sp,
            color = CarTextSecondary
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (tracks.isNotEmpty()) {
            PrimaryActionButton(
              label = stringResource(R.string.common_play_all),
              icon = Icons.Default.PlayArrow,
              onClick = onPlayAll,
              testTag = "playlist_detail_play_all_btn"
            )
            SecondaryActionButton(
              label = stringResource(R.string.common_shuffle),
              icon = Icons.Default.Shuffle,
              onClick = onShuffleAll,
              testTag = "playlist_detail_shuffle_btn"
            )
          }
          if (uncachedCloudCount > 0) {
            SecondaryActionButton(
              label = stringResource(R.string.library_offline_batch_btn, uncachedCloudCount),
              icon = Icons.Default.CloudDownload,
              onClick = onBatchDownload,
              testTag = "playlist_detail_batch_cache_btn"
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
      if (tracks.isEmpty()) {
        item(key = "playlist_empty") {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(CarSurface.copy(alpha = 0.6f))
              .padding(24.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = stringResource(R.string.library_playlist_detail_empty),
              fontSize = 13.sp,
              color = CarTextSecondary
            )
          }
        }
      } else {
        itemsIndexed(tracks, key = { _, track -> "plt_${track.id}" }) { index, track ->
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
            onRemoveFromPlaylist = { onRemoveTrack(track.id) }
          )
        }
      }
    }
  }
}

@Composable
internal fun CreatePlaylistDialog(
  onDismiss: () -> Unit,
  onCreate: (String) -> Unit
) {
  var name by remember { mutableStateOf("") }
  val presets = listOf(
    stringResource(R.string.library_playlist_preset_1),
    stringResource(R.string.library_playlist_preset_2),
    stringResource(R.string.library_playlist_preset_3),
    stringResource(R.string.library_playlist_preset_4)
  )

  CarDialogContainer(
    onDismissRequest = onDismiss,
    maxWidth = 460.dp,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Default.PlaylistAdd,
          contentDescription = null,
          tint = CarCyan,
          modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.library_create_playlist_title),
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
      }
    },
    actions = {
      OutlinedButton(
        onClick = onDismiss,
        modifier = Modifier
          .defaultMinSize(minHeight = 44.dp)
          .testTag("create_playlist_cancel_btn")
      ) {
        Text(stringResource(R.string.common_cancel), color = CarTextSecondary)
      }
      Button(
        onClick = {
          val clean = name.trim()
          if (clean.isNotEmpty()) {
            onCreate(clean)
            onDismiss()
          }
        },
        enabled = name.trim().isNotEmpty(),
        colors = ButtonDefaults.buttonColors(containerColor = CarCyan, contentColor = Color(0xFF04141B)),
        modifier = Modifier
          .defaultMinSize(minHeight = 44.dp)
          .testTag("create_playlist_confirm_btn")
      ) {
        Text(stringResource(R.string.common_create), fontWeight = FontWeight.Bold)
      }
    }
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        singleLine = true,
        label = { Text(stringResource(R.string.library_create_playlist_label), color = CarTextSecondary) },
        placeholder = { Text(stringResource(R.string.library_create_playlist_placeholder), color = CarTextMuted) },
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = CarCyan,
          unfocusedBorderColor = CarBorder,
          focusedTextColor = CarTextPrimary,
          unfocusedTextColor = CarTextPrimary,
          cursorColor = CarCyan
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("create_playlist_name_input")
      )

      Text(text = stringResource(R.string.library_create_playlist_suggestions), fontSize = 12.sp, color = CarTextSecondary)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.forEach { preset ->
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(CarSurfaceVariant)
              .clickable { name = preset }
              .padding(horizontal = 10.dp, vertical = 6.dp)
          ) {
            Text(text = preset, fontSize = 11.5.sp, color = CarTextPrimary)
          }
        }
      }
    }
  }
}

@Composable
internal fun AddToPlaylistDialog(
  track: MediaItem,
  playlists: List<CustomPlaylistModel>,
  onSelectPlaylist: (String) -> Unit,
  onCreateAndAdd: (String) -> Unit,
  onDismiss: () -> Unit
) {
  var quickNewName by remember { mutableStateOf("") }

  CarDialogContainer(
    onDismissRequest = onDismiss,
    maxWidth = 480.dp,
    title = {
      Column {
        Text(
          text = stringResource(R.string.library_add_to_playlist_title),
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "${track.title} · ${track.artist}",
          fontSize = 12.sp,
          color = CarTextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    },
    actions = {
      OutlinedButton(
        onClick = onDismiss,
        modifier = Modifier
          .defaultMinSize(minHeight = 44.dp)
          .testTag("add_to_playlist_close_btn")
      ) {
        Text(stringResource(R.string.common_close), color = CarTextSecondary)
      }
    }
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      if (playlists.isEmpty()) {
        Text(
          text = stringResource(R.string.library_add_to_playlist_empty),
          fontSize = 12.5.sp,
          color = CarTextSecondary
        )
      } else {
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height((playlists.size * 58).coerceAtMost(220).dp)
        ) {
          items(playlists, key = { it.id }) { pl ->
            val alreadyIn = pl.trackIds.contains(track.id)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (alreadyIn) CarGreen.copy(alpha = 0.14f) else CarSurfaceVariant.copy(alpha = 0.8f))
                .clickable {
                  onSelectPlaylist(pl.id)
                  onDismiss()
                }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("add_to_playlist_option_${pl.id}"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                  imageVector = Icons.Default.QueueMusic,
                  contentDescription = null,
                  tint = if (alreadyIn) CarGreen else CarCyan,
                  modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = pl.name,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = CarTextPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
              Text(
                text = if (alreadyIn) {
                  stringResource(R.string.library_add_to_playlist_added)
                } else {
                  stringResource(R.string.library_count_songs, pl.trackIds.size)
                },
                fontSize = 12.sp,
                color = if (alreadyIn) CarGreen else CarTextSecondary
              )
            }
          }
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        OutlinedTextField(
          value = quickNewName,
          onValueChange = { quickNewName = it },
          singleLine = true,
          placeholder = {
            Text(
              stringResource(R.string.library_add_to_playlist_quick_hint),
              color = CarTextMuted,
              fontSize = 12.sp
            )
          },
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = CarCyan,
            unfocusedBorderColor = CarBorder,
            focusedTextColor = CarTextPrimary,
            unfocusedTextColor = CarTextPrimary
          ),
          modifier = Modifier
            .weight(1f)
            .testTag("quick_new_playlist_input")
        )
        Button(
          onClick = {
            val clean = quickNewName.trim()
            if (clean.isNotEmpty()) {
              onCreateAndAdd(clean)
              onDismiss()
            }
          },
          enabled = quickNewName.trim().isNotEmpty(),
          colors = ButtonDefaults.buttonColors(containerColor = CarCyan, contentColor = Color(0xFF04141B)),
          modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("quick_new_playlist_confirm_btn")
        ) {
          Text(stringResource(R.string.library_add_to_playlist_quick_btn), fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
      }
    }
  }
}
