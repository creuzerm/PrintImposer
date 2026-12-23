package com.creuzerm.printimposer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.FileProvider
import com.creuzerm.printimposer.print.PdfPrintAdapter
import com.creuzerm.printimposer.security.IncomingFilePolicy
import com.creuzerm.printimposer.ui.MainViewModel
import com.creuzerm.printimposer.ui.PrintImposerApp
import java.io.File
import java.io.FileInputStream

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var pendingSaveFile: File? = null

    private val openPdfLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { viewModel.openUris(listOf(it)) }
    }

    private val openImagesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.openUris(uris)
        }
    }

    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri: Uri? ->
        val src = pendingSaveFile
        pendingSaveFile = null
        if (destUri != null && src != null && src.exists()) {
            runCatching {
                contentResolver.openOutputStream(destUri)?.use { out ->
                    FileInputStream(src).use { input -> input.copyTo(out) }
                }
            }.onSuccess {
                Toast.makeText(this, "Saved PDF successfully.", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(this, "Save failed: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        setContent {
            MaterialTheme {
                val state by viewModel.uiState.collectAsState()
                PrintImposerApp(
                    state = state,
                    viewModel = viewModel,
                    onPickPdf = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                    onPickImages = { openImagesLauncher.launch(arrayOf("image/*")) },
                    onPrintPdf = { file ->
                        PdfPrintAdapter.launchPrintJob(
                            context = this,
                            pdfFile = file,
                            jobName = file.nameWithoutExtension,
                            paperSize = state.activePaperSize,
                            firstSheet = state.plan?.sheets?.firstOrNull(),
                        )
                    },
                    onSavePdf = { file ->
                        pendingSaveFile = file
                        createDocumentLauncher.launch(file.name)
                    },
                    onSharePdf = { file -> shareGeneratedPdf(file) },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            ShareReceiverActivity.ACTION_OPEN_STAGED -> {
                val paths = intent.getStringArrayListExtra(ShareReceiverActivity.EXTRA_STAGED_PATHS).orEmpty()
                if (paths.isNotEmpty()) {
                    viewModel.openStagedFiles(paths)
                }
                intent.action = null
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data
                if (uri != null) {
                    if (IncomingFilePolicy.isAllowedExternalUri(this, uri)) {
                        viewModel.openUris(listOf(uri))
                    } else {
                        viewModel.reportRefusedFile()
                    }
                }
                intent.action = null
            }
        }
    }

    private fun shareGeneratedPdf(file: File) {
        val uri = FileProvider.getUriForFile(
            this,
            "$packageName.fileprovider",
            file,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(shareIntent, "Share Imposed PDF"))
    }
}
