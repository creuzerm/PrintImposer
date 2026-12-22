package com.creuzerm.printimposer

import com.creuzerm.printimposer.imposition.GuideMark
import com.creuzerm.printimposer.imposition.GuideStyle
import com.creuzerm.printimposer.imposition.PageDim
import com.creuzerm.printimposer.imposition.ZineConfig
import com.creuzerm.printimposer.imposition.ZineImposer
import com.creuzerm.printimposer.imposition.ZineType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZineImposerTest {

    @Test
    fun `8-page mini zine maps exact top inverted row and bottom upright row plus slit mark`() {
        val pages = List(8) { PageDim(300f, 400f) }
        val plan = ZineImposer.plan(
            pages,
            ZineConfig(zineType = ZineType.MINI_ZINE_8PAGE, showFoldAndCutMarks = true),
        )
        assertEquals(1, plan.sheets.size)
        val placements = plan.sheets[0].placements
        assertEquals(8, placements.size)

        // Top row (indices 0..3): [6, 5, 4, 3] rotated 180
        assertEquals(listOf(6, 5, 4, 3), placements.slice(0..3).map { it.sourcePageIndex })
        assertTrue(placements.slice(0..3).all { it.rotationDegrees == 180 })

        // Bottom row (indices 4..7): [7, 0, 1, 2] rotated 0
        assertEquals(listOf(7, 0, 1, 2), placements.slice(4..7).map { it.sourcePageIndex })
        assertTrue(placements.slice(4..7).all { it.rotationDegrees == 0 })

        // Must include a center slit cut mark
        assertTrue(plan.sheets[0].guides.any { it is GuideMark.Line && it.style == GuideStyle.SLIT_CUT })
    }

    @Test
    fun `12 pages in mini zine produces 2 sheets with blank padding on sheet 2`() {
        val pages = List(12) { PageDim(300f, 400f) }
        val plan = ZineImposer.plan(pages, ZineConfig(zineType = ZineType.MINI_ZINE_8PAGE))
        assertEquals(2, plan.sheets.size)
        // Sheet 2 bottom row starts with page index 8 + 7 = 15 (blank -> -1), 8 + 0 = 8, 8 + 1 = 9, 8 + 2 = 10
        assertEquals(listOf(-1, 8, 9, 10), plan.sheets[1].placements.slice(4..7).map { it.sourcePageIndex })
    }

    @Test
    fun `quarto 4-up head-to-head produces front and back sheets with 180 top rotation`() {
        val pages = List(8) { PageDim(300f, 400f) }
        val plan = ZineImposer.plan(pages, ZineConfig(zineType = ZineType.QUARTO_4UP_HEAD_TO_HEAD))
        assertEquals(2, plan.sheets.size)

        // Front: Top [4, 3] @ 180, Bottom [7, 0] @ 0
        val front = plan.sheets[0].placements
        assertEquals(listOf(4, 3, 7, 0), front.map { it.sourcePageIndex })
        assertEquals(listOf(180, 180, 0, 0), front.map { it.rotationDegrees })

        // Back: Top [2, 5] @ 180, Bottom [1, 6] @ 0
        val back = plan.sheets[1].placements
        assertEquals(listOf(2, 5, 1, 6), back.map { it.sourcePageIndex })
        assertEquals(listOf(180, 180, 0, 0), back.map { it.rotationDegrees })
    }

    @Test
    fun `french fold card produces 4-panel single sheet`() {
        val pages = List(4) { PageDim(300f, 400f) }
        val plan = ZineImposer.plan(pages, ZineConfig(zineType = ZineType.FRENCH_FOLD_CARD))
        assertEquals(1, plan.sheets.size)
        assertEquals(listOf(0, 3, 1, 2), plan.sheets[0].placements.map { it.sourcePageIndex })
        assertEquals(listOf(180, 180, 0, 0), plan.sheets[0].placements.map { it.rotationDegrees })
    }
}
