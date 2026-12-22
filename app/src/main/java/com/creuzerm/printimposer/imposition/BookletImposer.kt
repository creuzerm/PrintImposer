package com.creuzerm.printimposer.imposition

import kotlin.math.ceil

enum class BookletSubMode(val displayName: String) {
    SINGLE_BOOKLET("Single Booklet"),
    MULTI_SIGNATURE("Multi-Signature"),
}

enum class BookletOutputStyle(val displayName: String) {
    IMPOSED_2UP_SPREADS("2-Up Printer Spreads"),
    SHUFFLED_SINGLE_PAGES("Shuffled Single Pages"),
}

data class SignatureOption(
    val sigSize: Int,
    val numSheets: Int,
    val numSignatures: Int,
    val totalPages: Int,
    val blanksAdded: Int,
    val label: String,
)

data class SignatureOptionsResult(
    val options: List<SignatureOption>,
    val bestSignatureSize: Int?,
)

data class BookletConfig(
    val paperSize: PaperSize = PaperSize.LETTER,
    val subMode: BookletSubMode = BookletSubMode.MULTI_SIGNATURE,
    val signatureSize: Int = 16,
    val addFlyleaves: Boolean = false,
    val creepMm: Float = 0f,
    val duplexFlip: DuplexFlip = DuplexFlip.SHORT_EDGE,
    val outputStyle: BookletOutputStyle = BookletOutputStyle.IMPOSED_2UP_SPREADS,
    val marginMm: Float = 4f,
    val gutterMm: Float = 0f,
    val showFoldMarks: Boolean = true,
    val readingDirection: ReadingDirection = ReadingDirection.LEFT_TO_RIGHT,
)

/**
 * Booklet & Multi-Signature imposition engine ported directly from PDF-Signature-Imposer.
 */
object BookletImposer {

    val DEFAULT_SIGNATURE_SIZES = listOf(4, 8, 12, 16, 20, 24, 28, 32, 36, 40)

    /**
     * Port of signature_logic.js#calculateSignatureOptions.
     * Auto-selects the most efficient signature size within 16..32 (fewest blank padding pages).
     */
    fun calculateSignatureOptions(
        originalPageCount: Int,
        isFlyleafEnabled: Boolean,
        availableSizes: List<Int> = DEFAULT_SIGNATURE_SIZES,
    ): SignatureOptionsResult {
        if (originalPageCount <= 0) {
            return SignatureOptionsResult(options = emptyList(), bestSignatureSize = null)
        }

        val adjustedPageCount = if (isFlyleafEnabled && originalPageCount >= 2) {
            originalPageCount + 2
        } else {
            originalPageCount
        }

        var minBlanks = Int.MAX_VALUE
        var bestSignatureSize: Int? = null
        val options = mutableListOf<SignatureOption>()

        for (sigSize in availableSizes) {
            if (sigSize <= 0 || sigSize % 4 != 0) continue

            val numSheets = sigSize / 4
            val numSignatures = ceil(adjustedPageCount.toDouble() / sigSize).toInt().coerceAtLeast(1)
            val totalPages = numSignatures * sigSize
            val blanksAdded = totalPages - adjustedPageCount

            options += SignatureOption(
                sigSize = sigSize,
                numSheets = numSheets,
                numSignatures = numSignatures,
                totalPages = totalPages,
                blanksAdded = blanksAdded,
                label = "$sigSize pages ($numSheets sheets) — $numSignatures sigs, adds $blanksAdded blank(s)",
            )

            if (sigSize in 16..32 && blanksAdded < minBlanks) {
                minBlanks = blanksAdded
                bestSignatureSize = sigSize
            }
        }

        return SignatureOptionsResult(options = options, bestSignatureSize = bestSignatureSize)
    }

    /**
     * Port of imposition_logic.js#generateImpositionMap.
     * Processes each signature sequentially (never interleaves signatures).
     * For each sheet inside a signature: Front (High, Low), Back (Low+1, High-1).
     */
    fun generateImpositionMap(pageCount: Int, signatureSize: Int): IntArray {
        if (pageCount <= 0) return IntArray(0)
        val validSigSize = signatureSize.coerceAtLeast(4).let { if (it % 4 == 0) it else ((it / 4) + 1) * 4 }
        val totalSignatures = ceil(pageCount.toDouble() / validSigSize).toInt()
        val impositionMap = IntArray(totalSignatures * validSigSize)
        var idx = 0

        for (sigIndex in 0 until totalSignatures) {
            val sigStartPage = sigIndex * validSigSize
            val sheetsInSig = validSigSize / 4

            for (sheet in 0 until sheetsInSig) {
                val lowLocal = sheet * 2
                val highLocal = validSigSize - 1 - (sheet * 2)

                impositionMap[idx++] = sigStartPage + highLocal
                impositionMap[idx++] = sigStartPage + lowLocal
                impositionMap[idx++] = sigStartPage + lowLocal + 1
                impositionMap[idx++] = sigStartPage + highLocal - 1
            }
        }
        return impositionMap
    }

