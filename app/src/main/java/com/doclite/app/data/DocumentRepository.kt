package com.doclite.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.doclite.app.model.DocumentMetadata
import com.doclite.app.model.DocumentType
import java.io.File
import java.io.InputStream

class DocumentRepository(private val context: Context) {

    fun getMetadata(uri: Uri): DocumentMetadata {
        var name = "Document"
        var size = 0L
        val mimeType = try {
            context.contentResolver.getType(uri)
        } catch (_: Throwable) {
            null
        }

        // Try querying content resolver
        if (uri.scheme == "content") {
            try {
                // Try taking persistable permission for recents
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Throwable) {
                    // Not all content providers support persistable flags
                }

                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIndex != -1 && !cursor.isNull(nameIndex)) {
                            name = cursor.getString(nameIndex)
                        }
                        if (sizeIndex != -1 && !cursor.isNull(sizeIndex)) {
                            size = cursor.getLong(sizeIndex)
                        }
                    }
                }
            } catch (_: Exception) {
                // Fallback to last path segment
            }
        } else if (uri.scheme == "file" || uri.scheme == null) {
            uri.path?.let { path ->
                val decodedPath = Uri.decode(path)
                val file = File(decodedPath)
                if (file.exists()) {
                    name = file.name
                    size = file.length()
                }
            }
        }

        if (name == "Document" && uri.scheme == "content") {
            val savedRecent = RecentsStorage(context).getRecents().firstOrNull { it.uriString == uri.toString() }
            if (savedRecent != null) {
                name = savedRecent.name
                if (size <= 0L) size = savedRecent.sizeBytes
            }
        }

        if (name == "Document" && uri.lastPathSegment != null) {
            name = uri.lastPathSegment ?: "Document"
        }

        val type = DocumentType.fromExtensionOrMime(name, mimeType)

        return DocumentMetadata(
            uri = uri,
            name = name,
            sizeBytes = size,
            type = type
        )
    }

    fun openInputStream(uri: Uri): InputStream? {
        // 1. Try standard contentResolver
        try {
            val stream = context.contentResolver.openInputStream(uri)
            if (stream != null) return stream
        } catch (_: Throwable) {
            // Fall through to cached recent or direct file fallback
        }

        // 2. Fallback to app-private cached recent copy (for expired WhatsApp / external content:// URIs)
        try {
            val cached = RecentsStorage(context).findCachedFile(uri.toString())
            if (cached != null) return cached.inputStream()
        } catch (_: Throwable) {
            // Fall through to direct file fallback
        }

        // 3. Fallback to direct file read with decoded path
        return try {
            val rawPath = uri.path ?: uri.toString().removePrefix("file://")
            val decodedPath = Uri.decode(rawPath)
            val file = File(decodedPath)
            if (file.exists() && file.canRead()) {
                file.inputStream()
            } else {
                // Also check /storage/emulated/0 if path starts with /sdcard
                if (decodedPath.startsWith("/sdcard/")) {
                    val altFile = File(decodedPath.replace("/sdcard/", "/storage/emulated/0/"))
                    if (altFile.exists() && altFile.canRead()) altFile.inputStream() else null
                } else {
                    null
                }
            }
        } catch (_: Throwable) {
            null
        }
    }
}

