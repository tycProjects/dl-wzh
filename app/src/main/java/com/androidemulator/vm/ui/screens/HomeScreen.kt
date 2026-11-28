package com.androidemulator.vm.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.androidemulator.vm.data.model.VirtualMachine
import com.androidemulator.vm.data.model.VmState
import com.androidemulator.vm.data.repository.VmRepository
import com.androidemulator.vm.emulation.EmulationEngine
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: VmRepository,
    engine: EmulationEngine,
    onAddVm: () -> Unit,
    onVmClick: (String) -> Unit,
    onSettings: () -> Unit
) {
    val vms by repository.vms.collectAsState()
    val scope = rememberCoroutineScope()
    var snackbarMessage by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Android emulator", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Configurações")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddVm) {
                Icon(Icons.Default.Add, contentDescription = "Adicionar VM")
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (vms.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.PhoneAndroid,
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text("Nenhuma máquina virtual", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Toque no + para importar uma ROM ou criar uma VM",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(vms, key = { it.id }) { vm ->
                        VmCard(
                            vm = vm,
                            onClick = { onVmClick(vm.id) },
                            onStart = {
                                scope.launch {
                                    repository.setState(vm.id, VmState.STARTING)
                                    val result = engine.startVm(vm)
                                    if (result.isSuccess) {
                                        repository.setState(vm.id, VmState.RUNNING)
                                        snackbarMessage = "VM iniciada (UI demo – backend QEMU ausente)"
                                    } else {
                                        repository.setState(vm.id, VmState.ERROR, result.exceptionOrNull()?.message)
                                        snackbarMessage = result.exceptionOrNull()?.message
                                    }
                                }
                            },
                            onStop = {
                                scope.launch {
                                    engine.stopVm(vm)
                                    repository.setState(vm.id, VmState.STOPPED)
                                }
                            }
                        )
                    }
                }
            }

            snackbarMessage?.let { msg ->
                Snackbar(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    action = {
                        TextButton(onClick = { snackbarMessage = null }) {
                            Text("OK")
                        }
                    }
                ) { Text(msg) }
            }
        }
    }
}

@Composable
fun VmCard(
    vm: VirtualMachine,
    onClick: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(vm.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Android ${vm.androidVersion} • ${vm.architecture}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StateChip(vm.state)
            }

            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (vm.state) {
                    VmState.STOPPED, VmState.ERROR -> {
                        FilledTonalButton(onClick = onStart) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Iniciar")
                        }
                    }
                    VmState.RUNNING, VmState.PAUSED -> {
                        OutlinedButton(onClick = onStop) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Desligar")
                        }
                    }
                    VmState.STARTING -> {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
            }

            vm.lastError?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun StateChip(state: VmState) {
    val (label, color) = when (state) {
        VmState.RUNNING -> "Ligada" to MaterialTheme.colorScheme.primary
        VmState.STOPPED -> "Desligada" to MaterialTheme.colorScheme.outline
        VmState.PAUSED -> "Suspensa" to MaterialTheme.colorScheme.tertiary
        VmState.STARTING -> "Iniciando…" to MaterialTheme.colorScheme.secondary
        VmState.ERROR -> "Erro" to MaterialTheme.colorScheme.error
    }
    AssistChip(
        onClick = {},
        label = { Text(label) },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = color.copy(alpha = 0.15f),
            labelColor = color
        )
    )
}
