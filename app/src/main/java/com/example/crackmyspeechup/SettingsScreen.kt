package com.example.crackmyspeechup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

private const val ATTRIBUTION =
    "Speech recognition: tinyasr, Apache License 2.0, github.com/dkaraush/tinyasr. " +
        "Its models were trained on YODAS v3 (ESPnet, CC BY 3.0). Voice detection: Silero VAD (MIT). " +
        "Font: Onest, SIL Open Font License 1.1."

/** Every change is saved at once, except a typed language: only its check mark saves it. */
@Composable
fun SettingsScreen(settings: AppSettings, onClose: () -> Unit, modifier: Modifier = Modifier) {
    var keyDraft by remember { mutableStateOf("") } // not saveable: Android would write the key to disk unencrypted
    val close = {
        settings.saveApiKey(keyDraft)
        onClose()
    }
    BackHandler(onBack = close)
    ThumbLayout(
        modifier,
        cracked = false,
        header = { Text("Settings", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium) },
        controls = {
            // Not the usual panel color: the cards that scroll under it have that one.
            Dock(color = MaterialTheme.colorScheme.secondaryContainer, cracked = false) {
                Action("Done", Modifier.fillMaxWidth(), main = true, onClick = close)
            }
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card("Anthropic") { ApiKey(settings, keyDraft) { keyDraft = it } }
            Card("Model") { Model(settings) }
            Card("I speak") { SpokenLanguage(settings) }
            Card("Default translation") { Languages(settings) }
            Text(
                ATTRIBUTION,
                Modifier.padding(horizontal = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            About()
        }
    }
}

@Composable
private fun About() = Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    Text(stringResource(R.string.app_name), color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.titleSmall)
    Text("Version $version", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Card(title: String, content: @Composable ColumnScope.() -> Unit) =
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }

@Composable
private fun Action(
    text: String,
    modifier: Modifier = Modifier,
    main: Boolean = false,
    piece: Piece = Piece.WHOLE,
    enabled: Boolean = true,
    onClick: () -> Unit,
) = WideButton(text, main, modifier.widthIn(min = 160.dp), Modifier.clickable(enabled, role = Role.Button, onClick = onClick), pieceShape(piece), enabled)

private val FieldShape = pieceShape()

@Composable
private fun fieldColors() = TextFieldDefaults.colors(
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    errorIndicatorColor = Color.Transparent,
    errorContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
)

@Composable
private fun ApiKey(settings: AppSettings, draft: String, onDraft: (String) -> Unit) {
    fun ending() = settings.apiKey()?.takeLast(6)
    var saved by remember { mutableStateOf(ending()) } // enough to tell which key it is
    var editing by remember { mutableStateOf(saved == null) }
    if (saved != null) {
        Text("Key saved: …$saved")
        Pieces {
            Action("Replace", Modifier.weight(1f), piece = Piece.LEFT) { editing = true }
            Action("Delete key", Modifier.weight(1f), piece = Piece.RIGHT) {
                settings.deleteApiKey(); onDraft(""); saved = null; editing = true
            }
        }
    }
    if (editing) {
        TextField(
            draft, onDraft, Modifier.fillMaxWidth(),
            label = { Text("API key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
            shape = FieldShape,
            colors = fieldColors(),
        )
        Action("Save key", main = true, enabled = draft.isNotBlank()) {
            settings.saveApiKey(draft); onDraft(""); saved = ending(); editing = false
        }
    }
}

@Composable
private fun Model(settings: AppSettings) {
    var model by remember { mutableStateOf(settings.model) }
    TextField(
        model, { model = it; settings.model = it }, Modifier.fillMaxWidth().semantics { contentDescription = "Model" },
        placeholder = { Text(DEFAULT_MODEL) },
        supportingText = { Text("Leave empty for $DEFAULT_MODEL") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        shape = FieldShape,
        colors = fieldColors(),
    )
}

@Composable
private fun SpokenLanguage(settings: AppSettings) {
    var spoken by remember { mutableStateOf(settings.spokenLanguage) }
    Pieces(Modifier.selectableGroup()) {
        SPOKEN_LANGUAGES.entries.forEachIndexed { i, (code, name) ->
            WideButton(
                name, main = spoken == code, Modifier.weight(1f),
                Modifier.selectable(spoken == code, role = Role.RadioButton) { spoken = code; settings.spokenLanguage = code },
                pieceShape(if (i == 0) Piece.LEFT else Piece.RIGHT),
            )
        }
    }
}

@Composable
private fun Languages(settings: AppSettings) {
    var draft by remember { mutableStateOf("") }
    var languages by remember { mutableStateOf(settings.languages) }
    var default by remember { mutableStateOf(settings.defaultLanguage) }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = LocalFocusManager.current
    fun choose(name: String?) { settings.defaultLanguage = name; default = name }

    Column(Modifier.selectableGroup()) {
        Choice(NO_TRANSLATION, default == null) { choose(null) }
        languages.forEach { name ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Choice(name, default == name, Modifier.weight(1f)) { choose(name) }
                IconButton({
                    settings.deleteLanguage(name)
                    languages = settings.languages
                    default = settings.defaultLanguage
                }) { Icon(painterResource(R.drawable.ic_delete), "Delete $name") }
            }
        }
    }
    TextField(
        draft, { draft = it; error = null }, Modifier.fillMaxWidth(),
        // The error is here because the keyboard would hide a text below the field. Screen readers announce it.
        label = { Text(error ?: "Add a language", Modifier.semantics { if (error != null) liveRegion = LiveRegionMode.Polite }) },
        singleLine = true,
        isError = error != null,
        trailingIcon = if (draft.isBlank()) null else {
            {
                IconButton({
                    if (settings.addLanguage(draft)) {
                        languages = settings.languages
                        draft = ""
                        focus.clearFocus() // closes the keyboard, which would cover the longer list
                    } else {
                        error = "Already in the list"
                    }
                }) { Icon(painterResource(R.drawable.ic_check), "Save language", tint = MaterialTheme.colorScheme.tertiary) }
            }
        },
        shape = FieldShape,
        colors = fieldColors(),
    )
}

@Composable
private fun Choice(text: String, selected: Boolean, modifier: Modifier = Modifier, onSelect: () -> Unit) {
    Row(
        modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onSelect).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null)
        Text(text, Modifier.padding(start = 12.dp))
    }
}
