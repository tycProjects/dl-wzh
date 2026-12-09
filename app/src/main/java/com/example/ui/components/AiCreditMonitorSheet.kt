package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiCreditMath
import com.example.ai.AiCreditUiState
import com.example.ai.AiQuotaPlanMode
import com.example.ui.theme.LocalForgeGlassTokens
import com.example.ui.theme.MonoFontFamily

/**
 * Compact top-bar pill showing real-time AI credit consumption or Unlimited status.
 */
@Composable
fun RealTimeCreditPill(
    state: AiCreditUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalForgeGlassTokens.current
    val accent = when {
        state.isRateLimited -> MaterialTheme.colorScheme.error
        state.isStreamingNow -> MaterialTheme.colorScheme.primary
        state.isOverCustomLimit -> MaterialTheme.colorScheme.tertiary
        else -> Color(0xFF38BDF8)
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tokens.glassFillElevated,
        border = BorderStroke(
            0.75.dp,
            if (state.isStreamingNow) accent.copy(alpha = 0.7f) else tokens.borderTop.copy(alpha = 0.42f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .testTag("credit_meter_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Icon(
                imageVector = if (state.planMode == AiQuotaPlanMode.UNLIMITED) Icons.Default.AllInclusive else Icons.Default.Bolt,
                contentDescription = stringResource(R.string.cd_ai_credit_meter),
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = state.topPillLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact inline credit strip shown right above AI prompt controls in both Build & Code tabs.
 */
@Composable
fun RealTimeCreditStrip(
    state: AiCreditUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalForgeGlassTokens.current
    val statusColor = when {
        state.isRateLimited -> MaterialTheme.colorScheme.error
        state.isStreamingNow -> MaterialTheme.colorScheme.primary
        state.isOverCustomLimit -> MaterialTheme.colorScheme.tertiary
        else -> Color(0xFF3EF2C8)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = tokens.glassFill,
        border = BorderStroke(
            0.75.dp,
            if (state.isStreamingNow) statusColor.copy(alpha = 0.65f) else tokens.borderTop.copy(alpha = 0.38f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .testTag("inline_credit_strip")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = when {
                            state.isStreamingNow -> "Live AI • +${AiCreditMath.formatCredits(state.liveRequestCredits)} Cr (${state.liveTotalTokens} tok)"
                            state.planMode == AiQuotaPlanMode.UNLIMITED ->
                                "∞ Unlimited • Terpakai ${AiCreditMath.formatCredits(state.todayCreditsUsed)} Cr hari ini"
                            else ->
                                "Sisa ${AiCreditMath.formatCredits(state.remainingTodayCredits ?: 0.0)} / ${state.dailyCreditLimit.toInt()} Cr"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (state.isRateLimited) "Limit 429"
                        else if (state.planMode == AiQuotaPlanMode.UNLIMITED) "∞ Bebas"
                        else "${AiCreditMath.formatTokens(state.todayTokens)} tok",
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            if (state.planMode == AiQuotaPlanMode.DAILY_CAP) {
                val frac = state.remainingFraction ?: 1f
                LinearProgressIndicator(
                    progress = { frac },
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiCreditMonitorSheet(
    state: AiCreditUiState,
    onSelectPlan: (AiQuotaPlanMode, Double) -> Unit,
    onResetToday: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tokens = LocalForgeGlassTokens.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.title_ai_credit_monitor),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Pemakaian token Gemini aktual (1 Kredit = 1.000 token)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            // Live API & Streaming Telemetry Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = tokens.glassFillElevated,
                border = BorderStroke(0.75.dp, tokens.borderTop.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (state.isRateLimited) Icons.Default.WarningAmber else Icons.Default.Speed,
                                contentDescription = null,
                                tint = if (state.isRateLimited) MaterialTheme.colorScheme.error else Color(0xFF3EF2C8),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when {
                                    state.isStreamingNow -> "Sedang Streaming (${state.liveModel.ifBlank { "Gemini" }})"
                                    state.isRateLimited -> "Server Limit 429 Terdeteksi"
                                    else -> "Telemetri Permintaan Terakhir"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = (if (state.isRateLimited) MaterialTheme.colorScheme.error else Color(0xFF3EF2C8)).copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (state.isRateLimited) "429 Limit" else if (state.isStreamingNow) "LIVE" else "Aktif",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.isRateLimited) MaterialTheme.colorScheme.error else Color(0xFF3EF2C8),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryTokenBox(
                            label = "Input",
                            value = AiCreditMath.formatTokens(state.livePromptTokens.toLong()),
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryTokenBox(
                            label = "Output",
                            value = AiCreditMath.formatTokens(state.liveOutputTokens.toLong()),
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryTokenBox(
                            label = "Think",
                            value = AiCreditMath.formatTokens(state.liveThoughtsTokens.toLong()),
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryTokenBox(
                            label = "Kredit",
                            value = AiCreditMath.formatCredits(state.liveRequestCredits),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (state.isRateLimited && !state.lastQuotaErrorNote.isNullOrBlank()) {
                        Text(
                            text = state.lastQuotaErrorNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Cumulative Usage Cards: Session / Today / All Time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CreditPeriodCard(
                    title = "Sesi Ini",
                    credits = AiCreditMath.formatCredits(state.sessionCreditsUsed),
                    subLabel = "${AiCreditMath.formatTokens(state.sessionTokens)} tok • ${state.sessionRequests}x",
                    modifier = Modifier.weight(1f)
                )
                CreditPeriodCard(
                    title = "Hari Ini",
                    credits = AiCreditMath.formatCredits(state.todayCreditsUsed),
                    subLabel = "${AiCreditMath.formatTokens(state.todayTokens)} tok • ${state.todayRequests}x",
                    modifier = Modifier.weight(1f)
                )
                CreditPeriodCard(
                    title = "Total",
                    credits = AiCreditMath.formatCredits(state.allTimeCreditsUsed),
                    subLabel = "${AiCreditMath.formatTokens(state.allTimeTokens)} tok • ${state.allTimeRequests}x",
                    modifier = Modifier.weight(1f)
                )
            }

            // Mode Kuota: Unlimited vs Batas Harian Kustom
            Text(
                text = "Mode Kuota & Status Unlimited",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            AiQuotaPlanMode.entries.forEach { mode ->
                val selected = state.planMode == mode
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else tokens.glassFill,
                    border = BorderStroke(
                        width = if (selected) 1.25.dp else 0.75.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else tokens.borderTop.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectPlan(mode, state.dailyCreditLimit) }
                        .testTag("quota_mode_${mode.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (mode == AiQuotaPlanMode.UNLIMITED) Icons.Default.AllInclusive else Icons.Default.Bolt,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = mode.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Aktif",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (state.planMode == AiQuotaPlanMode.DAILY_CAP) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Target Batas Harian",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Sisa ${AiCreditMath.formatCredits(state.remainingTodayCredits ?: 0.0)} / ${state.dailyCreditLimit.toInt()} Cr",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { state.remainingFraction ?: 1f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(50.0, 200.0, 500.0, 1000.0).forEach { cap ->
                            FilterChip(
                                selected = state.dailyCreditLimit.toInt() == cap.toInt(),
                                onClick = { onSelectPlan(AiQuotaPlanMode.DAILY_CAP, cap) },
                                label = { Text("${cap.toInt()} Cr") }
                            )
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Status: Unlimited aktif. Aplikasi tidak memotong atau membatasi permintaan Anda—semua angka di atas adalah catatan real-time dari server Gemini.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedButton(
                onClick = onResetToday,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("reset_today_credits_button")
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Reset Penghitung Hari Ini")
            }
        }
    }
}

@Composable
private fun TelemetryTokenBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CreditPeriodCard(
    title: String,
    credits: String,
    subLabel: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalForgeGlassTokens.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tokens.glassFill,
        border = BorderStroke(0.75.dp, tokens.borderTop.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$credits Cr",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
