package com.doclite.app.parser

import com.doclite.app.model.ChartModel
import com.doclite.app.model.ExcelAlignment
import com.doclite.app.model.ExcelCell
import com.doclite.app.model.ExcelCellBorderSide
import com.doclite.app.model.ExcelCellBorders
import com.doclite.app.model.ExcelMergeRange
import com.doclite.app.model.ExcelRow
import com.doclite.app.model.ExcelSheet
import com.doclite.app.model.ExcelVerticalAlignment
import com.doclite.app.model.ExcelWorkbookModel
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import kotlin.math.roundToInt

data class ResolvedCellStyle(
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val alignment: ExcelAlignment? = null,
    val verticalAlignment: ExcelVerticalAlignment = ExcelVerticalAlignment.BOTTOM,
    val wrapText: Boolean = false,
    val colorHex: String? = null,
    val backgroundColorHex: String? = null,
    val fontSizeSp: Float? = null,
    val borders: ExcelCellBorders? = null
)

private data class FontStyle(
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val colorHex: String? = null,
    val fontSizeSp: Float? = null
)

private data class CellXfStyle(
    val fontId: Int = 0,
    val fillId: Int = 0,
    val borderId: Int = 0,
    val alignment: ExcelAlignment? = null,
    val verticalAlignment: ExcelVerticalAlignment = ExcelVerticalAlignment.BOTTOM,
    val wrapText: Boolean = false
)

/**
 * High-performance, low-RAM streaming XLSX & CSV spreadsheet parser.
 * Parses shared strings, theme colors, fonts, fills, borders, column widths,
 * row heights, merged cells, alignments, formulas, and charts.
 */
object XlsxStreamingParser {

    // Standard OOXML indexed color palette (indices 0..63)
    private val INDEXED_COLORS = arrayOf(
        "000000", "FFFFFF", "FF0000", "00FF00", "0000FF", "FFFF00", "FF00FF", "00FFFF",
        "000000", "FFFFFF", "FF0000", "00FF00", "0000FF", "FFFF00", "FF00FF", "00FFFF",
        "800000", "008000", "000080", "808000", "800080", "008080", "C0C0C0", "808080",
        "9999FF", "993366", "FFFFCC", "CCFFFF", "660066", "FF8080", "0066CC", "CCCCFF",
        "000080", "FF00FF", "FFFF00", "00FFFF", "800080", "800000", "008080", "0000FF",
        "00CCFF", "CCFFFF", "CCFFCC", "FFFF99", "99CCFF", "FF99CC", "CC99FF", "FFCC99",
        "3366FF", "33CCCC", "99CC00", "FFCC00", "FF9900", "FF6600", "666699", "969696",
        "003366", "339966", "003300", "333300", "993300", "993366", "333399", "333333"
    )

    // Default Office theme palette (indices 0..9: lt1, dk1, lt2, dk2, accent1..6)
    private val DEFAULT_THEME_COLORS = listOf(
        "FFFFFF", "000000", "EEECE1", "1F497D",
        "4F81BD", "C0504D", "9BBB59", "8064A2", "4BACC6", "F79646"
    )

