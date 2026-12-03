package app.tonex.wallet.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.*
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material.icons.rounded.Check
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import app.tonex.wallet.R

// ── Liquid Glass ──
@Composable fun GlassBackground(content: @Composable BoxScope.() -> Unit) {
    val dark = isDark; val c1c = MaterialTheme.colorScheme.primary; val c2c = MaterialTheme.colorScheme.tertiary
    val t = rememberInfiniteTransition(label = "bg")
    val a by t.animateFloat(0f, 1f, infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.width * 0.85f
            val c1 = Offset(size.width * (0.15f + 0.5f * a), size.height * 0.10f)
            val c2 = Offset(size.width * (0.95f - 0.5f * a), size.height * 0.62f)
            drawCircle(Brush.radialGradient(listOf(c1c.copy(if (dark) .34f else .22f), Color.Transparent), c1, r), r, c1)
            drawCircle(Brush.radialGradient(listOf(c2c.copy(if (dark) .20f else .14f), Color.Transparent), c2, r), r, c2)
        }
        content()
    }
}

fun Modifier.glass(shape: Shape = RoundedCornerShape(28.dp)): Modifier = composed {
    val tint = MaterialTheme.colorScheme.onSurface
    val dark = isDark
    this.background(Brush.verticalGradient(listOf(tint.copy(if (dark) .10f else .55f), tint.copy(if (dark) .04f else .25f))), shape)
        .border(1.dp, Brush.linearGradient(listOf(tint.copy(if (dark) .32f else .6f), tint.copy(.04f), tint.copy(if (dark) .14f else .3f))), shape)
        .clip(shape)
}

fun Modifier.pressable(onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val s by animateFloatAsState(if (pressed) 0.94f else 1f, spring(0.5f, 450f), label = "press")
    this.graphicsLayer { scaleX = s; scaleY = s }.clickable(src, null) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() }
}

@Composable fun GlassCard(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(28.dp), onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().glass(shape).let { if (onClick != null) it.pressable(onClick) else it }.padding(18.dp), content = content)
}

@Composable fun Appear(index: Int = 0, content: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(index * 70L); a.animateTo(1f, spring(stiffness = Spring.StiffnessLow)) }
    Box(Modifier.graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 48f }) { content() }
}

@Composable fun Shimmer(modifier: Modifier) {
    val c = MaterialTheme.colorScheme.onSurface
    val t = rememberInfiniteTransition(label = "sh")
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "x")
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(
        listOf(c.copy(.05f), c.copy(.16f), c.copy(.05f)), Offset(x * 700f, 0f), Offset(x * 700f + 400f, 0f))))
}

@Composable fun AnimatedNumber(v: Double, fmt: (Double) -> String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier) {
    val a by animateFloatAsState(v.toFloat(), tween(1000, easing = FastOutSlowInEasing), label = "num")
    Text(fmt(a.toDouble()), style = style, modifier = modifier, maxLines = 1)
}

