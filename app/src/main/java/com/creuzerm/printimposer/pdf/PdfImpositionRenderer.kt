package com.creuzerm.printimposer.pdf

import android.content.Context
import com.creuzerm.printimposer.imposition.GuideMark
import com.creuzerm.printimposer.imposition.GuideStyle
import com.creuzerm.printimposer.imposition.ImpositionPlan
import com.creuzerm.printimposer.imposition.PagePlacement
import com.creuzerm.printimposer.imposition.PdfRect
import com.creuzerm.printimposer.imposition.PlacementTransformMath
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.multipdf.LayerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.util.Matrix
import java.io.File

/**
 * Renders any [ImpositionPlan] into a print-ready vector PDF using PDFBox-Android Form XObjects
 * for PDF sources and EXIF-oriented LosslessFactory images for image sources.
 */
object PdfImpositionRenderer {

    fun render(
        context: Context,
        source: SourceDocument,
        plan: ImpositionPlan,
    ): File {
        PDFBoxResourceLoader.init(context.applicationContext)
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Clean old temporary export files older than this render
        exportsDir.listFiles()?.forEach { old ->
            if (old.isFile && old.extension.equals("pdf", ignoreCase = true)) {
                old.delete()
            }
        }
        val outFile = File(exportsDir, "${plan.suggestedFileStem}.pdf")

        PDDocument().use { targetDoc ->
            when (source) {
                is SourceDocument.PdfSource -> renderFromPdfSource(source, plan, targetDoc)
                is SourceDocument.ImageSetSource -> renderFromImageSource(source, plan, targetDoc)
            }
            targetDoc.save(outFile)
        }
        return outFile
    }

    private fun renderFromPdfSource(
        source: SourceDocument.PdfSource,
        plan: ImpositionPlan,
        targetDoc: PDDocument,
    ) {
        PDDocument.load(source.file).use { sourceDoc ->
            val layerUtility = LayerUtility(targetDoc)
            val formCache = HashMap<Int, Pair<PDFormXObject, PdfRect>>()

            for (sheet in plan.sheets) {
                val pdPage = PDPage(PDRectangle(sheet.widthPt, sheet.heightPt))
                targetDoc.addPage(pdPage)

                PDPageContentStream(targetDoc, pdPage).use { cs ->
                    for (placement in sheet.placements) {
                        if (placement.isBlank) {
                            drawNonEmptyBlankMarker(cs, placement.slotRect)
                            continue
                        }
                        val cached = formCache.getOrPut(placement.sourcePageIndex) {
                            val form = layerUtility.importPageAsForm(sourceDoc, placement.sourcePageIndex)
                            val visualBox = resolveVisualFormBox(sourceDoc.getPage(placement.sourcePageIndex), form)
                            form to visualBox
                        }
                        drawFormPlacement(cs, cached.first, cached.second, placement)
                    }
                    drawGuides(cs, sheet.guides)
                }
            }
        }
    }

    private fun renderFromImageSource(
        source: SourceDocument.ImageSetSource,
        plan: ImpositionPlan,
        targetDoc: PDDocument,
    ) {
        val imageCache = HashMap<Int, PDImageXObject>()

        for (sheet in plan.sheets) {
            val pdPage = PDPage(PDRectangle(sheet.widthPt, sheet.heightPt))
            targetDoc.addPage(pdPage)

            PDPageContentStream(targetDoc, pdPage).use { cs ->
                for (placement in sheet.placements) {
                    if (placement.isBlank) {
                        drawNonEmptyBlankMarker(cs, placement.slotRect)
                        continue
                    }
                    val pdImage = imageCache.getOrPut(placement.sourcePageIndex) {
                        val file = source.imageFiles[placement.sourcePageIndex]
                        val bmp = SourceDocumentLoader.decodeBitmapWithExif(file)
                        try {
                            LosslessFactory.createFromImage(targetDoc, bmp)
                        } finally {
                            bmp.recycle()
                        }
                    }
                    drawImagePlacement(cs, pdImage, placement)
                }
                drawGuides(cs, sheet.guides)
            }
        }
    }

    /**
     * LayerUtility.importPageAsForm normalizes rotated / offset pages into (0, 0, visualW, visualH)
     * via form.matrix. Measure the transformed BBox corners to obtain the exact post-form.matrix box.
     */
    private fun resolveVisualFormBox(srcPage: PDPage, form: PDFormXObject): PdfRect {
        val bbox = form.bBox ?: srcPage.cropBox ?: srcPage.mediaBox
        val m = form.matrix
        val pts = floatArrayOf(
            bbox.lowerLeftX, bbox.lowerLeftY,
            bbox.upperRightX, bbox.lowerLeftY,
            bbox.lowerLeftX, bbox.upperRightY,
            bbox.upperRightX, bbox.upperRightY,
        )
        m.createAffineTransform().transform(pts, 0, pts, 0, 4)
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (i in 0 until 4) {
            val px = pts[i * 2]
            val py = pts[i * 2 + 1]
            if (px < minX) minX = px
            if (py < minY) minY = py
            if (px > maxX) maxX = px
            if (py > maxY) maxY = py
        }
        return PdfRect(minX, minY, (maxX - minX).coerceAtLeast(1f), (maxY - minY).coerceAtLeast(1f))
    }

