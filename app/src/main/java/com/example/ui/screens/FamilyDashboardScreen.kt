package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.CalendarEvent
import com.example.data.KharchaEntry
import com.example.data.SosAlert
import com.example.ui.components.computeDailyPrayerTimes
import com.example.ui.state.HubStreamState
import com.example.ui.theme.AntiqueGold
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
import com.google.android.gms.location.LocationServices
import java.text.NumberFormat
import java.util.Locale

private val SosCrimson = Color(0xFFDC2626)
private val SosDarkCrimson = Color(0xFF7F1D1D)

@Composable
fun FamilyDashboardScreen(
  currentCoordinates: Pair<Double, Double>,
  isLiveLocationSharing: Boolean,
  prayerAlertsEnabled: Boolean,
  kharchaState: HubStreamState<List<KharchaEntry>>,
  calendarState: HubStreamState<List<CalendarEvent>>,
  sosAlertsState: HubStreamState<List<SosAlert>>,
  onUpdateLocation: (Double, Double, Boolean) -> Unit,
  onTriggerSos: () -> Unit,
  onTogglePrayerAlerts: (Boolean) -> Unit,
  onAddKharcha: (String, String, String, String) -> Unit,
  onDeleteKharcha: (String) -> Unit,
  onAddCalendarEvent: (String, String, String, String) -> Unit,
  onDeleteCalendarEvent: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showSosConfirmDialog by remember { mutableStateOf(false) }
  var showAddKharchaDialog by remember { mutableStateOf(false) }
  var showAddEventDialog by remember { mutableStateOf(false) }

  val locationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

  @SuppressLint("MissingPermission")
  fun fetchDeviceLocation() {
    if (
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    ) {
      locationClient.lastLocation
        .addOnSuccessListener { loc ->
          if (loc != null) {
            onUpdateLocation(loc.latitude, loc.longitude, true)
          } else {
            onUpdateLocation(currentCoordinates.first, currentCoordinates.second, true)
          }
        }
        .addOnFailureListener {
          onUpdateLocation(currentCoordinates.first, currentCoordinates.second, true)
        }
    }
  }

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) fetchDeviceLocation()
    }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) onTogglePrayerAlerts(true)
    }

  val prayerTimes =
    remember(currentCoordinates) {
      computeDailyPrayerTimes(currentCoordinates.first, currentCoordinates.second)
    }
  val kharchaList = (kharchaState as? HubStreamState.Success)?.data.orEmpty()
  val eventsList = (calendarState as? HubStreamState.Success)?.data.orEmpty()
  val sosAlerts = (sosAlertsState as? HubStreamState.Success)?.data.orEmpty()

  val totalKharcha = kharchaList.sumOf { it.amount }
  val formattedTotal =
    NumberFormat.getNumberInstance(Locale.US).format(totalKharcha.toLong())

  LazyColumn(
    modifier = modifier.fillMaxSize().background(ObsidianBlack).testTag("family_dashboard_screen"),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      Text(
        text = stringResource(R.string.family_dashboard_title),
        style =
          MaterialTheme.typography.headlineMedium.copy(
            fontFamily = CinzelFontFamily,
            color = PureGold,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
          ),
      )
    }

    // 1. Red SOS Emergency Card
    item {
      SosEmergencyCard(
        latestSos = sosAlerts.firstOrNull(),
        onSosClick = { showSosConfirmDialog = true },
        onDialEmergency = {
          context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:1122")))
        },
      )
    }

    // 2. Live Location Map Card
    item {
      LiveLocationMapCard(
        coordinates = currentCoordinates,
        isSharing = isLiveLocationSharing,
        onRefreshLocation = {
          if (
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
              PackageManager.PERMISSION_GRANTED
          ) {
            fetchDeviceLocation()
          } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
          }
        },
      )
    }

    // 3. Prayer Time Alert Card
    item {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(DeepOnyx)
            .border(1.dp, SubtleGoldOutline, RoundedCornerShape(22.dp))
            .padding(18.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Mosque, contentDescription = null, tint = PureGold)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.family_prayer_title),
              style = MaterialTheme.typography.titleMedium.copy(color = PureGold, fontWeight = FontWeight.Bold),
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Switch(
              checked = prayerAlertsEnabled,
              onCheckedChange = { wantEnable ->
                if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                  val granted =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                      PackageManager.PERMISSION_GRANTED
                  if (granted) onTogglePrayerAlerts(true)
                  else notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                  onTogglePrayerAlerts(wantEnable)
                }
              },
              colors =
                SwitchDefaults.colors(
                  checkedThumbColor = ObsidianBlack,
                  checkedTrackColor = PureGold,
                  uncheckedThumbColor = MutedGold,
                  uncheckedTrackColor = CharcoalSurface,
                ),
              modifier = Modifier.testTag("prayer_alerts_switch"),
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          items(prayerTimes) { prayer ->
            Column(
              modifier =
                Modifier.clip(RoundedCornerShape(14.dp))
                  .background(
                    if (prayer.isNext) Brush.verticalGradient(listOf(PureGold, AntiqueGold))
                    else Brush.verticalGradient(listOf(CharcoalSurface, CharcoalSurface))
                  )
                  .border(1.dp, if (prayer.isNext) PureGold else SubtleGoldOutline, RoundedCornerShape(14.dp))
                  .padding(horizontal = 14.dp, vertical = 10.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = prayer.name,
                style =
                  MaterialTheme.typography.labelLarge.copy(
                    color = if (prayer.isNext) ObsidianBlack else ChampagneGold,
                    fontWeight = FontWeight.Bold,
                  ),
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = prayer.timeFormatted,
                style =
                  MaterialTheme.typography.bodyMedium.copy(
                    color = if (prayer.isNext) ObsidianBlack else IvoryText,
                    fontWeight = FontWeight.SemiBold,
                  ),
              )
              if (prayer.isNext) {
                Text("NEXT", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianBlack, fontWeight = FontWeight.Bold))
              }
            }
          }
        }
      }
    }

    // 4. Family Calendar & Birthday Reminders
    item {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(DeepOnyx)
            .border(1.dp, SubtleGoldOutline, RoundedCornerShape(22.dp))
            .padding(18.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = PureGold)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.family_calendar_title),
              style = MaterialTheme.typography.titleMedium.copy(color = PureGold, fontWeight = FontWeight.Bold),
            )
          }
          IconButton(
            onClick = { showAddEventDialog = true },
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .background(CharcoalSurface)
                .border(1.dp, SubtleGoldOutline, CircleShape)
                .testTag("add_calendar_event_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add Event", tint = PureGold)
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        if (eventsList.isEmpty()) {
          Text("No upcoming events or birthdays.", color = MutedGold)
        } else {
          eventsList.forEach { ev ->
            val isBirthday = ev.category.equals("BIRTHDAY", ignoreCase = true)
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .padding(vertical = 5.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(CharcoalSurface)
                  .border(
                    1.dp,
                    if (isBirthday) PureGold else SubtleGoldOutline,
                    RoundedCornerShape(14.dp),
                  )
                  .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = if (isBirthday) Icons.Rounded.Cake else Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = if (isBirthday) PureGold else ChampagneGold,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(ev.title, color = IvoryText, fontWeight = FontWeight.SemiBold)
                Text(
                  text = "${ev.dateLabel} • ${ev.category}" + if (!ev.notes.isNullOrBlank()) " • ${ev.notes}" else "",
                  style = MaterialTheme.typography.labelSmall.copy(color = ChampagneGold.copy(alpha = 0.78f)),
                )
              }
              IconButton(onClick = { onDeleteCalendarEvent(ev.id) }) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete event", tint = MutedGold)
              }
            }
          }
        }
      }
    }

    // 5. Money Tracker with Kharcha List
    item {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(DeepOnyx)
            .border(1.dp, SubtleGoldOutline, RoundedCornerShape(22.dp))
            .padding(18.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = PureGold)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.family_kharcha_title),
              style = MaterialTheme.typography.titleMedium.copy(color = PureGold, fontWeight = FontWeight.Bold),
            )
          }
          IconButton(
            onClick = { showAddKharchaDialog = true },
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .background(PureGold)
                .testTag("add_kharcha_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add Kharcha", tint = ObsidianBlack)
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(Brush.horizontalGradient(listOf(ElevatedOnyx, CharcoalSurface)))
              .border(1.dp, PureGold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
              .padding(14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Total Family Kharcha", color = ChampagneGold, style = MaterialTheme.typography.bodyMedium)
            Text(
              text = "PKR $formattedTotal",
              style = MaterialTheme.typography.titleLarge.copy(color = PureGold, fontWeight = FontWeight.Bold),
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (kharchaList.isEmpty()) {
          Text("No expenses recorded yet.", color = MutedGold)
        } else {
          kharchaList.forEach { entry ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .padding(vertical = 4.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(CharcoalSurface)
                  .border(1.dp, SubtleGoldOutline, RoundedCornerShape(14.dp))
                  .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(entry.title, color = IvoryText, fontWeight = FontWeight.SemiBold)
                Text(
                  text = "${entry.category} • Paid by ${entry.paidBy} • ${entry.dateLabel}",
                  style = MaterialTheme.typography.labelSmall.copy(color = ChampagneGold.copy(alpha = 0.72f)),
                )
              }
              Text(
                text = "PKR ${entry.amount.toLong()}",
                color = PureGold,
                fontWeight = FontWeight.Bold,
              )
              IconButton(onClick = { onDeleteKharcha(entry.id) }) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete expense", tint = MutedGold)
              }
            }
          }
        }
      }
    }
  }

  if (showSosConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showSosConfirmDialog = false },
      containerColor = DeepOnyx,
      title = { Text("Dispatch SOS Emergency?", color = SosCrimson, fontFamily = CinzelFontFamily) },
      text = {
        Text(
          text = "This logs an active SOS emergency alert with your live GPS coordinates (${"%.4f".format(currentCoordinates.first)}, ${"%.4f".format(currentCoordinates.second)}) to your Prime Family vault.",
          color = IvoryText,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            triggerSosVibration(context)
            onTriggerSos()
            showSosConfirmDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = SosCrimson, contentColor = IvoryText),
        ) {
          Text("SEND SOS NOW", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showSosConfirmDialog = false }) {
          Text("Cancel", color = ChampagneGold)
        }
      },
    )
  }

  if (showAddKharchaDialog) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Groceries") }
    var paidBy by remember { mutableStateOf("Baba") }
    AlertDialog(
      onDismissRequest = { showAddKharchaDialog = false },
      containerColor = DeepOnyx,
      title = { Text("Add Family Kharcha", color = PureGold, fontFamily = CinzelFontFamily) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Expense Title", color = MutedGold) },
            singleLine = true,
            colors = goldFieldColors(),
          )
          OutlinedTextField(
            value = amount,
            onValueChange = { amount = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = { Text("Amount (PKR)", color = MutedGold) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            colors = goldFieldColors(),
          )
          OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text("Category", color = MutedGold) },
            singleLine = true,
            colors = goldFieldColors(),
          )
          OutlinedTextField(
            value = paidBy,
            onValueChange = { paidBy = it },
            label = { Text("Paid By", color = MutedGold) },
            singleLine = true,
            colors = goldFieldColors(),
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            onAddKharcha(title, amount, category, paidBy)
            showAddKharchaDialog = false
          }
        ) {
          Text("Save", color = PureGold, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddKharchaDialog = false }) { Text("Cancel", color = MutedGold) }
      },
    )
  }

  if (showAddEventDialog) {
    var title by remember { mutableStateOf("") }
    var dateLabel by remember { mutableStateOf("May 24") }
    var category by remember { mutableStateOf("BIRTHDAY") }
    var notes by remember { mutableStateOf("") }
    val categories = listOf("EVENT", "BIRTHDAY", "PRAYER", "TRAVEL")
    AlertDialog(
      onDismissRequest = { showAddEventDialog = false },
      containerColor = DeepOnyx,
      title = { Text("Add Family Event / Birthday", color = PureGold, fontFamily = CinzelFontFamily) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Event or Birthday Title", color = MutedGold) },
            singleLine = true,
            colors = goldFieldColors(),
          )
          OutlinedTextField(
            value = dateLabel,
            onValueChange = { dateLabel = it },
            label = { Text("Date (e.g., May 24)", color = MutedGold) },
            singleLine = true,
            colors = goldFieldColors(),
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(categories) { cat ->
              FilterChip(
                selected = category == cat,
                onClick = { category = cat },
                label = { Text(cat) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = PureGold,
                    selectedLabelColor = ObsidianBlack,
                    containerColor = CharcoalSurface,
                    labelColor = ChampagneGold,
                  ),
              )
            }
          }
          OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (optional)", color = MutedGold) },
            singleLine = true,
            colors = goldFieldColors(),
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            onAddCalendarEvent(title, dateLabel, category, notes)
            showAddEventDialog = false
          }
        ) {
          Text("Add", color = PureGold, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddEventDialog = false }) { Text("Cancel", color = MutedGold) }
      },
    )
  }
}

