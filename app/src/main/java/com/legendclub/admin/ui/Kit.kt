package com.legendclub.admin.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.legendclub.admin.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

@Composable
fun Confirm(title: String, text: String, yes: String = "Yes", onYes: () -> Unit, onNo: () -> Unit) = AlertDialog(
    onDismissRequest = onNo, containerColor = C.Card, title = { Bold(title, 18) }, text = { Bold(text, 14, C.Muted, weight = androidx.compose.ui.text.font.FontWeight.Medium) },
    confirmButton = { TextButton(onYes) { Bold(yes, 15, C.Accent) } }, dismissButton = { TextButton(onNo) { Bold("Cancel", 15, C.Muted) } })

/** Dialog with 1-3 text fields. onOk gets the values in order. */
@Composable
fun FormDialog(title: String, labels: List<String>, okText: String = "OK", initial: List<String> = emptyList(), onOk: (List<String>) -> Unit, onNo: () -> Unit) {
    val v = remember { mutableStateListOf(*Array(labels.size) { initial.getOrElse(it) { "" } }) }
    AlertDialog(onDismissRequest = onNo, containerColor = C.Card, title = { Bold(title, 18) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { labels.forEachIndexed { i, l -> Field(v[i], { v[i] = it }, l) } } },
        confirmButton = { TextButton({ onOk(v.toList()) }) { Bold(okText, 15, C.Accent) } }, dismissButton = { TextButton(onNo) { Bold("Cancel", 15, C.Muted) } })
}

/** Gallery picker -> crop (drag + pinch, choose shape) -> upload to Firebase Storage -> hosted URL. */
@Composable
fun rememberUploader(circle: Boolean = false, aspects: List<Pair<String, Float>> = listOf("16:9" to 16f / 9f, "1:1" to 1f, "4:3" to 4f / 3f, "3:4" to 3f / 4f), onResult: (Result<String>) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope(); var crop by remember { mutableStateOf<android.net.Uri?>(null) }
    val l = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u -> if (u != null) crop = u }
    crop?.let { u -> ImageCropper(u, aspects, circle, 1080, onCancel = { crop = null }) { bytes -> crop = null; scope.launch { onResult(Repo.call { upload(bytes, "image/jpeg") }.map { it.str("url") }) } } }
    return { l.launch("image/*") }
}

fun pickDateTime(ctx: Context, onPicked: (String) -> Unit) {
    val c = Calendar.getInstance()
    DatePickerDialog(ctx, { _, y, m, d ->
        TimePickerDialog(ctx, { _, h, mi -> onPicked("%04d-%02d-%02d %02d:%02d:00".format(y, m + 1, d, h, mi)) }, c[Calendar.HOUR_OF_DAY], c[Calendar.MINUTE], false).show()
    }, c[Calendar.YEAR], c[Calendar.MONTH], c[Calendar.DAY_OF_MONTH]).show()
}

@Composable
fun Chips(options: List<Pair<String, String>>, sel: String, on: (String) -> Unit) = Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    options.forEach { (k, n) -> FilterChip(sel == k, { on(k) }, { Bold(n, 13) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = C.Accent)) }
}

@Composable
fun SmallBtn(text: String, color: androidx.compose.ui.graphics.Color = C.Accent, onClick: () -> Unit) =
    Button(onClick, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = color), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) { Bold(text, 13) }

/** Runs an action, shows the server's answer in a snackbar-like line, then reloads. */
@Composable
fun rememberAction(reload: () -> Unit, say: (String) -> Unit): (suspend com.legendclub.admin.data.AdminApi.() -> com.google.gson.JsonObject) -> Unit {
    val scope = rememberCoroutineScope()
    return { block -> scope.launch { Repo.call(block).onSuccess { say("Done"); reload() }.onFailure { say(it.message ?: "Failed") } } }
}
