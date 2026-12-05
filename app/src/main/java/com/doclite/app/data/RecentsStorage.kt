package com.doclite.app.data

import android.content.Context
import com.doclite.app.model.RecentDocument
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class RecentsStorage(private val context: Context) {
    private val recentsFile: File
        get() = File(context.filesDir, "recent_documents.json")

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
                        isPinned = obj.optBoolean("isPinned", false)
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
            current[index] = doc.copy(isPinned = existing.isPinned)
        } else {
            current.add(0, doc)
        }

        // Limit to 50 recent documents to keep storage & RAM minimal
        val trimmed = if (current.size > 50) current.take(50) else current
        saveToFile(trimmed)
    }

    @Synchronized
    fun removeRecent(uriString: String) {
        val current = getRecents().filterNot { it.uriString == uriString }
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

