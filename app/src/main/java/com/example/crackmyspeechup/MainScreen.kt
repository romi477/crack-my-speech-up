package com.example.crackmyspeechup

import android.content.ClipData
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun MainScreen(
    state: UiState,
    languages: List<String>,
    micDenied: Boolean,
    onRecord: () -> Unit,
    onStop: () -> Unit,
    onEdit: (String) -> Unit,
    onSelectLanguage: (String?) -> Unit,
    onSend: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onReset: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var fullScreen by rememberSaveable(state.result) { mutableStateOf(false) }
    if (fullScreen) {
        FullScreenText(state.result, { fullScreen = false }, modifier)
        return
    }
    var dockHeight by remember { mutableIntStateOf(0) }
    // Until the recording is recognized, its sound wave takes the place of the texts.
    val recorded = state.phase == Phase.RECORDING || state.phase == Phase.RECOGNIZING
    val hasText = state.recognized.isNotBlank() || state.result.isNotEmpty()
    ThumbLayout(modifier, header = {
        Header(languages, state.language, onSelectLanguage, enabled = !recorded, onReset, onOpenSettings)
    }, controls = { low ->
        if (state.phase == Phase.RECORDING) {
            RecordingSheet(if (low) 0.dp else with(LocalDensity.current) { dockHeight.toDp() }, onCancel, onStop)
            return@ThumbLayout
        }
        if (micDenied) {
            Notice("Allow the microphone to record speech. Audio stays on this phone.", "Open app settings", onOpenAppSettings)
        }
        state.message?.let { Notice(it) }
        if (state.needsApiKey) Notice("Add an API key in Settings", "Open Settings", onOpenSettings)
        val choices = listOf(null) + languages
        Dock(Modifier.onSizeChanged { dockHeight = it.height }.onSwipe { step ->
            if (languages.isNotEmpty()) onSelectLanguage(choices[(choices.indexOf(state.language) + step).mod(choices.size)])
        }) {
            Row(Modifier.padding(top = 6.dp)) {
                val recognizing = state.phase == Phase.RECOGNIZING
                if (state.phase == Phase.SENDING) {
                    Busy(if (state.translating) "Translating..." else "Fixing...", 48.dp, Modifier.weight(1f))
                } else {
                    val canFix = state.phase == Phase.IDLE && state.recognized.isNotBlank()
                    Control(
                        if (state.language == null) "Fix text" else "To ${state.language}",
                        Modifier.weight(1f),
                        enabled = canFix,
                        onClick = onSend,
                    ) { RoundIcon(R.drawable.ic_fix, highlighted = canFix) }
                }
                if (recognizing) {
                    Busy("Recognizing...", 72.dp, Modifier.weight(1f))
                } else {
                    Control("Record", Modifier.weight(1f), onClick = onRecord) {
                        Icon(painterResource(R.drawable.cracked_disc), null, tint = MaterialTheme.colorScheme.tertiary)
                    }
                }
                CopyButton(state.result.ifEmpty { state.recognized }, enabled = hasText && !recognizing, Modifier.weight(1f))
            }
        }
    }) { low ->
        when {
            recorded -> Track(state, low)
            state.recordingProblem != null -> Placeholder(
                state.recordingProblem, "Press Record to try again",
                (if (low) Modifier else Modifier.weight(1f)).padding(24.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            )
            // Without texts, the placeholder is in the middle of the free space.
            else -> Texts(state, onEdit, { fullScreen = true }, if (low || hasText) Modifier else Modifier.weight(1f))
        }
    }
}

@Composable
private fun Header(
    languages: List<String>,
    language: String?,
    onSelectLanguage: (String?) -> Unit,
    enabled: Boolean,
    onReset: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            leavingTheField(onReset), Modifier.size(48.dp), enabled,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = MaterialTheme.colorScheme.tertiary,
                disabledContentColor = MaterialTheme.colorScheme.outline,
            ),
        ) { Icon(painterResource(R.drawable.ic_reset), "Reset") }
        Box(Modifier.weight(1f), Alignment.Center) {
            if (languages.isNotEmpty()) LanguageButton(languages, language, onSelectLanguage)
        }
        IconButton(onOpenSettings, Modifier.size(48.dp), enabled) { Icon(painterResource(R.drawable.ic_settings), "Settings") }
    }
}

