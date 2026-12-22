package com.creuzerm.printimposer.imposition

import kotlin.math.max
import kotlin.math.min

const val MM_TO_PT = 72f / 25.4f

enum class PaperSize(
    val displayName: String,
    val widthPt: Float,
    val heightPt: Float,
) {
    LETTER("US Letter", 612f, 792f),
    LEGAL("US Legal", 612f, 1008f),
    TABLOID("Tabloid (11×17)", 792f, 1224f),
    A4("A4", 595.28f, 841.89f),
    A3("A3", 841.89f, 1190.55f),
    A5("A5", 419.53f, 595.28f),
    HALF_LETTER("Half Letter", 396f, 612f);

    fun dimensions(orientation: PaperOrientation, contentAspect: Float? = null): PageDim {
        val portrait = PageDim(min(widthPt, heightPt), max(widthPt, heightPt))
        val landscape = PageDim(max(widthPt, heightPt), min(widthPt, heightPt))
        return when (orientation) {
            PaperOrientation.PORTRAIT -> portrait
            PaperOrientation.LANDSCAPE -> landscape
            PaperOrientation.AUTO -> {
                if (contentAspect == null || contentAspect <= 1f) portrait else landscape
            }
        }
    }
}

enum class PaperOrientation(val displayName: String) {
    AUTO("Auto"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape"),
}

enum class ScaleFitMode(val displayName: String) {
    CONTAIN("Fit inside slot"),
    COVER("Fill slot"),
}

enum class ReadingDirection(val displayName: String) {
    LEFT_TO_RIGHT("Left-to-Right"),
    RIGHT_TO_LEFT("Right-to-Left"),
}

enum class DuplexFlip(val displayName: String) {
    SHORT_EDGE("Short-Edge Flip"),
    LONG_EDGE("Long-Edge Flip"),
}

data class PageDim(
    val widthPt: Float,
    val heightPt: Float,
) {
    val aspectRatio: Float
        get() = if (heightPt > 0f) widthPt / heightPt else 1f
}

/**
 * Bottom-left origin PDF coordinate rectangle in points (72 pt = 1 inch).
 */
data class PdfRect(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = x + width
    val top: Float get() = y + height
    val centerX: Float get() = x + width / 2f
    val centerY: Float get() = y + height / 2f
}

/**
 * Places a single source page (or blank page when [sourcePageIndex] == -1) onto an output sheet.
 *
 * [contentRect] defines the unrotated or rotated target bounding box in sheet coordinates.
 * [slotRect] defines the cell/printable area used for clipping when [clipToSlot] is true.
 */
data class PagePlacement(
    val sourcePageIndex: Int,
    val slotRect: PdfRect,
    val contentRect: PdfRect,
    val rotationDegrees: Int = 0,
    val clipToSlot: Boolean = true,
) {
    val isBlank: Boolean get() = sourcePageIndex < 0
}

enum class GuideStyle {
    CROP_MARK,
    FOLD_LINE,
    CUT_LINE,
    OVERLAP_GUIDE,
    SLIT_CUT,
}

sealed class GuideMark {
    data class Line(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val style: GuideStyle,
    ) : GuideMark()

    data class Label(
        val x: Float,
        val y: Float,
        val text: String,
        val fontSizePt: Float = 8f,
    ) : GuideMark()
}

data class OutputSheet(
    val sheetIndex: Int,
    val widthPt: Float,
    val heightPt: Float,
    val label: String,
    val placements: List<PagePlacement>,
    val guides: List<GuideMark> = emptyList(),
)

data class ImpositionPlan(
    val modeTitle: String,
    val summary: String,
    val sheets: List<OutputSheet>,
    val suggestedFileStem: String,
)

enum class ImpositionMode(val displayName: String) {
    POSTER("Poster"),
    BOOKLET("Booklet"),
    NUP("N-Up"),
    ZINE("Zine"),
}

/**
 * Pure affine coordinate math shared by unit tests and PDFBox form/image drawing.
 *
 * Matrix coefficients [a, b, c, d, e, f] represent:
 * x' = a * x + c * y + e
 * y' = b * x + d * y + f
 */
object PlacementTransformMath {

