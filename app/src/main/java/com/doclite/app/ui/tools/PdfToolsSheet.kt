package com.doclite.app.ui.tools

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.BrandingWatermark
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Merge
import androidx.compose.material.icons.filled.Output
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.doclite.app.tools.WatermarkConfig
import com.doclite.app.tools.pdf.ImageExportFormat
import com.doclite.app.tools.pdf.PdfToolsEngine
import com.doclite.app.ui.components.ExpressiveBlueprintGrid
import com.doclite.app.ui.components.ExpressiveHeroTile
import com.doclite.app.ui.theme.ThemeManager

private enum class PdfToolSubMode {
    MENU,
    COMPRESS,
    SPLIT,
    EXTRACT,
    PDF_TO_IMAGE,
    WATERMARK
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PdfToolsSheetDialog(
    pdfTitle: String,
    pageCount: Int,
    isDocxMode: Boolean = false,
    onOpenOrganiser: () -> Unit,
    onOpenFillAndSign: () -> Unit,
    onStartCompress: (targetKb: Long) -> Unit,
    onStartMerge: () -> Unit,
    onStartSplit: (everyNPages: Int) -> Unit,
    onStartExtract: (indices: List<Int>) -> Unit,
    onStartPdfToImage: (indices: List<Int>, format: ImageExportFormat) -> Unit,
    onStartWatermark: (WatermarkConfig) -> Unit = {},
    onStartExtractText: () -> Unit = {},
    onStartExtractImages: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = ThemeManager.isDarkMode.value
    val primaryText = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val secondaryText = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)

    var subMode by remember { mutableStateOf(PdfToolSubMode.MENU) }
    var selectedTargetKb by remember { mutableStateOf(200L) }
    var customSizeText by remember { mutableStateOf("") }
    var splitEveryPagesText by remember { mutableStateOf("2") }
    var rangeInput by remember { mutableStateOf("1-$pageCount") }
    var imageFormat by remember { mutableStateOf(ImageExportFormat.JPG) }
    var watermarkText by remember { mutableStateOf("CONFIDENTIAL") }
    var watermarkDiagonal by remember { mutableStateOf(true) }
    var watermarkOpacity by remember { mutableStateOf(0.24f) }
    var watermarkColorArgb by remember { mutableStateOf(0xFF1E293B.toInt()) }

