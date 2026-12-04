package com.droidstore.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.droidstore.app.R
import com.droidstore.app.data.Api
import com.droidstore.app.data.ApiException
import com.droidstore.app.data.Session
import com.droidstore.app.ui.components.AnimatedFilledTonalButton
import com.droidstore.app.ui.components.AnimatedOutlinedButton
import com.droidstore.app.ui.components.PillSegmented
import com.droidstore.app.ui.components.glassCardColors
import com.droidstore.app.ui.tr
import kotlinx.coroutines.launch

/** Вход и регистрация на одном экране: переключатель режима, минимум полей, пароль можно показать. */
@Composable
fun LoginScreen(onLoggedIn: () -> Unit) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("login") }
    var identifier by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var waiting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var pendingEmail by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    fun errorText(e: Exception): String {
        return when ((e as? ApiException)?.message) {
            "invalid_credentials" -> tr("Неверное имя, email или пароль. Если регистрировались с почтой, войдите через неё.")
            "email_not_confirmed" -> tr("Почта не подтверждена. Откройте письмо и подтвердите почту.")
            "username_taken" -> tr("Это имя уже занято. Выберите другое.")
            "user_already_exists", "email_exists" -> tr("Такой email уже зарегистрирован. Войдите.")
            "weak_password" -> tr("Пароль слишком простой. Минимум 6 символов.")
            "over_email_send_rate_limit" -> tr("Слишком часто. Подождите минуту.")
            null -> tr("Нет связи с сервером. Проверьте интернет.")
            else -> tr("Что-то пошло не так. Попробуйте ещё раз.")
        }
    }

    val canSubmit = !waiting && password.length >= 6 &&
        (if (mode == "login") identifier.isNotBlank() else name.trim().length >= 3)

    fun submit() {
        scope.launch {
            error = null
            info = null
            waiting = true
            try {
                if (mode == "login") {
                    Api.loginEmail(identifier, password)
                    if (Api.isBlocked()) {
                        Api.logout()
                        Session.clear()
                        error = tr("Аккаунт заблокирован администрацией. Чтобы его разблокировали, напишите в поддержку.")
                        return@launch
                    }
                    Session.saveFromApi()
                    onLoggedIn()
                } else {
                    val nick = name.trim()
                    Api.register(nick, password, email.trim())
                    if (Api.isLoggedIn) {
                        Session.saveFromApi()
                        onLoggedIn()
                    } else if (email.isBlank()) {
                        // Без почты: сразу пробуем войти по имени и паролю
                        Api.loginEmail(nick, password)
                        Session.saveFromApi()
                        onLoggedIn()
                    } else {
                        pendingEmail = email.trim()
                        identifier = email.trim()
                        mode = "login"
                        info = tr("Аккаунт создан. Подтвердите почту, затем войдите.")
                    }
                }
            } catch (e: Exception) {
                error = errorText(e)
            } finally {
                waiting = false
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2B2145), MaterialTheme.colorScheme.background)))
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Image(painter = painterResource(R.drawable.ic_brand_logo), contentDescription = null, modifier = Modifier.size(110.dp))
        Text("DroidStore", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            tr("Войдите или создайте аккаунт"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        PillSegmented(
            options = listOf("login" to tr("Войти"), "register" to tr("Регистрация")),
            selected = mode,
            onSelect = {
                mode = it
                error = null
                info = null
            },
        )

        Text(
            if (mode == "login") tr("Войдите почтой или именем, которое вы выбрали при регистрации.")
            else tr("Придумайте имя и пароль (минимум 6 символов). Почта не нужна."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (mode == "login") {
            OutlinedTextField(
                value = identifier,
                onValueChange = { identifier = it },
                label = { Text(tr("Email или имя")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(tr("Имя пользователя (от 3 символов)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(tr("Пароль")) },
            supportingText = { Text(tr("Минимум 6 символов")) },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { showPassword = !showPassword }) {
                    Text(if (showPassword) tr("Скрыть") else tr("Показать"))
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        AnimatedFilledTonalButton(
            onClick = { submit() },
            enabled = canSubmit,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (mode == "login") tr("Войти") else tr("Создать аккаунт"))
        }

        if (mode == "login") {
            TextButton(onClick = {
                scope.launch {
                    error = null
                    info = null
                    if (!identifier.contains("@") || identifier.trim().endsWith("@droidstore.app")) {
                        error = tr("Чтобы восстановить пароль, введите email, на который зарегистрирован аккаунт.")
                    } else {
                        try {
                            Api.resetPassword(identifier)
                            info = tr("Письмо для смены пароля отправлено на") + " " + identifier.trim() + "."
                        } catch (e: Exception) {
                            error = tr("Не удалось отправить письмо. Проверьте адрес и интернет.")
                        }
                    }
                }
            }) { Text(tr("Забыли пароль?")) }
        }

        info?.let { Text(it, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center) }
        error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }

        if (pendingEmail.isNotBlank()) {
            Card(colors = glassCardColors(), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Подтвердите почту"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        tr("Мы отправили письмо на") + " " + pendingEmail + ". " + tr("Откройте его и нажмите ссылку, затем войдите."),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    AnimatedOutlinedButton(onClick = {
                        scope.launch {
                            try {
                                Api.resendConfirmation(pendingEmail)
                                info = tr("Письмо отправлено ещё раз.")
                            } catch (e: Exception) {
                                error = tr("Не удалось отправить письмо. Проверьте интернет.")
                            }
                        }
                    }, shape = CircleShape) { Text(tr("Отправить письмо ещё раз")) }
                }
            }
        }
    }
}
