package com.example.crackmyspeechup

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Horizontal positions are fractions of the width, vertical ones are dp. */
private val PANEL_EDGE = listOf(
    0f to 40, .09f to 30, .13f to 46, .2f to 18, .27f to 52, .33f to 8, .41f to 56, .47f to 24,
    .53f to 44, .61f to 4, .67f to 50, .74f to 28, .8f to 46, .88f to 22, .94f to 38, 1f to 30,
)

/** The lowest point of the crack along the top of [CrackedTop]. Content starts below it. */
internal val CRACK_DEPTH = 56.dp

internal object CrackedTop : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Generic(Path().apply {
        moveTo(0f, size.height)
        PANEL_EDGE.forEach { (x, y) -> lineTo(x * size.width, y * density.density) }
        lineTo(size.width, size.height)
        close()
    })
}

internal enum class Piece { WHOLE, LEFT, RIGHT }

/** Neighbors in a row have small corners between them, so together they look like one button. */
internal fun pieceShape(piece: Piece = Piece.WHOLE): Shape {
    val left = if (piece == Piece.WHOLE || piece == Piece.LEFT) 12.dp else 4.dp
    val right = if (piece == Piece.WHOLE || piece == Piece.RIGHT) 12.dp else 4.dp
    return RoundedCornerShape(left, right, right, left)
}

/** A row of a [Piece.LEFT] and a [Piece.RIGHT]. */
@Composable
internal fun Pieces(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier, Arrangement.spacedBy(4.dp), content = content)

/** [action] makes it clickable. It comes after the clip, so only the shape itself reacts. */
@Composable
internal fun WideButton(
    text: String,
    main: Boolean,
    modifier: Modifier,
    action: Modifier,
    shape: Shape = pieceShape(),
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier.clip(shape).then(action),
        shape = shape,
        color = if (main && enabled) colors.primary else colors.secondaryContainer,
        contentColor = if (!enabled) colors.outline else if (main) colors.onPrimary else colors.onSecondaryContainer,
    ) {
        Box(Modifier.heightIn(min = 40.dp).padding(horizontal = 16.dp), Alignment.Center) {
            val style = MaterialTheme.typography.titleSmall
            Text(
                text,
                autoSize = TextAutoSize.StepBased(8.sp, style.fontSize), // fits a narrow piece with a large system font
                maxLines = 1,
                style = style,
            )
        }
    }
}

/** A thin crack between two texts. */
@Composable
internal fun CrackLine(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.tertiary
    Canvas(modifier) {
        val points = listOf(0f to 0, .24f to 0, .28f to -7, .32f to 9, .36f to -5, .39f to 4, .42f to 0, 1f to 0)
        val path = Path()
        points.forEachIndexed { i, (x, y) ->
            val at = center.y + y.dp.toPx()
            if (i == 0) path.moveTo(0f, at) else path.lineTo(x * size.width, at)
        }
        drawPath(path, color, style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Miter))
    }
}
