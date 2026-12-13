package com.doclite.app.parser

import android.content.Context
import android.net.Uri
import com.doclite.app.model.DocumentMetadata
import com.doclite.app.model.DocumentType
import com.doclite.app.model.ExcelAlignment
import com.doclite.app.model.ExcelCell
import com.doclite.app.model.ExcelRow
import com.doclite.app.model.ExcelSheet
import com.doclite.app.model.ExcelWorkbookModel
import com.doclite.app.model.PresentationModel
import com.doclite.app.model.SlideItem
import com.doclite.app.model.SlideModel
import com.doclite.app.model.TextRun
import com.doclite.app.model.WordAlignment
import com.doclite.app.model.WordDocumentModel
import com.doclite.app.model.WordElement
import com.doclite.app.model.WordRun
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class RecoveryReport(
    val detectedFormat: String,
    val summary: String,
    val failureReason: String,
    val isPartialRecovery: Boolean
)

sealed interface RecoveryResult {
    data class RecoveredWord(
        val document: WordDocumentModel,
        val report: RecoveryReport
    ) : RecoveryResult

    data class RecoveredExcel(
        val workbook: ExcelWorkbookModel,
        val report: RecoveryReport
    ) : RecoveryResult

    data class RecoveredPresentation(
        val presentation: PresentationModel,
        val report: RecoveryReport
    ) : RecoveryResult

    data class Unrecoverable(
        val reason: String,
        val detectedFormat: String
    ) : RecoveryResult
}

/**
 * Smart Document Recovery engine:
 * - Detects actual file format via magic bytes regardless of file extension.
 * - Detects truncated/damaged ZIPs, missing PDF EOFs, encrypted PDFs, or 0-byte files.
 * - Tolerantly rescues readable text, images, and spreadsheet cells from partially corrupted files.
 * - Explains clearly why a document could not be opened normally.
 */
object SmartDocumentRecovery {

    fun detectDocumentType(context: Context, uri: Uri): DocumentType? {
        val header = try {
            val stream = try {
                context.contentResolver.openInputStream(uri)
            } catch (_: Throwable) {
                null
            }
                ?: com.doclite.app.data.RecentsStorage(context).findCachedFile(uri.toString())?.inputStream()
                ?: if (uri.scheme == "file" && uri.path != null) File(uri.path!!).inputStream() else null
            stream?.use { s ->
                val buf = ByteArray(4096)
                val read = s.read(buf)
                if (read > 0) buf.copyOf(read) else ByteArray(0)
            }
        } catch (_: Throwable) {
            null
        } ?: return null

        if (header.isEmpty()) return null
        return when (detectFormatByMagicBytes(header)) {
            DetectedMagic.PDF -> DocumentType.PDF
            DetectedMagic.ZIP_OFFICE -> {
                val ascii = header.toString(Charsets.ISO_8859_1)
                when {
                    ascii.contains("word/") -> DocumentType.WORD
                    ascii.contains("xl/") -> DocumentType.EXCEL
                    ascii.contains("ppt/") -> DocumentType.POWERPOINT
                    else -> DocumentType.WORD
                }
            }
            DetectedMagic.PLAIN_TEXT -> DocumentType.TEXT
            DetectedMagic.OLE2 -> DocumentType.WORD
            else -> null
        }
    }

