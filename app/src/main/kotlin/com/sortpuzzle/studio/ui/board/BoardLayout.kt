package com.sortpuzzle.studio.ui.board

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.ceil

/**
 * Pixel geometry of the board. Tries every sensible number of rows and keeps the one with the
 * largest items, so the same code fits a small phone, a tablet and landscape.
 */
class BoardLayout private constructor(
    val itemSize: Float,
    /** Body of each container, by index. */
    val bodies: List<Rect>,
    /** Generous touch area of each container; neighbours touch but never overlap. */
    val cells: List<Rect>,
) {
    val base: Float get() = itemSize * BASE

    /** Top-left corner of the item in [slot] (0 = bottom) of container [index]. */
    fun slot(index: Int, slot: Int): Offset {
        val body = bodies[index]
        return Offset(
            body.center.x - itemSize / 2,
            body.bottom - itemSize * (BASE * FLOOR + 1f) - slot * itemSize * STEP,
        )
    }

    fun containerAt(position: Offset): Int? = cells.indexOfFirst { it.contains(position) }.takeIf { it >= 0 }

    companion object {
        /** Items overlap a little, like fruit in a basket. */
        const val STEP = .88f
        private const val BODY_WIDTH = 1.2f
        private const val BASE = .3f
        /** How much of the base lies below the lowest item. */
        private const val FLOOR = .55f
        private const val HEADROOM = .16f
        private const val GAP_X = .28f
        /** Space above each row for lifted items, and below it for badges on the base. */
        private const val GAP_Y = .76f
        private const val BELOW = .22f

        private fun bodyHeight(capacity: Int) = BASE * FLOOR + 1f + (capacity - 1) * STEP + HEADROOM

        fun compute(width: Float, height: Float, capacities: List<Int>, maxItemSize: Float): BoardLayout {
            val count = capacities.size
            val rowHeight = bodyHeight(capacities.maxOrNull() ?: 1) + GAP_Y
            fun columns(rows: Int) = ceil(count / rows.toFloat()).toInt()
            fun sizeFor(rows: Int) = minOf(
                width / (columns(rows) * (BODY_WIDTH + GAP_X)),
                height / (rows * rowHeight),
            )
            val rows = (1..count.coerceIn(1, 5)).maxByOrNull(::sizeFor) ?: 1
            val item = sizeFor(rows).coerceAtMost(maxItemSize).coerceAtLeast(1f)

            val cellWidth = item * (BODY_WIDTH + GAP_X)
            val cellHeight = item * rowHeight
            val top = (height - rows * cellHeight) / 2
            val bodies = mutableListOf<Rect>()
            val cells = mutableListOf<Rect>()
            // Full rows first, so a shorter last row is centred below them.
            val perRow = columns(rows)
            capacities.forEachIndexed { index, capacity ->
                val row = index / perRow
                val inRow = minOf(perRow, count - row * perRow)
                val left = (width - inRow * cellWidth) / 2 + (index % perRow) * cellWidth
                val bottom = top + (row + 1) * cellHeight
                cells += Rect(left, bottom - cellHeight, left + cellWidth, bottom)
                val floor = bottom - item * BELOW
                bodies += Rect(
                    left + item * GAP_X / 2, floor - item * bodyHeight(capacity),
                    left + cellWidth - item * GAP_X / 2, floor,
                )
            }
            return BoardLayout(item, bodies, cells)
        }
    }
}
