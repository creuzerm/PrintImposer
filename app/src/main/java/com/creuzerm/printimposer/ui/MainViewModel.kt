package com.creuzerm.printimposer.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.creuzerm.printimposer.imposition.BookletConfig
import com.creuzerm.printimposer.imposition.BookletImposer
import com.creuzerm.printimposer.imposition.ImpositionMode
import com.creuzerm.printimposer.imposition.ImpositionPlan
import com.creuzerm.printimposer.imposition.NUpConfig
import com.creuzerm.printimposer.imposition.NUpImposer
import com.creuzerm.printimposer.imposition.PaperSize
import com.creuzerm.printimposer.imposition.PosterConfig
import com.creuzerm.printimposer.imposition.PosterImposer
import com.creuzerm.printimposer.imposition.SignatureOptionsResult
import com.creuzerm.printimposer.imposition.ZineConfig
import com.creuzerm.printimposer.imposition.ZineImposer
import com.creuzerm.printimposer.pdf.PdfImpositionRenderer
import com.creuzerm.printimposer.pdf.PdfPreviewRenderer
import com.creuzerm.printimposer.pdf.SamplePdfGenerator
import com.creuzerm.printimposer.pdf.SourceDocument
import com.creuzerm.printimposer.pdf.SourceDocumentLoader
import com.creuzerm.printimposer.security.IncomingFilePolicy
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PreviewPaneMode {
    BLUEPRINT,
    RENDERED_PDF,
}

