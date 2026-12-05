package com.doclite.app.ota

import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object GitHubOtaClient {

    fun fetchLatestRelease(
        owner: String,
        repo: String,
        currentVersionName: String
    ): OtaReleaseInfo? {
        if (owner.isBlank() || repo.isBlank()) return null

        val endpoint = "https://api.github.com/repos/$owner/$repo/releases/latest"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "DocLite-Android/$currentVersionName")
        }

        return try {
            val code = conn.responseCode
            if (code !in 200..299) return null

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                return null
            }

            val tagName = json.optString("tag_name", "").trim()
            val remoteVersion = tagName.removePrefix("v").removePrefix("V").trim()
            if (remoteVersion.isEmpty() || !isNewerVersion(remoteVersion, currentVersionName)) {
                return null
            }

            val assets = json.optJSONArray("assets") ?: return null
            var apkUrl: String? = null
            var apkSize = 0L

            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url", "")
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }

            if (apkUrl.isNullOrBlank()) return null

            OtaReleaseInfo(
                tagName = tagName,
                versionName = remoteVersion,
                releaseNotes = json.optString("body", "New update available."),
                apkDownloadUrl = apkUrl,
                apkSizeBytes = apkSize,
                publishedAt = json.optString("published_at", "")
            )
        } catch (_: Throwable) {
            null
        } finally {
            conn.disconnect()
        }
    }

    fun downloadApk(
        downloadUrl: String,
        destFile: File,
        expectedSizeBytes: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long, percent: Int) -> Unit
    ) {
        destFile.parentFile?.mkdirs()
        if (destFile.exists()) destFile.delete()

        val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "DocLite-Android-OTA")
        }

        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Download failed (HTTP $code)")
            }

            val contentLen = conn.contentLengthLong
            val totalBytes = if (contentLen > 0L) contentLen else expectedSizeBytes

            conn.inputStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(8192)
                    var downloaded = 0L
                    var lastReportTime = 0L

                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read

                        val now = System.currentTimeMillis()
                        if (now - lastReportTime >= 80L || (totalBytes > 0L && downloaded >= totalBytes)) {
                            val pct = if (totalBytes > 0L) {
                                ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else 0
                            onProgress(downloaded, totalBytes, pct)
                            lastReportTime = now
                        }
                    }
                    output.flush()
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    internal fun isNewerVersion(remote: String, local: String): Boolean {
        val rParts = remote.split(".", "-", "+").mapNotNull { it.filter { ch -> ch.isDigit() }.toIntOrNull() }
        val lParts = local.split(".", "-", "+").mapNotNull { it.filter { ch -> ch.isDigit() }.toIntOrNull() }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }
}

