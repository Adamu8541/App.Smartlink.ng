package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiChatMessage
import com.example.ai.AiChatUiState
import com.example.ai.AiSuggestedAction
import com.example.ai.SmartLinkAiAgent
import com.example.model.ReconciliationOutcome
import com.example.model.ReconciliationReport
import com.example.model.ServiceItem
import com.example.ui.SmartLinkViewModel
import com.example.ui.components.SmartLinkFilterChip
import com.example.ui.components.copyToClipboard
import com.example.ui.components.openWhatsAppDesk
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters

@Composable
fun AiAssistantScreen(
    viewModel: SmartLinkViewModel,
    onOpenService: (ServiceItem) -> Unit,
    onOpenBills: (String, String) -> Unit,
    onOpenWalletFunding: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenLegal: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val messages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val uiState by viewModel.aiUiState.collectAsStateWithLifecycle()
    val isReconciling by viewModel.isReconciling.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var showReconcileDialog by remember { mutableStateOf(false) }
    var reconcileRefInput by remember { mutableStateOf("") }
    var reconcileAmountInput by remember { mutableStateOf("") }
    var showAdminDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val isGenerating = uiState is AiChatUiState.Loading || uiState is AiChatUiState.Streaming

    LaunchedEffect(messages.size, uiState) {
        val targetIndex = (messages.size - 1).coerceAtLeast(0)
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    val openAdminEmail: (String) -> Unit = { topic ->
        val userEmail = user?.email.orEmpty()
        val subject = Uri.encode("Smart Link NG Support / Reconciliation Request")
        val body = Uri.encode(
            buildString {
                appendLine("Hello Smart Link NG Admin,")
                appendLine()
                appendLine("Account Email: $userEmail")
                appendLine("Topic: $topic")
                appendLine()
                appendLine("Details:")
            }
        )
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${SmartLinkAiAgent.ADMIN_EMAIL}?subject=$subject&body=$body"))
        runCatching { context.startActivity(intent) }.onFailure {
            copyToClipboard(context, "Admin Email", SmartLinkAiAgent.ADMIN_EMAIL)
            viewModel.postMessage("No email app found. Copied ${SmartLinkAiAgent.ADMIN_EMAIL}.")
        }
    }

    val openAdminWhatsApp: (String) -> Unit = { topic ->
        val userEmail = user?.email.orEmpty()
        val fullTopic = if (userEmail.isNotBlank()) "$topic (Account: $userEmail)" else topic
        runCatching { openWhatsAppDesk(context, fullTopic) }.onFailure {
            copyToClipboard(context, "Admin WhatsApp", SmartLinkAiAgent.ADMIN_WHATSAPP_DISPLAY)
            viewModel.postMessage("Copied Admin WhatsApp number ${SmartLinkAiAgent.ADMIN_WHATSAPP_DISPLAY}.")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 2.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("ai_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Dashboard")
                    }
                    Surface(
                        color = NavyPrimary,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, GoldAccent),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Smart Link AI",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { showReconcileDialog = true },
                        modifier = Modifier.testTag("ai_reconcile_header_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = "Reconcile Payment or Transfer",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { showAdminDialog = true },
                        modifier = Modifier.testTag("ai_admin_header_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SupportAgent,
                            contentDescription = "Chat with Admin",
                            tint = EmeraldSuccess
                        )
                    }
                    if (messages.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.resetAiChat() },
                            modifier = Modifier.testTag("ai_reset_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Start New Chat"
                            )
                        }
                    }
                }
            }
        }

        // Chat Transcript Area
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && uiState is AiChatUiState.Idle) {
                item {
                    AiWelcomeChatStarter(
                        firstName = user?.fullName?.trim()?.split(Regex("\\s+"))?.firstOrNull().orEmpty().ifBlank { "there" },
                        onReconcileClick = { showReconcileDialog = true },
                        onAdminClick = { showAdminDialog = true },
                        onPromptClick = { prompt -> viewModel.sendAiMessage(prompt) }
                    )
                }
            }

            items(messages, key = { it.id }) { message ->
                AiMessageBubble(
                    message = message,
                    onActionClick = { action ->
                        when (action) {
                            is AiSuggestedAction.ReconcileTransfer -> {
                                reconcileRefInput = action.reference
                                reconcileAmountInput = ""
                                showReconcileDialog = true
                            }
                            AiSuggestedAction.ContactAdmin -> showAdminDialog = true
                            AiSuggestedAction.OpenWalletFunding -> onOpenWalletFunding()
                            is AiSuggestedAction.OpenBills -> onOpenBills(action.category, action.provider)
                            is AiSuggestedAction.OpenService -> onOpenService(viewModel.findServiceById(action.serviceId))
                            AiSuggestedAction.OpenHistory -> onOpenHistory()
                            AiSuggestedAction.OpenLegal -> onOpenLegal()
                        }
                    },
                    onAdminWhatsApp = { topic -> openAdminWhatsApp(topic) },
                    onAdminEmail = { topic -> openAdminEmail(topic) },
                    onCopyText = { label, value ->
                        copyToClipboard(context, label, value)
                        viewModel.postMessage("$label copied.")
                    }
                )
            }

            when (val state = uiState) {
                is AiChatUiState.Loading -> {
                    item(key = "ai_loading") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.widthIn(max = 320.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Thinking...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is AiChatUiState.Streaming -> {
                    item(key = "ai_streaming") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(
                                topStart = 16.dp,
                                topEnd = 16.dp,
                                bottomStart = 4.dp,
                                bottomEnd = 16.dp
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier.widthIn(max = 340.dp)
                        ) {
                            Text(
                                text = state.partialText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                is AiChatUiState.Error -> {
                    item(key = "ai_error") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { showAdminDialog = true },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Contact Admin")
                                    }
                                    TextButton(
                                        onClick = { viewModel.dismissAiError() },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }
                }

                AiChatUiState.Idle -> Unit
            }
        }

        // Quick Action Bar above text input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmartLinkFilterChip(
                selected = false,
                onClick = { showReconcileDialog = true },
                label = { Text("Reconcile Transfer") },
                leadingIcon = {
                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                modifier = Modifier.testTag("ai_quick_reconcile_chip")
            )
            SmartLinkFilterChip(
                selected = false,
                onClick = { showAdminDialog = true },
                label = { Text("Chat with Admin") },
                leadingIcon = {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                modifier = Modifier.testTag("ai_quick_admin_chip")
            )
            SmartLinkFilterChip(
                selected = false,
                onClick = { viewModel.sendAiMessage("Summarize my wallet balance and recent transactions") },
                label = { Text("Wallet Summary") },
                modifier = Modifier.testTag("ai_quick_wallet_chip")
            )
        }

        // Strictly Text-Only Input Composer (No uploads / attachments)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { if (it.length <= SmartLinkAiAgent.MAX_INPUT_CHARS) inputText = it },
                    placeholder = { Text("Ask Smart Link AI...") },
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank() && !isGenerating) {
                                val msg = inputText
                                inputText = ""
                                focusManager.clearFocus()
                                viewModel.sendAiMessage(msg)
                            }
                        }
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input")
                )

                Button(
                    enabled = inputText.isNotBlank() && !isGenerating,
                    onClick = {
                        val msg = inputText
                        inputText = ""
                        focusManager.clearFocus()
                        viewModel.sendAiMessage(msg)
                    },
                    contentPadding = PaddingValues(0.dp),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send Message"
                    )
                }
            }
        }
    }

    // Payment / Transfer Reconciliation Dialog
    if (showReconcileDialog) {
        AlertDialog(
            onDismissRequest = { if (!isReconciling) showReconcileDialog = false },
            icon = {
                Icon(Icons.Default.Sync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            title = { Text("Payment & Transfer Reconciliation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Sync your Naira wallet and cloud ledger to verify a bank transfer or trace a pending/failed transaction. Leave fields blank to run a full account sync.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = reconcileRefInput,
                        onValueChange = { reconcileRefInput = it },
                        label = { Text("Transaction Reference (Optional)") },
                        placeholder = { Text("e.g. SL-1748920 or bank session ID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reconcile_reference_input")
                    )
                    OutlinedTextField(
                        value = reconcileAmountInput,
                        onValueChange = { ch -> reconcileAmountInput = ch.filter { it.isDigit() || it == '.' } },
                        label = { Text("Transfer Amount in ₦ (Optional)") },
                        placeholder = { Text("e.g. 5000") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reconcile_amount_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isReconciling,
                    onClick = {
                        val amt = reconcileAmountInput.trim().toDoubleOrNull()
                        val ref = reconcileRefInput.trim().ifBlank { null }
                        showReconcileDialog = false
                        viewModel.runPaymentReconciliation(reference = ref, expectedAmount = amt, postToAiChat = true)
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("reconcile_confirm_button")
                ) {
                    if (isReconciling) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Syncing...")
                    } else {
                        Text("Reconcile Now")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isReconciling,
                    onClick = { showReconcileDialog = false },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Admin Contact Dialog (WhatsApp + Email)
    if (showAdminDialog) {
        AlertDialog(
            onDismissRequest = { showAdminDialog = false },
            icon = {
                Icon(Icons.Default.SupportAgent, contentDescription = null, tint = EmeraldSuccess)
            },
            title = { Text("Chat with Smart Link NG Admin") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Need manual transfer reconciliation, CAC/SCUML desk support, or help beyond AI knowledge? Reach an Admin directly:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AdminContactDetailsCard(
                        onWhatsAppClick = {
                            showAdminDialog = false
                            openAdminWhatsApp("General Support / Reconciliation")
                        },
                        onEmailClick = {
                            showAdminDialog = false
                            openAdminEmail("General Support / Reconciliation")
                        },
                        onCopyWhatsApp = {
                            copyToClipboard(context, "Admin WhatsApp", SmartLinkAiAgent.ADMIN_WHATSAPP_DISPLAY)
                            viewModel.postMessage("Admin WhatsApp number copied.")
                        },
                        onCopyEmail = {
                            copyToClipboard(context, "Admin Email", SmartLinkAiAgent.ADMIN_EMAIL)
                            viewModel.postMessage("Admin email address copied.")
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showAdminDialog = false },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun AiWelcomeChatStarter(
    firstName: String,
    onReconcileClick: () -> Unit,
    onAdminClick: () -> Unit,
    onPromptClick: (String) -> Unit
) {
    val starterPrompts = listOf(
        "I sent a transfer to my virtual account and haven't seen it yet",
        "Check my wallet balance and summarize my recent transactions",
        "How do I verify NIN, BVN, or CAC on Smart Link NG?",
        "I want to buy MTN SME data or pay an electricity bill",
        "I want to chat with Admin"
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Standard AI chat bubble greeting
        Surface(
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = 4.dp,
                bottomEnd = 16.dp
            ),
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Text(
                text = "Hello $firstName, I'm Smart Link AI.\n\nI can guide you through NIN/BVN/CAC services, VTU & electricity bills, reconcile transfers or payments against your cloud ledger, or connect you directly to Admin on WhatsApp or Email.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onReconcileClick,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Reconcile", maxLines = 1)
            }
            OutlinedButton(
                onClick = onAdminClick,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Default.SupportAgent, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Admin Desk", maxLines = 1)
            }
        }

        Spacer(Modifier.height(2.dp))

        Text(
            text = "Try asking:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        starterPrompts.forEach { prompt ->
            OutlinedButton(
                onClick = { onPromptClick(prompt) },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Text(
                    text = prompt,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun AiMessageBubble(
    message: AiChatMessage,
    onActionClick: (AiSuggestedAction) -> Unit,
    onAdminWhatsApp: (String) -> Unit,
    onAdminEmail: (String) -> Unit,
    onCopyText: (String, String) -> Unit
) {
    val alignment = if (message.isUser) Alignment.End else Alignment.Start
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = if (message.isUser) NavyPrimary else MaterialTheme.colorScheme.surface,
            contentColor = if (message.isUser) Color.White else MaterialTheme.colorScheme.onSurface,
            border = if (message.isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (message.isUser) 16.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 16.dp
            ),
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isUser) Color.White else MaterialTheme.colorScheme.onSurface
                )

                message.reconciliationReport?.let { report ->
                    ReconciliationSummaryCard(report = report)
                }
            }
        }

        if (!message.isUser && message.actions.isNotEmpty()) {
            val showAdminCard = message.actions.any { it is AiSuggestedAction.ContactAdmin }
            val navActions = message.actions.filterNot { it is AiSuggestedAction.ContactAdmin }

            if (navActions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    navActions.forEach { action ->
                        val (label, icon) = when (action) {
                            is AiSuggestedAction.ReconcileTransfer -> "Reconcile Payment" to Icons.Default.Sync
                            AiSuggestedAction.OpenWalletFunding -> "Open Wallet & VA" to Icons.Default.AccountBalanceWallet
                            is AiSuggestedAction.OpenBills -> "Open ${action.category}" to Icons.Default.AccountBalanceWallet
                            is AiSuggestedAction.OpenService -> action.label to Icons.Default.AutoAwesome
                            AiSuggestedAction.OpenHistory -> "View History" to Icons.Default.History
                            AiSuggestedAction.OpenLegal -> "Legal & NDPA" to Icons.Default.Gavel
                            AiSuggestedAction.ContactAdmin -> "Contact Admin" to Icons.Default.SupportAgent
                        }
                        OutlinedButton(
                            onClick = { onActionClick(action) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(label, maxLines = 1)
                        }
                    }
                }
            }

            if (showAdminCard) {
                AdminContactDetailsCard(
                    onWhatsAppClick = {
                        val ref = message.reconciliationReport?.queryReference?.takeIf { it.isNotBlank() }
                        onAdminWhatsApp(ref?.let { "Reconciliation Ref $it" } ?: "Admin Support Request")
                    },
                    onEmailClick = {
                        val ref = message.reconciliationReport?.queryReference?.takeIf { it.isNotBlank() }
                        onAdminEmail(ref?.let { "Reconciliation Ref $it" } ?: "Admin Support Request")
                    },
                    onCopyWhatsApp = { onCopyText("Admin WhatsApp", SmartLinkAiAgent.ADMIN_WHATSAPP_DISPLAY) },
                    onCopyEmail = { onCopyText("Admin Email", SmartLinkAiAgent.ADMIN_EMAIL) }
                )
            }
        }
    }
}

@Composable
private fun ReconciliationSummaryCard(report: ReconciliationReport) {
    val (badgeText, badgeColor) = when (report.outcome) {
        ReconciliationOutcome.BALANCE_CREDITED -> "WALLET CREDITED" to EmeraldSuccess
        ReconciliationOutcome.MATCHED_SUCCESS -> "VERIFIED" to EmeraldSuccess
        ReconciliationOutcome.PENDING_PROCESSING -> "PENDING" to AmberAccent
        ReconciliationOutcome.FAILED_OR_REVERSED -> "FAILED / REVERSED" to CrimsonError
        ReconciliationOutcome.NOT_FOUND_NEEDS_ADMIN -> "NOT FOUND • ESCALATE" to AmberAccent
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = badgeColor, modifier = Modifier.size(16.dp))
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor
                )
            }
            Text(
                text = "Balance: ${Formatters.formatNaira(report.previousBalance)} → ${Formatters.formatNaira(report.syncedBalance)}",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            report.matchedTransaction?.let { tx ->
                Text(
                    text = "Ref: ${tx.reference} • ${Formatters.formatNaira(tx.amount)} (${tx.status.name})",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AdminContactDetailsCard(
    onWhatsAppClick: () -> Unit,
    onEmailClick: () -> Unit,
    onCopyWhatsApp: () -> Unit,
    onCopyEmail: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.SupportAgent, contentDescription = null, tint = EmeraldSuccess)
                Text(
                    text = "Smart Link NG Admin Support",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("WhatsApp", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = SmartLinkAiAgent.ADMIN_WHATSAPP_DISPLAY,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(onClick = onCopyWhatsApp) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Admin WhatsApp")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Email", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = SmartLinkAiAgent.ADMIN_EMAIL,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onCopyEmail) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Admin Email")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onWhatsAppClick,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_whatsapp_button")
                ) {
                    Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onEmailClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_email_button")
                ) {
                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Email", maxLines = 1)
                }
            }
        }
    }
}
