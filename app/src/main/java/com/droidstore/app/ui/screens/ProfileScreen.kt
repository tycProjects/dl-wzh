package com.droidstore.app.ui.screens

import com.droidstore.app.ui.tr
import com.droidstore.app.ui.components.AnimatedButton
import com.droidstore.app.ui.components.AnimatedFilledTonalButton
import com.droidstore.app.ui.components.AnimatedOutlinedButton

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import com.droidstore.app.ui.components.glassCardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidstore.app.R
import com.droidstore.app.data.Api
import com.droidstore.app.ui.t
import com.droidstore.app.data.Session
import com.droidstore.app.data.User
import com.droidstore.app.ui.components.AvatarPrefs
import com.droidstore.app.ui.components.ErrorText
import com.droidstore.app.ui.components.PillSegmented
import com.droidstore.app.ui.components.RemoteImage
import com.droidstore.app.ui.components.avatarShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Профиль: крупная цветная шапка с аватаркой, карточки настроек и поддержки, кнопки-капсулы. */
@Composable
fun ProfileScreen(
    onLoggedOut: () -> Unit,
    onSupport: (String) -> Unit,
    onOpenNotifications: () -> Unit = {},
    onOpenHelper: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val cookiePhase by androidx.compose.animation.core.rememberInfiniteTransition(label = "cookie").animateFloat(
        initialValue = 0f,
        targetValue = 6.2832f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(9000, easing = androidx.compose.animation.core.LinearEasing),
            androidx.compose.animation.core.RepeatMode.Restart,
        ),
        label = "cookiePhase",
    )
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var user by remember { mutableStateOf<User?>(null) }
    var busy by remember { mutableStateOf(false) }
    var spin by remember { mutableStateOf(0f) }
    val angle by androidx.compose.animation.core.animateFloatAsState(
        targetValue = spin,
        animationSpec = com.droidstore.app.ui.motion.MotionSprings.soft(),
        label = "avatarSpin",
    )
    var error by remember { mutableStateOf<String?>(null) }

    fun reload() {
        scope.launch {
            try { user = Api.me() } catch (e: Exception) { error = tr("Не удалось загрузить профиль. Проверьте интернет.") }
        }
    }
    LaunchedEffect(Unit) { reload() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            error = null
            try {
                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException(tr("Не удалось прочитать файл"))
                }
                Api.setAvatar(bytes, mime)
                reload()
            } catch (e: Exception) {
                error = "Не удалось сменить аватарку: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Уровень и активность
        var myLevel by remember { mutableStateOf(1) }
        var myRatings by remember { mutableStateOf(0L) }
        LaunchedEffect(Unit) {
            val uid = com.droidstore.app.data.Api.userId
            if (uid != null) {
                val p = runCatching { com.droidstore.app.data.Api.publicProfile(uid) }.getOrNull()
                if (p != null) {
                    myLevel = p.optInt("level", 1)
                    myRatings = p.optLong("ratings_count")
                }
            }
        }
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = glassCardColors(MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${tr("Уровень")} $myLevel", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                LinearProgressIndicator(
                    progress = { ((myRatings % (myLevel * myLevel)).toFloat() / (myLevel * myLevel)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("${tr("Оценок")}: $myRatings", style = MaterialTheme.typography.bodyMedium)
            }
        }
        // Шапка: крупная цветная карточка с аватаркой и именем
        Card(
            shape = RoundedCornerShape(40.dp),
            colors = glassCardColors(MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .size(112.dp)
                        .graphicsLayer { rotationZ = angle }
                        .clickable {
                            spin += 360f
                            com.droidstore.app.ui.theme.ThemeSettings.gta = !com.droidstore.app.ui.theme.ThemeSettings.gta
                            Session.saveTheme()
                        }
                        .clip(
                            when {
                                com.droidstore.app.ui.theme.ThemeSettings.vice -> androidx.compose.foundation.shape.CircleShape
                                com.droidstore.app.ui.theme.ThemeSettings.gta -> RoundedCornerShape(24.dp)
                                else -> avatarShape(AvatarPrefs.shape, cookiePhase)
                            },
                        )
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    val avatar = user?.avatarPath
                    if (avatar != null) {
                        RemoteImage(
                            url = Api.imageUrl(avatar),
                            modifier = Modifier.size(112.dp),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Image(
                            painter = com.droidstore.app.ui.components.defaultAvatarPainter(),
                            contentDescription = null,
                            modifier = Modifier.size(112.dp),
                        )
                        if (com.droidstore.app.ui.theme.ThemeSettings.newYear) {
                            // Новогодняя шапка Деда Мороза поверх аватарки
                            androidx.compose.foundation.Canvas(Modifier.size(112.dp)) {
                                val w = size.width
                                val h = size.height
                                val hat = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(w * 0.22f, h * 0.30f)
                                    quadraticBezierTo(w * 0.50f, h * -0.12f, w * 0.80f, h * 0.22f)
                                    lineTo(w * 0.80f, h * 0.32f)
                                    lineTo(w * 0.22f, h * 0.32f)
                                    close()
                                }
                                drawPath(hat, androidx.compose.ui.graphics.Color(0xFFD62828))
                                drawRoundRect(
                                    androidx.compose.ui.graphics.Color.White,
                                    topLeft = androidx.compose.ui.geometry.Offset(w * 0.18f, h * 0.30f),
                                    size = androidx.compose.ui.geometry.Size(w * 0.66f, h * 0.07f),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.035f),
                                )
                                drawCircle(
                                    androidx.compose.ui.graphics.Color.White,
                                    radius = w * 0.06f,
                                    center = androidx.compose.ui.geometry.Offset(w * 0.80f, h * 0.22f),
                                )
                            }
                        }
                    }
                }
                Text(
                    user?.name?.ifBlank { tr("Пользователь") } ?: "…",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                    Text(
                        "Роль: ${user?.role ?: "—"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Карточка: форма аватарки
        Card(
            shape = RoundedCornerShape(32.dp),
            colors = glassCardColors(MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(t("language"), style = MaterialTheme.typography.titleSmall)
        com.droidstore.app.ui.components.PillSegmented(
            options = listOf("ru" to "Русский", "uk" to "Українська", "en" to "English", "zh" to "中文"),
            selected = com.droidstore.app.ui.Lang.code,
            onSelect = {
                com.droidstore.app.ui.Lang.code = it
                Session.saveLang()
            },
        )
        Text(t("avatar_shape"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                PillSegmented(
                    options = listOf("triangle" to tr("Треугольник"), "circle" to tr("Круг"), "square" to tr("Квадрат"), "cookie" to tr("Печенька")),
                    selected = AvatarPrefs.shape,
                    onSelect = {
                        AvatarPrefs.shape = it
                        Session.saveAvatarShape()
                    },
                )
                AnimatedFilledTonalButton(
                    onClick = { picker.launch(arrayOf("image/*")) },
                    enabled = !busy && user != null,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (busy) tr("Загружаем…") else tr("Выбрать другую картинку")) }
            }
        }

        // Карточка: поддержка
        Card(
            shape = RoundedCornerShape(32.dp),
            colors = glassCardColors(MaterialTheme.colorScheme.secondaryContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr("Нужна помощь?"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(
                    tr("Напишите в поддержку: ответим в личном чате DroidStore."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                AnimatedButton(
                    onClick = {
                        scope.launch {
                            try {
                                val id = Api.supportUserId()
                                if (id != null) onSupport(id) else error = tr("Поддержка пока не назначена.")
                            } catch (e: Exception) {
                                error = "Нет связи с сервером. Проверьте интернет."
                            }
                        }
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(t("support")) }
            }
        }

        ErrorText(error)

        var versionTaps by remember { mutableStateOf(0) }
        AnimatedOutlinedButton(onClick = onOpenSettings, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
            Text(tr("Настройки"))
        }
        Text(
            "${t("version")}: ${com.droidstore.app.data.Config.APP_VERSION}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clickable {
                versionTaps++
                if (versionTaps >= 5) {
                    versionTaps = 0
                    com.droidstore.app.ui.theme.ThemeSettings.vice = !com.droidstore.app.ui.theme.ThemeSettings.vice
                    Session.saveTheme()
                }
            },
        )

    }
}
