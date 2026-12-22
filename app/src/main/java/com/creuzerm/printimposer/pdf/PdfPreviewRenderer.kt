package com.creuzerm.printimposer.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import kotlin.math.roundToInt

/**
 * Renders pages from a generated PDF file into Bitmaps via Android's native [PdfRenderer].
 */
object PdfPreviewRenderer {

    fun renderPage(pdfFile: File, pageIndex: Int, maxWidthPx: Int = 1080): Bitmap? {
        if (!pdfFile.exists() || pageIndex < 0) return null
        return ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (pageIndex >= renderer.pageCount) return null
                renderer.openPage(pageIndex).use { page ->
                    val scale = maxWidthPx.toFloat() / page.width.coerceAtLeast(1)
                    val targetW = (page.width * scale).roundToInt().coerceIn(64, 1800)
                    val targetH = (page.height * scale).roundToInt().coerceIn(64, 2400)
                    val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    canvas.drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }
        }
    }
}
