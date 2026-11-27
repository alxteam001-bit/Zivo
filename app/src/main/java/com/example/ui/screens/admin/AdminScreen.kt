package com.example.ui.screens.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminEarningPoint
import com.example.data.model.AppSettings
import com.example.data.model.WithdrawalRecord
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.utils.CurrencyUtils
import com.example.utils.DateFormatter
import com.example.viewmodel.ZivoUiState

private enum class AdminTab(val label: String) {
    OVERVIEW("Overview"),
    WITHDRAWALS("Withdrawals"),
    SETTINGS("Settings")
}

@Composable
fun AdminScreen(
    uiState: ZivoUiState,
    onBack: () -> Unit,
    onLoadAdmin: () -> Unit,
    onReviewWithdrawal: (id: String, decision: String, notes: String?) -> Unit,
    onSaveSettings: (AppSettings) -> Unit
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) { onLoadAdmin() }

    var activeTab by remember { mutableStateOf(AdminTab.OVERVIEW) }
    var rejectTarget by remember { mutableStateOf<WithdrawalRecord?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpaceNavy)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        ZivoTopBar(
            title = "Admin Panel",
            onBack = onBack,
            actions = {
                IconButton(onClick = onLoadAdmin, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh admin", tint = GoldCrown)
                }
            }
        )

        if (!uiState.isAdmin) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Filled.Lock,
                    title = "Admin Access Restricted",
                    subtitle = "Your account does not hold the admin role."
                )
            }
            return
        }

        TabRow(
            selectedTabIndex = activeTab.ordinal,
            containerColor = DarkCardNavy,
            contentColor = GoldCrown
        ) {
            AdminTab.entries.forEach { tab ->
                Tab(
                    selected = tab == activeTab,
                    onClick = { activeTab = tab },
                    text = {
                        val badge = if (tab == AdminTab.WITHDRAWALS && uiState.adminPendingWithdrawals.isNotEmpty()) {
                            " (${uiState.adminPendingWithdrawals.size})"
                        } else ""
                        Text("${tab.label}$badge", color = if (tab == activeTab) GoldCrown else TextSecondary)
                    }
                )
            }
        }

        when (activeTab) {
            AdminTab.OVERVIEW -> AdminOverviewTab(uiState)
            AdminTab.WITHDRAWALS -> AdminWithdrawalsTab(
                withdrawals = uiState.adminPendingWithdrawals,
                isLoading = uiState.isLoading,
                onApprove = { onReviewWithdrawal(it.id, "approve", null) },
                onRejectClick = { rejectTarget = it }
            )
            AdminTab.SETTINGS -> AdminSettingsTab(
                settings = uiState.appSettings,
                isLoading = uiState.isLoading,
                onSave = onSaveSettings
            )
        }
    }

    rejectTarget?.let { wd ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            containerColor = DarkCardNavy,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Reject Withdrawal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Rejecting ${CurrencyUtils.formatPkr(wd.amountPaisa)} will immediately refund the balance to the user."
                    )
                    ZivoTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = "Rejection Reason",
                        placeholder = "e.g. Invalid CNIC or wallet mismatch"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = wd.id
                        rejectTarget = null
                        onReviewWithdrawal(id, "reject", reason.ifBlank { "Rejected by admin" })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedAlert, contentColor = TextPrimary),
                    modifier = Modifier.testTag("confirm_reject_withdrawal")
                ) {
                    Text("Reject & Refund")
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun AdminOverviewTab(uiState: ZivoUiState) {
    val ov = uiState.adminOverview
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AdminKpiCard("Total Users", ov.totalUsers.toString(), ElectricBlue, Modifier.weight(1f))
            AdminKpiCard("System Balance", CurrencyUtils.formatPkrCompact(ov.systemBalancePaisa), GoldCrown, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AdminKpiCard("Total Deposits", CurrencyUtils.formatPkrCompact(ov.totalDepositsPaisa), EmeraldGreen, Modifier.weight(1f))
            AdminKpiCard("Total Withdrawals", CurrencyUtils.formatPkrCompact(ov.totalWithdrawalsPaisa), AmberAlert, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AdminKpiCard("Pending Deposits", ov.pendingDepositsCount.toString(), AccentVioletLight, Modifier.weight(1f))
            AdminKpiCard("Pending Withdrawals", ov.pendingWithdrawalsCount.toString(), RedAlert, Modifier.weight(1f))
        }

        GlassCard {
            Text("14-Day Earnings Analytics", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendDot("Direct Plan Sales", AccentVioletLight)
                LegendDot("Referral Split", EmeraldGreen)
            }
            Spacer(Modifier.height(14.dp))

            if (uiState.adminEarnings.isEmpty()) {
                Text("No earnings timeline entries yet.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            } else {
                EarningsBarChart(points = uiState.adminEarnings)
                Spacer(Modifier.height(10.dp))
                val totalDirect = uiState.adminEarnings.sumOf { it.directSalesPaisa }
                val totalRef = uiState.adminEarnings.sumOf { it.referralSplitPaisa }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Direct: ${CurrencyUtils.formatPkrCompact(totalDirect)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = AccentVioletLight
                    )
                    Text(
                        "Referral: ${CurrencyUtils.formatPkrCompact(totalRef)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun EarningsBarChart(points: List<AdminEarningPoint>) {
    val maxVal = remember(points) {
        points.maxOfOrNull { maxOf(it.totalPaisa, it.directSalesPaisa + it.referralSplitPaisa) }
            ?.coerceAtLeast(1L) ?: 1L
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
    ) {
        val count = points.size.coerceAtLeast(1)
        val slotWidth = size.width / count
        val barWidth = (slotWidth * 0.56f).coerceAtLeast(6f)
        val maxH = size.height - 12f

        points.forEachIndexed { idx, pt ->
            val x = idx * slotWidth + (slotWidth - barWidth) / 2f
            val directH = (pt.directSalesPaisa.toFloat() / maxVal.toFloat()) * maxH
            val refH = (pt.referralSplitPaisa.toFloat() / maxVal.toFloat()) * maxH

            // Referral bottom segment
            if (refH > 0f) {
                drawRoundRect(
                    color = EmeraldGreen,
                    topLeft = Offset(x, size.height - refH),
                    size = Size(barWidth, refH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
            // Direct plan sales stacked on top
            if (directH > 0f) {
                drawRoundRect(
                    color = AccentVioletLight,
                    topLeft = Offset(x, size.height - refH - directH),
                    size = Size(barWidth, directH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
    }
}

@Composable
private fun AdminKpiCard(
    title: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(6.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
            color = accent,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun AdminWithdrawalsTab(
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
                    title = "No Pending Withdrawals",
                    subtitle = "All payout requests have been reviewed."
                )
            }
        } else {
            items(withdrawals, key = { it.id }) { wd ->
                GlassCard(borderColor = AmberAlert.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                wd.userFullName ?: "User ${wd.userId.take(8)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                "ID: ${wd.userDisplayId ?: wd.displayId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Text(
                            CurrencyUtils.formatPkr(wd.amountPaisa),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = GoldCrown
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${wd.walletProvider?.uppercase().orEmpty()} • ${wd.walletAccountName.orEmpty()} (${wd.walletAccountNumber.orEmpty()})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ElectricBlue
                    )
                    if (!wd.walletCnic.isNullOrBlank()) {
                        Text(
                            "CNIC: ${DateFormatter.formatCnic(wd.walletCnic)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                    Text(
                        DateFormatter.formatKarachiDateTime(wd.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )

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

@Composable
private fun AdminSettingsTab(
    settings: AppSettings,
    isLoading: Boolean,
    onSave: (AppSettings) -> Unit
) {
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
                Text("Deposits Enabled", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Switch(checked = depositsEnabled, onCheckedChange = { depositsEnabled = it })
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Withdrawals Enabled", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Switch(checked = withdrawalsEnabled, onCheckedChange = { withdrawalsEnabled = it })
            }
        }

        GlassCard {
            Text("Transaction Limits (PKR)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(10.dp))
            ZivoTextField(
                value = minDep,
                onValueChange = { minDep = it.filter(Char::isDigit) },
                label = "Min Deposit (PKR)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Spacer(Modifier.height(10.dp))
            ZivoTextField(
                value = maxDep,
                onValueChange = { maxDep = it.filter(Char::isDigit) },
                label = "Max Deposit (PKR)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Spacer(Modifier.height(10.dp))
            ZivoTextField(
                value = minWd,
                onValueChange = { minWd = it.filter(Char::isDigit) },
                label = "Min Withdrawal (PKR)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Spacer(Modifier.height(10.dp))
            ZivoTextField(
                value = maxWd,
                onValueChange = { maxWd = it.filter(Char::isDigit) },
                label = "Max Withdrawal (PKR)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }

        Button(
            onClick = {
                onSave(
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
            colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = TextPrimary)
        ) {
            Text("Save Settings", fontWeight = FontWeight.Bold)
        }
    }
}
