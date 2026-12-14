package com.universal.app.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.suzukiplan.emulator.nes.core.NESView
import com.universal.app.data.EngineRegistry
import com.universal.app.data.ExternalLauncher
import com.universal.app.data.Game
import com.universal.app.data.GameConsole
import com.universal.app.data.GameFileAuditor
import com.universal.app.data.InputBridge
import com.universal.app.data.Maker
import com.universal.app.data.NesInputState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.LockSupport

/* ---------------------------------------------------------------------------------------------
 * Réglages des commandes (réutilisés dans l'écran Réglages et dans le lecteur)
 * ------------------------------------------------------------------------------------------- */

@Composable
fun ControlSettingsPanel() {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Taille des commandes", fontWeight = FontWeight.SemiBold)
        Slider(
            value = ControlPrefs.scale,
            onValueChange = { ControlPrefs.scale = it },
            valueRange = 0.8f..1.3f,
            onValueChangeFinished = { ControlPrefs.save(context) },
        )
        Text("Opacité", fontWeight = FontWeight.SemiBold)
        Slider(
            value = ControlPrefs.opacity,
            onValueChange = { ControlPrefs.opacity = it },
            valueRange = 0.3f..1f,
            onValueChangeFinished = { ControlPrefs.save(context) },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Vibration au toucher", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Switch(
                checked = ControlPrefs.haptics,
                onCheckedChange = { ControlPrefs.haptics = it; ControlPrefs.save(context) },
            )
        }
    }
}

