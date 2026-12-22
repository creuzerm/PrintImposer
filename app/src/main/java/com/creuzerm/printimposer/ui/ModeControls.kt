package com.creuzerm.printimposer.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.creuzerm.printimposer.imposition.BookletConfig
import com.creuzerm.printimposer.imposition.BookletImposer
import com.creuzerm.printimposer.imposition.BookletOutputStyle
import com.creuzerm.printimposer.imposition.BookletSubMode
import com.creuzerm.printimposer.imposition.DuplexFlip
import com.creuzerm.printimposer.imposition.ImpositionHelpCatalog
import com.creuzerm.printimposer.imposition.NUpConfig
import com.creuzerm.printimposer.imposition.NUpOrdering
import com.creuzerm.printimposer.imposition.NUpPreset
import com.creuzerm.printimposer.imposition.PaperOrientation
import com.creuzerm.printimposer.imposition.PaperSize
import com.creuzerm.printimposer.imposition.PosterConfig
import com.creuzerm.printimposer.imposition.PosterSizingMode
import com.creuzerm.printimposer.imposition.ReadingDirection
import com.creuzerm.printimposer.imposition.ScaleFitMode
import com.creuzerm.printimposer.imposition.SignatureOptionsResult
import com.creuzerm.printimposer.imposition.ZineConfig
import com.creuzerm.printimposer.imposition.ZineType
import kotlin.math.roundToInt

