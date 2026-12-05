package com.doclite.app.ui.viewer.xlsx

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.TableChart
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.doclite.app.model.ExcelSheet
import com.doclite.app.model.ExcelWorkbookModel
import com.doclite.app.ui.components.NativeChartComponent
import com.doclite.app.ui.components.ZoomableBox
import com.doclite.app.ui.theme.ThemeManager
import kotlinx.coroutines.launch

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
    var isInspectorExpanded by remember { mutableStateOf(false) }
    var showFullCellDialog by remember { mutableStateOf(false) }
    var showChartsView by remember { mutableStateOf(false) }

    val currentSheet: ExcelSheet? = workbook.sheets.getOrNull(selectedSheetIndex)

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
                    coroutineScope.launch {
                        chartListState.scrollBy(deltaY)
                    }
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
            var isGridZoomed by remember { mutableStateOf(false) }
            val maxCols = currentSheet.maxColumns.coerceAtLeast(1)

            LaunchedEffect(sheetMatches, activeMatchIndex) {
                val match = sheetMatches.getOrNull(activeMatchIndex)
                if (match != null) {
                    sheetListState.animateScrollToItem(match.first)
                    activeCell = match.second
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                ZoomableBox(
                    modifier = Modifier.fillMaxSize(),
                    minScale = 1.0f,
                    maxScale = 4.0f,
                    doubleTapScale = 2.0f,
                    onScaleChanged = { scale ->
                        isGridZoomed = scale > 1.02f
                    },
                    onResetRequest = selectedSheetIndex,
                    onScrollY = { deltaY ->
                        coroutineScope.launch {
                            sheetListState.scrollBy(deltaY)
                        }
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalScroll(
                                state = horizontalScrollState,
                                enabled = !isGridZoomed
                            )
                    ) {
                        // Header Letters Row: A, B, C...
                        Row(modifier = Modifier.background(headerBg)) {
                            // Empty top-left corner
                            Box(
                                modifier = Modifier
                                    .width(48.dp)
                                    .height(28.dp)
                                    .border(0.5.dp, borderCol),
                                contentAlignment = Alignment.Center
                            ) {}

                            for (c in 0 until maxCols) {
                                val colName = getColumnName(c)
                                Box(
                                    modifier = Modifier
                                        .width(110.dp)
                                        .height(28.dp)
                                        .border(0.5.dp, borderCol),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = colName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = headerText
                                    )
                                }
                            }
                        }

                        // Sheet Data Rows (Virtualized LazyColumn)
                        LazyColumn(
                            state = sheetListState,
                            userScrollEnabled = !isGridZoomed,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            items(currentSheet.rows, key = { it.rowIndex }) { row ->
                                Row(
                                    modifier = Modifier.background(
                                        if (row.rowIndex % 2 == 1) rowEvenBg else rowOddBg
                                    )
                                ) {
                                    // Row index cell
                                    Box(
                                        modifier = Modifier
                                            .width(48.dp)
                                            .height(34.dp)
                                            .background(headerBg)
                                            .border(0.5.dp, borderCol),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = row.rowIndex.toString(),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = headerText
                                        )
                                    }

                                    // Row cells mapped by column index
                                    val cellMap = remember(row) {
                                        row.cells.associateBy { it.columnIndex }
                                    }

                                    for (c in 0 until maxCols) {
                                        val cell = cellMap[c]
                                        val isSelected = activeCell?.reference == cell?.reference && cell != null
                                        val cellVal = cell?.value.orEmpty()
                                        val isMatch = searchQuery.isNotBlank() && cellVal.contains(searchQuery, ignoreCase = true)

                                        // Resolve alignment
                                        val textAlign = when (cell?.alignment) {
                                            ExcelAlignment.CENTER -> TextAlign.Center
                                            ExcelAlignment.RIGHT -> TextAlign.End
                                            ExcelAlignment.JUSTIFY -> TextAlign.Justify
                                            else -> if (cell?.isNumeric == true) TextAlign.End else TextAlign.Start
                                        }

                                        val contentAlignment = when (cell?.alignment) {
                                            ExcelAlignment.CENTER -> Alignment.Center
                                            ExcelAlignment.RIGHT -> Alignment.CenterEnd
                                            ExcelAlignment.JUSTIFY -> Alignment.CenterStart
                                            else -> if (cell?.isNumeric == true) Alignment.CenterEnd else Alignment.CenterStart
                                        }

                                        val fontStyle = if (cell?.isItalic == true) FontStyle.Italic else FontStyle.Normal
                                        val fontWeight = if (cell?.isBold == true || cell?.isHeader == true) FontWeight.Bold else FontWeight.Normal
                                        val textDecoration = if (cell?.isUnderline == true) TextDecoration.Underline else null

                                        val cellColor = if (cell?.colorHex != null) {
                                            try {
                                                Color(android.graphics.Color.parseColor("#" + cell.colorHex))
                                            } catch (_: Exception) {
                                                defaultCellText
                                            }
                                        } else defaultCellText

                                        Box(
                                            modifier = Modifier
                                                .width(110.dp)
                                                .height(34.dp)
                                                .border(
                                                    width = if (isSelected) 2.dp else 0.5.dp,
                                                    color = if (isSelected) Color(0xFF059669) else borderCol
                                                )
                                                .background(
                                                    when {
                                                        isSelected -> if (isDark) Color(0xFF064E3B) else Color(0xFFD1FAE5)
                                                        isMatch -> if (isDark) Color(0xFF713F12) else Color(0xFFFEF08A)
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .clickable {
                                                    if (cell != null) {
                                                        activeCell = cell
                                                        onCellClicked(cell)
                                                    } else {
                                                        activeCell = ExcelCell(
                                                            columnIndex = c,
                                                            reference = "${getColumnName(c)}${row.rowIndex}",
                                                            value = ""
                                                        )
                                                    }
                                                }
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                            contentAlignment = contentAlignment
                                        ) {
                                            Text(
                                                text = cellVal,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = textAlign,
                                                fontWeight = fontWeight,
                                                fontStyle = fontStyle,
                                                textDecoration = textDecoration,
                                                color = cellColor
                                            )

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
                                    }
                                }
                            }
                        }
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
