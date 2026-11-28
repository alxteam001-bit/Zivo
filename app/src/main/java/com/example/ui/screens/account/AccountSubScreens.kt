package com.example.ui.screens.account

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.utils.CurrencyUtils
import com.example.utils.DateFormatter
import com.example.viewmodel.ZivoUiState

@Composable
fun InviteScreen(
    uiState: ZivoUiState,
    onBack: (() -> Unit)? = null,
    onCopyMessage: (String) -> Unit
) {
    if (onBack != null) BackHandler(onBack = onBack)

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val refId = uiState.profile.displayId
    val inviteLink = if (refId.isNotBlank()) "https://zivo.us.ci/?ref=$refId" else ""

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ZivoTopBar(title = "Referrals & Invite", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GlassCard(borderColor = GoldCrown.copy(alpha = 0.45f)) {
                    Text("Your Referral Link", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = inviteLink.ifBlank { "Syncing your 10-digit zivo Display ID..." },
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (inviteLink.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(inviteLink))
                                    onCopyMessage("Referral link copied!")
                                }
                            },
                            enabled = inviteLink.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_referral_link_button"),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Link", color = MaterialTheme.colorScheme.secondary)
                        }

                        Button(
                            onClick = {
                                if (inviteLink.isNotBlank()) {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Join zivo using my referral link: $inviteLink")
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share zivo Invite"))
                                }
                            },
                            enabled = inviteLink.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_referral_link_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassCard(modifier = Modifier.weight(1f)) {
                        Text("Referred Friends", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            uiState.referralSummary.referredCount.toString(),
                            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    GlassCard(modifier = Modifier.weight(1f)) {
                        Text("Total Earned", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            CurrencyUtils.formatPkr(uiState.referralSummary.totalEarnedPaisa, showDecimals = false),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = EmeraldSoft
                        )
                    }
                }
            }

            item {
                GlassCard {
                    Text("My Purchased VIP Plans", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(8.dp))
                    if (uiState.planPurchases.isEmpty()) {
                        Text(
                            text = uiState.walletSnapshot.activePlanName?.let { "Active Plan: $it" }
                                ?: "No VIP plan purchased yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.planPurchases.forEach { p ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(p.planName, style = MaterialTheme.typography.titleMedium, color = GoldCrown)
                                        Text(
                                            DateFormatter.formatKarachiDateTime(p.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        CurrencyUtils.formatPkr(p.amountPaisa, showDecimals = false),
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text("Referral Tree", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            }

            if (uiState.referralSummary.referrals.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.GroupAdd,
                        title = "No Referrals Yet",
                        subtitle = "Share your zivo invite link to view referred members and earned commissions."
                    )
                }
            } else {
                items(uiState.referralSummary.referrals, key = { it.id }) { node ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(node.fullName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    "ID ${node.displayId} • Tier ${node.level}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!node.purchasedPlanName.isNullOrBlank() || node.depositSummaryPaisa > 0L) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        listOfNotNull(
                                            node.purchasedPlanName?.let { "Plan: $it" },
                                            node.depositSummaryPaisa.takeIf { it > 0 }?.let { "Deposits: ${CurrencyUtils.formatPkr(it, false)}" }
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            Text(
                                CurrencyUtils.formatPkr(node.earnedPaisa, showDecimals = false),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = EmeraldSoft,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DevicesScreen(
    uiState: ZivoUiState,
    onBack: () -> Unit,
    onLoadDevices: () -> Unit,
    onRevokeSession: (String) -> Unit,
    onLocalLogout: () -> Unit
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) { onLoadDevices() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ZivoTopBar(
            title = "Login Devices",
            onBack = onBack,
            actions = {
                IconButton(onClick = onLoadDevices, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh devices", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (uiState.devices.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Devices,
                        title = "No Active Sessions Recorded",
                        subtitle = "Your authenticated zivo device sessions appear here."
                    )
                }
            } else {
                items(uiState.devices, key = { it.id }) { dev ->
                    val isCurrent = dev.sessionId.isNotBlank() && dev.sessionId == uiState.currentSessionId
                    val locText = listOf(dev.locationCity, dev.locationCountry)
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                        .ifBlank { "Unknown Location" }

                    GlassCard(
                        borderColor = if (isCurrent) EmeraldGreen.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Smartphone, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            dev.deviceInfo.ifBlank { "Mobile Device" },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isCurrent) {
                                            Spacer(Modifier.width(6.dp))
                                            Text("(This Device)", style = MaterialTheme.typography.labelSmall, color = EmeraldSoft)
                                        }
                                    }
                                    Text(
                                        listOf(dev.ipAddress.ifBlank { "Unknown IP" }, locText).joinToString(" • "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!dev.createdAt.isNullOrBlank()) {
                                        Text(
                                            "Signed in: ${DateFormatter.formatKarachiDateTime(dev.createdAt)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "Last active: ${DateFormatter.formatKarachiDateTime(dev.lastActive)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusBadge(if (dev.isActive) "active" else "revoked")
                        }

                        if (isCurrent) {
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onLocalLogout,
                                enabled = !uiState.isLoading,
                                modifier = Modifier.fillMaxWidth().height(44.dp),
                                border = BorderStroke(1.dp, RedAlert.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Sign Out This Device", color = RedAlert)
                            }
                        } else if (dev.isActive && dev.sessionId.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { onRevokeSession(dev.sessionId) },
                                enabled = !uiState.isLoading,
                                modifier = Modifier.fillMaxWidth().height(44.dp).testTag("revoke_session_${dev.id}"),
                                border = BorderStroke(1.dp, RedAlert.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Revoke Remote Session", color = RedAlert)
                            }
                        }
                    }
                }
            }
        }
    }
}
