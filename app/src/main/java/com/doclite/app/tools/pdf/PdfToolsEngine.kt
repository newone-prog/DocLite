package com.doclite.app.tools.pdf

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PdfPageSpec(
    val id: String,
    val sourceUri: Uri,
    val sourceLabel: String,
    val pageIndex: Int,
    val rotationDegrees: Int = 0
)

enum class ImageExportFormat(val ext: String, val mime: String, val compressFormat: Bitmap.CompressFormat) {
    JPG("jpg", "image/jpeg", Bitmap.CompressFormat.JPEG),
    PNG("png", "image/png", Bitmap.CompressFormat.PNG)
}

data class CompressionResult(
    val originalBytes: Long,
    val compressedBytes: Long,
    val hitTarget: Boolean
)

/**
 * Shared, zero-bloat PDF processing engine built strictly on Android's native
 * PdfRenderer + PdfDocument + BitmapFactory.
 *
 * Invariants:
 * - Zero eager background work: runs only inside user-triggered suspend calls.
 * - Page-by-page streaming: every Page, Bitmap, PFD, and temp file is closed/deleted in finally.
 * - Cooperative cancellation via coroutineContext.ensureActive().
 */
object PdfToolsEngine {

    private val thumbnailMutex = Mutex()

    private class RendererHandle(
        val pfd: ParcelFileDescriptor,
        val renderer: PdfRenderer,
        val tempFile: File?
    ) : AutoCloseable {
        override fun close() {
            try { renderer.close() } catch (_: Throwable) {}
            try { pfd.close() } catch (_: Throwable) {}
            try { tempFile?.delete() } catch (_: Throwable) {}
        }
    }

