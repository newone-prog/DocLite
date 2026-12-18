package com.doclite.app.remote

import android.content.Context
import com.doclite.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fetches lightweight remote JSON config from GitHub Pages so announcements,
 * one-time popups, and feature flags can be updated without releasing a new APK.
 */
object RemoteConfigManager {

    private const val CONFIG_URL = "https://newone-prog.github.io/DocLite/config.json"
    private const val PREFS_NAME = "doclite_remote_config"
    private const val KEY_DISMISSED_IDS = "dismissed_popup_ids"
    private const val KEY_LABS_NUDGES = "flag_labs_nudges_enabled"

    private val _activePopup = MutableStateFlow<RemotePopupConfig?>(null)
    val activePopup: StateFlow<RemotePopupConfig?> = _activePopup.asStateFlow()

    @Volatile
    var labsNudgesEnabled: Boolean = true
        private set

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        labsNudgesEnabled = prefs.getBoolean(KEY_LABS_NUDGES, true)
    }

    suspend fun fetchAndApply(context: Context) {
        val appContext = context.applicationContext
        val config = withContext(Dispatchers.IO) { fetchRemoteConfig() } ?: return
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        labsNudgesEnabled = config.flags.labsNudgesEnabled
        prefs.edit().putBoolean(KEY_LABS_NUDGES, labsNudgesEnabled).apply()

        val popup = config.popup ?: return
        if (!popup.enabled || popup.id.isBlank() || popup.title.isBlank()) return

        val currentCode = BuildConfig.VERSION_CODE
        if (currentCode < popup.minVersionCode || currentCode > popup.maxVersionCode) return

        val dismissedIds = prefs.getStringSet(KEY_DISMISSED_IDS, emptySet()) ?: emptySet()
        if (popup.showOnce && dismissedIds.contains(popup.id)) return

        _activePopup.value = popup
    }

    fun dismissPopup(context: Context, popupId: String) {
        _activePopup.value = null
        if (popupId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = (prefs.getStringSet(KEY_DISMISSED_IDS, emptySet()) ?: emptySet()).toMutableSet()
        updated.add(popupId)
        prefs.edit().putStringSet(KEY_DISMISSED_IDS, updated).apply()
    }

    private fun fetchRemoteConfig(): RemoteConfig? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("$CONFIG_URL?t=${System.currentTimeMillis() / 60000L}")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parseConfig(body)
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseConfig(jsonText: String): RemoteConfig? {
        return try {
            val root = JSONObject(jsonText)
            val popupObj = root.optJSONObject("popup")
            val popup = if (popupObj != null) {
                val bulletsArr = popupObj.optJSONArray("bulletPoints")
                val bullets = buildList {
                    if (bulletsArr != null) {
                        for (i in 0 until bulletsArr.length()) {
                            val item = bulletsArr.optString(i).trim()
                            if (item.isNotEmpty()) add(item)
                        }
                    }
                }
                RemotePopupConfig(
                    id = popupObj.optString("id", ""),
                    enabled = popupObj.optBoolean("enabled", false),
                    badge = popupObj.optString("badge", "ANNOUNCEMENT"),
                    title = popupObj.optString("title", ""),
                    subtitle = popupObj.optString("subtitle", ""),
                    message = popupObj.optString("message", ""),
                    bulletPoints = bullets,
                    primaryButtonText = popupObj.optString("primaryButtonText", "Got it"),
                    actionButtonText = popupObj.optString("actionButtonText", ""),
                    actionUrl = popupObj.optString("actionUrl", ""),
                    minVersionCode = popupObj.optInt("minVersionCode", 0),
                    maxVersionCode = popupObj.optInt("maxVersionCode", Int.MAX_VALUE),
                    showOnce = popupObj.optBoolean("showOnce", true)
                )
            } else {
                null
            }

            val flagsObj = root.optJSONObject("flags")
            val flags = RemoteFlagsConfig(
                labsNudgesEnabled = flagsObj?.optBoolean("labsNudgesEnabled", true) ?: true
            )
            RemoteConfig(popup = popup, flags = flags)
        } catch (_: Throwable) {
            null
        }
    }
}
