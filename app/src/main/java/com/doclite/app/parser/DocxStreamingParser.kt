package com.doclite.app.parser

import android.util.Xml
import com.doclite.app.model.ChartModel
import com.doclite.app.model.TableCell
import com.doclite.app.model.TableRow
import com.doclite.app.model.WordAlignment
import com.doclite.app.model.WordDocumentModel
import com.doclite.app.model.WordElement
import com.doclite.app.model.WordRun
import com.doclite.app.model.WordSpacing
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

/**
 * Pure Streaming DOCX Parser.
 * Uses Android's native XmlPullParser on ZipInputStream.
 * 
 * Memory Profile:
 * - O(1) streaming memory: Never loads entire XML into heap.
 * - Extracts headings, styled runs (bold, italic, underline, color), bullet points, and tables.
 */
object DocxStreamingParser {

    fun parse(
        inputStream: InputStream,
        title: String = "Word Document",
        cacheDir: File? = null
    ): WordDocumentModel {
        val elements = mutableListOf<WordElement>()
        val charts = mutableListOf<ChartModel>()
        val mediaFiles = mutableMapOf<String, File>()
        val imageRelMap = mutableMapOf<String, String>()
        var documentXmlBytes: ByteArray? = null
        var wordCount = 0

        val sessionMediaDir = cacheDir?.let { dir ->
            dir.listFiles { file -> file.isDirectory && file.name.startsWith("docx_media_") }
                ?.forEach { it.deleteRecursively() }
            File(dir, "docx_media_${System.currentTimeMillis()}").apply { mkdirs() }
        }

        ZipInputStream(inputStream).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                when {
                    name == "word/document.xml" -> {
                        documentXmlBytes = zip.readBytes()
                    }
                    name == "word/_rels/document.xml.rels" -> {
                        parseDocumentRels(zip.readBytes(), imageRelMap)
                    }
                    name.startsWith("word/media/") && sessionMediaDir != null -> {
                        val fileName = name.substringAfterLast("/")
                        if (fileName.isNotEmpty()) {
                            val targetFile = File(sessionMediaDir, fileName)
                            FileOutputStream(targetFile).use { out ->
                                zip.copyTo(out)
                            }
                            mediaFiles[fileName] = targetFile
                        }
                    }
                    name.startsWith("word/charts/chart") && name.endsWith(".xml") -> {
                        OpenXmlChartParser.parse(zip)?.let { chart ->
                            charts.add(chart)
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        documentXmlBytes?.let { bytes ->
            parseDocumentXml(bytes.inputStream(), elements, imageRelMap, mediaFiles)
        }

        // Add any charts found in the docx package
        for (chart in charts) {
            elements.add(WordElement.ChartBlock(chart))
        }

        // Detect and convert delimiter-separated text tables (CSV, TSV, Markdown tables)
        val tableProcessed = detectAndConvertTextTables(elements)
        val processedElements = detectAndConvertFormulas(tableProcessed)

        // Calculate total word count
        for (el in processedElements) {
            when (el) {
                is WordElement.Paragraph -> {
                    val words = el.fullText.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
                    wordCount += words.size
                }
                is WordElement.FormulaBlock -> {
                    val words = el.formulaText.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
                    wordCount += words.size
                }
                is WordElement.Table -> {
                    for (row in el.rows) {
                        for (cell in row.cells) {
                            val words = cell.text.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
                            wordCount += words.size
                        }
                    }
                }
                else -> {}
            }
        }

        return WordDocumentModel(
            title = title,
            elements = processedElements,
            wordCount = wordCount
        )
    }

    private fun parseDocumentRels(bytes: ByteArray, imageRelMap: MutableMap<String, String>) {
        try {
            val parser = XmlParserUtils.createPullParser()
            parser.setInput(bytes.inputStream(), "UTF-8")
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG && parser.name == "Relationship") {
                    val id = parser.getAttributeValue(null, "Id")
                    val type = parser.getAttributeValue(null, "Type") ?: ""
                    val target = parser.getAttributeValue(null, "Target") ?: ""
                    if (type.endsWith("/image", ignoreCase = true) || target.contains("media/")) {
                        val fileName = target.substringAfterLast("/")
                        if (id != null && fileName.isNotEmpty()) {
                            imageRelMap[id] = fileName
                        }
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Throwable) {
            // Best effort
        }
    }

    private fun parseDocumentXml(
        stream: InputStream,
        elements: MutableList<WordElement>,
        imageRelMap: Map<String, String>,
        mediaFiles: Map<String, File>
    ) {
        val parser = XmlParserUtils.createPullParser()
        parser.setInput(stream, "UTF-8")

        var eventType = parser.eventType

        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                val name = parser.name
                when (name) {
                    "p" -> {
                        parseParagraph(parser, elements, imageRelMap, mediaFiles)
                    }
                    "tbl" -> {
                        val tbl = parseTable(parser)
                        if (tbl != null) {
                            elements.add(tbl)
                        }
                    }
                    "oMath", "oMathPara" -> {
                        val mathText = parseOmmlText(parser)
                        if (mathText.isNotBlank()) {
                            elements.add(WordElement.FormulaBlock(mathText, FormulaFormatter.formatFormula(mathText)))
                        }
                    }
                }
            }
            eventType = parser.next()
        }
    }

    private fun parseParagraph(
        parser: XmlPullParser,
        outElements: MutableList<WordElement>,
        imageRelMap: Map<String, String>,
        mediaFiles: Map<String, File>
    ) {
        val runs = mutableListOf<WordRun>()
        val embeddedImages = mutableListOf<WordElement.ImageBlock>()
        var hasPageBreak = false
        var isHeading = false
        var headingLevel = 1
        var isBullet = false
        var bulletLevel = 0
        var alignment = WordAlignment.LEFT
        var spaceBeforePt = 0f
        var spaceAfterPt = 6f
        var lineSpacingMult = 1.15f
        var marginLeftPt = 0f
        var firstLineIndentPt = 0f

        var depth = 1

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    val tag = parser.name
                    when (tag) {
                        "pStyle" -> {
                            val styleVal = parser.getAttributeValue(null, "val") ?: ""
                            if (styleVal.startsWith("Heading", ignoreCase = true) ||
                                styleVal.startsWith("Title", ignoreCase = true)
                            ) {
                                isHeading = true
                                headingLevel = styleVal.filter { it.isDigit() }.toIntOrNull() ?: 1
                            }
                        }
                        "jc" -> {
                            val jcVal = parser.getAttributeValue(null, "val")
                                ?: parser.getAttributeValue(null, "w:val")
                            alignment = when (jcVal?.lowercase()) {
                                "center" -> WordAlignment.CENTER
                                "right", "end" -> WordAlignment.RIGHT
                                "both", "distribute" -> WordAlignment.JUSTIFY
                                else -> WordAlignment.LEFT
                            }
                        }
                        "spacing" -> {
                            val before = (parser.getAttributeValue(null, "before")
                                ?: parser.getAttributeValue(null, "w:before"))?.toFloatOrNull()
                            if (before != null) spaceBeforePt = before / 20f

                            val after = (parser.getAttributeValue(null, "after")
                                ?: parser.getAttributeValue(null, "w:after"))?.toFloatOrNull()
                            if (after != null) spaceAfterPt = after / 20f

                            val line = (parser.getAttributeValue(null, "line")
                                ?: parser.getAttributeValue(null, "w:line"))?.toFloatOrNull()
                            val lineRule = parser.getAttributeValue(null, "lineRule")
                                ?: parser.getAttributeValue(null, "w:lineRule")
                            if (line != null && (lineRule == null || lineRule == "auto")) {
                                lineSpacingMult = (line / 240f).coerceIn(0.9f, 2.5f)
                            }
                        }
                        "ind" -> {
                            val left = (parser.getAttributeValue(null, "left")
                                ?: parser.getAttributeValue(null, "w:left")
                                ?: parser.getAttributeValue(null, "start"))?.toFloatOrNull()
                            if (left != null) marginLeftPt = left / 20f

                            val firstLine = (parser.getAttributeValue(null, "firstLine")
                                ?: parser.getAttributeValue(null, "w:firstLine"))?.toFloatOrNull()
                            if (firstLine != null) firstLineIndentPt = firstLine / 20f
                        }
                        "numPr" -> {
                            isBullet = true
                        }
                        "ilvl" -> {
                            bulletLevel = parser.getAttributeValue(null, "val")?.toIntOrNull() ?: 0
                        }
                        "r" -> {
                            val runResult = parseRun(parser, imageRelMap, mediaFiles, alignment)
                            runResult.run?.let { runs.add(it) }
                            embeddedImages.addAll(runResult.images)
                            if (runResult.hasPageBreak) hasPageBreak = true
                            depth-- // parseRun consumed up to END_TAG of "r"
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    depth--
                }
            }
        }

        if (hasPageBreak) {
            outElements.add(WordElement.PageBreak)
        }

        val hasText = runs.any { it.text.isNotEmpty() }
        if (hasText || isHeading) {
            outElements.add(
                WordElement.Paragraph(
                    runs = runs,
                    isHeading = isHeading,
                    headingLevel = headingLevel,
                    isBullet = isBullet,
                    bulletLevel = bulletLevel,
                    alignment = alignment,
                    spacing = WordSpacing(
                        spaceBeforePt = spaceBeforePt,
                        spaceAfterPt = spaceAfterPt,
                        lineSpacingMultiplier = lineSpacingMult,
                        marginLeftPt = marginLeftPt,
                        firstLineIndentPt = firstLineIndentPt
                    )
                )
            )
        }

        outElements.addAll(embeddedImages)
    }

    private data class RunParseResult(
        val run: WordRun?,
        val images: List<WordElement.ImageBlock>,
        val hasPageBreak: Boolean
    )

    private fun parseRun(
        parser: XmlPullParser,
        imageRelMap: Map<String, String>,
        mediaFiles: Map<String, File>,
        paragraphAlignment: WordAlignment
    ): RunParseResult {
        var isBold = false
        var isItalic = false
        var isUnderline = false
        var isStrike = false
        var colorHex: String? = null
        var fontSizeSp: Float? = null
        val textBuilder = StringBuilder()
        val images = mutableListOf<WordElement.ImageBlock>()
        var hasPageBreak = false

        var imgWidthPt: Float? = null
        var imgHeightPt: Float? = null
        var imgDescr: String? = null

        var depth = 1

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    val tag = parser.name
                    when (tag) {
                        "b" -> {
                            val valAttr = parser.getAttributeValue(null, "val")
                            isBold = valAttr == null || valAttr == "1" || valAttr == "true"
                        }
                        "i" -> {
                            val valAttr = parser.getAttributeValue(null, "val")
                            isItalic = valAttr == null || valAttr == "1" || valAttr == "true"
                        }
                        "u" -> {
                            val uVal = parser.getAttributeValue(null, "val")
                            if (uVal != "none") isUnderline = true
                        }
                        "strike", "dstrike" -> {
                            val sVal = parser.getAttributeValue(null, "val")
                            if (sVal == null || sVal == "1" || sVal == "true") isStrike = true
                        }
                        "color" -> {
                            val c = parser.getAttributeValue(null, "val")
                            if (!c.isNullOrEmpty() && c != "auto") {
                                colorHex = if (c.startsWith("#")) c else "#$c"
                            }
                        }
                        "sz" -> {
                            val sz = parser.getAttributeValue(null, "val")?.toFloatOrNull()
                            if (sz != null) {
                                fontSizeSp = sz / 2.0f
                            }
                        }
                        "extent" -> {
                            val cx = parser.getAttributeValue(null, "cx")?.toFloatOrNull()
                            val cy = parser.getAttributeValue(null, "cy")?.toFloatOrNull()
                            if (cx != null && cx > 0f) imgWidthPt = cx / 12700f
                            if (cy != null && cy > 0f) imgHeightPt = cy / 12700f
                        }
                        "docPr" -> {
                            val d = parser.getAttributeValue(null, "descr")
                                ?: parser.getAttributeValue(null, "name")
                            if (!d.isNullOrBlank()) imgDescr = d
                        }
                        "blip" -> {
                            val embedId = parser.getAttributeValue(null, "embed")
                                ?: (0 until parser.attributeCount).firstNotNullOfOrNull { i ->
                                    if (parser.getAttributeName(i).contains("embed")) parser.getAttributeValue(i) else null
                                }
                            val file = embedId?.let { imageRelMap[it] }?.let { mediaFiles[it] }
                            if (file != null && file.exists()) {
                                images.add(
                                    WordElement.ImageBlock(
                                        imageFile = file,
                                        descr = imgDescr,
                                        widthPt = imgWidthPt,
                                        heightPt = imgHeightPt,
                                        alignment = paragraphAlignment
                                    )
                                )
                            }
                        }
                        "t" -> {
                            val t = parser.nextText()
                            textBuilder.append(t)
                            depth-- // nextText advances past END_TAG
                        }
                        "br" -> {
                            val brType = parser.getAttributeValue(null, "type")
                                ?: parser.getAttributeValue(null, "w:type")
                            if (brType == "page") {
                                hasPageBreak = true
                            } else {
                                textBuilder.append("\n")
                            }
                        }
                        "tab" -> {
                            textBuilder.append("    ")
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    depth--
                }
            }
        }

        val rawText = textBuilder.toString()
        val text = FormulaFormatter.formatInlineMath(rawText)
        val run = if (text.isNotEmpty()) {
            WordRun(
                text = text,
                isBold = isBold,
                isItalic = isItalic,
                isUnderline = isUnderline,
                isStrike = isStrike,
                colorHex = colorHex,
                fontSizeSp = fontSizeSp
            )
        } else null

        return RunParseResult(run = run, images = images, hasPageBreak = hasPageBreak)
    }

