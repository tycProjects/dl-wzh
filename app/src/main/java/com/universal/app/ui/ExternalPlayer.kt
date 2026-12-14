package com.universal.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.universal.app.data.ExternalEngine
import com.universal.app.data.ExternalLauncher
import com.universal.app.data.Game

/**
 * Carte de lancement pour PSP / PS1 / PS2 : le jeu s'ouvre dans l'émulateur externe.
 * Le temps de jeu est estimé : durée entre le lancement et le retour dans UNIVERSAL.
 */
@Composable
fun ExternalEngineCard(game: Game, engine: ExternalEngine, onSession: (Long) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val tick = rememberResumeTick()
    val installed = remember(tick, engine) { engine.isInstalled(context) }
    val label = remember(tick, engine) { engine.installedLabel(context) ?: engine.name }
    var launchedAt by rememberSaveable { mutableStateOf(0L) }
    var status by rememberSaveable { mutableStateOf<String?>(null) }
    val currentOnSession by rememberUpdatedState(onSession)

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && launchedAt > 0L) {
                val elapsed = System.currentTimeMillis() - launchedAt
                launchedAt = 0L
                if (elapsed > 5_000L) currentOnSession(elapsed)
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(game.console.label, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Moteur : ${if (installed) label else engine.name}", fontWeight = FontWeight.SemiBold)
            Text(
                if (installed) "Installé sur cet appareil." else "Non installé sur cet appareil.",
                color = if (installed) Color(0xFF70E0A0) else Color(0xFFFFC857),
            )
            Text(
                "Formats : ${engine.formats}. Le jeu s'ouvre dans ${if (installed) label else engine.name} ; " +
                    "UNIVERSAL ne copie ni ne modifie ton fichier.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            engine.requiredFiles.forEach {
                Text(
                    "Requis : $it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (installed) {
                Button(
                    onClick = {
                        when (val r = ExternalLauncher.launch(context, engine, game)) {
                            ExternalLauncher.Result.Launched -> {
                                launchedAt = System.currentTimeMillis()
                                status = null
                            }
                            ExternalLauncher.Result.LaunchedWithoutGame -> {
                                status = "$label s'est ouvert, mais n'a pas reçu le jeu : " +
                                    "ouvre-le depuis l'émulateur."
                            }
                            is ExternalLauncher.Result.NotInstalled -> status = r.engine.installHint
                            is ExternalLauncher.Result.Failed -> status = r.message
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Lancer avec $label") }
            } else {
                Text(engine.installHint, style = MaterialTheme.typography.bodySmall)
                engine.installUrl?.let { url ->
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Obtenir ${engine.name}") }
                }
            }
            status?.let { Text(it, color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodySmall) }
        }
    }
}
