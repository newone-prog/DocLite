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
 * Fetches and caches lightweight remote JSON config from GitHub Pages so popups,
 * marketplaces, rating prompts, home banners, and feature flags can be updated
 * without releasing a new APK.
 */
object RemoteConfigManager {

    private const val CONFIG_URL = "https://newone-prog.github.io/DocLite/config.json"
    private const val PREFS_NAME = "doclite_remote_config"
    private const val KEY_DISMISSED_IDS = "dismissed_popup_ids"
    private const val KEY_DISMISSED_REVIEW_IDS = "dismissed_review_ids"
    private const val KEY_CACHED_JSON = "cached_config_json"
    private const val KEY_OPEN_COUNT = "app_open_count"
    private const val KEY_LABS_NUDGES = "flag_labs_nudges_enabled"
    private const val KEY_READER_NUDGES = "flag_reader_nudges_enabled"
    private const val KEY_OTA_CHECKS = "flag_ota_checks_enabled"

    private val _activePopup = MutableStateFlow<RemotePopupConfig?>(null)
    val activePopup: StateFlow<RemotePopupConfig?> = _activePopup.asStateFlow()

    private val _activeReviewPrompt = MutableStateFlow<RemoteReviewPromptConfig?>(null)
    val activeReviewPrompt: StateFlow<RemoteReviewPromptConfig?> = _activeReviewPrompt.asStateFlow()

    private val _marketplaces = MutableStateFlow<List<RemoteMarketplaceItem>>(emptyList())
    val marketplaces: StateFlow<List<RemoteMarketplaceItem>> = _marketplaces.asStateFlow()

    private val _homeBanner = MutableStateFlow<RemoteHomeBannerConfig?>(null)
    val homeBanner: StateFlow<RemoteHomeBannerConfig?> = _homeBanner.asStateFlow()

    @Volatile
    var labsNudgesEnabled: Boolean = true
        private set

    @Volatile
    var readerNudgesEnabled: Boolean = true
        private set

    @Volatile
    var otaChecksEnabled: Boolean = true
        private set

    private var openCount: Int = 1

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        openCount = prefs.getInt(KEY_OPEN_COUNT, 0) + 1
        prefs.edit().putInt(KEY_OPEN_COUNT, openCount).apply()

        labsNudgesEnabled = prefs.getBoolean(KEY_LABS_NUDGES, true)
        readerNudgesEnabled = prefs.getBoolean(KEY_READER_NUDGES, true)
        otaChecksEnabled = prefs.getBoolean(KEY_OTA_CHECKS, true)