    /**
     * Builds the logical ordered sequence of source page indices (with -1 for flyleaves/blanks).
     */
    fun buildLogicalPageSequence(originalPageCount: Int, addFlyleaves: Boolean): List<Int> {
        if (originalPageCount <= 0) return emptyList()
        if (!addFlyleaves || originalPageCount < 2) {
            return (0 until originalPageCount).toList()
        }
        val list = ArrayList<Int>(originalPageCount + 2)
        list.add(0) // Front cover
        list.add(-1) // Inside front flyleaf
        for (i in 1 until originalPageCount - 1) {
            list.add(i)
        }
        list.add(-1) // Inside back flyleaf
        list.add(originalPageCount - 1) // Back cover
        return list
    }

    /**
     * Port of layout_logic.js#calculateImpositionOffsets for creep compensation.
     */
    fun calculateCreepShiftPt(
        sheetIndexInSignature: Int,
        totalSheetsInSignature: Int,
        creepPt: Float,
    ): Float {
        if (totalSheetsInSignature <= 1 || creepPt <= 0f) return 0f
        return (sheetIndexInSignature.toFloat() / (totalSheetsInSignature - 1).toFloat()) * creepPt
    }

    fun plan(
        sourcePages: List<PageDim>,
        config: BookletConfig,
        fileStem: String = "document",
    ): ImpositionPlan {
        if (sourcePages.isEmpty()) {
            return ImpositionPlan("Booklet", "No pages loaded.", emptyList(), "${fileStem}_booklet")
        }

        val logicalPages = buildLogicalPageSequence(sourcePages.size, config.addFlyleaves)
        val effectiveSigSize = when (config.subMode) {
            BookletSubMode.SINGLE_BOOKLET -> {
                val n = logicalPages.size
                ((n + 3) / 4) * 4
            }
            BookletSubMode.MULTI_SIGNATURE -> {
                config.signatureSize.coerceAtLeast(4).let { if (it % 4 == 0) it else ((it / 4) + 1) * 4 }
            }
        }

        val rawMap = generateImpositionMap(logicalPages.size, effectiveSigSize)
        val mappedSourceIndices = rawMap.map { logicalIdx ->
            if (logicalIdx in logicalPages.indices) logicalPages[logicalIdx] else -1
        }

        val numSignatures = rawMap.size / effectiveSigSize
        val sheetsPerSig = effectiveSigSize / 4

        if (config.outputStyle == BookletOutputStyle.SHUFFLED_SINGLE_PAGES) {
            val portraitDim = config.paperSize.dimensions(PaperOrientation.PORTRAIT)
            val marginPt = config.marginMm.coerceAtLeast(0f) * MM_TO_PT
            val slot = PdfRect(
                x = marginPt,
                y = marginPt,
                width = (portraitDim.widthPt - 2f * marginPt).coerceAtLeast(10f),
                height = (portraitDim.heightPt - 2f * marginPt).coerceAtLeast(10f),
            )
            val sheets = mappedSourceIndices.mapIndexed { outIdx, srcIdx ->
                val placements = if (srcIdx >= 0) {
                    val content = PlacementTransformMath.fitRect(sourcePages[srcIdx], slot)
                    listOf(PagePlacement(srcIdx, slot, content, rotationDegrees = 0))
                } else {
                    listOf(PagePlacement(-1, slot, slot))
                }
                val sigNo = (outIdx / effectiveSigSize) + 1
                val pageLabel = if (srcIdx >= 0) "P${srcIdx + 1}" else "Blank"
                OutputSheet(
                    sheetIndex = outIdx,
                    widthPt = portraitDim.widthPt,
                    heightPt = portraitDim.heightPt,
                    label = "Page ${outIdx + 1} (Sig $sigNo • $pageLabel)",
                    placements = placements,
                )
            }
            return ImpositionPlan(
                modeTitle = "Booklet (Shuffled Singles)",
                summary = "${mappedSourceIndices.size} pages • $numSignatures signature(s) of $effectiveSigSize pp",
                sheets = sheets,
                suggestedFileStem = "${fileStem}_sig${effectiveSigSize}_shuffled",
            )
        }

        // Imposed 2-up landscape spreads
        val landscapeDim = config.paperSize.dimensions(PaperOrientation.LANDSCAPE)
        val sheetW = landscapeDim.widthPt
        val sheetH = landscapeDim.heightPt
        val halfW = sheetW / 2f
        val marginPt = config.marginMm.coerceAtLeast(0f) * MM_TO_PT
        val halfGutterPt = (config.gutterMm.coerceAtLeast(0f) * MM_TO_PT) / 2f
        val creepPt = config.creepMm.coerceAtLeast(0f) * MM_TO_PT

        val leftBaseSlot = PdfRect(
            x = marginPt,
            y = marginPt,
            width = (halfW - marginPt - halfGutterPt).coerceAtLeast(10f),
            height = (sheetH - 2f * marginPt).coerceAtLeast(10f),
        )
        val rightBaseSlot = PdfRect(
            x = halfW + halfGutterPt,
            y = marginPt,
            width = (halfW - marginPt - halfGutterPt).coerceAtLeast(10f),
            height = (sheetH - 2f * marginPt).coerceAtLeast(10f),
        )

        val sheets = mutableListOf<OutputSheet>()
        val totalSpreads = mappedSourceIndices.size / 2

        for (spreadIdx in 0 until totalSpreads) {
            val isBackSide = (spreadIdx % 2 == 1)
            val sigIndex = spreadIdx / (sheetsPerSig * 2)
            val sheetInSig = (spreadIdx / 2) % sheetsPerSig
            val creepShift = calculateCreepShiftPt(sheetInSig, sheetsPerSig, creepPt)

            val rawLeftSrc = mappedSourceIndices[spreadIdx * 2]
            val rawRightSrc = mappedSourceIndices[spreadIdx * 2 + 1]

            // Apply RTL swap if right-to-left binding
            var leftSrc = if (config.readingDirection == ReadingDirection.RIGHT_TO_LEFT) rawRightSrc else rawLeftSrc
            var rightSrc = if (config.readingDirection == ReadingDirection.RIGHT_TO_LEFT) rawLeftSrc else rawRightSrc
            var rotation = 0

            // Long-edge duplex flip rotates back sides 180 degrees and swaps left/right slots
            if (isBackSide && config.duplexFlip == DuplexFlip.LONG_EDGE) {
                val tmp = leftSrc
                leftSrc = rightSrc
                rightSrc = tmp
                rotation = 180
            }

            // Creep moves inner sheets closer to the spine fold
            val leftSlot = leftBaseSlot.copy(x = leftBaseSlot.x + creepShift)
            val rightSlot = rightBaseSlot.copy(x = rightBaseSlot.x - creepShift)

            val placements = buildList {
                add(
                    if (leftSrc >= 0) {
                        val content = PlacementTransformMath.fitRect(sourcePages[leftSrc], leftSlot, rotation)
                        PagePlacement(leftSrc, leftSlot, content, rotation)
                    } else {
                        PagePlacement(-1, leftSlot, leftSlot, rotation)
                    }
                )
                add(
                    if (rightSrc >= 0) {
                        val content = PlacementTransformMath.fitRect(sourcePages[rightSrc], rightSlot, rotation)
                        PagePlacement(rightSrc, rightSlot, content, rotation)
                    } else {
                        PagePlacement(-1, rightSlot, rightSlot, rotation)
                    }
                )
            }

            val guides = if (config.showFoldMarks) {
                val tick = 10f
                listOf(
                    GuideMark.Line(halfW, 0f, halfW, tick, GuideStyle.FOLD_LINE),
                    GuideMark.Line(halfW, sheetH - tick, halfW, sheetH, GuideStyle.FOLD_LINE),
                    GuideMark.Line(halfW, sheetH / 2f - tick / 2f, halfW, sheetH / 2f + tick / 2f, GuideStyle.FOLD_LINE),
                )
            } else {
                emptyList()
            }

            val sideLabel = if (isBackSide) "Back" else "Front"
            val lTag = if (leftSrc >= 0) "P${leftSrc + 1}" else "Blank"
            val rTag = if (rightSrc >= 0) "P${rightSrc + 1}" else "Blank"
            sheets += OutputSheet(
                sheetIndex = spreadIdx,
                widthPt = sheetW,
                heightPt = sheetH,
                label = "Sig ${sigIndex + 1} • Sheet ${sheetInSig + 1} $sideLabel ($lTag | $rTag)",
                placements = placements,
                guides = guides,
            )
        }

        val totalPhysicalSheets = totalSpreads / 2
        val summary = buildString {
            append("$totalPhysicalSheets physical sheet(s) ($totalSpreads spreads)")
            if (config.subMode == BookletSubMode.MULTI_SIGNATURE) {
                append(" • $numSignatures sig(s) × $effectiveSigSize pp")
            }
            if (config.addFlyleaves && sourcePages.size >= 2) {
                append(" • +2 flyleaves")
            }
        }

        return ImpositionPlan(
            modeTitle = "Booklet 2-Up",
            summary = summary,
            sheets = sheets,
            suggestedFileStem = "${fileStem}_booklet_${effectiveSigSize}pp",
        )
    }
}
