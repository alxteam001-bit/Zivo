package com.example.ui.screens.deposit

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.utils.CurrencyUtils
import com.example.viewmodel.ZivoUiState

@Composable
fun DepositScreen(
    uiState: ZivoUiState,
    onBack: () -> Unit,
    onOpenDepositHistory: () -> Unit,
    onBeginDeposit: (Long) -> Unit,
    onCheckStatusNow: () -> Unit,
    onClearActiveDeposit: () -> Unit,
    onCopyMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var amountInput by remember { mutableStateOf("") }
    var checkoutLaunchError by remember { mutableStateOf<String?>(null) }

    val minPaisa = uiState.appSettings.minDepositPaisa
    val maxPaisa = uiState.appSettings.maxDepositPaisa
    val amountPaisa = CurrencyUtils.pkrInputToPaisa(amountInput)
    val isAmountValid = amountPaisa != null && amountPaisa in minPaisa..maxPaisa
    val depositsEnabled = uiState.appSettings.depositsEnabled
    val toolbarColor = MaterialTheme.colorScheme.surface.toArgb()

    LaunchedEffect(uiState.activeDepositOrder?.paymentUrl) {
        val url = uiState.activeDepositOrder?.paymentUrl
        if (!url.isNullOrBlank()) {
            checkoutLaunchError = launchCustomTabCheckout(context, url, toolbarColor)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        ZivoTopBar(
            title = "Deposit Funds",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = onOpenDepositHistory,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("deposit_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = stringResource(R.string.cd_deposit_history),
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
            if (!depositsEnabled) {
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
                            "Deposits are temporarily paused by administration.",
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
                    Text("Deposit Amount (PKR)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ElectricBlue.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Min ${CurrencyUtils.formatPkr(minPaisa, showDecimals = false)}",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                ZivoTextField(
                    value = amountInput,
                    onValueChange = { input ->
                        amountInput = input.filter { it.isDigit() || it == '.' }
                    },
                    label = "Enter PKR Amount",
                    placeholder = "e.g. 1000",
                    leadingIcon = Icons.Filled.AccountBalanceWallet,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = amountInput.isNotEmpty() && !isAmountValid,
                    supportingText = if (amountInput.isNotEmpty() && !isAmountValid) {
                        "Must be between ${CurrencyUtils.formatPkr(minPaisa, false)} and ${CurrencyUtils.formatPkr(maxPaisa, false)}"
                    } else null,
                    modifier = Modifier.testTag("deposit_amount_input")
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(500L, 1000L, 2500L, 5000L).forEach { quick ->
                        OutlinedButton(
                            onClick = { amountInput = quick.toString() },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Text("Rs $quick", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            Button(
                onClick = {
                    checkoutLaunchError = null
                    amountPaisa?.let { onBeginDeposit(it) }
                },
                enabled = depositsEnabled && isAmountValid && !uiState.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("deposit_pay_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = Color.White)
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    val payLabel = amountPaisa?.let { CurrencyUtils.formatPkr(it, showDecimals = false) } ?: "Rs 0"
                    Text("Pay $payLabel", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            if (!checkoutLaunchError.isNullOrBlank()) {
                GlassCard(borderColor = RedAlert.copy(alpha = 0.5f)) {
                    Text(checkoutLaunchError!!, style = MaterialTheme.typography.bodyMedium, color = RedAlert)
                }
            }

            uiState.activeDepositOrder?.let { order ->
                val status = (uiState.activeDepositStatus ?: "pending").lowercase()
                val isFinalSuccess = status in setOf("approved", "successful", "completed")
                val isFinalFailed = status in setOf("rejected", "canceled", "cancelled", "failed", "expired")
                GlassCard(borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Deposit Order", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        StatusBadge(status)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        CurrencyUtils.formatPkr(order.amountPaisa),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.secondary
                    )
                    if (order.displayId.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        CopyableChip(
                            label = "Order: ${order.displayId}",
                            valueToCopy = order.displayId,
                            onCopied = onCopyMessage
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        when {
                            isFinalSuccess -> {
                                Text(
                                    "Deposit credited to your wallet!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = EmeraldSoft
                                )
                            }
                            isFinalFailed -> {
                                Text(
                                    "Order ended with status: ${status.uppercase()}. No funds were added.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = RedAlert
                                )
                            }
                            else -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = AmberAlert,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Waiting for payment confirmation...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!order.paymentUrl.isNullOrBlank() && !isFinalSuccess && !isFinalFailed) {
                            Button(
                                onClick = {
                                    checkoutLaunchError = launchCustomTabCheckout(context, order.paymentUrl, toolbarColor)
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlueDark, contentColor = Color.White)
                            ) {
                                Text("Open Checkout", fontWeight = FontWeight.Bold)
                            }
                        } else if (!isFinalSuccess && !isFinalFailed) {
                            OutlinedButton(
                                onClick = onCheckStatusNow,
                                modifier = Modifier.weight(1f).height(48.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                            ) {
                                Text("Check Status", color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                        OutlinedButton(
                            onClick = onClearActiveDeposit,
                            modifier = Modifier.weight(1f).height(48.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text("Close", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

private fun launchCustomTabCheckout(context: Context, url: String, toolbarColorArgb: Int): String? {
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            putExtras(Bundle().apply {
                putBinder("android.support.customtabs.extra.SESSION", null)
                putInt("android.support.customtabs.extra.TOOLBAR_COLOR", toolbarColorArgb)
            })
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        null
    }.getOrElse {
        "Unable to open payment browser. Please verify a browser is installed and retry."
    }
}
