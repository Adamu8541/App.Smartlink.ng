package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.example.util.BiometricAuthHelper
import com.example.util.BiometricCapability
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.SmartLinkViewModel
import com.example.ui.components.SmartLinkLogoMark
import com.example.ui.components.openWhatsAppDesk
import com.example.ui.theme.BlueAccent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters

private data class HeroSlide(
    val drawableRes: Int,
    val tag: String,
    val caption: String,
    val contentDescription: String
)

@Composable
fun LandingScreen(
    onSignInClick: () -> Unit,
    onRegisterClick: () -> Unit,
    onOpenLegal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var expandedFaqIndex by remember { mutableStateOf<Int?>(0) }

    val heroSlides = remember {
        listOf(
            HeroSlide(
                drawableRes = R.drawable.img_hero_portal,
                tag = "Identity & Slips",
                caption = "Instant NIN, BVN & CR80 Plastic ID Cards",
                contentDescription = "SmartLink NG NIN, BVN, Data, Airtime, Electricity, Exam PINs and CAC services"
            ),
            HeroSlide(
                drawableRes = R.drawable.img_slide_corporate,
                tag = "Corporate & Legal",
                caption = "CAC Incorporation, Tax ID, SCUML & Affidavits",
                contentDescription = "CAC Business Name and Limited Company Incorporation with Tax ID and SCUML"
            ),
            HeroSlide(
                drawableRes = R.drawable.img_slide_utilities,
                tag = "VTU, Bills & Wallet",
                caption = "Cheap SME Data, DisCo Power Tokens & Exam PINs",
                contentDescription = "Naira Wallet for instant SME Data, Electricity Tokens, Cable TV and Exam PINs"
            )
        )
    }
    val pagerState = rememberPagerState(pageCount = { heroSlides.size })
    val pagerScope = rememberCoroutineScope()

    LaunchedEffect(pagerState) {
        while (true) {
            delay(4000L)
            if (!pagerState.isScrollInProgress) {
                val nextPage = (pagerState.currentPage + 1) % heroSlides.size
                pagerState.animateScrollToPage(nextPage)
            }
        }
    }

    val faqs = remember {
        listOf(
            "Are NIN and BVN verifications instant?" to "Yes. SmartLink NG performs real-time identity queries with deterministic tracking IDs, QR verification seals, and downloadable slip previews in seconds.",
            "How does wallet funding work?" to "Each registered account receives a dedicated PalmPay Virtual NUBAN account. Transfers and card top-ups credit your Naira wallet immediately.",
            "Can I register my Business Name or LTD Company?" to "Yes. Submit Business Name (₦28,000) or Limited Company (₦35,000) filings directly inside the app with live status tracking, or reach our CAC NGO & SCUML WhatsApp desk.",
            "Is my identity data NDPA 2023 compliant?" to "Smart Link Computer Business (CAC RC 9347502) strictly enforces user consent before identity queries and masks stored identifiers."
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmartLinkLogoMark()
                OutlinedButton(
                    onClick = onSignInClick,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("landing_top_signin_button")
                ) {
                    Text("Sign In")
                }
            }

            // Hero Card
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    BoxWithConstraints(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val isCompactWidth = maxWidth <= 460.dp
                        val bannerHeight = if (isCompactWidth) {
                            (maxWidth * 1.26f).coerceIn(320.dp, 460.dp)
                        } else {
                            460.dp
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(bannerHeight)
                                .background(Color(0xFFF3F8FF))
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("landing_hero_pager")
                            ) { page ->
                                val slide = heroSlides[page]
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Image(
                                        painter = painterResource(id = slide.drawableRes),
                                        contentDescription = slide.contentDescription,
                                        contentScale = if (isCompactWidth) ContentScale.Crop else ContentScale.Fit,
                                        alignment = Alignment.TopCenter,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    0.66f to Color.Transparent,
                                                    1.0f to NavyDeep.copy(alpha = 0.86f)
                                                )
                                            )
                                    )
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Surface(
                                            color = EmeraldSuccess,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = slide.tag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = slide.caption,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                heroSlides.forEachIndexed { index, _ ->
                                    val isSelected = pagerState.currentPage == index
                                    val dotWidth by animateDpAsState(
                                        targetValue = if (isSelected) 22.dp else 8.dp,
                                        label = "hero_dot_width"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .height(8.dp)
                                            .width(dotWidth)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) EmeraldSuccess else Color.White.copy(alpha = 0.55f)
                                            )
                                            .clickable {
                                                pagerScope.launch {
                                                    pagerState.animateScrollToPage(index)
                                                }
                                            }
                                            .testTag("landing_slide_indicator_$index")
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Nigeria's All-in-One Identity, Corporate & Utility Portal",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = "Verify NIN & BVN profiles, generate CR80 plastic slips, incorporate CAC businesses, purchase VTU data, power tokens, and exam PINs from one unified Naira wallet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.86f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onRegisterClick,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("landing_get_started_button")
                            ) {
                                Text("Create Account", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            OutlinedButton(
                                onClick = onSignInClick,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("landing_signin_button")
                            ) {
                                Text("Login")
                            }
                        }
                    }
                }
            }

            // Metrics Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile("99.9%", "API Uptime", Modifier.weight(1f))
                MetricTile("< 2s", "Instant Lookup", Modifier.weight(1f))
                MetricTile("NDPA", "2023 Compliant", Modifier.weight(1f))
            }

            // Core Capabilities Preview
            Text(
                text = "Core Platform Services",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LandingFeatureRow(
                    icon = Icons.Default.Fingerprint,
                    title = "NIN, BVN & Slip Generation",
                    subtitle = "Regular and Premium CR80 Plastic identity slips with QR seals."
                )
                LandingFeatureRow(
                    icon = Icons.Default.Business,
                    title = "CAC Verification & Incorporation",
                    subtitle = "Instant RC/BN checks, Business Name & LTD filings."
                )
                LandingFeatureRow(
                    icon = Icons.Default.Bolt,
                    title = "VTU Data, 12 DisCos & Exam PINs",
                    subtitle = "Discounted MTN/Airtel/Glo/9mobile data, prepaid electricity tokens, DStv & WAEC/JAMB."
                )
            }

            // FAQs
            Text(
                text = "Frequently Asked Questions",
                style = MaterialTheme.typography.titleLarge
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                faqs.forEachIndexed { index, (question, answer) ->
                    val expanded = expandedFaqIndex == index
                    Card(
                        onClick = { expandedFaqIndex = if (expanded) null else index },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = question,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (expanded) "Collapse FAQ" else "Expand FAQ"
                                )
                            }
                            if (expanded) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = answer,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Support & Legal Footer
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Need Assistance?",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Smart Link Computer Business • +234 808 549 0982 • Smartlinkcomputerbusiness@gmail.com",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { openWhatsAppDesk(context, "General Portal Inquiry") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("landing_whatsapp_button")
                        ) {
                            Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("WhatsApp Desk")
                        }
                        OutlinedButton(
                            onClick = onOpenLegal,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("landing_legal_button")
                        ) {
                            Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Legal Center")
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun MetricTile(value: String, label: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LandingFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun authInputColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
    unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
    cursorColor = MaterialTheme.colorScheme.primary
)

@Composable
fun AuthScreen(
    initialRegister: Boolean,
    viewModel: SmartLinkViewModel,
    onAuthenticated: () -> Unit,
    onForgotPassword: () -> Unit,
    onOpenLegalDoc: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isRegisterMode by remember(initialRegister) { mutableStateOf(initialRegister) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var acceptedPolicies by remember { mutableStateOf(false) }
    var acceptedKycLaw by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val biometricEnabled by viewModel.biometricEnabled.collectAsStateWithLifecycle()
    val biometricSavedEmail by viewModel.biometricSavedEmail.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val customBackendUrl by viewModel.customBackendUrl.collectAsStateWithLifecycle()
    val customBackendProvidersOnly by viewModel.customBackendProvidersOnly.collectAsStateWithLifecycle()
    var showServerUrlDialog by remember { mutableStateOf(false) }
    var serverUrlDraft by remember(customBackendUrl) { mutableStateOf(customBackendUrl) }
    var providersOnlyDraft by remember(customBackendProvidersOnly) { mutableStateOf(customBackendProvidersOnly) }
    val context = LocalContext.current
    val biometricCapability = BiometricAuthHelper.getCapability(context)
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val textToolbar = LocalTextToolbar.current
    val inputColors = authInputColors()
    val inputShape = RoundedCornerShape(12.dp)

    val nameBringIntoView = remember { BringIntoViewRequester() }
    val phoneBringIntoView = remember { BringIntoViewRequester() }
    val emailBringIntoView = remember { BringIntoViewRequester() }
    val passwordBringIntoView = remember { BringIntoViewRequester() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("auth_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                SmartLinkLogoMark(compact = true)
            }

            TabRow(
                selectedTabIndex = if (isRegisterMode) 1 else 0,
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
            ) {
                Tab(
                    selected = !isRegisterMode,
                    onClick = {
                        textToolbar.hide()
                        focusManager.clearFocus(force = true)
                        isRegisterMode = false
                        localError = null
                    },
                    text = { Text("Sign In") },
                    modifier = Modifier.testTag("auth_tab_signin")
                )
                Tab(
                    selected = isRegisterMode,
                    onClick = {
                        textToolbar.hide()
                        focusManager.clearFocus(force = true)
                        isRegisterMode = true
                        localError = null
                    },
                    text = { Text("Create Account") },
                    modifier = Modifier.testTag("auth_tab_register")
                )
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = if (isRegisterMode) "Create SmartLink Account" else "Welcome Back",
                        style = MaterialTheme.typography.titleLarge
                    )

                    if (isRegisterMode) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = {
                                fullName = it
                                localError = null
                            },
                            label = { Text("Full Legal Name") },
                            placeholder = { Text("e.g. Abubakar Muhammad") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            singleLine = true,
                            shape = inputShape,
                            colors = inputColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(nameBringIntoView)
                                .onFocusEvent { state ->
                                    if (state.isFocused) {
                                        scope.launch {
                                            delay(150)
                                            nameBringIntoView.bringIntoView()
                                        }
                                    }
                                }
                                .testTag("auth_fullname_input")
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = {
                                phone = Formatters.filterNigerianPhoneInput(it)
                                localError = null
                            },
                            label = { Text("Nigerian Phone Number") },
                            placeholder = { Text("e.g. 08031234567") },
                            supportingText = { Text("${phone.length}/11 digits • Must start with 0") },
                            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            singleLine = true,
                            shape = inputShape,
                            colors = inputColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(phoneBringIntoView)
                                .onFocusEvent { state ->
                                    if (state.isFocused) {
                                        scope.launch {
                                            delay(150)
                                            phoneBringIntoView.bringIntoView()
                                        }
                                    }
                                }
                                .testTag("auth_phone_input")
                        )
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            localError = null
                        },
                        label = { Text("Email Address") },
                        placeholder = { Text("you@example.com") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        singleLine = true,
                        shape = inputShape,
                        colors = inputColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(emailBringIntoView)
                            .onFocusEvent { state ->
                                if (state.isFocused) {
                                    scope.launch {
                                        delay(150)
                                        emailBringIntoView.bringIntoView()
                                    }
                                }
                            }
                            .testTag("auth_email_input")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            localError = null
                        },
                        label = { Text("Password") },
                        placeholder = { Text("Enter your password") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle Password Visibility"
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        ),
                        singleLine = true,
                        shape = inputShape,
                        colors = inputColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(passwordBringIntoView)
                            .onFocusEvent { state ->
                                if (state.isFocused) {
                                    scope.launch {
                                        delay(150)
                                        passwordBringIntoView.bringIntoView()
                                    }
                                }
                            }
                            .testTag("auth_password_input")
                    )

                    if (isRegisterMode) {
                        HorizontalDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = acceptedPolicies,
                                onCheckedChange = { acceptedPolicies = it },
                                modifier = Modifier.testTag("register_policy_checkbox")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "I accept the SmartLink Privacy Policy & Terms of Service.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        text = "Read Privacy",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable { onOpenLegalDoc("privacy-policy") }
                                    )
                                    Text(
                                        text = "Read Terms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable { onOpenLegalDoc("terms-of-service") }
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = acceptedKycLaw,
                                onCheckedChange = { acceptedKycLaw = it },
                                modifier = Modifier.testTag("register_kyc_checkbox")
                            )
                            Text(
                                text = "I agree to obtain identity-holder consent under NDPA 2023 before running NIN/BVN verifications.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onOpenLegalDoc("kyc-notice") }
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = onForgotPassword,
                                modifier = Modifier.testTag("forgot_password_link")
                            ) {
                                Text("Forgot Password?")
                            }
                        }
                    }

                    if (!localError.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = localError.orEmpty(),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (isRegisterMode && localError.orEmpty().contains("sign in instead", ignoreCase = true)) {
                                    TextButton(
                                        onClick = {
                                            isRegisterMode = false
                                            localError = null
                                        },
                                        modifier = Modifier.testTag("switch_to_signin_button")
                                    ) {
                                        Text("Switch to Sign In")
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        enabled = !isBusy,
                        onClick = {
                            textToolbar.hide()
                            focusManager.clearFocus(force = true)
                            localError = null
                            if (isRegisterMode) {
                                if (!acceptedPolicies || !acceptedKycLaw) {
                                    localError = "Please accept both legal & NDPA consent checkboxes to continue."
                                    return@Button
                                }
                                scope.launch {
                                    viewModel.register(fullName, email, phone, password)
                                        .onSuccess { onAuthenticated() }
                                        .onFailure { localError = it.message }
                                }
                            } else {
                                scope.launch {
                                    viewModel.signIn(email, password, rememberForBiometric = false)
                                        .onSuccess { onAuthenticated() }
                                        .onFailure { localError = it.message }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("auth_submit_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (isRegisterMode) "Creating Account..." else "Login...")
                        } else {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isRegisterMode) "Create Account" else "Sign In")
                        }
                    }

                    val isCompatible = BiometricAuthHelper.isDeviceFingerprintCompatible(context)
                    if (!isRegisterMode && isCompatible) {
                        HorizontalDivider()
                        Surface(
                            onClick = {
                                if (isBusy) return@Surface
                                textToolbar.hide()
                                focusManager.clearFocus(force = true)
                                localError = null
                                val liveCap = BiometricAuthHelper.getCapability(context)
                                when {
                                    liveCap == BiometricCapability.NONE_ENROLLED -> {
                                        localError = "No system fingerprint is enrolled on this device yet. Sign in with your password to start fingerprint enrollment."
                                    }
                                    !biometricEnabled || biometricSavedEmail.isNullOrBlank() -> {
                                        localError = "Sign in with your email and password first, then enroll your fingerprint from the activation pop-up or Security Settings."
                                    }
                                    else -> {
                                        val activity = BiometricAuthHelper.findFragmentActivity(context)
                                        if (activity == null) {
                                            localError = "Unable to launch fingerprint prompt from current window."
                                        } else {
                                            BiometricAuthHelper.showFingerprintPrompt(
                                                activity = activity,
                                                title = "Sign in with Fingerprint",
                                                subtitle = "Verify fingerprint for ${biometricSavedEmail.orEmpty()}",
                                                negativeButtonText = "Use Password",
                                                onSuccess = {
                                                    scope.launch {
                                                        viewModel.signInWithBiometric()
                                                            .onSuccess { onAuthenticated() }
                                                            .onFailure { localError = it.message }
                                                    }
                                                },
                                                onError = { err -> localError = err }
                                            )
                                        }
                                    }
                                }
                            },
                            enabled = !isBusy,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_biometric_signin_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape,
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Fingerprint,
                                            contentDescription = "Sign in with Fingerprint",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Sign in with Fingerprint",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (biometricEnabled && !biometricSavedEmail.isNullOrBlank()) {
                                            "Touch sensor • Ready for $biometricSavedEmail"
                                        } else if (biometricCapability == BiometricCapability.NONE_ENROLLED) {
                                            "Sign in with password to enroll fingerprint"
                                        } else {
                                            "Tap after signing in to register your fingerprint"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "API Host: ${cloudSyncState.backendHost}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                serverUrlDraft = customBackendUrl
                                providersOnlyDraft = customBackendProvidersOnly
                                showServerUrlDialog = true
                            },
                            modifier = Modifier.testTag("auth_change_server_button")
                        ) {
                            Text("Render / Server URL")
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showServerUrlDialog) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) showServerUrlDialog = false },
            title = { Text("Render / Backend Domain") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your Render backend URL where your Identro, Lumiid, and Bigisub API keys are hosted.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = serverUrlDraft,
                        onValueChange = { serverUrlDraft = it },
                        label = { Text("Render Domain URL") },
                        placeholder = { Text("https://your-service.onrender.com") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_render_url_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Identity & Bills only (keep Auth on default)",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = providersOnlyDraft,
                            onCheckedChange = { providersOnlyDraft = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    onClick = {
                        scope.launch {
                            viewModel.saveCustomBackendUrl(serverUrlDraft, providersOnlyDraft)
                                .onSuccess { showServerUrlDialog = false }
                                .onFailure { localError = it.message }
                        }
                    },
                    modifier = Modifier.testTag("auth_save_render_url_button")
                ) {
                    Text(if (isBusy) "Testing..." else "Save & Connect")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isBusy,
                    onClick = { showServerUrlDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

private enum class ForgotStep {
    EMAIL,
    OTP_AND_PASSWORD,
    SUCCESS
}

@Composable
fun ForgotPasswordScreen(
    viewModel: SmartLinkViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var step by remember { mutableStateOf(ForgotStep.EMAIL) }
    var email by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var infoBanner by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var successMsg by remember { mutableStateOf("Your password has been reset successfully. You can now sign in with your new password.") }
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val inputColors = authInputColors()
    val inputShape = RoundedCornerShape(12.dp)

    BackHandler(enabled = step == ForgotStep.OTP_AND_PASSWORD) {
        errorMsg = null
        step = ForgotStep.EMAIL
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (step == ForgotStep.OTP_AND_PASSWORD) {
                            errorMsg = null
                            step = ForgotStep.EMAIL
                        } else {
                            onBack()
                        }
                    },
                    modifier = Modifier.testTag("forgot_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("Account Recovery", style = MaterialTheme.typography.titleLarge)
            }

            // Step Progress Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    ForgotStep.EMAIL to "1. Email",
                    ForgotStep.OTP_AND_PASSWORD to "2. Verify OTP",
                    ForgotStep.SUCCESS to "3. Complete"
                ).forEach { (stepKey, label) ->
                    val isCurrent = step == stepKey
                    val isCompleted = step.ordinal > stepKey.ordinal
                    Surface(
                        color = when {
                            isCompleted -> EmeraldSuccess.copy(alpha = 0.14f)
                            isCurrent -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isCurrent || isCompleted) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isCompleted -> EmeraldSuccess
                                isCurrent -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            maxLines = 1
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (step) {
                        ForgotStep.EMAIL -> {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Security,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "OTP VERIFICATION",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text(
                                text = "Forgot Password?",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Enter your registered email address below and we will send a 6-digit OTP verification code to reset your password.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = email,
                                onValueChange = {
                                    email = it
                                    errorMsg = null
                                },
                                label = { Text("Registered Email Address") },
                                placeholder = { Text("name@example.com") },
                                leadingIcon = {
                                    Icon(Icons.Default.Email, contentDescription = null)
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                shape = inputShape,
                                colors = inputColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reset_email_input")
                            )

                            if (!errorMsg.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = errorMsg.orEmpty(),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            Button(
                                enabled = !isBusy,
                                onClick = {
                                    errorMsg = null
                                    scope.launch {
                                        viewModel.requestPasswordResetOtp(email)
                                            .onSuccess { msg ->
                                                infoBanner = msg
                                                otpCode = ""
                                                newPassword = ""
                                                confirmPassword = ""
                                                step = ForgotStep.OTP_AND_PASSWORD
                                            }
                                            .onFailure { err ->
                                                errorMsg = err.message
                                            }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("send_otp_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Sending OTP...")
                                } else {
                                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Send 6-Digit OTP")
                                }
                            }

                            TextButton(
                                enabled = !isBusy,
                                onClick = {
                                    val clean = email.trim()
                                    if (clean.isEmpty() || !clean.contains("@")) {
                                        errorMsg = "Enter your registered email address first."
                                    } else {
                                        errorMsg = null
                                        infoBanner = "Enter the 6-digit OTP sent to $clean and set a new password."
                                        step = ForgotStep.OTP_AND_PASSWORD
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .testTag("already_have_otp_button")
                            ) {
                                Text("Already have an OTP code?")
                            }
                        }

                        ForgotStep.OTP_AND_PASSWORD -> {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.MarkEmailRead,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = infoBanner ?: "Enter the 6-digit OTP code sent to ${email.trim().lowercase()} and choose your new password.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = otpCode,
                                onValueChange = { input ->
                                    otpCode = Formatters.filterDigits(input, 6)
                                    errorMsg = null
                                },
                                label = { Text("6-Digit OTP Code") },
                                placeholder = { Text("e.g. 482910") },
                                supportingText = { Text("${otpCode.length}/6 digits • Numbers only") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = inputShape,
                                colors = inputColors,
                                textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reset_otp_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Didn't receive the code?",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    enabled = !isBusy,
                                    onClick = {
                                        errorMsg = null
                                        scope.launch {
                                            viewModel.requestPasswordResetOtp(email)
                                                .onSuccess { msg -> infoBanner = msg }
                                                .onFailure { err -> errorMsg = err.message }
                                        }
                                    },
                                    modifier = Modifier.testTag("resend_otp_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Resend OTP")
                                }
                            }

                            OutlinedTextField(
                                value = newPassword,
                                onValueChange = {
                                    newPassword = it
                                    errorMsg = null
                                },
                                label = { Text("New Password") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = "Toggle password visibility"
                                        )
                                    }
                                },
                                singleLine = true,
                                shape = inputShape,
                                colors = inputColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reset_new_password_input")
                            )

                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it
                                    errorMsg = null
                                },
                                label = { Text("Confirm New Password") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                        Icon(
                                            imageVector = if (confirmPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = "Toggle confirm password visibility"
                                        )
                                    }
                                },
                                singleLine = true,
                                shape = inputShape,
                                colors = inputColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reset_confirm_password_input")
                            )

                            val hasMinLen = newPassword.length >= 6
                            val hasDigit = newPassword.any { it.isDigit() }
                            val matches = confirmPassword.isNotEmpty() && newPassword == confirmPassword
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = if (hasMinLen) "✓ 6+ chars" else "• 6+ chars",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasMinLen) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (hasDigit) "✓ Number" else "• Number",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasDigit) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (matches) "✓ Match" else "• Match",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (matches) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!errorMsg.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = errorMsg.orEmpty(),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            Button(
                                enabled = !isBusy,
                                onClick = {
                                    errorMsg = null
                                    val otpCheck = Formatters.validateOtp(otpCode)
                                    when {
                                        !otpCheck.valid -> {
                                            errorMsg = otpCheck.error
                                        }
                                        newPassword.length < 6 -> {
                                            errorMsg = "New password must be at least 6 characters."
                                        }
                                        newPassword != confirmPassword -> {
                                            errorMsg = "New password and confirmation do not match."
                                        }
                                        else -> {
                                            scope.launch {
                                                viewModel.verifyOtpAndResetPassword(email, otpCode, newPassword)
                                                    .onSuccess { msg ->
                                                        successMsg = msg
                                                        step = ForgotStep.SUCCESS
                                                    }
                                                    .onFailure { err ->
                                                        errorMsg = err.message
                                                    }
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("reset_submit_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Verifying OTP...")
                                } else {
                                    Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Verify OTP & Reset Password")
                                }
                            }

                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = {
                                    errorMsg = null
                                    step = ForgotStep.EMAIL
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("change_email_button")
                            ) {
                                Text("Change Email Address")
                            }
                        }

                        ForgotStep.SUCCESS -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = EmeraldSuccess.copy(alpha = 0.14f),
                                    shape = CircleShape,
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = "Password Reset Successful",
                                            tint = EmeraldSuccess,
                                            modifier = Modifier.size(36.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Password Reset Complete!",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = successMsg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onDone,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("reset_done_button")
                                ) {
                                    Text("Back to Sign In")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
