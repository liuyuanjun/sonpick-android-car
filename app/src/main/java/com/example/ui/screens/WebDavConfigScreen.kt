package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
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
import com.example.model.WebDavConfig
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
import com.example.viewmodel.WebDavTestState

/**
 * Reference format hints for common WebDAV server URLs (read-only guide, zero fake credentials).
 */
private data class WebDavFormatGuide(
  val label: String,
  val hint: String
)

private val WEBDAV_FORMAT_GUIDES = listOf(
  WebDavFormatGuide("群晖 DSM", "https://域名或IP:5006/目录"),
  WebDavFormatGuide("Alist", "http://域名或IP:5244/dav"),
  WebDavFormatGuide("坚果云", "https://dav.jianguoyun.com/dav/"),
  WebDavFormatGuide("Nextcloud", "https://域名/remote.php/dav/files/用户名")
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
        .padding(horizontal = if (isNarrowPhone) 14.dp else 18.dp, vertical = 14.dp)
    ) {
      // 1. Screen Header
      if (isWideScreen) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          ConfigHeaderTitle(onClose = onClose)
          ConfigHeaderActions(
            onBrowseRemoteFiles = onBrowseRemoteFiles,
            onNewServer = {
              isCreatingNew = true
              editingId = null
              serverName = ""
              serverUrl = ""
              username = ""
              password = ""
              isAutoConnect = true
              onResetTestState()
              feedbackMessage = "已清空表单，请输入新的 WebDAV 服务器信息"
            }
          )
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          ConfigHeaderTitle(onClose = onClose)
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            ConfigHeaderActions(
              onBrowseRemoteFiles = onBrowseRemoteFiles,
              onNewServer = {
                isCreatingNew = true
                editingId = null
                serverName = ""
                serverUrl = ""
                username = ""
                password = ""
                isAutoConnect = true
                onResetTestState()
                feedbackMessage = "已清空表单，请输入新的 WebDAV 服务器信息"
              }
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Feedback banner
      AnimatedVisibility(visible = feedbackMessage != null) {
        feedbackMessage?.let { msg ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(CarGreen.copy(alpha = 0.15f))
              .border(1.dp, CarGreen.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
              .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CarGreen, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(text = msg, fontSize = 12.sp, color = CarGreen, fontWeight = FontWeight.Medium)
            }
            IconButton(onClick = { feedbackMessage = null }, modifier = Modifier.size(28.dp)) {
              Icon(Icons.Default.Check, contentDescription = "Close", tint = CarGreen, modifier = Modifier.size(16.dp))
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
        }
      }

      val formSection: LazyListScope.() -> Unit = {
        // URL Format Reference Guide (read-only)
        item {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(CarSurface)
              .border(1.dp, CarBorder, RoundedCornerShape(10.dp))
              .padding(12.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Speed, contentDescription = null, tint = CarAmber, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("常见 WebDAV 地址格式参考:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CarTextPrimary)
            }

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              WEBDAV_FORMAT_GUIDES.forEach { guide ->
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(CarSurfaceVariant)
                    .border(1.dp, CarBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = guide.label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CarCyan)
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(text = guide.hint, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = CarTextMuted)
                  }
                }
              }
            }
          }
        }

        // Configuration Form Card
        item {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(CarSurface)
              .border(1.dp, CarBorder, RoundedCornerShape(12.dp))
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Text(
              text = if (!isCreatingNew && editingId != null) "编辑私有云服务参数" else "新增服务器地址与登录凭据",
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = CarTextPrimary
            )

            OutlinedTextField(
              value = serverName,
              onValueChange = { serverName = it },
              label = { Text("服务名称标识") },
              placeholder = { Text("例如：家用群晖NAS / Alist音乐盘") },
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

            OutlinedTextField(
              value = serverUrl,
              onValueChange = { serverUrl = it },
              label = { Text("服务器完整 URL 地址") },
              placeholder = { Text("http:// 或 https://host:port/dav") },
              leadingIcon = {
                Icon(Icons.Default.Cloud, contentDescription = null, tint = CarCyan, modifier = Modifier.size(18.dp))
              },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
              singleLine = true,
              textStyle = TextStyle(color = CarTextPrimary, fontSize = 14.sp),
              colors = textFieldColors,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("webdav_config_url_input")
            )

            // Username & Password: side-by-side on wide screens, stacked on narrow portrait phones
            if (isNarrowPhone) {
              OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("账号 / 用户名") },
                placeholder = { Text("用户名") },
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
                label = { Text("访问密码 / 令牌") },
                placeholder = { Text("密码或Token") },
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
                      contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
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
                  label = { Text("账号 / 用户名") },
                  placeholder = { Text("用户名") },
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
                  label = { Text("访问密码 / 令牌") },
                  placeholder = { Text("密码或Token") },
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
                        contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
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
                Text("启动时自动连接并同步曲库", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CarTextPrimary)
                Text("打开播放器后自动建立连接并预热音乐缓存", fontSize = 10.sp, color = CarTextMuted)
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
                  onVerifyConnectivity(serverUrl, username, password)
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
                  Text("正在测试...", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF140D04))
                } else {
                  Icon(imageVector = Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("测试连接", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF140D04))
                }
              }

              Button(
                onClick = {
                  focusManager.clearFocus()
                  val targetId = editingId
                    ?: if (!isCreatingNew) (activeConfig?.id ?: savedConfigs.firstOrNull()?.id) else null
                  val existingConfig = targetId?.let { id -> savedConfigs.find { it.id == id } }
                  val finalId = existingConfig?.id ?: targetId ?: "server_${System.currentTimeMillis()}"
                  val testedSuccess = testState as? WebDavTestState.Success

                  val newConfig = WebDavConfig(
                    id = finalId,
                    name = serverName.trim().ifBlank { existingConfig?.name ?: "车载私有云存储" },
                    url = serverUrl.trim(),
                    username = username.trim(),
                    password = password,
                    isAutoConnect = isAutoConnect,
                    prefetchBufferSeconds = existingConfig?.prefetchBufferSeconds ?: 15,
                    lastTestedLatencyMs = testedSuccess?.result?.latencyMs?.toInt()
                      ?: existingConfig?.lastTestedLatencyMs ?: -1,
                    lastTestedStatus = testedSuccess?.result?.title
                      ?: existingConfig?.lastTestedStatus ?: "已保存",
                    lastTestedSuccess = if (testedSuccess != null) true else (existingConfig?.lastTestedSuccess ?: false),
                    lastConnectedTime = if (testedSuccess != null) System.currentTimeMillis()
                      else (existingConfig?.lastConnectedTime ?: 0L),
                    isDefault = existingConfig?.isDefault ?: true
                  )
                  onSaveConfig(newConfig)
                  isCreatingNew = false
                  editingId = finalId
                  feedbackMessage = if (existingConfig != null) {
                    "已更新「${newConfig.name}」配置"
                  } else {
                    "配置已保存至本地，并设为当前首选私有云"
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
                  text = if (!isCreatingNew && editingId != null) "保存修改" else "保存配置",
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
                      Text("正在检测服务器连通性...", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = CarCyan)
                      Text("测量网络延迟并验证账号密码，请稍候", fontSize = 11.sp, color = CarTextSecondary)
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
                    Text("打开云端音乐库", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF04141B))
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
                      Text("耗时: ${res.latencyMs}ms", fontSize = 11.sp, color = CarTextSecondary)
                    }
                  }

                  Text(res.detailMessage, fontSize = 12.sp, color = CarTextPrimary)

                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.HelpOutline, contentDescription = null, tint = CarAmber, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("排查建议: 确认已连接网络，并检查端口号(如群晖5006、Alist 5244)", fontSize = 10.sp, color = CarAmber)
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
                Text("暂未保存任何私有云配置，请在左侧填写并保存", fontSize = 12.sp, color = CarTextMuted)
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
                      feedbackMessage = "正在编辑: ${config.name}"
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
                  text = "暂未保存任何私有云配置，请在上方填写并保存",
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
                feedbackMessage = "正在编辑: ${config.name}"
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

  pendingDeleteConfig?.let { target ->
    CarDialogContainer(
      onDismissRequest = { pendingDeleteConfig = null },
      maxWidth = 440.dp,
      modifier = Modifier.testTag("confirm_delete_config_dialog"),
      title = {
        Text(
          text = "确认删除私有云配置？",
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
          Text("取消", color = CarTextSecondary, fontWeight = FontWeight.Medium)
        }
        Button(
          onClick = {
            val deletingId = target.id
            val deletingName = target.name
            pendingDeleteConfig = null
            onDeleteConfig(deletingId)
            feedbackMessage = "已删除「$deletingName」配置"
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
          text = "服务器地址：${target.url}\n删除后该连接配置将从本地移除，此操作不可恢复。",
          fontSize = 12.sp,
          color = CarTextSecondary,
          lineHeight = 18.sp
        )
      }
    }
  }
}

