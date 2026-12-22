package com.doclite.app.tools.excel

import com.doclite.app.model.ExcelCell
import com.doclite.app.model.ExcelRow
import com.doclite.app.model.ExcelSheet
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

data class CellRangeSelection(
    val startRow: Int,
    val startCol: Int,
    val endRow: Int,
    val endCol: Int
) {
    val minRow: Int get() = min(startRow, endRow)
    val maxRow: Int get() = max(startRow, endRow)
    val minCol: Int get() = min(startCol, endCol)
    val maxCol: Int get() = max(startCol, endCol)

    fun contains(row: Int, col: Int): Boolean = row in minRow..maxRow && col in minCol..maxCol
}

data class RangeStats(
    val totalCells: Int,
    val numericCount: Int,
    val sum: Double,
    val average: Double,
    val median: Double,
    val min: Double,
    val max: Double,
    val percentChange: Double?,
    val stdDev: Double,
    val duplicateValueCount: Int,
    val topDuplicates: List<Pair<String, Int>>
)

enum class SortMode { NONE, ASC, DESC }
enum class NumericFilterOp(val label: String) {
    NONE("No Filter"),
    GT("Greater than (>)"),
    LT("Less than (<)"),
    EQ("Equals (=)")
}

data class FormulaEntry(
    val rowIdx: Int,
    val colIdx: Int,
    val reference: String,
    val formula: String,
    val value: String
)

/**
 * Pure-Kotlin on-demand spreadsheet intelligence engine reusing ExcelWorkbookModel.
 * Zero pre-computation: runs only when the user selects a range or triggers Sort/Filter/Export.
 */
object SheetIntelligenceEngine {

    fun parseNumeric(raw: String): Double? {
        val cleaned = raw.trim()
            .replace(",", "")
            .replace("₹", "")
            .replace("$", "")
            .replace("€", "")
            .removeSuffix("%")
            .trim()
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()
    }

