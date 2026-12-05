package com.doclite.app.model

import android.net.Uri

data class DocumentMetadata(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val type: DocumentType,
    val pageCount: Int = 0,
    val sheetCount: Int = 0,
    val slideCount: Int = 0,
    val lastModified: Long = System.currentTimeMillis()
) {
    val formattedSize: String
        get() {
            if (sizeBytes <= 0) return "Unknown size"
            val kb = sizeBytes / 1024.0
            val mb = kb / 1024.0
            val gb = mb / 1024.0
            return when {
                gb >= 1.0 -> String.format("%.2f GB", gb)
                mb >= 1.0 -> String.format("%.2f MB", mb)
                kb >= 1.0 -> String.format("%.1f KB", kb)
                else -> "$sizeBytes B"
            }
        }
}

