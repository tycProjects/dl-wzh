package com.example.overlay

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AnalysisMode
import com.example.model.AutoActionMode
import com.example.model.AutomationExecutionStatus
import com.example.model.AutomationPhase
import com.example.model.BubbleSizeOption
import com.example.model.OverlayErrorType
import com.example.model.OverlayUiState
import com.example.model.StructuredScreenPlan
import com.example.ui.components.FormattedAiResponseText
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.LayarAITheme
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceVariant
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun FloatingBubbleContent(
    hasActiveProjection: Boolean,
    isProcessing: Boolean,
    customImagePath: String?,
    imageRevision: Long,
    bubbleSize: BubbleSizeOption,
    bubbleOpacity: Float,
    modifier: Modifier = Modifier
) {
    LayarAITheme(darkTheme = true) {
        val infiniteTransition = rememberInfiniteTransition(label = "bubble_pulse")
        val pulseScale by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_scale"
        )

        val customBitmap = remember(customImagePath, imageRevision) {
            if (!customImagePath.isNullOrBlank() && File(customImagePath).exists()) {
                BitmapFactory.decodeFile(customImagePath)?.asImageBitmap()
            } else {
                null
            }
        }

        val innerSizeDp = bubbleSize.sizeDp.dp
        val outerSizeDp = (bubbleSize.sizeDp + 6).dp
        val cdBubble = stringResource(R.string.cd_floating_bubble)

        Box(
            modifier = modifier
                .size(outerSizeDp)
                .padding(3.dp)
                .alpha(bubbleOpacity.coerceIn(0.4f, 1.0f))
                .testTag("floating_bubble_button")
                .semantics { contentDescription = cdBubble },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(innerSizeDp)
                    .scale(if (isProcessing) pulseScale else 1f)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF0E2942),
                                Color(0xFF17204D)
                            )
                        )
                    )
                    .border(
                        width = 2.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(CyanPrimary, IndigoSecondary)
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (customBitmap != null) {
                    Image(
                        bitmap = customBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = CyanPrimary,
                        modifier = Modifier.size((bubbleSize.sizeDp * 0.45f).dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(
                        if (hasActiveProjection) EmeraldTertiary else AmberWarning
                    )
                    .border(1.5.dp, Color(0xFF070B14), CircleShape)
            )
        }
    }
}

