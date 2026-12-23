package com.doclite.app.tools.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import com.doclite.app.model.WordDocumentModel
import com.doclite.app.ui.utils.DocxToPdfConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class OverlayKind {
    TEXT,
    DATE,
    CHECKMARK,
    CROSS,
    SIGNATURE
}

data class PdfOverlayElement(
    val id: String,
    val pageIndex: Int,
    val kind: OverlayKind,
    val normX: Float, // center X in [0..1]
    val normY: Float, // center Y in [0..1]
    val scale: Float = 1f,
    val text: String = "",
    val colorInt: Int = Color.rgb(15, 23, 42),
    val bitmap: Bitmap? = null
)

data class RedactionBox(
    val id: String,
    val pageIndex: Int,
    val normLeft: Float,
    val normTop: Float,
    val normRight: Float,
    val normBottom: Float
)

data class WatermarkSpec(
    val text: String,
    val opacity: Float = 0.22f,
    val angleDeg: Float = -32f,
    val tiled: Boolean = true,
    val colorInt: Int = Color.rgb(220, 38, 38)
)

/**
 * Wave 2 shared engine for Fill & Sign, Watermark, Smart Copy Protection,
 * Metadata Cleaner, and Irreversible Pixel-Flatten Redaction.
 *
 * Security guarantee:
 * - Redacted regions are overwritten with solid opaque black pixels on the rasterized page
 *   and re-encoded via PdfDocument, making underlying text/layers 100% unrecoverable.
 * - PdfDocument output omits source /Info, /Metadata XMP, and hidden annotations.
 */
object Wave2PdfEngine {

    suspend fun convertDocxToTempPdfUri(
        context: Context,
        wordDoc: WordDocumentModel
    ): Uri = withContext(Dispatchers.IO) {
        val outDir = File(context.cacheDir, "wave2_docx").apply { mkdirs() }
        val tempFile = File(outDir, "docx_form_${System.currentTimeMillis()}.pdf")
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        DocxToPdfConverter.convertToUri(context, wordDoc, contentUri)
        contentUri
    }

    suspend fun exportProcessedPdf(
        context: Context,
        sourceUri: Uri,
        targetUri: Uri,
        overlays: List<PdfOverlayElement> = emptyList(),
        redactions: List<RedactionBox> = emptyList(),
        watermark: WatermarkSpec? = null,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ) = withContext(Dispatchers.IO) {
        val tempSource: File? = null
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var fallbackTemp: File? = null
        val pdfDoc = PdfDocument()
        val tempOut = File.createTempFile("doclite_w2_", ".pdf", context.cacheDir)

        try {
            var directPfd: ParcelFileDescriptor? = null
            try {
                directPfd = context.contentResolver.openFileDescriptor(sourceUri, "r")
                if (directPfd != null) {
                    renderer = PdfRenderer(directPfd)
                    pfd = directPfd
                }
            } catch (_: Throwable) {
                try { directPfd?.close() } catch (_: Throwable) {}
                renderer = null
                pfd = null
            }
            if (renderer == null) {
                fallbackTemp = File.createTempFile("doclite_w2_src_", ".pdf", context.cacheDir)
                context.contentResolver.openInputStream(sourceUri)?.use { inp ->
                    FileOutputStream(fallbackTemp).use { out -> inp.copyTo(out) }
                } ?: error("Cannot open source PDF")
                pfd = ParcelFileDescriptor.open(fallbackTemp, ParcelFileDescriptor.MODE_READ_ONLY)
                renderer = PdfRenderer(pfd)
            }
            val total = renderer.pageCount
            require(total > 0) { "Empty PDF" }

            for (pageIdx in 0 until total) {
                coroutineContext.ensureActive()
                onProgress(pageIdx + 1, total)

                var page: PdfRenderer.Page? = null
                var bmp: Bitmap? = null
                try {
                    page = renderer.openPage(pageIdx)
                    val baseW = max(1, page.width)
                    val baseH = max(1, page.height)
                    val scale = 2.0f
                    val maxDim = 1650f
                    val clamp = min(1f, maxDim / max(baseW * scale, baseH * scale))
                    val renderW = max(1, (baseW * scale * clamp).roundToInt())
                    val renderH = max(1, (baseH * scale * clamp).roundToInt())

                    bmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                    val canvas = Canvas(bmp)

                    // 1. Irreversible Redaction (drawn directly into bitmap pixels)
                    val pageRedactions = redactions.filter { it.pageIndex == pageIdx }
                    if (pageRedactions.isNotEmpty()) {
                        val redactPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.BLACK
                            style = Paint.Style.FILL
                        }
                        pageRedactions.forEach { box ->
                            val l = min(box.normLeft, box.normRight).coerceIn(0f, 1f) * renderW
                            val t = min(box.normTop, box.normBottom).coerceIn(0f, 1f) * renderH
                            val r = max(box.normLeft, box.normRight).coerceIn(0f, 1f) * renderW
                            val b = max(box.normTop, box.normBottom).coerceIn(0f, 1f) * renderH
                            canvas.drawRect(l, t, r, b, redactPaint)
                        }
                    }

                    // 2. Fill & Sign Overlays
                    val pageOverlays = overlays.filter { it.pageIndex == pageIdx }
                    pageOverlays.forEach { el ->
                        drawOverlayElement(canvas, el, renderW, renderH)
                    }

                    // 3. Watermark (Smart Copy Protection / Custom Watermark)
                    if (watermark != null && watermark.text.isNotBlank()) {
                        drawWatermark(canvas, watermark, renderW, renderH)
                    }

                    val pageInfo = PdfDocument.PageInfo.Builder(baseW, baseH, pageIdx + 1).create()
                    val outPage = pdfDoc.startPage(pageInfo)
                    val m = Matrix().apply {
                        setScale(baseW.toFloat() / renderW, baseH.toFloat() / renderH)
                    }
                    outPage.canvas.drawBitmap(bmp, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    pdfDoc.finishPage(outPage)
                } finally {
                    try { page?.close() } catch (_: Throwable) {}
                    bmp?.recycle()
                }
            }

            FileOutputStream(tempOut).use { fos -> pdfDoc.writeTo(fos) }
            if (!tempOut.exists() || tempOut.length() <= 0L) error("Generated PDF was empty")

            val outStream = try {
                context.contentResolver.openOutputStream(targetUri, "wt")
            } catch (_: Throwable) {
                null
            } ?: context.contentResolver.openOutputStream(targetUri)
                ?: error("Cannot write output PDF")

            outStream.use { out ->
                tempOut.inputStream().use { inp -> inp.copyTo(out) }
                out.flush()
            }
        } finally {
            try { pdfDoc.close() } catch (_: Throwable) {}
            try { renderer?.close() } catch (_: Throwable) {}
            try { pfd?.close() } catch (_: Throwable) {}
            try { fallbackTemp?.delete() } catch (_: Throwable) {}
            try { tempSource?.delete() } catch (_: Throwable) {}
            tempOut.delete()
        }
    }

