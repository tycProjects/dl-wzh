package com.tournament.user.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tournament.user.data.Repo
import com.tournament.user.data.Session
import com.tournament.user.push.Push
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onDone: (loggedIn: Boolean) -> Unit) {
    val s by rememberInfiniteTransition(label = "p").animateFloat(.92f, 1.08f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "s")
    LaunchedEffect(Unit) { delay(1300); onDone(Session.token != null) }
    GradientBg { Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        Icon(Icons.Filled.SportsEsports, null, tint = C.Accent, modifier = Modifier.size(96.dp).scale(s))
        Spacer(Modifier.height(12.dp)); Bold("LEGENDS CLUB", 26); Bold("Play. Win. Earn.", 14, C.Muted)
    } }
}

@Composable
fun WelcomeScreen(onLogin: () -> Unit, onRegister: () -> Unit) = GradientBg {
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(28.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Icon(Icons.Filled.SportsEsports, null, tint = C.Accent, modifier = Modifier.size(110.dp))
        Spacer(Modifier.height(18.dp)); Bold("Welcome", 32); Spacer(Modifier.height(6.dp))
        Bold("Join daily tournaments, win real prizes.", 15, C.Muted, align = TextAlign.Center)
        Spacer(Modifier.height(40.dp)); PrimaryButton("Login", onClick = onLogin)
        Spacer(Modifier.height(12.dp)); PrimaryButton("Create account", color = C.AccentDark, onClick = onRegister)
    }
}

@Composable
fun LoginScreen(onBack: () -> Unit, onOk: () -> Unit, onForgot: () -> Unit, onRegister: () -> Unit) {
    var login by remember { mutableStateOf("") }; var pw by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    GradientBg { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()) {
        TopBar("Login", onBack)
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Field(login, { login = it }, "Email, phone or username"); Field(pw, { pw = it }, "Password", password = true)
            err?.let { Bold(it, 13, C.Red) }
            PrimaryButton("Login", loading = busy, enabled = login.isNotBlank() && pw.isNotBlank()) {
                busy = true; err = null
                scope.launch {
                    Repo.call { login(mapOf("login" to login.trim(), "password" to pw)) }
                        .onSuccess { Session.token = it.token; Push.sync(); onOk() }.onFailure { err = it.message }
                    busy = false
                }
            }
            TextButton(onForgot, Modifier.align(Alignment.CenterHorizontally)) { Bold("Forgot password?", 14, C.Accent) }
            TextButton(onRegister, Modifier.align(Alignment.CenterHorizontally)) { Bold("New here? Create account", 14, Color.White) }
        }
    } }
}

@Composable
fun RegisterScreen(onBack: () -> Unit, onOk: () -> Unit) {
    var u by remember { mutableStateOf("") }; var e by remember { mutableStateOf("") }; var p by remember { mutableStateOf("") }; var pw by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    GradientBg { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()) {
        TopBar("Create account", onBack)
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Field(u, { u = it }, "Username (letters, numbers, _)"); Field(e, { e = it }, "Email", keyboard = KeyboardType.Email)
            Field(p, { p = it }, "Phone (01XXXXXXXXX)", keyboard = KeyboardType.Phone); Field(pw, { pw = it }, "Password (min 8)", password = true)
            err?.let { Bold(it, 13, C.Red) }
            PrimaryButton("Register", loading = busy, enabled = u.length >= 3 && e.contains("@") && p.length >= 11 && pw.length >= 8) {
                busy = true; err = null
                scope.launch {
                    Repo.call { register(mapOf("username" to u.trim(), "email" to e.trim(), "phone" to p.trim(), "password" to pw)) }
                        .onSuccess { Session.token = it.token; Push.sync(); onOk() }.onFailure { err = it.message }
                    busy = false
                }
            }
        }
    } }
}

@Composable
fun ForgotScreen(onBack: () -> Unit) {
    var email by remember { mutableStateOf("") }; var otp by remember { mutableStateOf("") }; var pw by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }; var isErr by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    GradientBg { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()) {
        TopBar("Forgot password", onBack)
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Field(email, { email = it }, "Account email", keyboard = KeyboardType.Email)
            if (sent) { Field(otp, { otp = it }, "6-digit code", keyboard = KeyboardType.Number); Field(pw, { pw = it }, "New password (min 8)", password = true) }
            msg?.let { Bold(it, 13, if (isErr) C.Red else C.Green) }
            PrimaryButton(if (sent) "Reset password" else "Send code", loading = busy, enabled = email.contains("@")) {
                busy = true; msg = null
                scope.launch {
                    if (!sent) Repo.call { forgot(mapOf("email" to email.trim())) }.onSuccess { sent = true; isErr = false; msg = "If the email exists, a code was sent." }.onFailure { isErr = true; msg = it.message }
                    else Repo.call { reset(mapOf("email" to email.trim(), "otp" to otp.trim(), "password" to pw)) }
                        .onSuccess { isErr = false; msg = "Password changed. You can login now." }.onFailure { isErr = true; msg = it.message }
                    busy = false
                }
            }
        }
    } }
}
