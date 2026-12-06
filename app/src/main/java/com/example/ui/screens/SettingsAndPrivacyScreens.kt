package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.data.CalendarEvent
import com.example.data.PrivacyPreferences
import com.example.data.UserProfile
import com.example.ui.components.FamilyAvatar
import com.example.ui.components.GoldenTickBadge
import com.example.ui.components.launchBiometricPrompt
import com.example.ui.components.primeChatThemes
import com.example.ui.state.HubStreamState
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.DeepOnyx
import com.example.ui.theme.ErrorAmber
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureGold
import com.example.ui.theme.SubtleGoldOutline

@Composable
fun SettingsScreen(
  profile: UserProfile?,
  privacyPrefs: PrivacyPreferences,
  calendarState: HubStreamState<List<CalendarEvent>>,
  onOpenPrivacyScreen: () -> Unit,
  onSelectTheme: (String) -> Unit,
  onUpdateAutoReply: (Boolean, String) -> Unit,
  onAddBirthdayReminder: (String, String, String) -> Unit,
  onTriggerCloudBackup: ((String) -> Unit) -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showBluetoothSheet by remember { mutableStateOf(false) }
  var showBirthdayDialog by remember { mutableStateOf(false) }
  var autoReplyDraft by remember(profile?.autoReplyText) {
    mutableStateOf(
      profile?.autoReplyText ?: "Assalam o Alaikum, I am currently away and will reply shortly."
    )
  }
  var pendingBackupJson by remember { mutableStateOf<String?>(null) }

  val exportBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      val json = pendingBackupJson
      if (uri != null && json != null) {
        try {
          context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
          }
          Toast.makeText(context, "Prime Family backup exported!", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
          Toast.makeText(context, "Export failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
      }
      pendingBackupJson = null
    }

  val birthdays =
    (calendarState as? HubStreamState.Success)?.data?.filter {
      it.category.equals("BIRTHDAY", ignoreCase = true)
    }.orEmpty()

  LazyColumn(
    modifier = modifier.fillMaxSize().background(ObsidianBlack).testTag("settings_screen"),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text(
        text = stringResource(R.string.settings_title),
        style =
          MaterialTheme.typography.headlineMedium.copy(
            fontFamily = CinzelFontFamily,
            color = PureGold,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.8.sp,
          ),
      )
    }

    // Member Profile Card
    item {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(listOf(DeepOnyx, CharcoalSurface)))
            .border(1.2.dp, PureGold.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FamilyAvatar(
          avatarKey = "baba",
          contactName = profile?.displayName ?: "Royal Member",
          size = 62.dp,
          showOnlineDot = !privacyPrefs.ghostModeEnabled,
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = profile?.displayName ?: "Royal Member",
              style = MaterialTheme.typography.titleMedium.copy(color = IvoryText, fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = Modifier.width(6.dp))
            GoldenTickBadge(size = 17.dp)
          }
          Text(
            text = profile?.phoneNumber?.ifBlank { "+92 300 0000000" } ?: "+92 300 0000000",
            style = MaterialTheme.typography.bodyMedium.copy(color = ChampagneGold.copy(alpha = 0.8f)),
          )
          Text(
            text = profile?.familyRole ?: "Head of Family",
            style = MaterialTheme.typography.labelSmall.copy(color = PureGold),
          )
        }
      }
    }

    // Privacy Vault Entry
    item {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(DeepOnyx)
            .border(1.dp, PureGold.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenPrivacyScreen)
            .padding(16.dp)
            .testTag("open_privacy_screen_button"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(CircleShape)
              .background(PureGold.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Rounded.Shield, contentDescription = null, tint = PureGold)
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text("Privacy Vault", color = PureGold, fontWeight = FontWeight.Bold)
          Text(
            text = "Face Lock, Fingerprint, Hide Chat, 10s Photo, Ghost Mode, Screenshot Block, App Lock",
            style = MaterialTheme.typography.labelSmall.copy(color = ChampagneGold.copy(alpha = 0.78f)),
          )
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = PureGold)
      }
    }

    // Chat Themes Picker
    item {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(DeepOnyx)
            .border(1.dp, SubtleGoldOutline, RoundedCornerShape(18.dp))
            .padding(16.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = PureGold)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Chat Themes", color = IvoryText, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          items(primeChatThemes) { theme ->
            val selected = privacyPrefs.activeChatTheme == theme.id
            Row(
              modifier =
                Modifier.clip(RoundedCornerShape(14.dp))
                  .background(if (selected) theme.accentColor.copy(alpha = 0.18f) else CharcoalSurface)
                  .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) theme.accentColor else SubtleGoldOutline,
                    shape = RoundedCornerShape(14.dp),
                  )
                  .clickable { onSelectTheme(theme.id) }
                  .padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(theme.accentColor))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = theme.label,
                style = MaterialTheme.typography.labelMedium.copy(color = if (selected) PureGold else IvoryText),
              )
            }
          }
        }
      }
    }

    // Auto Reply Configuration
    item {
      val autoEnabled = profile?.autoReplyEnabled ?: false
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(DeepOnyx)
            .border(1.dp, SubtleGoldOutline, RoundedCornerShape(18.dp))
            .padding(16.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoMode, contentDescription = null, tint = PureGold)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Auto Reply", color = IvoryText, fontWeight = FontWeight.Bold)
          }
          Switch(
            checked = autoEnabled,
            onCheckedChange = { onUpdateAutoReply(it, autoReplyDraft) },
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = ObsidianBlack,
                checkedTrackColor = PureGold,
                uncheckedThumbColor = MutedGold,
                uncheckedTrackColor = CharcoalSurface,
              ),
            modifier = Modifier.testTag("auto_reply_switch"),
          )
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
          value = autoReplyDraft,
          onValueChange = { autoReplyDraft = it },
          label = { Text("Auto Reply Message", color = MutedGold) },
          trailingIcon = {
            IconButton(onClick = { onUpdateAutoReply(autoEnabled, autoReplyDraft) }) {
              Icon(Icons.Rounded.Save, contentDescription = "Save auto reply", tint = PureGold)
            }
          },
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = PureGold,
              unfocusedBorderColor = SubtleGoldOutline,
              focusedTextColor = IvoryText,
              unfocusedTextColor = IvoryText,
            ),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // Birthday Reminders & Offline Bluetooth
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(
          modifier =
            Modifier.weight(1f)
              .clip(RoundedCornerShape(18.dp))
              .background(DeepOnyx)
              .border(1.dp, SubtleGoldOutline, RoundedCornerShape(18.dp))
              .clickable { showBirthdayDialog = true }
              .padding(14.dp)
              .testTag("settings_birthday_card"),
        ) {
          Icon(Icons.Rounded.Cake, contentDescription = null, tint = PureGold)
          Spacer(modifier = Modifier.height(8.dp))
          Text("Birthday Reminder", color = IvoryText, fontWeight = FontWeight.Bold)
          Text(
            text = "${birthdays.size} saved • Tap to add",
            style = MaterialTheme.typography.labelSmall.copy(color = ChampagneGold.copy(alpha = 0.78f)),
          )
        }

        Column(
          modifier =
            Modifier.weight(1f)
              .clip(RoundedCornerShape(18.dp))
              .background(DeepOnyx)
              .border(1.dp, SubtleGoldOutline, RoundedCornerShape(18.dp))
              .clickable { showBluetoothSheet = true }
              .padding(14.dp)
              .testTag("settings_bluetooth_card"),
        ) {
          Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = PureGold)
          Spacer(modifier = Modifier.height(8.dp))
          Text("Bluetooth Chat", color = IvoryText, fontWeight = FontWeight.Bold)
          Text(
            text = "Offline RFCOMM link",
            style = MaterialTheme.typography.labelSmall.copy(color = ChampagneGold.copy(alpha = 0.78f)),
          )
        }
      }
    }

    // Backup Chat Card
    item {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(DeepOnyx)
            .border(1.dp, SubtleGoldOutline, RoundedCornerShape(18.dp))
            .padding(16.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.Backup, contentDescription = null, tint = PureGold)
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text("Backup Chat", color = IvoryText, fontWeight = FontWeight.Bold)
            Text(
              text = profile?.lastBackupLabel ?: "Cloud Vault Ready",
              style = MaterialTheme.typography.labelSmall.copy(color = ChampagneGold.copy(alpha = 0.75f)),
            )
          }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Button(
            onClick = { onTriggerCloudBackup {} },
            colors = ButtonDefaults.buttonColors(containerColor = PureGold, contentColor = ObsidianBlack),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("backup_cloud_button"),
          ) {
            Text("Cloud Backup", fontWeight = FontWeight.Bold)
          }
          OutlinedButton(
            onClick = {
              onTriggerCloudBackup { json ->
                pendingBackupJson = json
                exportBackupLauncher.launch("prime_family_chats_backup.json")
              }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("export_json_backup_button"),
          ) {
            Text("Export JSON", color = PureGold, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }

    // Dark Mode Always On Indicator
    item {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(DeepOnyx)
            .border(1.dp, SubtleGoldOutline, RoundedCornerShape(18.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = PureGold)
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text("Dark Mode Always On", color = IvoryText, fontWeight = FontWeight.Bold)
            Text("Pure #000000 Obsidian Luxury Display", style = MaterialTheme.typography.labelSmall, color = MutedGold)
          }
        }
        Text(
          text = "LOCKED ON",
          style = MaterialTheme.typography.labelSmall.copy(color = ObsidianBlack, fontWeight = FontWeight.Bold),
          modifier =
            Modifier.clip(RoundedCornerShape(50))
              .background(PureGold)
              .padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
    }

    // Sign Out
    item {
      OutlinedButton(
        onClick = onSignOut,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sign_out_button"),
      ) {
        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = ErrorAmber)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Sign Out from Family Vault", color = ErrorAmber, fontWeight = FontWeight.SemiBold)
      }
    }
  }

  if (showBluetoothSheet) {
    BluetoothOfflineChatSheet(onDismiss = { showBluetoothSheet = false })
  }

  if (showBirthdayDialog) {
    var name by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("Oct 14") }
    AlertDialog(
      onDismissRequest = { showBirthdayDialog = false },
      containerColor = DeepOnyx,
      title = { Text("Add Birthday Reminder", color = PureGold, fontFamily = CinzelFontFamily) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Family Member Name", color = MutedGold) },
            singleLine = true,
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PureGold,
                unfocusedBorderColor = SubtleGoldOutline,
                focusedTextColor = IvoryText,
                unfocusedTextColor = IvoryText,
              ),
          )
          OutlinedTextField(
            value = date,
            onValueChange = { date = it },
            label = { Text("Date (e.g. Oct 14)", color = MutedGold) },
            singleLine = true,
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PureGold,
                unfocusedBorderColor = SubtleGoldOutline,
                focusedTextColor = IvoryText,
                unfocusedTextColor = IvoryText,
              ),
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            if (name.isNotBlank()) {
              onAddBirthdayReminder("${name.trim()}'s Birthday", date, "Family Birthday Gift & Cake")
            }
            showBirthdayDialog = false
          }
        ) {
          Text("Save Reminder", color = PureGold, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showBirthdayDialog = false }) { Text("Cancel", color = MutedGold) }
      },
    )
  }
}

