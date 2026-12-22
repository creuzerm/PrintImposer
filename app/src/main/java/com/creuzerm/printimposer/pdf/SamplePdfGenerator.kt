package com.creuzerm.printimposer.pdf

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.File

/**
 * Generates crisp vector sample PDFs on-device so users can test Booklet, Zine, N-Up, and Poster
 * imposition workflows immediately without needing external files.
 */
object SamplePdfGenerator {

    fun generateNumberedSample(
        context: Context,
        pageCount: Int,
        pageSize: PDRectangle = PDRectangle(396f, 612f), // Half-letter default
        fileName: String = "sample_${pageCount}pp.pdf",
        title: String = "Sample ${pageCount}-Page Booklet",
    ): SourceDocument.PdfSource {
        PDFBoxResourceLoader.init(context.applicationContext)
        val inputsDir = File(context.cacheDir, "inputs").apply { mkdirs() }
        val outFile = File(inputsDir, fileName)

        PDDocument().use { doc ->
            val fontBold = PDType1Font.HELVETICA_BOLD
            val fontReg = PDType1Font.HELVETICA
            val w = pageSize.width
            val h = pageSize.height

            for (idx in 0 until pageCount) {
                val page = PDPage(pageSize)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { cs ->
                    // Subtle border frame
                    cs.setStrokingColor(0.25f, 0.35f, 0.55f)
                    cs.setLineWidth(1.5f)
                    cs.addRect(20f, 20f, w - 40f, h - 40f)
                    cs.stroke()

                    // Header bar
                    cs.setNonStrokingColor(0.12f, 0.23f, 0.37f)
                    cs.addRect(20f, h - 68f, w - 40f, 48f)
                    cs.fill()

                    cs.beginText()
                    cs.setFont(fontBold, 14f)
                    cs.setNonStrokingColor(1f, 1f, 1f)
                    cs.newLineAtOffset(34f, h - 49f)
                    cs.showText(title)
                    cs.endText()

                    // Big centered page number
                    val numStr = "${idx + 1}"
                    val numFontSize = 84f
                    val numWidth = fontBold.getStringWidth(numStr) / 1000f * numFontSize
                    cs.beginText()
                    cs.setFont(fontBold, numFontSize)
                    cs.setNonStrokingColor(0.12f, 0.23f, 0.37f)
                    cs.newLineAtOffset((w - numWidth) / 2f, h / 2f - 22f)
                    cs.showText(numStr)
                    cs.endText()

                    // Orientation marker arrow / label at top-center
                    val topText = "TOP EDGE (HEAD)"
                    val topW = fontReg.getStringWidth(topText) / 1000f * 10f
                    cs.beginText()
                    cs.setFont(fontReg, 10f)
                    cs.setNonStrokingColor(0.35f, 0.42f, 0.52f)
                    cs.newLineAtOffset((w - topW) / 2f, h - 92f)
                    cs.showText(topText)
                    cs.endText()

                    // Footer metadata
                    val role = when (idx) {
                        0 -> "Front Cover • Page 1 of $pageCount"
                        pageCount - 1 -> "Back Cover • Page $pageCount of $pageCount"
                        else -> "Page ${idx + 1} of $pageCount"
                    }
                    val roleW = fontReg.getStringWidth(role) / 1000f * 11f
                    cs.beginText()
                    cs.setFont(fontReg, 11f)
                    cs.setNonStrokingColor(0.25f, 0.32f, 0.42f)
                    cs.newLineAtOffset((w - roleW) / 2f, 40f)
                    cs.showText(role)
                    cs.endText()
                }
            }
            doc.save(outFile)
        }

        return SourceDocumentLoader.loadPdfFile(outFile, title)
    }

    fun generatePosterSample(context: Context): SourceDocument.PdfSource {
        PDFBoxResourceLoader.init(context.applicationContext)
        val inputsDir = File(context.cacheDir, "inputs").apply { mkdirs() }
        val outFile = File(inputsDir, "sample_poster.pdf")
        val size = PDRectangle.LETTER

        PDDocument().use { doc ->
            val page = PDPage(size)
            doc.addPage(page)
            val w = size.width
            val h = size.height
            val fontBold = PDType1Font.HELVETICA_BOLD
            val fontReg = PDType1Font.HELVETICA

            PDPageContentStream(doc, page).use { cs ->
                // Outer colored frame
                cs.setNonStrokingColor(0.95f, 0.97f, 1.0f)
                cs.addRect(0f, 0f, w, h)
                cs.fill()

                // Quadrant accents so tiling alignment is obvious
                cs.setNonStrokingColor(0.18f, 0.42f, 0.72f)
                cs.addRect(36f, h / 2f + 12f, w / 2f - 48f, h / 2f - 48f)
                cs.fill()

                cs.setNonStrokingColor(0.14f, 0.56f, 0.49f)
                cs.addRect(w / 2f + 12f, h / 2f + 12f, w / 2f - 48f, h / 2f - 48f)
                cs.fill()

                cs.setNonStrokingColor(0.84f, 0.45f, 0.16f)
                cs.addRect(36f, 36f, w / 2f - 48f, h / 2f - 48f)
                cs.fill()

                cs.setNonStrokingColor(0.45f, 0.30f, 0.68f)
                cs.addRect(w / 2f + 12f, 36f, w / 2f - 48f, h / 2f - 48f)
                cs.fill()

                // Center medallion
                cs.setNonStrokingColor(1f, 1f, 1f)
                cs.addRect(90f, h / 2f - 70f, w - 180f, 140f)
                cs.fill()
                cs.setStrokingColor(0.10f, 0.15f, 0.25f)
                cs.setLineWidth(3f)
                cs.addRect(90f, h / 2f - 70f, w - 180f, 140f)
                cs.stroke()

                val title = "POSTER TEST"
                val tw = fontBold.getStringWidth(title) / 1000f * 38f
                cs.beginText()
                cs.setFont(fontBold, 38f)
                cs.setNonStrokingColor(0.10f, 0.15f, 0.25f)
                cs.newLineAtOffset((w - tw) / 2f, h / 2f + 8f)
                cs.showText(title)
                cs.endText()

                val sub = "Check seam alignment across tiled sheets"
                val sw = fontReg.getStringWidth(sub) / 1000f * 13f
                cs.beginText()
                cs.setFont(fontReg, 13f)
                cs.setNonStrokingColor(0.28f, 0.34f, 0.44f)
                cs.newLineAtOffset((w - sw) / 2f, h / 2f - 28f)
                cs.showText(sub)
                cs.endText()
            }
            doc.save(outFile)
        }

        return SourceDocumentLoader.loadPdfFile(outFile, "Sample Poster Graphic")
    }
}
