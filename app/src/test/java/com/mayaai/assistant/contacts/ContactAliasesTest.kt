package com.mayaai.assistant.contacts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactAliasesTest {
    @Test fun spokenNameComesFirst() = assertEquals("Mummy", ContactAliases.variants("Mummy").first())

    @Test fun mummyIncludesMom() = assertTrue(ContactAliases.variants("Mummy").contains("mom"))

    @Test fun plainNameHasNoAliases() = assertEquals(listOf("Rahul"), ContactAliases.variants("Rahul"))
}
