package com.doclite.app.parser

import com.doclite.app.model.ChartModel
import com.doclite.app.model.ExcelAlignment
import com.doclite.app.model.ExcelCell
import com.doclite.app.model.ExcelRow
import com.doclite.app.model.ExcelSheet
import com.doclite.app.model.ExcelWorkbookModel
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

data class ResolvedCellStyle(
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val alignment: ExcelAlignment = ExcelAlignment.LEFT,
    val wrapText: Boolean = false,
    val colorHex: String? = null
)

private data class FontStyle(
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val colorHex: String? = null
)

private data class CellXfStyle(
    val fontId: Int = 0,
    val alignment: ExcelAlignment = ExcelAlignment.LEFT,
    val wrapText: Boolean = false
)

/**
 * High-performance, low-RAM streaming XLSX & CSV spreadsheet parser.
 * Reads shared strings, styles, alignments, and worksheet XML on the fly.
 */
object XlsxStreamingParser {

    fun parse(inputStream: InputStream, isCsv: Boolean = false): ExcelWorkbookModel {
        if (isCsv) {
            return parseCsv(inputStream)
        }

        val sharedStrings = mutableListOf<String>()
        val sheetNames = mutableListOf<Pair<String, String>>() // name to target XML path
        val sheetXmls = mutableMapOf<String, ByteArray>()
        val charts = mutableListOf<ChartModel>()
        var styles = listOf<ResolvedCellStyle>()

        ZipInputStream(inputStream).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                when {
                    entry.name == "xl/sharedStrings.xml" -> {
                        parseSharedStrings(zip, sharedStrings)
                    }
                    entry.name == "xl/styles.xml" -> {
                        styles = parseStyles(zip)
                    }
                    entry.name == "xl/workbook.xml" -> {
                        parseWorkbook(zip, sheetNames)
                    }
                    entry.name.startsWith("xl/worksheets/sheet") && entry.name.endsWith(".xml") -> {
                        sheetXmls[entry.name] = zip.readBytes()
                    }
                    entry.name.startsWith("xl/charts/chart") && entry.name.endsWith(".xml") -> {
                        OpenXmlChartParser.parse(zip)?.let { charts.add(it) }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val sheets = mutableListOf<ExcelSheet>()

        if (sheetNames.isNotEmpty()) {
            for ((index, pair) in sheetNames.withIndex()) {
                val sheetName = pair.first
                val targetPath = "xl/worksheets/sheet${index + 1}.xml"
                val xmlBytes = sheetXmls[targetPath] ?: sheetXmls.values.elementAtOrNull(index)
                if (xmlBytes != null) {
                    val sheetCharts = if (index == 0) charts else emptyList()
                    val sheet = parseWorksheet(xmlBytes.inputStream(), sheetName, sharedStrings, styles, sheetCharts)
                    sheets.add(sheet)
                }
            }
        } else if (sheetXmls.isNotEmpty()) {
            for ((index, entry) in sheetXmls.entries.withIndex()) {
                val sheetCharts = if (index == 0) charts else emptyList()
                val sheet = parseWorksheet(entry.value.inputStream(), "Sheet ${index + 1}", sharedStrings, styles, sheetCharts)
                sheets.add(sheet)
            }
        }

        if (sheets.isEmpty()) {
            sheets.add(ExcelSheet("Sheet 1", emptyList(), 0, charts))
        }

        return ExcelWorkbookModel(sheets)
    }

    private fun parseStyles(stream: InputStream): List<ResolvedCellStyle> {
        val parser = XmlParserUtils.createPullParser()
        parser.setInput(stream, "UTF-8")

        val fonts = mutableListOf<FontStyle>()
        val cellXfs = mutableListOf<CellXfStyle>()

        var inFonts = false
        var inFont = false
        var currentFontBold = false
        var currentFontItalic = false
        var currentFontUnderline = false
        var currentFontColor: String? = null

        var inCellXfs = false

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "fonts" -> inFonts = true
                        "font" -> {
                            if (inFonts) {
                                inFont = true
                                currentFontBold = false
                                currentFontItalic = false
                                currentFontUnderline = false
                                currentFontColor = null
                            }
                        }
                        "b" -> if (inFont) currentFontBold = true
                        "i" -> if (inFont) currentFontItalic = true
                        "u" -> if (inFont) currentFontUnderline = true
                        "color" -> {
                            if (inFont) {
                                val rgb = parser.getAttributeValue(null, "rgb")
                                if (!rgb.isNullOrBlank()) {
                                    currentFontColor = if (rgb.length > 6) rgb.takeLast(6) else rgb
                                }
                            }
                        }
                        "cellXfs" -> inCellXfs = true
                        "xf" -> {
                            if (inCellXfs) {
                                val fontId = parser.getAttributeValue(null, "fontId")?.toIntOrNull() ?: 0
                                cellXfs.add(CellXfStyle(fontId = fontId))
                            }
                        }
                        "alignment" -> {
                            if (inCellXfs && cellXfs.isNotEmpty()) {
                                val lastIndex = cellXfs.lastIndex
                                val last = cellXfs[lastIndex]
                                val horiz = parser.getAttributeValue(null, "horizontal")
                                val algn = when (horiz) {
                                    "center" -> ExcelAlignment.CENTER
                                    "right" -> ExcelAlignment.RIGHT
                                    "justify" -> ExcelAlignment.JUSTIFY
                                    else -> ExcelAlignment.LEFT
                                }
                                val wrap = parser.getAttributeValue(null, "wrapText")
                                val wrapBool = wrap == "1" || wrap == "true"
                                cellXfs[lastIndex] = last.copy(alignment = algn, wrapText = wrapBool)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "fonts" -> inFonts = false
                        "font" -> {
                            if (inFonts) {
                                inFont = false
                                fonts.add(
                                    FontStyle(
                                        isBold = currentFontBold,
                                        isItalic = currentFontItalic,
                                        isUnderline = currentFontUnderline,
                                        colorHex = currentFontColor
                                    )
                                )
                            }
                        }
                        "cellXfs" -> inCellXfs = false
                    }
                }
            }
            eventType = parser.next()
        }

        return cellXfs.map { xf ->
            val font = fonts.getOrNull(xf.fontId)
            ResolvedCellStyle(
                isBold = font?.isBold ?: false,
                isItalic = font?.isItalic ?: false,
                isUnderline = font?.isUnderline ?: false,
                alignment = xf.alignment,
                wrapText = xf.wrapText,
                colorHex = font?.colorHex
            )
        }
    }

