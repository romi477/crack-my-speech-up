package com.example.crackmyspeechup

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakeSettings : AppSettings {
    override var model = "some-model"
    override var spokenLanguage = "ru"
    override var languages = listOf("English", "German")
    override var defaultLanguage: String? = null
    override var recognized = ""
    override var result = ""
    override var recognizedLanguage: String? = null
    var key: String? = "test-key"
    override fun addLanguage(name: String) = error("unused")
    override fun deleteLanguage(name: String) { languages = languages - name }
    override fun apiKey() = key
    override fun saveApiKey(key: String) = error("unused")
    override fun deleteApiKey() = error("unused")
}

class FakeAudio : AudioSource {
    var stops = 0
    var available = true
    var starts = 0
    override var capturing = true
    override var level = 0f
    override fun start(): Boolean { starts++; return available }
    override fun stop() = shortArrayOf(1, 2, 3).also { stops++ }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val saved = SavedStateHandle()
    private val audio = FakeAudio()
    private val settings = FakeSettings()
    private var recognize: suspend (ShortArray, String) -> String = { _, _ -> "привет" }
    private var fix: suspend () -> FixResult = { FixResult.Success("Привет.") }
    private var recognitions = 0
    private val sent = mutableListOf<List<String?>>()

    @Before fun setMain() = Dispatchers.setMain(dispatcher)
    @After fun resetMain() = Dispatchers.resetMain()

    private fun viewModel(saved: SavedStateHandle = this.saved) = MainViewModel(
        saved, audio, settings,
        recognize = { pcm, lang -> recognitions++; recognize(pcm, lang) },
        fix = { key, model, spoken, target, text -> sent += listOf(key, model, spoken, target, text); fix() },
    )

    private fun test(body: suspend TestScope.(MainViewModel) -> Unit) = runTest(dispatcher) { body(viewModel()) }

    private fun TestScope.record(vm: MainViewModel) {
        vm.startRecording(); runCurrent()
        vm.stopRecording(); runCurrent()
    }

    private val MainViewModel.now get() = state.value

    @Test fun stoppingShowsTextAndSendsNothing() = test { vm ->
        vm.startRecording(); runCurrent()
        assertEquals(Phase.RECORDING, vm.now.phase)
        vm.stopRecording(); runCurrent()
        assertEquals(Phase.IDLE, vm.now.phase)
        assertEquals("привет", vm.now.recognized)
        assertEquals(0, sent.size)
    }

    @Test fun recognizesInTheSpokenLanguage() = test { vm ->
        settings.spokenLanguage = "en"
        recognize = { pcm, lang -> "$lang ${pcm.size}" }
        record(vm)
        assertEquals("en 3", vm.now.recognized)
    }

    @Test fun selectingLanguageSendsNothing() = test { vm ->
        record(vm)
        vm.selectLanguage("German"); runCurrent()
        assertEquals("German", vm.now.language)
        assertEquals(0, sent.size)
    }

    @Test fun sendsEditedTextWithoutTranslation() = test { vm ->
        record(vm)
        vm.editRecognized("привет всем")
        vm.send(); runCurrent()
        assertEquals(listOf(listOf("test-key", "some-model", "Russian", null, "привет всем")), sent)
        assertEquals("Привет.", vm.now.result)
        assertEquals("привет всем", vm.now.recognized)
        assertEquals(Phase.IDLE, vm.now.phase)
    }

    @Test fun sendsSelectedLanguage() = test { vm ->
        record(vm)
        vm.selectLanguage("German")
        vm.send(); runCurrent()
        assertEquals("German", sent.single()[3])
    }

    @Test fun sendsTheLanguageTheTextWasRecognizedIn() = test { vm ->
        record(vm)
        settings.spokenLanguage = "en"
        vm.send(); runCurrent()
        assertEquals("Russian", sent.single()[2])
        viewModel().send(); runCurrent() // also after Android stopped the app
        assertEquals("Russian", sent.last()[2])
    }

    @Test fun progressDescribesTheRunningRequest() = test { vm ->
        record(vm)
        fix = { CompletableDeferred<FixResult>().await() }
        vm.selectLanguage("German")
        vm.send(); runCurrent()
        vm.selectLanguage(null)
        assertTrue(vm.now.translating)
        vm.startRecording(); vm.stopRecording(); runCurrent()
        vm.send(); runCurrent()
        vm.selectLanguage("German")
        assertFalse(vm.now.translating)
    }

