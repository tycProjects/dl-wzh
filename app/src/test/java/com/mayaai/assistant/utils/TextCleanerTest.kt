package com.mayaai.assistant.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextCleanerTest {
    @Test fun stripsMarkdown() = assertEquals("Hello world link", TextCleaner.forSpeech("**Hello** _world_ [link](http://x.y)"))
    @Test fun capsLength() = assertTrue(TextCleaner.forSpeech("a".repeat(5000), 100).length == 100)
}
