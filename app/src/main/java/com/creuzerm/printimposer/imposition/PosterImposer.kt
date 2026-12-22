package com.creuzerm.printimposer.imposition

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

enum class PosterSizingMode(val displayName: String) {
    GRID("Grid (Cols × Rows)"),
    SCALE_PERCENT("Scale %"),
}

data class PosterConfig(
    val paperSize: PaperSize = PaperSize.LETTER,
    val orientation: PaperOrientation = PaperOrientation.PORTRAIT,
    val targetPageIndex: Int = 0,
    val sizingMode: PosterSizingMode = PosterSizingMode.GRID,
    val columns: Int = 2,
    val rows: Int = 2,
    val scalePercent: Int = 200,
    val marginMm: Float = 8f,
    val overlapMm: Float = 10f,
    val showCutMarks: Boolean = true,
    val showTileLabels: Boolean = true,
    val centerArtwork: Boolean = true,
)

/**
 * Multi-page tiled poster imposition with exact overlap bands, clip bounds, and trim guides.
 */
object PosterImposer {

    fun plan(
        sourcePages: List<PageDim>,
        config: PosterConfig,
        fileStem: String = "document",
    ): ImpositionPlan {
        if (sourcePages.isEmpty()) {
            return ImpositionPlan("Poster", "No pages loaded.", emptyList(), "${fileStem}_poster")
        }

        val pageIndex = config.targetPageIndex.coerceIn(0, sourcePages.lastIndex)
        val sourceDim = sourcePages[pageIndex]
        val sheetDim = config.paperSize.dimensions(config.orientation, sourceDim.aspectRatio)
        val sheetW = sheetDim.widthPt
        val sheetH = sheetDim.heightPt

        val marginPt = (config.marginMm.coerceAtLeast(0f) * MM_TO_PT)
            .coerceAtMost(min(sheetW, sheetH) * 0.25f)
        val printableW = (sheetW - 2f * marginPt).coerceAtLeast(24f)
        val printableH = (sheetH - 2f * marginPt).coerceAtLeast(24f)

        val overlapPt = (config.overlapMm.coerceAtLeast(0f) * MM_TO_PT)
            .coerceAtMost(min(printableW, printableH) * 0.4f)
        val stepX = (printableW - overlapPt).coerceAtLeast(12f)
        val stepY = (printableH - overlapPt).coerceAtLeast(12f)

        val cols: Int
        val rows: Int
        val artW: Float
        val artH: Float

        when (config.sizingMode) {
            PosterSizingMode.GRID -> {
                cols = config.columns.coerceIn(1, 12)
                rows = config.rows.coerceIn(1, 12)
                val totalCanvasW = printableW + (cols - 1) * stepX
                val totalCanvasH = printableH + (rows - 1) * stepY
                val scale = min(totalCanvasW / sourceDim.widthPt, totalCanvasH / sourceDim.heightPt)
                artW = sourceDim.widthPt * scale
                artH = sourceDim.heightPt * scale
            }
            PosterSizingMode.SCALE_PERCENT -> {
                val factor = config.scalePercent.coerceIn(50, 1200) / 100f
                artW = sourceDim.widthPt * factor
                artH = sourceDim.heightPt * factor
                cols = if (artW <= printableW) 1 else (1 + ceil((artW - printableW) / stepX).toInt()).coerceIn(1, 12)
                rows = if (artH <= printableH) 1 else (1 + ceil((artH - printableH) / stepY).toInt()).coerceIn(1, 12)
            }
        }

        val totalCanvasW = printableW + (cols - 1) * stepX
        val totalCanvasH = printableH + (rows - 1) * stepY

        val artOriginX = if (config.centerArtwork) (totalCanvasW - artW) / 2f else 0f
        val artOriginY = if (config.centerArtwork) (totalCanvasH - artH) / 2f else (totalCanvasH - artH)

        val slotRect = PdfRect(marginPt, marginPt, printableW, printableH)
        val sheets = ArrayList<OutputSheet>(rows * cols)
        var sheetCounter = 0

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val tileCanvasX0 = c * stepX
                // r = 0 is the TOP row in visual reading order (highest Y in PDF coords)
                val tileCanvasY0 = totalCanvasH - r * stepY - printableH

                val contentRect = PdfRect(
                    x = marginPt + (artOriginX - tileCanvasX0),
                    y = marginPt + (artOriginY - tileCanvasY0),
                    width = artW,
                    height = artH,
                )

                val guides = buildList {
                    if (config.showCutMarks) {
                        val markLen = min(10f, max(4f, marginPt * 0.7f))
                        val l = slotRect.x
                        val rEdge = slotRect.right
                        val b = slotRect.y
                        val t = slotRect.top
                        // Outer corner crop marks
                        add(GuideMark.Line(l - markLen, t, l, t, GuideStyle.CROP_MARK))
                        add(GuideMark.Line(l, t, l, t + markLen, GuideStyle.CROP_MARK))
                        add(GuideMark.Line(rEdge, t, rEdge + markLen, t, GuideStyle.CROP_MARK))
                        add(GuideMark.Line(rEdge, t, rEdge, t + markLen, GuideStyle.CROP_MARK))
                        add(GuideMark.Line(l - markLen, b, l, b, GuideStyle.CROP_MARK))
                        add(GuideMark.Line(l, b - markLen, l, b, GuideStyle.CROP_MARK))
                        add(GuideMark.Line(rEdge, b, rEdge + markLen, b, GuideStyle.CROP_MARK))
                        add(GuideMark.Line(rEdge, b - markLen, rEdge, b, GuideStyle.CROP_MARK))

                        // Interior overlap seam guides
                        if (overlapPt > 0.5f) {
                            if (c > 0) {
                                val ox = l + overlapPt
                                add(GuideMark.Line(ox, b, ox, t, GuideStyle.OVERLAP_GUIDE))
                            }
                            if (c < cols - 1) {
                                val ox = rEdge - overlapPt
                                add(GuideMark.Line(ox, b, ox, t, GuideStyle.OVERLAP_GUIDE))
                            }
                            if (r > 0) {
                                val oy = t - overlapPt
                                add(GuideMark.Line(l, oy, rEdge, oy, GuideStyle.OVERLAP_GUIDE))
                            }
                            if (r < rows - 1) {
                                val oy = b + overlapPt
                                add(GuideMark.Line(l, oy, rEdge, oy, GuideStyle.OVERLAP_GUIDE))
                            }
                        }
                    }

                    if (config.showTileLabels) {
                        val labelY = max(4f, marginPt * 0.35f)
                        add(
                            GuideMark.Label(
                                x = slotRect.x,
                                y = labelY,
                                text = "Poster R${r + 1}·C${c + 1} (of ${rows}×${cols}) • Page ${pageIndex + 1}",
                                fontSizePt = 7.5f,
                            )
                        )
                    }
                }

                sheets += OutputSheet(
                    sheetIndex = sheetCounter,
                    widthPt = sheetW,
                    heightPt = sheetH,
                    label = "Tile R${r + 1}·C${c + 1} (${sheetCounter + 1}/${rows * cols})",
                    placements = listOf(
                        PagePlacement(
                            sourcePageIndex = pageIndex,
                            slotRect = slotRect,
                            contentRect = contentRect,
                            rotationDegrees = 0,
                            clipToSlot = true,
                        )
                    ),
                    guides = guides,
                )
                sheetCounter++
            }
        }

        val widthIn = "%.1f".format(artW / 72f)
        val heightIn = "%.1f".format(artH / 72f)
        return ImpositionPlan(
            modeTitle = "Poster (${cols}×${rows})",
            summary = "${rows * cols} sheet(s) • Artwork ${widthIn}×${heightIn} in • ${config.overlapMm.toInt()} mm overlap",
            sheets = sheets,
            suggestedFileStem = "${fileStem}_poster_${cols}x${rows}",
        )
    }
}
