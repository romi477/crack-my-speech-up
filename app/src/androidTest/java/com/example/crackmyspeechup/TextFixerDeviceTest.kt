package com.example.crackmyspeechup

import com.example.crackmyspeechup.FakeAnthropic.Companion.THINKING
import com.example.crackmyspeechup.FakeAnthropic.Companion.message
import com.example.crackmyspeechup.FakeAnthropic.Companion.text
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class TextFixerDeviceTest {
    @Test fun parsesSuccessOnAndroid() = runBlocking {
        FakeAnthropic(200, message("end_turn", THINKING, text("Готово"))).use {
            val result = TextFixer(it.url).fix("test-key", "claude-haiku-5-5", "Russian", null, "готово")
            assertEquals(FixResult.Success("Готово"), result)
        }
    }

    /** Proves TLS and error handling against the real API. Needs a network, no real key. */
    @Test fun reachesAnthropic() = runBlocking {
        val result = TextFixer().fix("invalid-key", "claude-haiku-5-5", "Russian", null, "test")
        assertEquals(FixResult.Failure("API key is not valid"), result)
    }
}