        val cached = prefs.getString(KEY_CACHED_JSON, null)
        if (!cached.isNullOrBlank()) {
            parseConfig(cached)?.let { applyConfig(prefs, it, evaluateModals = false) }
        }
    }

    suspend fun fetchAndApply(context: Context) {
        val appContext = context.applicationContext
        val rawJson = withContext(Dispatchers.IO) { fetchRawJson() } ?: return
        val config = parseConfig(rawJson) ?: return
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_CACHED_JSON, rawJson).apply()
        applyConfig(prefs, config, evaluateModals = true)
    }

    private fun applyConfig(
        prefs: android.content.SharedPreferences,
        config: RemoteConfig,
        evaluateModals: Boolean
    ) {
        labsNudgesEnabled = config.flags.labsNudgesEnabled
        readerNudgesEnabled = config.flags.readerNudgesEnabled
        otaChecksEnabled = config.flags.otaChecksEnabled
        prefs.edit()
            .putBoolean(KEY_LABS_NUDGES, labsNudgesEnabled)
            .putBoolean(KEY_READER_NUDGES, readerNudgesEnabled)
            .putBoolean(KEY_OTA_CHECKS, otaChecksEnabled)
            .apply()

        _marketplaces.value = config.marketplaces
        _homeBanner.value = config.homeBanner?.takeIf { it.enabled && it.title.isNotBlank() }

        if (!evaluateModals) return

        val popup = config.popup
        if (popup != null && popup.enabled && popup.id.isNotBlank() && popup.title.isNotBlank()) {
            val currentCode = BuildConfig.VERSION_CODE
            if (currentCode in popup.minVersionCode..popup.maxVersionCode) {
                val dismissedIds = prefs.getStringSet(KEY_DISMISSED_IDS, emptySet()) ?: emptySet()
                if (!popup.showOnce || !dismissedIds.contains(popup.id)) {
                    _activePopup.value = popup
                }
            }
        }

        val review = config.reviewPrompt
        if (review != null && review.enabled && review.id.isNotBlank() && review.primaryStoreUrl.isNotBlank()) {
            val dismissedReviews = prefs.getStringSet(KEY_DISMISSED_REVIEW_IDS, emptySet()) ?: emptySet()
            if (openCount >= review.minOpens && (!review.showOnce || !dismissedReviews.contains(review.id))) {
                _activeReviewPrompt.value = review
            }
        }
    }

    fun dismissPopup(context: Context, popupId: String) {
        _activePopup.value = null
        if (popupId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = (prefs.getStringSet(KEY_DISMISSED_IDS, emptySet()) ?: emptySet()).toMutableSet()
        updated.add(popupId)
        prefs.edit().putStringSet(KEY_DISMISSED_IDS, updated).apply()
    }

    fun dismissReviewPrompt(context: Context, reviewId: String) {
        _activeReviewPrompt.value = null
        if (reviewId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = (prefs.getStringSet(KEY_DISMISSED_REVIEW_IDS, emptySet()) ?: emptySet()).toMutableSet()
        updated.add(reviewId)
        prefs.edit().putStringSet(KEY_DISMISSED_REVIEW_IDS, updated).apply()
    }

    private fun fetchRawJson(): String? {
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
            conn.inputStream.bufferedReader().use { it.readText() }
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
                val iconNamesArr = popupObj.optJSONArray("floatingIcons")
                val iconNames = buildList {
                    if (iconNamesArr != null) {
                        for (i in 0 until iconNamesArr.length()) {
                            val n = iconNamesArr.optString(i).trim()
                            if (n.isNotEmpty()) add(n)
                        }
                    }
                }
                val iconUrlsArr = popupObj.optJSONArray("floatingIconUrls")
                val iconUrls = buildList {
                    if (iconUrlsArr != null) {
                        for (i in 0 until iconUrlsArr.length()) {
                            val u = iconUrlsArr.optString(i).trim()
                            if (u.isNotEmpty()) add(u)
                        }
                    }
                }
                val actionsArr = popupObj.optJSONArray("actions")
                val actions = buildList {
                    if (actionsArr != null) {
                        for (i in 0 until actionsArr.length()) {
                            val obj = actionsArr.optJSONObject(i) ?: continue
                            val lbl = obj.optString("label", "").trim()
                            val u = obj.optString("url", "").trim()
                            if (lbl.isNotEmpty() && u.isNotEmpty()) {
                                add(
                                    RemoteActionButton(
                                        label = lbl,
                                        url = u,
                                        iconUrl = obj.optString("iconUrl", "").trim(),
                                        colorHex = obj.optString("colorHex", "").trim()
                                    )
                                )
                            }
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
                    floatingIcons = iconNames,
                    floatingIconUrls = iconUrls,
                    badgeIcon = popupObj.optString("badgeIcon", ""),
                    heroImageUrl = popupObj.optString("heroImageUrl", ""),
                    accentColorHex = popupObj.optString("accentColorHex", ""),
                    primaryButtonText = popupObj.optString("primaryButtonText", "Got it"),
                    actions = actions,
                    actionButtonText = popupObj.optString("actionButtonText", ""),
                    actionUrl = popupObj.optString("actionUrl", ""),
                    minVersionCode = popupObj.optInt("minVersionCode", 0),
                    maxVersionCode = popupObj.optInt("maxVersionCode", Int.MAX_VALUE),
                    showOnce = popupObj.optBoolean("showOnce", true)
                )
            } else null

            val storesArr = root.optJSONArray("marketplaces")
            val marketplaces = buildList {
                if (storesArr != null) {
                    for (i in 0 until storesArr.length()) {
                        val obj = storesArr.optJSONObject(i) ?: continue
                        val name = obj.optString("name", "").trim()
                        val url = obj.optString("url", "").trim()
                        if (name.isNotEmpty() && url.isNotEmpty()) {
                            add(
                                RemoteMarketplaceItem(
                                    id = obj.optString("id", name.lowercase()),
                                    name = name,
                                    subtitle = obj.optString("subtitle", "Official store listing"),
                                    url = url,
                                    reviewUrl = obj.optString("reviewUrl", url).trim(),
                                    iconUrl = obj.optString("iconUrl", "").trim(),
                                    accentColorHex = obj.optString("accentColorHex", "").trim()
                                )
                            )
                        }
                    }
                }
            }

            val reviewObj = root.optJSONObject("reviewPrompt")
            val reviewPrompt = if (reviewObj != null) {
                RemoteReviewPromptConfig(
                    id = reviewObj.optString("id", ""),
                    enabled = reviewObj.optBoolean("enabled", false),
                    title = reviewObj.optString("title", "Enjoying DocLite?"),
                    subtitle = reviewObj.optString("subtitle", ""),
                    message = reviewObj.optString("message", ""),
                    minOpens = reviewObj.optInt("minOpens", 3),
                    primaryStoreName = reviewObj.optString("primaryStoreName", "Rate Us"),
                    primaryStoreUrl = reviewObj.optString("primaryStoreUrl", ""),
                    laterButtonText = reviewObj.optString("laterButtonText", "Maybe Later"),
                    showOnce = reviewObj.optBoolean("showOnce", true)
                )
            } else null

            val bannerObj = root.optJSONObject("homeBanner")
            val homeBanner = if (bannerObj != null) {
                RemoteHomeBannerConfig(
                    enabled = bannerObj.optBoolean("enabled", false),
                    badge = bannerObj.optString("badge", "NEW"),
                    title = bannerObj.optString("title", ""),
                    subtitle = bannerObj.optString("subtitle", ""),
                    actionText = bannerObj.optString("actionText", "Open"),
                    actionUrl = bannerObj.optString("actionUrl", ""),
                    accentColorHex = bannerObj.optString("accentColorHex", "")
                )
            } else null

            val flagsObj = root.optJSONObject("flags")
            val flags = RemoteFlagsConfig(
                labsNudgesEnabled = flagsObj?.optBoolean("labsNudgesEnabled", true) ?: true,
                readerNudgesEnabled = flagsObj?.optBoolean("readerNudgesEnabled", true) ?: true,
                otaChecksEnabled = flagsObj?.optBoolean("otaChecksEnabled", true) ?: true
            )

            RemoteConfig(
                popup = popup,
                marketplaces = marketplaces,
                reviewPrompt = reviewPrompt,
                homeBanner = homeBanner,
                flags = flags
            )
        } catch (_: Throwable) {
            null
        }
    }
}
