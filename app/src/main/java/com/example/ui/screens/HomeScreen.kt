package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.domain.model.PrayerStatus
import com.example.domain.model.PrayerType
import com.example.ui.components.IslamicGeometricPattern
import com.example.ui.localization.AppStrings
import com.example.ui.theme.AmiriArabicFont
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.StatusCompleted
import com.example.ui.viewmodel.MainUiState
import java.util.Calendar
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    uiState: MainUiState,
    onTogglePrayerCompleted: (PrayerType, PrayerStatus) -> Unit,
    onOpenQibla: () -> Unit,
    onOpenNotifications: () -> Unit
) {
    val prefs = uiState.preferences
    val strings = AppStrings.forLanguage(prefs.language)
    val daily = uiState.dailyPrayerTimes
    val stats = uiState.statistics

    val cal = Calendar.getInstance().apply { timeInMillis = uiState.nowMillis }
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val greeting = when {
        hour in 4..11 -> strings.greetingMorning
        hour in 12..17 -> strings.greetingAfternoon
        else -> strings.greetingEvening
    }

    val remainingMs = ((daily?.nextPrayerEpochMillis ?: uiState.nowMillis) - uiState.nowMillis).coerceAtLeast(0L)
    val remHours = (remainingMs / 3_600_000L)
    val remMins = (remainingMs % 3_600_000L) / 60_000L
    val remSecs = (remainingMs % 60_000L) / 1000L
    val countdownText = String.format(Locale.US, "%02d:%02d:%02d", remHours, remMins, remSecs)

    val completedCount = PrayerType.fiveDailyPrayers.count { uiState.todayLogs[it] == PrayerStatus.COMPLETED }
    val progressAnim by animateFloatAsState(
        targetValue = completedCount / 5f,
        animationSpec = tween(450),
        label = "daily_progress"
    )

    val unreadNotifications = uiState.notificationHistory.count { !it.isRead }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Image(
                        painter = painterResource(id = R.drawable.man_of_fajar_emblem),
                        contentDescription = "MAN OF FAJAR",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "MAN OF FAJAR™",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(onClick = onOpenQibla, modifier = Modifier.testTag("home_qibla_button")) {
                        Icon(Icons.Filled.Explore, contentDescription = strings.qiblaCompassTitle)
                    }
                    IconButton(onClick = onOpenNotifications, modifier = Modifier.testTag("home_notifications_button")) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifications > 0) {
                                    Badge { Text(unreadNotifications.toString()) }
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                        }
                    }
                }
            }
        }

        // Date & Hijri Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(uiState.gregorianDateText, style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = uiState.hijriDate.formatted(prefs.language),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = prefs.location.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Hero Countdown Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                ) {
                    IslamicGeometricPattern(
                        modifier = Modifier
                            .matchParentSize()
                            .padding(8.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    strings.currentPrayerLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = daily?.currentPrayer?.localizedName(prefs.language) ?: "—",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    strings.nextPrayerLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = daily?.nextPrayer?.localizedName(prefs.language) ?: "—",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        AnimatedContent(
                            targetState = countdownText,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(180)) },
                            label = "countdown_anim"
                        ) { timeStr ->
                            Text(
                                text = timeStr,
                                fontFamily = JetBrainsMonoFont,
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        }

                        Text(
                            text = "Until ${daily?.nextPrayer?.localizedName(prefs.language) ?: ""} • ${daily?.entries?.get(daily.nextPrayer)?.formattedTime ?: ""}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Fajr Streak & Daily Progress Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.fajrStreakLabel, style = MaterialTheme.typography.labelLarge)
                        }
                        Text(
                            text = "${stats?.currentFajrStreak ?: 0} Days",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Best: ${stats?.longestFajrStreak ?: 0} days",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.dailyProgressLabel, style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "$completedCount / 5 Salah",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        LinearProgressIndicator(
                            progress = { progressAnim },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                        )
                    }
                }
            }
        }

        // Five Daily Prayers List with status toggle & alarm indicator
        item {
            Text(strings.fiveDailyPrayersTitle, style = MaterialTheme.typography.titleLarge)
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    PrayerType.fiveDailyPrayers.forEach { prayer ->
                        val timeText = daily?.entries?.get(prayer)?.formattedTime ?: "--:--"
                        val status = uiState.todayLogs[prayer] ?: PrayerStatus.NOT_RECORDED
                        val alarmOn = uiState.alarms.firstOrNull { it.prayerId == prayer.id }?.enabled ?: true
                        val isNext = daily?.nextPrayer == prayer

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isNext) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    else MaterialTheme.colorScheme.surface
                                )
                                .clickable {
                                    val nextStatus = if (status == PrayerStatus.COMPLETED) PrayerStatus.NOT_RECORDED else PrayerStatus.COMPLETED
                                    onTogglePrayerCompleted(prayer, nextStatus)
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .testTag("home_prayer_row_${prayer.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (status == PrayerStatus.COMPLETED) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = prayer.displayNameEn,
                                tint = if (status == PrayerStatus.COMPLETED) StatusCompleted else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = prayer.localizedName(prefs.language),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.SemiBold
                                )
                                Text(
                                    text = if (status == PrayerStatus.COMPLETED) strings.completedLabel else if (isNext) strings.nextPrayerLabel else strings.notRecordedLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (alarmOn) {
                                Icon(
                                    Icons.Filled.AlarmOn,
                                    contentDescription = "Alarm Active",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                            Text(
                                text = timeText,
                                fontFamily = JetBrainsMonoFont,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Daily Hadith Card
        item {
            val hadith = uiState.dailyHadith
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.dailyHadithTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = hadith.arabic,
                        fontFamily = AmiriArabicFont,
                        fontSize = 20.sp,
                        lineHeight = 32.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                    Text(
                        text = when (prefs.language) {
                            AppLanguage.BANGLA -> hadith.bangla
                            else -> hadith.english
                        },
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "${hadith.narrator} — ${hadith.source}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Daily Dua Card
        item {
            val dua = uiState.dailyDua
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${strings.dailyDuaTitle}: ${
                            when (prefs.language) {
                                AppLanguage.BANGLA -> dua.titleBn
                                AppLanguage.ARABIC -> dua.titleAr
                                else -> dua.titleEn
                            }
                        }", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = dua.arabic,
                        fontFamily = AmiriArabicFont,
                        fontSize = 20.sp,
                        lineHeight = 32.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                    Text(
                        text = dua.transliteration,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when (prefs.language) {
                            AppLanguage.BANGLA -> dua.bangla
                            else -> dua.english
                        },
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = dua.reference,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
