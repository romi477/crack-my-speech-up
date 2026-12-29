package com.example.crackmyspeechup

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MainScreenTest {
    @get:Rule val compose = createComposeRule()
    private var settingsOpened = 0
    private var selected: String? = "unset"

    private fun show(state: UiState, micDenied: Boolean = false, modifier: Modifier = Modifier) = compose.setContent {
        MainScreen(
            state, listOf("English", "German"), micDenied,
            onRecord = {}, onStop = {}, onEdit = {}, onSelectLanguage = { selected = it }, onSend = {},
            onOpenSettings = { settingsOpened++ }, onOpenAppSettings = {}, onReset = {}, onCancel = {}, modifier = modifier,
        )
    }

    private fun shown(text: String) = compose.onNodeWithText(text).assertIsDisplayed()
    private fun button(text: String) = compose.onNode(hasText(text) and hasClickAction())

    @Test fun withoutTranslationTheButtonFixes() {
        show(UiState(recognized = "привет"))
        shown("Fix text").assertIsEnabled()
        compose.onNodeWithText("Result").assertDoesNotExist()
    }

    @Test fun withLanguageTheButtonTranslates() {
        show(UiState(recognized = "привет", language = "German"))
        shown("To German").assertIsEnabled()
        button("German").performClick()
        button("No translation").performClick()
        assertEquals(null, selected)
    }

    @Test fun languageIsChosenFromAList() {
        var languages by mutableStateOf(listOf("English", "Polish", "Greek"))
        var language by mutableStateOf<String?>(null)
        compose.setContent {
            MainScreen(UiState(recognized = "привет", language = language), languages, false, {}, {}, {}, { language = it }, {}, {}, {}, {}, {})
        }
        button("No translation").performClick()
        shown("Greek")
        button("Polish").performClick()
        assertEquals("Polish", language)
        compose.onNodeWithText("Greek").assertDoesNotExist() // the list is closed
        button("Polish").assertHeightIsAtLeast(36.dp).performClick()
        button("No translation").performClick()
        assertEquals(null, language)
        languages = emptyList()
        compose.onNodeWithText("No translation").assertDoesNotExist()
    }

    @Test fun swipeOnThePanelChangesTheLanguage() {
        var state by mutableStateOf(UiState(recognized = "привет"))
        var presses = 0
        val press = { presses++; Unit }
        compose.setContent {
            MainScreen(
                state, listOf("English", "Brazilian Portuguese"), false,
                press, press, {}, { state = state.copy(language = it) }, press, {}, {}, {}, {},
            )
        }
        val place = button("Record").getUnclippedBoundsInRoot()
        fun swipeLeft(name: String) = button(name).performTouchInput { swipeLeft() }
        swipeLeft("Record")
        assertEquals("English", state.language)
        swipeLeft("To English") // one swipe is one step, also over the other buttons
        assertEquals("Brazilian Portuguese", state.language)
        assertEquals(place, button("Record").getUnclippedBoundsInRoot()) // a long name does not move the buttons
        swipeLeft("Copy")
        assertEquals(null, state.language)
        button("Record").performTouchInput { swipeRight() }
        assertEquals("Brazilian Portuguese", state.language)
        assertEquals(0, presses)
        button("Record").performClick()
        assertEquals(1, presses)
        state = state.copy(phase = Phase.RECORDING)
        swipeLeft("Stop")
        assertEquals("Brazilian Portuguese", state.language)
    }

    @Test fun blankTextCannotBeSent() {
        show(UiState())
        shown("Fix text").assertIsNotEnabled()
    }

    @Test fun recordingShowsTimeAndStop() {
        show(UiState(phase = Phase.RECORDING, seconds = 14))
        shown("Stop")
        shown("00:14")
        val time = compose.onNodeWithText("00:14").getUnclippedBoundsInRoot()
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        assertEquals((screen.left + screen.right).value, (time.left + time.right).value, 2f)
        compose.onNodeWithText("Record").assertDoesNotExist()
    }

    @Test fun cancelIsLeftOfStop() {
        var stops = 0
        var cancels = 0
        compose.setContent {
            MainScreen(
                UiState(phase = Phase.RECORDING), listOf("English"), false,
                {}, { stops++ }, {}, {}, {}, {}, {}, {}, { cancels++ },
            )
        }
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        val cancel = shown("Cancel").getUnclippedBoundsInRoot()
        val stop = shown("Stop").getUnclippedBoundsInRoot()
        assertTrue(cancel.right <= stop.left)
        assertEquals((screen.left + screen.right).value, (stop.left + stop.right).value, 2f)
        shown("Cancel").performClick()
        assertEquals(0 to 1, stops to cancels)
    }

    @Test fun recognizingIsShown() {
        show(UiState(phase = Phase.RECOGNIZING))
        shown("Recognizing...")
    }

    @Test fun oldTextIsHiddenFromRecordUntilRecognitionEnds() {
        var state by mutableStateOf(UiState(recognized = "старый текст", result = "old text"))
        compose.setContent {
            MainScreen(state, listOf("English"), false, {}, {}, {}, {}, {}, {}, {}, {}, {})
        }
        shown("старый текст")
        val record = compose.onNodeWithText("Record").getUnclippedBoundsInRoot()
        for (phase in listOf(Phase.RECORDING, Phase.RECOGNIZING)) {
            state = state.copy(phase = phase)
            compose.onNodeWithText("старый текст").assertDoesNotExist()
            compose.onNodeWithText("old text").assertDoesNotExist()
            if (phase == Phase.RECORDING) {
                val stop = compose.onNodeWithText("Stop").getUnclippedBoundsInRoot()
                assertEquals(record.bottom.value, stop.bottom.value, 1f) // the same place under the thumb
            } else {
                shown("Copy").assertIsNotEnabled()
            }
        }
        state = state.copy(phase = Phase.IDLE)
        shown("старый текст")
    }

    @Test fun fixingIsShown() {
        show(UiState(phase = Phase.SENDING, recognized = "привет", language = "German")) // selected after sending
        shown("Fixing...")
        compose.onNodeWithText("Record").assertIsEnabled()
    }

    @Test fun translatingIsShown() {
        show(UiState(phase = Phase.SENDING, recognized = "привет", translating = true))
        shown("Translating...")
    }

    @Test fun resultIsShown() {
        show(UiState(recognized = "привет", result = "Привет."))
        shown("Result")
        shown("Привет.")
    }

    @Test fun doubleTapShowsOnlyTheResult() {
        show(UiState(recognized = "привет", result = "Hello."))
        val closings = listOf(
            { compose.onRoot().performTouchInput { doubleClick() }; Unit },
            { Espresso.pressBack() },
        )
        closings.forEach { close ->
            shown("Hello.").performTouchInput { doubleClick() }
            shown("Hello.")
            listOf("привет", "Recognized", "Result", "Record", "Copy").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
            compose.onNodeWithContentDescription("Settings").assertDoesNotExist()
            close()
            shown("Record")
            shown("привет")
        }
    }

    @Test fun fullScreenFitsLongTextAndChangesItsSize() {
        val text = "слово ".repeat(250).trim()
        compose.setContent { FullScreenText(text, onClose = {}) }
        fun height() = shown(text).getUnclippedBoundsInRoot().run { bottom - top }
        val larger = compose.onNodeWithContentDescription("Larger text")
        val fitting = height()
        val space = larger.getUnclippedBoundsInRoot().top - compose.onRoot().getUnclippedBoundsInRoot().top
        assertTrue("$fitting of $space", fitting <= space && fitting > space * .7f)
        larger.performClick().performClick() // two fast taps on a button do not close it
        assertTrue(height() > fitting)
        val smaller = compose.onNodeWithContentDescription("Smaller text")
        repeat(3) { smaller.performClick() }
        assertTrue(height() < fitting)
    }

    @Test fun oneTapOnTheResultChangesNothing() {
        show(UiState(recognized = "привет", result = "Hello."))
        shown("Hello.").performClick()
        shown("Record")
    }

    @Test fun missingKeyLeadsToSettings() {
        show(UiState(recognized = "привет", needsApiKey = true))
        shown("Add an API key in Settings")
        shown("Open Settings").performClick()
        assertEquals(1, settingsOpened)
    }

    @Test fun deniedMicrophoneIsExplained() {
        show(UiState(), micDenied = true)
        shown("Allow the microphone to record speech. Audio stays on this phone.")
        shown("Open app settings")
    }

    @Test fun controlsStayWithinThumbReachUnderLongText() {
        show(UiState(recognized = "привет ".repeat(500), result = "hello ".repeat(500), language = "English"))
        val middle = compose.onRoot().getUnclippedBoundsInRoot().run { (top + bottom) / 2 }
        listOf("Record", "Copy", "To English").forEach {
            button(it).assertIsDisplayed()
            assertTrue("$it is too high", button(it).getUnclippedBoundsInRoot().top > middle)
        }
    }

    @Test fun fixIsLeftOfRecordAndCopyIsRight() {
        show(UiState(recognized = "привет"))
        val lefts = listOf("Fix text", "Record", "Copy").map { compose.onNodeWithText(it).getUnclippedBoundsInRoot().left }
        assertTrue("$lefts", lefts[0] < lefts[1] && lefts[1] < lefts[2])
    }

    @Test fun copyWaitsForText() {
        show(UiState())
        shown("Copy").assertIsNotEnabled()
        compose.onNodeWithText("Recognized").assertDoesNotExist()
    }

    @Test fun headerStaysAndIsLockedDuringRecording() {
        var state by mutableStateOf(UiState(recognized = "привет ".repeat(500)))
        var resets = 0
        compose.setContent {
            MainScreen(state, listOf("German"), false, {}, {}, {}, {}, {}, {}, {}, { resets++ }, {})
        }
        val reset = compose.onNodeWithContentDescription("Reset").assertIsDisplayed()
        val settings = compose.onNodeWithContentDescription("Settings").assertIsDisplayed()
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        assertEquals((screen.left + 12.dp).value, reset.getUnclippedBoundsInRoot().left.value, 1f)
        assertEquals((screen.right - 12.dp).value, settings.getUnclippedBoundsInRoot().right.value, 1f)
        reset.performClick()
        assertEquals(1, resets)
        state = state.copy(phase = Phase.RECORDING)
        reset.assertIsNotEnabled()
        settings.assertIsNotEnabled()
        button("No translation").assertIsDisplayed()
    }

    @Test fun languageButtonIsCenteredAndKeepsItsSize() {
        var language by mutableStateOf<String?>(null)
        compose.setContent {
            MainScreen(UiState(language = language), listOf("Thai", "Brazilian Portuguese"), false, {}, {}, {}, {}, {}, {}, {}, {}, {})
        }
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        val bounds = listOf(null, "Thai", "Brazilian Portuguese").map {
            language = it
            button(it ?: "No translation").getUnclippedBoundsInRoot()
        }
        assertEquals(1, bounds.distinct().size)
        assertEquals((screen.left + screen.right).value, (bounds[0].left + bounds[0].right).value, 2f)
    }

    @Test fun placeholderIsInTheMiddleAndTypingReplacesIt() {
        var state by mutableStateOf(UiState())
        compose.setContent {
            MainScreen(state, listOf("English"), false, {}, {}, { state = state.copy(recognized = it) }, {}, {}, {}, {}, {}, {})
        }
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        val title = compose.onNodeWithText("Press Record and speak", useUnmergedTree = true).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertEquals((screen.left + screen.right).value, (title.left + title.right).value, 2f)
        assertTrue("$title", title.top > screen.bottom * .25f && title.bottom < screen.bottom * .6f)
        val field = compose.onNode(hasSetTextAction())
        field.performClick().performTextInput("a")
        field.assertIsFocused().performTextInput("b")
        assertEquals("ab", state.recognized)
        compose.onNodeWithText("Press Record and speak", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun textCanBeClearedWhileTheCursorIsInIt() {
        var state by mutableStateOf(UiState(recognized = "привет", result = "Hello."))
        compose.setContent {
            MainScreen(state, listOf("English"), false, {}, {}, { state = state.copy(recognized = it) }, {}, {}, {}, {}, {}, {})
        }
        val field = compose.onNode(hasSetTextAction())
        val clear = compose.onNodeWithContentDescription("Clear text")
        clear.assertDoesNotExist()
        field.performClick()
        clear.assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals("", state.recognized)
        assertEquals("Hello.", state.result)
        clear.assertDoesNotExist()
        field.assertIsFocused().performTextInput("new") // ready for typing at once
        clear.assertIsDisplayed()
        shown("Copy").performClick()
        clear.assertDoesNotExist()
    }

    @Test fun everyButtonLeavesTheTextField() {
        var state by mutableStateOf(UiState(recognized = "привет"))
        compose.setContent {
            MainScreen(state, listOf("English"), false, {}, {}, {}, {}, {}, {}, {}, {}, {})
        }
        val field = compose.onNode(hasSetTextAction())
        val buttons = listOf("Fix text", "Record", "Copy", "No translation").map { button(it) } +
            compose.onNodeWithContentDescription("Reset")
        buttons.forEachIndexed { i, button ->
            field.performClick().assertIsFocused()
            button.performClick()
            if (i == 3) compose.onNode(hasText("English") and hasClickAction()).performClick() // closes the list
            field.assertIsNotFocused()
            state = state.copy(phase = Phase.SENDING)
            compose.waitForIdle()
            state = state.copy(phase = Phase.IDLE)
            field.assertIsNotFocused()
        }
    }

    @Test fun failedRecordingTakesThePlaceOfTheTexts() {
        show(UiState(recordingProblem = "No speech recognized"))
        shown("No speech recognized")
        compose.onNodeWithText("Press Record and speak").assertDoesNotExist()
        shown("Copy").assertIsNotEnabled()
        shown("Fix text").assertIsNotEnabled()
    }

    @Test fun copyTakesTheResultOrElseTheRecognizedText() {
        var state by mutableStateOf(UiState(recognized = "привет"))
        val copied = mutableListOf<String>()
        val clipboard = object : Clipboard {
            override suspend fun getClipEntry() = null
            override suspend fun setClipEntry(clipEntry: ClipEntry?) {
                copied += clipEntry!!.clipData.getItemAt(0).text.toString()
            }
            override val nativeClipboard get() = error("unused")
        }
        compose.setContent {
            CompositionLocalProvider(LocalClipboard provides clipboard) {
                MainScreen(state, listOf("English"), false, {}, {}, {}, {}, {}, {}, {}, {}, {})
            }
        }
        shown("Copy").performClick()
        state = UiState(recognized = "привет", result = "hello")
        shown("Copy").performClick()
        state = UiState(recognized = "", result = "hello") // the original was cleared by hand
        shown("Copy").performClick()
        compose.runOnIdle { assertEquals(listOf("привет", "hello", "hello"), copied) }
    }

    @Test fun settingsOpenFromTheTop() {
        show(UiState(recognized = "привет"))
        compose.onNodeWithContentDescription("Settings").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, settingsOpened)
    }

    @Test fun stopIsReachableInLandscape() {
        show(UiState(phase = Phase.RECORDING, recognized = "привет ".repeat(500)), modifier = Modifier.height(340.dp))
        shown("Stop")
    }
}
