package com.example.ui.dialogs

import androidx.compose.runtime.Composable
import com.example.model.MediaItem
import com.example.model.WebDavServer
import com.example.scanner.CloudScanProgress
import com.example.ui.screens.PrivateCloudScreen
import com.example.viewmodel.RemoteMediaFilter
import com.example.webdav.WebDavDirectoryResult
import com.example.webdav.WebDavResource

/**
 * Backward-compatible wrapper delegating to the full-screen [PrivateCloudScreen].
 */
@Composable
fun WebDavManagerSheet(
  servers: List<WebDavServer>,
  onAddServer: (String, String, String, String) -> Unit = { _, _, _, _ -> },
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
  onSyncCloudLibrary: (Boolean) -> Unit = {},
  onNavigateToFolder: (WebDavResource) -> Unit = {},
  onNavigateUp: () -> Unit = {},
  onRefreshDirectory: () -> Unit = {},
  onSelectFilter: (RemoteMediaFilter) -> Unit = {},
  onAddAllToPlaylist: (List<WebDavResource>) -> Unit = {},
  onOpenConfigScreen: () -> Unit = {},
  onDismiss: () -> Unit
) {
  PrivateCloudScreen(
    servers = servers,
    onAddServer = onAddServer,
    onToggleServer = onToggleServer,
    onDeleteServer = onDeleteServer,
    onClearAllServers = onClearAllServers,
    onPlayRemoteMedia = onPlayRemoteMedia,
    currentPath = currentPath,
    directoryResult = directoryResult,
    isLoading = isLoading,
    filter = filter,
    cloudMediaList = cloudMediaList,
    cloudScanProgress = cloudScanProgress,
    onSyncCloudLibrary = onSyncCloudLibrary,
    onNavigateToFolder = onNavigateToFolder,
    onNavigateUp = onNavigateUp,
    onRefreshDirectory = onRefreshDirectory,
    onSelectFilter = onSelectFilter,
    onAddAllToPlaylist = onAddAllToPlaylist,
    onOpenConfigScreen = onOpenConfigScreen,
    onClose = onDismiss
  )
}
