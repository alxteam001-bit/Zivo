package com.example.ui.screens.account

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.utils.PasswordStrength
import com.example.utils.PasswordStrengthLevel
import com.example.viewmodel.ZivoUiState

@Composable
fun SecurityHubScreen(
    uiState: ZivoUiState,
    onBack: () -> Unit,
    onLoadSecurity: () -> Unit,
    onOpenPasswordScreen: () -> Unit,
    onOpenPinScreen: () -> Unit,
    onOpenTotpScreen: () -> Unit
) {
    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { onLoadSecurity() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ZivoTopBar(title = "Security Center", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(onClick = onOpenPasswordScreen, modifier = Modifier.testTag("sec_route_password")) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Password, contentDescription = null, tint = AccentViolet)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Account Password", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text("Update your sign-in password", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (!uiState.isAdmin) {
                GlassCard(onClick = onOpenPinScreen, modifier = Modifier.testTag("sec_route_pin")) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Withdrawal PIN", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text("Manage your 6-digit payout security PIN", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusBadge(if (uiState.pinLockStatus.hasPin) "active" else "pending")
                    }
                }
            }

            GlassCard(onClick = onOpenTotpScreen, modifier = Modifier.testTag("sec_route_totp")) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = EmeraldSoft)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Authenticator 2FA (TOTP)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text("Protect sensitive actions & sign-ins", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusBadge(if (uiState.hasVerifiedTotp) "active" else "pending")
                }
            }
        }
    }
}

