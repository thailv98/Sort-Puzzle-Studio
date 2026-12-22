package com.sortpuzzle.studio.ui

import com.sortpuzzle.studio.shippedLevels
import com.sortpuzzle.studio.ui.board.BoardLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardLayoutTest {
    /** Board areas in dp: small phone, tall phone, tablet, landscape phone, foldable. */
    private val areas = listOf(320f to 400f, 360f to 600f, 411f to 700f, 800f to 1000f, 560f to 330f, 673f to 640f)

    @Test fun `every level fits every screen with usable touch targets`() {
        for ((w, h) in areas) for (level in shippedLevels) {
            // Two extra baskets are the worst case.
            val capacities = level.containers.map { it.capacity } + List(2) { level.setSize }
            val layout = BoardLayout.compute(w, h, capacities, 84f)
            val where = "level ${level.id} on ${w}x$h"
            layout.cells.forEach {
                assertTrue(where, it.left >= -.5f && it.top >= -.5f && it.right <= w + .5f && it.bottom <= h + .5f)
                assertTrue("$where: target ${it.width}", it.width >= 32f)
            }
            for (a in layout.cells.indices) for (b in 0 until a) {
                assertTrue(where, !layout.cells[a].deflate(.1f).overlaps(layout.cells[b].deflate(.1f)))
            }
            capacities.forEachIndexed { i, capacity ->
                assertTrue(where, layout.slot(i, capacity - 1).y >= layout.bodies[i].top)
                assertEquals(i, layout.containerAt(layout.bodies[i].center))
            }
        }
    }
}
