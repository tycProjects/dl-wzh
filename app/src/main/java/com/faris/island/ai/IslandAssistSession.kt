package com.faris.island.ai

import android.content.Context
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import com.faris.island.core.IslandBus
import com.faris.island.service.IslandAccessibilityService

/**
 * Sesi asisten tanpa UI suara dan tanpa Activity penuh.
 * Tombol power memanggil panel teks lewat event overlay, lalu sesi langsung ditutup.
 */
class IslandAssistSession(context: Context) : VoiceInteractionSession(context) {
    override fun onShow(args: Bundle?, showFlags: Int) {
        try {
            val app = context.applicationContext
            com.faris.island.core.ScreenState.refresh(app)
            IslandBus.requestAiSummon()
            IslandAccessibilityService.refreshOverlay()
        } catch (_: Throwable) {
        }
        hide()
    }
}