@Composable
fun SecurityPasswordScreen(
    uiState: ZivoUiState,
    onBack: () -> Unit,
    onVerifyTotpAction: (code: String, onVerified: () -> Unit) -> Unit,
    onChangePassword: (String, onSuccess: () -> Unit) -> Unit
) {
    BackHandler(onBack = onBack)

    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var showTotpPrompt by remember { mutableStateOf(false) }
    val strength = remember(newPassword) { PasswordStrength.evaluate(newPassword) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        ZivoTopBar(title = "Change Password", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassCard {
                ZivoTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; passwordError = null },
                    label = "New Password",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                if (strength != PasswordStrengthLevel.EMPTY) {
                    Spacer(Modifier.height(8.dp))
                    val barColor = when (strength) {
                        PasswordStrengthLevel.WEAK -> RedAlert
                        PasswordStrengthLevel.FAIR -> AmberAlert
                        PasswordStrengthLevel.STRONG -> EmeraldGreen
                        PasswordStrengthLevel.EMPTY -> Color.Transparent
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { strength.fraction },
                            modifier = Modifier.weight(1f).height(6.dp),
                            color = barColor
                        )
                        Text(strength.label, style = MaterialTheme.typography.labelMedium, color = barColor)
                    }
                }
                Spacer(Modifier.height(10.dp))
                ZivoTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; passwordError = null },
                    label = "Confirm New Password",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                if (!passwordError.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(passwordError!!, color = RedAlert, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        when {
                            newPassword.length < 6 -> passwordError = "Password must be at least 6 characters"
                            newPassword != confirmPassword -> passwordError = "Passwords do not match"
                            uiState.hasVerifiedTotp -> showTotpPrompt = true
                            else -> onChangePassword(newPassword) {
                                newPassword = ""
                                confirmPassword = ""
                                onBack()
                            }
                        }
                    },
                    enabled = !uiState.isLoading,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("change_password_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
                ) {
                    Text("Update Password", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showTotpPrompt) {
        TotpAssuranceDialog(
            isLoading = uiState.isLoading,
            onDismiss = { showTotpPrompt = false },
            onConfirm = { code ->
                onVerifyTotpAction(code) {
                    showTotpPrompt = false
                    onChangePassword(newPassword) {
                        newPassword = ""
                        confirmPassword = ""
                        onBack()
                    }
                }
            }
        )
    }
}

@Composable
fun SecurityPinScreen(
    uiState: ZivoUiState,
    onBack: () -> Unit,
    onVerifyTotpAction: (code: String, onVerified: () -> Unit) -> Unit,
    onResetPin: (oldPin: String, newPin: String, onSuccess: () -> Unit) -> Unit
) {
    BackHandler(onBack = onBack)

    var pinStep by remember { mutableStateOf<String?>(null) } // "old" | "new"
    var capturedOldPin by remember { mutableStateOf("") }
    var showTotpPrompt by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ZivoTopBar(title = "Withdrawal PIN", onBack = onBack)

        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("6-Digit Withdrawal PIN", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "Verify your current PIN (and 2FA if enabled) to set a new withdrawal PIN.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusBadge(if (uiState.pinLockStatus.hasPin) "active" else "pending")
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        if (uiState.hasVerifiedTotp) showTotpPrompt = true else pinStep = "old"
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("reset_pin_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
                ) {
                    Text("Change 6-Digit PIN", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showTotpPrompt) {
        TotpAssuranceDialog(
            isLoading = uiState.isLoading,
            onDismiss = { showTotpPrompt = false },
            onConfirm = { code ->
                onVerifyTotpAction(code) {
                    showTotpPrompt = false
                    pinStep = "old"
                }
            }
        )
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
fun SecurityTotpScreen(
    uiState: ZivoUiState,
    onBack: () -> Unit,
    onLoadSecurity: () -> Unit,
    onEnrollTotp: () -> Unit,
    onVerifyTotp: (String) -> Unit,
    onVerifyTotpAction: (code: String, onVerified: () -> Unit) -> Unit,
    onRemoveMfaFactor: (String) -> Unit,
    onCopyMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { onLoadSecurity() }

    val clipboard = LocalClipboardManager.current
    var totpCode by remember { mutableStateOf("") }
    var disableTargetFactorId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        ZivoTopBar(title = "Authenticator 2FA", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassCard {
                val verifiedFactors = uiState.mfaFactors.filter { it.status == "verified" }
                if (verifiedFactors.isNotEmpty()) {
                    Text("Enabled Authenticators", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(10.dp))
                    verifiedFactors.forEach { factor ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = EmeraldSoft)
                                Spacer(Modifier.width(8.dp))
                                Text(factor.friendlyName, color = MaterialTheme.colorScheme.onSurface)
                            }
                            TextButton(onClick = { disableTargetFactorId = factor.id }) {
                                Text("Disable", color = RedAlert)
                            }
                        }
                    }
                } else if (uiState.mfaEnrollResult != null) {
                    val enroll = uiState.mfaEnrollResult
                    Text("Link Authenticator App", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Add this secret key to Google Authenticator or Authy, then enter the 6-digit code:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(enroll.secret))
                            onCopyMessage("2FA secret copied")
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(enroll.secret, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.height(12.dp))
                    ZivoTextField(
                        value = totpCode,
                        onValueChange = { totpCode = it.filter(Char::isDigit).take(6) },
                        label = "6-Digit Authenticator Code",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onVerifyTotp(totpCode); totpCode = "" },
                        enabled = totpCode.length == 6 && !uiState.isLoading,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen, contentColor = DeepSpaceNavy)
                    ) {
                        Text("Verify & Enable 2FA", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text("Protect Your Account", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Enable TOTP 2FA using Google Authenticator or Authy to require an authenticator code for password/PIN changes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onEnrollTotp,
                        enabled = !uiState.isLoading,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("enable_2fa_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
                    ) {
                        Text("Setup Authenticator 2FA", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    disableTargetFactorId?.let { fid ->
        TotpAssuranceDialog(
            isLoading = uiState.isLoading,
            onDismiss = { disableTargetFactorId = null },
            onConfirm = { code ->
                onVerifyTotpAction(code) {
                    disableTargetFactorId = null
                    onRemoveMfaFactor(fid)
                }
            }
        )
    }
}

@Composable
private fun TotpAssuranceDialog(
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text("2FA Verification Required") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Enter the current 6-digit code from your authenticator app to authorize this sensitive change.")
                ZivoTextField(
                    value = code,
                    onValueChange = { code = it.filter(Char::isDigit).take(6) },
                    label = "6-Digit Code",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(code) },
                enabled = code.length == 6 && !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
            ) {
                Text("Verify")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