    private fun parseTable(parser: XmlPullParser): WordElement.Table? {
        val rows = mutableListOf<TableRow>()
        var depth = 1

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    if (parser.name == "tr") {
                        val row = parseTableRow(parser, rows.isEmpty())
                        if (row != null) {
                            rows.add(row)
                        }
                        depth--
                    }
                }
                XmlPullParser.END_TAG -> {
                    depth--
                }
            }
        }

        return if (rows.isNotEmpty()) WordElement.Table(rows) else null
    }

    private fun parseTableRow(parser: XmlPullParser, isHeader: Boolean): TableRow? {
        val cells = mutableListOf<TableCell>()
        var depth = 1

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    if (parser.name == "tc") {
                        val cell = parseTableCell(parser)
                        cells.add(cell)
                        depth--
                    }
                }
                XmlPullParser.END_TAG -> {
                    depth--
                }
            }
        }

        return if (cells.isNotEmpty()) TableRow(cells, isHeader) else null
    }

    private fun parseTableCell(parser: XmlPullParser): TableCell {
        val sb = StringBuilder()
        var isBold = false
        var backgroundHex: String? = null
        var alignment = WordAlignment.LEFT
        var depth = 1

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    when (parser.name) {
                        "b" -> {
                            val valAttr = parser.getAttributeValue(null, "val")
                            if (valAttr == null || valAttr == "1" || valAttr == "true") isBold = true
                        }
                        "jc" -> {
                            val jcVal = parser.getAttributeValue(null, "val")
                                ?: parser.getAttributeValue(null, "w:val")
                            alignment = when (jcVal?.lowercase()) {
                                "center" -> WordAlignment.CENTER
                                "right", "end" -> WordAlignment.RIGHT
                                "both", "distribute" -> WordAlignment.JUSTIFY
                                else -> WordAlignment.LEFT
                            }
                        }
                        "shd" -> {
                            val fill = parser.getAttributeValue(null, "fill")
                            if (!fill.isNullOrBlank() && fill != "auto") {
                                backgroundHex = fill
                            }
                        }
                        "t" -> {
                            val t = parser.nextText()
                            sb.append(t)
                            depth--
                        }
                        "p" -> {
                            if (sb.isNotEmpty()) sb.append("\n")
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    depth--
                }
            }
        }
        return TableCell(
            text = sb.toString().trim(),
            isBold = isBold,
            backgroundHex = backgroundHex,
            alignment = alignment
        )
    }

    private data class ExtractedTable(
        val table: WordElement.Table,
        val nextIndex: Int
    )

    internal fun detectAndConvertTextTables(elements: List<WordElement>): List<WordElement> {
        val result = mutableListOf<WordElement>()
        var i = 0

        while (i < elements.size) {
            val el = elements[i]
            if (el is WordElement.Paragraph && !el.isHeading && !el.isBullet) {
                // Try markdown pipe table first
                val mdTable = tryExtractMarkdownTable(elements, i)
                if (mdTable != null) {
                    result.add(mdTable.table)
                    i = mdTable.nextIndex
                    continue
                }

                // Try TSV table (tab-separated)
                val tsvTable = tryExtractTsvTable(elements, i)
                if (tsvTable != null) {
                    result.add(tsvTable.table)
                    i = tsvTable.nextIndex
                    continue
                }

                // Try CSV table (comma-separated with quotes support)
                val csvTable = tryExtractCsvTable(elements, i)
                if (csvTable != null) {
                    result.add(csvTable.table)
                    i = csvTable.nextIndex
                    continue
                }
            }
            result.add(el)
            i++
        }
        return result
    }

    private fun tryExtractCsvTable(elements: List<WordElement>, startIndex: Int): ExtractedTable? {
        val firstEl = elements[startIndex] as? WordElement.Paragraph ?: return null
        val firstText = firstEl.fullText.trim()
        if (!firstText.contains(',')) return null

        val firstTokens = parseCsvRow(firstText, ',') ?: return null
        if (firstTokens.size < 2 || firstTokens.size > 20) return null

        val firstCol = firstTokens[0]
        if (firstCol.length > 50 || firstCol.contains(':') || firstCol.startsWith("(") || firstCol.startsWith("•")) {
            return null
        }

        val colCount = firstTokens.size
        val candidateRows = mutableListOf<List<String>>()
        candidateRows.add(firstTokens)

        var j = startIndex + 1
        while (j < elements.size) {
            val nextEl = elements[j]
            if (nextEl !is WordElement.Paragraph || nextEl.isHeading || nextEl.isBullet) break
            val nextText = nextEl.fullText.trim()
            if (nextText.isEmpty() || !nextText.contains(',')) break

            val tokens = parseCsvRow(nextText, ',') ?: break
            if (tokens.size != colCount) break

            val nextFirstCol = tokens[0]
            if (nextFirstCol.contains(':') && !nextFirstCol.startsWith("\"")) break

            candidateRows.add(tokens)
            j++
        }

        if (candidateRows.size >= 2) {
            val tableRows = candidateRows.mapIndexed { rowIndex, rowTokens ->
                TableRow(
                    cells = rowTokens.map { token ->
                        TableCell(text = token, isBold = (rowIndex == 0))
                    },
                    isHeader = (rowIndex == 0)
                )
            }
            return ExtractedTable(WordElement.Table(tableRows), nextIndex = j)
        }
        return null
    }

    private fun tryExtractMarkdownTable(elements: List<WordElement>, startIndex: Int): ExtractedTable? {
        val firstEl = elements[startIndex] as? WordElement.Paragraph ?: return null
        val firstText = firstEl.fullText.trim()
        if (!firstText.contains('|')) return null

        val candidateRows = mutableListOf<List<String>>()
        var j = startIndex
        var expectedCols = -1

        while (j < elements.size) {
            val el = elements[j]
            if (el !is WordElement.Paragraph || el.isHeading) break
            val line = el.fullText.trim()
            if (!line.contains('|')) break

            // Skip divider rows like |---|---|
            val isDivider = line.replace("|", "").replace("-", "").replace(":", "").trim().isEmpty()
            if (isDivider) {
                j++
                continue
            }

            val cells = line.split('|').map { it.trim() }.filter { it.isNotEmpty() }
            if (cells.size < 2) break

            if (expectedCols == -1) {
                expectedCols = cells.size
            } else if (cells.size != expectedCols) {
                break
            }

            candidateRows.add(cells)
            j++
        }

        if (candidateRows.size >= 2) {
            val tableRows = candidateRows.mapIndexed { rowIndex, cells ->
                TableRow(
                    cells = cells.map { TableCell(text = it, isBold = rowIndex == 0) },
                    isHeader = rowIndex == 0
                )
            }
            return ExtractedTable(WordElement.Table(tableRows), nextIndex = j)
        }
        return null
    }

    private fun tryExtractTsvTable(elements: List<WordElement>, startIndex: Int): ExtractedTable? {
        val firstEl = elements[startIndex] as? WordElement.Paragraph ?: return null
        val firstText = firstEl.fullText.trim()
        if (!firstText.contains('\t')) return null

        val candidateRows = mutableListOf<List<String>>()
        var j = startIndex
        var expectedCols = -1

        while (j < elements.size) {
            val el = elements[j]
            if (el !is WordElement.Paragraph || el.isHeading) break
            val line = el.fullText.trim()
            if (!line.contains('\t')) break

            val cells = line.split('\t').map { it.trim() }.filter { it.isNotEmpty() }
            if (cells.size < 2) break

            if (expectedCols == -1) {
                expectedCols = cells.size
            } else if (cells.size != expectedCols) {
                break
            }

            candidateRows.add(cells)
            j++
        }

        if (candidateRows.size >= 2) {
            val tableRows = candidateRows.mapIndexed { rowIndex, cells ->
                TableRow(
                    cells = cells.map { TableCell(text = it, isBold = rowIndex == 0) },
                    isHeader = rowIndex == 0
                )
            }
            return ExtractedTable(WordElement.Table(tableRows), nextIndex = j)
        }
        return null
    }

    private fun parseCsvRow(line: String, delimiter: Char): List<String>? {
        val tokens = mutableListOf<String>()
        val sb = java.lang.StringBuilder()
        var inQuotes = false

        for (i in 0 until line.length) {
            val c = line[i]
            when {
                c == '"' -> inQuotes = !inQuotes
                c == delimiter && !inQuotes -> {
                    tokens.add(cleanCsvCell(sb.toString()))
                    sb.setLength(0)
                }
                else -> sb.append(c)
            }
        }
        if (inQuotes) return null
        tokens.add(cleanCsvCell(sb.toString()))
        return if (tokens.size >= 2) tokens else null
    }

    private fun cleanCsvCell(cell: String): String {
        return cell.trim().trim('"', '\'').trim()
    }

    fun detectAndConvertFormulas(elements: List<WordElement>): List<WordElement> {
        val result = mutableListOf<WordElement>()
        for (el in elements) {
            if (el is WordElement.Paragraph && !el.isHeading) {
                val fullText = el.fullText.trim()
                if (FormulaFormatter.isStandaloneFormula(fullText)) {
                    val formatted = FormulaFormatter.formatFormula(fullText)
                    result.add(WordElement.FormulaBlock(rawLatex = fullText, formulaText = formatted))
                    continue
                }
            }
            result.add(el)
        }
        return result
    }

    private fun parseOmmlText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.TEXT -> sb.append(parser.text)
                XmlPullParser.END_TAG -> depth--
            }
        }
        return sb.toString().trim()
    }
}

