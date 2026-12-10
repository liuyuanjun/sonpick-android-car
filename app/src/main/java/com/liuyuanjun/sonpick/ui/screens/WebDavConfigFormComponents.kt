package com.liuyuanjun.sonpick.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.liuyuanjun.sonpick.ui.theme.CarUiTokens
import com.liuyuanjun.sonpick.viewmodel.WebDavTestState
import com.liuyuanjun.sonpick.webdav.WebDavSmartInputParser

private data class WebDavFormatAction(
  val label: String,
  val hint: String,
  val token: String
)

/**
 * Focused WebDAV create/edit form card displayed on-demand when no servers exist,
 * when creating a new server, or when editing an existing saved server.
 */
@Composable
internal fun WebDavConfigFormCard(
  isEditing: Boolean,
  isNarrowPhone: Boolean,
  serverName: String,
  onServerNameChange: (String) -> Unit,
  serverUrl: String,
  onServerUrlChange: (String) -> Unit,
  username: String,
  onUsernameChange: (String) -> Unit,
  password: String,
  onPasswordChange: (String) -> Unit,
  isAutoConnect: Boolean,
  onAutoConnectChange: (Boolean) -> Unit,
  testState: WebDavTestState,
  onSmartPaste: () -> Unit,
  onVerify: () -> Unit,
  onSave: () -> Unit,
  modifier: Modifier = Modifier
) {
  val focusManager = LocalFocusManager.current
  val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
  val onSecondaryColor = MaterialTheme.colorScheme.onSecondary
  var passwordVisible by remember { mutableStateOf(false) }
  var showUrlFormatHelp by remember { mutableStateOf(false) }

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
    modifier = modifier
      .fillMaxWidth()
      .clip(CarUiTokens.ContainerShape)
      .background(CarSurface)
      .border(1.dp, CarBorder, CarUiTokens.ContainerShape)
      .padding(14.dp)
      .testTag("webdav_config_form_card"),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = stringResource(
          if (isEditing) R.string.webdav_form_edit_title else R.string.webdav_form_new_title
        ),
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = CarTextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f)
      )

      Spacer(modifier = Modifier.width(8.dp))

      Row(
        modifier = Modifier
          .height(34.dp)
          .clip(CarUiTokens.ChipShape)
          .background(CarCyan.copy(alpha = 0.16f))
          .border(0.9.dp, CarCyan.copy(alpha = 0.55f), CarUiTokens.ChipShape)
          .clickable(onClick = onSmartPaste)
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
      onValueChange = onServerNameChange,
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
        onValueChange = onServerUrlChange,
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
                    onServerUrlChange(WebDavSmartInputParser.applyQuickToken(serverUrl, action.token))
                    if (serverName.isBlank()) {
                      onServerNameChange(action.label)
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

    // Quick URL Prefix / Port Completion Chips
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
            .clip(CarUiTokens.ChipShape)
            .background(CarSurfaceVariant)
            .border(0.8.dp, CarBorder, CarUiTokens.ChipShape)
            .clickable {
              onServerUrlChange(WebDavSmartInputParser.applyQuickToken(serverUrl, token))
            }
            .padding(horizontal = 10.dp, vertical = 6.dp)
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
        onValueChange = onUsernameChange,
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
        onValueChange = onPasswordChange,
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
          onValueChange = onUsernameChange,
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
          onValueChange = onPasswordChange,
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
        .clip(CarUiTokens.CardShape)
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
          fontSize = 10.5.sp,
          color = CarTextMuted
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Switch(
        checked = isAutoConnect,
        onCheckedChange = onAutoConnectChange,
        colors = SwitchDefaults.colors(
          checkedThumbColor = CarCyan,
          checkedTrackColor = CarCyan.copy(alpha = 0.3f),
          uncheckedThumbColor = CarTextMuted,
          uncheckedTrackColor = CarBorder
        ),
        modifier = Modifier.testTag("webdav_autoconnect_switch")
      )
    }

    // Primary Actions: Test Connectivity & Save
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Button(
        onClick = {
          focusManager.clearFocus()
          onVerify()
        },
        enabled = testState !is WebDavTestState.Testing && serverUrl.isNotBlank(),
        colors = ButtonDefaults.buttonColors(
          containerColor = CarAmber,
          contentColor = onSecondaryColor
        ),
        shape = CarUiTokens.CardShape,
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .testTag("webdav_verify_connectivity_btn")
      ) {
        if (testState is WebDavTestState.Testing) {
          CircularProgressIndicator(
            color = onSecondaryColor,
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            stringResource(R.string.webdav_config_testing_btn),
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = onSecondaryColor
          )
        } else {
          Icon(imageVector = Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            stringResource(R.string.webdav_config_test_btn),
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = onSecondaryColor
          )
        }
      }

      Button(
        onClick = {
          focusManager.clearFocus()
          onSave()
        },
        enabled = serverUrl.isNotBlank(),
        colors = ButtonDefaults.buttonColors(
          containerColor = CarCyan,
          contentColor = onPrimaryColor
        ),
        shape = CarUiTokens.CardShape,
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .testTag("webdav_save_config_btn")
      ) {
        Icon(imageVector = Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = stringResource(
            if (isEditing) R.string.webdav_form_save_changes else R.string.webdav_form_save_config
          ),
          fontWeight = FontWeight.Bold,
          fontSize = 13.sp,
          color = onPrimaryColor
        )
      }
    }
  }
}

