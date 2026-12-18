package com.liuyuanjun.sonpick.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.model.PlaybackQueueContext
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBg
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarCyan
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.filled.Sync
import com.liuyuanjun.sonpick.ui.theme.CarGreen
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.LocalIsLitePerformanceMode
import androidx.compose.material.icons.filled.OfflineBolt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaylistDrawer(
  mediaList: List<MediaItem>,
  currentMedia: MediaItem,
  isPlaying: Boolean,
  selectedSource: MediaSource?,
  sourceCounts: Map<MediaSource?, Int> = emptyMap(),
  favoriteIds: Set<String> = emptySet(),
  isTrackPreloaded: (String) -> Boolean = { false },
  isScanning: Boolean = false,
  scanMessage: String? = null,
  isCloudScanning: Boolean = false,
  cloudScanMessage: String? = null,
  onScanMedia: () -> Unit = {},
  onSyncCloud: () -> Unit = {},
  onSelectSource: (MediaSource?) -> Unit,
  onSelectTrack: (MediaItem) -> Unit,
  onToggleFavorite: (String) -> Unit = {},
  activeQueueContext: PlaybackQueueContext? = null,
  onClearActiveQueue: () -> Unit = {},
  onClose: () -> Unit,
  modifier: Modifier = Modifier
) {
  val isLiteMode = LocalIsLitePerformanceMode.current
  val context = LocalContext.current
  var searchQuery by remember { mutableStateOf("") }

  val filteredItems = remember(mediaList, searchQuery) {
    if (searchQuery.isBlank()) {
      mediaList
    } else {
      mediaList.filter {
        it.title.contains(searchQuery, ignoreCase = true) ||
        it.artist.contains(searchQuery, ignoreCase = true) ||
        it.album.contains(searchQuery, ignoreCase = true)
      }
    }
  }

  Column(
    modifier = modifier
      .fillMaxHeight()
      .then(if (!isLiteMode) Modifier.shadow(elevation = 24.dp) else Modifier.border(1.dp, CarBorder))
      .background(CarSurface)
      .padding(14.dp)
      .testTag("playlist_drawer")
  ) {
    // Header
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = stringResource(
            if (selectedSource == MediaSource.WEBDAV) R.string.drawer_cloud_library_title
            else R.string.drawer_current_library_title
          ),
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.drawer_queue_count, filteredItems.size),
          fontSize = 13.sp,
          color = CarTextSecondary
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        val isCloudTab = selectedSource == MediaSource.WEBDAV
        val activeScanning = if (isCloudTab) isCloudScanning else isScanning
        val actionText = when {
          isCloudTab && isCloudScanning -> stringResource(R.string.drawer_syncing_cloud)
          isCloudTab -> stringResource(R.string.drawer_sync_cloud)
          isScanning -> stringResource(R.string.library_scanning_btn)
          else -> stringResource(R.string.drawer_scan_local_usb)
        }

        // Quick Scan / Sync button
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(CarCyan.copy(alpha = 0.15f))
            .clickable(enabled = !activeScanning) {
              if (isCloudTab) onSyncCloud() else onScanMedia()
            }
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag("scan_or_sync_media_btn")
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (activeScanning) {
              CircularProgressIndicator(
                color = CarCyan,
                strokeWidth = 2.dp,
                modifier = Modifier.size(12.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(actionText, fontSize = 11.sp, color = CarCyan, fontWeight = FontWeight.Bold)
            } else {
              Icon(
                imageVector = if (isCloudTab) Icons.Default.Cloud else Icons.Default.Sync,
                contentDescription = actionText,
                tint = CarCyan,
                modifier = Modifier.size(13.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(actionText, fontSize = 11.sp, color = CarCyan, fontWeight = FontWeight.Bold)
            }
          }
        }

        Spacer(modifier = Modifier.width(6.dp))

        IconButton(
          onClick = onClose,
          modifier = Modifier
            .size(48.dp)
            .testTag("close_playlist_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = stringResource(R.string.drawer_close_cd),
            tint = CarTextSecondary
          )
        }
      }
    }

    val activeMessage = if (selectedSource == MediaSource.WEBDAV) cloudScanMessage else scanMessage
    if (!activeMessage.isNullOrBlank()) {
      Spacer(modifier = Modifier.height(6.dp))
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .background(CarCyan.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
          .padding(horizontal = 10.dp, vertical = 5.dp)
      ) {
        Text(
          text = activeMessage,
          fontSize = 11.sp,
          color = CarCyan,
          fontWeight = FontWeight.Medium
        )
      }
    }

    if (activeQueueContext != null) {
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(CarCyan.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
          .border(0.8.dp, CarCyan.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
          .padding(horizontal = 10.dp, vertical = 6.dp)
          .testTag("playlist_active_queue_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f)
        ) {
          Icon(
            imageVector = Icons.Default.GraphicEq,
            contentDescription = null,
            tint = CarCyan,
            modifier = Modifier.size(14.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(
              R.string.drawer_scoped_queue_banner,
              activeQueueContext.label,
              activeQueueContext.tracks.size
            ),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = CarCyan,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.drawer_clear_filter),
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary,
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(CarSurfaceVariant)
            .clickable { onClearActiveQueue() }
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .testTag("playlist_clear_queue_btn")
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Search Box
    OutlinedTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      leadingIcon = {
        Icon(
          imageVector = Icons.Default.Search,
          contentDescription = stringResource(R.string.common_search),
          tint = CarCyan,
          modifier = Modifier.size(18.dp)
        )
      },
      placeholder = { Text(stringResource(R.string.library_search_placeholder), fontSize = 12.sp, color = CarTextMuted) },
      singleLine = true,
      colors = TextFieldDefaults.colors(
        focusedContainerColor = CarSurfaceVariant,
        unfocusedContainerColor = CarSurfaceVariant,
        focusedTextColor = CarTextPrimary,
        unfocusedTextColor = CarTextPrimary,
        focusedIndicatorColor = CarCyan,
        unfocusedIndicatorColor = CarBorder
      ),
      shape = RoundedCornerShape(8.dp),
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .testTag("playlist_search_input")
    )

    Spacer(modifier = Modifier.height(10.dp))

    // Source Filter Pills
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      val allCount = sourceCounts[null]
      val uDiskCount = sourceCounts[MediaSource.U_DISK]
      val webDavCount = sourceCounts[MediaSource.WEBDAV]
      val localCount = sourceCounts[MediaSource.LOCAL]
      val allLabel = stringResource(R.string.source_all)
      val uDiskLabel = stringResource(R.string.source_usb_full)
      val webDavLabel = stringResource(R.string.source_webdav)
      val localLabel = stringResource(R.string.source_local)
      FilterTab(
        label = if (allCount != null) "$allLabel $allCount" else allLabel,
        isSelected = selectedSource == null,
        onClick = { onSelectSource(null) },
        testTag = "filter_all"
      )
      FilterTab(
        label = if (uDiskCount != null) "$uDiskLabel $uDiskCount" else uDiskLabel,
        icon = Icons.Default.Usb,
        isSelected = selectedSource == MediaSource.U_DISK,
        onClick = { onSelectSource(MediaSource.U_DISK) },
        testTag = "filter_udisk"
      )
      FilterTab(
        label = if (webDavCount != null) "$webDavLabel $webDavCount" else webDavLabel,
        icon = Icons.Default.Cloud,
        isSelected = selectedSource == MediaSource.WEBDAV,
        onClick = { onSelectSource(MediaSource.WEBDAV) },
        testTag = "filter_webdav"
      )
      FilterTab(
        label = if (localCount != null) "$localLabel $localCount" else localLabel,
        icon = Icons.Default.Folder,
        isSelected = selectedSource == MediaSource.LOCAL,
        onClick = { onSelectSource(MediaSource.LOCAL) },
        testTag = "filter_local"
      )
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Track Items or Empty State
    if (filteredItems.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .background(CarSurfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
          .padding(20.dp)
          .testTag("playlist_empty_state"),
        contentAlignment = Alignment.Center
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = when (selectedSource) {
              MediaSource.WEBDAV -> Icons.Default.Cloud
              MediaSource.U_DISK -> Icons.Default.Usb
              MediaSource.LOCAL -> Icons.Default.Folder
              null -> Icons.Default.MusicNote
            },
            contentDescription = null,
            tint = CarTextMuted,
            modifier = Modifier.size(38.dp)
          )
          Text(
            text = stringResource(
              when {
                searchQuery.isNotBlank() -> R.string.drawer_empty_search
                selectedSource == MediaSource.WEBDAV -> R.string.drawer_empty_cloud
                selectedSource == MediaSource.U_DISK -> R.string.drawer_empty_usb
                selectedSource == MediaSource.LOCAL -> R.string.drawer_empty_local
                else -> R.string.drawer_empty_all
              }
            ),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary
          )
          Text(
            text = stringResource(
              when {
                searchQuery.isNotBlank() -> R.string.drawer_empty_hint_search
                selectedSource == MediaSource.WEBDAV -> R.string.drawer_empty_hint_cloud
                selectedSource == MediaSource.U_DISK -> R.string.drawer_empty_hint_usb
                selectedSource == MediaSource.LOCAL -> R.string.drawer_empty_hint_local
                else -> R.string.drawer_empty_hint
              }
            ),
            fontSize = 11.sp,
            color = CarTextSecondary
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        items(filteredItems, key = { it.id }) { item ->
        val isSelected = item.id == currentMedia.id

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) CarCyan.copy(alpha = 0.16f) else CarSurfaceVariant.copy(alpha = 0.45f))
            .clickable { onSelectTrack(item) }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("track_item_${item.id}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
          ) {
            // Icon / Cover Thumbnail (avoid double CircleShape clip on scroll)
            Box(
              modifier = Modifier
                .size(36.dp)
                .background(if (isSelected) CarCyan.copy(alpha = 0.2f) else CarSurfaceVariant, CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = if (item.isVideo) Icons.Default.Movie else Icons.Default.MusicNote,
                contentDescription = null,
                tint = if (isSelected) CarCyan else CarTextSecondary,
                modifier = Modifier.size(18.dp)
              )
              val coverModel = remember(item.coverUrl) { resolveCoilCoverModel(item.coverUrl) }
              if (coverModel != null) {
                val request = remember(coverModel, isLiteMode) {
                  ImageRequest.Builder(context)
                    .data(coverModel)
                    .size(128)
                    .crossfade(!isLiteMode)
                    .allowRgb565(isLiteMode)
                    .build()
                }
                AsyncImage(
                  model = request,
                  contentDescription = stringResource(R.string.disc_cover_cd, item.title),
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                )
              }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column {
              Text(
                text = item.title,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) CarCyan else CarTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = "${item.artist} • ${item.format} • ${item.audioSpecs}",
                fontSize = 10.sp,
                color = CarTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          // 收藏与状态标签栏
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            val isFav = favoriteIds.contains(item.id) || item.isFavorite
            IconButton(
              onClick = { onToggleFavorite(item.id) },
              modifier = Modifier
                .size(48.dp)
                .testTag("fav_btn_${item.id}")
            ) {
              Icon(
                imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = stringResource(if (isFav) R.string.common_unfavorite else R.string.common_favorite),
                tint = if (isFav) Color(0xFFFF4D6D) else CarTextMuted,
                modifier = Modifier.size(18.dp)
              )
            }

            if (isTrackPreloaded(item.id)) {
              Box(
                modifier = Modifier
                  .background(CarGreen.copy(alpha = 0.18f), RoundedCornerShape(4.dp))
                  .padding(horizontal = 5.dp, vertical = 2.dp)
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Default.OfflineBolt,
                    contentDescription = stringResource(R.string.drawer_handoff_ready),
                    tint = CarGreen,
                    modifier = Modifier.size(10.dp)
                  )
                  Spacer(modifier = Modifier.width(2.dp))
                  Text(
                    text = stringResource(R.string.drawer_handoff_ready),
                    fontSize = 9.sp,
                    color = CarGreen,
                    fontWeight = FontWeight.Bold
                  )
                }
              }
            }

            // Source Tag
            Box(
              modifier = Modifier
                .background(CarSurface, RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
              Text(
                text = stringResource(item.source.labelRes),
                fontSize = 10.sp,
                color = when (item.source) {
                  MediaSource.WEBDAV -> CarCyan
                  MediaSource.U_DISK -> CarAmber
                  MediaSource.LOCAL -> CarTextMuted
                }
              )
            }
          }
        }
      }
      }
    }
  }
}

@Composable
private fun FilterTab(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
  isSelected: Boolean,
  onClick: () -> Unit,
  testTag: String
) {
  val selectedContentColor = MaterialTheme.colorScheme.onPrimary
  Box(
    modifier = Modifier
      .defaultMinSize(minHeight = 40.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(if (isSelected) CarCyan else CarSurfaceVariant.copy(alpha = 0.7f))
      .clickable { onClick() }
      .padding(horizontal = 10.dp, vertical = 6.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (isSelected) selectedContentColor else CarTextSecondary,
          modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
      }
      Text(
        text = label,
        fontSize = 10.sp,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
        color = if (isSelected) selectedContentColor else CarTextPrimary,
        maxLines = 1
      )
    }
  }
}
