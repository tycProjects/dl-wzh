package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.EthioCategories
import com.example.data.model.EthioLanguages
import com.example.data.model.LiveSession
import com.example.data.model.UiState
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.theme.AddisGold
import com.example.ui.theme.EthioEmerald
import com.example.ui.theme.HabeshaCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.viewmodel.EthioTikViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatorStudioScreen(
    viewModel: EthioTikViewModel,
    onBack: () -> Unit,
) {
    val myVideos by viewModel.myVideos.collectAsStateWithLifecycle()
    val profile by viewModel.myProfile.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()

    val totalViews = remember(myVideos) { myVideos.sumOf { it.viewsCount } }
    val totalLikes = remember(myVideos) { myVideos.sumOf { it.likesCount } }
    val totalComments = remember(myVideos) { myVideos.sumOf { it.commentsCount } }
    val totalShares = remember(myVideos) { myVideos.sumOf { it.sharesCount } }
    val engagementRate = remember(totalViews, totalLikes, totalComments, totalShares) {
        if (totalViews > 0L) ((totalLikes + totalComments + totalShares) * 100.0 / totalViews) else 0.0
    }

    Scaffold(
        containerColor = ObsidianVoid,
        topBar = {
            TopAppBar(
                title = { Text("Creator Studio & Analytics") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnalyticsMetricCard("Total Views", formatCompactCount(totalViews), EthioEmerald, Modifier.weight(1f))
                    AnalyticsMetricCard("Total Likes", formatCompactCount(totalLikes), HabeshaCrimson, Modifier.weight(1f))
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnalyticsMetricCard(
                        "Engagement",
                        String.format(Locale.US, "%.1f%%", engagementRate),
                        AddisGold,
                        Modifier.weight(1f),
                    )
                    AnalyticsMetricCard(
                        "Followers",
                        formatCompactCount(profile?.followersCount ?: 0L),
                        EthioEmerald,
                        Modifier.weight(1f),
                    )
                }
            }

            // Custom Canvas Performance Bar Chart
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Video Engagement Breakdown", style = MaterialTheme.typography.titleMedium)
                        val chartVideos = myVideos.take(6)
                        if (chartVideos.isEmpty()) {
                            Text(
                                "Publish videos to visualize real-time engagement telemetry here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            val maxScore = chartVideos.maxOf { (it.viewsCount + it.likesCount * 3 + 1L) }.toFloat()
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                            ) {
                                val count = chartVideos.size
                                val barSpacing = 14.dp.toPx()
                                val barWidth = ((size.width - barSpacing * (count - 1)) / count).coerceAtLeast(16f)
                                chartVideos.forEachIndexed { idx, video ->
                                    val score = (video.viewsCount + video.likesCount * 3 + 1L).toFloat()
                                    val ratio = (score / maxScore).coerceIn(0.08f, 1f)
                                    val barHeight = size.height * ratio
                                    val x = idx * (barWidth + barSpacing)
                                    drawRoundRect(
                                        color = if (idx % 2 == 0) EthioEmerald else AddisGold,
                                        topLeft = Offset(x, size.height - barHeight),
                                        size = Size(barWidth, barHeight),
                                        cornerRadius = CornerRadius(10f, 10f),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "Comments: ${formatCompactCount(totalComments)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "Shares: ${formatCompactCount(totalShares)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "Watch Logs: ${watchHistory.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AddisGold,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text("Per-Video Performance", style = MaterialTheme.typography.titleMedium)
            }

            items(myVideos, key = { it.id }) { v ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(v.caption, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Views ${formatCompactCount(v.viewsCount)} • Likes ${formatCompactCount(v.likesCount)} • Comments ${formatCompactCount(v.commentsCount)} • Shares ${formatCompactCount(v.sharesCount)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AddisGold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsMetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium, color = accent, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    viewModel: EthioTikViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.privateSettings.collectAsStateWithLifecycle()
    val transactions by viewModel.walletTransactions.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = ObsidianVoid,
        topBar = {
            TopAppBar(
                title = { Text("Creator Wallet") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = AddisGold)
                            Text("Ethio Coins Balance", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = "${settings?.coinBalance ?: 0L} Coins",
                            style = MaterialTheme.typography.displayLarge,
                            color = AddisGold,
                        )
                        Text(
                            text = String.format(Locale.US, "Creator Earnings: %.2f ETB", settings?.creatorEarningsEtb ?: 0.0),
                            style = MaterialTheme.typography.titleSmall,
                            color = EthioEmerald,
                        )
                        Text(
                            text = "Note: Production Telebirr / Chapa / Google Play Billing payment gateways require merchant credentials.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                Text("Record Test Coin Pack (Ledger Entry)", style = MaterialTheme.typography.titleMedium)
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.topUpCoins(100L, 120.0, "Starter 100 Coins Pack") },
                        modifier = Modifier.weight(1f).testTag("wallet_pack_100"),
                    ) { Text("+100 Coins") }
                    OutlinedButton(
                        onClick = { viewModel.topUpCoins(500L, 550.0, "Creator 500 Coins Pack") },
                        modifier = Modifier.weight(1f).testTag("wallet_pack_500"),
                    ) { Text("+500 Coins") }
                }
            }

            item {
                Text("Transaction Ledger (${transactions.size})", style = MaterialTheme.typography.titleMedium)
            }

            items(transactions, key = { it.id }) { tx ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(tx.description, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${tx.type.uppercase()} • ${formatRelativeTimestamp(tx.createdAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            "+${tx.amountCoins} Coins",
                            style = MaterialTheme.typography.titleSmall,
                            color = EthioEmerald,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveHubScreen(
    viewModel: EthioTikViewModel,
    onBack: () -> Unit,
) {
    val sessions by viewModel.activeLiveSessions.collectAsStateWithLifecycle()
    var liveTitle by remember { mutableStateOf("") }
    var liveCategory by remember { mutableStateOf("Music") }
    var activeHostSessionId by remember { mutableStateOf<String?>(null) }
    var watchingSession by remember { mutableStateOf<LiveSession?>(null) }

    Scaffold(
        containerColor = ObsidianVoid,
        topBar = {
            TopAppBar(
                title = { Text("Ethio Tik LIVE") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Host LIVE Broadcast Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.LiveTv, contentDescription = null, tint = HabeshaCrimson)
                            Text("Go LIVE Now", style = MaterialTheme.typography.titleMedium)
                        }
                        if (activeHostSessionId != null) {
                            val myLive = sessions.firstOrNull { it.id == activeHostSessionId }
                            Text(
                                text = "Broadcasting: ${myLive?.title ?: liveTitle}",
                                style = MaterialTheme.typography.titleSmall,
                                color = EthioEmerald,
                            )
                            Text(
                                text = "${myLive?.viewerCount ?: 1} viewers • ${myLive?.likesCount ?: 0} hearts",
                                style = MaterialTheme.typography.labelMedium,
                                color = AddisGold,
                            )
                            Button(
                                onClick = {
                                    viewModel.endLiveSession(activeHostSessionId!!)
                                    activeHostSessionId = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = HabeshaCrimson),
                                modifier = Modifier.fillMaxWidth().testTag("end_live_button"),
                            ) {
                                Text("End LIVE Broadcast")
                            }
                        } else {
                            OutlinedTextField(
                                value = liveTitle,
                                onValueChange = { if (it.length <= 140) liveTitle = it },
                                label = { Text("LIVE Room Title") },
                                placeholder = { Text("e.g., Addis Evening Acoustic Jam") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("live_title_input"),
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(EthioCategories.take(6)) { cat ->
                                    FilterChip(
                                        selected = liveCategory == cat,
                                        onClick = { liveCategory = cat },
                                        label = { Text(cat) },
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    viewModel.startLiveSession(liveTitle, liveCategory) { id ->
                                        activeHostSessionId = id
                                    }
                                },
                                enabled = liveTitle.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = HabeshaCrimson),
                                modifier = Modifier.fillMaxWidth().testTag("start_live_button"),
                            ) {
                                Text("Start LIVE Room", fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "Real-time room signaling, viewers, and hearts sync via Firestore. Dedicated low-latency RTMP/WebRTC ingest requires an external media server (e.g., LiveKit / Mux / AWS IVS).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Active Watching Room Panel
            watchingSession?.let { room ->
                val liveSnapshot = sessions.firstOrNull { it.id == room.id } ?: room
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = HabeshaCrimson.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Watching @${liveSnapshot.hostUsername}", style = MaterialTheme.typography.titleMedium)
                                IconButton(
                                    onClick = {
                                        viewModel.updateLiveViewerCount(liveSnapshot.id, -1L)
                                        watchingSession = null
                                    },
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Leave room")
                                }
                            }
                            Text(liveSnapshot.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${liveSnapshot.viewerCount} viewers • ${liveSnapshot.likesCount} hearts",
                                style = MaterialTheme.typography.labelMedium,
                                color = AddisGold,
                            )
                            Button(
                                onClick = { viewModel.sendLiveHeart(liveSnapshot.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = HabeshaCrimson),
                            ) {
                                Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Send LIVE Heart")
                            }
                        }
                    }
                }
            }

            item {
                Text("Active LIVE Rooms (${sessions.size})", style = MaterialTheme.typography.titleMedium)
            }

            if (sessions.isEmpty()) {
                item {
                    Text(
                        "No LIVE rooms active right now. Start the first broadcast above!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(sessions, key = { it.id }) { s ->
                    Surface(
                        onClick = {
                            if (watchingSession?.id != s.id) {
                                viewModel.updateLiveViewerCount(s.id, 1L)
                                watchingSession = s
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "@${s.hostUsername} • ${s.category} • ${s.viewerCount} watching",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(color = HabeshaCrimson, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    "JOIN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPrivacyScreen(
    viewModel: EthioTikViewModel,
    onBack: () -> Unit,
    onSignOut: () -> Unit,
) {
    val settings by viewModel.privateSettings.collectAsStateWithLifecycle()

    var privateAccount by remember(settings) { mutableStateOf(settings?.privateAccount ?: false) }
    var allowComments by remember(settings) { mutableStateOf(settings?.allowComments ?: true) }
    var allowDuet by remember(settings) { mutableStateOf(settings?.allowDuet ?: true) }
    var allowMessages by remember(settings) { mutableStateOf(settings?.allowMessages ?: true) }
    var preferredLang by remember(settings) { mutableStateOf(settings?.preferredLanguage ?: "am") }
    var selectedCategories by remember(settings) {
        mutableStateOf((settings?.preferredCategories ?: listOf("Music", "Dance")).toSet())
    }

    Scaffold(
        containerColor = ObsidianVoid,
        topBar = {
            TopAppBar(
                title = { Text("Settings & Privacy") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Privacy Controls", style = MaterialTheme.typography.titleMedium)
                        SettingToggleRow("Private Account", "Hide profile from public Discover directory", privateAccount) {
                            privateAccount = it
                        }
                        SettingToggleRow("Allow Comments", "Let signed-in viewers comment on your videos", allowComments) {
                            allowComments = it
                        }
                        SettingToggleRow("Allow Duet & Stitch", "Allow creators to remix your clips", allowDuet) {
                            allowDuet = it
                        }
                        SettingToggleRow("Allow Direct Messages", "Receive real-time chats from creators", allowMessages) {
                            allowMessages = it
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("For You Recommendation Interests", style = MaterialTheme.typography.titleMedium)
                        Text("Preferred Language", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(EthioLanguages) { (code, label) ->
                                FilterChip(
                                    selected = preferredLang == code,
                                    onClick = { preferredLang = code },
                                    label = { Text(label) },
                                )
                            }
                        }
                        Text("Favorite Categories", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(EthioCategories) { cat ->
                                val picked = cat in selectedCategories
                                FilterChip(
                                    selected = picked,
                                    onClick = {
                                        selectedCategories = if (picked) selectedCategories - cat else selectedCategories + cat
                                    },
                                    label = { Text(cat) },
                                )
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        viewModel.updatePrivacySettings(
                            privateAccount = privateAccount,
                            allowComments = allowComments,
                            allowDuet = allowDuet,
                            allowMessages = allowMessages,
                            preferredLanguage = preferredLang,
                            preferredCategories = selectedCategories.toList(),
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EthioEmerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_settings_button"),
                ) {
                    Text("Save Privacy & Feed Preferences", fontWeight = FontWeight.Bold)
                }
            }

            item {
                OutlinedButton(
                    onClick = { viewModel.clearLocalWatchCache() },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Clear Local Watch History & Cache")
                }
            }

            item {
                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(containerColor = HabeshaCrimson),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpCenterScreen(onBack: () -> Unit) {
    val faqs = remember {
        listOf(
            "How does the For You Recommendation Engine work?" to
                "Ethio Tik ranks public videos using your local watch duration & completion ratio, liked topics, followed creators, hashtag affinity, preferred language, freshness decay, and creator diversity.",
            "How are my videos played on low-RAM Android devices?" to
                "Playback uses Android Media3 ExoPlayer with a conservative low-memory buffer control, releasing players immediately on vertical scroll and lifecycle pause.",
            "How do I upload videos for global streaming?" to
                "Record directly with CameraX or pick from your gallery via Android Photo Picker for instant on-device playback, or paste any HTTPS HLS (.m3u8) / MP4 CDN URL for cross-device streaming.",
            "How is my account secured?" to
                "Authentication uses Google Sign-In via Jetpack Credential Manager, with zero-trust Firestore security rules separating public creator metadata from private user settings and PII.",
        )
    }

    Scaffold(
        containerColor = ObsidianVoid,
        topBar = {
            TopAppBar(
                title = { Text("Help Center & Safety") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(faqs) { (question, answer) ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(question, style = MaterialTheme.typography.titleSmall, color = EthioEmerald)
                        Text(answer, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminModerationScreen(
    viewModel: EthioTikViewModel,
    onBack: () -> Unit,
) {
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    val creators by viewModel.publicCreators.collectAsStateWithLifecycle()
    val videosState by viewModel.publicVideosState.collectAsStateWithLifecycle()
    val videos = (videosState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        containerColor = ObsidianVoid,
        topBar = {
            TopAppBar(
                title = { Text("Admin Moderation Dashboard") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnalyticsMetricCard("Open Reports", reports.count { it.status == "open" }.toString(), HabeshaCrimson, Modifier.weight(1f))
                    AnalyticsMetricCard("Public Creators", creators.size.toString(), EthioEmerald, Modifier.weight(1f))
                    AnalyticsMetricCard("Active Videos", videos.size.toString(), AddisGold, Modifier.weight(1f))
                }
            }

            item { Text("Moderation Reports Queue", style = MaterialTheme.typography.titleMedium) }

            if (reports.isEmpty()) {
                item {
                    Text(
                        "No moderation reports in queue.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(reports, key = { it.id }) { report ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "${report.targetType.uppercase()} • ${report.reason} [${report.status}]",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (report.status == "open") HabeshaCrimson else EthioEmerald,
                            )
                            if (report.details.isNotBlank()) {
                                Text(report.details, style = MaterialTheme.typography.bodySmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { viewModel.adminUpdateReportStatus(report.id, "dismissed") }) {
                                    Text("Dismiss")
                                }
                                Button(
                                    onClick = {
                                        viewModel.adminUpdateReportStatus(report.id, "resolved")
                                        if (report.targetType == "video") {
                                            viewModel.adminModerateVideo(report.targetId, "removed")
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = HabeshaCrimson),
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Resolve & Action")
                                }
                            }
                        }
                    }
                }
            }

            item { Text("Creator Verification Management", style = MaterialTheme.typography.titleMedium) }

            items(creators, key = { it.id }) { creator ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("@${creator.username}", style = MaterialTheme.typography.titleSmall)
                            Text(creator.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(
                            onClick = { viewModel.adminToggleVerifyUser(creator.userId, !creator.verified) },
                        ) {
                            Icon(Icons.Filled.Verified, contentDescription = null, tint = EthioEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (creator.verified) "Unverify" else "Verify")
                        }
                    }
                }
            }
        }
    }
}
