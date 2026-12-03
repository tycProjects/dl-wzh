package app.tonex.wallet.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import app.tonex.wallet.R
import app.tonex.wallet.data.*
import kotlinx.coroutines.launch

val LocalVm = staticCompositionLocalOf<AppVm> { error("AppVm not provided") }
private const val CODE_LEN = 6

/** Returns a function that asks the user to authenticate: passcode (+ optional biometrics) if set, else biometrics / screen lock. */
@Composable fun rememberAuth(): (String, () -> Unit) -> Unit {
    val vm = LocalVm.current; val ctx = LocalContext.current
    val s by vm.settings.collectAsState()
    val has = s.hasPasscode
    return remember(has) {
        { title: String, ok: () -> Unit ->
            if (has) { vm.authRequest.value = AuthRequest(title, ok) }
            else { ctx.findActivity().authenticate(title, ok, { ctx.toast(it) }) }
        }
    }
}

@Composable fun PasscodePad(title: String, subtitle: String?, isError: Boolean, errorTick: Int, onBio: (() -> Unit)?, onComplete: (String) -> Unit) {
    var code by remember { mutableStateOf("") }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(errorTick) {
        if (errorTick > 0) {
            code = ""
            repeat(3) { shake.animateTo(18f, tween(45)); shake.animateTo(-18f, tween(45)) }
            shake.animateTo(0f, tween(45))
        }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(subtitle ?: " ", color = if (isError) Down else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, textAlign = TextAlign.Center)
        Row(Modifier.graphicsLayer { translationX = shake.value }, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(CODE_LEN) { i ->
                val on = i < code.length
                val sz by animateDpAsState(if (on) 20.dp else 14.dp, spring(0.4f, 500f), label = "dot")
                Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(sz).clip(CircleShape)
                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(.0f))
                        .border(2.dp, if (isError) Down else MaterialTheme.colorScheme.primary.copy(if (on) 1f else .5f), CircleShape))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "bio", "0", "del").chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { k ->
                    Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                        when (k) {
                            "bio" -> if (onBio != null) Box(Modifier.fillMaxSize().glass(CircleShape).pressable { onBio() }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Fingerprint, null) }
                            "del" -> Box(Modifier.fillMaxSize().glass(CircleShape).pressable { code = code.dropLast(1) }, contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.Backspace, null) }
                            else -> Box(Modifier.fillMaxSize().glass(CircleShape).pressable {
                                if (code.length < CODE_LEN) { code += k; if (code.length == CODE_LEN) onComplete(code) }
                            }, contentAlignment = Alignment.Center) { Text(k, fontSize = 26.sp, fontWeight = FontWeight.Medium) }
                        }
                    }
                }
            }
        }
    }
}

/** Pad that verifies against the stored passcode hash (with lockout after repeated failures). */
@Composable fun VerifyPad(title: String, subtitle: String? = null, autoBio: Boolean = false, onSuccess: () -> Unit) {
    val vm = LocalVm.current; val ctx = LocalContext.current; val s by vm.settings.collectAsState()
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }; var msg by remember { mutableStateOf<String?>(null) }
    val canBio = s.useBio && ctx.canBiometric()
    val bio: () -> Unit = { ctx.findActivity().authenticate(ctx.getString(R.string.unlock), onSuccess, {}, bioOnly = true) }
    LaunchedEffect(Unit) { if (autoBio && canBio) bio() }
    PasscodePad(title, msg ?: subtitle, msg != null, tick, if (canBio) bio else null) { code ->
        scope.launch {
            when (val r = vm.verifyPasscode(code)) {
                PassResult.Ok -> onSuccess()
                PassResult.Wrong -> { msg = ctx.getString(R.string.pass_wrong); tick++ }
                is PassResult.Locked -> { msg = ctx.getString(R.string.pass_locked, r.sec); tick++ }
            }
        }
    }
}

/** Full-screen passcode prompt shown for any operation that needs confirmation. */
@Composable fun AuthGate() {
    val vm = LocalVm.current; val req by vm.authRequest.collectAsState()
    req?.let { r ->
        Dialog({ vm.authRequest.value = null }, DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(.94f)).statusBarsPadding().navigationBarsPadding().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    VerifyPad(r.title, autoBio = true) { vm.authRequest.value = null; r.onOk() }
                    Spacer(Modifier.height(16.dp))
                    TextButton({ vm.authRequest.value = null }) { Text(stringResource(R.string.cancel)) }
                }
            }
        }
    }
}

@Composable fun LockScreen(onUnlocked: () -> Unit) {
    val vm = LocalVm.current; val ctx = LocalContext.current; val s by vm.settings.collectAsState()
    val cs = MaterialTheme.colorScheme
    LaunchedEffect(Unit) { if (!s.hasPasscode) ctx.findActivity().authenticate(ctx.getString(R.string.unlock), onUnlocked, { ctx.toast(it) }) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(76.dp).clip(CookieShape(9, 0.07f)).background(cs.primary), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Lock, null, tint = cs.onPrimary) }
        Spacer(Modifier.height(24.dp))
        if (s.hasPasscode) VerifyPad(stringResource(R.string.unlock), autoBio = true, onSuccess = onUnlocked)
        else PrimaryButton(stringResource(R.string.unlock)) { ctx.findActivity().authenticate(ctx.getString(R.string.unlock), onUnlocked, { ctx.toast(it) }) }
    }
}

/** Create / change passcode: [verify current] → new → confirm. */
@Composable fun PasscodeSetupScreen(vm: AppVm, nav: NavController) {
    val s by vm.settings.collectAsState(); val ctx = LocalContext.current
    var step by remember { mutableIntStateOf(if (s.hasPasscode) 0 else 1) }
    var first by remember { mutableStateOf("") }; var note by remember { mutableStateOf<String?>(null) }; var tick by remember { mutableIntStateOf(0) }
    SubScreen(stringResource(R.string.passcode), nav) {
        Spacer(Modifier.height(24.dp))
        key(step, tick) {
            when (step) {
                0 -> VerifyPad(stringResource(R.string.enter_current)) { step = 1 }
                1 -> PasscodePad(stringResource(R.string.new_passcode), note, note != null, 0, null) { first = it; note = null; step = 2 }
                else -> PasscodePad(stringResource(R.string.confirm_passcode), null, false, 0, null) {
                    if (it == first) { vm.setPasscode(it); ctx.toast(ctx.getString(R.string.pass_saved)); nav.popBackStack() }
                    else { note = ctx.getString(R.string.pass_mismatch); step = 1; tick++ }
                }
            }
        }
        Text(stringResource(R.string.pass_policy), fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
