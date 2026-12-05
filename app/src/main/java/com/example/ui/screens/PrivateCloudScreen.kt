package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.engine.CarGaplessPreloadEngine
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.MediaItem
import com.example.model.WebDavConfig
import com.example.model.WebDavServer
import com.example.scanner.CloudScanProgress
import com.example.ui.dialogs.CarDialogContainer
import com.example.ui.theme.CarAmber
import com.example.ui.theme.CarBg
import com.example.ui.theme.CarBorder
import com.example.ui.theme.CarCyan
import com.example.ui.theme.CarGreen
import com.example.ui.theme.CarRed
import com.example.ui.theme.CarSurface
import com.example.ui.theme.CarSurfaceVariant
import com.example.ui.theme.CarTextMuted
import com.example.ui.theme.CarTextPrimary
import com.example.ui.theme.CarTextSecondary
import com.example.viewmodel.RemoteMediaFilter
import com.example.webdav.WebDavDirectoryResult
import com.example.webdav.WebDavEngine
import com.example.webdav.WebDavResource

/**
 * Full-Screen Private Cloud Music Center.
 * Designed with generous breathing room for both 1024x600 car units and Android 11+ mobile screens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrivateCloudScreen(
  servers: List<WebDavServer>,
  savedConfigs: List<WebDavConfig> = emptyList(),
  onAddServer: (String, String, String, String) -> Unit = { _, _, _, _ -> },
  onUpdateServer: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
  onToggleServer: (String) -> Unit,
  onDeleteServer: (String) -> Unit = {},
  onClearAllServers: () -> Unit = {},
  onPlayRemoteMedia: (MediaItem) -> Unit,
  currentPath: String = "/",
  directoryResult: WebDavDirectoryResult? = null,
  isLoading: Boolean = false,
  filter: RemoteMediaFilter = RemoteMediaFilter.ALL,
  cloudMediaList: List<MediaItem> = emptyList(),
  cloudScanProgress: CloudScanProgress = CloudScanProgress(),
  cachedTrackIds: Set<String> = emptySet(),
  downloadingTrackId: String? = null,
  downloadProgressPercent: Int = 0,
  cacheSizeMb: Float = 0f,
  maxCacheSizeMb: Int = CarGaplessPreloadEngine.DEFAULT_MAX_CACHE_SIZE_MB,
  autoCacheWhilePlaying: Boolean = true,
  onDownloadTrackForOffline: (MediaItem) -> Unit = {},
  onRemoveTrackFromCache: (String) -> Unit = {},
  onSelectMaxCacheSizeMb: (Int) -> Unit = {},
  onToggleAutoCacheWhilePlaying: () -> Unit = {},
  onClearAudioCache: () -> Unit = {},
  onSyncCloudLibrary: (Boolean) -> Unit = {},
  onNavigateToFolder: (WebDavResource) -> Unit = {},
  onNavigateUp: () -> Unit = {},
  onRefreshDirectory: () -> Unit = {},
  onSelectFilter: (RemoteMediaFilter) -> Unit = {},
  onAddAllToPlaylist: (List<WebDavResource>) -> Unit = {},
  onOpenConfigScreen: () -> Unit = {},
  onClose: () -> Unit,
  embeddedInStage: Boolean = false,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onClose)

  var activeTab by remember { mutableStateOf(1) } // 1: 云端音乐馆, 2: 目录浏览, 0: 服务设置
  var showAddDialog by remember { mutableStateOf(false) }
  var editingServer by remember { mutableStateOf<WebDavServer?>(null) }
  var pendingDeleteServer by remember { mutableStateOf<WebDavServer?>(null) }
  var showClearAllConfirmDialog by remember { mutableStateOf(false) }
  var showCacheConfigDialog by remember { mutableStateOf(false) }
  var onlyOfflineCached by remember { mutableStateOf(false) }
  var cloudSearchQuery by remember { mutableStateOf("") }
  var searchQuery by remember { mutableStateOf("") }
  var toastMessage by remember { mutableStateOf<String?>(null) }

  val rawResources = directoryResult?.resources ?: emptyList()

  val displayedResources = remember(rawResources, filter, searchQuery) {
    rawResources.filter { res ->
      val matchesType = when (filter) {
        RemoteMediaFilter.ALL -> true
        RemoteMediaFilter.AUDIO -> res.isAudio
        RemoteMediaFilter.VIDEO -> res.isVideo
        RemoteMediaFilter.FOLDER -> res.isDirectory
      }
      val matchesSearch = if (searchQuery.isBlank()) {
        true
      } else {
        res.name.contains(searchQuery.trim(), ignoreCase = true)
      }
      matchesType && matchesSearch
    }
  }

  val offlineCachedCount = remember(cloudMediaList, cachedTrackIds) {
    cloudMediaList.count { it.isOfflineCached || cachedTrackIds.contains(it.id) }
  }

  val filteredCloudList = remember(cloudMediaList, cloudSearchQuery, onlyOfflineCached, cachedTrackIds) {
    cloudMediaList.filter { item ->
      val matchesOffline = !onlyOfflineCached || item.isOfflineCached || cachedTrackIds.contains(item.id)
      val matchesSearch = if (cloudSearchQuery.isBlank()) {
        true
      } else {
        val q = cloudSearchQuery.trim()
        item.title.contains(q, ignoreCase = true) ||
          item.artist.contains(q, ignoreCase = true) ||
          item.album.contains(q, ignoreCase = true)
      }
      matchesOffline && matchesSearch
    }
  }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .background(CarBg)
      .then(if (!embeddedInStage) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
      .testTag("private_cloud_screen")
  ) {
    val isCompactPhone = maxWidth < 600.dp

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = if (isCompactPhone) 14.dp else 20.dp, vertical = 14.dp)
    ) {
      // 1. Full-Screen Header (matches WebDavConfigScreen)
      if (isCompactPhone) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            PrivateCloudTitleRow(onClose = onClose)
          }

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            HeaderActionButtons(
              activeTab = activeTab,
              cloudScanProgress = cloudScanProgress,
              displayedResources = displayedResources,
              onOpenConfigScreen = {
                onClose()
                onOpenConfigScreen()
              },
              onOpenAddDialog = {
                editingServer = null
                showAddDialog = true
              },
              onSyncCloudLibrary = { onSyncCloudLibrary(true) },
              onAddAll = {
                val mediaFiles = displayedResources.filter { it.isAudio || it.isVideo }
                if (mediaFiles.isNotEmpty()) {
                  onAddAllToPlaylist(mediaFiles)
                  toastMessage = "已将 ${mediaFiles.size} 首云端曲目加入播放队列"
                }
              }
            )
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          PrivateCloudTitleRow(onClose = onClose)

          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            HeaderActionButtons(
              activeTab = activeTab,
              cloudScanProgress = cloudScanProgress,
              displayedResources = displayedResources,
              onOpenConfigScreen = {
                onClose()
                onOpenConfigScreen()
              },
              onOpenAddDialog = {
                editingServer = null
                showAddDialog = true
              },
              onSyncCloudLibrary = { onSyncCloudLibrary(true) },
              onAddAll = {
                val mediaFiles = displayedResources.filter { it.isAudio || it.isVideo }
                if (mediaFiles.isNotEmpty()) {
                  onAddAllToPlaylist(mediaFiles)
                  toastMessage = "已将 ${mediaFiles.size} 首云端曲目加入播放队列"
                }
              }
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // 2. Segmented Tab Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(CarSurface)
          .border(1.dp, CarBorder, RoundedCornerShape(12.dp))
          .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        CloudSegmentTab(
          label = "云端音乐馆 (${cloudMediaList.size})",
          selected = activeTab == 1,
          onClick = { activeTab = 1 },
          testTag = "tab_cloud_music_library",
          modifier = Modifier.weight(1f)
        )
        CloudSegmentTab(
          label = "目录浏览",
          selected = activeTab == 2,
          onClick = { activeTab = 2 },
          testTag = "tab_remote_browser",
          modifier = Modifier.weight(1f)
        )
        CloudSegmentTab(
          label = "服务设置 (${servers.size})",
          selected = activeTab == 0,
          onClick = { activeTab = 0 },
          testTag = "tab_mount_manager",
          modifier = Modifier.weight(1f)
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      // 3. Spacious Tab Body
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
      ) {
        when (activeTab) {
          1 -> {
            // Tab 1: Pure Cloud Music Library (Steve Jobs philosophy)
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              if (cloudScanProgress.isScanning) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(CarCyan.copy(alpha = 0.14f))
                    .border(1.dp, CarCyan.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("cloud_scanning_banner"),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  CircularProgressIndicator(
                    color = CarCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "${cloudScanProgress.workerThreads} 线程并发增量扫描中 (已扫 ${cloudScanProgress.scannedFolders} 目录 • 发现 ${cloudScanProgress.totalSongsFound} 首)",
                      fontSize = 13.sp,
                      fontWeight = FontWeight.Bold,
                      color = CarCyan
                    )
                    Text(
                      text = cloudScanProgress.message,
                      fontSize = 11.sp,
                      color = CarTextSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              } else if (cloudScanProgress.message.isNotBlank()) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(CarGreen.copy(alpha = 0.12f))
                    .border(1.dp, CarGreen.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("cloud_sync_summary_banner"),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                  ) {
                    Icon(
                      imageVector = Icons.Default.Check,
                      contentDescription = null,
                      tint = CarGreen,
                      modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = cloudScanProgress.message,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Medium,
                      color = CarGreen,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }

              // Offline Cache Filter & Quota Controls Row
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (onlyOfflineCached) CarGreen.copy(alpha = 0.22f) else CarSurfaceVariant)
                    .border(
                      width = 1.dp,
                      color = if (onlyOfflineCached) CarGreen else CarBorder,
                      shape = RoundedCornerShape(8.dp)
                    )
                    .clickable { onlyOfflineCached = !onlyOfflineCached }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("filter_offline_cached_chip")
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                      imageVector = Icons.Default.CloudDone,
                      contentDescription = null,
                      tint = if (onlyOfflineCached) CarGreen else CarTextSecondary,
                      modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                      text = "仅看已缓存离线可播 ($offlineCachedCount)",
                      fontSize = 11.sp,
                      fontWeight = if (onlyOfflineCached) FontWeight.Bold else FontWeight.Medium,
                      color = if (onlyOfflineCached) CarGreen else CarTextSecondary
                    )
                  }
                }

                val limitLabel = if (maxCacheSizeMb >= 1024) "${maxCacheSizeMb / 1024}GB" else "${maxCacheSizeMb}MB"
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(CarAmber.copy(alpha = 0.14f))
                    .border(1.dp, CarAmber.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .clickable { showCacheConfigDialog = true }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("open_cloud_cache_config_btn")
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                      imageVector = Icons.Default.Storage,
                      contentDescription = null,
                      tint = CarAmber,
                      modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                      text = "本地缓存: ${cacheSizeMb}MB / $limitLabel • 配置上限",
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = CarAmber
                    )
                  }
                }
              }

              // Search & Stats Bar
              if (isCompactPhone) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  CloudSearchBar(
                    query = cloudSearchQuery,
                    onQueryChange = { cloudSearchQuery = it },
                    placeholder = "搜索云端歌曲、歌手、专辑...",
                    modifier = Modifier.fillMaxWidth()
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(
                      text = "共 ${filteredCloudList.size} 首无损曲目 • 自动匹配封面与歌词",
                      fontSize = 12.sp,
                      color = CarTextSecondary
                    )
                    if (filteredCloudList.isNotEmpty()) {
                      PlayAllChip(
                        onClick = {
                          onPlayRemoteMedia(filteredCloudList.first())
                          onClose()
                        }
                      )
                    }
                  }
                }
              } else {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    Text(
                      text = "已发现 ${filteredCloudList.size} 首云端曲目 (自动关联封面与歌词)",
                      fontSize = 12.sp,
                      color = CarTextSecondary,
                      fontWeight = FontWeight.Medium
                    )
                    if (filteredCloudList.isNotEmpty()) {
                      PlayAllChip(
                        onClick = {
                          onPlayRemoteMedia(filteredCloudList.first())
                          onClose()
                        }
                      )
                    }
                  }

                  CloudSearchBar(
                    query = cloudSearchQuery,
                    onQueryChange = { cloudSearchQuery = it },
                    placeholder = "搜索云端歌曲、歌手...",
                    modifier = Modifier.width(260.dp)
                  )
                }
              }

              if (cloudMediaList.isEmpty() && !cloudScanProgress.isScanning) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CarSurface)
                    .border(1.dp, CarBorder, RoundedCornerShape(14.dp))
                    .padding(24.dp),
                  contentAlignment = Alignment.Center
                ) {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                  ) {
                    Icon(
                      imageVector = Icons.Default.Album,
                      contentDescription = null,
                      tint = CarCyan,
                      modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                      text = "尚未同步私有云音乐库",
                      fontSize = 16.sp,
                      fontWeight = FontWeight.Bold,
                      color = CarTextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                      text = "无需在繁杂的歌手、专辑文件夹中逐层翻找。\n系统将自动深度扫描全盘目录，为您整理出带封面与歌词的纯粹曲库。",
                      fontSize = 12.sp,
                      color = CarTextSecondary,
                      textAlign = TextAlign.Center,
                      lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                      verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                      Button(
                        onClick = { onSyncCloudLibrary(true) },
                        colors = ButtonDefaults.buttonColors(
                          containerColor = CarCyan,
                          contentColor = Color(0xFF04141B)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                      ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("一键递归同步私有云音乐库", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF04141B))
                      }

                      if (servers.isEmpty()) {
                        Button(
                          onClick = {
                            onClose()
                            onOpenConfigScreen()
                          },
                          colors = ButtonDefaults.buttonColors(
                            containerColor = CarAmber,
                            contentColor = Color(0xFF140D04)
                          ),
                          shape = RoundedCornerShape(10.dp),
                          modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                          Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                          Spacer(modifier = Modifier.width(6.dp))
                          Text("先去配置与测速", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF140D04))
                        }
                      }
                    }
                  }
                }
              } else if (filteredCloudList.isEmpty()) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CarSurface)
                    .border(1.dp, CarBorder, RoundedCornerShape(14.dp)),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = "没有找到匹配 \"$cloudSearchQuery\" 的云端歌曲",
                    fontSize = 13.sp,
                    color = CarTextMuted
                  )
                }
              } else {
                LazyColumn(
                  modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                  contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                  items(filteredCloudList, key = { it.id }) { item ->
                    val isCached = item.isOfflineCached || cachedTrackIds.contains(item.id)
                    val isDownloading = downloadingTrackId == item.id
                    CloudTrackCard(
                      item = item,
                      isOfflineCached = isCached,
                      isDownloading = isDownloading,
                      downloadProgressPercent = if (isDownloading) downloadProgressPercent else 0,
                      onDownloadClick = {
                        if (isCached) {
                          onRemoveTrackFromCache(item.id)
                          toastMessage = "已移除《${item.title}》的本地离线缓存"
                        } else {
                          onDownloadTrackForOffline(item)
                          toastMessage = "正在缓存《${item.title}》到本地离线空间..."
                        }
                      },
                      onClick = {
                        onPlayRemoteMedia(item)
                        onClose()
                      }
                    )
                  }
                }
              }
            }
          }

          2 -> {
            // Tab 2: Directory Tree Browser
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              if (directoryResult?.subDirectories?.isNotEmpty() == true && directoryResult.audioFiles.isEmpty()) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(CarAmber.copy(alpha = 0.14f))
                    .border(0.8.dp, CarAmber.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "检测到当前目录包含 ${directoryResult.subDirectories.size} 个子文件夹，建议使用【云端音乐馆】自动全盘整理。",
                    fontSize = 11.sp,
                    color = CarAmber,
                    modifier = Modifier.weight(1f)
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Button(
                    onClick = {
                      activeTab = 1
                      onSyncCloudLibrary(true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CarAmber, contentColor = Color(0xFF1A1200)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                  ) {
                    Text("一键全盘同步", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1A1200))
                  }
                }
              }

              AnimatedVisibility(visible = toastMessage != null) {
                toastMessage?.let { msg ->
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(8.dp))
                      .background(CarGreen.copy(alpha = 0.18f))
                      .border(1.dp, CarGreen, RoundedCornerShape(8.dp))
                      .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text(text = msg, fontSize = 12.sp, color = CarGreen, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { toastMessage = null }, modifier = Modifier.size(28.dp)) {
                      Icon(Icons.Default.Check, contentDescription = "OK", tint = CarGreen, modifier = Modifier.size(16.dp))
                    }
                  }
                }
              }

              // Path Breadcrumb Bar
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .background(CarSurface)
                  .border(1.dp, CarBorder, RoundedCornerShape(10.dp))
                  .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.weight(1f)
                ) {
                  if (currentPath != "/" && currentPath.isNotBlank()) {
                    IconButton(
                      onClick = onNavigateUp,
                      modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(CarCyan.copy(alpha = 0.2f))
                        .testTag("navigate_up_btn")
                    ) {
                      Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = "返回上级目录",
                        tint = CarCyan,
                        modifier = Modifier.size(20.dp)
                      )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                  }

                  Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = CarAmber,
                    modifier = Modifier.size(18.dp)
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = currentPath.ifEmpty { "/" },
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = CarCyan,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }

                IconButton(
                  onClick = onRefreshDirectory,
                  enabled = !isLoading,
                  modifier = Modifier
                    .size(48.dp)
                    .testTag("refresh_directory_btn")
                ) {
                  if (isLoading) {
                    CircularProgressIndicator(color = CarCyan, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                  } else {
                    Icon(
                      imageVector = Icons.Default.Refresh,
                      contentDescription = "刷新",
                      tint = CarTextSecondary,
                      modifier = Modifier.size(20.dp)
                    )
                  }
                }
              }

              // Filter Chips & Search Bar (responsive wrap)
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                RemoteMediaFilter.values().forEach { itemFilter ->
                  val selected = (filter == itemFilter)
                  val count = when (itemFilter) {
                    RemoteMediaFilter.ALL -> rawResources.size
                    RemoteMediaFilter.AUDIO -> directoryResult?.audioFiles?.size ?: 0
                    RemoteMediaFilter.VIDEO -> directoryResult?.videoFiles?.size ?: 0
                    RemoteMediaFilter.FOLDER -> directoryResult?.subDirectories?.size ?: 0
                  }
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(8.dp))
                      .background(if (selected) CarCyan.copy(alpha = 0.22f) else CarSurfaceVariant)
                      .border(
                        width = if (selected) 1.dp else 0.8.dp,
                        color = if (selected) CarCyan else CarBorder,
                        shape = RoundedCornerShape(8.dp)
                      )
                      .clickable { onSelectFilter(itemFilter) }
                      .padding(horizontal = 10.dp, vertical = 8.dp)
                      .testTag("filter_${itemFilter.name}")
                  ) {
                    Text(
                      text = "${itemFilter.label} ($count)",
                      fontSize = 11.sp,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                      color = if (selected) CarCyan else CarTextSecondary
                    )
                  }
                }

                CloudSearchBar(
                  query = searchQuery,
                  onQueryChange = { searchQuery = it },
                  placeholder = "过滤当前目录...",
                  modifier = Modifier
                    .width(if (isCompactPhone) 200.dp else 220.dp)
                    .testTag("remote_search_input")
                )
              }

              if (isLoading) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center
                ) {
                  CircularProgressIndicator(color = CarCyan, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("正在加载云端目录...", fontSize = 12.sp, color = CarCyan)
                }
              } else if (directoryResult != null && !directoryResult.isSuccess && !directoryResult.errorMessage.isNullOrBlank()) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CarAmber.copy(alpha = 0.15f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = directoryResult.errorMessage,
                    fontSize = 11.sp,
                    color = CarAmber
                  )
                }
              }

              if (displayedResources.isEmpty()) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CarSurface)
                    .border(1.dp, CarBorder, RoundedCornerShape(14.dp)),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = if (isLoading) "正在解析远程媒体..." else "此目录下未找到符合条件的媒体文件",
                    fontSize = 13.sp,
                    color = CarTextMuted
                  )
                }
              } else {
                LazyColumn(
                  modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                  contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                  items(displayedResources) { res ->
                    RemoteResourceCard(
                      resource = res,
                      onClick = {
                        if (res.isDirectory) {
                          onNavigateToFolder(res)
                        } else if (res.isAudio || res.isVideo) {
                          val activeCfg = savedConfigs.firstOrNull { it.isDefault } ?: savedConfigs.firstOrNull()
                          val activeServer = servers.firstOrNull { it.id == activeCfg?.id }
                            ?: servers.firstOrNull { it.isConnected }
                            ?: servers.firstOrNull()
                          val serverUrl = activeCfg?.url ?: activeServer?.url ?: ""
                          val serverName = activeCfg?.name ?: activeServer?.name ?: "私有云"
                          val siblings = directoryResult?.resources ?: emptyList()
                          val media = WebDavEngine.toMediaItem(res, serverUrl, serverName, siblings)
                          onPlayRemoteMedia(media)
                          onClose()
                        }
                      }
                    )
                  }
                }
              }
            }
          }

          else -> {
            // Tab 0: Server Mount Manager
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = if (servers.isEmpty()) "暂无已挂载的私有云服务器" else "已添加的私有云服务 (${servers.size})",
                  fontSize = 13.sp,
                  color = CarTextSecondary,
                  fontWeight = FontWeight.Medium
                )
                if (servers.isNotEmpty()) {
                  TextButton(
                    onClick = { showClearAllConfirmDialog = true },
                    modifier = Modifier.testTag("clear_all_servers_btn")
                  ) {
                    Text("清空所有", fontSize = 12.sp, color = CarRed)
                  }
                }
              }

              if (servers.isEmpty()) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CarSurface)
                    .border(1.dp, CarBorder, RoundedCornerShape(14.dp))
                    .padding(24.dp),
                  contentAlignment = Alignment.Center
                ) {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                  ) {
                    Icon(
                      imageVector = Icons.Default.Cloud,
                      contentDescription = null,
                      tint = CarTextMuted,
                      modifier = Modifier.size(46.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                      text = "当前未挂载任何私有云存储",
                      fontSize = 15.sp,
                      fontWeight = FontWeight.Bold,
                      color = CarTextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                      text = "添加家中的群晖 NAS、Alist 或坚果云网盘，即可在车内畅听无损母带音乐。",
                      fontSize = 12.sp,
                      color = CarTextSecondary,
                      textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                      verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                      Button(
                        onClick = {
                          editingServer = null
                          showAddDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CarCyan, contentColor = Color(0xFF04141B)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                      ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("快速添加私有云", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF04141B))
                      }

                      Button(
                        onClick = {
                          onClose()
                          onOpenConfigScreen()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CarAmber, contentColor = Color(0xFF140D04)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                      ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("进入详细配置与测速", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF140D04))
                      }
                    }
                  }
                }
              } else {
                LazyColumn(
                  modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                  contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                  items(servers, key = { it.id }) { server ->
                    WebDavServerCard(
                      server = server,
                      onEdit = {
                        editingServer = server
                        showAddDialog = true
                      },
                      onToggle = { onToggleServer(server.id) },
                      onDelete = { pendingDeleteServer = server }
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showAddDialog) {
    val existingCfg = editingServer?.let { srv -> savedConfigs.find { it.id == srv.id } }
    AddWebDavDialog(
      isEditing = editingServer != null,
      initialName = existingCfg?.name ?: editingServer?.name ?: "",
      initialUrl = existingCfg?.url ?: editingServer?.url ?: "",
      initialUser = existingCfg?.username ?: editingServer?.username ?: "",
      initialPassword = existingCfg?.password ?: "",
      onConfirm = { name, url, user, pass ->
        val targetServer = editingServer
        if (targetServer != null) {
          onUpdateServer(targetServer.id, name, url, user, pass)
        } else {
          onAddServer(name, url, user, pass)
        }
        editingServer = null
        showAddDialog = false
      },
      onDismiss = {
        editingServer = null
        showAddDialog = false
      }
    )
  }

  pendingDeleteServer?.let { target ->
    CarDialogContainer(
      onDismissRequest = { pendingDeleteServer = null },
      maxWidth = 440.dp,
      modifier = Modifier.testTag("confirm_delete_server_dialog"),
      title = {
        Text(
          text = "确认删除私有云服务？",
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
      },
      actions = {
        TextButton(
          onClick = { pendingDeleteServer = null },
          modifier = Modifier
            .heightIn(min = 44.dp)
            .testTag("cancel_delete_server_btn")
        ) {
          Text("取消", color = CarTextSecondary, fontWeight = FontWeight.Medium)
        }
        Button(
          onClick = {
            val id = target.id
            pendingDeleteServer = null
            onDeleteServer(id)
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = CarRed,
            contentColor = Color.White
          ),
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier
            .heightIn(min = 44.dp)
            .testTag("confirm_delete_server_btn")
        ) {
          Text("确认删除", fontWeight = FontWeight.Bold, color = Color.White)
        }
      }
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "确定要删除「${target.name}」吗？",
          fontSize = 14.sp,
          fontWeight = FontWeight.Medium,
          color = CarTextPrimary
        )
        Text(
          text = "服务器地址：${target.url}\n删除后将移除该私有云挂载配置，此操作不可撤销。",
          fontSize = 12.sp,
          color = CarTextSecondary,
          lineHeight = 18.sp
        )
      }
    }
  }

  if (showClearAllConfirmDialog) {
    CarDialogContainer(
      onDismissRequest = { showClearAllConfirmDialog = false },
      maxWidth = 440.dp,
      modifier = Modifier.testTag("confirm_clear_all_servers_dialog"),
      title = {
        Text(
          text = "确认清空所有私有云服务？",
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
      },
      actions = {
        TextButton(
          onClick = { showClearAllConfirmDialog = false },
          modifier = Modifier
            .heightIn(min = 44.dp)
            .testTag("cancel_clear_all_servers_btn")
        ) {
          Text("取消", color = CarTextSecondary, fontWeight = FontWeight.Medium)
        }
        Button(
          onClick = {
            showClearAllConfirmDialog = false
            onClearAllServers()
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = CarRed,
            contentColor = Color.White
          ),
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier
            .heightIn(min = 44.dp)
            .testTag("confirm_clear_all_servers_btn")
        ) {
          Text("确认清空", fontWeight = FontWeight.Bold, color = Color.White)
        }
      }
    ) {
      Text(
        text = "清空后将移除所有已保存的 WebDAV 服务器配置及已同步的云端曲目列表，此操作不可恢复，确定继续吗？",
        fontSize = 13.sp,
        color = CarTextSecondary,
        lineHeight = 19.sp
      )
    }
  }

  if (showCacheConfigDialog) {
    var confirmClearCache by remember { mutableStateOf(false) }

    CarDialogContainer(
      onDismissRequest = {
        confirmClearCache = false
        showCacheConfigDialog = false
      },
      maxWidth = 500.dp,
      modifier = Modifier.testTag("cloud_cache_config_dialog"),
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.Storage,
            contentDescription = null,
            tint = CarAmber,
            modifier = Modifier.size(22.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "WebDAV 离线缓存策略与容量设置",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = CarTextPrimary
          )
        }
      },
      actions = {
        if (confirmClearCache) {
          TextButton(
            onClick = { confirmClearCache = false },
            modifier = Modifier
              .heightIn(min = 44.dp)
              .testTag("cancel_cloud_clear_cache_btn")
          ) {
            Text("取消清空", color = CarTextSecondary, fontWeight = FontWeight.Medium)
          }
          Button(
            onClick = {
              confirmClearCache = false
              onClearAudioCache()
              showCacheConfigDialog = false
              toastMessage = "已清空全部本地离线音频与歌词缓存"
            },
            colors = ButtonDefaults.buttonColors(
              containerColor = CarRed,
              contentColor = Color.White
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
              .heightIn(min = 44.dp)
              .testTag("confirm_cloud_clear_cache_btn")
          ) {
            Text("确认清空缓存", fontWeight = FontWeight.Bold, color = Color.White)
          }
        } else {
          TextButton(
            onClick = { confirmClearCache = true },
            modifier = Modifier
              .heightIn(min = 44.dp)
              .testTag("cloud_clear_cache_btn")
          ) {
            Text("清空本地缓存", color = CarRed, fontWeight = FontWeight.Bold)
          }
          Button(
            onClick = { showCacheConfigDialog = false },
            colors = ButtonDefaults.buttonColors(
              containerColor = CarCyan,
              contentColor = Color(0xFF04141B)
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
              .heightIn(min = 44.dp)
              .testTag("close_cloud_cache_config_btn")
          ) {
            Text("完成设置", fontWeight = FontWeight.Bold, color = Color(0xFF04141B))
          }
        }
      }
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CarSurfaceVariant)
            .border(1.dp, CarBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "边播边存整首曲目 (弱网/隧道防断流)",
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = CarTextPrimary
            )
            Text(
              text = "播放云端歌曲时自动将整首音频与歌词缓存在本机，无网或地库可直接播放",
              fontSize = 11.sp,
              color = CarTextSecondary
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Switch(
            checked = autoCacheWhilePlaying,
            onCheckedChange = { onToggleAutoCacheWhilePlaying() },
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color(0xFF04141B),
              checkedTrackColor = CarGreen,
              uncheckedThumbColor = CarTextSecondary,
              uncheckedTrackColor = CarBg
            ),
            modifier = Modifier.testTag("cloud_auto_cache_toggle")
          )
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CarSurfaceVariant)
            .border(1.dp, CarBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          val formattedMax = if (maxCacheSizeMb >= 1024) "${maxCacheSizeMb / 1024} GB" else "$maxCacheSizeMb MB"
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "选择本地缓存空间上限",
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = CarTextPrimary
            )
            Text(
              text = "已用 $cacheSizeMb MB / $formattedMax ($offlineCachedCount 首)",
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = CarCyan
            )
          }

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            CarGaplessPreloadEngine.CACHE_SIZE_PRESETS_MB.forEach { presetMb ->
              val selected = (maxCacheSizeMb == presetMb)
              val label = if (presetMb >= 1024) "${presetMb / 1024} GB" else "$presetMb MB"
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (selected) CarCyan else CarBg)
                  .border(
                    width = 1.dp,
                    color = if (selected) CarCyan else CarBorder,
                    shape = RoundedCornerShape(8.dp)
                  )
                  .clickable { onSelectMaxCacheSizeMb(presetMb) }
                  .padding(horizontal = 12.dp, vertical = 7.dp)
                  .testTag("cloud_cache_size_option_${presetMb}")
              ) {
                Text(
                  text = label,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (selected) Color(0xFF04141B) else CarTextSecondary
                )
              }
            }
          }

          Text(
            text = "当缓存占用超过设定上限时，系统将按 LRU (最近最少播放) 策略自动清理最早缓存的音频文件。",
            fontSize = 10.sp,
            color = CarTextMuted,
            lineHeight = 15.sp
          )
        }
      }
    }
  }
}

@Composable
private fun PrivateCloudTitleRow(onClose: () -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    IconButton(
      onClick = onClose,
      modifier = Modifier
        .size(44.dp)
        .clip(CircleShape)
        .background(CarSurfaceVariant)
        .testTag("private_cloud_back_btn")
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
        contentDescription = "返回播放器",
        tint = CarCyan,
        modifier = Modifier.size(22.dp)
      )
    }

    Spacer(modifier = Modifier.width(12.dp))

    Column {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Default.Cloud,
          contentDescription = null,
          tint = CarCyan,
          modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "私有云音乐中心",
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
      }
      Text(
        text = "自动识别歌手专辑、内置封面与同步歌词",
        fontSize = 11.sp,
        color = CarTextSecondary
      )
    }
  }
}

@Composable
private fun HeaderActionButtons(
  activeTab: Int,
  cloudScanProgress: CloudScanProgress,
  displayedResources: List<WebDavResource>,
  onOpenConfigScreen: () -> Unit,
  onOpenAddDialog: () -> Unit,
  onSyncCloudLibrary: () -> Unit,
  onAddAll: () -> Unit
) {
  Button(
    onClick = onOpenConfigScreen,
    colors = ButtonDefaults.buttonColors(
      containerColor = CarAmber,
      contentColor = Color(0xFF140D04)
    ),
    shape = RoundedCornerShape(10.dp),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    modifier = Modifier
      .heightIn(min = 42.dp)
      .testTag("open_webdav_config_screen_btn")
  ) {
    Icon(imageVector = Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
    Spacer(modifier = Modifier.width(6.dp))
    Text("配置与测速", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF140D04))
  }

  when (activeTab) {
    0 -> {
      Button(
        onClick = onOpenAddDialog,
        colors = ButtonDefaults.buttonColors(
          containerColor = CarCyan,
          contentColor = Color(0xFF04141B)
        ),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        modifier = Modifier
          .heightIn(min = 42.dp)
          .testTag("open_add_server_dialog_btn")
      ) {
        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("快速添加", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF04141B))
      }
    }

    1 -> {
      Button(
        onClick = onSyncCloudLibrary,
        enabled = !cloudScanProgress.isScanning,
        colors = ButtonDefaults.buttonColors(
          containerColor = CarCyan,
          contentColor = Color(0xFF04141B)
        ),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        modifier = Modifier
          .heightIn(min = 42.dp)
          .testTag("sync_cloud_library_btn")
      ) {
        if (cloudScanProgress.isScanning) {
          CircularProgressIndicator(color = Color(0xFF04141B), strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("正在同步...", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF04141B))
        } else {
          Icon(imageVector = Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("同步全盘曲库", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF04141B))
        }
      }
    }

    else -> {
      val hasPlayable = displayedResources.any { it.isAudio || it.isVideo }
      Button(
        onClick = onAddAll,
        enabled = hasPlayable,
        colors = ButtonDefaults.buttonColors(
          containerColor = CarCyan,
          contentColor = Color(0xFF04141B)
        ),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        modifier = Modifier
          .heightIn(min = 42.dp)
          .testTag("add_all_remote_btn")
      ) {
        Icon(imageVector = Icons.Default.PlaylistAdd, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("批量入队", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF04141B))
      }
    }
  }
}

@Composable
private fun CloudSegmentTab(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .heightIn(min = 40.dp)
      .clip(RoundedCornerShape(9.dp))
      .background(if (selected) CarCyan else Color.Transparent)
      .clickable { onClick() }
      .padding(horizontal = 8.dp, vertical = 8.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = label,
      fontSize = 12.sp,
      fontWeight = FontWeight.Bold,
      color = if (selected) Color(0xFF04141B) else CarTextSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun CloudSearchBar(
  query: String,
  onQueryChange: (String) -> Unit,
  placeholder: String,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .heightIn(min = 42.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(CarSurfaceVariant)
      .border(1.dp, CarBorder, RoundedCornerShape(10.dp))
      .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(
      imageVector = Icons.Default.Search,
      contentDescription = null,
      tint = CarTextMuted,
      modifier = Modifier.size(16.dp)
    )
    Spacer(modifier = Modifier.width(8.dp))
    Box(
      modifier = Modifier.weight(1f),
      contentAlignment = Alignment.CenterStart
    ) {
      if (query.isEmpty()) {
        Text(
          text = placeholder,
          fontSize = 12.sp,
          color = CarTextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = TextStyle(
          color = CarTextPrimary,
          fontSize = 13.sp,
          fontWeight = FontWeight.Normal
        ),
        cursorBrush = SolidColor(CarCyan),
        modifier = Modifier.fillMaxWidth()
      )
    }
    if (query.isNotEmpty()) {
      Spacer(modifier = Modifier.width(6.dp))
      Icon(
        imageVector = Icons.Default.Close,
        contentDescription = "清除搜索",
        tint = CarTextSecondary,
        modifier = Modifier
          .size(18.dp)
          .clickable { onQueryChange("") }
      )
    }
  }
}

@Composable
private fun PlayAllChip(onClick: () -> Unit) {
  Row(
    modifier = Modifier
      .clip(RoundedCornerShape(8.dp))
      .background(CarCyan.copy(alpha = 0.16f))
      .border(0.8.dp, CarCyan.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
      .clickable { onClick() }
      .padding(horizontal = 10.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = CarCyan, modifier = Modifier.size(14.dp))
    Spacer(modifier = Modifier.width(4.dp))
    Text("立即播放", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CarCyan)
  }
}

@Composable
private fun CloudTrackCard(
  item: MediaItem,
  isOfflineCached: Boolean = false,
  isDownloading: Boolean = false,
  downloadProgressPercent: Int = 0,
  onDownloadClick: () -> Unit = {},
  onClick: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(CarSurface)
      .border(0.8.dp, CarBorder, RoundedCornerShape(10.dp))
      .clickable { onClick() }
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f)
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(Color(item.gradientStart)),
        contentAlignment = Alignment.Center
      ) {
        Icon(Icons.Default.MusicNote, contentDescription = null, tint = CarCyan, modifier = Modifier.size(20.dp))
        val coverModel = com.example.ui.components.resolveCoilCoverModel(item.coverUrl)
        if (coverModel != null) {
          AsyncImage(
            model = coverModel,
            contentDescription = "封面",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )
        }
      }

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.title,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "${item.artist} • ${item.album}",
          fontSize = 11.sp,
          color = CarTextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    Spacer(modifier = Modifier.width(10.dp))

    Row(verticalAlignment = Alignment.CenterVertically) {
      if (isOfflineCached) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(CarGreen.copy(alpha = 0.18f))
            .border(0.8.dp, CarGreen.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .clickable { onDownloadClick() }
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag("offline_cached_badge_${item.id}")
        ) {
          Text("已缓存", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CarGreen)
        }
        Spacer(modifier = Modifier.width(6.dp))
      } else if (isDownloading) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(CarCyan.copy(alpha = 0.18f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Text("${downloadProgressPercent}%", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CarCyan)
        }
        Spacer(modifier = Modifier.width(6.dp))
      } else {
        IconButton(
          onClick = onDownloadClick,
          modifier = Modifier
            .size(30.dp)
            .testTag("download_cache_btn_${item.id}")
        ) {
          Icon(
            imageVector = Icons.Default.CloudDownload,
            contentDescription = "离线缓存到本地",
            tint = CarTextSecondary,
            modifier = Modifier.size(16.dp)
          )
        }
        Spacer(modifier = Modifier.width(4.dp))
      }

      if (item.lyrics.isNotEmpty() || !item.lrcUrl.isNullOrBlank()) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(CarAmber.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Text("词", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CarAmber)
        }
        Spacer(modifier = Modifier.width(6.dp))
      }
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(4.dp))
          .background(CarCyan.copy(alpha = 0.18f))
          .padding(horizontal = 6.dp, vertical = 2.dp)
      ) {
        Text(item.format, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CarCyan)
      }
      Spacer(modifier = Modifier.width(10.dp))
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .background(CarCyan.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(Icons.Default.PlayArrow, contentDescription = "播放", tint = CarCyan, modifier = Modifier.size(18.dp))
      }
    }
  }
}

@Composable
private fun RemoteResourceCard(
  resource: WebDavResource,
  onClick: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(CarSurface)
      .border(0.8.dp, CarBorder, RoundedCornerShape(10.dp))
      .clickable { onClick() }
      .padding(horizontal = 12.dp, vertical = 10.dp)
      .testTag("remote_res_${resource.name}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f)
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(
            when {
              resource.isDirectory -> CarAmber.copy(alpha = 0.15f)
              resource.isVideo -> CarRed.copy(alpha = 0.15f)
              else -> CarCyan.copy(alpha = 0.15f)
            }
          ),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = when {
            resource.isDirectory -> Icons.Default.Folder
            resource.isVideo -> Icons.Default.Movie
            else -> Icons.Default.MusicNote
          },
          contentDescription = null,
          tint = when {
            resource.isDirectory -> CarAmber
            resource.isVideo -> CarRed
            else -> CarCyan
          },
          modifier = Modifier.size(20.dp)
        )
      }

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = resource.name,
          fontSize = 14.sp,
          fontWeight = FontWeight.Medium,
          color = CarTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(3.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(4.dp))
              .background(
                when {
                  resource.isDirectory -> CarAmber.copy(alpha = 0.2f)
                  resource.isVideo -> CarRed.copy(alpha = 0.2f)
                  else -> CarCyan.copy(alpha = 0.2f)
                }
              )
              .padding(horizontal = 5.dp, vertical = 1.dp)
          ) {
            Text(
              text = resource.formatBadge(),
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = when {
                resource.isDirectory -> CarAmber
                resource.isVideo -> CarRed
                else -> CarCyan
              }
            )
          }

          Text(
            text = if (resource.isDirectory) "子目录 • 点击进入" else "${resource.formattedSize()} • 云端直连流播",
            fontSize = 11.sp,
            color = CarTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }

    Spacer(modifier = Modifier.width(8.dp))

    if (resource.isAudio || resource.isVideo) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .background(CarCyan.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.PlayArrow,
          contentDescription = "播放",
          tint = CarCyan,
          modifier = Modifier.size(18.dp)
        )
      }
    } else {
      Text(
        text = "进入 >",
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = CarAmber
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WebDavServerCard(
  server: WebDavServer,
  onEdit: () -> Unit = {},
  onToggle: () -> Unit,
  onDelete: () -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(CarSurface)
      .border(1.dp, if (server.isConnected) CarCyan.copy(alpha = 0.5f) else CarBorder, RoundedCornerShape(10.dp))
      .clickable { onEdit() }
      .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)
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
        Text(
          text = server.name,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(
              when {
                server.isConnected && server.latencyMs > 0 -> Color(0xFF0F2D20)
                server.latencyMs == -1 -> Color(0xFF261D10)
                else -> Color(0xFF331414)
              }
            )
            .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Text(
            text = when {
              server.isConnected && server.latencyMs > 0 -> "已挂载 (${server.latencyMs}ms)"
              server.latencyMs == -1 -> "未测速"
              server.isConnected -> "已连通"
              else -> "未连接"
            },
            fontSize = 10.sp,
            color = when {
              server.isConnected && server.latencyMs > 0 -> CarGreen
              server.latencyMs == -1 -> CarAmber
              else -> CarRed
            },
            fontWeight = FontWeight.Bold
          )
        }
      }

      IconButton(
        onClick = onDelete,
        modifier = Modifier
          .size(36.dp)
          .testTag("delete_server_${server.id}")
      ) {
        Icon(
          imageVector = Icons.Default.Delete,
          contentDescription = "删除该服务器",
          tint = CarRed.copy(alpha = 0.85f),
          modifier = Modifier.size(18.dp)
        )
      }
    }

    Text(
      text = server.url,
      fontSize = 12.sp,
      fontFamily = FontFamily.Monospace,
      color = CarTextSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )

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
          imageVector = Icons.Default.Speed,
          contentDescription = null,
          tint = CarAmber,
          modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = if (server.latencyMs > 0) "往返延迟 ${server.latencyMs}ms • 缓冲 ${server.prefetchBufferSeconds}秒"
          else "账号: ${server.username.ifBlank { "公开访问" }} • 缓冲 ${server.prefetchBufferSeconds}秒",
          fontSize = 11.sp,
          color = CarTextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Spacer(modifier = Modifier.width(8.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(CarAmber.copy(alpha = 0.16f))
            .border(1.dp, CarAmber.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .clickable { onEdit() }
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("edit_server_${server.id}")
        ) {
          Text(
            text = "编辑",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = CarAmber
          )
        }

        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (server.isConnected) CarGreen.copy(alpha = 0.2f) else CarCyan.copy(alpha = 0.2f))
            .border(1.dp, if (server.isConnected) CarGreen else CarCyan, RoundedCornerShape(8.dp))
            .clickable { onToggle() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag("toggle_server_${server.id}")
        ) {
          Text(
            text = if (server.isConnected) "重新测速" else "测试挂载",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (server.isConnected) CarGreen else CarCyan
          )
        }
      }
    }
  }
}

@Composable
private fun AddWebDavDialog(
  isEditing: Boolean = false,
  initialName: String = "",
  initialUrl: String = "",
  initialUser: String = "",
  initialPassword: String = "",
  onConfirm: (String, String, String, String) -> Unit,
  onDismiss: () -> Unit
) {
  var name by remember(initialName) { mutableStateOf(initialName) }
  var url by remember(initialUrl) { mutableStateOf(initialUrl) }
  var user by remember(initialUser) { mutableStateOf(initialUser) }
  var pass by remember(initialPassword) { mutableStateOf(initialPassword) }

  val fieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = CarTextPrimary,
    unfocusedTextColor = CarTextPrimary,
    focusedLabelColor = CarCyan,
    unfocusedLabelColor = CarTextSecondary,
    focusedPlaceholderColor = CarTextMuted,
    unfocusedPlaceholderColor = CarTextMuted,
    focusedBorderColor = CarCyan,
    unfocusedBorderColor = CarBorder,
    focusedContainerColor = CarSurfaceVariant,
    unfocusedContainerColor = CarSurfaceVariant,
    cursorColor = CarCyan
  )

  CarDialogContainer(
    onDismissRequest = onDismiss,
    maxWidth = 500.dp,
    title = {
      Text(
        text = if (isEditing) "编辑私有云存储" else "添加私有云存储",
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = CarTextPrimary
      )
    },
    actions = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp)
      ) {
        Text("取消", color = CarTextSecondary)
      }
      Button(
        onClick = { onConfirm(name, url, user, pass) },
        enabled = url.isNotBlank(),
        colors = ButtonDefaults.buttonColors(
          containerColor = CarCyan,
          contentColor = Color(0xFF04141B)
        ),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("submit_add_webdav_btn")
      ) {
        Text(if (isEditing) "保存修改" else "连接并挂载", fontWeight = FontWeight.Bold, color = Color(0xFF04141B))
      }
    }
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("名称标识") },
        placeholder = { Text("例如：我的群晖NAS / Alist音乐盘") },
        singleLine = true,
        textStyle = TextStyle(color = CarTextPrimary, fontSize = 14.sp),
        colors = fieldColors,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("webdav_name_input")
      )

      OutlinedTextField(
        value = url,
        onValueChange = { url = it },
        label = { Text("服务器地址 (URL)") },
        placeholder = { Text("例如：http://192.168.1.100:5006/music") },
        singleLine = true,
        textStyle = TextStyle(color = CarTextPrimary, fontSize = 14.sp),
        colors = fieldColors,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("webdav_url_input")
      )

      OutlinedTextField(
        value = user,
        onValueChange = { user = it },
        label = { Text("账号 / 用户名") },
        placeholder = { Text("公开网盘可留空") },
        singleLine = true,
        textStyle = TextStyle(color = CarTextPrimary, fontSize = 14.sp),
        colors = fieldColors,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("webdav_user_input")
      )

      OutlinedTextField(
        value = pass,
        onValueChange = { pass = it },
        label = { Text("访问密码") },
        placeholder = { Text("无密码请留空") },
        singleLine = true,
        textStyle = TextStyle(color = CarTextPrimary, fontSize = 14.sp),
        colors = fieldColors,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("webdav_password_input")
      )
    }
  }
}
