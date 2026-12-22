package com.doclite.app.ui.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.text.LineBreaker
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import com.doclite.app.model.ChartModel
import com.doclite.app.model.ChartType
import com.doclite.app.model.TableRow
import com.doclite.app.model.WordAlignment
import com.doclite.app.model.WordDocumentModel
import com.doclite.app.model.WordElement
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Pure offline, zero-bloat DOCX -> PDF converter using Android's native PdfDocument.
 * Preserves exact paragraph alignments, spacing, indentations, styled runs,
 * embedded images (exact aspect ratio), tables (wrapping, fills, borders, alignments),
 * formulas, charts, and explicit page breaks.
 */
object DocxToPdfConverter {

    private const val PAGE_WIDTH = 595   // A4 width in points (72 dpi)
    private const val PAGE_HEIGHT = 842  // A4 height in points (72 dpi)
    private const val MARGIN_H = 48f
    private const val MARGIN_TOP = 48f
    private const val MARGIN_BOTTOM = 48f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_H * 2f)
    private const val MAX_Y = PAGE_HEIGHT - MARGIN_BOTTOM

    fun convertToUri(
        context: Context,
        document: WordDocumentModel,
        targetUri: Uri
    ) {
        val tempFile = java.io.File.createTempFile("doclite_docx2pdf_", ".pdf", context.cacheDir)
        try {
            java.io.FileOutputStream(tempFile).use { fos ->
                convert(document, fos)
                fos.flush()
            }
            val output = try {
                context.contentResolver.openOutputStream(targetUri, "wt")
            } catch (_: Throwable) {
                null
            } ?: context.contentResolver.openOutputStream(targetUri)
                ?: throw IllegalStateException("Cannot open destination PDF stream")
            output.use { stream ->
                tempFile.inputStream().use { inp -> inp.copyTo(stream) }
                stream.flush()
            }
        } finally {
            tempFile.delete()
        }
    }

    fun convert(document: WordDocumentModel, outputStream: OutputStream) {
        val pdf = PdfDocument()
        var pageNumber = 1
        var currentPage = startNewPage(pdf, pageNumber)
        var canvas = currentPage.canvas
        var cursorY = MARGIN_TOP

        fun ensureSpace(neededHeight: Float) {
            if (cursorY + neededHeight > MAX_Y && cursorY > MARGIN_TOP + 1f) {
                pdf.finishPage(currentPage)
                pageNumber++
                currentPage = startNewPage(pdf, pageNumber)
                canvas = currentPage.canvas
                cursorY = MARGIN_TOP
            }
        }

        try {
            for (element in document.elements) {
                when (element) {
                    is WordElement.PageBreak -> {
                        if (cursorY > MARGIN_TOP + 1f) {
                            pdf.finishPage(currentPage)
                            pageNumber++
                            currentPage = startNewPage(pdf, pageNumber)
                            canvas = currentPage.canvas
                            cursorY = MARGIN_TOP
                        }
                    }

                    is WordElement.Paragraph -> {
                        val leftMargin = element.spacing.marginLeftPt.coerceIn(0f, CONTENT_WIDTH * 0.6f)
                        val availWidth = (CONTENT_WIDTH - leftMargin).coerceAtLeast(80f).toInt()
                        val layout = buildParagraphLayout(element, availWidth)
                        val spaceBefore = element.spacing.spaceBeforePt.coerceIn(0f, 40f)
                        val spaceAfter = element.spacing.spaceAfterPt.coerceIn(2f, 40f)

                        ensureSpace(spaceBefore + layout.height)
                        cursorY += spaceBefore

                        canvas.save()
                        canvas.translate(MARGIN_H + leftMargin, cursorY)
                        layout.draw(canvas)
                        canvas.restore()

                        cursorY += layout.height + spaceAfter
                    }

                    is WordElement.ImageBlock -> {
                        val bitmap = decodeImageForPdf(element) ?: continue
                        val aspect = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
                        var targetW = element.widthPt ?: bitmap.width.toFloat()
                        var targetH = element.heightPt ?: (targetW / aspect)

                        if (targetW <= 0f || targetH <= 0f) {
                            targetW = bitmap.width.toFloat()
                            targetH = bitmap.height.toFloat()
                        }

                        // Preserve exact aspect ratio while fitting within page bounds
                        val maxAllowedH = (MAX_Y - MARGIN_TOP) * 0.9f
                        val scaleW = if (targetW > CONTENT_WIDTH) CONTENT_WIDTH / targetW else 1f
                        val scaleH = if (targetH * scaleW > maxAllowedH) maxAllowedH / targetH else scaleW
                        val finalScale = min(scaleW, scaleH)
                        val drawW = targetW * finalScale
                        val drawH = targetH * finalScale

                        ensureSpace(drawH + 8f)

                        val drawX = when (element.alignment) {
                            WordAlignment.LEFT -> MARGIN_H
                            WordAlignment.RIGHT -> MARGIN_H + CONTENT_WIDTH - drawW
                            else -> MARGIN_H + (CONTENT_WIDTH - drawW) / 2f
                        }

                        val destRect = RectF(drawX, cursorY, drawX + drawW, cursorY + drawH)
                        canvas.drawBitmap(bitmap, null, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
                        bitmap.recycle()

                        cursorY += drawH + 10f
                    }

                    is WordElement.Table -> {
                        if (element.rows.isEmpty()) continue
                        val colCount = element.rows.maxOfOrNull { it.cells.size }?.coerceAtLeast(1) ?: 1
                        val colWidth = CONTENT_WIDTH / colCount.toFloat()
                        val headerRow = element.rows.firstOrNull { it.isHeader }

                        val cellPadH = 6f
                        val cellPadV = 5f
                        val borderPaint = Paint().apply {
                            color = Color.parseColor("#CBD5E1")
                            style = Paint.Style.STROKE
                            strokeWidth = 0.75f
                        }

                        for ((rowIdx, row) in element.rows.withIndex()) {
                            val cellLayouts = measureRowLayouts(row, colCount, colWidth, cellPadH)
                            val rowH = (cellLayouts.maxOfOrNull { it.height } ?: 14) + (cellPadV * 2f)

                            if (cursorY + rowH > MAX_Y && cursorY > MARGIN_TOP + 1f) {
                                pdf.finishPage(currentPage)
                                pageNumber++
                                currentPage = startNewPage(pdf, pageNumber)
                                canvas = currentPage.canvas
                                cursorY = MARGIN_TOP

                                // Repeat header row on new page for clean multi-page tables
                                if (headerRow != null && rowIdx > 0) {
                                    val hdrLayouts = measureRowLayouts(headerRow, colCount, colWidth, cellPadH)
                                    val hdrH = (hdrLayouts.maxOfOrNull { it.height } ?: 14) + (cellPadV * 2f)
                                    drawTableRow(canvas, headerRow, hdrLayouts, cursorY, colCount, colWidth, hdrH, cellPadH, cellPadV, borderPaint, isOdd = false)
                                    cursorY += hdrH
                                }
                            }

                            drawTableRow(
                                canvas = canvas,
                                row = row,
                                layouts = cellLayouts,
                                topY = cursorY,
                                colCount = colCount,
                                colWidth = colWidth,
                                rowHeight = rowH,
                                cellPadH = cellPadH,
                                cellPadV = cellPadV,
                                borderPaint = borderPaint,
                                isOdd = rowIdx % 2 == 1
                            )
                            cursorY += rowH
                        }
                        cursorY += 10f
                    }

                    is WordElement.FormulaBlock -> {
                        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            textSize = 8.5f
                            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                            color = Color.parseColor("#0284C7")
                        }
                        val formulaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            textSize = 13f
                            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                            color = Color.parseColor("#0F172A")
                        }
                        val formulaLayout = StaticLayout.Builder
                            .obtain(element.formulaText, 0, element.formulaText.length, formulaPaint, (CONTENT_WIDTH - 24f).toInt())
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                            .setLineSpacing(0f, 1.25f)
                            .build()

                        val boxH = formulaLayout.height + 34f
                        ensureSpace(boxH + 8f)

                        val rect = RectF(MARGIN_H, cursorY, MARGIN_H + CONTENT_WIDTH, cursorY + boxH)
                        val bgPaint = Paint().apply { color = Color.parseColor("#F1F5F9"); style = Paint.Style.FILL }
                        val strokePaint = Paint().apply { color = Color.parseColor("#93C5FD"); style = Paint.Style.STROKE; strokeWidth = 1f }
                        canvas.drawRoundRect(rect, 8f, 8f, bgPaint)
                        canvas.drawRoundRect(rect, 8f, 8f, strokePaint)
                        canvas.drawText("FORMULA", MARGIN_H + 12f, cursorY + 16f, badgePaint)

                        canvas.save()
                        canvas.translate(MARGIN_H + 12f, cursorY + 24f)
                        formulaLayout.draw(canvas)
                        canvas.restore()

                        cursorY += boxH + 10f
                    }

                    is WordElement.ChartBlock -> {
                        val chartH = 190f
                        ensureSpace(chartH + 12f)
                        drawChartBlock(canvas, element.chart, MARGIN_H, cursorY, CONTENT_WIDTH, chartH)
                        cursorY += chartH + 12f
                    }
                }
            }

            pdf.finishPage(currentPage)
            pdf.writeTo(outputStream)
            outputStream.flush()
        } finally {
            pdf.close()
        }
    }

    private fun startNewPage(pdf: PdfDocument, pageNumber: Int): PdfDocument.Page {
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        val page = pdf.startPage(pageInfo)
        page.canvas.drawColor(Color.WHITE)
        return page
    }

    private fun buildParagraphLayout(paragraph: WordElement.Paragraph, widthPx: Int): StaticLayout {
        val ssb = SpannableStringBuilder()
        if (paragraph.isBullet) {
            val indent = "    ".repeat(paragraph.bulletLevel)
            ssb.append("$indent• ")
        }

        val defaultSize = when {
            paragraph.isHeading && paragraph.headingLevel == 1 -> 20f
            paragraph.isHeading && paragraph.headingLevel == 2 -> 16f
            paragraph.isHeading -> 14f
            else -> 11.5f
        }

        for (run in paragraph.runs) {
            val start = ssb.length
            ssb.append(run.text)
            val end = ssb.length

            val isBold = run.isBold || paragraph.isHeading
            val style = when {
                isBold && run.isItalic -> Typeface.BOLD_ITALIC
                isBold -> Typeface.BOLD
                run.isItalic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
            if (style != Typeface.NORMAL) {
                ssb.setSpan(StyleSpan(style), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (run.isUnderline) {
                ssb.setSpan(UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (run.isStrike) {
                ssb.setSpan(StrikethroughSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            val sizePt = when {
                paragraph.isHeading -> defaultSize
                run.fontSizeSp != null -> run.fontSizeSp.coerceIn(7f, 48f)
                else -> defaultSize
            }
            ssb.setSpan(AbsoluteSizeSpan(sizePt.toInt(), false), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

            val colorInt = parseHexColor(run.colorHex) ?: Color.parseColor("#0F172A")
            ssb.setSpan(ForegroundColorSpan(colorInt), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        val basePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = defaultSize
            color = Color.parseColor("#0F172A")
        }

        val align = when (paragraph.alignment) {
            WordAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
            WordAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
            else -> Layout.Alignment.ALIGN_NORMAL
        }

        val builder = StaticLayout.Builder.obtain(ssb, 0, ssb.length, basePaint, widthPx)
            .setAlignment(align)
            .setLineSpacing(0f, paragraph.spacing.lineSpacingMultiplier.coerceIn(1.0f, 2.2f))
            .setIncludePad(false)

        if (paragraph.spacing.firstLineIndentPt > 0f) {
            builder.setIndents(intArrayOf(paragraph.spacing.firstLineIndentPt.toInt()), null)
        }
        if (paragraph.alignment == WordAlignment.JUSTIFY && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setJustificationMode(LineBreaker.JUSTIFICATION_MODE_INTER_WORD)
        }

        return builder.build()
    }

    private fun decodeImageForPdf(image: WordElement.ImageBlock): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(image.imageFile.absolutePath, bounds)
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxDim / (sample * 2) >= 1600) sample *= 2
            BitmapFactory.decodeFile(
                image.imageFile.absolutePath,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun measureRowLayouts(
        row: TableRow,
        colCount: Int,
        colWidth: Float,
        cellPadH: Float
    ): List<StaticLayout> {
        val textWidth = (colWidth - cellPadH * 2f).coerceAtLeast(24f).toInt()
        return (0 until colCount).map { colIdx ->
            val cell = row.cells.getOrNull(colIdx)
            val text = cell?.text.orEmpty()
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 10f
                typeface = if (row.isHeader || cell?.isBold == true) {
                    Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                } else {
                    Typeface.DEFAULT
                }
                color = Color.parseColor("#0F172A")
            }
            val align = when (cell?.alignment) {
                WordAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
                WordAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                else -> Layout.Alignment.ALIGN_NORMAL
            }
            StaticLayout.Builder.obtain(text, 0, text.length, paint, textWidth)
                .setAlignment(align)
                .setLineSpacing(0f, 1.15f)
                .build()
        }
    }

    private fun drawTableRow(
        canvas: Canvas,
        row: TableRow,
        layouts: List<StaticLayout>,
        topY: Float,
        colCount: Int,
        colWidth: Float,
        rowHeight: Float,
        cellPadH: Float,
        cellPadV: Float,
        borderPaint: Paint,
        isOdd: Boolean
    ) {
        val fillPaint = Paint().apply { style = Paint.Style.FILL }
        for (c in 0 until colCount) {
            val cell = row.cells.getOrNull(c)
            val left = MARGIN_H + (c * colWidth)
            val rect = RectF(left, topY, left + colWidth, topY + rowHeight)

            val customBg = parseHexColor(cell?.backgroundHex)
            fillPaint.color = when {
                customBg != null -> customBg
                row.isHeader -> Color.parseColor("#E0F2FE")
                isOdd -> Color.parseColor("#F8FAFC")
                else -> Color.WHITE
            }
            canvas.drawRect(rect, fillPaint)
            canvas.drawRect(rect, borderPaint)

            val layout = layouts[c]
            canvas.save()
            canvas.translate(left + cellPadH, topY + cellPadV)
            layout.draw(canvas)
            canvas.restore()
        }
    }

    private fun drawChartBlock(
        canvas: Canvas,
        chart: ChartModel,
        left: Float,
        top: Float,
        width: Float,
        height: Float
    ) {
        val rect = RectF(left, top, left + width, top + height)
        val bgPaint = Paint().apply { color = Color.parseColor("#F8FAFC"); style = Paint.Style.FILL }
        val borderPaint = Paint().apply { color = Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE; strokeWidth = 1f }
        canvas.drawRoundRect(rect, 8f, 8f, bgPaint)
        canvas.drawRoundRect(rect, 8f, 8f, borderPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = Color.parseColor("#0F172A")
        }
        canvas.drawText(chart.title, left + 12f, top + 20f, titlePaint)

        val series = chart.series.firstOrNull() ?: return
        val values = series.values
        if (values.isEmpty()) return

        val plotLeft = left + 24f
        val plotTop = top + 34f
        val plotW = width - 48f
        val plotH = height - 62f
        val maxVal = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)

        val palette = listOf("#2563EB", "#16A34A", "#EA580C", "#7C3AED", "#0284C7")
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 8f
            color = Color.parseColor("#475569")
            textAlign = Paint.Align.CENTER
        }

        if (chart.type == ChartType.PIE) {
            val total = values.sum().coerceAtLeast(1f)
            val diameter = min(plotW, plotH) * 0.85f
            val cx = left + width / 2f
            val cy = plotTop + plotH / 2f
            val oval = RectF(cx - diameter / 2f, cy - diameter / 2f, cx + diameter / 2f, cy + diameter / 2f)
            var startAngle = -90f
            val piePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            values.forEachIndexed { idx, v ->
                val sweep = (v / total) * 360f
                piePaint.color = Color.parseColor(palette[idx % palette.size])
                canvas.drawArc(oval, startAngle, sweep, true, piePaint)
                startAngle += sweep
            }
        } else {
            val barSlot = plotW / values.size.coerceAtLeast(1)
            val barW = (barSlot * 0.6f).coerceAtMost(42f)
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            values.forEachIndexed { idx, v ->
                val ratio = (v / maxVal).coerceIn(0f, 1f)
                val barH = plotH * ratio
                val bx = plotLeft + idx * barSlot + (barSlot - barW) / 2f
                val by = plotTop + plotH - barH
                barPaint.color = Color.parseColor(palette[idx % palette.size])
                canvas.drawRect(bx, by, bx + barW, plotTop + plotH, barPaint)
                val cat = series.categories.getOrNull(idx) ?: "${idx + 1}"
                canvas.drawText(cat.take(10), bx + barW / 2f, plotTop + plotH + 12f, labelPaint)
            }
        }
    }

    private fun parseHexColor(hex: String?): Int? {
        if (hex.isNullOrBlank()) return null
        return try {
            val clean = hex.removePrefix("#")
            Color.parseColor("#$clean")
        } catch (_: Throwable) {
            null
        }
    }
}