    fun attemptRecovery(
        context: Context,
        uri: Uri,
        meta: DocumentMetadata,
        originalError: Throwable?
    ): RecoveryResult {
        val rawBytes = try {
            val stream = try {
                context.contentResolver.openInputStream(uri)
            } catch (_: Throwable) {
                null
            }
                ?: com.doclite.app.data.RecentsStorage(context).findCachedFile(uri.toString())?.inputStream()
            stream?.use { it.readBytes() }
                ?: if (uri.scheme == "file" && uri.path != null) File(uri.path!!).readBytes() else null
        } catch (t: Throwable) {
            return RecoveryResult.Unrecoverable(
                reason = "Cannot read file stream (${t.message ?: "permission denied or missing file"}).",
                detectedFormat = "Unreadable"
            )
        } ?: return RecoveryResult.Unrecoverable(
            reason = "File stream could not be opened (file may have been moved or deleted).",
            detectedFormat = "Missing"
        )

        if (rawBytes.isEmpty()) {
            return RecoveryResult.Unrecoverable(
                reason = "The file is 0 bytes (empty or failed download before any data was written).",
                detectedFormat = "Empty (0 B)"
            )
        }

        val detectedType = detectFormatByMagicBytes(rawBytes)
        val extHint = meta.name.substringAfterLast('.', "").uppercase()
        val origReason = originalError?.message?.takeIf { it.isNotBlank() } ?: "Malformed structure"

        return when (detectedType) {
            DetectedMagic.ZIP_OFFICE -> recoverZipOffice(rawBytes, meta, extHint, origReason, context.cacheDir)
            DetectedMagic.PDF -> recoverPdf(rawBytes, meta, origReason)
            DetectedMagic.OLE2 -> recoverOle2Text(rawBytes, meta, origReason)
            DetectedMagic.PLAIN_TEXT -> recoverPlainText(rawBytes, meta, extHint)
            DetectedMagic.IMAGE -> RecoveryResult.Unrecoverable(
                reason = "This file is actually an image (${detectImageSubtype(rawBytes)}), not a .$extHint document. Rename it or open it in a gallery app.",
                detectedFormat = "Image"
            )
            DetectedMagic.UNKNOWN -> recoverBinaryStrings(rawBytes, meta, origReason)
        }
    }

    private enum class DetectedMagic {
        ZIP_OFFICE, PDF, OLE2, PLAIN_TEXT, IMAGE, UNKNOWN
    }

