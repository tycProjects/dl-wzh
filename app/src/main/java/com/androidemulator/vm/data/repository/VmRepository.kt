package com.androidemulator.vm.data.repository

import com.androidemulator.vm.data.model.AndroidArch
import com.androidemulator.vm.data.model.VirtualMachine
import com.androidemulator.vm.data.model.VmState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Repositório simples em memória.
 * Em produção real, persistir em Room + arquivos no armazenamento privado do app.
 */
class VmRepository {

    private val _vms = MutableStateFlow<List<VirtualMachine>>(emptyList())
    val vms: StateFlow<List<VirtualMachine>> = _vms.asStateFlow()

    fun addVm(vm: VirtualMachine) {
        _vms.update { it + vm }
    }

    fun updateVm(vm: VirtualMachine) {
        _vms.update { list ->
            list.map { if (it.id == vm.id) vm else it }
        }
    }

    fun deleteVm(id: String) {
        _vms.update { list -> list.filter { it.id != id } }
    }

    fun getVm(id: String): VirtualMachine? = _vms.value.find { it.id == id }

    fun setState(id: String, state: VmState, error: String? = null) {
        _vms.update { list ->
            list.map {
                if (it.id == id) it.copy(state = state, lastError = error) else it
            }
        }
    }

    // Exemplos iniciais para demonstração da UI
    fun seedDemo() {
        if (_vms.value.isNotEmpty()) return
        addVm(
            VirtualMachine(
                name = "Pixel Experience 14",
                androidVersion = "14",
                architecture = AndroidArch.ARM64,
                cpuCores = 4,
                ramMb = 4096,
                storageGb = 16
            )
        )
        addVm(
            VirtualMachine(
                name = "LineageOS 18.1",
                androidVersion = "11",
                architecture = AndroidArch.ARM64,
                cpuCores = 2,
                ramMb = 2048,
                storageGb = 8
            )
        )
        addVm(
            VirtualMachine(
                name = "Android 7.1 Nougat",
                androidVersion = "7.1",
                architecture = AndroidArch.ARM,
                cpuCores = 2,
                ramMb = 1536,
                storageGb = 4
            )
        )
    }
}
