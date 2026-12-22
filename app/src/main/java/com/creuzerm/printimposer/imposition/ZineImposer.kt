package com.creuzerm.printimposer.imposition

import kotlin.math.ceil

enum class ZineType(val displayName: String, val subtitle: String) {
    MINI_ZINE_8PAGE("8-Page Mini-Zine", "1 single-sided sheet, fold & 1 center slit"),
    QUARTO_4UP_HEAD_TO_HEAD("4-Up Quarto Signature", "Duplex 2×2 sheet folded twice (8 pp/sheet)"),
    FRENCH_FOLD_CARD("French-Fold Card", "Single-sided 2×2 folded into 4-panel card"),
}

data class ZineConfig(
    val paperSize: PaperSize = PaperSize.LETTER,
    val zineType: ZineType = ZineType.MINI_ZINE_8PAGE,
    val marginMm: Float = 5f,
    val showFoldAndCutMarks: Boolean = true,
)

/**
 * Zine & Quarto 4-Up folding imposition layouts.
 */
object ZineImposer {

    // Visual 4x2 grid indices in reading order (row 0 = top, row 1 = bottom)
    // Top row rotated 180°, Bottom row 0° -> yields pages 0..7 in reading order after fold & slit
    private val MINI_ZINE_TOP_ROW = intArrayOf(6, 5, 4, 3)
    private val MINI_ZINE_BOTTOM_ROW = intArrayOf(7, 0, 1, 2)

    // 4-Up Quarto head-to-head duplex 2x2 per 8-page signature
    private val QUARTO_FRONT_TOP = intArrayOf(4, 3)
    private val QUARTO_FRONT_BOTTOM = intArrayOf(7, 0)
    private val QUARTO_BACK_TOP = intArrayOf(2, 5)
    private val QUARTO_BACK_BOTTOM = intArrayOf(1, 6)

    // French-fold single-sided 2x2 card (4 panels: 0=Front, 1=InsideL, 2=InsideR, 3=Back)
    private val FRENCH_TOP = intArrayOf(0, 3)
    private val FRENCH_BOTTOM = intArrayOf(1, 2)

    fun plan(
        sourcePages: List<PageDim>,
        config: ZineConfig,
        fileStem: String = "document",
    ): ImpositionPlan {
        if (sourcePages.isEmpty()) {
            return ImpositionPlan("Zine", "No pages loaded.", emptyList(), "${fileStem}_zine")
        }

        return when (config.zineType) {
            ZineType.MINI_ZINE_8PAGE -> planMiniZine8Page(sourcePages, config, fileStem)
            ZineType.QUARTO_4UP_HEAD_TO_HEAD -> planQuarto4Up(sourcePages, config, fileStem)
            ZineType.FRENCH_FOLD_CARD -> planFrenchFold(sourcePages, config, fileStem)
        }
    }

