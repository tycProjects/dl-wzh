package com.nexplay.launcher.ui

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexplay.launcher.MainVM
import com.nexplay.launcher.data.Prefs
import com.nexplay.launcher.data.Site
import com.nexplay.launcher.normalizeUrl
import com.nexplay.launcher.tr
import java.util.UUID

@Composable
fun SitesManager(vm: MainVM, p: Prefs) {
    val l = p.lang
    var editing by remember { mutableStateOf<Site?>(null) }
    var adding by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr(l, "Sitios guardados", "Saved sites"), Modifier.weight(1f), color = Color.White,
                style = MaterialTheme.typography.titleMedium)
            Button({ adding = true }) {
                Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text(tr(l, "Agregar", "Add"))
            }
        }
        if (p.sites.isEmpty()) {
            Text(tr(l, "No hay sitios guardados.", "No saved sites."), Modifier.padding(top = 16.dp), color = Color(0xCCFFFFFF))
        }
        LazyColumn(Modifier.weight(1f)) {
            items(p.sites, key = { it.id }) { s ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Sin permiso de Internet no se descargan favicons: se muestra la inicial del sitio.
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(s.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(s.url, color = Color(0xAAFFFFFF), style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton({ editing = s }) { Icon(Icons.Default.Edit, tr(l, "Editar", "Edit"), tint = Color.White) }
                    IconButton({ vm.deleteSite(s.id) }) { Icon(Icons.Default.Delete, tr(l, "Eliminar", "Delete"), tint = Color.White) }
                }
            }
        }
    }
    if (adding) SiteDialog(null, l, { adding = false }) { n, u -> vm.saveSite(Site(UUID.randomUUID().toString(), n, u)); adding = false }
    editing?.let { s -> SiteDialog(s, l, { editing = null }) { n, u -> vm.saveSite(s.copy(name = n, url = u)); editing = null } }
}

@Composable
private fun SiteDialog(initial: Site?, l: String, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var url by remember { mutableStateOf(initial?.url ?: "") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) tr(l, "Nuevo sitio", "New site") else tr(l, "Editar sitio", "Edit site")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(tr(l, "Nombre", "Name")) }, singleLine = true)
                OutlinedTextField(url, { url = it; error = false }, label = { Text(tr(l, "Dirección web", "Web address")) },
                    singleLine = true, isError = error,
                    supportingText = { if (error) Text(tr(l, "Dirección no válida", "Invalid address")) })
            }
        },
        confirmButton = {
            TextButton({
                val n = normalizeUrl(url)
                if (n == null) error = true
                else onSave(name.trim().ifEmpty { Uri.parse(n).host ?: n }, n)
            }) { Text(tr(l, "Guardar", "Save")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr(l, "Cancelar", "Cancel")) } },
    )
}