@Composable
private fun SosEmergencyCard(
  latestSos: SosAlert?,
  onSosClick: () -> Unit,
  onDialEmergency: () -> Unit,
) {
  val infinite = rememberInfiniteTransition(label = "sos_pulse")
  val pulse by
    infinite.animateFloat(
      initialValue = 0.65f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "sos_alpha",
    )

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(Brush.horizontalGradient(listOf(SosDarkCrimson.copy(alpha = 0.45f), DeepOnyx)))
        .border(1.5.dp, SosCrimson.copy(alpha = pulse), RoundedCornerShape(22.dp))
        .padding(16.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Button(
        onClick = onSosClick,
        colors = ButtonDefaults.buttonColors(containerColor = SosCrimson, contentColor = IvoryText),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.weight(1f).height(56.dp).testTag("sos_emergency_button"),
      ) {
        Icon(Icons.Rounded.Warning, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.family_sos_button),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
        )
      }

      Spacer(modifier = Modifier.width(10.dp))

      OutlinedButton(
        onClick = onDialEmergency,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.height(56.dp),
      ) {
        Icon(Icons.Rounded.Call, contentDescription = "Dial emergency", tint = IvoryText)
      }
    }

    if (latestSos != null) {
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = "Last SOS logged: ${"%.4f".format(latestSos.latitude)}, ${"%.4f".format(latestSos.longitude)} (${latestSos.status})",
        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFCA5A5)),
      )
    }
  }
}

