package app.tonex.wallet.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.tonex.wallet.R
import app.tonex.wallet.data.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

class CardDesign(val nameRes: Int, val colors: List<Color>, val ink: Color)
val CardDesigns = listOf(
    CardDesign(R.string.d_aurora, listOf(Color(0xFF6D3BFF), Color(0xFF9B6BFF), Color(0xFF2A1670)), Color.White),
    CardDesign(R.string.d_graphite, listOf(Color(0xFF3A3A46), Color(0xFF16161C), Color(0xFF2B2B33)), Color.White),
    CardDesign(R.string.d_obsidian, listOf(Color(0xFF000000), Color(0xFF241044), Color(0xFF06060A)), Color(0xFFD9C8FF)),
    CardDesign(R.string.d_pearl, listOf(Color(0xFFFFFFFF), Color(0xFFD9D0FF), Color(0xFFF4F1FF)), Color(0xFF1B1530)),
)

@Composable private fun CardFace(d: CardDesign, rot: Float, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(Modifier.fillMaxWidth().aspectRatio(1.586f).shadow(24.dp, shape, ambientColor = Violet, spotColor = Violet).clip(shape)
        .background(Brush.linearGradient(d.colors)).border(1.dp, Brush.linearGradient(listOf(Color.White.copy(.55f), Color.White.copy(.05f), Color.White.copy(.25f))), shape)) {
        Canvas(Modifier.matchParentSize()) { // liquid-glass sheen: reflection travels as the card turns
            val shift = sin(Math.toRadians(rot.toDouble())).toFloat()
            val cx = size.width * (0.5f + 0.7f * shift)
            drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(.30f), Color.Transparent), Offset(cx - size.width * .35f, 0f), Offset(cx + size.width * .15f, size.height)))
            drawCircle(Color.White.copy(.10f), size.width * .55f, Offset(size.width * .98f, -size.height * .1f))
            drawCircle(Color.White.copy(.06f), size.width * .35f, Offset(size.width * .05f, size.height * 1.05f))
        }
        content()
    }
}

