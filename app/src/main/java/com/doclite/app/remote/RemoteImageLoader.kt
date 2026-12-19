package com.doclite.app.remote

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Ultra-lightweight in-memory remote icon/image loader using BitmapFactory.
 */
object RemoteImageLoader {
    private val cache = ConcurrentHashMap<String, ImageBitmap>()

    suspend fun load(urlString: String): ImageBitmap? {
        if (urlString.isBlank()) return null
        cache[urlString]?.let { return it }
        return withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4000
                    readTimeout = 4000
                    instanceFollowRedirects = true
                }
                if (conn.responseCode !in 200..299) return@withContext null
                val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
                val imageBitmap = bmp.asImageBitmap()
                cache[urlString] = imageBitmap
                imageBitmap
            } catch (_: Throwable) {
                null
            } finally {
                conn?.disconnect()
            }
        }
    }
}

@Composable
fun rememberRemoteImage(url: String): ImageBitmap? {
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        if (url.isNotBlank()) {
            bitmap = RemoteImageLoader.load(url)
        }
    }
    return bitmap
}

fun parseHexColorOrNull(hex: String): Color? {
    val clean = hex.trim().removePrefix("#")
    if (clean.length != 6 && clean.length != 8) return null
    return try {
        val value = clean.toLong(16)
        if (clean.length == 6) Color(0xFF000000L or value) else Color(value)
    } catch (_: Throwable) {
        null
    }
}
