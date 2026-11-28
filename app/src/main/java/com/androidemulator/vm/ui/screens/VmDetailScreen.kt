package com.androidemulator.vm.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.androidemulator.vm.data.model.VmState
import com.androidemulator.vm.data.repository.VmRepository
import com.androidemulator.vm.emulation.EmulationEngine
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VmDetailScreen(
    vmId: String,
    repository: VmRepository,
    engine: EmulationEngine,
    onBack: () -> Unit
) {
    val vms by repository.vms.collectAsState()
    val vm = vms.find { it.id == vmId }
    val scope = rememberCoroutineScope()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (vm == null) {
        Box(Modifier.fillMaxSize()) {
            Text("VM não encontrada")
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(vm.name) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Excluir")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Estado e controles principais
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Controle", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (vm.state) {
                            VmState.STOPPED, VmState.ERROR -> {
                                Button(onClick = {
                                    scope.launch {
                                        repository.setState(vm.id, VmState.STARTING)
                                        val r = engine.startVm(vm)
                                        if (r.isSuccess) repository.setState(vm.id, VmState.RUNNING)
                                        else repository.setState(vm.id, VmState.ERROR, r.exceptionOrNull()?.message)
                                    }
                                }) { Text("Iniciar") }
                            }
                            VmState.RUNNING -> {
                                OutlinedButton(onClick = {
                                    scope.launch {
                                        engine.pauseVm(vm)
                                        repository.setState(vm.id, VmState.PAUSED)
                                    }
                                }) { Text("Pausar") }
                                Button(onClick = {
                                    scope.launch {
                                        engine.stopVm(vm)
                                        repository.setState(vm.id, VmState.STOPPED)
                                    }
                                }) { Text("Desligar") }
                            }
                            VmState.PAUSED -> {
                                Button(onClick = {
                                    scope.launch {
                                        engine.resumeVm(vm)
                                        repository.setState(vm.id, VmState.RUNNING)
                                    }
                                }) { Text("Continuar") }
                                OutlinedButton(onClick = {
                                    scope.launch {
                                        engine.stopVm(vm)
                                        repository.setState(vm.id, VmState.STOPPED)
                                    }
                                }) { Text("Desligar") }
                            }
                            else -> {}
                        }
                    }
                    StateChip(vm.state)
                }
            }

            // Informações
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Informações", style = MaterialTheme.typography.titleMedium)
                    InfoRow("Versão Android", vm.androidVersion)
                    InfoRow("Arquitetura", vm.architecture.name)
                    InfoRow("Núcleos virtuais", "${vm.cpuCores}")
                    InfoRow("RAM", "${vm.ramMb} MB")
                    InfoRow("Armazenamento", "${vm.storageGb} GB")
                    InfoRow("Resolução", vm.resolution)
                    InfoRow("DPI", "${vm.dpi}")
                }
            }

            // Configurações rápidas
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Configurações", style = MaterialTheme.typography.titleMedium)
                    Text("Processador, memória, GPU, tela, armazenamento e rede podem ser ajustados por VM.", style = MaterialTheme.typography.bodySmall)
                    // Em produção: sliders e dropdowns editáveis que chamam repository.updateVm
                }
            }

            // Opções avançadas
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Sistema", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = {}) { Text("Entrar no Recovery") }
                    TextButton(onClick = {}) { Text("Entrar no Bootloader / Fastboot") }
                    TextButton(onClick = {}) { Text("Reiniciar no sistema") }
                }
            }

            // Snapshots
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Snapshots", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = {}) { Text("Criar snapshot") }
                    TextButton(onClick = {}) { Text("Restaurar snapshot") }
                }
            }

            // APK
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Aplicativos", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = {}) { Text("Instalar APK na VM") }
                    TextButton(onClick = {}) { Text("Lista de apps instalados") }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Excluir VM?") },
            text = { Text("Isso removerá a máquina virtual \"${vm.name}\" e seus dados associados.") },
            confirmButton = {
                TextButton(onClick = {
                    repository.deleteVm(vm.id)
                    showDeleteConfirm = false
                    onBack()
                }) { Text("Excluir") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
