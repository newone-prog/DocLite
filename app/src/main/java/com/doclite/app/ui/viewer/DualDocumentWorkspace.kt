package com.doclite.app.ui.viewer

import android.app.Application
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doclite.app.labs.ExperimentLabsManager
import com.doclite.app.model.DocumentType
import com.doclite.app.ui.theme.ThemeManager

@Composable
fun DualDocumentWorkspace(
    uris: List<Uri>,
    primaryViewModel: ViewerViewModel,
    onAddDocument: () -> Unit,
    onClosePane: (Int) -> Unit,
    onBack: () -> Unit
) {
    if (uris.isEmpty()) return

    if (uris.size == 1) {
        ViewerScreen(
            uri = uris.first(),
            viewModel = primaryViewModel,
            onBack = onBack,
            onAddSplitDocument = if (ExperimentLabsManager.dualDocumentModeEnabled) onAddDocument else null
        )
        return
    }

    val context = LocalContext.current
    val application = context.applicationContext as Application
    val isDark = ThemeManager.isDarkMode.value
    var isVerticalSplit by remember { mutableStateOf(true) }

    val weights = remember { mutableStateListOf<Float>() }
    LaunchedEffect(uris.size) {
        weights.clear()
        val even = 1f / uris.size.coerceAtLeast(1)
        repeat(uris.size) { weights.add(even) }
    }
    if (weights.size != uris.size) {
        weights.clear()
        val even = 1f / uris.size.coerceAtLeast(1)
        repeat(uris.size) { weights.add(even) }
    }

    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val workspaceBg = if (isDark) Color(0xFF0F172A) else Color(0xFFF1F5F9)
    val barBg = if (isDark) Color(0xFF1E293B) else Color(0xFFFFFFFF)
    val barContent = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = workspaceBg,
        contentColor = barContent
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Dual Document Workspace Top Bar
            Surface(
                color = barBg,
                contentColor = barContent,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = statusBarPadding)
                        .height(48.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Close Dual Mode"
                        )
                    }
                    Text(
                        text = "Dual Document (${uris.size}/3)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = { isVerticalSplit = !isVerticalSplit }) {
                        Icon(
                            imageVector = if (isVerticalSplit) Icons.Default.ViewColumn else Icons.Default.ViewAgenda,
                            contentDescription = if (isVerticalSplit) "Switch to Side-by-Side" else "Switch to Stacked"
                        )
                    }
                    if (uris.size < 3) {
                        IconButton(onClick = onAddDocument) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Document Tile"
                            )
                        }
                    }
                }
            }

            // Resizable Split Tiles
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(6.dp)
            ) {
                val density = LocalDensity.current
                val totalAxisPx = with(density) {
                    if (isVerticalSplit) maxHeight.toPx() else maxWidth.toPx()
                }.coerceAtLeast(1f)

                if (isVerticalSplit) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        uris.forEachIndexed { index, tileUri ->
                            val tileVm = if (index == 0) {
                                primaryViewModel
                            } else {
                                remember(tileUri) { ViewerViewModel(application) }
                            }
                            val tileWeight = weights.getOrElse(index) { 1f / uris.size }.coerceAtLeast(0.15f)

                            SplitDocumentTile(
                                uri = tileUri,
                                viewModel = tileVm,
                                isDark = isDark,
                                onClose = { onClosePane(index) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(tileWeight)
                            )

                            if (index < uris.lastIndex) {
                                SplitDividerHandle(
                                    isVertical = true,
                                    isDark = isDark,
                                    onDragDelta = { deltaPx ->
                                        val deltaRatio = deltaPx / totalAxisPx
                                        val first = weights[index]
                                        val second = weights[index + 1]
                                        val pairSum = first + second
                                        val newFirst = (first + deltaRatio).coerceIn(0.18f, (pairSum - 0.18f).coerceAtLeast(0.18f))
                                        weights[index] = newFirst
                                        weights[index + 1] = (pairSum - newFirst).coerceAtLeast(0.18f)
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Row(modifier = Modifier.fillMaxSize()) {
                        uris.forEachIndexed { index, tileUri ->
                            val tileVm = if (index == 0) {
                                primaryViewModel
                            } else {
                                remember(tileUri) { ViewerViewModel(application) }
                            }
                            val tileWeight = weights.getOrElse(index) { 1f / uris.size }.coerceAtLeast(0.15f)

                            SplitDocumentTile(
                                uri = tileUri,
                                viewModel = tileVm,
                                isDark = isDark,
                                onClose = { onClosePane(index) },
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(tileWeight)
                            )

                            if (index < uris.lastIndex) {
                                SplitDividerHandle(
                                    isVertical = false,
                                    isDark = isDark,
                                    onDragDelta = { deltaPx ->
                                        val deltaRatio = deltaPx / totalAxisPx
                                        val first = weights[index]
                                        val second = weights[index + 1]
                                        val pairSum = first + second
                                        val newFirst = (first + deltaRatio).coerceIn(0.18f, (pairSum - 0.18f).coerceAtLeast(0.18f))
                                        weights[index] = newFirst
                                        weights[index + 1] = (pairSum - newFirst).coerceAtLeast(0.18f)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitDocumentTile(
    uri: Uri,
    viewModel: ViewerViewModel,
    isDark: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metadata by viewModel.metadata.collectAsState()
    val headerBg = if (isDark) Color(0xFF1E293B) else Color(0xFFE2E8F0)
    val headerContent = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        contentColor = headerContent,
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact Tile Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val badgeColor = metadata?.type?.badgeColor ?: Color(0xFF64748B)
                val badgeText = when (metadata?.type) {
                    DocumentType.PDF -> "PDF"
                    DocumentType.WORD -> "DOC"
                    DocumentType.EXCEL -> "XLS"
                    DocumentType.POWERPOINT -> "PPT"
                    DocumentType.TEXT -> "TXT"
                    else -> "DOC"
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(badgeColor.copy(alpha = 0.18f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = badgeColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = metadata?.name ?: uri.lastPathSegment ?: "Document",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close tile",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                ViewerScreen(
                    uri = uri,
                    viewModel = viewModel,
                    onBack = onClose,
                    hideTopBar = true
                )
            }
        }
    }
}

@Composable
private fun SplitDividerHandle(
    isVertical: Boolean,
    isDark: Boolean,
    onDragDelta: (Float) -> Unit
) {
    val pillColor = if (isDark) Color(0xFF475569) else Color(0xFF94A3B8)
    Box(
        modifier = Modifier
            .then(
                if (isVertical) {
                    Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                } else {
                    Modifier
                        .fillMaxHeight()
                        .width(14.dp)
                }
            )
            .pointerInput(isVertical) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragDelta(if (isVertical) dragAmount.y else dragAmount.x)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(pillColor)
                .then(
                    if (isVertical) {
                        Modifier
                            .width(44.dp)
                            .height(4.dp)
                    } else {
                        Modifier
                            .width(4.dp)
                            .height(44.dp)
                    }
                )
        )
    }
}
