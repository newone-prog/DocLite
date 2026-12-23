package com.doclite.app.ui.viewer

import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.doclite.app.model.DocumentType
import com.doclite.app.tools.PendingToolExportStore
import com.doclite.app.tools.Wave3ToolsEngine
import com.doclite.app.tools.pdf.PdfPageSpec
import com.doclite.app.tools.pdf.PdfToolsEngine
import com.doclite.app.tools.pdf.Wave2PdfEngine
import com.doclite.app.ui.tools.FillAndSignDialog
import com.doclite.app.ui.components.DocumentInfoDialog
import com.doclite.app.ui.components.ExpressiveHeroTile
import com.doclite.app.ui.components.ExpressiveMenuRow
import com.doclite.app.ui.components.PageJumpDialog
import com.doclite.app.ui.components.SearchBarComponent
import com.doclite.app.ui.components.ThemeToggleButton
import com.doclite.app.ui.components.liquidGlass
import com.doclite.app.ui.components.liquidGlassNavBar
import com.doclite.app.ui.components.liquidglass.cameraCutoutBlurNoise
import com.doclite.app.ui.theme.ThemeManager
import com.doclite.app.ui.utils.DocxToPdfConverter
import com.doclite.app.ui.utils.PrintUtils
import com.doclite.app.ui.utils.UriUtils
import com.doclite.app.ui.tools.PdfToolsSheetDialog
import com.doclite.app.ui.tools.SmartPdfOrganiserDialog
import com.doclite.app.ui.viewer.docx.DocxViewerComponent
import com.doclite.app.ui.viewer.pdf.PdfViewerComponent
import com.doclite.app.ui.viewer.pptx.PptxViewerComponent
import com.doclite.app.ui.viewer.xlsx.XlsxViewerComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun ViewerScreen(
    uri: Uri,
    viewModel: ViewerViewModel,
    onBack: () -> Unit,
    onAddSplitDocument: (() -> Unit)? = null,
    hideTopBar: Boolean = false
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val uiState by viewModel.uiState.collectAsState()
    val metadata by viewModel.metadata.collectAsState()
    val isSearchActive by viewModel.isSearchActive.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchMatchCount by viewModel.searchMatchCount.collectAsState()
    val currentMatchIndex by viewModel.currentMatchIndex.collectAsState()
    val currentPageIndex by viewModel.currentPageIndex.collectAsState()
    val totalCount by viewModel.totalCount.collectAsState()
    val jumpTarget by viewModel.jumpTarget.collectAsState()
    val recoveryReport by viewModel.recoveryReport.collectAsState()

    var showInfoDialog by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showPdfToolsDialog by remember { mutableStateOf(false) }
    var showPdfOrganiserDialog by remember { mutableStateOf(false) }
    var showFillAndSignDialog by remember { mutableStateOf(PendingToolExportStore.wave2ReopenFillAndSign) }
    var docxMenuExpanded by remember { mutableStateOf(false) }
    var docxReaderTrigger by remember { mutableIntStateOf(0) }
    var wave2EditorUri by remember { mutableStateOf<Uri?>(PendingToolExportStore.wave2EditorUri) }
    var wave2EditorPageCount by remember { mutableIntStateOf(PendingToolExportStore.wave2EditorPageCount) }
    var wave2InitialPage by remember { mutableIntStateOf(PendingToolExportStore.wave2CurrentPage) }
    var wave2InitialOverlays by remember { mutableStateOf(PendingToolExportStore.wave2Overlays) }
    var isSlideshowActive by remember { mutableStateOf(false) }
    var isExportingPdf by remember { mutableStateOf(false) }

    // Activity-scoped PDF Toolkit launchers backed by PendingToolExportStore (survives always_finish_activities)
    var activePdfToolJob by remember { mutableStateOf<Job?>(null) }
    var pdfToolProgressText by remember { mutableStateOf<String?>(null) }
    var extractedTextPreview by remember { mutableStateOf<String?>(null) }
    val clipboardManager = LocalClipboardManager.current

    val wave2ImportSigLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { imgUri ->
        if (imgUri != null) {
            coroutineScope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    Wave2PdfEngine.decodeSignatureBitmap(context, imgUri)
                }
                if (bmp != null) {
                    val sig = com.doclite.app.tools.pdf.PdfOverlayElement(
                        id = "sig_${UUID.randomUUID()}",
                        pageIndex = PendingToolExportStore.wave2CurrentPage,
                        kind = com.doclite.app.tools.pdf.OverlayKind.SIGNATURE,
                        normX = 0.5f,
                        normY = 0.72f,
                        scale = 1f,
                        bitmap = bmp
                    )
                    val updated = PendingToolExportStore.wave2Overlays + sig
                    PendingToolExportStore.wave2Overlays = updated
                    wave2InitialOverlays = updated
                    wave2InitialPage = PendingToolExportStore.wave2CurrentPage
                } else {
                    Toast.makeText(context, "Could not decode signature image", Toast.LENGTH_SHORT).show()
                }
                wave2EditorUri = PendingToolExportStore.wave2EditorUri ?: uri
                wave2EditorPageCount = PendingToolExportStore.wave2EditorPageCount
                PendingToolExportStore.wave2ReopenFillAndSign = false
                showFillAndSignDialog = true
            }
        } else {
            wave2EditorUri = PendingToolExportStore.wave2EditorUri ?: uri
            wave2EditorPageCount = PendingToolExportStore.wave2EditorPageCount
            PendingToolExportStore.wave2ReopenFillAndSign = false
            showFillAndSignDialog = true
        }
    }

    val wave2ExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { outUri ->
        val srcUri = PendingToolExportStore.wave2SourceUri ?: uri
        val overlays = PendingToolExportStore.wave2Overlays
        PendingToolExportStore.wave2SourceUri = null
        PendingToolExportStore.wave2Overlays = emptyList()
        if (outUri != null) {
            activePdfToolJob?.cancel()
            activePdfToolJob = coroutineScope.launch {
                try {
                    Wave2PdfEngine.exportProcessedPdf(
                        context = context,
                        sourceUri = srcUri,
                        targetUri = outUri,
                        overlays = overlays,
                        onProgress = { c, t -> pdfToolProgressText = "Processing page $c / $t…" }
                    )
                    val outKb = (PdfToolsEngine.queryFileSize(context, outUri) / 1024L).coerceAtLeast(1)
                    Toast.makeText(context, "Saved PDF ($outKb KB)", Toast.LENGTH_LONG).show()
                } catch (_: CancellationException) {
                    Toast.makeText(context, "Cancelled", Toast.LENGTH_SHORT).show()
                } catch (t: Throwable) {
                    android.util.Log.e("DocLitePdfTools", "Wave2 export failed", t)
                    Toast.makeText(context, "Export failed: ${t.message}", Toast.LENGTH_LONG).show()
                } finally {
                    pdfToolProgressText = null
                    activePdfToolJob = null
                }
            }
        }
    }

    val organiserExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { outUri ->
        val specs = PendingToolExportStore.organiserSpecs
        PendingToolExportStore.organiserSpecs = emptyList()
        if (outUri != null && specs.isNotEmpty()) {
            activePdfToolJob?.cancel()
            activePdfToolJob = coroutineScope.launch {
                try {
                    PdfToolsEngine.buildPdfFromSpecs(
                        context = context,
                        specs = specs,
                        targetUri = outUri,
                        onProgress = { c, t -> pdfToolProgressText = "Saving page $c / $t…" }
                    )
                    val outKb = (PdfToolsEngine.queryFileSize(context, outUri) / 1024L).coerceAtLeast(1)
                    Toast.makeText(context, "Saved ${specs.size} pages ($outKb KB)", Toast.LENGTH_LONG).show()
                } catch (_: CancellationException) {
                    Toast.makeText(context, "Cancelled", Toast.LENGTH_SHORT).show()
                } catch (t: Throwable) {
                    android.util.Log.e("DocLitePdfTools", "Organiser export failed", t)
                    Toast.makeText(context, "Save failed: ${t.message}", Toast.LENGTH_LONG).show()
                } finally {
                    pdfToolProgressText = null
                    activePdfToolJob = null
                }
            }
        }
    }

    val pdfCompressLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { outUri ->
        val srcUri = PendingToolExportStore.compressSourceUri ?: uri
        val targetKb = PendingToolExportStore.compressTargetKb
        PendingToolExportStore.compressSourceUri = null
        if (outUri != null) {
            activePdfToolJob?.cancel()
            activePdfToolJob = coroutineScope.launch {
                try {
                    val res = PdfToolsEngine.compressPdfToTarget(
                        context = context,
                        sourceUri = srcUri,
                        targetUri = outUri,
                        targetBytes = targetKb * 1024L,
                        onProgress = { msg -> pdfToolProgressText = msg }
                    )
                    val outKb = (res.compressedBytes / 1024L).coerceAtLeast(1)
                    val msg = if (res.hitTarget) {
                        "Compressed to ${outKb} KB (target ${targetKb} KB)"
                    } else {
                        "Best compression: ${outKb} KB (target ${targetKb} KB)"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                } catch (_: CancellationException) {
                    Toast.makeText(context, "Compression cancelled", Toast.LENGTH_SHORT).show()
                } catch (t: Throwable) {
                    android.util.Log.e("DocLitePdfTools", "Compress failed", t)
                    Toast.makeText(context, "Compress failed: ${t.message}", Toast.LENGTH_LONG).show()
                } finally {
                    pdfToolProgressText = null
                    activePdfToolJob = null
                }
            }
        }
    }

    val pdfMergeSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { outUri ->
        val primary = PendingToolExportStore.mergePrimaryUri ?: uri
        val extra = PendingToolExportStore.mergeExtraUris
        PendingToolExportStore.mergePrimaryUri = null
        PendingToolExportStore.mergeExtraUris = emptyList()
        if (outUri != null && extra.isNotEmpty()) {
            activePdfToolJob?.cancel()
            activePdfToolJob = coroutineScope.launch {
                try {
                    val allSpecs = mutableListOf<PdfPageSpec>()
                    val sources = listOf(primary) + extra
                    sources.forEachIndexed { sIdx, sUri ->
                        val cnt = PdfToolsEngine.getPageCount(context, sUri)
                        for (p in 0 until cnt) {
                            allSpecs.add(PdfPageSpec("m_${sIdx}_$p", sUri, "PDF ${sIdx + 1}", p))
                        }
                    }
                    PdfToolsEngine.buildPdfFromSpecs(
                        context = context,
                        specs = allSpecs,
                        targetUri = outUri,
                        onProgress = { c, t -> pdfToolProgressText = "Merging page $c / $t…" }
                    )
                    val outKb = (PdfToolsEngine.queryFileSize(context, outUri) / 1024L).coerceAtLeast(1)
                    Toast.makeText(context, "Merged ${sources.size} PDFs ($outKb KB)", Toast.LENGTH_LONG).show()
                } catch (_: CancellationException) {
                } catch (t: Throwable) {
                    android.util.Log.e("DocLitePdfTools", "Merge failed", t)
                    Toast.makeText(context, "Merge failed: ${t.message}", Toast.LENGTH_LONG).show()
                } finally {
                    pdfToolProgressText = null
                    activePdfToolJob = null
                }
            }
        }
    }

    val pdfMergePickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            PendingToolExportStore.mergePrimaryUri = uri
            PendingToolExportStore.mergeExtraUris = uris
            pdfMergeSaveLauncher.launch("DocLite_Merged.pdf")
        }
    }

    val pdfSplitTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val srcUri = PendingToolExportStore.splitSourceUri ?: uri
        val total = PendingToolExportStore.splitTotalPages
        val chunk = PendingToolExportStore.splitEveryN.coerceIn(1, total.coerceAtLeast(1))
        val title = PendingToolExportStore.splitTitle
        PendingToolExportStore.splitSourceUri = null
        if (treeUri != null && total > 0) {
            val groups = (0 until total).chunked(chunk)
            activePdfToolJob?.cancel()
            activePdfToolJob = coroutineScope.launch {
                try {
                    val created = PdfToolsEngine.splitPdfToTree(
                        context = context,
                        sourceUri = srcUri,
                        baseName = title,
                        pageGroups = groups,
                        treeUri = treeUri,
                        onProgress = { c, t -> pdfToolProgressText = "Splitting part $c / $t…" }
                    )
                    Toast.makeText(context, "Created $created split PDFs", Toast.LENGTH_LONG).show()
                } catch (_: CancellationException) {
                } catch (t: Throwable) {
                    android.util.Log.e("DocLitePdfTools", "Split failed", t)
                    Toast.makeText(context, "Split failed: ${t.message}", Toast.LENGTH_LONG).show()
                } finally {
                    pdfToolProgressText = null
                    activePdfToolJob = null
                }
            }
        }
    }

    val pdfExtractSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { outUri ->
        val srcUri = PendingToolExportStore.extractSourceUri ?: uri
        val indices = PendingToolExportStore.extractIndices
        val title = PendingToolExportStore.extractTitle
        PendingToolExportStore.extractSourceUri = null
        PendingToolExportStore.extractIndices = emptyList()
        if (outUri != null && indices.isNotEmpty()) {
            activePdfToolJob?.cancel()
            activePdfToolJob = coroutineScope.launch {
                try {
                    val specs = indices.map { p ->
                        PdfPageSpec("ext_${p}_${UUID.randomUUID()}", srcUri, title, p)
                    }
                    PdfToolsEngine.buildPdfFromSpecs(
                        context = context,
                        specs = specs,
                        targetUri = outUri,
                        onProgress = { c, t -> pdfToolProgressText = "Extracting $c / $t…" }
                    )
                    val outKb = (PdfToolsEngine.queryFileSize(context, outUri) / 1024L).coerceAtLeast(1)
                    Toast.makeText(context, "Extracted ${specs.size} pages ($outKb KB)", Toast.LENGTH_LONG).show()
                } catch (_: CancellationException) {
                } catch (t: Throwable) {
                    android.util.Log.e("DocLitePdfTools", "Extract failed", t)
                    Toast.makeText(context, "Extract failed: ${t.message}", Toast.LENGTH_LONG).show()
                } finally {
                    pdfToolProgressText = null
                    activePdfToolJob = null
                }
            }
        }
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri: Uri? ->
        val docToConvert = PendingToolExportStore.pendingDocxDocument
            ?: (uiState as? ViewerUiState.WordLoaded)?.document
        PendingToolExportStore.pendingDocxDocument = null
        if (targetUri != null && docToConvert != null) {
            isExportingPdf = true
            coroutineScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        DocxToPdfConverter.convertToUri(context, docToConvert, targetUri)
                    }
                    val outKb = (PdfToolsEngine.queryFileSize(context, targetUri) / 1024L).coerceAtLeast(1)
                    Toast.makeText(context, "PDF exported ($outKb KB)", Toast.LENGTH_LONG).show()
                } catch (e: Throwable) {
                    android.util.Log.e("DocLiteDocx2Pdf", "Convert to PDF failed", e)
                    Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
                } finally {
                    isExportingPdf = false
                }
            }
        }
    }

    val wave3WatermarkSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { outUri ->
        val srcUri = PendingToolExportStore.wave3SourceUri ?: uri
        val config = PendingToolExportStore.wave3WatermarkConfig
        PendingToolExportStore.wave3SourceUri = null
        PendingToolExportStore.wave3WatermarkConfig = null
        if (outUri != null && config != null) {
            activePdfToolJob?.cancel()
            activePdfToolJob = coroutineScope.launch {
                try {
                    Wave3ToolsEngine.applyPdfWatermark(
                        context = context,
                        sourceUri = srcUri,
                        targetUri = outUri,
                        config = config,
                        onProgress = { c, t -> pdfToolProgressText = "Watermarking $c / $t…" }
                    )
                    val outKb = (PdfToolsEngine.queryFileSize(context, outUri) / 1024L).coerceAtLeast(1)
                    Toast.makeText(context, "Watermarked PDF saved ($outKb KB)", Toast.LENGTH_LONG).show()
                } catch (_: CancellationException) {
                } catch (t: Throwable) {
                    Toast.makeText(context, "Watermark failed: ${t.message}", Toast.LENGTH_LONG).show()
                } finally {
                    pdfToolProgressText = null
                    activePdfToolJob = null
                }
            }
        }
    }

    val wave3ExtractTextSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { outUri ->
        val text = PendingToolExportStore.wave3ExtractText
        PendingToolExportStore.wave3ExtractText = null
        if (outUri != null && text != null) {
            coroutineScope.launch {
                try {
                    Wave3ToolsEngine.writeTextToUri(context, text, outUri)
                    Toast.makeText(context, "Text exported (${text.length} chars)", Toast.LENGTH_LONG).show()
                } catch (t: Throwable) {
                    Toast.makeText(context, "Export failed: ${t.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val wave3ExtractImagesTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val srcUri = PendingToolExportStore.wave3SourceUri ?: uri
        val isDocx = PendingToolExportStore.wave3ExtractIsDocx
        PendingToolExportStore.wave3SourceUri = null
        if (treeUri != null) {
            activePdfToolJob?.cancel()
            activePdfToolJob = coroutineScope.launch {
                try {
                    pdfToolProgressText = "Extracting images…"
                    val saved = if (isDocx) {
                        Wave3ToolsEngine.extractDocxImages(context, srcUri, treeUri)
                    } else {
                        Wave3ToolsEngine.extractPdfJpegImages(context, srcUri, treeUri)
                    }
                    val msg = if (saved > 0) "Extracted $saved images" else "No embedded images found"
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                } catch (_: CancellationException) {
                } catch (t: Throwable) {
                    Toast.makeText(context, "Extract images failed: ${t.message}", Toast.LENGTH_LONG).show()
                } finally {
                    pdfToolProgressText = null
                    activePdfToolJob = null
                }
            }
        }
    }

    // Navigation bar visibility and auto-hide states
    var isTopNavVisible by remember { mutableStateOf(true) }
    var isAtTop by remember { mutableStateOf(true) }
    var upwardScrollCount by remember { mutableIntStateOf(0) }
    var lastUpwardScrollTime by remember { mutableLongStateOf(0L) }
    var autoHideJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(uri) {
        viewModel.loadDocument(uri)
    }

    // Always keep top nav visible if search is active
    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            isTopNavVisible = true
            autoHideJob?.cancel()
            autoHideJob = null
        }
    }

    // NestedScrollConnection to handle:
    // 1. Scrolling down -> hide upper nav bar & hide system bars (notification / quick panel) for immersive fullscreen
    // 2. Scrolling up -> quickly reveal upper nav bar & system bars
    // 3. Auto-hides itself after 25 seconds of inactivity unless at the very top
    // 4. At the very top of any doc -> it will NOT hide itself
    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val deltaY = available.y

                if (deltaY < -10f) {
                    // Scrolling DOWN in doc -> enter immersive fullscreen
                    autoHideJob?.cancel()
                    autoHideJob = null
                    upwardScrollCount = 0
                    isAtTop = false

                    if (isTopNavVisible && !isSearchActive) {
                        isTopNavVisible = false
                    }
                } else if (deltaY > 10f) {
                    // Scrolling UP in doc -> count distinct upward scrolls, reveal after 4 scrolls
                    val now = System.currentTimeMillis()
                    if (now - lastUpwardScrollTime > 250L) {
                        upwardScrollCount++
                        lastUpwardScrollTime = now
                    }

                    if (upwardScrollCount >= 4) {
                        if (!isTopNavVisible) {
                            isTopNavVisible = true
                        }
                        // Auto-hides itself after 25 seconds of inactivity unless at very top
                        autoHideJob?.cancel()
                        autoHideJob = coroutineScope.launch {
                            delay(25_000L)
                            if (!isAtTop && !isSearchActive) {
                                isTopNavVisible = false
                                upwardScrollCount = 0
                            }
                        }
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                // When user reaches the very top (overscroll at top: available.y > 0 and consumed.y == 0)
                if (available.y > 0 && consumed.y == 0f) {
                    isAtTop = true
                    isTopNavVisible = true
                    upwardScrollCount = 0
                    autoHideJob?.cancel()
                    autoHideJob = null
                }
                return Offset.Zero
            }
        }
    }

    // Fullscreen Immersion State: True when slideshow is active OR when user scrolls down
    val isFullscreen = isSlideshowActive || (!isTopNavVisible && !isSearchActive)

    // Dynamic top padding animation for document viewer:
    // Document fills up to the status bar so the floating top controls overlap cleanly on top of the document.
    // When search bar is open, reserve space for the search bar; when fullscreen, flow edge-to-edge (0dp).
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarHeight = if (isSearchActive) 68.dp else 0.dp
    val totalTopPadding = statusBarHeight + navBarHeight

    val animatedTopPadding by animateDpAsState(
        targetValue = if (!isFullscreen && !hideTopBar) totalTopPadding else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "navTopPadding"
    )

    val activity = context as? Activity

    // Fullscreen Immersion: Hide System Status Bar (Notification & Quick Panel) and Navigation Bar on Scroll
    DisposableEffect(isFullscreen) {
        val window = activity?.window
        if (window != null) {
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isFullscreen) {
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            val window = activity?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Slideshow Landscape Orientation Lock
    DisposableEffect(isSlideshowActive) {
        if (isSlideshowActive && activity != null) {
            val originalOrientation = activity.requestedOrientation
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

            onDispose {
                activity.requestedOrientation = originalOrientation
            }
        } else {
            onDispose { }
        }
    }

    val isDark = ThemeManager.isDarkMode.value
    val viewerBg = if (isDark) Color(0xFF0F172A) else MaterialTheme.colorScheme.background

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = viewerBg
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(nestedScrollConnection)
        ) {
            // Document Content Viewers
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = animatedTopPadding)
                    .cameraCutoutBlurNoise(
                        cutoutHeight = 44.dp,
                        enabled = isFullscreen,
                        isDark = isDark
                    ),
                contentAlignment = Alignment.Center
            ) {
                when (val state = uiState) {
                    is ViewerUiState.Loading -> {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                    is ViewerUiState.Error -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = if (isDark) Color(0xFF1E293B) else Color(0xFFFEF2F2),
                            tonalElevation = 4.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Unable to Open Document",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isDark) Color(0xFFE2E8F0) else Color(0xFF334155)
                                )
                            }
                        }
                    }
                    is ViewerUiState.PdfLoaded -> {
                        PdfViewerComponent(
                            parser = state.parser,
                            targetJumpPage = jumpTarget,
                            onJumpHandled = { viewModel.clearJumpTarget() },
                            onPageChanged = { viewModel.updateCurrentIndex(it) }
                        )
                    }
                    is ViewerUiState.WordLoaded -> {
                        DocxViewerComponent(
                            document = state.document,
                            searchQuery = searchQuery,
                            activeMatchIndex = currentMatchIndex,
                            onMatchCountChanged = { viewModel.updateSearchMatches(it) },
                            readerToggleTrigger = docxReaderTrigger,
                            showFloatingReaderButton = false
                        )
                    }
                    is ViewerUiState.ExcelLoaded -> {
                        XlsxViewerComponent(
                            workbook = state.workbook,
                            searchQuery = searchQuery,
                            activeMatchIndex = currentMatchIndex,
                            onMatchCountChanged = { viewModel.updateSearchMatches(it) },
                            targetJumpSheet = jumpTarget,
                            onJumpHandled = { viewModel.clearJumpTarget() },
                            onSheetChanged = { viewModel.updateCurrentIndex(it) }
                        )
                    }
                    is ViewerUiState.PresentationLoaded -> {
                        PptxViewerComponent(
                            presentation = state.presentation,
                            targetSlideNumber = jumpTarget,
                            onJumpHandled = { viewModel.clearJumpTarget() },
                            searchQuery = searchQuery,
                            activeMatchIndex = currentMatchIndex,
                            onMatchCountChanged = { viewModel.updateSearchMatches(it) },
                            isSlideshowActive = isSlideshowActive,
                            onToggleSlideshow = { isSlideshowActive = it },
                            onSlideChanged = { viewModel.updateCurrentIndex(it) }
                        )
                    }
                }

                // Smart Document Recovery banner when a damaged/misnamed file is rescued
                recoveryReport?.let { report ->
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDark) Color(0xFF1E293B) else Color(0xFFFFFBEB),
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.HealthAndSafety,
                                contentDescription = "Smart Recovery",
                                tint = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Smart Recovery • ${report.detectedFormat}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDark) Color(0xFFFDE68A) else Color(0xFF92400E)
                                )
                                Text(
                                    text = report.summary,
                                    fontSize = 12.sp,
                                    color = if (isDark) Color(0xFFE2E8F0) else Color(0xFF475569)
                                )
                                Text(
                                    text = "Cause: ${report.failureReason}",
                                    fontSize = 11.sp,
                                    color = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.dismissRecoveryReport() },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss recovery banner",
                                    tint = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Auto-Hiding Upper Navigation Bar (Unified Floating Soft-Glass Controls for all viewers)
            AnimatedVisibility(
                visible = !isFullscreen && !hideTopBar,
                enter = slideInVertically(
                    initialOffsetY = { -it },
                    animationSpec = tween(durationMillis = 280)
                ) + fadeIn(animationSpec = tween(durationMillis = 280)),
                exit = slideOutVertically(
                    targetOffsetY = { -it },
                    animationSpec = tween(durationMillis = 280)
                ) + fadeOut(animationSpec = tween(durationMillis = 280)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                FloatingViewerTopControls(
                    onBack = onBack,
                    showSearch = metadata?.type != DocumentType.PDF,
                    onToggleSearch = { viewModel.toggleSearch() },
                    onJumpPage = if (metadata?.type == DocumentType.PDF ||
                        metadata?.type == DocumentType.EXCEL ||
                        metadata?.type == DocumentType.POWERPOINT
                    ) {
                        { showJumpDialog = true }
                    } else null,
                    onStartSlideshow = if (metadata?.type == DocumentType.POWERPOINT) {
                        { isSlideshowActive = true }
                    } else null,
                    onAddSplitDocument = if (metadata?.type != DocumentType.WORD && metadata?.type != DocumentType.TEXT) onAddSplitDocument else null,
                    onShare = {
                        metadata?.let { meta ->
                            UriUtils.shareDocument(context, meta.uri, null, meta.name)
                        }
                    },
                    onShowInfo = { showInfoDialog = true },
                    onPrint = {
                        metadata?.let { meta ->
                            if (meta.type == DocumentType.PDF) {
                                PrintUtils.printPdf(context, meta.uri, meta.name)
                            } else {
                                UriUtils.shareDocument(context, meta.uri, null, meta.name)
                            }
                        }
                    },
                    onOpenWith = {
                        metadata?.let { meta ->
                            UriUtils.openWithAnotherApp(context, meta.uri, null)
                        }
                    },
                    isSearchActive = isSearchActive,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { viewModel.searchQuery.value = it },
                    matchCount = searchMatchCount,
                    currentMatchIndex = currentMatchIndex,
                    onNextMatch = { viewModel.nextMatch() },
                    onPrevMatch = { viewModel.prevMatch() }
                )
            }

        // Bottom-right M3 Expressive FAB for PDF Toolkit (clean scalloped badge, no dark outer outline)
        if (metadata?.type == DocumentType.PDF && uiState is ViewerUiState.PdfLoaded && !isFullscreen) {
            Surface(
                onClick = { showPdfToolsDialog = true },
                shape = CircleShape,
                color = Color.Transparent,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = 22.dp)
                    .size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ExpressiveHeroTile(
                        size = 52.dp,
                        bgColor = Color(0xFF6366F1),
                        shape = CircleShape,
                        icon = Icons.Default.Draw,
                        iconTint = Color.White,
                        useScallopBadge = true
                    )
                }
            }
        }

        // Bottom-right 3-dot Soft Glass Expanding Menu for DOCX & TXT (Reader Mode, Tools, Convert to PDF, Dual Document)
        val wordLoadedState = uiState as? ViewerUiState.WordLoaded
        if ((metadata?.type == DocumentType.WORD || metadata?.type == DocumentType.TEXT) && wordLoadedState != null && !isFullscreen) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = 22.dp)
            ) {
                AnimatedVisibility(
                    visible = docxMenuExpanded,
                    enter = fadeIn(tween(200)) + expandVertically(expandFrom = Alignment.Bottom),
                    exit = fadeOut(tween(160)) + shrinkVertically(shrinkTowards = Alignment.Bottom)
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DocxSoftGlassPill(
                            icon = Icons.Default.AutoStories,
                            label = "Reader Mode",
                            tint = Color(0xFF10B981),
                            onClick = {
                                docxMenuExpanded = false
                                docxReaderTrigger++
                            }
                        )
                        DocxSoftGlassPill(
                            icon = Icons.Default.Edit,
                            label = "Tools",
                            tint = Color(0xFF2563EB),
                            onClick = {
                                docxMenuExpanded = false
                                showPdfToolsDialog = true
                            }
                        )
                        DocxSoftGlassPill(
                            icon = Icons.Default.PictureAsPdf,
                            label = "Convert to PDF",
                            tint = Color(0xFFE53935),
                            onClick = {
                                docxMenuExpanded = false
                                PendingToolExportStore.pendingDocxDocument = wordLoadedState.document
                                val baseName = metadata?.name?.substringBeforeLast('.') ?: "document"
                                createPdfLauncher.launch("$baseName.pdf")
                            }
                        )
                        if (onAddSplitDocument != null) {
                            DocxSoftGlassPill(
                                icon = Icons.Default.Splitscreen,
                                label = "Dual Document",
                                tint = Color(0xFF8B5CF6),
                                onClick = {
                                    docxMenuExpanded = false
                                    onAddSplitDocument()
                                }
                            )
                        }
                    }
                }

                Surface(
                    onClick = { docxMenuExpanded = !docxMenuExpanded },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    modifier = Modifier
                        .size(54.dp)
                        .liquidGlass(shape = CircleShape, elevation = 12.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (docxMenuExpanded) Icons.Default.Close else Icons.Default.MoreVert,
                            contentDescription = "Document Actions",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        if (isExportingPdf) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x88000000)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Converting to PDF...",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
            }
        }
    }
    }

    if (showInfoDialog && metadata != null) {
        DocumentInfoDialog(
            metadata = metadata!!,
            onDismiss = { showInfoDialog = false }
        )
    }

    val pdfLoaded = uiState as? ViewerUiState.PdfLoaded
    val wordLoaded = uiState as? ViewerUiState.WordLoaded
    if (showPdfToolsDialog && (pdfLoaded != null || wordLoaded != null)) {
        val docTitle = metadata?.name ?: if (wordLoaded != null) "Document.docx" else "Document.pdf"
        val isDocx = wordLoaded != null
        PdfToolsSheetDialog(
            pdfTitle = docTitle,
            pageCount = pdfLoaded?.parser?.pageCount ?: 1,
            isDocxMode = isDocx,
            onOpenOrganiser = { showPdfOrganiserDialog = true },
            onOpenFillAndSign = {
                if (pdfLoaded != null) {
                    wave2EditorUri = uri
                    wave2EditorPageCount = pdfLoaded.parser.pageCount
                    wave2InitialPage = 0
                    wave2InitialOverlays = emptyList()
                    PendingToolExportStore.wave2Overlays = emptyList()
                    showFillAndSignDialog = true
                } else if (wordLoaded != null) {
                    activePdfToolJob?.cancel()
                    activePdfToolJob = coroutineScope.launch {
                        try {
                            pdfToolProgressText = "Preparing document for Fill & Sign…"
                            val tmpUri = Wave2PdfEngine.convertDocxToTempPdfUri(context, wordLoaded.document)
                            val cnt = PdfToolsEngine.getPageCount(context, tmpUri)
                            wave2EditorUri = tmpUri
                            wave2EditorPageCount = cnt.coerceAtLeast(1)
                            wave2InitialPage = 0
                            wave2InitialOverlays = emptyList()
                            PendingToolExportStore.wave2Overlays = emptyList()
                            showFillAndSignDialog = true
                        } catch (_: CancellationException) {
                        } catch (t: Throwable) {
                            Toast.makeText(context, "Failed: ${t.message}", Toast.LENGTH_LONG).show()
                        } finally {
                            pdfToolProgressText = null
                            activePdfToolJob = null
                        }
                    }
                }
            },
            onStartCompress = { targetKb ->
                PendingToolExportStore.compressSourceUri = uri
                PendingToolExportStore.compressTargetKb = targetKb
                val clean = docTitle.removeSuffix(".pdf")
                pdfCompressLauncher.launch("${clean}_compressed.pdf")
            },
            onStartMerge = {
                pdfMergePickLauncher.launch(arrayOf("application/pdf"))
            },
            onStartSplit = { everyN ->
                PendingToolExportStore.splitSourceUri = uri
                PendingToolExportStore.splitTitle = docTitle
                PendingToolExportStore.splitTotalPages = pdfLoaded?.parser?.pageCount ?: 1
                PendingToolExportStore.splitEveryN = everyN
                pdfSplitTreeLauncher.launch(null)
            },
            onStartExtract = { indices ->
                PendingToolExportStore.extractSourceUri = uri
                PendingToolExportStore.extractTitle = docTitle
                PendingToolExportStore.extractIndices = indices
                val clean = docTitle.removeSuffix(".pdf")
                pdfExtractSaveLauncher.launch("${clean}_extracted.pdf")
            },
            onStartPdfToImage = { indices, format ->
                activePdfToolJob?.cancel()
                activePdfToolJob = coroutineScope.launch {
                    try {
                        val saved = PdfToolsEngine.exportPagesToImages(
                            context = context,
                            sourceUri = uri,
                            baseName = docTitle,
                            pageIndices = indices,
                            format = format,
                            onProgress = { c, t -> pdfToolProgressText = "Saving image $c / $t…" }
                        )
                        Toast.makeText(context, "Saved $saved ${format.name} images to Pictures/DocLite", Toast.LENGTH_LONG).show()
                    } catch (_: CancellationException) {
                    } catch (t: Throwable) {
                        android.util.Log.e("DocLitePdfTools", "PDF to Image failed", t)
                        Toast.makeText(context, "Export failed: ${t.message}", Toast.LENGTH_LONG).show()
                    } finally {
                        pdfToolProgressText = null
                        activePdfToolJob = null
                    }
                }
            },
            onStartWatermark = { config ->
                PendingToolExportStore.wave3SourceUri = uri
                PendingToolExportStore.wave3WatermarkConfig = config
                val clean = docTitle.removeSuffix(".pdf")
                wave3WatermarkSaveLauncher.launch("${clean}_watermarked.pdf")
            },
            onStartExtractText = {
                val wordDoc = (uiState as? ViewerUiState.WordLoaded)?.document
                if (wordDoc != null) {
                    val txt = Wave3ToolsEngine.extractDocxText(wordDoc)
                    if (txt.isBlank()) {
                        Toast.makeText(context, "No readable text found", Toast.LENGTH_SHORT).show()
                    } else {
                        extractedTextPreview = txt
                    }
                } else {
                    activePdfToolJob?.cancel()
                    activePdfToolJob = coroutineScope.launch {
                        try {
                            pdfToolProgressText = "Extracting text…"
                            val txt = Wave3ToolsEngine.extractPdfText(context, uri)
                            if (txt.isBlank()) {
                                Toast.makeText(context, "No selectable text found (scanned or custom-encoded PDF)", Toast.LENGTH_LONG).show()
                            } else {
                                extractedTextPreview = txt
                            }
                        } catch (_: CancellationException) {
                        } catch (t: Throwable) {
                            Toast.makeText(context, "Extract text failed: ${t.message}", Toast.LENGTH_LONG).show()
                        } finally {
                            pdfToolProgressText = null
                            activePdfToolJob = null
                        }
                    }
                }
            },
            onStartExtractImages = {
                PendingToolExportStore.wave3SourceUri = uri
                PendingToolExportStore.wave3ExtractIsDocx = metadata?.type == DocumentType.WORD
                wave3ExtractImagesTreeLauncher.launch(null)
            },
            onDismiss = { showPdfToolsDialog = false }
        )
    }

    if (showPdfOrganiserDialog && pdfLoaded != null) {
        SmartPdfOrganiserDialog(
            initialUri = uri,
            initialTitle = metadata?.name ?: "Document.pdf",
            pageCount = pdfLoaded.parser.pageCount,
            parser = pdfLoaded.parser,
            onExportSpecs = { specs, suggestedName ->
                PendingToolExportStore.organiserSpecs = specs
                organiserExportLauncher.launch(suggestedName)
            },
            onDismiss = { showPdfOrganiserDialog = false }
        )
    }

    val activeWave2Uri = wave2EditorUri
    if (showFillAndSignDialog && activeWave2Uri != null) {
        FillAndSignDialog(
            pdfUri = activeWave2Uri,
            title = metadata?.name ?: "Document",
            pageCount = wave2EditorPageCount,
            parser = if (activeWave2Uri == uri) pdfLoaded?.parser else null,
            initialPage = wave2InitialPage,
            initialOverlays = wave2InitialOverlays,
            onRequestImportImage = { curPage, curOverlays ->
                PendingToolExportStore.wave2EditorUri = activeWave2Uri
                PendingToolExportStore.wave2EditorPageCount = wave2EditorPageCount
                PendingToolExportStore.wave2CurrentPage = curPage
                PendingToolExportStore.wave2Overlays = curOverlays
                PendingToolExportStore.wave2ReopenFillAndSign = true
                showFillAndSignDialog = false
                wave2ImportSigLauncher.launch(arrayOf("image/*"))
            },
            onExport = { overlays, suggestedName ->
                PendingToolExportStore.wave2SourceUri = activeWave2Uri
                PendingToolExportStore.wave2Overlays = overlays
                PendingToolExportStore.wave2ReopenFillAndSign = false
                showFillAndSignDialog = false
                wave2ExportLauncher.launch(suggestedName)
            },
            onDismiss = {
                PendingToolExportStore.wave2ReopenFillAndSign = false
                PendingToolExportStore.wave2Overlays = emptyList()
                showFillAndSignDialog = false
            }
        )
    }

    if (extractedTextPreview != null) {
        val textToShow = extractedTextPreview ?: ""
        val base = (metadata?.name ?: "Document").substringBeforeLast('.')
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { extractedTextPreview = null },
            title = { Text("Extracted Text", fontWeight = FontWeight.Bold) },
            text = {
                SelectionContainer {
                    Text(
                        text = textToShow,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    PendingToolExportStore.wave3ExtractText = textToShow
                    extractedTextPreview = null
                    wave3ExtractTextSaveLauncher.launch("${base}_text.txt")
                }) {
                    Text("Save .txt")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    androidx.compose.material3.TextButton(onClick = {
                        clipboardManager.setText(AnnotatedString(textToShow))
                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Copy All")
                    }
                    androidx.compose.material3.TextButton(onClick = { extractedTextPreview = null }) {
                        Text("Close")
                    }
                }
            }
        )
    }

    if (pdfToolProgressText != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            title = { Text("Processing PDF") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Text(pdfToolProgressText ?: "")
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { activePdfToolJob?.cancel() }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showJumpDialog) {
        val label = when (metadata?.type) {
            DocumentType.PDF -> "Page"
            DocumentType.EXCEL -> "Sheet"
            DocumentType.POWERPOINT -> "Slide"
            else -> "Page"
        }
        PageJumpDialog(
            currentPage = currentPageIndex,
            totalPages = totalCount.coerceAtLeast(1),
            label = label,
            onJump = { target ->
                viewModel.jumpTo(target)
            },
            onDismiss = { showJumpDialog = false }
        )
    }
}