// ── Controls ──
@Composable fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp))
        .background(if (enabled) cs.primary else cs.onSurface.copy(.12f))
        .then(if (enabled) Modifier.pressable(onClick) else Modifier), contentAlignment = Alignment.Center) {
        Text(text, color = if (enabled) cs.onPrimary else cs.onSurface.copy(.38f), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}
@Composable fun PillButton(text: String, container: Color, content: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).background(container).pressable(onClick).padding(horizontal = 22.dp), contentAlignment = Alignment.Center) {
        Text(text, color = content, fontWeight = FontWeight.SemiBold)
    }
}
/** Expressive button: the corner radius morphs while pressed. */
@Composable fun ExpressiveButton(icon: ImageVector, label: String, container: Color, content: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val r by animateDpAsState(if (pressed) 12.dp else 30.dp, spring(0.5f, 500f), label = "radius")
    Column(modifier.clip(RoundedCornerShape(r)).background(container).clickable(src, null) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() }.padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = content)
        Text(label, color = content, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
class CookieShape(private val n: Int = 9, private val amp: Float = 0.07f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path(); val cx = size.width / 2; val cy = size.height / 2; val r0 = minOf(cx, cy) / (1 + amp); val steps = 180
        for (i in 0..steps) {
            val t = 2 * PI * i / steps; val r = r0 * (1 + amp * cos(n * t))
            val x = cx + (r * cos(t)).toFloat(); val y = cy + (r * sin(t)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close(); return Outline.Generic(path)
    }
}
@Composable fun WavyProgress(modifier: Modifier = Modifier.fillMaxWidth().height(16.dp), color: Color = MaterialTheme.colorScheme.primary) {
    val t = rememberInfiniteTransition(label = "wave")
    val ph by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "ph")
    Canvas(modifier) {
        val amp = size.height * 0.3f; val mid = size.height / 2; val path = Path(); var x = 0f
        path.moveTo(0f, mid + amp * sin(-ph))
        while (x <= size.width) { path.lineTo(x, mid + amp * sin(x / size.width * 14f - ph)); x += 4f }
        drawPath(path, color, style = Stroke(width = size.height * 0.2f, cap = StrokeCap.Round))
    }
}
@Composable fun ExpressiveSwitch(checked: Boolean) = Switch(checked, null,
    thumbContent = if (checked) ({ Icon(Icons.Rounded.Check, null, Modifier.size(SwitchDefaults.IconSize)) }) else null)
fun groupShape(i: Int, n: Int): Shape {
    val big = 28.dp; val small = 6.dp
    return RoundedCornerShape(topStart = if (i == 0) big else small, topEnd = if (i == 0) big else small,
        bottomStart = if (i == n - 1) big else small, bottomEnd = if (i == n - 1) big else small)
}

@Composable fun GhostButton(text: String, modifier: Modifier = Modifier, danger: Boolean = false, onClick: () -> Unit) {
    Box(modifier.fillMaxWidth().height(52.dp).glass(RoundedCornerShape(26.dp)).pressable(onClick), contentAlignment = Alignment.Center) {
        Text(text, color = if (danger) Down else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
    }
}
@Composable fun GlassIconButton(icon: ImageVector, desc: String? = null, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).glass(CircleShape).pressable(onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface)
    }
}
@Composable fun ActionTile(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.glass(RoundedCornerShape(24.dp)).pressable(onClick).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(.18f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        }
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
@Composable fun SettingRow(icon: ImageVector, title: String, subtitle: String? = null, trailing: @Composable (() -> Unit)? = null, shape: Shape = RoundedCornerShape(24.dp), onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().glass(shape).let { if (onClick != null) it.pressable(onClick) else it }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing?.invoke()
    }
}
@Composable fun SectionTitle(text: String) = Text(text, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(top = 6.dp))

@Composable fun TokenAvatar(symbol: String, size: Int = 44) {
    val hue = (symbol.hashCode().mod(360)).toFloat()
    Box(Modifier.size(size.dp).clip(CookieShape(8, 0.05f)).background(Brush.linearGradient(listOf(Color.hsv(hue, .55f, .95f), Color.hsv((hue + 40) % 360, .7f, .6f)))),
        contentAlignment = Alignment.Center) { Text(symbol.take(2), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size / 3).sp) }
}
@Composable fun Empty(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
    GlassCard { Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (action != null && onAction != null) { Spacer(Modifier.height(14.dp)); PrimaryButton(action, onClick = onAction) } }
}
@Composable fun ChangeText(pct: Double?) {
    if (pct == null) return
    Text((if (pct >= 0) "+" else "") + "%.2f%%".format(pct), color = if (pct >= 0) Up else Down, fontSize = 12.sp, fontWeight = FontWeight.Medium)
}
@Composable fun GlassField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, keyboard: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text, trailing: @Composable (() -> Unit)? = null, error: Boolean = false) {
    OutlinedTextField(value, onChange, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, isError = error, trailingIcon = trailing,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard), shape = RoundedCornerShape(22.dp),
        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.outline, focusedBorderColor = MaterialTheme.colorScheme.primary))
}
@Composable fun RadioRow(label: String, selected: Boolean, leading: @Composable (() -> Unit)? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp)).pressable(onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        leading?.invoke(); Text(label, Modifier.weight(1f), fontWeight = FontWeight.Medium); RadioButton(selected, null)
    }
}

@Composable fun SubScreen(title: String, nav: NavController, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(horizontal = 20.dp)) {
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) { nav.popBackStack() }
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
    }
}

@Composable fun ConfirmDialog(title: String, rows: List<Pair<String, String>>, onDismiss: () -> Unit, onConfirmed: () -> Unit) {
    val auth = rememberAuth()
    AlertDialog(onDismissRequest = onDismiss, shape = RoundedCornerShape(32.dp), containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Column { rows.forEach { (k, v) -> Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(k, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(v, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false).padding(start = 12.dp)) } } } },
        confirmButton = { TextButton({ auth(title) { onDismiss(); onConfirmed() } }) { Text(stringResource(R.string.confirm)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } })
}
@Composable fun InfoDialog(text: String, onDismiss: () -> Unit) = AlertDialog(onDismissRequest = onDismiss, shape = RoundedCornerShape(32.dp),
    containerColor = MaterialTheme.colorScheme.surface, text = { Text(text) }, confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.ok)) } })

@Composable fun animatedTint(selected: Boolean): Color = animateColorAsState(if (selected) MaterialTheme.colorScheme.primary.copy(.22f) else Color.Transparent, spring(), label = "tint").value
