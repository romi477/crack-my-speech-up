package com.example.crackmyspeechup

import android.Manifest
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RecorderTest {
    @get:Rule val permission: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.RECORD_AUDIO)

    @Test fun recordsAboutOneSecondTwiceInARow() {
        val recorder = Recorder()
        repeat(2) {
            assertTrue(recorder.start())
            Thread.sleep(1_000)
            val samples = recorder.stop().size
            assertTrue("$samples samples", samples in 8_000..24_000)
        }
    }

    @Test fun stopWithoutStartIsEmpty() = assertEquals(0, Recorder().stop().size)
}
