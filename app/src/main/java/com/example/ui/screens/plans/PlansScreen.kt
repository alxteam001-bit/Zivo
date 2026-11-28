package com.example.ui.screens.plans

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.VipPlan
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ZivoTopBar
import com.example.ui.theme.*
import com.example.utils.CurrencyUtils
import com.example.viewmodel.ZivoUiState

@Composable
fun PlansScreen(
    uiState: ZivoUiState,
    onRefresh: () -> Unit,
    onPurchasePlan: (VipPlan) -> Unit
) {
    var selectedPlanForConfirm by remember { mutableStateOf<VipPlan?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ZivoTopBar(
            title = "VIP Plans",
            actions = {
                IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh plans", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Wallet Balance", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            CurrencyUtils.formatPkr(uiState.walletSnapshot.balancePaisa),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = EmeraldSoft,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (uiState.plans.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.WorkspacePremium,
                        title = "No Active VIP Plans",
                        subtitle = "Tap refresh to load available zivo VIP tiers."
                    )
                }
            } else {
                items(uiState.plans, key = { it.id }) { plan ->
                    val isCurrent = uiState.walletSnapshot.activePlanId == plan.id ||
                        uiState.walletSnapshot.activePlanName.equals(plan.name, ignoreCase = true)

                    PlanCard(
                        plan = plan,
                        isCurrent = isCurrent,
                        isLoading = uiState.isLoading,
                        onPurchaseClick = { selectedPlanForConfirm = plan }
                    )
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }

    selectedPlanForConfirm?.let { plan ->
        val insufficient = uiState.walletSnapshot.balancePaisa < plan.pricePaisa
        AlertDialog(
            onDismissRequest = { selectedPlanForConfirm = null },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Activate ${plan.name}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${CurrencyUtils.formatPkr(plan.pricePaisa)} will be deducted from your zivo wallet balance."
                    )
                    Text(
                        "Available balance: ${CurrencyUtils.formatPkr(uiState.walletSnapshot.balancePaisa)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (insufficient) RedAlert else EmeraldSoft
                    )
                    if (insufficient) {
                        Text(
                            "Insufficient balance. Please deposit funds first.",
                            color = RedAlert,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedPlanForConfirm = null
                        onPurchasePlan(plan)
                    },
                    enabled = !insufficient && !uiState.isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_purchase_plan_button")
                ) {
                    Text("Confirm Purchase")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedPlanForConfirm = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun PlanCard(
    plan: VipPlan,
    isCurrent: Boolean,
    isLoading: Boolean,
    onPurchaseClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.2.dp,
            if (isCurrent) GoldCrown.copy(alpha = 0.75f) else AccentViolet.copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = GoldCrown)
                    Spacer(Modifier.width(8.dp))
                    Text(plan.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                }

                if (isCurrent) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = EmeraldGreen.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, EmeraldGreen.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Active",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldSoft,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = CurrencyUtils.formatPkr(plan.pricePaisa, showDecimals = false),
                style = MaterialTheme.typography.displayLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.secondary
            )

            if (plan.validityDays != null || plan.dailyRatePaisa != null) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    plan.validityDays?.let { days ->
                        PlanFeatureChip("$days Days Validity")
                    }
                    plan.dailyRatePaisa?.let { rate ->
                        PlanFeatureChip("Daily: ${CurrencyUtils.formatPkr(rate, showDecimals = false)}")
                    }
                }
            }

            if (!plan.description.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(plan.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = onPurchaseClick,
                enabled = !isLoading && !isCurrent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("purchase_plan_${plan.id}"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCurrent) EmeraldGreen.copy(alpha = 0.22f) else AccentViolet,
                    contentColor = Color.White
                )
            ) {
                if (isCurrent) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldSoft, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Active Plan", color = EmeraldSoft, fontWeight = FontWeight.Bold)
                } else {
                    Text("Purchase Plan", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PlanFeatureChip(text: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