/** Takes the place of the texts. */
@Composable
private fun Placeholder(title: String, hint: String, modifier: Modifier = Modifier) = Column(
    modifier.fillMaxWidth(),
    Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    Alignment.CenterHorizontally,
) {
    Text(
        title,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.headlineSmall,
    )
    Text(
        hint,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** The recording: its time and sound wave. */
@Composable
private fun Track(state: UiState, low: Boolean) {
    Column(
        Modifier.padding(horizontal = 24.dp, vertical = if (low) 8.dp else 24.dp),
        Arrangement.spacedBy(if (low) 4.dp else 12.dp),
        Alignment.CenterHorizontally,
    ) {
        if (!low) Label(if (state.phase == Phase.RECORDING) "Recording" else "Recorded")
        Text(
            "%02d:%02d".format(state.seconds / 60, state.seconds % 60),
            // Digits of equal width, so the time does not shake.
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
        )
        Wave(state.levels, Modifier.fillMaxWidth().height(if (low) 48.dp else 160.dp))
    }
}

/** The newest sound is at the right edge. Bars without sound yet are dots. */
@Composable
private fun Wave(levels: List<Float>, modifier: Modifier) {
    val color = MaterialTheme.colorScheme.tertiary
    val empty = MaterialTheme.colorScheme.outline
    Canvas(modifier) {
        val step = 6.dp.toPx()
        val width = 3.dp.toPx()
        repeat((size.width / step).toInt()) { i ->
            val level = levels.getOrNull(levels.lastIndex - i)
            val x = size.width - step * (i + .5f)
            val half = (level ?: 0f) * (size.height - width) / 2
            drawLine(
                if (level == null) empty else color,
                Offset(x, center.y - half), Offset(x, center.y + half + .1f), // a line without length is not drawn
                width, StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun Texts(state: UiState, onEdit: (String) -> Unit, onFullScreen: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val hasResult = state.result.isNotEmpty()
    val touches = remember { MutableInteractionSource() }
    val focused by touches.collectIsFocusedAsState()
    Column(modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.recognized.isNotEmpty() || hasResult) Label("Recognized")
        BasicTextField(
            state.recognized, onEdit,
            // While empty, it can be tapped anywhere. Only the modifier differs, so typing keeps the focus.
            Modifier.fillMaxWidth().then(if (state.recognized.isEmpty() && !hasResult) Modifier.fillMaxHeight() else Modifier),
            readOnly = state.phase != Phase.IDLE,
            // The newest text is the largest.
            textStyle = if (hasResult) type.bodyLarge.copy(colors.onSurfaceVariant) else type.titleLarge.copy(colors.onBackground),
            cursorBrush = SolidColor(colors.tertiary),
            interactionSource = touches,
        ) { field ->
            Box(contentAlignment = Alignment.Center) {
                if (state.recognized.isEmpty() && !hasResult) {
                    Placeholder("Press Record and speak", "Your text appears here", Modifier.alpha(0.5f))
                }
                Row(Modifier.align(Alignment.TopStart)) {
                    Box(Modifier.weight(1f)) { field() }
                    if (focused && state.phase == Phase.IDLE && state.recognized.isNotEmpty()) {
                        // As high as one line, so the text below does not move. The area that reacts to a tap is larger.
                        Box(Modifier.size(40.dp, 24.dp), Alignment.Center) {
                            IconButton({ onEdit("") }, Modifier.requiredSize(48.dp)) {
                                Icon(painterResource(R.drawable.ic_close), "Clear text", Modifier.size(20.dp), tint = colors.tertiary)
                            }
                        }
                    }
                }
            }
        }
        if (hasResult) {
            CrackLine(Modifier.fillMaxWidth().height(28.dp))
            Column(Modifier.fillMaxWidth().onDoubleTap(onFullScreen), Arrangement.spacedBy(12.dp)) {
                Label("Result")
                SelectionContainer {
                    Text(state.result, Modifier.doubleTapAction("Show full screen", onFullScreen), style = type.titleLarge)
                }
            }
        }
    }
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier.semantics { heading() },
    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f),
    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal),
)

/** As tall as the panel that it replaces, [dockHeight], so Stop appears where Record was. */
@Composable
private fun RecordingSheet(dockHeight: Dp, onCancel: () -> Unit, onStop: () -> Unit) =
    Dock(Modifier.heightIn(min = dockHeight), MaterialTheme.colorScheme.tertiary) {
        Row(Modifier.padding(top = 6.dp)) {
            Control("Cancel", Modifier.weight(1f), onClick = onCancel) {
                Box(Modifier.size(56.dp).border(2.dp, LocalContentColor.current, CircleShape), Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_close), null)
                }
            }
            Control("Stop", Modifier.weight(1f), onClick = onStop) {
                Box(Modifier.size(88.dp).background(LocalContentColor.current, CircleShape), Alignment.Center) {
                    Box(Modifier.size(28.dp).background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(6.dp)))
                }
            }
            Spacer(Modifier.weight(1f))
        }
    }

/** Every button takes the cursor out of the text field. Otherwise the keyboard would come back after the work is done. */
@Composable
private fun leavingTheField(action: () -> Unit): () -> Unit {
    val focus = LocalFocusManager.current
    return { focus.clearFocus(); action() }
}

