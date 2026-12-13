package com.doclite.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateListOf
import androidx.core.view.WindowCompat
import com.doclite.app.labs.ExperimentLabsManager
import com.doclite.app.ui.theme.DocLiteTheme
import com.doclite.app.ui.viewer.DualDocumentWorkspace
import com.doclite.app.ui.viewer.ViewerViewModel

class DocumentViewerActivity : ComponentActivity() {

    private val viewerViewModel: ViewerViewModel by viewModels()
    private val openUris = mutableStateListOf<Uri>()

    private val addDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Throwable) {
                // Best effort
            }
            addDocumentPane(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ExperimentLabsManager.init(this)

        // Extend edge-to-edge into camera cutout / punch hole area
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val uris = extractUrisFromIntent(intent)

        if (uris.isEmpty()) {
            Toast.makeText(this, "No valid document provided", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        if (ExperimentLabsManager.dualDocumentModeEnabled) {
            uris.take(3).forEach { openUris.add(it) }
        } else {
            openUris.add(uris.first())
        }

        setContent {
            DocLiteTheme {
                DualDocumentWorkspace(
                    uris = openUris,
                    primaryViewModel = viewerViewModel,
                    onAddDocument = {
                        addDocumentLauncher.launch(arrayOf("*/*"))
                    },
                    onClosePane = { index ->
                        if (index in openUris.indices) {
                            if (openUris.size <= 1) {
                                finish()
                            } else {
                                openUris.removeAt(index)
                                if (index == 0 && openUris.isNotEmpty()) {
                                    viewerViewModel.loadDocument(openUris.first())
                                }
                            }
                        }
                    },
                    onBack = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val uris = extractUrisFromIntent(intent)
        if (uris.isNotEmpty()) {
            if (ExperimentLabsManager.dualDocumentModeEnabled && openUris.isNotEmpty()) {
                uris.forEach { addDocumentPane(it) }
            } else {
                val uri = uris.first()
                if (openUris.isNotEmpty() && uri == openUris.first()) {
                    viewerViewModel.loadDocument(uri)
                } else {
                    openUris.clear()
                    openUris.add(uri)
                }
            }
        }
    }

    private fun addDocumentPane(uri: Uri) {
        if (openUris.contains(uri)) {
            Toast.makeText(this, "Document is already open", Toast.LENGTH_SHORT).show()
            return
        }
        if (openUris.size >= 3) {
            Toast.makeText(this, "Dual Document Mode supports up to 3 tiles", Toast.LENGTH_SHORT).show()
            return
        }
        openUris.add(uri)
        if (openUris.size > 1) {
            Toast.makeText(this, "Opened in Dual Document Mode", Toast.LENGTH_SHORT).show()
        }
    }

    private fun extractUrisFromIntent(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val result = mutableListOf<Uri>()

        intent.data?.let { result.add(it) }

        val clip = intent.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i).uri?.let { u ->
                    if (!result.contains(u)) result.add(u)
                }
            }
        }

        if (intent.action == Intent.ACTION_SEND) {
            val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
            }
            if (streamUri != null && !result.contains(streamUri)) {
                result.add(streamUri)
            }
        }

        if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            val streamUris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
            }
            streamUris?.forEach { u ->
                if (!result.contains(u)) result.add(u)
            }
        }

        // Also support explicit extra for testing or multi-launch
        val extraSecondary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra("EXTRA_SECONDARY_URI", Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra("EXTRA_SECONDARY_URI") as? Uri
        }
        if (extraSecondary != null && !result.contains(extraSecondary)) {
            result.add(extraSecondary)
        }

        result.forEach { targetUri ->
            if (targetUri.scheme == "content") {
                try {
                    contentResolver.takePersistableUriPermission(
                        targetUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Throwable) {
                    // Best effort
                }
            }
        }

        return result
    }
}

