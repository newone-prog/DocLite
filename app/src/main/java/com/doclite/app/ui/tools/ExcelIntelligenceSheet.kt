package com.doclite.app.ui.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.doclite.app.tools.excel.FormulaEntry
import com.doclite.app.tools.excel.NumericFilterOp
import com.doclite.app.tools.excel.RangeStats
import com.doclite.app.tools.excel.SheetIntelligenceEngine
import com.doclite.app.tools.excel.SortMode
import com.doclite.app.ui.components.ExpressiveBlueprintGrid
import com.doclite.app.ui.components.ExpressiveHeroTile
import com.doclite.app.ui.theme.ThemeManager

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExcelIntelligenceDialog(
    rangeLabel: String,
    activeColIndex: Int,
    stats: RangeStats?,
    formulas: List<FormulaEntry>,
    freezeTopRow: Boolean,
    freezeFirstCol: Boolean,
    sortMode: SortMode,
    filterOp: NumericFilterOp,
    filterValueText: String,
    onToggleFreezeTopRow: () -> Unit,
    onToggleFreezeFirstCol: () -> Unit,
    onSetSortMode: (SortMode) -> Unit,
    onApplyFilter: (NumericFilterOp, String) -> Unit,
    onCopyTable: () -> Unit,
    onExportCsv: () -> Unit,
    onJumpToFormula: (FormulaEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = ThemeManager.isDarkMode.value
    val primaryText = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val secondaryText = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
    var localFilterOp by remember { mutableStateOf(filterOp) }
    var localFilterText by remember { mutableStateOf(filterValueText) }
    val colLetter = SheetIntelligenceEngine.colIndexToLetters(activeColIndex)

    val heroGradient = if (isDark) {
        listOf(Color(0xFF0E2921), Color(0xFF12372C), Color(0xFF14313D))
    } else {
        listOf(Color(0xFFD8FBE1), Color(0xFFC5F6D6), Color(0xFFD5F0FF))
    }
    val heroInk = if (isDark) Color(0xFFB7F7CE) else Color(0xFF0B5D3B)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = if (isDark) Color(0xFF101726) else Color(0xFFFDFEFF),
            border = BorderStroke(1.dp, if (isDark) Color.White.copy(alpha = 0.09f) else Color(0xFFE2E8F0)),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .heightIn(max = 670.dp)
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                CompositionLocalProvider(LocalContentColor provides primaryText) {
                // M3 Expressive Hero Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp)
                        .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                        .background(Brush.linearGradient(heroGradient))
                ) {
                    ExpressiveBlueprintGrid(lineColor = heroInk.copy(alpha = 0.08f))

                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 14.dp)
                            .width(126.dp)
                            .height(120.dp)
                    ) {
                        ExpressiveHeroTile(
                            modifier = Modifier.align(Alignment.TopStart).offset(x = 6.dp, y = 10.dp),
                            size = 46.dp,
                            bgColor = Color(0xFF10B981),
                            shape = CircleShape,
                            icon = Icons.Default.Analytics,
                            iconTint = Color.White,
                            rotation = -8f,
                            useScallopBadge = true
                        )
                        ExpressiveHeroTile(
                            modifier = Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 16.dp),
                            size = 42.dp,
                            bgColor = Color(0xFF3B82F6),
                            shape = RoundedCornerShape(14.dp),
                            icon = Icons.Default.Functions,
                            iconTint = Color.White,
                            rotation = 9f,
                            useScallopBadge = false
                        )
                        ExpressiveHeroTile(
                            modifier = Modifier.align(Alignment.BottomCenter).offset(y = (-8).dp),
                            size = 44.dp,
                            bgColor = Color(0xFF0EA5E9),
                            shape = CircleShape,
                            icon = Icons.Default.TableChart,
                            iconTint = Color.White,
                            rotation = -5f,
                            useScallopBadge = true
                        )
                    }

                    Column(
                        modifier = Modifier
                            .padding(start = 20.dp, top = 16.dp, bottom = 16.dp, end = 140.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(shape = CircleShape, color = heroInk.copy(alpha = 0.14f)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = heroInk, modifier = Modifier.size(12.dp))
                                Text("QUICK INTELLIGENCE", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = heroInk)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Sheet Analytics",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = heroInk
                        )
                        Text(
                            text = "Range $rangeLabel • Col $colLetter",
                            fontSize = 11.5.sp,
                            color = heroInk.copy(alpha = 0.80f)
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (stats != null) {
                        // Bento Row 1: Asymmetric Hero Sum (left) + Average & Median (right)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BentoExcelHeroTile(
                                label = "Total Sum",
                                value = SheetIntelligenceEngine.formatNum(stats.sum),
                                subtitle = "${stats.numericCount}/${stats.totalCells} numeric",
                                icon = Icons.Default.Functions,
                                accent = Color(0xFF10B981),
                                isDark = isDark,
                                modifier = Modifier
                                    .weight(1.1f)
                                    .fillMaxHeight()
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BentoExcelCompactStat(
                                    label = "Average",
                                    value = SheetIntelligenceEngine.formatNum(stats.average),
                                    accent = Color(0xFF3B82F6),
                                    isDark = isDark
                                )
                                BentoExcelCompactStat(
                                    label = "Median",
                                    value = SheetIntelligenceEngine.formatNum(stats.median),
                                    accent = Color(0xFF6366F1),
                                    isDark = isDark
                                )
                            }
                        }

                        // Bento Row 2: Min | Max | % Change
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BentoExcelCompactStat(
                                label = "Min",
                                value = SheetIntelligenceEngine.formatNum(stats.min),
                                accent = Color(0xFF0EA5E9),
                                isDark = isDark,
                                modifier = Modifier.weight(1f)
                            )
                            BentoExcelCompactStat(
                                label = "Max",
                                value = SheetIntelligenceEngine.formatNum(stats.max),
                                accent = Color(0xFFF59E0B),
                                isDark = isDark,
                                modifier = Modifier.weight(1f)
                            )
                            BentoExcelCompactStat(
                                label = "% Change",
                                value = stats.percentChange?.let {
                                    val sign = if (it >= 0) "+" else ""
                                    "$sign${SheetIntelligenceEngine.formatNum(it)}%"
                                } ?: "—",
                                accent = Color(0xFFEC4899),
                                isDark = isDark,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Bento Row 3: StdDev & Count | Duplicates
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BentoExcelCompactStat(
                                label = "StdDev • Count",
                                value = "${SheetIntelligenceEngine.formatNum(stats.stdDev)} (${stats.numericCount})",
                                accent = Color(0xFF8B5CF6),
                                isDark = isDark,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            BentoExcelCompactStat(
                                label = "Duplicates",
                                value = if (stats.topDuplicates.isNotEmpty()) {
                                    "${stats.duplicateValueCount} (${stats.topDuplicates.first().first}×${stats.topDuplicates.first().second})"
                                } else stats.duplicateValueCount.toString(),
                                accent = Color(0xFFEF4444),
                                isDark = isDark,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }

                    // Bento Row 4: Copy Table | Export CSV
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BentoExcelActionTile(
                            title = "Copy Table",
                            subtitle = "Clipboard",
                            icon = Icons.Default.ContentCopy,
                            accent = Color(0xFF0EA5E9),
                            isDark = isDark,
                            onClick = onCopyTable,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        BentoExcelActionTile(
                            title = "Export CSV",
                            subtitle = "Save file",
                            icon = Icons.Default.FileDownload,
                            accent = Color(0xFF059669),
                            isDark = isDark,
                            onClick = onExportCsv,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }

                    // Bento Row 5: Freeze Panes | Quick Sort
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF10B981).copy(alpha = if (isDark) 0.12f else 0.08f),
                            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.25f)),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFF10B981))
                                    Text("Freeze Panes", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FilterChip(
                                        selected = freezeTopRow,
                                        onClick = onToggleFreezeTopRow,
                                        label = { Text("Row 1", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = freezeFirstCol,
                                        onClick = onToggleFreezeFirstCol,
                                        label = { Text("Col A", fontSize = 11.sp) }
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF3B82F6).copy(alpha = if (isDark) 0.12f else 0.08f),
                            border = BorderStroke(1.dp, Color(0xFF3B82F6).copy(alpha = 0.25f)),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.SortByAlpha, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFF3B82F6))
                                    Text("Sort Col $colLetter", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FilterChip(
                                        selected = sortMode == SortMode.NONE,
                                        onClick = { onSetSortMode(SortMode.NONE) },
                                        label = { Text("Orig", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = sortMode == SortMode.ASC,
                                        onClick = { onSetSortMode(SortMode.ASC) },
                                        label = { Text("A→Z", fontSize = 11.sp) }
                                    )
                                    FilterChip(
                                        selected = sortMode == SortMode.DESC,
                                        onClick = { onSetSortMode(SortMode.DESC) },
                                        label = { Text("Z→A", fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                    }

                    // Bento Wide Card: Numerical Filter
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFFF59E0B).copy(alpha = if (isDark) 0.11f else 0.07f),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.FilterAlt, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFFF59E0B))
                                Text("Filter Numerical Values (Col $colLetter)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                NumericFilterOp.entries.forEach { op ->
                                    FilterChip(
                                        selected = localFilterOp == op,
                                        onClick = {
                                            localFilterOp = op
                                            if (op == NumericFilterOp.NONE) {
                                                localFilterText = ""
                                                onApplyFilter(NumericFilterOp.NONE, "")
                                            }
                                        },
                                        label = { Text(op.label, fontSize = 11.sp) }
                                    )
                                }
                            }
                            if (localFilterOp != NumericFilterOp.NONE) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = localFilterText,
                                        onValueChange = { localFilterText = it },
                                        label = { Text("Value") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(onClick = { onApplyFilter(localFilterOp, localFilterText) }) {
                                        Text("Apply")
                                    }
                                }
                            }
                        }
                    }

                    // Bento Wide Card: Formula Inspector
                    if (formulas.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF16A34A).copy(alpha = if (isDark) 0.11f else 0.07f),
                            border = BorderStroke(1.dp, Color(0xFF16A34A).copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Functions, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF16A34A))
                                    Text("Formula Inspector (${formulas.size})", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                                formulas.take(12).forEach { f ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF16A34A).copy(alpha = if (isDark) 0.16f else 0.10f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onJumpToFormula(f)
                                                onDismiss()
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("${f.reference}: ${f.formula}", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                            Text("= ${f.value}", fontSize = 11.5.sp, color = Color(0xFF16A34A), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss) { Text("Done") }
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun BentoExcelHeroTile(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = accent.copy(alpha = if (isDark) 0.16f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = accent.copy(alpha = 0.10f),
                    radius = 44.dp.toPx(),
                    center = Offset(size.width * 0.92f, size.height * 0.88f)
                )
                drawCircle(
                    color = accent.copy(alpha = 0.18f),
                    radius = 28.dp.toPx(),
                    center = Offset(size.width * 0.85f, size.height * 0.16f),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                ExpressiveHeroTile(
                    size = 38.dp,
                    bgColor = accent,
                    shape = CircleShape,
                    icon = icon,
                    iconTint = Color.White,
                    useScallopBadge = true
                )
                Column {
                    Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = accent)
                    Text(
                        value,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                        maxLines = 1
                    )
                    Text(
                        subtitle,
                        fontSize = 10.5.sp,
                        color = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoExcelCompactStat(
    label: String,
    value: String,
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = accent.copy(alpha = if (isDark) 0.13f else 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = accent)
            Text(
                value,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BentoExcelActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = accent.copy(alpha = if (isDark) 0.15f else 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.26f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ExpressiveHeroTile(
                size = 34.dp,
                bgColor = accent,
                shape = RoundedCornerShape(12.dp),
                icon = icon,
                iconTint = Color.White,
                useScallopBadge = false
            )
            Column {
                Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, fontSize = 10.5.sp, color = accent, fontWeight = FontWeight.Medium)
            }
        }
    }
}
