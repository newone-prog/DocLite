package com.doclite.app.model

data class RecentDocument(
    val uriString: String,
    val name: String,
    val sizeBytes: Long,
    val typeName: String,
    val lastOpenedTimestamp: Long,
    val lastPageIndex: Int = 0,
    val isPinned: Boolean = false,
    val cachedPath: String? = null
) {
    val documentType: DocumentType
        get() = try {
            DocumentType.valueOf(typeName)
        } catch (_: Exception) {
            DocumentType.UNKNOWN
        }

    val formattedSize: String
        get() {
            if (sizeBytes <= 0) return "Unknown"
            val kb = sizeBytes / 1024.0
            val mb = kb / 1024.0
            return when {
                mb >= 1.0 -> String.format("%.1f MB", mb)
                kb >= 1.0 -> String.format("%.0f KB", kb)
                else -> "$sizeBytes B"
            }
        }
}

