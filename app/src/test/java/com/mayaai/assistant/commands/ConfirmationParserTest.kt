package com.mayaai.assistant.commands

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConfirmationParserTest {
    @Test fun yesNoUnknown() {
        assertEquals(ConfirmationParser.Decision.YES, ConfirmationParser.parse("Haan"))
        assertEquals(ConfirmationParser.Decision.NO, ConfirmationParser.parse("nahi"))
        assertEquals(ConfirmationParser.Decision.UNKNOWN, ConfirmationParser.parse("shayad"))
    }

    @Test fun noWinsOverYes() {
        assertEquals(ConfirmationParser.Decision.NO, ConfirmationParser.parse("haan nahi nahi"))
    }

    @Test fun banglaAndHindi() {
        assertEquals(ConfirmationParser.Decision.YES, ConfirmationParser.parse("হ্যাঁ"))
        assertEquals(ConfirmationParser.Decision.NO, ConfirmationParser.parse("नहीं"))
    }

    @Test fun choosesByNumberOrName() {
        val labels = listOf("Rahul Sharma", "Rahul Das")
        assertEquals(1, ChoiceParser.parse("dusra", labels))
        assertEquals(0, ChoiceParser.parse("sharma wala", labels))
        assertNull(ChoiceParser.parse("rahul", labels))
    }
}