    val heroGradient = if (isDark) {
        listOf(Color(0xFF17133B), Color(0xFF1E2952), Color(0xFF0D2F2C))
    } else {
        listOf(Color(0xFFDCE6FF), Color(0xFFCDE2FF), Color(0xFFD1FAE5))
    }
    val heroInk = if (isDark) Color(0xFFDCE6FF) else Color(0xFF132663)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = if (isDark) Color(0xFF101424) else Color(0xFFFDFEFF),
            border = BorderStroke(1.dp, if (isDark) Color.White.copy(alpha = 0.09f) else Color(0xFFE2E8F0)),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .heightIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                CompositionLocalProvider(LocalContentColor provides primaryText) {
                    // M3 Expressive Header Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                            .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                            .background(Brush.linearGradient(heroGradient))
                    ) {
                        ExpressiveBlueprintGrid(lineColor = heroInk.copy(alpha = 0.08f))

                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 14.dp)
                                .width(120.dp)
                                .height(112.dp)
                        ) {
                            ExpressiveHeroTile(
                                modifier = Modifier.align(Alignment.TopStart).offset(x = 4.dp, y = 8.dp),
                                size = 44.dp,
                                bgColor = if (isDocxMode) Color(0xFF2563EB) else Color(0xFF6366F1),
                                shape = CircleShape,
                                icon = if (isDocxMode) Icons.Default.Draw else Icons.Default.DashboardCustomize,
                                iconTint = Color.White,
                                rotation = -8f,
                                useScallopBadge = true
                            )
                            ExpressiveHeroTile(
                                modifier = Modifier.align(Alignment.TopEnd).offset(x = (-4).dp, y = 14.dp),
                                size = 40.dp,
                                bgColor = Color(0xFF10B981),
                                shape = RoundedCornerShape(13.dp),
                                icon = if (isDocxMode) Icons.Default.CheckCircle else Icons.Default.Compress,
                                iconTint = Color.White,
                                rotation = 9f,
                                useScallopBadge = false
                            )
                            ExpressiveHeroTile(
                                modifier = Modifier.align(Alignment.BottomCenter).offset(y = (-6).dp),
                                size = 42.dp,
                                bgColor = Color(0xFFF59E0B),
                                shape = CircleShape,
                                icon = Icons.Default.ContentCut,
                                iconTint = Color.White,
                                rotation = -5f,
                                useScallopBadge = true
                            )
                        }

                        Column(
                            modifier = Modifier
                                .padding(start = 20.dp, top = 16.dp, bottom = 16.dp, end = 136.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(shape = CircleShape, color = heroInk.copy(alpha = 0.14f)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = heroInk, modifier = Modifier.size(12.dp))
                                    Text("TOOLKIT • BETA", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = heroInk)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = when (subMode) {
                                    PdfToolSubMode.MENU -> if (isDocxMode) "Docx Tools" else "PDF Tools"
                                    PdfToolSubMode.COMPRESS -> "Compress PDF"
                                    PdfToolSubMode.SPLIT -> "Split PDF"
                                    PdfToolSubMode.EXTRACT -> "Extract Pages"
                                    PdfToolSubMode.PDF_TO_IMAGE -> "PDF to Image"
                                    PdfToolSubMode.WATERMARK -> "Watermark PDF"
                                },
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = heroInk
                            )
                            Text(
                                text = if (isDocxMode) "$pdfTitle • Word Document" else "$pdfTitle • $pageCount pages",
                                fontSize = 11.5.sp,
                                color = heroInk.copy(alpha = 0.78f),
                                maxLines = 1
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (subMode) {
                            PdfToolSubMode.MENU -> {
                                if (isDocxMode) {
                                    // Featured Bento Hero Tile for DOCX Fill & Sign
                                    BentoFeaturedCard(
                                        icon = Icons.Default.Draw,
                                        accent = Color(0xFF2563EB),
                                        badgeLabel = "DOCX + PDF",
                                        title = "Fill & Sign",
                                        subtitle = "Add text, dates, handwritten or imported signatures, ✓ & ✕, then export PDF",
                                        isDark = isDark,
                                        onClick = {
                                            onDismiss()
                                            onOpenFillAndSign()
                                        }
                                    )

                                    // Wave 3 Bento 2-Column Row for DOCX: Extract Text & Extract Images
                                    Row(
                                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        BentoSquareCard(
                                            icon = Icons.Default.TextFields,
                                            tint = Color(0xFF14B8A6),
                                            shape = CircleShape,
                                            scallop = true,
                                            title = "Extract Text",
                                            subtitle = "Export readable .txt",
                                            isDark = isDark,
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                            onClick = {
                                                onDismiss()
                                                onStartExtractText()
                                            }
                                        )
                                        BentoSquareCard(
                                            icon = Icons.Default.PhotoLibrary,
                                            tint = Color(0xFFF97316),
                                            shape = RoundedCornerShape(14.dp),
                                            scallop = false,
                                            title = "Extract Images",
                                            subtitle = "Save embedded media",
                                            isDark = isDark,
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                            onClick = {
                                                onDismiss()
                                                onStartExtractImages()
                                            }
                                        )
                                    }
                                } else {
                                    // 1. Featured Bento Hero Tile: Smart PDF Organiser
                                    BentoFeaturedCard(
                                        icon = Icons.Default.DashboardCustomize,
                                        accent = Color(0xFF6366F1),
                                        badgeLabel = "VISUAL STUDIO",
                                        title = "Smart PDF Organiser",
                                        subtitle = "Rearrange, rotate, duplicate, delete, insert pages & undo/redo",
                                        isDark = isDark,
                                        onClick = {
                                            onDismiss()
                                            onOpenOrganiser()
                                        }
                                    )

                                    // 2. Bento 2-Column Row: Fill & Sign (1.1f) + Compress (1f)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        BentoSquareCard(
                                            icon = Icons.Default.Draw,
                                            tint = Color(0xFF2563EB),
                                            shape = CircleShape,
                                            scallop = true,
                                            title = "Fill & Sign",
                                            subtitle = "Text, dates, sign, ✓ & ✕",
                                            isDark = isDark,
                                            modifier = Modifier.weight(1.08f).fillMaxHeight(),
                                            onClick = {
                                                onDismiss()
                                                onOpenFillAndSign()
                                            }
                                        )
                                        BentoSquareCard(
                                            icon = Icons.Default.Compress,
                                            tint = Color(0xFF10B981),
                                            shape = RoundedCornerShape(14.dp),
                                            scallop = false,
                                            title = "Compress",
                                            subtitle = "50 KB–1 MB presets",
                                            isDark = isDark,
                                            modifier = Modifier.weight(0.92f).fillMaxHeight(),
                                            onClick = { subMode = PdfToolSubMode.COMPRESS }
                                        )
                                    }

                                    // 3. Bento 2-Column Row: Merge (0.95f) + Split (1.05f)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        BentoSquareCard(
                                            icon = Icons.Default.Merge,
                                            tint = Color(0xFF3B82F6),
                                            shape = RoundedCornerShape(14.dp),
                                            scallop = false,
                                            title = "Merge PDFs",
                                            subtitle = "Combine multiple files",
                                            isDark = isDark,
                                            modifier = Modifier.weight(0.95f).fillMaxHeight(),
                                            onClick = {
                                                onDismiss()
                                                onStartMerge()
                                            }
                                        )
                                        BentoSquareCard(
                                            icon = Icons.Default.ContentCut,
                                            tint = Color(0xFFF59E0B),
                                            shape = CircleShape,
                                            scallop = true,
                                            title = "Split PDF",
                                            subtitle = "Divide by page count",
                                            isDark = isDark,
                                            modifier = Modifier.weight(1.05f).fillMaxHeight(),
                                            onClick = { subMode = PdfToolSubMode.SPLIT }
                                        )
                                    }

                                    // 4. Bento 2-Column Row: Extract (1.05f) + PDF to Image (0.95f)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        BentoSquareCard(
                                            icon = Icons.Default.Output,
                                            tint = Color(0xFF8B5CF6),
                                            shape = CircleShape,
                                            scallop = true,
                                            title = "Extract",
                                            subtitle = "Save selected pages",
                                            isDark = isDark,
                                            modifier = Modifier.weight(1.05f).fillMaxHeight(),
                                            onClick = { subMode = PdfToolSubMode.EXTRACT }
                                        )
                                        BentoSquareCard(
                                            icon = Icons.Default.Image,
                                            tint = Color(0xFFEF4444),
                                            shape = RoundedCornerShape(14.dp),
                                            scallop = false,
                                            title = "PDF to Image",
                                            subtitle = "Export JPG or PNG",
                                            isDark = isDark,
                                            modifier = Modifier.weight(0.95f).fillMaxHeight(),
                                            onClick = { subMode = PdfToolSubMode.PDF_TO_IMAGE }
                                        )
                                    }

                                    // 5. Wave 3 Bento 2-Column Row: Watermark & Extract Text (same BentoSquareCard style)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        BentoSquareCard(
                                            icon = Icons.AutoMirrored.Filled.BrandingWatermark,
                                            tint = Color(0xFFEC4899),
                                            shape = RoundedCornerShape(14.dp),
                                            scallop = false,
                                            title = "Watermark",
                                            subtitle = "Custom text stamp",
                                            isDark = isDark,
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                            onClick = { subMode = PdfToolSubMode.WATERMARK }
                                        )
                                        BentoSquareCard(
                                            icon = Icons.Default.TextFields,
                                            tint = Color(0xFF14B8A6),
                                            shape = CircleShape,
                                            scallop = true,
                                            title = "Extract Text",
                                            subtitle = "Select, copy or .txt",
                                            isDark = isDark,
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                            onClick = {
                                                onDismiss()
                                                onStartExtractText()
                                            }
                                        )
                                    }

                                    // 6. Wave 3 Bento Row: Extract Images (same BentoSquareCard style)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        BentoSquareCard(
                                            icon = Icons.Default.PhotoLibrary,
                                            tint = Color(0xFFF97316),
                                            shape = RoundedCornerShape(14.dp),
                                            scallop = false,
                                            title = "Extract Images",
                                            subtitle = "Save embedded JPGs",
                                            isDark = isDark,
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                            onClick = {
                                                onDismiss()
                                                onStartExtractImages()
                                            }
                                        )
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = onDismiss) { Text("Close") }
                                }
                            }

                            PdfToolSubMode.COMPRESS -> {
                                Text("Target Size Preset", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                val presets = listOf(
                                    50L to "50 KB",
                                    100L to "100 KB",
                                    200L to "200 KB",
                                    500L to "500 KB",
                                    1024L to "1 MB"
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    presets.forEach { (kb, label) ->
                                        FilterChip(
                                            selected = customSizeText.isBlank() && selectedTargetKb == kb,
                                            onClick = {
                                                customSizeText = ""
                                                selectedTargetKb = kb
                                            },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = customSizeText,
                                    onValueChange = { customSizeText = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Custom size (KB, optional)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = { subMode = PdfToolSubMode.MENU }, modifier = Modifier.weight(1f)) {
                                        Text("Back")
                                    }
                                    Button(
                                        onClick = {
                                            val targetKb = customSizeText.toLongOrNull()?.takeIf { it > 0 } ?: selectedTargetKb
                                            onDismiss()
                                            onStartCompress(targetKb)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Compress", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            PdfToolSubMode.SPLIT -> {
                                OutlinedTextField(
                                    value = splitEveryPagesText,
                                    onValueChange = { splitEveryPagesText = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Pages per split file (1–$pageCount)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = { subMode = PdfToolSubMode.MENU }, modifier = Modifier.weight(1f)) {
                                        Text("Back")
                                    }
                                    Button(
                                        onClick = {
                                            val chunk = splitEveryPagesText.toIntOrNull()?.coerceIn(1, pageCount.coerceAtLeast(1)) ?: 1
                                            onDismiss()
                                            onStartSplit(chunk)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Pick Folder & Split", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            PdfToolSubMode.EXTRACT -> {
                                OutlinedTextField(
                                    value = rangeInput,
                                    onValueChange = { rangeInput = it },
                                    label = { Text("Pages to extract (e.g. 1, 3-5)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = { subMode = PdfToolSubMode.MENU }, modifier = Modifier.weight(1f)) {
                                        Text("Back")
                                    }
                                    Button(
                                        onClick = {
                                            val indices = PdfToolsEngine.parsePageRanges(rangeInput, pageCount)
                                            if (indices.isEmpty()) {
                                                Toast.makeText(context, "Enter valid pages (e.g. 1, 3-5)", Toast.LENGTH_SHORT).show()
                                                return@Button
                                            }
                                            onDismiss()
                                            onStartExtract(indices)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Extract PDF", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            PdfToolSubMode.PDF_TO_IMAGE -> {
                                OutlinedTextField(
                                    value = rangeInput,
                                    onValueChange = { rangeInput = it },
                                    label = { Text("Pages (e.g. 1-$pageCount or 1, 3)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ImageExportFormat.entries.forEach { fmt ->
                                        FilterChip(
                                            selected = imageFormat == fmt,
                                            onClick = { imageFormat = fmt },
                                            label = { Text(fmt.name) }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = { subMode = PdfToolSubMode.MENU }, modifier = Modifier.weight(1f)) {
                                        Text("Back")
                                    }
                                    Button(
                                        onClick = {
                                            val indices = PdfToolsEngine.parsePageRanges(rangeInput, pageCount)
                                            if (indices.isEmpty()) {
                                                Toast.makeText(context, "Invalid page range", Toast.LENGTH_SHORT).show()
                                                return@Button
                                            }
                                            onDismiss()
                                            onStartPdfToImage(indices, imageFormat)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Export Images", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            PdfToolSubMode.WATERMARK -> {
                                OutlinedTextField(
                                    value = watermarkText,
                                    onValueChange = { watermarkText = it },
                                    label = { Text("Watermark Text") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text("Angle & Opacity", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = watermarkDiagonal,
                                        onClick = { watermarkDiagonal = true },
                                        label = { Text("Diagonal") }
                                    )
                                    FilterChip(
                                        selected = !watermarkDiagonal,
                                        onClick = { watermarkDiagonal = false },
                                        label = { Text("Horizontal") }
                                    )
                                    listOf(0.15f to "Subtle", 0.25f to "Medium", 0.42f to "Bold").forEach { (op, lbl) ->
                                        FilterChip(
                                            selected = watermarkOpacity == op,
                                            onClick = { watermarkOpacity = op },
                                            label = { Text(lbl) }
                                        )
                                    }
                                }
                                Text("Stamp Color", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        0xFF1E293B.toInt() to "Slate",
                                        0xFFDC2626.toInt() to "Crimson",
                                        0xFF4F46E5.toInt() to "Indigo",
                                        0xFF059669.toInt() to "Emerald"
                                    ).forEach { (argb, lbl) ->
                                        FilterChip(
                                            selected = watermarkColorArgb == argb,
                                            onClick = { watermarkColorArgb = argb },
                                            label = { Text(lbl) }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = { subMode = PdfToolSubMode.MENU }, modifier = Modifier.weight(1f)) {
                                        Text("Back")
                                    }
                                    Button(
                                        onClick = {
                                            if (watermarkText.isBlank()) {
                                                Toast.makeText(context, "Enter watermark text", Toast.LENGTH_SHORT).show()
                                                return@Button
                                            }
                                            onDismiss()
                                            onStartWatermark(
                                                WatermarkConfig(
                                                    text = watermarkText.trim(),
                                                    diagonal = watermarkDiagonal,
                                                    opacity = watermarkOpacity,
                                                    colorArgb = watermarkColorArgb
                                                )
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEC4899)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Apply Watermark", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoFeaturedCard(
    icon: ImageVector,
    accent: Color,
    badgeLabel: String,
    title: String,
    subtitle: String,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val primaryText = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val secondaryText = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        if (isDark) listOf(accent.copy(alpha = 0.24f), Color(0xFF15192E))
                        else listOf(accent.copy(alpha = 0.14f), Color.White)
                    )
                )
        ) {
            ExpressiveBlueprintGrid(
                lineColor = accent.copy(alpha = 0.08f),
                modifier = Modifier.matchParentSize()
            )
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = accent.copy(alpha = 0.12f),
                    radius = 64.dp.toPx(),
                    center = Offset(size.width * 0.92f, size.height * 0.22f),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExpressiveHeroTile(
                    size = 52.dp,
                    bgColor = accent,
                    shape = CircleShape,
                    icon = icon,
                    iconTint = Color.White,
                    useScallopBadge = true
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Surface(shape = CircleShape, color = accent.copy(alpha = 0.18f)) {
                        Text(
                            text = badgeLabel,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Color(0xFFE0E7FF) else accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(title, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = primaryText)
                    Text(subtitle, fontSize = 11.5.sp, color = secondaryText)
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun BentoSquareCard(
    icon: ImageVector,
    tint: Color,
    shape: Shape,
    scallop: Boolean,
    title: String,
    subtitle: String,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val primaryText = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val secondaryText = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = tint.copy(alpha = if (isDark) 0.13f else 0.08f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawArc(
                    color = tint.copy(alpha = 0.14f),
                    startAngle = 180f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.65f, -size.height * 0.15f),
                    size = androidx.compose.ui.geometry.Size(70.dp.toPx(), 70.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                ExpressiveHeroTile(
                    size = 42.dp,
                    bgColor = tint,
                    shape = shape,
                    icon = icon,
                    iconTint = Color.White,
                    useScallopBadge = scallop
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column {
                    Text(title, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = primaryText)
                    Text(subtitle, fontSize = 11.sp, color = secondaryText)
                }
            }
        }
    }
}

@Composable
private fun BentoWideCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val primaryText = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val secondaryText = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = tint.copy(alpha = if (isDark) 0.13f else 0.08f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpressiveHeroTile(
                size = 42.dp,
                bgColor = tint,
                shape = CircleShape,
                icon = icon,
                iconTint = Color.White,
                useScallopBadge = true
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = primaryText)
                Text(subtitle, fontSize = 11.5.sp, color = secondaryText)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