    private fun detectFormatByMagicBytes(bytes: ByteArray): DetectedMagic {
        if (bytes.size >= 4 &&
            bytes[0] == 0x25.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x44.toByte() && bytes[3] == 0x46.toByte()
        ) {
            return DetectedMagic.PDF // %PDF
        }
        if (bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
            return DetectedMagic.ZIP_OFFICE // PK
        }
        if (looksLikeCorruptedZipOffice(bytes)) {
            return DetectedMagic.ZIP_OFFICE
        }
        if (bytes.size >= 4 &&
            bytes[0] == 0xD0.toByte() && bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() && bytes[3] == 0xE0.toByte()
        ) {
            return DetectedMagic.OLE2
        }
        // PNG / JPEG / GIF / WEBP
        if ((bytes.size >= 4 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte()) ||
            (bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()) ||
            (bytes.size >= 4 && bytes[0] == 0x47.toByte() && bytes[1] == 0x49.toByte())
        ) {
            return DetectedMagic.IMAGE
        }
        // Check if mostly printable UTF-8 text
        val sampleLen = bytes.size.coerceAtMost(1024)
        var printable = 0
        for (i in 0 until sampleLen) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 9 || b == 10 || b == 13 || (b in 32..126) || b >= 0xC2) {
                printable++
            }
        }
        if (printable.toFloat() / sampleLen > 0.80f) {
            return DetectedMagic.PLAIN_TEXT
        }
        return DetectedMagic.UNKNOWN
    }

    private fun looksLikeCorruptedZipOffice(bytes: ByteArray): Boolean {
        val limit = minOf(bytes.size - 30, 8192)
        if (limit <= 0) return false
        for (i in 0..limit) {
            if (isValidLocalFileHeaderAt(bytes, i, requirePk = false)) {
                val fnLen = ((bytes[i + 26].toInt() and 0xFF) or ((bytes[i + 27].toInt() and 0xFF) shl 8))
                val name = String(bytes, i + 30, fnLen, Charsets.ISO_8859_1)
                if (name == "[Content_Types].xml" ||
                    name.startsWith("_rels/") ||
                    name.startsWith("word/") ||
                    name.startsWith("xl/") ||
                    name.startsWith("ppt/")
                ) {
                    return true
                }
            }
        }
        return false
    }

    private fun isValidLocalFileHeaderAt(bytes: ByteArray, i: Int, requirePk: Boolean): Boolean {
        if (i < 0 || i + 30 > bytes.size) return false
        if (requirePk) {
            if (bytes[i] != 0x50.toByte() || bytes[i + 1] != 0x4B.toByte()) return false
        }
        if (bytes[i + 2] != 0x03.toByte() || bytes[i + 3] != 0x04.toByte()) return false
        val verLo = bytes[i + 4].toInt() and 0xFF
        val verHi = bytes[i + 5].toInt() and 0xFF
        if (verHi != 0 || (verLo != 10 && verLo != 20 && verLo != 45)) return false
        val method = (bytes[i + 8].toInt() and 0xFF) or ((bytes[i + 9].toInt() and 0xFF) shl 8)
        if (method != 0 && method != 8) return false
        val fnLen = (bytes[i + 26].toInt() and 0xFF) or ((bytes[i + 27].toInt() and 0xFF) shl 8)
        if (fnLen !in 1..256 || i + 30 + fnLen > bytes.size) return false
        for (k in 0 until fnLen) {
            val c = bytes[i + 30 + k].toInt() and 0xFF
            if (c < 32 || c > 126) return false
        }
        return true
    }

    private fun repairZipSignatures(bytes: ByteArray): Pair<ByteArray, Boolean> {
        val patched = bytes.copyOf()
        var repaired = false
        var firstHeader = -1
        for (i in 0..patched.size - 30) {
            if (isValidLocalFileHeaderAt(patched, i, requirePk = false)) {
                if (firstHeader < 0) firstHeader = i
                if (patched[i] != 0x50.toByte() || patched[i + 1] != 0x4B.toByte()) {
                    patched[i] = 0x50.toByte()
                    patched[i + 1] = 0x4B.toByte()
                    repaired = true
                }
            }
        }
        val normalized = if (firstHeader > 0) {
            repaired = true
            patched.copyOfRange(firstHeader, patched.size)
        } else {
            patched
        }
        return normalized to repaired
    }

    private fun scanRawZipEntries(
        bytes: ByteArray,
        entries: MutableMap<String, ByteArray>,
        recoveryMediaDir: File,
        mediaFiles: MutableList<File>
    ) {
        val headerOffsets = mutableListOf<Int>()
        for (i in 0..bytes.size - 30) {
            if (isValidLocalFileHeaderAt(bytes, i, requirePk = true)) {
                headerOffsets.add(i)
            }
        }
        if (headerOffsets.isEmpty()) return

        for (idx in headerOffsets.indices) {
            val start = headerOffsets[idx]
            val nextBoundary = if (idx + 1 < headerOffsets.size) {
                headerOffsets[idx + 1]
            } else {
                // Stop before Central Directory (PK\x01\x02) if present
                var cdOffset = bytes.size
                for (j in start + 30 until bytes.size - 4) {
                    if (bytes[j] == 0x50.toByte() && bytes[j + 1] == 0x4B.toByte() &&
                        bytes[j + 2] == 0x01.toByte() && bytes[j + 3] == 0x02.toByte()
                    ) {
                        cdOffset = j
                        break
                    }
                }
                cdOffset
            }

            val flags = (bytes[start + 6].toInt() and 0xFF) or ((bytes[start + 7].toInt() and 0xFF) shl 8)
            val method = (bytes[start + 8].toInt() and 0xFF) or ((bytes[start + 9].toInt() and 0xFF) shl 8)
            val compSize = ((bytes[start + 18].toLong() and 0xFF) or
                ((bytes[start + 19].toLong() and 0xFF) shl 8) or
                ((bytes[start + 20].toLong() and 0xFF) shl 16) or
                ((bytes[start + 21].toLong() and 0xFF) shl 24)).toInt()
            val fnLen = (bytes[start + 26].toInt() and 0xFF) or ((bytes[start + 27].toInt() and 0xFF) shl 8)
            val extraLen = (bytes[start + 28].toInt() and 0xFF) or ((bytes[start + 29].toInt() and 0xFF) shl 8)
            val name = String(bytes, start + 30, fnLen, Charsets.UTF_8)
            if (entries.containsKey(name)) continue

            val dataStart = start + 30 + fnLen + extraLen
            if (dataStart >= nextBoundary) continue
            val hasDataDesc = (flags and 0x08) != 0
            val dataEnd = if (!hasDataDesc && compSize > 0 && dataStart + compSize <= nextBoundary) {
                dataStart + compSize
            } else {
                nextBoundary
            }
            if (dataEnd <= dataStart) continue

            val content = when (method) {
                0 -> bytes.copyOfRange(dataStart, dataEnd)
                8 -> {
                    val inflater = java.util.zip.Inflater(true)
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(4096)
                    try {
                        inflater.setInput(bytes, dataStart, dataEnd - dataStart)
                        while (!inflater.finished()) {
                            val count = inflater.inflate(buf)
                            if (count > 0) {
                                out.write(buf, 0, count)
                            } else {
                                break
                            }
                        }
                    } catch (_: Throwable) {
                        // Keep whatever was inflated before truncation/corruption
                    } finally {
                        inflater.end()
                    }
                    out.toByteArray()
                }
                else -> ByteArray(0)
            }

            if (content.isNotEmpty()) {
                entries[name] = content
                if ((name.contains("/media/") || name.startsWith("media/")) &&
                    (name.endsWith(".png", true) || name.endsWith(".jpg", true) || name.endsWith(".jpeg", true))
                ) {
                    val outFile = File(recoveryMediaDir, name.substringAfterLast('/'))
                    FileOutputStream(outFile).use { it.write(content) }
                    mediaFiles.add(outFile)
                }
            }
        }
    }

    private fun detectImageSubtype(bytes: ByteArray): String = when {
        bytes.size >= 2 && bytes[0] == 0x89.toByte() -> "PNG"
        bytes.size >= 2 && bytes[0] == 0xFF.toByte() -> "JPEG"
        else -> "GIF/Image"
    }

    private fun recoverZipOffice(
        bytes: ByteArray,
        meta: DocumentMetadata,
        extHint: String,
        origReason: String,
        cacheDir: File
    ): RecoveryResult {
        val entries = linkedMapOf<String, ByteArray>()
        val mediaFiles = mutableListOf<File>()
        val recoveryMediaDir = File(cacheDir, "recovery_media_${System.currentTimeMillis()}").apply {
            mkdirs()
        }
        val (repairedBytes, headerRepaired) = repairZipSignatures(bytes)
        var zipTruncated = headerRepaired

        try {
            ZipInputStream(ByteArrayInputStream(repairedBytes)).use { zip ->
                var entry: ZipEntry? = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    val baos = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(4096)
                    var entryFailed = false
                    try {
                        while (true) {
                            val read = zip.read(buf)
                            if (read <= 0) break
                            baos.write(buf, 0, read)
                        }
                    } catch (_: Throwable) {
                        zipTruncated = true
                        entryFailed = true
                    }
                    val content = baos.toByteArray()
                    if (content.isNotEmpty()) {
                        entries[name] = content
                        if (!entryFailed &&
                            (name.contains("/media/") || name.startsWith("media/")) &&
                            (name.endsWith(".png", true) || name.endsWith(".jpg", true) || name.endsWith(".jpeg", true))
                        ) {
                            val outFile = File(recoveryMediaDir, name.substringAfterLast('/'))
                            FileOutputStream(outFile).use { it.write(content) }
                            mediaFiles.add(outFile)
                        }
                    }
                    if (entryFailed) break
                    try {
                        zip.closeEntry()
                        entry = zip.nextEntry
                    } catch (_: Throwable) {
                        zipTruncated = true
                        break
                    }
                }
            }
        } catch (_: Throwable) {
            zipTruncated = true
        }

        if (zipTruncated || entries.isEmpty()) {
            scanRawZipEntries(repairedBytes, entries, recoveryMediaDir, mediaFiles)
        }

        val isWord = entries.keys.any { it.startsWith("word/") }
        val isExcel = entries.keys.any { it.startsWith("xl/") }
        val isPpt = entries.keys.any { it.startsWith("ppt/") }

        // Try full-fidelity recovery first:
        // - If !zipTruncated, parse raw bytes directly (extension mismatch).
        // - If zipTruncated, repair any truncated XML entries & repack a valid ZIP so
        //   Docx/Xlsx/PptxStreamingParser preserves font colors, backgrounds, alignments,
        //   styles, tables, images, charts/graphs, and formulas!
        val parseBytes = if (!zipTruncated) repairedBytes else repackRepairedZip(entries)
        try {
            when {
                isWord -> {
                    val doc = DocxStreamingParser.parse(ByteArrayInputStream(parseBytes), meta.name, cacheDir)
                    if (doc.elements.isNotEmpty()) {
                        return RecoveryResult.RecoveredWord(
                            document = doc,
                            report = RecoveryReport(
                                detectedFormat = if (zipTruncated) "Damaged DOCX (Full Formatting)" else "DOCX (Word)",
                                summary = if (zipTruncated) {
                                    "Repaired damaged DOCX archive and recovered ${doc.elements.size} formatted elements (styles, colors, tables, images, formulas)."
                                } else {
                                    "Detected Word (.docx) format inside .$extHint file and opened cleanly."
                                },
                                failureReason = origReason,
                                isPartialRecovery = zipTruncated
                            )
                        )
                    }
                }
                isExcel -> {
                    val wb = XlsxStreamingParser.parse(ByteArrayInputStream(parseBytes), isCsv = false)
                    if (wb.sheets.isNotEmpty()) {
                        return RecoveryResult.RecoveredExcel(
                            workbook = wb,
                            report = RecoveryReport(
                                detectedFormat = if (zipTruncated) "Damaged XLSX (Full Formatting)" else "XLSX (Excel)",
                                summary = if (zipTruncated) {
                                    "Repaired damaged XLSX archive and recovered ${wb.totalSheets} formatted sheet(s) (colors, alignments, formulas)."
                                } else {
                                    "Detected Excel (.xlsx) format inside .$extHint file and opened cleanly."
                                },
                                failureReason = origReason,
                                isPartialRecovery = zipTruncated
                            )
                        )
                    }
                }
                isPpt -> {
                    val pres = PptxStreamingParser.parse(ByteArrayInputStream(parseBytes), meta.name, cacheDir)
                    if (pres.slides.isNotEmpty()) {
                        return RecoveryResult.RecoveredPresentation(
                            presentation = pres,
                            report = RecoveryReport(
                                detectedFormat = if (zipTruncated) "Damaged PPTX (Full Formatting)" else "PPTX (PowerPoint)",
                                summary = if (zipTruncated) {
                                    "Repaired damaged PPTX archive and recovered ${pres.totalSlides} formatted slide(s) (backgrounds, shapes, images, charts)."
                                } else {
                                    "Detected PowerPoint (.pptx) format inside .$extHint file and opened cleanly."
                                },
                                failureReason = origReason,
                                isPartialRecovery = zipTruncated
                            )
                        )
                    }
                }
            }
        } catch (_: Throwable) {
            // Fall through to tolerant simplified XML/entry recovery
        }

        // Partial recovery from damaged/truncated Office ZIP
        return when {
            isWord -> {
                val docXml = entries["word/document.xml"]?.toString(Charsets.UTF_8) ?: ""
                val texts = extractXmlTagTexts(docXml, "w:t")
                val elements = mutableListOf<WordElement>()
                texts.forEach { line ->
                    elements.add(
                        WordElement.Paragraph(
                            runs = listOf(WordRun(text = line)),
                            alignment = WordAlignment.LEFT
                        )
                    )
                }
                mediaFiles.forEach { img ->
                    elements.add(WordElement.ImageBlock(imageFile = img))
                }
                if (elements.isEmpty()) {
                    return RecoveryResult.Unrecoverable(
                        reason = "DOCX archive is damaged or incomplete ($origReason) and no readable text/images could be rescued.",
                        detectedFormat = "Damaged DOCX"
                    )
                }
                RecoveryResult.RecoveredWord(
                    document = WordDocumentModel(title = meta.name, elements = elements),
                    report = RecoveryReport(
                        detectedFormat = "Damaged DOCX",
                        summary = "Recovered ${texts.size} text blocks and ${mediaFiles.size} images from incomplete DOCX.",
                        failureReason = if (zipTruncated) "ZIP archive was truncated or incomplete" else origReason,
                        isPartialRecovery = true
                    )
                )
            }
            isExcel -> {
                val sharedStrings = entries["xl/sharedStrings.xml"]?.let {
                    extractXmlTagTexts(it.toString(Charsets.UTF_8), "t")
                } ?: emptyList()
                val sheetEntries = entries.filterKeys { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
                val sheets = sheetEntries.entries.mapIndexed { idx, (_, xmlBytes) ->
                    recoverWorksheetCells(xmlBytes.toString(Charsets.UTF_8), "Recovered Sheet ${idx + 1}", sharedStrings)
                }.filter { it.rows.isNotEmpty() }

                if (sheets.isEmpty()) {
                    return RecoveryResult.Unrecoverable(
                        reason = "XLSX archive is damaged ($origReason) and no worksheet data could be recovered.",
                        detectedFormat = "Damaged XLSX"
                    )
                }
                RecoveryResult.RecoveredExcel(
                    workbook = ExcelWorkbookModel(sheets),
                    report = RecoveryReport(
                        detectedFormat = "Damaged XLSX",
                        summary = "Recovered ${sheets.sumOf { it.rowCount }} rows across ${sheets.size} sheet(s) from damaged XLSX.",
                        failureReason = if (zipTruncated) "ZIP archive was truncated or incomplete" else origReason,
                        isPartialRecovery = true
                    )
                )
            }
            isPpt -> {
                val slideEntries = entries.filterKeys { it.startsWith("ppt/slides/slide") && it.endsWith(".xml") }
                val slides = slideEntries.entries.mapIndexed { idx, (_, xmlBytes) ->
                    val texts = extractXmlTagTexts(xmlBytes.toString(Charsets.UTF_8), "a:t")
                    val items = texts.map { t ->
                        SlideItem.TextBlock(runs = listOf(TextRun(text = t)), fullText = t)
                    }
                    SlideModel(slideNumber = idx + 1, title = texts.firstOrNull() ?: "Slide ${idx + 1}", items = items)
                }.filter { it.items.isNotEmpty() }

                if (slides.isEmpty()) {
                    return RecoveryResult.Unrecoverable(
                        reason = "PPTX archive is damaged ($origReason) and no slide content could be recovered.",
                        detectedFormat = "Damaged PPTX"
                    )
                }
                RecoveryResult.RecoveredPresentation(
                    presentation = PresentationModel(title = meta.name, slides = slides),
                    report = RecoveryReport(
                        detectedFormat = "Damaged PPTX",
                        summary = "Recovered ${slides.size} slide(s) in simplified text mode from damaged PPTX.",
                        failureReason = if (zipTruncated) "ZIP archive was truncated or incomplete" else origReason,
                        isPartialRecovery = true
                    )
                )
            }
            else -> RecoveryResult.Unrecoverable(
                reason = "File is a ZIP container (${entries.size} entries found), not a valid Office document ($origReason).",
                detectedFormat = "ZIP Archive"
            )
        }
    }

    private fun recoverPdf(bytes: ByteArray, meta: DocumentMetadata, origReason: String): RecoveryResult {
        val textContent = String(bytes, Charsets.ISO_8859_1)
        val isEncrypted = textContent.contains("/Encrypt")
        val hasEof = textContent.takeLast(1024).contains("%%EOF")

        val diagnosis = when {
            isEncrypted -> "PDF is password-protected / encrypted."
            !hasEof -> "PDF file appears truncated or incomplete (missing %%EOF marker)."
            else -> "PDF structure is damaged ($origReason)."
        }

        // Extract readable parenthesized PDF text literals as simplified fallback
        val parenRegex = Regex("\\(([^()]{3,120})\\)")
        val extractedLines = parenRegex.findAll(textContent)
            .map { it.groupValues[1].replace(Regex("[^\\x20-\\x7E]"), "").trim() }
            .filter { line -> line.length >= 4 && line.count { it.isLetterOrDigit() } >= 3 }
            .distinct()
            .take(150)
            .toList()

        if (isEncrypted || extractedLines.isEmpty()) {
            return RecoveryResult.Unrecoverable(reason = diagnosis, detectedFormat = "PDF")
        }

        val elements = extractedLines.map { line ->
            WordElement.Paragraph(runs = listOf(WordRun(text = line)))
        }
        return RecoveryResult.RecoveredWord(
            document = WordDocumentModel(title = "${meta.name} (Recovered)", elements = elements),
            report = RecoveryReport(
                detectedFormat = "Damaged PDF",
                summary = "Extracted ${extractedLines.size} readable text fragments in simplified view.",
                failureReason = diagnosis,
                isPartialRecovery = true
            )
        )
    }

    private fun recoverOle2Text(bytes: ByteArray, meta: DocumentMetadata, origReason: String): RecoveryResult {
        val doc = LegacyDocTextParser.parsePlainText(ByteArrayInputStream(bytes), meta.name)
        return if (doc.elements.isNotEmpty()) {
            RecoveryResult.RecoveredWord(
                document = doc,
                report = RecoveryReport(
                    detectedFormat = "Legacy Office (OLE2)",
                    summary = "Recovered ${doc.elements.size} readable text paragraphs from legacy binary Office file.",
                    failureReason = origReason,
                    isPartialRecovery = true
                )
            )
        } else {
            RecoveryResult.Unrecoverable(
                reason = "Legacy binary Office file could not be decoded ($origReason).",
                detectedFormat = "Legacy OLE2"
            )
        }
    }

    private fun recoverPlainText(bytes: ByteArray, meta: DocumentMetadata, extHint: String): RecoveryResult {
        val raw = bytes.toString(Charsets.UTF_8)
        val lines = raw.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) {
            return RecoveryResult.Unrecoverable("Text file contains only whitespace.", "Plain Text")
        }
        val isCsvLike = lines.take(5).count { it.contains(',') } >= 2
        return if (isCsvLike && extHint != "DOCX") {
            val wb = XlsxStreamingParser.parse(ByteArrayInputStream(bytes), isCsv = true)
            RecoveryResult.RecoveredExcel(
                workbook = wb,
                report = RecoveryReport(
                    detectedFormat = "CSV / Delimited Text",
                    summary = "Detected CSV data inside .$extHint file and opened as spreadsheet.",
                    failureReason = "File extension (.$extHint) did not match plain CSV content",
                    isPartialRecovery = false
                )
            )
        } else {
            val doc = LegacyDocTextParser.parsePlainText(ByteArrayInputStream(bytes), meta.name)
            RecoveryResult.RecoveredWord(
                document = doc,
                report = RecoveryReport(
                    detectedFormat = "Plain Text",
                    summary = "Detected plain text inside .$extHint file (${lines.size} lines).",
                    failureReason = "File extension (.$extHint) did not match plain text content",
                    isPartialRecovery = false
                )
            )
        }
    }

    private fun recoverBinaryStrings(bytes: ByteArray, meta: DocumentMetadata, origReason: String): RecoveryResult {
        val doc = LegacyDocTextParser.parsePlainText(ByteArrayInputStream(bytes), meta.name)
        val hasReadable = doc.elements.count {
            it is WordElement.Paragraph && it.fullText.count { ch -> ch.isLetterOrDigit() } >= 5
        } >= 2
        return if (hasReadable) {
            RecoveryResult.RecoveredWord(
                document = doc,
                report = RecoveryReport(
                    detectedFormat = "Unknown / Corrupted Binary",
                    summary = "Rescued readable text strings in simplified recovery view.",
                    failureReason = "Unrecognized file header ($origReason)",
                    isPartialRecovery = true
                )
            )
        } else {
            RecoveryResult.Unrecoverable(
                reason = "Unrecognized or severely corrupted binary file ($origReason). Header does not match PDF, Office ZIP, or text.",
                detectedFormat = "Unknown Binary"
            )
        }
    }

    private fun extractXmlTagTexts(xml: String, tagName: String): List<String> {
        if (xml.isBlank()) return emptyList()
        val escaped = Regex.escape(tagName)
        val regex = Regex("<$escaped(?:\\s[^>]*)?>([^<]+)</$escaped>")
        return regex.findAll(xml)
            .map { decodeXmlEntities(it.groupValues[1]).trim() }
            .filter { it.isNotEmpty() }
            .toList()
    }

    private fun recoverWorksheetCells(xml: String, sheetName: String, sharedStrings: List<String>): ExcelSheet {
        val rows = mutableListOf<ExcelRow>()
        val rowRegex = Regex("<row[^>]*r=\"(\\d+)\"[^>]*>(.*?)</row>", RegexOption.DOT_MATCHES_ALL)
        val cellRegex = Regex("<c[^>]*r=\"([A-Z]+\\d+)\"([^>]*)>(.*?)</c>", RegexOption.DOT_MATCHES_ALL)
        val valRegex = Regex("<v>([^<]*)</v>")
        var maxCols = 0

        for (rowMatch in rowRegex.findAll(xml)) {
            val rowIdx = rowMatch.groupValues[1].toIntOrNull() ?: (rows.size + 1)
            val rowBody = rowMatch.groupValues[2]
            val cells = mutableListOf<ExcelCell>()
            for (cellMatch in cellRegex.findAll(rowBody)) {
                val ref = cellMatch.groupValues[1]
                val attrs = cellMatch.groupValues[2]
                val body = cellMatch.groupValues[3]
                val isShared = attrs.contains("t=\"s\"")
                val rawVal = valRegex.find(body)?.groupValues?.get(1) ?: continue
                val text = if (isShared) {
                    val idx = rawVal.toIntOrNull()
                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else rawVal
                } else rawVal

                val colLetters = ref.takeWhile { it.isLetter() }
                var colIdx = 0
                for (ch in colLetters) colIdx = colIdx * 26 + (ch - 'A' + 1)
                colIdx = (colIdx - 1).coerceAtLeast(0)
                val isNum = !isShared && text.toDoubleOrNull() != null
                cells.add(
                    ExcelCell(
                        columnIndex = colIdx,
                        reference = ref,
                        value = text,
                        isNumeric = isNum,
                        alignment = if (isNum) ExcelAlignment.RIGHT else ExcelAlignment.LEFT
                    )
                )
                maxCols = maxOf(maxCols, colIdx + 1)
            }
            if (cells.isNotEmpty()) rows.add(ExcelRow(rowIdx, cells))
        }
        return ExcelSheet(name = sheetName, rows = rows, maxColumns = maxCols)
    }

    private fun repackRepairedZip(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            entries.forEach { (name, data) ->
                val repairedData = if (name.endsWith(".xml", true) || name.endsWith(".rels", true)) {
                    repairTruncatedXml(data.toString(Charsets.UTF_8)).toByteArray(Charsets.UTF_8)
                } else {
                    data
                }
                zos.putNextEntry(ZipEntry(name))
                zos.write(repairedData)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun repairTruncatedXml(rawXml: String): String {
        var xml = rawXml
        // Trim incomplete trailing tag if truncated mid-tag
        val lastOpen = xml.lastIndexOf('<')
        val lastClose = xml.lastIndexOf('>')
        if (lastOpen > lastClose) {
            xml = xml.substring(0, lastOpen)
        }
        // Trim incomplete entity like "&amp" at the very end
        val lastAmp = xml.lastIndexOf('&')
        if (lastAmp >= 0 && lastAmp > xml.lastIndexOf(';') && xml.length - lastAmp <= 10) {
            xml = xml.substring(0, lastAmp)
        }

        val stack = ArrayDeque<String>()
        val out = StringBuilder(xml.length + 64)
        var i = 0
        val len = xml.length
        while (i < len) {
            val lt = xml.indexOf('<', i)
            if (lt < 0) {
                out.append(xml, i, len)
                break
            }
            out.append(xml, i, lt)
            if (xml.startsWith("<!--", lt)) {
                val endComment = xml.indexOf("-->", lt + 4)
                if (endComment < 0) break
                out.append(xml, lt, endComment + 3)
                i = endComment + 3
                continue
            }
            val gt = xml.indexOf('>', lt + 1)
            if (gt < 0) break

            val inner = xml.substring(lt + 1, gt).trim()
            if (inner.isNotEmpty() && !inner.startsWith("?") && !inner.startsWith("!")) {
                if (inner.startsWith("/")) {
                    val closeName = inner.substring(1).trim().takeWhile { !it.isWhitespace() }
                    while (stack.isNotEmpty()) {
                        val popped = stack.removeLast()
                        if (popped == closeName) break
                    }
                } else if (!inner.endsWith("/")) {
                    val openName = inner.takeWhile { !it.isWhitespace() && it != '/' }
                    if (openName == "w:p" && stack.lastOrNull() == "w:p") {
                        out.append("</w:p>")
                        stack.removeLast()
                    }
                    if (openName.isNotEmpty()) {
                        stack.addLast(openName)
                    }
                }
            }
            out.append(xml, lt, gt + 1)
            i = gt + 1
        }

        while (stack.isNotEmpty()) {
            out.append("</").append(stack.removeLast()).append('>')
        }
        return out.toString()
    }

    private fun decodeXmlEntities(s: String): String = s
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
}
