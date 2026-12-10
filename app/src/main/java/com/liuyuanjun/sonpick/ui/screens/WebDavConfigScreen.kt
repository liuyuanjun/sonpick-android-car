package com.liuyuanjun.sonpick.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.model.WebDavConfig
import com.liuyuanjun.sonpick.ui.components.CarAutoDismissToast
import com.liuyuanjun.sonpick.ui.components.CarHeaderActionButton
import com.liuyuanjun.sonpick.ui.components.CarSubScreenHeader
import com.liuyuanjun.sonpick.ui.dialogs.CarDialogContainer
import com.liuyuanjun.sonpick.ui.dialogs.LanWebDavPairingDialog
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
import com.liuyuanjun.sonpick.util.CarStrings
import com.liuyuanjun.sonpick.viewmodel.WebDavTestState
import com.liuyuanjun.sonpick.webdav.WebDavSmartInputParser

private enum class WebDavEditorMode {
  LIST,
  CREATE,
  EDIT
}

/**
 * List-First, Form-on-Demand configuration screen for Private Cloud (WebDAV) servers.
 *
 * UX rules:
 * - When saved servers already exist: defaults cleanly to the Server Overview list/grid (NO big form).
 * - When no servers exist yet, or when the user taps "+ New Config" / card "Edit" / Phone Scan:
 *   transitions smoothly to a focused single-purpose form view, and returns to the list after saving.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebDavConfigScreen(
  savedConfigs: List<WebDavConfig>,
  activeConfig: WebDavConfig?,
  testState: WebDavTestState,
  onVerifyConnectivity: (String, String, String) -> Unit,
  onResetTestState: () -> Unit,
  onSaveConfig: (WebDavConfig) -> Unit,
  onDeleteConfig: (String) -> Unit,
  onSetActiveConfig: (String) -> Unit,
  onBrowseRemoteFiles: () -> Unit = {},
  onClose: () -> Unit,
  embeddedInStage: Boolean = false,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current

  var editorMode by remember {
    mutableStateOf(if (savedConfigs.isEmpty()) WebDavEditorMode.CREATE else WebDavEditorMode.LIST)
  }
  var editingId by remember { mutableStateOf<String?>(null) }
  var serverName by remember { mutableStateOf("") }
  var serverUrl by remember { mutableStateOf("") }
  var username by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var isAutoConnect by remember { mutableStateOf(true) }
  var showLanPairingDialog by remember { mutableStateOf(false) }
  var testedServerName by remember { mutableStateOf<String?>(null) }
  var feedbackMessage by remember { mutableStateOf<String?>(null) }
  var pendingDeleteConfig by remember { mutableStateOf<WebDavConfig?>(null) }

  // Keep state consistent if savedConfigs changes (e.g. last server deleted)
  LaunchedEffect(savedConfigs) {
    if (savedConfigs.isEmpty()) {
      if (editorMode != WebDavEditorMode.CREATE || editingId != null) {
        editorMode = WebDavEditorMode.CREATE
        editingId = null
        serverName = ""
        serverUrl = ""
        username = ""
        password = ""
        isAutoConnect = true
      }
    } else if (editorMode == WebDavEditorMode.EDIT) {
      val stillExists = editingId != null && savedConfigs.any { it.id == editingId }
      if (!stillExists) {
        editorMode = WebDavEditorMode.LIST
        editingId = null
      }
    }
  }

  val effectiveMode = if (savedConfigs.isEmpty()) WebDavEditorMode.CREATE else editorMode

  val onReturnToList: () -> Unit = {
    focusManager.clearFocus()
    editorMode = WebDavEditorMode.LIST
    editingId = null
    testedServerName = null
    onResetTestState()
  }

  val onNavigateBack: () -> Unit = {
    if (effectiveMode != WebDavEditorMode.LIST && savedConfigs.isNotEmpty()) {
      onReturnToList()
    } else {
      onClose()
    }
  }

  BackHandler(onBack = onNavigateBack)

  val onStartCreateNew: () -> Unit = {
    focusManager.clearFocus()
    editorMode = WebDavEditorMode.CREATE
    editingId = null
    serverName = ""
    serverUrl = ""
    username = ""
    password = ""
    isAutoConnect = true
    testedServerName = null
    onResetTestState()
  }

  val onStartEditServer: (WebDavConfig) -> Unit = { config ->
    focusManager.clearFocus()
    editorMode = WebDavEditorMode.EDIT
    editingId = config.id
    serverName = config.name
    serverUrl = config.url
    username = config.username
    password = config.password
    isAutoConnect = config.isAutoConnect
    testedServerName = config.name
    onResetTestState()
  }

  val onSmartPasteFromClipboard: () -> Unit = {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val clipText = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
      ?.getItemAt(0)?.coerceToText(context)?.toString()
    val parsed = WebDavSmartInputParser.parseClipboardText(clipText)
    if (!parsed.hasAnyField) {
      feedbackMessage = CarStrings.get(
        R.string.webdav_smart_paste_empty_toast,
        "No valid WebDAV address found in clipboard"
      )
    } else {
      if (parsed.url.isNotBlank()) serverUrl = parsed.url
      if (parsed.username.isNotBlank()) username = parsed.username
      if (parsed.password.isNotBlank()) password = parsed.password
      if ((serverName.isBlank() || effectiveMode == WebDavEditorMode.CREATE) && parsed.suggestedName.isNotBlank()) {
        serverName = parsed.suggestedName
      }
      onResetTestState()
      feedbackMessage = CarStrings.get(
        R.string.webdav_smart_paste_success_toast,
        "Auto-filled WebDAV fields from clipboard"
      )
    }
  }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .background(CarBg)
      .then(if (!embeddedInStage) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
      .testTag("webdav_config_screen")
  ) {
    val isWideScreen = maxWidth >= 680.dp
    val isNarrowPhone = maxWidth < 480.dp

    val headerTitle = when {
      effectiveMode == WebDavEditorMode.EDIT -> stringResource(R.string.webdav_form_edit_title)
      effectiveMode == WebDavEditorMode.CREATE && savedConfigs.isNotEmpty() -> stringResource(R.string.webdav_action_new_config)
      else -> stringResource(R.string.webdav_config_title)
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(
          horizontal = if (isNarrowPhone) CarUiTokens.PageHorizontalPaddingCompact else CarUiTokens.PageHorizontalPaddingWide,
          vertical = CarUiTokens.PageVerticalPadding
        )
    ) {
      // 1. Unified Secondary Single-Row Header (44dp with level-up back arrow)
      CarSubScreenHeader(
        title = headerTitle,
        icon = Icons.Default.Cloud,
        iconTint = CarCyan,
        showBackArrow = true,
        onBack = onNavigateBack,
        backButtonTestTag = "webdav_config_back_btn",
        showCloseButton = false,
        actions = if (isWideScreen) {
          {
            ConfigHeaderActions(
              effectiveMode = effectiveMode,
              hasSavedConfigs = savedConfigs.isNotEmpty(),
              onLanPhoneScan = { showLanPairingDialog = true },
              onBrowseRemoteFiles = onBrowseRemoteFiles,
              onNewServer = onStartCreateNew,
              onBackToList = onReturnToList
            )
          }
        } else {
          null
        }
      )

      if (!isWideScreen) {
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          ConfigHeaderActions(
            effectiveMode = effectiveMode,
            hasSavedConfigs = savedConfigs.isNotEmpty(),
            onLanPhoneScan = { showLanPairingDialog = true },
            onBrowseRemoteFiles = onBrowseRemoteFiles,
            onNewServer = onStartCreateNew,
            onBackToList = onReturnToList
          )
        }
      }

      Spacer(modifier = Modifier.height(CarUiTokens.SectionSpacing))

      // 2. Main Content: List-First Overview vs On-Demand Focused Editor Form
      when (effectiveMode) {
        WebDavEditorMode.LIST -> {
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f)
              .testTag("webdav_config_scroll_list"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
          ) {
            if (testState !is WebDavTestState.Idle) {
              item(key = "list_diagnostic_banner") {
                WebDavDiagnosticResultCard(
                  testState = testState,
                  testedServerName = testedServerName,
                  onBrowseRemoteFiles = onBrowseRemoteFiles,
                  onDismiss = {
                    onResetTestState()
                    testedServerName = null
                  }
                )
              }
            }

            item(key = "saved_configs_header") {
              SavedConfigsHeader(count = savedConfigs.size)
            }

            if (isWideScreen) {
              val rows = savedConfigs.chunked(2)
              items(rows, key = { row -> row.joinToString("_") { it.id } }) { rowConfigs ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  rowConfigs.forEach { config ->
                    SavedConfigCard(
                      config = config,
                      isCurrent = (activeConfig?.id == config.id),
                      onEdit = { onStartEditServer(config) },
                      onSetActive = { onSetActiveConfig(config.id) },
                      onTest = {
                        testedServerName = config.name
                        onVerifyConnectivity(config.url, config.username, config.password)
                      },
                      onBrowse = {
                        onSetActiveConfig(config.id)
                        onBrowseRemoteFiles()
                      },
                      onDelete = { pendingDeleteConfig = config },
                      modifier = Modifier.weight(1f)
                    )
                  }
                  if (rowConfigs.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                  }
                }
              }
            } else {
              items(savedConfigs, key = { it.id }) { config ->
                SavedConfigCard(
                  config = config,
                  isCurrent = (activeConfig?.id == config.id),
                  onEdit = { onStartEditServer(config) },
                  onSetActive = { onSetActiveConfig(config.id) },
                  onTest = {
                    testedServerName = config.name
                    onVerifyConnectivity(config.url, config.username, config.password)
                  },
                  onBrowse = {
                    onSetActiveConfig(config.id)
                    onBrowseRemoteFiles()
                  },
                  onDelete = { pendingDeleteConfig = config },
                  modifier = Modifier.fillMaxWidth()
                )
              }
            }
          }
        }

        WebDavEditorMode.CREATE, WebDavEditorMode.EDIT -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
            contentAlignment = Alignment.TopCenter
          ) {
            LazyColumn(
              modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .fillMaxHeight()
                .testTag("webdav_config_form_list"),
              verticalArrangement = Arrangement.spacedBy(10.dp),
              contentPadding = PaddingValues(bottom = 12.dp)
            ) {
              item(key = "webdav_editor_form") {
                WebDavConfigFormCard(
                  isEditing = (effectiveMode == WebDavEditorMode.EDIT && editingId != null),
                  isNarrowPhone = isNarrowPhone,
                  serverName = serverName,
                  onServerNameChange = { serverName = it },
                  serverUrl = serverUrl,
                  onServerUrlChange = { serverUrl = it },
                  username = username,
                  onUsernameChange = { username = it },
                  password = password,
                  onPasswordChange = { password = it },
                  isAutoConnect = isAutoConnect,
                  onAutoConnectChange = { isAutoConnect = it },
                  testState = testState,
                  onSmartPaste = onSmartPasteFromClipboard,
                  onVerify = {
                    val normalized = WebDavSmartInputParser.normalizeUrl(serverUrl)
                    if (normalized.isNotBlank()) serverUrl = normalized
                    testedServerName = serverName.trim().ifBlank { null }
                    onVerifyConnectivity(normalized.ifBlank { serverUrl.trim() }, username.trim(), password)
                  },
                  onSave = {
                    val normalized = WebDavSmartInputParser.normalizeUrl(serverUrl).ifBlank { serverUrl.trim() }
                    serverUrl = normalized
                    val targetId = if (effectiveMode == WebDavEditorMode.EDIT) editingId else null
                    val existingConfig = targetId?.let { id -> savedConfigs.find { it.id == id } }
                    val finalId = existingConfig?.id ?: targetId ?: "server_${System.currentTimeMillis()}"
                    val testedSuccess = testState as? WebDavTestState.Success

                    val newConfig = WebDavConfig(
                      id = finalId,
                      name = serverName.trim().ifBlank {
                        existingConfig?.name ?: CarStrings.get(R.string.webdav_default_server_name, "WebDAV Music Server")
                      },
                      url = normalized,
                      username = username.trim(),
                      password = password,
                      isAutoConnect = isAutoConnect,
                      prefetchBufferSeconds = existingConfig?.prefetchBufferSeconds ?: 15,
                      lastTestedLatencyMs = testedSuccess?.result?.latencyMs?.toInt()
                        ?: existingConfig?.lastTestedLatencyMs ?: -1,
                      lastTestedStatus = testedSuccess?.result?.title
                        ?: existingConfig?.lastTestedStatus
                        ?: CarStrings.get(R.string.webdav_form_saved_status, "Saved"),
                      lastTestedSuccess = if (testedSuccess != null) true else (existingConfig?.lastTestedSuccess ?: false),
                      lastConnectedTime = if (testedSuccess != null) System.currentTimeMillis()
                        else (existingConfig?.lastConnectedTime ?: 0L),
                      isDefault = existingConfig?.isDefault ?: true
                    )
                    onSaveConfig(newConfig)
                    editorMode = WebDavEditorMode.LIST
                    editingId = null
                    testedServerName = null
                    onResetTestState()
                    feedbackMessage = if (existingConfig != null) {
                      CarStrings.format(R.string.webdav_form_updated_toast, "Updated \"%1\$s\" configuration", newConfig.name)
                    } else {
                      CarStrings.get(R.string.webdav_form_saved_toast, "Configuration saved and set as active cloud server")
                    }
                  }
                )
              }

              if (testState !is WebDavTestState.Idle) {
                item(key = "form_diagnostic_card") {
                  WebDavDiagnosticResultCard(
                    testState = testState,
                    testedServerName = testedServerName,
                    onBrowseRemoteFiles = onBrowseRemoteFiles,
                    onDismiss = {
                      onResetTestState()
                      testedServerName = null
                    }
                  )
                }
              }
            }
          }
        }
      }
    }

    // Floating 3s Auto-Dismiss Toast (never compresses layout)
    CarAutoDismissToast(
      message = feedbackMessage,
      accentColor = CarGreen,
      onDismiss = { feedbackMessage = null },
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = 56.dp, start = 20.dp, end = 20.dp)
    )
  }

  pendingDeleteConfig?.let { target ->
    CarDialogContainer(
      onDismissRequest = { pendingDeleteConfig = null },
      maxWidth = 440.dp,
      modifier = Modifier.testTag("confirm_delete_config_dialog"),
      title = {
        Text(
          text = stringResource(R.string.webdav_delete_config_title),
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
      },
      actions = {
        TextButton(
          onClick = { pendingDeleteConfig = null },
          modifier = Modifier
            .heightIn(min = 44.dp)
            .testTag("cancel_delete_config_btn")
        ) {
          Text(stringResource(R.string.common_cancel), color = CarTextSecondary, fontWeight = FontWeight.Medium)
        }
        Button(
          onClick = {
            val deletingId = target.id
            val deletingName = target.name
            pendingDeleteConfig = null
            onDeleteConfig(deletingId)
            feedbackMessage = CarStrings.format(
              R.string.webdav_deleted_config_toast,
              "Deleted \"%1\$s\" configuration",
              deletingName
            )
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = CarRed,
            contentColor = Color.White
          ),
          shape = CarUiTokens.ChipShape,
          modifier = Modifier
            .heightIn(min = 44.dp)
            .testTag("confirm_delete_config_btn")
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
          text = stringResource(R.string.webdav_delete_config_detail, target.url),
          fontSize = 12.sp,
          color = CarTextSecondary,
          lineHeight = 18.sp
        )
      }
    }
  }

  if (showLanPairingDialog) {
    LanWebDavPairingDialog(
      onConfigReceived = { payload ->
        if (effectiveMode == WebDavEditorMode.LIST) {
          editorMode = WebDavEditorMode.CREATE
          editingId = null
          serverName = ""
          username = ""
          password = ""
          isAutoConnect = true
        }
        serverUrl = payload.url
        if (payload.name.isNotBlank()) serverName = payload.name
        if (payload.username.isNotBlank()) username = payload.username
        if (payload.password.isNotBlank()) password = payload.password
        onResetTestState()
        showLanPairingDialog = false
        feedbackMessage = CarStrings.get(
          R.string.webdav_lan_scan_received_toast,
          "Received WebDAV config from phone. Tap Test or Save."
        )
      },
      onDismiss = { showLanPairingDialog = false }
    )
  }
}

@Composable
private fun ConfigHeaderActions(
  effectiveMode: WebDavEditorMode,
  hasSavedConfigs: Boolean,
  onLanPhoneScan: () -> Unit,
  onBrowseRemoteFiles: () -> Unit,
  onNewServer: () -> Unit,
  onBackToList: () -> Unit
) {
  val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

  CarHeaderActionButton(
    label = stringResource(R.string.webdav_lan_scan_btn),
    icon = Icons.Default.QrCode2,
    containerColor = CarAmber.copy(alpha = 0.20f),
    contentColor = CarAmber,
    borderColor = CarAmber.copy(alpha = 0.65f),
    onClick = onLanPhoneScan,
    testTag = "webdav_lan_scan_btn"
  )

  if (effectiveMode == WebDavEditorMode.LIST) {
    CarHeaderActionButton(
      label = stringResource(R.string.webdav_action_cloud_library),
      icon = Icons.Default.Folder,
      containerColor = CarSurfaceVariant,
      contentColor = CarCyan,
      borderColor = CarBorder,
      onClick = onBrowseRemoteFiles,
      testTag = "open_browser_from_config_btn"
    )

    CarHeaderActionButton(
      label = stringResource(R.string.webdav_action_new_config),
      icon = Icons.Default.Add,
      containerColor = CarCyan,
      contentColor = onPrimaryColor,
      onClick = onNewServer,
      testTag = "webdav_new_server_btn"
    )
  } else if (hasSavedConfigs) {
    CarHeaderActionButton(
      label = stringResource(R.string.webdav_back_to_list_btn),
      icon = Icons.AutoMirrored.Filled.ArrowBack,
      containerColor = CarSurfaceVariant,
      contentColor = CarTextPrimary,
      borderColor = CarBorder,
      onClick = onBackToList,
      testTag = "webdav_cancel_edit_btn"
    )
  } else {
    CarHeaderActionButton(
      label = stringResource(R.string.webdav_action_cloud_library),
      icon = Icons.Default.Folder,
      containerColor = CarCyan.copy(alpha = 0.18f),
      contentColor = CarCyan,
      borderColor = CarCyan.copy(alpha = 0.7f),
      onClick = onBrowseRemoteFiles,
      testTag = "open_browser_from_config_btn"
    )
  }
}

@Composable
private fun SavedConfigsHeader(count: Int) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Default.CloudDone, contentDescription = null, tint = CarCyan, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = stringResource(R.string.webdav_saved_header_title),
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = CarTextPrimary
      )
    }

    Text(
      text = stringResource(R.string.webdav_saved_header_count, count),
      fontSize = 11.5.sp,
      fontWeight = FontWeight.Medium,
      color = CarTextSecondary
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedConfigCard(
  config: WebDavConfig,
  isCurrent: Boolean,
  onEdit: () -> Unit,
  onSetActive: () -> Unit,
  onTest: () -> Unit,
  onBrowse: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .clip(CarUiTokens.ContainerShape)
      .background(if (isCurrent) CarSurfaceVariant.copy(alpha = 0.92f) else CarSurface)
      .border(
        width = if (isCurrent) 1.3.dp else 0.9.dp,
        color = if (isCurrent) CarCyan.copy(alpha = 0.85f) else CarBorder,
        shape = CarUiTokens.ContainerShape
      )
      .padding(14.dp)
      .testTag("saved_server_${config.id}"),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    // Top Identity Row: Icon + Name + Primary & Latency Badges
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f)
      ) {
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (isCurrent) CarCyan.copy(alpha = 0.18f) else CarSurfaceVariant),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = if (isCurrent) Icons.Default.CloudDone else Icons.Default.Cloud,
            contentDescription = null,
            tint = if (isCurrent) CarCyan else CarTextSecondary,
            modifier = Modifier.size(18.dp)
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = config.name,
          fontSize = 14.5.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        if (config.lastTestedLatencyMs > 0) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .background((if (config.lastTestedSuccess) CarGreen else CarAmber).copy(alpha = 0.16f))
              .padding(horizontal = 6.dp, vertical = 2.dp)
          ) {
            Text(
              text = "${config.lastTestedLatencyMs}ms",
              fontSize = 10.sp,
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Bold,
              color = if (config.lastTestedSuccess) CarGreen else CarAmber
            )
          }
        }

        if (isCurrent) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .background(CarCyan.copy(alpha = 0.20f))
              .padding(horizontal = 7.dp, vertical = 2.dp)
          ) {
            Text(
              text = stringResource(R.string.webdav_badge_primary),
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = CarCyan
            )
          }
        }
      }
    }

    // Server URL & Account Metadata
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(CarUiTokens.ChipShape)
        .background(CarBg.copy(alpha = 0.55f))
        .border(0.6.dp, CarBorder.copy(alpha = 0.65f), CarUiTokens.ChipShape)
        .padding(horizontal = 10.dp, vertical = 7.dp),
      verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
      Text(
        text = config.url,
        fontSize = 11.5.sp,
        fontFamily = FontFamily.Monospace,
        color = CarTextPrimary.copy(alpha = 0.9f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        val anonymousLabel = stringResource(R.string.webdav_card_anonymous)
        Text(
          text = stringResource(
            R.string.webdav_card_account_line,
            config.username.ifBlank { anonymousLabel },
            config.maskedPassword()
          ),
          fontSize = 10.5.sp,
          color = CarTextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(
            if (config.isAutoConnect) R.string.webdav_card_autoconnect_on else R.string.webdav_card_autoconnect_off
          ),
          fontSize = 10.sp,
          fontWeight = FontWeight.Medium,
          color = if (config.isAutoConnect) CarGreen.copy(alpha = 0.9f) else CarTextMuted
        )
      }
    }

    // Action Bar: Tactile automotive action pills + Delete
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      FlowRow(
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        if (!isCurrent) {
          ServerCardActionPill(
            label = stringResource(R.string.webdav_card_set_default),
            icon = Icons.Default.CheckCircle,
            tint = CarCyan,
            onClick = onSetActive,
            testTag = "set_active_saved_server_${config.id}"
          )
        }

        ServerCardActionPill(
          label = stringResource(R.string.webdav_card_browse),
          icon = Icons.Default.Folder,
          tint = CarCyan,
          onClick = onBrowse,
          testTag = "browse_saved_server_${config.id}"
        )

        ServerCardActionPill(
          label = stringResource(R.string.webdav_card_test),
          icon = Icons.Default.NetworkCheck,
          tint = CarAmber,
          onClick = onTest,
          testTag = "test_saved_server_${config.id}"
        )

        ServerCardActionPill(
          label = stringResource(R.string.common_edit),
          icon = Icons.Default.Edit,
          tint = CarTextPrimary,
          onClick = onEdit,
          testTag = "edit_saved_server_${config.id}"
        )
      }

      Spacer(modifier = Modifier.width(6.dp))

      IconButton(
        onClick = onDelete,
        modifier = Modifier
          .size(40.dp)
          .clip(CarUiTokens.ChipShape)
          .background(CarRed.copy(alpha = 0.12f))
          .testTag("delete_saved_server_${config.id}")
      ) {
        Icon(
          imageVector = Icons.Default.Delete,
          contentDescription = stringResource(R.string.webdav_card_delete_cd),
          tint = CarRed,
          modifier = Modifier.size(18.dp)
        )
      }
    }
  }
}

@Composable
private fun ServerCardActionPill(
  label: String,
  icon: ImageVector,
  tint: Color,
  onClick: () -> Unit,
  testTag: String
) {
  Box(
    modifier = Modifier
      .defaultMinSize(minHeight = 40.dp)
      .clip(CarUiTokens.ChipShape)
      .background(tint.copy(alpha = 0.12f))
      .border(0.7.dp, tint.copy(alpha = 0.35f), CarUiTokens.ChipShape)
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 6.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(14.dp)
      )
      Text(
        text = label,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = tint,
        maxLines = 1
      )
    }
  }
}
