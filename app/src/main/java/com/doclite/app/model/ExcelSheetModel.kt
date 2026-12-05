package com.doclite.app.model

enum class ExcelAlignment {
    LEFT, CENTER, RIGHT, JUSTIFY
}

data class ExcelWorkbookModel(
    val sheets: List<ExcelSheet>
) {
    val totalSheets: Int get() = sheets.size
}

data class ExcelSheet(
    val name: String,
    val rows: List<ExcelRow>,
    val maxColumns: Int = 0,
    val charts: List<ChartModel> = emptyList()
) {
    val rowCount: Int get() = rows.size
}

data class ExcelRow(
    val rowIndex: Int,
    val cells: List<ExcelCell>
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
    val wrapText: Boolean = false,
    val colorHex: String? = null
)
