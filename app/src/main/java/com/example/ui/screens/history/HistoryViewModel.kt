package com.example.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.JarvisSessionStore
import com.example.domain.model.CommandHistoryEvent
import com.example.domain.model.EventCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HistoryUiState(
    val selectedCategory: EventCategory? = null,
    val events: List<CommandHistoryEvent> = emptyList(),
    val totalCount: Int = 0,
)

class HistoryViewModel(
    private val sessionStore: JarvisSessionStore,
) : ViewModel() {

    private val selectedCategory = MutableStateFlow<EventCategory?>(null)

    val uiState: StateFlow<HistoryUiState> = combine(
        selectedCategory,
        sessionStore.historyEvents,
    ) { category, allEvents ->
        val filtered = if (category == null) {
            allEvents
        } else {
            allEvents.filter { it.category == category }
        }
        HistoryUiState(
            selectedCategory = category,
            events = filtered,
            totalCount = allEvents.size,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HistoryUiState(
            events = sessionStore.historyEvents.value,
            totalCount = sessionStore.historyEvents.value.size,
        ),
    )

    fun selectCategory(category: EventCategory?) {
        selectedCategory.value = category
    }

    fun clearHistory() {
        sessionStore.clearHistory()
    }
}