/**
 * Shared real-time WebDAV connectivity & latency diagnostic card.
 * Shown inline both in List mode (after tapping Test on a server card) and in Form mode.
 */
@Composable
internal fun WebDavDiagnosticResultCard(
  testState: WebDavTestState,
  testedServerName: String?,
  onBrowseRemoteFiles: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier
) {
  val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

  AnimatedVisibility(
    visible = testState !is WebDavTestState.Idle,
    enter = fadeIn() + slideInVertically(),
    modifier = modifier
  ) {
    when (testState) {
      is WebDavTestState.Testing -> {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(CarUiTokens.CardShape)
            .background(CarSurface)
            .border(1.dp, CarCyan.copy(alpha = 0.55f), CarUiTokens.CardShape)
            .padding(14.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          CircularProgressIndicator(color = CarCyan, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (!testedServerName.isNullOrBlank()) {
                stringResource(R.string.webdav_testing_server_prefix, testedServerName)
              } else {
                stringResource(R.string.webdav_test_checking_title)
              },
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = CarCyan,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              stringResource(R.string.webdav_test_checking_desc),
              fontSize = 11.sp,
              color = CarTextSecondary
            )
          }
        }
      }

      is WebDavTestState.Success -> {
        val res = testState.result
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(CarUiTokens.CardShape)
            .background(CarGreen.copy(alpha = 0.10f))
            .border(1.dp, CarGreen.copy(alpha = 0.75f), CarUiTokens.CardShape)
            .padding(14.dp)
            .testTag("webdav_test_success_card"),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CarGreen, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = if (!testedServerName.isNullOrBlank()) "$testedServerName · ${res.title}" else res.title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = CarGreen,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .background(CarGreen.copy(alpha = 0.22f))
                  .padding(horizontal = 8.dp, vertical = 3.dp)
              ) {
                Text(
                  text = "${res.latencyMs} ms",
                  fontSize = 11.5.sp,
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.Bold,
                  color = CarGreen
                )
              }
              IconButton(
                onClick = onDismiss,
                modifier = Modifier
                  .size(32.dp)
                  .testTag("webdav_dismiss_test_btn")
              ) {
                Icon(
                  imageVector = Icons.Default.Close,
                  contentDescription = stringResource(R.string.webdav_dismiss_test_cd),
                  tint = CarTextSecondary,
                  modifier = Modifier.size(16.dp)
                )
              }
            }
          }

          Text(res.detailMessage, fontSize = 12.sp, color = CarTextPrimary)

          Button(
            onClick = onBrowseRemoteFiles,
            colors = ButtonDefaults.buttonColors(
              containerColor = CarCyan,
              contentColor = onPrimaryColor
            ),
            shape = CarUiTokens.ChipShape,
            modifier = Modifier
              .heightIn(min = 42.dp)
              .testTag("jump_to_browse_btn")
          ) {
            Icon(imageVector = Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              stringResource(R.string.webdav_test_open_library_btn),
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp,
              color = onPrimaryColor
            )
          }
        }
      }

      is WebDavTestState.Error -> {
        val res = testState.result
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(CarUiTokens.CardShape)
            .background(CarRed.copy(alpha = 0.11f))
            .border(1.dp, CarRed.copy(alpha = 0.8f), CarUiTokens.CardShape)
            .padding(14.dp)
            .testTag("webdav_test_error_card"),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.Error, contentDescription = null, tint = CarRed, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = if (!testedServerName.isNullOrBlank()) "$testedServerName · ${res.title}" else res.title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = CarRed,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              if (res.latencyMs > 0) {
                Text(
                  stringResource(R.string.webdav_test_elapsed_ms, res.latencyMs),
                  fontSize = 11.sp,
                  fontFamily = FontFamily.Monospace,
                  color = CarTextSecondary
                )
              }
              IconButton(
                onClick = onDismiss,
                modifier = Modifier
                  .size(32.dp)
                  .testTag("webdav_dismiss_test_btn")
              ) {
                Icon(
                  imageVector = Icons.Default.Close,
                  contentDescription = stringResource(R.string.webdav_dismiss_test_cd),
                  tint = CarTextSecondary,
                  modifier = Modifier.size(16.dp)
                )
              }
            }
          }

          Text(res.detailMessage, fontSize = 12.sp, color = CarTextPrimary)

          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, tint = CarAmber, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              stringResource(R.string.webdav_test_troubleshoot_tip),
              fontSize = 10.5.sp,
              color = CarAmber
            )
          }
        }
      }

      else -> Unit
    }
  }
}
