package com.example.ui.screens.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.utils.CurrencyUtils
import com.example.utils.DateFormatter
import com.example.viewmodel.ZivoUiState

@Composable
fun AccountHubScreen(
    uiState: ZivoUiState,
    onCopyMessage: (String) -> Unit,
    onRefreshAvatar: () -> Unit,
    onSelectPresetAvatar: (String) -> Unit,
    onToggleBalance: () -> Unit,
    onOpenDeposit: () -> Unit,
    onOpenWithdraw: () -> Unit,
    onUpdateProfile: (fullName: String, phone: String, whatsapp: String?, telegram: String?, facebook: String?, dob: String?, onDone: () -> Unit) -> Unit,
    onOpenRecords: () -> Unit,
    onOpenInvite: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenDevices: () -> Unit,
    onLogout: () -> Unit
) {
    LaunchedEffect(uiState.profile.avatarKey) {
        onRefreshAvatar()
    }

    var showAvatarSheet by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("My Account", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        }

        item {
            GlassCard(borderColor = AccentViolet.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clickable { showAvatarSheet = true }
                            .testTag("avatar_picker_trigger")
                    ) {
                        ZivoAvatar(
                            avatarUrl = uiState.avatarUrl,
                            avatarKey = uiState.profile.avatarKey,
                            fullName = uiState.profile.fullName,
                            sizeDp = 64
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(AccentViolet),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = "Choose preset avatar", tint = Color.White, modifier = Modifier.size(12.dp))
                        }
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.profile.fullName.ifBlank { "zivo Member" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = uiState.userEmail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (uiState.profile.displayId.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            CopyableChip(
                                label = "ID: ${uiState.profile.displayId}",
                                valueToCopy = uiState.profile.displayId,
                                onCopied = onCopyMessage
                            )
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Wallet Balance", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = if (uiState.balanceVisible) CurrencyUtils.formatPkr(uiState.walletSnapshot.balancePaisa) else "Rs ••••••",
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = EmeraldSoft,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onToggleBalance, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = if (uiState.balanceVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = "Toggle balance",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onOpenDeposit,
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
                    ) {
                        Text("Deposit", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onOpenWithdraw,
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                    ) {
                        Text("Withdraw", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        item {
            AccountMenuTile(
                icon = Icons.Filled.Person,
                accent = ElectricBlueDark,
                title = "Profile",
                subtitle = "Full name, mobile, WhatsApp, Telegram, Facebook & DOB",
                testTag = "menu_edit_profile",
                onClick = { showEditProfileDialog = true }
            )
        }

        item {
            AccountMenuTile(
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                accent = EmeraldSoft,
                title = "My Records",
                subtitle = "Deposits, withdrawals & referral commissions",
                testTag = "menu_my_records",
                onClick = onOpenRecords
            )
        }

        item {
            AccountMenuTile(
                icon = Icons.Filled.CardGiftcard,
                accent = GoldCrown,
                title = "Invite",
                subtitle = "Share referral link & track VIP referral bonuses",
                testTag = "menu_invite_friends",
                onClick = onOpenInvite
            )
        }

        item {
            AccountMenuTile(
                icon = Icons.Filled.Shield,
                accent = EmeraldGreen,
                title = "Security Center",
                subtitle = "Password, Withdrawal PIN & Authenticator 2FA",
                testTag = "menu_security_center",
                onClick = onOpenSecurity
            )
        }

        item {
            AccountMenuTile(
                icon = Icons.Filled.Devices,
                accent = AccentViolet,
                title = "Login Devices",
                subtitle = "Active sessions, locations & remote sign out",
                testTag = "menu_login_devices",
                onClick = onOpenDevices
            )
        }

        item {
            AccountMenuTile(
                icon = Icons.AutoMirrored.Filled.Logout,
                accent = RedAlert,
                title = "Logout",
                subtitle = "Sign out of this device",
                testTag = "menu_logout",
                onClick = { showLogoutDialog = true }
            )
        }

        item { Spacer(Modifier.height(14.dp)) }
    }

    if (showAvatarSheet) {
        AvatarPickerSheet(
            onDismiss = { showAvatarSheet = false },
            onSelectPreset = { key ->
                showAvatarSheet = false
                onSelectPresetAvatar(key)
            }
        )
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            uiState = uiState,
            onDismiss = { showEditProfileDialog = false },
            onSave = { name, phone, wa, tg, fb, dob ->
                onUpdateProfile(name, phone, wa, tg, fb, dob) {
                    showEditProfileDialog = false
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Sign Out of zivo?") },
            text = { Text("You can sign back in anytime with your email and password.") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedAlert, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_logout_button")
                ) {
                    Text("Logout")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun AccountMenuTile(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    GlassCard(onClick = onClick, modifier = Modifier.testTag(testTag)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AvatarPickerSheet(
    onDismiss: () -> Unit,
    onSelectPreset: (String) -> Unit
) {
    val presets = listOf(
        "preset:crown" to ("VIP Crown" to GoldCrown),
        "preset:bolt" to ("Electric" to ElectricBlue),
        "preset:diamond" to ("Diamond" to AccentVioletLight),
        "preset:shield" to ("Guardian" to EmeraldGreen),
        "preset:orbit" to ("Orbit" to Color(0xFFF472B6)),
        "preset:flame" to ("Blaze" to AmberAlert)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text("Choose Preset Avatar", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(6.dp))
            Text(
                "Select a zivo badge style for your account profile.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                presets.take(3).forEach { (key, meta) ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectPreset(key) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, meta.second.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ZivoAvatar(null, key, meta.first, sizeDp = 44)
                            Spacer(Modifier.height(6.dp))
                            Text(meta.first, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                presets.drop(3).forEach { (key, meta) ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectPreset(key) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, meta.second.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ZivoAvatar(null, key, meta.first, sizeDp = 44)
                            Spacer(Modifier.height(6.dp))
                            Text(meta.first, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@Composable
private fun EditProfileDialog(
    uiState: ZivoUiState,
    onDismiss: () -> Unit,
    onSave: (fullName: String, phone: String, wa: String?, tg: String?, fb: String?, dob: String?) -> Unit
) {
    var fullName by remember { mutableStateOf(uiState.profile.fullName) }
    var phone by remember { mutableStateOf(uiState.profile.phoneLocal) }
    var whatsapp by remember { mutableStateOf(uiState.profile.whatsapp.orEmpty()) }
    var telegram by remember { mutableStateOf(uiState.profile.telegram.orEmpty()) }
    var facebook by remember { mutableStateOf(uiState.profile.facebook.orEmpty()) }
    var dob by remember { mutableStateOf(uiState.profile.dateOfBirth.orEmpty()) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text("Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ZivoTextField(
                    value = fullName,
                    onValueChange = { fullName = it; localError = null },
                    label = "Full Name"
                )
                ZivoTextField(
                    value = phone,
                    onValueChange = { phone = it.filter(Char::isDigit).take(10); localError = null },
                    label = "Pakistan Mobile (+92, 10 digits)",
                    placeholder = "3001234567",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                ZivoTextField(
                    value = whatsapp,
                    onValueChange = { whatsapp = it },
                    label = "WhatsApp"
                )
                ZivoTextField(
                    value = telegram,
                    onValueChange = { telegram = it },
                    label = "Telegram"
                )
                ZivoTextField(
                    value = facebook,
                    onValueChange = { facebook = it },
                    label = "Facebook"
                )
                ZivoTextField(
                    value = dob,
                    onValueChange = { dob = it },
                    label = "Date of Birth (YYYY-MM-DD)",
                    placeholder = "1998-05-14"
                )
                if (!localError.isNullOrBlank()) {
                    Text(localError!!, color = RedAlert, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        fullName.trim().length < 2 -> localError = "Enter your full name"
                        !DateFormatter.isValidSignupLocal10(phone) -> localError = "Phone must be 10 local digits starting with 3"
                        else -> onSave(fullName.trim(), phone, whatsapp, telegram, facebook, dob)
                    }
                },
                enabled = !uiState.isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
