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
    private const val KEY_HAS_USED_LABS = "nudge_has_used_labs"
    private const val KEY_LABS_NUDGE_COUNT = "nudge_labs_count"
    private const val KEY_LABS_NUDGE_LAST_MS = "nudge_labs_last_ms"
    private const val KEY_HAS_USED_READER = "nudge_has_used_reader"
    private const val KEY_READER_NUDGE_COUNT = "nudge_reader_count"
    private const val KEY_READER_NUDGE_LAST_MS = "nudge_reader_last_ms"
    private const val MAX_NUDGE_COUNT = 2
    private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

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

    fun shouldShowLabsNudge(context: Context): Boolean =
        shouldShowNudge(context, KEY_HAS_USED_LABS, KEY_LABS_NUDGE_COUNT, KEY_LABS_NUDGE_LAST_MS)

    fun recordLabsNudgeShown(context: Context) {
        recordNudgeShown(context, KEY_LABS_NUDGE_COUNT, KEY_LABS_NUDGE_LAST_MS)
    }

    fun markLabsUsed(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_HAS_USED_LABS, true).apply()
    }

    fun shouldShowReaderNudge(context: Context): Boolean =
        shouldShowNudge(context, KEY_HAS_USED_READER, KEY_READER_NUDGE_COUNT, KEY_READER_NUDGE_LAST_MS)

    fun recordReaderNudgeShown(context: Context) {
        recordNudgeShown(context, KEY_READER_NUDGE_COUNT, KEY_READER_NUDGE_LAST_MS)
    }

    fun markReaderUsed(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_HAS_USED_READER, true).apply()
    }

    private fun shouldShowNudge(
        context: Context,
        usedKey: String,
        countKey: String,
        lastMsKey: String
    ): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(usedKey, false)) return false
        val count = prefs.getInt(countKey, 0)
        if (count >= MAX_NUDGE_COUNT) return false
        val lastMs = prefs.getLong(lastMsKey, 0L)
        if (lastMs == 0L) return true
        return (System.currentTimeMillis() - lastMs) >= ONE_DAY_MS
    }

    private fun recordNudgeShown(context: Context, countKey: String, lastMsKey: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val count = prefs.getInt(countKey, 0)
        prefs.edit()
            .putInt(countKey, count + 1)
            .putLong(lastMsKey, System.currentTimeMillis())
            .apply()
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
