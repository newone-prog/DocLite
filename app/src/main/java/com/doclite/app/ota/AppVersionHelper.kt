package com.doclite.app.ota

import android.content.Context
import android.os.Build
import com.doclite.app.BuildConfig

object AppVersionHelper {
    fun getVersionName(context: Context): String {
        return try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName?.removePrefix("v")?.takeIf { it.isNotBlank() }
                ?: BuildConfig.VERSION_NAME.removePrefix("v")
        } catch (_: Throwable) {
            BuildConfig.VERSION_NAME.removePrefix("v")
        }
    }

    fun getVersionCode(context: Context): Int {
        return try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                pInfo.versionCode
            }
        } catch (_: Throwable) {
            BuildConfig.VERSION_CODE
        }
    }
}