    fun parse(inputStream: InputStream, isCsv: Boolean = false): ExcelWorkbookModel {
        if (isCsv) {
            return parseCsv(inputStream)
        }

        val sharedStrings = mutableListOf<String>()
        val sheetEntries = mutableListOf<Pair<String, String>>() // (sheetName, rId)
        val workbookRels = mutableMapOf<String, String>() // rId -> target path
        val sheetXmls = mutableMapOf<String, ByteArray>()
        val charts = mutableListOf<ChartModel>()
        var stylesBytes: ByteArray? = null
        val themeColors = DEFAULT_THEME_COLORS.toMutableList()

        ZipInputStream(inputStream).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                when {
                    entry.name == "xl/sharedStrings.xml" -> {
                        parseSharedStrings(zip, sharedStrings)
                    }
                    entry.name == "xl/theme/theme1.xml" -> {
                        parseThemeColors(zip.readBytes(), themeColors)
                    }
                    entry.name == "xl/styles.xml" -> {
                        stylesBytes = zip.readBytes()
                    }
                    entry.name == "xl/workbook.xml" -> {
                        parseWorkbook(zip, sheetEntries)
                    }
                    entry.name == "xl/_rels/workbook.xml.rels" -> {
                        parseWorkbookRels(zip, workbookRels)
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

        val styles = stylesBytes?.let { parseStyles(it.inputStream(), themeColors) } ?: emptyList()
        val sheets = mutableListOf<ExcelSheet>()

        if (sheetEntries.isNotEmpty()) {
            for ((index, pair) in sheetEntries.withIndex()) {
                val sheetName = pair.first
                val rId = pair.second
                val relTarget = workbookRels[rId]
                val resolvedPath = when {
                    relTarget == null -> "xl/worksheets/sheet${index + 1}.xml"
                    relTarget.startsWith("/xl/") -> relTarget.removePrefix("/")
                    relTarget.startsWith("xl/") -> relTarget
                    else -> "xl/${relTarget.removePrefix("/")}"
                }
                val xmlBytes = sheetXmls[resolvedPath]
                    ?: sheetXmls["xl/worksheets/sheet${index + 1}.xml"]
                    ?: sheetXmls.values.elementAtOrNull(index)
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

    private fun parseThemeColors(bytes: ByteArray, outColors: MutableList<String>) {
        try {
            val parser = XmlParserUtils.createPullParser()
            parser.setInput(bytes.inputStream(), "UTF-8")
            val slotMap = mutableMapOf<String, String>()
            var currentSlot: String? = null
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "lt1", "dk1", "lt2", "dk2",
                            "accent1", "accent2", "accent3", "accent4", "accent5", "accent6" -> {
                                currentSlot = parser.name
                            }
                            "srgbClr" -> {
                                val v = parser.getAttributeValue(null, "val")
                                if (currentSlot != null && !v.isNullOrBlank()) {
                                    slotMap[currentSlot!!] = v.takeLast(6).uppercase()
                                }
                            }
                            "sysClr" -> {
                                val v = parser.getAttributeValue(null, "lastClr")
                                    ?: parser.getAttributeValue(null, "val")
                                if (currentSlot != null && !v.isNullOrBlank() && v.length >= 6) {
                                    slotMap[currentSlot!!] = v.takeLast(6).uppercase()
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == currentSlot) currentSlot = null
                    }
                }
                eventType = parser.next()
            }
            val orderedKeys = listOf("lt1", "dk1", "lt2", "dk2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6")
            orderedKeys.forEachIndexed { idx, key ->
                slotMap[key]?.let { hex ->
                    if (idx < outColors.size) outColors[idx] = hex
                }
            }
        } catch (_: Throwable) {
            // Keep default theme colors
        }
    }

    private fun resolveColorAttr(parser: XmlPullParser, themeColors: List<String>): String? {
        val rgb = parser.getAttributeValue(null, "rgb")
        val theme = parser.getAttributeValue(null, "theme")?.toIntOrNull()
        val indexed = parser.getAttributeValue(null, "indexed")?.toIntOrNull()
        val tint = parser.getAttributeValue(null, "tint")?.toDoubleOrNull()

        val baseHex = when {
            !rgb.isNullOrBlank() -> {
                // ARGB 8 chars: ignore fully transparent "00xxxxxx"
                if (rgb.length == 8 && rgb.startsWith("00", ignoreCase = true)) null
                else rgb.takeLast(6).uppercase()
            }
            theme != null && theme in themeColors.indices -> themeColors[theme]
            indexed != null && indexed in INDEXED_COLORS.indices -> INDEXED_COLORS[indexed]
            else -> null
        } ?: return null

        return if (tint != null && tint != 0.0) applyTint(baseHex, tint) else baseHex
    }

    private fun applyTint(hex: String, tint: Double): String {
        return try {
            val c = android.graphics.Color.parseColor("#$hex")
            var r = android.graphics.Color.red(c)
            var g = android.graphics.Color.green(c)
            var b = android.graphics.Color.blue(c)
            if (tint < 0) {
                val factor = 1.0 + tint
                r = (r * factor).roundToInt().coerceIn(0, 255)
                g = (g * factor).roundToInt().coerceIn(0, 255)
                b = (b * factor).roundToInt().coerceIn(0, 255)
            } else {
                r = (r + (255 - r) * tint).roundToInt().coerceIn(0, 255)
                g = (g + (255 - g) * tint).roundToInt().coerceIn(0, 255)
                b = (b + (255 - b) * tint).roundToInt().coerceIn(0, 255)
            }
            String.format("%02X%02X%02X", r, g, b)
        } catch (_: Throwable) {
            hex
        }
    }

    private fun parseStyles(stream: InputStream, themeColors: List<String>): List<ResolvedCellStyle> {
        val parser = XmlParserUtils.createPullParser()
        parser.setInput(stream, "UTF-8")

        val fonts = mutableListOf<FontStyle>()
        val fills = mutableListOf<String?>()
        val borders = mutableListOf<ExcelCellBorders?>()
        val cellXfs = mutableListOf<CellXfStyle>()

        var inFonts = false
        var inFont = false
        var currentFontBold = false
        var currentFontItalic = false
        var currentFontUnderline = false
        var currentFontColor: String? = null
        var currentFontSize: Float? = null

        var inFills = false
        var inFill = false
        var currentFillPattern: String? = null
        var currentFillFg: String? = null
        var currentFillBg: String? = null

        var inBorders = false
        var inBorder = false
        var currentBorderSide: String? = null
        var currentBorderStyle: String? = null
        var currentBorderColor: String? = null
        var bLeft: ExcelCellBorderSide? = null
        var bRight: ExcelCellBorderSide? = null
        var bTop: ExcelCellBorderSide? = null
        var bBottom: ExcelCellBorderSide? = null

        var inCellXfs = false

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "fonts" -> inFonts = true
                        "font" -> if (inFonts) {
                            inFont = true
                            currentFontBold = false
                            currentFontItalic = false
                            currentFontUnderline = false
                            currentFontColor = null
                            currentFontSize = null
                        }
                        "b" -> if (inFont) {
                            val valAttr = parser.getAttributeValue(null, "val")
                            currentFontBold = valAttr != "0" && valAttr != "false"
                        }
                        "i" -> if (inFont) {
                            val valAttr = parser.getAttributeValue(null, "val")
                            currentFontItalic = valAttr != "0" && valAttr != "false"
                        }
                        "u" -> if (inFont) {
                            val valAttr = parser.getAttributeValue(null, "val")
                            currentFontUnderline = valAttr != "none"
                        }
                        "sz" -> if (inFont) {
                            currentFontSize = parser.getAttributeValue(null, "val")?.toFloatOrNull()
                        }
                        "color" -> {
                            val resolved = resolveColorAttr(parser, themeColors)
                            if (inFont) currentFontColor = resolved
                            else if (inBorder && currentBorderSide != null) currentBorderColor = resolved
                        }
                        "fills" -> inFills = true
                        "fill" -> if (inFills) {
                            inFill = true
                            currentFillPattern = null
                            currentFillFg = null
                            currentFillBg = null
                        }
                        "patternFill" -> if (inFill) {
                            currentFillPattern = parser.getAttributeValue(null, "patternType")
                        }
                        "fgColor" -> if (inFill) {
                            currentFillFg = resolveColorAttr(parser, themeColors)
                        }
                        "bgColor" -> if (inFill) {
                            currentFillBg = resolveColorAttr(parser, themeColors)
                        }
                        "borders" -> inBorders = true
                        "border" -> if (inBorders) {
                            inBorder = true
                            bLeft = null; bRight = null; bTop = null; bBottom = null
                            currentBorderSide = null
                        }
                        "left", "right", "top", "bottom" -> if (inBorder) {
                            currentBorderSide = parser.name
                            currentBorderStyle = parser.getAttributeValue(null, "style")
                            currentBorderColor = null
                        }
                        "cellXfs" -> inCellXfs = true
                        "xf" -> if (inCellXfs) {
                            val fontId = parser.getAttributeValue(null, "fontId")?.toIntOrNull() ?: 0
                            val fillId = parser.getAttributeValue(null, "fillId")?.toIntOrNull() ?: 0
                            val borderId = parser.getAttributeValue(null, "borderId")?.toIntOrNull() ?: 0
                            cellXfs.add(CellXfStyle(fontId = fontId, fillId = fillId, borderId = borderId))
                        }
                        "alignment" -> if (inCellXfs && cellXfs.isNotEmpty()) {
                            val lastIndex = cellXfs.lastIndex
                            val last = cellXfs[lastIndex]
                            val horiz = parser.getAttributeValue(null, "horizontal")
                            val algn = when (horiz) {
                                "center", "centerContinuous" -> ExcelAlignment.CENTER
                                "right" -> ExcelAlignment.RIGHT
                                "justify", "distributed" -> ExcelAlignment.JUSTIFY
                                "left" -> ExcelAlignment.LEFT
                                else -> null // Let numeric cells default to RIGHT
                            }
                            val vert = parser.getAttributeValue(null, "vertical")
                            val vAlgn = when (vert) {
                                "top" -> ExcelVerticalAlignment.TOP
                                "center", "distributed", "justify" -> ExcelVerticalAlignment.CENTER
                                else -> ExcelVerticalAlignment.BOTTOM
                            }
                            val wrap = parser.getAttributeValue(null, "wrapText")
                            val wrapBool = wrap == "1" || wrap == "true"
                            cellXfs[lastIndex] = last.copy(
                                alignment = algn,
                                verticalAlignment = vAlgn,
                                wrapText = wrapBool
                            )
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "fonts" -> inFonts = false
                        "font" -> if (inFonts) {
                            inFont = false
                            fonts.add(
                                FontStyle(
                                    isBold = currentFontBold,
                                    isItalic = currentFontItalic,
                                    isUnderline = currentFontUnderline,
                                    colorHex = currentFontColor,
                                    fontSizeSp = currentFontSize
                                )
                            )
                        }
                        "fills" -> inFills = false
                        "fill" -> if (inFills) {
                            inFill = false
                            val bgHex = when (currentFillPattern) {
                                null, "none", "gray125", "gray0625" -> null
                                else -> currentFillFg ?: currentFillBg
                            }
                            fills.add(bgHex)
                        }
                        "borders" -> inBorders = false
                        "left", "right", "top", "bottom" -> if (inBorder && currentBorderSide == parser.name) {
                            val sideObj = currentBorderStyle?.let { st ->
                                if (st == "none") null else ExcelCellBorderSide(st, currentBorderColor)
                            }
                            when (currentBorderSide) {
                                "left" -> bLeft = sideObj
                                "right" -> bRight = sideObj
                                "top" -> bTop = sideObj
                                "bottom" -> bBottom = sideObj
                            }
                            currentBorderSide = null
                        }
                        "border" -> if (inBorders) {
                            inBorder = false
                            val hasAny = bLeft != null || bRight != null || bTop != null || bBottom != null
                            borders.add(if (hasAny) ExcelCellBorders(bTop, bBottom, bLeft, bRight) else null)
                        }
                        "cellXfs" -> inCellXfs = false
                    }
                }
            }
            eventType = parser.next()
        }

        return cellXfs.map { xf ->
            val font = fonts.getOrNull(xf.fontId)
            val fillBg = fills.getOrNull(xf.fillId)
            val border = borders.getOrNull(xf.borderId)
            ResolvedCellStyle(
                isBold = font?.isBold ?: false,
                isItalic = font?.isItalic ?: false,
                isUnderline = font?.isUnderline ?: false,
                alignment = xf.alignment,
                verticalAlignment = xf.verticalAlignment,
                wrapText = xf.wrapText,
                colorHex = font?.colorHex,
                backgroundColorHex = fillBg,
                fontSizeSp = font?.fontSizeSp,
                borders = border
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
                        "t" -> insideT = true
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
                val rId = parser.getAttributeValue(null, "id")
                    ?: (0 until parser.attributeCount).firstNotNullOfOrNull { i ->
                        if (parser.getAttributeName(i).endsWith("id")) parser.getAttributeValue(i) else null
                    }
                    ?: parser.getAttributeValue(null, "sheetId")
                    ?: ""
                list.add(Pair(name, rId))
            }
            eventType = parser.next()
        }
    }