    fun fitRect(
        source: PageDim,
        slot: PdfRect,
        rotationDegrees: Int = 0,
        fitMode: ScaleFitMode = ScaleFitMode.CONTAIN,
    ): PdfRect {
        val normRot = ((rotationDegrees % 360) + 360) % 360
        val effW = if (normRot == 90 || normRot == 270) source.heightPt else source.widthPt
        val effH = if (normRot == 90 || normRot == 270) source.widthPt else source.heightPt
        if (effW <= 0f || effH <= 0f || slot.width <= 0f || slot.height <= 0f) return slot

        val sx = slot.width / effW
        val sy = slot.height / effH
        val scale = when (fitMode) {
            ScaleFitMode.CONTAIN -> min(sx, sy)
            ScaleFitMode.COVER -> max(sx, sy)
        }
        val drawnW = effW * scale
        val drawnH = effH * scale
        val x = slot.x + (slot.width - drawnW) / 2f
        val y = slot.y + (slot.height - drawnH) / 2f
        return PdfRect(x, y, drawnW, drawnH)
    }

    /**
     * Maps [sourceBBox] into [contentRect] with counter-clockwise [rotationDegrees] (0, 90, 180, 270).
     */
    fun computeAffineCoefficients(
        sourceBBox: PdfRect,
        contentRect: PdfRect,
        rotationDegrees: Int,
    ): FloatArray {
        val rot = ((rotationDegrees % 360) + 360) % 360
        val sw = sourceBBox.width
        val sh = sourceBBox.height
        if (sw <= 0f || sh <= 0f) return floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f)

        val ox = sourceBBox.x
        val oy = sourceBBox.y

        return when (rot) {
            90 -> {
                // CCW 90: (x, y) -> (-y, x). Source [0..sw]x[0..sh] -> [-sh..0]x[0..sw]
                val sx = contentRect.width / sh
                val sy = contentRect.height / sw
                // x' = -sx * (y - oy) + contentRect.right = -sx*y + (contentRect.right + sx*oy)
                // y' = sy * (x - ox) + contentRect.y      = sy*x  + (contentRect.y - sy*ox)
                floatArrayOf(
                    0f,
                    sy,
                    -sx,
                    0f,
                    contentRect.right + sx * oy,
                    contentRect.y - sy * ox,
                )
            }
            180 -> {
                val sx = contentRect.width / sw
                val sy = contentRect.height / sh
                // x' = -sx * (x - ox) + contentRect.right
                // y' = -sy * (y - oy) + contentRect.top
                floatArrayOf(
                    -sx,
                    0f,
                    0f,
                    -sy,
                    contentRect.right + sx * ox,
                    contentRect.top + sy * oy,
                )
            }
            270 -> {
                // CCW 270 (CW 90): (x, y) -> (y, -x). Source [0..sw]x[0..sh] -> [0..sh]x[-sw..0]
                val sx = contentRect.width / sh
                val sy = contentRect.height / sw
                // x' = sx * (y - oy) + contentRect.x
                // y' = -sy * (x - ox) + contentRect.top
                floatArrayOf(
                    0f,
                    -sy,
                    sx,
                    0f,
                    contentRect.x - sx * oy,
                    contentRect.top + sy * ox,
                )
            }
            else -> {
                val sx = contentRect.width / sw
                val sy = contentRect.height / sh
                floatArrayOf(
                    sx,
                    0f,
                    0f,
                    sy,
                    contentRect.x - sx * ox,
                    contentRect.y - sy * oy,
                )
            }
        }
    }

    fun applyAffine(m: FloatArray, x: Float, y: Float): Pair<Float, Float> {
        val xp = m[0] * x + m[2] * y + m[4]
        val yp = m[1] * x + m[3] * y + m[5]
        return xp to yp
    }
}
