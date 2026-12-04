package com.example.ui.alarm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ManOfFajarApplication
import com.example.R
import com.example.alarm.AzanForegroundService
import com.example.domain.model.UserPreferences
import com.example.ui.components.AnimatedAnalogClock
import com.example.ui.components.IslamicGeometricPattern
import com.example.ui.localization.AppStrings
import com.example.ui.theme.CrescentGold
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.ManOfFajarTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AzanRingingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as ManOfFajarApplication
        setContent {
            val prefs by app.container.repository.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
            val activeAlarm by AzanForegroundService.activeAlarm.collectAsStateWithLifecycle()
            val isRinging by AzanForegroundService.isRinging.collectAsStateWithLifecycle()
            val strings = AppStrings.forLanguage(prefs.language)

            LaunchedEffect(isRinging) {
                if (!isRinging) {
                    // Close activity gracefully once audio finishes or is dismissed
                    delay(400)
                    if (!AzanForegroundService.isRinging.value) {
                        finish()
                    }
                }
            }

            ManOfFajarTheme(
                themeStyle = prefs.themeStyle,
                themeMode = prefs.themeMode,
                accentOption = prefs.accentColor,
                reduceMotionOverride = prefs.reduceMotionOverride
            ) {
                AzanRingingScreen(
                    prayerName = activeAlarm?.label ?: "Fajr",
                    snoozeMinutes = activeAlarm?.snoozeMinutes ?: 10,
                    stopLabel = strings.stopAdhanLabel,
                    snoozeLabel = strings.snoozeLabel,
                    onStop = {
                        AzanForegroundService.stopAlarm(this@AzanRingingActivity)
                        finish()
                    },
                    onSnooze = {
                        AzanForegroundService.snoozeAlarm(this@AzanRingingActivity)
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
fun AzanRingingScreen(
    prayerName: String,
    snoozeMinutes: Int,
    stopLabel: String,
    snoozeLabel: String,
    onStop: () -> Unit,
    onSnooze: () -> Unit
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val cal = remember(nowMillis) { Calendar.getInstance().apply { timeInMillis = nowMillis } }
    val timeText = remember(nowMillis) { SimpleDateFormat("hh:mm:ss a", Locale.US).format(Date(nowMillis)) }

    val reducedMotion = LocalReducedMotion.current
    val pulseTransition = rememberInfiniteTransition(label = "ring_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF040507), Color(0xFF0D1117), Color(0xFF050608))
                )
            )
            .safeDrawingPadding()
    ) {
        IslamicGeometricPattern(
            modifier = Modifier.fillMaxSize(),
            tint = CrescentGold.copy(alpha = 0.12f)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(id = R.drawable.man_of_fajar_emblem),
                    contentDescription = "MAN OF FAJAR Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "MAN OF FAJAR™",
                    style = MaterialTheme.typography.titleMedium,
                    color = CrescentGold,
                    letterSpacing = 2.6.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    color = CrescentGold.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "AZAN CALL TO PRAYER",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrescentGold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = prayerName.uppercase(),
                    style = MaterialTheme.typography.displayMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.scale(if (reducedMotion) 1f else pulseScale)
                ) {
                    AnimatedAnalogClock(
                        hour = cal.get(Calendar.HOUR_OF_DAY),
                        minute = cal.get(Calendar.MINUTE),
                        second = cal.get(Calendar.SECOND),
                        modifier = Modifier.size(148.dp),
                        ringColor = CrescentGold,
                        dialColor = Color(0xFF13161D),
                        handColor = Color.White
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = timeText,
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Playing Uploaded Adhan Audio",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFA0A7B4)
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStop,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrescentGold,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("stop_adhan_button")
                ) {
                    Icon(Icons.Filled.NotificationsOff, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stopLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onSnooze,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("snooze_adhan_button")
                ) {
                    Icon(Icons.Filled.Snooze, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "$snoozeLabel ($snoozeMinutes min)",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
            }
        }
    }
}
