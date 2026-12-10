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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CatalogData
import com.example.model.ServiceCategory
import com.example.model.ServiceItem
import com.example.model.UserRole
import com.example.ui.SmartLinkViewModel
import com.example.ui.components.ServiceCatalogCard
import com.example.ui.components.ServiceIconBox
import com.example.ui.components.WalletBalancePill
import com.example.ui.components.openWhatsAppDesk
import com.example.ui.theme.BlueAccent
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters

@Composable
fun DashboardScreen(
    viewModel: SmartLinkViewModel,
    onOpenService: (ServiceItem) -> Unit,
    onOpenBills: (String, String) -> Unit,
    onOpenWalletFunding: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenAllServices: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val hideBalance by viewModel.hideBalance.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val cacApps by viewModel.cacApplications.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()

    val activeUser = user ?: return
    val isAdmin = activeUser.role == UserRole.ADMIN || activeUser.role == UserRole.SUPER_ADMIN || activeUser.role == UserRole.STAFF
    val virtualAccount = remember(activeUser.uid) { viewModel.getVirtualAccount(activeUser) }

    val firstName = remember(activeUser.fullName) {
        activeUser.fullName.trim()
            .split(Regex("\\s+"))
            .firstOrNull { it.isNotBlank() }
            ?: "User"
    }

    val quickServices = remember {
        val specs = listOf(
            Triple("id_nin_ver", "NIN", "Verify & Print Slip"),
            Triple("id_bvn_ver", "BVN", "Verify & Print Slip"),
            Triple("vtu_data", "DATA", "MTN • Airtel • Glo"),
            Triple("id_cac_verification", "CAC", "RC / BN Lookup"),
            Triple("vtu_electricity", "ELECTRICITY", "Pay Power Bill"),
            Triple("edu_waec", "EDUCATION PINS", "WAEC • NECO • JAMB"),
            Triple("vtu_cable", "CABLE TV", "DStv • GOtv • StarTimes"),
            Triple("ict_website", "WEBSITE/APP CREATION", "Web, App & Portal")
        )
        specs.mapNotNull { (id, label, subtitle) ->
            CatalogData.smartLinkServices.firstOrNull { it.id == id }?.let { svc ->
                Triple(label, subtitle, svc)
            }
        }
    }

    val popularRecharges = remember {
        listOf(
            Triple("MTN SME", "DATA", "MTN"),
            Triple("Airtel CG", "DATA", "AIRTEL"),
            Triple("IKEDC Power", "ELECTRICITY", "IKEDC"),
            Triple("DStv Renewal", "CABLE_TV", "DSTV"),
            Triple("WAEC e-PIN", "EDUCATION", "WAEC")
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Greeting & Quick Actions Header (No logo image, single first name aligned with action icons)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Welcome, $firstName",
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_welcome_text")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = { viewModel.toggleDarkMode() },
                        modifier = Modifier.testTag("dashboard_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle Dark Theme"
                        )
                    }
                    IconButton(
                        onClick = { viewModel.refreshData() },
                        modifier = Modifier.testTag("dashboard_refresh_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Ledger")
                    }
                    IconButton(
                        onClick = onOpenSecurity,
                        modifier = Modifier.testTag("dashboard_security_button")
                    ) {
                        Icon(Icons.Default.Security, contentDescription = "Account & Security")
                    }
                }
            }
        }

        // Compact Navy Wallet Card (~1/3 reduced height)
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = NavyDeep,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(NavyDeep, NavyPrimary, BlueAccent)))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = EmeraldSuccess,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "AVAILABLE WALLET BALANCE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                                Text(
                                    text = if (hideBalance) "₦ •••••••" else Formatters.formatNaira(activeUser.walletBalance, true),
                                    fontFamily = FontFamily.SansSerif,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("dashboard_wallet_balance")
                                )
                            }
                            IconButton(
                                onClick = { viewModel.toggleBalanceVisibility() },
                                modifier = Modifier.testTag("toggle_balance_visibility")
                            ) {
                                Icon(
                                    imageVector = if (hideBalance) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Hide or Show Wallet Balance",
                                    tint = Color.White
                                )
                            }
                        }

                        Text(
                            text = "Virtual Account: ${virtualAccount.bankName} • ${virtualAccount.accountNumber}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenWalletFunding,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dashboard_fund_wallet_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Fund Wallet", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onOpenBills("DATA", "MTN") },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dashboard_quick_bills_button")
                            ) {
                                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Bills & Data")
                            }
                        }
                    }
                }
            }
        }

        // Quick Services Dock (uniform card sizes & tighter spacing from Wallet Card)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Quick Solutions", style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = onOpenAllServices,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("dashboard_view_all_services")
                ) {
                    Text("Explore All (${CatalogData.smartLinkServices.size})")
                }
            }

            Spacer(Modifier.height(4.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                quickServices.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { (title, subtitle, service) ->
                            Card(
                                onClick = { onOpenService(service) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(76.dp)
                                    .testTag("quick_service_${service.id}"),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ServiceIconBox(service = service, size = 34.dp)
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.5.sp,
                                            lineHeight = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Popular Recharges
        item {
            Text("Popular Recharges", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                popularRecharges.forEach { (label, category, provider) ->
                    FilterChip(
                        selected = false,
                        onClick = { onOpenBills(category, provider) },
                        label = { Text(label) },
                        leadingIcon = {
                            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("popular_chip_${provider.lowercase()}")
                    )
                }
            }
        }

        // Admin Desk Panel (Role gated)
        if (isAdmin && cacApps.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Admin Filing Queue (${cacApps.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        cacApps.take(4).forEach { filing ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(filing.serviceName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${filing.proposedName1} • ${filing.status}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (filing.status == "PENDING") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            IconButton(
                                                onClick = { viewModel.updateCacStatus(filing.id, "APPROVED") },
                                                modifier = Modifier.testTag("admin_approve_${filing.id}")
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = "Approve Filing", tint = EmeraldSuccess)
                                            }
                                            IconButton(
                                                onClick = { viewModel.updateCacStatus(filing.id, "ACTION_REQUIRED") },
                                                modifier = Modifier.testTag("admin_flag_${filing.id}")
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = "Flag Filing", tint = CrimsonError)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Activity Summary
        if (transactions.isNotEmpty()) {
            item {
                Text("Recent Wallet Activity", style = MaterialTheme.typography.titleMedium)
            }
            items(transactions.take(4), key = { it.id }) { tx ->
                Card(
                    onClick = { viewModel.openReceipt(tx) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_tx_${tx.id}"),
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
                                text = "${tx.reference} • ${Formatters.formatDateTime(tx.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val isCredit = tx.type == com.example.model.TransactionType.WALLET_FUNDING
                        Text(
                            text = (if (isCredit) "+" else "-") + Formatters.formatNaira(tx.amount + tx.fee),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isCredit) EmeraldSuccess else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
fun ServicesExplorerScreen(
    viewModel: SmartLinkViewModel,
    onOpenService: (ServiceItem) -> Unit,
    onOpenWalletFunding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val hideBalance by viewModel.hideBalance.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ServiceCategory.ALL) }

    val filteredServices = remember(searchQuery, selectedCategory) {
        CatalogData.smartLinkServices.filter { item ->
            val catMatch = selectedCategory == ServiceCategory.ALL || item.category == selectedCategory
            val q = searchQuery.trim().lowercase()
            val queryMatch = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.description.lowercase().contains(q) ||
                item.category.label.lowercase().contains(q)
            catMatch && queryMatch
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "All Solutions",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                user?.let {
                    WalletBalancePill(
                        balance = it.walletBalance,
                        hideBalance = hideBalance,
                        onClick = onOpenWalletFunding
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search NIN, BVN, CAC, MTN data, WAEC...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("services_search_input")
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ServiceCategory.entries.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category.label) },
                        modifier = Modifier.testTag("category_chip_${category.name.lowercase()}")
                    )
                }
            }
        }

        items(filteredServices, key = { it.id }) { service ->
            ServiceCatalogCard(
                service = service,
                compact = true,
                onClick = {
                    if (service.isWhatsAppDesk) {
                        openWhatsAppDesk(context, service.name)
                    } else {
                        onOpenService(service)
                    }
                }
            )
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
