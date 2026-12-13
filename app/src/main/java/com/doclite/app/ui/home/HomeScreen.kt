package com.doclite.app.ui.home

import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import com.doclite.app.ui.components.LiquidGlassButton
import com.doclite.app.ui.components.ThemeToggleButton
import com.doclite.app.ui.components.liquidGlass
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    openLabsTrigger: Int = 0
) {
    val recents by viewModel.filteredRecents.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    var isSearchExpanded by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showLabsDialog by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(openLabsTrigger) {
        if (openLabsTrigger > 0) {
            showLabsDialog = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "DocLite",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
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
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            val activeLabsCount = listOf(
                                ExperimentLabsManager.dualDocumentModeEnabled,
                                ExperimentLabsManager.adaptiveReadingModeEnabled,
                                ExperimentLabsManager.smartRecoveryEnabled
                            ).count { it }
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Experiment Labs", fontWeight = FontWeight.Medium)
                                        Text(
                                            text = "$activeLabsCount/3 beta features active",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Science,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showLabsDialog = true
                                }
                            )
                            if (recents.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("Clear Recents") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.DeleteSweep,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        showClearConfirm = true
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("What's New") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onShowWhatsNew()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("About DocLite") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showAboutDialog = true
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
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

            // Big Primary "Open File" Hero Button with Liquid Glass styling
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                LiquidGlassButton(
                    onClick = onOpenFile,
                    icon = Icons.Default.FolderOpen,
                    text = "Open Document"
                )
            }

            // Filter Chips Bar
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { viewModel.selectedFilter.value = null },
                        label = { Text("All") }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == DocumentType.PDF,
                        onClick = { viewModel.selectedFilter.value = DocumentType.PDF },
                        label = { Text("PDF") }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == DocumentType.WORD,
                        onClick = { viewModel.selectedFilter.value = DocumentType.WORD },
                        label = { Text("Word") }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == DocumentType.EXCEL,
                        onClick = { viewModel.selectedFilter.value = DocumentType.EXCEL },
                        label = { Text("Excel") }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == DocumentType.POWERPOINT,
                        onClick = { viewModel.selectedFilter.value = DocumentType.POWERPOINT },
                        label = { Text("PowerPoint") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Recent Documents Section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Documents",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${recents.size} files",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (recents.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (searchQuery.isNotBlank() || selectedFilter != null) "No matching documents found" else "No recent documents",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap 'Open Document' to view PDF, Word, Excel, or PowerPoint files",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.outline,
                            lineHeight = 18.sp
                        )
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
        AboutDocLiteDialog(onDismiss = { showAboutDialog = false })
    }

    if (showLabsDialog) {
        ExperimentLabsDialog(onDismiss = { showLabsDialog = false })
    }
}

@Composable
private fun RecentDocumentCard(
    document: RecentDocument,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(14.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Format Icon Badge
            Icon(
                painter = painterResource(id = document.documentType.iconRes),
                contentDescription = document.documentType.displayName,
                tint = Color.Unspecified,
                modifier = Modifier.size(38.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = document.formattedSize,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = " • ",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = document.documentType.displayName,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            IconButton(onClick = onTogglePin) {
                Icon(
                    imageVector = if (document.isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (document.isPinned) "Unpin" else "Pin",
                    tint = if (document.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Remove from recents",
                    tint = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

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
                Text(
                    text = "DocLite v${BuildConfig.VERSION_NAME}",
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
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.liquidGlass(shape = RoundedCornerShape(22.dp), elevation = 12.dp),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Science,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Experiment Labs", fontWeight = FontWeight.Bold)
                    Text(
                        "Beta features tested before OTA release",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LabToggleRow(
                    title = "Dual Document Mode",
                    subtitle = "Open & view multiple documents side-by-side in adjustable split tiles",
                    checked = ExperimentLabsManager.dualDocumentModeEnabled,
                    onCheckedChange = { ExperimentLabsManager.setDualDocumentMode(context, it) }
                )
                LabToggleRow(
                    title = "Adaptive Reading Mode",
                    subtitle = "Eye-comfort reader styling for DOCX & TXT (font, spacing, colors) without editing files",
                    checked = ExperimentLabsManager.adaptiveReadingModeEnabled,
                    onCheckedChange = { ExperimentLabsManager.setAdaptiveReadingMode(context, it) }
                )
                LabToggleRow(
                    title = "Smart Document Recovery",
                    subtitle = "Magic-byte format detection & partial text/image/table rescue for damaged files",
                    checked = ExperimentLabsManager.smartRecoveryEnabled,
                    onCheckedChange = { ExperimentLabsManager.setSmartRecovery(context, it) }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
private fun LabToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, fontSize = 11.sp, lineHeight = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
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


