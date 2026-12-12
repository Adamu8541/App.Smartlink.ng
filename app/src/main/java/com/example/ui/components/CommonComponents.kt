package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.graphics.drawable.ColorDrawable
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.ui.DownloadedSlipModalState
import com.example.util.PdfExportHelper
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.model.ServiceCategory
import com.example.model.ServiceItem
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.model.VerificationRecord
import com.example.model.WalletTransaction
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BlueAccent
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.NimcGreen
import com.example.util.Formatters

fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun sharePlainText(context: Context, subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}

fun openWhatsAppDesk(context: Context, topic: String) {
    val message = Uri.encode("Hello SmartLink NG Desk, I would like assistance with: $topic")
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/2348085490982?text=$message"))
    context.startActivity(intent)
}

@Composable
fun SmartLinkFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        leadingIcon = leadingIcon,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = NavyPrimary,
            selectedLabelColor = Color.White,
            selectedLeadingIconColor = GoldAccent,
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            iconColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline,
            selectedBorderColor = GoldAccent,
            borderWidth = 1.dp,
            selectedBorderWidth = 1.5.dp
        ),
        modifier = modifier
    )
}

fun recipientLabelForTransaction(type: TransactionType): String = when (type) {
    TransactionType.VTU_DATA -> "Phone Number"
    TransactionType.UTILITY_ELECTRICITY -> "Meter Number"
    TransactionType.CABLE_TV -> "Smartcard / IUC Number"
    TransactionType.EDUCATION_PIN -> "Candidate Phone / Profile Code"
    TransactionType.NIN_VERIFICATION -> "NIN Number"
    TransactionType.BVN_VERIFICATION -> "BVN Number"
    TransactionType.CAC_VERIFICATION, TransactionType.CAC_REGISTRATION -> "Business / RC Number"
    TransactionType.TIN_VERIFICATION -> "TIN / Business Ref"
    TransactionType.BANK_VERIFICATION -> "Account Number"
    TransactionType.BETTING_TOPUP -> "Betting User ID"
    TransactionType.INTERNET_SUB -> "Account / Phone Number"
    TransactionType.GOVERNMENT_SERVICE, TransactionType.ICT_CONSULTATION -> "Applicant / Reference"
    TransactionType.WALLET_FUNDING -> "Funding Channel"
}