    private fun planMiniZine8Page(
        sourcePages: List<PageDim>,
        config: ZineConfig,
        fileStem: String,
    ): ImpositionPlan {
        val sheetDim = config.paperSize.dimensions(PaperOrientation.LANDSCAPE)
        val sheetW = sheetDim.widthPt
        val sheetH = sheetDim.heightPt
        val marginPt = config.marginMm.coerceAtLeast(0f) * MM_TO_PT
        val cols = 4
        val rows = 2
        val cellW = ((sheetW - 2f * marginPt) / cols).coerceAtLeast(10f)
        val cellH = ((sheetH - 2f * marginPt) / rows).coerceAtLeast(10f)

        val numZines = ceil(sourcePages.size / 8.0).toInt().coerceAtLeast(1)
        val guides = buildList {
            if (config.showFoldAndCutMarks) {
                // Vertical fold creases between columns 1|2, 2|3, 3|4
                for (c in 1 until cols) {
                    val x = marginPt + c * cellW
                    add(GuideMark.Line(x, marginPt, x, sheetH - marginPt, GuideStyle.FOLD_LINE))
                }
                // Horizontal fold crease on outer quarters, solid slit cut across center 2 panels
                val midY = sheetH / 2f
                val x1 = marginPt + cellW
                val x2 = marginPt + 3f * cellW
                add(GuideMark.Line(marginPt, midY, x1, midY, GuideStyle.FOLD_LINE))
                add(GuideMark.Line(x1, midY, x2, midY, GuideStyle.SLIT_CUT))
                add(GuideMark.Line(x2, midY, sheetW - marginPt, midY, GuideStyle.FOLD_LINE))
                add(GuideMark.Label(x1 + 6f, midY + 4f, "CUT SLIT BETWEEN FOLDS", 6.5f))
            }
        }

        val sheets = (0 until numZines).map { zIdx ->
            val base = zIdx * 8
            val placements = buildList {
                for (c in 0 until 4) {
                    val slot = PdfRect(marginPt + c * cellW, marginPt + cellH, cellW, cellH)
                    val src = base + MINI_ZINE_TOP_ROW[c]
                    add(makePlacement(sourcePages, src, slot, rotationDegrees = 180))
                }
                for (c in 0 until 4) {
                    val slot = PdfRect(marginPt + c * cellW, marginPt, cellW, cellH)
                    val src = base + MINI_ZINE_BOTTOM_ROW[c]
                    add(makePlacement(sourcePages, src, slot, rotationDegrees = 0))
                }
            }
            OutputSheet(
                sheetIndex = zIdx,
                widthPt = sheetW,
                heightPt = sheetH,
                label = "Mini-Zine Sheet ${zIdx + 1}/$numZines (Pages ${base + 1}–${base + 8})",
                placements = placements,
                guides = guides,
            )
        }

        return ImpositionPlan(
            modeTitle = "8-Page Mini-Zine",
            summary = "${numZineSheetLabel(numZines)} • Single-sided landscape, fold & center slit",
            sheets = sheets,
            suggestedFileStem = "${fileStem}_minizine_8pp",
        )
    }

    private fun numZineSheetLabel(count: Int) = "$count single-sided sheet(s)"

    private fun planQuarto4Up(
        sourcePages: List<PageDim>,
        config: ZineConfig,
        fileStem: String,
    ): ImpositionPlan {
        val sheetDim = config.paperSize.dimensions(PaperOrientation.PORTRAIT)
        val sheetW = sheetDim.widthPt
        val sheetH = sheetDim.heightPt
        val marginPt = config.marginMm.coerceAtLeast(0f) * MM_TO_PT
        val cellW = ((sheetW - 2f * marginPt) / 2f).coerceAtLeast(10f)
        val cellH = ((sheetH - 2f * marginPt) / 2f).coerceAtLeast(10f)

        val numSigs = ceil(sourcePages.size / 8.0).toInt().coerceAtLeast(1)
        val guides = buildList {
            if (config.showFoldAndCutMarks) {
                val midX = sheetW / 2f
                val midY = sheetH / 2f
                add(GuideMark.Line(midX, marginPt, midX, sheetH - marginPt, GuideStyle.FOLD_LINE))
                add(GuideMark.Line(marginPt, midY, sheetW - marginPt, midY, GuideStyle.FOLD_LINE))
            }
        }

        val sheets = mutableListOf<OutputSheet>()
        for (sig in 0 until numSigs) {
            val base = sig * 8
            val frontPlacements = build2x2Placements(sourcePages, base, QUARTO_FRONT_TOP, QUARTO_FRONT_BOTTOM, marginPt, cellW, cellH)
            val backPlacements = build2x2Placements(sourcePages, base, QUARTO_BACK_TOP, QUARTO_BACK_BOTTOM, marginPt, cellW, cellH)

            sheets += OutputSheet(
                sheetIndex = sig * 2,
                widthPt = sheetW,
                heightPt = sheetH,
                label = "Quarto Sig ${sig + 1} • Front (Pages ${base + 1}–${base + 8})",
                placements = frontPlacements,
                guides = guides,
            )
            sheets += OutputSheet(
                sheetIndex = sig * 2 + 1,
                widthPt = sheetW,
                heightPt = sheetH,
                label = "Quarto Sig ${sig + 1} • Back (Short-Edge Duplex)",
                placements = backPlacements,
                guides = guides,
            )
        }

        return ImpositionPlan(
            modeTitle = "4-Up Quarto Signature",
            summary = "${sheets.size} sides ($numSigs duplex sheet(s)) • Head-to-head top row 180°",
            sheets = sheets,
            suggestedFileStem = "${fileStem}_quarto_4up",
        )
    }