@Composable
private fun LiveLocationMapCard(
  coordinates: Pair<Double, Double>,
  isSharing: Boolean,
  onRefreshLocation: () -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(DeepOnyx)
        .border(1.dp, SubtleGoldOutline, RoundedCornerShape(22.dp))
        .padding(18.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = PureGold)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.family_live_map_title),
          style = MaterialTheme.typography.titleMedium.copy(color = PureGold, fontWeight = FontWeight.Bold),
        )
      }

      Row(
        modifier =
          Modifier.clip(RoundedCornerShape(50))
            .background(CharcoalSurface)
            .border(1.dp, PureGold.copy(alpha = 0.6f), RoundedCornerShape(50))
            .clickable(onClick = onRefreshLocation)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("update_gps_location_button"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = PureGold, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = if (isSharing) "GPS Live" else "Share GPS",
          style = MaterialTheme.typography.labelSmall.copy(color = PureGold, fontWeight = FontWeight.Bold),
        )
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Luxury Radar Map Grid Canvas
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(170.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(Color(0xFF060608))
          .border(1.dp, SubtleGoldOutline, RoundedCornerShape(16.dp)),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        // Grid lines
        val step = 42f
        var x = 0f
        while (x < size.width) {
          drawLine(PureGold.copy(alpha = 0.08f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
          x += step
        }
        var y = 0f
        while (y < size.height) {
          drawLine(PureGold.copy(alpha = 0.08f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
          y += step
        }
        // Radar circles
        drawCircle(PureGold.copy(alpha = 0.25f), radius = size.minDimension * 0.2f, center = center, style = Stroke(1.5f))
        drawCircle(PureGold.copy(alpha = 0.16f), radius = size.minDimension * 0.4f, center = center, style = Stroke(1.5f))
        // Me marker
        drawCircle(PureGold, radius = 11f, center = center)
        // Family pins
        drawCircle(Color(0xFF22C55E), radius = 8f, center = Offset(size.width * 0.26f, size.height * 0.34f))
        drawCircle(Color(0xFF22C55E), radius = 8f, center = Offset(size.width * 0.72f, size.height * 0.28f))
        drawCircle(Color(0xFF22C55E), radius = 8f, center = Offset(size.width * 0.65f, size.height * 0.74f))
      }

      Row(
        modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        LocationPinChip("Baba • Home")
        LocationPinChip("Ammi • Home")
        LocationPinChip("Sara • Campus")
      }

      Text(
        text = "My Coordinates: ${"%.4f".format(coordinates.first)}, ${"%.4f".format(coordinates.second)}",
        style = MaterialTheme.typography.labelSmall.copy(color = ChampagneGold),
        modifier =
          Modifier.align(Alignment.BottomStart)
            .padding(10.dp)
            .clip(RoundedCornerShape(50))
            .background(ObsidianBlack.copy(alpha = 0.8f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
      )
    }
  }
}

@Composable
private fun LocationPinChip(label: String) {
  Row(
    modifier =
      Modifier.clip(RoundedCornerShape(50))
        .background(ObsidianBlack.copy(alpha = 0.82f))
        .border(1.dp, SubtleGoldOutline, RoundedCornerShape(50))
        .padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF22C55E)))
    Spacer(modifier = Modifier.width(5.dp))
    Text(label, style = MaterialTheme.typography.labelSmall.copy(color = IvoryText))
  }
}

@Composable
private fun goldFieldColors() =
  OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PureGold,
    unfocusedBorderColor = SubtleGoldOutline,
    focusedTextColor = IvoryText,
    unfocusedTextColor = IvoryText,
  )

@Suppress("DEPRECATION")
private fun triggerSosVibration(context: Context) {
  try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
      vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(450, VibrationEffect.DEFAULT_AMPLITUDE))
    } else {
      val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        v?.vibrate(VibrationEffect.createOneShot(450, VibrationEffect.DEFAULT_AMPLITUDE))
      } else {
        v?.vibrate(450)
      }
    }
  } catch (_: Exception) {
  }
}
