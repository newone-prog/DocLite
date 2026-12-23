package com.doclite.app.ui.tools

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.doclite.app.tools.pdf.OverlayKind
import com.doclite.app.tools.pdf.PdfOverlayElement
import com.doclite.app.tools.pdf.PdfToolsEngine
import com.doclite.app.tools.pdf.Wave2PdfEngine
import com.doclite.app.ui.components.ExpressiveBlueprintGrid
import com.doclite.app.ui.components.ExpressiveHeroTile
import com.doclite.app.ui.theme.ThemeManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun FillAndSignDialog(
    pdfUri: Uri,
    title: String,
    pageCount: Int,
    onExport: (overlays: List<PdfOverlayElement>, suggestedName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = ThemeManager.isDarkMode.value
    val primaryText = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)

    var currentPage by remember { mutableIntStateOf(0) }
    var pageBitmap by remember(currentPage) { mutableStateOf<Bitmap?>(null) }
    val overlays = remember { mutableStateListOf<PdfOverlayElement>() }
    var selectedId by remember { mutableStateOf<String?>(null) }

    var showTextPrompt by remember { mutableStateOf(false) }
    var promptText by remember { mutableStateOf("") }
    var showSignaturePad by remember { mutableStateOf(false) }

    val importSigLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { imgUri ->
        if (imgUri != null) {
            val bmp = Wave2PdfEngine.decodeSignatureBitmap(context, imgUri)
            if (bmp != null) {
                val id = "sig_${UUID.randomUUID()}"
                overlays.add(
                    PdfOverlayElement(
                        id = id,
                        pageIndex = currentPage,
                        kind = OverlayKind.SIGNATURE,
                        normX = 0.5f,
                        normY = 0.72f,
                        scale = 1f,
                        bitmap = bmp
                    )
                )
                selectedId = id
            } else {
                Toast.makeText(context, "Could not decode signature image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(pdfUri, currentPage) {
        pageBitmap = try {
            PdfToolsEngine.renderThumbnail(
                context = context,
                uri = pdfUri,
                pageIndex = currentPage,
                maxWidthPx = 400
            )
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
    }

    DisposableEffect(currentPage) {
        onDispose {
            // Do not recycle while Compose may still draw this frame; let GC collect safely.
            pageBitmap = null
        }
    }

    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF070510), Color(0xFF120C24), Color(0xFF080A12)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF3F6FF), Color(0xFFEDF2FF), Color(0xFFF4FBF7)))
    }
    val heroColors = if (isDark) listOf(Color(0xFF1B1642), Color(0xFF1F2B57)) else listOf(Color(0xFFDCE6FF), Color(0xFFCDE2FF))
    val heroInk = if (isDark) Color(0xFFDCE6FF) else Color(0xFF132663)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(bgBrush)) {
            CompositionLocalProvider(LocalContentColor provides primaryText) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // M3 Expressive Header
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(heroColors))
                    ) {
                        ExpressiveBlueprintGrid(
                            lineColor = heroInk.copy(alpha = 0.08f),
                            modifier = Modifier.matchParentSize()
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onDismiss,
                                shape = CircleShape,
                                color = heroInk.copy(alpha = 0.14f),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close", tint = heroInk, modifier = Modifier.size(19.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            ExpressiveHeroTile(
                                size = 36.dp,
                                bgColor = Color(0xFF3B82F6),
                                shape = CircleShape,
                                icon = Icons.Default.Draw,
                                iconTint = Color.White,
                                useScallopBadge = true
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Fill & Sign", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = heroInk)
                                Text(
                                    "Page ${currentPage + 1} / $pageCount • ${overlays.count { it.pageIndex == currentPage }} items",
                                    fontSize = 11.5.sp,
                                    color = heroInk.copy(alpha = 0.78f)
                                )
                            }
                            IconButton(
                                enabled = currentPage > 0,
                                onClick = { currentPage--; selectedId = null }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev", tint = heroInk)
                            }
                            IconButton(
                                enabled = currentPage < pageCount - 1,
                                onClick = { currentPage++; selectedId = null }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next", tint = heroInk)
                            }
                        }
                    }

                    // Interactive Page Canvas
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = pageBitmap
                        val aspect = if (bmp != null && bmp.height > 0) bmp.width.toFloat() / bmp.height else 0.707f
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(aspect)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(14.dp))
                        ) {
                            val pageW = constraints.maxWidth.toFloat()
                            val pageH = constraints.maxHeight.toFloat()
                            val density = LocalDensity.current

                            if (bmp != null && !bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Page ${currentPage + 1}",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                            }

                            overlays.filter { it.pageIndex == currentPage }.forEach { el ->
                                val isSelected = el.id == selectedId
                                val xPx = (el.normX * pageW).roundToInt()
                                val yPx = (el.normY * pageH).roundToInt()

                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(xPx - 60, yPx - 24) }
                                        .border(
                                            width = if (isSelected) 1.5.dp else 0.dp,
                                            color = if (isSelected) Color(0xFF4355E8) else Color.Transparent,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .background(
                                            if (isSelected) Color(0xFF4355E8).copy(alpha = 0.08f) else Color.Transparent,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .pointerInput(el.id, pageW, pageH) {
                                            detectDragGestures { change, drag ->
                                                change.consume()
                                                val idx = overlays.indexOfFirst { it.id == el.id }
                                                if (idx >= 0) {
                                                    val cur = overlays[idx]
                                                    overlays[idx] = cur.copy(
                                                        normX = (cur.normX + drag.x / pageW).coerceIn(0.05f, 0.95f),
                                                        normY = (cur.normY + drag.y / pageH).coerceIn(0.05f, 0.95f)
                                                    )
                                                }
                                            }
                                        }
                                        .clickable { selectedId = el.id }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    when (el.kind) {
                                        OverlayKind.SIGNATURE -> {
                                            val sBmp = el.bitmap
                                            if (sBmp != null && !sBmp.isRecycled) {
                                                val wDp = with(density) { (pageW * 0.28f * el.scale).toDp() }
                                                Image(
                                                    bitmap = sBmp.asImageBitmap(),
                                                    contentDescription = "Signature",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.width(wDp)
                                                )
                                            }
                                        }
                                        OverlayKind.CHECKMARK -> Text(
                                            text = "✓",
                                            fontSize = (22f * el.scale).sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF059669)
                                        )
                                        OverlayKind.CROSS -> Text(
                                            text = "✕",
                                            fontSize = (22f * el.scale).sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFDC2626)
                                        )
                                        OverlayKind.TEXT, OverlayKind.DATE -> Text(
                                            text = el.text,
                                            fontSize = (15f * el.scale).sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(el.colorInt)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Dock
                    Surface(
                        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                        color = if (isDark) Color(0xFF15192B).copy(alpha = 0.95f) else Color.White.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            // Element tools row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                FillToolBtn(Icons.Default.TextFields, "Text", Color(0xFF3B82F6)) {
                                    promptText = ""
                                    showTextPrompt = true
                                }
                                FillToolBtn(Icons.Default.CalendarToday, "Date", Color(0xFF6366F1)) {
                                    val today = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
                                    val id = "date_${UUID.randomUUID()}"
                                    overlays.add(PdfOverlayElement(id, currentPage, OverlayKind.DATE, 0.5f, 0.5f, 1f, today))
                                    selectedId = id
                                }
                                FillToolBtn(Icons.Default.Draw, "Sign", Color(0xFF10B981)) {
                                    showSignaturePad = true
                                }
                                FillToolBtn(Icons.Default.Image, "Import", Color(0xFF0EA5E9)) {
                                    importSigLauncher.launch(arrayOf("image/*"))
                                }
                                FillToolBtn(Icons.Default.Check, "Check", Color(0xFF059669)) {
                                    val id = "chk_${UUID.randomUUID()}"
                                    overlays.add(PdfOverlayElement(id, currentPage, OverlayKind.CHECKMARK, 0.5f, 0.5f, 1f))
                                    selectedId = id
                                }
                                FillToolBtn(Icons.Default.Close, "Cross", Color(0xFFEF4444)) {
                                    val id = "crs_${UUID.randomUUID()}"
                                    overlays.add(PdfOverlayElement(id, currentPage, OverlayKind.CROSS, 0.5f, 0.5f, 1f))
                                    selectedId = id
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val selIdx = overlays.indexOfFirst { it.id == selectedId }
                                OutlinedButton(
                                    enabled = selIdx >= 0,
                                    onClick = {
                                        if (selIdx >= 0) {
                                            val cur = overlays[selIdx]
                                            overlays[selIdx] = cur.copy(scale = (cur.scale - 0.2f).coerceAtLeast(0.5f))
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Smaller", modifier = Modifier.size(16.dp))
                                }
                                OutlinedButton(
                                    enabled = selIdx >= 0,
                                    onClick = {
                                        if (selIdx >= 0) {
                                            val cur = overlays[selIdx]
                                            overlays[selIdx] = cur.copy(scale = (cur.scale + 0.2f).coerceAtMost(2.4f))
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Larger", modifier = Modifier.size(16.dp))
                                }
                                OutlinedButton(
                                    enabled = selIdx >= 0,
                                    onClick = {
                                        if (selIdx >= 0) {
                                            overlays.removeAt(selIdx)
                                            selectedId = null
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                                }
                                Button(
                                    onClick = {
                                        val clean = title.substringBeforeLast('.')
                                        onExport(overlays.toList(), "${clean}_signed.pdf")
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4355E8)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.FileDownload, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Export PDF", fontSize = 12.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTextPrompt) {
        AlertDialog(
            onDismissRequest = { showTextPrompt = false },
            title = { Text("Add Text") },
            text = {
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    label = { Text("Text to place on page") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = promptText.isNotBlank(),
                    onClick = {
                        val id = "txt_${UUID.randomUUID()}"
                        overlays.add(PdfOverlayElement(id, currentPage, OverlayKind.TEXT, 0.5f, 0.5f, 1f, promptText.trim()))
                        selectedId = id
                        showTextPrompt = false
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showTextPrompt = false }) { Text("Cancel") }
            }
        )
    }

    if (showSignaturePad) {
        SignaturePadDialog(
            onSave = { sigBmp ->
                val id = "sig_${UUID.randomUUID()}"
                overlays.add(PdfOverlayElement(id, currentPage, OverlayKind.SIGNATURE, 0.5f, 0.72f, 1f, bitmap = sigBmp))
                selectedId = id
                showSignaturePad = false
            },
            onDismiss = { showSignaturePad = false }
        )
    }
}

@Composable
private fun FillToolBtn(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(17.dp))
        }
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SignaturePadDialog(
    onSave: (Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var boxW by remember { mutableIntStateOf(600) }
    var boxH by remember { mutableIntStateOf(260) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Draw Signature", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sign inside the box below", fontSize = 12.sp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(16.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    boxW = size.width
                                    boxH = size.height
                                    currentStroke = listOf(start)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentStroke = currentStroke + change.position
                                },
                                onDragEnd = {
                                    if (currentStroke.size > 1) strokes.add(currentStroke)
                                    currentStroke = emptyList()
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        (strokes + listOf(currentStroke)).forEach { pts ->
                            if (pts.size > 1) {
                                val p = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                                }
                                drawPath(
                                    path = p,
                                    color = Color(0xFF0F172A),
                                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = strokes.isNotEmpty(),
                onClick = {
                    val bmp = Bitmap.createBitmap(boxW.coerceAtLeast(300), boxH.coerceAtLeast(150), Bitmap.Config.ARGB_8888)
                    val c = AndroidCanvas(bmp)
                    c.drawColor(AndroidColor.TRANSPARENT)
                    val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                        color = AndroidColor.rgb(15, 23, 42)
                        style = AndroidPaint.Style.STROKE
                        strokeWidth = 7f
                        strokeCap = AndroidPaint.Cap.ROUND
                        strokeJoin = AndroidPaint.Join.ROUND
                    }
                    strokes.forEach { pts ->
                        if (pts.size > 1) {
                            val ap = AndroidPath().apply {
                                moveTo(pts.first().x, pts.first().y)
                                for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                            }
                            c.drawPath(ap, p)
                        }
                    }
                    onSave(bmp)
                }
            ) { Text("Use Signature") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { strokes.clear() }) { Text("Clear") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
