package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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

@OptIn(ExperimentalMaterial3Api::class)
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
                        text = "Balance: ${Formatters.formatNaira(user?.walletBalance ?: 0.0, true)} • SLA: ${service.processingTime}",
                        fontFamily = FontFamily.SansSerif,
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldSuccess
                    )
                }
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
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = service.price?.let { "Fee: ${Formatters.formatNaira(it)}" } ?: service.priceLabel.orEmpty(),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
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
                            Text("${service.actionLabel} (${Formatters.formatNaira(service.price ?: 0.0)})")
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
