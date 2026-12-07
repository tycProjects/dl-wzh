package com.hyouken.ai.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.hyouken.ai.data.Session

@Composable
fun AskScreen() {
    val ctx = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) Session.attach(ctx, uri)
    }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val t = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (t != null) Session.draft = t
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f)) {
            if (Session.messages.isEmpty()) Greeting(onPick = { Session.send(it) }) else MessageList()
        }
        Composer(
            onAttach = { pick.launch("image/*") },
            onSpeak = {
                val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                try {
                    speech.launch(i)
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(ctx, "Pengenal suara tidak tersedia di perangkat ini", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}