@Composable
fun HideBubbleDropZone(
    isOverZone: Boolean,
    modifier: Modifier = Modifier
) {
    LayarAITheme(darkTheme = true) {
        Surface(
            modifier = modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .testTag("hide_bubble_drop_zone"),
            shape = CircleShape,
            color = if (isOverZone) {
                CoralError.copy(alpha = 0.92f)
            } else {
                SlateSurface.copy(alpha = 0.92f)
            },
            border = BorderStroke(
                width = 1.5.dp,
                color = if (isOverZone) Color.White else CoralError.copy(alpha = 0.7f)
            ),
            shadowElevation = 12.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = null,
                    tint = if (isOverZone) Color.White else CoralError,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isOverZone) {
                        "Lepas untuk sembunyikan"
                    } else {
                        "Seret ke sini untuk sembunyikan"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun AutoActionKillSwitchHud(
    status: AutomationExecutionStatus,
    onKillSwitchStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    LayarAITheme(darkTheme = true) {
        Surface(
            modifier = modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 420.dp),
            shape = CircleShape,
            color = SlateSurface.copy(alpha = 0.96f),
            border = BorderStroke(1.5.dp, CoralError.copy(alpha = 0.8f)),
            shadowElevation = 14.dp
        ) {
            Row(
                modifier = Modifier
                    .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = null,
                    tint = CyanPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = status.currentStepMessage.ifBlank { "Menjalankan aksi otomatis..." },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Button(
                    onClick = onKillSwitchStop,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("kill_switch_stop_button"),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralError,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "STOP",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
fun FloatingResultCard(
    uiState: OverlayUiState,
    activeMode: AnalysisMode,
    autoActionMode: AutoActionMode,
    automationStatus: AutomationExecutionStatus,
    onSelectMode: (AnalysisMode) -> Unit,
    onSelectAutoActionMode: (AutoActionMode) -> Unit,
    onRunPlanManually: (StructuredScreenPlan) -> Unit,
    onCancelAutomation: () -> Unit,
    onRecapture: () -> Unit,
    onRequestProjectionPermission: () -> Unit,
    onCopyText: (String) -> Unit,
    onMinimize: () -> Unit,
    onHideBubble: () -> Unit,
    onDragVertical: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    LayarAITheme(darkTheme = true) {
        var copied by remember { mutableStateOf(false) }

        LaunchedEffect(copied) {
            if (copied) {
                delay(2000L)
                copied = false
            }
        }

        val answerText = when (uiState) {
            is OverlayUiState.Streaming -> uiState.text
            is OverlayUiState.Success -> uiState.text
            else -> null
        }

        val plan = (uiState as? OverlayUiState.Success)?.plan
        val isAutoRunning = automationStatus.phase == AutomationPhase.RUNNING

        val scrollState = rememberScrollState()
        LaunchedEffect(answerText) {
            if (uiState is OverlayUiState.Streaming) {
                scrollState.animateScrollTo(scrollState.maxValue)
            }
        }

        Surface(
            modifier = modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .padding(horizontal = 12.dp),
            shape = RoundedCornerShape(24.dp),
            color = SlateSurface.copy(alpha = 0.96f),
            tonalElevation = 8.dp,
            shadowElevation = 18.dp,
            border = BorderStroke(
                1.dp,
                Brush.linearGradient(
                    colors = listOf(
                        CyanPrimary.copy(alpha = 0.45f),
                        SlateBorder
                    )
                )
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                // Drag handle & Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures { _, dragAmount ->
                                onDragVertical(dragAmount)
                            }
                        }
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(SlateBorder)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(CyanPrimary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = CyanPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column {
                                Text(
                                    text = "LayarAI",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val subtitle = when (uiState) {
                                    is OverlayUiState.Loading -> "Menganalisis layar..."
                                    is OverlayUiState.Streaming -> "Menulis jawaban..."
                                    is OverlayUiState.Success -> "Selesai • ${uiState.mode.label}"
                                    is OverlayUiState.Error -> "Perlu perhatian"
                                    else -> activeMode.label
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (uiState) {
                                        is OverlayUiState.Error -> CoralError
                                        is OverlayUiState.Success -> EmeraldTertiary
                                        else -> CyanPrimary
                                    }
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onHideBubble,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("overlay_hide_bubble_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = stringResource(R.string.cd_hide_bubble),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onMinimize,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("overlay_minimize_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_close_panel),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Quick Mode Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnalysisMode.entries.forEach { mode ->
                        val selected = mode == activeMode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectMode(mode) }
                                .testTag("overlay_mode_${mode.id}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                CyanPrimary.copy(alpha = 0.18f)
                            } else {
                                SlateSurfaceVariant
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) CyanPrimary else SlateBorder
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 7.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.shortLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) {
                                        CyanPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }

                // Auto-Action Mode Selector Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AutoActionMode.entries.forEach { actionMode ->
                        val selected = actionMode == autoActionMode
                        val activeColor = when (actionMode) {
                            AutoActionMode.MANUAL -> CyanPrimary
                            AutoActionMode.FILL_ONLY -> AmberWarning
                            AutoActionMode.AUTO_ANSWER_AND_NEXT -> EmeraldTertiary
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectAutoActionMode(actionMode) }
                                .testTag("overlay_auto_mode_${actionMode.id}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) {
                                activeColor.copy(alpha = 0.16f)
                            } else {
                                SlateSurfaceVariant.copy(alpha = 0.65f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) activeColor else SlateBorder
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = actionMode.shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) {
                                        activeColor
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = SlateBorder.copy(alpha = 0.6f)
                )

                // Body Area (Scrollable)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp, max = 300.dp)
                        .padding(horizontal = 16.dp)
                ) {
                    when (uiState) {
                        is OverlayUiState.Loading, OverlayUiState.Capturing -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = CyanPrimary,
                                    trackColor = SlateSurfaceVariant
                                )
                                Text(
                                    text = if (autoActionMode == AutoActionMode.MANUAL) {
                                        "Membaca layar & memproses jawaban ringkas..."
                                    } else {
                                        "Mendeteksi jawaban, posisi tombol & tombol Lanjut..."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is OverlayUiState.Streaming -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(scrollState)
                            ) {
                                FormattedAiResponseText(rawText = uiState.text)
                            }
                        }

                        is OverlayUiState.Success -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(scrollState),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FormattedAiResponseText(rawText = uiState.text)

                                if (plan != null) {
                                    DetectedTargetsSummary(plan = plan)
                                }

                                if (automationStatus.phase != AutomationPhase.IDLE) {
                                    AutomationLogCard(status = automationStatus)
                                }
                            }
                        }

                        is OverlayUiState.Error -> {
                            OverlayErrorContent(
                                error = uiState,
                                onRetry = onRecapture,
                                onRequestProjection = onRequestProjectionPermission,
                                onCopyError = onCopyText
                            )
                        }

                        OverlayUiState.BubbleIdle -> Unit
                    }
                }

                // Action Buttons Row
                AnimatedVisibility(
                    visible = uiState !is OverlayUiState.Capturing,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isAutoRunning) {
                            Button(
                                onClick = onCancelAutomation,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("overlay_kill_switch_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CoralError,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("STOP / Batal Aksi Otomatis")
                            }
                        } else if (plan != null && plan.answerAction != null) {
                            Button(
                                onClick = { onRunPlanManually(plan) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("overlay_execute_plan_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = IndigoSecondary,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (autoActionMode == AutoActionMode.AUTO_ANSWER_AND_NEXT &&
                                        plan.nextAction?.found == true
                                    ) {
                                        "Jalankan: Isi & Tekan Lanjut"
                                    } else {
                                        "Jalankan: Pilih/Isi Jawaban"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!answerText.isNullOrBlank()) {
                                Button(
                                    onClick = {
                                        onCopyText(answerText)
                                        copied = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("overlay_copy_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (copied) EmeraldTertiary else CyanPrimary,
                                        contentColor = Color(0xFF041C24)
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.cd_copy_answer),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (copied) "Tersalin" else "Salin",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            FilledTonalButton(
                                onClick = onRecapture,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("overlay_recapture_button"),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = stringResource(R.string.cd_recapture),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Tangkap Lagi",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            OutlinedButton(
                                onClick = onMinimize,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("overlay_collapse_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SlateBorder),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "Perkecil",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetectedTargetsSummary(plan: StructuredScreenPlan) {
    val confidencePct = (plan.confidence * 100).toInt()
    val safeColor = if (plan.isSafeToAutomate()) EmeraldTertiary else AmberWarning

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = SlateSurfaceVariant.copy(alpha = 0.75f),
        border = BorderStroke(1.dp, safeColor.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = safeColor,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Deteksi Aksi • Keyakinan $confidencePct%",
                    style = MaterialTheme.typography.labelSmall,
                    color = safeColor
                )
            }
            val answerDesc = plan.answerAction?.let { action ->
                val letter = action.normalizedOptionLetter()
                if (action.actionType == com.example.model.DetectedActionType.TAP && letter != null) {
                    "TAP: Tombol Pilihan $letter (x=${action.normalizedX.toInt()}, y=${action.normalizedY.toInt()})"
                } else {
                    "${action.actionType.name}: ${action.targetLabel.ifBlank { action.textToType }}"
                }
            } ?: "Tidak ada target klik/isi jawaban"
            val nextDesc = plan.nextAction?.takeIf { it.found }?.let { next ->
                val label = next.targetLabel.ifBlank { "Kotak >" }
                "Tombol Lanjut: $label (x=${next.normalizedX.toInt()}, y=${next.normalizedY.toInt()})"
            } ?: "Tombol Lanjut: Tidak terdeteksi"
            Text(
                text = "$answerDesc\n$nextDesc",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AutomationLogCard(status: AutomationExecutionStatus) {
    val accent = when (status.phase) {
        AutomationPhase.COMPLETED -> EmeraldTertiary
        AutomationPhase.RUNNING -> CyanPrimary
        AutomationPhase.CANCELLED, AutomationPhase.ABORTED_SAFETY -> AmberWarning
        AutomationPhase.FAILED -> CoralError
        AutomationPhase.IDLE -> SlateBorder
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Log Eksekusi Otomatis",
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
            status.logs.takeLast(4).forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun OverlayErrorContent(
    error: OverlayUiState.Error,
    onRetry: () -> Unit,
    onRequestProjection: () -> Unit,
    onCopyError: (String) -> Unit
) {
    val icon = when (error.type) {
        OverlayErrorType.NO_INTERNET -> Icons.Rounded.WifiOff
        OverlayErrorType.PROJECTION_REVOKED -> Icons.Rounded.Security
        else -> Icons.Rounded.ErrorOutline
    }
    var copiedError by remember(error.message) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .clip(RoundedCornerShape(16.dp))
            .background(CoralError.copy(alpha = 0.1f))
            .border(1.dp, CoralError.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CoralError,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = error.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (error.type == OverlayErrorType.PROJECTION_REVOKED) {
                Button(
                    onClick = onRequestProjection,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanPrimary,
                        contentColor = Color(0xFF041C24)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Izinkan Tangkap Layar")
                }
            } else {
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanPrimary,
                        contentColor = Color(0xFF041C24)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Coba Lagi")
                }

                if (error.type == OverlayErrorType.AI_ERROR) {
                    OutlinedButton(
                        onClick = {
                            onCopyError(error.message)
                            copiedError = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Icon(
                            imageVector = if (copiedError) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (copiedError) "Tersalin" else "Salin Detail")
                    }
                }
            }
        }
    }
}
