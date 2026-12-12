package com.legendclub.admin.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.legendclub.admin.R
import java.text.SimpleDateFormat
import java.util.Locale

/** Same idea as the web app's theme engine: one accent colour + dark/light, everything else derives from it. */
object Theme {
    var primary by mutableStateOf(Color(0xFFE11D48))     // Crimson Red (default)
    var light by mutableStateOf(false)
    fun hue(): Float { val h = FloatArray(3); android.graphics.Color.colorToHSV(primary.toArgb(), h); return h[0] }
    fun apply(hex: String?, isLight: Boolean?) {
        try { if (!hex.isNullOrBlank()) primary = Color(android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex")) } catch (_: Exception) {}
        if (isLight != null) light = isLight
    }
}

object C {
    private val h get() = Theme.hue()
    private val lt get() = Theme.light
    val Accent get() = Theme.primary
    val AccentDark get() = Color.hsl(h, 0.72f, if (lt) 0.38f else 0.30f)
    val Bg get() = if (lt) Color.hsl(h, 0.30f, 0.96f) else Color.hsl(h, 0.80f, 0.04f)
    val Card get() = if (lt) Color.White else Color.hsl(h, 0.40f, 0.085f)
    val Input get() = if (lt) Color.hsl(h, 0.20f, 0.94f) else Color.hsl(h, 0.30f, 0.12f)
    val Tile get() = if (lt) Color.hsl(h, 0.20f, 0.91f) else Color.hsl(h, 0.21f, 0.15f)
    val Text get() = if (lt) Color(0xFF1D1B20) else Color.White
    val Muted get() = if (lt) Color(0xFF6B6270) else Color.hsl(h, 0.12f, 0.62f)
    val Line get() = Accent.copy(alpha = 0.28f)
    val Dark get() = if (lt) Color(0xFFEDE7EA) else Color(0xFF141414)
    val Top get() = Bg; val Mid get() = Bg; val Bot get() = Bg
    val CardSoft get() = Tile
    val Gold = Color(0xFFFFD60A); val Silver = Color(0xFFD9D4E8); val Bronze = Color(0xFFFF9800)
    val Green = Color(0xFF22C55E); val Red = Color(0xFFFF4D6D)
    val Bkash = Color(0xFFE2136E); val Nagad = Color(0xFFF7941D); val Rocket = Color(0xFF8C3494)
}

val Lato = FontFamily(Font(R.font.poppins_regular, FontWeight.Normal), Font(R.font.poppins_medium, FontWeight.Medium), Font(R.font.poppins_medium, FontWeight.SemiBold), Font(R.font.poppins_bold, FontWeight.Bold), Font(R.font.poppins_bold, FontWeight.Black))

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = (if (Theme.light) lightColorScheme(primary = C.Accent) else darkColorScheme(primary = C.Accent, background = C.Bg, surface = C.Card, onSurface = Color.White))) {
        ProvideTextStyle(TextStyle(fontFamily = Lato, color = C.Text), content)
    }
}

@Composable
fun GradientBg(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(C.Bg).background(Brush.radialGradient(listOf(C.Accent.copy(alpha = if (Theme.light) 0.06f else 0.10f), Color.Transparent), radius = 900f)), content = content)
}

@Composable
fun Bold(t: String, size: Int = 14, color: Color = C.Text, modifier: Modifier = Modifier, align: TextAlign? = null, weight: FontWeight = FontWeight.Bold, maxLines: Int = Int.MAX_VALUE, letterSpacing: Float = 0f, family: FontFamily = Lato) =
    Text(t, modifier, color = color, fontSize = size.sp, fontWeight = weight, textAlign = align, maxLines = maxLines, fontFamily = family, letterSpacing = letterSpacing.sp)

