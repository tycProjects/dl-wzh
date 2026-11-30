package com.example.ui.inspector

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.OverlayAnimation
import com.example.model.OverlayItem
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.VioletPulse
import kotlin.math.roundToInt

data class TextOverlayFormResult(
    val text: String,
    val textColorArgb: Long,
    val bgColorArgb: Long,
    val fontSizeSp: Float,
    val animation: OverlayAnimation,
    val isBold: Boolean,
    val isItalic: Boolean,
    val isUnderline: Boolean,
    val textAlign: Int,
    val hasShadow: Boolean,
    val hasGlow: Boolean,
    val glowColorArgb: Long,
    val glowRadius: Float,
    val hasStroke: Boolean,
    val strokeColorArgb: Long
)

@Composable
fun StyleToggleButton(
    icon: ImageVector,
    active: Boolean,
    desc: String,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = if (active) NeonEmerald.copy(alpha = 0.25f) else cs.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (active) NeonEmerald else cs.outline
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc, tint = if (active) NeonEmerald else cs.onSurface, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun TextOverlayDialog(
    initialOverlay: OverlayItem?,
    onDismiss: () -> Unit,
    onConfirm: (TextOverlayFormResult) -> Unit
) {
    var text by remember { mutableStateOf(initialOverlay?.text ?: "") }
    var textColor by remember { mutableLongStateOf(initialOverlay?.textColorArgb ?: 0xFFFFFFFFL) }
    var bgColor by remember { mutableLongStateOf(initialOverlay?.backgroundColorArgb ?: 0xCC101512L) }
    var fontSize by remember { mutableFloatStateOf(initialOverlay?.fontSizeSp ?: 30f) }
    var animation by remember { mutableStateOf(initialOverlay?.animation ?: OverlayAnimation.FADE) }
    var isBold by remember { mutableStateOf(initialOverlay?.isBold ?: true) }
    var isItalic by remember { mutableStateOf(initialOverlay?.isItalic ?: false) }
    var isUnderline by remember { mutableStateOf(initialOverlay?.isUnderline ?: false) }
    var textAlign by remember { mutableIntStateOf(initialOverlay?.textAlign ?: 1) }
    var hasShadow by remember { mutableStateOf(initialOverlay?.hasShadow ?: true) }
    var hasGlow by remember { mutableStateOf(initialOverlay?.hasGlow ?: false) }
    var glowColor by remember { mutableLongStateOf(initialOverlay?.glowColorArgb ?: 0xFF00E676L) }
    var glowRadius by remember { mutableFloatStateOf(initialOverlay?.glowRadius ?: 20f) }
    var hasStroke by remember { mutableStateOf(initialOverlay?.hasStroke ?: false) }
    var strokeColor by remember { mutableLongStateOf(initialOverlay?.strokeColorArgb ?: 0xFF000000L) }

    val cs = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = {
            Text(
                text = if (initialOverlay == null) "টেক্সট ওভারলে যোগ করুন" else "টেক্সট এডিট করুন",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live Preview Strip
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF070A08))
                        .border(1.dp, cs.outline, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    contentAlignment = when (textAlign) {
                        0 -> Alignment.CenterStart
                        2 -> Alignment.CenterEnd
                        else -> Alignment.Center
                    }
                ) {
                    val previewShadow = when {
                        hasGlow -> Shadow(color = Color(glowColor), offset = Offset.Zero, blurRadius = glowRadius)
                        hasShadow -> Shadow(color = Color.Black, offset = Offset(3f, 3f), blurRadius = 6f)
                        else -> null
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (bgColor == 0L) Color.Transparent else Color(bgColor))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = text.ifBlank { "Deshi Edit প্রিভিউ" },
                            color = Color(textColor),
                            fontSize = (fontSize * 0.72f).coerceIn(14f, 34f).sp,
                            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = if (isUnderline) TextDecoration.Underline else TextDecoration.None,
                            textAlign = when (textAlign) {
                                0 -> TextAlign.Start
                                2 -> TextAlign.End
                                else -> TextAlign.Center
                            },
                            style = TextStyle(shadow = previewShadow)
                        )
                    }
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("এখানে লিখুন (বাংলা বা English)") },
                    placeholder = { Text("উদাহরণ: Deshi Edit") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("text_overlay_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StyleToggleButton(Icons.Default.FormatBold, isBold, "Bold") { isBold = !isBold }
                        StyleToggleButton(Icons.Default.FormatItalic, isItalic, "Italic") { isItalic = !isItalic }
                        StyleToggleButton(Icons.Default.FormatUnderlined, isUnderline, "Underline") { isUnderline = !isUnderline }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StyleToggleButton(Icons.AutoMirrored.Filled.FormatAlignLeft, textAlign == 0, "Left") { textAlign = 0 }
                        StyleToggleButton(Icons.Default.FormatAlignCenter, textAlign == 1, "Center") { textAlign = 1 }
                        StyleToggleButton(Icons.AutoMirrored.Filled.FormatAlignRight, textAlign == 2, "Right") { textAlign = 2 }
                    }
                }

                ColorSelectorRow(
                    label = "টেক্সটের রঙ (যেকোনো কালার)",
                    selectedArgb = textColor,
                    onColorSelected = { textColor = it }
                )

                ColorSelectorRow(
                    label = "ব্যাকগ্রাউন্ড বক্স",
                    selectedArgb = bgColor,
                    allowTransparent = true,
                    onColorSelected = { bgColor = it }
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("সাইজ ${fontSize.roundToInt()}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(68.dp))
                    Slider(
                        value = fontSize,
                        onValueChange = { fontSize = it },
                        valueRange = 18f..60f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = NeonEmerald, activeTrackColor = NeonEmerald)
                    )
                }

                // Glow controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("টেক্সট গ্লো (Glow)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Switch(checked = hasGlow, onCheckedChange = { hasGlow = it }, modifier = Modifier.testTag("text_glow_switch"))
                }
                if (hasGlow) {
                    ColorSelectorRow(
                        label = "গ্লো রঙ",
                        selectedArgb = glowColor,
                        onColorSelected = { glowColor = it }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("গ্লো রেডিয়াস ${glowRadius.roundToInt()}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(106.dp))
                        Slider(
                            value = glowRadius,
                            onValueChange = { glowRadius = it },
                            valueRange = 6f..42f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Shadow & Stroke controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ড্রপ শ্যাডো (Shadow)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = hasShadow, onCheckedChange = { hasShadow = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("আউটলাইন স্ট্রোক (Stroke)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = hasStroke, onCheckedChange = { hasStroke = it })
                }
                if (hasStroke) {
                    ColorSelectorRow(
                        label = "স্ট্রোক রঙ",
                        selectedArgb = strokeColor,
                        onColorSelected = { strokeColor = it }
                    )
                }

                Text("অ্যানিমেশন", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(OverlayAnimation.entries) { anim ->
                        FilterChip(
                            selected = animation == anim,
                            onClick = { animation = anim },
                            label = { Text(anim.labelBn) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        TextOverlayFormResult(
                            text = text.ifBlank { "Deshi Edit" },
                            textColorArgb = textColor,
                            bgColorArgb = bgColor,
                            fontSizeSp = fontSize,
                            animation = animation,
                            isBold = isBold,
                            isItalic = isItalic,
                            isUnderline = isUnderline,
                            textAlign = textAlign,
                            hasShadow = hasShadow,
                            hasGlow = hasGlow,
                            glowColorArgb = glowColor,
                            glowRadius = glowRadius,
                            hasStroke = hasStroke,
                            strokeColorArgb = strokeColor
                        )
                    )
                },
                modifier = Modifier.testTag("confirm_text_overlay_button"),
                colors = ButtonDefaults.buttonColors(containerColor = VioletPulse, contentColor = Color.White)
            ) {
                Text(if (initialOverlay == null) "যোগ করুন" else "আপডেট করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )
}
