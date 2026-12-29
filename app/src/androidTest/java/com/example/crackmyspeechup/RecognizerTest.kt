package com.example.crackmyspeechup

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.time.measureTimedValue

class RecognizerTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun wav(name: String): ShortArray {
        val bytes = instrumentation.context.assets.open(name).use { it.readBytes() }
        val data = bytes.decodeToStringLatin1().indexOf("data") + 8
        val samples = ByteBuffer.wrap(bytes, data, bytes.size - data).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        return ShortArray(samples.remaining()).also(samples::get)
    }

    private fun ByteArray.decodeToStringLatin1() = String(this, Charsets.ISO_8859_1)

    @Test fun recognizesRussian() = runBlocking {
        Recognizer(instrumentation.targetContext).use {
            val pcm = wav("ru.wav")
            it.recognize(ShortArray(0), "ru") // loads the models, so the time below is recognition only
            val (text, time) = measureTimedValue { it.recognize(pcm, "ru").lowercase() }
            Log.i("RecognizerTest", "${pcm.size / 16_000.0} s of speech recognized in $time")
            assertTrue(text, "встречу" in text && "пятницу" in text)
        }
    }

    @Test fun nativeErrorBecomesException() {
        Recognizer(instrumentation.targetContext).use {
            assertThrows(RuntimeException::class.java) { runBlocking { it.recognize(ShortArray(0), "de") } }
        }
    }
}
