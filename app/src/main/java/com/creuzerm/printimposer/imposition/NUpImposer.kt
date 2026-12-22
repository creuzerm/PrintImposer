package com.creuzerm.printimposer.imposition

import kotlin.math.ceil

enum class NUpPreset(val displayName: String, val cols: Int, val rows: Int) {
    HALF_PAGE_2UP("Half-Page (2-Up)", 2, 1),
    GRID_4UP("Quarter (4-Up)", 2, 2),
    GRID_6UP("6-Up", 3, 2),
    GRID_9UP("9-Up", 3, 3),
    CUSTOM("Custom Grid", 2, 2),
}

enum class NUpOrdering(val displayName: String) {
    SEQUENTIAL("Sequential (1, 2, 3…)"),
    REPEAT_SAME_PAGE("Repeat Same Page"),
    CUT_AND_STACK("Cut & Stack"),
}

data class NUpConfig(
    val paperSize: PaperSize = PaperSize.LETTER,
    val orientation: PaperOrientation = PaperOrientation.LANDSCAPE,
    val preset: NUpPreset = NUpPreset.HALF_PAGE_2UP,
    val customCols: Int = 2,
    val customRows: Int = 2,
    val ordering: NUpOrdering = NUpOrdering.SEQUENTIAL,
    val marginMm: Float = 8f,
    val gutterMm: Float = 4f,
    val showCutLines: Boolean = true,
    val fitMode: ScaleFitMode = ScaleFitMode.CONTAIN,
)

/**
 * Half-page (2-Up) and N-Up imposition supporting Sequential, Repeat-Same-Page, and Cut & Stack.
 */
object NUpImposer {

    fun plan(
        sourcePages: List<PageDim>,
        config: NUpConfig,
        fileStem: String = "document",
    ): ImpositionPlan {
        if (sourcePages.isEmpty()) {
            return ImpositionPlan("N-Up", "No pages loaded.", emptyList(), "${fileStem}_nup")
        }

        val cols = (if (config.preset == NUpPreset.CUSTOM) config.customCols else config.preset.cols).coerceIn(1, 6)
        val rows = (if (config.preset == NUpPreset.CUSTOM) config.customRows else config.preset.rows).coerceIn(1, 6)
        val slotsPerSheet = cols * rows

        val firstPage = sourcePages.first()
        val sheetDim = config.paperSize.dimensions(config.orientation, firstPage.aspectRatio)
        val sheetW = sheetDim.widthPt
        val sheetH = sheetDim.heightPt

        val marginPt = config.marginMm.coerceAtLeast(0f) * MM_TO_PT
        val gutterPt = config.gutterMm.coerceAtLeast(0f) * MM_TO_PT
        val cellW = ((sheetW - 2f * marginPt - (cols - 1) * gutterPt) / cols).coerceAtLeast(10f)
        val cellH = ((sheetH - 2f * marginPt - (rows - 1) * gutterPt) / rows).coerceAtLeast(10f)

        val totalSheets = when (config.ordering) {
            NUpOrdering.SEQUENTIAL -> ceil(sourcePages.size.toDouble() / slotsPerSheet).toInt()
            NUpOrdering.REPEAT_SAME_PAGE -> sourcePages.size
            NUpOrdering.CUT_AND_STACK -> ceil(sourcePages.size.toDouble() / slotsPerSheet).toInt()
        }

        val guides = buildCutGuides(sheetW, sheetH, marginPt, gutterPt, cols, rows, cellW, cellH, config.showCutLines)
        val sheets = ArrayList<OutputSheet>(totalSheets)

        for (s in 0 until totalSheets) {
            val placements = ArrayList<PagePlacement>(slotsPerSheet)
            val pageNumbersForLabel = mutableListOf<String>()

            for (slotIdx in 0 until slotsPerSheet) {
                val r = slotIdx / cols
                val c = slotIdx % cols
                val x = marginPt + c * (cellW + gutterPt)
                val y = sheetH - marginPt - (r + 1) * cellH - r * gutterPt
                val slotRect = PdfRect(x, y, cellW, cellH)

                val srcIdx = when (config.ordering) {
                    NUpOrdering.SEQUENTIAL -> {
                        val candidate = s * slotsPerSheet + slotIdx
                        if (candidate < sourcePages.size) candidate else -1
                    }
                    NUpOrdering.REPEAT_SAME_PAGE -> s
                    NUpOrdering.CUT_AND_STACK -> {
                        val candidate = slotIdx * totalSheets + s
                        if (candidate < sourcePages.size) candidate else -1
                    }
                }

                if (srcIdx >= 0) {
                    val content = PlacementTransformMath.fitRect(sourcePages[srcIdx], slotRect, fitMode = config.fitMode)
                    placements += PagePlacement(srcIdx, slotRect, content, rotationDegrees = 0, clipToSlot = true)
                    pageNumbersForLabel += "P${srcIdx + 1}"
                } else {
                    placements += PagePlacement(-1, slotRect, slotRect, rotationDegrees = 0, clipToSlot = true)
                    pageNumbersForLabel += "–"
                }
            }

            sheets += OutputSheet(
                sheetIndex = s,
                widthPt = sheetW,
                heightPt = sheetH,
                label = "Sheet ${s + 1}/$totalSheets (${pageNumbersForLabel.joinToString(", ")})",
                placements = placements,
                guides = guides,
            )
        }

        return ImpositionPlan(
            modeTitle = "${slotsPerSheet}-Up (${cols}×${rows})",
            summary = "$totalSheets sheet(s) • ${slotsPerSheet} per sheet • ${config.ordering.displayName}",
            sheets = sheets,
            suggestedFileStem = "${fileStem}_${slotsPerSheet}up_${config.ordering.name.lowercase()}",
        )
    }

    private fun buildCutGuides(
        sheetW: Float,
        sheetH: Float,
        marginPt: Float,
        gutterPt: Float,
        cols: Int,
        rows: Int,
        cellW: Float,
        cellH: Float,
        enabled: Boolean,
    ): List<GuideMark> {
        if (!enabled) return emptyList()
        val list = mutableListOf<GuideMark>()
        for (c in 1 until cols) {
            val gx = marginPt + c * cellW + (c - 0.5f) * gutterPt
            list += GuideMark.Line(gx, marginPt, gx, sheetH - marginPt, GuideStyle.CUT_LINE)
        }
        for (r in 1 until rows) {
            val gy = sheetH - marginPt - r * cellH - (r - 0.5f) * gutterPt
            list += GuideMark.Line(marginPt, gy, sheetW - marginPt, gy, GuideStyle.CUT_LINE)
        }
        return list
    }
}
