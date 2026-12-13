package com.doclite.app.ui

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import com.doclite.app.ota.OtaDownloadState
import com.doclite.app.ota.OtaNotificationHelper
import com.doclite.app.ota.OtaReleaseInfo
import com.doclite.app.ota.OtaUpdateManager
import com.doclite.app.ota.WhatsNewInfo
import com.doclite.app.labs.ExperimentLabsManager
import com.doclite.app.ui.home.ExperimentLabsIntroDialog
import com.doclite.app.ui.home.HomeScreen
import com.doclite.app.ui.home.HomeViewModel
import com.doclite.app.ui.ota.OtaUpdateFullScreen
import com.doclite.app.ui.ota.WhatsNewDialog
import com.doclite.app.ui.theme.DocLiteTheme
import java.io.File

class MainActivity : ComponentActivity() {

    private val homeViewModel: HomeViewModel by viewModels()
    private var showOtaFullScreen by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Edge-to-edge system windows alignment
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        com.doclite.app.labs.ExperimentLabsManager.init(this)

        handleOtaIntent(intent)

        setContent {
            DocLiteTheme {
                val otaState by OtaUpdateManager.state.collectAsState()
                val whatsNewInfo by OtaUpdateManager.whatsNew.collectAsState()
                var openLabsTrigger by remember { mutableStateOf(0) }

                val notificationPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { _ -> }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    OtaUpdateManager.checkForUpdates(this@MainActivity, showNotification = true)
                }

                val openDocLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri != null) {
                        try {
                            contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        } catch (_: Throwable) {
                            // Non-persistable provider
                        }
                        openViewer(uri)
                    }
                }

                if (showOtaFullScreen) {
                    OtaUpdateFullScreen(
                        otaState = otaState,
                        onStartDownload = { OtaUpdateManager.startDownload(this@MainActivity) },
                        onInstall = {
                            val ready = otaState as? OtaDownloadState.ReadyToInstall
                            if (ready != null) {
                                OtaUpdateManager.installApk(this@MainActivity, ready.apkFile)
                            }
                        },
                        onBack = { showOtaFullScreen = false }
                    )
                } else {
                    HomeScreen(
                        viewModel = homeViewModel,
                        onOpenFile = {
                            openDocLauncher.launch(arrayOf("*/*"))
                        },
                        onDocumentClick = { uri ->
                            openViewer(uri)
                        },
                        otaState = otaState,
                        onOtaIconClick = {
                            when (otaState) {
                                is OtaDownloadState.UpdateAvailable, is OtaDownloadState.Error -> {
                                    OtaUpdateManager.startDownload(this@MainActivity)
                                    showOtaFullScreen = true
                                }
                                is OtaDownloadState.Downloading -> {
                                    showOtaFullScreen = true
                                }
                                is OtaDownloadState.ReadyToInstall -> {
                                    OtaUpdateManager.installApk(
                                        this@MainActivity,
                                        (otaState as OtaDownloadState.ReadyToInstall).apkFile
                                    )
                                }
                                OtaDownloadState.Idle -> {}
                            }
                        },
                        onShowWhatsNew = {
                            OtaUpdateManager.showCurrentWhatsNew(this@MainActivity)
                        },
                        openLabsTrigger = openLabsTrigger
                    )

                    if (whatsNewInfo != null) {
                        WhatsNewDialog(
                            info = whatsNewInfo!!,
                            onDismiss = { OtaUpdateManager.dismissWhatsNew() }
                        )
                    } else if (ExperimentLabsManager.showOneTimeLabsIntro) {
                        ExperimentLabsIntroDialog(
                            onDismiss = { ExperimentLabsManager.dismissOneTimeLabsIntro(this@MainActivity) },
                            onManageLabs = {
                                ExperimentLabsManager.dismissOneTimeLabsIntro(this@MainActivity)
                                openLabsTrigger++
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOtaIntent(intent)
    }

    private fun handleOtaIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(OtaNotificationHelper.EXTRA_OPEN_OTA_FULLSCREEN, false)) {
            showOtaFullScreen = true
        }

        // Optional simulation hook for local emulator verification
        when (intent.getStringExtra("extra_test_ota_sim")) {
            "available" -> {
                val sample = OtaReleaseInfo(
                    tagName = "v1.1.0",
                    versionName = "1.1.0",
                    releaseNotes = "Performance boost, DOCX to PDF export, and exact PPTX rendering.",
                    apkDownloadUrl = "https://github.com/${com.doclite.app.BuildConfig.GITHUB_OWNER}/${com.doclite.app.BuildConfig.GITHUB_REPO}/releases/download/v1.1.0/DocLite-v1.1.0.apk",
                    apkSizeBytes = 12_800_000L,
                    publishedAt = "2026-12-04T15:00:00Z"
                )
                OtaUpdateManager.triggerTestUpdate(this, sample, showNotification = true)
            }
            "downloading" -> {
                val sample = OtaReleaseInfo(
                    tagName = "v1.1.0",
                    versionName = "1.1.0",
                    releaseNotes = "Performance boost, DOCX to PDF export, and exact PPTX rendering.",
                    apkDownloadUrl = "https://github.com/${com.doclite.app.BuildConfig.GITHUB_OWNER}/${com.doclite.app.BuildConfig.GITHUB_REPO}/releases/download/v1.1.0/DocLite-v1.1.0.apk",
                    apkSizeBytes = 12_800_000L,
                    publishedAt = "2026-12-04T15:00:00Z"
                )
                OtaUpdateManager.updateTestProgress(sample, 5_632_000L, 12_800_000L)
                showOtaFullScreen = true
            }
            "whatsnew" -> {
                OtaUpdateManager.triggerTestWhatsNew(
                    WhatsNewInfo(
                        versionName = "1.1.0",
                        releaseNotes = """
                            ### New Features
                            - Experiment Labs (Beta): Opt-in preview hub for upcoming offline tools with a one-time welcome guide
                            - Dual Document Split-Screen: View and compare multiple documents side-by-side or stacked with resizable panes, including files from WhatsApp, Telegram, and Gmail
                            - Adaptive Reading Mode: Customize font size, font style, alignment, bold text, text color, and Light/Sepia/Dark themes for Word and Text files without editing the original file
                            - Smart Document Recovery: Detects true file formats via magic bytes, repairs damaged Office ZIP/XML archives, and recovers styles, colors, tables, images, charts, and formulas
                            - External App Document Caching: Locally caches files opened from external apps so they reopen reliably from Recents with 7-day auto-cleanup
                            - What's New & M3 Expressive OTA UI: Structured release highlights after every update and a redesigned OTA downloader

                            ### Bug Fixes
                            - Fixed "Cannot open text stream" error when reopening external-app documents from Recent Documents after temporary permissions expire
                            - Fixed opening severely corrupted DOCX files with damaged ZIP headers, truncated deflate streams, and unclosed paragraph tags
                            - Fixed empty parse fallback so damaged Word, Excel, and PowerPoint files automatically trigger Smart Document Recovery instead of rendering blank
                            - Organized the Home top navigation bar into clean Search, Theme, and More Options controls and improved dialog surface opacity
                        """.trimIndent(),
                        publishedAt = "2026-12-13T12:00:00Z"
                    )
                )
            }
            "labs_intro" -> {
                ExperimentLabsManager.triggerTestLabsIntro()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        homeViewModel.loadRecents()
    }

    private fun openViewer(rawUri: Uri) {
        val targetUri = if (rawUri.scheme == "file" && rawUri.path != null) {
            try {
                val file = File(rawUri.path!!)
                if (file.exists()) {
                    FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
                } else rawUri
            } catch (_: Throwable) {
                rawUri
            }
        } else {
            rawUri
        }

        if (targetUri.scheme == "content") {
            try {
                contentResolver.takePersistableUriPermission(
                    targetUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Throwable) {
                // Non-persistable provider
            }
        }

        val mimeType = try { contentResolver.getType(targetUri) } catch (_: Throwable) { null }
        val intent = Intent(this, DocumentViewerActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            if (mimeType != null) {
                setDataAndType(targetUri, mimeType)
            } else {
                data = targetUri
            }
            if (targetUri.scheme == "content") {
                clipData = ClipData.newRawUri("document", targetUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        try {
            startActivity(intent)
        } catch (e: Throwable) {
            Toast.makeText(this, "Unable to open document: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