    fun analyzeRange(rows: List<ExcelRow>, range: CellRangeSelection): RangeStats {
        val nums = mutableListOf<Double>()
        val freq = LinkedHashMap<String, Int>()
        var total = 0

        for (r in range.minRow..range.maxRow) {
            val row = rows.getOrNull(r) ?: continue
            val cellMap = row.cells.associateBy { it.columnIndex }
            for (c in range.minCol..range.maxCol) {
                total++
                val v = cellMap[c]?.value?.trim().orEmpty()
                if (v.isNotEmpty()) {
                    freq[v] = (freq[v] ?: 0) + 1
                    parseNumeric(v)?.let { nums.add(it) }
                }
            }
        }

        val dupEntries = freq.entries
            .filter { it.value > 1 }
            .sortedByDescending { it.value }
            .map { it.key to it.value }
        val dupTotal = dupEntries.sumOf { it.second - 1 }

        if (nums.isEmpty()) {
            return RangeStats(
                totalCells = total,
                numericCount = 0,
                sum = 0.0,
                average = 0.0,
                median = 0.0,
                min = 0.0,
                max = 0.0,
                percentChange = null,
                stdDev = 0.0,
                duplicateValueCount = dupTotal,
                topDuplicates = dupEntries.take(5)
            )
        }

        val sum = nums.sum()
        val avg = sum / nums.size
        val sorted = nums.sorted()
        val median = if (sorted.size % 2 == 1) {
            sorted[sorted.size / 2]
        } else {
            (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
        }
        val minV = sorted.first()
        val maxV = sorted.last()
        val firstNum = nums.first()
        val lastNum = nums.last()
        val pctChange = if (nums.size >= 2 && firstNum != 0.0) {
            ((lastNum - firstNum) / kotlin.math.abs(firstNum)) * 100.0
        } else null

        val variance = nums.sumOf { (it - avg).pow(2) } / nums.size
        val stdDev = sqrt(variance)

        return RangeStats(
            totalCells = total,
            numericCount = nums.size,
            sum = sum,
            average = avg,
            median = median,
            min = minV,
            max = maxV,
            percentChange = pctChange,
            stdDev = stdDev,
            duplicateValueCount = dupTotal,
            topDuplicates = dupEntries.take(5)
        )
    }

    fun formatNum(value: Double): String {
        return if (value % 1.0 == 0.0 && kotlin.math.abs(value) < 1e12) {
            String.format(Locale.US, "%,.0f", value)
        } else {
            String.format(Locale.US, "%,.2f", value)
        }
    }

    fun formatRangeAsTable(rows: List<ExcelRow>, range: CellRangeSelection): String {
        return buildString {
            for (r in range.minRow..range.maxRow) {
                val cellMap = rows.getOrNull(r)?.cells?.associateBy { it.columnIndex }.orEmpty()
                val line = (range.minCol..range.maxCol).joinToString("\t") { c ->
                    cellMap[c]?.value.orEmpty()
                }
                append(line)
                if (r < range.maxRow) append('\n')
            }
        }
    }

    fun formatRangeAsCsv(rows: List<ExcelRow>, range: CellRangeSelection): String {
        return buildString {
            for (r in range.minRow..range.maxRow) {
                val cellMap = rows.getOrNull(r)?.cells?.associateBy { it.columnIndex }.orEmpty()
                val line = (range.minCol..range.maxCol).joinToString(",") { c ->
                    val raw = cellMap[c]?.value.orEmpty()
                    if (raw.contains(',') || raw.contains('"') || raw.contains('\n')) {
                        "\"${raw.replace("\"", "\"\"")}\""
                    } else {
                        raw
                    }
                }
                append(line)
                if (r < range.maxRow) append('\n')
            }
        }
    }

    fun collectFormulas(sheet: ExcelSheet, range: CellRangeSelection?): List<FormulaEntry> {
        val list = mutableListOf<FormulaEntry>()
        sheet.rows.forEachIndexed { rIdx, row ->
            row.cells.forEach { cell ->
                val f = cell.formula
                if (!f.isNullOrBlank()) {
                    if (range == null || range.contains(rIdx, cell.columnIndex)) {
                        list.add(FormulaEntry(rIdx, cell.columnIndex, cell.reference, f, cell.value))
                    }
                }
            }
        }
        return list
    }

    fun transformRows(
        rows: List<ExcelRow>,
        freezeTopRow: Boolean,
        sortCol: Int?,
        sortMode: SortMode,
        filterCol: Int?,
        filterOp: NumericFilterOp,
        filterThreshold: Double?
    ): List<ExcelRow> {
        if (rows.isEmpty()) return rows
        val header = if (freezeTopRow) rows.firstOrNull() else null
        var body = if (freezeTopRow && rows.size > 1) rows.drop(1) else rows

        if (filterCol != null && filterOp != NumericFilterOp.NONE && filterThreshold != null) {
            body = body.filter { row ->
                val v = row.cells.firstOrNull { it.columnIndex == filterCol }?.value.orEmpty()
                val num = parseNumeric(v) ?: return@filter false
                when (filterOp) {
                    NumericFilterOp.GT -> num > filterThreshold
                    NumericFilterOp.LT -> num < filterThreshold
                    NumericFilterOp.EQ -> num == filterThreshold
                    NumericFilterOp.NONE -> true
                }
            }
        }

        if (sortCol != null && sortMode != SortMode.NONE) {
            val comparator = Comparator<ExcelRow> { a, b ->
                val va = a.cells.firstOrNull { it.columnIndex == sortCol }?.value.orEmpty()
                val vb = b.cells.firstOrNull { it.columnIndex == sortCol }?.value.orEmpty()
                val na = parseNumeric(va)
                val nb = parseNumeric(vb)
                val cmp = if (na != null && nb != null) {
                    na.compareTo(nb)
                } else {
                    va.compareTo(vb, ignoreCase = true)
                }
                if (sortMode == SortMode.ASC) cmp else -cmp
            }
            body = body.sortedWith(comparator)
        }

        return if (header != null) listOf(header) + body else body
    }

    fun colIndexToLetters(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.toString()
    }
}
