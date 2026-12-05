package com.doclite.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import com.doclite.app.ui.theme.DocLiteTheme
import com.doclite.app.ui.viewer.ViewerScreen
import com.doclite.app.ui.viewer.ViewerViewModel

class DocumentViewerActivity : ComponentActivity() {

    private val viewerViewModel: ViewerViewModel by viewModels()
    private var currentUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Extend edge-to-edge into camera cutout / punch hole area
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val uri = extractUriFromIntent(intent)

        if (uri == null) {
            Toast.makeText(this, "No valid document provided", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        currentUri = uri

        setContent {
            DocLiteTheme {
                currentUri?.let { docUri ->
                    ViewerScreen(
                        uri = docUri,
                        viewModel = viewerViewModel,
                        onBack = { finish() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val uri = extractUriFromIntent(intent)
        if (uri != null) {
            if (uri == currentUri) {
                viewerViewModel.loadDocument(uri)
            } else {
                currentUri = uri
            }
        }
    }

    private fun extractUriFromIntent(intent: Intent?): Uri? {
        if (intent == null) return null

        val targetUri = when {
            // 1. Check intent.data directly (ACTION_VIEW standard)
            intent.data != null -> intent.data

            // 2. Check clip data
            intent.clipData != null && intent.clipData!!.itemCount > 0 -> {
                intent.clipData!!.getItemAt(0).uri
            }

            // 3. Check ACTION_SEND stream
            intent.action == Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
                }
            }

            else -> null
        }

        if (targetUri != null && targetUri.scheme == "content") {
            try {
                contentResolver.takePersistableUriPermission(
                    targetUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Throwable) {
                // Best effort
            }
        }

        return targetUri
    }
}