    private fun drawFormPlacement(
        cs: PDPageContentStream,
        form: PDFormXObject,
        visualBox: PdfRect,
        placement: PagePlacement,
    ) {
        cs.saveGraphicsState()
        if (placement.clipToSlot) {
            cs.addRect(
                placement.slotRect.x,
                placement.slotRect.y,
                placement.slotRect.width,
                placement.slotRect.height,
            )
            cs.clip()
        }
        val coeff = PlacementTransformMath.computeAffineCoefficients(
            sourceBBox = visualBox,
            contentRect = placement.contentRect,
            rotationDegrees = placement.rotationDegrees,
        )
        cs.transform(Matrix(coeff[0], coeff[1], coeff[2], coeff[3], coeff[4], coeff[5]))
        cs.drawForm(form)
        cs.restoreGraphicsState()
    }

    private fun drawImagePlacement(
        cs: PDPageContentStream,
        image: PDImageXObject,
        placement: PagePlacement,
    ) {
        cs.saveGraphicsState()
        if (placement.clipToSlot) {
            cs.addRect(
                placement.slotRect.x,
                placement.slotRect.y,
                placement.slotRect.width,
                placement.slotRect.height,
            )
            cs.clip()
        }
        // PDPageContentStream.drawImage(img, 0, 0, 1, 1) draws into unit square [0..1]x[0..1]
        val coeff = PlacementTransformMath.computeAffineCoefficients(
            sourceBBox = PdfRect(0f, 0f, 1f, 1f),
            contentRect = placement.contentRect,
            rotationDegrees = placement.rotationDegrees,
        )
        cs.transform(Matrix(coeff[0], coeff[1], coeff[2], coeff[3], coeff[4], coeff[5]))
        cs.drawImage(image, 0f, 0f, 1f, 1f)
        cs.restoreGraphicsState()
    }

    /**
     * Ensures blank/flyleaf pages always carry non-empty content stream operators so downstream
     * PDF viewers and print drivers never reject empty content streams.
     */
    private fun drawNonEmptyBlankMarker(cs: PDPageContentStream, slot: PdfRect) {
        cs.saveGraphicsState()
        cs.beginText()
        cs.setFont(PDType1Font.HELVETICA, 1f)
        cs.setNonStrokingColor(1f, 1f, 1f)
        cs.newLineAtOffset(slot.x, slot.y)
        cs.showText(" ")
        cs.endText()
        cs.restoreGraphicsState()
    }

    private fun drawGuides(cs: PDPageContentStream, guides: List<GuideMark>) {
        if (guides.isEmpty()) return
        for (guide in guides) {
            when (guide) {
                is GuideMark.Line -> {
                    cs.saveGraphicsState()
                    when (guide.style) {
                        GuideStyle.CROP_MARK -> {
                            cs.setStrokingColor(0.25f, 0.25f, 0.25f)
                            cs.setLineWidth(0.6f)
                            cs.setLineDashPattern(floatArrayOf(), 0f)
                        }
                        GuideStyle.FOLD_LINE -> {
                            cs.setStrokingColor(0.25f, 0.45f, 0.78f)
                            cs.setLineWidth(0.65f)
                            cs.setLineDashPattern(floatArrayOf(4f, 3f), 0f)
                        }
                        GuideStyle.CUT_LINE -> {
                            cs.setStrokingColor(0.45f, 0.45f, 0.45f)
                            cs.setLineWidth(0.6f)
                            cs.setLineDashPattern(floatArrayOf(3f, 3f), 0f)
                        }
                        GuideStyle.OVERLAP_GUIDE -> {
                            cs.setStrokingColor(0.85f, 0.42f, 0.15f)
                            cs.setLineWidth(0.6f)
                            cs.setLineDashPattern(floatArrayOf(5f, 3f), 0f)
                        }
                        GuideStyle.SLIT_CUT -> {
                            cs.setStrokingColor(0.82f, 0.18f, 0.18f)
                            cs.setLineWidth(1.2f)
                            cs.setLineDashPattern(floatArrayOf(), 0f)
                        }
                    }
                    cs.moveTo(guide.x1, guide.y1)
                    cs.lineTo(guide.x2, guide.y2)
                    cs.stroke()
                    cs.restoreGraphicsState()
                }
                is GuideMark.Label -> {
                    cs.saveGraphicsState()
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA, guide.fontSizePt)
                    cs.setNonStrokingColor(0.35f, 0.38f, 0.45f)
                    cs.newLineAtOffset(guide.x, guide.y)
                    cs.showText(guide.text)
                    cs.endText()
                    cs.restoreGraphicsState()
                }
            }
        }
    }
}
