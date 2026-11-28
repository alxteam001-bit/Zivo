package com.example.ui.screens.withdrawal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PayoutWallet
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.utils.CurrencyUtils
import com.example.utils.DateFormatter
import com.example.viewmodel.ZivoUiState

@Composable
fun WithdrawalScreen(
    uiState: ZivoUiState,
    onBack: () -> Unit,
    onOpenWithdrawalHistory: () -> Unit,
    onSaveWallet: (existingId: String?, provider: String, title: String, number: String, cnic: String, onDone: () -> Unit) -> Unit,
    onSubmitWithdrawal: (amountPaisa: Long, walletId: String, pin: String, onSuccess: () -> Unit) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedWalletId by remember(uiState.payoutWallets) {
        mutableStateOf(uiState.payoutWallets.firstOrNull()?.id.orEmpty())
    }
    var amountInput by remember { mutableStateOf("") }
    var showWalletModal by remember { mutableStateOf(false) }
    var editingWallet by remember { mutableStateOf<PayoutWallet?>(null) }
    var showPinSheet by remember { mutableStateOf(false) }
    var showMaskedDetails by remember { mutableStateOf(false) }

    val selectedWallet = uiState.payoutWallets.firstOrNull { it.id == selectedWalletId }
    val selectedWalletNeedsCnic = selectedWallet != null &&
        selectedWallet.cnic.filter(Char::isDigit).length != 13

    val minPaisa = uiState.appSettings.minWithdrawalPaisa
    val maxPaisa = uiState.appSettings.maxWithdrawalPaisa
    val balancePaisa = uiState.walletSnapshot.balancePaisa
    val amountPaisa = CurrencyUtils.pkrInputToPaisa(amountInput)
    val isAmountValid = amountPaisa != null && amountPaisa in minPaisa..maxPaisa && amountPaisa <= balancePaisa
    val withdrawalsEnabled = uiState.appSettings.withdrawalsEnabled

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        ZivoTopBar(
            title = "Withdraw Funds",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = onOpenWithdrawalHistory,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("withdrawal_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = stringResource(R.string.cd_withdrawal_history),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!withdrawalsEnabled) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RedAlert.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, RedAlert.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.PauseCircle, contentDescription = null, tint = RedAlert)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Withdrawals are currently paused by administration.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Available Balance", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        CurrencyUtils.formatPkr(balancePaisa),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = EmeraldSoft
                    )
                }
                Spacer(Modifier.height(12.dp))
                ZivoTextField(
                    value = amountInput,
                    onValueChange = { input -> amountInput = input.filter { it.isDigit() || it == '.' } },
                    label = "Withdrawal Amount (PKR)",
                    placeholder = "e.g. 1000",
                    leadingIcon = Icons.Filled.Payments,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = amountInput.isNotEmpty() && !isAmountValid,
                    supportingText = when {
                        amountPaisa != null && amountPaisa > balancePaisa -> "Exceeds available balance"
                        amountInput.isNotEmpty() && !isAmountValid ->
                            "Allowed range: ${CurrencyUtils.formatPkr(minPaisa, false)} – ${CurrencyUtils.formatPkr(maxPaisa, false)}"
                        else -> "Min ${CurrencyUtils.formatPkr(minPaisa, false)} • Max ${CurrencyUtils.formatPkr(maxPaisa, false)}"
                    },
                    modifier = Modifier.testTag("withdraw_amount_input")
                )
            }

            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Payout Wallet", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uiState.payoutWallets.isNotEmpty()) {
                            IconButton(
                                onClick = { showMaskedDetails = !showMaskedDetails },
                                modifier = Modifier.size(48.dp).testTag("toggle_wallet_mask_button")
                            ) {
                                Icon(
                                    imageVector = if (showMaskedDetails) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = "Show or hide wallet details",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                editingWallet = null
                                showWalletModal = true
                            },
                            modifier = Modifier.testTag("add_payout_wallet_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add", color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }

                if (uiState.payoutWallets.isEmpty()) {
                    Text(
                        "Add an Easypaisa, JazzCash, or UPaisa payout wallet to withdraw funds.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        uiState.payoutWallets.forEach { wallet ->
                            val selected = wallet.id == selectedWalletId
                            val missingCnic = wallet.cnic.filter(Char::isDigit).length != 13
                            val (brandName, brandColor) = providerBrandStyle(wallet.provider)

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedWalletId = wallet.id },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) AccentViolet.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (missingCnic) RedAlert.copy(alpha = 0.7f)
                                    else if (selected) AccentViolet
                                    else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { selectedWalletId = wallet.id },
                                        colors = RadioButtonDefaults.colors(selectedColor = AccentViolet)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = brandColor.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, brandColor.copy(alpha = 0.45f))
                                            ) {
                                                Text(
                                                    text = brandName,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = brandColor,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                wallet.accountName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        val numberText = if (showMaskedDetails) wallet.accountNumber else DateFormatter.maskPhoneNumber(wallet.accountNumber)
                                        val cnicText = if (missingCnic) {
                                            "CNIC Missing — Edit Required"
                                        } else if (showMaskedDetails) {
                                            DateFormatter.formatCnic(wallet.cnic)
                                        } else {
                                            DateFormatter.maskCnic(wallet.cnic)
                                        }
                                        Text(
                                            "$numberText • $cnicText",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = if (missingCnic) RedAlert else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    // Wallets are editable, non-deletable
                                    IconButton(
                                        onClick = {
                                            editingWallet = wallet
                                            showWalletModal = true
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit payout wallet", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (selectedWalletNeedsCnic) {
                GlassCard(borderColor = RedAlert.copy(alpha = 0.6f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = RedAlert)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "This payout wallet is missing a valid 13-digit CNIC. Tap Edit on the wallet before withdrawing.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RedAlert,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Button(
                onClick = { showPinSheet = true },
                enabled = withdrawalsEnabled && isAmountValid && selectedWalletId.isNotBlank() && !selectedWalletNeedsCnic && !uiState.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("withdraw_submit_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
            ) {
                Text("Verify PIN & Withdraw", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showWalletModal) {
        AddEditWalletModal(
            existing = editingWallet,
            isLoading = uiState.isLoading,
            onDismiss = { showWalletModal = false },
            onSave = { provider, title, number, cnic ->
                onSaveWallet(editingWallet?.id, provider, title, number, cnic) {
                    showWalletModal = false
                }
            }
        )
    }

    if (showPinSheet) {
        val targetAmount = amountPaisa ?: 0L
        PinPadBottomSheet(
            title = "Enter Withdrawal PIN",
            subtitle = "Confirm payout of ${CurrencyUtils.formatPkr(targetAmount)}",
            pinLockStatus = uiState.pinLockStatus,
            isLoading = uiState.isLoading,
            errorMessage = uiState.errorMessage,
            onDismiss = { showPinSheet = false },
            onPinComplete = { pin ->
                onSubmitWithdrawal(targetAmount, selectedWalletId, pin) {
                    showPinSheet = false
                    amountInput = ""
                }
            }
        )
    }
}

private fun providerBrandStyle(provider: String): Pair<String, Color> {
    return when (provider.lowercase()) {
        "easypaisa" -> "Easypaisa" to Color(0xFF10B981)
        "jazzcash" -> "JazzCash" to Color(0xFFEF4444)
        else -> "UPaisa" to Color(0xFFF59E0B)
    }
}

@Composable
fun AddEditWalletModal(
    existing: PayoutWallet?,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSave: (provider: String, title: String, number: String, cnic: String) -> Unit
) {
    val providers = listOf("easypaisa", "jazzcash", "upaisa")
    var provider by remember(existing) { mutableStateOf(existing?.provider ?: "easypaisa") }
    var accountName by remember(existing) { mutableStateOf(existing?.accountName ?: "") }
    var accountNumber by remember(existing) { mutableStateOf(existing?.accountNumber ?: "") }
    var cnicDigits by remember(existing) { mutableStateOf(existing?.cnic?.filter(Char::isDigit).orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text(if (existing == null) "Add Payout Wallet" else "Edit Payout Wallet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    providers.forEach { p ->
                        val selected = provider.equals(p, ignoreCase = true)
                        val (label, color) = providerBrandStyle(p)
                        FilterChip(
                            selected = selected,
                            onClick = { provider = p },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = color.copy(alpha = 0.22f),
                                selectedLabelColor = color
                            )
                        )
                    }
                }

                ZivoTextField(
                    value = accountName,
                    onValueChange = { accountName = it; validationError = null },
                    label = "Account Title",
                    modifier = Modifier.testTag("wallet_title_input")
                )

                ZivoTextField(
                    value = accountNumber,
                    onValueChange = { accountNumber = it.filter(Char::isDigit).take(11); validationError = null },
                    label = "Account Number (03XXXXXXXXX)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.testTag("wallet_number_input")
                )

                ZivoTextField(
                    value = DateFormatter.formatCnic(cnicDigits),
                    onValueChange = { input ->
                        cnicDigits = input.filter(Char::isDigit).take(13)
                        validationError = null
                    },
                    label = "CNIC (XXXXX-XXXXXXX-X)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.testTag("wallet_cnic_input")
                )

                if (!validationError.isNullOrBlank()) {
                    Text(validationError!!, style = MaterialTheme.typography.bodyMedium, color = RedAlert)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        accountName.trim().length < 2 ->
                            validationError = "Enter valid account title"
                        !DateFormatter.isValidPakistanMobile11(accountNumber) ->
                            validationError = "Account number must be 11 digits starting with 03"
                        cnicDigits.length != 13 ->
                            validationError = "CNIC must be 13 digits (XXXXX-XXXXXXX-X)"
                        else -> onSave(provider, accountName.trim(), accountNumber, cnicDigits)
                    }
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White),
                modifier = Modifier.testTag("save_wallet_button")
            ) {
                Text(if (existing == null) "Save Wallet" else "Update Wallet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
