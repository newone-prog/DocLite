package com.doclite.app.remote

data class RemotePopupConfig(
    val id: String,
    val enabled: Boolean,
    val badge: String,
    val title: String,
    val subtitle: String,
    val message: String,
    val bulletPoints: List<String>,
    val primaryButtonText: String,
    val actionButtonText: String,
    val actionUrl: String,
    val minVersionCode: Int,
    val maxVersionCode: Int,
    val showOnce: Boolean
)

data class RemoteFlagsConfig(
    val labsNudgesEnabled: Boolean = true
)

data class RemoteConfig(
    val popup: RemotePopupConfig? = null,
    val flags: RemoteFlagsConfig = RemoteFlagsConfig()
)
