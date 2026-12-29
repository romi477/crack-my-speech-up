package com.example.crackmyspeechup

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val MAX_SECONDS = 600
/** More than fits on a screen. */
private const val MAX_LEVELS = 300
private const val MICROPHONE_LOST = "Microphone is not available"

enum class Phase { IDLE, RECORDING, RECOGNIZING, SENDING }

data class UiState(
    val phase: Phase = Phase.IDLE,
    val seconds: Int = 0,
    /** The sound wave of the recording: loudness from 0 to 1, 20 times a second, the newest last. */
    val levels: List<Float> = emptyList(),
    val recognized: String = "",
    val result: String = "",
    /** The language to translate into, or null for no translation. */
    val language: String? = null,
    /** Whether the running request translates. [language] can change meanwhile. */
    val translating: Boolean = false,
    val message: String? = null,
    /** Why the last recording gave no text. Shown in place of the texts. */
    val recordingProblem: String? = null,
    val needsApiKey: Boolean = false,
)

/** All rules of the app. Nothing is sent to Claude except by [send]. */
class MainViewModel(
    private val saved: SavedStateHandle,
    private val audio: AudioSource,
    private val settings: AppSettings,
    private val recognize: suspend (pcm: ShortArray, lang: String) -> String,
    private val fix: suspend (apiKey: String, model: String, spoken: String, target: String?, text: String) -> FixResult,
) : ViewModel() {
    private var defaultLanguage = settings.defaultLanguage
    private var timer: Job? = null
    private var request: Job? = null

    init {
        // Only an app that Android stopped gets its saved state back. The texts are not in it, because Android saves it
        // when the user leaves, and recognition or a request can end after that.
        if (saved.get<Boolean>("started") == null) {
            settings.recognized = ""
            settings.result = ""
            settings.recognizedLanguage = null
        }
        saved["started"] = true
    }

    private val _state = MutableStateFlow(
        UiState(
            recognized = settings.recognized, result = settings.result,
            language = if ("language" in saved) saved["language"] else defaultLanguage,
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private fun spoken() = SPOKEN_LANGUAGES.getValue(settings.recognizedLanguage ?: settings.spokenLanguage)

    /** Clears the old texts. Starting while a request is running cancels the request. */
    fun startRecording() {
        val phase = _state.value.phase
        if (phase == Phase.RECORDING || phase == Phase.RECOGNIZING) return
        request?.cancel()
        if (!audio.start()) {
            // Nothing new is recorded, so the old texts stay.
            _state.update {
                if (it.recognized.isBlank() && it.result.isEmpty()) it.copy(phase = Phase.IDLE, recordingProblem = MICROPHONE_LOST)
                else it.copy(phase = Phase.IDLE, message = MICROPHONE_LOST)
            }
            return
        }
        clearTexts()
        _state.update {
            it.copy(
                phase = Phase.RECORDING, seconds = 0, levels = emptyList(),
                message = null, recordingProblem = null, needsApiKey = false,
            )
        }
        timer = viewModelScope.launch {
            launch {
                while (true) {
                    delay(50)
                    _state.update { it.copy(levels = (it.levels + audio.level).takeLast(MAX_LEVELS)) }
                }
            }
            repeat(MAX_SECONDS) { second ->
                delay(1_000)
                if (!audio.capturing) {
                    stopRecording()
                    return@launch
                }
                _state.update { it.copy(seconds = second + 1) }
            }
            stopRecording()
        }
    }

    fun stopRecording() {
        if (_state.value.phase != Phase.RECORDING) return
        timer?.cancel()
        val microphoneLost = !audio.capturing
        val pcm = audio.stop()
        _state.update { it.copy(phase = Phase.RECOGNIZING) }
        val spoken = settings.spokenLanguage
        viewModelScope.launch {
            val text = try {
                recognize(pcm, spoken)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            when {
                text == null -> _state.update { it.copy(recordingProblem = "Could not recognize the recording") }
                text.isBlank() ->
                    _state.update { it.copy(recordingProblem = if (microphoneLost) MICROPHONE_LOST else "No speech recognized") }
                else -> {
                    editRecognized(text)
                    settings.recognizedLanguage = spoken
                    if (microphoneLost) _state.update { it.copy(message = MICROPHONE_LOST) }
                }
            }
            _state.update { it.copy(phase = Phase.IDLE) }
        }
    }

    /** Throws the recording away without recognizing it. */
    fun cancelRecording() {
        if (_state.value.phase != Phase.RECORDING) return
        timer?.cancel()
        audio.stop()
        _state.update { it.copy(phase = Phase.IDLE) }
    }

    fun editRecognized(text: String) {
        settings.recognized = text
        _state.update { it.copy(recognized = text) }
    }

    private fun clearTexts() {
        editRecognized("")
        setResult("")
        settings.recognizedLanguage = null
    }

    private fun setResult(text: String) {
        settings.result = text
        _state.update { it.copy(result = text) }
    }

    /** Lasts until the app is closed or [reset]. */
    fun selectLanguage(name: String?) {
        saved["language"] = name
        _state.update { it.copy(language = name) }
    }

    /** Clears the main screen. Settings stay. */
    fun reset() {
        val phase = _state.value.phase
        if (phase == Phase.RECORDING || phase == Phase.RECOGNIZING) return
        request?.cancel()
        clearTexts()
        selectLanguage(defaultLanguage)
        _state.value = UiState(language = defaultLanguage)
    }

    fun send() {
        val now = _state.value
        if (now.phase != Phase.IDLE || now.recognized.isBlank()) return
        val key = settings.apiKey()
        if (key == null) {
            _state.update { it.copy(needsApiKey = true, message = null) }
            return
        }
        _state.update { it.copy(phase = Phase.SENDING, translating = now.language != null, message = null, needsApiKey = false) }
        request = viewModelScope.launch {
            val answer = fix(key, settings.model, spoken(), now.language, now.recognized)
            ensureActive() // a new recording may have replaced the text
            when (answer) {
                is FixResult.Success -> setResult(answer.text)
                is FixResult.Failure -> _state.update { it.copy(message = answer.message) }
            }
            _state.update { it.copy(phase = Phase.IDLE) }
        }
    }

    /** Call when the Settings screen closes. */
    fun settingsChanged() {
        val newDefault = settings.defaultLanguage
        val selected = _state.value.language
        val language = when {
            newDefault != defaultLanguage -> newDefault
            selected != null && selected !in settings.languages -> newDefault
            else -> selected
        }
        defaultLanguage = newDefault
        selectLanguage(language)
        _state.update { it.copy(needsApiKey = it.needsApiKey && settings.apiKey() == null) }
    }

    override fun onCleared() {
        audio.stop()
    }
}
