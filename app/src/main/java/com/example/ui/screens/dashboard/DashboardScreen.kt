package com.example.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.RecordItem
import com.example.data.model.ZivoNotificationItem
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.utils.CurrencyUtils
import com.example.utils.DateFormatter
import com.example.viewmodel.ZivoUiState

@Composable
fun DashboardScreen(
    uiState: ZivoUiState,
    onRefresh: () -> Unit,
    onToggleBalance: () -> Unit,
    onNavigateDeposit: () -> Unit,
    onNavigateWithdraw: () -> Unit,
    onNavigatePlans: () -> Unit,
    onNavigateRecords: () -> Unit,
    onNavigateAccount: () -> Unit,
    onMarkNotificationsRead: () -> Unit
) {
    var showNotificationsSheet by remember { mutableStateOf(false) }

    val recentItems = remember(uiState.deposits, uiState.withdrawals, uiState.commissions) {
        val list = mutableListOf<RecordItem>()
        uiState.deposits.take(3).forEach { list.add(RecordItem.Deposit(it)) }
        uiState.withdrawals.take(3).forEach { list.add(RecordItem.Withdrawal(it)) }
        uiState.commissions.take(3).forEach { list.add(RecordItem.Commission(it)) }
        list.sortedByDescending { DateFormatter.parseIsoMillis(it.createdAt) ?: 0L }.take(5)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onNavigateAccount)
                        .padding(vertical = 2.dp)
                        .testTag("dashboard_profile_header")
                ) {
                    ZivoAvatar(
                        avatarUrl = uiState.avatarUrl,
                        avatarKey = uiState.profile.avatarKey,
                        fullName = uiState.profile.fullName,
                        sizeDp = 44
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ZivoLogoMark(18)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "zivo",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Text(
                            text = uiState.profile.fullName.ifBlank { uiState.userEmail },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dashboard_refresh_button")
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "Refresh",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box {
                        IconButton(
                            onClick = {
                                showNotificationsSheet = true
                                onMarkNotificationsRead()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("notifications_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = stringResource(R.string.cd_notifications),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        if (uiState.unreadNotifications > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 8.dp, end = 8.dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(RedAlert),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = uiState.unreadNotifications.coerceAtMost(9).toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!uiState.dashboardErrorMessage.isNullOrBlank()) {
            item {
                GlassCard(borderColor = RedAlert.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sync Failed", style = MaterialTheme.typography.titleMedium, color = RedAlert)
                            Text(
                                uiState.dashboardErrorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onRefresh) {
                            Text("Retry", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            BalanceCard(
                balancePaisa = uiState.walletSnapshot.balancePaisa,
                balanceVisible = uiState.balanceVisible,
                activePlanName = uiState.walletSnapshot.activePlanName,
                onToggleVisibility = onToggleBalance,
                onDepositClick = onNavigateDeposit,
                onWithdrawClick = onNavigateWithdraw
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    title = "Active VIP Plan",
                    value = uiState.walletSnapshot.activePlanName ?: "None",
                    icon = Icons.Filled.WorkspacePremium,
                    accent = GoldCrown,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    title = "Referral Earned",
                    value = if (uiState.balanceVisible) {
                        CurrencyUtils.formatPkr(
                            maxOf(
                                uiState.walletSnapshot.totalCommissionPaisa,
                                uiState.referralSummary.totalEarnedPaisa
                            ),
                            showDecimals = false
                        )
                    } else "Rs ••••",
                    icon = Icons.Filled.Diversity3,
                    accent = ElectricBlueDark,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (uiState.walletSnapshot.activePlanName == null) {
            item {
                GlassCard(
                    borderColor = AccentViolet.copy(alpha = 0.5f),
                    onClick = onNavigatePlans
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AccentViolet.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = GoldCrown)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Explore VIP Plans", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "Activate a membership plan from your wallet balance",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = AccentViolet)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Activity", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                TextButton(
                    onClick = onNavigateRecords,
                    modifier = Modifier.testTag("see_all_records_button")
                ) {
                    Text("See All", color = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        if (recentItems.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = "No Recent Transactions",
                    subtitle = "Deposit funds or activate a VIP plan to start tracking activity."
                )
            }
        } else {
            items(recentItems, key = { "${it::class.simpleName}-${it.id}" }) { item ->
                RecentActivityRow(item = item, onClick = onNavigateRecords)
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showNotificationsSheet) {
        NotificationsSheet(
            items = uiState.notifications,
            onDismiss = { showNotificationsSheet = false }
        )
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RecentActivityRow(item: RecordItem, onClick: () -> Unit) {
    val title: String
    val status: String
    val accent: Color
    val icon: ImageVector
    when (item) {
        is RecordItem.Deposit -> {
            title = "Deposit"
            status = item.record.status
            accent = EmeraldSoft
            icon = Icons.Filled.SouthWest
        }
        is RecordItem.Withdrawal -> {
            title = "Withdrawal"
            status = item.record.status
            accent = AmberAlert
            icon = Icons.Filled.NorthEast
        }
        is RecordItem.Commission -> {
            title = "Referral Commission"
            status = "approved"
            accent = ElectricBlueDark
            icon = Icons.Filled.CardGiftcard
        }
    }

    GlassCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    DateFormatter.formatKarachiDateTime(item.createdAt),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyUtils.formatPkr(item.amountPaisa, showDecimals = false),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                StatusBadge(status)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationsSheet(
    items: List<ZivoNotificationItem>,
    onDismiss: () -> Unit
) {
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
            Text("Activity Alerts", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(12.dp))
            if (items.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.NotificationsNone,
                    title = "All Caught Up",
                    subtitle = "Deposit credits, withdrawal decisions, and referral commissions appear here."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.heightIn(max = 380.dp)
                ) {
                    items(items, key = { it.id }) { n ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (n.isPositive) EmeraldGreen.copy(alpha = 0.35f) else RedAlert.copy(alpha = 0.35f)
                            )
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                Text(n.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.height(4.dp))
                                Text(n.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                                Text(n.timestamp, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
