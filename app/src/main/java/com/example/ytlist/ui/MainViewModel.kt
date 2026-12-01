package com.example.ytlist.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ytlist.App
import com.example.ytlist.data.SavedVideo
import com.example.ytlist.data.StatsRow
import com.example.ytlist.network.VideoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface TrendsState {
    data object Loading : TrendsState
    data class Success(val items: List<VideoItem>) : TrendsState
    data class Error(val message: String) : TrendsState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as App).repository
    private val started = SharingStarted.WhileSubscribed(5_000)

    private val _trends = MutableStateFlow<TrendsState>(TrendsState.Loading)
    val trends: StateFlow<TrendsState> = _trends.asStateFlow()

    private val saved: StateFlow<List<SavedVideo>> =
        repo.savedVideos().stateIn(viewModelScope, started, emptyList())

    val savedIds: StateFlow<Set<String>> =
        saved.map { list -> list.map { it.videoId }.toSet() }
            .stateIn(viewModelScope, started, emptySet())

    val stats: StateFlow<StatsRow> =
        repo.stats().stateIn(viewModelScope, started, StatsRow(0, 0L, 0.0))

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val filteredSaved: StateFlow<List<SavedVideo>> =
        combine(saved, _query) { list, q ->
            if (q.isBlank()) {
                list
            } else {
                list.filter { v ->
                    v.title.contains(q, ignoreCase = true) ||
                        v.channelTitle.contains(q, ignoreCase = true)
                }
            }
        }.stateIn(viewModelScope, started, emptyList())

    init {
        loadTrends()
    }

    fun loadTrends() {
        viewModelScope.launch {
            _trends.value = TrendsState.Loading
            _trends.value = try {
                TrendsState.Success(repo.trending())
            } catch (e: Exception) {
                TrendsState.Error(
                    "Не удалось загрузить тренды. Проверь интернет и ключ YOUTUBE_API_KEY в local.properties."
                )
            }
        }
    }

    fun setQuery(value: String) {
        _query.value = value
    }

    fun save(item: VideoItem) {
        viewModelScope.launch { repo.save(item) }
    }

    fun removeById(videoId: String) {
        viewModelScope.launch { repo.removeById(videoId) }
    }
}