    @Test fun failureKeepsTextAndCanBeRetried() = test { vm ->
        record(vm)
        fix = { FixResult.Failure("No connection") }
        vm.send(); runCurrent()
        assertEquals("No connection", vm.now.message)
        assertEquals("привет", vm.now.recognized)
        fix = { FixResult.Success("Привет.") }
        vm.send(); runCurrent()
        assertNull(vm.now.message)
        assertEquals("Привет.", vm.now.result)
    }

    @Test fun missingKeyIsReportedOnlyWhenSending() = test { vm ->
        settings.key = null
        record(vm)
        assertFalse(vm.now.needsApiKey)
        vm.send(); runCurrent()
        assertTrue(vm.now.needsApiKey)
        assertEquals(0, sent.size)
        settings.key = "test-key"
        vm.settingsChanged()
        assertFalse(vm.now.needsApiKey)
    }

    @Test fun blankTextIsNotSent() = test { vm ->
        vm.editRecognized("  ")
        vm.send(); runCurrent()
        assertEquals(0, sent.size)
    }

    @Test fun recordingClearsEarlierTextsAtOnce() = test { vm ->
        record(vm)
        vm.send(); runCurrent()
        vm.startRecording(); runCurrent()
        assertEquals("", vm.now.recognized)
        assertEquals("", vm.now.result)
        recognize = { _, _ -> "" }
        vm.stopRecording(); runCurrent()
        assertEquals("No speech recognized", vm.now.recordingProblem)
        assertEquals("", vm.now.recognized)
        assertEquals("", viewModel().now.recognized) // also after Android stopped the app
        assertEquals("", viewModel().now.result)
    }

    @Test fun cancelledRecordingIsNotRecognized() = test { vm ->
        vm.cancelRecording() // nothing to cancel
        assertEquals(0, audio.stops)
        vm.startRecording(); runCurrent()
        vm.cancelRecording()
        advanceTimeBy(700_000); runCurrent() // the 10-minute limit has passed too
        assertEquals(1, audio.stops)
        assertEquals(0, recognitions)
        assertEquals(Phase.IDLE, vm.now.phase)
        assertNull(vm.now.recordingProblem)
        assertEquals("", vm.now.recognized)
        record(vm)
        assertEquals("привет", vm.now.recognized)
    }

    @Test fun recognitionFailureIsReported() = test { vm ->
        recognize = { _, _ -> throw RuntimeException("native") }
        record(vm)
        assertEquals("Could not recognize the recording", vm.now.recordingProblem)
        assertEquals(Phase.IDLE, vm.now.phase)
    }

    @Test fun newTextClearsOldResult() = test { vm ->
        record(vm)
        vm.send(); runCurrent()
        recognize = { _, _ -> "новое" }
        record(vm)
        assertEquals("новое", vm.now.recognized)
        assertEquals("", vm.now.result)
    }

    @Test fun recordingStopsAfterTenMinutes() = test { vm ->
        vm.startRecording(); runCurrent()
        advanceTimeBy(599_500); runCurrent()
        assertEquals(Phase.RECORDING, vm.now.phase)
        assertEquals(599, vm.now.seconds)
        advanceTimeBy(1_000); runCurrent()
        assertEquals(Phase.IDLE, vm.now.phase)
        assertEquals("привет", vm.now.recognized)
        assertEquals(1, recognitions)
    }

    @Test fun soundWaveFollowsTheVoiceAndStartsEmptyEachTime() = test { vm ->
        vm.startRecording(); runCurrent()
        audio.level = .2f
        advanceTimeBy(60)
        audio.level = .9f
        advanceTimeBy(50)
        assertEquals(listOf(.2f, .9f), vm.now.levels)
        advanceTimeBy(60_000)
        assertTrue("${vm.now.levels.size}", vm.now.levels.size < 500) // does not grow for ten minutes
        vm.stopRecording(); runCurrent()
        vm.startRecording()
        assertEquals(emptyList<Float>(), vm.now.levels)
        vm.stopRecording()
    }

    @Test fun startsWithDefaultLanguage() {
        settings.defaultLanguage = "German"
        test { vm -> assertEquals("German", vm.now.language) }
    }

    @Test fun settingsChangesKeepSelectionUnlessItIsAffected() = test { vm ->
        vm.selectLanguage("German")
        vm.settingsChanged()
        assertEquals("German", vm.now.language)
        settings.deleteLanguage("German")
        vm.settingsChanged()
        assertNull(vm.now.language)
        settings.defaultLanguage = "English"
        vm.settingsChanged()
        assertEquals("English", vm.now.language)
    }

    @Test fun selectedLanguageStaysForTheSession() = test { vm ->
        vm.selectLanguage("German")
        record(vm); record(vm)
        assertEquals("German", vm.now.language)
        assertEquals("German", viewModel().now.language) // also after Android stopped the app
        vm.selectLanguage(null)
        settings.defaultLanguage = "English"
        assertNull(viewModel().now.language)
        assertEquals("English", viewModel(SavedStateHandle()).now.language)
    }

