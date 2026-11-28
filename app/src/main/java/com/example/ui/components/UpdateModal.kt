package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ApkDownloadState
import com.example.data.model.AppUpdateState
import com.example.services.ApkUpdateDownloader
import com.example.services.UpdateService
import com.example.ui.theme.*

@Composable
fun UpdateModal(
    updateState: AppUpdateState,
    downloadState: ApkDownloadState,
    dismissed: Boolean,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    if (updateState is AppUpdateState.None) return
    if (updateState is AppUpdateState.Optional && dismissed) return

    val context = LocalContext.current
    val currentVersion = remember { UpdateService.getInstalledAppVersion(context) }
    var installError by remember { mutableStateOf<String?>(null) }

    val isMandatory = updateState is AppUpdateState.Mandatory
    val targetVersion = when (updateState) {
        is AppUpdateState.Mandatory -> updateState.latestVersion
        is AppUpdateState.Optional -> updateState.latestVersion
        AppUpdateState.None -> ""
    }
    val notes = when (updateState) {
        is AppUpdateState.Mandatory -> updateState.releaseNotes
        is AppUpdateState.Optional -> updateState.releaseNotes
        AppUpdateState.None -> ""
    }
    val url = when (updateState) {
        is AppUpdateState.Mandatory -> updateState.downloadUrl
        is AppUpdateState.Optional -> updateState.downloadUrl
        AppUpdateState.None -> ""
    }
    val canInstallUnknownSources = ApkUpdateDownloader.canRequestPackageInstalls(context)

    Dialog(
        onDismissRequest = { if (!isMandatory) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isMandatory,
            dismissOnClickOutside = !isMandatory
        )
    ) {
        GlassCard(
            borderColor = if (isMandatory) RedAlert.copy(alpha = 0.65f) else ElectricBlue.copy(alpha = 0.55f)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.SystemUpdate,
                    contentDescription = null,
                    tint = if (isMandatory) RedAlert else ElectricBlue,
                    modifier = Modifier.size(42.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (isMandatory) "Crucial Update Required" else "Update Available",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = "v$currentVersion  →  v$targetVersion",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(14.dp))

                when (downloadState) {
                    is ApkDownloadState.Downloading -> {
                        if (downloadState.totalBytes > 0) {
                            LinearProgressIndicator(
                                progress = { downloadState.progress },
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = AccentViolet
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${(downloadState.progress * 100).toInt()}% downloaded",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = AccentViolet
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Downloading update (${downloadState.downloadedBytes / 1024} KB)...",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onCancelDownload,
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text("Cancel Download")
                        }
                    }

                    ApkDownloadState.Verifying -> {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), color = ElectricBlue)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Verifying package signature & SHA-256 checksum...",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    is ApkDownloadState.ReadyToInstall -> {
                        Button(
                            onClick = {
                                installError = null
                                if (!ApkUpdateDownloader.canRequestPackageInstalls(context)) {
                                    context.startActivity(ApkUpdateDownloader.createUnknownSourcesSettingsIntent(context))
                                } else {
                                    val res = ApkUpdateDownloader.launchUserConsentedInstaller(context, downloadState.filePath)
                                    if (res.isFailure) {
                                        installError = res.exceptionOrNull()?.message ?: "Could not open package installer."
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("install_apk_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen, contentColor = DeepSpaceNavy)
                        ) {
                            Icon(Icons.Filled.InstallMobile, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (canInstallUnknownSources) "Install Verified Update" else "Allow App Installs in Settings",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    is ApkDownloadState.Failed -> {
                        Text(
                            downloadState.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = RedAlert,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onStartDownload,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("retry_update_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isMandatory) RedAlert else AccentViolet,
                                contentColor = Color.White
                            )
                        ) {
                            Text("Retry Download", fontWeight = FontWeight.Bold)
                        }
                    }

                    ApkDownloadState.Idle -> {
                        Button(
                            onClick = {
                                installError = null
                                if (url.isBlank()) {
                                    installError = "Update package URL is not configured yet."
                                } else {
                                    onStartDownload()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_now_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isMandatory) RedAlert else AccentViolet,
                                contentColor = Color.White
                            )
                        ) {
                            Text("Download & Install", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (!installError.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = installError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = RedAlert,
                        textAlign = TextAlign.Center
                    )
                }

                if (!isMandatory && downloadState !is ApkDownloadState.Downloading) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("update_later_button")
                    ) {
                        Text("Later", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