@Composable fun Card3D(d: CardDesign, owner: String, balance: String, status: String, flipTick: Int) {
    val rotY = remember { Animatable(0f) }; val rotX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope(); val density = LocalDensity.current.density
    LaunchedEffect(flipTick) { if (flipTick > 0) rotY.animateTo((rotY.value / 180f).roundToInt() * 180f + 180f, spring(0.7f, Spring.StiffnessLow)) }
    val a = ((rotY.value % 360f) + 360f) % 360f
    val back = a > 90f && a < 270f
    Box(Modifier.fillMaxWidth().graphicsLayer { rotationY = rotY.value; rotationX = rotX.value; cameraDistance = 14f * density }
        .pointerInput(Unit) {
            detectDragGestures(
                onDragEnd = {
                    scope.launch { rotX.animateTo(0f, spring(0.6f, 200f)) }
                    scope.launch { rotY.animateTo((rotY.value / 180f).roundToInt() * 180f, spring(0.65f, 120f)) }
                },
                onDrag = { change, drag -> change.consume(); scope.launch { rotY.snapTo(rotY.value + drag.x * 0.45f); rotX.snapTo((rotX.value - drag.y * 0.15f).coerceIn(-18f, 18f)) } })
        }) {
        if (!back) CardFace(d, rotY.value) {
            Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("TONORA", color = d.ink, fontWeight = FontWeight.Black, letterSpacing = 4.sp, fontSize = 18.sp)
                    Spacer(Modifier.weight(1f)); Icon(Icons.Rounded.Nfc, null, tint = d.ink.copy(.85f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(44.dp, 34.dp).clip(RoundedCornerShape(8.dp)).background(Brush.linearGradient(listOf(Color(0xFFF3D98B), Color(0xFFB88A3A)))))
                    Text("••••  ••••  ••••  ••••", color = d.ink.copy(.9f), fontSize = 16.sp, letterSpacing = 2.sp)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(status.uppercase(), color = d.ink.copy(.6f), fontSize = 10.sp, letterSpacing = 1.sp)
                        Text(owner.uppercase(), color = d.ink, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("WALLET", color = d.ink.copy(.6f), fontSize = 10.sp, letterSpacing = 1.sp)
                        Text(balance, color = d.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
            }
        } else Box(Modifier.graphicsLayer { rotationY = 180f }) {
            CardFace(d, rotY.value) {
                Box(Modifier.fillMaxWidth().padding(top = 26.dp).height(42.dp).background(Color.Black.copy(.85f)))
                Text(stringResource(R.string.card_back_note), color = d.ink.copy(.85f), fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.align(Alignment.BottomStart).padding(22.dp))
            }
        }
    }
}

@Composable fun CardScreen(vm: AppVm, nav: NavController) {
    val s by vm.settings.collectAsState(); val pf by vm.portfolio.collectAsState(); val ctx = LocalContext.current
    var flip by remember { mutableIntStateOf(0) }; var msg by remember { mutableStateOf<String?>(null) }; var off by remember { mutableStateOf(false) }
    val design = CardDesigns[s.cardDesign.coerceIn(0, CardDesigns.lastIndex)]
    val bal = (pf as? Load.Ok)?.v?.totalUsd?.let { fmtUsd(it) } ?: "—"
    val needCard = { msg = ctx.getString(if (s.cardStatus == "CONNECTED") R.string.provider_op_missing else R.string.need_card_link) }

    SubScreen(stringResource(R.string.virtual_card), nav) {
        Card3D(design, s.profileName.ifBlank { stringResource(R.string.card_holder) }, bal, stringResource(statusRes(s.cardStatus)), flip)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.glass(RoundedCornerShape(24.dp)).pressable { flip++ }.padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Autorenew, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.flip), fontWeight = FontWeight.Medium)
            }
        }
        Text(stringResource(R.string.card_hint), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
            CardDesigns.forEachIndexed { i, d ->
                Box(Modifier.size(46.dp).clip(CircleShape).background(Brush.linearGradient(d.colors))
                    .border(if (i == s.cardDesign) 3.dp else 1.dp, if (i == s.cardDesign) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                    .pressable { vm.setCardDesign(i) })
            }
        }

        SectionTitle(stringResource(R.string.operations))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionTile(Icons.AutoMirrored.Rounded.Send, stringResource(R.string.send), Modifier.weight(1f)) { nav.navigate("send") }
            ActionTile(Icons.Rounded.QrCode2, stringResource(R.string.receive), Modifier.weight(1f)) { nav.navigate("receive") }
            ActionTile(Icons.Rounded.Add, stringResource(R.string.top_up), Modifier.weight(1f)) { needCard() }
            ActionTile(Icons.Rounded.ArrowUpward, stringResource(R.string.withdraw), Modifier.weight(1f)) { needCard() }
        }

        SectionTitle(stringResource(R.string.connection))
        GlassCard { Text(stringResource(R.string.status), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(statusRes(s.cardStatus)), fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        if (s.cardStatus == "NONE") CardProviders.all.forEach { p ->
            SettingRow(Icons.Rounded.AddCard, stringResource(p.titleRes), stringResource(p.descRes)) {
                when (val r = p.begin()) {
                    is LinkResult.Redirect -> { vm.setCardLink("PENDING", p.id, r.state); ctx.openUrl(r.url) }
                    is LinkResult.Unsupported -> msg = ctx.getString(r.reason)
                }
            }
        } else GhostButton(stringResource(R.string.disconnect_card), danger = true) { off = true }

        SectionTitle(stringResource(R.string.card_settings))
        SettingRow(Icons.Rounded.Notifications, stringResource(R.string.op_notif), stringResource(R.string.op_notif_d), trailing = { ExpressiveSwitch(s.cardNotif) }) { vm.setCardNotif(!s.cardNotif) }

        SectionTitle(stringResource(R.string.card_history))
        Empty(stringResource(R.string.card_history_empty))
        Text(stringResource(R.string.card_policy), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    msg?.let { InfoDialog(it) { msg = null } }
    if (off) ConfirmDialog(stringResource(R.string.disconnect_card), listOf(stringResource(R.string.status) to stringResource(statusRes(s.cardStatus))), { off = false }) { vm.setCardLink("NONE", "", "") }
}
