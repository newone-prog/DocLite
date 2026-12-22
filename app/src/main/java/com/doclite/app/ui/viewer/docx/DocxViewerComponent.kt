package com.doclite.app.ui.viewer.docx

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material3.Divider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doclite.app.labs.ExperimentLabsManager
import com.doclite.app.model.TableCell
import com.doclite.app.model.TableRow
import com.doclite.app.model.WordAlignment
import com.doclite.app.model.WordDocumentModel
import com.doclite.app.model.WordElement
import com.doclite.app.model.WordRun
import com.doclite.app.ui.components.NativeChartComponent
import com.doclite.app.ui.components.ExpressiveArrowNudge
import com.doclite.app.ui.components.ExpressiveBlueprintGrid
import com.doclite.app.ui.components.ExpressiveHeroTile
import com.doclite.app.ui.components.NudgeArrowDirection
import com.doclite.app.ui.components.ZoomableBox
import com.doclite.app.ui.components.liquidGlass
import kotlinx.coroutines.launch

enum class ReaderFontStyle(val label: String, val family: FontFamily) {
    SANS("Sans", FontFamily.SansSerif),
    SERIF("Serif", FontFamily.Serif),
    MONO("Mono", FontFamily.Monospace)
}

data class AdaptiveReadingSettings(
    val enabled: Boolean = false,
    val fontSizeSp: Float = 17f,
    val fontStyle: ReaderFontStyle = ReaderFontStyle.SERIF,
    val alignment: WordAlignment? = null,
    val forceBold: Boolean = false,
    val fontColor: Color? = null,
    val backgroundColor: Color? = null
)