    @Test fun resetClearsTheScreenAndKeepsSettings() = test { vm ->
        record(vm)
        vm.send(); runCurrent()
        vm.selectLanguage("German")
        vm.reset()
        assertEquals(UiState(), vm.now)
        assertEquals("", viewModel().now.recognized)
        assertEquals("test-key", settings.apiKey())
        assertEquals("some-model", settings.model)
    }

    @Test fun resetCancelsARequestButNotARecording() = test { vm ->
        record(vm)
        val answer = CompletableDeferred<FixResult>()
        fix = { withContext(NonCancellable) { answer.await() } }
        vm.send(); runCurrent()
        vm.reset()
        answer.complete(FixResult.Success("late")); runCurrent()
        assertEquals(UiState(), vm.now)
        vm.startRecording(); runCurrent()
        vm.reset()
        assertEquals(Phase.RECORDING, vm.now.phase)
        vm.stopRecording(); runCurrent()
        assertEquals("привет", vm.now.recognized)
    }

    @Test fun textSurvivesProcessDeath() = test { vm ->
        record(vm)
        vm.send(); runCurrent()
        val restored = viewModel()
        assertEquals("привет", restored.now.recognized)
        assertEquals("Привет.", restored.now.result)
    }

    /** Android saves the state when the user leaves the app. What is recognized or answered later is not in it. */
    @Test fun textThatArrivesInTheBackgroundSurvivesProcessDeath() = test { vm ->
        vm.startRecording(); runCurrent()
        val savedOnLeaving = SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) })
        vm.stopRecording(); runCurrent()
        vm.send(); runCurrent()
        settings.spokenLanguage = "en"
        val restored = viewModel(savedOnLeaving)
        assertEquals("привет", restored.now.recognized)
        assertEquals("Привет.", restored.now.result)
        restored.send(); runCurrent()
        assertEquals("Russian", sent.last()[2])
    }

    @Test fun closedAppStartsEmpty() = test { vm ->
        record(vm)
        vm.send(); runCurrent()
        repeat(2) { // the old text must not come back later either
            val started = viewModel(SavedStateHandle())
            assertEquals("", started.now.recognized)
            assertEquals("", started.now.result)
        }
    }

    @Test fun lateAnswerNeverAppearsUnderNewText() = test { vm ->
        record(vm)
        val answer = CompletableDeferred<FixResult>()
        fix = { withContext(NonCancellable) { answer.await() } }
        vm.send(); runCurrent()
        assertEquals(Phase.SENDING, vm.now.phase)
        recognize = { _, _ -> "новое" }
        record(vm)
        answer.complete(FixResult.Success("late")); runCurrent()
        assertEquals("новое", vm.now.recognized)
        assertEquals("", vm.now.result)
        assertEquals(Phase.IDLE, vm.now.phase)
    }

    @Test fun doubleTapsAreIgnored() = test { vm ->
        vm.startRecording(); vm.startRecording(); runCurrent()
        assertEquals(1, audio.starts)
        vm.stopRecording(); vm.stopRecording(); runCurrent()
        assertEquals(1, recognitions)
    }

    @Test fun lostMicrophoneStopsRecordingAndKeepsSpeech() = test { vm ->
        vm.startRecording(); runCurrent()
        advanceTimeBy(3_100)
        assertEquals(Phase.RECORDING, vm.now.phase)
        audio.capturing = false
        advanceTimeBy(1_000); runCurrent()
        assertEquals(Phase.IDLE, vm.now.phase)
        assertEquals("привет", vm.now.recognized)
        assertEquals("Microphone is not available", vm.now.message)
    }

    @Test fun silencedMicrophoneIsNotReportedAsNoSpeech() = test { vm ->
        recognize = { _, _ -> "" }
        audio.capturing = false
        record(vm)
        assertEquals("Microphone is not available", vm.now.recordingProblem)
    }

    @Test fun unavailableMicrophoneIsReportedAndKeepsEarlierText() = test { vm ->
        audio.available = false
        vm.startRecording(); runCurrent()
        assertEquals(Phase.IDLE, vm.now.phase)
        assertEquals("Microphone is not available", vm.now.recordingProblem)
        audio.available = true
        record(vm)
        audio.available = false
        vm.startRecording(); runCurrent()
        assertNull(vm.now.recordingProblem)
        assertEquals("Microphone is not available", vm.now.message)
        assertEquals("привет", vm.now.recognized)
    }
}
