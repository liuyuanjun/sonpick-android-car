package com.liuyuanjun.sonpick.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryMusic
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
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.liuyuanjun.sonpick.engine.CarGaplessPreloadEngine
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import java.util.Locale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.MediaItem
import com.liuyuanjun.sonpick.model.MediaSource
import com.liuyuanjun.sonpick.model.WebDavConfig
import com.liuyuanjun.sonpick.model.WebDavServer
import com.liuyuanjun.sonpick.scanner.CloudScanProgress
import com.liuyuanjun.sonpick.ui.components.CarAutoDismissToast
import com.liuyuanjun.sonpick.ui.components.CarHeaderActionButton
import com.liuyuanjun.sonpick.ui.components.CarSubScreenHeader
import com.liuyuanjun.sonpick.ui.dialogs.CarDialogContainer
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBg
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarCyan
import com.liuyuanjun.sonpick.ui.theme.CarGreen
import com.liuyuanjun.sonpick.ui.theme.CarRed
import com.liuyuanjun.sonpick.ui.theme.CarSurface
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.CarUiTokens
import com.liuyuanjun.sonpick.ui.theme.LocalCarTheme
import com.liuyuanjun.sonpick.ui.theme.LocalIsLitePerformanceMode
import com.liuyuanjun.sonpick.util.CarStrings
import com.liuyuanjun.sonpick.viewmodel.RemoteMediaFilter
import com.liuyuanjun.sonpick.webdav.WebDavDirectoryResult
import com.liuyuanjun.sonpick.webdav.WebDavEngine
import com.liuyuanjun.sonpick.webdav.WebDavResource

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
  onPlayCloudTrackList: ((List<MediaItem>, MediaItem?, String) -> Unit)? = null,
  currentPath: String = "/",
  directoryResult: WebDavDirectoryResult? = null,
  isLoading: Boolean = false,
  filter: RemoteMediaFilter = RemoteMediaFilter.ALL,
  cloudMediaList: List<MediaItem> = emptyList(),
  cloudScanProgress: CloudScanProgress = CloudScanProgress(),
  announcedCloudSyncEventId: Long = 0L,
  onCloudSyncToastConsumed: (Long) -> Unit = {},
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
  onRequestTrackCover: (MediaItem) -> Unit = {},
  onClose: () -> Unit,
  embeddedInStage: Boolean = false,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onClose)

  var activeTab by remember { mutableStateOf(1) } // 1: 云端音乐馆, 2: 目录浏览, 0: 服务管理
  var showAddDialog by remember { mutableStateOf(false) }
  var editingServer by remember { mutableStateOf<WebDavServer?>(null) }
  var pendingDeleteServer by remember { mutableStateOf<WebDavServer?>(null) }
  var showClearAllConfirmDialog by remember { mutableStateOf(false) }
  var showCacheConfigDialog by remember { mutableStateOf(false) }
  var onlyOfflineCached by remember { mutableStateOf(false) }
  var showCloudFilterMenu by remember { mutableStateOf(false) }
  var showDirFilterMenu by remember { mutableStateOf(false) }
  var showServerSwitcherMenu by remember { mutableStateOf(false) }
  var cloudSearchQuery by remember { mutableStateOf("") }
  var searchQuery by remember { mutableStateOf("") }
  var isCloudSearchExpanded by remember { mutableStateOf(false) }
  var isDirSearchExpanded by remember { mutableStateOf(false) }
  var isChromeCollapsed by remember { mutableStateOf(false) }
  var toastMessage by remember { mutableStateOf<String?>(null) }

  val cloudListState = rememberLazyListState()
  val dirListState = rememberLazyListState()

  val themePrimary = LocalCarTheme.current.primary

  // Scroll-aware auto-collapse: smoothly hide top controls while scrolling down, restore immediately on scroll up or top
  LaunchedEffect(activeTab) {
    isChromeCollapsed = false
    val activeListState = when (activeTab) {
      1 -> cloudListState
      2 -> dirListState
      else -> null
    } ?: return@LaunchedEffect

    var prevIndex = activeListState.firstVisibleItemIndex
    var prevOffset = activeListState.firstVisibleItemScrollOffset
    snapshotFlow { activeListState.firstVisibleItemIndex to activeListState.firstVisibleItemScrollOffset }
      .collect { (index, offset) ->
        if (index == 0 && offset < 24) {
          isChromeCollapsed = false
        } else if (index > prevIndex || (index == prevIndex && offset - prevOffset > 18)) {
          if (index > 0 || offset > 48) {
            isChromeCollapsed = true
          }
        } else if (index < prevIndex || (index == prevIndex && prevOffset - offset > 12)) {
          isChromeCollapsed = false
        }
        prevIndex = index
        prevOffset = offset
      }
  }

  val isEffectiveChromeCollapsed = isChromeCollapsed &&
    !isCloudSearchExpanded &&
    cloudSearchQuery.isBlank() &&
    !isDirSearchExpanded &&
    searchQuery.isBlank() &&
    !cloudScanProgress.isScanning &&
    activeTab != 0

  // Show sync completion ONCE per genuine scan event (persisted via ViewModel event ID so re-entering never replays old toasts)
  LaunchedEffect(cloudScanProgress.isScanning, cloudScanProgress.completionEventId, announcedCloudSyncEventId) {
    val eventId = cloudScanProgress.completionEventId
    val msg = cloudScanProgress.message
    if (!cloudScanProgress.isScanning &&
      eventId > 0L &&
      eventId != announcedCloudSyncEventId &&
      msg.isNotBlank()
    ) {
      onCloudSyncToastConsumed(eventId)
      toastMessage = msg
    }
  }

  val activeServerName = remember(servers, savedConfigs) {
    val defaultCfg = savedConfigs.firstOrNull { it.isDefault }
    servers.firstOrNull { it.id == defaultCfg?.id }?.name
      ?: servers.firstOrNull { it.isConnected }?.name
      ?: servers.firstOrNull()?.name
  }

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

  val limitLabel = if (maxCacheSizeMb >= 1024) "${maxCacheSizeMb / 1024}GB" else "${maxCacheSizeMb}MB"

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .background(CarBg)
      .then(if (!embeddedInStage) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
      .testTag("private_cloud_screen")
  ) {
    val isWideDualPane = maxWidth >= 560.dp

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(
          horizontal = if (isWideDualPane) CarUiTokens.PageHorizontalPaddingWide else CarUiTokens.PageHorizontalPaddingCompact,
          vertical = CarUiTokens.PageVerticalPadding
        )
    ) {
      // 1. Unified Single-Row 44dp Header (no redundant left back arrow, no subtitle)
      CarSubScreenHeader(
        title = stringResource(R.string.cloud_title),
        icon = Icons.Default.Cloud,
        iconTint = CarCyan,
        showBackArrow = false,
        showCloseButton = true,
        onClose = onClose,
        closeButtonTestTag = "private_cloud_close_btn",
        closeContentDescription = stringResource(R.string.cloud_close_cd),
        leadingAccessory = if (!activeServerName.isNullOrBlank()) {
          {
            Box {
              Row(
                modifier = Modifier
                  .height(30.dp)
                  .clip(CarUiTokens.ChipShape)
                  .background(CarSurfaceVariant.copy(alpha = 0.85f))
                  .border(0.8.dp, CarBorder, CarUiTokens.ChipShape)
                  .clickable(enabled = servers.size > 1) { showServerSwitcherMenu = true }
                  .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
              ) {
                Box(
                  modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(CarGreen)
                )
                Text(
                  text = activeServerName,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Medium,
                  color = CarTextSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                if (servers.size > 1) {
                  Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = stringResource(R.string.cloud_server_switch_cd),
                    tint = CarTextSecondary,
                    modifier = Modifier.size(16.dp)
                  )
                }
              }

              DropdownMenu(
                expanded = showServerSwitcherMenu,
                onDismissRequest = { showServerSwitcherMenu = false },
                modifier = Modifier.background(CarSurface)
              ) {
                servers.forEach { srv ->
                  DropdownMenuItem(
                    text = {
                      Text(
                        text = srv.name,
                        fontSize = 12.sp,
                        fontWeight = if (srv.isConnected) FontWeight.Bold else FontWeight.Normal,
                        color = if (srv.isConnected) CarCyan else CarTextPrimary
                      )
                    },
                    onClick = {
                      showServerSwitcherMenu = false
                      onToggleServer(srv.id)
                      toastMessage = CarStrings.format(
                        R.string.cloud_switched_server_toast,
                        "Switched cloud server: %1\$s",
                        srv.name
                      )
                    }
                  )
                }
              }
            }
          }
        } else {
          null
        },
        actions = {
          if (isEffectiveChromeCollapsed) {
            Box(
              modifier = Modifier
                .size(CarUiTokens.HeaderActionVisualHeight)
                .clip(CarUiTokens.ChipShape)
                .background(CarSurfaceVariant)
                .border(0.8.dp, CarCyan.copy(alpha = 0.55f), CarUiTokens.ChipShape)
                .clickable { isChromeCollapsed = false }
                .testTag("cloud_toolbar_expand_btn"),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = stringResource(R.string.cloud_toolbar_expand_cd),
                tint = CarCyan,
                modifier = Modifier.size(18.dp)
              )
            }
          }
          HeaderActionButtons(
            activeTab = activeTab,
            cloudScanProgress = cloudScanProgress,
            displayedResources = displayedResources,
            compactLabels = !isWideDualPane,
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
                toastMessage = CarStrings.format(
                  R.string.cloud_queued_tracks_toast,
                  "Added %1\$d cloud tracks to queue",
                  mediaFiles.size
                )
              }
            }
          )
        }
      )

      Spacer(modifier = Modifier.height(CarUiTokens.SectionSpacing))

      // Reusable Right Content Pane Body (maximum vertical height devoted to track list!)
      val tabContentBody: @Composable (Modifier) -> Unit = { contentModifier ->
        Box(modifier = contentModifier) {
          when (activeTab) {
            1 -> {
              // Tab 1: Pure Cloud Music Library
              Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(CarUiTokens.ListItemSpacing)
              ) {
                // Active scanning compact bar (disappears automatically when finished)
                if (cloudScanProgress.isScanning) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(34.dp)
                      .clip(CarUiTokens.ChipShape)
                      .background(CarCyan.copy(alpha = 0.14f))
                      .border(0.8.dp, CarCyan.copy(alpha = 0.55f), CarUiTokens.ChipShape)
                      .padding(horizontal = 10.dp)
                      .testTag("cloud_scanning_banner"),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    CircularProgressIndicator(
                      color = CarCyan,
                      strokeWidth = 2.dp,
                      modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = stringResource(
                        R.string.cloud_scanning_bar,
                        cloudScanProgress.workerThreads,
                        cloudScanProgress.scannedFolders,
                        cloudScanProgress.totalSongsFound
                      ),
                      fontSize = 11.5.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = CarCyan,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f)
                    )
                  }
                }

                // Scroll-collapsible 38dp Toolbar Row: On-demand Search + Filter Dropdown + Count + Play All (+ Cache on narrow phone)
                AnimatedVisibility(
                  visible = !isEffectiveChromeCollapsed,
                  enter = expandVertically(animationSpec = tween(180)) + fadeIn(animationSpec = tween(140)),
                  exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(140))
                ) {
                  val showExpandedCloudSearch = isCloudSearchExpanded || cloudSearchQuery.isNotBlank()
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    if (showExpandedCloudSearch) {
                      CloudSearchBar(
                        query = cloudSearchQuery,
                        onQueryChange = { cloudSearchQuery = it },
                        placeholder = stringResource(R.string.cloud_search_count_placeholder, filteredCloudList.size),
                        autoFocus = isCloudSearchExpanded,
                        onClose = {
                          cloudSearchQuery = ""
                          isCloudSearchExpanded = false
                        },
                        closeButtonTestTag = "cloud_search_close_btn",
                        modifier = Modifier
                          .weight(1f)
                          .testTag("cloud_search_input")
                      )
                    } else {
                      // Filter Dropdown Pill (All vs Offline Cached Only)
                      Box {
                        Row(
                          modifier = Modifier
                            .height(CarUiTokens.ToolbarControlHeight)
                            .clip(CarUiTokens.CardShape)
                            .background(if (onlyOfflineCached) CarGreen.copy(alpha = 0.2f) else CarSurfaceVariant)
                            .border(
                              width = 0.9.dp,
                              color = if (onlyOfflineCached) CarGreen else CarBorder,
                              shape = CarUiTokens.CardShape
                            )
                            .clickable { showCloudFilterMenu = true }
                            .padding(horizontal = 10.dp)
                            .testTag("filter_offline_cached_chip"),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                          Icon(
                            imageVector = if (onlyOfflineCached) Icons.Default.CloudDone else Icons.Default.FilterList,
                            contentDescription = stringResource(R.string.cloud_filter_tracks_cd),
                            tint = if (onlyOfflineCached) CarGreen else CarTextSecondary,
                            modifier = Modifier.size(15.dp)
                          )
                          Text(
                            text = if (onlyOfflineCached) {
                              stringResource(R.string.cloud_filter_cached_pill, offlineCachedCount)
                            } else {
                              stringResource(R.string.cloud_filter_all)
                            },
                            fontSize = 11.5.sp,
                            fontWeight = if (onlyOfflineCached) FontWeight.Bold else FontWeight.Medium,
                            color = if (onlyOfflineCached) CarGreen else CarTextPrimary,
                            maxLines = 1
                          )
                          Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = if (onlyOfflineCached) CarGreen else CarTextSecondary,
                            modifier = Modifier.size(16.dp)
                          )
                        }

                        DropdownMenu(
                          expanded = showCloudFilterMenu,
                          onDismissRequest = { showCloudFilterMenu = false },
                          modifier = Modifier.background(CarSurface)
                        ) {
                          DropdownMenuItem(
                            text = {
                              Text(
                                text = stringResource(R.string.cloud_filter_all_tracks_item, cloudMediaList.size),
                                fontSize = 12.sp,
                                fontWeight = if (!onlyOfflineCached) FontWeight.Bold else FontWeight.Normal,
                                color = if (!onlyOfflineCached) CarCyan else CarTextPrimary
                              )
                            },
                            onClick = {
                              onlyOfflineCached = false
                              showCloudFilterMenu = false
                            }
                          )
                          DropdownMenuItem(
                            text = {
                              Text(
                                text = stringResource(R.string.cloud_filter_only_cached_item, offlineCachedCount),
                                fontSize = 12.sp,
                                fontWeight = if (onlyOfflineCached) FontWeight.Bold else FontWeight.Normal,
                                color = if (onlyOfflineCached) CarGreen else CarTextPrimary
                              )
                            },
                            onClick = {
                              onlyOfflineCached = true
                              showCloudFilterMenu = false
                            }
                          )
                        }
                      }

                      // Track Count Pill (clean monospace summary without wasting a permanent search field)
                      Text(
                        text = stringResource(R.string.cloud_track_count_pill, filteredCloudList.size),
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = CarTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                          .weight(1f)
                          .testTag("cloud_track_count_pill")
                      )

                      if (!isWideDualPane) {
                        // Compact Cache Quota trigger on narrow phone (wide mode puts this in left sidebar bottom)
                        Box(
                          modifier = Modifier
                            .height(CarUiTokens.ToolbarControlHeight)
                            .clip(CarUiTokens.CardShape)
                            .background(CarAmber.copy(alpha = 0.14f))
                            .border(0.9.dp, CarAmber.copy(alpha = 0.5f), CarUiTokens.CardShape)
                            .clickable { showCacheConfigDialog = true }
                            .padding(horizontal = 9.dp)
                            .testTag("open_cloud_cache_config_btn"),
                          contentAlignment = Alignment.Center
                        ) {
                          Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                              imageVector = Icons.Default.Storage,
                              contentDescription = stringResource(R.string.cloud_cache_card_cd),
                              tint = CarAmber,
                              modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                              text = limitLabel,
                              fontSize = 11.sp,
                              fontWeight = FontWeight.Bold,
                              color = CarAmber
                            )
                          }
                        }
                      }

                      if (filteredCloudList.isNotEmpty() && isWideDualPane) {
                        val cloudQueueLabel = activeServerName?.ifBlank { null }
                          ?: stringResource(R.string.cloud_queue_label)
                        PlayAllChip(
                          onClick = {
                            if (onPlayCloudTrackList != null) {
                              onPlayCloudTrackList(filteredCloudList, filteredCloudList.first(), cloudQueueLabel)
                            } else {
                              onPlayRemoteMedia(filteredCloudList.first())
                            }
                            onClose()
                          }
                        )
                      }

                      // On-demand Search Toggle Button (expands full-width search bar when tapped)
                      Box(
                        modifier = Modifier
                          .size(CarUiTokens.ToolbarControlHeight)
                          .clip(CarUiTokens.CardShape)
                          .background(CarSurfaceVariant)
                          .border(0.8.dp, CarBorder, CarUiTokens.CardShape)
                          .clickable { isCloudSearchExpanded = true }
                          .testTag("cloud_search_toggle_btn"),
                        contentAlignment = Alignment.Center
                      ) {
                        Icon(
                          imageVector = Icons.Default.Search,
                          contentDescription = stringResource(R.string.cloud_search_toggle_cd),
                          tint = CarTextSecondary,
                          modifier = Modifier.size(17.dp)
                        )
                      }
                    }
                  }
                }

                // Track List / Empty States (occupies 100% of remaining vertical space!)
                if (cloudMediaList.isEmpty() && !cloudScanProgress.isScanning) {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .weight(1f)
                      .clip(CarUiTokens.ContainerShape)
                      .background(CarSurface)
                      .border(1.dp, CarBorder, CarUiTokens.ContainerShape)
                      .padding(20.dp),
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
                        modifier = Modifier.size(44.dp)
                      )
                      Spacer(modifier = Modifier.height(10.dp))
                      Text(
                        text = stringResource(R.string.cloud_empty_not_synced),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = CarTextPrimary
                      )
                      Spacer(modifier = Modifier.height(5.dp))
                      Text(
                        text = stringResource(R.string.cloud_empty_not_synced_desc),
                        fontSize = 12.sp,
                        color = CarTextSecondary,
                        textAlign = TextAlign.Center
                      )
                      Spacer(modifier = Modifier.height(16.dp))
                      FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                      ) {
                        Button(
                          onClick = { onSyncCloudLibrary(true) },
                          colors = ButtonDefaults.buttonColors(
                            containerColor = CarCyan,
                            contentColor = Color(0xFF04141B)
                          ),
                          shape = CarUiTokens.CardShape,
                          modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                          Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                          Spacer(modifier = Modifier.width(6.dp))
                          Text(
                            stringResource(R.string.cloud_empty_sync_now_btn),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF04141B)
                          )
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
                            shape = CarUiTokens.CardShape,
                            modifier = Modifier.heightIn(min = 44.dp)
                          ) {
                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                              stringResource(R.string.cloud_empty_config_first_btn),
                              fontSize = 12.5.sp,
                              fontWeight = FontWeight.Bold,
                              color = Color(0xFF140D04)
                            )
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
                      .clip(CarUiTokens.ContainerShape)
                      .background(CarSurface)
                      .border(1.dp, CarBorder, CarUiTokens.ContainerShape),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = if (onlyOfflineCached) {
                        stringResource(R.string.cloud_empty_no_cached)
                      } else {
                        stringResource(R.string.cloud_empty_no_match, cloudSearchQuery)
                      },
                      fontSize = 13.sp,
                      color = CarTextMuted
                    )
                  }
                } else {
                  LazyColumn(
                    state = cloudListState,
                    modifier = Modifier
                      .fillMaxWidth()
                      .weight(1f)
                      .testTag("cloud_music_lazy_list"),
                    verticalArrangement = Arrangement.spacedBy(CarUiTokens.ListItemSpacing),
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
                            toastMessage = CarStrings.format(
                              R.string.cloud_toast_removed_cache,
                              "Removed offline cache for \"%1\$s\"",
                              item.title
                            )
                          } else {
                            onDownloadTrackForOffline(item)
                            toastMessage = CarStrings.format(
                              R.string.cloud_toast_caching_track,
                              "Caching \"%1\$s\" for offline playback…",
                              item.title
                            )
                          }
                        },
                        onRequestCover = { onRequestTrackCover(item) },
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
              // Tab 2: Compact Directory Tree Browser
              Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(CarUiTokens.ListItemSpacing)
              ) {
                // Scroll-collapsible Single Row: Path Breadcrumb + Type Dropdown + On-demand Search Toggle
                AnimatedVisibility(
                  visible = !isEffectiveChromeCollapsed,
                  enter = expandVertically(animationSpec = tween(180)) + fadeIn(animationSpec = tween(140)),
                  exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(140))
                ) {
                  Column(verticalArrangement = Arrangement.spacedBy(CarUiTokens.ListItemSpacing)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                      // Path Bar
                      Row(
                        modifier = Modifier
                          .weight(1f)
                          .height(CarUiTokens.ToolbarControlHeight)
                          .clip(CarUiTokens.CardShape)
                          .background(CarSurface)
                          .border(0.8.dp, CarBorder, CarUiTokens.CardShape)
                          .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        if (currentPath != "/" && currentPath.isNotBlank()) {
                          Box(
                            modifier = Modifier
                              .size(28.dp)
                              .clip(CircleShape)
                              .background(CarCyan.copy(alpha = 0.2f))
                              .clickable(onClick = onNavigateUp)
                              .testTag("navigate_up_btn"),
                            contentAlignment = Alignment.Center
                          ) {
                            Icon(
                              imageVector = Icons.Default.ArrowUpward,
                              contentDescription = stringResource(R.string.cloud_remote_up_cd),
                              tint = CarCyan,
                              modifier = Modifier.size(16.dp)
                            )
                          }
                          Spacer(modifier = Modifier.width(6.dp))
                        }

                        Icon(
                          imageVector = Icons.Default.Folder,
                          contentDescription = null,
                          tint = CarAmber,
                          modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                          text = currentPath.ifEmpty { "/" },
                          fontSize = 11.5.sp,
                          fontFamily = FontFamily.Monospace,
                          color = CarCyan,
                          fontWeight = FontWeight.Bold,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.weight(1f)
                        )

                        Box(
                          modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !isLoading, onClick = onRefreshDirectory)
                            .testTag("refresh_directory_btn"),
                          contentAlignment = Alignment.Center
                        ) {
                          if (isLoading) {
                            CircularProgressIndicator(color = CarCyan, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                          } else {
                            Icon(
                              imageVector = Icons.Default.Refresh,
                              contentDescription = stringResource(R.string.cloud_remote_refresh_cd),
                              tint = CarTextSecondary,
                              modifier = Modifier.size(16.dp)
                            )
                          }
                        }
                      }

                      // Compact Filter Dropdown (ALL / AUDIO / VIDEO / FOLDER)
                      val currentFilterCount = when (filter) {
                        RemoteMediaFilter.ALL -> rawResources.size
                        RemoteMediaFilter.AUDIO -> directoryResult?.audioFiles?.size ?: 0
                        RemoteMediaFilter.VIDEO -> directoryResult?.videoFiles?.size ?: 0
                        RemoteMediaFilter.FOLDER -> directoryResult?.subDirectories?.size ?: 0
                      }
                      Box {
                        Row(
                          modifier = Modifier
                            .height(CarUiTokens.ToolbarControlHeight)
                            .clip(CarUiTokens.CardShape)
                            .background(CarSurfaceVariant)
                            .border(0.8.dp, if (filter != RemoteMediaFilter.ALL) CarCyan else CarBorder, CarUiTokens.CardShape)
                            .clickable { showDirFilterMenu = true }
                            .padding(horizontal = 9.dp)
                            .testTag("filter_${filter.name}"),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                          Text(
                            text = "${filter.label} ($currentFilterCount)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (filter != RemoteMediaFilter.ALL) CarCyan else CarTextPrimary
                          )
                          Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = stringResource(R.string.cloud_dir_type_filter_cd),
                            tint = CarTextSecondary,
                            modifier = Modifier.size(16.dp)
                          )
                        }

                        DropdownMenu(
                          expanded = showDirFilterMenu,
                          onDismissRequest = { showDirFilterMenu = false },
                          modifier = Modifier.background(CarSurface)
                        ) {
                          RemoteMediaFilter.entries.forEach { itemFilter ->
                            val count = when (itemFilter) {
                              RemoteMediaFilter.ALL -> rawResources.size
                              RemoteMediaFilter.AUDIO -> directoryResult?.audioFiles?.size ?: 0
                              RemoteMediaFilter.VIDEO -> directoryResult?.videoFiles?.size ?: 0
                              RemoteMediaFilter.FOLDER -> directoryResult?.subDirectories?.size ?: 0
                            }
                            DropdownMenuItem(
                              text = {
                                Text(
                                  text = "${itemFilter.label} ($count)",
                                  fontSize = 12.sp,
                                  fontWeight = if (filter == itemFilter) FontWeight.Bold else FontWeight.Normal,
                                  color = if (filter == itemFilter) CarCyan else CarTextPrimary
                                )
                              },
                              onClick = {
                                onSelectFilter(itemFilter)
                                showDirFilterMenu = false
                              }
                            )
                          }
                        }
                      }

                      // On-demand Directory Search Toggle (replaces permanent second row on portrait phones)
                      val dirSearchActive = isDirSearchExpanded || searchQuery.isNotBlank()
                      Box(
                        modifier = Modifier
                          .size(CarUiTokens.ToolbarControlHeight)
                          .clip(CarUiTokens.CardShape)
                          .background(if (dirSearchActive) CarCyan.copy(alpha = 0.18f) else CarSurfaceVariant)
                          .border(
                            0.8.dp,
                            if (dirSearchActive) CarCyan.copy(alpha = 0.7f) else CarBorder,
                            CarUiTokens.CardShape
                          )
                          .clickable {
                            if (dirSearchActive && searchQuery.isBlank()) {
                              isDirSearchExpanded = false
                            } else {
                              isDirSearchExpanded = true
                            }
                          }
                          .testTag("remote_search_toggle_btn"),
                        contentAlignment = Alignment.Center
                      ) {
                        Icon(
                          imageVector = Icons.Default.Search,
                          contentDescription = stringResource(R.string.cloud_search_toggle_cd),
                          tint = if (dirSearchActive) CarCyan else CarTextSecondary,
                          modifier = Modifier.size(17.dp)
                        )
                      }
                    }

                    AnimatedVisibility(
                      visible = isDirSearchExpanded || searchQuery.isNotBlank(),
                      enter = expandVertically(animationSpec = tween(160)) + fadeIn(animationSpec = tween(120)),
                      exit = shrinkVertically(animationSpec = tween(160)) + fadeOut(animationSpec = tween(120))
                    ) {
                      CloudSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = stringResource(R.string.cloud_dir_filter_cur),
                        autoFocus = isDirSearchExpanded,
                        onClose = {
                          searchQuery = ""
                          isDirSearchExpanded = false
                        },
                        closeButtonTestTag = "remote_search_close_btn",
                        modifier = Modifier
                          .fillMaxWidth()
                          .testTag("remote_search_input")
                      )
                    }
                  }
                }

                if (directoryResult != null && !directoryResult.isSuccess && !directoryResult.errorMessage.isNullOrBlank()) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(CarUiTokens.ChipShape)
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
                      .clip(CarUiTokens.ContainerShape)
                      .background(CarSurface)
                      .border(1.dp, CarBorder, CarUiTokens.ContainerShape),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = stringResource(
                        if (isLoading) R.string.cloud_remote_loading else R.string.cloud_remote_empty_folder
                      ),
                      fontSize = 13.sp,
                      color = CarTextMuted
                    )
                  }
                } else {
                  LazyColumn(
                    state = dirListState,
                    modifier = Modifier
                      .fillMaxWidth()
                      .weight(1f)
                      .testTag("remote_directory_lazy_list"),
                    verticalArrangement = Arrangement.spacedBy(CarUiTokens.ListItemSpacing),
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
                            val serverName = activeCfg?.name ?: activeServer?.name
                              ?: CarStrings.get(R.string.private_cloud_default_name, "Private Cloud")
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
                verticalArrangement = Arrangement.spacedBy(CarUiTokens.ListItemSpacing)
              ) {
                if (servers.isNotEmpty()) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(32.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(
                      text = stringResource(R.string.cloud_servers_added_header, servers.size),
                      fontSize = 12.5.sp,
                      color = CarTextSecondary,
                      fontWeight = FontWeight.Medium
                    )
                    TextButton(
                      onClick = { showClearAllConfirmDialog = true },
                      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                      modifier = Modifier.testTag("clear_all_servers_btn")
                    ) {
                      Text(stringResource(R.string.cloud_servers_clear_all), fontSize = 11.5.sp, color = CarRed)
                    }
                  }
                }

                if (servers.isEmpty()) {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .weight(1f)
                      .clip(CarUiTokens.ContainerShape)
                      .background(CarSurface)
                      .border(1.dp, CarBorder, CarUiTokens.ContainerShape)
                      .padding(20.dp),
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
                        modifier = Modifier.size(44.dp)
                      )
                      Spacer(modifier = Modifier.height(10.dp))
                      Text(
                        text = stringResource(R.string.cloud_servers_empty_title),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = CarTextPrimary
                      )
                      Spacer(modifier = Modifier.height(5.dp))
                      Text(
                        text = stringResource(R.string.cloud_servers_empty_desc),
                        fontSize = 12.sp,
                        color = CarTextSecondary,
                        textAlign = TextAlign.Center
                      )
                      Spacer(modifier = Modifier.height(14.dp))
                      FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                      ) {
                        Button(
                          onClick = {
                            editingServer = null
                            showAddDialog = true
                          },
                          colors = ButtonDefaults.buttonColors(containerColor = CarCyan, contentColor = Color(0xFF04141B)),
                          shape = CarUiTokens.CardShape,
                          modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                          Spacer(modifier = Modifier.width(6.dp))
                          Text(
                            stringResource(R.string.cloud_servers_quick_add_btn),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF04141B)
                          )
                        }

                        Button(
                          onClick = {
                            onClose()
                            onOpenConfigScreen()
                          },
                          colors = ButtonDefaults.buttonColors(containerColor = CarAmber, contentColor = Color(0xFF140D04)),
                          shape = CarUiTokens.CardShape,
                          modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                          Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                          Spacer(modifier = Modifier.width(6.dp))
                          Text(
                            stringResource(R.string.cloud_servers_detail_config_btn),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF140D04)
                          )
                        }
                      }
                    }
                  }
                } else {
                  LazyColumn(
                    modifier = Modifier
                      .fillMaxWidth()
                      .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(CarUiTokens.ListItemSpacing),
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

      // 2. Responsive Dual-Pane Body: 160dp Left Sidebar + Right Full-Height Content (Car Landscape)
      if (isWideDualPane) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          horizontalArrangement = Arrangement.spacedBy(CarUiTokens.PaneGap)
        ) {
          // Left Secondary Navigation Pane (160dp, visually identical to CarSettingsScreen)
          Column(
            modifier = Modifier
              .width(CarUiTokens.SecondaryPaneWidth)
              .fillMaxHeight()
              .clip(CarUiTokens.ContainerShape)
              .background(CarSurface.copy(alpha = 0.88f))
              .border(1.dp, CarBorder.copy(alpha = 0.7f), CarUiTokens.ContainerShape)
              .padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(CarUiTokens.ListItemSpacing)) {
              CloudSidebarNavItem(
                label = stringResource(R.string.cloud_tab_library),
                icon = Icons.Default.LibraryMusic,
                badgeText = if (cloudMediaList.isNotEmpty()) "${cloudMediaList.size}" else null,
                isSelected = activeTab == 1,
                activeColor = themePrimary,
                onClick = { activeTab = 1 },
                testTag = "tab_cloud_music_library"
              )
              CloudSidebarNavItem(
                label = stringResource(R.string.cloud_tab_browser),
                icon = Icons.Default.Folder,
                badgeText = null,
                isSelected = activeTab == 2,
                activeColor = themePrimary,
                onClick = { activeTab = 2 },
                testTag = "tab_remote_browser"
              )
              CloudSidebarNavItem(
                label = stringResource(R.string.cloud_tab_servers),
                icon = Icons.Default.Dns,
                badgeText = if (servers.isNotEmpty()) "${servers.size}" else null,
                isSelected = activeTab == 0,
                activeColor = themePrimary,
                onClick = { activeTab = 0 },
                testTag = "tab_mount_manager"
              )
            }

            // Bottom Compact Offline Cache Quota Card (zero list height wasted!)
            val cacheFraction = (cacheSizeMb / maxCacheSizeMb.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(CarUiTokens.CardShape)
                .background(CarSurfaceVariant.copy(alpha = 0.72f))
                .border(0.8.dp, CarAmber.copy(alpha = 0.42f), CarUiTokens.CardShape)
                .clickable { showCacheConfigDialog = true }
                .padding(10.dp)
                .testTag("open_cloud_cache_config_btn"),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Icon(
                    imageVector = Icons.Default.Storage,
                    contentDescription = stringResource(R.string.cloud_cache_card_cd),
                    tint = CarAmber,
                    modifier = Modifier.size(14.dp)
                  )
                  Text(
                    text = stringResource(R.string.cloud_cache_card_title),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = CarTextPrimary
                  )
                }
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = null,
                  tint = CarAmber,
                  modifier = Modifier.size(15.dp)
                )
              }

              // Usage progress strip
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(4.dp)
                  .clip(RoundedCornerShape(2.dp))
                  .background(CarBorder)
              ) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth(fraction = cacheFraction.coerceAtLeast(if (cacheSizeMb > 0f) 0.06f else 0f))
                    .height(4.dp)
                    .background(CarAmber)
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "${cacheSizeMb.toInt()}M / $limitLabel",
                  fontSize = 10.sp,
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.SemiBold,
                  color = CarAmber
                )
                Text(
                  text = stringResource(R.string.cloud_cache_tracks_short, offlineCachedCount),
                  fontSize = 10.sp,
                  color = CarTextSecondary
                )
              }
            }
          }

          // Right Full-Height Content Pane
          tabContentBody(
            Modifier
              .weight(1f)
              .fillMaxHeight()
          )
        }
      } else {
        // Compact Portrait Phone Fallback: Auto-Collapsible Slim Top Tab Bar + Maximum List Height
        AnimatedVisibility(
          visible = !isEffectiveChromeCollapsed,
          enter = expandVertically(animationSpec = tween(180)) + fadeIn(animationSpec = tween(140)),
          exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(140))
        ) {
          Column {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(CarUiTokens.CardShape)
                .background(CarSurface)
                .border(0.8.dp, CarBorder, CarUiTokens.CardShape)
                .padding(3.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              CloudSegmentTab(
                label = stringResource(R.string.cloud_tab_library_compact, cloudMediaList.size),
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                testTag = "tab_cloud_music_library",
                modifier = Modifier.weight(1f)
              )
              CloudSegmentTab(
                label = stringResource(R.string.cloud_tab_browser_compact),
                selected = activeTab == 2,
                onClick = { activeTab = 2 },
                testTag = "tab_remote_browser",
                modifier = Modifier.weight(1f)
              )
              CloudSegmentTab(
                label = stringResource(R.string.cloud_tab_servers_compact, servers.size),
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                testTag = "tab_mount_manager",
                modifier = Modifier.weight(1f)
              )
            }

            Spacer(modifier = Modifier.height(CarUiTokens.ListItemSpacing))
          }
        }

        tabContentBody(
          Modifier
            .fillMaxWidth()
            .weight(1f)
        )
      }
    }

    // Floating 3s Auto-Dismiss Toast (replaces permanent SQLite sync banner)
    CarAutoDismissToast(
      message = toastMessage,
      accentColor = CarGreen,
      onDismiss = { toastMessage = null },
      testTag = "cloud_sync_summary_banner",
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = 56.dp, start = 20.dp, end = 20.dp)
    )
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
          text = stringResource(R.string.cloud_delete_server_title),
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
          Text(stringResource(R.string.common_cancel), color = CarTextSecondary, fontWeight = FontWeight.Medium)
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
          Text(stringResource(R.string.cloud_delete_server_confirm), fontWeight = FontWeight.Bold, color = Color.White)
        }
      }
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = stringResource(R.string.cloud_delete_server_msg, target.name),
          fontSize = 14.sp,
          fontWeight = FontWeight.Medium,
          color = CarTextPrimary
        )
        Text(
          text = stringResource(R.string.cloud_delete_server_detail, target.url),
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
          text = stringResource(R.string.cloud_clear_all_title),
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
          Text(stringResource(R.string.common_cancel), color = CarTextSecondary, fontWeight = FontWeight.Medium)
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
          Text(stringResource(R.string.cloud_clear_all_confirm), fontWeight = FontWeight.Bold, color = Color.White)
        }
      }
    ) {
      Text(
        text = stringResource(R.string.cloud_clear_all_msg),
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
            text = stringResource(R.string.cloud_cache_dialog_title),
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
            Text(stringResource(R.string.cloud_cache_cancel_clear), color = CarTextSecondary, fontWeight = FontWeight.Medium)
          }
          Button(
            onClick = {
              confirmClearCache = false
              onClearAudioCache()
              showCacheConfigDialog = false
              toastMessage = CarStrings.get(
                R.string.cloud_cache_cleared_toast,
                "Cleared all local offline audio & lyric caches"
              )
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
            Text(stringResource(R.string.cloud_cache_confirm_clear), fontWeight = FontWeight.Bold, color = Color.White)
          }
        } else {
          TextButton(
            onClick = { confirmClearCache = true },
            modifier = Modifier
              .heightIn(min = 44.dp)
              .testTag("cloud_clear_cache_btn")
          ) {
            Text(stringResource(R.string.cloud_cache_clear_btn), color = CarRed, fontWeight = FontWeight.Bold)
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
            Text(stringResource(R.string.cloud_cache_done_btn), fontWeight = FontWeight.Bold, color = Color(0xFF04141B))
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
              text = stringResource(R.string.cloud_cache_auto_title),
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = CarTextPrimary
            )
            Text(
              text = stringResource(R.string.cloud_cache_auto_desc),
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
              text = stringResource(R.string.cloud_cache_limit_title),
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = CarTextPrimary
            )
            Text(
              text = stringResource(
                R.string.cloud_cache_usage_format,
                String.format(Locale.US, "%.1f", cacheSizeMb),
                formattedMax,
                offlineCachedCount
              ),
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
            text = stringResource(R.string.cloud_cache_lru_hint),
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
private fun CloudSidebarNavItem(
  label: String,
  icon: ImageVector,
  badgeText: String?,
  isSelected: Boolean,
  activeColor: Color,
  onClick: () -> Unit,
  testTag: String
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = CarUiTokens.SecondaryNavItemHeight)
      .clip(CarUiTokens.CardShape)
      .background(if (isSelected) activeColor.copy(alpha = 0.18f) else Color.Transparent)
      .border(
        width = 1.dp,
        color = if (isSelected) activeColor.copy(alpha = 0.5f) else Color.Transparent,
        shape = CarUiTokens.CardShape
      )
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 9.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.weight(1f)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (isSelected) activeColor else CarTextSecondary,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = label,
        fontSize = 12.5.sp,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
        color = if (isSelected) CarTextPrimary else CarTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    if (badgeText != null) {
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(5.dp))
          .background(if (isSelected) activeColor.copy(alpha = 0.22f) else CarSurfaceVariant)
          .padding(horizontal = 5.dp, vertical = 2.dp)
      ) {
        Text(
          text = badgeText,
          fontSize = 9.5.sp,
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.Bold,
          color = if (isSelected) activeColor else CarTextSecondary
        )
      }
    }
  }
}

