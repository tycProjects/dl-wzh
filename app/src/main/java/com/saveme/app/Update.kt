package com.saveme.app
import android.app.Activity
import android.content.Context
import android.widget.Toast
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import org.json.JSONObject

private fun prefs(c: Context) = c.getSharedPreferences("ui", Context.MODE_PRIVATE)
fun config(c: Context): JSONObject = runCatching { JSONObject(prefs(c).getString("json", "{}")!!) }.getOrDefault(JSONObject())

fun validate(text: String): Boolean = runCatching {
    val j = JSONObject(text)
    require(j.keys().asSequence().all { it in listOf("title", "color", "hide", "buttons") })
    if (j.has("color")) android.graphics.Color.parseColor(j.getString("color"))
    if (j.has("hide")) j.getJSONArray("hide")
    if (j.has("buttons")) j.getJSONArray("buttons").let { a ->
        for (i in 0 until a.length()) a.getJSONObject(i).let { it.getString("label"); require(it.getString("url").startsWith("https://")) }
    }
}.isSuccess

@Composable fun UpdateDialog(close: () -> Unit) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf(prefs(ctx).getString("json", "") ?: "") }
    fun store(value: String) { prefs(ctx).edit().putString("json", value).apply(); (ctx as Activity).recreate() }
    AlertDialog(close, title = { Text("الإعدادات: تحديث الواجهة") },
        text = { OutlinedTextField(text, { text = it }, label = { Text("الصق كود التحديث") }, minLines = 6, maxLines = 10) },
        confirmButton = { TextButton({
            if (validate(text)) store(text) else Toast.makeText(ctx, "كود غير صالح، لم يتغير شيء", Toast.LENGTH_LONG).show()
        }) { Text("تحديث") } },
        dismissButton = { Row {
            TextButton({ store("{}") }) { Text("الأصلي") }
            TextButton(close) { Text("إلغاء") }
        } })
}
