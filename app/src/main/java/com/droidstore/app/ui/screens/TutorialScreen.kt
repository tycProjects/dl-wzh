package com.droidstore.app.ui.screens

import com.droidstore.app.ui.components.AnimatedButton

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private data class TutorialPage(
    val icon: ImageVector,
    val title: String,
    val text: String,
)

/** Туториал в стиле Material You 3: тональные контейнеры, крупные иконки, пилюльные кнопки. */
@Composable
fun TutorialScreen(onDone: () -> Unit) {
    val pages = listOf(
        TutorialPage(Icons.Filled.Star, "Добро пожаловать", "DroidStore — магазин приложений. Находите, скачивайте и оценивайте приложения."),
        TutorialPage(Icons.Filled.Home, "Каталог", "Ищите по названию и сортируйте по популярности, новизне или рейтингу. Категории — в строке над списком."),
        TutorialPage(Icons.Filled.Create, "Студия", "Создайте студию и публикуйте приложения: APK, иконку и скриншоты. После проверки приложение уходит на модерацию."),
        TutorialPage(Icons.Filled.Person, "Профиль", "Выберите аватарку и управляйте аккаунтом. Тема оформления и цвета из обоев — в меню «Меню»."),
    )
    var page by remember { mutableStateOf(0) }
    val last = page == pages.lastIndex

    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDone) { Text("Пропустить") }
        }

        AnimatedContent(
            targetState = page,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                (slideInHorizontally(spring(dampingRatio = 0.8f)) { it / 4 } + fadeIn()) togetherWith
                    (slideOutHorizontally { -it / 4 } + fadeOut())
            },
            label = "tutorialPage",
        ) { p ->
            val item = pages[p]
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(168.dp)
                        .clip(RoundedCornerShape(48.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        item.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(88.dp),
                    )
                }
                Text(
                    item.title,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 36.dp),
                )
                Text(
                    item.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                pages.forEachIndexed { i, _ ->
                    val active = i == page
                    val width by animateDpAsState(
                        targetValue = if (active) 28.dp else 10.dp,
                        animationSpec = spring(dampingRatio = 0.7f),
                        label = "dotW$i",
                    )
                    val color by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        label = "dotC$i",
                    )
                    Box(Modifier.height(10.dp).width(width).clip(CircleShape).background(color))
                }
            }
            AnimatedButton(
                onClick = { if (last) onDone() else page++ },
                shape = CircleShape,
            ) { Text(if (last) "Готово" else "Далее") }
        }
    }
}
