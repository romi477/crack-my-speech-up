package com.example.crackmyspeechup

import android.Manifest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.rule.GrantPermissionRule
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class MainActivityTest {
    @get:Rule(order = 0) val permission: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.RECORD_AUDIO)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Before fun record() {
        compose.onNodeWithText("Record").performClick()
        compose.onNodeWithText("Stop").assertExists()
    }

    @Test fun leavingTheAppFinishesTheRecording() {
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithText("Stop").assertDoesNotExist()
        compose.waitUntilExactlyOneExists(hasText("Record"), 20_000) // recognition has ended
    }

    @Test fun rotationKeepsRecording() {
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Stop").assertExists().performClick()
    }
}
