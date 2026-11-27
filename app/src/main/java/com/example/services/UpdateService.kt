package com.example.services

import com.example.BuildConfig
import com.example.data.model.AppSettings
import com.example.data.model.AppUpdateState

object UpdateService {

    fun checkForUpdate(settings: AppSettings, currentVersion: String = BuildConfig.VERSION_NAME): AppUpdateState {
        val minVer = settings.appMinVersion.trim()
        val latestVer = settings.appLatestVersion.trim()
        val url = settings.apkDownloadUrl.trim()

        if (minVer.isNotEmpty() && compareSemVer(currentVersion, minVer) < 0) {
            return AppUpdateState.Mandatory(
                minVersion = minVer,
                latestVersion = latestVer.ifEmpty { minVer },
                releaseNotes = settings.releaseNotes.ifBlank {
                    "Critical security and compatibility updates are required to continue using zivo."
                },
                downloadUrl = url
            )
        }

        if (latestVer.isNotEmpty() && compareSemVer(currentVersion, latestVer) < 0) {
            return AppUpdateState.Optional(
                latestVersion = latestVer,
                releaseNotes = settings.releaseNotes.ifBlank {
                    "A new version of zivo is available with performance and stability improvements."
                },
                downloadUrl = url
            )
        }

        return AppUpdateState.None
    }

    fun compareSemVer(v1: String, v2: String): Int {
        val p1 = v1.removePrefix("v").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val p2 = v2.removePrefix("v").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(p1.size, p2.size)
        for (i in 0 until maxLen) {
            val a = p1.getOrElse(i) { 0 }
            val b = p2.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return 0
    }
}
