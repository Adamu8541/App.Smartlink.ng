package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.model.ServiceItem
import com.example.ui.SmartLinkViewModel
import com.example.ui.components.DownloadedSlipActionModal
import com.example.ui.components.FullScreenProcessingOverlay
import com.example.ui.components.NetworkStatusBanner
import com.example.ui.components.TransactionReceiptDialog
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyPrimary
import com.example.ui.components.VerificationSlipDialog
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BillPaymentScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ForgotPasswordScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LandingScreen
import com.example.ui.screens.LegalCenterScreen
import com.example.ui.screens.LegalDetailScreen
import com.example.ui.screens.ManualServiceScreen
import com.example.ui.screens.SecurityScreen
import com.example.ui.screens.ServicesExplorerScreen
import com.example.ui.screens.VerificationScreen
import com.example.ui.screens.WalletFundingScreen
import com.example.util.BiometricAuthHelper
import com.example.util.BiometricCapability
import kotlinx.serialization.Serializable

sealed interface Route {
    @Serializable data object Landing : Route
    @Serializable data class Auth(val isRegister: Boolean = false) : Route
    @Serializable data object ForgotPassword : Route
    @Serializable data object Dashboard : Route
    @Serializable data object Services : Route
    @Serializable data class Verification(val serviceId: String = "id_nin_ver") : Route
    @Serializable data class Bills(val categoryName: String = "DATA", val providerCode: String = "") : Route
    @Serializable data object WalletFunding : Route
    @Serializable data class ManualService(val serviceId: String = "cac_biz_name") : Route
    @Serializable data object History : Route
    @Serializable data object Security : Route
    @Serializable data object LegalCenter : Route
    @Serializable data class LegalDetail(val docId: String) : Route
    @Serializable data object AiAssistant : Route
}

private data class TopNavItem(
    val label: String,
    val icon: ImageVector,
    val route: Route,
    val testTag: String
)

private fun navigateToService(service: ServiceItem, navController: NavHostController) {
    val destination: Route = when (service.id) {
        "vtu_data" -> Route.Bills("DATA", "MTN")
        "vtu_electricity" -> Route.Bills("ELECTRICITY", "IKEDC")
        "vtu_cable" -> Route.Bills("CABLE_TV", "DSTV")
        "edu_waec" -> Route.Bills("EDUCATION", "WAEC")
        "edu_neco" -> Route.Bills("EDUCATION", "NECO")
        "edu_jamb" -> Route.Bills("EDUCATION", "JAMB")
        "edu_nabteb" -> Route.Bills("EDUCATION", "NABTEB")
        else -> if (service.fields.isNotEmpty() || service.isWhatsAppDesk) {
            Route.ManualService(service.id)
        } else {
            Route.Verification(service.id)
        }
    }
    navController.navigate(destination)
}

