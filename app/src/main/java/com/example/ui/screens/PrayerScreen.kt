package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.content.IslamicContentRepository
import com.example.domain.model.AppLanguage
import com.example.domain.model.CityLocation
import com.example.domain.model.PrayerType
import com.example.domain.prayer.CityDirectory
import com.example.ui.components.DeviceLocationHelper
import com.example.ui.components.rememberCompassReading
import com.example.ui.localization.AppStrings
import com.example.ui.theme.AmiriArabicFont
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.StatusCompleted
import com.example.ui.viewmodel.MainUiState
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class PrayerSubTab(val label: String) {
    SCHEDULE("Schedule"),
    QIBLA("Qibla"),
    QURAN("Quran"),
    AZKAR("Azkar"),
    NAMES_99("99 Names"),
    HADITH_DUA("Hadith & Dua")
}

@Composable
fun PrayerScreen(
    uiState: MainUiState,
    initialTabQibla: Boolean = false,
    onLocationSelected: (CityLocation) -> Unit
) {
    var selectedSubTab by remember(initialTabQibla) {
        mutableStateOf(if (initialTabQibla) PrayerSubTab.QIBLA else PrayerSubTab.SCHEDULE)
    }
    var showCityPicker by remember { mutableStateOf(false) }

    val prefs = uiState.preferences
    val strings = AppStrings.forLanguage(prefs.language)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("prayer_screen_root")
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(PrayerSubTab.entries) { tab ->
                FilterChip(
                    selected = selectedSubTab == tab,
                    onClick = { selectedSubTab = tab },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("prayer_subtab_${tab.name.lowercase()}")
                )
            }
        }

        when (selectedSubTab) {
            PrayerSubTab.SCHEDULE -> ScheduleSection(
                uiState = uiState,
                title = strings.prayerScheduleTitle,
                onOpenCityPicker = { showCityPicker = true },
                onLocationDetected = onLocationSelected
            )
            PrayerSubTab.QIBLA -> QiblaSection(
                qiblaBearing = uiState.qiblaBearingDegrees,
                locationName = prefs.location.name,
                title = strings.qiblaCompassTitle
            )
            PrayerSubTab.QURAN -> QuranSection(language = prefs.language)
            PrayerSubTab.AZKAR -> AzkarSection(language = prefs.language)
            PrayerSubTab.NAMES_99 -> NinetyNineNamesSection(language = prefs.language)
            PrayerSubTab.HADITH_DUA -> HadithDuaSection(language = prefs.language)
        }
    }

    if (showCityPicker) {
        CityPickerDialog(
            currentCity = prefs.location,
            onDismiss = { showCityPicker = false },
            onSelect = {
                onLocationSelected(it)
                showCityPicker = false
            }
        )
    }
}

