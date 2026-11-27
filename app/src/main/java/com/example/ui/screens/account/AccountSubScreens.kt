package com.example.ui.screens.account

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.utils.CurrencyUtils
import com.example.utils.DateFormatter
import com.example.viewmodel.ZivoUiState

@Composable
fun InviteScreen(
    uiState: ZivoUiState,
    onBack: () -> Unit,
    onCopyMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val refId = uiState.profile.displayId.ifBlank { uiState.profile.id.take(10) }
    val inviteLink = "https://zivo.us.ci/?ref=$refId"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpaceNavy)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        ZivoTopBar(title = "Invite & Refer", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GlassCard(borderColor = GoldCrown.copy(alpha = 0.45f)) {
                    Text("Your Referral Link", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        inviteLink,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = ElectricBlue
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(inviteLink))
                                onCopyMessage("Referral link copied!")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_referral_link_button"),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Link", color = ElectricBlue)
                        }

                        Button(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Join me on zivo and earn VIP rewards: $inviteLink")
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share zivo Invite"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_referral_link_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = TextPrimary)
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
                        Text("Referred Friends", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            uiState.referralSummary.referredCount.toString(),
                            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = ElectricBlue
                        )
                    }
                    GlassCard(modifier = Modifier.weight(1f)) {
                        Text("Total Earned", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            CurrencyUtils.formatPkr(uiState.referralSummary.totalEarnedPaisa, showDecimals = false),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = EmeraldGreen
                        )
                    }
                }
            }

            item {
                Text("Referral Network", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }

            if (uiState.referralSummary.referrals.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.GroupAdd,
                        title = "No Referrals Yet",
                        subtitle = "Share your zivo invite link to build your referral tree."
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
                            Column {
                                Text(node.fullName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "ID ${node.displayId} • Tier ${node.level}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                            }
                            Text(
                                CurrencyUtils.formatPkr(node.earnedPaisa, showDecimals = false),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = EmeraldGreen
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SecurityScreen(
    uiState: ZivoUiState,
    onBack: () -> Unit,
    onLoadSecurity: () -> Unit,
    onChangePassword: (String, onSuccess: () -> Unit) -> Unit,
    onResetPin: (oldPin: String, newPin: String, onSuccess: () -> Unit) -> Unit,
    onEnrollTotp: () -> Unit,
    onVerifyTotp: (String) -> Unit,
    onRemoveMfaFactor: (String) -> Unit,
    onCopyMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) { onLoadSecurity() }

    val clipboard = LocalClipboardManager.current
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf<String?>(null) }

    var pinStep by remember { mutableStateOf<String?>(null) } // "old" | "new"
    var capturedOldPin by remember { mutableStateOf("") }
    var totpCode by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpaceNavy)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        ZivoTopBar(title = "Security Center", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Change Password
            GlassCard {
                Text("Change Password", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(10.dp))
                ZivoTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; passwordError = null },
                    label = "New Password",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Spacer(Modifier.height(10.dp))
                ZivoTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; passwordError = null },
                    label = "Confirm New Password",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                if (!passwordError.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(passwordError!!, color = RedAlert, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        when {
                            newPassword.length < 6 -> passwordError = "Password must be at least 6 characters"
                            newPassword != confirmPassword -> passwordError = "Passwords do not match"
                            else -> onChangePassword(newPassword) {
                                newPassword = ""
                                confirmPassword = ""
                            }
                        }
                    },
                    enabled = !uiState.isLoading,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("change_password_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = TextPrimary)
                ) {
                    Text("Update Password", fontWeight = FontWeight.SemiBold)
                }
            }

            // Withdrawal PIN Reset
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Withdrawal PIN", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "Reset your 6-digit PIN by verifying your current PIN.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    StatusBadge(if (uiState.pinLockStatus.hasPin) "active" else "pending")
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { pinStep = "old" },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reset_pin_button"),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Reset 6-Digit PIN", color = ElectricBlue)
                }
            }

            // Authenticator 2FA
            GlassCard {
                Text("Authenticator 2FA (TOTP)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                val verifiedFactors = uiState.mfaFactors.filter { it.status == "verified" }
                if (verifiedFactors.isNotEmpty()) {
                    verifiedFactors.forEach { factor ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = EmeraldGreen)
                                Spacer(Modifier.width(8.dp))
                                Text(factor.friendlyName, color = TextPrimary)
                            }
                            TextButton(onClick = { onRemoveMfaFactor(factor.id) }) {
                                Text("Disable", color = RedAlert)
                            }
                        }
                    }
                } else if (uiState.mfaEnrollResult != null) {
                    val enroll = uiState.mfaEnrollResult
                    Text(
                        "Add this secret key to Google Authenticator or Authy, then enter the 6-digit code:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(enroll.secret))
                            onCopyMessage("2FA secret copied")
                        },
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        Text(enroll.secret, style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                    }
                    Spacer(Modifier.height(10.dp))
                    ZivoTextField(
                        value = totpCode,
                        onValueChange = { totpCode = it.filter(Char::isDigit).take(6) },
                        label = "6-Digit Authenticator Code",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onVerifyTotp(totpCode); totpCode = "" },
                        enabled = totpCode.length == 6 && !uiState.isLoading,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen, contentColor = DeepSpaceNavy)
                    ) {
                        Text("Verify & Enable 2FA", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        "Protect logins with a TOTP authenticator app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onEnrollTotp,
                        enabled = !uiState.isLoading,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("enable_2fa_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = TextPrimary)
                    ) {
                        Text("Setup Authenticator 2FA")
                    }
                }
            }
        }
    }

    if (pinStep != null) {
        PinPadBottomSheet(
            title = if (pinStep == "old") "Enter Current PIN" else "Enter New 6-Digit PIN",
            subtitle = if (pinStep == "old") "Verify your existing withdrawal PIN first." else "Choose your new 6-digit PIN.",
            pinLockStatus = uiState.pinLockStatus,
            isLoading = uiState.isLoading,
            errorMessage = uiState.errorMessage,
            onDismiss = { pinStep = null },
            onPinComplete = { pin ->
                if (pinStep == "old") {
                    capturedOldPin = pin
                    pinStep = "new"
                } else {
                    onResetPin(capturedOldPin, pin) {
                        pinStep = null
                        capturedOldPin = ""
                    }
                }
            }
        )
    }
}

