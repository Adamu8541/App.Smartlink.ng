package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CatalogData
import com.example.model.BillCategoryType
import com.example.model.BillPlan
import com.example.model.CustomerValidationInfo
import com.example.ui.SmartLinkViewModel
import com.example.ui.components.ProvideSafeTextToolbar
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NimcGreen
import com.example.util.Formatters

@Composable
fun BillPaymentScreen(
    initialCategoryName: String,
    initialProviderCode: String,
    viewModel: SmartLinkViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val textToolbar = LocalTextToolbar.current

    val startCategory = remember(initialCategoryName) {
        BillCategoryType.entries.firstOrNull { it.name == initialCategoryName } ?: BillCategoryType.DATA
    }

    var selectedCategory by remember(startCategory) { mutableStateOf(startCategory) }

    val providersForCategory = remember(selectedCategory) {
        CatalogData.billProviders.filter { it.category == selectedCategory }
    }

    var selectedProviderCode by remember(selectedCategory, initialProviderCode) {
        val defaultCode = if (initialProviderCode.isNotBlank() && providersForCategory.any { it.code == initialProviderCode }) {
            initialProviderCode
        } else {
            providersForCategory.firstOrNull()?.code.orEmpty()
        }
        mutableStateOf(defaultCode)
    }

    val selectedProvider = providersForCategory.firstOrNull { it.code == selectedProviderCode }
        ?: providersForCategory.first()

    var dataTypeFilter by remember { mutableStateOf("ALL") }
    var validityFilter by remember { mutableStateOf("ALL") }
    var meterType by remember { mutableStateOf("PREPAID") }
    var customerId by remember { mutableStateOf("") }
    var customAmountText by remember { mutableStateOf("") }
    var validationInfo by remember { mutableStateOf<CustomerValidationInfo?>(null) }

    var availablePlans by remember(selectedCategory, selectedProvider.code) {
        mutableStateOf(
            CatalogData.billPlans.filter {
                it.category == selectedCategory && it.providerCode.equals(selectedProvider.code, ignoreCase = true)
            }
        )
    }
    var isLoadingPlans by remember { mutableStateOf(false) }

    val plansForProvider = remember(availablePlans, selectedCategory, selectedProvider.code, dataTypeFilter, validityFilter) {
        availablePlans.filter { plan ->
            val baseMatch = plan.category == selectedCategory && plan.providerCode.equals(selectedProvider.code, ignoreCase = true)
            val typeMatch = selectedCategory != BillCategoryType.DATA ||
                dataTypeFilter == "ALL" ||
                plan.dataType.contains(dataTypeFilter, ignoreCase = true)
            val durMatch = selectedCategory != BillCategoryType.DATA ||
                validityFilter == "ALL" ||
                plan.validity.contains(validityFilter, ignoreCase = true)
            baseMatch && typeMatch && durMatch
        }
    }

    var selectedPlan by remember {
        mutableStateOf<BillPlan?>(
            if (startCategory == BillCategoryType.DATA) null else plansForProvider.firstOrNull()
        )
    }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var dialogError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(plansForProvider, selectedCategory) {
        val currentId = selectedPlan?.id
        selectedPlan = if (selectedCategory == BillCategoryType.DATA) {
            plansForProvider.firstOrNull { it.id == currentId }
        } else {
            plansForProvider.firstOrNull { it.id == currentId } ?: plansForProvider.firstOrNull()
        }
    }

    LaunchedEffect(selectedCategory) {
        validationInfo = null
        errorMessage = null
        dialogError = null
        showConfirmDialog = false
        dataTypeFilter = "ALL"
        validityFilter = "ALL"
        if (selectedCategory == BillCategoryType.DATA) {
            selectedPlan = null
        }
        customerId = if (selectedCategory == BillCategoryType.DATA) {
            Formatters.filterNigerianPhoneInput(user?.phoneNumber.orEmpty())
        } else {
            ""
        }
    }

    LaunchedEffect(selectedCategory, selectedProvider.code) {
        validationInfo = null
        errorMessage = null
        dialogError = null
        dataTypeFilter = "ALL"
        validityFilter = "ALL"
        if (selectedCategory == BillCategoryType.DATA) {
            selectedPlan = null
        }
        if (selectedCategory != BillCategoryType.ELECTRICITY) {
            isLoadingPlans = true
            availablePlans = viewModel.loadBillPlans(selectedCategory, selectedProvider.code)
            isLoadingPlans = false
        }
    }

    val requiresCustomAmount = selectedCategory == BillCategoryType.ELECTRICITY
    val effectiveAmount = if (requiresCustomAmount) {
        customAmountText.toDoubleOrNull() ?: 0.0
    } else {
        selectedPlan?.amount ?: 0.0
    }
    val isBelowElectricityMin = requiresCustomAmount &&
        customAmountText.isNotBlank() &&
        effectiveAmount < Formatters.MIN_ELECTRICITY_AMOUNT
    val feeCharge = if (selectedCategory == BillCategoryType.ELECTRICITY || selectedCategory == BillCategoryType.CABLE_TV) 100.0 else 0.0

    val customerFieldLabel = when (selectedCategory) {
        BillCategoryType.DATA -> "Recipient Nigerian Phone Number"
        BillCategoryType.ELECTRICITY -> "Electricity Meter Number ($meterType)"
        BillCategoryType.CABLE_TV -> "Smartcard / IUC Number"
        BillCategoryType.EDUCATION -> "Candidate Phone / JAMB Profile Code"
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
                    modifier = Modifier.testTag("bills_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bills, Data & Utilities", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Balance: ${Formatters.formatNaira(user?.walletBalance ?: 0.0, true)} • ${selectedCategory.eta}",
                        fontFamily = FontFamily.SansSerif,
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldSuccess
                    )
                }
            }
        }

        // Category Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BillCategoryType.entries.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category.label) },
                        modifier = Modifier.testTag("bill_cat_${category.name.lowercase()}")
                    )
                }
            }
        }

        // Provider Selector
        item {
            Text("Select Provider", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                providersForCategory.forEach { provider ->
                    FilterChip(
                        selected = selectedProvider.code == provider.code,
                        onClick = { selectedProviderCode = provider.code },
                        label = { Text(provider.name) },
                        modifier = Modifier.testTag("bill_provider_${provider.code.lowercase()}")
                    )
                }
            }
        }

        // Meter Type & Data Filters
        if (selectedCategory == BillCategoryType.ELECTRICITY) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("PREPAID", "POSTPAID").forEach { type ->
                        FilterChip(
                            selected = meterType == type,
                            onClick = { meterType = type },
                            label = { Text("$type Meter") },
                            modifier = Modifier.testTag("meter_type_${type.lowercase()}")
                        )
                    }
                }
            }
        }

        if (selectedCategory == BillCategoryType.DATA) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("ALL", "SME", "CORPORATE", "GIFTING", "DIRECT").forEach { dt ->
                            FilterChip(
                                selected = dataTypeFilter == dt,
                                onClick = { dataTypeFilter = dt },
                                label = { Text(dt) },
                                modifier = Modifier.testTag("data_type_${dt.lowercase()}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("ALL", "1 Day", "7 Days", "30 Days").forEach { dur ->
                            FilterChip(
                                selected = validityFilter == dur,
                                onClick = { validityFilter = dur },
                                label = { Text(dur) },
                                modifier = Modifier.testTag("data_dur_${dur.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }
            }
        }

        // Customer Details & Amount Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val customerRuleHint = when (selectedCategory) {
                        BillCategoryType.DATA -> "${customerId.length}/11 digits • Must start with 0"
                        BillCategoryType.ELECTRICITY -> "${customerId.length}/10–13 digits • Numbers only"
                        BillCategoryType.CABLE_TV -> "${customerId.length}/10–11 digits • Numbers only"
                        BillCategoryType.EDUCATION -> "${customerId.length}/10–11 digits • Numbers only"
                    }
                    OutlinedTextField(
                        value = customerId,
                        onValueChange = { input ->
                            val filtered = when (selectedCategory) {
                                BillCategoryType.DATA -> Formatters.filterNigerianPhoneInput(input)
                                BillCategoryType.ELECTRICITY -> Formatters.filterDigits(input, 13)
                                BillCategoryType.CABLE_TV, BillCategoryType.EDUCATION -> Formatters.filterDigits(input, 11)
                            }
                            val changed = filtered != customerId
                            customerId = filtered
                            validationInfo = null
                            errorMessage = null
                            if (selectedCategory == BillCategoryType.DATA &&
                                changed &&
                                selectedPlan != null &&
                                Formatters.validateNigerianPhone(filtered).valid &&
                                !showConfirmDialog
                            ) {
                                dialogError = null
                                pinInput = ""
                                textToolbar.hide()
                                focusManager.clearFocus(force = true)
                                showConfirmDialog = true
                            }
                        },
                        label = { Text(customerFieldLabel) },
                        supportingText = { Text(customerRuleHint) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bill_customer_id_input")
                    )

                    if (selectedCategory.requiresValidation) {
                        OutlinedButton(
                            enabled = !isBusy,
                            onClick = {
                                scope.launch {
                                    val res = viewModel.validateCustomer(selectedCategory, selectedProvider, customerId)
                                    validationInfo = res
                                    if (!res.valid) errorMessage = res.errorMessage else errorMessage = null
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("bill_validate_customer_button")
                        ) {
                            Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Verify ${if (selectedCategory == BillCategoryType.ELECTRICITY) "Meter" else "Customer"}")
                        }
                    }

                    validationInfo?.takeIf { it.valid }?.let { info ->
                        Surface(
                            color = EmeraldSuccess.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Validated", tint = NimcGreen)
                                Column {
                                    Text(info.customerName, style = MaterialTheme.typography.titleSmall, color = NimcGreen)
                                    Text(info.customerAddress, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    if (requiresCustomAmount) {
                        OutlinedTextField(
                            value = customAmountText,
                            onValueChange = {
                                customAmountText = Formatters.filterDigits(it, 7)
                                errorMessage = null
                            },
                            label = { Text("Amount (₦)") },
                            placeholder = { Text("Minimum ₦1,000 (e.g. 5000)") },
                            isError = isBelowElectricityMin,
                            supportingText = {
                                Text(
                                    if (isBelowElectricityMin) {
                                        "Minimum electricity purchase amount is ₦1,000."
                                    } else {
                                        "Minimum ₦1,000 • Numbers only"
                                    }
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bill_custom_amount_input")
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("1000", "2000", "5000", "10000").forEach { preset ->
                                FilterChip(
                                    selected = customAmountText == preset,
                                    onClick = { customAmountText = preset },
                                    label = { Text("₦$preset") },
                                    modifier = Modifier.testTag("bill_preset_$preset")
                                )
                            }
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // Plans List (if non-custom amount)
        if (!requiresCustomAmount) {
            item {
                val loadingSuffix = if (isLoadingPlans) " • Syncing live plans..." else ""
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Select Plan / Bouquet (${plansForProvider.size})$loadingSuffix",
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (selectedCategory == BillCategoryType.DATA) {
                        Text(
                            text = "Enter a valid 11-digit recipient number and tap any plan to review and confirm purchase.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            items(plansForProvider, key = { it.id }) { plan ->
                val isSelected = selectedPlan?.id == plan.id
                Card(
                    onClick = {
                        selectedPlan = plan
                        errorMessage = null
                        if (selectedCategory == BillCategoryType.DATA) {
                            val phoneCheck = Formatters.validateNigerianPhone(customerId)
                            if (phoneCheck.valid) {
                                dialogError = null
                                pinInput = ""
                                textToolbar.hide()
                                focusManager.clearFocus(force = true)
                                showConfirmDialog = true
                            } else {
                                errorMessage = phoneCheck.error
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bill_plan_${plan.id}"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(plan.planName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${plan.dataType} • ${plan.validity}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = Formatters.formatNaira(plan.amount),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Pay CTA (omitted for Data purchases, which auto-start with confirmation/PIN)
        if (selectedCategory != BillCategoryType.DATA) {
            item {
                Button(
                    onClick = {
                        errorMessage = null
                        val idCheck = Formatters.validateBillCustomerId(selectedCategory, customerId)
                        if (!idCheck.valid) {
                            errorMessage = idCheck.error
                            return@Button
                        }
                        if (effectiveAmount <= 0.0) {
                            errorMessage = "Select a plan or enter an amount greater than ₦0."
                            return@Button
                        }
                        if (selectedCategory == BillCategoryType.ELECTRICITY) {
                            val elecCheck = Formatters.validateElectricityAmount(effectiveAmount)
                            if (!elecCheck.valid) {
                                errorMessage = elecCheck.error
                                return@Button
                            }
                        }
                        scope.launch {
                            if (selectedCategory.requiresValidation && validationInfo?.valid != true) {
                                validationInfo = viewModel.validateCustomer(selectedCategory, selectedProvider, customerId)
                                if (validationInfo?.valid != true) {
                                    errorMessage = validationInfo?.errorMessage ?: "Please validate customer ID first."
                                    return@launch
                                }
                            }
                            dialogError = null
                            pinInput = ""
                            textToolbar.hide()
                            focusManager.clearFocus(force = true)
                            showConfirmDialog = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("bill_review_pay_button")
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Proceed to Pay ${Formatters.formatNaira(effectiveAmount + feeCharge)}")
                }
                Spacer(Modifier.height(14.dp))
            }
        } else {
            item {
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    if (showConfirmDialog) {
        val activeUser = user
        val requiresPin = activeUser?.pinRequiredForTransactions == true && activeUser.hasTransactionPin
        AlertDialog(
            onDismissRequest = {
                if (!isBusy) {
                    textToolbar.hide()
                    focusManager.clearFocus(force = true)
                    dialogError = null
                    showConfirmDialog = false
                }
            },
            title = {
                Text(if (selectedCategory == BillCategoryType.DATA) "Confirm Data Purchase" else "Confirm Bill Payment")
            },
            text = {
                ProvideSafeTextToolbar {
                    val dialogFocusManager = LocalFocusManager.current
                    val dialogTextToolbar = LocalTextToolbar.current
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Provider: ${selectedProvider.name}")
                        selectedPlan?.let { Text("Plan: ${it.planName}") }
                        Text("Recipient / Meter: $customerId")
                        validationInfo?.customerName?.takeIf { it.isNotBlank() }?.let {
                            Text("Customer Name: $it", fontWeight = FontWeight.SemiBold)
                        }
                        HorizontalDivider()
                        Text("Amount: ${Formatters.formatNaira(effectiveAmount, true)}")
                        if (feeCharge > 0.0) Text("Service Charge: ${Formatters.formatNaira(feeCharge, true)}")
                        Text(
                            text = "Total Debit: ${Formatters.formatNaira(effectiveAmount + feeCharge, true)}",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        if (requiresPin) {
                            Spacer(Modifier.height(4.dp))
                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = {
                                    pinInput = Formatters.filterDigits(it, 4)
                                    dialogError = null
                                },
                                label = { Text("Enter 4-Digit Transaction PIN") },
                                supportingText = { Text("${pinInput.length}/4 digits • Numbers only") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bill_confirm_pin_input")
                            )
                        } else if (selectedCategory == BillCategoryType.DATA) {
                            Text(
                                text = "Verify the recipient phone number and bundle above before confirming to avoid accidental purchases.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (!dialogError.isNullOrBlank()) {
                            Text(
                                text = dialogError.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    LaunchedEffect(isBusy) {
                        if (isBusy) {
                            dialogTextToolbar.hide()
                            dialogFocusManager.clearFocus(force = true)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy && (!requiresPin || pinInput.length == 4),
                    onClick = {
                        dialogError = null
                        if (requiresPin) {
                            val pinCheck = Formatters.validatePin(pinInput)
                            if (!pinCheck.valid) {
                                dialogError = pinCheck.error
                                return@Button
                            }
                        }
                        textToolbar.hide()
                        focusManager.clearFocus(force = true)
                        scope.launch {
                            viewModel.payBill(
                                category = selectedCategory,
                                provider = selectedProvider,
                                plan = if (requiresCustomAmount) null else selectedPlan,
                                customerId = customerId,
                                amount = effectiveAmount,
                                meterType = if (selectedCategory == BillCategoryType.ELECTRICITY) meterType else null,
                                pinInput = pinInput
                            ).onSuccess {
                                showConfirmDialog = false
                                dialogError = null
                                pinInput = ""
                            }.onFailure { err ->
                                val msg = err.message ?: "Payment failed."
                                if (msg.contains("PIN", ignoreCase = true)) {
                                    dialogError = msg
                                } else {
                                    errorMessage = msg
                                    dialogError = null
                                    showConfirmDialog = false
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("bill_confirm_submit_button")
                ) {
                    Text(if (isBusy) "Processing..." else "Confirm & Pay")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isBusy,
                    onClick = {
                        textToolbar.hide()
                        focusManager.clearFocus(force = true)
                        dialogError = null
                        showConfirmDialog = false
                    },
                    modifier = Modifier.testTag("bill_confirm_cancel_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