@Composable
private fun HeaderActionButtons(
  activeTab: Int,
  cloudScanProgress: CloudScanProgress,
  displayedResources: List<WebDavResource>,
  compactLabels: Boolean = false,
  onOpenConfigScreen: () -> Unit,
  onOpenAddDialog: () -> Unit,
  onSyncCloudLibrary: () -> Unit,
  onAddAll: () -> Unit
) {
  when (activeTab) {
    0 -> {
      CarHeaderActionButton(
        label = stringResource(if (compactLabels) R.string.cloud_action_add_short else R.string.cloud_action_quick_add),
        icon = Icons.Default.Add,
        containerColor = CarCyan,
        contentColor = Color(0xFF04141B),
        onClick = onOpenAddDialog,
        testTag = "open_add_server_dialog_btn"
      )
    }

    1 -> {
      CarHeaderActionButton(
        label = stringResource(
          when {
            cloudScanProgress.isScanning -> R.string.cloud_action_syncing
            compactLabels -> R.string.cloud_action_sync_short
            else -> R.string.cloud_action_sync
          }
        ),
        icon = Icons.Default.Sync,
        containerColor = CarCyan,
        contentColor = Color(0xFF04141B),
        enabled = !cloudScanProgress.isScanning,
        isLoading = cloudScanProgress.isScanning,
        onClick = onSyncCloudLibrary,
        testTag = "sync_cloud_library_btn"
      )
    }

    else -> {
      val hasPlayable = displayedResources.any { it.isAudio || it.isVideo }
      CarHeaderActionButton(
        label = stringResource(if (compactLabels) R.string.cloud_action_queue_short else R.string.cloud_action_queue_all),
        icon = Icons.Default.PlaylistAdd,
        containerColor = CarCyan,
        contentColor = Color(0xFF04141B),
        enabled = hasPlayable,
        onClick = onAddAll,
        testTag = "add_all_remote_btn"
      )
    }
  }

  CarHeaderActionButton(
    label = stringResource(if (compactLabels) R.string.cloud_action_config_short else R.string.cloud_action_config),
    icon = Icons.Default.Settings,
    containerColor = CarAmber,
    contentColor = Color(0xFF140D04),
    onClick = onOpenConfigScreen,
    testTag = "open_webdav_config_screen_btn"
  )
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
      .height(34.dp)
      .clip(CarUiTokens.ChipShape)
      .background(if (selected) CarCyan else Color.Transparent)
      .clickable { onClick() }
      .padding(horizontal = 8.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = label,
      fontSize = 11.5.sp,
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
  modifier: Modifier = Modifier,
  autoFocus: Boolean = false,
  onClose: (() -> Unit)? = null,
  closeButtonTestTag: String? = null
) {
  val focusRequester = remember { FocusRequester() }
  LaunchedEffect(autoFocus) {
    if (autoFocus) {
      runCatching { focusRequester.requestFocus() }
    }
  }

  Row(
    modifier = modifier
      .height(CarUiTokens.ToolbarControlHeight)
      .clip(CarUiTokens.CardShape)
      .background(CarSurfaceVariant)
      .border(0.8.dp, CarCyan.copy(alpha = 0.55f), CarUiTokens.CardShape)
      .padding(horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(
      imageVector = Icons.Default.Search,
      contentDescription = null,
      tint = CarCyan,
      modifier = Modifier.size(15.dp)
    )
    Spacer(modifier = Modifier.width(6.dp))
    Box(
      modifier = Modifier.weight(1f),
      contentAlignment = Alignment.CenterStart
    ) {
      if (query.isEmpty()) {
        Text(
          text = placeholder,
          fontSize = 11.5.sp,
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
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Normal
        ),
        cursorBrush = SolidColor(CarCyan),
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(focusRequester)
      )
    }
    if (query.isNotEmpty() || onClose != null) {
      Spacer(modifier = Modifier.width(6.dp))
      Box(
        modifier = Modifier
          .size(26.dp)
          .clip(CircleShape)
          .clickable {
            if (query.isNotEmpty()) {
              onQueryChange("")
            } else {
              onClose?.invoke()
            }
          }
          .then(if (closeButtonTestTag != null) Modifier.testTag(closeButtonTestTag) else Modifier),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = stringResource(R.string.common_clear_search),
          tint = CarTextSecondary,
          modifier = Modifier.size(16.dp)
        )
      }
    }
  }
}

@Composable
private fun PlayAllChip(onClick: () -> Unit) {
  Row(
    modifier = Modifier
      .height(CarUiTokens.ToolbarControlHeight)
      .clip(CarUiTokens.CardShape)
      .background(CarCyan.copy(alpha = 0.16f))
      .border(0.8.dp, CarCyan.copy(alpha = 0.55f), CarUiTokens.CardShape)
      .clickable { onClick() }
      .padding(horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = CarCyan, modifier = Modifier.size(15.dp))
    Spacer(modifier = Modifier.width(3.dp))
    Text(stringResource(R.string.common_play_all), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = CarCyan)
  }
}

@Composable
private fun CloudTrackCard(
  item: MediaItem,
  isOfflineCached: Boolean = false,
  isDownloading: Boolean = false,
  downloadProgressPercent: Int = 0,
  onDownloadClick: () -> Unit = {},
  onRequestCover: () -> Unit = {},
  onClick: () -> Unit
) {
  LaunchedEffect(item.id, item.coverUrl) {
    if (item.source == MediaSource.WEBDAV && !item.isVideo &&
      (item.coverUrl.isNullOrBlank() || item.coverUrl.startsWith("http", ignoreCase = true))
    ) {
      onRequestCover()
    }
  }
  val isLiteMode = LocalIsLitePerformanceMode.current
  val context = LocalContext.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .background(CarSurface, CarUiTokens.CardShape)
      .border(0.8.dp, CarBorder, CarUiTokens.CardShape)
      .clip(CarUiTokens.CardShape)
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
          .background(Color(item.gradientStart), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
      ) {
        Icon(Icons.Default.MusicNote, contentDescription = null, tint = CarCyan, modifier = Modifier.size(20.dp))
        val coverModel = com.liuyuanjun.sonpick.ui.components.resolveCoilCoverModel(item.coverUrl)
        if (coverModel != null) {
          val coverRequest = remember(context, coverModel, isLiteMode) {
            ImageRequest.Builder(context)
              .data(coverModel)
              .size(128)
              .crossfade(!isLiteMode)
              .allowRgb565(isLiteMode)
              .build()
          }
          AsyncImage(
            model = coverRequest,
            contentDescription = stringResource(R.string.common_cover_desc),
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxSize()
              .clip(RoundedCornerShape(8.dp))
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
          Text(stringResource(R.string.cloud_track_cached_badge), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CarGreen)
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
            contentDescription = stringResource(R.string.cloud_track_download_cd),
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
          Text(stringResource(R.string.cloud_track_lyric_badge), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CarAmber)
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
        Icon(
          Icons.Default.PlayArrow,
          contentDescription = stringResource(R.string.common_play),
          tint = CarCyan,
          modifier = Modifier.size(18.dp)
        )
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
            text = if (resource.isDirectory) {
              stringResource(R.string.cloud_remote_subfolder_hint)
            } else {
              stringResource(R.string.cloud_remote_stream_hint, resource.formattedSize())
            },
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
          contentDescription = stringResource(R.string.common_play),
          tint = CarCyan,
          modifier = Modifier.size(18.dp)
        )
      }
    } else {
      Text(
        text = stringResource(R.string.cloud_remote_enter),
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
              server.isConnected && server.latencyMs > 0 -> stringResource(R.string.cloud_server_status_mounted, server.latencyMs)
              server.latencyMs == -1 -> stringResource(R.string.cloud_server_status_untested)
              server.isConnected -> stringResource(R.string.cloud_server_status_connected)
              else -> stringResource(R.string.cloud_server_status_disconnected)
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
          contentDescription = stringResource(R.string.cloud_server_delete_cd),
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
          text = if (server.latencyMs > 0) {
            stringResource(R.string.cloud_server_latency_info, server.latencyMs, server.prefetchBufferSeconds)
          } else {
            val accountLabel = server.username.ifBlank { stringResource(R.string.webdav_public_access) }
            stringResource(R.string.cloud_server_account_info, accountLabel, server.prefetchBufferSeconds)
          },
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
            text = stringResource(R.string.common_edit),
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
            text = stringResource(
              if (server.isConnected) R.string.cloud_server_retest else R.string.cloud_server_test_mount
            ),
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
  var passwordVisible by remember { mutableStateOf(false) }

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
        text = stringResource(if (isEditing) R.string.cloud_dialog_edit_title else R.string.cloud_dialog_add_title),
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
        Text(stringResource(R.string.common_cancel), color = CarTextSecondary)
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
        Text(
          stringResource(if (isEditing) R.string.cloud_dialog_save_btn else R.string.cloud_dialog_connect_btn),
          fontWeight = FontWeight.Bold,
          color = Color(0xFF04141B)
        )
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
        label = { Text(stringResource(R.string.cloud_dialog_name_label)) },
        placeholder = { Text(stringResource(R.string.cloud_dialog_name_hint)) },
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
        label = { Text(stringResource(R.string.cloud_dialog_url_label)) },
        placeholder = { Text(stringResource(R.string.cloud_dialog_url_hint)) },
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
        label = { Text(stringResource(R.string.cloud_dialog_user_label)) },
        placeholder = { Text(stringResource(R.string.cloud_dialog_user_hint)) },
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
        label = { Text(stringResource(R.string.cloud_dialog_pass_label)) },
        placeholder = { Text(stringResource(R.string.cloud_dialog_pass_hint)) },
        singleLine = true,
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
          IconButton(onClick = { passwordVisible = !passwordVisible }) {
            Icon(
              imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
              contentDescription = stringResource(R.string.cloud_toggle_password_cd),
              tint = CarTextSecondary
            )
          }
        },
        textStyle = TextStyle(color = CarTextPrimary, fontSize = 14.sp),
        colors = fieldColors,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("webdav_password_input")
      )
    }
  }
}
