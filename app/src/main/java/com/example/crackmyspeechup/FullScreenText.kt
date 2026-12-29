package com.example.crackmyspeechup

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

private const val MIN_SIZE = 12
private const val FIT_SIZE = 36
private const val MAX_SIZE = 72
private const val STEP = 3

/**
 * Only the text, to show it to someone, as large as fits the screen. The buttons change the size. What does not fit then,
 * scrolls. A double tap on the text or Back closes it.
 */
@Composable
internal fun FullScreenText(text: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onClose)
    HideStatusBar()
    var steps by rememberSaveable { mutableIntStateOf(0) }
    Column(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        var size by remember { mutableIntStateOf(FIT_SIZE) }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().onDoubleTap(onClose), Alignment.Center) {
            val measurer = rememberTextMeasurer(cacheSize = 0)
            val base = MaterialTheme.typography.headlineSmall
            fun style(size: Int) = base.copy(fontSize = size.sp, lineHeight = 1.25.em)
            val space = with(LocalDensity.current) {
                Constraints(maxWidth = (maxWidth - 48.dp).roundToPx(), maxHeight = (maxHeight - 32.dp).roundToPx())
            }
            val fitting = remember(text, space, base, measurer) {
                (FIT_SIZE downTo MIN_SIZE).firstOrNull {
                    measurer.measure(text, style(it), constraints = Constraints(maxWidth = space.maxWidth)).size.height <= space.maxHeight
                } ?: MIN_SIZE
            }
            val shown = (fitting + steps * STEP).coerceIn(MIN_SIZE, MAX_SIZE)
            SideEffect { size = shown }
            Text(
                text,
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)
                    .doubleTapAction("Close full screen", onClose),
                textAlign = if (fitting == FIT_SIZE) TextAlign.Center else TextAlign.Start, // long text reads better from the edge
                style = style(shown),
            )
        }
        Row(Modifier.fillMaxWidth(), Arrangement.Center) {
            SizeButton("A\u2212", "Smaller text", size > MIN_SIZE) { steps-- }
            SizeButton("A+", "Larger text", size < MAX_SIZE) { steps++ }
        }
    }
}

@Composable
private fun SizeButton(text: String, description: String, enabled: Boolean, onClick: () -> Unit) = TextButton(
    onClick, enabled = enabled,
    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
) { Text(text, Modifier.semantics { contentDescription = description }, style = MaterialTheme.typography.labelLarge) }

@Composable
private fun HideStatusBar() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.hide(WindowInsetsCompat.Type.statusBars())
        onDispose { bars.show(WindowInsetsCompat.Type.statusBars()) }
    }
}

/** Sees touches before the children do: selectable text would take the second tap to select a word. */
internal fun Modifier.onDoubleTap(action: () -> Unit) = pointerInput(action) {
    awaitEachGesture {
        val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val up = waitForUpOrCancellation(PointerEventPass.Initial) ?: return@awaitEachGesture
        if (up.uptimeMillis - first.uptimeMillis > viewConfiguration.longPressTimeoutMillis) return@awaitEachGesture
        val second = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        } ?: return@awaitEachGesture
        second.consume()
        waitForUpOrCancellation(PointerEventPass.Initial)?.let { it.consume(); action() }
    }
}

/** The same as a double tap, for screen readers. */
internal fun Modifier.doubleTapAction(label: String, action: () -> Unit) =
    semantics { customActions = listOf(CustomAccessibilityAction(label) { action(); true }) }
