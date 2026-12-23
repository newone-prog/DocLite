package com.doclite.app.parser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Ultra-lightweight PDF Parser & Renderer wrapping Android's native PdfRenderer.
 * 
 * Features:
 * - Zero third-party library overhead (0 KB external binary bloat).
 * - Low RAM: High-efficiency LRU page bitmap cache (max 4 pages in memory).
 * - Non-blocking dimensions cache prevents UI thread lock contention.
 * - Handles both direct seekable file descriptors and streamed content URIs.
 */
class PdfDocumentParser(
    private val context: Context,
    private val uri: Uri
) : Closeable {

    private var pfd: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    private var tempFile: File? = null

    // Non-blocking dimension cache to prevent UI thread lock contention
    private val dimensionsCache = ConcurrentHashMap<Int, Pair<Int, Int>>()

    // LRU Cache for rendered page bitmaps (retains up to 4 pages = ~15-20MB RAM max)
    // Note: Do not call recycle() on eviction while Compose ImageBitmap may still draw it; GC reclaims it safely.
    private val pageBitmapCache = LruCache<Int, Bitmap>(4)

    val pageCount: Int
        get() = renderer?.pageCount ?: 0

    init {
        openRenderer()
    }

    private fun openRenderer() {
        try {
            // First try direct seekable ParcelFileDescriptor from ContentResolver
            pfd = context.contentResolver.openFileDescriptor(uri, "r")
            if (pfd != null) {
                renderer = PdfRenderer(pfd!!)
                return
            }
        } catch (_: Exception) {
            // Not directly seekable or security restriction -> copy stream to temp file
            safeClose(pfd)
            pfd = null
        }

        // Fallback: Copy to app private cache
        try {
            val cacheDir = context.cacheDir
            val temp = File.createTempFile("doclite_pdf_", ".tmp", cacheDir)
            tempFile = temp

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temp).use { output ->
                    input.copyTo(output)
                }
            }

            pfd = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd!!)
        } catch (e: Exception) {
            close()
            throw e
        }
    }

    fun getPageDimensions(pageIndex: Int): Pair<Int, Int> {
        dimensionsCache[pageIndex]?.let { return it }

        synchronized(this) {
            dimensionsCache[pageIndex]?.let { return it }
            val r = renderer ?: return Pair(0, 0)
            if (pageIndex < 0 || pageIndex >= r.pageCount) return Pair(0, 0)

            var page: PdfRenderer.Page? = null
            return try {
                page = r.openPage(pageIndex)
                val dims = Pair(page.width, page.height)
                dimensionsCache[pageIndex] = dims
                dims
            } catch (_: Exception) {
                Pair(0, 0)
            } finally {
                try {
                    page?.close()
                } catch (_: Exception) {}
            }
        }
    }

    @Synchronized
    fun renderPage(
        pageIndex: Int,
        targetWidth: Int,
        targetHeight: Int,
        scaleMultiplier: Float = 1.0f
    ): Bitmap? {
        val cached = pageBitmapCache.get(pageIndex)
        if (cached != null && !cached.isRecycled) {
            return cached
        }

        val r = renderer ?: return null
        if (pageIndex < 0 || pageIndex >= r.pageCount) return null

        var page: PdfRenderer.Page? = null
        return try {
            page = r.openPage(pageIndex)

            val originalW = page.width
            val originalH = page.height
            dimensionsCache[pageIndex] = Pair(originalW, originalH)

            // Calculate target dimension maintaining aspect ratio
            val w: Int
            val h: Int

            if (targetWidth > 0 && targetHeight > 0) {
                val scale = minOf(
                    targetWidth.toFloat() / originalW.toFloat(),
                    targetHeight.toFloat() / originalH.toFloat()
                ) * scaleMultiplier
                w = (originalW * scale).toInt().coerceAtLeast(100)
                h = (originalH * scale).toInt().coerceAtLeast(100)
            } else {
                w = (originalW * scaleMultiplier).toInt().coerceAtLeast(100)
                h = (originalH * scaleMultiplier).toInt().coerceAtLeast(100)
            }

            // Cap maximum dimensions to prevent OOM
            val boundedW = w.coerceAtMost(3000)
            val boundedH = h.coerceAtMost(4000)

            val bitmap = Bitmap.createBitmap(boundedW, boundedH, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)

            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            pageBitmapCache.put(pageIndex, bitmap)
            bitmap
        } catch (_: Exception) {
            null
        } finally {
            try {
                page?.close()
            } catch (_: Exception) {}
        }
    }

    @Synchronized
    fun renderThumbnail(
        pageIndex: Int,
        rotationDegrees: Int = 0,
        maxWidthPx: Int = 260
    ): Bitmap? {
        val r = renderer ?: return null
        if (pageIndex < 0 || pageIndex >= r.pageCount) return null

        var page: PdfRenderer.Page? = null
        var rawBitmap: Bitmap? = null
        return try {
            page = r.openPage(pageIndex)
            val aspect = page.height.toFloat() / page.width.coerceAtLeast(1)
            val targetW = maxWidthPx.coerceIn(80, 480)
            val targetH = (targetW * aspect).toInt().coerceAtLeast(1)
            rawBitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            rawBitmap.eraseColor(Color.WHITE)
            page.render(rawBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

            val normRot = ((rotationDegrees % 360) + 360) % 360
            if (normRot == 0) {
                val out = rawBitmap
                rawBitmap = null
                out
            } else {
                val matrix = android.graphics.Matrix().apply { postRotate(normRot.toFloat()) }
                Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
            }
        } catch (_: Throwable) {
            null
        } finally {
            try { page?.close() } catch (_: Throwable) {}
            rawBitmap?.recycle()
        }
    }

    override fun close() {
        try {
            pageBitmapCache.evictAll()
            dimensionsCache.clear()
            renderer?.close()
        } catch (_: Exception) {}
        renderer = null

        safeClose(pfd)
        pfd = null

        tempFile?.let {
            if (it.exists()) it.delete()
        }
        tempFile = null
    }

    private fun safeClose(c: Closeable?) {
        try {
            c?.close()
        } catch (_: Exception) {}
    }
}
