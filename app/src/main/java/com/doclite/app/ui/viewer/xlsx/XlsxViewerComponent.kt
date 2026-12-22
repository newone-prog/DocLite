package com.doclite.app.ui.viewer.xlsx

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.FormatAlignRight
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.InsertChart
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doclite.app.model.ExcelAlignment
import com.doclite.app.model.ExcelCell
import com.doclite.app.model.ExcelCellBorderSide
import com.doclite.app.model.ExcelCellBorders
import com.doclite.app.model.ExcelMergeRange
import com.doclite.app.model.ExcelSheet
import com.doclite.app.model.ExcelVerticalAlignment
import com.doclite.app.model.ExcelWorkbookModel
import com.doclite.app.tools.excel.CellRangeSelection
import com.doclite.app.tools.excel.NumericFilterOp
import com.doclite.app.tools.excel.SheetIntelligenceEngine
import com.doclite.app.tools.excel.SortMode
import com.doclite.app.ui.components.NativeChartComponent
import com.doclite.app.ui.components.ZoomableBox
import com.doclite.app.ui.components.liquidGlass
import com.doclite.app.ui.components.rememberZoomableController
import com.doclite.app.ui.theme.ThemeManager
import com.doclite.app.ui.tools.ExcelIntelligenceDialog
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun XlsxViewerComponent(
    workbook: ExcelWorkbookModel,
    searchQuery: String = "",
    activeMatchIndex: Int = 0,
    onMatchCountChanged: (Int) -> Unit = {},
    targetJumpSheet: Int? = null,
    onJumpHandled: () -> Unit = {},
    onSheetChanged: (Int) -> Unit = {},
    onCellClicked: (ExcelCell) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val isDark = ThemeManager.isDarkMode.value

    var selectedSheetIndex by remember { mutableIntStateOf(0) }
    var activeCell by remember { mutableStateOf<ExcelCell?>(null) }
    var activeRowListIdx by remember { mutableIntStateOf(0) }
    var isInspectorExpanded by remember { mutableStateOf(false) }
    var showFullCellDialog by remember { mutableStateOf(false) }
    var showChartsView by remember { mutableStateOf(false) }

    // Excel Quick Intelligence states (strictly on-demand)
    var isRangeSelectMode by remember { mutableStateOf(false) }
    var rangeAnchor by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var rangeSelection by remember { mutableStateOf<CellRangeSelection?>(null) }
    var showIntelligenceDialog by remember { mutableStateOf(false) }
    var freezeTopRow by remember { mutableStateOf(false) }
    var freezeFirstCol by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(SortMode.NONE) }
    var sortCol by remember { mutableStateOf<Int?>(null) }
    var filterOp by remember { mutableStateOf(NumericFilterOp.NONE) }
    var filterValueText by remember { mutableStateOf("") }
    var filterCol by remember { mutableStateOf<Int?>(null) }
    var pendingJumpRow by remember { mutableStateOf<Int?>(null) }

    val currentSheet: ExcelSheet? = workbook.sheets.getOrNull(selectedSheetIndex)

    val displayedRows = remember(
        currentSheet,
        freezeTopRow,
        sortCol,
        sortMode,
        filterCol,
        filterOp,
        filterValueText
    ) {
        val raw = currentSheet?.rows ?: emptyList()
        if (sortMode == SortMode.NONE && filterOp == NumericFilterOp.NONE) {
            raw
        } else {
            SheetIntelligenceEngine.transformRows(
                rows = raw,
                freezeTopRow = freezeTopRow,
                sortCol = sortCol,
                sortMode = sortMode,
                filterCol = filterCol,
                filterOp = filterOp,
                filterThreshold = filterValueText.toDoubleOrNull()
            )
        }
    }

    val rangeStats = remember(displayedRows, rangeSelection) {
        val sel = rangeSelection ?: return@remember null
        SheetIntelligenceEngine.analyzeRange(displayedRows, sel)
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { outUri ->
        val csv = com.doclite.app.tools.PendingToolExportStore.pendingCsvContent
        com.doclite.app.tools.PendingToolExportStore.pendingCsvContent = null
        if (outUri != null && csv != null) {
            try {
                val outStream = try {
                    context.contentResolver.openOutputStream(outUri, "wt")
                } catch (_: Throwable) {
                    null
                } ?: context.contentResolver.openOutputStream(outUri)
                    ?: error("Cannot open output stream")
                outStream.use { os ->
                    os.write(csv.toByteArray(Charsets.UTF_8))
                    os.flush()
                }
                Toast.makeText(context, "CSV exported", Toast.LENGTH_SHORT).show()
            } catch (t: Throwable) {
                Toast.makeText(context, "CSV export failed: ${t.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(selectedSheetIndex) {
        onSheetChanged(selectedSheetIndex + 1)
    }

    LaunchedEffect(targetJumpSheet) {
        if (targetJumpSheet != null && targetJumpSheet in 1..workbook.sheets.size) {
            selectedSheetIndex = targetJumpSheet - 1
            activeCell = null
            onJumpHandled()
        }
    }

    val sheetMatches = remember(currentSheet, searchQuery) {
        if (searchQuery.isBlank() || currentSheet == null) {
            emptyList()
        } else {
            buildList {
                currentSheet.rows.forEachIndexed { rowIdx, row ->
                    row.cells.forEach { cell ->
                        if (cell.value.contains(searchQuery, ignoreCase = true)) {
                            add(rowIdx to cell)
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(sheetMatches) {
        onMatchCountChanged(sheetMatches.size)
    }

    val gridBg = if (isDark) Color(0xFF0F172A) else Color(0xFFF1F5F9)
    val headerBg = if (isDark) Color(0xFF1E293B) else Color(0xFFE2E8F0)
    val headerText = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
    val borderCol = if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1)
    val rowEvenBg = if (isDark) Color(0xFF0F172A) else Color.White
    val rowOddBg = if (isDark) Color(0xFF162032) else Color(0xFFF8FAFC)
    val defaultCellText = if (isDark) Color(0xFFE2E8F0) else Color(0xFF0F172A)

    Column(modifier = modifier.fillMaxSize().background(gridBg)) {
        // Cell Formula / Content Inspector Bar (Supports full content display on select)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Cell Coordinate Badge (e.g., A1, C12)
                    Box(
                        modifier = Modifier
                            .background(Color(0xFFE2E8F0), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = activeCell?.reference ?: "A1",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF1E293B)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Formatting indicators (Bold, Italic, Underline, Alignment)
                    activeCell?.let { cell ->
                        if (cell.isBold) {
                            FormatBadge(text = "B", isBold = true)
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        if (cell.isItalic) {
                            FormatBadge(text = "I", isItalic = true)
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        if (cell.isUnderline) {
                            FormatBadge(text = "U", isUnderline = true)
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        val alignIcon = when (cell.alignment) {
                            ExcelAlignment.CENTER -> Icons.Default.FormatAlignCenter
                            ExcelAlignment.RIGHT -> Icons.Default.FormatAlignRight
                            else -> Icons.Default.FormatAlignLeft
                        }
                        Icon(
                            imageVector = alignIcon,
                            contentDescription = null,
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Formula Indicator & Formula string (if cell has formula)
                    activeCell?.formula?.let { formulaStr ->
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFDCFCE7), RoundedCornerShape(4.dp))
                                .border(0.5.dp, Color(0xFF16A34A), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "fx",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color(0xFF15803D)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = formulaStr,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF15803D),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // Range Select Mode toggle (on-demand)
                    Surface(
                        onClick = {
                            isRangeSelectMode = !isRangeSelectMode
                            if (isRangeSelectMode && activeCell != null) {
                                rangeAnchor = activeRowListIdx to (activeCell?.columnIndex ?: 0)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isRangeSelectMode) MaterialTheme.colorScheme.primaryContainer else Color(0xFFE2E8F0),
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.SelectAll,
                                contentDescription = "Range Select",
                                tint = if (isRangeSelectMode) MaterialTheme.colorScheme.primary else Color(0xFF475569),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isRangeSelectMode) "Picking" else "Range",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isRangeSelectMode) MaterialTheme.colorScheme.primary else Color(0xFF475569)
                            )
                        }
                    }

                    // Quick Intelligence Dialog Trigger
                    Surface(
                        onClick = { showIntelligenceDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF10B981).copy(alpha = 0.16f),
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Analytics,
                                contentDescription = "Quick Intelligence",
                                tint = Color(0xFF059669),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (rangeStats != null && rangeStats.numericCount > 0) {
                                    "Σ ${SheetIntelligenceEngine.formatNum(rangeStats.sum)}"
                                } else {
                                    "Tools"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF059669)
                            )
                        }
                    }

                    // Toggle Charts button (if current sheet has charts)
                    if (currentSheet?.charts?.isNotEmpty() == true) {
                        Surface(
                            onClick = { showChartsView = !showChartsView },
                            shape = RoundedCornerShape(12.dp),
                            color = if (showChartsView) MaterialTheme.colorScheme.primaryContainer else Color(0xFFE2E8F0),
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (showChartsView) Icons.Default.TableChart else Icons.Default.InsertChart,
                                    contentDescription = null,
                                    tint = if (showChartsView) MaterialTheme.colorScheme.primary else Color(0xFF475569),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (showChartsView) "Grid" else "Charts (${currentSheet.charts.size})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (showChartsView) MaterialTheme.colorScheme.primary else Color(0xFF475569)
                                )
                            }
                        }
                    }

                    // Action buttons when cell has content
                    if (!activeCell?.value.isNullOrBlank()) {
                        IconButton(
                            onClick = { isInspectorExpanded = !isInspectorExpanded },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = if (isInspectorExpanded) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = "Toggle Expand",
                                tint = Color(0xFF475569),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                activeCell?.value?.let {
                                    clipboardManager.setText(AnnotatedString(it))
                                    Toast.makeText(context, "Copied cell content", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy Content",
                                tint = Color(0xFF475569),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Full Content View of Selected Cell (No more truncation with dots when selected!)
                val cellText = activeCell?.value
                if (cellText.isNullOrEmpty()) {
                    Text(
                        text = "(Select any cell to inspect its complete text & formatting)",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFFF8FAFC))
                            .border(0.5.dp, Color(0xFFCBD5E1), RoundedCornerShape(6.dp))
                            .clickable { showFullCellDialog = true }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = cellText,
                            fontSize = 13.sp,
                            maxLines = if (isInspectorExpanded) 8 else 3,
                            overflow = TextOverflow.Ellipsis,
                            color = Color(0xFF0F172A),
                            lineHeight = 18.sp,
                            modifier = if (isInspectorExpanded) Modifier.verticalScroll(rememberScrollState()) else Modifier
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFCBD5E1))

        // Either Charts View or Spreadsheet Grid
        if (showChartsView && currentSheet != null) {
            val chartListState = rememberLazyListState()
            var isChartsZoomed by remember { mutableStateOf(false) }

            ZoomableBox(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                minScale = 1.0f,
                maxScale = 3.5f,
                doubleTapScale = 2.0f,
                onScaleChanged = { scale ->
                    isChartsZoomed = scale > 1.02f
                },
                onResetRequest = selectedSheetIndex,
                onScrollY = { deltaY ->
                    chartListState.dispatchRawDelta(deltaY)
                }
            ) {
                LazyColumn(
                    state = chartListState,
                    userScrollEnabled = !isChartsZoomed,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    item {
                        Text(
                            text = "Sheet Charts (${currentSheet.charts.size})",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E293B),
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                    items(currentSheet.charts) { chart ->
                        NativeChartComponent(chart = chart)
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        } else if (currentSheet != null) {
            val horizontalScrollState = rememberScrollState()
            val sheetListState = rememberLazyListState()
            var targetZoom by remember(selectedSheetIndex) { mutableFloatStateOf(1f) }
            val animatedZoom by animateFloatAsState(
                targetValue = targetZoom,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "excelGridZoom"
            )
            val maxCols = currentSheet.maxColumns.coerceAtLeast(1)

            // Compute exact Excel column widths (from <cols>, or smart auto-fit) scaled by zoom
            val baseColWidthsDp = remember(currentSheet, maxCols) {
                val mergedOriginCols = currentSheet.mergedRanges.map { it.startRow to it.startCol }.toSet()
                List(maxCols) { c ->
                    val explicit = currentSheet.columnWidthsDp[c]
                    if (explicit != null) {
                        explicit.dp
                    } else {
                        var maxLen = 4
                        currentSheet.rows.forEach { row ->
                            val cell = row.cells.firstOrNull { it.columnIndex == c }
                            if (cell != null && (row.rowIndex to c) !in mergedOriginCols) {
                                maxLen = maxOf(maxLen, cell.value.length.coerceAtMost(28))
                            }
                        }
                        (maxLen * 7.6f + 22f).coerceIn(68f, 240f).dp
                    }
                }
            }
            val colWidthsDp = baseColWidthsDp.map { it * animatedZoom }
            val rowHeaderWidthDp = (48f * animatedZoom).coerceIn(16f, 96f).dp
            val colHeaderHeightDp = (28f * animatedZoom).coerceIn(12f, 56f).dp
            val headerFontSp = (12f * animatedZoom).coerceIn(5f, 22f).sp
            val rowNumFontSp = (11f * animatedZoom).coerceIn(5f, 20f).sp
            val cellPadH = (6f * animatedZoom).coerceIn(1.5f, 12f).dp
            val cellPadV = (3f * animatedZoom).coerceIn(1f, 8f).dp

            // Precompute merge lookups for O(1) cell rendering
            val mergeCoverMap = remember(currentSheet) {
                buildMap<Pair<Int, Int>, ExcelMergeRange> {
                    currentSheet.mergedRanges.forEach { range ->
                        for (r in range.startRow..range.endRow) {
                            for (c in range.startCol..range.endCol) {
                                put(r to c, range)
                            }
                        }
                    }
                }
            }
            val mergeOriginCellMap = remember(currentSheet) {
                val rowMap = currentSheet.rows.associateBy { it.rowIndex }
                buildMap<ExcelMergeRange, ExcelCell?> {
                    currentSheet.mergedRanges.forEach { range ->
                        val cell = rowMap[range.startRow]?.cells?.firstOrNull { it.columnIndex == range.startCol }
                        put(range, cell)
                    }
                }
            }

            val sheetBaseBg = if (isDark) rowEvenBg else Color.White
            val gridLineColor = if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0)

            LaunchedEffect(sheetMatches, activeMatchIndex) {
                val match = sheetMatches.getOrNull(activeMatchIndex)
                if (match != null) {
                    sheetListState.animateScrollToItem(match.first)
                    activeCell = match.second
                }
            }

            LaunchedEffect(pendingJumpRow) {
                val rowTarget = pendingJumpRow
                if (rowTarget != null) {
                    sheetListState.animateScrollToItem(rowTarget.coerceAtLeast(0))
                    pendingJumpRow = null
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    if (zoomChange != 1f) {
                                        targetZoom = (targetZoom * zoomChange).coerceIn(0.1f, 2.0f)
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(state = horizontalScrollState)
                ) {
                    // Header Letters Row: A, B, C...
                    Row(modifier = Modifier.background(headerBg)) {
                        // Empty top-left corner
                        Box(
                            modifier = Modifier
                                .width(rowHeaderWidthDp)
                                .height(colHeaderHeightDp)
                                .border(0.5.dp, borderCol),
                            contentAlignment = Alignment.Center
                        ) {}

                        for (c in 0 until maxCols) {
                            val colName = getColumnName(c)
                            Box(
                                modifier = Modifier
                                    .width(colWidthsDp[c])
                                    .height(colHeaderHeightDp)
                                    .border(0.5.dp, borderCol),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = colName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = headerFontSp,
                                    color = headerText,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Sheet Data Rows (Virtualized LazyColumn)
                    LazyColumn(
                        state = sheetListState,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        items(displayedRows.size, key = { idx -> displayedRows[idx].rowIndex }) { rListIdx ->
                            val row = displayedRows[rListIdx]
                            val rowHeightDp = ((row.heightPt ?: currentSheet.defaultRowHeightPt) * 1.45f * animatedZoom)
                                .coerceIn(10f, 360f).dp

                            Row(
                                modifier = Modifier
                                    .height(IntrinsicSize.Min)
                                    .background(sheetBaseBg)
                            ) {
                                // Row index cell
                                Box(
                                    modifier = Modifier
                                        .width(rowHeaderWidthDp)
                                        .fillMaxHeight()
                                        .heightIn(min = rowHeightDp)
                                        .background(headerBg)
                                        .border(0.5.dp, borderCol),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = row.rowIndex.toString(),
                                        fontSize = rowNumFontSp,
                                        fontWeight = FontWeight.Medium,
                                        color = headerText,
                                        maxLines = 1
                                    )
                                }

                                    // Row cells mapped by column index
                                    val cellMap = remember(row) {
                                        row.cells.associateBy { it.columnIndex }
                                    }

                                    var c = 0
                                    while (c < maxCols) {
                                        val colIdx = c
                                        val merge = mergeCoverMap[row.rowIndex to colIdx]
                                        val isMergeOrigin = merge != null && merge.startRow == row.rowIndex && merge.startCol == c
                                        val isMergeContinuationRow = merge != null && merge.startRow < row.rowIndex && merge.startCol == c
                                        val spanEndCol = merge?.endCol?.coerceAtMost(maxCols - 1) ?: c

                                        var spanWidthDp = 0.dp
                                        for (k in c..spanEndCol) {
                                            spanWidthDp += colWidthsDp[k]
                                        }

                                        val cell = if (isMergeContinuationRow) null else cellMap[c]
                                        val originCell = if (isMergeContinuationRow) mergeOriginCellMap[merge] else cell

                                        val isSelected = activeCell?.reference == cell?.reference && cell != null
                                        val inRange = rangeSelection?.contains(rListIdx, c) == true
                                        val isFrozenHighlight = (freezeTopRow && rListIdx == 0) || (freezeFirstCol && c == 0)
                                        val cellVal = if (isMergeContinuationRow) "" else cell?.value.orEmpty()
                                        val isMatch = !isMergeContinuationRow && searchQuery.isNotBlank() &&
                                            cellVal.contains(searchQuery, ignoreCase = true)

                                        val parsedBgColor = parseHexColorOrNull(originCell?.backgroundColorHex)
                                        val cellBgColor = when {
                                            isSelected -> if (isDark) Color(0xFF064E3B) else Color(0xFFD1FAE5)
                                            inRange -> if (isDark) Color(0xFF065F46).copy(alpha = 0.55f) else Color(0xFFA7F3D0).copy(alpha = 0.55f)
                                            isMatch -> if (isDark) Color(0xFF713F12) else Color(0xFFFEF08A)
                                            parsedBgColor != null -> parsedBgColor
                                            isFrozenHighlight -> if (isDark) Color(0xFF1E293B).copy(alpha = 0.65f) else Color(0xFFE2E8F0).copy(alpha = 0.55f)
                                            else -> Color.Transparent
                                        }

                                        val effectiveDefaultText = if (parsedBgColor != null) {
                                            val lum = 0.299f * parsedBgColor.red + 0.587f * parsedBgColor.green + 0.114f * parsedBgColor.blue
                                            if (lum < 0.45f) Color.White else Color(0xFF0F172A)
                                        } else {
                                            defaultCellText
                                        }

                                        val rawTextColor = parseHexColorOrNull(cell?.colorHex)
                                        val cellTextColor = when {
                                            rawTextColor == null -> effectiveDefaultText
                                            isDark && parsedBgColor == null -> {
                                                val lum = 0.299f * rawTextColor.red + 0.587f * rawTextColor.green + 0.114f * rawTextColor.blue
                                                if (lum < 0.35f) defaultCellText else rawTextColor
                                            }
                                            else -> rawTextColor
                                        }

                                        // Horizontal + Vertical alignment (9-way MS Excel alignment)
                                        val textAlign = when (cell?.alignment) {
                                            ExcelAlignment.CENTER -> TextAlign.Center
                                            ExcelAlignment.RIGHT -> TextAlign.End
                                            ExcelAlignment.JUSTIFY -> TextAlign.Justify
                                            else -> if (cell?.isNumeric == true) TextAlign.End else TextAlign.Start
                                        }

                                        val contentAlignment = resolveExcelAlignment(
                                            horizontal = cell?.alignment ?: if (cell?.isNumeric == true) ExcelAlignment.RIGHT else ExcelAlignment.LEFT,
                                            vertical = cell?.verticalAlignment ?: ExcelVerticalAlignment.BOTTOM
                                        )

                                        val fontStyle = if (cell?.isItalic == true) FontStyle.Italic else FontStyle.Normal
                                        val fontWeight = if (cell?.isBold == true) FontWeight.Bold else FontWeight.Normal
                                        val textDecoration = if (cell?.isUnderline == true) TextDecoration.Underline else null
                                        val fontSizeSp = ((cell?.fontSizeSp ?: 11f) * 1.1f * animatedZoom).coerceIn(4.5f, 44f).sp

                                        val borders = originCell?.borders
                                        val skipTopBorder = isMergeContinuationRow
                                        val skipBottomBorder = merge != null && row.rowIndex < merge.endRow

                                        Box(
                                            modifier = Modifier
                                                .width(spanWidthDp)
                                                .fillMaxHeight()
                                                .heightIn(min = rowHeightDp)
                                                .background(cellBgColor)
                                                .drawBehind {
                                                    if (isSelected || inRange) {
                                                        val sw = if (isSelected) 2.dp.toPx() else 1.dp.toPx()
                                                        drawRect(
                                                            color = Color(0xFF059669),
                                                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = sw)
                                                        )
                                                    } else {
                                                        drawExcelBorders(
                                                            borders = borders,
                                                            defaultGridColor = gridLineColor,
                                                            skipTop = skipTopBorder,
                                                            skipBottom = skipBottomBorder
                                                        )
                                                    }
                                                }
                                                .combinedClickable(
                                                    onClick = {
                                                        val clickedCell = cell ?: originCell ?: ExcelCell(
                                                            columnIndex = colIdx,
                                                            reference = "${getColumnName(colIdx)}${row.rowIndex}",
                                                            value = ""
                                                        )
                                                        if (isRangeSelectMode) {
                                                            val anchor = rangeAnchor
                                                            if (anchor == null) {
                                                                rangeAnchor = rListIdx to colIdx
                                                                rangeSelection = CellRangeSelection(rListIdx, colIdx, rListIdx, colIdx)
                                                            } else {
                                                                rangeSelection = CellRangeSelection(anchor.first, anchor.second, rListIdx, colIdx)
                                                                rangeAnchor = null
                                                                isRangeSelectMode = false
                                                            }
                                                        } else {
                                                            rangeSelection = CellRangeSelection(rListIdx, colIdx, rListIdx, colIdx)
                                                        }
                                                        activeRowListIdx = rListIdx
                                                        activeCell = clickedCell
                                                        onCellClicked(clickedCell)
                                                    },
                                                    onDoubleClick = {
                                                        targetZoom = if (targetZoom > 1.05f) 1f else 2f
                                                    }
                                                )
                                                .padding(horizontal = cellPadH, vertical = cellPadV),
                                            contentAlignment = contentAlignment
                                        ) {
                                            if (cellVal.isNotEmpty()) {
                                                Text(
                                                    text = cellVal,
                                                    fontSize = fontSizeSp,
                                                    softWrap = cell?.wrapText == true || isMergeOrigin,
                                                    maxLines = if (cell?.wrapText == true || isMergeOrigin) Int.MAX_VALUE else 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = textAlign,
                                                    fontWeight = fontWeight,
                                                    fontStyle = fontStyle,
                                                    textDecoration = textDecoration,
                                                    color = cellTextColor,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }

                                            // Discrete green formula indicator dot
                                            if (cell?.formula != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .align(Alignment.TopEnd)
                                                        .background(Color(0xFF16A34A), CircleShape)
                                                )
                                            }
                                        }

                                        c = spanEndCol + 1
                                    }
                                }
                            }
                        }
                    }

                // Floating Spreadsheet Zoom Controls (- | 100% | +)
                val zoomPercent = (targetZoom * 100).roundToInt()
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(16.dp)
                        .liquidGlass(shape = RoundedCornerShape(24.dp), elevation = 10.dp)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { targetZoom = (targetZoom - 0.25f).coerceIn(0.1f, 2.0f) },
                        enabled = targetZoom > 0.11f,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomOut,
                            contentDescription = "Zoom Out",
                            tint = if (targetZoom > 0.11f) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "$zoomPercent%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { targetZoom = 1f }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                    IconButton(
                        onClick = { targetZoom = (targetZoom + 0.25f).coerceIn(0.1f, 2.0f) },
                        enabled = targetZoom < 1.99f,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = "Zoom In",
                            tint = if (targetZoom < 1.99f) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Sheet Tabs at bottom (if multiple sheets)
        if (workbook.sheets.size > 1) {
            ScrollableTabRow(
                selectedTabIndex = selectedSheetIndex,
                edgePadding = 8.dp,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth()
            ) {
                workbook.sheets.forEachIndexed { index, sheet ->
                    Tab(
                        selected = selectedSheetIndex == index,
                        onClick = {
                            selectedSheetIndex = index
                            activeCell = null
                        },
                        text = {
                            Text(
                                text = sheet.name,
                                fontWeight = if (selectedSheetIndex == index) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp
                            )
                        }
                    )
                }
            }
        }
    }

    // Modal dialog to view full cell content when tapped or expanded
    if (showFullCellDialog && activeCell != null) {
        val cell = activeCell!!
        AlertDialog(
            onDismissRequest = { showFullCellDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Cell ${cell.reference}",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    IconButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(cell.value))
                            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (cell.formula != null) {
                        Surface(
                            color = Color(0xFFDCFCE7).copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFF16A34A).copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "FORMULA",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF15803D)
                                    )
                                    IconButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(cell.formula))
                                            Toast.makeText(context, "Copied formula", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Copy formula",
                                            tint = Color(0xFF15803D),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = cell.formula,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF15803D)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "EVALUATED VALUE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.outline
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }

                    Text(
                        text = cell.value,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (cell.isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (cell.isItalic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = if (cell.isUnderline) TextDecoration.Underline else null
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "${cell.value.length} characters • ${cell.value.split("\n").size} lines",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showFullCellDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showIntelligenceDialog && currentSheet != null) {
        val activeCol = activeCell?.columnIndex ?: 0
        val sel = rangeSelection ?: CellRangeSelection(activeRowListIdx, activeCol, activeRowListIdx, activeCol)
        val rangeLabel = "${SheetIntelligenceEngine.colIndexToLetters(sel.minCol)}${sel.minRow + 1}:${SheetIntelligenceEngine.colIndexToLetters(sel.maxCol)}${sel.maxRow + 1}"
        val formulas = remember(currentSheet, sel) {
            SheetIntelligenceEngine.collectFormulas(currentSheet, null)
        }
        ExcelIntelligenceDialog(
            rangeLabel = rangeLabel,
            activeColIndex = activeCol,
            stats = rangeStats ?: SheetIntelligenceEngine.analyzeRange(displayedRows, sel),
            formulas = formulas,
            freezeTopRow = freezeTopRow,
            freezeFirstCol = freezeFirstCol,
            sortMode = sortMode,
            filterOp = filterOp,
            filterValueText = filterValueText,
            onToggleFreezeTopRow = { freezeTopRow = !freezeTopRow },
            onToggleFreezeFirstCol = { freezeFirstCol = !freezeFirstCol },
            onSetSortMode = { mode ->
                sortCol = activeCol
                sortMode = mode
            },
            onApplyFilter = { op, valueText ->
                filterCol = activeCol
                filterOp = op
                filterValueText = valueText
            },
            onCopyTable = {
                val table = SheetIntelligenceEngine.formatRangeAsTable(displayedRows, sel)
                clipboardManager.setText(AnnotatedString(table))
                Toast.makeText(context, "Copied selection as table", Toast.LENGTH_SHORT).show()
            },
            onExportCsv = {
                com.doclite.app.tools.PendingToolExportStore.pendingCsvContent =
                    SheetIntelligenceEngine.formatRangeAsCsv(displayedRows, sel)
                val base = currentSheet.name.ifBlank { "sheet" }
                csvExportLauncher.launch("${base}_selection.csv")
            },
            onJumpToFormula = { entry ->
                activeRowListIdx = entry.rowIdx
                activeCell = displayedRows.getOrNull(entry.rowIdx)?.cells?.firstOrNull { it.columnIndex == entry.colIdx }
                pendingJumpRow = entry.rowIdx
            },
            onDismiss = { showIntelligenceDialog = false }
        )
    }
}

@Composable
private fun FormatBadge(
    text: String,
    isBold: Boolean = false,
    isItalic: Boolean = false,
    isUnderline: Boolean = false
) {
    Box(
        modifier = Modifier
            .background(Color(0xFFE2E8F0), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = if (isUnderline) TextDecoration.Underline else null,
            color = Color(0xFF334155)
        )
    }
}

private fun getColumnName(index: Int): String {
    var num = index
    val sb = StringBuilder()
    while (num >= 0) {
        sb.insert(0, ('A' + (num % 26)))
        num = (num / 26) - 1
    }
    return sb.toString()
}

private fun parseHexColorOrNull(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    return try {
        Color(android.graphics.Color.parseColor("#${hex.trimStart('#')}"))
    } catch (_: Throwable) {
        null
    }
}

private fun resolveExcelAlignment(
    horizontal: ExcelAlignment,
    vertical: ExcelVerticalAlignment
): Alignment {
    return when (vertical) {
        ExcelVerticalAlignment.TOP -> when (horizontal) {
            ExcelAlignment.CENTER -> Alignment.TopCenter
            ExcelAlignment.RIGHT -> Alignment.TopEnd
            else -> Alignment.TopStart
        }
        ExcelVerticalAlignment.CENTER -> when (horizontal) {
            ExcelAlignment.CENTER -> Alignment.Center
            ExcelAlignment.RIGHT -> Alignment.CenterEnd
            else -> Alignment.CenterStart
        }
        ExcelVerticalAlignment.BOTTOM -> when (horizontal) {
            ExcelAlignment.CENTER -> Alignment.BottomCenter
            ExcelAlignment.RIGHT -> Alignment.BottomEnd
            else -> Alignment.BottomStart
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawExcelBorders(
    borders: ExcelCellBorders?,
    defaultGridColor: Color,
    skipTop: Boolean,
    skipBottom: Boolean
) {
    fun strokeWidthPx(side: ExcelCellBorderSide?): Float {
        return when (side?.style) {
            "medium" -> 1.8.dp.toPx()
            "thick" -> 2.6.dp.toPx()
            "double" -> 2.0.dp.toPx()
            "thin", "dashed", "dotted", "hair" -> 1.0.dp.toPx()
            else -> 0.5.dp.toPx()
        }
    }

    fun sideColor(side: ExcelCellBorderSide?): Color {
        return if (side != null) {
            parseHexColorOrNull(side.colorHex) ?: Color(0xFF0F172A)
        } else {
            defaultGridColor
        }
    }

    val w = size.width
    val h = size.height

    if (!skipTop) {
        val topSide = borders?.top
        drawLine(
            color = sideColor(topSide),
            start = Offset(0f, 0f),
            end = Offset(w, 0f),
            strokeWidth = strokeWidthPx(topSide)
        )
    }
    if (!skipBottom) {
        val bottomSide = borders?.bottom
        drawLine(
            color = sideColor(bottomSide),
            start = Offset(0f, h),
            end = Offset(w, h),
            strokeWidth = strokeWidthPx(bottomSide)
        )
    }
    val leftSide = borders?.left
    drawLine(
        color = sideColor(leftSide),
        start = Offset(0f, 0f),
        end = Offset(0f, h),
        strokeWidth = strokeWidthPx(leftSide)
    )
    val rightSide = borders?.right
    drawLine(
        color = sideColor(rightSide),
        start = Offset(w, 0f),
        end = Offset(w, h),
        strokeWidth = strokeWidthPx(rightSide)
    )
}
