package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BluetoothOfflineManager
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.DeepOnyx
import com.example.ui.theme.ElevatedOnyx
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureGold
import com.example.ui.theme.SubtleGoldOutline

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BluetoothOfflineChatSheet(
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val manager = remember { BluetoothOfflineManager(context.applicationContext, scope) }
  val btState by manager.state.collectAsStateWithLifecycle()
  var draftMessage by remember { mutableStateOf("") }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
      manager.refreshBondedDevices()
    }

  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      permissionLauncher.launch(
        arrayOf(
          Manifest.permission.BLUETOOTH_CONNECT,
          Manifest.permission.BLUETOOTH_SCAN,
        )
      )
    } else {
      manager.refreshBondedDevices()
    }
  }

  DisposableEffect(Unit) { onDispose { manager.close() } }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = DeepOnyx,
    contentColor = IvoryText,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp)
          .testTag("bluetooth_offline_sheet")
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.Bluetooth,
            contentDescription = null,
            tint = PureGold,
            modifier = Modifier.size(24.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Bluetooth Offline Chat",
            style =
              MaterialTheme.typography.titleLarge.copy(
                fontFamily = CinzelFontFamily,
                color = PureGold,
              ),
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close", tint = MutedGold)
        }
      }

      Text(
        text = btState.statusText,
        style = MaterialTheme.typography.bodyMedium.copy(color = ChampagneGold),
      )

      Spacer(modifier = Modifier.height(12.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
          onClick = { manager.refreshBondedDevices() },
          border = androidx.compose.foundation.BorderStroke(1.dp, SubtleGoldOutline),
        ) {
          Icon(Icons.Rounded.Refresh, contentDescription = null, tint = PureGold, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Scan Paired", color = PureGold)
        }
        OutlinedButton(
          onClick = { manager.startHosting() },
          border = androidx.compose.foundation.BorderStroke(1.dp, SubtleGoldOutline),
        ) {
          Text("Host Channel", color = PureGold)
        }
      }

      if (btState.bondedPeers.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = "Paired Family Devices",
          style = MaterialTheme.typography.labelMedium.copy(color = MutedGold),
        )
        Spacer(modifier = Modifier.height(6.dp))
        btState.bondedPeers.forEach { peer ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(CharcoalSurface)
                .border(1.dp, SubtleGoldOutline, RoundedCornerShape(12.dp))
                .clickable { manager.connectToPeer(peer.address) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Text(peer.name, color = IvoryText, fontWeight = FontWeight.SemiBold)
              Text(peer.address, style = MaterialTheme.typography.bodyMedium, color = MutedGold)
            }
            Text("Connect", color = PureGold, fontWeight = FontWeight.Bold)
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      LazyColumn(
        modifier =
          Modifier.fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianBlack)
            .border(1.dp, SubtleGoldOutline, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (btState.messages.isEmpty()) {
          item {
            Text(
              text = "No offline Bluetooth messages yet. Host a channel or connect to a paired device to chat with zero internet.",
              style = MaterialTheme.typography.bodyMedium.copy(color = MutedGold),
            )
          }
        } else {
          items(btState.messages) { msg ->
            Box(
              modifier = Modifier.fillMaxWidth(),
              contentAlignment = if (msg.fromMe) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
              Box(
                modifier =
                  Modifier.clip(RoundedCornerShape(14.dp))
                    .background(if (msg.fromMe) PureGold else ElevatedOnyx)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
              ) {
                Text(
                  text = msg.text,
                  color = if (msg.fromMe) ObsidianBlack else IvoryText,
                  style = MaterialTheme.typography.bodyMedium,
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = draftMessage,
          onValueChange = { draftMessage = it },
          placeholder = { Text("Send offline via Bluetooth...", color = MutedGold) },
          singleLine = true,
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = PureGold,
              unfocusedBorderColor = SubtleGoldOutline,
              focusedTextColor = IvoryText,
              unfocusedTextColor = IvoryText,
            ),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        IconButton(
          onClick = {
            manager.sendOfflineMessage(draftMessage)
            draftMessage = ""
          },
          modifier = Modifier.size(48.dp).clip(CircleShape).background(PureGold),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.Send,
            contentDescription = "Send Bluetooth Message",
            tint = ObsidianBlack,
          )
        }
      }
    }
  }
}
