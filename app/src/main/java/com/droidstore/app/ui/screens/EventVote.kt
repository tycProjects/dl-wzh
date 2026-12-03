package com.droidstore.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.droidstore.app.data.Api
import com.droidstore.app.ui.components.AnimatedFilledTonalButton
import com.droidstore.app.ui.components.AnimatedOutlinedButton
import com.droidstore.app.ui.components.ErrorText
import com.droidstore.app.ui.motion.MotionSprings
import com.droidstore.app.ui.tr
import kotlinx.coroutines.launch

/** Голосование: варианты с процентами, свой выбор подсвечен, голос можно сменить. */
@Composable
fun VoteBlock(eventId: Long, options: List<String>) {
    val scope = rememberCoroutineScope()
    var counts by remember(eventId) { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var mine by remember(eventId) { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        counts = runCatching { Api.voteCounts(eventId) }.getOrDefault(emptyMap())
        mine = runCatching { Api.myVote(eventId) }.getOrNull()
    }
    LaunchedEffect(eventId) { reload() }

    val total = counts.values.sum()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label ->
            val share = if (total == 0) 0f else (counts[i] ?: 0).toFloat() / total
            val animated by animateFloatAsState(share, MotionSprings.soft(), label = "voteShare$i")
            val percent = (animated * 100).toInt()
            val text = "$label · $percent%"
            if (mine == i) {
                AnimatedFilledTonalButton(onClick = {}, modifier = Modifier.fillMaxWidth()) { Text(text) }
            } else {
                AnimatedOutlinedButton(
                    onClick = {
                        scope.launch {
                            try {
                                Api.castVote(eventId, i)
                                error = null
                                reload()
                            } catch (e: Exception) {
                                error = tr("Не удалось проголосовать. Проверьте интернет.")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(text) }
            }
        }
        Text(
            "${tr("Голосов")}: $total",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ErrorText(error)
    }
}
