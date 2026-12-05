package com.nexplay.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val Themes = mapOf(
    "violet" to (Color(0xFF8B5CF6) to Color(0xFF3B82F6)),
    "blue" to (Color(0xFF38BDF8) to Color(0xFF6366F1)),
    "magenta" to (Color(0xFFD946EF) to Color(0xFF7C3AED)),
)

val LocalAccent = staticCompositionLocalOf { Themes.getValue("violet") }

@Composable
fun NexTheme(theme: String, content: @Composable () -> Unit) {
    val acc = Themes[theme] ?: Themes.getValue("violet")
    CompositionLocalProvider(LocalAccent provides acc) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = acc.first, secondary = acc.second,
                background = Color(0xFF0B0B1A), surface = Color(0xFF16162B),
                onPrimary = Color.White, onSurface = Color.White, onBackground = Color.White,
            ),
            content = content,
        )
    }
}

@Composable
fun Background(path: String?) {
    val bmp by produceState<ImageBitmap?>(null, path) {
        value = if (path == null) null else withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        }
    }
    Box(
        Modifier.fillMaxSize().background(
            Brush.linearGradient(listOf(Color(0xFF0B0B1A), Color(0xFF1A1033), Color(0xFF0B1730)))
        )
    )
    bmp?.let {
        Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color(0x990B0B1A)))
    }
}
