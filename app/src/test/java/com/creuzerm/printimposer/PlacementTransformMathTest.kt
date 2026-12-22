package com.creuzerm.printimposer

import com.creuzerm.printimposer.imposition.PdfRect
import com.creuzerm.printimposer.imposition.PlacementTransformMath
import org.junit.Assert.assertEquals
import org.junit.Test

class PlacementTransformMathTest {

    private val src = PdfRect(10f, 20f, 100f, 200f)
    private val dst = PdfRect(50f, 60f, 50f, 100f)

    @Test
    fun `0 degree transform maps bottom-left and top-right accurately`() {
        val m = PlacementTransformMath.computeAffineCoefficients(src, dst, 0)
        val bl = PlacementTransformMath.applyAffine(m, 10f, 20f)
        val tr = PlacementTransformMath.applyAffine(m, 110f, 220f)
        assertEquals(50f, bl.first, 0.01f)
        assertEquals(60f, bl.second, 0.01f)
        assertEquals(100f, tr.first, 0.01f)
        assertEquals(160f, tr.second, 0.01f)
    }

    @Test
    fun `180 degree transform maps bottom-left to top-right and top-right to bottom-left`() {
        val m = PlacementTransformMath.computeAffineCoefficients(src, dst, 180)
        val bl = PlacementTransformMath.applyAffine(m, 10f, 20f)
        val tr = PlacementTransformMath.applyAffine(m, 110f, 220f)
        assertEquals(100f, bl.first, 0.01f)
        assertEquals(160f, bl.second, 0.01f)
        assertEquals(50f, tr.first, 0.01f)
        assertEquals(60f, tr.second, 0.01f)
    }

    @Test
    fun `90 degree CCW transform swaps axes within target bounds`() {
        val dstRotated = PdfRect(0f, 0f, 200f, 100f)
        val m = PlacementTransformMath.computeAffineCoefficients(src, dstRotated, 90)
        // Bottom-left (10,20) rotates 90 CCW -> bottom-right of dstRotated (200, 0)
        val bl = PlacementTransformMath.applyAffine(m, 10f, 20f)
        val tr = PlacementTransformMath.applyAffine(m, 110f, 220f)
        assertEquals(200f, bl.first, 0.01f)
        assertEquals(0f, bl.second, 0.01f)
        assertEquals(0f, tr.first, 0.01f)
        assertEquals(100f, tr.second, 0.01f)
    }

    @Test
    fun `270 degree CCW transform swaps axes within target bounds`() {
        val dstRotated = PdfRect(0f, 0f, 200f, 100f)
        val m = PlacementTransformMath.computeAffineCoefficients(src, dstRotated, 270)
        // Bottom-left (10,20) rotates 270 CCW -> top-left of dstRotated (0, 100)
        val bl = PlacementTransformMath.applyAffine(m, 10f, 20f)
        val tr = PlacementTransformMath.applyAffine(m, 110f, 220f)
        assertEquals(0f, bl.first, 0.01f)
        assertEquals(100f, bl.second, 0.01f)
        assertEquals(200f, tr.first, 0.01f)
        assertEquals(0f, tr.second, 0.01f)
    }
}