@Composable
private fun FloatingViewerTopControls(
    onBack: () -> Unit,
    showSearch: Boolean,
    onToggleSearch: () -> Unit,
    onJumpPage: (() -> Unit)?,
    onStartSlideshow: (() -> Unit)?,
    onAddSplitDocument: (() -> Unit)?,
    onShare: () -> Unit,
    onShowInfo: () -> Unit,
    onPrint: () -> Unit,
    onOpenWith: () -> Unit,
    isSearchActive: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    matchCount: Int,
    currentMatchIndex: Int,
    onNextMatch: () -> Unit,
    onPrevMatch: () -> Unit
) {
    var twoDotExpanded by remember { mutableStateOf(false) }
    val isDark = ThemeManager.isDarkMode.value
    val glassContainerColor = if (isDark) {
        Color(0xFF0F172A).copy(alpha = 0.46f)
    } else {
        Color(0xFFFFFFFF).copy(alpha = 0.62f)
    }
    val glassBorder = androidx.compose.foundation.BorderStroke(
        width = 1.dp,
        color = if (isDark) Color.White.copy(alpha = 0.24f) else Color(0xFF0F172A).copy(alpha = 0.16f)
    )
    val iconTint = if (isDark) Color.White else Color(0xFF0F172A)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Circular transparent soft-glass Back button
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = glassContainerColor,
                border = glassBorder,
                shadowElevation = 4.dp,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Right: Horizontal oval transparent soft-glass capsule (Slideshow if PPT, Theme, Search if supported, 2-dot menu)
            Surface(
                shape = CircleShape,
                color = glassContainerColor,
                border = glassBorder,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onStartSlideshow != null) {
                        IconButton(onClick = onStartSlideshow, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Start Slideshow",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    ThemeToggleButton()

                    if (showSearch) {
                        IconButton(onClick = onToggleSearch, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = iconTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Box {
                        IconButton(onClick = { twoDotExpanded = true }, modifier = Modifier.size(40.dp)) {
                            Canvas(modifier = Modifier.size(18.dp)) {
                                val cx = size.width / 2f
                                val r = 2.2.dp.toPx()
                                drawCircle(color = iconTint, radius = r, center = Offset(cx, size.height * 0.34f))
                                drawCircle(color = iconTint, radius = r, center = Offset(cx, size.height * 0.66f))
                            }
                        }

                        MaterialTheme(shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(22.dp))) {
                            androidx.compose.material3.DropdownMenu(
                                expanded = twoDotExpanded,
                                onDismissRequest = { twoDotExpanded = false },
                                modifier = Modifier
                                    .width(232.dp)
                                    .liquidGlass(shape = RoundedCornerShape(22.dp), elevation = 14.dp)
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                            ) {
                                if (onJumpPage != null) {
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = {
                                            ExpressiveMenuRow(
                                                icon = Icons.Default.SwapVert,
                                                badgeColor = Color(0xFF0EA5E9),
                                                badgeShape = RoundedCornerShape(12.dp),
                                                useScallop = false,
                                                title = "Jump to Page",
                                                subtitle = "Go to page, slide or sheet"
                                            )
                                        },
                                        onClick = { twoDotExpanded = false; onJumpPage() }
                                    )
                                }
                                if (onAddSplitDocument != null) {
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = {
                                            ExpressiveMenuRow(
                                                icon = Icons.Default.Splitscreen,
                                                badgeColor = Color(0xFF8B5CF6),
                                                badgeShape = CircleShape,
                                                useScallop = true,
                                                title = "Dual Document",
                                                subtitle = "Open side-by-side"
                                            )
                                        },
                                        onClick = { twoDotExpanded = false; onAddSplitDocument() }
                                    )
                                }
                                androidx.compose.material3.DropdownMenuItem(
                                    text = {
                                        ExpressiveMenuRow(
                                            icon = Icons.Default.Share,
                                            badgeColor = Color(0xFF4285F4),
                                            badgeShape = RoundedCornerShape(12.dp),
                                            useScallop = false,
                                            title = "Share",
                                            subtitle = "Send document file"
                                        )
                                    },
                                    onClick = { twoDotExpanded = false; onShare() }
                                )
                                androidx.compose.material3.DropdownMenuItem(
                                    text = {
                                        ExpressiveMenuRow(
                                            icon = Icons.Default.Info,
                                            badgeColor = Color(0xFF5E6AD2),
                                            badgeShape = CircleShape,
                                            useScallop = true,
                                            title = "Doc Info",
                                            subtitle = "File size & metadata"
                                        )
                                    },
                                    onClick = { twoDotExpanded = false; onShowInfo() }
                                )
                                androidx.compose.material3.DropdownMenuItem(
                                    text = {
                                        ExpressiveMenuRow(
                                            icon = Icons.Default.Print,
                                            badgeColor = Color(0xFF34A853),
                                            badgeShape = CircleShape,
                                            useScallop = true,
                                            title = "Print",
                                            subtitle = "System print service"
                                        )
                                    },
                                    onClick = { twoDotExpanded = false; onPrint() }
                                )
                                androidx.compose.material3.DropdownMenuItem(
                                    text = {
                                        ExpressiveMenuRow(
                                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                                            badgeColor = Color(0xFFFB8C00),
                                            badgeShape = RoundedCornerShape(12.dp),
                                            useScallop = false,
                                            title = "Open with...",
                                            subtitle = "Use external app"
                                        )
                                    },
                                    onClick = { twoDotExpanded = false; onOpenWith() }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isSearchActive) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(20.dp), elevation = 10.dp)
            ) {
                SearchBarComponent(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    matchCount = matchCount,
                    currentMatchIndex = currentMatchIndex,
                    onNextMatch = onNextMatch,
                    onPrevMatch = onPrevMatch,
                    onClose = onToggleSearch
                )
            }
        }
    }
}

@Composable
private fun DocxSoftGlassPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.liquidGlass(shape = CircleShape, elevation = 10.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpressiveHeroTile(
                size = 30.dp,
                bgColor = tint,
                shape = CircleShape,
                icon = icon,
                iconTint = Color.White,
                useScallopBadge = true
            )
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
            )
        }
    }
}