    private fun planFrenchFold(
        sourcePages: List<PageDim>,
        config: ZineConfig,
        fileStem: String,
    ): ImpositionPlan {
        val sheetDim = config.paperSize.dimensions(PaperOrientation.PORTRAIT)
        val sheetW = sheetDim.widthPt
        val sheetH = sheetDim.heightPt
        val marginPt = config.marginMm.coerceAtLeast(0f) * MM_TO_PT
        val cellW = ((sheetW - 2f * marginPt) / 2f).coerceAtLeast(10f)
        val cellH = ((sheetH - 2f * marginPt) / 2f).coerceAtLeast(10f)

        val numCards = ceil(sourcePages.size / 4.0).toInt().coerceAtLeast(1)
        val guides = buildList {
            if (config.showFoldAndCutMarks) {
                val midX = sheetW / 2f
                val midY = sheetH / 2f
                add(GuideMark.Line(midX, marginPt, midX, sheetH - marginPt, GuideStyle.FOLD_LINE))
                add(GuideMark.Line(marginPt, midY, sheetW - marginPt, midY, GuideStyle.FOLD_LINE))
            }
        }

        val sheets = (0 until numCards).map { cardIdx ->
            val base = cardIdx * 4
            OutputSheet(
                sheetIndex = cardIdx,
                widthPt = sheetW,
                heightPt = sheetH,
                label = "French-Fold Card ${cardIdx + 1}/$numCards",
                placements = build2x2Placements(sourcePages, base, FRENCH_TOP, FRENCH_BOTTOM, marginPt, cellW, cellH),
                guides = guides,
            )
        }

        return ImpositionPlan(
            modeTitle = "French-Fold Card",
            summary = "$numCards single-sided sheet(s) • Top panels 180° for quarter-fold",
            sheets = sheets,
            suggestedFileStem = "${fileStem}_french_fold",
        )
    }

    private fun build2x2Placements(
        sourcePages: List<PageDim>,
        base: Int,
        topRowOffsets: IntArray,
        bottomRowOffsets: IntArray,
        marginPt: Float,
        cellW: Float,
        cellH: Float,
    ): List<PagePlacement> = buildList {
        for (c in 0..1) {
            val slot = PdfRect(marginPt + c * cellW, marginPt + cellH, cellW, cellH)
            add(makePlacement(sourcePages, base + topRowOffsets[c], slot, rotationDegrees = 180))
        }
        for (c in 0..1) {
            val slot = PdfRect(marginPt + c * cellW, marginPt, cellW, cellH)
            add(makePlacement(sourcePages, base + bottomRowOffsets[c], slot, rotationDegrees = 0))
        }
    }

    private fun makePlacement(
        sourcePages: List<PageDim>,
        srcIdx: Int,
        slot: PdfRect,
        rotationDegrees: Int,
    ): PagePlacement {
        return if (srcIdx in sourcePages.indices) {
            val content = PlacementTransformMath.fitRect(sourcePages[srcIdx], slot, rotationDegrees)
            PagePlacement(srcIdx, slot, content, rotationDegrees, clipToSlot = true)
        } else {
            PagePlacement(-1, slot, slot, rotationDegrees, clipToSlot = true)
        }
    }
}
