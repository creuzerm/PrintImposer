package com.creuzerm.printimposer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.creuzerm.printimposer.imposition.GuideMark
import com.creuzerm.printimposer.imposition.GuideStyle
import com.creuzerm.printimposer.imposition.ImpositionPlan
import com.creuzerm.printimposer.imposition.OutputSheet

@Composable
fun SheetPreviewCard(
    plan: ImpositionPlan,
    sheetIndex: Int,
    previewPaneMode: PreviewPaneMode,
    renderedBitmap: android.graphics.Bitmap?,
    isOutputStale: Boolean,
    onSelectSheet: (Int) -> Unit,
    onChangePreviewPaneMode: (PreviewPaneMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheet = plan.sheets.getOrNull(sheetIndex) ?: return
    val aspect = (sheet.widthPt / sheet.heightPt).coerceIn(0.45f, 2.2f)

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plan.modeTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = plan.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = previewPaneMode == PreviewPaneMode.BLUEPRINT,
                        onClick = { onChangePreviewPaneMode(PreviewPaneMode.BLUEPRINT) },
                        label = { Text("Blueprint") },
                    )
                    FilterChip(
                        selected = previewPaneMode == PreviewPaneMode.RENDERED_PDF,
                        onClick = { onChangePreviewPaneMode(PreviewPaneMode.RENDERED_PDF) },
                        label = { Text("PDF") },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFE9EEF5), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shadowElevation = 3.dp,
                    color = Color.White,
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .aspectRatio(aspect),
                ) {
                    if (previewPaneMode == PreviewPaneMode.RENDERED_PDF && renderedBitmap != null && !isOutputStale) {
                        Image(
                            bitmap = renderedBitmap.asImageBitmap(),
                            contentDescription = sheet.label,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        SheetBlueprintCanvas(sheet = sheet, modifier = Modifier.fillMaxSize())
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = { onSelectSheet(sheetIndex - 1) },
                    enabled = sheetIndex > 0,
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous sheet")
                }

                Text(
                    text = sheet.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                )

                IconButton(
                    onClick = { onSelectSheet(sheetIndex + 1) },
                    enabled = sheetIndex < plan.sheets.lastIndex,
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next sheet")
                }
            }
        }
    }
}

@Composable
fun SheetBlueprintCanvas(
    sheet: OutputSheet,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val sx = size.width / sheet.widthPt
        val sy = size.height / sheet.heightPt

        fun toCanvasX(pdfX: Float): Float = pdfX * sx
        fun toCanvasY(pdfY: Float): Float = size.height - pdfY * sy

        // Draw slots & page placements
        for (placement in sheet.placements) {
            val slotLeft = toCanvasX(placement.slotRect.x)
            val slotTop = toCanvasY(placement.slotRect.top)
            val slotW = placement.slotRect.width * sx
            val slotH = placement.slotRect.height * sy

            // Slot outline
            drawRect(
                color = if (placement.isBlank) Color(0xFFF3F4F6) else Color(0xFFEFF6FF),
                topLeft = Offset(slotLeft, slotTop),
                size = Size(slotW, slotH),
            )

            // Draw scaled content footprint clipped to slot
            if (!placement.isBlank) {
                clipRect(
                    left = slotLeft,
                    top = slotTop,
                    right = slotLeft + slotW,
                    bottom = slotTop + slotH,
                ) {
                    val cLeft = toCanvasX(placement.contentRect.x)
                    val cTop = toCanvasY(placement.contentRect.top)
                    val cW = placement.contentRect.width * sx
                    val cH = placement.contentRect.height * sy
                    drawRect(
                        color = Color(0xFFDBEAFE),
                        topLeft = Offset(cLeft, cTop),
                        size = Size(cW, cH),
                    )
                    drawRect(
                        color = Color(0xFF60A5FA),
                        topLeft = Offset(cLeft, cTop),
                        size = Size(cW, cH),
                        style = Stroke(width = 1.5f),
                    )
                }
            }

            drawRect(
                color = Color(0xFF94A3B8),
                topLeft = Offset(slotLeft, slotTop),
                size = Size(slotW, slotH),
                style = Stroke(width = 1.2f),
            )

            // Centered page number + rotation arrow
            val textPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textAlign = android.graphics.Paint.Align.CENTER
                color = if (placement.isBlank) android.graphics.Color.GRAY else android.graphics.Color.rgb(30, 58, 95)
                textSize = (minOf(slotW, slotH) * 0.24f).coerceIn(14f, 44f)
                isFakeBoldText = !placement.isBlank
            }
            val label = if (placement.isBlank) {
                "BLANK"
            } else {
                val rotArrow = when (placement.rotationDegrees) {
                    180 -> " ↓180°"
                    90 -> " ↺90°"
                    270 -> " ↻270°"
                    else -> ""
                }
                "P${placement.sourcePageIndex + 1}$rotArrow"
            }
            val cx = slotLeft + slotW / 2f
            val cy = slotTop + slotH / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
            drawContext.canvas.nativeCanvas.drawText(label, cx, cy, textPaint)
        }

        // Draw guide lines & labels
        for (guide in sheet.guides) {
            when (guide) {
                is GuideMark.Line -> {
                    val color = when (guide.style) {
                        GuideStyle.CROP_MARK -> Color(0xFF334155)
                        GuideStyle.FOLD_LINE -> Color(0xFF2563EB)
                        GuideStyle.CUT_LINE -> Color(0xFF64748B)
                        GuideStyle.OVERLAP_GUIDE -> Color(0xFFEA580C)
                        GuideStyle.SLIT_CUT -> Color(0xFFDC2626)
                    }
                    val dash = when (guide.style) {
                        GuideStyle.CROP_MARK, GuideStyle.SLIT_CUT -> null
                        else -> PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    }
                    drawLine(
                        color = color,
                        start = Offset(toCanvasX(guide.x1), toCanvasY(guide.y1)),
                        end = Offset(toCanvasX(guide.x2), toCanvasY(guide.y2)),
                        strokeWidth = if (guide.style == GuideStyle.SLIT_CUT) 3.5f else 1.8f,
                        pathEffect = dash,
                    )
                }
                is GuideMark.Label -> {
                    val paint = android.graphics.Paint().apply {
                        isAntiAlias = true
                        color = android.graphics.Color.rgb(71, 85, 105)
                        textSize = (guide.fontSizePt * sy).coerceIn(11f, 22f)
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        guide.text,
                        toCanvasX(guide.x),
                        toCanvasY(guide.y),
                        paint,
                    )
                }
            }
        }
    }
}
