package com.doclite.app.labs

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Controls opt-in Experiment Labs features before graduation to core OTA releases.
 * Persisted locally in SharedPreferences (100% offline, zero telemetry).
 */
object ExperimentLabsManager {
    private const val PREFS_NAME = "doclite_experiment_labs"
    private const val KEY_DUAL_DOC = "lab_dual_document_mode"
    private const val KEY_ADAPTIVE_READING = "lab_adaptive_reading_mode"
    private const val KEY_SMART_RECOVERY = "lab_smart_recovery"
    private const val KEY_LABS_INTRO_SHOWN_V110 = "labs_intro_shown_v1_1_0"

    private var initialized = false

    var dualDocumentModeEnabled by mutableStateOf(true)
        private set

    var adaptiveReadingModeEnabled by mutableStateOf(true)
        private set

    var smartRecoveryEnabled by mutableStateOf(true)
        private set

    var showOneTimeLabsIntro by mutableStateOf(false)
        private set

    fun init(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        dualDocumentModeEnabled = prefs.getBoolean(KEY_DUAL_DOC, true)
        adaptiveReadingModeEnabled = prefs.getBoolean(KEY_ADAPTIVE_READING, true)
        smartRecoveryEnabled = prefs.getBoolean(KEY_SMART_RECOVERY, true)
        if (isAtLeastVersion(com.doclite.app.BuildConfig.VERSION_NAME, "1.1.0") &&
            !prefs.getBoolean(KEY_LABS_INTRO_SHOWN_V110, false)
        ) {
            showOneTimeLabsIntro = true
        }
        initialized = true
    }

    fun dismissOneTimeLabsIntro(context: Context) {
        showOneTimeLabsIntro = false
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_LABS_INTRO_SHOWN_V110, true).apply()
    }

    fun triggerTestLabsIntro() {
        showOneTimeLabsIntro = true
    }

    private fun isAtLeastVersion(current: String, target: String): Boolean {
        val cParts = current.split(".", "-", "+").mapNotNull { it.filter { ch -> ch.isDigit() }.toIntOrNull() }
        val tParts = target.split(".", "-", "+").mapNotNull { it.filter { ch -> ch.isDigit() }.toIntOrNull() }
        val maxLen = maxOf(cParts.size, tParts.size)
        for (i in 0 until maxLen) {
            val c = cParts.getOrElse(i) { 0 }
            val t = tParts.getOrElse(i) { 0 }
            if (c > t) return true
            if (c < t) return false
        }
        return true
    }

    fun setDualDocumentMode(context: Context, enabled: Boolean) {
        dualDocumentModeEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DUAL_DOC, enabled).apply()
    }

    fun setAdaptiveReadingMode(context: Context, enabled: Boolean) {
        adaptiveReadingModeEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ADAPTIVE_READING, enabled).apply()
    }

    fun setSmartRecovery(context: Context, enabled: Boolean) {
        smartRecoveryEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SMART_RECOVERY, enabled).apply()
    }
}