@Composable
fun DevicesScreen(
    uiState: ZivoUiState,
    onBack: () -> Unit,
    onLoadDevices: () -> Unit,
    onRevokeSession: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) { onLoadDevices() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpaceNavy)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        ZivoTopBar(
            title = "Login Devices",
            onBack = onBack,
            actions = {
                IconButton(onClick = onLoadDevices, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh devices", tint = TextSecondary)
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
                        subtitle = "Your active zivo device logins appear here."
                    )
                }
            } else {
                items(uiState.devices, key = { it.id }) { dev ->
                    val isCurrent = dev.sessionId.isNotBlank() && dev.sessionId == uiState.currentSessionId
                    GlassCard(
                        borderColor = if (isCurrent) EmeraldGreen.copy(alpha = 0.5f) else GlassBorder
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Smartphone, contentDescription = null, tint = ElectricBlue)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        dev.deviceInfo.ifBlank { "Mobile Device" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    val loc = listOf(dev.locationCity, dev.locationCountry)
                                        .filter { it.isNotBlank() }
                                        .joinToString(", ")
                                    if (loc.isNotBlank() || dev.ipAddress.isNotBlank()) {
                                        Text(
                                            listOf(dev.ipAddress, loc).filter { it.isNotBlank() }.joinToString(" • "),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextSecondary
                                        )
                                    }
                                    Text(
                                        "Last active: ${DateFormatter.formatKarachiDateTime(dev.lastActive)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                            StatusBadge(if (isCurrent) "active" else if (dev.isActive) "active" else "revoked")
                        }

                        if (dev.isActive && dev.sessionId.isNotBlank() && !isCurrent) {
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { onRevokeSession(dev.sessionId) },
                                enabled = !uiState.isLoading,
                                modifier = Modifier.fillMaxWidth().height(44.dp).testTag("revoke_session_${dev.id}"),
                                border = BorderStroke(1.dp, RedAlert.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Revoke Session", color = RedAlert)
                            }
                        }
                    }
                }
            }
        }
    }
}
