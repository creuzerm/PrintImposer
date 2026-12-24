package com.creuzerm.printimposer.pdf

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import com.creuzerm.printimposer.imposition.PageDim
import com.creuzerm.printimposer.security.IncomingFilePolicy
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

sealed class SourceDocument {
    abstract val displayName: String
    abstract val fileStem: String
    abstract val pages: List<PageDim>

    data class PdfSource(
        val file: File,
        override val displayName: String,
        override val fileStem: String,
        override val pages: List<PageDim>,
    ) : SourceDocument()

    data class ImageSetSource(
        val imageFiles: List<File>,
        override val displayName: String,
        override val fileStem: String,
        override val pages: List<PageDim>,
    ) : SourceDocument()
}

object SourceDocumentLoader {

    /** Largest single file copied in from a picker, Share or Open with. */
    const val MAX_COPY_BYTES = 256L * 1024L * 1024L

    /** Cache folders that hold copies of opened files. Only the open document's files are kept. */
    val INPUT_CACHE_DIRS = listOf("inputs", "shared")

    fun init(context: Context) {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    fun loadFromUris(context: Context, uris: List<Uri>): SourceDocument {
        require(uris.isNotEmpty()) { "No files selected." }
        init(context)

        val resolver = context.contentResolver
        val inputsDir = File(context.cacheDir, "inputs").apply { mkdirs() }
        val firstUri = uris.first()
        val firstMime = resolver.getType(firstUri).orEmpty().lowercase()
        val firstName = queryDisplayName(resolver, firstUri) ?: "document"

        val isPdf = firstMime.contains("pdf") || firstName.lowercase().endsWith(".pdf")
        // The copies stay pinned until the caller has put the document on screen (see
        // filesOf + unpin), so a document loading at the same time can't prune them.
        return if (isPdf && uris.size == 1) {
            val stagedPdf = copyUriToCache(resolver, firstUri, inputsDir, "pdf", firstName, keepPinned = true)
            try {
                loadPdfFile(stagedPdf, firstName)
            } catch (e: Exception) {
                unpin(listOf(stagedPdf))
                throw e
            }
        } else {
            val imageFiles = ArrayList<File>(uris.size)
            try {
                uris.forEachIndexed { idx, uri ->
                    val name = queryDisplayName(resolver, uri) ?: "image_${idx + 1}.jpg"
                    val ext = IncomingFilePolicy.safeExtension(name, "jpg")
                    imageFiles += copyUriToCache(resolver, uri, inputsDir, ext, name, keepPinned = true)
                }
                loadImageFiles(imageFiles, firstName)
            } catch (e: Exception) {
                // A failed batch leaves nothing behind in the cache.
                unpin(imageFiles)
                imageFiles.forEach { it.delete() }
                throw e
            }
        }
    }

    fun loadFromStagedFiles(files: List<File>): SourceDocument {
        require(files.isNotEmpty()) { "No staged files found." }
        val first = files.first()
        return if (files.size == 1 && first.extension.equals("pdf", ignoreCase = true)) {
            loadPdfFile(first, first.name)
        } else {
            loadImageFiles(files, first.name)
        }
    }

    fun loadPdfFile(file: File, displayName: String = file.name): SourceDocument.PdfSource {
        val pages = mutableListOf<PageDim>()
        PDDocument.load(file).use { doc ->
            val count = doc.numberOfPages
            for (i in 0 until count) {
                val page = doc.getPage(i)
                val box = page.cropBox ?: page.mediaBox
                val rot = ((page.rotation % 360) + 360) % 360
                val w = if (rot == 90 || rot == 270) box.height else box.width
                val h = if (rot == 90 || rot == 270) box.width else box.height
                pages += PageDim(w.coerceAtLeast(1f), h.coerceAtLeast(1f))
            }
        }
        val stem = sanitizeStem(displayName.substringBeforeLast('.', displayName))
        return SourceDocument.PdfSource(
            file = file,
            displayName = displayName,
            fileStem = stem,
            pages = pages,
        )
    }

    fun loadImageFiles(
        files: List<File>,
        primaryName: String = files.first().name,
    ): SourceDocument.ImageSetSource {
        val pages = files.map { imageFile ->
            val (wPx, hPx) = readVisualImageDimensions(imageFile)
            // Normalize pixels to points (72 DPI baseline, preserving exact aspect ratio)
            PageDim(wPx.toFloat().coerceAtLeast(1f), hPx.toFloat().coerceAtLeast(1f))
        }
        val label = if (files.size == 1) primaryName else "${files.size} images ($primaryName…)"
        val stem = sanitizeStem(
            if (files.size == 1) primaryName.substringBeforeLast('.', primaryName)
            else "images_${files.size}pp"
        )
        return SourceDocument.ImageSetSource(
            imageFiles = files,
            displayName = label,
            fileStem = stem,
            pages = pages,
        )
    }

    fun readVisualImageDimensions(file: File): Pair<Int, Int> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var w = bounds.outWidth
        var h = bounds.outHeight
        if (w <= 0 || h <= 0) {
            w = 612
            h = 792
        }
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        return when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90,
            ExifInterface.ORIENTATION_ROTATE_270,
            ExifInterface.ORIENTATION_TRANSPOSE,
            ExifInterface.ORIENTATION_TRANSVERSE -> h to w
            else -> w to h
        }
    }

    fun decodeBitmapWithExif(file: File, maxDimensionPx: Int = 2400): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sampleSize = 1
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxSide / sampleSize > maxDimensionPx) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            ?: error("Could not decode image: ${file.name}")

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = android.graphics.Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return raw
        }

        val oriented = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (oriented !== raw) raw.recycle()
        return oriented
    }

    /**
     * Copies [uri] into [dir]. The copy is pinned while it is written; with [keepPinned] it
     * stays pinned afterwards too, and the caller must [unpin] it once the load is done.
     */
    fun copyUriToCache(
        resolver: ContentResolver,
        uri: Uri,
        dir: File,
        fallbackExt: String,
        originalName: String?,
        keepPinned: Boolean = false,
    ): File {
        dir.mkdirs()
        val ext = IncomingFilePolicy.safeExtension(originalName, fallbackExt)
        val outFile = File(dir, "src_${UUID.randomUUID()}.$ext")
        // Pinned while copying, so a slow source can't have its half-written copy pruned.
        val pinned = listOf(outFile)
        pin(pinned)
        val complete = try {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    copyBounded(input, output, MAX_COPY_BYTES)
                }
            } ?: error("Unable to open selected document.")
        } catch (e: Throwable) {
            unpin(pinned)
            throw e
        }
        if (!keepPinned || !complete) unpin(pinned)
        if (!complete) {
            outFile.delete()
            error("That file is too big to open (over ${MAX_COPY_BYTES / (1024 * 1024)} MB).")
        }
        return outFile
    }

    /** Copies at most [maxBytes]; returns false, having stopped early, when the input is larger. */
    fun copyBounded(input: InputStream, output: OutputStream, maxBytes: Long): Boolean {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return true
            total += read
            if (total > maxBytes) return false
            output.write(buffer, 0, read)
        }
    }

    /** The cached files that [doc] reads from. */
    fun filesOf(doc: SourceDocument): List<File> = when (doc) {
        is SourceDocument.PdfSource -> listOf(doc.file)
        is SourceDocument.ImageSetSource -> doc.imageFiles
    }

    // Files that a render still reads, counted so overlapping renders of one document work.
    private val pinnedFiles = mutableMapOf<String, Int>()

    /** Marks [files] as in use so [pruneInputCache] leaves them alone until [unpin]. */
    fun pin(files: Collection<File>) = synchronized(pinnedFiles) {
        files.mapNotNull { runCatching { it.canonicalPath }.getOrNull() }
            .forEach { pinnedFiles[it] = (pinnedFiles[it] ?: 0) + 1 }
    }

    /** Releases files marked by [pin]. */
    fun unpin(files: Collection<File>) = synchronized(pinnedFiles) {
        files.mapNotNull { runCatching { it.canonicalPath }.getOrNull() }.forEach { path ->
            val left = (pinnedFiles[path] ?: 0) - 1
            if (left > 0) pinnedFiles[path] = left else pinnedFiles.remove(path)
        }
    }

    /**
     * Deletes earlier copies in the input cache folders, keeping the files in [keep] and any
     * file a render still has pinned. Call it once a new document has loaded, so the one on
     * screen never loses its file.
     */
    fun pruneInputCache(
        cacheDir: File,
        keep: Collection<File>,
        nowMs: Long = System.currentTimeMillis(),
        minAgeMs: Long = 60_000L,
    ): Int {
        val kept = keep.mapNotNull { runCatching { it.canonicalPath }.getOrNull() }.toSet() +
            synchronized(pinnedFiles) { pinnedFiles.keys.toSet() }
        var deleted = 0
        for (name in INPUT_CACHE_DIRS) {
            File(cacheDir, name).listFiles()?.forEach { file ->
                val path = runCatching { file.canonicalPath }.getOrNull()
                // Recent files may belong to a load that is still copying, so they wait for next time.
                val oldEnough = nowMs - file.lastModified() >= minAgeMs
                if (file.isFile && path !in kept && oldEnough && file.delete()) deleted++
            }
        }
        return deleted
    }

    fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? {
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun sanitizeStem(raw: String): String {
        val cleaned = raw.replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_')
        return cleaned.ifBlank { "document" }.take(40)
    }
}
