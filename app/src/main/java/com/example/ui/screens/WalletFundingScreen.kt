package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.TransactionType
import com.example.ui.SmartLinkViewModel
import com.example.ui.components.QrCodeCard
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.BlueAccent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters

@Composable
fun WalletFundingScreen(
    viewModel: SmartLinkViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val hideBalance by viewModel.hideBalance.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val activeUser = user ?: return
    val virtualAccount = remember(activeUser.uid) { viewModel.getVirtualAccount(activeUser) }

    var fundingTab by remember { mutableIntStateOf(0) } // 0 = Bank Transfer, 1 = Debit Card
    var amountInput by remember { mutableStateOf("5000") }
    var cardNumber by remember { mutableStateOf("") }
    var cardExpiry by remember { mutableStateOf("") }
    var cardCvv by remember { mutableStateOf("") }
    var showAccountQr by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fundingHistory = remember(transactions) {
        transactions.filter { it.type == TransactionType.WALLET_FUNDING }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("wallet_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text("Naira Wallet & Funding", style = MaterialTheme.typography.titleLarge)
                }
                IconButton(
                    onClick = { viewModel.refreshData() },
                    modifier = Modifier.testTag("wallet_refresh_balance_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Sync Wallet Balance")
                }
            }
        }

        // Wallet Balance & Dedicated Virtual Account Hero Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = NavyDeep,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(NavyDeep, NavyPrimary, BlueAccent)))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                            Text(
                                text = "AVAILABLE WALLET BALANCE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.toggleBalanceVisibility() },
                            modifier = Modifier.testTag("wallet_toggle_visibility")
                        ) {
                            Icon(
                                imageVector = if (hideBalance) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Toggle Wallet Balance Visibility",
                                tint = Color.White
                            )
                        }
                    }

                    Text(
                        text = if (hideBalance) "₦ •••••••" else Formatters.formatNaira(activeUser.walletBalance, true),
                        fontFamily = FontFamily.SansSerif,
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("wallet_screen_balance")
                    )

                    HorizontalDivider(color = Color.White.copy(alpha = 0.2f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.AccountBalance, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(16.dp))
                            Text(
                                text = "DEDICATED VIRTUAL ACCOUNT",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Surface(
                            color = EmeraldSuccess.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = virtualAccount.bankName,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = virtualAccount.accountNumber,
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = virtualAccount.accountName,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "Virtual Account", virtualAccount.accountNumber)
                                viewModel.postMessage("Copied ${virtualAccount.bankName} account ${virtualAccount.accountNumber}")
                            },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_virtual_account_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy NUBAN")
                        }
                        OutlinedButton(
                            onClick = { showAccountQr = true },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("show_virtual_account_qr_button")
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Account QR")
                        }
                    }
                }
            }
        }

        // Funding Mode Tabs
        item {
            TabRow(
                selectedTabIndex = fundingTab,
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
            ) {
                Tab(
                    selected = fundingTab == 0,
                    onClick = { fundingTab = 0; errorMsg = null },
                    text = { Text("Instant Bank Top-Up") },
                    modifier = Modifier.testTag("fund_tab_bank")
                )
                Tab(
                    selected = fundingTab == 1,
                    onClick = { fundingTab = 1; errorMsg = null },
                    text = { Text("Debit Card") },
                    modifier = Modifier.testTag("fund_tab_card")
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = {
                            amountInput = Formatters.filterDigits(it, 7)
                            errorMsg = null
                        },
                        label = { Text("Amount to Fund (₦)") },
                        supportingText = { Text("Numbers only • Minimum ₦100") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wallet_fund_amount_input")
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("1000", "5000", "10000", "25000", "50000").forEach { preset ->
                            FilterChip(
                                selected = amountInput == preset,
                                onClick = { amountInput = preset },
                                label = { Text("₦$preset") },
                                modifier = Modifier.testTag("fund_preset_$preset")
                            )
                        }
                    }

                    if (fundingTab == 1) {
                        // Visual Debit Card Preview
                        val digits = cardNumber.filter { it.isDigit() }.take(16)
                        val displayNum = digits.padEnd(16, '•').chunked(4).joinToString(" ")
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF1E293B), NavyPrimary)))
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("DEBIT CARD PAYMENT", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                                    Icon(Icons.Default.CreditCard, contentDescription = null, tint = EmeraldSuccess)
                                }
                                Text(
                                    text = displayNum,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = activeUser.fullName.uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "EXP ${cardExpiry.ifBlank { "MM/YY" }}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = cardNumber,
                            onValueChange = {
                                cardNumber = Formatters.filterDigits(it, 16)
                                errorMsg = null
                            },
                            label = { Text("Card Number (16 digits)") },
                            placeholder = { Text("5399830000001234") },
                            supportingText = { Text("${cardNumber.length}/16 digits • Numbers only") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wallet_card_number_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = cardExpiry,
                                onValueChange = {
                                    cardExpiry = Formatters.formatExpiryInput(it, cardExpiry)
                                    errorMsg = null
                                },
                                label = { Text("Expiry (MM/YY)") },
                                placeholder = { Text("08/28") },
                                supportingText = { Text("4 digits (MM/YY)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wallet_card_expiry_input")
                            )
                            OutlinedTextField(
                                value = cardCvv,
                                onValueChange = {
                                    cardCvv = Formatters.filterDigits(it, 3)
                                    errorMsg = null
                                },
                                label = { Text("CVV") },
                                placeholder = { Text("123") },
                                supportingText = { Text("${cardCvv.length}/3 digits") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wallet_card_cvv_input")
                            )
                        }
                    } else {
                        Text(
                            text = "Transfer exact Naira amount to your ${virtualAccount.bankName} NUBAN above, or confirm a simulated instant gateway deposit below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!errorMsg.isNullOrBlank()) {
                        Text(
                            text = errorMsg.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Button(
                        enabled = !isBusy,
                        onClick = {
                            errorMsg = null
                            val amt = amountInput.toDoubleOrNull() ?: 0.0
                            if (amt < 100.0) {
                                errorMsg = "Minimum wallet deposit is ₦100."
                                return@Button
                            }
                            if (fundingTab == 1) {
                                val cardCheck = Formatters.validateCardDetails(cardNumber, cardExpiry, cardCvv)
                                if (!cardCheck.valid) {
                                    errorMsg = cardCheck.error
                                    return@Button
                                }
                            }
                            val channel = if (fundingTab == 0) "PalmPay Virtual Account" else "Debit Card Gateway"
                            scope.launch {
                                viewModel.fundWallet(amt, channel)
                                    .onFailure { errorMsg = it.message }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("wallet_fund_submit_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (fundingTab == 0) "Confirm Bank Transfer Credit" else "Pay & Credit Wallet",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (fundingHistory.isNotEmpty()) {
            item {
                Text("Funding History", style = MaterialTheme.typography.titleMedium)
            }
            items(fundingHistory, key = { it.id }) { tx ->
                Card(
                    onClick = { viewModel.openReceipt(tx) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.serviceName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${tx.recipientDetails} • ${Formatters.formatDateTime(tx.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "+${Formatters.formatNaira(tx.amount, true)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = EmeraldSuccess,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showAccountQr) {
        Dialog(onDismissRequest = { showAccountQr = false }) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Dedicated Account QR", style = MaterialTheme.typography.titleLarge)
                    QrCodeCard(
                        payload = "BANK=${virtualAccount.bankName}|NUBAN=${virtualAccount.accountNumber}|NAME=${virtualAccount.accountName}",
                        size = 180.dp,
                        caption = "${virtualAccount.bankName} • ${virtualAccount.accountNumber}"
                    )
                    Button(
                        onClick = { showAccountQr = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}
