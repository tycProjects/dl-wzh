package com.droidstore.app.ui

import com.droidstore.app.ui.components.AnimatedButton
import com.droidstore.app.ui.components.AnimatedOutlinedButton

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.droidstore.app.DroidStoreApp

/** Показывает текст последней ошибки приложения, чтобы его можно было скопировать и прислать. */
@Composable
fun CrashReport(text: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Приложение упало при прошлом запуске", style = MaterialTheme.typography.titleLarge)
        Text("Скопируйте текст ниже и отправьте разработчику.", style = MaterialTheme.typography.bodyMedium)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            SelectionContainer {
                Text(text, style = MaterialTheme.typography.bodySmall)
            }
        }
        AnimatedButton(onClick = {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("DroidStore crash", text))
        }) { Text("Скопировать") }
        AnimatedOutlinedButton(onClick = {
            DroidStoreApp.crashFile().delete()
            onDismiss()
        }) { Text("Продолжить") }
    }
}
