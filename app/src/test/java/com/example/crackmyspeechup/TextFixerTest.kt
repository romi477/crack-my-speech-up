package com.example.crackmyspeechup

import com.example.crackmyspeechup.FakeAnthropic.Companion.THINKING
import com.example.crackmyspeechup.FakeAnthropic.Companion.message
import com.example.crackmyspeechup.FakeAnthropic.Companion.text
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextFixerTest {
    private fun fix(server: FakeAnthropic, target: String? = null) = runBlocking {
        TextFixer(server.url).fix("test-key", "claude-haiku-5-5", "Russian", target, "нам нужно встреча")
    }

    private fun failure(status: Int, body: String): String =
        FakeAnthropic(status, body).use { (fix(it) as FixResult.Failure).message }

    private fun apiError(status: Int, message: String = "details") =
        failure(status, """{"type":"error","error":{"type":"some_error","message":"$message"}}""")

    @Test fun promptWithoutTranslationKeepsTheLanguage() {
        val prompt = buildPrompt("Russian", null)
        assertTrue(prompt, "Keep it in Russian." in prompt)
        assertTrue(prompt, prompt.endsWith("Reply with only <result>the corrected text</result>."))
        assertFalse(prompt, "Translate" in prompt)
    }

    @Test fun promptWithTranslationNamesTheLanguage() {
        val prompt = buildPrompt("Russian", "German")
        assertTrue(prompt, "Translate it into German." in prompt)
        assertTrue(prompt, prompt.endsWith("Write only in German. Reply with only <result>the German translation</result>."))
        assertFalse(prompt, "Keep it in" in prompt)
    }

    @Test fun sendsOnlyParametersEveryModelAccepts() {
        FakeAnthropic(200, message("end_turn", text("ok"))).use { server ->
            fix(server, "German")
            val body = JSONObject(server.requests.single())
            assertEquals(setOf("model", "max_tokens", "system", "messages"), body.keys().asSequence().toSet() - "stream")
            assertEquals("claude-haiku-5-5", body.getString("model"))
            assertEquals(16000, body.getInt("max_tokens"))
            assertEquals(buildPrompt("Russian", "German"), body.getString("system"))
            val messages = body.getJSONArray("messages")
            assertEquals(1, messages.length())
            assertEquals("user", messages.getJSONObject(0).getString("role"))
            assertEquals("нам нужно встреча", messages.getJSONObject(0).getString("content"))
        }
    }

    @Test fun skipsThinkingBlocks() {
        FakeAnthropic(200, message("end_turn", THINKING, text("Готово"))).use {
            assertEquals(FixResult.Success("Готово"), fix(it))
        }
    }

    private fun answer(text: String) = FakeAnthropic(200, message("end_turn", text(text))).use(::fix)

    /** Sometimes the model also shows the corrected Russian text before the translation. */
    @Test fun showsOnlyTheMarkedResult() {
        val expected = FixResult.Success("We went.\n\nThen home.")
        assertEquals(expected, answer("Мы ходили.\\n\\n---\\n\\n<result>\\nWe went.\\n\\nThen home.\\n</result>\\nDone"))
        assertEquals(expected, answer("<result>Мы ходили.</result><result>We went.\\n\\nThen home.</result>"))
    }

    @Test fun answerWithoutMarksIsStillShown() = assertEquals(FixResult.Success("We went."), answer("We went."))

    @Test fun emptyResult() = assertEquals(FixResult.Failure("Claude returned no text"), answer("<result></result>"))

    @Test fun refusal() = assertEquals("Claude declined this text", failure(200, message("refusal")))

    @Test fun cutOffTextIsNotShownAsComplete() =
        assertEquals("Text is too long", failure(200, message("max_tokens", text("Част"))))

    @Test fun answerWithoutText() =
        assertEquals("Claude returned no text", failure(200, message("end_turn", THINKING)))

    @Test fun wrongKey() = assertEquals("API key is not valid", apiError(401))

    @Test fun keyWithCharactersNotAllowedInHeaders() = runBlocking {
        FakeAnthropic(200, message("end_turn", text("ok"))).use {
            val result = TextFixer(it.url).fix("ключ", "claude-haiku-5-5", "Russian", null, "текст")
            assertEquals(FixResult.Failure("API key is not valid"), result)
        }
    }

    @Test fun billing() = assertEquals("Problem with Anthropic billing", apiError(402))

    @Test fun unknownModel() = assertEquals("Model name not found, check Settings", apiError(404))

    @Test fun rateLimit() = assertEquals("Service is busy, try again", apiError(429))

    @Test fun serverError() = assertEquals("Service is busy, try again", apiError(500))

    /** Retries would multiply the 60 second timeout while the user waits. The button is the retry. */
    @Test fun failedRequestIsNotRepeated() {
        FakeAnthropic(500, "{}").use {
            fix(it)
            assertEquals(1, it.requests.size)
        }
    }

    @Test fun overloaded() = assertEquals("Service is busy, try again", apiError(529))

    @Test fun otherErrorsShowOnlyTheApiMessage() = assertEquals("prompt is wrong", apiError(400, "prompt is wrong"))

    @Test fun errorWithoutApiMessageIsStillExplained() = assertTrue(failure(400, "<html>").isNotBlank())

    @Test fun noConnection() {
        val server = FakeAnthropic(200, "").apply { close() }
        assertEquals(FixResult.Failure("No connection"), fix(server))
    }
}
