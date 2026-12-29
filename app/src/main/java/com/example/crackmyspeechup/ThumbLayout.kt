package com.example.crackmyspeechup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Content on top, controls at the bottom within thumb reach. In a low window (split screen, or the keyboard is open) they
 * scroll together. Only modifiers differ between the two, so a text field keeps its focus when the keyboard opens.
 * [header] stays above the content while it scrolls. [cracked] must be the same as in the [Dock] of the controls.
 */
@Composable
internal fun ThumbLayout(
    modifier: Modifier,
    cracked: Boolean = true,
    header: @Composable () -> Unit,
    controls: @Composable ColumnScope.(low: Boolean) -> Unit,
    content: @Composable ColumnScope.(low: Boolean) -> Unit,
) = BoxWithConstraints(modifier.fillMaxSize()) {
    val low = maxHeight < 480.dp
    val overlap = if (cracked && !low) CRACK_DEPTH else 0.dp
    val scroll = rememberScrollState()
    // The color of the header continues under the system status bar.
    Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.safeDrawing).background(MaterialTheme.colorScheme.surface))
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .then(if (low) Modifier.verticalScroll(scroll) else Modifier),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(if (low) Modifier else Modifier.weight(1f)) {
            Surface(Modifier.fillMaxWidth()) {
                Box(
                    Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .heightIn(min = 56.dp).padding(horizontal = 12.dp),
                    Alignment.Center,
                ) { header() }
            }
            Column(
                (if (low) Modifier else Modifier.weight(1f).verticalScroll(scroll)).fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .padding(bottom = overlap),
            ) { content(low) }
        }
        Column(Modifier.coverAbove(overlap)) { controls(low) }
    }
}

/** Reaches [height] over what is above, so that it stays visible between the teeth of [CrackedTop]. */
private fun Modifier.coverAbove(height: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val covered = height.roundToPx()
    layout(placeable.width, placeable.height - covered) { placeable.place(0, -covered) }
}

/** The panel with controls. Its color continues under the system navigation bar. */
@Composable
internal fun Dock(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    cracked: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) = Surface(modifier, shape = if (cracked) CrackedTop else RectangleShape, color = color) {
    Column(
        Modifier.fillMaxWidth().dockInsets().padding(start = 16.dp, top = if (cracked) CRACK_DEPTH else 12.dp, end = 16.dp),
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
private fun Modifier.dockInsets() = windowInsetsPadding(
    WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
).padding(bottom = 12.dp)
