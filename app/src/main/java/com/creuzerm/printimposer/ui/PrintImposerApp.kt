package com.creuzerm.printimposer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.ViewQuilt
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.creuzerm.printimposer.imposition.ImpositionMode
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrintImposerApp(
    state: PrintImposerUiState,
    viewModel: MainViewModel,
    onPickPdf: () -> Unit,
    onPickImages: () -> Unit,
    onPrintPdf: (File) -> Unit,
    onSavePdf: (File) -> Unit,
    onSharePdf: (File) -> Unit,
) {
    var showHelpSheet by remember { mutableStateOf(false) }
    var showSampleMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Print Imposer", fontWeight = FontWeight.Bold)
                        state.sourceDocument?.let { doc ->
                            Text(
                                text = "${doc.displayName} (${doc.pages.size} pp)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showSampleMenu = true }) {
                            Icon(Icons.Outlined.Science, contentDescription = "Sample Documents")
                        }
                        DropdownMenu(
                            expanded = showSampleMenu,
                            onDismissRequest = { showSampleMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Sample 16-Page Booklet") },
                                onClick = {
                                    showSampleMenu = false
                                    viewModel.loadSampleBooklet(16)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Sample 8-Page Mini-Zine") },
                                onClick = {
                                    showSampleMenu = false
                                    viewModel.loadSampleBooklet(8)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Sample Poster Graphic") },
                                onClick = {
                                    showSampleMenu = false
                                    viewModel.loadSamplePoster()
                                },
                            )
                        }
                    }
                    IconButton(onClick = onPickPdf) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Open PDF")
                    }
                    IconButton(onClick = onPickImages) {
                        Icon(Icons.Outlined.Image, contentDescription = "Open Images")
                    }
                    IconButton(onClick = { showHelpSheet = true }) {
                        Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = "Help & Navigation")
                    }
                },
            )
        },
        bottomBar = {
            Column {
                if (state.sourceDocument != null && state.plan != null) {
                    BottomActionBar(
                        state = state,
                        onGenerate = { viewModel.generatePdfAndRenderPreview() },
                        onPrint = {
                            val file = state.generatedPdfFile
                            if (file != null && !state.isOutputStale) {
                                onPrintPdf(file)
                            } else {
                                viewModel.generatePdfAndRenderPreview { generated -> onPrintPdf(generated) }
                            }
                        },
                        onSave = {
                            val file = state.generatedPdfFile
                            if (file != null && !state.isOutputStale) {
                                onSavePdf(file)
                            } else {
                                viewModel.generatePdfAndRenderPreview { generated -> onSavePdf(generated) }
                            }
                        },
                        onShare = {
                            val file = state.generatedPdfFile
                            if (file != null && !state.isOutputStale) {
                                onSharePdf(file)
                            } else {
                                viewModel.generatePdfAndRenderPreview { generated -> onSharePdf(generated) }
                            }
                        },
                    )
                }

                NavigationBar {
                    ImpositionMode.entries.forEach { mode ->
                        val icon = when (mode) {
                            ImpositionMode.POSTER -> Icons.AutoMirrored.Outlined.ViewQuilt
                            ImpositionMode.BOOKLET -> Icons.AutoMirrored.Outlined.MenuBook
                            ImpositionMode.NUP -> Icons.Outlined.GridView
                            ImpositionMode.ZINE -> Icons.Outlined.AutoStories
                        }
                        NavigationBarItem(
                            selected = state.activeMode == mode,
                            onClick = { viewModel.setActiveMode(mode) },
                            icon = { Icon(icon, contentDescription = mode.displayName) },
                            label = { Text(mode.displayName) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                state.busyMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            state.errorMessage?.let { err ->
                BannerMessage(
                    message = err,
                    isError = true,
                    onDismiss = viewModel::dismissError,
                )
            }

            state.statusMessage?.let { msg ->
                BannerMessage(
                    message = msg,
                    isError = false,
                    onDismiss = viewModel::dismissStatus,
                )
            }

            if (state.sourceDocument == null) {
                EmptyDocumentOnboarding(
                    onPickPdf = onPickPdf,
                    onPickImages = onPickImages,
                    onLoadBookletSample = { viewModel.loadSampleBooklet(16) },
                    onLoadPosterSample = { viewModel.loadSamplePoster() },
                )
            } else {
                state.plan?.let { plan ->
                    SheetPreviewCard(
                        plan = plan,
                        sheetIndex = state.previewSheetIndex,
                        previewPaneMode = state.previewPaneMode,
                        renderedBitmap = state.renderedPageBitmap,
                        isOutputStale = state.isOutputStale,
                        onSelectSheet = viewModel::selectSheetIndex,
                        onChangePreviewPaneMode = viewModel::setPreviewPaneMode,
                    )
                }

                when (state.activeMode) {
                    ImpositionMode.POSTER -> PosterControls(
                        config = state.posterConfig,
                        pageCount = state.sourceDocument.pages.size,
                        showInlineHints = state.showInlineHelpHints,
                        onUpdate = viewModel::updatePosterConfig,
                    )
                    ImpositionMode.BOOKLET -> BookletControls(
                        config = state.bookletConfig,
                        signatureOptions = state.signatureOptions,
                        showInlineHints = state.showInlineHelpHints,
                        onUpdate = viewModel::updateBookletConfig,
                    )
                    ImpositionMode.NUP -> NUpControls(
                        config = state.nupConfig,
                        showInlineHints = state.showInlineHelpHints,
                        onUpdate = viewModel::updateNUpConfig,
                    )
                    ImpositionMode.ZINE -> ZineControls(
                        config = state.zineConfig,
                        showInlineHints = state.showInlineHelpHints,
                        onUpdate = viewModel::updateZineConfig,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    if (showHelpSheet) {
        HelpNavigationSheet(
            showInlineHelpHints = state.showInlineHelpHints,
            onToggleInlineHelpHints = viewModel::setShowInlineHelpHints,
            onJumpToMode = viewModel::setActiveMode,
            onDismiss = { showHelpSheet = false },
        )
    }
}

@Composable
private fun BottomActionBar(
    state: PrintImposerUiState,
    onGenerate: () -> Unit,
    onPrint: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
) {
    Surface(
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onGenerate,
                enabled = !state.isBusy,
                modifier = Modifier.weight(1.4f),
            ) {
                Text(
                    if (state.generatedPdfFile == null || state.isOutputStale) "Generate PDF" else "Regenerate",
                    maxLines = 1,
                )
            }
            FilledTonalButton(
                onClick = onPrint,
                enabled = !state.isBusy,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Outlined.Print, contentDescription = "Print", modifier = Modifier.size(18.dp))
            }
            OutlinedButton(
                onClick = onSave,
                enabled = !state.isBusy,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Outlined.Save, contentDescription = "Save PDF", modifier = Modifier.size(18.dp))
            }
            OutlinedButton(
                onClick = onShare,
                enabled = !state.isBusy,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Outlined.Share, contentDescription = "Share PDF", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun EmptyDocumentOnboarding(
    onPickPdf: () -> Unit,
    onPickImages: () -> Unit,
    onLoadBookletSample: () -> Unit,
    onLoadPosterSample: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = "Open a PDF or Images to Impose",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Tile posters across multiple sheets, build single or multi-signature booklets with flyleaves & creep compensation, create half-page / cut-and-stack N-up sheets, or fold 8-page mini-zines.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(onClick = onPickPdf, modifier = Modifier.weight(1f)) {
                    Text("Open PDF")
                }
                FilledTonalButton(onClick = onPickImages, modifier = Modifier.weight(1f)) {
                    Text("Open Images")
                }
            }

            Text(
                text = "Or try an instant test document:",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onLoadBookletSample, modifier = Modifier.weight(1f)) {
                    Text("16-Page Sample")
                }
                OutlinedButton(onClick = onLoadPosterSample, modifier = Modifier.weight(1f)) {
                    Text("Poster Sample")
                }
            }
        }
    }
}

@Composable
private fun BannerMessage(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isError) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
            }
        }
    }
}
