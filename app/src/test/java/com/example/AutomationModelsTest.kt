package com.example

import com.example.model.AutoActionMode
import com.example.model.DetectedActionType
import com.example.model.NextButtonTarget
import com.example.model.ScreenTargetAction
import com.example.model.StructuredScreenPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationModelsTest {

    @Test
    fun structuredPlan_blocksAutomationWhenUncertainOrLowConfidence() {
        val confidentPlan = StructuredScreenPlan(
            answerText = "Jawaban B",
            confidence = 0.88,
            isUncertain = false,
            answerAction = ScreenTargetAction(
                actionType = DetectedActionType.TAP,
                targetLabel = "Opsi B",
                normalizedX = 500f,
                normalizedY = 420f
            ),
            nextAction = NextButtonTarget(
                found = true,
                targetLabel = "Lanjut",
                normalizedX = 820f,
                normalizedY = 910f
            )
        )
        assertTrue(confidentPlan.isSafeToAutomate())

        val uncertainPlan = confidentPlan.copy(isUncertain = true)
        assertFalse(uncertainPlan.isSafeToAutomate())

        val lowConfidencePlan = confidentPlan.copy(confidence = 0.64)
        assertFalse(lowConfidencePlan.isSafeToAutomate())
    }

    @Test
    fun screenTargetAndNextButton_validateNormalizedCoordinates() {
        val validTarget = ScreenTargetAction(
            actionType = DetectedActionType.TYPE_TEXT,
            targetLabel = "Kolom Jawaban",
            textToType = "Jakarta",
            normalizedX = 500f,
            normalizedY = 300f
        )
        assertTrue(validTarget.hasValidCoordinates())

        val invalidTarget = validTarget.copy(normalizedX = -10f)
        assertFalse(invalidTarget.hasValidCoordinates())

        val validNext = NextButtonTarget(
            found = true,
            targetLabel = "Lanjut",
            normalizedX = 900f,
            normalizedY = 950f
        )
        assertTrue(validNext.hasValidCoordinates())

        val missingNext = validNext.copy(found = false)
        assertFalse(missingNext.hasValidCoordinates())
    }

    @Test
    fun autoActionModeAndActionType_parseSafelyWithDefaults() {
        assertEquals(AutoActionMode.MANUAL, AutoActionMode.fromId(null))
        assertEquals(AutoActionMode.FILL_ONLY, AutoActionMode.fromId("fill_only"))
        assertEquals(AutoActionMode.AUTO_ANSWER_AND_NEXT, AutoActionMode.fromId("auto_next"))

        assertEquals(DetectedActionType.TAP, DetectedActionType.fromString("tap"))
        assertEquals(DetectedActionType.TYPE_TEXT, DetectedActionType.fromString("TYPE_TEXT"))
        assertEquals(DetectedActionType.NONE, DetectedActionType.fromString("unknown"))
    }

    @Test
    fun optionLetter_extractsOnlySingleChoiceLetterAndMatchesBadgesCorrectly() {
        assertEquals("B", ScreenTargetAction.extractOptionLetter("b"))
        assertEquals("C", ScreenTargetAction.extractOptionLetter("Pilihan C"))
        assertEquals("D", ScreenTargetAction.extractOptionLetter("(D)"))
        assertEquals("A", ScreenTargetAction.extractOptionLetter("A."))
        assertEquals(null, ScreenTargetAction.extractOptionLetter("Jakarta adalah ibukota"))

        val action = ScreenTargetAction(
            actionType = DetectedActionType.TAP,
            targetLabel = "Pilihan E",
            optionLetter = "e",
            normalizedX = 110f,
            normalizedY = 640f
        )
        assertEquals("E", action.normalizedOptionLetter())

        assertTrue(com.example.automation.ScreenAutomationService.matchesExactOptionBadgeText("B", "B"))
        assertTrue(com.example.automation.ScreenAutomationService.matchesExactOptionBadgeText("(B)", "B"))
        assertFalse(com.example.automation.ScreenAutomationService.matchesExactOptionBadgeText("B. Jawaban panjang", "B"))

        assertTrue(com.example.automation.ScreenAutomationService.startsWithOptionPrefix("B. Jawaban panjang", "B"))
        assertFalse(com.example.automation.ScreenAutomationService.startsWithOptionPrefix("A. Jawaban lain", "B"))
    }
}
