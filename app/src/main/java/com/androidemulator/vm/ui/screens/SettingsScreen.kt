package com.androidemulator.vm.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.androidemulator.vm.emulation.EmulationEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    engine: EmulationEngine,
    onBack: () -> Unit
) {
    val caps = remember { engine.detectCapabilities() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configurações") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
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
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Aparência", style = MaterialTheme.typography.titleMedium)
                    Text("Tema claro / escuro / automático e cores dinâmicas (Material You) são controlados pelo sistema e pelo tema do aplicativo.")
                }
            }

            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Diagnóstico de compatibilidade", style = MaterialTheme.typography.titleMedium)
                    InfoRow("Android do dispositivo", "${caps.androidVersion}")
                    InfoRow("Núcleos de CPU", "${caps.cpuCores}")
                    InfoRow("RAM total (app)", "${caps.totalRamMb} MB")
                    InfoRow("RAM disponível (aprox.)", "${caps.availableRamMb} MB")
                    InfoRow("KVM disponível", if (caps.hasKvm) "Sim" else "Não (comum em celulares)")
                    InfoRow("Vulkan", if (caps.hasVulkan) "Provável" else "Não detectado")
                    InfoRow("Arquiteturas suportadas", caps.supportedArchs.joinToString())
                }
            }

            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mecanismo de emulação", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Este build contém a arquitetura completa da interface e do gerenciamento de VMs. " +
                        "A execução real de sistemas Android depende de um módulo nativo QEMU (ainda não incluído). " +
                        "Sem ele, as VMs não inicializam sistemas operacionais reais.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("Sobre", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Android emulator 1.0.0")
                    Text("Pacote: com.androidemulator.vm")
                    Text("Compatível com Android 11+")
                }
            }
        }
    }
}
