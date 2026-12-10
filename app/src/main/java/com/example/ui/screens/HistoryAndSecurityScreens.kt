package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.TransactionType
import com.example.model.VerificationType
import com.example.ui.SmartLinkViewModel
import com.example.ui.components.WalletBalancePill
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BlueAccent
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NimcGreen
import com.example.util.BiometricAuthHelper
import com.example.util.BiometricCapability
import com.example.util.Formatters
import kotlinx.coroutines.launch

@Composable
fun HistoryScreen(
    viewModel: SmartLinkViewModel,
    onOpenWalletFunding: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val hideBalance by viewModel.hideBalance.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val verifications by viewModel.verifications.collectAsStateWithLifecycle()
    val filings by viewModel.cacApplications.collectAsStateWithLifecycle()
    val activityEvents by viewModel.activityEvents.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var walletFilter by remember { mutableStateOf("ALL") }
    var slipFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(user?.uid) {
        viewModel.refreshHistorySilently()
    }

    val q = searchQuery.trim().lowercase()
    val filteredTx = remember(transactions, q, walletFilter) {
        transactions.filter { tx ->
            val matchesFilter = when (walletFilter) {
                "FUNDING" -> tx.type == TransactionType.WALLET_FUNDING
                "IDENTITY" -> tx.type == TransactionType.NIN_VERIFICATION ||
                    tx.type == TransactionType.BVN_VERIFICATION ||
                    tx.type == TransactionType.CAC_VERIFICATION ||
                    tx.type == TransactionType.TIN_VERIFICATION ||
                    tx.type == TransactionType.BANK_VERIFICATION
                "BILLS" -> tx.type == TransactionType.VTU_DATA ||
                    tx.type == TransactionType.UTILITY_ELECTRICITY ||
                    tx.type == TransactionType.CABLE_TV ||
                    tx.type == TransactionType.EDUCATION_PIN ||
                    tx.type == TransactionType.BETTING_TOPUP ||
                    tx.type == TransactionType.INTERNET_SUB
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                tx.serviceName.lowercase().contains(q) ||
                tx.reference.lowercase().contains(q) ||
                tx.recipientDetails.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }
    val filteredVer = remember(verifications, q, slipFilter) {
        verifications.filter { rec ->
            val matchesFilter = when (slipFilter) {
                "NIN" -> rec.serviceType == VerificationType.NIN ||
                    rec.serviceType == VerificationType.NIN_PHONE ||
                    rec.serviceType == VerificationType.NIN_DEMOGRAPHY
                "BVN" -> rec.serviceType == VerificationType.BVN ||
                    rec.serviceType == VerificationType.BVN_PHONE
                "CAC" -> rec.serviceType == VerificationType.CAC
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                rec.fullName.lowercase().contains(q) ||
                rec.reference.lowercase().contains(q) ||
                rec.trackingId.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }
    val filteredFilings = remember(filings, q) {
        filings.filter {
            q.isEmpty() || it.proposedName1.lowercase().contains(q) || it.serviceName.lowercase().contains(q) || it.id.lowercase().contains(q)
        }
    }
    val filteredEvents = remember(activityEvents, q) {
        activityEvents.filter {
            q.isEmpty() ||
                it.title.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.category.lowercase().contains(q) ||
                it.reference.lowercase().contains(q) ||
                it.status.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Activity Ledger", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.refreshData() },
                        modifier = Modifier.testTag("history_refresh_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh History")
                    }
                    user?.let {
                        WalletBalancePill(
                            balance = it.walletBalance,
                            hideBalance = hideBalance,
                            onClick = onOpenWalletFunding
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search reference, name, tracking ID, event...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Auto-Retention: History older than 24 hours is automatically purged from Turso, Supabase, and device cache.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 8.dp,
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Wallet (${filteredTx.size})", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("history_tab_wallet")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Slips (${filteredVer.size})", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("history_tab_slips")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Filings (${filteredFilings.size})", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("history_tab_filings")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Events (${filteredEvents.size})", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("history_tab_events")
                )
            }
            if (selectedTab == 0) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "ALL" to "All",
                        "FUNDING" to "Funding Only",
                        "IDENTITY" to "Identity",
                        "BILLS" to "Bills & VTU"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = walletFilter == key,
                            onClick = { walletFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("history_wallet_filter_${key.lowercase()}")
                        )
                    }
                }
            } else if (selectedTab == 1) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "ALL" to "All Slips",
                        "NIN" to "NIN Slips",
                        "BVN" to "BVN Slips",
                        "CAC" to "CAC"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = slipFilter == key,
                            onClick = { slipFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("history_slip_filter_${key.lowercase()}")
                        )
                    }
                }
            }
        }

        val isEmpty = when (selectedTab) {
            0 -> filteredTx.isEmpty()
            1 -> filteredVer.isEmpty()
            2 -> filteredFilings.isEmpty()
            else -> filteredEvents.isEmpty()
        }

        if (isEmpty) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_state),
                            contentDescription = "No records found",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .height(140.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Text("No Records Found", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Completed wallet fundings, identity slips, bill receipts, CAC filings, and security events appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            when (selectedTab) {
                0 -> items(filteredTx, key = { it.id }) { tx ->
                    Card(
                        onClick = { viewModel.openReceipt(tx) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_tx_${tx.id}"),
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
                                Text(tx.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "${tx.reference} • ${Formatters.formatDateTime(tx.createdAt)}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val isCredit = tx.type == TransactionType.WALLET_FUNDING
                            val totalAmt = kotlin.math.abs(tx.amount + tx.fee)
                            Text(
                                text = (if (isCredit) "+" else "-") + Formatters.formatNaira(totalAmt, true),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isCredit) EmeraldSuccess else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                1 -> items(filteredVer, key = { it.id }) { rec ->
                    Card(
                        onClick = { viewModel.openVerificationSlip(rec) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_ver_${rec.id}"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(rec.fullName, style = MaterialTheme.typography.titleSmall)
                                Text(rec.slipFormat, style = MaterialTheme.typography.labelSmall, color = NimcGreen)
                            }
                            Text("${rec.serviceTitle} • ${rec.maskedId}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "Tracking: ${rec.trackingId} • ${Formatters.formatDateTime(rec.createdAt)}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                2 -> items(filteredFilings, key = { it.id }) { app ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(app.proposedName1, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = app.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (app.status == "APPROVED") EmeraldSuccess else AmberAccent
                                )
                            }
                            Text("${app.serviceName} • ${Formatters.formatNaira(app.fee)}", style = MaterialTheme.typography.bodySmall)
                            Text(app.comments, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                else -> items(filteredEvents, key = { it.id }) { evt ->
                    val catColor = when (evt.category.uppercase()) {
                        "LOGIN" -> BlueAccent
                        "WALLET" -> EmeraldSuccess
                        "ALERT" -> AmberAccent
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val statusColor = when {
                        evt.status.contains("FAIL", ignoreCase = true) || evt.status.contains("ERR", ignoreCase = true) -> CrimsonError
                        evt.status.contains("PEND", ignoreCase = true) -> AmberAccent
                        else -> EmeraldSuccess
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_event_${evt.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = catColor.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = evt.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = catColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = evt.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusColor
                                )
                            }
                            Text(evt.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = evt.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = buildString {
                                    if (evt.reference.isNotBlank()) {
                                        append("Ref: ")
                                        append(evt.reference)
                                        append(" • ")
                                    }
                                    append(Formatters.formatDateTime(evt.createdAt))
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
fun SecurityScreen(
    viewModel: SmartLinkViewModel,
    onOpenLegalCenter: () -> Unit,
    onOpenWalletFunding: () -> Unit = {},
    onSignedOut: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val hideBalance by viewModel.hideBalance.collectAsStateWithLifecycle()
    val apiKeys by viewModel.apiKeys.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val newlyCreatedKey by viewModel.newlyGeneratedApiKey.collectAsStateWithLifecycle()
    val biometricEnabled by viewModel.biometricEnabled.collectAsStateWithLifecycle()
    val biometricSavedEmail by viewModel.biometricSavedEmail.collectAsStateWithLifecycle()
    val activeLiveApiKeyMask by viewModel.activeLiveApiKeyMask.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val customBackendUrl by viewModel.customBackendUrl.collectAsStateWithLifecycle()
    val customBackendProvidersOnly by viewModel.customBackendProvidersOnly.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val activeUser = user ?: return

    val biometricCapability = BiometricAuthHelper.getCapability(context)
    val scope = rememberCoroutineScope()

    var phoneInput by remember(activeUser.phoneNumber) { mutableStateOf(activeUser.phoneNumber) }
    var emailInput by remember(activeUser.email) { mutableStateOf(activeUser.email) }
    var newPinInput by remember { mutableStateOf("") }
    var newPasswordInput by remember { mutableStateOf("") }
    var apiKeyName by remember { mutableStateOf("") }
    var apiKeyEnv by remember { mutableStateOf("LIVE") }
    var existingLiveApiKeyInput by remember { mutableStateOf("") }
    var serverUrlInput by remember(customBackendUrl) { mutableStateOf(customBackendUrl) }
    var providersOnlyToggle by remember(customBackendProvidersOnly) { mutableStateOf(customBackendProvidersOnly) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showBiometricPasswordDialog by remember { mutableStateOf(false) }
    var showEnrollDeviceDialog by remember { mutableStateOf(false) }
    var bioPasswordInput by remember { mutableStateOf("") }
    var bioDialogError by remember { mutableStateOf<String?>(null) }

    val launchSecurityFingerprintScan: () -> Unit = {
        val activity = BiometricAuthHelper.findFragmentActivity(context)
        if (activity == null) {
            viewModel.postMessage("Unable to open biometric prompt.")
        } else {
            BiometricAuthHelper.showFingerprintPrompt(
                activity = activity,
                title = "Enroll & Activate Fingerprint",
                subtitle = "Scan your fingerprint to register ${activeUser.email}",
                negativeButtonText = "Cancel",
                onSuccess = {
                    if (!viewModel.activateBiometricFromSession()) {
                        bioPasswordInput = ""
                        bioDialogError = null
                        showBiometricPasswordDialog = true
                    }
                },
                onError = { err -> viewModel.postMessage(err) }
            )
        }
    }
    val securityEnrollLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (BiometricAuthHelper.getCapability(context) == BiometricCapability.READY) {
            launchSecurityFingerprintScan()
        } else {
            viewModel.postMessage("No system fingerprint enrolled yet. Complete fingerprint registration and tap again.")
        }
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("security_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("Account & Security Center", style = MaterialTheme.typography.titleLarge)
            }
        }

        // Profile Summary
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(activeUser.fullName, style = MaterialTheme.typography.titleMedium)
                        Text(activeUser.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "Role: ${activeUser.role.name} • Ref: ${activeUser.referralCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        WalletBalancePill(
                            balance = activeUser.walletBalance,
                            hideBalance = hideBalance,
                            onClick = onOpenWalletFunding
                        )
                    }
                }
            }
        }

        // Theme & PIN Toggle
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dark Appearance", style = MaterialTheme.typography.titleSmall)
                            Text("Switch between bright daylight and night mode", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = isDarkMode,
                            onCheckedChange = { viewModel.toggleDarkMode() },
                            modifier = Modifier.testTag("security_dark_mode_switch")
                        )
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Require 4-Digit Transaction PIN", style = MaterialTheme.typography.titleSmall)
                            Text("Prompt for PIN before bill & VTU debits", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = activeUser.pinRequiredForTransactions,
                            onCheckedChange = { viewModel.updateSecurity(togglePinRequired = it) },
                            modifier = Modifier.testTag("security_pin_required_switch")
                        )
                    }
                    HorizontalDivider()
                    val isBiometricActiveForAccount = biometricEnabled &&
                        biometricSavedEmail.equals(activeUser.email, ignoreCase = true)
                    val triggerBiometricToggle: (Boolean) -> Unit = { turnOn ->
                        if (!turnOn) {
                            viewModel.disableBiometricSignIn()
                        } else {
                            val liveCap = BiometricAuthHelper.getCapability(context)
                            when {
                                !BiometricAuthHelper.isDeviceFingerprintCompatible(context) -> {
                                    viewModel.postMessage("Fingerprint hardware is unavailable on this device.")
                                }
                                liveCap == BiometricCapability.READY -> {
                                    launchSecurityFingerprintScan()
                                }
                                else -> {
                                    showEnrollDeviceDialog = true
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { triggerBiometricToggle(!isBiometricActiveForAccount) }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text("Biometric Fingerprint Sign-In", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = when {
                                        isBiometricActiveForAccount -> "Enrolled & active for ${activeUser.email}"
                                        !BiometricAuthHelper.isDeviceFingerprintCompatible(context) -> "Biometric hardware unavailable on this device"
                                        biometricCapability == BiometricCapability.NONE_ENROLLED -> "Tap to enroll & register your fingerprint"
                                        else -> "Tap to scan & register fingerprint sign-in"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isBiometricActiveForAccount,
                            onCheckedChange = triggerBiometricToggle,
                            modifier = Modifier.testTag("security_biometric_switch")
                        )
                    }
                }
            }
        }

        // Contact & PIN / Password Update
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Credentials & 4-Digit PIN", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = Formatters.filterNigerianPhoneInput(it) },
                        label = { Text("Phone Number") },
                        supportingText = { Text("${phoneInput.length}/11 digits • Must start with 0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_phone_input")
                    )
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Email Address") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_email_input")
                    )
                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = { newPinInput = Formatters.filterDigits(it, 4) },
                        label = { Text("Set / Change 4-Digit PIN (Optional)") },
                        placeholder = { Text("e.g. 1234") },
                        supportingText = { Text("${newPinInput.length}/4 digits • Numbers only") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_pin_input")
                    )
                    OutlinedTextField(
                        value = newPasswordInput,
                        onValueChange = { newPasswordInput = it },
                        label = { Text("New Password (Optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_password_input")
                    )
                    Button(
                        onClick = {
                            viewModel.updateSecurity(
                                newPhone = phoneInput.takeIf { it != activeUser.phoneNumber },
                                newEmail = emailInput.takeIf { it != activeUser.email },
                                newPassword = newPasswordInput.takeIf { it.isNotBlank() },
                                newPin = newPinInput.takeIf { it.isNotBlank() }
                            ).onSuccess {
                                newPinInput = ""
                                newPasswordInput = ""
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("security_save_profile_button")
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Security Updates")
                    }
                }
            }
        }

        // Render / Backend Server Domain
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Render / Backend Server Domain", style = MaterialTheme.typography.titleMedium)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Active Render Host: ${cloudSyncState.backendHost}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (cloudSyncState.providerStatuses.isNotEmpty()) {
                                    "Server env keys active (Identro, Lumiid, Bigisub, Supabase, Turso) • Gateways: " +
                                        cloudSyncState.providerStatuses.joinToString(", ") { "${it.name} (${it.status})" }
                                } else {
                                    "All NIN/BVN, Slip, VTU & Wallet calls use the server environment keys configured on ${cloudSyncState.backendHost}."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedTextField(
                        value = serverUrlInput,
                        onValueChange = { serverUrlInput = it },
                        label = { Text("Override Render Domain URL (Optional)") },
                        placeholder = { Text("https://smartlinkng.com.ng") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_render_url_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Identity & Bills Only", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Keep Wallet/Auth on smartlinkng.com.ng and send NIN/BVN/VTU to custom Render URL",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = providersOnlyToggle,
                            onCheckedChange = { providersOnlyToggle = it },
                            modifier = Modifier.testTag("security_render_providers_only_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = serverUrlInput.isNotBlank() && !isBusy,
                            onClick = {
                                scope.launch {
                                    viewModel.saveCustomBackendUrl(serverUrlInput, providersOnlyToggle)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("security_save_render_url_button")
                        ) {
                            Text(if (isBusy) "Connecting..." else "Save & Connect")
                        }
                        if (customBackendUrl.isNotBlank()) {
                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = {
                                    serverUrlInput = ""
                                    providersOnlyToggle = false
                                    scope.launch {
                                        viewModel.saveCustomBackendUrl(null, false)
                                    }
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("security_reset_render_url_button")
                            ) {
                                Text("Reset")
                            }
                        }
                    }
                }
            }
        }

        // Developer API Keys
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Developer API Keys", style = MaterialTheme.typography.titleMedium)
                    }
                    Surface(
                        color = EmeraldSuccess.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (activeLiveApiKeyMask != null) {
                                    "Active Developer Key: $activeLiveApiKeyMask"
                                } else {
                                    "Using Render Server Env Keys Automatically"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldSuccess
                            )
                            Text(
                                text = if (activeLiveApiKeyMask != null) {
                                    "External Developer key is active alongside Render server environment keys."
                                } else {
                                    "NIN, BVN, CAC, Slips & VTU Bills automatically use the Render environment keys on ${cloudSyncState.backendHost}. Generating or pasting a Developer key below is optional for external REST API use."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedTextField(
                        value = existingLiveApiKeyInput,
                        onValueChange = { existingLiveApiKeyInput = it },
                        label = { Text("Paste Existing Live API Key (smartlinkng.com.ng)") },
                        placeholder = { Text("e.g. sk_live_... or sml_live_...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apikey_paste_existing_input")
                    )
                    Button(
                        enabled = existingLiveApiKeyInput.isNotBlank() && !isBusy,
                        onClick = {
                            if (viewModel.saveExistingApiKey(existingLiveApiKeyInput)) {
                                existingLiveApiKeyInput = ""
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("apikey_save_existing_button")
                    ) {
                        Text("Save & Activate Live Key")
                    }
                    HorizontalDivider()
                    OutlinedTextField(
                        value = apiKeyName,
                        onValueChange = { apiKeyName = it },
                        label = { Text("Key Label") },
                        placeholder = { Text("e.g. POS Terminal App") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apikey_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("LIVE", "SANDBOX").forEach { env ->
                            FilterChip(
                                selected = apiKeyEnv == env,
                                onClick = { apiKeyEnv = env },
                                label = { Text(env) },
                                modifier = Modifier.testTag("apikey_env_${env.lowercase()}")
                            )
                        }
                    }
                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = {
                            viewModel.createApiKey(apiKeyName, apiKeyEnv)
                            apiKeyName = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("apikey_generate_button")
                    ) {
                        Text("Generate $apiKeyEnv API Key")
                    }

                    apiKeys.forEach { key ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${key.name} (${key.environment})", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = key.maskedKey,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.revokeApiKey(key.id) },
                                    modifier = Modifier.testTag("revoke_apikey_${key.id}")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Revoke Key", tint = CrimsonError)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Legal & Sign Out
        item {
            OutlinedButton(
                onClick = onOpenLegalCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("security_open_legal_button")
            ) {
                Icon(Icons.Default.Gavel, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Legal, Privacy & NDPA Compliance Center")
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { showSignOutConfirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("security_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Sign Out of SmartLink NG?") },
            text = { Text("Your local wallet ledger and verification slips remain safely saved on this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        viewModel.signOut()
                        onSignedOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text("Cancel") }
            }
        )
    }

    newlyCreatedKey?.let { secret ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissGeneratedApiKey() },
            title = { Text("Copy New API Key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Store this secret key securely. It is shown in full only once:")
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = secret,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        copyToClipboard(context, "SmartLink API Key", secret)
                        viewModel.postMessage("API Key copied to clipboard.")
                        viewModel.dismissGeneratedApiKey()
                    },
                    modifier = Modifier.testTag("copy_new_apikey_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy & Close")
                }
            }
        )
    }

    if (showBiometricPasswordDialog) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) showBiometricPasswordDialog = false },
            title = { Text("Confirm Password for Fingerprint") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your account password once to securely encrypt and link fingerprint login for ${activeUser.email}.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = bioPasswordInput,
                        onValueChange = {
                            bioPasswordInput = it
                            bioDialogError = null
                        },
                        label = { Text("Account Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("security_biometric_password_input")
                    )
                    if (!bioDialogError.isNullOrBlank()) {
                        Text(
                            text = bioDialogError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonError
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy && bioPasswordInput.isNotBlank(),
                    onClick = {
                        scope.launch {
                            viewModel.enableBiometricForCurrentUser(bioPasswordInput)
                                .onSuccess {
                                    showBiometricPasswordDialog = false
                                    bioPasswordInput = ""
                                }
                                .onFailure { err ->
                                    bioDialogError = err.message ?: "Incorrect password"
                                }
                        }
                    },
                    modifier = Modifier.testTag("security_biometric_confirm_button")
                ) {
                    Text(if (isBusy) "Verifying..." else "Link Fingerprint")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isBusy,
                    onClick = { showBiometricPasswordDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showEnrollDeviceDialog) {
        AlertDialog(
            onDismissRequest = { showEnrollDeviceDialog = false },
            title = { Text("Enroll Fingerprint") },
            text = {
                Text(
                    text = "This device supports fingerprint authentication, but no fingerprint is enrolled on Android yet. Tap Enroll Fingerprint to register your finger and activate SmartLink sign-in for ${activeUser.email}.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEnrollDeviceDialog = false
                        if (!BiometricAuthHelper.launchBiometricEnrollment(securityEnrollLauncher)) {
                            viewModel.postMessage("Please add a fingerprint in Android Security Settings first, then tap Fingerprint Sign-In.")
                        }
                    },
                    modifier = Modifier.testTag("security_open_biometric_settings_button")
                ) {
                    Text("Enroll Fingerprint")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEnrollDeviceDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