@Composable
fun ControllerInputPanel() {
    val status by InputBridge.status.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            if (status.connected) "Manette détectée : ${status.deviceName}" else "Aucune manette détectée",
            color = if (status.connected) Color(0xFF70E0A0) else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
        Text(status.lastInput, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "Branche une manette Bluetooth ou USB et appuie sur un bouton pour tester.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/* ---------------------------------------------------------------------------------------------
 * Lecteur NES
 * ------------------------------------------------------------------------------------------- */

private const val NES_FRAME_NS = 16_639_267L // 60,0988 Hz (NTSC)
private const val TOP_BAR = 44
private const val FAST_FORWARD_FACTOR = 3L

private fun buildAudioTrack(): AudioTrack? = runCatching {
    val minBuffer = AudioTrack.getMinBufferSize(
        44100, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
    ).coerceAtLeast(8192)
    AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(44100)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
        )
        .setBufferSizeInBytes(minBuffer * 2)
        .setTransferMode(AudioTrack.MODE_STREAM)
        .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        .build()
}.getOrNull()

@Composable
private fun NesPlayerScreen(game: Game, onBack: () -> Unit, onSession: (Long) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnSession by rememberUpdatedState(onSession)

    val nesView = remember { NESView(context).also { it.keepScreenOn = true } }
    val audioTrack = remember { buildAudioTrack() }
    val pauseFlag = remember { AtomicBoolean(false) }
    val playedMs = remember(game.id) { AtomicLong(0L) }

    var loading by remember(game.uri) { mutableStateOf(true) }
    var error by remember(game.uri) { mutableStateOf<String?>(null) }
    var inBackground by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var fastForward by remember { mutableStateOf(false) }
    val ffFlag = remember { AtomicBoolean(false) }

    // Pause automatique quand l'app passe en arrière-plan ; relâche toutes les touches.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> { inBackground = true; NesInputState.clear() }
                Lifecycle.Event.ON_RESUME -> inBackground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(fastForward) {
        ffFlag.set(fastForward)
        // Au retour à la vitesse normale, on vide le son accumulé pour éviter un décalage.
        if (!fastForward) audioTrack?.let { t -> runCatching { t.pause(); t.flush(); t.play() } }
    }

    val paused = inBackground || showSettings
    LaunchedEffect(paused) {
        pauseFlag.set(paused)
        if (paused) NesInputState.clear()
        audioTrack?.let { t ->
            runCatching { if (paused) { t.pause(); t.flush() } else t.play() }
        }
    }

    DisposableEffect(audioTrack, nesView) {
        audioTrack?.let { t ->
            runCatching { t.play() }
            nesView.setOnCaptureAudioListener { pcm ->
                // Le moteur peut encore appeler pendant la fermeture : on ignore l'erreur.
                // Avance rapide : pas de son (sinon l'écriture bloquante ramènerait la vitesse à 1×).
                if (!ffFlag.get()) runCatching { t.write(pcm, 0, pcm.size) }
                Unit
            }
        }
        onDispose {
            nesView.setOnCaptureAudioListener(null)
            audioTrack?.let { t -> runCatching { t.pause(); t.flush(); t.release() } }
        }
    }

    DisposableEffect(game.id) {
        onDispose {
            NesInputState.clear()
            currentOnSession(playedMs.get())
        }
    }

    LaunchedEffect(game.uri, nesView) {
        NesInputState.clear()
        try {
            val rom = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(Uri.parse(game.uri))?.use { input ->
                    val bytes = input.readBytes()
                    require(bytes.size >= 16) { "Fichier NES trop petit ou illisible." }
                    require(
                        bytes[0] == 0x4E.toByte() && bytes[1] == 0x45.toByte() &&
                            bytes[2] == 0x53.toByte() && bytes[3] == 0x1A.toByte(),
                    ) { "Signature iNES invalide : ce fichier n'est pas une ROM NES reconnue." }
                    bytes
                } ?: throw IllegalStateException("Impossible d'ouvrir le fichier sélectionné.")
            }

            var waited = 0
            while (isActive && !nesView.holder.surface.isValid && waited < 5000) {
                delay(30)
                waited += 30
            }
            check(nesView.holder.surface.isValid) { "Surface vidéo indisponible." }

            val loaded = withContext(Dispatchers.Default) { nesView.load(rom) }
            check(loaded) { "Le moteur NES n'a pas pu charger ce fichier (mapper non pris en charge ?)." }
            loading = false

            withContext(Dispatchers.Default) {
                // Cadence fixe 60,0988 Hz : on attend le temps restant au lieu d'ajouter un délai fixe
                // après chaque image (l'ancienne boucle tournait donc plus lentement que 60 i/s).
                var next = System.nanoTime()
                var last = next
                while (isActive) {
                    if (pauseFlag.get()) {
                        delay(40)
                        next = System.nanoTime()
                        last = next
                        continue
                    }
                    nesView.tick(NesInputState.code())

                    val now = System.nanoTime()
                    playedMs.addAndGet(((now - last) / 1_000_000L).coerceAtMost(100L))
                    last = now

                    next += if (ffFlag.get()) NES_FRAME_NS / FAST_FORWARD_FACTOR else NES_FRAME_NS
                    val wait = next - now
                    if (wait > 2_000_000L) delay((wait - 1_000_000L) / 1_000_000L)
                    else if (wait < -NES_FRAME_NS * 4) next = now // trop en retard : on ne rattrape pas
                    while (isActive && System.nanoTime() < next) LockSupport.parkNanos(100_000L)
                }
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            error = t.message ?: "Erreur inconnue du moteur NES."
            loading = false
        }
    }

    val scale = ControlPrefs.scale
    val opacity = ControlPrefs.opacity
    val haptic = ControlPrefs.haptics

    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val landscape = maxWidth > maxHeight
        // En portrait, on réduit les commandes si l'écran est trop étroit pour les deux groupes.
        val effScale = if (landscape) scale
        else scale.coerceAtMost((maxWidth.value - 24f) / (NesPadSize.DPAD + NesPadSize.ACTION_W))

        // L'écran de jeu reste TOUJOURS au même endroit dans l'arbre : seul son modificateur change.
        // (Changer d'arbre à la rotation ferait planter AndroidView : « child already has a parent ».)
        val screenModifier = if (landscape) {
            Modifier.align(Alignment.Center).padding(top = TOP_BAR.dp, bottom = 48.dp)
                .fillMaxHeight().aspectRatio(4f / 3f)
        } else {
            Modifier.align(Alignment.TopCenter).padding(top = TOP_BAR.dp)
                .fillMaxWidth().aspectRatio(4f / 3f)
        }
        Box(screenModifier.background(Color.Black)) {
            AndroidView(factory = { nesView }, modifier = Modifier.fillMaxSize())
            if (loading && error == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
            error?.let { msg ->
                Column(
                    Modifier.align(Alignment.Center).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(msg, color = Color(0xFFFF8A80), textAlign = TextAlign.Center)
                    Button(onClick = onBack) { Text("Retour") }
                }
            }
        }

        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(TOP_BAR.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour", tint = Color.White)
            }
            Text(
                game.title, color = Color.White, style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { fastForward = !fastForward }) {
                Icon(
                    Icons.Default.FastForward,
                    contentDescription = "Avance rapide",
                    tint = if (fastForward) MaterialTheme.colorScheme.primary else Color.White,
                )
            }
            IconButton(onClick = { showSettings = true }) {
                Icon(Icons.Default.Settings, contentDescription = "Commandes", tint = Color.White)
            }
        }

        if (landscape) {
            Box(Modifier.align(Alignment.CenterStart).padding(start = 20.dp)) { NesDPad(effScale, opacity, haptic) }
            Box(Modifier.align(Alignment.CenterEnd).padding(end = 20.dp)) { NesActionButtons(effScale, opacity, haptic) }
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)) { NesMenuButtons(effScale, opacity, haptic) }
        } else {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NesDPad(effScale, opacity, haptic)
                    NesActionButtons(effScale, opacity, haptic)
                }
                NesMenuButtons(effScale, opacity, haptic)
            }
        }
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Commandes") },
            text = { ControlSettingsPanel() },
            confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Reprendre") } },
        )
    }
}

