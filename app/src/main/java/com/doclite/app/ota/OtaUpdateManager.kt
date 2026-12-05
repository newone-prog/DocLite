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
    private const val OTA_APK_FILENAME = "DocLite-update.apk"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var downloadJob: Job? = null

    private val _state = MutableStateFlow<OtaDownloadState>(OtaDownloadState.Idle)
    val state: StateFlow<OtaDownloadState> = _state.asStateFlow()

    private var lastNotifiedTag: String? = null

    /**
     * Runs on every app startup:
     * 1. If the app was just updated via OTA (VERSION_CODE changed), wipes all old OTA APKs,
     *    temp files, and caches, and dismisses the update notification.
     * 2. On normal launches, cleans up leftover document viewer temp files (pptx_media_, docx_media_, pdf tmp).
     */
    fun onAppLaunched(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_OTA, Context.MODE_PRIVATE)
        val lastCode = prefs.getInt(KEY_LAST_VERSION_CODE, -1)
        val currentCode = BuildConfig.VERSION_CODE

        if (lastCode != currentCode) {
            cleanupAllCachesAndTemps(context, clearAllCache = true)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(OtaNotificationHelper.NOTIFICATION_ID_UPDATE)
            prefs.edit().putInt(KEY_LAST_VERSION_CODE, currentCode).apply()
            _state.value = OtaDownloadState.Idle
        } else {
            cleanupAllCachesAndTemps(context, clearAllCache = false)
        }
    }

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
        if (current is OtaDownloadState.Downloading || current is OtaDownloadState.ReadyToInstall) {
            return (current as? OtaDownloadState.Downloading)?.release
                ?: (current as? OtaDownloadState.ReadyToInstall)?.release
        }

        if (!isOnline(context)) {
            return null
        }

        val release = withContext(Dispatchers.IO) {
            GitHubOtaClient.fetchLatestRelease(
                owner = BuildConfig.GITHUB_OWNER,
                repo = BuildConfig.GITHUB_REPO,
                currentVersionName = BuildConfig.VERSION_NAME
            )
        }

        if (release != null) {
            _state.value = OtaDownloadState.UpdateAvailable(release)
            if (showNotification && lastNotifiedTag != release.tagName) {
                lastNotifiedTag = release.tagName
                OtaNotificationHelper.showUpdateAvailableNotification(context, release)
            }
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
        _state.value = OtaDownloadState.UpdateAvailable(release)
        if (showNotification) {
            OtaNotificationHelper.showUpdateAvailableNotification(context, release)
        }
    }

    fun updateTestProgress(release: OtaReleaseInfo, downloaded: Long, total: Long) {
        val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
        _state.value = OtaDownloadState.Downloading(release, downloaded, total, pct)
    }
}

