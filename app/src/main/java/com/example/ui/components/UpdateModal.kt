package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AppUpdateState
import com.example.ui.theme.*

@Composable
fun UpdateModal(
    updateState: AppUpdateState,
    dismissed: Boolean,
    onDismiss: () -> Unit
) {
    if (updateState is AppUpdateState.None) return
    if (updateState is AppUpdateState.Optional && dismissed) return

    val context = LocalContext.current
    val isMandatory = updateState is AppUpdateState.Mandatory
    val version = when (updateState) {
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

    Dialog(
        onDismissRequest = { if (!isMandatory) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isMandatory,
            dismissOnClickOutside = !isMandatory
        )
    ) {
        GlassCard(
            borderColor = if (isMandatory) RedAlert.copy(alpha = 0.6f) else ElectricBlue.copy(alpha = 0.5f)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.SystemUpdate,
                    contentDescription = null,
                    tint = if (isMandatory) RedAlert else ElectricBlue,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (isMandatory) "Crucial Update Required" else "Update Available (v$version)",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isMandatory) {
                        "Crucial update required. Please update to continue.\n\n$notes"
                    } else {
                        notes
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        if (url.isNotBlank()) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        }
                    },
                    enabled = url.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("update_now_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isMandatory) RedAlert else AccentViolet,
                        contentColor = TextPrimary
                    )
                ) {
                    Text("Update Now", fontWeight = FontWeight.Bold)
                }
                if (!isMandatory) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("update_later_button")
                    ) {
                        Text("Later", color = TextSecondary)
                    }
                }
            }
        }
    }
}
