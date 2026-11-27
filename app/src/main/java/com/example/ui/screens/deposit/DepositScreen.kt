package com.example.ui.screens.deposit

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.utils.CurrencyUtils
import com.example.viewmodel.ZivoUiState

@Composable
fun DepositScreen(
    uiState: ZivoUiState,
    onBack: () -> Unit,
    onBeginDeposit: (Long, String) -> Unit,
    onClearActiveDeposit: () -> Unit,
    onCopyMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var amountInput by remember { mutableStateOf("") }
    var selectedMethod by remember { mutableStateOf("cryptoeze") }
    var showCheckoutWebView by remember { mutableStateOf(false) }

    val minPaisa = uiState.appSettings.minDepositPaisa
    val maxPaisa = uiState.appSettings.maxDepositPaisa
    val amountPaisa = CurrencyUtils.pkrInputToPaisa(amountInput)
    val isAmountValid = amountPaisa != null && amountPaisa in minPaisa..maxPaisa
    val depositsEnabled = uiState.appSettings.depositsEnabled

    LaunchedEffect(uiState.activeDepositOrder?.paymentUrl) {
        if (!uiState.activeDepositOrder?.paymentUrl.isNullOrBlank()) {
            showCheckoutWebView = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpaceNavy)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        ZivoTopBar(title = "Deposit Funds", onBack = onBack)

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
                            color = TextPrimary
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
                    Text("Deposit Amount (PKR)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ElectricBlue.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Min ${CurrencyUtils.formatPkr(minPaisa, showDecimals = false)}",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricBlue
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
                                .height(40.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GlassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = ElevatedNavy,
                                contentColor = TextPrimary
                            )
                        ) {
                            Text("Rs $quick", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            GlassCard {
                Text("Payment Gateway", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AccentViolet.copy(alpha = 0.16f),
                    border = BorderStroke(1.2.dp, AccentVioletLight.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = GoldCrown)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("CryptoEze Instant Pay", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "Generates 18-digit order ID with live approval sync",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        RadioButton(
                            selected = selectedMethod == "cryptoeze",
                            onClick = { selectedMethod = "cryptoeze" },
                            colors = RadioButtonDefaults.colors(selectedColor = AccentVioletLight)
                        )
                    }
                }
            }

            Button(
                onClick = { amountPaisa?.let { onBeginDeposit(it, selectedMethod) } },
                enabled = depositsEnabled && isAmountValid && !uiState.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("deposit_pay_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet, contentColor = TextPrimary)
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = TextPrimary, strokeWidth = 2.dp)
                } else {
                    val payLabel = amountPaisa?.let { CurrencyUtils.formatPkr(it, showDecimals = false) } ?: "Rs 0"
                    Text("Pay $payLabel", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            uiState.activeDepositOrder?.let { order ->
                val status = uiState.activeDepositStatus ?: "pending"
                GlassCard(borderColor = ElectricBlue.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Active Deposit Order", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        StatusBadge(status)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        CurrencyUtils.formatPkr(order.amountPaisa),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = ElectricBlue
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
                        if (status == "pending") {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = AmberAlert,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Auto-polling CryptoEze status every 5s...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        } else {
                            Text(
                                if (status == "approved") "Deposit credited to your wallet!" else "Deposit was rejected.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (status == "approved") EmeraldGreen else RedAlert
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!order.paymentUrl.isNullOrBlank() && status == "pending") {
                            Button(
                                onClick = { showCheckoutWebView = true },
                                modifier = Modifier.weight(1f).height(46.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = DeepSpaceNavy)
                            ) {
                                Text("Open Checkout", fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = onClearActiveDeposit,
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Text("Done", color = TextPrimary)
                        }
                    }
                }
            }
        }
    }

    val paymentUrl = uiState.activeDepositOrder?.paymentUrl
    if (showCheckoutWebView && !paymentUrl.isNullOrBlank()) {
        CryptoEzeWebViewDialog(
            url = paymentUrl,
            onDismiss = { showCheckoutWebView = false }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun CryptoEzeWebViewDialog(
    url: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            containerColor = DeepSpaceNavy,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DarkCardNavy)
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("CryptoEze Checkout", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Row {
                        IconButton(onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        }) {
                            Icon(Icons.Filled.OpenInBrowser, contentDescription = "Open in browser", tint = ElectricBlue)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Close checkout", tint = TextPrimary)
                        }
                    }
                }
            }
        ) { padding ->
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                return false
                            }
                        }
                        loadUrl(url)
                    }
                }
            )
        }
    }
}
