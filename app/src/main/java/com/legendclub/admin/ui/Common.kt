package com.legendclub.admin.ui

import androidx.compose.runtime.*
import kotlinx.coroutines.delay

/** Loads data from the server; optional polling keeps open screens fresh (no WebSocket on shared hosting). */
class Loader<T>(val state: State<UiState<T>>, val reload: () -> Unit)
sealed interface UiState<out T> { data object Loading : UiState<Nothing>; data class Err(val msg: String) : UiState<Nothing>; data class Ok<T>(val data: T) : UiState<T> }

@Composable
fun <T> rememberLoader(key: Any? = null, pollMs: Long = 0, fetch: suspend () -> Result<T>): Loader<T> {
    val st = remember(key) { mutableStateOf<UiState<T>>(UiState.Loading) }
    var tick by remember(key) { mutableIntStateOf(0) }
    LaunchedEffect(key, tick) {
        if (st.value !is UiState.Ok) st.value = UiState.Loading
        while (true) {
            fetch().onSuccess { st.value = UiState.Ok(it) }.onFailure { if (st.value !is UiState.Ok) st.value = UiState.Err(it.message ?: "Error") }
            if (pollMs <= 0) break
            delay(pollMs)
        }
    }
    return remember(key) { Loader(st) { tick++ } }
}

@Composable
fun <T> Loader<T>.Show(content: @Composable (T) -> Unit) {
    when (val s = state.value) {
        UiState.Loading -> Loading()
        is UiState.Err -> ErrorBox(s.msg, reload)
        is UiState.Ok -> content(s.data)
    }
}
