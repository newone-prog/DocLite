package com.doclite.app.remote

data class RemoteActionButton(
    val label: String,
    val url: String,
    val iconUrl: String = "",
    val colorHex: String = ""
)

data class RemotePopupConfig(
    val id: String,
    val enabled: Boolean,
    val badge: String,
    val title: String,
    val subtitle: String,
    val message: String,
    val bulletPoints: List<String>,
    val floatingIcons: List<String> = emptyList(),
    val floatingIconUrls: List<String> = emptyList(),
    val badgeIcon: String = "",
    val heroImageUrl: String = "",
    val accentColorHex: String = "",
    val primaryButtonText: String,
    val actions: List<RemoteActionButton> = emptyList(),
    val actionButtonText: String = "",
    val actionUrl: String = "",
    val minVersionCode: Int = 0,
    val maxVersionCode: Int = Int.MAX_VALUE,
    val showOnce: Boolean = true
)

data class RemoteMarketplaceItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val url: String,
    val reviewUrl: String = "",
    val iconUrl: String = "",
    val accentColorHex: String = ""
)

data class RemoteReviewPromptConfig(
    val id: String,
    val enabled: Boolean,
    val title: String,
    val subtitle: String,
    val message: String,
    val minOpens: Int = 3,
    val primaryStoreName: String = "Rate Us",
    val primaryStoreUrl: String = "",
    val laterButtonText: String = "Maybe Later",
    val showOnce: Boolean = true
)

data class RemoteHomeBannerConfig(
    val enabled: Boolean = false,
    val badge: String = "NEW",
    val title: String = "",
    val subtitle: String = "",
    val actionText: String = "Open",
    val actionUrl: String = "",
    val accentColorHex: String = ""
)

data class RemoteFlagsConfig(
    val labsNudgesEnabled: Boolean = true,
    val readerNudgesEnabled: Boolean = true,
    val otaChecksEnabled: Boolean = true
)

data class RemoteConfig(
    val popup: RemotePopupConfig? = null,
    val marketplaces: List<RemoteMarketplaceItem> = emptyList(),
    val reviewPrompt: RemoteReviewPromptConfig? = null,
    val homeBanner: RemoteHomeBannerConfig? = null,
    val flags: RemoteFlagsConfig = RemoteFlagsConfig()
)
