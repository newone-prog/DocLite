package com.doclite.app.ui.tools

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Output
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.doclite.app.parser.PdfDocumentParser
import com.doclite.app.tools.pdf.PdfPageSpec
import com.doclite.app.tools.pdf.PdfToolsEngine
import com.doclite.app.ui.components.ExpressiveBlueprintGrid
import com.doclite.app.ui.components.ExpressiveHeroTile
import com.doclite.app.ui.components.ExpressiveNoiseOverlay
import com.doclite.app.ui.theme.ThemeManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun SmartPdfOrganiserDialog(
    initialUri: Uri,
    initialTitle: String,
    pageCount: Int,
    parser: PdfDocumentParser? = null,
    onExportSpecs: (specs: List<PdfPageSpec>, suggestedName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = ThemeManager.isDarkMode.value
    val primaryText = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val secondaryText = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)

    var pages by remember {
        mutableStateOf(
            (0 until pageCount).map { idx ->
                PdfPageSpec(
                    id = "${idx}_${UUID.randomUUID()}",
                    sourceUri = initialUri,
                    sourceLabel = initialTitle,
                    pageIndex = idx,
                    rotationDegrees = 0
                )
            }
        )
    }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val undoStack = remember { mutableStateListOf<List<PdfPageSpec>>() }
    val redoStack = remember { mutableStateListOf<List<PdfPageSpec>>() }

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var progressLabel by remember { mutableStateOf<String?>(null) }

    fun mutatePages(next: List<PdfPageSpec>) {
        undoStack.add(pages)
        if (undoStack.size > 30) undoStack.removeAt(0)
        redoStack.clear()
        pages = next
        val validIds = next.map { it.id }.toSet()
        selectedIds = selectedIds.intersect(validIds)
    }

    val insertPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { pickedUri: Uri? ->
        if (pickedUri != null) {
            activeJob?.cancel()
            activeJob = scope.launch {
                try {
                    progressLabel = "Reading inserted PDF…"
                    val count = PdfToolsEngine.getPageCount(context, pickedUri)
                    if (count > 0) {
                        val added = (0 until count).map { idx ->
                            PdfPageSpec(
                                id = "ins_${idx}_${UUID.randomUUID()}",
                                sourceUri = pickedUri,
                                sourceLabel = "Inserted PDF",
                                pageIndex = idx
                            )
                        }
                        mutatePages(pages + added)
                        Toast.makeText(context, "Inserted $count pages", Toast.LENGTH_SHORT).show()
                    }
                } catch (_: CancellationException) {
                } catch (t: Throwable) {
                    Toast.makeText(context, "Insert failed: ${t.message}", Toast.LENGTH_LONG).show()
                } finally {
                    progressLabel = null
                    activeJob = null
                }
            }
        }
    }

    // Export & Extract are handled by ViewerScreen's stable Activity-scoped SAF launcher

    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF070510), Color(0xFF120C24), Color(0xFF080A12)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF3F6FF), Color(0xFFEDF2FF), Color(0xFFF4FBF7)))
    }
    val heroColors = if (isDark) {
        listOf(Color(0xFF1B1642), Color(0xFF1F2B57))
    } else {
        listOf(Color(0xFFDCE6FF), Color(0xFFCDE2FF))
    }
    val heroInk = if (isDark) Color(0xFFDCE6FF) else Color(0xFF132663)

    Dialog(
        onDismissRequest = { if (activeJob == null) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
        ) {
            CompositionLocalProvider(LocalContentColor provides primaryText) {
            if (isDark) {
                ExpressiveNoiseOverlay(alpha = 0.045f)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // M3 Expressive Top Header Banner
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
                            onClick = {
                                activeJob?.cancel()
                                onDismiss()
                            },
                            shape = CircleShape,
                            color = heroInk.copy(alpha = 0.14f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Close",
                                    tint = heroInk,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        ExpressiveHeroTile(
                            size = 36.dp,
                            bgColor = Color(0xFF6366F1),
                            shape = CircleShape,
                            icon = Icons.Default.DashboardCustomize,
                            iconTint = Color.White,
                            useScallopBadge = true
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Smart PDF Organiser",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = heroInk
                            )
                            Text(
                                text = "${pages.size} pages • ${selectedIds.size} selected",
                                fontSize = 11.5.sp,
                                color = heroInk.copy(alpha = 0.78f)
                            )
                        }
                        IconButton(
                            enabled = undoStack.isNotEmpty(),
                            onClick = {
                                if (undoStack.isNotEmpty()) {
                                    redoStack.add(pages)
                                    pages = undoStack.removeAt(undoStack.lastIndex)
                                }
                            }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = heroInk.copy(alpha = if (undoStack.isNotEmpty()) 1f else 0.35f)
                            )
                        }
                        IconButton(
                            enabled = redoStack.isNotEmpty(),
                            onClick = {
                                if (redoStack.isNotEmpty()) {
                                    undoStack.add(pages)
                                    pages = redoStack.removeAt(redoStack.lastIndex)
                                }
                            }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tint = heroInk.copy(alpha = if (redoStack.isNotEmpty()) 1f else 0.35f)
                            )
                        }
                        IconButton(onClick = {
                            selectedIds = if (selectedIds.size == pages.size) emptySet() else pages.map { it.id }.toSet()
                        }) {
                            Icon(Icons.Default.SelectAll, contentDescription = "Select All", tint = heroInk)
                        }
                    }
                }

                // Lazy Thumbnail Grid
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(pages, key = { _, item -> item.id }) { index, spec ->
                        val isSelected = selectedIds.contains(spec.id)
                        OrganiserPageTile(
                            index = index,
                            spec = spec,
                            isSelected = isSelected,
                            isDark = isDark,
                            initialUri = initialUri,
                            parser = parser,
                            onToggleSelect = {
                                selectedIds = if (isSelected) selectedIds - spec.id else selectedIds + spec.id
                            },
                            onDragMove = { direction ->
                                val currentIdx = pages.indexOfFirst { it.id == spec.id }
                                val target = currentIdx + direction
                                if (currentIdx in pages.indices && target in pages.indices) {
                                    val mutable = pages.toMutableList()
                                    val moved = mutable.removeAt(currentIdx)
                                    mutable.add(target, moved)
                                    mutatePages(mutable)
                                }
                            }
                        )
                    }
                }

                // M3 Expressive Bottom Action Dock
                Surface(
                    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                    color = if (isDark) Color(0xFF15192B).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE2E8F0)),
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            OrganiserActionChip(
                                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                label = "Left",
                                tint = Color(0xFF6366F1),
                                enabled = selectedIds.size == 1,
                                onClick = {
                                    val id = selectedIds.firstOrNull() ?: return@OrganiserActionChip
                                    val idx = pages.indexOfFirst { it.id == id }
                                    if (idx > 0) {
                                        val m = pages.toMutableList()
                                        val item = m.removeAt(idx)
                                        m.add(idx - 1, item)
                                        mutatePages(m)
                                    }
                                }
                            )
                            OrganiserActionChip(
                                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                label = "Right",
                                tint = Color(0xFF6366F1),
                                enabled = selectedIds.size == 1,
                                onClick = {
                                    val id = selectedIds.firstOrNull() ?: return@OrganiserActionChip
                                    val idx = pages.indexOfFirst { it.id == id }
                                    if (idx in 0 until pages.lastIndex) {
                                        val m = pages.toMutableList()
                                        val item = m.removeAt(idx)
                                        m.add(idx + 1, item)
                                        mutatePages(m)
                                    }
                                }
                            )
                            OrganiserActionChip(
                                icon = Icons.AutoMirrored.Filled.RotateRight,
                                label = "Rotate",
                                tint = Color(0xFF0EA5E9),
                                enabled = selectedIds.isNotEmpty(),
                                onClick = {
                                    mutatePages(
                                        pages.map {
                                            if (selectedIds.contains(it.id)) {
                                                it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360)
                                            } else it
                                        }
                                    )
                                }
                            )
                            OrganiserActionChip(
                                icon = Icons.Default.ContentCopy,
                                label = "Duplicate",
                                tint = Color(0xFF10B981),
                                enabled = selectedIds.isNotEmpty(),
                                onClick = {
                                    val next = buildList {
                                        pages.forEach { p ->
                                            add(p)
                                            if (selectedIds.contains(p.id)) {
                                                add(p.copy(id = "dup_${UUID.randomUUID()}"))
                                            }
                                        }
                                    }
                                    mutatePages(next)
                                }
                            )
                            OrganiserActionChip(
                                icon = Icons.Default.Delete,
                                label = "Delete",
                                tint = Color(0xFFEF4444),
                                enabled = selectedIds.isNotEmpty() && selectedIds.size < pages.size,
                                onClick = {
                                    mutatePages(pages.filterNot { selectedIds.contains(it.id) })
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { insertPdfLauncher.launch(arrayOf("application/pdf")) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Insert", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                enabled = selectedIds.isNotEmpty(),
                                onClick = {
                                    val selected = pages.filter { selectedIds.contains(it.id) }
                                    if (selected.isNotEmpty()) {
                                        onExportSpecs(selected, "DocLite_Extracted.pdf")
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Output, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Extract", fontSize = 12.sp, maxLines = 1)
                            }
                            Button(
                                enabled = pages.isNotEmpty(),
                                onClick = {
                                    val clean = initialTitle.removeSuffix(".pdf")
                                    onExportSpecs(pages, "${clean}_organised.pdf")
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4355E8)),
                                modifier = Modifier.weight(1.15f)
                            ) {
                                Icon(Icons.Default.FileDownload, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save PDF", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (progressLabel != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(enabled = false) {},
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        tonalElevation = 6.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(progressLabel ?: "", fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = { activeJob?.cancel() }) {
                                Text("Cancel")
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
private fun OrganiserPageTile(
    index: Int,
    spec: PdfPageSpec,
    isSelected: Boolean,
    isDark: Boolean,
    initialUri: Uri,
    parser: PdfDocumentParser?,
    onToggleSelect: () -> Unit,
    onDragMove: (Int) -> Unit
) {
    val context = LocalContext.current
    var thumb by remember(spec.id, spec.rotationDegrees) { mutableStateOf<Bitmap?>(null) }
    var loadFailed by remember(spec.id, spec.rotationDegrees) { mutableStateOf(false) }

    LaunchedEffect(spec.id, spec.rotationDegrees) {
        loadFailed = false
        val rendered = try {
            if (spec.sourceUri == initialUri && parser != null) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    parser.renderThumbnail(spec.pageIndex, spec.rotationDegrees, 220)
                }
            } else {
                PdfToolsEngine.renderThumbnail(
                    context = context,
                    uri = spec.sourceUri,
                    pageIndex = spec.pageIndex,
                    rotationDegrees = spec.rotationDegrees,
                    maxWidthPx = 220
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
        thumb = rendered
        if (rendered == null) loadFailed = true
    }

    DisposableEffect(spec.id, spec.rotationDegrees) {
        onDispose {
            // Do not recycle while Compose may still draw this frame; let GC collect safely.
            thumb = null
        }
    }

    var dragAccumX by remember { mutableStateOf(0f) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isDark) Color(0xFF161B2E) else Color.White,
        border = BorderStroke(
            width = if (isSelected) 2.5.dp else 1.dp,
            color = if (isSelected) Color(0xFF6366F1) else if (isDark) Color.White.copy(alpha = 0.09f) else Color(0xFFE2E8F0)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(spec.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { dragAccumX = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumX += dragAmount.x
                        if (dragAccumX > 90f) {
                            onDragMove(1)
                            dragAccumX = 0f
                        } else if (dragAccumX < -90f) {
                            onDragMove(-1)
                            dragAccumX = 0f
                        }
                    }
                )
            }
            .clickable { onToggleSelect() }
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumb
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Page ${index + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (loadFailed) {
                    Text(
                        text = "Page ${index + 1}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF64748B)
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }

                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Selected",
                        tint = Color(0xFF6366F1),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .size(22.dp)
                            .background(Color.White, CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Page ${index + 1}" + if (spec.rotationDegrees != 0) " • ${spec.rotationDegrees}°" else "",
                fontSize = 11.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) Color(0xFF818CF8) else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun OrganiserActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (enabled) tint.copy(alpha = 0.16f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) tint else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f),
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Normal,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        )
    }
}
