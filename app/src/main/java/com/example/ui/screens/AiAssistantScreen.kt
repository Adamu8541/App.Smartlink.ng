package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.example.ui.components.copyToClipboard
import com.example.ui.components.openWhatsAppDesk
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BlueAccent
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val coroutineScope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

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
    val firstName = remember(user?.fullName) {
        user?.fullName?.trim()?.split(Regex("\\s+"))?.firstOrNull().orEmpty().ifBlank { "there" }
    }

    BackHandler(enabled = drawerState.isOpen) {
        coroutineScope.launch { drawerState.close() }
    }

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
        val intent = Intent(
            Intent.ACTION_SENDTO,
            Uri.parse("mailto:${SmartLinkAiAgent.ADMIN_EMAIL}?subject=$subject&body=$body")
        )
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

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AiNavigationDrawerSheet(
                hasMessages = messages.isNotEmpty(),
                onSelectChat = {
                    coroutineScope.launch { drawerState.close() }
                },
                onNewChat = {
                    viewModel.resetAiChat()
                    coroutineScope.launch { drawerState.close() }
                },
                onReconciliation = {
                    coroutineScope.launch { drawerState.close() }
                    showReconcileDialog = true
                },
                onChatAdmin = {
                    coroutineScope.launch { drawerState.close() }
                    openAdminWhatsApp("General Support / Reconciliation")
                },
                onEmailAdmin = {
                    coroutineScope.launch { drawerState.close() }
                    openAdminEmail("General Support / Reconciliation")
                },
                onOpenWallet = {
                    coroutineScope.launch { drawerState.close() }
                    onOpenWalletFunding()
                },
                onOpenHistory = {
                    coroutineScope.launch { drawerState.close() }
                    onOpenHistory()
                },
                onBackToDashboard = {
                    coroutineScope.launch { drawerState.close() }
                    onBack()
                }
            )
        }
    ) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .imePadding()
        ) {
            // Top AI Chat App Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("ai_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Dashboard"
                            )
                        }

                        IconButton(
                            onClick = {
                                focusManager.clearFocus()
                                coroutineScope.launch { drawerState.open() }
                            },
                            modifier = Modifier.testTag("ai_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Open AI Navigation Menu"
                            )
                        }

                        Spacer(Modifier.width(4.dp))

                        SmartLinkAiAvatar(size = 36.dp, iconSize = 18.dp)

                        Spacer(Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Smart Link AI",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isGenerating) AmberAccent else EmeraldSuccess)
                                )
                                Text(
                                    text = if (isGenerating) "Responding..." else "Online • AI Assistant",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (messages.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.resetAiChat() },
                                modifier = Modifier.testTag("ai_reset_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddComment,
                                    contentDescription = "New Chat",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    // Persistent Top Navigation Menu Bar (Reconciliation • Chat Admin • Email Admin)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("ai_navigation_menu_bar"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AiNavMenuPill(
                            label = "Reconciliation",
                            icon = Icons.Default.Sync,
                            accentColor = MaterialTheme.colorScheme.primary,
                            onClick = { showReconcileDialog = true },
                            testTag = "ai_reconcile_header_button"
                        )
                        AiNavMenuPill(
                            label = "Chat Admin",
                            icon = Icons.Default.Chat,
                            accentColor = EmeraldSuccess,
                            onClick = { openAdminWhatsApp("General Support / Reconciliation") },
                            testTag = "ai_admin_header_button"
                        )
                        AiNavMenuPill(
                            label = "Email Admin",
                            icon = Icons.Default.Email,
                            accentColor = BlueAccent,
                            onClick = { openAdminEmail("General Support / Reconciliation") },
                            testTag = "ai_email_admin_header_button"
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                }
            }

            // Very Visible, Spacious Chat Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
                    .testTag("ai_chat_area")
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "chat_day_badge") {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                    )
                                ) {
                                    Text(
                                        text = "Today • Smart Link AI Chat",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        if (messages.isEmpty() && uiState is AiChatUiState.Idle) {
                            item(key = "ai_welcome_bubble") {
                                AiGreetingBubble(firstName = firstName)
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
                                    AiTypingBubble()
                                }
                            }

                            is AiChatUiState.Streaming -> {
                                item(key = "ai_streaming") {
                                    AiStreamingBubble(partialText = state.partialText)
                                }
                            }

                            is AiChatUiState.Error -> {
                                item(key = "ai_error") {
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.errorContainer
                                        ),
                                        shape = RoundedCornerShape(16.dp)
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

                    // Lightweight suggested prompt pills tucked cleanly at the bottom when chat is empty
                    if (messages.isEmpty() && uiState is AiChatUiState.Idle) {
                        AiStarterSuggestionStrip(
                            onPromptClick = { prompt -> viewModel.sendAiMessage(prompt) }
                        )
                    }
                }
            }

            // Modern Real-AI Chat Input Composer
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 6.dp
            ) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                if (inputText.isEmpty()) {
                                    Text(
                                        text = "Message Smart Link AI...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                BasicTextField(
                                    value = inputText,
                                    onValueChange = {
                                        if (it.length <= SmartLinkAiAgent.MAX_INPUT_CHARS) {
                                            inputText = it
                                        }
                                    },
                                    maxLines = 4,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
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
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_chat_input")
                                )
                            }
                        }

                        val canSend = inputText.isNotBlank() && !isGenerating
                        Button(
                            enabled = canSend,
                            onClick = {
                                val msg = inputText
                                inputText = ""
                                focusManager.clearFocus()
                                viewModel.sendAiMessage(msg)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NavyPrimary,
                                contentColor = GoldAccent,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            contentPadding = PaddingValues(0.dp),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("ai_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send Message",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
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
            title = { Text("Chat or Email Admin") },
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
private fun AiNavigationDrawerSheet(
    hasMessages: Boolean,
    onSelectChat: () -> Unit,
    onNewChat: () -> Unit,
    onReconciliation: () -> Unit,
    onChatAdmin: () -> Unit,
    onEmailAdmin: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenHistory: () -> Unit,
    onBackToDashboard: () -> Unit
) {
    ModalDrawerSheet(
        modifier = Modifier.widthIn(max = 304.dp)
    ) {
        // Branded Drawer Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(NavyDeep, NavyPrimary)
                    )
                )
                .padding(horizontal = 18.dp, vertical = 20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SmartLinkAiAvatar(size = 42.dp, iconSize = 22.dp)
                    Column {
                        Text(
                            text = "Smart Link AI",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Assistant & Support Menu",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }

                if (hasMessages) {
                    Button(
                        onClick = onNewChat,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldAccent,
                            contentColor = NavyDeep
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ai_drawer_new_chat")
                    ) {
                        Icon(Icons.Default.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Start New Chat", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "AI & SUPPORT MENU",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )

            NavigationDrawerItem(
                label = { Text("Smart Link AI Chat", fontWeight = FontWeight.SemiBold) },
                selected = true,
                onClick = onSelectChat,
                icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = NavyPrimary.copy(alpha = 0.12f),
                    selectedIconColor = NavyPrimary,
                    selectedTextColor = NavyPrimary
                ),
                modifier = Modifier.testTag("ai_drawer_chat")
            )

            NavigationDrawerItem(
                label = {
                    Column {
                        Text("Reconciliation", fontWeight = FontWeight.Medium)
                        Text(
                            "Verify transfer & sync wallet",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                selected = false,
                onClick = onReconciliation,
                icon = {
                    Icon(
                        Icons.Default.Sync,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                modifier = Modifier.testTag("ai_drawer_reconciliation")
            )

            NavigationDrawerItem(
                label = {
                    Column {
                        Text("Chat Admin", fontWeight = FontWeight.Medium)
                        Text(
                            "WhatsApp • ${SmartLinkAiAgent.ADMIN_WHATSAPP_DISPLAY}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                selected = false,
                onClick = onChatAdmin,
                icon = {
                    Icon(
                        Icons.Default.Chat,
                        contentDescription = null,
                        tint = EmeraldSuccess
                    )
                },
                modifier = Modifier.testTag("ai_drawer_chat_admin")
            )

            NavigationDrawerItem(
                label = {
                    Column {
                        Text("Email Admin", fontWeight = FontWeight.Medium)
                        Text(
                            SmartLinkAiAgent.ADMIN_EMAIL,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                selected = false,
                onClick = onEmailAdmin,
                icon = {
                    Icon(
                        Icons.Default.Email,
                        contentDescription = null,
                        tint = BlueAccent
                    )
                },
                modifier = Modifier.testTag("ai_drawer_email_admin")
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Text(
                text = "WORKSPACE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )

            NavigationDrawerItem(
                label = { Text("Wallet & Virtual Account") },
                selected = false,
                onClick = onOpenWallet,
                icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) }
            )

            NavigationDrawerItem(
                label = { Text("Transaction History") },
                selected = false,
                onClick = onOpenHistory,
                icon = { Icon(Icons.Default.History, contentDescription = null) }
            )

            NavigationDrawerItem(
                label = { Text("Back to Dashboard") },
                selected = false,
                onClick = onBackToDashboard,
                icon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) }
            )
        }
    }
}

@Composable
private fun AiNavMenuPill(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SmartLinkAiAvatar(
    size: Dp,
    iconSize: Dp
) {
    Surface(
        color = NavyPrimary,
        shape = CircleShape,
        border = BorderStroke(1.2.dp, GoldAccent),
        modifier = Modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = GoldAccent,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
private fun AiGreetingBubble(firstName: String) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmartLinkAiAvatar(size = 26.dp, iconSize = 14.dp)
            Text(
                text = "Smart Link AI",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "• Ready",
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldSuccess
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 1.dp,
            shadowElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(
                topStart = 4.dp,
                topEnd = 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp
            ),
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Text(
                text = "Hi $firstName, I'm Smart Link AI.\n\nAsk me anything about NIN, BVN, CAC filings, data or electricity bills, or use the top menu for Reconciliation, Chat Admin, or Email Admin.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun AiStarterSuggestionStrip(
    onPromptClick: (String) -> Unit
) {
    val starterPrompts = remember {
        listOf(
            "Wallet & recent transactions" to "Check my wallet balance and summarize my recent transactions",
            "Missing bank transfer" to "I sent a transfer to my virtual account and haven't seen it yet",
            "NIN / BVN / CAC help" to "How do I verify NIN, BVN, or CAC on Smart Link NG?",
            "Buy data or power" to "I want to buy MTN SME data or pay an electricity bill"
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        starterPrompts.forEach { (chipLabel, fullPrompt) ->
            Surface(
                onClick = { onPromptClick(fullPrompt) },
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                tonalElevation = 1.dp,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = chipLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun AiTypingBubble() {
    val infiniteTransition = rememberInfiniteTransition(label = "ai_typing")
    val dot1Alpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse),
        label = "dot1"
    )
    val dot2Alpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 150), RepeatMode.Reverse),
        label = "dot2"
    )
    val dot3Alpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 300), RepeatMode.Reverse),
        label = "dot3"
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmartLinkAiAvatar(size = 26.dp, iconSize = 14.dp)
            Text(
                text = "Smart Link AI",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(dot1Alpha)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(dot2Alpha)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(dot3Alpha)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Thinking...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AiStreamingBubble(partialText: String) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmartLinkAiAvatar(size = 26.dp, iconSize = 14.dp)
            Text(
                text = "Smart Link AI",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "• Typing",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            shape = RoundedCornerShape(
                topStart = 4.dp,
                topEnd = 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Text(
                text = partialText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
            )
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
    val timeLabel = remember(message.createdAt) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(message.createdAt))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (message.isUser) {
            Text(
                text = "You • $timeLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 4.dp)
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmartLinkAiAvatar(size = 26.dp, iconSize = 14.dp)
                Text(
                    text = "Smart Link AI",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "• $timeLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Surface(
            color = if (message.isUser) NavyPrimary else MaterialTheme.colorScheme.surface,
            contentColor = if (message.isUser) Color.White else MaterialTheme.colorScheme.onSurface,
            tonalElevation = if (message.isUser) 0.dp else 1.dp,
            shadowElevation = if (message.isUser) 1.dp else 1.dp,
            border = if (message.isUser) {
                null
            } else {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            },
            shape = RoundedCornerShape(
                topStart = if (message.isUser) 18.dp else 4.dp,
                topEnd = if (message.isUser) 4.dp else 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp
            ),
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isUser) Color.White else MaterialTheme.colorScheme.onSurface
                )

                message.reconciliationReport?.let { report ->
                    ReconciliationSummaryCard(report = report)
                }

                if (!message.isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onCopyText("AI reply", message.text) }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy AI reply",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Copy",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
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
                    Text("Chat Admin", maxLines = 1)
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
                    Text("Email Admin", maxLines = 1)
                }
            }
        }
    }
}
