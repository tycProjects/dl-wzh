package com.example.ytlist.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrendsScreen(vm: MainViewModel = viewModel()) {
    val trends by vm.trends.collectAsStateWithLifecycle()
    val savedIds by vm.savedIds.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Тренды") },
                actions = {
                    IconButton(onClick = { vm.loadTrends() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Обновить")
                    }
                },
            )
        },
    ) { padding ->
        when (val state = trends) {
            is TrendsState.Loading -> Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            is TrendsState.Error -> EmptyState(
                text = state.message,
                modifier = Modifier.padding(padding),
                action = {
                    TextButton(onClick = { vm.loadTrends() }) {
                        Text("Повторить")
                    }
                },
            )

            is TrendsState.Success -> LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.items, key = { it.id }) { item ->
                    val views = item.statistics?.viewCount?.toLongOrNull() ?: 0L
                    val likes = item.statistics?.likeCount?.toLongOrNull() ?: 0L
                    val isSaved = item.id in savedIds
                    VideoCard(
                        title = item.snippet.title,
                        channel = item.snippet.channelTitle,
                        thumbnailUrl = item.snippet.thumbnails?.medium?.url.orEmpty(),
                        meta = "${formatCount(views)} просмотров · ${formatCount(likes)} лайков",
                        saved = isSaved,
                        onOpen = { openVideo(context, item.id) },
                        onToggleSave = {
                            if (isSaved) vm.removeById(item.id) else vm.save(item)
                        },
                    )
                }
            }
        }
    }
}