    private fun parseSharedStrings(stream: InputStream, list: MutableList<String>) {
        val parser = XmlParserUtils.createPullParser()
        parser.setInput(stream, "UTF-8")

        var eventType = parser.eventType
        val currentStr = StringBuilder()
        var insideSi = false
        var insideT = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> {
                            insideSi = true
                            currentStr.setLength(0)
                        }
                        "t" -> {
                            insideT = true
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideSi && insideT) {
                        currentStr.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> insideT = false
                        "si" -> {
                            insideSi = false
                            list.add(currentStr.toString())
                        }
                    }
                }
            }
            eventType = parser.next()
        }
    }

    private fun parseWorkbook(stream: InputStream, list: MutableList<Pair<String, String>>) {
        val parser = XmlParserUtils.createPullParser()
        parser.setInput(stream, "UTF-8")

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name == "sheet") {
                val name = parser.getAttributeValue(null, "name") ?: "Sheet"
                val sheetId = parser.getAttributeValue(null, "sheetId") ?: ""
                list.add(Pair(name, sheetId))
            }
            eventType = parser.next()
        }
    }

    private fun parseWorksheet(
        stream: InputStream,
        sheetName: String,
        sharedStrings: List<String>,
        styles: List<ResolvedCellStyle> = emptyList(),
        charts: List<ChartModel> = emptyList()
    ): ExcelSheet {
        val parser = XmlParserUtils.createPullParser()
        parser.setInput(stream, "UTF-8")

        val rows = mutableListOf<ExcelRow>()
        var maxColumns = 0

        var currentRowCells = mutableListOf<ExcelCell>()
        var currentRowIndex = 1
        var currentCellRef = ""
        var currentCellType = ""
        var currentCellStyleIndex = 0
        var cellValue = ""
        var insideValue = false
        var currentCellFormula: String? = null
        var insideFormula = false
        val formulaBuilder = StringBuilder()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> {
                            currentRowCells = mutableListOf()
                            currentRowIndex = parser.getAttributeValue(null, "r")?.toIntOrNull() ?: (rows.size + 1)
                        }
                        "c" -> {
                            currentCellRef = parser.getAttributeValue(null, "r") ?: ""
                            currentCellType = parser.getAttributeValue(null, "t") ?: ""
                            currentCellStyleIndex = parser.getAttributeValue(null, "s")?.toIntOrNull() ?: 0
                            cellValue = ""
                            currentCellFormula = null
                        }
                        "f" -> {
                            insideFormula = true
                            formulaBuilder.setLength(0)
                        }
                        "v" -> {
                            insideValue = true
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideValue) {
                        cellValue = parser.text
                    } else if (insideFormula) {
                        formulaBuilder.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> {
                            insideValue = false
                        }
                        "f" -> {
                            insideFormula = false
                            val f = formulaBuilder.toString().trim()
                            if (f.isNotEmpty()) {
                                currentCellFormula = if (f.startsWith("=")) f else "=$f"
                            }
                        }
                        "c" -> {
                            val resolvedText = when (currentCellType) {
                                "s" -> {
                                    val index = cellValue.toIntOrNull()
                                    if (index != null && index in sharedStrings.indices) {
                                        sharedStrings[index]
                                    } else cellValue
                                }
                                "b" -> if (cellValue == "1") "TRUE" else "FALSE"
                                else -> cellValue
                            }

                            val colIdx = colLetterToIndex(currentCellRef)
                            val isHeader = currentRowIndex == 1
                            val isNumeric = currentCellType != "s" && cellValue.toDoubleOrNull() != null

                            val style = styles.getOrNull(currentCellStyleIndex)
                            val isBold = isHeader || (style?.isBold ?: false)
                            val isItalic = style?.isItalic ?: false
                            val isUnderline = style?.isUnderline ?: false
                            val alignment = style?.alignment ?: (if (isNumeric) ExcelAlignment.RIGHT else ExcelAlignment.LEFT)
                            val wrapText = style?.wrapText ?: false
                            val colorHex = style?.colorHex

                            currentRowCells.add(
                                ExcelCell(
                                    columnIndex = colIdx,
                                    reference = currentCellRef,
                                    value = resolvedText,
                                    formula = currentCellFormula,
                                    isHeader = isHeader,
                                    isNumeric = isNumeric,
                                    isBold = isBold,
                                    isItalic = isItalic,
                                    isUnderline = isUnderline,
                                    alignment = alignment,
                                    wrapText = wrapText,
                                    colorHex = colorHex
                                )
                            )
                            maxColumns = maxOf(maxColumns, colIdx + 1)
                        }
                        "row" -> {
                            if (currentRowCells.isNotEmpty()) {
                                rows.add(ExcelRow(currentRowIndex, currentRowCells))
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        return ExcelSheet(sheetName, rows, maxColumns, charts)
    }

    private fun parseCsv(stream: InputStream): ExcelWorkbookModel {
        val rows = mutableListOf<ExcelRow>()
        var maxColumns = 0

        BufferedReader(InputStreamReader(stream, "UTF-8")).useLines { lines ->
            var rowIndex = 1
            lines.forEach { line ->
                val tokens = line.split(",")
                val cells = tokens.mapIndexed { colIndex, text ->
                    val cleanText = text.trim().removeSurrounding("\"")
                    val isNum = cleanText.toDoubleOrNull() != null
                    ExcelCell(
                        columnIndex = colIndex,
                        reference = "${getColumnName(colIndex)}$rowIndex",
                        value = cleanText,
                        isHeader = rowIndex == 1,
                        isNumeric = isNum,
                        isBold = rowIndex == 1,
                        alignment = if (isNum) ExcelAlignment.RIGHT else ExcelAlignment.LEFT
                    )
                }
                if (cells.isNotEmpty()) {
                    rows.add(ExcelRow(rowIndex, cells))
                    maxColumns = maxOf(maxColumns, cells.size)
                }
                rowIndex++
            }
        }

        return ExcelWorkbookModel(listOf(ExcelSheet("CSV", rows, maxColumns)))
    }

    private fun colLetterToIndex(ref: String): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase()
        var index = 0
        for (char in letters) {
            index = index * 26 + (char - 'A' + 1)
        }
        return (index - 1).coerceAtLeast(0)
    }

    private fun getColumnName(colIndex: Int): String {
        var index = colIndex
        val sb = StringBuilder()
        while (index >= 0) {
            sb.insert(0, ('A' + (index % 26)))
            index = (index / 26) - 1
        }
        return sb.toString()
    }
}
