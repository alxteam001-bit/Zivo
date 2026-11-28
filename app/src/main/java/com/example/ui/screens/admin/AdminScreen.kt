package com.example.ui.screens.admin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminEarningPoint
import com.example.data.model.AppSettings
import com.example.data.model.WithdrawalRecord
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.utils.CurrencyUtils
import com.example.viewmodel.ZivoUiState

private enum class AdminTab(val label: String) {
    OVERVIEW("Overview"),
    USERS("Users"),
    WITHDRAWALS("Withdrawals"),
    DEPOSITS("Deposits"),
    PLANS_LIMITS("Plans & Limits"),
    SECURITY("Security")
}

@Composable
fun AdminScreen(
    uiState: ZivoUiState,
    onLoadAdmin: () -> Unit,
    onReviewWithdrawal: (id: String, decision: String, notes: String?) -> Unit,
    onSavePlan: (existingId: String?, name: String, pricePaisa: Long, commissionPercent: Double, isActive: Boolean, onDone: () -> Unit) -> Unit,
    onSaveSettings: (AppSettings) -> Unit,
    onOpenPassword: () -> Unit,
    onOpenTotp: () -> Unit,
    onOpenDevices: () -> Unit,
    onLogout: () -> Unit
) {
    LaunchedEffect(Unit) { onLoadAdmin() }

    var activeTab by remember { mutableStateOf(AdminTab.OVERVIEW) }
    var rejectTarget by remember { mutableStateOf<WithdrawalRecord?>(null) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ZivoTopBar(
            title = "zivo Admin",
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

        ScrollableTabRow(
            selectedTabIndex = activeTab.ordinal,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = GoldCrown,
            edgePadding = 12.dp
        ) {
            AdminTab.entries.forEach { tab ->
                val pendingCount = uiState.adminPendingWithdrawals.count { it.status.equals("pending", ignoreCase = true) }
                Tab(
                    selected = tab == activeTab,
                    onClick = { activeTab = tab },
                    text = {
                        val badge = if (tab == AdminTab.WITHDRAWALS && pendingCount > 0) " ($pendingCount)" else ""
                        Text(
                            "${tab.label}$badge",
                            color = if (tab == activeTab) GoldCrown else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }
        }

        when (activeTab) {
            AdminTab.OVERVIEW -> AdminOverviewTab(uiState)
            AdminTab.USERS -> AdminUsersTab(uiState.adminUsers)
            AdminTab.WITHDRAWALS -> AdminWithdrawalsTab(
                withdrawals = uiState.adminPendingWithdrawals,
                isLoading = uiState.isLoading,
                onApprove = { onReviewWithdrawal(it.id, "approve", null) },
                onRejectClick = { rejectTarget = it }
            )
            AdminTab.DEPOSITS -> AdminDepositsTab(uiState.adminDeposits)
            AdminTab.PLANS_LIMITS -> AdminPlansAndLimitsTab(
                plans = uiState.adminPlans,
                settings = uiState.appSettings,
                isLoading = uiState.isLoading,
                onSavePlan = onSavePlan,
                onSaveSettings = onSaveSettings
            )
            AdminTab.SECURITY -> AdminSecurityTab(
                uiState = uiState,
                onOpenPassword = onOpenPassword,
                onOpenTotp = onOpenTotp,
                onOpenDevices = onOpenDevices,
                onLogoutClick = { showLogoutDialog = true }
            )
        }
    }

    rejectTarget?.let { wd ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    colors = ButtonDefaults.buttonColors(containerColor = RedAlert, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_reject_withdrawal")
                ) {
                    Text("Reject & Refund")
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Sign Out of Admin?") },
            text = { Text("You can sign back in anytime.") },
            confirmButton = {
                Button(
                    onClick = { showLogoutDialog = false; onLogout() },
                    colors = ButtonDefaults.buttonColors(containerColor = RedAlert, contentColor = Color.White)
                ) {
                    Text("Logout")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminSecurityTab(
    uiState: ZivoUiState,
    onOpenPassword: () -> Unit,
    onOpenTotp: () -> Unit,
    onOpenDevices: () -> Unit,
    onLogoutClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassCard {
            Text("Admin Session", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(uiState.userEmail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        GlassCard(onClick = onOpenPassword) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Password, contentDescription = null, tint = AccentViolet)
                Spacer(Modifier.width(12.dp))
                Text("Change Admin Password", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.ChevronRight, contentDescription = null)
            }
        }
        GlassCard(onClick = onOpenTotp) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = EmeraldSoft)
                Spacer(Modifier.width(12.dp))
                Text("Authenticator 2FA", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusBadge(if (uiState.hasVerifiedTotp) "active" else "pending")
            }
        }
        GlassCard(onClick = onOpenDevices) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(12.dp))
                Text("Login Devices", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.ChevronRight, contentDescription = null)
            }
        }
        Button(
            onClick = onLogoutClick,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = RedAlert, contentColor = Color.White)
        ) {
            Text("Logout", fontWeight = FontWeight.Bold)
        }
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
            AdminKpiCard("Total Users", ov.totalUsers.toString(), ElectricBlueDark, Modifier.weight(1f))
            AdminKpiCard("System Balance", CurrencyUtils.formatPkrCompact(ov.systemBalancePaisa), GoldCrown, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AdminKpiCard("Total Deposits", CurrencyUtils.formatPkrCompact(ov.totalDepositsPaisa), EmeraldSoft, Modifier.weight(1f))
            AdminKpiCard("Total Withdrawals", CurrencyUtils.formatPkrCompact(ov.totalWithdrawalsPaisa), AmberAlert, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AdminKpiCard("Pending Deposits", ov.pendingDepositsCount.toString(), AccentViolet, Modifier.weight(1f))
            AdminKpiCard("Pending Withdrawals", ov.pendingWithdrawalsCount.toString(), RedAlert, Modifier.weight(1f))
        }

        GlassCard {
            Text("14-Day Earnings Analytics", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendDot("Direct Plan Sales", AccentVioletLight)
                LegendDot("Referral Split", EmeraldGreen)
            }
            Spacer(Modifier.height(14.dp))

            if (uiState.adminEarnings.isEmpty()) {
                Text("No earnings timeline entries yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                EarningsBarChart(points = uiState.adminEarnings)
                Spacer(Modifier.height(10.dp))
                val totalDirect = uiState.adminEarnings.sumOf { it.directSalesPaisa }
                val totalRef = uiState.adminEarnings.sumOf { it.referralSplitPaisa }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Direct: ${CurrencyUtils.formatPkrCompact(totalDirect)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = AccentViolet
                    )
                    Text(
                        "Referral: ${CurrencyUtils.formatPkrCompact(totalRef)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldSoft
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

            if (refH > 0f) {
                drawRoundRect(
                    color = EmeraldGreen,
                    topLeft = Offset(x, size.height - refH),
                    size = Size(barWidth, refH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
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
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AdminKpiCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
            color = accent,
            fontWeight = FontWeight.Bold
        )
    }
}
