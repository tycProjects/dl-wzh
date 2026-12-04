package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.JetBrainsMonoFont
import java.util.Locale

@Composable
fun AnimatedTimePickerDialog(
    initialHour24: Int,
    initialMinute: Int,
    title: String,
    isPreviewPlaying: Boolean,
    onPreviewToggle: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (hour24: Int, minute: Int) -> Unit
) {
    var isPm by remember { mutableStateOf(initialHour24 >= 12) }
    var hour12 by remember {
        val h = initialHour24 % 12
        mutableIntStateOf(if (h == 0) 12 else h)
    }
    var minute by remember { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }

    val hour24 = remember(hour12, isPm) {
        when {
            !isPm && hour12 == 12 -> 0
            !isPm -> hour12
            isPm && hour12 == 12 -> 12
            else -> hour12 + 12
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge)

                AnimatedAnalogClock(
                    hour = hour24,
                    minute = minute,
                    second = 0,
                    modifier = Modifier.size(144.dp)
                )

                // Digital readout + AM/PM pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", hour12, minute),
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AmPmPill(label = "AM", selected = !isPm) { isPm = false }
                        AmPmPill(label = "PM", selected = isPm) { isPm = true }
                    }
                }

                // Hour and Minute selectors
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StepperBox(
                        label = "Hour",
                        valueText = String.format(Locale.US, "%02d", hour12),
                        onMinus = { hour12 = if (hour12 <= 1) 12 else hour12 - 1 },
                        onPlus = { hour12 = if (hour12 >= 12) 1 else hour12 + 1 },
                        modifier = Modifier.weight(1f)
                    )
                    StepperBox(
                        label = "Minute",
                        valueText = String.format(Locale.US, "%02d", minute),
                        onMinus = { minute = if (minute <= 0) 59 else minute - 1 },
                        onPlus = { minute = if (minute >= 59) 0 else minute + 1 },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Quick minute chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(0, 15, 30, 45).forEach { m ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (minute == m) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { minute = m }
                        ) {
                            Text(
                                text = String.format(Locale.US, ":%02d", m),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onPreviewToggle,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(if (isPreviewPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isPreviewPlaying) "Stop Preview" else "Preview Alarm Sound")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("time_picker_cancel")
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onSave(hour24, minute) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("time_picker_save")
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}

@Composable
private fun AmPmPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun StepperBox(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onMinus) {
                    Icon(Icons.Filled.Remove, contentDescription = "Decrease $label")
                }
                Text(valueText, fontFamily = JetBrainsMonoFont, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onPlus) {
                    Icon(Icons.Filled.Add, contentDescription = "Increase $label")
                }
            }
        }
    }
}
