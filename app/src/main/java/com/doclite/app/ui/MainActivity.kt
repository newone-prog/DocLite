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
import com.doclite.app.remote.RemoteConfigManager
import com.doclite.app.ui.home.ExperimentLabsIntroDialog
import com.doclite.app.ui.home.HomeScreen
import com.doclite.app.ui.home.HomeViewModel
import com.doclite.app.ui.ota.OtaUpdateFullScreen
import com.doclite.app.model.DocumentType
import com.doclite.app.ui.ota.ToolRedirectTarget
import com.doclite.app.ui.ota.WhatsNewDialog
import com.doclite.app.ui.remote.RemotePopupDialog
import com.doclite.app.ui.remote.RemoteReviewDialog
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
        RemoteConfigManager.init(this)

        handleOtaIntent(intent)

        setContent {
            DocLiteTheme {
                val otaState by OtaUpdateManager.state.collectAsState()
                val whatsNewInfo by OtaUpdateManager.whatsNew.collectAsState()
                val remotePopup by RemoteConfigManager.activePopup.collectAsState()
                val remoteReview by RemoteConfigManager.activeReviewPrompt.collectAsState()
                var openLabsTrigger by remember { mutableStateOf(0) }
                var imageToPdfTrigger by remember { mutableStateOf(0) }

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
                    RemoteConfigManager.fetchAndApply(this@MainActivity)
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
                        openLabsTrigger = openLabsTrigger,
                        imageToPdfTrigger = imageToPdfTrigger
                    )

                    if (whatsNewInfo != null) {
                        WhatsNewDialog(
                            info = whatsNewInfo!!,
                            onDismiss = { OtaUpdateManager.dismissWhatsNew() },
                            onTryTool = { target ->
                                when (target) {
                                    ToolRedirectTarget.IMAGE_TO_PDF -> imageToPdfTrigger++
                                    ToolRedirectTarget.PDF_TOOL -> {
                                        val match = homeViewModel.filteredRecents.value.firstOrNull { it.typeName == DocumentType.PDF.name }
                                        if (match != null) openViewer(Uri.parse(match.uriString)) else openDocLauncher.launch(arrayOf("application/pdf"))
                                    }
                                    ToolRedirectTarget.DOCX_TOOL -> {
                                        val match = homeViewModel.filteredRecents.value.firstOrNull { it.typeName == DocumentType.WORD.name || it.typeName == DocumentType.TEXT.name }
                                        if (match != null) openViewer(Uri.parse(match.uriString)) else openDocLauncher.launch(arrayOf("*/*"))
                                    }
                                    ToolRedirectTarget.EXCEL_TOOL -> {
                                        val match = homeViewModel.filteredRecents.value.firstOrNull { it.typeName == DocumentType.EXCEL.name }
                                        if (match != null) openViewer(Uri.parse(match.uriString)) else openDocLauncher.launch(arrayOf("*/*"))
                                    }
                                }
                            }
                        )
                    } else if (ExperimentLabsManager.showOneTimeLabsIntro) {
                        ExperimentLabsIntroDialog(
                            onDismiss = { ExperimentLabsManager.dismissOneTimeLabsIntro(this@MainActivity) },
                            onManageLabs = {
                                ExperimentLabsManager.dismissOneTimeLabsIntro(this@MainActivity)
                                openLabsTrigger++
                            }
                        )
                    } else if (remotePopup != null) {
                        RemotePopupDialog(
                            popup = remotePopup!!,
                            onDismiss = { RemoteConfigManager.dismissPopup(this@MainActivity, remotePopup!!.id) }
                        )
                    } else if (remoteReview != null) {
                        RemoteReviewDialog(
                            review = remoteReview!!,
                            onDismiss = { RemoteConfigManager.dismissReviewPrompt(this@MainActivity, remoteReview!!.id) }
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
                        versionName = "1.1.7",
                        releaseNotes = """
                            ### New Features
                            - Material 3 Expressive Home Makeover: Redesigned Home screen with scalloped app badge, blueprint-grid Open Document hero card, 2x2 format tiles, and color-coded pill filter chips
                            - Dark Mode Purple-Black Gradient & Grain: Deep black and dark purple Gaussian-blurred gradient with subtle film-grain noise on the Dark Mode Home screen
                            - Soft Liquid Glass Recents & Menus: Redesigned Recent Documents cards with scalloped format badges and Liquid Glass action pills, plus M3 Expressive 3-dots menus
                            - M3 Expressive Document Nav Bar & Adaptive Reader: Redesigned document top bar with tonal Back pill and upgraded Adaptive Reader controls
                            - Unified M3 Expressive OTA Screen: Seamless full-screen OTA downloader with rotating scalloped centerpiece, wavy download progress bar, and trust chips

                            ### Bug Fixes
                            - Fixed External Recent Permissions: Resolved "does not have the permission to content://" error when reopening WhatsApp, Telegram, or Gmail files from Recent Documents
                            - Fixed Dark Mode Text Contrast: Fixed feature title contrast in Experiment Labs toggle cards and Recent Documents header over the dark gradient
                            - Synced In-App Theme Detection: Updated M3 Expressive hero banners to follow the in-app Light/Dark Theme Toggle
                        """.trimIndent(),
                        publishedAt = "2026-12-13T18:50:00Z"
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

    private fun canReadContentUri(uri: Uri): Boolean {
        return try {
            contentResolver.openInputStream(uri)?.use { true } ?: false
        } catch (_: Throwable) {
            false
        }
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

        val hasLiveContentGrant = if (targetUri.scheme == "content") {
            try {
                contentResolver.takePersistableUriPermission(
                    targetUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Throwable) {
                // Non-persistable provider
            }
            canReadContentUri(targetUri)
        } else {
            false
        }

        if (targetUri.scheme == "content" && !hasLiveContentGrant) {
            val cached = com.doclite.app.data.RecentsStorage(this).findCachedFile(rawUri.toString())
            if (cached == null) {
                Toast.makeText(
                    this,
                    "Access to this external file expired. Please open it again from the original app.",
                    Toast.LENGTH_LONG
                ).show()
                return
            }
        }

        val mimeType = if (hasLiveContentGrant || targetUri.scheme != "content") {
            try { contentResolver.getType(targetUri) } catch (_: Throwable) { null }
        } else {
            null
        }
        val intent = Intent(this, DocumentViewerActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            if (mimeType != null) {
                setDataAndType(targetUri, mimeType)
            } else {
                data = targetUri
            }
            if (targetUri.scheme == "content" && hasLiveContentGrant) {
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
