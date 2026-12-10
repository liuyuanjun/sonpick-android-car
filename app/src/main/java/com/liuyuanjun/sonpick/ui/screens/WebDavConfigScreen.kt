package com.liuyuanjun.sonpick.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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

/**
 * Interactive WebDAV URL format template (on-demand via URL `?` button; clicking applies token).
 */
private data class WebDavFormatAction(
  val label: String,
  val hint: String,
  val token: String
)

/**
 * Full persistent configuration screen for Private Cloud servers with real connectivity test.
 * Adaptive across 1024x600 car screens (2-column) and Android 11 phones (stacked).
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
  BackHandler(onBack = onClose)

  val context = LocalContext.current
  val focusManager = LocalFocusManager.current

  val initialTarget = activeConfig ?: savedConfigs.firstOrNull()
  var isCreatingNew by remember { mutableStateOf(initialTarget == null) }
  var editingId by remember { mutableStateOf<String?>(initialTarget?.id) }
  var serverName by remember { mutableStateOf(initialTarget?.name ?: "") }
  var serverUrl by remember { mutableStateOf(initialTarget?.url ?: "") }
  var username by remember { mutableStateOf(initialTarget?.username ?: "") }
  var password by remember { mutableStateOf(initialTarget?.password ?: "") }
  var isAutoConnect by remember { mutableStateOf(initialTarget?.isAutoConnect ?: true) }
  var passwordVisible by remember { mutableStateOf(false) }
  var showUrlFormatHelp by remember { mutableStateOf(false) }
  var showLanPairingDialog by remember { mutableStateOf(false) }

  LaunchedEffect(activeConfig, savedConfigs) {
    if (!isCreatingNew) {
      val currentEditing = editingId?.let { id -> savedConfigs.find { it.id == id } }
      if (currentEditing == null) {
        val fallback = activeConfig ?: savedConfigs.firstOrNull()
        if (fallback != null) {
          editingId = fallback.id
          serverName = fallback.name
          serverUrl = fallback.url
          username = fallback.username
          password = fallback.password
          isAutoConnect = fallback.isAutoConnect
        } else {
          isCreatingNew = true
          editingId = null
        }
      }
    }
  }

  var feedbackMessage by remember { mutableStateOf<String?>(null) }
  var pendingDeleteConfig by remember { mutableStateOf<WebDavConfig?>(null) }

  val textFieldColors = OutlinedTextFieldDefaults.colors(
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

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .background(CarBg)
      .then(if (!embeddedInStage) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
      .testTag("webdav_config_screen")
  ) {
    val isWideScreen = maxWidth >= 680.dp
    val isNarrowPhone = maxWidth < 480.dp

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(
          horizontal = if (isNarrowPhone) CarUiTokens.PageHorizontalPaddingCompact else CarUiTokens.PageHorizontalPaddingWide,
          vertical = CarUiTokens.PageVerticalPadding
        )
    ) {
      val onResetForNewServer: () -> Unit = {
        isCreatingNew = true
        editingId = null
        serverName = ""
        serverUrl = ""
        username = ""
        password = ""
        isAutoConnect = true
        onResetTestState()
        feedbackMessage = CarStrings.get(R.string.webdav_form_cleared_toast, "Form cleared. Enter new WebDAV server details.")
      }

      // 1. Unified Secondary Single-Row Header (44dp with level-up back arrow)
      CarSubScreenHeader(
        title = stringResource(R.string.webdav_config_title),
        icon = Icons.Default.Cloud,
        iconTint = CarCyan,
        showBackArrow = true,
        onBack = onClose,
        backButtonTestTag = "webdav_config_back_btn",
        showCloseButton = false,
        actions = if (isWideScreen) {
          {
            ConfigHeaderActions(
              onLanPhoneScan = { showLanPairingDialog = true },
              onBrowseRemoteFiles = onBrowseRemoteFiles,
              onNewServer = onResetForNewServer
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
            onLanPhoneScan = { showLanPairingDialog = true },
            onBrowseRemoteFiles = onBrowseRemoteFiles,
            onNewServer = onResetForNewServer
          )
        }
      }

      Spacer(modifier = Modifier.height(CarUiTokens.SectionSpacing))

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
          if ((serverName.isBlank() || isCreatingNew) && parsed.suggestedName.isNotBlank()) {
            serverName = parsed.suggestedName
          }
          onResetTestState()
          feedbackMessage = CarStrings.get(
            R.string.webdav_smart_paste_success_toast,
            "Auto-filled WebDAV fields from clipboard"
          )
        }
      }

      val formSection: LazyListScope.() -> Unit = {
        // Configuration Form Card (starts directly at top — zero static guide card clutter)
        item {
          val formatActions = listOf(
            WebDavFormatAction(
              label = stringResource(R.string.webdav_guide_synology_label),
              hint = stringResource(R.string.webdav_guide_synology_hint),
              token = ":5006/"
            ),
            WebDavFormatAction(
              label = "Alist",
              hint = stringResource(R.string.webdav_guide_alist_hint),
              token = ":5244/dav"
            ),
            WebDavFormatAction(
              label = stringResource(R.string.webdav_guide_jianguoyun_label),
              hint = "https://dav.jianguoyun.com/dav/",
              token = "https://dav.jianguoyun.com/dav/"
            ),
            WebDavFormatAction(
              label = "Nextcloud",
              hint = stringResource(R.string.webdav_guide_nextcloud_hint),
              token = "/remote.php/dav/files/"
            )
          )

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(CarSurface)
              .border(1.dp, CarBorder, RoundedCornerShape(12.dp))
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = stringResource(
                  if (!isCreatingNew && editingId != null) R.string.webdav_form_edit_title else R.string.webdav_form_new_title
                ),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = CarTextPrimary,
                modifier = Modifier.weight(1f)
              )

              Row(
                modifier = Modifier
                  .height(34.dp)
                  .clip(CarUiTokens.ChipShape)
                  .background(CarCyan.copy(alpha = 0.16f))
                  .border(0.9.dp, CarCyan.copy(alpha = 0.55f), CarUiTokens.ChipShape)
                  .clickable(onClick = onSmartPasteFromClipboard)
                  .padding(horizontal = 10.dp)
                  .testTag("webdav_smart_paste_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.ContentPaste,
                  contentDescription = null,
                  tint = CarCyan,
                  modifier = Modifier.size(14.dp)
                )
                Text(
                  text = stringResource(R.string.webdav_smart_paste_btn),
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = CarCyan
                )
              }
            }

            OutlinedTextField(
              value = serverName,
              onValueChange = { serverName = it },
              label = { Text(stringResource(R.string.webdav_form_name_label)) },
              placeholder = { Text(stringResource(R.string.webdav_form_name_hint)) },
              leadingIcon = {
                Icon(Icons.Default.Settings, contentDescription = null, tint = CarCyan, modifier = Modifier.size(18.dp))
              },
              singleLine = true,
              textStyle = TextStyle(color = CarTextPrimary, fontSize = 14.sp),
              colors = textFieldColors,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("webdav_config_name_input")
            )

            Box(modifier = Modifier.fillMaxWidth()) {
              OutlinedTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it },
                label = { Text(stringResource(R.string.webdav_form_url_label)) },
                placeholder = { Text(stringResource(R.string.webdav_form_url_hint)) },
                leadingIcon = {
                  Icon(Icons.Default.Cloud, contentDescription = null, tint = CarCyan, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                  Box {
                    IconButton(
                      onClick = { showUrlFormatHelp = true },
                      modifier = Modifier.testTag("webdav_url_help_btn")
                    ) {
                      Icon(
                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = stringResource(R.string.webdav_url_help_cd),
                        tint = CarAmber,
                        modifier = Modifier.size(18.dp)
                      )
                    }
                    DropdownMenu(
                      expanded = showUrlFormatHelp,
                      onDismissRequest = { showUrlFormatHelp = false },
                      modifier = Modifier.background(CarSurface)
                    ) {
                      Text(
                        text = stringResource(R.string.webdav_url_help_title),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CarAmber,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                      )
                      formatActions.forEach { action ->
                        DropdownMenuItem(
                          text = {
                            Column {
                              Text(
                                text = action.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CarCyan
                              )
                              Text(
                                text = action.hint,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = CarTextMuted
                              )
                            }
                          },
                          onClick = {
                            serverUrl = WebDavSmartInputParser.applyQuickToken(serverUrl, action.token)
                            if (serverName.isBlank()) {
                              serverName = action.label
                            }
                            showUrlFormatHelp = false
                          }
                        )
                      }
                    }
                  }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                singleLine = true,
                textStyle = TextStyle(color = CarTextPrimary, fontSize = 14.sp),
                colors = textFieldColors,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("webdav_config_url_input")
              )
            }

            // Compact Quick URL Prefix / Port Completion Chips (eliminates painful symbol typing on car head units)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              listOf("https://", "http://192.168.", ":5006/", ":5244/dav").forEach { token ->
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(CarSurfaceVariant)
                    .border(0.8.dp, CarBorder, RoundedCornerShape(7.dp))
                    .clickable {
                      serverUrl = WebDavSmartInputParser.applyQuickToken(serverUrl, token)
                    }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
                    .testTag("webdav_quick_token_$token")
                ) {
                  Text(
                    text = token,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = CarCyan
                  )
                }
              }
            }

            // Username & Password: side-by-side on wide screens, stacked on narrow portrait phones
            if (isNarrowPhone) {
              OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text(stringResource(R.string.webdav_form_user_label)) },
                placeholder = { Text(stringResource(R.string.webdav_form_user_hint)) },
                leadingIcon = {
                  Icon(Icons.Default.Person, contentDescription = null, tint = CarCyan, modifier = Modifier.size(18.dp))
                },
                singleLine = true,
                textStyle = TextStyle(color = CarTextPrimary, fontSize = 14.sp),
                colors = textFieldColors,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("webdav_config_username_input")
              )

              OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(stringResource(R.string.webdav_form_pass_label)) },
                placeholder = { Text(stringResource(R.string.webdav_form_pass_hint)) },
                leadingIcon = {
                  Icon(Icons.Default.Lock, contentDescription = null, tint = CarCyan, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                  IconButton(
                    onClick = { passwordVisible = !passwordVisible },
                    modifier = Modifier.testTag("webdav_toggle_password_btn")
                  ) {
                    Icon(
                      imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                      contentDescription = stringResource(
                        if (passwordVisible) R.string.webdav_config_hide_password else R.string.webdav_config_show_password
                      ),
                      tint = CarTextSecondary,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                singleLine = true,
                textStyle = TextStyle(color = CarTextPrimary, fontSize = 14.sp),
                colors = textFieldColors,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("webdav_config_password_input")
              )
            } else {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                OutlinedTextField(
                  value = username,
                  onValueChange = { username = it },
                  label = { Text(stringResource(R.string.webdav_form_user_label)) },
                  placeholder = { Text(stringResource(R.string.webdav_form_user_hint)) },
                  leadingIcon = {
                    Icon(Icons.Default.Person, contentDescription = null, tint = CarCyan, modifier = Modifier.size(18.dp))
                  },
                  singleLine = true,
                  textStyle = TextStyle(color = CarTextPrimary, fontSize = 14.sp),
                  colors = textFieldColors,
                  modifier = Modifier
                    .weight(1f)
                    .testTag("webdav_config_username_input")
                )

                OutlinedTextField(
                  value = password,
                  onValueChange = { password = it },
                  label = { Text(stringResource(R.string.webdav_form_pass_label)) },
                  placeholder = { Text(stringResource(R.string.webdav_form_pass_hint)) },
                  leadingIcon = {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = CarCyan, modifier = Modifier.size(18.dp))
                  },
                  trailingIcon = {
                    IconButton(
                      onClick = { passwordVisible = !passwordVisible },
                      modifier = Modifier.testTag("webdav_toggle_password_btn")
                    ) {
                      Icon(
                        imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = stringResource(
                          if (passwordVisible) R.string.webdav_config_hide_password else R.string.webdav_config_show_password
                        ),
                        tint = CarTextSecondary,
                        modifier = Modifier.size(18.dp)
                      )
                    }
                  },
                  visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                  keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                  singleLine = true,
                  textStyle = TextStyle(color = CarTextPrimary, fontSize = 14.sp),
                  colors = textFieldColors,
                  modifier = Modifier
                    .weight(1f)
                    .testTag("webdav_config_password_input")
                )
              }
            }

            // Auto-connect switch
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(CarSurfaceVariant)
                .padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  stringResource(R.string.webdav_config_autoconnect_title),
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  color = CarTextPrimary
                )
                Text(
                  stringResource(R.string.webdav_config_autoconnect_desc),
                  fontSize = 10.sp,
                  color = CarTextMuted
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Switch(
                checked = isAutoConnect,
                onCheckedChange = { isAutoConnect = it },
                colors = SwitchDefaults.colors(
                  checkedThumbColor = CarCyan,
                  checkedTrackColor = CarCyan.copy(alpha = 0.3f),
                  uncheckedThumbColor = CarTextMuted,
                  uncheckedTrackColor = CarBorder
                ),
                modifier = Modifier.testTag("webdav_autoconnect_switch")
              )
            }

            // Action Buttons: Verify and Save
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Button(
                onClick = {
                  focusManager.clearFocus()
                  val normalized = WebDavSmartInputParser.normalizeUrl(serverUrl)
                  if (normalized.isNotBlank()) serverUrl = normalized
                  onVerifyConnectivity(normalized.ifBlank { serverUrl.trim() }, username.trim(), password)
                },
                enabled = testState !is WebDavTestState.Testing && serverUrl.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                  containerColor = CarAmber,
                  contentColor = Color(0xFF140D04)
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("webdav_verify_connectivity_btn")
              ) {
                if (testState is WebDavTestState.Testing) {
                  CircularProgressIndicator(
                    color = Color(0xFF140D04),
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    stringResource(R.string.webdav_config_testing_btn),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color(0xFF140D04)
                  )
                } else {
                  Icon(imageVector = Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    stringResource(R.string.webdav_config_test_btn),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color(0xFF140D04)
                  )
                }
              }

              Button(
                onClick = {
                  focusManager.clearFocus()
                  val normalized = WebDavSmartInputParser.normalizeUrl(serverUrl).ifBlank { serverUrl.trim() }
                  serverUrl = normalized
                  val targetId = editingId
                    ?: if (!isCreatingNew) (activeConfig?.id ?: savedConfigs.firstOrNull()?.id) else null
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
                  isCreatingNew = false
                  editingId = finalId
                  feedbackMessage = if (existingConfig != null) {
                    CarStrings.format(R.string.webdav_form_updated_toast, "Updated \"%1\$s\" configuration", newConfig.name)
                  } else {
                    CarStrings.get(R.string.webdav_form_saved_toast, "Configuration saved and set as active cloud server")
                  }
                },
                enabled = serverUrl.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                  containerColor = CarCyan,
                  contentColor = Color(0xFF04141B)
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("webdav_save_config_btn")
              ) {
                Icon(imageVector = Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(
                    if (!isCreatingNew && editingId != null) R.string.webdav_form_save_changes else R.string.webdav_form_save_config
                  ),
                  fontWeight = FontWeight.Bold,
                  fontSize = 13.sp,
                  color = Color(0xFF04141B)
                )
              }
            }
          }
        }

        // Connectivity Diagnostic Result Card
        item {
          AnimatedVisibility(
            visible = testState !is WebDavTestState.Idle,
            enter = fadeIn() + slideInVertically()
          ) {
            when (testState) {
              is WebDavTestState.Testing -> {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(CarSurface)
                    .border(1.dp, CarCyan.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(14.dp)
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = CarCyan, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                      Text(
                        stringResource(R.string.webdav_test_checking_title),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = CarCyan
                      )
                      Text(
                        stringResource(R.string.webdav_test_checking_desc),
                        fontSize = 11.sp,
                        color = CarTextSecondary
                      )
                    }
                  }
                }
              }

              is WebDavTestState.Success -> {
                val res = testState.result
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF082417))
                    .border(1.dp, CarGreen, RoundedCornerShape(10.dp))
                    .padding(14.dp)
                    .testTag("webdav_test_success_card"),
                  verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CarGreen, modifier = Modifier.size(22.dp))
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(res.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CarGreen)
                    }

                    Box(
                      modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(CarGreen.copy(alpha = 0.25f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                      Text("${res.latencyMs} ms", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CarGreen)
                    }
                  }

                  Text(res.detailMessage, fontSize = 12.sp, color = CarTextPrimary)

                  Spacer(modifier = Modifier.height(2.dp))

                  Button(
                    onClick = onBrowseRemoteFiles,
                    colors = ButtonDefaults.buttonColors(
                      containerColor = CarCyan,
                      contentColor = Color(0xFF04141B)
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                      .heightIn(min = 44.dp)
                      .testTag("jump_to_browse_btn")
                  ) {
                    Icon(imageVector = Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      stringResource(R.string.webdav_test_open_library_btn),
                      fontWeight = FontWeight.Bold,
                      fontSize = 12.sp,
                      color = Color(0xFF04141B)
                    )
                  }
                }
              }

              is WebDavTestState.Error -> {
                val res = testState.result
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF2E0D0D))
                    .border(1.dp, CarRed, RoundedCornerShape(10.dp))
                    .padding(14.dp)
                    .testTag("webdav_test_error_card"),
                  verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(Icons.Default.Error, contentDescription = null, tint = CarRed, modifier = Modifier.size(22.dp))
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(res.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CarRed)
                    }

                    if (res.latencyMs > 0) {
                      Text(
                        stringResource(R.string.webdav_test_elapsed_ms, res.latencyMs),
                        fontSize = 11.sp,
                        color = CarTextSecondary
                      )
                    }
                  }

                  Text(res.detailMessage, fontSize = 12.sp, color = CarTextPrimary)

                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, tint = CarAmber, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      stringResource(R.string.webdav_test_troubleshoot_tip),
                      fontSize = 10.sp,
                      color = CarAmber
                    )
                  }
                }
              }

              else -> {}
            }
          }
        }
      }

      if (isWideScreen) {
        // Two Columns on Wide Automotive / Tablet Displays
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
          LazyColumn(
            modifier = Modifier
              .weight(0.60f)
              .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
          ) {
            formSection()
          }

          Column(
            modifier = Modifier
              .weight(0.40f)
              .fillMaxHeight()
              .clip(RoundedCornerShape(12.dp))
              .background(CarSurface)
              .border(1.dp, CarBorder, RoundedCornerShape(12.dp))
              .padding(14.dp)
          ) {
            SavedConfigsHeader(count = savedConfigs.size)
            Spacer(modifier = Modifier.height(10.dp))
            if (savedConfigs.isEmpty()) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(1f),
                contentAlignment = Alignment.Center
              ) {
                Text(stringResource(R.string.webdav_saved_empty_wide), fontSize = 12.sp, color = CarTextMuted)
              }
            } else {
              LazyColumn(
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                items(savedConfigs, key = { it.id }) { config ->
                  SavedConfigCard(
                    config = config,
                    isCurrent = (activeConfig?.id == config.id),
                    isEditing = (!isCreatingNew && editingId == config.id),
                    onEdit = {
                      isCreatingNew = false
                      editingId = config.id
                      serverName = config.name
                      serverUrl = config.url
                      username = config.username
                      password = config.password
                      isAutoConnect = config.isAutoConnect
                      onResetTestState()
                      feedbackMessage = CarStrings.format(R.string.webdav_editing_toast, "Editing: %1\$s", config.name)
                    },
                    onSetActive = { onSetActiveConfig(config.id) },
                    onTest = { onVerifyConnectivity(config.url, config.username, config.password) },
                    onBrowse = {
                      onSetActiveConfig(config.id)
                      onBrowseRemoteFiles()
                    },
                    onDelete = { pendingDeleteConfig = config }
                  )
                }
              }
            }
          }
        }
      } else {
        // Single Stacked Scrollable Column on Portrait Phones
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .testTag("webdav_config_scroll_list"),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          contentPadding = PaddingValues(bottom = 12.dp)
        ) {
          formSection()

          item {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(CarSurface)
                .border(1.dp, CarBorder, RoundedCornerShape(12.dp))
                .padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              SavedConfigsHeader(count = savedConfigs.size)
              if (savedConfigs.isEmpty()) {
                Text(
                  text = stringResource(R.string.webdav_saved_empty_narrow),
                  fontSize = 12.sp,
                  color = CarTextMuted,
                  modifier = Modifier.padding(vertical = 12.dp)
                )
              }
            }
          }

          items(savedConfigs, key = { it.id }) { config ->
            SavedConfigCard(
              config = config,
              isCurrent = (activeConfig?.id == config.id),
              isEditing = (!isCreatingNew && editingId == config.id),
              onEdit = {
                isCreatingNew = false
                editingId = config.id
                serverName = config.name
                serverUrl = config.url
                username = config.username
                password = config.password
                isAutoConnect = config.isAutoConnect
                onResetTestState()
                feedbackMessage = CarStrings.format(R.string.webdav_editing_toast, "Editing: %1\$s", config.name)
              },
              onSetActive = { onSetActiveConfig(config.id) },
              onTest = { onVerifyConnectivity(config.url, config.username, config.password) },
              onBrowse = {
                onSetActiveConfig(config.id)
                onBrowseRemoteFiles()
              },
              onDelete = { pendingDeleteConfig = config }
            )
          }
        }
      }
    }

    // Floating 3s Auto-Dismiss Toast (never compresses form height)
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
          shape = RoundedCornerShape(8.dp),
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
  onLanPhoneScan: () -> Unit,
  onBrowseRemoteFiles: () -> Unit,
  onNewServer: () -> Unit
) {
  CarHeaderActionButton(
    label = stringResource(R.string.webdav_lan_scan_btn),
    icon = Icons.Default.QrCode2,
    containerColor = CarAmber.copy(alpha = 0.20f),
    contentColor = CarAmber,
    borderColor = CarAmber.copy(alpha = 0.65f),
    onClick = onLanPhoneScan,
    testTag = "webdav_lan_scan_btn"
  )

  CarHeaderActionButton(
    label = stringResource(R.string.webdav_action_cloud_library),
    icon = Icons.Default.Folder,
    containerColor = CarCyan.copy(alpha = 0.18f),
    contentColor = CarCyan,
    borderColor = CarCyan.copy(alpha = 0.7f),
    onClick = onBrowseRemoteFiles,
    testTag = "open_browser_from_config_btn"
  )

  CarHeaderActionButton(
    label = stringResource(R.string.webdav_action_new_config),
    icon = Icons.Default.Add,
    containerColor = CarSurfaceVariant,
    contentColor = CarCyan,
    borderColor = CarBorder,
    onClick = onNewServer,
    testTag = "webdav_new_server_btn"
  )
}

@Composable
private fun SavedConfigsHeader(count: Int) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Default.CloudDone, contentDescription = null, tint = CarCyan, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        stringResource(R.string.webdav_saved_header_title),
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = CarTextPrimary
      )
    }

    Text(stringResource(R.string.webdav_saved_header_count, count), fontSize = 11.sp, color = CarTextSecondary)
  }
}

@Composable
private fun SavedConfigCard(
  config: WebDavConfig,
  isCurrent: Boolean,
  isEditing: Boolean = false,
  onEdit: () -> Unit,
  onSetActive: () -> Unit,
  onTest: () -> Unit,
  onBrowse: () -> Unit,
  onDelete: () -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(8.dp))
      .background(if (isCurrent || isEditing) CarSurfaceVariant else Color(0xFF0F1822))
      .border(
        width = if (isEditing || isCurrent) 1.2.dp else 0.8.dp,
        color = when {
          isEditing -> CarAmber
          isCurrent -> CarCyan
          else -> CarBorder
        },
        shape = RoundedCornerShape(8.dp)
      )
      .clickable { onEdit() }
      .padding(10.dp)
      .testTag("saved_server_${config.id}"),
    verticalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = config.name,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = CarTextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f)
      )

      if (isEditing) {
        Spacer(modifier = Modifier.width(6.dp))
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(CarAmber.copy(alpha = 0.2f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Text(stringResource(R.string.webdav_badge_editing), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = CarAmber)
        }
      }

      if (isCurrent) {
        Spacer(modifier = Modifier.width(6.dp))
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(CarCyan.copy(alpha = 0.2f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Text(stringResource(R.string.webdav_badge_primary), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = CarCyan)
        }
      }
    }

    Text(
      text = config.url,
      fontSize = 10.sp,
      fontFamily = FontFamily.Monospace,
      color = CarTextSecondary,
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
        fontSize = 10.sp,
        color = CarTextMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f)
      )

      if (config.lastTestedLatencyMs > 0) {
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "${config.lastTestedLatencyMs}ms",
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = if (config.lastTestedSuccess) CarGreen else CarAmber
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.End,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = stringResource(R.string.common_edit),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = CarAmber,
        modifier = Modifier
          .clickable { onEdit() }
          .padding(horizontal = 8.dp, vertical = 6.dp)
          .testTag("edit_saved_server_${config.id}")
      )

      Spacer(modifier = Modifier.width(4.dp))

      if (!isCurrent) {
        Text(
          text = stringResource(R.string.webdav_card_set_default),
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = CarCyan,
          modifier = Modifier
            .clickable { onSetActive() }
            .padding(horizontal = 8.dp, vertical = 6.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
      }

      Text(
        text = stringResource(R.string.webdav_card_test),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = CarAmber,
        modifier = Modifier
          .clickable { onTest() }
          .padding(horizontal = 8.dp, vertical = 6.dp)
      )

      Spacer(modifier = Modifier.width(4.dp))

      Text(
        text = stringResource(R.string.webdav_card_browse),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = CarCyan,
        modifier = Modifier
          .clickable { onBrowse() }
          .padding(horizontal = 8.dp, vertical = 6.dp)
      )

      Spacer(modifier = Modifier.width(4.dp))

      IconButton(
        onClick = onDelete,
        modifier = Modifier
          .size(30.dp)
          .testTag("delete_saved_server_${config.id}")
      ) {
        Icon(
          imageVector = Icons.Default.Delete,
          contentDescription = stringResource(R.string.webdav_card_delete_cd),
          tint = CarRed.copy(alpha = 0.8f),
          modifier = Modifier.size(16.dp)
        )
      }
    }
  }
}
