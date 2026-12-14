package com.saveme.app
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

private fun store(c: Context) = c.getSharedPreferences("folders", Context.MODE_PRIVATE)
fun folders(c: Context): List<String> = store(c).getStringSet("names", emptySet())!!.sorted()
fun saveFolders(c: Context, names: List<String>) = store(c).edit().putStringSet("names", names.toSet()).apply()

@Composable fun TextDialog(title: String, initial: String, done: (String) -> Unit, close: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(close, title = { Text(title) }, text = { OutlinedTextField(text, { text = it }) },
        confirmButton = { TextButton({ done(text.trim()); close() }) { Text("حفظ") } },
        dismissButton = { TextButton(close) { Text("إلغاء") } })
}

@Composable fun MoveDialog(names: List<String>, pick: (String) -> Unit, close: () -> Unit) {
    AlertDialog(close, title = { Text("نقل إلى مجلد") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            if (names.isEmpty()) Text("أنشئ مجلدا أولا من زر مجلد جديد")
            TextButton({ pick(""); close() }) { Text("بدون مجلد") }
            names.forEach { n -> TextButton({ pick(n); close() }) { Text(n) } }
        }
    }, confirmButton = { TextButton(close) { Text("إغلاق") } })
}
