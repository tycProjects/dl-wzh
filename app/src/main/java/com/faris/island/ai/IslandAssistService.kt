package com.faris.island.ai

import android.service.voice.VoiceInteractionService

/**
 * Registrasi asisten perangkat (Pengaturan > Asisten digital). Tidak merekam suara
 * dan tidak menahan proses: tombol power hanya membuka panel teks lewat sesi.
 */
class IslandAssistService : VoiceInteractionService()
