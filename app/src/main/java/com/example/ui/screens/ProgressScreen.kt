package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppLanguage
import com.example.domain.model.PrayerStatus
import com.example.domain.model.PrayerType
import com.example.ui.localization.AppStrings
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.StatusCompleted
import com.example.ui.theme.StatusMissed
import com.example.ui.viewmodel.MainUiState
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(
    uiState: MainUiState,
    onRecordPrayer: (PrayerType, PrayerStatus) -> Unit,
    onSelectChallengeDays: (Int) -> Unit,
    onCheckInFajr: () -> Unit
) {
    val prefs = uiState.preferences
    val strings = AppStrings.forLanguage(prefs.language)
    val stats = uiState.statistics
    val reducedMotion = LocalReducedMotion.current

    val goalDays = prefs.activeChallengeDays.coerceIn(7, 90)
    val streak = stats?.currentFajrStreak ?: 0
    val challengeProgress = (streak.toFloat() / goalDays.toFloat()).coerceIn(0f, 1f)
    val animatedChallenge by animateFloatAsState(
        targetValue = challengeProgress,
        animationSpec = tween(if (reducedMotion) 0 else 500),
        label = "challenge_progress"
    )
    val fajrCheckedInToday = uiState.todayLogs[PrayerType.FAJR] == PrayerStatus.COMPLETED

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("progress_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Daily Prayer Tracker
        item {
            Text(strings.prayerTrackerTitle, style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Every prayer recorded privately on your device builds consistency. May Allah accept your efforts.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrayerType.fiveDailyPrayers.forEach { prayer ->
                        val status = uiState.todayLogs[prayer] ?: PrayerStatus.NOT_RECORDED
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(prayer.localizedName(prefs.language), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = uiState.dailyPrayerTimes?.entries?.get(prayer)?.formattedTime ?: "--:--",
                                    fontFamily = JetBrainsMonoFont,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = status == PrayerStatus.COMPLETED,
                                    onClick = { onRecordPrayer(prayer, PrayerStatus.COMPLETED) },
                                    label = { Text(strings.completedLabel) },
                                    modifier = Modifier.testTag("tracker_${prayer.id}_completed")
                                )
                                FilterChip(
                                    selected = status == PrayerStatus.MISSED,
                                    onClick = { onRecordPrayer(prayer, PrayerStatus.MISSED) },
                                    label = { Text(strings.missedLabel) },
                                    modifier = Modifier.testTag("tracker_${prayer.id}_missed")
                                )
                                FilterChip(
                                    selected = status == PrayerStatus.NOT_RECORDED,
                                    onClick = { onRecordPrayer(prayer, PrayerStatus.NOT_RECORDED) },
                                    label = { Text(strings.notRecordedLabel) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fajr Challenge Section (7, 30, 90 Days)
        item {
            Text(strings.fajrChallengeTitle, style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7, 30, 90).forEach { days ->
                            FilterChip(
                                selected = goalDays == days,
                                onClick = { onSelectChallengeDays(days) },
                                label = { Text("$days-Day") },
                                modifier = Modifier.testTag("challenge_${days}_chip")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "$streak / $goalDays Days",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${(challengeProgress * 100f).roundToInt()}% Complete • Private Local Progress",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                    }
                    LinearProgressIndicator(
                        progress = { animatedChallenge },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                    )
                    Button(
                        onClick = onCheckInFajr,
                        enabled = !fajrCheckedInToday,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fajr_checkin_button")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (fajrCheckedInToday) "Fajr Checked In Today" else "Daily Fajr Check-In")
                    }
                }
            }
        }

        // Achievement Badges
        item {
            val badges = stats?.badges.orEmpty()
            Text("Achievement Badges", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                badges.chunked(2).forEach { rowBadges ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowBadges.forEach { badge ->
                            Card(
                                modifier = Modifier.weight(1f),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (badge.isUnlocked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                                border = BorderStroke(1.dp, if (badge.isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        imageVector = if (badge.isUnlocked) Icons.Filled.EmojiEvents else Icons.Filled.Lock,
                                        contentDescription = badge.titleEn,
                                        tint = if (badge.isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = when (prefs.language) {
                                            AppLanguage.BANGLA -> badge.titleBn
                                            AppLanguage.ARABIC -> badge.titleAr
                                            else -> badge.titleEn
                                        },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(badge.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Statistics & Analytics
        item {
            Text(strings.statsTitle, style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatTile("Total Prayers", "${stats?.totalCompleted ?: 0}", Modifier.weight(1f))
                StatTile("Completion", "${(stats?.completionPercentage ?: 0f).roundToInt()}%", Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatTile("Fajr Consistency", "${(stats?.fajrConsistencyPercentage ?: 0f).roundToInt()}%", Modifier.weight(1f))
                StatTile("Longest Streak", "${stats?.longestFajrStreak ?: 0} Days", Modifier.weight(1f))
            }
        }

        // Weekly Animated Bar Chart
        item {
            val weekly = stats?.weeklyCounts.orEmpty()
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Weekly Prayer Completion (0–5 / day)", style = MaterialTheme.typography.titleMedium)
                    if (weekly.isEmpty() || weekly.all { it.second == 0 }) {
                        Text(
                            "Record prayers above to see your 7-day consistency chart grow.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val barColor = MaterialTheme.colorScheme.primary
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                        ) {
                            val colWidth = size.width / weekly.size.coerceAtLeast(1)
                            val barW = colWidth * 0.48f
                            weekly.forEachIndexed { idx, (_, count) ->
                                val x = idx * colWidth + (colWidth - barW) / 2f
                                drawRoundRect(
                                    color = trackColor,
                                    topLeft = Offset(x, 8f),
                                    size = Size(barW, size.height - 16f),
                                    cornerRadius = CornerRadius(12f, 12f)
                                )
                                val hRatio = (count / 5f).coerceIn(0f, 1f)
                                val barH = (size.height - 16f) * hRatio
                                if (barH > 0f) {
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(x, size.height - 8f - barH),
                                        size = Size(barW, barH),
                                        cornerRadius = CornerRadius(12f, 12f)
                                    )
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                            weekly.forEach { (day, count) ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(day, style = MaterialTheme.typography.labelSmall)
                                    Text("$count/5", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Monthly 30-Day Progress Chart
        item {
            val monthly = stats?.monthlyCompletionRates.orEmpty()
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("30-Day Salah Consistency Trend", style = MaterialTheme.typography.titleMedium)
                    val barColor = StatusCompleted
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                    ) {
                        val step = size.width / monthly.size.coerceAtLeast(1)
                        val w = (step * 0.65f).coerceAtLeast(3f)
                        monthly.forEachIndexed { idx, ratio ->
                            val x = idx * step
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset(x, 4f),
                                size = Size(w, size.height - 8f),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                            val h = (size.height - 8f) * ratio.coerceIn(0f, 1f)
                            if (h > 0f) {
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(x, size.height - 4f - h),
                                    size = Size(w, h),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent History
        item {
            Text("Recent Prayer History", style = MaterialTheme.typography.titleLarge)
        }
        if (uiState.allLogs.isEmpty()) {
            item {
                Text(
                    "No prayer history recorded yet. Tap any prayer status above to begin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(uiState.allLogs.take(15)) { log ->
                val status = runCatching { PrayerStatus.valueOf(log.status) }.getOrDefault(PrayerStatus.NOT_RECORDED)
                val pType = PrayerType.fromId(log.prayerId)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${log.dateKey} • ${pType.localizedName(prefs.language)}", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = status.name.replace('_', ' '),
                            style = MaterialTheme.typography.labelSmall,
                            color = when (status) {
                                PrayerStatus.COMPLETED -> StatusCompleted
                                PrayerStatus.MISSED -> StatusMissed
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}
