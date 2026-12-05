package com.doclite.app

import android.app.Application
import android.os.StrictMode
import com.doclite.app.ota.OtaNotificationHelper
import com.doclite.app.ota.OtaUpdateManager

/**
 * DocLite Application Entry Point.
 * 
 * Core Design Goals:
 * 1. Zero Network Permission: Physical privacy guarantee.
 * 2. Minimal RAM Footprint: Streaming parsing, recycled bitmaps, lazy views.
 * 3. Minimal Storage Footprint: Built-in parsers without heavy third-party JARs.
 * 4. Fast Android System Integration: Handles ACTION_VIEW, ACTION_SEND, SAF.
 */
class DocLiteApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Permit internal file URI exposure between app activities to prevent FileUriExposedException
        val builder = StrictMode.VmPolicy.Builder()
        StrictMode.setVmPolicy(builder.build())

        // Initialize OTA update notification channel, auto-cleanup, & periodic background check
        OtaNotificationHelper.ensureChannel(this)
        OtaUpdateManager.onAppLaunched(this)
        OtaUpdateManager.schedulePeriodicCheck(this)
    }
}