@Composable
fun AppNavigation(viewModel: SmartLinkViewModel) {
    val navController = rememberNavController()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val selectedReceiptTx by viewModel.selectedReceiptTx.collectAsStateWithLifecycle()
    val selectedVerificationRecord by viewModel.selectedVerificationRecord.collectAsStateWithLifecycle()
    val lastAutoSavedSlipPath by viewModel.lastAutoSavedSlipPath.collectAsStateWithLifecycle()
    val downloadedSlipModal by viewModel.downloadedSlipModal.collectAsStateWithLifecycle()
    val showBiometricSetupPrompt by viewModel.showBiometricSetupPrompt.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val busyMessage by viewModel.busyMessage.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    BackHandler(enabled = isBusy) {
        // Prevent back navigation while a processing operation is active
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val startDestination: Route = remember {
        if (viewModel.currentUser.value != null) Route.Dashboard else Route.Landing
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val focusManager = LocalFocusManager.current
    val textToolbar = LocalTextToolbar.current

    LaunchedEffect(backStackEntry?.id, selectedReceiptTx, selectedVerificationRecord, downloadedSlipModal, isBusy) {
        if (isBusy || backStackEntry?.id != null) {
            textToolbar.hide()
            focusManager.clearFocus(force = true)
        }
    }

    val topDestinations = remember {
        listOf(
            TopNavItem("Home", Icons.Default.Home, Route.Dashboard, "nav_home"),
            TopNavItem("Services", Icons.Default.Apps, Route.Services, "nav_services"),
            TopNavItem("Bills", Icons.Default.Bolt, Route.Bills(), "nav_bills"),
            TopNavItem("Wallet", Icons.Default.AccountBalanceWallet, Route.WalletFunding, "nav_wallet"),
            TopNavItem("History", Icons.Default.History, Route.History, "nav_history")
        )
    }

    val isAuthFlowRoute = currentDest?.hasRoute<Route.Landing>() == true ||
        currentDest?.hasRoute<Route.Auth>() == true ||
        currentDest?.hasRoute<Route.ForgotPassword>() == true
    val isAiAssistantRoute = currentDest?.hasRoute<Route.AiAssistant>() == true
    val showAppChrome = currentUser != null && !isAuthFlowRoute && !isAiAssistantRoute

    LaunchedEffect(currentUser, isAuthFlowRoute) {
        if (currentUser == null && currentDest != null && !isAuthFlowRoute) {
            textToolbar.hide()
            focusManager.clearFocus(force = true)
            navController.navigate(Route.Landing) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    val navigateTopLevel: (Route) -> Unit = { target ->
        textToolbar.hide()
        focusManager.clearFocus(force = true)
        navController.navigate(target) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (showAppChrome && currentDest?.hasRoute<Route.Dashboard>() == true) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            textToolbar.hide()
                            focusManager.clearFocus(force = true)
                            navController.navigate(Route.AiAssistant)
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Open Smart Link AI Assistant"
                            )
                        },
                        text = { Text("Ask AI") },
                        containerColor = NavyPrimary,
                        contentColor = GoldAccent,
                        modifier = Modifier.testTag("dashboard_ai_fab")
                    )
                }
            },
            bottomBar = {
                if (showAppChrome && !useNavRail) {
                    NavigationBar {
                        topDestinations.forEach { item ->
                            val selected = currentDest?.hasRoute(item.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = GoldAccent,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = NavyPrimary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                NetworkStatusBanner(
                    state = networkStatus,
                    onRecheckClick = { viewModel.recheckNetworkStatus() }
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (showAppChrome && useNavRail) {
                        NavigationRail {
                            topDestinations.forEach { item ->
                                val selected = currentDest?.hasRoute(item.route::class) == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = GoldAccent,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = NavyPrimary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("${item.testTag}_rail")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        NavHost(
                        navController = navController,
                        startDestination = startDestination
                    ) {
                        composable<Route.Landing> {
                            LandingScreen(
                                onSignInClick = { navController.navigate(Route.Auth(isRegister = false)) },
                                onRegisterClick = { navController.navigate(Route.Auth(isRegister = true)) },
                                onOpenLegal = { navController.navigate(Route.LegalCenter) }
                            )
                        }

                        composable<Route.Auth> { entry ->
                            val args = entry.toRoute<Route.Auth>()
                            AuthScreen(
                                initialRegister = args.isRegister,
                                viewModel = viewModel,
                                onAuthenticated = {
                                    navController.navigate(Route.Dashboard) {
                                        popUpTo<Route.Landing> { inclusive = true }
                                    }
                                },
                                onForgotPassword = { navController.navigate(Route.ForgotPassword) },
                                onOpenLegalDoc = { docId -> navController.navigate(Route.LegalDetail(docId)) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<Route.ForgotPassword> {
                            ForgotPasswordScreen(
                                viewModel = viewModel,
                                onDone = { navController.popBackStack() },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<Route.Dashboard> {
                            DashboardScreen(
                                viewModel = viewModel,
                                onOpenService = { service -> navigateToService(service, navController) },
                                onOpenBills = { cat, prov -> navController.navigate(Route.Bills(cat, prov)) },
                                onOpenWalletFunding = { navController.navigate(Route.WalletFunding) },
                                onOpenSecurity = { navController.navigate(Route.Security) },
                                onOpenAllServices = { navigateTopLevel(Route.Services) }
                            )
                        }

                        composable<Route.Services> {
                            ServicesExplorerScreen(
                                viewModel = viewModel,
                                onOpenService = { service -> navigateToService(service, navController) },
                                onOpenWalletFunding = { navigateTopLevel(Route.WalletFunding) }
                            )
                        }

                        composable<Route.Verification> { entry ->
                            val args = entry.toRoute<Route.Verification>()
                            VerificationScreen(
                                initialServiceId = args.serviceId,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<Route.Bills> { entry ->
                            val args = entry.toRoute<Route.Bills>()
                            BillPaymentScreen(
                                initialCategoryName = args.categoryName,
                                initialProviderCode = args.providerCode,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<Route.WalletFunding> {
                            WalletFundingScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<Route.ManualService> { entry ->
                            val args = entry.toRoute<Route.ManualService>()
                            ManualServiceScreen(
                                serviceId = args.serviceId,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<Route.History> {
                            HistoryScreen(
                                viewModel = viewModel,
                                onOpenWalletFunding = { navigateTopLevel(Route.WalletFunding) }
                            )
                        }

                        composable<Route.Security> {
                            SecurityScreen(
                                viewModel = viewModel,
                                onOpenLegalCenter = { navController.navigate(Route.LegalCenter) },
                                onOpenWalletFunding = { navigateTopLevel(Route.WalletFunding) },
                                onSignedOut = {
                                    navController.navigate(Route.Landing) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<Route.LegalCenter> {
                            LegalCenterScreen(
                                onOpenDocument = { docId -> navController.navigate(Route.LegalDetail(docId)) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<Route.LegalDetail> { entry ->
                            val args = entry.toRoute<Route.LegalDetail>()
                            LegalDetailScreen(
                                docId = args.docId,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<Route.AiAssistant> {
                            AiAssistantScreen(
                                viewModel = viewModel,
                                onOpenService = { service -> navigateToService(service, navController) },
                                onOpenBills = { cat, prov -> navController.navigate(Route.Bills(cat, prov)) },
                                onOpenWalletFunding = { navController.navigate(Route.WalletFunding) },
                                onOpenHistory = { navigateTopLevel(Route.History) },
                                onOpenLegal = { navController.navigate(Route.LegalCenter) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}

    selectedReceiptTx?.let { tx ->
        TransactionReceiptDialog(
            transaction = tx,
            onDismiss = { viewModel.dismissReceipt() },
            onCopied = { msg -> viewModel.postMessage(msg) },
            onBusyChange = { busy, msg ->
                if (busy) viewModel.beginBusy(msg) else viewModel.endBusy()
            }
        )
    }

    selectedVerificationRecord?.let { rec ->
        VerificationSlipDialog(
            record = rec,
            autoSavedLocation = lastAutoSavedSlipPath,
            onDismiss = { viewModel.dismissVerificationSlip() },
            onCopied = { msg -> viewModel.postMessage(msg) },
            onFetchServerPdf = { slipId -> viewModel.fetchServerSlipPdfBytes(slipId) },
            onBusyChange = { busy, msg ->
                if (busy) viewModel.beginBusy(msg) else viewModel.endBusy()
            }
        )
    }

    downloadedSlipModal?.let { modalState ->
        DownloadedSlipActionModal(
            state = modalState,
            userEmail = currentUser?.email.orEmpty(),
            onDismiss = { viewModel.dismissDownloadedSlipModal() },
            onMessage = { msg -> viewModel.postMessage(msg) },
            onBusyChange = { busy, msg ->
                if (busy) viewModel.beginBusy(msg) else viewModel.endBusy()
            }
        )
    }

    if (showBiometricSetupPrompt && currentUser != null && !isAuthFlowRoute) {
        val userEmail = currentUser?.email.orEmpty()
        val isCompatible = BiometricAuthHelper.isDeviceFingerprintCompatible(context)
        val launchInAppScan: () -> Unit = {
            val activity = BiometricAuthHelper.findFragmentActivity(context)
            if (activity == null) {
                viewModel.dismissBiometricSetupPrompt()
                viewModel.postMessage("Unable to launch fingerprint scanner. Activate from Account Security.")
            } else {
                BiometricAuthHelper.showFingerprintPrompt(
                    activity = activity,
                    title = "Enroll Fingerprint Sign-In",
                    subtitle = "Touch the sensor to register fingerprint for $userEmail",
                    negativeButtonText = "Not Now",
                    onSuccess = {
                        if (!viewModel.activateBiometricFromSession()) {
                            viewModel.dismissBiometricSetupPrompt()
                            viewModel.postMessage("Open Account Security to finish linking fingerprint.")
                        }
                    },
                    onError = { err -> viewModel.postMessage(err) }
                )
            }
        }
        val enrollLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) {
            if (BiometricAuthHelper.getCapability(context) == BiometricCapability.READY) {
                launchInAppScan()
            } else {
                viewModel.postMessage("Register at least one system fingerprint first, then tap Enroll Fingerprint.")
            }
        }
        if (isCompatible) {
            val biometricCapability = BiometricAuthHelper.getCapability(context)
            AlertDialog(
                onDismissRequest = { viewModel.dismissBiometricSetupPrompt() },
                icon = {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = "Enroll Fingerprint Sign-In",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                },
                title = {
                    Text("Enroll Fingerprint Sign-In?")
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (biometricCapability == BiometricCapability.READY) {
                                "Your device supports fingerprint authentication. Scan your finger now to register and activate one-touch fingerprint sign-in for $userEmail."
                            } else {
                                "Your device supports fingerprint sign-in, but no fingerprint is registered on Android yet. Tap Enroll Fingerprint to register your finger and activate sign-in for $userEmail."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val liveCap = BiometricAuthHelper.getCapability(context)
                            if (liveCap == BiometricCapability.READY) {
                                launchInAppScan()
                            } else {
                                if (!BiometricAuthHelper.launchBiometricEnrollment(enrollLauncher)) {
                                    viewModel.postMessage("Please register a fingerprint in Android Security Settings first, then tap Enroll Fingerprint.")
                                }
                            }
                        },
                        modifier = Modifier.testTag("biometric_popup_activate_button")
                    ) {
                        Text("Enroll Fingerprint")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { viewModel.dismissBiometricSetupPrompt() },
                        modifier = Modifier.testTag("biometric_popup_later_button")
                    ) {
                        Text("Not Now")
                    }
                }
            )
        }
    }

    FullScreenProcessingOverlay(
        visible = isBusy,
        message = busyMessage
    )
}
