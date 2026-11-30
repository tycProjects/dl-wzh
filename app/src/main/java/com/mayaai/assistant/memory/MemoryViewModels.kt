package com.mayaai.assistant.memory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mayaai.assistant.database.ConversationEntity
import com.mayaai.assistant.database.MemoryFactEntity
import com.mayaai.assistant.database.MessageEntity
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.settings.AppSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Conversation History screen: list, search, open, delete, clear. */
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val memory: MemoryRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _selectedId = MutableStateFlow<Long?>(null)
    val selectedId: StateFlow<Long?> = _selectedId.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val conversations: StateFlow<List<ConversationEntity>> = _query
        .flatMapLatest { q -> if (q.isBlank()) memory.observeConversations() else memory.search(q.trim()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<MessageEntity>> = _selectedId
        .flatMapLatest { id -> if (id == null) emptyFlow() else memory.observeMessages(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(q: String) { _query.value = q }
    fun open(id: Long?) { _selectedId.value = id }

    fun delete(id: Long) {
        if (_selectedId.value == id) _selectedId.value = null
        run { memory.deleteConversation(id) }
    }

    fun clearAll() {
        _selectedId.value = null
        run { memory.clearHistory() }
    }

    fun dismissError() { _error.value = null }

    private fun run(block: suspend () -> MayaError?) {
        viewModelScope.launch { _error.value = block()?.uiMessage }
    }
}

/** Memory Management screen: history on/off, long-term facts. */
@HiltViewModel
class MemoryViewModel @Inject constructor(
    private val memory: MemoryRepository,
    private val settings: AppSettings,
) : ViewModel() {

    val facts: StateFlow<List<MemoryFactEntity>> = memory.observeFacts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val memoryEnabled: StateFlow<Boolean> = settings.flow.map { it.memoryEnabled }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settings.value.memoryEnabled)

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun setEnabled(enabled: Boolean) = settings.setMemoryEnabled(enabled)

    fun add(text: String) = run { memory.addFact(text) }
    fun delete(id: Long) = run { memory.deleteFact(id) }
    fun clearFacts() = run { memory.clearFacts() }
    fun clearHistory() = run { memory.clearHistory() }
    fun dismissError() { _error.value = null }

    private fun run(block: suspend () -> MayaError?) {
        viewModelScope.launch { _error.value = block()?.uiMessage }
    }
}