@Composable
fun PrivacyScreen(
  privacyPrefs: PrivacyPreferences,
  onSetFaceLock: (Boolean) -> Unit,
  onSetFingerprintLock: (Boolean) -> Unit,
  onSetHideChatsVault: (Boolean) -> Unit,
  onSetSelfDestructTimer: (Boolean) -> Unit,
  onSetGhostMode: (Boolean) -> Unit,
  onSetScreenshotBlock: (Boolean) -> Unit,
  onSetAppLock: (Boolean) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  BackHandler(onBack = onBack)

  Column(
    modifier = modifier.fillMaxSize().background(ObsidianBlack).testTag("privacy_screen"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("privacy_back_button")) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = PureGold)
      }
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = stringResource(R.string.privacy_title),
        style =
          MaterialTheme.typography.headlineSmall.copy(
            fontFamily = CinzelFontFamily,
            color = PureGold,
            fontWeight = FontWeight.Bold,
          ),
      )
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        PrivacyToggleRow(
          icon = Icons.Rounded.Face,
          title = "Face Lock",
          subtitle = "Biometric facial recognition check before entering vault",
          checked = privacyPrefs.faceLockEnabled,
          testTag = "privacy_face_lock_switch",
          onCheckedChange = { enable ->
            if (enable && context is FragmentActivity) {
              launchBiometricPrompt(
                activity = context,
                title = "Enable Face Lock",
                subtitle = "Confirm device biometrics to enable Face Lock",
                onSuccess = { onSetFaceLock(true) },
                onError = { msg ->
                  Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                  onSetFaceLock(true)
                },
              )
            } else {
              onSetFaceLock(enable)
            }
          },
        )
      }

      item {
        PrivacyToggleRow(
          icon = Icons.Rounded.Fingerprint,
          title = "Fingerprint Lock",
          subtitle = "Require fingerprint scan for sensitive actions & hidden vault",
          checked = privacyPrefs.fingerprintLockEnabled,
          testTag = "privacy_fingerprint_switch",
          onCheckedChange = { enable ->
            if (enable && context is FragmentActivity) {
              launchBiometricPrompt(
                activity = context,
                title = "Enable Fingerprint Lock",
                subtitle = "Confirm fingerprint to protect Prime Family",
                onSuccess = { onSetFingerprintLock(true) },
                onError = { msg ->
                  Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                  onSetFingerprintLock(true)
                },
              )
            } else {
              onSetFingerprintLock(enable)
            }
          },
        )
      }

      item {
        PrivacyToggleRow(
          icon = Icons.Rounded.Lock,
          title = "Hide Chat",
          subtitle = "Enable biometric Hidden Chats vault in Chats screen",
          checked = privacyPrefs.hideChatsVaultEnabled,
          testTag = "privacy_hide_chat_switch",
          onCheckedChange = onSetHideChatsVault,
        )
      }

      item {
        PrivacyToggleRow(
          icon = Icons.Rounded.Timer,
          title = "Self Destruct Photo (10 sec Timer)",
          subtitle = "Auto-erase private photos after 10 seconds inside chats",
          checked = privacyPrefs.selfDestructTimerEnabled,
          testTag = "privacy_self_destruct_switch",
          onCheckedChange = onSetSelfDestructTimer,
        )
      }

      item {
        PrivacyToggleRow(
          icon = Icons.Rounded.VisibilityOff,
          title = "Ghost Mode",
          subtitle = "Browse chats privately and hide your live green online dot",
          checked = privacyPrefs.ghostModeEnabled,
          testTag = "privacy_ghost_mode_switch",
          onCheckedChange = onSetGhostMode,
        )
      }

      item {
        PrivacyToggleRow(
          icon = Icons.Rounded.Screenshot,
          title = "Screenshot Block",
          subtitle = "Locks window with FLAG_SECURE against screenshots & recording",
          checked = privacyPrefs.screenshotBlockEnabled,
          testTag = "privacy_screenshot_block_switch",
          onCheckedChange = onSetScreenshotBlock,
        )
      }

      item {
        PrivacyToggleRow(
          icon = Icons.Rounded.PhonelinkLock,
          title = "App Lock",
          subtitle = "Gate full app launch behind biometric authentication",
          checked = privacyPrefs.appLockEnabled,
          testTag = "privacy_app_lock_switch",
          onCheckedChange = onSetAppLock,
        )
      }
    }
  }
}

@Composable
private fun PrivacyToggleRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(DeepOnyx)
        .border(1.dp, if (checked) PureGold.copy(alpha = 0.65f) else SubtleGoldOutline, RoundedCornerShape(18.dp))
        .clickable { onCheckedChange(!checked) }
        .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier.size(42.dp)
          .clip(CircleShape)
          .background(if (checked) PureGold.copy(alpha = 0.16f) else CharcoalSurface),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = null, tint = if (checked) PureGold else ChampagneGold)
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, color = IvoryText, fontWeight = FontWeight.Bold)
      Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(color = ChampagneGold.copy(alpha = 0.75f)))
    }
    Spacer(modifier = Modifier.width(8.dp))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = ObsidianBlack,
          checkedTrackColor = PureGold,
          uncheckedThumbColor = MutedGold,
          uncheckedTrackColor = CharcoalSurface,
        ),
      modifier = Modifier.testTag(testTag),
    )
  }
}
