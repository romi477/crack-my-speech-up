package com.example.crackmyspeechup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoudnessTest {
    private fun of(amplitude: Int) = loudness(ShortArray(800) { (if (it % 2 == 0) amplitude else -amplitude).toShort() }, 800)

    @Test fun silenceIsZeroAndTheLoudestSoundIsOne() {
        assertEquals(0f, of(0))
        assertEquals(1f, of(32_767))
    }

    @Test fun roomNoiseIsLowAndSpeechIsInTheMiddle() {
        assertTrue("${of(20)}", of(20) < .1f)
        assertTrue("${of(300)}", of(300) in 0.3f..0.7f)
        assertTrue("${of(2_000)}", of(2_000) in 0.7f..0.95f)
    }
}
