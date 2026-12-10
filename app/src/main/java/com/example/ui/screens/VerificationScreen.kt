package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.CatalogData
import com.example.model.VerificationType
import com.example.ui.SmartLinkViewModel
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NimcGreen
import com.example.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun VerificationScreen(
    initialServiceId: String,
    viewModel: SmartLinkViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val verifications by viewModel.verifications.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(user?.uid) {
        viewModel.refreshHistorySilently()
    }

    val initialType = remember(initialServiceId) {
        when (initialServiceId) {
            "id_nin_ver", "id_nin_val", "id_slip_gen" -> VerificationType.NIN
            "id_nin_phone" -> VerificationType.NIN_PHONE
            "id_nin_demography" -> VerificationType.NIN_DEMOGRAPHY
            "id_bvn_ver", "id_premium_slip" -> VerificationType.BVN
            "id_bvn_retrieval" -> VerificationType.BVN_PHONE
            "id_cac_verification" -> VerificationType.CAC
            else -> VerificationType.NIN
        }
    }

    var selectedType by remember(initialType) { mutableStateOf(initialType) }
    var primaryInput by remember { mutableStateOf("") }
    var extraName by remember { mutableStateOf("") }
    var extraGender by remember { mutableStateOf("Male") }
    var extraDob by remember { mutableStateOf("15-04-1994") }

    val slipOptions = remember(selectedType, initialServiceId) {
        when {
            selectedType == VerificationType.NIN || selectedType == VerificationType.NIN_PHONE || selectedType == VerificationType.NIN_DEMOGRAPHY -> {
                if (initialServiceId == "id_slip_gen") CatalogData.ninSlipOptions else CatalogData.ninSlipOptions
            }
            selectedType == VerificationType.BVN || selectedType == VerificationType.BVN_PHONE -> CatalogData.bvnSlipOptions
            else -> emptyList()
        }
    }

    var selectedSlipId by remember(slipOptions, initialServiceId) {
        mutableStateOf(
            when {
                initialServiceId == "id_slip_gen" -> "NIN_PREMIUM_WHITE"
                slipOptions.isNotEmpty() -> slipOptions.first().id
                else -> "DIGITAL_REPORT"
            }
        )
    }

    var ndpaConsent by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var stepIndex by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showExpandedPreview by remember { mutableStateOf(false) }

    LaunchedEffect(selectedType) {
        primaryInput = ""
        extraName = ""
        errorMessage = null
        showExpandedPreview = false
    }

    val selectedSlip = slipOptions.firstOrNull { it.id == selectedSlipId }
    val previewDrawableRes = when (selectedSlip?.id) {
        "NIN_PREMIUM_WHITE" -> R.drawable.slip_preview_nin_premium
        "NIN_REGULAR" -> R.drawable.slip_preview_nin_regular
        "BVN_SLIP_1" -> R.drawable.slip_preview_bvn_slip
        "BVN_CARD" -> R.drawable.slip_preview_bvn_card
        else -> null
    }
    val activeFee = selectedSlip?.price ?: selectedType.defaultFee
    val walletBalance = user?.walletBalance ?: 0.0
    val isComingSoon = selectedType == VerificationType.NIN_PHONE || selectedType == VerificationType.NIN_DEMOGRAPHY

    val filteredVerifications = remember(verifications, selectedType) {
        verifications.filter { rec ->
            val isSuccessful = !rec.status.contains("FAIL", ignoreCase = true) &&
                !rec.status.contains("INVALID", ignoreCase = true)
            val matchesCategory = when (selectedType) {
                VerificationType.CAC -> rec.serviceType == VerificationType.CAC
                VerificationType.BVN, VerificationType.BVN_PHONE ->
                    rec.serviceType == VerificationType.BVN || rec.serviceType == VerificationType.BVN_PHONE
                VerificationType.NIN, VerificationType.NIN_PHONE, VerificationType.NIN_DEMOGRAPHY ->
                    rec.serviceType == VerificationType.NIN ||
                        rec.serviceType == VerificationType.NIN_PHONE ||
                        rec.serviceType == VerificationType.NIN_DEMOGRAPHY
            }
            isSuccessful && matchesCategory
        }
    }
    val recentSectionTitle = when (selectedType) {
        VerificationType.CAC -> "Recent CAC Verifications"
        VerificationType.BVN, VerificationType.BVN_PHONE -> "Recent BVN Identity Slips"
        else -> "Recent NIN Identity Slips"
    }

    val inputLabel = when (selectedType) {
        VerificationType.NIN -> "11-Digit National Identification Number (NIN)"
        VerificationType.NIN_PHONE, VerificationType.BVN_PHONE -> "Registered 11-Digit Nigerian Phone Number"
        VerificationType.NIN_DEMOGRAPHY -> "Candidate Full Name (First & Surname)"
        VerificationType.BVN -> "11-Digit Bank Verification Number (BVN)"
        VerificationType.CAC -> "RC / BN Number or Registered Company Name"
    }

    val inputPlaceholder = when (selectedType) {
        VerificationType.NIN -> "e.g. 12345678901"
        VerificationType.NIN_PHONE, VerificationType.BVN_PHONE -> "e.g. 08031234567"
        VerificationType.NIN_DEMOGRAPHY -> "e.g. Abubakar Muhammad"
        VerificationType.BVN -> "e.g. 22233344455"
        VerificationType.CAC -> "e.g. RC 9347502"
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
                    modifier = Modifier.testTag("verification_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(selectedType.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Wallet Balance: ${Formatters.formatNaira(walletBalance, true)}",
                        fontFamily = FontFamily.SansSerif,
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldSuccess
                    )
                }
            }
        }

        // Verification Type Switcher
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VerificationType.entries.forEach { type ->
                    val chipLabel = when (type) {
                        VerificationType.NIN_PHONE -> "NIN Phone (Soon)"
                        VerificationType.NIN_DEMOGRAPHY -> "NIN Demography (Soon)"
                        else -> type.name.replace("_", " ")
                    }
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        label = { Text(chipLabel) },
                        modifier = Modifier.testTag("ver_type_${type.name.lowercase()}")
                    )
                }
            }
        }

        // Primary Input & Parameters Form
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isComingSoon) {
                        Surface(
                            color = AmberAccent.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = "Coming Soon",
                                        tint = AmberAccent
                                    )
                                    Text(
                                        text = "Coming Soon",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AmberAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "${selectedType.title.replace(" (Coming Soon)", "")} is currently undergoing NIMC gateway upgrade and will be enabled shortly.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                OutlinedButton(
                                    onClick = { selectedType = VerificationType.NIN },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("switch_to_nin_button")
                                ) {
                                    Text("Use 11-Digit NIN Verification")
                                }
                            }
                        }

                        Button(
                            enabled = false,
                            onClick = {},
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("verification_submit_button")
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Coming Soon")
                        }
                    } else {
                    val useNumberPad = selectedType in listOf(
                        VerificationType.NIN,
                        VerificationType.BVN,
                        VerificationType.NIN_PHONE,
                        VerificationType.BVN_PHONE
                    )
                    val supportingRule = when (selectedType) {
                        VerificationType.NIN, VerificationType.BVN ->
                            "${primaryInput.length}/11 digits • Digits only"
                        VerificationType.NIN_PHONE, VerificationType.BVN_PHONE ->
                            "${primaryInput.length}/11 digits • Must start with 0"
                        else -> null
                    }

                    OutlinedTextField(
                        value = primaryInput,
                        onValueChange = { input ->
                            primaryInput = when (selectedType) {
                                VerificationType.NIN, VerificationType.BVN ->
                                    Formatters.filterDigits(input, 11)
                                VerificationType.NIN_PHONE, VerificationType.BVN_PHONE ->
                                    Formatters.filterNigerianPhoneInput(input)
                                else -> input
                            }
                            errorMessage = null
                        },
                        label = { Text(inputLabel) },
                        placeholder = { Text(inputPlaceholder) },
                        supportingText = supportingRule?.let { hint -> { Text(hint) } },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (useNumberPad) KeyboardType.Number else KeyboardType.Text
                        ),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verification_primary_input")
                    )

                    val isNinOrBvnType = selectedType in listOf(
                        VerificationType.NIN,
                        VerificationType.NIN_PHONE,
                        VerificationType.NIN_DEMOGRAPHY,
                        VerificationType.BVN,
                        VerificationType.BVN_PHONE
                    )
                    if (selectedType == VerificationType.NIN_DEMOGRAPHY) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = extraGender,
                                onValueChange = { extraGender = it },
                                label = { Text("Gender") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("verification_gender_input")
                            )
                            OutlinedTextField(
                                value = extraDob,
                                onValueChange = { extraDob = it },
                                label = { Text("Date of Birth") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("verification_dob_input")
                            )
                        }
                    } else if (!isNinOrBvnType) {
                        OutlinedTextField(
                            value = extraName,
                            onValueChange = { extraName = it },
                            label = { Text("Holder Reference Name (Optional)") },
                            placeholder = { Text("Leave blank to auto-resolve registry record") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verification_optional_name_input")
                        )
                    }

                    // Slip Format Options (NIN / BVN)
                    if (slipOptions.isNotEmpty()) {
                        Text(
                            text = "Select Slip / Card Format",
                            style = MaterialTheme.typography.titleSmall
                        )
                        slipOptions.forEach { option ->
                            val selected = selectedSlipId == option.id
                            Surface(
                                onClick = { selectedSlipId = option.id },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("slip_option_${option.id.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { selectedSlipId = option.id }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(option.name, style = MaterialTheme.typography.titleSmall)
                                            Surface(
                                                color = NimcGreen.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = option.badge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = NimcGreen,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${option.dimensions} • ${option.description}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = Formatters.formatNaira(option.price),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (selectedSlip != null && previewDrawableRes != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("selected_slip_preview_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Visibility,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "Selected ${selectedSlip.name} Preview",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${selectedSlip.dimensions} • ${Formatters.formatNaira(selectedSlip.price)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { showExpandedPreview = true },
                                            modifier = Modifier.testTag("expand_slip_preview_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ZoomIn,
                                                contentDescription = "Enlarge ${selectedSlip.name} preview",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showExpandedPreview = true }
                                            .testTag("selected_slip_preview_image")
                                    ) {
                                        Image(
                                            painter = painterResource(id = previewDrawableRes),
                                            contentDescription = "${selectedSlip.name} sample preview",
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    }

                                    Text(
                                        text = "Sample layout preview • Tap image to enlarge",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Mandatory NDPA 2023 Consent Checkbox
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = ndpaConsent,
                                onCheckedChange = { ndpaConsent = it },
                                modifier = Modifier.testTag("verification_ndpa_checkbox")
                            )
                            Text(
                                text = "I confirm explicit data-owner consent in compliance with NDPA 2023 before querying registry records.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (isNinOrBvnType) {
                        Surface(
                            color = AmberAccent.copy(alpha = 0.11f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("nin_bvn_invalid_fee_note")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "Lookup Fee Notice",
                                    tint = AmberAccent,
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(18.dp)
                                )
                                Text(
                                    text = "Note: If you enter an invalid or wrong NIN/BVN and it returns \"No Record Found\", ₦50 will be deducted from your wallet instead of the full slip/card price. Verified slips/cards auto-download to your device storage immediately.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (isProcessing) {
                        val stepText = when (stepIndex) {
                            1 -> "Step 1/3: Validating input format & wallet funds..."
                            2 -> "Step 2/3: Querying verification gateway (Identro / Lumiid)..."
                            else -> "Step 3/3: Overlaying data & saving PDF to device storage..."
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stepText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LinearProgressIndicator(
                                progress = { stepIndex / 3f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        enabled = !isProcessing,
                        onClick = {
                            errorMessage = null
                            if (!ndpaConsent) {
                                errorMessage = "Please confirm NDPA 2023 identity-owner consent before proceeding."
                                return@Button
                            }
                            val inputCheck = Formatters.validateVerificationInput(selectedType, primaryInput)
                            if (!inputCheck.valid) {
                                errorMessage = inputCheck.error
                                return@Button
                            }
                            coroutineScope.launch {
                                isProcessing = true
                                stepIndex = 1
                                delay(260)
                                stepIndex = 2
                                delay(320)
                                stepIndex = 3
                                delay(220)
                                val result = viewModel.runVerification(
                                    serviceType = selectedType,
                                    primaryInput = primaryInput,
                                    slipFormat = selectedSlip?.name ?: "Official Registry Report",
                                    fee = activeFee,
                                    extraName = extraName,
                                    extraGender = extraGender,
                                    extraDob = extraDob,
                                    extraBank = ""
                                )
                                isProcessing = false
                                result.onFailure { errorMessage = it.message }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("verification_submit_button")
                    ) {
                        val isCardSelected = selectedSlip?.name?.contains("Card", ignoreCase = true) == true
                        val actionLabel = if (isCardSelected) {
                            "Verify & Generate Card (${Formatters.formatNaira(activeFee)})"
                        } else {
                            "Verify & Generate Slip (${Formatters.formatNaira(activeFee)})"
                        }
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(actionLabel)
                    }
                    }
                }
            }
        }

        // Recent Verifications filtered to the selected identity/corporate category
        item {
            Text(recentSectionTitle, style = MaterialTheme.typography.titleMedium)
        }
        if (filteredVerifications.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No ${recentSectionTitle.removePrefix("Recent ").lowercase()} generated yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filteredVerifications.take(5), key = { it.id }) { record ->
                Card(
                    onClick = { viewModel.openVerificationSlip(record) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ver_history_card_${record.id}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Badge,
                            contentDescription = record.serviceTitle,
                            tint = NimcGreen,
                            modifier = Modifier.size(30.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(record.fullName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${record.serviceTitle} • ${record.slipFormat}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Ref: ${record.reference} • ${Formatters.formatDateTime(record.createdAt)}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Verified",
                            tint = EmeraldSuccess
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showExpandedPreview && selectedSlip != null && previewDrawableRes != null) {
        Dialog(
            onDismissRequest = { showExpandedPreview = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("expanded_slip_preview_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedSlip.name} Sample",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${selectedSlip.dimensions} • ${Formatters.formatNaira(selectedSlip.price)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showExpandedPreview = false },
                            modifier = Modifier.testTag("close_expanded_preview_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close preview"
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = previewDrawableRes),
                            contentDescription = "${selectedSlip.name} full preview",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Button(
                        onClick = { showExpandedPreview = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("done_expanded_preview_button")
                    ) {
                        Text("Close Preview")
                    }
                }
            }
        }
    }
}
