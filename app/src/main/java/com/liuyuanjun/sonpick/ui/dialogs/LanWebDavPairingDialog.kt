package com.liuyuanjun.sonpick.ui.dialogs

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liuyuanjun.sonpick.R
import com.liuyuanjun.sonpick.ui.components.QrCodeCanvas
import com.liuyuanjun.sonpick.ui.theme.CarAmber
import com.liuyuanjun.sonpick.ui.theme.CarBg
import com.liuyuanjun.sonpick.ui.theme.CarBorder
import com.liuyuanjun.sonpick.ui.theme.CarCyan
import com.liuyuanjun.sonpick.ui.theme.CarGreen
import com.liuyuanjun.sonpick.ui.theme.CarSurfaceVariant
import com.liuyuanjun.sonpick.ui.theme.CarTextMuted
import com.liuyuanjun.sonpick.ui.theme.CarTextPrimary
import com.liuyuanjun.sonpick.ui.theme.CarTextSecondary
import com.liuyuanjun.sonpick.ui.theme.CarUiTokens
import com.liuyuanjun.sonpick.webdav.LanPairingConfigPayload
import com.liuyuanjun.sonpick.webdav.LanWebDavPairingServer

/**
 * Ephemeral LAN Phone-Scan WebDAV Pairing Dialog.
 *
 * Starts a local [LanWebDavPairingServer] ONLY while open, renders an offline QR code for
 * `http://<lan-ip>:<port>/?t=<sessionToken>`, and delivers submitted credentials directly to
 * the parent form on the main thread before automatically tearing down the socket on close.
 */
@Composable
fun LanWebDavPairingDialog(
  onConfigReceived: (LanPairingConfigPayload) -> Unit,
  onDismiss: () -> Unit
) {
  var retryNonce by remember { mutableIntStateOf(0) }
  var pairingUrl by remember { mutableStateOf<String?>(null) }

  DisposableEffect(retryNonce) {
    val mainHandler = Handler(Looper.getMainLooper())
    val server = LanWebDavPairingServer { payload ->
      mainHandler.post {
        onConfigReceived(payload)
      }
    }
    pairingUrl = server.start()
    onDispose {
      server.stop()
    }
  }

  CarDialogContainer(
    onDismissRequest = onDismiss,
    maxWidth = 540.dp,
    modifier = Modifier.testTag("lan_pairing_dialog"),
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Default.QrCode2,
          contentDescription = null,
          tint = CarCyan,
          modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.webdav_lan_scan_dialog_title),
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          color = CarTextPrimary
        )
      }
    },
    actions = {
      if (pairingUrl == null) {
        Button(
          onClick = { retryNonce++ },
          colors = ButtonDefaults.buttonColors(
            containerColor = CarCyan,
            contentColor = Color(0xFF04141B)
          ),
          shape = CarUiTokens.ChipShape,
          modifier = Modifier
            .heightIn(min = 44.dp)
            .testTag("lan_pairing_retry_btn")
        ) {
          Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.webdav_lan_scan_retry_btn),
            fontWeight = FontWeight.Bold,
            color = Color(0xFF04141B)
          )
        }
      }
      TextButton(
        onClick = onDismiss,
        modifier = Modifier
          .heightIn(min = 44.dp)
          .testTag("lan_pairing_close_btn")
      ) {
        Text(
          text = stringResource(R.string.common_close),
          color = CarTextSecondary,
          fontWeight = FontWeight.Medium
        )
      }
    }
  ) {
    val activeUrl = pairingUrl
    if (activeUrl == null) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(CarUiTokens.CardShape)
          .background(CarSurfaceVariant)
          .border(1.dp, CarAmber.copy(alpha = 0.5f), CarUiTokens.CardShape)
          .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Icon(
          imageVector = Icons.Default.WifiOff,
          contentDescription = null,
          tint = CarAmber,
          modifier = Modifier.size(32.dp)
        )
        Text(
          text = stringResource(R.string.webdav_lan_scan_no_wifi),
          fontSize = 12.5.sp,
          color = CarTextPrimary,
          textAlign = TextAlign.Center,
          lineHeight = 18.sp
        )
      }
    } else {
      BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 420.dp
        if (isWide) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            QrCodeCanvas(
              content = activeUrl,
              modifier = Modifier.size(172.dp)
            )
            PairingInfoColumn(
              pairingUrl = activeUrl,
              modifier = Modifier.weight(1f)
            )
          }
        } else {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            QrCodeCanvas(
              content = activeUrl,
              modifier = Modifier.size(176.dp)
            )
            PairingInfoColumn(
              pairingUrl = activeUrl,
              modifier = Modifier.fillMaxWidth()
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PairingInfoColumn(
  pairingUrl: String,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Text(
      text = stringResource(R.string.webdav_lan_scan_desc),
      fontSize = 12.sp,
      color = CarTextSecondary,
      lineHeight = 18.sp
    )

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(CarUiTokens.ChipShape)
        .background(CarBg)
        .border(1.dp, CarBorder, CarUiTokens.ChipShape)
        .padding(horizontal = 10.dp, vertical = 8.dp)
        .testTag("lan_pairing_url_text")
    ) {
      Text(
        text = pairingUrl,
        fontSize = 11.5.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        color = CarCyan,
        lineHeight = 16.sp
      )
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      CircularProgressIndicator(
        color = CarGreen,
        strokeWidth = 2.dp,
        modifier = Modifier.size(14.dp)
      )
      Text(
        text = stringResource(R.string.webdav_lan_scan_listening),
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = CarGreen
      )
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(CarSurfaceVariant.copy(alpha = 0.7f))
        .padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Icon(
        imageVector = Icons.Default.Shield,
        contentDescription = null,
        tint = CarTextMuted,
        modifier = Modifier.size(14.dp)
      )
      Text(
        text = stringResource(R.string.webdav_lan_scan_security_note),
        fontSize = 10.5.sp,
        color = CarTextMuted
      )
    }
  }
}
