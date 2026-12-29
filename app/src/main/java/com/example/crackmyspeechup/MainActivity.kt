package com.example.crackmyspeechup

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.crackmyspeechup.ui.theme.CrackMySpeechUpTheme

class MainActivity : ComponentActivity() {
    private val settings by lazy { SettingsStore(applicationContext) }
    private val viewModel: MainViewModel by viewModels {
        viewModelFactory {
            initializer {
                val recognizer = Recognizer(applicationContext)
                MainViewModel(createSavedStateHandle(), Recorder(), settings, recognizer::recognize, TextFixer()::fix)
                    .apply { addCloseable(recognizer) }
            }
        }
    }
    private var micDenied by mutableStateOf(false)
    private val askForMicrophone = registerForActivityResult(RequestPermission()) { granted ->
        micDenied = !granted
        if (granted) viewModel.startRecording()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CrackMySpeechUpTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val modifier = Modifier.imePadding()
                    var showSettings by rememberSaveable { mutableStateOf(false) }
                    val closeSettings = {
                        showSettings = false
                        viewModel.settingsChanged()
                    }
                    if (showSettings) {
                        SettingsScreen(settings, closeSettings, modifier)
                    } else {
                        val state by viewModel.state.collectAsStateWithLifecycle()
                        KeepScreenOn(state.phase == Phase.RECORDING)
                        MainScreen(
                            state, settings.languages, micDenied,
                            onRecord = ::record,
                            onStop = viewModel::stopRecording,
                            onEdit = viewModel::editRecognized,
                            onSelectLanguage = viewModel::selectLanguage,
                            onSend = viewModel::send,
                            onOpenSettings = { showSettings = true },
                            onOpenAppSettings = ::openAppSettings,
                            onReset = { micDenied = false; viewModel.reset() },
                            onCancel = viewModel::cancelRecording,
                            modifier = modifier,
                        )
                    }
                }
            }
        }
    }

    private fun hasMicrophone() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun record() =
        if (hasMicrophone()) viewModel.startRecording() else askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)

    private fun openAppSettings() =
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

    override fun onResume() {
        super.onResume()
        if (hasMicrophone()) micDenied = false // allowed in the system settings meanwhile
    }

    /** Android silences the microphone in the background, so finish the recording. Rotation does not count. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) viewModel.stopRecording()
    }
}

@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}
