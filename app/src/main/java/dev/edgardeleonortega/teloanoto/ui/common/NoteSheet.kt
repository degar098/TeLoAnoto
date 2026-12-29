package dev.edgardeleonortega.teloanoto.ui.common

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import dev.edgardeleonortega.teloanoto.domain.NoteType
import kotlin.math.ceil

/** Size of one drawn pixel, large in the editor and small on the cards. */
val EditorCell = 4.dp
val CardCell = 2.dp

/** [content] on the background of the note's type, see [SheetArt]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteSheet(
    type: NoteType,
    cell: Dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    val night = isSystemInDarkTheme()
    // Whole screen pixels, or gaps show up between cells.
    val cellPx = with(LocalDensity.current) { cell.roundToPx() }.coerceAtLeast(1)
    val inset = with(LocalDensity.current) { cellPx.toDp() }
    val insets = SheetArt.insets(type)
    Column(
        modifier = modifier
            .then(if (onClick != null) Modifier.combinedClickable(onLongClick = onLongClick, onClick = onClick) else Modifier)
            // Painted once into a tiny bitmap (one pixel per cell) and scaled up. Drawing the cells
            // directly meant hundreds of rectangles on every cursor blink.
            .drawWithCache {
                val cols = (size.width / cellPx).toInt()
                val rows = (size.height / cellPx).toInt()
                val left = ((size.width - cols * cellPx) / 2).toInt()
                val image = if (cols > 0 && rows > 0) {
                    Bitmap.createBitmap(SheetArt.render(type, cols, rows, night), cols, rows, Bitmap.Config.ARGB_8888).asImageBitmap()
                } else {
                    null
                }
                onDrawBehind {
                    if (image != null) {
                        drawImage(
                            image = image,
                            dstOffset = IntOffset(left, 0),
                            dstSize = IntSize(cols * cellPx, rows * cellPx),
                            // No smoothing.
                            filterQuality = FilterQuality.None,
                        )
                    }
                }
            }
            .padding(
                start = inset * insets.left,
                top = inset * insets.top,
                end = inset * insets.right,
                bottom = inset * insets.bottom,
            ),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

/** A bit more than the font's own line height. */
val TextStyle.ruledHeight: TextUnit get() = lineHeight * (4f / 3f)

/** Lines exactly [lineHeight] tall, to sit on [ruledLines]. */
fun TextStyle.ruled(lineHeight: TextUnit): TextStyle = copy(
    lineHeight = lineHeight,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** Drawn with the text, not the background, so they scroll along. */
@Composable
fun Modifier.ruledLines(lineHeight: TextUnit): Modifier {
    val color = if (isSystemInDarkTheme()) Color(0xFF4A5378) else Color(0xFFB5D3E8)
    return drawBehind {
        // Text rounds its line height up to whole pixels.
        val step = ceil(lineHeight.toPx())
        val thickness = 1.5.dp.toPx()
        var y = step
        while (y <= size.height) {
            drawRect(color, topLeft = Offset(0f, y - thickness), size = Size(size.width, thickness))
            y += step
        }
    }
}