@Composable
fun WalletBalancePill(
    balance: Double,
    hideBalance: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = NavyPrimary,
        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.75f)),
        shape = RoundedCornerShape(50),
        modifier = modifier.testTag("header_wallet_balance_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AccountBalanceWallet,
                contentDescription = "Wallet Balance",
                tint = GoldAccent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (hideBalance) "₦ •••••" else Formatters.formatNaira(balance, true),
                fontFamily = FontFamily.SansSerif,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

fun serviceIconFor(service: ServiceItem): Pair<ImageVector, Color> {
    return when {
        service.id.contains("nin") || service.id == "id_slip_gen" -> Icons.Default.Fingerprint to NimcGreen
        service.id.contains("bvn") -> Icons.Default.CreditCard to BlueAccent
        service.id == "vtu_data" -> Icons.Default.Wifi to Color(0xFF0284C7)
        service.id == "vtu_electricity" -> Icons.Default.Bolt to AmberAccent
        service.id == "vtu_cable" -> Icons.Default.Tv to Color(0xFF7C3AED)
        service.category == ServiceCategory.EDUCATION -> Icons.Default.School to Color(0xFF2563EB)
        service.category == ServiceCategory.CAC -> Icons.Default.Business to NavyPrimary
        service.category == ServiceCategory.ICT -> Icons.Default.Code to Color(0xFF4F46E5)
        else -> Icons.Default.Badge to NavyPrimary
    }
}

@Composable
fun ServiceIconBox(
    service: ServiceItem,
    size: Dp = 44.dp
) {
    val (icon, tint) = serviceIconFor(service)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.13f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = service.name,
            tint = tint,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}

@Composable
fun QrCodeCard(
    payload: String,
    size: Dp = 156.dp,
    caption: String? = null
) {
    val bitmap = remember(payload) {
        Formatters.generateQrBitmap(payload, 360)?.asImageBitmap()
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Box(modifier = Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Scannable Verification QR Code",
                        modifier = Modifier.size(size)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.QrCode2,
                        contentDescription = "QR Placeholder",
                        tint = NavyPrimary,
                        modifier = Modifier.size(size)
                    )
                }
            }
        }
        if (!caption.isNullOrBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ServiceCatalogCard(
    service: ServiceItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("service_card_${service.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        val isComingSoon = service.badge.equals("Coming Soon", ignoreCase = true) ||
            service.actionLabel.equals("Coming Soon", ignoreCase = true)
        Column(
            modifier = Modifier.padding(if (compact) 11.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ServiceIconBox(service = service, size = if (compact) 34.dp else 44.dp)
                    if (compact) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = service.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = service.description,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                val badgeLabel = service.badge ?: if (service.isWhatsAppDesk) "Desk" else service.processingTime
                Surface(
                    color = when {
                        isComingSoon -> AmberAccent.copy(alpha = 0.14f)
                        service.isWhatsAppDesk -> EmeraldSuccess.copy(alpha = 0.14f)
                        else -> MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isComingSoon -> AmberAccent
                            service.isWhatsAppDesk -> NimcGreen
                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(
                            horizontal = if (compact) 8.dp else 10.dp,
                            vertical = if (compact) 2.dp else 4.dp
                        )
                    )
                }
            }

            if (!compact) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = service.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = service.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isNinOrBvnSlipService = service.id in setOf(
                    "id_nin_ver",
                    "id_slip_gen",
                    "id_bvn_ver",
                    "id_premium_slip"
                )
                val priceText = when {
                    isComingSoon -> service.priceLabel ?: "Coming Soon"
                    isNinOrBvnSlipService -> "See Slip Pricing"
                    else -> service.priceLabel ?: service.price?.let { Formatters.formatNaira(it) } ?: "Custom"
                }
                Text(
                    text = priceText,
                    style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                    color = if (isComingSoon) AmberAccent else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isComingSoon) "Coming Soon" else "${service.actionLabel} →",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isComingSoon) AmberAccent else EmeraldSuccess,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun TransactionReceiptDialog(
    transaction: WalletTransaction,
    onDismiss: () -> Unit,
    onCopied: (String) -> Unit,
    onBusyChange: ((Boolean, String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExportingPdf by remember { mutableStateOf(false) }
    val qrPayload = remember(transaction.id) {
        "SMARTLINK_RECEIPT|REF=${transaction.reference}|SVC=${transaction.serviceName}|AMT=${transaction.amount}|STATUS=${transaction.status}"
    }

    Dialog(
        onDismissRequest = { if (!isExportingPdf) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Official Receipt",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_receipt_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close Receipt")
                    }
                }

                Surface(
                    color = when (transaction.status) {
                        TransactionStatus.SUCCESS -> EmeraldSuccess.copy(alpha = 0.12f)
                        TransactionStatus.PENDING -> AmberAccent.copy(alpha = 0.12f)
                        else -> CrimsonError.copy(alpha = 0.12f)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Receipt Status",
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = transaction.serviceName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = Formatters.formatNaira(transaction.amount + transaction.fee, true),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${transaction.status.name} • ${Formatters.formatDateTime(transaction.createdAt)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (transaction.tokenOrPin.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ISSUED TOKEN / PIN / TRACKING",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = transaction.tokenOrPin,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = {
                                    copyToClipboard(context, "Token", transaction.tokenOrPin)
                                    onCopied("Token / PIN copied to clipboard.")
                                },
                                modifier = Modifier.testTag("copy_receipt_token_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Token")
                            }
                        }
                    }
                }

                ReceiptDetailRow("Transaction ID", transaction.reference, mono = true)
                ReceiptDetailRow("Description", transaction.description)
                if (transaction.recipientDetails.isNotBlank()) {
                    ReceiptDetailRow(recipientLabelForTransaction(transaction.type), transaction.recipientDetails)
                }
                ReceiptDetailRow("Service Amount", Formatters.formatNaira(transaction.amount, true))
                if (transaction.fee > 0.0) {
                    ReceiptDetailRow("Processing Fee", Formatters.formatNaira(transaction.fee, true))
                }
                ReceiptDetailRow("Balance Before", Formatters.formatNaira(transaction.balanceBefore, true))
                ReceiptDetailRow("Balance After", Formatters.formatNaira(transaction.balanceAfter, true))

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    QrCodeCard(
                        payload = qrPayload,
                        size = 132.dp,
                        caption = "Scan to verify SmartLink NG receipt"
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        enabled = !isExportingPdf,
                        onClick = {
                            scope.launch {
                                isExportingPdf = true
                                onBusyChange?.invoke(true, "Generating receipt PDF...")
                                try {
                                    PdfExportHelper.saveTransactionReceiptPdf(context, transaction)
                                        .onSuccess { res -> onCopied("Saved PDF to ${res.displayLocation}") }
                                        .onFailure { err -> onCopied("PDF export error: ${err.message}") }
                                } finally {
                                    isExportingPdf = false
                                    onBusyChange?.invoke(false, "")
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_receipt_pdf_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isExportingPdf) "Saving..." else "Save PDF")
                    }
                    Button(
                        enabled = !isExportingPdf,
                        onClick = {
                            scope.launch {
                                isExportingPdf = true
                                onBusyChange?.invoke(true, "Preparing receipt PDF...")
                                try {
                                    PdfExportHelper.createTransactionReceiptShareUri(context, transaction)
                                        .onSuccess { (uri, _) ->
                                            PdfExportHelper.sharePdf(context, uri, "SmartLink Receipt - ${transaction.reference}")
                                        }
                                        .onFailure { err -> onCopied("PDF share error: ${err.message}") }
                                } finally {
                                    isExportingPdf = false
                                    onBusyChange?.invoke(false, "")
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_receipt_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share PDF")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, "Transaction ID", transaction.reference)
                            onCopied("Transaction ID copied.")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_receipt_ref_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy ID")
                    }
                    OutlinedButton(
                        onClick = {
                            val summary = buildString {
                                appendLine("SmartLink NG Official Receipt")
                                appendLine("Service: ${transaction.serviceName}")
                                appendLine("Amount: ${Formatters.formatNaira(transaction.amount + transaction.fee, true)}")
                                appendLine("Transaction ID: ${transaction.reference}")
                                if (transaction.tokenOrPin.isNotBlank()) appendLine("Token/PIN: ${transaction.tokenOrPin}")
                                appendLine("Date: ${Formatters.formatDateTime(transaction.createdAt)}")
                            }
                            sharePlainText(context, "SmartLink Receipt - ${transaction.reference}", summary)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_receipt_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Text")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptDetailRow(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (mono) JetBrainsMonoFontFamily else null,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
fun VerificationSlipDialog(
    record: VerificationRecord,
    autoSavedLocation: String? = null,
    onDismiss: () -> Unit,
    onCopied: (String) -> Unit,
    onFetchServerPdf: (suspend (String) -> ByteArray?)? = null,
    onBusyChange: ((Boolean, String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExportingPdf by remember { mutableStateOf(false) }
    val isBvn = record.serviceType == com.example.model.VerificationType.BVN ||
        record.serviceType == com.example.model.VerificationType.BVN_PHONE
    val isCardSlip = record.slipFormat.contains("CARD", ignoreCase = true) || record.slipFormat.contains("WHITE", ignoreCase = true)
    val headerBg = when {
        isCardSlip -> NavyPrimary
        else -> NavyDeep
    }
    val portraitBitmap = remember(record.photoBase64) {
        val raw = record.photoBase64.trim()
            .removeSurrounding("\"")
            .replace("\\/", "/")
            .replace("\\n", "")
            .replace("\\r", "")
        val clean = raw.substringAfter("base64,", raw)
            .replace("\\s+".toRegex(), "")
            .replace('-', '+')
            .replace('_', '/')
        if (clean.isEmpty()) null else runCatching {
            val rem = clean.length % 4
            val padded = if (rem == 0) clean else clean + "=".repeat(4 - rem)
            val bytes = android.util.Base64.decode(padded, android.util.Base64.DEFAULT)
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    val isNinPremiumCard = !isBvn && isCardSlip
    val ninPremiumNames = remember(isNinPremiumCard, record.surname, record.firstName, record.middleName, record.fullName) {
        if (isNinPremiumCard) {
            Formatters.resolveOverlayNames(
                surname = record.surname,
                firstName = record.firstName,
                otherName = record.middleName,
                fullName = record.fullName
            )
        } else null
    }
    val groupedId = remember(record.verifiedId) {
        val d = record.verifiedId.filter { it.isDigit() }
        if (d.length == 11) "${d.substring(0, 4)} ${d.substring(4, 7)} ${d.substring(7, 11)}" else record.verifiedId
    }
    val qrPayload = remember(record.id) {
        if (record.serviceType == com.example.model.VerificationType.CAC) {
            "SMARTLINK_VERIFICATION|REF=${record.reference}|TRK=${record.trackingId}|TYPE=${record.serviceType.name}|NAME=${record.fullName}|ID=${record.maskedId}"
        } else {
            val names = ninPremiumNames ?: Formatters.resolveOverlayNames(
                surname = record.surname,
                firstName = record.firstName,
                otherName = record.middleName,
                fullName = record.fullName
            )
            com.example.util.IdentitySlipPdfOverlay.generateIdentitySlipQrPayload(
                firstName = names.givenNamesLine.ifBlank { names.firstName },
                lastName = names.topSurnameLine,
                dateOfBirth = record.dateOfBirth,
                nin = record.verifiedId
            )
        }
    }

    Dialog(
        onDismissRequest = { if (!isExportingPdf) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCardSlip) "Official Verification Card" else "Official Verification Slip",
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_slip_dialog")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close Slip Preview")
                    }
                }

                if (!autoSavedLocation.isNullOrBlank()) {
                    Surface(
                        color = EmeraldSuccess.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auto_saved_slip_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Auto-saved to device storage",
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Auto-downloaded & saved to $autoSavedLocation",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldSuccess,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Authentic Identity Slip / CR80 Card Render
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, headerBg),
                    color = Color(0xFFF8FAFC),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(headerBg)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "FEDERAL REPUBLIC OF NIGERIA",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = record.serviceTitle.uppercase(),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    color = Color.White.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = record.slipFormat,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(headerBg.copy(alpha = 0.12f))
                                        .border(1.dp, headerBg.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (portraitBitmap != null) {
                                        Image(
                                            bitmap = portraitBitmap,
                                            contentDescription = "Verified Identity Holder Photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Badge,
                                            contentDescription = "Verified Profile Photo Badge",
                                            tint = headerBg,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    if (ninPremiumNames != null) {
                                        Text(
                                            text = ninPremiumNames.topSurnameLine.ifBlank { record.fullName },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = NavyDeep,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (ninPremiumNames.givenNamesLine.isNotBlank()) {
                                            Text(
                                                text = ninPremiumNames.givenNamesLine,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = NavyDeep,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = record.fullName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = NavyDeep,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "${if (isBvn) "BVN" else "NIN"}: $groupedId",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = headerBg
                                    )
                                    Text(
                                        text = "Tracking: ${record.trackingId}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = Color(0xFF475569)
                                    )
                                }
                            }

                            HorizontalDivider(color = headerBg.copy(alpha = 0.2f))

                            SlipField("Gender", record.gender)
                            SlipField("Date of Birth / Reg", record.dateOfBirth)
                            SlipField("Phone", record.phoneNumber)
                            SlipField("State / LGA", "${record.stateOfOrigin} / ${record.lga}")
                            SlipField("Address", record.address)

                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                QrCodeCard(
                                    payload = qrPayload,
                                    size = 118.dp,
                                    caption = "Tracking: ${record.trackingId}"
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        enabled = !isExportingPdf,
                        onClick = {
                            scope.launch {
                                isExportingPdf = true
                                onBusyChange?.invoke(true, "Generating verification PDF...")
                                try {
                                    val serverBytes = onFetchServerPdf?.invoke(record.id)
                                    PdfExportHelper.saveVerificationSlipPdf(context, record, serverBytes)
                                        .onSuccess { res -> onCopied("Saved PDF to ${res.displayLocation}") }
                                        .onFailure { err -> onCopied("PDF export error: ${err.message}") }
                                } finally {
                                    isExportingPdf = false
                                    onBusyChange?.invoke(false, "")
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_slip_pdf_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isExportingPdf) "Saving..." else "Save PDF")
                    }
                    Button(
                        enabled = !isExportingPdf,
                        onClick = {
                            scope.launch {
                                isExportingPdf = true
                                onBusyChange?.invoke(true, "Preparing verification PDF...")
                                try {
                                    val serverBytes = onFetchServerPdf?.invoke(record.id)
                                    PdfExportHelper.createVerificationSlipShareUri(context, record, serverBytes)
                                        .onSuccess { (uri, _) ->
                                            PdfExportHelper.openPdf(context, uri, "SmartLink Slip - ${record.trackingId}")
                                        }
                                        .onFailure { err -> onCopied("PDF open error: ${err.message}") }
                                } finally {
                                    isExportingPdf = false
                                    onBusyChange?.invoke(false, "")
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = headerBg),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_slip_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open PDF")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, "Tracking ID", record.trackingId)
                            onCopied("Tracking ID ${record.trackingId} copied.")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_slip_tracking_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy ID")
                    }
                    OutlinedButton(
                        enabled = !isExportingPdf,
                        onClick = {
                            scope.launch {
                                isExportingPdf = true
                                onBusyChange?.invoke(true, "Preparing PDF for sharing...")
                                try {
                                    val serverBytes = onFetchServerPdf?.invoke(record.id)
                                    PdfExportHelper.createVerificationSlipShareUri(context, record, serverBytes)
                                        .onSuccess { (uri, _) ->
                                            PdfExportHelper.sharePdf(context, uri, "SmartLink Verification Slip - ${record.trackingId}")
                                        }
                                        .onFailure { err -> onCopied("PDF share error: ${err.message}") }
                                } finally {
                                    isExportingPdf = false
                                    onBusyChange?.invoke(false, "")
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_slip_pdf_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share PDF")
                    }
                }
            }
        }
    }
}

@Composable
private fun SlipField(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF475569),
            modifier = Modifier.weight(0.38f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = NavyDeep,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(0.62f)
        )
    }
}

@Composable
fun DownloadedSlipActionModal(
    state: DownloadedSlipModalState,
    userEmail: String,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
    onBusyChange: ((Boolean, String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSavingCopy by remember { mutableStateOf(false) }

    val saveAsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        if (destUri != null) {
            scope.launch {
                isSavingCopy = true
                onBusyChange?.invoke(true, "Saving PDF...")
                try {
                    PdfExportHelper.writePdfBytesToUri(context, destUri, state.pdfBytes)
                        .onSuccess { onMessage("PDF saved to selected folder (${state.fileName}).") }
                        .onFailure { err -> onMessage("Save PDF error: ${err.message}") }
                } finally {
                    isSavingCopy = false
                    onBusyChange?.invoke(false, "")
                }
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isSavingCopy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .testTag("downloaded_slip_action_modal"),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Verification Document",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_downloaded_slip_modal")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Surface(
                    color = EmeraldSuccess.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "PDF Downloaded",
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "PDF Downloaded Automatically",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${state.record.slipFormat} has been saved to your device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = state.fileName,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Saved in: ${state.displayLocation}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSuccess,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        enabled = !isSavingCopy,
                        onClick = {
                            runCatching {
                                saveAsLauncher.launch(state.fileName)
                            }.onFailure {
                                scope.launch {
                                    isSavingCopy = true
                                    onBusyChange?.invoke(true, "Saving PDF to Downloads...")
                                    try {
                                        PdfExportHelper.savePdfBytesToDownloads(context, state.fileName, state.pdfBytes)
                                            .onSuccess { res -> onMessage("Saved PDF to ${res.displayLocation}") }
                                            .onFailure { err -> onMessage("Save PDF error: ${err.message}") }
                                    } finally {
                                        isSavingCopy = false
                                        onBusyChange?.invoke(false, "")
                                    }
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("modal_save_pdf_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isSavingCopy) "Saving..." else "Save the pdf")
                    }

                    Button(
                        onClick = {
                            PdfExportHelper.emailPdf(
                                context = context,
                                uri = state.downloadedUri,
                                recipientEmail = userEmail,
                                subject = "SmartLink NG - ${state.record.slipFormat} (${state.fileName})",
                                bodyText = "Attached is your downloaded ${state.record.slipFormat} PDF (${state.fileName}) generated via SmartLink NG.",
                                fallbackBytes = state.pdfBytes,
                                fallbackFileName = state.fileName
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("modal_email_pdf_button")
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Send pdf to email")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                PdfExportHelper.openPdf(
                                    context = context,
                                    uri = state.downloadedUri,
                                    title = state.fileName,
                                    fallbackBytes = state.pdfBytes,
                                    fallbackFileName = state.fileName
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("modal_open_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open pdf")
                        }

                        OutlinedButton(
                            onClick = {
                                PdfExportHelper.sharePdf(
                                    context = context,
                                    uri = state.downloadedUri,
                                    subject = "SmartLink ${state.record.slipFormat} - ${state.fileName}",
                                    fallbackBytes = state.pdfBytes,
                                    fallbackFileName = state.fileName
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("modal_share_pdf_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share PDF")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FullScreenProcessingOverlay(
    visible: Boolean,
    message: String = "Processing..."
) {
    if (!visible) return

    Dialog(
        onDismissRequest = { /* Intentionally blocked until processing finishes */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window
            window?.apply {
                setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                setDimAmount(0f)
                setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            }
        }

        BackHandler(enabled = true) {
            // Block Back button while processing
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                        }
                    }
                }
                .semantics(mergeDescendants = true) {
                    contentDescription = message.ifBlank { "Processing, please wait" }
                }
                .testTag("global_processing_overlay"),
            contentAlignment = Alignment.Center
        ) {
            val circleSize = (minOf(maxWidth, maxHeight) / 7f).coerceAtLeast(44.dp)
            val ringStroke = (circleSize * 0.085f).coerceIn(3.5.dp, 6.dp)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    shadowElevation = 12.dp,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .size(circleSize)
                        .testTag("global_processing_circle")
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(5.dp),
                            strokeWidth = ringStroke,
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = message.ifBlank { "Processing..." },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("global_processing_message")
                    )
                }
            }
        }
    }
}

