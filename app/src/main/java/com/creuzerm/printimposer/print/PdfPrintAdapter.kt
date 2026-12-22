package com.creuzerm.printimposer.print

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.creuzerm.printimposer.imposition.OutputSheet
import com.creuzerm.printimposer.imposition.PaperSize
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Streams a generated print-ready PDF directly into Android's PrintManager system print dialog.
 */
class PdfPrintAdapter(
    private val pdfFile: File,
    private val jobName: String,
) : PrintDocumentAdapter() {

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder(jobName)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
            .build()
        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
    ) {
        try {
            FileInputStream(pdfFile).use { input ->
                FileOutputStream(destination.fileDescriptor).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        if (cancellationSignal?.isCanceled == true) {
                            callback.onWriteCancelled()
                            return
                        }
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (t: Throwable) {
            callback.onWriteFailed(t.message ?: "Failed to write PDF to print spooler.")
        }
    }

    companion object {
        fun launchPrintJob(
            context: Context,
            pdfFile: File,
            jobName: String,
            paperSize: PaperSize,
            firstSheet: OutputSheet?,
        ) {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val baseMedia = when (paperSize) {
                PaperSize.LETTER -> PrintAttributes.MediaSize.NA_LETTER
                PaperSize.LEGAL -> PrintAttributes.MediaSize.NA_LEGAL
                PaperSize.TABLOID -> PrintAttributes.MediaSize.NA_TABLOID
                PaperSize.A4 -> PrintAttributes.MediaSize.ISO_A4
                PaperSize.A3 -> PrintAttributes.MediaSize.ISO_A3
                PaperSize.A5 -> PrintAttributes.MediaSize.ISO_A5
                PaperSize.HALF_LETTER -> PrintAttributes.MediaSize.NA_JUNIOR_LEGAL
            }
            val isLandscape = firstSheet != null && firstSheet.widthPt > firstSheet.heightPt
            val sizedMedia = if (isLandscape) baseMedia.asLandscape() else baseMedia.asPortrait()
            val attrs = PrintAttributes.Builder()
                .setMediaSize(sizedMedia)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()

            printManager.print(jobName, PdfPrintAdapter(pdfFile, jobName), attrs)
        }
    }
}