data class PrintImposerUiState(
    val sourceDocument: SourceDocument? = null,
    val activeMode: ImpositionMode = ImpositionMode.BOOKLET,
    val posterConfig: PosterConfig = PosterConfig(),
    val bookletConfig: BookletConfig = BookletConfig(),
    val signatureOptions: SignatureOptionsResult = SignatureOptionsResult(emptyList(), null),
    val nupConfig: NUpConfig = NUpConfig(),
    val zineConfig: ZineConfig = ZineConfig(),
    val plan: ImpositionPlan? = null,
    val previewSheetIndex: Int = 0,
    val previewPaneMode: PreviewPaneMode = PreviewPaneMode.BLUEPRINT,
    val generatedPdfFile: File? = null,
    val generatedPdfSizeBytes: Long = 0L,
    val isOutputStale: Boolean = false,
    val renderedPageBitmap: Bitmap? = null,
    val isBusy: Boolean = false,
    val busyMessage: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val showInlineHelpHints: Boolean = true,
) {
    val activePaperSize: PaperSize
        get() = when (activeMode) {
            ImpositionMode.POSTER -> posterConfig.paperSize
            ImpositionMode.BOOKLET -> bookletConfig.paperSize
            ImpositionMode.NUP -> nupConfig.paperSize
            ImpositionMode.ZINE -> zineConfig.paperSize
        }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("print_imposer_prefs", Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(
        PrintImposerUiState(
            showInlineHelpHints = prefs.getBoolean(KEY_INLINE_HELP_HINTS, true)
        )
    )
    val uiState: StateFlow<PrintImposerUiState> = _uiState.asStateFlow()

    fun setShowInlineHelpHints(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_INLINE_HELP_HINTS, enabled).apply()
        _uiState.update { it.copy(showInlineHelpHints = enabled) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun dismissStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun setActiveMode(mode: ImpositionMode) {
        _uiState.update { state ->
            val updated = state.copy(activeMode = mode, previewSheetIndex = 0)
            recomputePlan(updated, markStale = true)
        }
    }

    fun setPreviewPaneMode(mode: PreviewPaneMode) {
        _uiState.update { it.copy(previewPaneMode = mode) }
        if (mode == PreviewPaneMode.RENDERED_PDF) {
            val state = _uiState.value
            if (state.generatedPdfFile == null || state.isOutputStale) {
                generatePdfAndRenderPreview()
            } else {
                loadPreviewBitmap(state.generatedPdfFile, state.previewSheetIndex)
            }
        }
    }

    fun selectSheetIndex(index: Int) {
        val state = _uiState.value
        val count = state.plan?.sheets?.size ?: 0
        if (count == 0) return
        val clamped = index.coerceIn(0, count - 1)
        _uiState.update { it.copy(previewSheetIndex = clamped) }
        if (state.previewPaneMode == PreviewPaneMode.RENDERED_PDF && state.generatedPdfFile != null && !state.isOutputStale) {
            loadPreviewBitmap(state.generatedPdfFile, clamped)
        }
    }

    fun updatePosterConfig(transform: (PosterConfig) -> PosterConfig) {
        _uiState.update { state ->
            val next = state.copy(posterConfig = transform(state.posterConfig))
            recomputePlan(next, markStale = true)
        }
    }

    fun updateBookletConfig(
        recalculateOptimalSig: Boolean = false,
        transform: (BookletConfig) -> BookletConfig,
    ) {
        _uiState.update { state ->
            var nextConfig = transform(state.bookletConfig)
            val pageCount = state.sourceDocument?.pages?.size ?: 0
            val sigOptions = BookletImposer.calculateSignatureOptions(pageCount, nextConfig.addFlyleaves)
            if (recalculateOptimalSig && sigOptions.bestSignatureSize != null) {
                nextConfig = nextConfig.copy(signatureSize = sigOptions.bestSignatureSize)
            }
            val next = state.copy(
                bookletConfig = nextConfig,
                signatureOptions = sigOptions,
            )
            recomputePlan(next, markStale = true)
        }
    }

    fun updateNUpConfig(transform: (NUpConfig) -> NUpConfig) {
        _uiState.update { state ->
            val next = state.copy(nupConfig = transform(state.nupConfig))
            recomputePlan(next, markStale = true)
        }
    }

    fun updateZineConfig(transform: (ZineConfig) -> ZineConfig) {
        _uiState.update { state ->
            val next = state.copy(zineConfig = transform(state.zineConfig))
            recomputePlan(next, markStale = true)
        }
    }

    fun openUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Opening document…", errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching { SourceDocumentLoader.loadFromUris(getApplication(), uris) }
            }
            result.onSuccess { doc ->
                applyLoadedDocument(doc)
                // loadFromUris left its copies pinned; the document on screen now keeps them.
                SourceDocumentLoader.unpin(SourceDocumentLoader.filesOf(doc))
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = null,
                        errorMessage = err.message ?: "Failed to load selected file(s).",
                    )
                }
            }
        }
    }

    fun openStagedFiles(paths: List<String>) {
        // MainActivity is exported, so these paths may come from any app. Only files that
        // ShareReceiverActivity staged in the share cache folder are opened.
        val files = IncomingFilePolicy.filterStagedPaths(getApplication<Application>().cacheDir, paths)
        if (files.isEmpty()) {
            if (paths.isNotEmpty()) reportRefusedFile()
            return
        }
        // Pinned until the document is on screen, so another load finishing first can't prune them.
        SourceDocumentLoader.pin(files)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Loading shared document…", errorMessage = null) }
            val result = try {
                withContext(Dispatchers.IO) {
                    runCatching {
                        SourceDocumentLoader.init(getApplication())
                        SourceDocumentLoader.loadFromStagedFiles(files)
                    }
                }
            } catch (e: Throwable) {
                SourceDocumentLoader.unpin(files)
                throw e
            }
            result.onSuccess { doc ->
                applyLoadedDocument(doc)
            }
            SourceDocumentLoader.unpin(files)
            result.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = null,
                        errorMessage = err.message ?: "Failed to load shared file(s).",
                    )
                }
            }
        }
    }

    /** Another app handed over a file Print Imposer must not open. */
    fun reportRefusedFile() {
        _uiState.update {
            it.copy(
                isBusy = false,
                busyMessage = null,
                errorMessage = "That file could not be opened. Share it from your Files or Photos app instead.",
            )
        }
    }

    fun loadSampleBooklet(pageCount: Int = 16) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Creating $pageCount-page sample…", errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching { SamplePdfGenerator.generateNumberedSample(getApplication(), pageCount) }
            }
            result.onSuccess { doc ->
                val targetMode = if (pageCount == 8) ImpositionMode.ZINE else ImpositionMode.BOOKLET
                applyLoadedDocument(doc, suggestedMode = targetMode)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBusy = false, busyMessage = null, errorMessage = err.message ?: "Failed to create sample.")
                }
            }
        }
    }

    fun loadSamplePoster() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Creating sample poster…", errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching { SamplePdfGenerator.generatePosterSample(getApplication()) }
            }
            result.onSuccess { doc ->
                applyLoadedDocument(doc, suggestedMode = ImpositionMode.POSTER)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBusy = false, busyMessage = null, errorMessage = err.message ?: "Failed to create sample.")
                }
            }
        }
    }

    fun generatePdfAndRenderPreview(onGenerated: ((File) -> Unit)? = null) {
        val state = _uiState.value
        val source = state.sourceDocument ?: return
        val plan = state.plan ?: return
        // Pin the source files now, before any other document can load and prune them.
        val sourceFiles = SourceDocumentLoader.filesOf(source)
        SourceDocumentLoader.pin(sourceFiles)
        viewModelScope.launch {
            _uiState.update {
                it.copy(isBusy = true, busyMessage = "Generating print-ready PDF…", errorMessage = null)
            }
            val result = try {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val outFile = PdfImpositionRenderer.render(getApplication(), source, plan)
                        val previewBmp = PdfPreviewRenderer.renderPage(
                            outFile,
                            state.previewSheetIndex.coerceIn(0, (plan.sheets.size - 1).coerceAtLeast(0)),
                        )
                        outFile to previewBmp
                    }
                }
            } finally {
                SourceDocumentLoader.unpin(sourceFiles)
            }
            result.onSuccess { (file, bmp) ->
                _uiState.update { current ->
                    current.copy(
                        isBusy = false,
                        busyMessage = null,
                        generatedPdfFile = file,
                        generatedPdfSizeBytes = file.length(),
                        isOutputStale = false,
                        renderedPageBitmap = bmp,
                        statusMessage = "Generated ${file.name} (${formatBytes(file.length())})",
                    )
                }
                onGenerated?.invoke(file)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = null,
                        errorMessage = err.message ?: "PDF generation failed.",
                    )
                }
            }
        }
    }

    private fun loadPreviewBitmap(pdfFile: File, pageIndex: Int) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching { PdfPreviewRenderer.renderPage(pdfFile, pageIndex) }.getOrNull()
            }
            _uiState.update { it.copy(renderedPageBitmap = bmp) }
        }
    }

    private fun applyLoadedDocument(doc: SourceDocument, suggestedMode: ImpositionMode? = null) {
        _uiState.update { state ->
            val mode = suggestedMode ?: when {
                doc.pages.size == 1 -> ImpositionMode.POSTER
                state.activeMode == ImpositionMode.POSTER && doc.pages.size > 1 -> ImpositionMode.BOOKLET
                else -> state.activeMode
            }
            val sigOptions = BookletImposer.calculateSignatureOptions(
                originalPageCount = doc.pages.size,
                isFlyleafEnabled = state.bookletConfig.addFlyleaves,
            )
            val updatedBooklet = if (sigOptions.bestSignatureSize != null) {
                state.bookletConfig.copy(signatureSize = sigOptions.bestSignatureSize)
            } else {
                state.bookletConfig
            }
            val updatedPoster = state.posterConfig.copy(targetPageIndex = 0)
            val next = state.copy(
                sourceDocument = doc,
                activeMode = mode,
                bookletConfig = updatedBooklet,
                posterConfig = updatedPoster,
                signatureOptions = sigOptions,
                previewSheetIndex = 0,
                generatedPdfFile = null,
                generatedPdfSizeBytes = 0L,
                renderedPageBitmap = null,
                isOutputStale = false,
                isBusy = false,
                busyMessage = null,
                statusMessage = "Loaded ${doc.displayName} (${doc.pages.size} page${if (doc.pages.size == 1) "" else "s"})",
            )
            recomputePlan(next, markStale = false)
        }
        // Copies of earlier documents are no longer needed once this one is on screen.
        val cacheDir = getApplication<Application>().cacheDir
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { SourceDocumentLoader.pruneInputCache(cacheDir, SourceDocumentLoader.filesOf(doc)) }
        }
    }

    private fun recomputePlan(state: PrintImposerUiState, markStale: Boolean): PrintImposerUiState {
        val doc = state.sourceDocument ?: return state.copy(plan = null)
        val plan = when (state.activeMode) {
            ImpositionMode.POSTER -> PosterImposer.plan(doc.pages, state.posterConfig, doc.fileStem)
            ImpositionMode.BOOKLET -> BookletImposer.plan(doc.pages, state.bookletConfig, doc.fileStem)
            ImpositionMode.NUP -> NUpImposer.plan(doc.pages, state.nupConfig, doc.fileStem)
            ImpositionMode.ZINE -> ZineImposer.plan(doc.pages, state.zineConfig, doc.fileStem)
        }
        val clampedIdx = state.previewSheetIndex.coerceIn(0, (plan.sheets.size - 1).coerceAtLeast(0))
        return state.copy(
            plan = plan,
            previewSheetIndex = clampedIdx,
            isOutputStale = markStale && state.generatedPdfFile != null,
        )
    }

    private fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            else -> "%.1f MB".format(bytes / (1024f * 1024f))
        }
    }

    companion object {
        private const val KEY_INLINE_HELP_HINTS = "show_inline_help_hints"
    }
}
