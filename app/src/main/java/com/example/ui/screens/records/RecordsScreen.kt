package com.example.ui.screens.records

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.RecordItem
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.utils.CurrencyUtils
import com.example.utils.DateFormatter
import com.example.viewmodel.ZivoUiState

enum class RecordFilter(val label: String) {
    ALL("All"),
    DEPOSITS("Deposits"),
    WITHDRAWALS("Withdrawals"),
    COMMISSIONS("Commissions")
}

@Composable
fun RecordsScreen(
    uiState: ZivoUiState,
    initialFilter: RecordFilter = RecordFilter.ALL,
    onRefresh: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedFilter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var detailRecord by remember { mutableStateOf<RecordItem?>(null) }

    val filteredRecords = remember(
        selectedFilter,
        uiState.deposits,
        uiState.withdrawals,
        uiState.commissions
    ) {
        val list = when (selectedFilter) {
            RecordFilter.ALL -> {
                uiState.deposits.map { RecordItem.Deposit(it) } +
                    uiState.withdrawals.map { RecordItem.Withdrawal(it) } +
                    uiState.commissions.map { RecordItem.Commission(it) }
            }
            RecordFilter.DEPOSITS -> uiState.deposits.map { RecordItem.Deposit(it) }
            RecordFilter.WITHDRAWALS -> uiState.withdrawals.map { RecordItem.Withdrawal(it) }
            RecordFilter.COMMISSIONS -> uiState.commissions.map { RecordItem.Commission(it) }
        }
        list.sortedByDescending { DateFormatter.parseIsoMillis(it.createdAt) ?: 0L }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpaceNavy)
    ) {
        ZivoTopBar(
            title = "My Records",
            actions = {
                IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh records", tint = TextSecondary)
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RecordFilter.entries.forEach { filter ->
                val selected = filter == selectedFilter
                FilterChip(
                    selected = selected,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentViolet,
                        selectedLabelColor = TextPrimary,
                        containerColor = DarkCardNavy,
                        labelColor = TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = GlassBorder,
                        selectedBorderColor = AccentVioletLight
                    ),
                    modifier = Modifier.testTag("filter_tab_${filter.name.lowercase()}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filteredRecords.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.ReceiptLong,
                        title = "No ${selectedFilter.label} Found",
                        subtitle = "Your transaction history will appear here with 18-digit tracking IDs."
                    )
                }
            } else {
                items(filteredRecords, key = { "${it::class.simpleName}-${it.id}" }) { item ->
                    RecordCard(
                        item = item,
                        onCopy = onShowMessage,
                        onTap = { detailRecord = item }
                    )
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    detailRecord?.let { rec ->
        RecordDetailDialog(
            item = rec,
            onCopy = onShowMessage,
            onDismiss = { detailRecord = null }
        )
    }
}

@Composable
private fun RecordCard(
    item: RecordItem,
    onCopy: (String) -> Unit,
    onTap: () -> Unit
) {
    val (title, methodTag, status) = when (item) {
        is RecordItem.Deposit -> Triple("Deposit", item.record.paymentMethod.uppercase(), item.record.status)
        is RecordItem.Withdrawal -> Triple("Withdrawal", "PAYOUT", item.record.status)
        is RecordItem.Commission -> Triple("Referral Commission", "BONUS", "approved")
    }

    GlassCard(onClick = onTap, modifier = Modifier.testTag("record_card_${item.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AccentViolet.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, AccentVioletLight.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = methodTag,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentVioletLight
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            StatusBadge(status)
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = CurrencyUtils.formatPkr(item.amountPaisa),
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = if (item is RecordItem.Withdrawal) AmberAlert else EmeraldGreen,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = DateFormatter.formatKarachiDateTime(item.createdAt),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }

        Spacer(Modifier.height(10.dp))

        CopyableChip(
            label = "ID: ${item.displayId.ifBlank { item.id.take(18) }}",
            valueToCopy = item.displayId.ifBlank { item.id },
            onCopied = onCopy
        )
    }
}

@Composable
private fun RecordDetailDialog(
    item: RecordItem,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkCardNavy,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            val label = when (item) {
                is RecordItem.Deposit -> "Deposit Details"
                is RecordItem.Withdrawal -> "Withdrawal Details"
                is RecordItem.Commission -> "Commission Details"
            }
            Text(label)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DetailRow("Amount", CurrencyUtils.formatPkr(item.amountPaisa))
                DetailRow("Timestamp", DateFormatter.formatKarachiDateTime(item.createdAt))
                DetailRow("Display ID", DateFormatter.formatDisplayIdGrouped(item.displayId))

                when (item) {
                    is RecordItem.Deposit -> {
                        DetailRow("Status", item.record.status.uppercase())
                        DetailRow("Method", item.record.paymentMethod.uppercase())
                        item.record.cryptoezeOrderId?.let { DetailRow("CryptoEze Order", it) }
                        item.record.gatewayReference?.let { DetailRow("Gateway Ref", it) }
                    }
                    is RecordItem.Withdrawal -> {
                        DetailRow("Status", item.record.status.uppercase())
                        item.record.notes?.let { DetailRow("Notes", it) }
                    }
                    is RecordItem.Commission -> {
                        DetailRow("Referee ID", item.record.refereeId)
                    }
                }

                CopyableChip(
                    label = "Copy Full ID",
                    valueToCopy = item.displayId.ifBlank { item.id },
                    onCopied = onCopy
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = ElectricBlue)
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = TextPrimary
        )
    }
}