    private fun parseWorkbookRels(stream: InputStream, map: MutableMap<String, String>) {
        try {
            val parser = XmlParserUtils.createPullParser()
            parser.setInput(stream, "UTF-8")
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG && parser.name == "Relationship") {
                    val id = parser.getAttributeValue(null, "Id")
                    val target = parser.getAttributeValue(null, "Target")
                    if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                        map[id] = target
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Throwable) {}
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

        val rawRows = mutableListOf<ExcelRow>()
        val columnWidthsDp = mutableMapOf<Int, Float>()
        val mergedRanges = mutableListOf<ExcelMergeRange>()
        var defaultRowHeightPt = 20f
        var maxColumns = 0

        var currentRowCells = mutableListOf<ExcelCell>()
        var currentRowIndex = 1
        var currentRowHeightPt: Float? = null
        var currentCellRef = ""
        var currentCellType = ""
        var currentCellStyleIndex = 0
        var cellValue = StringBuilder()
        var insideValue = false
        var insideInlineStr = false
        var insideInlineT = false
        var currentCellFormula: String? = null
        var insideFormula = false
        val formulaBuilder = StringBuilder()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "sheetFormatPr" -> {
                            parser.getAttributeValue(null, "defaultRowHeight")?.toFloatOrNull()?.let {
                                if (it > 4f) defaultRowHeightPt = it
                            }
                        }
                        "col" -> {
                            val minC = parser.getAttributeValue(null, "min")?.toIntOrNull()
                            val maxC = parser.getAttributeValue(null, "max")?.toIntOrNull()
                            val widthChars = parser.getAttributeValue(null, "width")?.toFloatOrNull()
                            if (minC != null && maxC != null && widthChars != null && widthChars > 0f) {
                                // MS Excel character width -> Dp (~7.5dp per char + cell padding)
                                val widthDp = (widthChars * 7.5f + 12f).coerceIn(36f, 360f)
                                val safeMax = maxC.coerceAtMost(minC + 200)
                                for (c in minC..safeMax) {
                                    columnWidthsDp[c - 1] = widthDp
                                }
                            }
                        }
                        "row" -> {
                            currentRowCells = mutableListOf()
                            currentRowIndex = parser.getAttributeValue(null, "r")?.toIntOrNull() ?: (rawRows.size + 1)
                            currentRowHeightPt = parser.getAttributeValue(null, "ht")?.toFloatOrNull()
                        }
                        "c" -> {
                            currentCellRef = parser.getAttributeValue(null, "r") ?: ""
                            currentCellType = parser.getAttributeValue(null, "t") ?: ""
                            currentCellStyleIndex = parser.getAttributeValue(null, "s")?.toIntOrNull() ?: 0
                            cellValue.setLength(0)
                            currentCellFormula = null
                        }
                        "f" -> {
                            insideFormula = true
                            formulaBuilder.setLength(0)
                        }
                        "v" -> insideValue = true
                        "is" -> insideInlineStr = true
                        "t" -> if (insideInlineStr) insideInlineT = true
                        "mergeCell" -> {
                            val ref = parser.getAttributeValue(null, "ref")
                            parseMergeRange(ref)?.let { range ->
                                mergedRanges.add(range)
                                maxColumns = maxOf(maxColumns, range.endCol + 1)
                            }
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideValue || insideInlineT) {
                        cellValue.append(parser.text)
                    } else if (insideFormula) {
                        formulaBuilder.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> insideValue = false
                        "t" -> insideInlineT = false
                        "is" -> insideInlineStr = false
                        "f" -> {
                            insideFormula = false
                            val f = formulaBuilder.toString().trim()
                            if (f.isNotEmpty()) {
                                currentCellFormula = if (f.startsWith("=")) f else "=$f"
                            }
                        }
                        "c" -> {
                            val rawVal = cellValue.toString()
                            val resolvedText = when (currentCellType) {
                                "s" -> {
                                    val index = rawVal.toIntOrNull()
                                    if (index != null && index in sharedStrings.indices) {
                                        sharedStrings[index]
                                    } else rawVal
                                }
                                "b" -> if (rawVal == "1") "TRUE" else "FALSE"
                                else -> rawVal
                            }

                            val colIdx = colLetterToIndex(currentCellRef)
                            val isHeader = currentRowIndex == 1
                            val isNumeric = currentCellType != "s" && currentCellType != "inlineStr" && rawVal.toDoubleOrNull() != null

                            val style = styles.getOrNull(currentCellStyleIndex)
                            val isBold = style?.isBold ?: false
                            val isItalic = style?.isItalic ?: false
                            val isUnderline = style?.isUnderline ?: false
                            val alignment = style?.alignment ?: (if (isNumeric) ExcelAlignment.RIGHT else ExcelAlignment.LEFT)
                            val verticalAlignment = style?.verticalAlignment ?: ExcelVerticalAlignment.BOTTOM
                            val wrapText = style?.wrapText ?: false
                            val colorHex = style?.colorHex
                            val backgroundColorHex = style?.backgroundColorHex
                            val fontSizeSp = style?.fontSizeSp
                            val borders = style?.borders

                            // Include cell if it has text, formula, background fill, or borders
                            if (resolvedText.isNotEmpty() || currentCellFormula != null || backgroundColorHex != null || borders != null) {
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
                                        verticalAlignment = verticalAlignment,
                                        wrapText = wrapText,
                                        colorHex = colorHex,
                                        backgroundColorHex = backgroundColorHex,
                                        fontSizeSp = fontSizeSp,
                                        borders = borders
                                    )
                                )
                                maxColumns = maxOf(maxColumns, colIdx + 1)
                            }
                        }
                        "row" -> {
                            if (currentRowCells.isNotEmpty() || currentRowHeightPt != null) {
                                rawRows.add(ExcelRow(currentRowIndex, currentRowCells, currentRowHeightPt))
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        // Fill in empty spacer rows between row indices (up to max 50 consecutive blank rows)
        // so visual vertical spacing matches MS Excel
        val finalRows = mutableListOf<ExcelRow>()
        val lastRowIdx = maxOf(
            rawRows.lastOrNull()?.rowIndex ?: 0,
            mergedRanges.maxOfOrNull { it.endRow } ?: 0
        )
        val rowByIdx = rawRows.associateBy { it.rowIndex }
        var expected = 1
        while (expected <= lastRowIdx) {
            val existing = rowByIdx[expected]
            if (existing != null) {
                finalRows.add(existing)
                expected++
            } else {
                // Find next populated row
                val nextPopulated = rawRows.firstOrNull { it.rowIndex > expected }?.rowIndex ?: (lastRowIdx + 1)
                val gap = (nextPopulated - expected).coerceAtMost(20)
                repeat(gap) { offset ->
                    finalRows.add(ExcelRow(expected + offset, emptyList(), defaultRowHeightPt))
                }
                expected = nextPopulated
            }
        }

        return ExcelSheet(
            name = sheetName,
            rows = finalRows,
            maxColumns = maxColumns,
            charts = charts,
            columnWidthsDp = columnWidthsDp,
            mergedRanges = mergedRanges,
            defaultRowHeightPt = defaultRowHeightPt
        )
    }

    private fun parseMergeRange(ref: String?): ExcelMergeRange? {
        if (ref.isNullOrBlank() || !ref.contains(":")) return null
        val parts = ref.split(":")
        if (parts.size != 2) return null
        val startCol = colLetterToIndex(parts[0])
        val startRow = parts[0].dropWhile { it.isLetter() }.toIntOrNull() ?: return null
        val endCol = colLetterToIndex(parts[1])
        val endRow = parts[1].dropWhile { it.isLetter() }.toIntOrNull() ?: return null
        if (endRow < startRow || endCol < startCol) return null
        return ExcelMergeRange(startRow, startCol, endRow, endCol)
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
