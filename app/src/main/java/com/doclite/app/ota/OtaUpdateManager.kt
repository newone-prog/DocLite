package com.doclite.app.ota

import android.app.NotificationManager
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.FileProvider
import com.doclite.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

object OtaUpdateManager {

    private const val JOB_ID_OTA_CHECK = 4202
    private const val CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L // 6 hours
    private const val PREFS_OTA = "doclite_ota_prefs"
    private const val KEY_LAST_VERSION_CODE = "last_installed_version_code"
    private const val KEY_PENDING_WHATS_NEW_VER = "pending_whats_new_version"
    private const val KEY_PENDING_WHATS_NEW_NOTES = "pending_whats_new_notes"
    private const val KEY_PENDING_WHATS_NEW_DATE = "pending_whats_new_date"
    private const val KEY_INSTALLED_WHATS_NEW_VER = "installed_whats_new_version"
    private const val KEY_INSTALLED_WHATS_NEW_NOTES = "installed_whats_new_notes"
    private const val KEY_INSTALLED_WHATS_NEW_DATE = "installed_whats_new_date"
    private const val KEY_SHOWN_WHATS_NEW_VER = "shown_whats_new_ver"
    private const val OTA_APK_FILENAME = "DocLite-update.apk"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var downloadJob: Job? = null

    private val _state = MutableStateFlow<OtaDownloadState>(OtaDownloadState.Idle)
    val state: StateFlow<OtaDownloadState> = _state.asStateFlow()

    private val _whatsNew = MutableStateFlow<WhatsNewInfo?>(null)
    val whatsNew: StateFlow<WhatsNewInfo?> = _whatsNew.asStateFlow()

    private var lastNotifiedTag: String? = null

    /**
     * Runs on every app startup:
     * 1. If the app was just updated via OTA (VERSION_CODE changed), wipes all old OTA APKs,
     *    temp files, and caches, dismisses the update notification, and surfaces What's New.
     * 2. On normal launches, cleans up leftover document viewer temp files (pptx_media_, docx_media_, pdf tmp).
     */
    fun onAppLaunched(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_OTA, Context.MODE_PRIVATE)
        val lastCode = prefs.getInt(KEY_LAST_VERSION_CODE, -1)
        val lastVer = prefs.getString(KEY_INSTALLED_WHATS_NEW_VER, null)?.removePrefix("v")
        val shownVer = prefs.getString(KEY_SHOWN_WHATS_NEW_VER, null)?.removePrefix("v")
        val currentCode = AppVersionHelper.getVersionCode(context)
        val currentVer = AppVersionHelper.getVersionName(context)

        val shouldShowUpdateWhatsNew = shownVer != currentVer

