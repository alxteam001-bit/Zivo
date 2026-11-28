package com.example.ui.screens.records

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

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
            .background(MaterialTheme.colorScheme.background)
    ) {
        ZivoTopBar(
            title = "My Records",
            onBack = onBack,
            actions = {
                IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh records", tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        selectedLabelColor = Color.White,
                        containerColor = MaterialTheme.colorScheme.surface,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outline,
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
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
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
        is RecordItem.Deposit -> Triple("Deposit", "DEPOSIT", item.record.status)
        is RecordItem.Withdrawal -> Triple("Withdrawal", "PAYOUT", item.record.status)
        is RecordItem.Commission -> Triple("Referral Commission", "BONUS", "approved")
    }

    val trackingDisplayId = item.displayId.takeIf { it.isNotBlank() }

    GlassCard(onClick = onTap, modifier = Modifier.testTag("record_card_${trackingDisplayId ?: item.createdAt.orEmpty()}")) {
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
                        color = AccentViolet
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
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
                color = if (item is RecordItem.Withdrawal) AmberAlert else EmeraldSoft,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = DateFormatter.formatKarachiDateTime(item.createdAt),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (trackingDisplayId != null) {
            Spacer(Modifier.height(10.dp))
            CopyableChip(
                label = if (item is RecordItem.Commission) "Member ID: $trackingDisplayId" else "ID: $trackingDisplayId",
                valueToCopy = trackingDisplayId,
                onCopied = onCopy
            )
        }
    }
}

@Composable
private fun RecordDetailDialog(
    item: RecordItem,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val trackingDisplayId = item.displayId.takeIf { it.isNotBlank() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
                if (trackingDisplayId != null) {
                    DetailRow(
                        label = if (item is RecordItem.Commission) "Member ID" else "Order ID",
                        value = DateFormatter.formatDisplayIdGrouped(trackingDisplayId)
                    )
                }

                when (item) {
                    is RecordItem.Deposit -> {
                        DetailRow("Status", item.record.status.uppercase())
                    }
                    is RecordItem.Withdrawal -> {
                        DetailRow("Status", item.record.status.uppercase())
                        item.record.notes?.let { DetailRow("Notes", it) }
                    }
                    is RecordItem.Commission -> {
                        DetailRow("Source", "VIP Referral Commission")
                    }
                }

                if (trackingDisplayId != null) {
                    CopyableChip(
                        label = "Copy ID",
                        valueToCopy = trackingDisplayId,
                        onCopied = onCopy
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = MaterialTheme.colorScheme.secondary)
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
