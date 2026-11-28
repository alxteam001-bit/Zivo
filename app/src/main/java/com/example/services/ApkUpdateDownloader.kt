package com.example.services

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.data.model.ApkDownloadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

object ApkUpdateDownloader {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    fun downloadAndVerifyApk(
        context: Context,
        downloadUrl: String,
        expectedSha256: String = "",
        expectedCertSha256: String = ""
    ): Flow<ApkDownloadState> = flow {
        if (!UpdateService.isTrustedUpdateUrl(downloadUrl)) {
            emit(ApkDownloadState.Failed("Untrusted or non-HTTPS update URL rejected."))
            return@flow
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val outFile = File(updatesDir, "zivo-update.apk")
        if (outFile.exists()) outFile.delete()

        emit(ApkDownloadState.Downloading(0f, 0L, -1L))

        val request = Request.Builder().url(downloadUrl).get().build()
        val call = client.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    emit(ApkDownloadState.Failed("Download failed (HTTP ${response.code})."))
                    return@flow
                }
                val body = response.body ?: run {
                    emit(ApkDownloadState.Failed("Empty update response."))
                    return@flow
                }

                val totalBytes = body.contentLength()
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            val progress = if (totalBytes > 0) {
                                (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            emit(ApkDownloadState.Downloading(progress, downloaded, totalBytes))
                        }
                    }
                }

                emit(ApkDownloadState.Verifying)

                val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                if (expectedSha256.isNotBlank() && !actualSha256.equals(expectedSha256.trim(), ignoreCase = true)) {
                    outFile.delete()
                    emit(ApkDownloadState.Failed("APK checksum verification failed."))
                    return@flow
                }

                val verifyErr = verifyApkPackageAndSignature(context, outFile, expectedCertSha256)
                if (verifyErr != null) {
                    outFile.delete()
                    emit(ApkDownloadState.Failed(verifyErr))
                    return@flow
                }

                emit(ApkDownloadState.ReadyToInstall(outFile.absolutePath))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            call.cancel()
            outFile.delete()
            emit(ApkDownloadState.Idle)
            throw e
        } catch (e: Exception) {
            outFile.delete()
            emit(ApkDownloadState.Failed(e.message ?: "Network error during download."))
        }
    }.flowOn(Dispatchers.IO)

    @Suppress("DEPRECATION")
    private fun verifyApkPackageAndSignature(
        context: Context,
        apkFile: File,
        expectedCertSha256: String
    ): String? {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }

        val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            ?: return "Invalid APK package archive."

        if (archiveInfo.packageName != context.packageName) {
            return "Mismatched package ID (${archiveInfo.packageName})."
        }

        val installedInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(flags.toLong())
            )
        } else {
            pm.getPackageInfo(context.packageName, flags)
        }

        val installedVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            installedInfo.longVersionCode
        } else {
            installedInfo.versionCode.toLong()
        }
        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            archiveInfo.versionCode.toLong()
        }

        if (archiveVersionCode < installedVersionCode) {
            return "Downgrade blocked (archive v$archiveVersionCode < installed v$installedVersionCode)."
        }

        val archiveCerts = extractCertSha256List(archiveInfo)
        val installedCerts = extractCertSha256List(installedInfo)
        if (archiveCerts.isEmpty() || installedCerts.isEmpty()) {
            return "Could not verify APK signing certificate."
        }
        if (archiveCerts.none { it in installedCerts }) {
            return "Signing key mismatch with installed app."
        }
        if (expectedCertSha256.isNotBlank()) {
            val cleanExpected = expectedCertSha256.replace(":", "").trim()
            if (archiveCerts.none { it.equals(cleanExpected, ignoreCase = true) }) {
                return "APK certificate does not match trusted release fingerprint."
            }
        }

        return null
    }

    @Suppress("DEPRECATION")
    private fun extractCertSha256List(pkgInfo: android.content.pm.PackageInfo): List<String> {
        val sigs: Array<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.signingInfo?.apkContentsSigners ?: emptyArray()
        } else {
            pkgInfo.signatures ?: emptyArray()
        }
        val digest = MessageDigest.getInstance("SHA-256")
        return sigs.map { sig ->
            digest.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true
    }

    fun createUnknownSourcesSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchUserConsentedInstaller(context: Context, apkPath: String): Result<Unit> {
        return runCatching {
            val file = File(apkPath)
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        }
    }
}