/* ---------------------------------------------------------------------------------------------
 * Écran lecteur (NES intégré ; PSP, PS1 et PS2 via émulateur externe ; autres : vérification du fichier)
 * ------------------------------------------------------------------------------------------- */

@Composable
fun PlayerScreen(game: Game, onBack: () -> Unit, onSession: (Long) -> Unit) {
    if (game.console == GameConsole.NES) {
        NesPlayerScreen(game, onBack, onSession)
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var auditLoading by remember { mutableStateOf(false) }
    var openStatus by remember { mutableStateOf<String?>(null) }
    var auditText by rememberSaveable { mutableStateOf<String?>(null) }
    var auditHash by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Retour") }
        Text(game.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        val external = EngineRegistry.external(game.console)
        if (external != null) {
            ExternalEngineCard(game, external, onSession)
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(game.console.label, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(
                        if (game.console.maker == Maker.MICROSOFT) {
                            "Pas de moteur Xbox connecté pour l'instant. Le jeu est importé, classé et " +
                                "vérifiable (empreinte SHA-256), prêt pour un futur moteur."
                        } else {
                            "Pas encore d'émulateur Android à piloter pour cette console. Le fichier est bien dans " +
                                "ta bibliothèque ; tu peux l'ouvrir avec une autre application ci-dessous."
                        },
                    )
                }
            }
        }
        OutlinedButton(
            onClick = {
                val r = ExternalLauncher.openWith(context, game)
                openStatus = (r as? ExternalLauncher.Result.Failed)?.message
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Ouvrir avec une autre application…") }
        openStatus?.let { Text(it, color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodySmall) }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Vérification du fichier", fontWeight = FontWeight.Bold)
                Button(
                    enabled = !auditLoading,
                    onClick = {
                        auditLoading = true
                        auditText = null
                        auditHash = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    GameFileAuditor.inspect(
                                        context.contentResolver, Uri.parse(game.uri), game.fileName, game.console,
                                    )
                                }
                            }
                            auditLoading = false
                            result.onSuccess { report ->
                                val detected = report.detectedConsole?.label ?: "Non déterminée avec certitude"
                                auditText = "${report.bytesRead} octets lus · Console détectée : $detected · " +
                                    if (report.matchesLibraryConsole) "cohérente avec la bibliothèque"
                                    else "ATTENTION : différente de la bibliothèque"
                                auditHash = report.sha256
                            }.onFailure { e ->
                                auditText = "Échec de lecture : ${e.message ?: "erreur inconnue"}"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (auditLoading) "Vérification…" else "Vérifier le fichier") }
                auditText?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                auditHash?.let { Text("SHA-256 : $it", style = MaterialTheme.typography.labelSmall) }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
