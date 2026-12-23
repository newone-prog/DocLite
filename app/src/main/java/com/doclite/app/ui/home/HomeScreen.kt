package com.doclite.app.ui.home

import android.net.Uri
import android.widget.Toast
import kotlinx.coroutines.launch
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import com.doclite.app.ui.components.ExpressiveArrowNudge
import com.doclite.app.ui.components.ExpressiveBlueprintGrid
import com.doclite.app.ui.components.ExpressiveHeroTile
import com.doclite.app.ui.components.ExpressiveNoiseOverlay
import com.doclite.app.ui.components.NudgeArrowDirection
import com.doclite.app.ui.components.ThemeToggleButton
import com.doclite.app.ui.components.liquidGlass
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.doclite.app.BuildConfig
import com.doclite.app.R
import com.doclite.app.labs.ExperimentLabsManager
import com.doclite.app.model.DocumentType
import com.doclite.app.model.RecentDocument
import com.doclite.app.ota.OtaDownloadState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenFile: () -> Unit,
    onDocumentClick: (Uri) -> Unit,
    otaState: OtaDownloadState = OtaDownloadState.Idle,
    onOtaIconClick: () -> Unit = {},
    onShowWhatsNew: () -> Unit = {},
    openLabsTrigger: Int = 0,
    imageToPdfTrigger: Int = 0
) {
    val recents by viewModel.filteredRecents.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    var isSearchExpanded by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showLabsDialog by remember { mutableStateOf(false) }
    var showMarketplacesDialog by remember { mutableStateOf(false) }
    val marketplaces by com.doclite.app.remote.RemoteConfigManager.marketplaces.collectAsState()
    val homeContext = androidx.compose.ui.platform.LocalContext.current
    val homeScope = androidx.compose.runtime.rememberCoroutineScope()
    var imageToPdfProgress by remember { mutableStateOf<String?>(null) }
    val homeImagesSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { outUri ->
        val imgs = com.doclite.app.tools.PendingToolExportStore.imageToPdfUris
        com.doclite.app.tools.PendingToolExportStore.imageToPdfUris = emptyList()
        if (outUri != null && imgs.isNotEmpty()) {
            homeScope.launch {
                try {
                    com.doclite.app.tools.pdf.PdfToolsEngine.imagesToPdf(
                        context = homeContext,
                        imageUris = imgs,
                        targetUri = outUri,
                        onProgress = { c, t -> imageToPdfProgress = "Adding photo $c / $t…" }
                    )
                    val outKb = (com.doclite.app.tools.pdf.PdfToolsEngine.queryFileSize(homeContext, outUri) / 1024L).coerceAtLeast(1)
                    Toast.makeText(homeContext, "Created PDF from ${imgs.size} photos ($outKb KB)", Toast.LENGTH_LONG).show()
                } catch (t: Throwable) {
                    Toast.makeText(homeContext, "Image to PDF failed: ${t.message}", Toast.LENGTH_LONG).show()
                } finally {
                    imageToPdfProgress = null
                }
            }
        }
    }
    val homeImagesPickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            com.doclite.app.tools.PendingToolExportStore.imageToPdfUris = uris
            homeImagesSaveLauncher.launch("DocLite_Photos.pdf")
        }
    }
    androidx.compose.runtime.LaunchedEffect(imageToPdfTrigger) {
        if (imageToPdfTrigger > 0) {
            homeImagesPickLauncher.launch(arrayOf("image/*"))
        }
    }
    var showLabsNudge by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (com.doclite.app.remote.RemoteConfigManager.labsNudgesEnabled &&
            ExperimentLabsManager.shouldShowLabsNudge(homeContext)
        ) {
            showLabsNudge = true
            ExperimentLabsManager.recordLabsNudgeShown(homeContext)
        }
    }
    androidx.compose.runtime.LaunchedEffect(openLabsTrigger) {
        if (openLabsTrigger > 0) {
            showLabsDialog = true
            showLabsNudge = false
            ExperimentLabsManager.markLabsUsed(homeContext)
        }
    }

    val isDarkHome = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    Box(modifier = Modifier.fillMaxSize()) {
        if (isDarkHome) {
            // Black & Dark Purple gradient with Gaussian blur for Dark Mode
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF040308),
                                Color(0xFF160828),
                                Color(0xFF0A0514),
                                Color(0xFF030206)
                            )
                        )
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(64.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 60.dp, y = (-40).dp)
                            .size(320.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF5B21B6).copy(alpha = 0.48f),
                                        Color(0xFF3B0764).copy(alpha = 0.22f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset(x = (-70).dp, y = 60.dp)
                            .size(340.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF4C1D95).copy(alpha = 0.42f),
                                        Color(0xFF2E1065).copy(alpha = 0.18f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }
                ExpressiveNoiseOverlay(alpha = 0.06f)
            }
        }

        Scaffold(
            containerColor = if (isDarkHome) Color.Transparent else MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExpressiveHeroTile(
                            size = 38.dp,
                            bgColor = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(13.dp),
                            icon = Icons.Default.Description,
                            iconTint = MaterialTheme.colorScheme.onPrimary,
                            useScallopBadge = true
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "DocLite",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                            Text(
                                text = "Zero RAM • Offline • Private",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = {
                        if (isSearchExpanded) {
                            viewModel.searchQuery.value = ""
                        }
                        isSearchExpanded = !isSearchExpanded
                    }) {
                        Icon(
                            imageVector = if (isSearchExpanded) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = if (isSearchExpanded) "Close Search" else "Search Recents"
                        )
                    }
                    ThemeToggleButton()
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More Options"
                            )
                        }
                        MaterialTheme(
                            shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(24.dp))
                        ) {
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false },
                                modifier = Modifier
                                    .width(248.dp)
                                    .liquidGlass(shape = RoundedCornerShape(24.dp), elevation = 14.dp)
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                            ) {
                            val activeLabsCount = listOf(
                                ExperimentLabsManager.dualDocumentModeEnabled,
                                ExperimentLabsManager.adaptiveReadingModeEnabled,
                                ExperimentLabsManager.smartRecoveryEnabled
                            ).count { it }
                            DropdownMenuItem(
                                text = {
                                    ExpressiveMenuRowContent(
                                        icon = Icons.Default.Science,
                                        badgeColor = Color(0xFF34A853),
                                        badgeShape = CircleShape,
                                        useScallop = true,
                                        title = "Experiment Labs",
                                        subtitle = "$activeLabsCount/3 features active"
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showLabsDialog = true
                                    showLabsNudge = false
                                    ExperimentLabsManager.markLabsUsed(homeContext)
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    ExpressiveMenuRowContent(
                                        icon = Icons.Default.AutoAwesome,
                                        badgeColor = Color(0xFF4285F4),
                                        badgeShape = RoundedCornerShape(12.dp),
                                        useScallop = true,
                                        title = "What's New",
                                        subtitle = "v${com.doclite.app.ota.AppVersionHelper.getVersionName(homeContext)} highlights"
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onShowWhatsNew()
                                }
                            )
                            if (recents.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = {
                                        ExpressiveMenuRowContent(
                                            icon = Icons.Default.DeleteSweep,
                                            badgeColor = Color(0xFFE53935),
                                            badgeShape = CircleShape,
                                            useScallop = false,
                                            title = "Clear Recents",
                                            subtitle = "Remove saved shortcuts"
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        showClearConfirm = true
                                    }
                                )
                            }
                            if (marketplaces.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = {
                                        ExpressiveMenuRowContent(
                                            icon = Icons.Default.Storefront,
                                            badgeColor = Color(0xFF10B981),
                                            badgeShape = CircleShape,
                                            useScallop = true,
                                            title = "Marketplaces & Rate Us",
                                            subtitle = "${marketplaces.size} official store${if (marketplaces.size == 1) "" else "s"}"
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        showMarketplacesDialog = true
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    ExpressiveMenuRowContent(
                                        icon = Icons.Default.Info,
                                        badgeColor = Color(0xFF5E6AD2),
                                        badgeShape = RoundedCornerShape(12.dp),
                                        useScallop = false,
                                        title = "About DocLite",
                                        subtitle = "Zero-RAM • Offline • Private"
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showAboutDialog = true
                                }
                            )
                        }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isDarkHome) Color.Transparent else MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            if (otaState is OtaDownloadState.UpdateAvailable ||
                otaState is OtaDownloadState.Downloading ||
                otaState is OtaDownloadState.ReadyToInstall
            ) {
                LiquidGlassOtaButton(
                    otaState = otaState,
                    onClick = onOtaIconClick
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search Input if expanded
            if (isSearchExpanded) {
                TextField(
                    value = searchQuery,
                    onValueChange = { viewModel.searchQuery.value = it },
                    placeholder = { Text("Search recent documents...") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = {
                            viewModel.searchQuery.value = ""
                            isSearchExpanded = false
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Close search")
                        }
                    },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            // M3 Expressive Blueprint Hero "Open Document" Card
            ExpressiveHomeHeroCard(
                onOpenFile = onOpenFile,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )

            // Compact Bento Grid Image to PDF Card Banner right under Open Document banner
            Surface(
                onClick = { homeImagesPickLauncher.launch(arrayOf("image/*")) },
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF0EA5E9).copy(alpha = if (isDarkHome) 0.14f else 0.09f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    Color(0xFF0EA5E9).copy(alpha = if (isDarkHome) 0.30f else 0.24f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    ExpressiveBlueprintGrid(
                        lineColor = Color(0xFF0EA5E9).copy(alpha = if (isDarkHome) 0.07f else 0.06f),
                        modifier = Modifier.matchParentSize()
                    )
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawCircle(
                            color = Color(0xFF0EA5E9).copy(alpha = 0.10f),
                            radius = 48.dp.toPx(),
                            center = androidx.compose.ui.geometry.Offset(size.width * 0.94f, size.height * 0.85f)
                        )
                        drawCircle(
                            color = Color(0xFF38BDF8).copy(alpha = 0.18f),
                            radius = 26.dp.toPx(),
                            center = androidx.compose.ui.geometry.Offset(size.width * 0.86f, size.height * 0.18f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ExpressiveHeroTile(
                            size = 42.dp,
                            bgColor = Color(0xFF0EA5E9),
                            shape = CircleShape,
                            icon = Icons.Default.Collections,
                            iconTint = Color.White,
                            useScallopBadge = true
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF0EA5E9).copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "TOOL • BETA",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkHome) Color(0xFF7DD3FC) else Color(0xFF0284C7),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "Image to PDF",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkHome) Color(0xFFF1F5F9) else Color(0xFF0F172A)
                            )
                            Text(
                                text = "Combine photos into a clean PDF",
                                fontSize = 11.5.sp,
                                color = if (isDarkHome) Color(0xFF94A3B8) else Color(0xFF475569)
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0EA5E9)
                        ) {
                            Text(
                                text = "Create",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // M3 Expressive Pill Filter Chips Bar
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    ExpressiveFilterPill(
                        label = "All",
                        selected = selectedFilter == null,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { viewModel.selectedFilter.value = null }
                    )
                }
                item {
                    ExpressiveFilterPill(
                        label = "PDF",
                        selected = selectedFilter == DocumentType.PDF,
                        accent = Color(0xFFE53935),
                        onClick = { viewModel.selectedFilter.value = DocumentType.PDF }
                    )
                }
                item {
                    ExpressiveFilterPill(
                        label = "Word",
                        selected = selectedFilter == DocumentType.WORD,
                        accent = Color(0xFF4285F4),
                        onClick = { viewModel.selectedFilter.value = DocumentType.WORD }
                    )
                }
                item {
                    ExpressiveFilterPill(
                        label = "Excel",
                        selected = selectedFilter == DocumentType.EXCEL,
                        accent = Color(0xFF34A853),
                        onClick = { viewModel.selectedFilter.value = DocumentType.EXCEL }
                    )
                }
                item {
                    ExpressiveFilterPill(
                        label = "PowerPoint",
                        selected = selectedFilter == DocumentType.POWERPOINT,
                        accent = Color(0xFFFB8C00),
                        onClick = { viewModel.selectedFilter.value = DocumentType.POWERPOINT }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Recent Documents Section Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExpressiveHeroTile(
                        size = 30.dp,
                        bgColor = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                        icon = Icons.Default.History,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        useScallopBadge = true
                    )
                    Text(
                        text = "Recent Documents",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Surface(
                    shape = CircleShape,
                    modifier = Modifier.liquidGlass(shape = CircleShape, elevation = 2.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = "${recents.size} ${if (recents.size == 1) "file" else "files"}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                    )
                }
            }

            if (recents.isEmpty()) {
                val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.35f else 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            ExpressiveBlueprintGrid(
                                lineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f),
                                modifier = Modifier.matchParentSize()
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                ExpressiveHeroTile(
                                    size = 64.dp,
                                    bgColor = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CircleShape,
                                    icon = Icons.Default.FolderOpen,
                                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    useScallopBadge = true
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = if (searchQuery.isNotBlank() || selectedFilter != null) {
                                        "No matching documents found"
                                    } else {
                                        "No recent documents yet"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tap Browse Files above to open PDF, Word, Excel, or PowerPoint files offline.",
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(recents, key = { it.uriString }) { doc ->
                        RecentDocumentCard(
                            document = doc,
                            onClick = { onDocumentClick(Uri.parse(doc.uriString)) },
                            onTogglePin = { viewModel.togglePin(doc.uriString) },
                            onDelete = { viewModel.removeRecent(doc.uriString) }
                        )
                    }
                }
            }
        }
    }

    if (imageToPdfProgress != null) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Creating PDF") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Text(imageToPdfProgress ?: "")
                }
            },
            confirmButton = {}
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            modifier = Modifier.liquidGlass(shape = RoundedCornerShape(22.dp), elevation = 12.dp),
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            title = { Text("Clear Recent Documents?") },
            text = { Text("This will remove all recent document shortcuts from DocLite. Your original files will not be deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAllRecents()
                    showClearConfirm = false
                }) {
                    Text("Clear All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAboutDialog) {
        AboutDocLiteScreen(onDismiss = { showAboutDialog = false })
    }

    if (showLabsDialog) {
        ExperimentLabsDialog(onDismiss = { showLabsDialog = false })
    }

    if (showMarketplacesDialog && marketplaces.isNotEmpty()) {
        com.doclite.app.ui.remote.MarketplacesDialog(
            stores = marketplaces,
            onDismiss = { showMarketplacesDialog = false }
        )
    }

    if (showLabsNudge && !showMoreMenu && !showLabsDialog && !showAboutDialog && !showClearConfirm && !showMarketplacesDialog) {
        ExpressiveArrowNudge(
            message = "Check out our new Experimental Labs",
            icon = Icons.Default.Science,
            accent = Color(0xFF34A853),
            arrowDirection = NudgeArrowDirection.TOP_RIGHT,
            onAction = {
                showLabsNudge = false
                ExperimentLabsManager.markLabsUsed(homeContext)
                showLabsDialog = true
            },
            onDismiss = { showLabsNudge = false },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 56.dp, end = 12.dp)
        )
    }
    }
}

@Composable
private fun ExpressiveHomeHeroCard(
    onOpenFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val gradientColors = if (isDark) {
        listOf(Color(0xFF0E2921), Color(0xFF13333E), Color(0xFF1A2644))
    } else {
        listOf(Color(0xFFD6FAE1), Color(0xFFCDEEFF), Color(0xFFE5DEFF))
    }
    val inkColor = if (isDark) Color(0xFFC4F7D8) else Color(0xFF0E4A3E)
    val subInk = inkColor.copy(alpha = 0.78f)
    val gridColor = if (isDark) Color.White.copy(alpha = 0.055f) else inkColor.copy(alpha = 0.08f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable { onOpenFile() },
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientColors))
        ) {
            ExpressiveBlueprintGrid(
                lineColor = gridColor,
                modifier = Modifier.matchParentSize()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Open any\ndocument",
                        fontSize = 22.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = inkColor
                    )
                    Text(
                        text = "PDF • Word • Excel • PPT",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = subInk
                    )
                    Button(
                        onClick = onOpenFile,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) Color(0xFF34A853) else Color(0xFF0B5D3B),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Browse Files",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                // Compact M3 Expressive 2x2 Format Tile Cluster
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveHeroTile(
                            size = 44.dp,
                            bgColor = Color(0xFFE53935),
                            shape = CircleShape,
                            icon = Icons.Default.PictureAsPdf,
                            iconTint = Color.White,
                            rotation = -6f,
                            useScallopBadge = true
                        )
                        ExpressiveHeroTile(
                            size = 44.dp,
                            bgColor = Color(0xFF4285F4),
                            shape = RoundedCornerShape(14.dp),
                            icon = Icons.Default.Description,
                            iconTint = Color.White,
                            rotation = 6f,
                            useScallopBadge = false
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveHeroTile(
                            size = 44.dp,
                            bgColor = Color(0xFF34A853),
                            shape = RoundedCornerShape(14.dp),
                            icon = Icons.Default.TableChart,
                            iconTint = Color.White,
                            rotation = 5f,
                            useScallopBadge = true
                        )
                        ExpressiveHeroTile(
                            size = 44.dp,
                            bgColor = Color(0xFFFB8C00),
                            shape = CircleShape,
                            icon = Icons.Default.Slideshow,
                            iconTint = Color.White,
                            rotation = -5f,
                            useScallopBadge = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveFilterPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) accent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White else accent)
            )
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExpressiveMenuRowContent(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badgeColor: Color,
    badgeShape: androidx.compose.ui.graphics.Shape,
    useScallop: Boolean,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(vertical = 2.dp)
    ) {
        ExpressiveHeroTile(
            size = 34.dp,
            bgColor = badgeColor,
            shape = badgeShape,
            icon = icon,
            iconTint = Color.White,
            useScallopBadge = useScallop
        )
        Column {
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecentDocumentCard(
    document: RecentDocument,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val (badgeColor, badgeShape, badgeIcon, useScallop) = when (document.documentType) {
        DocumentType.PDF -> QuadTuple(Color(0xFFE53935), CircleShape, Icons.Default.PictureAsPdf, true)
        DocumentType.WORD -> QuadTuple(Color(0xFF4285F4), RoundedCornerShape(15.dp), Icons.Default.Description, false)
        DocumentType.EXCEL -> QuadTuple(Color(0xFF34A853), CircleShape, Icons.Default.TableChart, true)
        DocumentType.POWERPOINT -> QuadTuple(Color(0xFFFB8C00), RoundedCornerShape(15.dp), Icons.Default.Slideshow, false)
        else -> QuadTuple(Color(0xFF5E6AD2), CircleShape, Icons.AutoMirrored.Filled.Article, false)
    }

    val cardTint = Brush.horizontalGradient(
        colors = listOf(
            badgeColor.copy(alpha = if (isDark) 0.11f else 0.08f),
            MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.72f else 0.85f)
        )
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(22.dp), elevation = 5.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardTint)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // M3 Expressive Shape Badge
            ExpressiveHeroTile(
                size = 46.dp,
                bgColor = badgeColor,
                shape = badgeShape,
                icon = badgeIcon,
                iconTint = Color.White,
                useScallopBadge = useScallop
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(5.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = badgeColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = document.documentType.displayName,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = document.formattedSize,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    if (document.isPinned) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = "Pinned",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Soft Liquid Glass Pin & Delete Pill Buttons
            Surface(
                shape = CircleShape,
                color = if (document.isPinned) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                },
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable { onTogglePin() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (document.isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (document.isPinned) "Unpin" else "Pin",
                        tint = if (document.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable { onDelete() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Remove from recents",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

private data class QuadTuple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun AboutDocLiteDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.liquidGlass(shape = RoundedCornerShape(22.dp), elevation = 12.dp),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = Color(0xFF10B981),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("DocLite Architecture")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val aboutVer = com.doclite.app.ota.AppVersionHelper.getVersionName(androidx.compose.ui.platform.LocalContext.current)
                Text(
                    text = "DocLite v$aboutVer",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = "• Zero Internet Permission: The app physically cannot make network requests or leak data.\n" +
                            "• Zero Tracking / Ads: No analytics, tracking IDs, or advertisements.\n" +
                            "• Ultra-Low RAM: Streaming parsers and recycled bitmaps ensure minimal memory usage.\n" +
                            "• Ultra-Low Storage: Pure built-in Android rendering with no bloated 40MB libraries.\n" +
                            "• Universal Document Support: PDF, Word (.docx), Excel (.xlsx, .csv), and PowerPoint (.pptx).",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Got it")
            }
        }
    )
}

@Composable
private fun ExperimentLabsDialog(onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val heroGradient = if (isDark) {
        listOf(Color(0xFF0E2921), Color(0xFF12372C), Color(0xFF14313D))
    } else {
        listOf(Color(0xFFD8FBE1), Color(0xFFC5F6D6), Color(0xFFD5F0FF))
    }
    val heroInk = if (isDark) Color(0xFFB7F7CE) else Color(0xFF0B5D3B)
    val gridColor = if (isDark) Color.White.copy(alpha = 0.06f) else heroInk.copy(alpha = 0.08f)

    val activeCount = listOf(
        ExperimentLabsManager.dualDocumentModeEnabled,
        ExperimentLabsManager.adaptiveReadingModeEnabled,
        ExperimentLabsManager.smartRecoveryEnabled
    ).count { it }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .liquidGlass(shape = RoundedCornerShape(28.dp), elevation = 16.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // M3 Expressive Blueprint Hero Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                        .background(Brush.linearGradient(heroGradient))
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                ) {
                    ExpressiveBlueprintGrid(lineColor = gridColor)

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = heroInk.copy(alpha = 0.14f)
                            ) {
                                val labsCtx = androidx.compose.ui.platform.LocalContext.current
                                Text(
                                    text = "$activeCount/3 ACTIVE • v${com.doclite.app.ota.AppVersionHelper.getVersionName(labsCtx)}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = heroInk,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = "Experiment Labs",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = heroInk
                            )
                            Text(
                                text = "Toggle experimental offline features",
                                fontSize = 12.sp,
                                color = heroInk.copy(alpha = 0.8f)
                            )
                        }

                        ExpressiveHeroTile(
                            size = 64.dp,
                            bgColor = Color(0xFF34A853),
                            shape = RoundedCornerShape(20.dp),
                            icon = Icons.Default.Science,
                            iconTint = Color.White,
                            rotation = -6f,
                            useScallopBadge = true
                        )
                    }
                }

                // Soft Liquid Glass Lab Toggle Cards
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LabToggleRow(
                        icon = Icons.Default.ViewAgenda,
                        accent = Color(0xFF4285F4),
                        badgeShape = RoundedCornerShape(13.dp),
                        useScallop = false,
                        title = "Dual Document Mode",
                        subtitle = "View two documents side-by-side in adjustable split tiles",
                        checked = ExperimentLabsManager.dualDocumentModeEnabled,
                        onCheckedChange = { ExperimentLabsManager.setDualDocumentMode(context, it) }
                    )
                    LabToggleRow(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        accent = Color(0xFF34A853),
                        badgeShape = CircleShape,
                        useScallop = true,
                        title = "Adaptive Reading Mode",
                        subtitle = "Eye-comfort reader styling for DOCX & TXT without editing files",
                        checked = ExperimentLabsManager.adaptiveReadingModeEnabled,
                        onCheckedChange = { ExperimentLabsManager.setAdaptiveReadingMode(context, it) }
                    )
                    LabToggleRow(
                        icon = Icons.Default.HealthAndSafety,
                        accent = Color(0xFFFB8C00),
                        badgeShape = RoundedCornerShape(13.dp),
                        useScallop = true,
                        title = "Smart Document Recovery",
                        subtitle = "Magic-byte detection & formatted rescue for damaged files",
                        checked = ExperimentLabsManager.smartRecoveryEnabled,
                        onCheckedChange = { ExperimentLabsManager.setSmartRecovery(context, it) }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0B5D3B),
                            contentColor = Color.White
                        )
                    ) {
                        Text("Done", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LabToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    badgeShape: androidx.compose.ui.graphics.Shape,
    useScallop: Boolean,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(20.dp), elevation = 4.dp),
        color = if (checked) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f),
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ExpressiveHeroTile(
                size = 40.dp,
                bgColor = if (checked) accent else accent.copy(alpha = 0.45f),
                shape = badgeShape,
                icon = icon,
                iconTint = Color.White,
                useScallopBadge = useScallop
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    lineHeight = 14.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun LiquidGlassOtaButton(
    otaState: OtaDownloadState,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "otaPressScale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "otaLiquidOrb")
    val rimAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "otaRimAngle"
    )
    val arrowFloatY by infiniteTransition.animateFloat(
        initialValue = -2f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "otaArrowFloat"
    )

    val pillShape = RoundedCornerShape(28.dp)
    val labelText = when (otaState) {
        is OtaDownloadState.Downloading -> "${otaState.progressPercent}%"
        is OtaDownloadState.ReadyToInstall -> "Install"
        else -> "Update"
    }
    val icon = when (otaState) {
        is OtaDownloadState.Downloading -> Icons.Default.CloudDownload
        is OtaDownloadState.ReadyToInstall -> Icons.Default.InstallMobile
        else -> Icons.Default.Download
    }
    val accentColor = when (otaState) {
        is OtaDownloadState.ReadyToInstall -> Color(0xFF34A853)
        else -> Color(0xFF38BDF8)
    }

    Box(
        modifier = Modifier
            .scale(pressScale)
            .liquidGlass(shape = pillShape, elevation = 14.dp)
            .clip(pillShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF0EA5E9).copy(alpha = 0.28f),
                        Color(0xFF2563EB).copy(alpha = 0.22f),
                        Color(0xFF10B981).copy(alpha = 0.20f)
                    )
                )
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(36.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    rotate(rimAngle) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color(0xFF4285F4),
                                    Color(0xFF38BDF8),
                                    Color(0xFF34A853),
                                    Color(0xFFFBBC05),
                                    Color(0xFF4285F4)
                                )
                            ),
                            style = Stroke(width = 2.4.dp.toPx())
                        )
                    }
                    drawCircle(
                        color = accentColor.copy(alpha = 0.16f),
                        radius = size.minDimension / 2.3f
                    )
                }
                Icon(
                    imageVector = icon,
                    contentDescription = "Download Update",
                    tint = Color.White,
                    modifier = Modifier
                        .size(20.dp)
                        .offset(y = if (otaState is OtaDownloadState.ReadyToInstall) 0.dp else arrowFloatY.dp)
                )
            }

            Column {
                Text(
                    text = labelText,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    text = when (otaState) {
                        is OtaDownloadState.UpdateAvailable -> "v${otaState.release.versionName}"
                        is OtaDownloadState.Downloading -> "Downloading"
                        is OtaDownloadState.ReadyToInstall -> "Tap to apply"
                        else -> ""
                    },
                    color = accentColor,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.sp
                )
            }
        }
    }
}