@Composable
fun PosterControls(
    config: PosterConfig,
    pageCount: Int,
    showInlineHints: Boolean,
    onUpdate: ((PosterConfig) -> PosterConfig) -> Unit,
) {
    var showAdvanced by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TopicHelpCallout(
            topicId = "poster_tiling",
            showInlineHint = showInlineHints,
        )

        if (pageCount > 1) {
            LabeledStepper(
                label = "Source Page to Tile",
                valueText = "Page ${config.targetPageIndex + 1} of $pageCount",
                onDecrement = {
                    onUpdate { it.copy(targetPageIndex = (it.targetPageIndex - 1).coerceAtLeast(0)) }
                },
                onIncrement = {
                    onUpdate { it.copy(targetPageIndex = (it.targetPageIndex + 1).coerceAtMost(pageCount - 1)) }
                },
            )
        }

        PaperSizeRow(
            selected = config.paperSize,
            onSelect = { size -> onUpdate { it.copy(paperSize = size) } },
        )

        OrientationRow(
            selected = config.orientation,
            onSelect = { ori -> onUpdate { it.copy(orientation = ori) } },
        )

        LabeledChipRow(
            label = "Poster Sizing Method",
            helpTopicId = "poster_sizing_mode",
            showInlineHint = showInlineHints,
        ) {
            PosterSizingMode.entries.forEach { mode ->
                FilterChip(
                    selected = config.sizingMode == mode,
                    onClick = { onUpdate { it.copy(sizingMode = mode) } },
                    label = { Text(mode.displayName) },
                )
            }
        }

        when (config.sizingMode) {
            PosterSizingMode.GRID -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LabeledStepper(
                        label = "Columns",
                        valueText = "${config.columns}",
                        onDecrement = { onUpdate { it.copy(columns = (it.columns - 1).coerceAtLeast(1)) } },
                        onIncrement = { onUpdate { it.copy(columns = (it.columns + 1).coerceAtMost(12)) } },
                        modifier = Modifier.weight(1f),
                    )
                    LabeledStepper(
                        label = "Rows",
                        valueText = "${config.rows}",
                        onDecrement = { onUpdate { it.copy(rows = (it.rows - 1).coerceAtLeast(1)) } },
                        onIncrement = { onUpdate { it.copy(rows = (it.rows + 1).coerceAtMost(12)) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            PosterSizingMode.SCALE_PERCENT -> {
                LabeledSlider(
                    label = "Poster Scale",
                    valueText = "${config.scalePercent}%",
                    value = config.scalePercent.toFloat(),
                    range = 100f..600f,
                    steps = 19,
                    onValueChange = { v ->
                        val snapped = ((v / 25f).roundToInt() * 25).coerceIn(100, 600)
                        onUpdate { it.copy(scalePercent = snapped) }
                    },
                )
            }
        }

        LabeledSlider(
            label = "Glue / Tape Overlap",
            valueText = "${config.overlapMm.roundToInt()} mm",
            value = config.overlapMm,
            range = 0f..25f,
            steps = 24,
            onValueChange = { v -> onUpdate { it.copy(overlapMm = v.roundToInt().toFloat()) } },
        )

        AdvancedOptionsCard(expanded = showAdvanced, onToggle = { showAdvanced = !showAdvanced }) {
            LabeledSlider(
                label = "Printer Margin",
                valueText = "${config.marginMm.roundToInt()} mm",
                value = config.marginMm,
                range = 0f..20f,
                steps = 19,
                onValueChange = { v -> onUpdate { it.copy(marginMm = v.roundToInt().toFloat()) } },
            )
            SwitchRow(
                label = "Show Crop & Overlap Marks",
                checked = config.showCutMarks,
                onCheckedChange = { c -> onUpdate { it.copy(showCutMarks = c) } },
            )
            SwitchRow(
                label = "Show Tile Grid Labels (R·C)",
                checked = config.showTileLabels,
                onCheckedChange = { c -> onUpdate { it.copy(showTileLabels = c) } },
            )
            SwitchRow(
                label = "Center Artwork on Grid",
                checked = config.centerArtwork,
                onCheckedChange = { c -> onUpdate { it.copy(centerArtwork = c) } },
            )
        }
    }
}

@Composable
fun BookletControls(
    config: BookletConfig,
    signatureOptions: SignatureOptionsResult,
    showInlineHints: Boolean,
    onUpdate: (recalcBest: Boolean, (BookletConfig) -> BookletConfig) -> Unit,
) {
    var showAdvanced by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TopicHelpCallout(
            topicId = "booklet_signatures",
            showInlineHint = showInlineHints,
        )

        LabeledChipRow(label = "Binding Mode") {
            BookletSubMode.entries.forEach { sub ->
                FilterChip(
                    selected = config.subMode == sub,
                    onClick = { onUpdate(false) { it.copy(subMode = sub) } },
                    label = { Text(sub.displayName) },
                )
            }
        }

        if (config.subMode == BookletSubMode.MULTI_SIGNATURE) {
            LabeledChipRow(label = "Pages per Signature (Sheets)") {
                val sizes = signatureOptions.options.ifEmpty {
                    BookletImposer.DEFAULT_SIGNATURE_SIZES.map { s ->
                        com.creuzerm.printimposer.imposition.SignatureOption(
                            sigSize = s,
                            numSheets = s / 4,
                            numSignatures = 1,
                            totalPages = s,
                            blanksAdded = 0,
                            label = "$s pp (${s / 4} sh)",
                        )
                    }
                }
                sizes.forEach { opt ->
                    val isBest = signatureOptions.bestSignatureSize == opt.sigSize
                    val shortText = if (signatureOptions.options.isNotEmpty()) {
                        "${opt.sigSize}pp • ${opt.numSignatures}sig (+${opt.blanksAdded}b)" + if (isBest) " ★" else ""
                    } else {
                        "${opt.sigSize}pp (${opt.numSheets}sh)"
                    }
                    FilterChip(
                        selected = config.signatureSize == opt.sigSize,
                        onClick = { onUpdate(false) { it.copy(signatureSize = opt.sigSize) } },
                        label = { Text(shortText) },
                    )
                }
            }
        }

        PaperSizeRow(
            selected = config.paperSize,
            onSelect = { size -> onUpdate(false) { it.copy(paperSize = size) } },
        )

        SwitchRow(
            label = "Insert Inside Cover Flyleaves (+2 blanks)",
            checked = config.addFlyleaves,
            onCheckedChange = { c -> onUpdate(true) { it.copy(addFlyleaves = c) } },
        )

        LabeledChipRow(
            label = "Output Format",
            helpTopicId = "booklet_output_style",
            showInlineHint = showInlineHints,
        ) {
            BookletOutputStyle.entries.forEach { style ->
                FilterChip(
                    selected = config.outputStyle == style,
                    onClick = { onUpdate(false) { it.copy(outputStyle = style) } },
                    label = { Text(style.displayName) },
                )
            }
        }

        AdvancedOptionsCard(expanded = showAdvanced, onToggle = { showAdvanced = !showAdvanced }) {
            TopicHelpCallout(
                topicId = "booklet_flyleaves_creep",
                showInlineHint = showInlineHints,
            )
            LabeledSlider(
                label = "Signature Creep Compensation",
                valueText = "%.1f mm".format(config.creepMm),
                value = config.creepMm,
                range = 0f..5f,
                steps = 9,
                onValueChange = { v ->
                    val halfMm = (v * 2f).roundToInt() / 2f
                    onUpdate(false) { it.copy(creepMm = halfMm) }
                },
            )
            LabeledChipRow(label = "Duplex Printer Flip Edge") {
                DuplexFlip.entries.forEach { flip ->
                    FilterChip(
                        selected = config.duplexFlip == flip,
                        onClick = { onUpdate(false) { it.copy(duplexFlip = flip) } },
                        label = { Text(flip.displayName) },
                    )
                }
            }
            LabeledChipRow(label = "Binding Reading Direction") {
                ReadingDirection.entries.forEach { dir ->
                    FilterChip(
                        selected = config.readingDirection == dir,
                        onClick = { onUpdate(false) { it.copy(readingDirection = dir) } },
                        label = { Text(dir.displayName) },
                    )
                }
            }
            LabeledSlider(
                label = "Outer Sheet Margin",
                valueText = "${config.marginMm.roundToInt()} mm",
                value = config.marginMm,
                range = 0f..20f,
                steps = 19,
                onValueChange = { v -> onUpdate(false) { it.copy(marginMm = v.roundToInt().toFloat()) } },
            )
            LabeledSlider(
                label = "Center Spine Gutter",
                valueText = "${config.gutterMm.roundToInt()} mm",
                value = config.gutterMm,
                range = 0f..20f,
                steps = 19,
                onValueChange = { v -> onUpdate(false) { it.copy(gutterMm = v.roundToInt().toFloat()) } },
            )
            SwitchRow(
                label = "Show Center Fold Tick Marks",
                checked = config.showFoldMarks,
                onCheckedChange = { c -> onUpdate(false) { it.copy(showFoldMarks = c) } },
            )
        }
    }
}

@Composable
fun NUpControls(
    config: NUpConfig,
    showInlineHints: Boolean,
    onUpdate: ((NUpConfig) -> NUpConfig) -> Unit,
) {
    var showAdvanced by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LabeledChipRow(label = "Pages per Sheet Layout") {
            NUpPreset.entries.forEach { preset ->
                FilterChip(
                    selected = config.preset == preset,
                    onClick = { onUpdate { it.copy(preset = preset) } },
                    label = { Text(preset.displayName) },
                )
            }
        }

        if (config.preset == NUpPreset.CUSTOM) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LabeledStepper(
                    label = "Columns",
                    valueText = "${config.customCols}",
                    onDecrement = { onUpdate { it.copy(customCols = (it.customCols - 1).coerceAtLeast(1)) } },
                    onIncrement = { onUpdate { it.copy(customCols = (it.customCols + 1).coerceAtMost(6)) } },
                    modifier = Modifier.weight(1f),
                )
                LabeledStepper(
                    label = "Rows",
                    valueText = "${config.customRows}",
                    onDecrement = { onUpdate { it.copy(customRows = (it.customRows - 1).coerceAtLeast(1)) } },
                    onIncrement = { onUpdate { it.copy(customRows = (it.customRows + 1).coerceAtMost(6)) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        LabeledChipRow(
            label = "Page Ordering",
            helpTopicId = "nup_ordering",
            showInlineHint = showInlineHints,
        ) {
            NUpOrdering.entries.forEach { ord ->
                FilterChip(
                    selected = config.ordering == ord,
                    onClick = { onUpdate { it.copy(ordering = ord) } },
                    label = { Text(ord.displayName) },
                )
            }
        }

        PaperSizeRow(
            selected = config.paperSize,
            onSelect = { size -> onUpdate { it.copy(paperSize = size) } },
        )

        OrientationRow(
            selected = config.orientation,
            onSelect = { ori -> onUpdate { it.copy(orientation = ori) } },
        )

        AdvancedOptionsCard(expanded = showAdvanced, onToggle = { showAdvanced = !showAdvanced }) {
            LabeledChipRow(label = "Cell Scaling") {
                ScaleFitMode.entries.forEach { fit ->
                    FilterChip(
                        selected = config.fitMode == fit,
                        onClick = { onUpdate { it.copy(fitMode = fit) } },
                        label = { Text(fit.displayName) },
                    )
                }
            }
            LabeledSlider(
                label = "Sheet Margin",
                valueText = "${config.marginMm.roundToInt()} mm",
                value = config.marginMm,
                range = 0f..20f,
                steps = 19,
                onValueChange = { v -> onUpdate { it.copy(marginMm = v.roundToInt().toFloat()) } },
            )
            LabeledSlider(
                label = "Cut Gutter Between Cells",
                valueText = "${config.gutterMm.roundToInt()} mm",
                value = config.gutterMm,
                range = 0f..16f,
                steps = 15,
                onValueChange = { v -> onUpdate { it.copy(gutterMm = v.roundToInt().toFloat()) } },
            )
            SwitchRow(
                label = "Draw Dashed Cut Lines",
                checked = config.showCutLines,
                onCheckedChange = { c -> onUpdate { it.copy(showCutLines = c) } },
            )
        }
    }
}

@Composable
fun ZineControls(
    config: ZineConfig,
    showInlineHints: Boolean,
    onUpdate: ((ZineConfig) -> ZineConfig) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TopicHelpCallout(
            topicId = "zine_mini_8pp",
            showInlineHint = showInlineHints,
        )

        LabeledChipRow(label = "Folded Zine / Card Format") {
            ZineType.entries.forEach { zType ->
                FilterChip(
                    selected = config.zineType == zType,
                    onClick = { onUpdate { it.copy(zineType = zType) } },
                    label = { Text(zType.displayName) },
                )
            }
        }

        Text(
            text = config.zineType.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        PaperSizeRow(
            selected = config.paperSize,
            onSelect = { size -> onUpdate { it.copy(paperSize = size) } },
        )

        LabeledSlider(
            label = "Outer Sheet Margin",
            valueText = "${config.marginMm.roundToInt()} mm",
            value = config.marginMm,
            range = 0f..15f,
            steps = 14,
            onValueChange = { v -> onUpdate { it.copy(marginMm = v.roundToInt().toFloat()) } },
        )

        SwitchRow(
            label = "Draw Fold Creases & Center Slit Mark",
            checked = config.showFoldAndCutMarks,
            onCheckedChange = { c -> onUpdate { it.copy(showFoldAndCutMarks = c) } },
        )
    }
}

@Composable
private fun PaperSizeRow(
    selected: PaperSize,
    onSelect: (PaperSize) -> Unit,
) {
    LabeledChipRow(label = "Output Paper Size") {
        PaperSize.entries.forEach { size ->
            FilterChip(
                selected = selected == size,
                onClick = { onSelect(size) },
                label = { Text(size.displayName) },
            )
        }
    }
}

@Composable
private fun OrientationRow(
    selected: PaperOrientation,
    onSelect: (PaperOrientation) -> Unit,
) {
    LabeledChipRow(label = "Sheet Orientation") {
        PaperOrientation.entries.forEach { ori ->
            FilterChip(
                selected = selected == ori,
                onClick = { onSelect(ori) },
                label = { Text(ori.displayName) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LabeledChipRow(
    label: String,
    helpTopicId: String? = null,
    showInlineHint: Boolean = false,
    content: @Composable () -> Unit,
) {
    var expandedHelp by remember { mutableStateOf(false) }
    val topic = helpTopicId?.let { ImpositionHelpCatalog.find(it) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            if (topic != null) {
                IconButton(
                    onClick = { expandedHelp = !expandedHelp },
                    modifier = Modifier.size(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                        contentDescription = "Help for $label",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        if (topic != null && showInlineHint && !expandedHelp) {
            Text(
                text = topic.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AnimatedVisibility(visible = expandedHelp && topic != null) {
            topic?.let {
                HelpDetailBox(
                    whenToUse = it.whenToUse,
                    example = it.example,
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun TopicHelpCallout(
    topicId: String,
    showInlineHint: Boolean,
) {
    val topic = ImpositionHelpCatalog.find(topicId) ?: return
    var expanded by remember { mutableStateOf(false) }
    if (!showInlineHint && !expanded) return

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        ),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = topic.summary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                        contentDescription = "More details about ${topic.title}",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                HelpDetailBox(whenToUse = topic.whenToUse, example = topic.example)
            }
        }
    }
}

@Composable
private fun HelpDetailBox(whenToUse: String, example: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = "When to use: $whenToUse",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Example: $example",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
        )
    }
}

@Composable
private fun LabeledStepper(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(valueText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            Row {
                TextButton(onClick = onDecrement) { Text("−") }
                TextButton(onClick = onIncrement) { Text("+") }
            }
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AdvancedOptionsCard(
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Advanced Options",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = onToggle) {
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (expanded) "Collapse advanced options" else "Expand advanced options",
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Spacer(Modifier.height(2.dp))
                    content()
                }
            }
        }
    }
}
