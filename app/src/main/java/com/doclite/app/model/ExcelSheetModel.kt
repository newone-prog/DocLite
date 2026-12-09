package com.doclite.app.model

enum class ExcelAlignment {
    LEFT, CENTER, RIGHT, JUSTIFY
}

enum class ExcelVerticalAlignment {
    TOP, CENTER, BOTTOM
}

data class ExcelMergeRange(
    val startRow: Int,
    val startCol: Int,
    val endRow: Int,
    val endCol: Int
)

data class ExcelCellBorderSide(
    val style: String, // "thin", "medium", "thick", "double", "dashed", "dotted"
    val colorHex: String? = null
)

data class ExcelCellBorders(
    val top: ExcelCellBorderSide? = null,
    val bottom: ExcelCellBorderSide? = null,
    val left: ExcelCellBorderSide? = null,
    val right: ExcelCellBorderSide? = null
)

data class ExcelWorkbookModel(
    val sheets: List<ExcelSheet>
) {
    val totalSheets: Int get() = sheets.size
}

data class ExcelSheet(
    val name: String,
    val rows: List<ExcelRow>,
    val maxColumns: Int = 0,
    val charts: List<ChartModel> = emptyList(),
    val columnWidthsDp: Map<Int, Float> = emptyMap(),
    val mergedRanges: List<ExcelMergeRange> = emptyList(),
    val defaultRowHeightPt: Float = 20f
) {
    val rowCount: Int get() = rows.size
}

data class ExcelRow(
    val rowIndex: Int,
    val cells: List<ExcelCell>,
    val heightPt: Float? = null
)

data class ExcelCell(
    val columnIndex: Int,
    val reference: String,
    val value: String,
    val formula: String? = null,
    val isHeader: Boolean = false,
    val isNumeric: Boolean = false,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val alignment: ExcelAlignment = ExcelAlignment.LEFT,
    val verticalAlignment: ExcelVerticalAlignment = ExcelVerticalAlignment.BOTTOM,
    val wrapText: Boolean = false,
    val colorHex: String? = null,
    val backgroundColorHex: String? = null,
    val fontSizeSp: Float? = null,
    val borders: ExcelCellBorders? = null
)
