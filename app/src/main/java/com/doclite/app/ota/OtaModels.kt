package com.doclite.app.ota

import java.io.File

data class OtaReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val publishedAt: String
)

sealed interface OtaDownloadState {
    data object Idle : OtaDownloadState

    data class UpdateAvailable(
        val release: OtaReleaseInfo
    ) : OtaDownloadState

    data class Downloading(
        val release: OtaReleaseInfo,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val progressPercent: Int
    ) : OtaDownloadState

    data class ReadyToInstall(
        val release: OtaReleaseInfo,
        val apkFile: File
    ) : OtaDownloadState

    data class Error(
        val release: OtaReleaseInfo?,
        val message: String
    ) : OtaDownloadState
}

data class WhatsNewInfo(
    val versionName: String,
    val releaseNotes: String,
    val publishedAt: String = ""
)

data class ParsedReleaseNotes(
    val features: List<String>,
    val fixes: List<String>,
    val other: List<String>
) {
    val isEmpty: Boolean get() = features.isEmpty() && fixes.isEmpty() && other.isEmpty()
}

object ReleaseNotesParser {
    private enum class Section { OTHER, FEATURES, FIXES }

    fun parse(rawNotes: String): ParsedReleaseNotes {
        if (rawNotes.isBlank()) return ParsedReleaseNotes(emptyList(), emptyList(), emptyList())

        val features = mutableListOf<String>()
        val fixes = mutableListOf<String>()
        val other = mutableListOf<String>()
        var currentSection = Section.OTHER

        rawNotes.lines().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach

            // Detect markdown section headings
            if (trimmed.startsWith("#") || trimmed.endsWith(":")) {
                val heading = trimmed.trimStart('#', ' ').trimEnd(':').lowercase()
                currentSection = when {
                    heading.contains("feature") || heading.contains("new") || heading.contains("added") || heading.contains("highlight") ->
                        Section.FEATURES
                    heading.contains("fix") || heading.contains("bug") || heading.contains("patch") || heading.contains("improv") || heading.contains("security") ->
                        Section.FIXES
                    else -> Section.OTHER
                }
                return@forEach
            }

            // Strip list markers & common markdown emphasis
            val cleaned = trimmed
                .removePrefix("- ")
                .removePrefix("* ")
                .removePrefix("• ")
                .replace("**", "")
                .replace("`", "")
                .trim()
            if (cleaned.isEmpty()) return@forEach

            val lower = cleaned.lowercase()
            when {
                currentSection == Section.FEATURES -> features.add(cleaned)
                currentSection == Section.FIXES -> fixes.add(cleaned)
                lower.startsWith("feat") || lower.startsWith("add") || lower.startsWith("new") || lower.startsWith("introduc") ->
                    features.add(cleaned)
                lower.startsWith("fix") || lower.startsWith("resolv") || lower.startsWith("repair") || lower.startsWith("improv") || lower.startsWith("crash") ->
                    fixes.add(cleaned)
                else -> other.add(cleaned)
            }
        }

        return ParsedReleaseNotes(
            features = features.distinct(),
            fixes = fixes.distinct(),
            other = other.distinct()
        )
    }
}

