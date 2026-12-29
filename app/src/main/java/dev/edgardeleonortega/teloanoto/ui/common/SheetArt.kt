package dev.edgardeleonortega.teloanoto.ui.common

import dev.edgardeleonortega.teloanoto.domain.NoteType

/** Paints a rectangle of cells, 0xAARRGGBB. */
fun interface CellPainter {
    fun rect(x: Int, y: Int, width: Int, height: Int, color: Long)
}

/** Cells taken by the frame on each side. */
class SheetInsets(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * Pixel art backgrounds, one per note type. Drawn cell by cell instead of using images so the
 * frames keep their proportions at any size. No Compose in here, just cells.
 *
 * The frame doesn't change at night, only the paper gets darker.
 */
object SheetArt {
    private const val INK = 0xFF1B1B1F
    private const val WHITE = 0xFFFFFFFF
    private const val STEEL = 0xFFA1A1AA
    private const val STEEL_LIGHT = 0xFFD4D4D8
    private const val STEEL_DARK = 0xFF62626B
    private const val GOLD = 0xFFF6C445
    private const val GOLD_LIGHT = 0xFFFFE68F
    private const val GOLD_DARK = 0xFFEA8C2E
    private const val RED = 0xFFE5484D
    private const val RED_LIGHT = 0xFFFF9C9C
    private const val RED_DARK = 0xFFA3262B

    fun insets(type: NoteType): SheetInsets = when (type) {
        NoteType.NOTE -> SheetInsets(left = 5, top = 12, right = 6, bottom = 11)
        NoteType.TASKS -> SheetInsets(left = 5, top = 12, right = 6, bottom = 10)
        NoteType.REMINDER -> SheetInsets(left = 6, top = 11, right = 6, bottom = 13)
        NoteType.SHOPPING -> SheetInsets(left = 6, top = 12, right = 6, bottom = 9)
        NoteType.DIARY -> SheetInsets(left = 12, top = 5, right = 7, bottom = 11)
        NoteType.PASSWORDS -> SheetInsets(left = 7, top = 7, right = 7, bottom = 13)
    }

    /** ARGB, one pixel per cell. */
    fun render(type: NoteType, cols: Int, rows: Int, night: Boolean): IntArray {
        val pixels = IntArray(cols * rows)
        draw(type, cols, rows, night) { x, y, width, height, color ->
            val from = x.coerceIn(0, cols)
            val to = (x + width).coerceIn(from, cols)
            for (row in y.coerceAtLeast(0) until (y + height).coerceAtMost(rows)) {
                pixels.fill(color.toInt(), row * cols + from, row * cols + to)
            }
        }
        return pixels
    }

    private fun draw(type: NoteType, cols: Int, rows: Int, night: Boolean, painter: CellPainter) {
        // Too small for the frame, e.g. a short window with the keyboard open.
        if (cols < 40 || rows < 26) return
        when (type) {
            NoteType.NOTE -> painter.stickyNote(cols, rows, night)
            NoteType.TASKS -> painter.planner(cols, rows, night)
            NoteType.REMINDER -> painter.scroll(cols, rows, night)
            NoteType.SHOPPING -> painter.clipboard(cols, rows, night)
            NoteType.DIARY -> painter.journal(cols, rows, night)
            NoteType.PASSWORDS -> painter.safe(cols, rows, night)
        }
    }

    /** Rectangle with stepped corners. */
    private fun CellPainter.rounded(x: Int, y: Int, w: Int, h: Int, color: Long, corner: Int = 2) {
        for (i in 0 until corner) {
            val inset = corner - i
            rect(x + inset, y + i, w - 2 * inset, 1, color)
            rect(x + inset, y + h - 1 - i, w - 2 * inset, 1, color)
        }
        rect(x, y + corner, w, h - 2 * corner, color)
    }

    /** Free note: yellow sticky note with a pushpin. */
    private fun CellPainter.stickyNote(cols: Int, rows: Int, night: Boolean) {
        val paper = if (night) 0xFF453B1C else 0xFFFFE68F
        val glue = if (night) 0xFF5A4C20 else GOLD
        val light = if (night) 0xFF54481F else 0xFFFFF3C4
        val shadow = if (night) 0xFF10121D else 0xFFDDD2B8
        val top = 3
        val right = cols - 1
        val bottom = rows - 2
        val fold = 9

        rect(3, top + 3, cols - 3, rows - top - 3 - fold, shadow)
        rect(3, rows - fold, cols - 3 - fold, fold, shadow)

        rect(0, top, right, bottom - top - fold, INK)
        rect(1, top + 1, right - 2, bottom - top - fold - 1, paper)
        // Folded corner, cut one cell per row.
        for (i in 0 until fold) {
            rect(0, bottom - fold + i, right - i, 1, INK)
            rect(1, bottom - fold + i, right - i - 2, 1, paper)
        }
        rect(0, bottom - 1, right - fold + 1, 1, INK)
        rect(1, top + 1, right - 2, 5, glue)
        rect(1, top + 6, 1, bottom - top - 8, light)
        rect(1, bottom - 2, right - fold - 1, 1, glue)
        // The flap.
        for (i in 0 until fold) {
            rect(right - fold, bottom - fold + i, fold - i, 1, INK)
            if (i in 1 until fold - 1) rect(right - fold + 1, bottom - fold + i, fold - i - 2, 1, light)
        }

        // Pushpin
        val x = cols / 2 - 4
        rect(x + 3, 9, 2, 2, INK)
        rounded(x, 0, 8, 9, INK, corner = 2)
        rounded(x + 1, 1, 6, 7, 0xFF2FA4D6, corner = 1)
        rect(x + 2, 1, 3, 1, 0xFFB5E3FD)
        rect(x + 2, 2, 1, 2, 0xFFB5E3FD)
        rect(x + 1, 5, 6, 1, 0xFF1C6EA4)
        rect(x + 2, 7, 4, 1, 0xFF1C6EA4)
    }

    /** Tasks: spiral planner with squared paper and a pencil. */
    private fun CellPainter.planner(cols: Int, rows: Int, night: Boolean) {
        val paper = if (night) 0xFF1F2E30 else 0xFFFBFDF8
        val lines = if (night) 0xFF294042 else 0xFFDDEEDF
        val green = 0xFF3DB05C
        val greenDark = 0xFF23793D
        val greenLight = 0xFF93E2A4

        rounded(0, 3, cols, rows - 3, INK)
        rounded(1, 4, cols - 2, rows - 5, green)
        rect(3, 4, cols - 6, 1, greenLight)
        rect(1, 6, 1, rows - 9, greenLight)
        rect(cols - 2, 6, 1, rows - 9, greenDark)
        rect(3, rows - 2, cols - 6, 1, greenDark)

        val bottom = rows - 9
        rect(3, 9, cols - 6, bottom - 8, INK)
        rect(4, 10, cols - 8, bottom - 10, paper)
        for (y in 15 until bottom step 6) rect(4, y, cols - 8, 1, lines)
        for (x in 9 until cols - 4 step 6) rect(x, 10, 1, bottom - 10, lines)

        // Rings, evenly spread
        val rings = (cols - 12) / 10
        for (i in 0..rings) {
            val x = 5 + i * (cols - 13) / rings
            rect(x, 0, 3, 11, INK)
            rect(x + 1, 1, 1, 9, STEEL_LIGHT)
            rect(x + 1, 7, 1, 3, STEEL)
        }

        // Pencil
        val length = (cols / 2).coerceAtMost(44)
        val x = (cols - length) / 2
        val y = rows - 7
        rect(x, y, length - 5, 5, INK)
        rect(x + length - 5, y + 1, 3, 3, INK)
        rect(x + length - 2, y + 2, 2, 1, INK)
        rect(x + 1, y + 1, 4, 3, 0xFFFF9C9C)
        rect(x + 5, y + 1, 2, 3, STEEL_LIGHT)
        rect(x + 7, y + 1, length - 13, 3, GOLD)
        rect(x + 7, y + 1, length - 13, 1, GOLD_LIGHT)
        rect(x + 7, y + 3, length - 13, 1, GOLD_DARK)
        rect(x + length - 6, y + 1, 1, 3, 0xFFF5D3A8)
        rect(x + length - 5, y + 2, 3, 1, 0xFFF5D3A8)
    }

    /** Reminder: parchment on navy rods with a wax seal. */
    private fun CellPainter.scroll(cols: Int, rows: Int, night: Boolean) {
        val paper = if (night) 0xFF3B3226 else 0xFFFBE7B2
        val shade = if (night) 0xFF2F271D else 0xFFEBCB85
        val edge = if (night) 0xFF8A6A3C else 0xFF7A4E22
        val fray = intArrayOf(0, 0, 1, 1, 0, 1, 2, 2, 1, 0, 0, 1, 0, 2, 1, 1)

        val top = 7
        val bottom = rows - 9
        for (y in top until bottom) {
            val left = 3 + fray[(y / 2) % fray.size]
            val right = cols - 3 - fray[(y / 2 + 7) % fray.size]
            rect(left - 1, y, right - left + 2, 1, edge)
            rect(left, y, right - left, 1, shade)
            rect(left + 2, y, right - left - 4, 1, paper)
        }
        // Shadow of the rod
        rect(6, top, cols - 12, 1, shade)
        rect(6, bottom - 1, cols - 12, 1, shade)
        // Age marks near the edges
        for (i in 0 until (bottom - top) / 14) {
            val y = top + 8 + i * 14
            if (i % 2 == 0) rect(6, y, 2, 1, shade) else rect(cols - 9, y, 3, 1, shade)
            if (i % 3 == 1) rect(cols - 7, y + 4, 1, 2, shade)
        }
        rod(1, cols)
        rod(rows - 9, cols)

        // Wax seal
        val sx = cols - 21
        val sy = rows - 12
        rounded(sx, sy, 12, 12, INK, corner = 3)
        rounded(sx + 1, sy + 1, 10, 10, RED, corner = 3)
        rect(sx + 3, sy + 2, 4, 1, RED_LIGHT)
        rect(sx + 2, sy + 3, 1, 3, RED_LIGHT)
        rect(sx + 5, sy + 9, 4, 1, RED_DARK)
        rect(sx + 9, sy + 5, 1, 3, RED_DARK)
        // Bell on the seal
        rect(sx + 5, sy + 3, 2, 1, RED_DARK)
        rect(sx + 4, sy + 4, 4, 3, RED_DARK)
        rect(sx + 3, sy + 7, 6, 1, RED_DARK)
    }

    private fun CellPainter.rod(y: Int, cols: Int) {
        rect(3, y, cols - 6, 7, INK)
        rect(3, y + 1, cols - 6, 5, 0xFF2D3557)
        rect(3, y + 1, cols - 6, 1, 0xFF6CC6FF)
        rect(3, y + 2, cols - 6, 1, 0xFF1C6EA4)
        for (x in intArrayOf(0, cols - 7)) {
            rounded(x, y - 1, 7, 9, INK, corner = 1)
            rect(x + 1, y, 5, 7, GOLD)
            rect(x + 1, y, 5, 1, GOLD_LIGHT)
            rect(x + 1, y + 1, 1, 4, GOLD_LIGHT)
            rect(x + 1, y + 6, 5, 1, GOLD_DARK)
            rect(x + 3, y + 1, 1, 5, GOLD_DARK)
        }
    }

    /** Shopping: store receipt on a clipboard. */
    private fun CellPainter.clipboard(cols: Int, rows: Int, night: Boolean) {
        val paper = if (night) 0xFF29304A else 0xFFFFFDF7
        val shade = if (night) 0xFF20263C else 0xFFE1E4DC
        val wood = 0xFFB9783F

        rounded(0, 3, cols, rows - 3, INK)
        rounded(1, 4, cols - 2, rows - 5, wood)
        rect(3, 4, cols - 6, 1, 0xFFDDA268)
        rect(1, 6, 1, rows - 9, 0xFFDDA268)
        rect(3, rows - 2, cols - 6, 1, 0xFF8B5A2B)
        rect(cols - 2, 6, 1, rows - 9, 0xFF8B5A2B)
        // Wood grain around the paper
        for (y in 9 until rows - 6 step 9) {
            rect(2, y, 1, 4, 0xFF8B5A2B)
            rect(cols - 3, y + 4, 1, 4, 0xFFDDA268)
        }
        for (x in 6 until cols - 12 step 13) rect(x, rows - 3, 6, 1, 0xFF8B5A2B)

        // Paper, the last rows make the teeth
        val end = rows - 8
        rect(3, 6, cols - 6, end - 6, INK)
        rect(4, 7, cols - 8, end - 7, paper)
        rect(cols - 6, 7, 2, end - 7, shade)
        rect(4, 7, cols - 8, 2, shade)
        for (x in 3 until cols - 3) {
            // Distance to the nearest tooth tip, the pattern is 6 cells wide.
            val depth = 3 - minOf((x - 3) % 6, 5 - (x - 3) % 6)
            rect(x, end, 1, 4 - depth, INK)
            if (x > 3 && x < cols - 4) rect(x, end, 1, 3 - depth, if (x >= cols - 6) shade else paper)
        }

        // Clip
        val w = (cols / 3).coerceIn(18, 34) / 2 * 2
        val x = (cols - w) / 2
        val tab = w / 2 / 2 * 2
        val tx = (cols - tab) / 2
        rounded(tx, 0, tab, 6, INK, corner = 1)
        rect(tx + 1, 1, tab - 2, 4, STEEL)
        rect(tx + 1, 1, tab - 2, 1, STEEL_LIGHT)
        rect(tx + tab / 2 - 2, 2, 4, 2, INK)
        rounded(x, 4, w, 7, INK, corner = 1)
        rect(x + 1, 5, w - 2, 5, RED)
        rect(x + 1, 5, w - 2, 1, RED_LIGHT)
        rect(x + 1, 9, w - 2, 1, RED_DARK)
        rect(x + 3, 7, 1, 1, INK)
        rect(x + w - 4, 7, 1, 1, INK)
    }

    /** Diary: leather journal with gold corners and a ribbon. */
    private fun CellPainter.journal(cols: Int, rows: Int, night: Boolean) {
        val paper = if (night) 0xFF2C2622 else 0xFFFFFAEC
        val stack = if (night) 0xFF443A32 else 0xFFE4D9C0
        val cover = 0xFF8F4E2C
        val coverDark = 0xFF5F301B
        val coverLight = 0xFFBF7B4E
        val bottom = rows - 5

        // Ribbon
        val rx = cols - 20
        rect(rx, bottom - 1, 6, 5, INK)
        rect(rx, bottom + 4, 3, 1, INK)
        rect(rx + 4, bottom + 4, 2, 1, INK)
        rect(rx + 1, bottom - 1, 4, 4, RED)
        rect(rx + 1, bottom - 1, 1, 4, RED_LIGHT)
        rect(rx + 1, bottom + 3, 1, 1, RED)
        rect(rx + 4, bottom + 3, 1, 1, RED_DARK)

        rounded(0, 0, cols, bottom, INK)
        rounded(1, 1, cols - 2, bottom - 2, cover)
        rect(3, 1, cols - 6, 1, coverLight)
        rect(3, bottom - 2, cols - 6, 1, coverDark)
        rect(cols - 2, 3, 1, bottom - 6, coverDark)
        // Spine and stitches
        rect(1, 3, 6, bottom - 6, coverDark)
        rect(2, 2, 5, 1, coverDark)
        rect(2, bottom - 3, 5, 1, coverDark)
        for (y in 5 until bottom - 6 step 6) rect(3, y, 1, 3, 0xFFF0CF9A)
        // Worn spots
        for (y in 12 until bottom - 12 step 11) {
            rect(5, y, 1, 1, cover)
            rect(2, y + 5, 1, 2, cover)
            rect(cols - 3, y + 3, 1, 2, coverLight)
        }
        for (x in 14 until cols - 14 step 17) rect(x, bottom - 3, 4, 1, coverLight)
        for (y in intArrayOf(9, bottom - 13)) {
            rect(1, y, 6, 3, GOLD)
            rect(1, y, 6, 1, GOLD_LIGHT)
            rect(1, y + 2, 6, 1, GOLD_DARK)
        }

        // Pages, the open one and the pile below
        rect(7, 3, cols - 11, bottom - 6, INK)
        rect(8, 4, cols - 13, bottom - 8, stack)
        rect(cols - 7, 4, 1, bottom - 9, INK)
        rect(8, bottom - 6, cols - 14, 1, INK)
        rect(8, 4, cols - 15, bottom - 10, paper)
        // Shadow next to the spine
        rect(8, 4, 1, bottom - 10, stack)

        // Gold corners
        for (i in 0 until 6) {
            rect(cols - 2 - (6 - i), 1 + i, if (i < 2) 6 - i - (2 - i) + 1 else 6 - i + 1, 1, if (i == 0) GOLD_LIGHT else GOLD)
            rect(cols - 2 - (6 - i), bottom - 2 - i, if (i < 2) 6 - i - (2 - i) + 1 else 6 - i + 1, 1, if (i == 0) GOLD_DARK else GOLD)
        }
    }

    /** Passwords: steel safe with a combination dial. */
    private fun CellPainter.safe(cols: Int, rows: Int, night: Boolean) {
        val panel = if (night) 0xFF20263C else 0xFFE8EDF3
        val panelShade = if (night) 0xFF171B2C else 0xFFC6CFDB

        val bottom = rows - 3
        // Feet
        for (x in intArrayOf(6, cols - 16)) {
            rect(x, bottom - 1, 10, 4, INK)
            rect(x + 1, bottom, 8, 2, STEEL_DARK)
        }
        rounded(0, 0, cols, bottom, INK)
        rounded(1, 1, cols - 2, bottom - 2, STEEL)
        rect(3, 1, cols - 6, 1, WHITE)
        rect(1, 3, 1, bottom - 6, STEEL_LIGHT)
        rect(3, bottom - 2, cols - 6, 1, STEEL_DARK)
        rect(cols - 2, 3, 1, bottom - 6, STEEL_DARK)

        rect(5, 5, cols - 10, bottom - 14, INK)
        rect(6, 6, cols - 12, bottom - 16, panel)
        rect(6, 6, cols - 12, 1, panelShade)
        rect(6, 6, 1, bottom - 16, panelShade)

        // Rivets, evenly spread
        val across = (cols - 10) / 12
        for (i in 0..across) rivet(3 + i * (cols - 8) / across, 2)
        val down = ((bottom - 20) / 14).coerceAtLeast(1)
        for (i in 1..down) {
            val y = 2 + i * (bottom - 14) / down
            rivet(2, y)
            rivet(cols - 4, y)
        }
        // Hinges
        for (y in intArrayOf(bottom / 4, bottom - 9 - bottom / 4)) {
            rect(0, y, 5, 7, INK)
            rect(0, y + 1, 4, 5, GOLD)
            rect(0, y + 1, 4, 1, GOLD_LIGHT)
            rect(0, y + 5, 4, 1, GOLD_DARK)
        }

        // Dial and handle
        val cx = cols / 2
        val y = bottom - 10
        rect(cx - 14, y + 3, 28, 3, INK)
        rect(cx - 13, y + 4, 26, 1, GOLD)
        rounded(cx - 5, y - 1, 10, 11, INK, corner = 3)
        rounded(cx - 4, y, 8, 9, STEEL_DARK, corner = 2)
        rect(cx - 2, y, 4, 1, STEEL_LIGHT)
        rect(cx - 1, y + 1, 2, 3, RED)
        rect(cx - 1, y + 4, 2, 1, WHITE)
        rect(cx - 3, y + 4, 1, 1, WHITE)
        rect(cx + 2, y + 4, 1, 1, WHITE)
        rect(cx - 1, y + 7, 2, 1, WHITE)
    }

    private fun CellPainter.rivet(x: Int, y: Int) {
        rect(x, y, 2, 2, STEEL_DARK)
        rect(x, y, 1, 1, WHITE)
    }
}
