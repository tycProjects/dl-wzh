package com.cxmt.manager

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

enum class SortMode(val label: String) { NAME("Nome"), SIZE("Tamanho"), DATE("Data") }

class PanelState(start: File) {
    var dir by mutableStateOf(start)
    var items by mutableStateOf<List<File>>(emptyList())
    var selected by mutableStateOf<Set<File>>(emptySet())
    var query by mutableStateOf("")
    var sort by mutableStateOf(SortMode.NAME)
    var showHidden by mutableStateOf(false)

    init { refresh() }

    fun refresh() {
        val list = dir.listFiles()?.toList() ?: emptyList()
        val cmp: Comparator<File> = when (sort) {
            SortMode.NAME -> compareBy { it.name.lowercase() }
            SortMode.SIZE -> compareByDescending { if (it.isFile) it.length() else -1L }
            SortMode.DATE -> compareByDescending { it.lastModified() }
        }
        items = list
            .filter { showHidden || !it.name.startsWith(".") }
            .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
            .sortedWith(compareByDescending<File> { it.isDirectory }.then(cmp))
        selected = selected.filter { it.exists() }.toSet()
    }

    fun open(d: File) {
        dir = d
        selected = emptySet()
        query = ""
        refresh()
    }

    fun up(): Boolean {
        val p = dir.parentFile ?: return false
        if (!p.canRead()) return false
        open(p)
        return true
    }

    fun toggle(f: File) {
        selected = if (f in selected) selected - f else selected + f
    }
}
