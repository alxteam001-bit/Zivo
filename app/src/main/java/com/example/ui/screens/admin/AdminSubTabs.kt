package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.utils.CurrencyUtils
import com.example.utils.DateFormatter
import com.example.viewmodel.ZivoUiState

@Composable
fun AdminUsersTab(users: List<AdminUserSummary>) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(users, query) {
        if (query.isBlank()) users else {
            val q = query.trim().lowercase()
            users.filter {
                it.fullName.lowercase().contains(q) ||
                    it.displayId.lowercase().contains(q) ||
                    it.phoneLocal.contains(q)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            ZivoTextField(
                value = query,
                onValueChange = { query = it },
                label = "Search Users",
                placeholder = "Name, 10-digit ID, or mobile",
                leadingIcon = Icons.Filled.Search
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.PeopleOutline,
                        title = "No Users Found",
                        subtitle = "Registered member accounts will appear here."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { u ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(u.fullName.ifBlank { "Member" }, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    "ID ${u.displayId} • +92${u.phoneLocal}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                CurrencyUtils.formatPkr(u.balancePaisa, false),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = EmeraldSoft,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Plan: ${u.activePlanName ?: "None"} (${u.purchasedPlansCount}x) • Referrals: ${u.referralCount} (${CurrencyUtils.formatPkr(u.commissionEarnedPaisa, false)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            "Deposits: ${CurrencyUtils.formatPkr(u.totalDepositsPaisa, false)} • Withdrawals: ${CurrencyUtils.formatPkr(u.totalWithdrawalsPaisa, false)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminWithdrawalsTab(
    withdrawals: List<WithdrawalRecord>,
    isLoading: Boolean,
    onApprove: (WithdrawalRecord) -> Unit,
    onRejectClick: (WithdrawalRecord) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (withdrawals.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.DoneAll,
                    title = "No Withdrawals Recorded",
                    subtitle = "User payout requests will appear here."
                )
            }
        } else {
            items(withdrawals, key = { it.id }) { wd ->
                val isPending = wd.status.equals("pending", ignoreCase = true)
                GlassCard(borderColor = if (isPending) AmberAlert.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                wd.userFullName ?: "Member ${wd.userDisplayId ?: ""}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "User ID: ${wd.userDisplayId ?: "—"} • Order: ${wd.displayId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                CurrencyUtils.formatPkr(wd.amountPaisa),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = GoldCrown,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            StatusBadge(wd.status)
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${wd.walletProvider?.uppercase().orEmpty()} • ${wd.walletAccountName.orEmpty()} (${wd.walletAccountNumber.orEmpty()})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    if (!wd.walletCnic.isNullOrBlank()) {
                        Text(
                            "CNIC: ${DateFormatter.formatCnic(wd.walletCnic)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        DateFormatter.formatKarachiDateTime(wd.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (isPending) {
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onApprove(wd) },
                                enabled = !isLoading,
                                modifier = Modifier.weight(1f).height(46.dp).testTag("admin_approve_${wd.id}"),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen, contentColor = DeepSpaceNavy)
                            ) {
                                Text("Approve", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onRejectClick(wd) },
                                enabled = !isLoading,
                                modifier = Modifier.weight(1f).height(46.dp).testTag("admin_reject_${wd.id}"),
                                border = BorderStroke(1.dp, RedAlert.copy(alpha = 0.6f))
                            ) {
                                Text("Reject", color = RedAlert, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminDepositsTab(deposits: List<DepositRecord>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (deposits.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.AccountBalance,
                    title = "No Deposits Recorded",
                    subtitle = "All user CryptoEze deposits appear here."
                )
            }
        } else {
            items(deposits, key = { it.id }) { d ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                CurrencyUtils.formatPkr(d.amountPaisa),
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = EmeraldSoft,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Order: ${d.displayId}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            d.cryptoezeOrderId?.let {
                                Text("CryptoEze ID: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            d.gatewayReference?.let {
                                Text("Gateway Ref: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            StatusBadge(d.status)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                DateFormatter.formatKarachiShortDate(d.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPlansAndLimitsTab(
    plans: List<VipPlan>,
    settings: AppSettings,
    isLoading: Boolean,
    onSavePlan: (existingId: String?, name: String, pricePaisa: Long, commissionPercent: Double, isActive: Boolean, onDone: () -> Unit) -> Unit,
    onSaveSettings: (AppSettings) -> Unit
) {
    var editingPlan by remember { mutableStateOf<VipPlan?>(null) }
    var showCreatePlanDialog by remember { mutableStateOf(false) }

    var depositsEnabled by remember(settings) { mutableStateOf(settings.depositsEnabled) }
    var withdrawalsEnabled by remember(settings) { mutableStateOf(settings.withdrawalsEnabled) }
    var minDep by remember(settings) { mutableStateOf((settings.minDepositPaisa / 100L).toString()) }
    var maxDep by remember(settings) { mutableStateOf((settings.maxDepositPaisa / 100L).toString()) }
    var minWd by remember(settings) { mutableStateOf((settings.minWithdrawalPaisa / 100L).toString()) }
    var maxWd by remember(settings) { mutableStateOf((settings.maxWithdrawalPaisa / 100L).toString()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("VIP Plans (${plans.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                TextButton(onClick = { editingPlan = null; showCreatePlanDialog = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Plan")
                }
            }
            Spacer(Modifier.height(8.dp))
            plans.forEach { p ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "${CurrencyUtils.formatPkr(p.pricePaisa, false)} • ${p.commissionPercent}% Ref Bonus",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    StatusBadge(if (p.isActive) "active" else "inactive")
                    IconButton(onClick = { editingPlan = p; showCreatePlanDialog = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit plan", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Deposits Enabled", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Switch(checked = depositsEnabled, onCheckedChange = { depositsEnabled = it })
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Withdrawals Enabled", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Switch(checked = withdrawalsEnabled, onCheckedChange = { withdrawalsEnabled = it })
            }
        }

        GlassCard {
            Text("Transaction Limits (PKR)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(10.dp))
            ZivoTextField(value = minDep, onValueChange = { minDep = it.filter(Char::isDigit) }, label = "Min Deposit (PKR)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Spacer(Modifier.height(10.dp))
            ZivoTextField(value = maxDep, onValueChange = { maxDep = it.filter(Char::isDigit) }, label = "Max Deposit (PKR)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Spacer(Modifier.height(10.dp))
            ZivoTextField(value = minWd, onValueChange = { minWd = it.filter(Char::isDigit) }, label = "Min Withdrawal (PKR)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Spacer(Modifier.height(10.dp))
            ZivoTextField(value = maxWd, onValueChange = { maxWd = it.filter(Char::isDigit) }, label = "Max Withdrawal (PKR)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        }

        Button(
            onClick = {
                onSaveSettings(
                    settings.copy(
                        depositsEnabled = depositsEnabled,
                        withdrawalsEnabled = withdrawalsEnabled,
                        minDepositPaisa = (minDep.toLongOrNull() ?: 500L) * 100L,
                        maxDepositPaisa = (maxDep.toLongOrNull() ?: 100000L) * 100L,
                        minWithdrawalPaisa = (minWd.toLongOrNull() ?: 500L) * 100L,
                        maxWithdrawalPaisa = (maxWd.toLongOrNull() ?: 50000L) * 100L
                    )
                )
            },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("admin_save_settings_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
        ) {
            Text("Save Limits & Switches", fontWeight = FontWeight.Bold)
        }
    }

    if (showCreatePlanDialog) {
        AdminPlanEditorDialog(
            existing = editingPlan,
            isLoading = isLoading,
            onDismiss = { showCreatePlanDialog = false },
            onSave = { name, pricePaisa, commPct, active ->
                onSavePlan(editingPlan?.id, name, pricePaisa, commPct, active) {
                    showCreatePlanDialog = false
                }
            }
        )
    }
}

@Composable
private fun AdminPlanEditorDialog(
    existing: VipPlan?,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, pricePaisa: Long, commPercent: Double, isActive: Boolean) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var pricePkr by remember(existing) { mutableStateOf(existing?.let { (it.pricePaisa / 100L).toString() }.orEmpty()) }
    var commission by remember(existing) { mutableStateOf(existing?.commissionPercent?.toString().orEmpty()) }
    var isActive by remember(existing) { mutableStateOf(existing?.isActive ?: true) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (existing == null) "Create VIP Plan" else "Edit VIP Plan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ZivoTextField(value = name, onValueChange = { name = it; err = null }, label = "Plan Name")
                ZivoTextField(
                    value = pricePkr,
                    onValueChange = { pricePkr = it.filter(Char::isDigit); err = null },
                    label = "Price (PKR)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                ZivoTextField(
                    value = commission,
                    onValueChange = { commission = it.filter { c -> c.isDigit() || c == '.' }; err = null },
                    label = "Referral Commission (%)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Plan Active", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
                if (!err.isNullOrBlank()) Text(err!!, color = RedAlert, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pkrVal = pricePkr.toLongOrNull()
                    val commVal = commission.toDoubleOrNull()
                    when {
                        name.trim().isEmpty() -> err = "Enter plan name"
                        pkrVal == null || pkrVal <= 0L -> err = "Enter valid PKR price"
                        commVal == null || commVal < 0.0 -> err = "Enter valid commission %"
                        else -> onSave(name.trim(), pkrVal * 100L, commVal, isActive)
                    }
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
            ) {
                Text("Save Plan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