@Composable
private fun ConfigHeaderTitle(onClose: () -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    IconButton(
      onClick = onClose,
      modifier = Modifier
        .size(44.dp)
        .clip(CircleShape)
        .background(CarSurfaceVariant)
        .testTag("webdav_config_back_btn")
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
        contentDescription = "返回",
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
          text = "私有云盘配置与测速",
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
      }
      Text(
        text = "连接您的私有音乐库，随时畅听无损曲目",
        fontSize = 11.sp,
        color = CarTextSecondary
      )
    }
  }
}

@Composable
private fun ConfigHeaderActions(
  onBrowseRemoteFiles: () -> Unit,
  onNewServer: () -> Unit
) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(8.dp))
      .background(CarCyan.copy(alpha = 0.2f))
      .border(1.dp, CarCyan, RoundedCornerShape(8.dp))
      .clickable { onBrowseRemoteFiles() }
      .padding(horizontal = 12.dp, vertical = 8.dp)
      .testTag("open_browser_from_config_btn")
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(imageVector = Icons.Default.Folder, contentDescription = null, tint = CarCyan, modifier = Modifier.size(16.dp))
      Spacer(modifier = Modifier.width(4.dp))
      Text("进入私有云曲库", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CarCyan)
    }
  }

  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(8.dp))
      .background(CarSurfaceVariant)
      .border(1.dp, CarBorder, RoundedCornerShape(8.dp))
      .clickable { onNewServer() }
      .padding(horizontal = 12.dp, vertical = 8.dp)
      .testTag("webdav_new_server_btn")
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = CarCyan, modifier = Modifier.size(16.dp))
      Spacer(modifier = Modifier.width(4.dp))
      Text("新增服务配置", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CarCyan)
    }
  }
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
      Text("已保存的服务", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CarTextPrimary)
    }

    Text("$count 个配置", fontSize = 11.sp, color = CarTextSecondary)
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
          Text("编辑中", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = CarAmber)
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
          Text("当前主库", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = CarCyan)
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
      Text(
        text = "账号: ${config.username.ifBlank { "匿名" }} • 密码: ${config.maskedPassword()}",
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
        text = "编辑",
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
          text = "设为默认",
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
        text = "测速",
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = CarAmber,
        modifier = Modifier
          .clickable { onTest() }
          .padding(horizontal = 8.dp, vertical = 6.dp)
      )

      Spacer(modifier = Modifier.width(4.dp))

      Text(
        text = "浏览",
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
          contentDescription = "删除配置",
          tint = CarRed.copy(alpha = 0.8f),
          modifier = Modifier.size(16.dp)
        )
      }
    }
  }
}
