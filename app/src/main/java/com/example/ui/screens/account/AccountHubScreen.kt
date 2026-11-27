package com.example.ui.screens.account

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
import com.example.viewmodel.ZivoUiState

@Composable
fun AccountHubScreen(
    uiState: ZivoUiState,
    onCopyMessage: (String) -> Unit,
    onRefreshAvatar: () -> Unit,
    onSelectPresetAvatar: (String) -> Unit,
    onUploadAvatar: (Uri) -> Unit,
    onUpdateProfile: (phone: String, whatsapp: String?, telegram: String?, facebook: String?, dob: String?, onDone: () -> Unit) -> Unit,
    onOpenInvite: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenAdmin: () -> Unit,
    onLogout: () -> Unit
) {
    LaunchedEffect(uiState.profile.avatarKey) {
        onRefreshAvatar()
    }

    var showAvatarSheet by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            uri?.let {
                showAvatarSheet = false
                onUploadAvatar(it)
            }
        }
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpaceNavy),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("My Account", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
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
                            Icon(Icons.Filled.CameraAlt, contentDescription = "Change avatar", tint = TextPrimary, modifier = Modifier.size(12.dp))
                        }
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.profile.fullName.ifBlank { "zivo Member" },
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = uiState.userEmail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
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
            AccountMenuTile(
                icon = Icons.Filled.CardGiftcard,
                accent = GoldCrown,
                title = "Invite / Refer Friends",
                subtitle = "Earn referral commissions on VIP upgrades",
                testTag = "menu_invite_friends",
                onClick = onOpenInvite
            )
        }

        item {
            AccountMenuTile(
                icon = Icons.Filled.Edit,
                accent = ElectricBlue,
                title = "Edit Profile",
                subtitle = "Phone, WhatsApp, Telegram, Facebook & DOB",
                testTag = "menu_edit_profile",
                onClick = { showEditProfileDialog = true }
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
                accent = AccentVioletLight,
                title = "Login Devices",
                subtitle = "Inspect active sessions & revoke access",
                testTag = "menu_login_devices",
                onClick = onOpenDevices
            )
        }

        if (uiState.isAdmin) {
            item {
                AccountMenuTile(
                    icon = Icons.Filled.AdminPanelSettings,
                    accent = GoldCrown,
                    title = "Admin Panel",
                    subtitle = "Withdrawals review, platform settings & earnings",
                    testTag = "menu_admin_panel",
                    onClick = onOpenAdmin
                )
            }
        }

        item {
            AccountMenuTile(
                icon = Icons.Filled.Logout,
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
            },
            onPickFromGallery = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            uiState = uiState,
            onDismiss = { showEditProfileDialog = false },
            onSave = { phone, wa, tg, fb, dob ->
                onUpdateProfile(phone, wa, tg, fb, dob) {
                    showEditProfileDialog = false
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = DarkCardNavy,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Sign Out of zivo?") },
            text = { Text("You can sign back in anytime with your email and password.") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedAlert, contentColor = TextPrimary),
                    modifier = Modifier.testTag("confirm_logout_button")
                ) {
                    Text("Logout")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel", color = TextSecondary)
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
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TextMuted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AvatarPickerSheet(
    onDismiss: () -> Unit,
    onSelectPreset: (String) -> Unit,
    onPickFromGallery: () -> Unit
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
        containerColor = DarkCardNavy,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text("Choose Avatar", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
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
                        color = ElevatedNavy,
                        border = BorderStroke(1.dp, meta.second.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ZivoAvatar(null, key, meta.first, sizeDp = 44)
                            Spacer(Modifier.height(6.dp))
                            Text(meta.first, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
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
                        color = ElevatedNavy,
                        border = BorderStroke(1.dp, meta.second.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ZivoAvatar(null, key, meta.first, sizeDp = 44)
                            Spacer(Modifier.height(6.dp))
                            Text(meta.first, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = onPickFromGallery,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("upload_avatar_photo_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = TextPrimary)
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Upload Photo to zivi-avatars", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun EditProfileDialog(
    uiState: ZivoUiState,
    onDismiss: () -> Unit,
    onSave: (phone: String, wa: String?, tg: String?, fb: String?, dob: String?) -> Unit
) {
    var phone by remember { mutableStateOf(uiState.profile.phoneLocal) }
    var whatsapp by remember { mutableStateOf(uiState.profile.whatsapp.orEmpty()) }
    var telegram by remember { mutableStateOf(uiState.profile.telegram.orEmpty()) }
    var facebook by remember { mutableStateOf(uiState.profile.facebook.orEmpty()) }
    var dob by remember { mutableStateOf(uiState.profile.dateOfBirth.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkCardNavy,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text("Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ZivoTextField(
                    value = phone,
                    onValueChange = { phone = it.filter(Char::isDigit).take(11) },
                    label = "Phone",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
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
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(phone, whatsapp, telegram, facebook, dob) },
                enabled = !uiState.isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = TextPrimary)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
