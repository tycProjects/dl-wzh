package com.xyya.mouse

import android.view.InputDevice

data class InputDeviceInfo(val id: Int, val name: String, val descriptor: String, val sources: Int)

object InputDeviceScanner {
    fun scan(): List<InputDeviceInfo> =
        InputDevice.getDeviceIds().toList().mapNotNull { id ->
            InputDevice.getDevice(id)?.let {
                InputDeviceInfo(it.id, it.name, it.descriptor, it.sources)
            }
        }
}