    private fun openRenderer(context: Context, uri: Uri): RendererHandle {
        var directPfd: ParcelFileDescriptor? = null
        try {
            directPfd = context.contentResolver.openFileDescriptor(uri, "r")
            if (directPfd != null) {
                return RendererHandle(directPfd, PdfRenderer(directPfd), null)
            }
        } catch (_: Throwable) {
            try { directPfd?.close() } catch (_: Throwable) {}
        }

        val temp = File.createTempFile("doclite_tool_", ".pdf", context.cacheDir)
        var tempPfd: ParcelFileDescriptor? = null
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temp).use { output -> input.copyTo(output) }
            } ?: error("Cannot open PDF stream")
            tempPfd = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
            return RendererHandle(tempPfd, PdfRenderer(tempPfd), temp)
        } catch (t: Throwable) {
            try { tempPfd?.close() } catch (_: Throwable) {}
            temp.delete()
            throw t
        }
    }

    suspend fun getPageCount(context: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        openRenderer(context, uri).use { it.renderer.pageCount }
    }

    suspend fun renderThumbnail(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        rotationDegrees: Int = 0,
        maxWidthPx: Int = 260
    ): Bitmap? = withContext(Dispatchers.IO) {
        kotlinx.coroutines.withTimeoutOrNull(12_000L) {
            thumbnailMutex.withLock {
                coroutineContext.ensureActive()
                try {
                    openRenderer(context, uri).use { handle ->
                        if (pageIndex !in 0 until handle.renderer.pageCount) return@withLock null
                        var page: PdfRenderer.Page? = null
                        var rawBitmap: Bitmap? = null
                        try {
                            page = handle.renderer.openPage(pageIndex)
                            val aspect = page.height.toFloat() / max(1, page.width)
                            val targetW = maxWidthPx.coerceIn(80, 400)
                            val targetH = (targetW * aspect).roundToInt().coerceAtLeast(1)
                            rawBitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            rawBitmap.eraseColor(Color.WHITE)
                            page.render(rawBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val normRot = ((rotationDegrees % 360) + 360) % 360
                            if (normRot == 0) {
                                val out = rawBitmap
                                rawBitmap = null
                                out
                            } else {
                                val matrix = Matrix().apply { postRotate(normRot.toFloat()) }
                                Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                            }
                        } finally {
                            try { page?.close() } catch (_: Throwable) {}
                            rawBitmap?.recycle()
                        }
                    }
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    android.util.Log.e("DocLitePdfTools", "renderThumbnail failed for $uri page $pageIndex", t)
                    null
                }
            }
        }
    }

    /**
     * Builds a new PDF from an ordered list of [PdfPageSpec]s.
     * Powers Merge, Split, Extract, Organise, and Smart PDF Organiser.
     */
    suspend fun buildPdfFromSpecs(
        context: Context,
        specs: List<PdfPageSpec>,
        targetUri: Uri,
        dpiScale: Float = 2.0f,
        jpegQuality: Int? = null,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ) = withContext(Dispatchers.IO) {
        require(specs.isNotEmpty()) { "No pages selected" }
        val tempOut = File.createTempFile("doclite_out_", ".pdf", context.cacheDir)
        try {
            buildPdfToFile(context, specs, tempOut, dpiScale, jpegQuality, onProgress)
            if (!tempOut.exists() || tempOut.length() <= 0L) {
                error("Generated PDF was empty")
            }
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
            tempOut.delete()
        }
    }

    private suspend fun buildPdfToFile(
        context: Context,
        specs: List<PdfPageSpec>,
        outFile: File,
        dpiScale: Float,
        jpegQuality: Int?,
        onProgress: (Int, Int) -> Unit
    ) {
        val handles = LinkedHashMap<Uri, RendererHandle>()
        val pdfDoc = PdfDocument()
        try {
            specs.forEachIndexed { idx, spec ->
                coroutineContext.ensureActive()
                onProgress(idx + 1, specs.size)
                val handle = handles.getOrPut(spec.sourceUri) { openRenderer(context, spec.sourceUri) }
                if (spec.pageIndex !in 0 until handle.renderer.pageCount) return@forEachIndexed

                var page: PdfRenderer.Page? = null
                var rendered: Bitmap? = null
                var rotated: Bitmap? = null
                var compressedBmp: Bitmap? = null
                try {
                    page = handle.renderer.openPage(spec.pageIndex)
                    val baseW = max(1, page.width)
                    val baseH = max(1, page.height)
                    val scale = dpiScale.coerceIn(0.4f, 2.2f)
                    val maxDim = 1650f
                    val rawW = baseW * scale
                    val rawH = baseH * scale
                    val clampFactor = min(1f, maxDim / max(rawW, rawH))
                    val renderW = max(1, (rawW * clampFactor).roundToInt())
                    val renderH = max(1, (rawH * clampFactor).roundToInt())

                    rendered = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                    rendered.eraseColor(Color.WHITE)
                    page.render(rendered, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                    val normRot = ((spec.rotationDegrees % 360) + 360) % 360
                    val oriented = if (normRot != 0) {
                        val m = Matrix().apply { postRotate(normRot.toFloat()) }
                        rotated = Bitmap.createBitmap(rendered, 0, 0, rendered.width, rendered.height, m, true)
                        rotated
                    } else {
                        rendered
                    }

                    val drawableBmp = if (jpegQuality != null) {
                        val baos = ByteArrayOutputStream()
                        oriented.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(15, 95), baos)
                        val bytes = baos.toByteArray()
                        compressedBmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        compressedBmp ?: oriented
                    } else {
                        oriented
                    }

                    val outPageW = if (normRot == 90 || normRot == 270) baseH else baseW
                    val outPageH = if (normRot == 90 || normRot == 270) baseW else baseH
                    val pageInfo = PdfDocument.PageInfo.Builder(outPageW, outPageH, idx + 1).create()
                    val outPage = pdfDoc.startPage(pageInfo)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    val destMatrix = Matrix().apply {
                        setScale(
                            outPageW.toFloat() / max(1, drawableBmp.width),
                            outPageH.toFloat() / max(1, drawableBmp.height)
                        )
                    }
                    outPage.canvas.drawBitmap(drawableBmp, destMatrix, paint)
                    pdfDoc.finishPage(outPage)
                } finally {
                    try { page?.close() } catch (_: Throwable) {}
                    compressedBmp?.recycle()
                    rotated?.recycle()
                    rendered?.recycle()
                }
            }

            FileOutputStream(outFile).use { fos -> pdfDoc.writeTo(fos) }
        } finally {
            try { pdfDoc.close() } catch (_: Throwable) {}
            handles.values.forEach { it.close() }
        }
    }

    /**
     * Splits a PDF into multiple files inside [treeUri], one file per [pageGroups] entry.
     */
    suspend fun splitPdfToTree(
        context: Context,
        sourceUri: Uri,
        baseName: String,
        pageGroups: List<List<Int>>,
        treeUri: Uri,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Int = withContext(Dispatchers.IO) {
        val treeDocUri = DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )
        var created = 0
        val cleanBase = baseName.removeSuffix(".pdf").ifBlank { "DocLite_Split" }
        pageGroups.forEachIndexed { idx, group ->
            coroutineContext.ensureActive()
            onProgress(idx + 1, pageGroups.size)
            val specs = group.map { pIdx ->
                PdfPageSpec(
                    id = "split_${idx}_$pIdx",
                    sourceUri = sourceUri,
                    sourceLabel = cleanBase,
                    pageIndex = pIdx
                )
            }
            val outName = "${cleanBase}_part${idx + 1}.pdf"
            val outUri = DocumentsContract.createDocument(
                context.contentResolver,
                treeDocUri,
                "application/pdf",
                outName
            ) ?: error("Cannot create $outName")
            buildPdfFromSpecs(context, specs, outUri)
            created++
        }
        created
    }

    /**
     * Compresses a PDF toward [targetBytes] using adaptive DPI + JPEG quality passes.
     */
    suspend fun compressPdfToTarget(
        context: Context,
        sourceUri: Uri,
        targetUri: Uri,
        targetBytes: Long,
        onProgress: (String) -> Unit = {}
    ): CompressionResult = withContext(Dispatchers.IO) {
        val origBytes = queryFileSize(context, sourceUri)
        val count = getPageCount(context, sourceUri)
        require(count > 0) { "Empty PDF" }
        val specs = (0 until count).map { idx ->
            PdfPageSpec("cmp_$idx", sourceUri, "source", idx)
        }

        // Ordered quality profiles from crispest to smallest
        val profiles = listOf(
            1.5f to 80,
            1.2f to 65,
            1.0f to 52,
            0.85f to 42,
            0.70f to 32,
            0.55f to 24
        )

        val bestFile = File.createTempFile("doclite_cmp_best_", ".pdf", context.cacheDir)
        val candidateFile = File.createTempFile("doclite_cmp_try_", ".pdf", context.cacheDir)
        var bestSize = Long.MAX_VALUE

        try {
            for ((stepIdx, profile) in profiles.withIndex()) {
                coroutineContext.ensureActive()
                onProgress("Optimizing pass ${stepIdx + 1}/${profiles.size}…")
                buildPdfToFile(
                    context = context,
                    specs = specs,
                    outFile = candidateFile,
                    dpiScale = profile.first,
                    jpegQuality = profile.second,
                    onProgress = { _, _ -> }
                )
                val size = candidateFile.length()
                if (size < bestSize) {
                    bestSize = size
                    candidateFile.copyTo(bestFile, overwrite = true)
                }
                if (size <= targetBytes) break
            }

            val outStream = try {
                context.contentResolver.openOutputStream(targetUri, "wt")
            } catch (_: Throwable) {
                null
            } ?: context.contentResolver.openOutputStream(targetUri)
                ?: error("Cannot write compressed PDF")
            outStream.use { out ->
                bestFile.inputStream().use { inp -> inp.copyTo(out) }
                out.flush()
            }

            CompressionResult(
                originalBytes = origBytes,
                compressedBytes = bestSize,
                hitTarget = bestSize <= targetBytes
            )
        } finally {
            bestFile.delete()
            candidateFile.delete()
        }
    }

    /**
     * Combines multiple images into a single PDF document.
     */
    suspend fun imagesToPdf(
        context: Context,
        imageUris: List<Uri>,
        targetUri: Uri,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ) = withContext(Dispatchers.IO) {
        require(imageUris.isNotEmpty()) { "No images selected" }
        val pdfDoc = PdfDocument()
        try {
            imageUris.forEachIndexed { idx, imgUri ->
                coroutineContext.ensureActive()
                onProgress(idx + 1, imageUris.size)
                var bmp: Bitmap? = null
                var rotated: Bitmap? = null
                try {
                    bmp = decodeSampledBitmap(context, imgUri, 1800, 1800)
                        ?: return@forEachIndexed
                    val rot = readExifRotation(context, imgUri)
                    val finalBmp = if (rot != 0) {
                        val m = Matrix().apply { postRotate(rot.toFloat()) }
                        rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                        rotated
                    } else {
                        bmp
                    }

                    // Fit into A4-proportional page (595 x 842 pt) or landscape if wider
                    val isLand = finalBmp.width > finalBmp.height
                    val pageW = if (isLand) 842 else 595
                    val pageH = if (isLand) 595 else 842
                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                    val page = pdfDoc.startPage(pageInfo)
                    page.canvas.drawColor(Color.WHITE)

                    val margin = 20f
                    val availW = pageW - margin * 2f
                    val availH = pageH - margin * 2f
                    val scale = min(availW / finalBmp.width, availH / finalBmp.height)
                    val drawW = finalBmp.width * scale
                    val drawH = finalBmp.height * scale
                    val left = (pageW - drawW) / 2f
                    val top = (pageH - drawH) / 2f

                    val m = Matrix().apply {
                        setScale(scale, scale)
                        postTranslate(left, top)
                    }
                    page.canvas.drawBitmap(finalBmp, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    pdfDoc.finishPage(page)
                } finally {
                    rotated?.recycle()
                    bmp?.recycle()
                }
            }

            val outStream = try {
                context.contentResolver.openOutputStream(targetUri, "wt")
            } catch (_: Throwable) {
                null
            } ?: context.contentResolver.openOutputStream(targetUri)
                ?: error("Cannot write PDF")
            outStream.use { out ->
                pdfDoc.writeTo(out)
                out.flush()
            }
        } finally {
            try { pdfDoc.close() } catch (_: Throwable) {}
        }
    }

    /**
     * Exports selected PDF pages as JPG or PNG images into Pictures/DocLite via MediaStore.
     */
    suspend fun exportPagesToImages(
        context: Context,
        sourceUri: Uri,
        baseName: String,
        pageIndices: List<Int>,
        format: ImageExportFormat,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Int = withContext(Dispatchers.IO) {
        require(pageIndices.isNotEmpty()) { "No pages selected" }
        val cleanBase = baseName.removeSuffix(".pdf").ifBlank { "DocLite" }
        var saved = 0
        openRenderer(context, sourceUri).use { handle ->
            pageIndices.forEachIndexed { idx, pageIdx ->
                coroutineContext.ensureActive()
                onProgress(idx + 1, pageIndices.size)
                if (pageIdx !in 0 until handle.renderer.pageCount) return@forEachIndexed
                var page: PdfRenderer.Page? = null
                var bmp: Bitmap? = null
                try {
                    page = handle.renderer.openPage(pageIdx)
                    val scale = 2.0f
                    val w = max(1, (page.width * scale).roundToInt())
                    val h = max(1, (page.height * scale).roundToInt())
                    bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                    val fileName = "${cleanBase}_p${pageIdx + 1}.${format.ext}"
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, format.mime)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/DocLite")
                            put(MediaStore.Images.Media.IS_PENDING, 1)
                        }
                    }
                    val resolver = context.contentResolver
                    val imgUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("Cannot create image entry")
                    resolver.openOutputStream(imgUri)?.use { out ->
                        bmp.compress(format.compressFormat, 92, out)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        resolver.update(imgUri, values, null, null)
                    }
                    saved++
                } finally {
                    try { page?.close() } catch (_: Throwable) {}
                    bmp?.recycle()
                }
            }
        }
        saved
    }

    fun parsePageRanges(input: String, maxPages: Int): List<Int> {
        if (maxPages <= 0) return emptyList()
        val trimmed = input.trim()
        if (trimmed.isEmpty() || trimmed.equals("all", ignoreCase = true)) {
            return (0 until maxPages).toList()
        }
        val result = LinkedHashSet<Int>()
        trimmed.split(",").forEach { token ->
            val part = token.trim()
            if (part.contains("-")) {
                val bounds = part.split("-")
                val start = bounds.getOrNull(0)?.trim()?.toIntOrNull() ?: return@forEach
                val end = bounds.getOrNull(1)?.trim()?.toIntOrNull() ?: return@forEach
                val lo = min(start, end).coerceIn(1, maxPages)
                val hi = max(start, end).coerceIn(1, maxPages)
                for (p in lo..hi) result.add(p - 1)
            } else {
                val p = part.toIntOrNull() ?: return@forEach
                if (p in 1..maxPages) result.add(p - 1)
            }
        }
        return result.toList()
    }

    fun queryFileSize(context: Context, uri: Uri): Long {
        return try {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        } catch (_: Throwable) {
            0L
        }
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, reqW: Int, reqH: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var inSample = 1
        while (opts.outWidth / inSample > reqW || opts.outHeight / inSample > reqH) {
            inSample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = inSample }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
    }

    private fun readExifRotation(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                when (ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (_: Throwable) {
            0
        }
    }
}
