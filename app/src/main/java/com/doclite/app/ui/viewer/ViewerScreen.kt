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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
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
import com.doclite.app.ui.components.DocumentInfoDialog
import com.doclite.app.ui.components.DocumentTopBar
import com.doclite.app.ui.components.PageJumpDialog
import com.doclite.app.ui.components.SearchBarComponent
import com.doclite.app.ui.components.liquidGlassNavBar
import com.doclite.app.ui.components.liquidglass.cameraCutoutBlurNoise
import com.doclite.app.ui.theme.ThemeManager
import com.doclite.app.ui.utils.DocxToPdfConverter
import com.doclite.app.ui.utils.PrintUtils
import com.doclite.app.ui.utils.UriUtils
import com.doclite.app.ui.viewer.docx.DocxViewerComponent
import com.doclite.app.ui.viewer.pdf.PdfViewerComponent
import com.doclite.app.ui.viewer.pptx.PptxViewerComponent
import com.doclite.app.ui.viewer.xlsx.XlsxViewerComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    var isSlideshowActive by remember { mutableStateOf(false) }
    var isExportingPdf by remember { mutableStateOf(false) }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri: Uri? ->
        val wordState = uiState as? ViewerUiState.WordLoaded
        if (targetUri != null && wordState != null) {
            isExportingPdf = true
            coroutineScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        DocxToPdfConverter.convertToUri(context, wordState.document, targetUri)
                    }
                    Toast.makeText(context, "PDF exported successfully", Toast.LENGTH_SHORT).show()
                } catch (e: Throwable) {
                    Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
                } finally {
                    isExportingPdf = false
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
    // When not fullscreen, padding accommodates status bar + top nav bar so document never clashes behind it.
    // When in fullscreen, padding animates to 0dp so document flows edge-to-edge into camera cutout area.
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarHeight = if (isSearchActive) 124.dp else 64.dp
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
                            onMatchCountChanged = { viewModel.updateSearchMatches(it) }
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

            // Auto-Hiding Upper Navigation Bar (Fully hidden in Slideshow and during Fullscreen Scroll)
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassNavBar(elevation = 8.dp)
                ) {
                DocumentTopBar(
                    metadata = metadata,
                    onBack = onBack,
                    onToggleSearch = { viewModel.toggleSearch() },
                    onJumpPage = { showJumpDialog = true },
                    onShare = {
                        metadata?.let { meta ->
                            UriUtils.shareDocument(context, meta.uri, null, meta.name)
                        }
                    },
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
                    onShowInfo = { showInfoDialog = true },
                    onConvertToPdf = if (metadata?.type == DocumentType.WORD && uiState is ViewerUiState.WordLoaded) {
                        {
                            val baseName = metadata?.name?.substringBeforeLast('.') ?: "document"
                            createPdfLauncher.launch("$baseName.pdf")
                        }
                    } else null,
                    onStartSlideshow = if (metadata?.type == DocumentType.POWERPOINT) {
                        { isSlideshowActive = true }
                    } else null,
                    onAddSplitDocument = onAddSplitDocument
                )

                if (isSearchActive) {
                    SearchBarComponent(
                        query = searchQuery,
                        onQueryChange = { viewModel.searchQuery.value = it },
                        matchCount = searchMatchCount,
                        currentMatchIndex = currentMatchIndex,
                        onNextMatch = { viewModel.nextMatch() },
                        onPrevMatch = { viewModel.prevMatch() },
                        onClose = { viewModel.toggleSearch() }
                    )
                }

                // Sleek liquid glass bottom rim highlight
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    if (isDark) Color(0x3538BDF8) else Color(0x250284C7),
                                    if (isDark) Color(0x50FFFFFF) else Color(0x400284C7),
                                    if (isDark) Color(0x3538BDF8) else Color(0x250284C7),
                                    Color.Transparent
                                )
                            )
                        )
                )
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