/** Page header like the web app: back arrow + title on the left, thin line below. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, circleBack: Boolean = false, trailing: @Composable () -> Unit = {}) {
    Column {
        Row(Modifier.fillMaxWidth().statusBarsPadding().height(66.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                if (circleBack) Box(Modifier.size(42.dp).clip(CircleShape).background(C.Card).border(1.dp, C.Line, CircleShape).clickable(onClick = onBack), Alignment.Center) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = C.Text) }
                else IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = C.Text, modifier = Modifier.size(26.dp)) }
                Spacer(Modifier.width(14.dp))
            } else Spacer(Modifier.width(8.dp))
            Bold(title, 24, weight = if (circleBack) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f))
            trailing()
        }
        HorizontalDivider(color = C.Line.copy(alpha = 0.35f))
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, loading: Boolean = false, enabled: Boolean = true, color: Color? = null, gradient: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp); val base = color ?: C.Accent
    val brush = if (gradient && color == null) Brush.horizontalGradient(listOf(C.AccentDark, C.Accent)) else Brush.horizontalGradient(listOf(base, base))
    Box(modifier.fillMaxWidth().height(54.dp).alpha(if (enabled && !loading) 1f else 0.45f).clip(shape).background(brush).clickable(enabled = enabled && !loading, onClick = onClick), Alignment.Center) {
        if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.5.dp) else Bold(text, 17, Color.White)
    }
}

@Composable
fun OutlineButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(modifier.fillMaxWidth().height(54.dp).clip(shape).background(C.Bg).border(1.dp, C.Accent.copy(alpha = 0.6f), shape).clickable(onClick = onClick), Arrangement.Center, Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, tint = C.Text, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(8.dp)) }
        Bold(text, 17)
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, password: Boolean = false, keyboard: KeyboardType = KeyboardType.Text, leading: ImageVector? = null, enabled: Boolean = true) {
    var show by remember { mutableStateOf(false) }
    OutlinedTextField(value, onChange, modifier.fillMaxWidth(), enabled = enabled, singleLine = true, shape = RoundedCornerShape(14.dp),
        placeholder = { Text(label, color = C.Muted.copy(alpha = 0.7f), fontSize = 17.sp) },
        textStyle = TextStyle(fontSize = 18.sp, fontFamily = Lato),
        leadingIcon = leading?.let { ic -> { Icon(ic, null, tint = C.Accent) } },
        trailingIcon = if (password) ({ IconButton({ show = !show }) { Icon(if (show) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, null, tint = C.Muted) } }) else null,
        visualTransformation = if (password && !show) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard),
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = C.Input, unfocusedContainerColor = C.Input, disabledContainerColor = C.Input,
            focusedBorderColor = C.Accent, unfocusedBorderColor = C.Accent.copy(alpha = 0.16f), disabledBorderColor = C.Accent.copy(alpha = 0.10f),
            focusedTextColor = C.Text, unfocusedTextColor = C.Text, disabledTextColor = C.Muted, cursorColor = C.Accent))
}

/** Card with the crimson hairline border + soft glow from the web app. */
@Composable
fun Card2(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: Int = 16, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val m = modifier.fillMaxWidth().shadow(10.dp, shape, ambientColor = C.Accent.copy(alpha = 0.35f), spotColor = C.Accent.copy(alpha = 0.35f)).clip(shape).background(C.Card).border(1.dp, C.Accent.copy(alpha = 0.55f), shape)
    Column((if (onClick != null) m.clickable(onClick = onClick) else m).padding(padding.dp), content = content)
}

@Composable fun Loading() = Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = C.Accent) }
@Composable fun ErrorBox(msg: String, retry: () -> Unit) = Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
    Bold(msg, 15, C.Red, align = TextAlign.Center); Spacer(Modifier.height(14.dp)); PrimaryButton("Retry", Modifier.width(160.dp), onClick = retry)
}
@Composable fun Shimmer(h: Int) {
    val a by rememberInfiniteTransition(label = "s").animateFloat(.3f, .7f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "a")
    Box(Modifier.fillMaxWidth().height(h.dp).alpha(a).background(C.Tile, RoundedCornerShape(16.dp)))
}

fun money(s: String?): String = "৳" + (s?.toDoubleOrNull()?.let { if (it % 1.0 == 0.0) it.toLong().toString() else "%.2f".format(it) } ?: "0")
private val inFmt get() = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
fun dateOf(s: String): String = try { SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(inFmt.parse(s)!!) } catch (_: Exception) { s }
fun timeOf(s: String): String = try { SimpleDateFormat("h:mm a", Locale.ENGLISH).format(inFmt.parse(s)!!) } catch (_: Exception) { "" }
fun dateTimeShort(s: String): String = try { SimpleDateFormat("MMM d - h:mm a", Locale.ENGLISH).format(inFmt.parse(s)!!) } catch (_: Exception) { s }
