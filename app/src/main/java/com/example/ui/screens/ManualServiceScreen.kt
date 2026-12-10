package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.FieldType
import com.example.ui.SmartLinkViewModel
import com.example.ui.components.ServiceIconBox
import com.example.ui.components.openWhatsAppDesk
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.EmeraldSuccess
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManualServiceScreen(
    serviceId: String,
    viewModel: SmartLinkViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val service = remember(serviceId) { viewModel.findServiceById(serviceId) }
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val filings by viewModel.cacApplications.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    val fieldValues = remember(service.id) {
        mutableStateMapOf<String, String>().apply {
            service.fields.forEach { field ->
                if (field.type == FieldType.SELECT && field.options.isNotEmpty()) {
                    put(field.name, field.options.first())
                }
            }
        }
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var submittedRef by remember { mutableStateOf<String?>(null) }
    val serviceFilings = remember(filings, service.id) {
        filings.filter { app ->
            app.serviceId == service.id ||
                (service.id.startsWith("cac_") && app.serviceId.startsWith("cac_"))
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
                    modifier = Modifier.testTag("manual_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(service.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = if (service.price != null && service.price > 0.0) {
                            "Balance: ${Formatters.formatNaira(user?.walletBalance ?: 0.0, true)} • SLA: ${service.processingTime}"
                        } else {
                            "SLA: ${service.processingTime}"
                        },
                        fontFamily = FontFamily.SansSerif,
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldSuccess
                    )
                }
            }
        }

        if (service.id == "ict_website") {
            item {
                WebsiteAppInfoSection(
                    selectedFormat = fieldValues["solutionFormat"].orEmpty(),
                    selectedCategory = fieldValues["targetCategory"].orEmpty(),
                    onSelectPreset = { format, category, packageName ->
                        if (format != null) fieldValues["solutionFormat"] = format
                        if (category != null) fieldValues["targetCategory"] = category
                        if (packageName != null) fieldValues["projectType"] = packageName
                    },
                    onOpenWhatsApp = { openWhatsAppDesk(context, service.name) }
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ServiceIconBox(service = service)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(service.description, style = MaterialTheme.typography.bodySmall)
                            val feeOrLabel = service.price?.takeIf { it > 0.0 }?.let { "Fee: ${Formatters.formatNaira(it)}" }
                                ?: service.priceLabel?.takeIf { it.isNotBlank() }
                            if (feeOrLabel != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = feeOrLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (service.isWhatsAppDesk) {
                        Button(
                            onClick = { openWhatsAppDesk(context, service.name) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("manual_whatsapp_desk_button")
                        ) {
                            Icon(Icons.Default.Chat, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Open WhatsApp Compliance Desk", color = Color.White)
                        }
                    } else {
                        service.fields.forEach { field ->
                            val currentVal = fieldValues[field.name].orEmpty()
                            if (field.type == FieldType.SELECT) {
                                var expanded by remember(field.name) { mutableStateOf(false) }
                                ExposedDropdownMenuBox(
                                    expanded = expanded,
                                    onExpandedChange = { expanded = !expanded }
                                ) {
                                    OutlinedTextField(
                                        value = currentVal,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text(field.label) },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .testTag("manual_field_${field.name}")
                                    )
                                    ExposedDropdownMenu(
                                        expanded = expanded,
                                        onDismissRequest = { expanded = false }
                                    ) {
                                        field.options.forEach { option ->
                                            DropdownMenuItem(
                                                text = { Text(option) },
                                                onClick = {
                                                    fieldValues[field.name] = option
                                                    expanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            } else {
                                val kbType = when (field.type) {
                                    FieldType.NUMBER -> KeyboardType.Number
                                    FieldType.PHONE -> KeyboardType.Number
                                    FieldType.EMAIL -> KeyboardType.Email
                                    else -> KeyboardType.Text
                                }
                                val ruleHint = when (field.type) {
                                    FieldType.NUMBER -> "${currentVal.length}/11 digits • Numbers only"
                                    FieldType.PHONE -> "${currentVal.length}/11 digits • Must start with 0"
                                    else -> null
                                }
                                OutlinedTextField(
                                    value = currentVal,
                                    onValueChange = { input ->
                                        fieldValues[field.name] = when (field.type) {
                                            FieldType.NUMBER -> Formatters.filterDigits(input, 11)
                                            FieldType.PHONE -> Formatters.filterNigerianPhoneInput(input)
                                            else -> input
                                        }
                                        errorMsg = null
                                    },
                                    label = { Text(field.label) },
                                    placeholder = { Text(field.placeholder) },
                                    supportingText = ruleHint?.let { hint -> { Text(hint) } },
                                    keyboardOptions = KeyboardOptions(keyboardType = kbType),
                                    minLines = if (field.type == FieldType.TEXTAREA) 3 else 1,
                                    singleLine = field.type != FieldType.TEXTAREA,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("manual_field_${field.name}")
                                )
                            }
                        }

                        if (!errorMsg.isNullOrBlank()) {
                            Text(
                                text = errorMsg.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        if (!submittedRef.isNullOrBlank()) {
                            Surface(
                                color = EmeraldSuccess.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.AssignmentTurnedIn, contentDescription = null, tint = EmeraldSuccess)
                                    Text(
                                        text = "Filing queued successfully! Reference: $submittedRef",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Button(
                            enabled = !isBusy,
                            onClick = {
                                errorMsg = null
                                submittedRef = null
                                scope.launch {
                                    viewModel.submitManualService(service, fieldValues.toMap())
                                        .onSuccess { app -> submittedRef = app.id }
                                        .onFailure { errorMsg = it.message }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("manual_submit_button")
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            val submitLabel = if (service.price != null && service.price > 0.0) {
                                "${service.actionLabel} (${Formatters.formatNaira(service.price)})"
                            } else {
                                service.actionLabel
                            }
                            Text(submitLabel)
                        }
                    }
                }
            }
        }

        if (serviceFilings.isNotEmpty()) {
            item {
                Text("Submitted Applications", style = MaterialTheme.typography.titleMedium)
            }
            items(serviceFilings.take(6), key = { it.id }) { app ->
                Card(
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
                            Text(app.proposedName1, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${app.serviceName} • ${app.id}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = if (app.status == "APPROVED") EmeraldSuccess.copy(alpha = 0.14f) else AmberAccent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = app.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (app.status == "APPROVED") EmeraldSuccess else AmberAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WebsiteAppInfoSection(
    selectedFormat: String,
    selectedCategory: String,
    onSelectPreset: (format: String?, category: String?, packageName: String?) -> Unit,
    onOpenWhatsApp: () -> Unit
) {
    val deliverables = listOf(
        Triple(
            Icons.Default.Language,
            "Websites",
            "Corporate business sites, personal/portfolio pages, blogs, landing pages & e-commerce stores."
        ),
        Triple(
            Icons.Default.PhoneAndroid,
            "Mobile Apps",
            "Android & iOS apps for businesses, schools, customer booking, delivery & VTU/fintech services."
        ),
        Triple(
            Icons.Default.Dashboard,
            "Web Portals & Systems",
            "School portals (admissions, results & CBT), staff/admin dashboards, clinic & member portals."
        )
    )

    val audiencePresets = listOf(
        Triple(Icons.Default.School, "School / Academy", "School Portal & Result Checker"),
        Triple(Icons.Default.Business, "Business / Corporate", "Corporate Business Website"),
        Triple(Icons.Default.Person, "Personal / Portfolio", "Personal Portfolio / Blog"),
        Triple(Icons.Default.ShoppingBag, "E-Commerce / Retail", "E-Commerce Online Store"),
        Triple(Icons.Default.AccountBalanceWallet, "Fintech / VTU Platform", "Fintech / VTU Reseller Portal"),
        Triple(Icons.Default.Groups, "NGO / Religious / Community", "Custom Enterprise System")
    )

    val formatOptions = listOf(
        "Website" to "Website",
        "Mobile App" to "Mobile App (Android / iOS)",
        "Web Portal" to "Web Portal & Dashboard",
        "Website + App" to "Website + Mobile App Bundle"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "What We Build (Website, App & Portal)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            deliverables.forEach { (icon, title, detail) ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = "Choose Solution Type",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                formatOptions.forEach { (shortLabel, fullValue) ->
                    FilterChip(
                        selected = selectedFormat == fullValue,
                        onClick = { onSelectPreset(fullValue, null, null) },
                        label = { Text(shortLabel) },
                        modifier = Modifier.testTag("ict_format_${shortLabel.lowercase().replace(" ", "_")}")
                    )
                }
            }

            Text(
                text = "Built For (Tap to Pre-Fill)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                audiencePresets.forEach { (icon, categoryVal, packageVal) ->
                    FilterChip(
                        selected = selectedCategory == categoryVal,
                        onClick = { onSelectPreset(null, categoryVal, packageVal) },
                        leadingIcon = {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(categoryVal.substringBefore(" /")) },
                        modifier = Modifier.testTag("ict_audience_${categoryVal.substringBefore(" ").lowercase()}")
                    )
                }
            }

            Surface(
                color = EmeraldSuccess.copy(alpha = 0.1f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Included With Every Project",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldSuccess
                        )
                    }
                    Text(
                        text = "• Mobile-responsive layout, SSL security & admin dashboard\n" +
                            "• Paystack / Bank transfer & WhatsApp chat integration\n" +
                            "• Domain, hosting setup & post-launch technical support",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenWhatsApp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("ict_whatsapp_consultation_button")
            ) {
                Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Chat on WhatsApp for Custom Quote")
            }
        }
    }
}