@Composable
private fun ScheduleSection(
    uiState: MainUiState,
    title: String,
    onOpenCityPicker: () -> Unit,
    onLocationDetected: (CityLocation) -> Unit
) {
    val context = LocalContext.current
    val prefs = uiState.preferences
    val daily = uiState.dailyPrayerTimes

    val gpsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms.values.any { it }) {
            DeviceLocationHelper.getLastKnownCityLocation(context)?.let(onLocationDetected)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${prefs.location.name}, ${prefs.location.country}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${prefs.calculationMethod.title} • ${prefs.asrMethod.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                if (DeviceLocationHelper.hasLocationPermission(context)) {
                                    DeviceLocationHelper.getLastKnownCityLocation(context)?.let(onLocationDetected)
                                } else {
                                    gpsLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                            Manifest.permission.ACCESS_FINE_LOCATION
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Use GPS")
                        }
                        Button(onClick = onOpenCityPicker, modifier = Modifier.weight(1f)) {
                            Text("Select City")
                        }
                    }
                }
            }
        }

        items(PrayerType.entries) { prayer ->
            val entry = daily?.entries?.get(prayer)
            val isNext = daily?.nextPrayer == prayer
            val adj = prefs.adjustments.forPrayer(prayer)
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isNext) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(
                    1.dp,
                    if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${prayer.localizedName(prefs.language)} (${prayer.displayNameAr})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (isNext) FontWeight.Bold else FontWeight.SemiBold
                        )
                        if (adj != 0) {
                            Text(
                                text = "Manual offset: ${if (adj > 0) "+$adj" else "$adj"} min",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = entry?.formattedTime ?: "--:--",
                        fontFamily = JetBrainsMonoFont,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun QiblaSection(
    qiblaBearing: Double,
    locationName: String,
    title: String
) {
    val compass by rememberCompassReading()
    val targetRotation = (qiblaBearing.toFloat() - compass.azimuthDegrees)
    val animatedNeedle by animateFloatAsState(
        targetValue = targetRotation,
        animationSpec = tween(180),
        label = "qibla_needle"
    )
    val diff = abs(((qiblaBearing - compass.azimuthDegrees + 540.0) % 360.0) - 180.0)
    val isAligned = compass.hasSensors && diff <= 5.0

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "From $locationName toward Makkah (Kaaba)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            val primaryColor = MaterialTheme.colorScheme.primary
            val ringColor = if (isAligned) StatusCompleted else primaryColor
            val onSurface = MaterialTheme.colorScheme.onSurface
            val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(270.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension / 2f - 12f

                    drawCircle(color = surfaceVariant, radius = r, center = Offset(cx, cy))
                    drawCircle(color = ringColor, radius = r, center = Offset(cx, cy), style = Stroke(width = 6f))

                    rotate(-compass.azimuthDegrees, pivot = Offset(cx, cy)) {
                        for (deg in 0 until 360 step 15) {
                            val rad = Math.toRadians(deg - 90.0)
                            val inner = if (deg % 90 == 0) r * 0.78f else r * 0.87f
                            drawLine(
                                color = if (deg == 0) Color(0xFFEF4444) else onSurface.copy(alpha = 0.5f),
                                start = Offset(cx + (inner * kotlin.math.cos(rad)).toFloat(), cy + (inner * kotlin.math.sin(rad)).toFloat()),
                                end = Offset(cx + (r * 0.94f * kotlin.math.cos(rad)).toFloat(), cy + (r * 0.94f * kotlin.math.sin(rad)).toFloat()),
                                strokeWidth = if (deg % 90 == 0) 4f else 1.8f
                            )
                        }
                    }

                    rotate(animatedNeedle, pivot = Offset(cx, cy)) {
                        val arrowPath = Path().apply {
                            moveTo(cx, cy - r * 0.72f)
                            lineTo(cx - 18f, cy + 16f)
                            lineTo(cx, cy)
                            lineTo(cx + 18f, cy + 16f)
                            close()
                        }
                        drawPath(arrowPath, color = ringColor)
                    }
                    drawCircle(color = ringColor, radius = 10f, center = Offset(cx, cy))
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isAligned) "Aligned with Qibla" else "Qibla Bearing: ${qiblaBearing.roundToInt()}° from North",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isAligned) StatusCompleted else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (compass.hasSensors) {
                            "Device Heading: ${compass.azimuthDegrees.roundToInt()}° • ${compass.accuracyLabel}"
                        } else {
                            "Magnetometer/Accelerometer unavailable on this device. Use ${qiblaBearing.roundToInt()}° clockwise from True North."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun QuranSection(language: AppLanguage) {
    val surahs = IslamicContentRepository.quranSurahs
    var selectedSurahIdx by remember { mutableIntStateOf(0) }
    val selected = surahs[selectedSurahIdx]

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(surahs.indices.toList()) { idx ->
                    val s = surahs[idx]
                    FilterChip(
                        selected = selectedSurahIdx == idx,
                        onClick = { selectedSurahIdx = idx },
                        label = {
                            Text(
                                when (language) {
                                    AppLanguage.BANGLA -> s.nameBangla
                                    AppLanguage.ARABIC -> s.nameArabic
                                    else -> s.nameEnglish
                                }
                            )
                        }
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(selected.nameArabic, fontFamily = AmiriArabicFont, fontSize = 26.sp, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "${selected.nameEnglish} • ${selected.revelationPlace}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(selected.ayahs) { ayah ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
                        Text(
                            text = "Ayah ${ayah.numberInSurah}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = ayah.arabic,
                        fontFamily = AmiriArabicFont,
                        fontSize = 23.sp,
                        lineHeight = 36.sp,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                    Text(ayah.transliteration, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (language == AppLanguage.BANGLA) ayah.bangla else ayah.english,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun AzkarSection(language: AppLanguage) {
    var showMorning by remember { mutableStateOf(true) }
    val counts = remember { mutableStateMapOf<String, Int>() }
    val list = if (showMorning) IslamicContentRepository.morningAzkar else IslamicContentRepository.eveningAzkar

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = showMorning, onClick = { showMorning = true }, label = { Text("Morning Azkar") })
                FilterChip(selected = !showMorning, onClick = { showMorning = false }, label = { Text("Evening Azkar") })
            }
        }

        items(list) { dhikr ->
            val current = counts[dhikr.id] ?: 0
            val done = current >= dhikr.targetCount
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, if (done) StatusCompleted else MaterialTheme.colorScheme.outline),
                modifier = Modifier.clickable {
                    if (current < dhikr.targetCount) counts[dhikr.id] = current + 1
                }
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(dhikr.reference, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = if (done) StatusCompleted.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "$current / ${dhikr.targetCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (current > 0) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    Icons.Filled.Refresh,
                                    contentDescription = "Reset counter",
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { counts[dhikr.id] = 0 }
                                )
                            }
                        }
                    }
                    Text(
                        text = dhikr.arabic,
                        fontFamily = AmiriArabicFont,
                        fontSize = 21.sp,
                        lineHeight = 34.sp,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                    Text(dhikr.transliteration, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (language == AppLanguage.BANGLA) dhikr.bangla else dhikr.english,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun NinetyNineNamesSection(language: AppLanguage) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        if (query.isBlank()) IslamicContentRepository.ninetyNineNames
        else IslamicContentRepository.ninetyNineNames.filter {
            it.transliteration.contains(query, ignoreCase = true) ||
                it.englishMeaning.contains(query, ignoreCase = true) ||
                it.banglaMeaning.contains(query, ignoreCase = true) ||
                it.arabic.contains(query)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text("Search 99 Names of Allah...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(filtered) { item ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(item.number.toString(), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.transliteration, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (language == AppLanguage.BANGLA) item.banglaMeaning else item.englishMeaning,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = item.arabic,
                        fontFamily = AmiriArabicFont,
                        fontSize = 24.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun HadithDuaSection(language: AppLanguage) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Authentic Hadiths", style = MaterialTheme.typography.titleLarge)
        }
        items(IslamicContentRepository.hadiths) { h ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(h.arabic, fontFamily = AmiriArabicFont, fontSize = 19.sp, lineHeight = 30.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
                    Text(if (language == AppLanguage.BANGLA) h.bangla else h.english, style = MaterialTheme.typography.bodyLarge)
                    Text("${h.narrator} • ${h.source}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Selected Authentic Duas", style = MaterialTheme.typography.titleLarge)
        }
        items(IslamicContentRepository.duas) { d ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        when (language) {
                            AppLanguage.BANGLA -> d.titleBn
                            AppLanguage.ARABIC -> d.titleAr
                            else -> d.titleEn
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(d.arabic, fontFamily = AmiriArabicFont, fontSize = 19.sp, lineHeight = 30.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
                    Text(d.transliteration, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (language == AppLanguage.BANGLA) d.bangla else d.english, style = MaterialTheme.typography.bodyLarge)
                    Text(d.reference, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun CityPickerDialog(
    currentCity: CityLocation,
    onDismiss: () -> Unit,
    onSelect: (CityLocation) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(search) {
        if (search.isBlank()) CityDirectory.cities
        else CityDirectory.cities.filter {
            it.name.contains(search, ignoreCase = true) || it.country.contains(search, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Location") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search city or country") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.height(280.dp)) {
                    items(filtered) { city ->
                        val selected = city.name == currentCity.name
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(city) }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(city.name, style = MaterialTheme.typography.titleMedium, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                Text("${city.country} • ${city.timeZoneId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
