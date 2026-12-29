package com.example.crackmyspeechup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanguageListTest {
    @Test fun addsTrimmedName() =
        assertEquals(listOf("English", "German"), addLanguage(listOf("English"), " German "))

    @Test fun rejectsDuplicateIgnoringCase() = assertNull(addLanguage(listOf("English"), "english"))

    @Test fun rejectsBlank() {
        assertNull(addLanguage(listOf("English"), ""))
        assertNull(addLanguage(listOf("English"), "  "))
    }
}
