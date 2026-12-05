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

