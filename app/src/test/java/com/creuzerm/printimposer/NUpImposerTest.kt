package com.creuzerm.printimposer

import com.creuzerm.printimposer.imposition.NUpConfig
import com.creuzerm.printimposer.imposition.NUpImposer
import com.creuzerm.printimposer.imposition.NUpOrdering
import com.creuzerm.printimposer.imposition.NUpPreset
import com.creuzerm.printimposer.imposition.PageDim
import org.junit.Assert.assertEquals
import org.junit.Test

class NUpImposerTest {

    @Test
    fun `half page 2-up sequential places pairs left to right`() {
        val pages = List(5) { PageDim(396f, 612f) }
        val plan = NUpImposer.plan(
            pages,
            NUpConfig(
                preset = NUpPreset.HALF_PAGE_2UP,
                ordering = NUpOrdering.SEQUENTIAL,
            ),
        )
        assertEquals(3, plan.sheets.size)
        assertEquals(listOf(0, 1), plan.sheets[0].placements.map { it.sourcePageIndex })
        assertEquals(listOf(2, 3), plan.sheets[1].placements.map { it.sourcePageIndex })
        assertEquals(listOf(4, -1), plan.sheets[2].placements.map { it.sourcePageIndex })
    }

    @Test
    fun `repeat same page fills all 4 slots with same source page`() {
        val pages = List(2) { PageDim(396f, 612f) }
        val plan = NUpImposer.plan(
            pages,
            NUpConfig(
                preset = NUpPreset.GRID_4UP,
                ordering = NUpOrdering.REPEAT_SAME_PAGE,
            ),
        )
        assertEquals(2, plan.sheets.size)
        assertEquals(listOf(0, 0, 0, 0), plan.sheets[0].placements.map { it.sourcePageIndex })
        assertEquals(listOf(1, 1, 1, 1), plan.sheets[1].placements.map { it.sourcePageIndex })
    }

    @Test
    fun `cut and stack reconstructs exact page order when piles are stacked`() {
        val pages = List(10) { PageDim(300f, 400f) }
        val plan = NUpImposer.plan(
            pages,
            NUpConfig(
                preset = NUpPreset.GRID_4UP,
                ordering = NUpOrdering.CUT_AND_STACK,
            ),
        )
        // 10 pages / 4 slots = 3 sheets
        assertEquals(3, plan.sheets.size)
        // Reconstruct 4 cut piles (top to bottom) and concatenate
        val reconstructed = mutableListOf<Int>()
        for (slot in 0 until 4) {
            for (sheet in plan.sheets) {
                val p = sheet.placements[slot].sourcePageIndex
                if (p >= 0) reconstructed += p
            }
        }
        assertEquals((0 until 10).toList(), reconstructed)
    }
}
