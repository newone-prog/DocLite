package com.doclite.app.model

import androidx.compose.ui.graphics.Color
import com.doclite.app.R

enum class DocumentType(
    val displayName: String,
    val primaryExtension: String,
    val iconRes: Int,
    val badgeColor: Color
) {
    PDF("PDF Document", ".pdf", R.drawable.ic_doc_pdf, Color(0xFFDC2626)),
    WORD("Word Document", ".docx", R.drawable.ic_doc_word, Color(0xFF2563EB)),
    EXCEL("Excel Spreadsheet", ".xlsx", R.drawable.ic_doc_excel, Color(0xFF16A34A)),
    POWERPOINT("PowerPoint Presentation", ".pptx", R.drawable.ic_doc_ppt, Color(0xFFEA580C)),
    TEXT("Text Document", ".txt", R.drawable.ic_doc_generic, Color(0xFF475569)),
    UNKNOWN("Document", "", R.drawable.ic_doc_generic, Color(0xFF64748B));

    companion object {
        fun fromExtensionOrMime(filename: String?, mimeType: String?): DocumentType {
            val lowerName = filename?.lowercase().orEmpty()
            val lowerMime = mimeType?.lowercase().orEmpty()

            return when {
                lowerName.endsWith(".pdf") || lowerMime.contains("pdf") -> PDF
                lowerName.endsWith(".docx") || lowerName.endsWith(".doc") ||
                        lowerMime.contains("word") || lowerMime.contains("msword") ||
                        lowerMime.contains("wordprocessingml") -> WORD
                lowerName.endsWith(".xlsx") || lowerName.endsWith(".xls") || lowerName.endsWith(".csv") ||
                        lowerMime.contains("spreadsheet") || lowerMime.contains("excel") ||
                        lowerMime.contains("csv") -> EXCEL
                lowerName.endsWith(".pptx") || lowerName.endsWith(".ppt") ||
                        lowerMime.contains("presentation") || lowerMime.contains("powerpoint") -> POWERPOINT
                lowerName.endsWith(".txt") || lowerMime.contains("text/plain") -> TEXT
                else -> UNKNOWN
            }
        }
    }
}

