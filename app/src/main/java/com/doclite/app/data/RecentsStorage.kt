package com.doclite.app.data

import android.content.Context
import android.net.Uri
import com.doclite.app.model.RecentDocument
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.abs

class RecentsStorage(private val context: Context) {

    companion object {
        // Auto-clean cached external documents after 7 days (within the 5-10 day window)
        const val CACHE_EXPIRY_MS = 7L * 24 * 60 * 60 * 1000L
        private const val MAX_CACHE_FILE_BYTES = 50L * 1024 * 1024 // 50 MB safety cap per cached file
    }

    private val recentsFile: File
        get() = File(context.filesDir, "recent_documents.json")

    private val cachedRecentsDir: File
        get() = File(context.filesDir, "cached_recents").apply { mkdirs() }

    @Synchronized
    fun getRecents(): List<RecentDocument> {
        val file = recentsFile
        if (!file.exists()) return emptyList()

        return try {
            val jsonString = file.readText()
            val array = JSONArray(jsonString)
            val list = mutableListOf<RecentDocument>()

            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    RecentDocument(
                        uriString = obj.getString("uriString"),
                        name = obj.getString("name"),
                        sizeBytes = obj.optLong("sizeBytes", 0L),
                        typeName = obj.optString("typeName", "UNKNOWN"),
                        lastOpenedTimestamp = obj.optLong("lastOpenedTimestamp", System.currentTimeMillis()),
                        lastPageIndex = obj.optInt("lastPageIndex", 0),
                        isPinned = obj.optBoolean("isPinned", false),
                        cachedPath = obj.optString("cachedPath", "").ifBlank { null }
                    )
                )
            }
            // Pinned first, then sorted by lastOpenedTimestamp descending
            list.sortedWith(compareByDescending<RecentDocument> { it.isPinned }.thenByDescending { it.lastOpenedTimestamp })
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun addOrUpdateRecent(doc: RecentDocument) {
        val current = getRecents().toMutableList()
        val index = current.indexOfFirst { it.uriString == doc.uriString }

        if (index >= 0) {
            val existing = current[index]
            current[index] = doc.copy(
                isPinned = existing.isPinned,
                cachedPath = doc.cachedPath ?: existing.cachedPath
            )
        } else {
            current.add(0, doc)
        }

        // Limit to 50 recent documents to keep storage & RAM minimal
        val trimmed = if (current.size > 50) {
            val dropped = current.drop(50)
            dropped.forEach { d -> d.cachedPath?.let { File(it).delete() } }
            current.take(50)
        } else current
        saveToFile(trimmed)
    }

    @Synchronized
    fun removeRecent(uriString: String) {
        val all = getRecents()
        all.filter { it.uriString == uriString }.forEach { doc ->
            doc.cachedPath?.let { File(it).delete() }
        }
        val current = all.filterNot { it.uriString == uriString }
        saveToFile(current)
    }

    @Synchronized
    fun togglePin(uriString: String) {
        val current = getRecents().map {
            if (it.uriString == uriString) it.copy(isPinned = !it.isPinned) else it
        }
        saveToFile(current)
    }

    @Synchronized
    fun clearAll() {
        if (recentsFile.exists()) {
            recentsFile.delete()
        }
        cachedRecentsDir.listFiles()?.forEach { it.delete() }
    }

    /**
     * Copies a temporary external content:// document (e.g. from WhatsApp, Gmail, Telegram)
     * into app-private storage so reopening it from Recent Documents never fails with
     * SecurityException / "Cannot open text stream" after the provider revokes its grant.
     */
    fun cacheExternalDocument(
        uri: Uri,
        displayName: String,
        streamOpener: () -> InputStream?
    ): String? {
        if (uri.scheme != "content") return null
        return try {
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80).ifBlank { "document" }
            val hash = abs(uri.toString().hashCode()).toString(16)
            val outFile = File(cachedRecentsDir, "${hash}_$safeName")
            val tmpFile = File(cachedRecentsDir, "${hash}_$safeName.tmp")

            val copied = streamOpener()?.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_CACHE_FILE_BYTES) {
                            return@use false
                        }
                        output.write(buf, 0, read)
                    }
                    output.flush()
                    total > 0L
                }
            } ?: false

            if (copied && tmpFile.exists()) {
                if (outFile.exists()) outFile.delete()
                tmpFile.renameTo(outFile)
                outFile.setLastModified(System.currentTimeMillis())
                outFile.absolutePath
            } else {
                tmpFile.delete()
                if (outFile.exists() && outFile.length() > 0L) {
                    outFile.setLastModified(System.currentTimeMillis())
                    outFile.absolutePath
                } else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    @Synchronized
    fun findCachedFile(uriString: String): File? {
        val doc = getRecents().firstOrNull { it.uriString == uriString } ?: return null
        val path = doc.cachedPath ?: return null
        val file = File(path)
        if (file.exists() && file.canRead() && file.length() > 0L) {
            file.setLastModified(System.currentTimeMillis())
            return file
        }
        return null
    }

    /**
     * Auto-cleans cached external files older than [maxAgeMs] (default 7 days)
     * and prunes expired unpinned content:// recents whose cache expired.
     */
    @Synchronized
    fun cleanupExpiredCache(maxAgeMs: Long = CACHE_EXPIRY_MS) {
        val cutoff = System.currentTimeMillis() - maxAgeMs

        // 1. Delete stale cached files older than 7 days
        cachedRecentsDir.listFiles()?.forEach { file ->
            if (file.isFile && (file.lastModified() < cutoff || file.name.endsWith(".tmp"))) {
                file.delete()
            }
        }

        // 2. Clean up recent entries referencing deleted caches or expired unpinned external URIs
        val current = getRecents()
        if (current.isEmpty()) return

        var changed = false
        val updated = current.mapNotNull { doc ->
            val cacheFile = doc.cachedPath?.let { File(it) }
            val cacheExists = cacheFile != null && cacheFile.exists() && cacheFile.length() > 0L
            val isExpired = doc.lastOpenedTimestamp < cutoff

            if (!doc.isPinned && isExpired && doc.uriString.startsWith("content://") && !cacheExists) {
                changed = true
                null
            } else if (doc.cachedPath != null && !cacheExists) {
                changed = true
                doc.copy(cachedPath = null)
            } else {
                doc
            }
        }

        if (changed) {
            saveToFile(updated)
        }
    }

    private fun saveToFile(list: List<RecentDocument>) {
        try {
            val array = JSONArray()
            list.forEach { doc ->
                val obj = JSONObject().apply {
                    put("uriString", doc.uriString)
                    put("name", doc.name)
                    put("sizeBytes", doc.sizeBytes)
                    put("typeName", doc.typeName)
                    put("lastOpenedTimestamp", doc.lastOpenedTimestamp)
                    put("lastPageIndex", doc.lastPageIndex)
                    put("isPinned", doc.isPinned)
                    if (doc.cachedPath != null) {
                        put("cachedPath", doc.cachedPath)
                    }
                }
                array.put(obj)
            }

            val tempFile = File(context.filesDir, "recent_documents.json.tmp")
            FileOutputStream(tempFile).use { out ->
                out.write(array.toString(2).toByteArray(Charsets.UTF_8))
                out.flush()
            }
            tempFile.renameTo(recentsFile)
        } catch (_: Exception) {
            // Safe ignore
        }
    }
}

