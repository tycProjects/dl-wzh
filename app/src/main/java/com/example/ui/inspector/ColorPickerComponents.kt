package com.example.ui.inspector

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import kotlin.math.roundToInt

private val CURATED_SWATCHES = listOf(
    0xFFFFFFFFL, 0xFF000000L, 0xFF00E676L, 0xFF2EE6D6L,
    0xFF8B5CF6L, 0xFFFF2E54L, 0xFFFFC857L, 0xFFF97316L,
    0xFF38BDF8L, 0xFFEC4899L, 0xFF00B140L, 0xFF0047BBL
)

@Composable
fun ColorSelectorRow(
    label: String,
    selectedArgb: Long,
    allowTransparent: Boolean = false,
    onColorSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showFullPicker by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            Text(
                text = if (selectedArgb == 0L) "স্বচ্ছ" else String.format("#%06X", (selectedArgb and 0xFFFFFFL)),
                style = MaterialTheme.typography.labelSmall,
                color = NeonEmerald
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (allowTransparent) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(cs.surfaceVariant)
                        .border(
                            width = if (selectedArgb == 0L) 2.5.dp else 1.dp,
                            color = if (selectedArgb == 0L) ElectricCyan else cs.outline,
                            shape = CircleShape
                        )
                        .clickable { onColorSelected(0L) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("×", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }

            CURATED_SWATCHES.forEach { argb ->
                val isSelected = selectedArgb == argb
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) ElectricCyan else cs.outline,
                            shape = CircleShape
                        )
                        .clickable { onColorSelected(argb) }
                )
            }

            Surface(
                modifier = Modifier
                    .height(30.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .clickable { showFullPicker = true }
                    .testTag("open_custom_color_picker"),
                color = cs.surfaceVariant,
                shape = RoundedCornerShape(15.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, NeonEmerald)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Colorize,
                        contentDescription = "কাস্টম রঙ",
                        tint = NeonEmerald,
                        modifier = Modifier.size(14.dp)
                    )
                    Text("কাস্টম", style = MaterialTheme.typography.labelSmall, color = cs.onSurface)
                }
            }
        }
    }

    if (showFullPicker) {
        HsvColorPickerDialog(
            initialArgb = if (selectedArgb == 0L) 0xFF00E676L else selectedArgb,
            allowAlpha = allowTransparent,
            onDismiss = { showFullPicker = false },
            onConfirm = { picked ->
                onColorSelected(picked)
                showFullPicker = false
            }
        )
    }
}

@Composable
fun HsvColorPickerDialog(
    initialArgb: Long,
    allowAlpha: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val initialHsv = remember(initialArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialArgb.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1].coerceAtLeast(0.01f)) }
    var value by remember { mutableFloatStateOf(initialHsv[2].coerceAtLeast(0.05f)) }
    var alpha by remember {
        mutableFloatStateOf(((initialArgb shr 24) and 0xFFL) / 255f)
    }
    if (!allowAlpha && alpha < 1f) {
        alpha = 1f
    }

    val previewInt = AndroidColor.HSVToColor(
        (alpha.coerceIn(0f, 1f) * 255f).roundToInt(),
        floatArrayOf(hue, sat, value)
    )
    val previewArgb = previewInt.toLong() and 0xFFFFFFFFL
    val cs = MaterialTheme.colorScheme

    val hueGradient = remember {
        listOf(
            Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(previewArgb))
                        .border(1.5.dp, cs.outline, CircleShape)
                )
                Text("যেকোনো রঙ নির্বাচন করুন", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Interactive Hue Rainbow Bar
                Text("রঙের ধরণ (Hue ${hue.roundToInt()}°)", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, cs.outline, RoundedCornerShape(10.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { pos ->
                                hue = ((pos.x / size.width.toFloat()).coerceIn(0f, 1f)) * 360f
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                hue = ((change.position.x / size.width.toFloat()).coerceIn(0f, 1f)) * 360f
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRect(brush = Brush.horizontalGradient(hueGradient))
                        val indicatorX = (hue / 360f) * size.width
                        drawCircle(
                            color = Color.White,
                            radius = 12f,
                            center = Offset(indicatorX.coerceIn(12f, size.width - 12f), size.height / 2f)
                        )
                        drawCircle(
                            color = Color.Black,
                            radius = 7f,
                            center = Offset(indicatorX.coerceIn(12f, size.width - 12f), size.height / 2f)
                        )
                    }
                }

                // Saturation slider
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("স্যাচুরেশন", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${(sat * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                    }
                    Slider(
                        value = sat,
                        onValueChange = { sat = it },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = Color(previewArgb), activeTrackColor = Color(previewArgb))
                    )
                }

                // Value / Brightness slider
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("উজ্জ্বলতা", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${(value * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                    }
                    Slider(
                        value = value,
                        onValueChange = { value = it },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = NeonEmerald, activeTrackColor = NeonEmerald)
                    )
                }

                if (allowAlpha) {
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("স্বচ্ছতা (Opacity)", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            Text("${(alpha * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        }
                        Slider(
                            value = alpha,
                            onValueChange = { alpha = it },
                            valueRange = 0.05f..1f,
                            colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("হেক্স কোড:", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    Text(
                        text = String.format("#%08X", previewArgb),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = NeonEmerald
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(previewArgb) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color(0xFF04140B)),
                modifier = Modifier.testTag("confirm_custom_color_button")
            ) {
                Text("ব্যবহার করুন", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )
}