    private fun drawOverlayElement(
        canvas: Canvas,
        el: PdfOverlayElement,
        w: Int,
        h: Int
    ) {
        val cx = el.normX.coerceIn(0.02f, 0.98f) * w
        val cy = el.normY.coerceIn(0.02f, 0.98f) * h
        val baseUnit = min(w, h)

        when (el.kind) {
            OverlayKind.SIGNATURE -> {
                val bmp = el.bitmap ?: return
                if (bmp.isRecycled) return
                val targetW = (baseUnit * 0.28f * el.scale).coerceIn(40f, w * 0.85f)
                val aspect = bmp.height.toFloat() / max(1, bmp.width)
                val targetH = targetW * aspect
                val dst = RectF(cx - targetW / 2f, cy - targetH / 2f, cx + targetW / 2f, cy + targetH / 2f)
                canvas.drawBitmap(bmp, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            }
            OverlayKind.CHECKMARK, OverlayKind.CROSS -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (el.kind == OverlayKind.CHECKMARK) Color.rgb(5, 150, 105) else Color.rgb(220, 38, 38)
                    textSize = (baseUnit * 0.048f * el.scale).coerceIn(16f, 180f)
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
                val symbol = if (el.kind == OverlayKind.CHECKMARK) "✓" else "✕"
                val fm = paint.fontMetrics
                val baseline = cy - (fm.ascent + fm.descent) / 2f
                canvas.drawText(symbol, cx, baseline, paint)
            }
            OverlayKind.TEXT, OverlayKind.DATE -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = el.colorInt
                    textSize = (baseUnit * 0.032f * el.scale).coerceIn(14f, 140f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val fm = paint.fontMetrics
                val baseline = cy - (fm.ascent + fm.descent) / 2f
                canvas.drawText(el.text, cx, baseline, paint)
            }
        }
    }

    private fun drawWatermark(
        canvas: Canvas,
        spec: WatermarkSpec,
        w: Int,
        h: Int
    ) {
        val alphaInt = (spec.opacity.coerceIn(0.06f, 0.80f) * 255f).roundToInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(
                alphaInt,
                Color.red(spec.colorInt),
                Color.green(spec.colorInt),
                Color.blue(spec.colorInt)
            )
            textSize = (min(w, h) * if (spec.tiled) 0.028f else 0.042f).coerceIn(14f, 52f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        if (!spec.tiled) {
            canvas.save()
            canvas.rotate(spec.angleDeg, w / 2f, h / 2f)
            canvas.drawText(spec.text, w / 2f, h / 2f, paint)
            canvas.restore()
            return
        }

        val textWidth = max(120f, paint.measureText(spec.text))
        val stepX = textWidth + min(w, h) * 0.14f
        val stepY = min(w, h) * 0.20f

        canvas.save()
        canvas.rotate(spec.angleDeg, w / 2f, h / 2f)
        var y = -h.toFloat() * 0.5f
        var rowIdx = 0
        while (y < h * 1.5f) {
            val offsetX = if (rowIdx % 2 == 0) 0f else stepX * 0.5f
            var x = -w.toFloat() * 0.5f + offsetX
            while (x < w * 1.5f) {
                canvas.drawText(spec.text, x, y, paint)
                x += stepX
            }
            y += stepY
            rowIdx++
        }
        canvas.restore()
    }

    fun decodeSignatureBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            if (opts.outWidth <= 0 || opts.outHeight <= 0) {
                return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }
            var sample = 1
            while (opts.outWidth / sample > 600 || opts.outHeight / sample > 600) {
                sample *= 2
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        } catch (_: Throwable) {
            null
        }
    }
}
