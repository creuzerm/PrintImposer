package com.creuzerm.printimposer

import com.creuzerm.printimposer.imposition.BookletConfig
import com.creuzerm.printimposer.imposition.BookletImposer
import com.creuzerm.printimposer.imposition.BookletOutputStyle
import com.creuzerm.printimposer.imposition.BookletSubMode
import com.creuzerm.printimposer.imposition.DuplexFlip
import com.creuzerm.printimposer.imposition.PageDim
import com.creuzerm.printimposer.imposition.PaperSize
import com.creuzerm.printimposer.imposition.ReadingDirection
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookletImposerTest {

    @Test
    fun `16 page two 8-page signatures matches sequential PDF-Signature-Imposer mapping`() {
        val map = BookletImposer.generateImpositionMap(pageCount = 16, signatureSize = 8)
        assertArrayEquals(
            intArrayOf(
                7, 0, 1, 6,
                5, 2, 3, 4,
                15, 8, 9, 14,
                13, 10, 11, 12,
            ),
            map,
        )
    }

    @Test
    fun `100 page multi-signature 16pp never interleaves signatures`() {
        val map = BookletImposer.generateImpositionMap(pageCount = 100, signatureSize = 16)
        // 7 signatures * 16 = 112 pages
        assertEquals(112, map.size)
        // First signature pages must all be in 0..15
        val sig1 = map.slice(0 until 16)
        assertTrue(sig1.all { it in 0..15 })
        // Second signature pages must all be in 16..31
        val sig2 = map.slice(16 until 32)
        assertTrue(sig2.all { it in 16..31 })
        // Verify exact first sheet front/back of Sig 1: [15, 0, 1, 14]
        assertEquals(listOf(15, 0, 1, 14), map.slice(0 until 4))
    }

    @Test
    fun `calculateSignatureOptions auto-selects minimum blanks in 16 to 32 range`() {
        // 30 pages + 2 flyleaves = 32 -> 16 (0 blanks) and 32 (0 blanks), first min is 16
        val resWithFlyleaf = BookletImposer.calculateSignatureOptions(30, isFlyleafEnabled = true)
        assertEquals(16, resWithFlyleaf.bestSignatureSize)

        // 24 pages without flyleaves -> 24 (1 sig, 0 blanks) vs 16 (2 sigs, 8 blanks) -> best is 24
        val res24 = BookletImposer.calculateSignatureOptions(24, isFlyleafEnabled = false)
        assertEquals(24, res24.bestSignatureSize)
    }

    @Test
    fun `flyleaves insert blank after page 1 and before last page`() {
        val logical = BookletImposer.buildLogicalPageSequence(originalPageCount = 6, addFlyleaves = true)
        assertEquals(listOf(0, -1, 1, 2, 3, 4, -1, 5), logical)
    }

    @Test
    fun `creep shifts inner sheets closer to spine`() {
        val pages = List(16) { PageDim(396f, 612f) }
        val plan = BookletImposer.plan(
            pages,
            BookletConfig(
                paperSize = PaperSize.LETTER,
                subMode = BookletSubMode.MULTI_SIGNATURE,
                signatureSize = 16,
                creepMm = 3f,
                marginMm = 0f,
                gutterMm = 0f,
            ),
        )
        // 16 pages = 4 sheets = 8 spreads
        assertEquals(8, plan.sheets.size)
        val outerLeftX = plan.sheets[0].placements[0].slotRect.x
        val innerLeftX = plan.sheets[6].placements[0].slotRect.x
        val outerRightX = plan.sheets[0].placements[1].slotRect.x
        val innerRightX = plan.sheets[6].placements[1].slotRect.x

        assertTrue("Inner sheet left page should shift right toward spine", innerLeftX > outerLeftX)
        assertTrue("Inner sheet right page should shift left toward spine", innerRightX < outerRightX)
    }

    @Test
    fun `long edge duplex flip rotates back spreads 180 and swaps slots`() {
        val pages = List(4) { PageDim(396f, 612f) }
        val plan = BookletImposer.plan(
            pages,
            BookletConfig(
                subMode = BookletSubMode.SINGLE_BOOKLET,
                duplexFlip = DuplexFlip.LONG_EDGE,
            ),
        )
        assertEquals(2, plan.sheets.size)
        // Front spread: [3, 0] at 0 deg
        assertEquals(3, plan.sheets[0].placements[0].sourcePageIndex)
        assertEquals(0, plan.sheets[0].placements[1].sourcePageIndex)
        assertEquals(0, plan.sheets[0].placements[0].rotationDegrees)

        // Back spread normally [1, 2]; long edge swaps to [2, 1] and rotates 180
        assertEquals(2, plan.sheets[1].placements[0].sourcePageIndex)
        assertEquals(1, plan.sheets[1].placements[1].sourcePageIndex)
        assertEquals(180, plan.sheets[1].placements[0].rotationDegrees)
        assertEquals(180, plan.sheets[1].placements[1].rotationDegrees)
    }

    @Test
    fun `right-to-left binding swaps front left and right pages`() {
        val pages = List(4) { PageDim(396f, 612f) }
        val plan = BookletImposer.plan(
            pages,
            BookletConfig(
                subMode = BookletSubMode.SINGLE_BOOKLET,
                readingDirection = ReadingDirection.RIGHT_TO_LEFT,
            ),
        )
        assertEquals(0, plan.sheets[0].placements[0].sourcePageIndex)
        assertEquals(3, plan.sheets[0].placements[1].sourcePageIndex)
    }

    @Test
    fun `shuffled single pages mode emits 16 individual portrait sheets`() {
        val pages = List(16) { PageDim(396f, 612f) }
        val plan = BookletImposer.plan(
            pages,
            BookletConfig(
                subMode = BookletSubMode.MULTI_SIGNATURE,
                signatureSize = 8,
                outputStyle = BookletOutputStyle.SHUFFLED_SINGLE_PAGES,
            ),
        )
        assertEquals(16, plan.sheets.size)
        assertEquals(7, plan.sheets[0].placements[0].sourcePageIndex)
        assertEquals(0, plan.sheets[1].placements[0].sourcePageIndex)
    }
}
