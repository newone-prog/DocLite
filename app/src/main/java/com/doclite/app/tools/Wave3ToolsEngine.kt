package com.doclite.app.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import com.doclite.app.model.WordDocumentModel
import com.doclite.app.model.WordElement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.Inflater
import java.util.zip.ZipInputStream
import kotlin.math.min
import kotlin.math.roundToInt

data class WatermarkConfig(
    val text: String,
    val diagonal: Boolean = true,
    val opacity: Float = 0.22f,
    val colorArgb: Int = 0xFF1E293B.toInt()
)

object Wave3ToolsEngine {

    /**
     * Renders every PDF page with a visible custom watermark and writes safely via temp file.
     */
    suspend fun applyPdfWatermark(
        context: Context,
        sourceUri: Uri,
        targetUri: Uri,
        config: WatermarkConfig,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ) = withContext(Dispatchers.IO) {
        val tempIn = File(context.cacheDir, "wm_in_${System.currentTimeMillis()}.pdf")
        val tempOut = File(context.cacheDir, "wm_out_${System.currentTimeMillis()}.pdf")
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        val outDoc = PdfDocument()

        try {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(tempIn).use { output -> input.copyTo(output) }
            } ?: error("Cannot open source PDF")

            pfd = ParcelFileDescriptor.open(tempIn, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            val total = renderer.pageCount
            val wmLabel = config.text.trim().ifBlank { "CONFIDENTIAL" }
            val alphaInt = (config.opacity.coerceIn(0.06f, 0.80f) * 255f).roundToInt()

            for (i in 0 until total) {
                currentCoroutineContext().ensureActive()
                onProgress(i + 1, total)

                val page = renderer.openPage(i)
                val maxSide = 1650f
                val scale = min(maxSide / page.width.coerceAtLeast(1), maxSide / page.height.coerceAtLeast(1)).coerceIn(0.5f, 2.2f)
                val bmpW = (page.width * scale).roundToInt().coerceAtLeast(1)
                val bmpH = (page.height * scale).roundToInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                try {
                    val bgCanvas = Canvas(bmp)
                    bgCanvas.drawColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    page.close()

                    val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, i + 1).create()
                    val outPage = outDoc.startPage(pageInfo)
                    val c = outPage.canvas
                    c.drawBitmap(bmp, null, Rect(0, 0, page.width, page.height), null)

                    // Draw watermark centered (diagonal or horizontal)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(
                            alphaInt,
                            Color.red(config.colorArgb),
                            Color.green(config.colorArgb),
                            Color.blue(config.colorArgb)
                        )
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                        val baseSize = min(page.width, page.height) * 0.085f
                        val lengthScale = (14f / wmLabel.length.coerceAtLeast(10)).coerceIn(0.55f, 1.15f)
                        textSize = (baseSize * lengthScale).coerceIn(16f, 64f)
                    }

                    c.save()
                    c.translate(page.width / 2f, page.height / 2f)
                    if (config.diagonal) {
                        c.rotate(-35f)
                    }
                    c.drawText(wmLabel, 0f, paint.textSize / 3f, paint)
                    c.restore()

                    outDoc.finishPage(outPage)
                } finally {
                    bmp.recycle()
                }
            }

            FileOutputStream(tempOut).use { fos ->
                outDoc.writeTo(fos)
                fos.flush()
            }
            context.contentResolver.openOutputStream(targetUri, "wt")?.use { out ->
                tempOut.inputStream().use { inp -> inp.copyTo(out) }
                out.flush()
            } ?: error("Cannot open output PDF")
        } finally {
            try { outDoc.close() } catch (_: Throwable) {}
            try { renderer?.close() } catch (_: Throwable) {}
            try { pfd?.close() } catch (_: Throwable) {}
            tempIn.delete()
            tempOut.delete()
        }
    }

    /**
     * Formats all readable paragraphs, tables, and formulas from a WordDocumentModel into plain text.
     */
    fun extractDocxText(document: WordDocumentModel): String {
        val sb = StringBuilder()
        if (document.title.isNotBlank()) {
            sb.appendLine(document.title)
            sb.appendLine("=".repeat(document.title.length.coerceAtMost(48)))
            sb.appendLine()
        }
        for (el in document.elements) {
            when (el) {
                is WordElement.Paragraph -> {
                    val text = el.fullText.trim()
                    if (text.isNotEmpty()) {
                        if (el.isBullet) sb.append("• ")
                        sb.appendLine(text)
                        if (el.isHeading) sb.appendLine()
                    }
                }
                is WordElement.Table -> {
                    for (row in el.rows) {
                        sb.appendLine(row.cells.joinToString(" | ") { it.text.trim() })
                    }
                    sb.appendLine()
                }
                is WordElement.FormulaBlock -> {
                    if (el.formulaText.isNotBlank()) sb.appendLine(el.formulaText)
                }
                is WordElement.PageBreak -> {
                    sb.appendLine("\n--- Page Break ---\n")
                }
                is WordElement.ChartBlock, is WordElement.ImageBlock -> Unit
            }
        }
        return sb.toString().trim()
    }

    /**
     * Lightweight pure-Kotlin PDF text extractor:
     * 1. Collects /ToUnicode CMap tables (beginbfchar / beginbfrange) across streams.
     * 2. Parses only BT..ET text blocks for Tj / TJ / ' / " operators.
     */
    suspend fun extractPdfText(context: Context, sourceUri: Uri): String = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
            ?: return@withContext ""
        val raw = String(bytes, StandardCharsets.ISO_8859_1)

        val decodedStreams = mutableListOf<String>()
        val toUnicodeMap = mutableMapOf<Int, String>()

        var searchIdx = 0
        while (searchIdx < raw.length) {
            currentCoroutineContext().ensureActive()
            val streamTag = raw.indexOf("stream", searchIdx)
            if (streamTag < 0) break

            val dictStart = (streamTag - 640).coerceAtLeast(0)
            val dictSlice = raw.substring(dictStart, streamTag)
            val isImage = dictSlice.contains("/Subtype /Image") || dictSlice.contains("/Subtype/Image") ||
                (dictSlice.contains("/BitsPerComponent") && dictSlice.contains("/Width"))
            var dataStart = streamTag + 6
            if (dataStart < raw.length && raw[dataStart] == '\r') dataStart++
            if (dataStart < raw.length && raw[dataStart] == '\n') dataStart++

            val endStream = raw.indexOf("endstream", dataStart)
            if (endStream < 0) break
            searchIdx = endStream + 9

            if (isImage) continue

            val streamBytes = bytes.copyOfRange(dataStart, endStream)
            val decoded = if (dictSlice.contains("/FlateDecode")) {
                inflateBytes(streamBytes) ?: continue
            } else {
                streamBytes
            }
            val textStream = String(decoded, StandardCharsets.ISO_8859_1)
            if (textStream.contains("beginbfchar") || textStream.contains("beginbfrange")) {
                parseToUnicodeCMap(textStream, toUnicodeMap)
            }
            if (textStream.contains("BT") && textStream.contains("ET") &&
                (textStream.contains("Tj") || textStream.contains("TJ"))
            ) {
                decodedStreams.add(textStream)
            }
        }

        val result = StringBuilder()
        for (stream in decodedStreams) {
            currentCoroutineContext().ensureActive()
            extractTextFromBtEtBlocks(stream, toUnicodeMap, result)
            result.append('\n')
        }
        formatExtractedPdfText(result.toString())
    }

    private fun formatExtractedPdfText(raw: String): String {
        val cleaned = raw
            .replace("\uFB00", "ff")
            .replace("\uFB01", "fi")
            .replace("\uFB02", "fl")
            .replace("\uFB03", "ffi")
            .replace("\uFB04", "ffl")
            .lines()
            .map { it.trim().replace(Regex(" {2,}"), " ") }
            .filter { it.isNotEmpty() }

        // Merge standalone bullets ("•"), opening "(", or leading punctuation (":", ")", "),", ",")
        val merged = mutableListOf<String>()
        for (line in cleaned) {
            val prev = merged.lastOrNull()
            when {
                prev == "•" || prev == "▪" || prev == "-" -> {
                    merged[merged.lastIndex] = "$prev $line"
                }
                prev != null && prev.endsWith("(") -> {
                    merged[merged.lastIndex] = "$prev$line"
                }
                prev != null && (line.startsWith(":") || line.startsWith(")") || line.startsWith(",") || line.startsWith(".")) -> {
                    val sep = if (line.startsWith(":") && line.length > 1 && line[1] != ' ') ": " else ""
                    val fixedLine = if (sep.isNotEmpty()) line.substring(1).trimStart() else line
                    merged[merged.lastIndex] = if (sep.isNotEmpty()) "$prev$sep$fixedLine" else "$prev$line"
                }
                else -> merged.add(line)
            }
        }
        return merged.joinToString("\n")
    }

    private fun putCMapEntry(outMap: MutableMap<Int, String>, code: Int, dst: String) {
        val existing = outMap[code]
        if (existing == null || (existing.length > 1 && dst.length == 1)) {
            outMap[code] = dst
        }
    }

    private fun parseToUnicodeCMap(cmap: String, outMap: MutableMap<Int, String>) {
        // Parse beginbfchar ... endbfchar: <srcHex> <dstHex>
        val bfCharRegex = Regex("<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>")
        var idx = 0
        while (idx < cmap.length) {
            val start = cmap.indexOf("beginbfchar", idx)
            if (start < 0) break
            val end = cmap.indexOf("endbfchar", start)
            if (end < 0) break
            val block = cmap.substring(start, end)
            for (m in bfCharRegex.findAll(block)) {
                val src = m.groupValues[1].toIntOrNull(16) ?: continue
                val dst = hexToUtf16String(m.groupValues[2])
                if (dst.isNotEmpty()) putCMapEntry(outMap, src, dst)
            }
            idx = end + 9
        }

        // Parse beginbfrange ... endbfrange:
        // Form A: <startHex> <endHex> <dstStartHex>
        // Form B: <startHex> <endHex> [<dst1> <dst2> ...]
        val bfRangeRegex = Regex("<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>")
        val bfRangeArrayRegex = Regex("<([0-9A-Fa-f]+)>\\s*<([0-9A-Fa-f]+)>\\s*\\[([^\\]]+)\\]")
        val hexItemRegex = Regex("<([0-9A-Fa-f]+)>")
        idx = 0
        while (idx < cmap.length) {
            val start = cmap.indexOf("beginbfrange", idx)
            if (start < 0) break
            val end = cmap.indexOf("endbfrange", start)
            if (end < 0) break
            val block = cmap.substring(start, end)
            for (m in bfRangeRegex.findAll(block)) {
                val s = m.groupValues[1].toIntOrNull(16) ?: continue
                val e = m.groupValues[2].toIntOrNull(16) ?: continue
                val dstBase = m.groupValues[3].toIntOrNull(16) ?: continue
                if (e >= s && (e - s) <= 512) {
                    for (code in s..e) {
                        val mapped = dstBase + (code - s)
                        putCMapEntry(outMap, code, String(Character.toChars(mapped)))
                    }
                }
            }
            for (m in bfRangeArrayRegex.findAll(block)) {
                val s = m.groupValues[1].toIntOrNull(16) ?: continue
                val e = m.groupValues[2].toIntOrNull(16) ?: continue
                val items = hexItemRegex.findAll(m.groupValues[3]).map { it.groupValues[1] }.toList()
                val count = min(items.size, (e - s + 1).coerceAtLeast(0))
                for (offset in 0 until count) {
                    val dst = hexToUtf16String(items[offset])
                    if (dst.isNotEmpty()) putCMapEntry(outMap, s + offset, dst)
                }
            }
            idx = end + 10
        }
    }

    private fun hexToUtf16String(hex: String): String {
        val padded = if (hex.length % 2 == 1) "0$hex" else hex
        val bytes = ByteArray(padded.length / 2)
        for (i in bytes.indices) {
            bytes[i] = padded.substring(i * 2, i * 2 + 2).toIntOrNull(16)?.toByte() ?: return ""
        }
        return if (bytes.size >= 2) {
            String(bytes, StandardCharsets.UTF_16BE)
        } else if (bytes.size == 1) {
            val c = bytes[0].toInt() and 0xFF
            if (c in 32..126) c.toChar().toString() else ""
        } else ""
    }

    private fun inflateBytes(input: ByteArray): ByteArray? {
        val inflater = Inflater()
        return try {
            inflater.setInput(input)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                } else {
                    out.write(buf, 0, count)
                }
            }
            out.toByteArray()
        } catch (_: Throwable) {
            null
        } finally {
            inflater.end()
        }
    }

    private fun extractTextFromBtEtBlocks(
        content: String,
        toUnicodeMap: Map<Int, String>,
        out: StringBuilder
    ) {
        val state = PdfTextCursorState()
        var pos = 0
        while (pos < content.length) {
            val bt = findToken(content, "BT", pos)
            if (bt < 0) break
            val et = findToken(content, "ET", bt + 2)
            if (et < 0) break
            parseBtBlock(content.substring(bt + 2, et), toUnicodeMap, out, state)
            pos = et + 2
        }
    }

    private class PdfTextCursorState(
        var lastX: Double? = null,
        var lastY: Double? = null
    )

    private fun findToken(s: String, token: String, fromIndex: Int): Int {
        var idx = fromIndex
        while (idx < s.length) {
            val found = s.indexOf(token, idx)
            if (found < 0) return -1
            val beforeOk = found == 0 || s[found - 1].isWhitespace()
            val afterIdx = found + token.length
            val afterOk = afterIdx >= s.length || s[afterIdx].isWhitespace()
            if (beforeOk && afterOk) return found
            idx = found + token.length
        }
        return -1
    }

    private fun parseBtBlock(
        block: String,
        toUnicodeMap: Map<Int, String>,
        out: StringBuilder,
        state: PdfTextCursorState
    ) {
        var i = 0
        val n = block.length
        val pendingText = StringBuilder()
        val recentNumbers = mutableListOf<Double>()

        while (i < n) {
            val ch = block[i]
            when {
                ch == '(' -> {
                    val (lit, nextIdx) = readLiteralString(block, i)
                    pendingText.append(mapLiteralWithToUnicode(lit, toUnicodeMap))
                    recentNumbers.clear()
                    i = nextIdx
                }
                ch == '<' && i + 1 < n && block[i + 1] != '<' -> {
                    val close = block.indexOf('>', i + 1)
                    if (close > i + 1) {
                        val hex = block.substring(i + 1, close).replace("\\s".toRegex(), "")
                        pendingText.append(decodePdfHexString(hex, toUnicodeMap))
                        recentNumbers.clear()
                        i = close + 1
                    } else {
                        i++
                    }
                }
                ch == '[' -> {
                    // TJ array: collect strings inside [...] and convert negative kerning to spaces
                    i++
                    while (i < n && block[i] != ']') {
                        val c = block[i]
                        when {
                            c == '(' -> {
                                val (lit, nextIdx) = readLiteralString(block, i)
                                pendingText.append(mapLiteralWithToUnicode(lit, toUnicodeMap))
                                i = nextIdx
                            }
                            c == '<' && i + 1 < n && block[i + 1] != '<' -> {
                                val close = block.indexOf('>', i + 1)
                                if (close > i + 1) {
                                    val hex = block.substring(i + 1, close).replace("\\s".toRegex(), "")
                                    pendingText.append(decodePdfHexString(hex, toUnicodeMap))
                                    i = close + 1
                                } else {
                                    i++
                                }
                            }
                            c == '-' || c.isDigit() -> {
                                val numStart = i
                                if (c == '-') i++
                                while (i < n && (block[i].isDigit() || block[i] == '.')) i++
                                val num = block.substring(numStart, i).toDoubleOrNull()
                                if (num != null && num <= -65.0) {
                                    pendingText.append(' ')
                                }
                            }
                            else -> i++
                        }
                    }
                    if (i < n && block[i] == ']') i++
                    recentNumbers.clear()
                }
                block.startsWith("TJ", i) && isBoundary(block, i, 2) -> {
                    if (pendingText.isNotEmpty()) {
                        out.append(pendingText)
                        pendingText.clear()
                    }
                    i += 2
                }
                block.startsWith("Tj", i) && isBoundary(block, i, 2) -> {
                    if (pendingText.isNotEmpty()) {
                        out.append(pendingText)
                        pendingText.clear()
                    }
                    i += 2
                }
                ch == '\'' || ch == '"' -> {
                    if (pendingText.isNotEmpty()) {
                        out.append(pendingText).append('\n')
                        pendingText.clear()
                    }
                    i++
                }
                (block.startsWith("Td", i) || block.startsWith("TD", i)) && isBoundary(block, i, 2) -> {
                    pendingText.clear()
                    val dy = recentNumbers.getOrNull(recentNumbers.size - 1) ?: -1.0
                    val dx = recentNumbers.getOrNull(recentNumbers.size - 2) ?: 0.0
                    state.lastX = state.lastX?.plus(dx)
                    state.lastY = state.lastY?.plus(dy)
                    if (kotlin.math.abs(dy) > 0.5) {
                        out.append('\n')
                    } else if (dx > 1.0) {
                        out.append(' ')
                    }
                    recentNumbers.clear()
                    i += 2
                }
                block.startsWith("T*", i) && isBoundary(block, i, 2) -> {
                    pendingText.clear()
                    recentNumbers.clear()
                    out.append('\n')
                    i += 2
                }
                block.startsWith("Tm", i) && isBoundary(block, i, 2) -> {
                    pendingText.clear()
                    val newY = recentNumbers.getOrNull(recentNumbers.size - 1)
                    val newX = recentNumbers.getOrNull(recentNumbers.size - 2)
                    val prevY = state.lastY
                    val prevX = state.lastX
                    if (prevY != null && newY != null && kotlin.math.abs(newY - prevY) < 2.0) {
                        if (prevX != null && newX != null && (newX - prevX) > 1.5) {
                            out.append(' ')
                        }
                    } else {
                        out.append('\n')
                    }
                    state.lastX = newX
                    state.lastY = newY
                    recentNumbers.clear()
                    i += 2
                }
                else -> {
                    if (ch.isWhitespace()) {
                        i++
                    } else {
                        val tokStart = i
                        while (i < n && !block[i].isWhitespace() && block[i] != '(' && block[i] != '<' && block[i] != '[') {
                            i++
                        }
                        val num = block.substring(tokStart, i).toDoubleOrNull()
                        if (num != null) {
                            recentNumbers.add(num)
                            if (recentNumbers.size > 6) recentNumbers.removeAt(0)
                        } else {
                            recentNumbers.clear()
                        }
                    }
                }
            }
        }
    }

    private fun isBoundary(s: String, start: Int, len: Int): Boolean {
        val beforeOk = start == 0 || s[start - 1].isWhitespace() || s[start - 1] == ')' || s[start - 1] == '>' || s[start - 1] == ']'
        val end = start + len
        val afterOk = end >= s.length || s[end].isWhitespace()
        return beforeOk && afterOk
    }

    private fun readLiteralString(s: String, start: Int): Pair<String, Int> {
        val lit = StringBuilder()
        var i = start + 1
        val n = s.length
        var depth = 1
        while (i < n && depth > 0) {
            val c = s[i]
            if (c == '\\' && i + 1 < n) {
                val next = s[i + 1]
                when (next) {
                    'n' -> { lit.append('\n'); i += 2 }
                    'r' -> { lit.append('\r'); i += 2 }
                    't' -> { lit.append('\t'); i += 2 }
                    'b' -> { lit.append('\b'); i += 2 }
                    'f' -> { lit.append('\u000C'); i += 2 }
                    '(', ')', '\\' -> { lit.append(next); i += 2 }
                    in '0'..'7' -> {
                        var octEnd = i + 2
                        while (octEnd < n && octEnd < i + 4 && s[octEnd] in '0'..'7') octEnd++
                        val code = s.substring(i + 1, octEnd).toIntOrNull(8)
                        if (code != null) lit.append(code.toChar())
                        i = octEnd
                    }
                    else -> { lit.append(next); i += 2 }
                }
            } else {
                if (c == '(') depth++
                else if (c == ')') depth--
                if (depth > 0) lit.append(c)
                i++
            }
        }
        return lit.toString() to i
    }

    private fun mapLiteralWithToUnicode(lit: String, toUnicodeMap: Map<Int, String>): String {
        if (toUnicodeMap.isEmpty() || lit.isEmpty()) return lit
        val sb = StringBuilder(lit.length)
        var mapped = 0
        for (ch in lit) {
            val code = ch.code and 0xFF
            val replacement = toUnicodeMap[code]
            if (replacement != null) {
                sb.append(replacement)
                mapped++
            } else {
                sb.append(ch)
            }
        }
        return if (mapped > 0) sb.toString() else lit
    }

    private fun decodePdfHexString(hex: String, toUnicodeMap: Map<Int, String>): String {
        if (hex.length < 2) return ""
        val padded = if (hex.length % 2 == 1) "${hex}0" else hex

        if (toUnicodeMap.isNotEmpty()) {
            // Try 2-byte CID mapping first (standard 4-hex-digit glyph codes)
            if (padded.length % 4 == 0) {
                val sb = StringBuilder()
                var matched = 0
                for (pos in 0 until padded.length step 4) {
                    val code = padded.substring(pos, pos + 4).toIntOrNull(16) ?: continue
                    val ch = toUnicodeMap[code]
                    if (ch != null) {
                        sb.append(ch)
                        matched++
                    }
                }
                if (matched > 0) return sb.toString()
            }
            // Fallback: 1-byte mapping
            val sb1 = StringBuilder()
            var matched1 = 0
            for (pos in 0 until padded.length step 2) {
                val code = padded.substring(pos, pos + 2).toIntOrNull(16) ?: continue
                val ch = toUnicodeMap[code]
                if (ch != null) {
                    sb1.append(ch)
                    matched1++
                }
            }
            if (matched1 > 0) return sb1.toString()
        }

        val bytes = ByteArray(padded.length / 2)
        for (idx in bytes.indices) {
            val b = padded.substring(idx * 2, idx * 2 + 2).toIntOrNull(16) ?: return ""
            bytes[idx] = b.toByte()
        }
        return if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        } else {
            val sb = StringBuilder()
            for (b in bytes) {
                val code = b.toInt() and 0xFF
                if (code in 32..126 || code == 10 || code == 13 || code == 9) {
                    sb.append(code.toChar())
                }
            }
            sb.toString()
        }
    }

    suspend fun writeTextToUri(context: Context, text: String, targetUri: Uri) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(targetUri, "wt")?.use { out ->
            out.write(text.toByteArray(StandardCharsets.UTF_8))
            out.flush()
        } ?: error("Cannot open output text file")
    }

    /**
     * Extracts all embedded media files from word/media inside a DOCX archive into treeUri.
     */
    suspend fun extractDocxImages(context: Context, sourceUri: Uri, treeUri: Uri): Int = withContext(Dispatchers.IO) {
        val treeDocUri = DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )
        var count = 0
        context.contentResolver.openInputStream(sourceUri)?.use { raw ->
            ZipInputStream(raw).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    currentCoroutineContext().ensureActive()
                    if (!entry.isDirectory && entry.name.startsWith("word/media/")) {
                        val fileName = entry.name.substringAfterLast('/')
                        val mime = when {
                            fileName.endsWith(".png", true) -> "image/png"
                            fileName.endsWith(".webp", true) -> "image/webp"
                            fileName.endsWith(".gif", true) -> "image/gif"
                            else -> "image/jpeg"
                        }
                        val outUri = DocumentsContract.createDocument(
                            context.contentResolver,
                            treeDocUri,
                            mime,
                            fileName
                        )
                        if (outUri != null) {
                            context.contentResolver.openOutputStream(outUri, "wt")?.use { out ->
                                zip.copyTo(out)
                                out.flush()
                                count++
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } ?: error("Cannot open DOCX archive")
        count
    }

    /**
     * Extracts embedded JPEG (DCTDecode) images from a PDF into treeUri.
     */
    suspend fun extractPdfJpegImages(context: Context, sourceUri: Uri, treeUri: Uri): Int = withContext(Dispatchers.IO) {
        val treeDocUri = DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )
        val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
            ?: error("Cannot open PDF")
        val raw = String(bytes, StandardCharsets.ISO_8859_1)

        var count = 0
        var searchIdx = 0
        while (searchIdx < raw.length) {
            currentCoroutineContext().ensureActive()
            val streamTag = raw.indexOf("stream", searchIdx)
            if (streamTag < 0) break

            val dictStart = (streamTag - 360).coerceAtLeast(0)
            val dictSlice = raw.substring(dictStart, streamTag)
            var dataStart = streamTag + 6
            if (dataStart < raw.length && raw[dataStart] == '\r') dataStart++
            if (dataStart < raw.length && raw[dataStart] == '\n') dataStart++

            val endStream = raw.indexOf("endstream", dataStart)
            if (endStream < 0) break
            searchIdx = endStream + 9

            val isJpegStream = (dictSlice.contains("/DCTDecode")) &&
                (dataStart + 2 < endStream) &&
                (bytes[dataStart] == 0xFF.toByte() && bytes[dataStart + 1] == 0xD8.toByte())

            if (isJpegStream) {
                var dataEnd = endStream
                while (dataEnd > dataStart && (bytes[dataEnd - 1] == '\n'.code.toByte() || bytes[dataEnd - 1] == '\r'.code.toByte())) {
                    dataEnd--
                }
                if (dataEnd > dataStart + 2) {
                    count++
                    val outUri = DocumentsContract.createDocument(
                        context.contentResolver,
                        treeDocUri,
                        "image/jpeg",
                        "DocLite_Image_$count.jpg"
                    )
                    if (outUri != null) {
                        context.contentResolver.openOutputStream(outUri, "wt")?.use { out ->
                            out.write(bytes, dataStart, dataEnd - dataStart)
                            out.flush()
                        }
                    }
                }
            }
        }
        count
    }
}
