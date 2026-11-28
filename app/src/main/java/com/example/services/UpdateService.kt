package com.example.services

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.data.model.AppSettings
import com.example.data.model.AppUpdateState
import java.util.Locale

object UpdateService {

    private val trustedDownloadHosts = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "zivo.us.ci"
    )

    fun getInstalledAppVersion(context: Context): String {
        return try {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            pkgInfo.versionName?.takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME
        } catch (_: Exception) {
            BuildConfig.VERSION_NAME
        }
    }

    fun isTrustedUpdateUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return false
        return try {
            val parsed = java.net.URI(trimmed)
            val scheme = parsed.scheme?.lowercase(Locale.US) ?: return false
            val host = parsed.host?.lowercase(Locale.US) ?: return false
            scheme == "https" && trustedDownloadHosts.any { allowed ->
                host == allowed || host.endsWith(".$allowed")
            }
        } catch (_: Exception) {
            false
        }
    }

    fun checkForUpdate(
        settings: AppSettings,
        currentVersion: String = BuildConfig.VERSION_NAME
    ): AppUpdateState {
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
                downloadUrl = url,
                expectedSha256 = settings.expectedApkSha256,
                expectedCertSha256 = settings.expectedCertSha256
            )
        }

        if (latestVer.isNotEmpty() && compareSemVer(currentVersion, latestVer) < 0) {
            return AppUpdateState.Optional(
                latestVersion = latestVer,
                releaseNotes = settings.releaseNotes.ifBlank {
                    "A new version of zivo is available with performance and stability improvements."
                },
                downloadUrl = url,
                expectedSha256 = settings.expectedApkSha256,
                expectedCertSha256 = settings.expectedCertSha256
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
