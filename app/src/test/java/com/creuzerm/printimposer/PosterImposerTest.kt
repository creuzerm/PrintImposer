package com.creuzerm.printimposer

import com.creuzerm.printimposer.imposition.GuideMark
import com.creuzerm.printimposer.imposition.GuideStyle
import com.creuzerm.printimposer.imposition.MM_TO_PT
import com.creuzerm.printimposer.imposition.PageDim
import com.creuzerm.printimposer.imposition.PaperOrientation
import com.creuzerm.printimposer.imposition.PaperSize
import com.creuzerm.printimposer.imposition.PosterConfig
import com.creuzerm.printimposer.imposition.PosterImposer
import com.creuzerm.printimposer.imposition.PosterSizingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PosterImposerTest {

    @Test
    fun `2x2 grid emits 4 tiles with exact overlap alignment between columns and rows`() {
        val pages = listOf(PageDim(612f, 792f))
        val overlapMm = 10f
        val marginMm = 10f
        val plan = PosterImposer.plan(
            pages,
            PosterConfig(
                paperSize = PaperSize.LETTER,
                orientation = PaperOrientation.PORTRAIT,
                sizingMode = PosterSizingMode.GRID,
                columns = 2,
                rows = 2,
                marginMm = marginMm,
                overlapMm = overlapMm,
                showCutMarks = true,
                showTileLabels = true,
            ),
        )
        assertEquals(4, plan.sheets.size)

        val printableW = 612f - 2f * marginMm * MM_TO_PT
        val overlapPt = overlapMm * MM_TO_PT
        val stepX = printableW - overlapPt

        val topLeft = plan.sheets[0].placements[0].contentRect
        val topRight = plan.sheets[1].placements[0].contentRect
        val bottomLeft = plan.sheets[2].placements[0].contentRect

        // Moving one column right shifts contentRect.x left by stepX
        assertEquals(stepX, topLeft.x - topRight.x, 0.05f)
        // Moving one row down shifts contentRect.y up by stepY
        val printableH = 792f - 2f * marginMm * MM_TO_PT
        val stepY = printableH - overlapPt
        assertEquals(stepY, bottomLeft.y - topLeft.y, 0.05f)

        // All placements clip to printable slot
        assertTrue(plan.sheets.all { it.placements[0].clipToSlot })

        // Labels present
        assertTrue(plan.sheets[0].guides.any { it is GuideMark.Label && it.text.contains("R1·C1") })
        assertTrue(plan.sheets[0].guides.any { it is GuideMark.Line && it.style == GuideStyle.OVERLAP_GUIDE })
    }

    @Test
    fun `scale percent 200 computes multi-sheet grid automatically`() {
        val pages = listOf(PageDim(612f, 792f))
        val plan = PosterImposer.plan(
            pages,
            PosterConfig(
                paperSize = PaperSize.LETTER,
                orientation = PaperOrientation.PORTRAIT,
                sizingMode = PosterSizingMode.SCALE_PERCENT,
                scalePercent = 200,
                marginMm = 10f,
                overlapMm = 10f,
            ),
        )
        // 200% of Letter with margins & overlap requires 3x3 sheets
        assertTrue(plan.sheets.size >= 4)
        // Content dimensions exactly 2x original
        val rect = plan.sheets[0].placements[0].contentRect
        assertEquals(612f * 2f, rect.width, 0.1f)
        assertEquals(792f * 2f, rect.height, 0.1f)
    }
}