        if (lastCode != currentCode || (lastVer != null && lastVer != currentVer) || shouldShowUpdateWhatsNew) {
            cleanupAllCachesAndTemps(context, clearAllCache = true)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(OtaNotificationHelper.NOTIFICATION_ID_UPDATE)

            val pendingVer = prefs.getString(KEY_PENDING_WHATS_NEW_VER, null)?.removePrefix("v")
            val pendingNotes = prefs.getString(KEY_PENDING_WHATS_NEW_NOTES, null)
            val pendingDate = prefs.getString(KEY_PENDING_WHATS_NEW_DATE, "") ?: ""

            val notesToShow = if (pendingVer == currentVer && !pendingNotes.isNullOrBlank()) {
                pendingNotes
            } else {
                builtInReleaseNotes(currentVer)
            }

            prefs.edit()
                .putInt(KEY_LAST_VERSION_CODE, currentCode)
                .putString(KEY_INSTALLED_WHATS_NEW_VER, currentVer)
                .putString(KEY_INSTALLED_WHATS_NEW_NOTES, notesToShow)
                .putString(KEY_INSTALLED_WHATS_NEW_DATE, pendingDate)
                .apply {
                    if (shouldShowUpdateWhatsNew) {
                        putString(KEY_SHOWN_WHATS_NEW_VER, currentVer)
                    }
                }
                .remove(KEY_PENDING_WHATS_NEW_VER)
                .remove(KEY_PENDING_WHATS_NEW_NOTES)
                .remove(KEY_PENDING_WHATS_NEW_DATE)
                .apply()

            _state.value = OtaDownloadState.Idle
            if (shouldShowUpdateWhatsNew && notesToShow.isNotBlank()) {
                _whatsNew.value = WhatsNewInfo(
                    versionName = currentVer,
                    releaseNotes = notesToShow,
                    publishedAt = pendingDate
                )
            }
        } else {
            cleanupAllCachesAndTemps(context, clearAllCache = false)
        }
    }

    fun dismissWhatsNew() {
        _whatsNew.value = null
    }

    fun showCurrentWhatsNew(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_OTA, Context.MODE_PRIVATE)
        val currentVer = AppVersionHelper.getVersionName(context)
        val savedVer = prefs.getString(KEY_INSTALLED_WHATS_NEW_VER, null)
        val savedNotes = prefs.getString(KEY_INSTALLED_WHATS_NEW_NOTES, null)
        val savedDate = prefs.getString(KEY_INSTALLED_WHATS_NEW_DATE, "") ?: ""
        val notes = if (savedVer == currentVer && !savedNotes.isNullOrBlank()) {
            savedNotes
        } else {
            builtInReleaseNotes(currentVer)
        }
        _whatsNew.value = WhatsNewInfo(
            versionName = currentVer,
            releaseNotes = notes,
            publishedAt = savedDate
        )
    }

    private fun savePendingReleaseNotes(context: Context, release: OtaReleaseInfo) {
        context.getSharedPreferences(PREFS_OTA, Context.MODE_PRIVATE).edit()
            .putString(KEY_PENDING_WHATS_NEW_VER, release.versionName)
            .putString(KEY_PENDING_WHATS_NEW_NOTES, release.releaseNotes)
            .putString(KEY_PENDING_WHATS_NEW_DATE, release.publishedAt)
            .apply()
    }

    private fun builtInReleaseNotes(versionName: String): String = """
        ### New Features
        - Complete PDF & Docx Toolkit (Beta): Smart PDF Organiser (rearrange, rotate, duplicate, delete, insert, undo/redo), Fill & Sign, Compress (50 KB–1 MB), Merge, Split, Extract Pages, PDF to Image, Watermark PDF, Extract Text & Extract Images
        - Home Screen Image to PDF (Beta): New quick card right under Open any document to combine photos into a PDF without opening a file first
        - Excel Quick Intelligence (Beta): Sheet Analytics with Sum, Average, Median, Min/Max, % Change, StdDev, Duplicates, Freeze Panes, Sort, Numerical Filter, Formula Inspector & CSV Export
        - Unified Floating Soft-Glass Nav: Translucent, contrast-adjusted floating top bar across PDF, Excel, PPT, DOCX & TXT viewers with zero top gap
        - Reader Mode for DOCX & TXT: Bottom-right 3-dot soft glass menu with Reader Mode, Tools, Convert to PDF & Dual Document

        ### Bug Fixes
        - Fixed SAF 0 KB Exports: Reliable temp-file + write-truncate streaming across Smart PDF Organiser, Convert to PDF, Compress, Watermark & Fill & Sign
        - Improved PDF Extract Text: Added /ToUnicode CMap & BT/ET cursor tracking with selectable Copy All & Save .txt preview
        - Updated PhonePe Appstore link in About & refreshed DocLite app icon
    """.trimIndent()

    /**
     * Purges temp files and caches without touching user data (recent_documents.json / theme prefs).
     */
    fun cleanupAllCachesAndTemps(context: Context, clearAllCache: Boolean) {
        try {
            val cacheDir = context.cacheDir
            if (cacheDir.exists()) {
                cacheDir.listFiles()?.forEach { file ->
                    if (clearAllCache) {
                        file.deleteRecursively()
                    } else if (
                        file.name.startsWith("pptx_media_") ||
                        file.name.startsWith("docx_media_") ||
                        file.name.startsWith("doclite_pdf_")
                    ) {
                        file.deleteRecursively()
                    }
                }
            }
            if (clearAllCache) {
                context.externalCacheDir?.let { ext ->
                    if (ext.exists()) {
                        ext.listFiles()?.forEach { it.deleteRecursively() }
                    }
                }
            }
        } catch (_: Throwable) {
            // Best-effort cleanup
        }
    }

    fun schedulePeriodicCheck(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        val existing = scheduler.getPendingJob(JOB_ID_OTA_CHECK)
        if (existing != null) return

        val component = ComponentName(context, OtaCheckJobService::class.java)
        val jobInfo = JobInfo.Builder(JOB_ID_OTA_CHECK, component)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(CHECK_INTERVAL_MS)
            .setPersisted(true)
            .build()
        scheduler.schedule(jobInfo)
    }

    fun isOnline(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun checkForUpdates(context: Context, showNotification: Boolean = true): OtaReleaseInfo? {
        val current = _state.value
        if (current is OtaDownloadState.Downloading) {
            return current.release
        }
        val currentVer = AppVersionHelper.getVersionName(context)
        if (current is OtaDownloadState.ReadyToInstall &&
            GitHubOtaClient.isNewerVersion(current.release.versionName, currentVer)
        ) {
            return current.release
        }

        if (!isOnline(context)) {
            return null
        }

        val release = withContext(Dispatchers.IO) {
            GitHubOtaClient.fetchLatestRelease(
                owner = BuildConfig.GITHUB_OWNER,
                repo = BuildConfig.GITHUB_REPO,
                currentVersionName = currentVer
            )
        }

        if (release != null) {
            savePendingReleaseNotes(context, release)
            _state.value = OtaDownloadState.UpdateAvailable(release)
            if (showNotification && lastNotifiedTag != release.tagName) {
                lastNotifiedTag = release.tagName
                OtaNotificationHelper.showUpdateAvailableNotification(context, release)
            }
        } else {
            _state.value = OtaDownloadState.Idle
        }
        return release
    }

    fun startDownload(context: Context) {
        val release = when (val current = _state.value) {
            is OtaDownloadState.UpdateAvailable -> current.release
            is OtaDownloadState.Error -> current.release
            is OtaDownloadState.ReadyToInstall -> {
                if (current.apkFile.exists()) {
                    installApk(context, current.apkFile)
                    return
                }
                current.release
            }
            is OtaDownloadState.Downloading -> return
            OtaDownloadState.Idle -> null
        } ?: return

        val appContext = context.applicationContext
        if (!isOnline(appContext)) {
            _state.value = OtaDownloadState.Error(
                release,
                "No internet connection. All document features still work offline."
            )
            return
        }

        downloadJob?.cancel()
        downloadJob = scope.launch {
            _state.value = OtaDownloadState.Downloading(
                release = release,
                downloadedBytes = 0L,
                totalBytes = release.apkSizeBytes,
                progressPercent = 0
            )

            try {
                val destFile = withContext(Dispatchers.IO) {
                    // Purge all old temps, media caches, and previous OTA APKs before downloading
                    cleanupAllCachesAndTemps(appContext, clearAllCache = true)
                    val otaDir = File(appContext.cacheDir, "ota").apply { mkdirs() }
                    val target = File(otaDir, OTA_APK_FILENAME)
                    GitHubOtaClient.downloadApk(
                        downloadUrl = release.apkDownloadUrl,
                        destFile = target,
                        expectedSizeBytes = release.apkSizeBytes
                    ) { downloaded, total, pct ->
                        _state.value = OtaDownloadState.Downloading(
                            release = release,
                            downloadedBytes = downloaded,
                            totalBytes = total,
                            progressPercent = pct
                        )
                    }
                    target
                }

                _state.value = OtaDownloadState.ReadyToInstall(release, destFile)
                installApk(appContext, destFile)
            } catch (e: Throwable) {
                _state.value = OtaDownloadState.Error(release, e.message ?: "Download failed")
            }
        }
    }

    fun installApk(context: Context, apkFile: File) {
        if (!apkFile.exists()) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.cancel(OtaNotificationHelper.NOTIFICATION_ID_UPDATE)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Throwable) {
            // Best effort if package installer unavailable
        }
    }

    /**
     * Used for testing/previewing the OTA notification & full-screen download UI flow.
     */
    fun triggerTestUpdate(context: Context, release: OtaReleaseInfo, showNotification: Boolean = true) {
        savePendingReleaseNotes(context, release)
        _state.value = OtaDownloadState.UpdateAvailable(release)
        if (showNotification) {
            OtaNotificationHelper.showUpdateAvailableNotification(context, release)
        }
    }

    fun triggerTestWhatsNew(info: WhatsNewInfo) {
        _whatsNew.value = info
    }

    fun updateTestProgress(release: OtaReleaseInfo, downloaded: Long, total: Long) {
        val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
        _state.value = OtaDownloadState.Downloading(release, downloaded, total, pct)
    }
}

