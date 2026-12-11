package com.example.automation

import com.example.model.AutoActionMode
import com.example.model.AutomationExecutionStatus
import com.example.model.AutomationPhase
import com.example.model.DetectedActionType
import com.example.model.StructuredScreenPlan
import com.example.overlay.OverlayStateHolder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

class ScreenAutomationCoordinator {

    suspend fun executePlan(
        plan: StructuredScreenPlan,
        autoMode: AutoActionMode,
        delayMs: Long,
        expectedPackage: String?,
        screenWidth: Int,
        screenHeight: Int,
        onBeforeGestureOverlayHide: suspend () -> Unit
    ): AutomationExecutionStatus {
        val logs = mutableListOf<String>()

        fun emit(phase: AutomationPhase, step: String): AutomationExecutionStatus {
            if (step.isNotBlank() && logs.lastOrNull() != step) {
                logs.add(step)
            }
            val status = AutomationExecutionStatus(
                phase = phase,
                currentStepMessage = step,
                logs = logs.toList()
            )
            OverlayStateHolder.setAutomationStatus(status)
            return status
        }

        val service = ScreenAutomationService.instance
        if (service == null) {
            return emit(
                AutomationPhase.FAILED,
                "Izin Accessibility Service belum aktif. Aktifkan di Pengaturan Aksesibilitas untuk menjalankan aksi otomatis."
            )
        }

        if (!plan.isSafeToAutomate()) {
            val pct = (plan.confidence * 100).toInt()
            return emit(
                AutomationPhase.ABORTED_SAFETY,
                "Dihentikan aman: AI ragu pada target layar (keyakinan $pct%). Periksa jawaban secara manual."
            )
        }

        val answerAction = plan.answerAction
        if (answerAction == null || answerAction.actionType == DetectedActionType.NONE) {
            return emit(
                AutomationPhase.ABORTED_SAFETY,
                "Dihentikan aman: Tidak ditemukan opsi atau kolom jawaban yang bisa dipilih otomatis."
            )
        }

        if (!answerAction.hasValidCoordinates()) {
            return emit(
                AutomationPhase.ABORTED_SAFETY,
                "Dihentikan aman: Koordinat elemen jawaban tidak valid."
            )
        }

        if (!isExpectedWindowActive(service, expectedPackage)) {
            return emit(
                AutomationPhase.ABORTED_SAFETY,
                "Dihentikan aman: Halaman/aplikasi aktif telah berpindah sebelum aksi dimulai."
            )
        }

        return try {
            onBeforeGestureOverlayHide()

            val optionLetter = answerAction.normalizedOptionLetter()
            val targetDesc = when {
                optionLetter != null -> "Pilihan $optionLetter"
                answerAction.targetLabel.isNotBlank() -> answerAction.targetLabel
                answerAction.actionType == DetectedActionType.TYPE_TEXT -> "kolom jawaban"
                else -> "opsi jawaban"
            }
            val actionVerb = if (answerAction.actionType == DetectedActionType.TYPE_TEXT) {
                "Mengisi \"$targetDesc\"..."
            } else {
                "Memilih tombol $targetDesc..."
            }
            emit(AutomationPhase.RUNNING, actionVerb)

            val step1Result = service.performTargetAction(
                target = answerAction,
                screenWidth = screenWidth,
                screenHeight = screenHeight
            )
            if (!step1Result.success) {
                return emit(
                    AutomationPhase.FAILED,
                    step1Result.message
                )
            }
            emit(AutomationPhase.RUNNING, step1Result.message)

            if (autoMode == AutoActionMode.FILL_ONLY) {
                return emit(
                    AutomationPhase.COMPLETED,
                    "Selesai: Jawaban telah diisi/dipilih (mode Hanya Isi Jawaban)."
                )
            }

            // AUTO_ANSWER_AND_NEXT: validate Next button before waiting & tapping
            val nextTarget = plan.nextAction
            if (nextTarget == null || !nextTarget.found || !nextTarget.hasValidCoordinates()) {
                return emit(
                    AutomationPhase.ABORTED_SAFETY,
                    "Jawaban dipilih, namun tombol 'Lanjut' tidak ditemukan. Tidak menekan lanjut secara membabi buta."
                )
            }

            val delaySeconds = String.format(java.util.Locale.US, "%.1f", delayMs / 1000f)
            emit(AutomationPhase.RUNNING, "Menunggu ${delaySeconds} dtk sebelum menekan '${nextTarget.targetLabel.ifBlank { "Lanjut" }}'...")

            // Cooperative chunked delay so Kill Switch cancels immediately
            var remaining = delayMs
            while (remaining > 0L) {
                val chunk = minOf(100L, remaining)
                delay(chunk)
                remaining -= chunk
            }

            if (!isExpectedWindowActive(service, expectedPackage)) {
                return emit(
                    AutomationPhase.ABORTED_SAFETY,
                    "Dihentikan aman: Halaman/aplikasi berubah selama jeda waktu. Tombol Lanjut dibatalkan."
                )
            }

            val nextLabel = nextTarget.targetLabel.ifBlank { "Lanjut" }
            emit(AutomationPhase.RUNNING, "Menekan \"$nextLabel\"...")

            val step2Result = service.performNextAction(
                nextTarget = nextTarget,
                screenWidth = screenWidth,
                screenHeight = screenHeight
            )
            if (!step2Result.success) {
                return emit(AutomationPhase.FAILED, step2Result.message)
            }

            emit(
                AutomationPhase.COMPLETED,
                "Selesai: Jawaban dipilih & tombol \"$nextLabel\" ditekan."
            )
        } catch (e: CancellationException) {
            emit(
                AutomationPhase.CANCELLED,
                "Aksi otomatis dibatalkan melalui Kill Switch."
            )
            throw e
        }
    }

    private fun isExpectedWindowActive(
        service: ScreenAutomationService,
        expectedPackage: String?
    ): Boolean {
        if (expectedPackage.isNullOrBlank()) return true
        val currentPackage = service.getActivePackageName() ?: return true
        return currentPackage == expectedPackage
    }
}