@Composable
fun DocxViewerComponent(
    document: WordDocumentModel,
    searchQuery: String = "",
    activeMatchIndex: Int = 0,
    onMatchCountChanged: (Int) -> Unit = {},
    readerToggleTrigger: Int = 0,
    showFloatingReaderButton: Boolean = true,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var isDocxZoomed by remember { mutableStateOf(false) }
    var readerSettings by remember { mutableStateOf(AdaptiveReadingSettings()) }
    var showReaderControls by remember { mutableStateOf(false) }

    val triggerContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(readerToggleTrigger) {
        if (readerToggleTrigger > 0) {
            ExperimentLabsManager.markReaderUsed(triggerContext)
            if (!readerSettings.enabled) {
                readerSettings = readerSettings.copy(enabled = true)
                showReaderControls = true
            } else {
                showReaderControls = !showReaderControls
            }
        }
    }

    val matchingElementIndices = remember(document, searchQuery) {
        if (searchQuery.isBlank()) {
            emptyList()
        } else {
            document.elements.mapIndexedNotNull { idx, el ->
                val matches = when (el) {
                    is WordElement.Paragraph -> el.fullText.contains(searchQuery, ignoreCase = true)
                    is WordElement.Table -> el.rows.any { row ->
                        row.cells.any { cell -> cell.text.contains(searchQuery, ignoreCase = true) }
                    }
                    is WordElement.FormulaBlock -> el.formulaText.contains(searchQuery, ignoreCase = true)
                    else -> false
                }
                if (matches) idx else null
            }
        }
    }

    LaunchedEffect(matchingElementIndices) {
        onMatchCountChanged(matchingElementIndices.size)
    }

    LaunchedEffect(matchingElementIndices, activeMatchIndex) {
        val targetItemIndex = matchingElementIndices.getOrNull(activeMatchIndex)
        if (targetItemIndex != null) {
            listState.animateScrollToItem(targetItemIndex)
        }
    }

    val activeBgColor = if (readerSettings.enabled && readerSettings.backgroundColor != null) {
        readerSettings.backgroundColor!!
    } else {
        MaterialTheme.colorScheme.background
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = activeBgColor
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            ZoomableBox(
                modifier = Modifier.fillMaxSize(),
                minScale = 1.0f,
                maxScale = 3.5f,
                doubleTapScale = 2.0f,
                onScaleChanged = { scale ->
                    isDocxZoomed = scale > 1.02f
                },
                onScrollY = { deltaY ->
                    listState.dispatchRawDelta(deltaY)
                }
            ) {
                SelectionContainer {
                    LazyColumn(
                        state = listState,
                        userScrollEnabled = !isDocxZoomed,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(document.elements) { _, element ->
                            when (element) {
                                is WordElement.Paragraph -> {
                                    val topPad = element.spacing.spaceBeforePt.coerceIn(0f, 32f).dp
                                    val bottomPad = element.spacing.spaceAfterPt.coerceIn(2f, 32f).dp
                                    val leftPad = element.spacing.marginLeftPt.coerceIn(0f, 64f).dp
                                    WordParagraphItem(
                                        paragraph = element,
                                        searchQuery = searchQuery,
                                        readerSettings = readerSettings,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = leftPad, top = topPad, bottom = bottomPad)
                                    )
                                }
                            is WordElement.ImageBlock -> {
                                WordImageItem(
                                    image = element,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                )
                            }
                            is WordElement.Table -> {
                                WordTableItem(
                                    table = element,
                                    searchQuery = searchQuery,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                )
                            }
                            is WordElement.ChartBlock -> {
                                NativeChartComponent(
                                    chart = element.chart,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                )
                            }
                            is WordElement.FormulaBlock -> {
                                WordFormulaCard(
                                    formula = element,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                )
                            }
                            is WordElement.PageBreak -> {
                                HorizontalDivider(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (ExperimentLabsManager.adaptiveReadingModeEnabled) {
            val viewerContext = androidx.compose.ui.platform.LocalContext.current
            var showReaderNudge by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                if (!readerSettings.enabled && ExperimentLabsManager.shouldShowReaderNudge(viewerContext)) {
                    showReaderNudge = true
                    ExperimentLabsManager.recordReaderNudgeShown(viewerContext)
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(16.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(visible = showReaderNudge && !showReaderControls && !readerSettings.enabled) {
                    ExpressiveArrowNudge(
                        message = "Give your eye Comfortable Reading",
                        icon = Icons.Default.AutoStories,
                        accent = Color(0xFF34A853),
                        arrowDirection = NudgeArrowDirection.BOTTOM_RIGHT,
                        onAction = {
                            showReaderNudge = false
                            ExperimentLabsManager.markReaderUsed(viewerContext)
                            readerSettings = readerSettings.copy(enabled = true)
                            showReaderControls = true
                        },
                        onDismiss = { showReaderNudge = false }
                    )
                }

                AnimatedVisibility(visible = showReaderControls) {
                    AdaptiveReadingPanel(
                        settings = readerSettings,
                        onUpdate = {
                            ExperimentLabsManager.markReaderUsed(viewerContext)
                            readerSettings = it.copy(enabled = true)
                        },
                        onReset = { readerSettings = AdaptiveReadingSettings(enabled = false) },
                        onClose = { showReaderControls = false }
                    )
                }

                if (showFloatingReaderButton) {
                    // M3 Expressive + Soft Liquid Glass Reader FAB
                    Surface(
                        shape = CircleShape,
                        modifier = Modifier
                            .liquidGlass(shape = CircleShape, elevation = 12.dp)
                            .clip(CircleShape)
                            .clickable {
                                showReaderNudge = false
                                ExperimentLabsManager.markReaderUsed(viewerContext)
                                if (!readerSettings.enabled) {
                                    readerSettings = readerSettings.copy(enabled = true)
                                    showReaderControls = true
                                } else {
                                    showReaderControls = !showReaderControls
                                }
                            },
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExpressiveHeroTile(
                                size = 30.dp,
                                bgColor = if (readerSettings.enabled) Color(0xFF34A853) else MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                icon = Icons.Default.AutoStories,
                                iconTint = Color.White,
                                useScallopBadge = true
                            )
                            Text(
                                text = if (readerSettings.enabled) "Reader On" else "Reader",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (readerSettings.enabled) Color(0xFF34A853) else MaterialTheme.colorScheme.onSurface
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
private fun AdaptiveReadingPanel(
    settings: AdaptiveReadingSettings,
    onUpdate: (AdaptiveReadingSettings) -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val headerGradient = if (isDark) {
        listOf(Color(0xFF0E2921), Color(0xFF13333E))
    } else {
        listOf(Color(0xFFD8FBE1), Color(0xFFD5F0FF))
    }
    val headerInk = if (isDark) Color(0xFFB7F7CE) else Color(0xFF0B5D3B)
    val gridColor = if (isDark) Color.White.copy(alpha = 0.06f) else headerInk.copy(alpha = 0.08f)

    val bgSwatches = listOf<Pair<String, Color?>>(
        "Auto" to null,
        "Paper" to Color(0xFFFFFFFF),
        "Sepia" to Color(0xFFFBF5E6),
        "Mist" to Color(0xFFF1F5F9),
        "Slate" to Color(0xFF0F172A),
        "OLED" to Color(0xFF000000)
    )
    val fontSwatches = listOf<Pair<String, Color?>>(
        "Auto" to null,
        "Ink" to Color(0xFF0F172A),
        "Warm" to Color(0xFF3E2723),
        "Light" to Color(0xFFF1F5F9),
        "Amber" to Color(0xFFFDE68A),
        "Mint" to Color(0xFFA7F3D0)
    )

    Surface(
        shape = RoundedCornerShape(26.dp),
        modifier = Modifier
            .widthIn(max = 342.dp)
            .liquidGlass(shape = RoundedCornerShape(26.dp), elevation = 16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // M3 Expressive Blueprint Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(headerGradient))
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            ) {
                ExpressiveBlueprintGrid(
                    lineColor = gridColor,
                    modifier = Modifier.matchParentSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExpressiveHeroTile(
                            size = 36.dp,
                            bgColor = Color(0xFF34A853),
                            shape = RoundedCornerShape(12.dp),
                            icon = Icons.Default.AutoStories,
                            iconTint = Color.White,
                            useScallopBadge = true
                        )
                        Column {
                            Text(
                                text = "Adaptive Reader",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = headerInk
                            )
                            Text(
                                text = "Comfort styling • Non-destructive",
                                fontSize = 10.5.sp,
                                color = headerInk.copy(alpha = 0.78f)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = headerInk.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onReset() }
                        ) {
                            Text(
                                text = "Reset",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = headerInk,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = headerInk.copy(alpha = 0.14f),
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { onClose() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Close",
                                    tint = headerInk,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Controls Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Font size + Bold row
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onUpdate(settings.copy(fontSizeSp = (settings.fontSizeSp - 2f).coerceAtLeast(12f))) }
                            ) {
                                Text(
                                    text = "A-",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                )
                            }
                            Text(
                                text = "${settings.fontSizeSp.toInt()}sp",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onUpdate(settings.copy(fontSizeSp = (settings.fontSizeSp + 2f).coerceAtMost(28f))) }
                            ) {
                                Text(
                                    text = "A+",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = if (settings.forceBold) Color(0xFF4285F4) else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onUpdate(settings.copy(forceBold = !settings.forceBold)) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.FormatBold,
                                    contentDescription = "Bold",
                                    tint = if (settings.forceBold) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Bold",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (settings.forceBold) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Font style + Alignment row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        ReaderFontStyle.entries.forEach { style ->
                            val selected = settings.fontStyle == style
                            Surface(
                                shape = CircleShape,
                                color = if (selected) Color(0xFF34A853) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onUpdate(settings.copy(fontStyle = style)) }
                            ) {
                                Text(
                                    text = style.label,
                                    fontSize = 11.sp,
                                    fontFamily = style.family,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val aligns = listOf(
                                WordAlignment.LEFT to Icons.AutoMirrored.Filled.FormatAlignLeft,
                                WordAlignment.CENTER to Icons.Default.FormatAlignCenter,
                                WordAlignment.RIGHT to Icons.AutoMirrored.Filled.FormatAlignRight,
                                WordAlignment.JUSTIFY to Icons.Default.FormatAlignJustify
                            )
                            aligns.forEach { (al, ic) ->
                                val selected = settings.alignment == al
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) Color(0xFF4285F4) else Color.Transparent)
                                        .clickable { onUpdate(settings.copy(alignment = if (selected) null else al)) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        ic,
                                        contentDescription = al.name,
                                        tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Font Color Swatches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Text",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.width(34.dp)
                    )
                    fontSwatches.forEach { (_, col) ->
                        val selected = settings.fontColor == col
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(col ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                    shape = CircleShape
                                )
                                .clickable { onUpdate(settings.copy(fontColor = col)) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (col == null) {
                                Text("A", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                            } else if (selected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = if (col.luminance() > 0.5f) Color.Black else Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                // Background Color Swatches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Bg",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.width(34.dp)
                    )
                    bgSwatches.forEach { (_, col) ->
                        val selected = settings.backgroundColor == col
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(col ?: MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                    shape = CircleShape
                                )
                                .clickable { onUpdate(settings.copy(backgroundColor = col)) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (col == null) {
                                Text("A", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                            } else if (selected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = if (col.luminance() > 0.5f) Color.Black else Color.White,
                                    modifier = Modifier.size(14.dp)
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
private fun WordParagraphItem(
    paragraph: WordElement.Paragraph,
    searchQuery: String,
    readerSettings: AdaptiveReadingSettings = AdaptiveReadingSettings(),
    modifier: Modifier = Modifier
) {
    val autoReaderTextColor = remember(readerSettings.enabled, readerSettings.backgroundColor, readerSettings.fontColor) {
        when {
            !readerSettings.enabled -> null
            readerSettings.fontColor != null -> readerSettings.fontColor
            readerSettings.backgroundColor != null -> {
                val bg = readerSettings.backgroundColor
                val lum = 0.299f * bg.red + 0.587f * bg.green + 0.114f * bg.blue
                if (lum < 0.45f) Color(0xFFF1F5F9) else Color(0xFF0F172A)
            }
            else -> null
        }
    }

    val annotated = remember(paragraph, searchQuery, readerSettings, autoReaderTextColor) {
        buildAnnotatedString {
            if (paragraph.isBullet) {
                val indent = "    ".repeat(paragraph.bulletLevel)
                append("$indent• ")
            }

            for (run in paragraph.runs) {
                val decorations = mutableListOf<TextDecoration>()
                if (run.isUnderline) decorations.add(TextDecoration.Underline)
                if (run.isStrike) decorations.add(TextDecoration.LineThrough)
                val combinedDecoration = if (decorations.isNotEmpty()) TextDecoration.combine(decorations) else TextDecoration.None

                val effectiveWeight = when {
                    readerSettings.enabled && readerSettings.forceBold -> FontWeight.Bold
                    run.isBold || paragraph.isHeading -> FontWeight.Bold
                    else -> FontWeight.Normal
                }
                val effectiveSize = if (readerSettings.enabled) {
                    val headingBoost = if (paragraph.isHeading) 3f else 0f
                    (readerSettings.fontSizeSp + headingBoost).sp
                } else {
                    when {
                        paragraph.isHeading && paragraph.headingLevel == 1 -> 22.sp
                        paragraph.isHeading && paragraph.headingLevel == 2 -> 18.sp
                        paragraph.isHeading -> 16.sp
                        run.fontSizeSp != null -> run.fontSizeSp.sp
                        else -> 15.sp
                    }
                }
                val effectiveColor = if (readerSettings.enabled) {
                    autoReaderTextColor ?: parseColor(run.colorHex) ?: Color.Unspecified
                } else {
                    parseColor(run.colorHex) ?: Color.Unspecified
                }

                val spanStyle = SpanStyle(
                    fontWeight = effectiveWeight,
                    fontStyle = if (run.isItalic) FontStyle.Italic else FontStyle.Normal,
                    fontFamily = if (readerSettings.enabled) readerSettings.fontStyle.family else null,
                    textDecoration = combinedDecoration,
                    fontSize = effectiveSize,
                    color = effectiveColor
                )

                withStyle(spanStyle) {
                    append(run.text)
                }
            }

            // Apply search highlighting
            if (searchQuery.isNotBlank()) {
                val rawText = this.toAnnotatedString().text
                var startIndex = 0
                while (startIndex < rawText.length) {
                    val matchIndex = rawText.indexOf(searchQuery, startIndex, ignoreCase = true)
                    if (matchIndex == -1) break
                    addStyle(
                        style = SpanStyle(
                            background = Color(0xFFFDE047),
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        ),
                        start = matchIndex,
                        end = matchIndex + searchQuery.length
                    )
                    startIndex = matchIndex + searchQuery.length
                }
            }
        }
    }

    val effectiveAlignment = if (readerSettings.enabled && readerSettings.alignment != null) {
        readerSettings.alignment
    } else {
        paragraph.alignment
    }
    val textAlign = when (effectiveAlignment) {
        WordAlignment.CENTER -> TextAlign.Center
        WordAlignment.RIGHT -> TextAlign.End
        WordAlignment.JUSTIFY -> TextAlign.Justify
        WordAlignment.LEFT -> TextAlign.Start
    }

    val baseSize = if (readerSettings.enabled) {
        readerSettings.fontSizeSp + if (paragraph.isHeading) 3f else 0f
    } else {
        when {
            paragraph.isHeading && paragraph.headingLevel == 1 -> 22f
            paragraph.isHeading && paragraph.headingLevel == 2 -> 18f
            paragraph.isHeading -> 16f
            else -> paragraph.runs.firstOrNull()?.fontSizeSp ?: 15f
        }
    }

    Text(
        text = annotated,
        textAlign = textAlign,
        modifier = modifier,
        lineHeight = (baseSize * paragraph.spacing.lineSpacingMultiplier.coerceIn(1.1f, 2.0f)).sp
    )
}

@Composable
private fun WordImageItem(
    image: WordElement.ImageBlock,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(image.imageFile.absolutePath) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(image.imageFile.absolutePath, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxDim / (sample * 2) >= 1024) sample *= 2
            BitmapFactory.decodeFile(
                image.imageFile.absolutePath,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                }
            )
        } catch (_: Throwable) {
            null
        }
    }
    if (bitmap != null) {
        val align = when (image.alignment) {
            WordAlignment.LEFT -> Alignment.CenterStart
            WordAlignment.RIGHT -> Alignment.CenterEnd
            else -> Alignment.Center
        }
        Box(modifier = modifier, contentAlignment = align) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = image.descr,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .clip(RoundedCornerShape(6.dp))
            )
        }
    }
}

@Composable
private fun WordTableItem(
    table: WordElement.Table,
    searchQuery: String = "",
    modifier: Modifier = Modifier
) {
    val horizontalScrollState = rememberScrollState()
    val colCount = table.rows.maxOfOrNull { it.cells.size }?.coerceAtLeast(1) ?: 1
    val colWidth = when {
        colCount <= 2 -> 175.dp
        colCount <= 3 -> 145.dp
        colCount <= 4 -> 125.dp
        else -> 110.dp
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
        color = MaterialTheme.colorScheme.surface
    ) {
        Box(modifier = Modifier.horizontalScroll(horizontalScrollState)) {
            Column {
                table.rows.forEachIndexed { rowIndex, row ->
                    Row(
                        modifier = Modifier
                            .background(
                                when {
                                    row.isHeader -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    rowIndex % 2 == 1 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                    else -> Color.Transparent
                                }
                            )
                    ) {
                        row.cells.forEach { cell ->
                            val customBg = parseColor(cell.backgroundHex)
                            Box(
                                modifier = Modifier
                                    .width(colWidth)
                                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    .then(if (customBg != null) Modifier.background(customBg.copy(alpha = 0.25f)) else Modifier)
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                val cellAnnotated = remember(cell.text, searchQuery) {
                                    buildAnnotatedString {
                                        append(cell.text)
                                        if (searchQuery.isNotBlank()) {
                                            var startIndex = 0
                                            while (startIndex < cell.text.length) {
                                                val matchIndex = cell.text.indexOf(searchQuery, startIndex, ignoreCase = true)
                                                if (matchIndex == -1) break
                                                addStyle(
                                                    style = SpanStyle(
                                                        background = Color(0xFFFDE047),
                                                        color = Color.Black,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    start = matchIndex,
                                                    end = matchIndex + searchQuery.length
                                                )
                                                startIndex = matchIndex + searchQuery.length
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = cellAnnotated,
                                    fontSize = 13.sp,
                                    fontWeight = if (row.isHeader || cell.isBold) FontWeight.Bold else FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseColor(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    return try {
        val clean = hex.removePrefix("#")
        val colorInt = clean.toLong(16)
        if (clean.length == 6) {
            Color((0xFF000000 or colorInt).toInt())
        } else {
            Color(colorInt.toInt())
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun WordFormulaCard(
    formula: WordElement.FormulaBlock,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "FORMULA",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
            ) {
                Text(
                    text = formula.formulaText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 24.sp
                )
            }
        }
    }
}