/** A swipe to the left is a step of 1, to the right of -1. One swipe is one step, however long. Taps still reach the buttons. */
@Composable
private fun Modifier.onSwipe(onStep: (Int) -> Unit): Modifier {
    val haptics = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val step by rememberUpdatedState(onStep)
    return pointerInput(Unit) {
        var moved = 0f
        var done = false
        detectHorizontalDragGestures(onDragStart = { moved = 0f; done = false }) { _, amount ->
            moved += amount
            if (!done && abs(moved) > 32.dp.toPx()) {
                done = true
                focus.clearFocus()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                step(if (moved < 0) 1 else -1)
            }
        }
    }
}

/** A large button with its name below. */
@Composable
private fun Control(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
    face: @Composable () -> Unit,
) = ControlLayout(
    label,
    modifier.clip(RoundedCornerShape(24.dp)).clickable(enabled, role = Role.Button, onClick = leavingTheField(onClick)),
    enabled,
    face = face,
)

/** Takes the place of a [Control] while its work is running. */
@Composable
private fun Busy(label: String, size: Dp, modifier: Modifier) =
    ControlLayout(label, modifier, labelModifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        CircularProgressIndicator(
            Modifier.size(size),
            color = MaterialTheme.colorScheme.tertiary,
            trackColor = MaterialTheme.colorScheme.secondaryContainer,
        )
    }

@Composable
private fun ControlLayout(
    label: String,
    modifier: Modifier,
    enabled: Boolean = true,
    labelModifier: Modifier = Modifier,
    face: @Composable () -> Unit,
) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.height(88.dp), Alignment.BottomCenter) {
        if (enabled) face() else Disabled(face)
    }
    Text(
        label,
        labelModifier.padding(vertical = 8.dp),
        color = if (enabled) LocalContentColor.current else MaterialTheme.colorScheme.outline,
        textAlign = TextAlign.Center,
        // A long language name must not change the height of the panel.
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.labelMedium,
    )
}

@Composable
private fun Disabled(face: @Composable () -> Unit) = CompositionLocalProvider(
    LocalContentColor provides MaterialTheme.colorScheme.outline, content = face,
)

@Composable
private fun RoundIcon(@DrawableRes icon: Int, highlighted: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(56.dp).background(colors.secondaryContainer, CircleShape)
            .then(if (highlighted) Modifier.border(2.dp, colors.tertiary, CircleShape) else Modifier),
        Alignment.Center,
    ) { Icon(painterResource(icon), null) }
}

/** Copies [text]: the result, or the recognized text while there is no result. */
@Composable
private fun CopyButton(text: String, enabled: Boolean, modifier: Modifier) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Control("Copy", modifier, enabled, onClick = {
        scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Text", text))) }
    }) { RoundIcon(R.drawable.ic_copy) }
}

/** Shows the language to translate into and opens the list of them. It looks smaller than the area that reacts to a tap. */
@Composable
private fun LanguageButton(languages: List<String>, current: String?, onSelect: (String?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    // The same width for every language, and wider with a larger system font.
    val width = with(LocalDensity.current) { 200.sp.toDp() }
    Box {
        Surface(
            leavingTheField { open = true }, Modifier.width(width),
            shape = pieceShape(), color = colors.secondaryContainer, contentColor = colors.onSecondaryContainer,
        ) {
            Row(
                Modifier.heightIn(min = 36.dp).padding(horizontal = 12.dp),
                Arrangement.spacedBy(6.dp),
                Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_language), "Translation language", Modifier.size(18.dp))
                Text(
                    current ?: NO_TRANSLATION, Modifier.weight(1f), textAlign = TextAlign.Center,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium,
                )
                Icon(painterResource(R.drawable.ic_expand), null, Modifier.size(18.dp), tint = colors.tertiary)
            }
        }
        DropdownMenu(open, { open = false }, shape = pieceShape(), containerColor = colors.surface) {
            (listOf(null) + languages).forEach { language ->
                DropdownMenuItem(
                    { Text(language ?: NO_TRANSLATION, style = MaterialTheme.typography.labelLarge) },
                    { onSelect(language); open = false },
                    Modifier.semantics { selected = language == current },
                    colors = MenuDefaults.itemColors(textColor = if (language == current) colors.tertiary else colors.onSurface),
                )
            }
        }
    }
}

/** A problem to show just above the controls, with the button that solves it. Screen readers announce it. */
@Composable
private fun Notice(text: String, action: String? = null, onAction: () -> Unit = {}) = Surface(
    Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    shape = pieceShape(),
    color = MaterialTheme.colorScheme.inverseSurface,
    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            Modifier.weight(1f).padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
        )
        if (action != null) {
            TextButton(onAction, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.inversePrimary)) {
                Text(action, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
