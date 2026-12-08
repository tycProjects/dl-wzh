package com.tournament.user.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Locale

object C {
    val Top = Color(0xFF4A1280); val Mid = Color(0xFF1E0640); val Bot = Color(0xFF080210)
    val Accent = Color(0xFF9B4FE0); val AccentDark = Color(0xFF6A2FB0)
    val Card = Color(0xFF3A1566); val CardSoft = Color(0x33FFFFFF); val Dark = Color(0xFF141414)
    val Gold = Color(0xFFFFD60A); val Silver = Color(0xFFD9D4E8); val Bronze = Color(0xFFFF9800)
    val Green = Color(0xFF00E676); val Red = Color(0xFFFF4D6D); val Muted = Color(0xFF9D93AD)
    val Bkash = Color(0xFFE2136E); val Nagad = Color(0xFFF7941D)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = C.Accent, background = C.Bot, surface = C.Card, onSurface = Color.White), content = content)
}

@Composable
fun GradientBg(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(C.Top, C.Mid, C.Bot))), content = content)
}

@Composable
fun Bold(t: String, size: Int = 14, color: Color = Color.White, modifier: Modifier = Modifier, align: TextAlign? = null, weight: FontWeight = FontWeight.Bold, maxLines: Int = Int.MAX_VALUE) =
    Text(t, modifier, color = color, fontSize = size.sp, fontWeight = weight, textAlign = align, maxLines = maxLines)

@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Bold(title, 19) }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { trailing() }
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, loading: Boolean = false, enabled: Boolean = true, color: Color = C.Accent, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled && !loading, modifier = modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, disabledContainerColor = color.copy(alpha = .35f))) {
        if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.5.dp) else Bold(text, 16)
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, password: Boolean = false, keyboard: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text) {
    OutlinedTextField(value, onChange, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(14.dp),
        visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = if (password) androidx.compose.ui.text.input.KeyboardType.Password else keyboard),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = C.Accent, unfocusedBorderColor = Color(0x55FFFFFF), focusedLabelColor = C.Accent, unfocusedLabelColor = C.Muted))
}

@Composable
fun Card2(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val m = modifier.fillMaxWidth().clip(shape).background(Color(0x1FFFFFFF)).border(1.dp, Color(0x33B07CFF), shape)
    Column((if (onClick != null) m.clickable(onClick = onClick) else m).padding(16.dp), content = content)
}

@Composable fun Loading() = Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = C.Accent) }
@Composable fun ErrorBox(msg: String, retry: () -> Unit) = Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
    Bold(msg, 15, C.Red, align = TextAlign.Center); Spacer(Modifier.height(14.dp)); PrimaryButton("Retry", Modifier.width(160.dp), onClick = retry)
}

/** Pulsing placeholder used while loading lists. */
@Composable fun Shimmer(h: Int) {
    val a by rememberInfiniteTransition(label = "s").animateFloat(.3f, .7f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "a")
    Box(Modifier.fillMaxWidth().height(h.dp).alpha(a).background(Color(0x33FFFFFF), RoundedCornerShape(16.dp)))
}

fun money(s: String?): String = "৳" + (s?.toDoubleOrNull()?.let { if (it % 1.0 == 0.0) it.toLong().toString() else "%.2f".format(it) } ?: "0")

private val inFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
fun dateOf(s: String): String = try { SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(inFmt.parse(s)!!) } catch (_: Exception) { s }
fun timeOf(s: String): String = try { SimpleDateFormat("h:mm a", Locale.ENGLISH).format(inFmt.parse(s)!!) } catch (_: Exception) { "" }
