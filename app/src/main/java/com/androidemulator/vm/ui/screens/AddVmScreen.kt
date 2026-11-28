package com.androidemulator.vm.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.androidemulator.vm.data.model.AndroidArch
import com.androidemulator.vm.data.model.VirtualMachine
import com.androidemulator.vm.data.repository.VmRepository
import com.androidemulator.vm.emulation.EmulationEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddVmScreen(
    repository: VmRepository,
    engine: EmulationEngine,
    onBack: () -> Unit
) {
    var showManualDialog by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("14") }

    val options = listOf(
        ImportOption("Importar firmware", Icons.Default.Memory, "Firmware de fabricante"),
        ImportOption("Importar Stock ROM", Icons.Default.PhoneAndroid, "ROM oficial do fabricante"),
        ImportOption("Importar Custom ROM", Icons.Default.Build, "LineageOS, Pixel Experience, etc."),
        ImportOption("Importar imagem de sistema", Icons.Default.SdStorage, "system.img / vendor.img"),
        ImportOption("Importar imagem de boot", Icons.Default.SettingsSuggest, "boot.img / recovery.img"),
        ImportOption("Criar máquina virtual manualmente", Icons.Default.AddCircle, "Configurar do zero"),
        ImportOption("Procurar arquivos no armazenamento", Icons.Default.FolderOpen, "Selecionar qualquer arquivo")
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Adicionar máquina virtual") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    "Escolha como deseja criar a nova VM. O aplicativo validará o formato, arquitetura e requisitos antes de preparar a máquina.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            items(options) { option ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (option.title.contains("manualmente")) {
                                showManualDialog = true
                            } else {
                                // Em produção: abrir ActivityResultContracts.GetContent / OpenDocument
                                // e chamar engine.validateImage(...)
                                val demo = VirtualMachine(
                                    name = option.title.replace("Importar ", "").take(20),
                                    androidVersion = "?",
                                    architecture = AndroidArch.ARM64
                                )
                                repository.addVm(demo)
                                onBack()
                            }
                        }
                ) {
                    ListItem(
                        headlineContent = { Text(option.title) },
                        supportingContent = { Text(option.subtitle) },
                        leadingContent = {
                            Icon(option.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    )
                }
            }
        }
    }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text("Criar VM manualmente") },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nome da VM") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = version,
                        onValueChange = { version = it },
                        label = { Text("Versão Android (ex: 14)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        repository.addVm(
                            VirtualMachine(
                                name = name,
                                androidVersion = version,
                                architecture = AndroidArch.ARM64
                            )
                        )
                        showManualDialog = false
                        onBack()
                    }
                }) { Text("Criar") }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

private data class ImportOption(
    val title: String,
    val icon: ImageVector,
    val subtitle: String
)
