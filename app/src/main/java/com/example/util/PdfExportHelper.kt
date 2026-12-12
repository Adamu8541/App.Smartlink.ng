package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.TransactionStatus
import com.example.model.VerificationRecord
import com.example.model.VerificationType
import com.example.model.WalletTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

data class PdfExportResult(
    val uri: Uri,
    val fileName: String,
    val displayLocation: String
)

object PdfExportHelper {

    private const val PAGE_WIDTH = 595   // A4 portrait points (72 DPI)
    private const val PAGE_HEIGHT = 842

    suspend fun prepareAndDownloadVerificationSlip(
        context: Context,
        record: VerificationRecord,
        serverPdfBytes: ByteArray? = null
    ): Result<Pair<PdfExportResult, ByteArray>> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = buildVerificationSlipPdfFileName(record)
            val bytes = serverPdfBytes ?: renderDocumentToBytes(generateVerificationSlipDocument(context, record))
            val exportResult = writePdfToDownloads(context, fileName, bytes)
            exportResult to bytes
        }
    }

    suspend fun saveVerificationSlipPdf(
        context: Context,
        record: VerificationRecord,
        serverPdfBytes: ByteArray? = null
    ): Result<PdfExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = buildVerificationSlipPdfFileName(record)
            val bytes = serverPdfBytes ?: renderDocumentToBytes(generateVerificationSlipDocument(context, record))
            writePdfToDownloads(context, fileName, bytes)
        }
    }

    suspend fun savePdfBytesToDownloads(
        context: Context,
        fileName: String,
        bytes: ByteArray
    ): Result<PdfExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            writePdfToDownloads(context, fileName, bytes)
        }
    }

    suspend fun writePdfBytesToUri(
        context: Context,
        destUri: Uri,
        bytes: ByteArray
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(destUri)?.use { stream ->
                stream.write(bytes)
                stream.flush()
            } ?: throw IOException("Unable to open destination file for saving.")
            Unit
        }
    }

    suspend fun createVerificationSlipShareUri(
        context: Context,
        record: VerificationRecord,
        serverPdfBytes: ByteArray? = null
    ): Result<Pair<Uri, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = buildVerificationSlipPdfFileName(record)
            val bytes = serverPdfBytes ?: renderDocumentToBytes(generateVerificationSlipDocument(context, record))
            val uri = writePdfToCacheForSharing(context, fileName, bytes)
            uri to fileName
        }
    }

    suspend fun saveTransactionReceiptPdf(
        context: Context,
        transaction: WalletTransaction
    ): Result<PdfExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val safeRef = sanitizeFilePart(transaction.reference)
            val fileName = "SmartLink_Receipt_${safeRef}.pdf"
            val bytes = renderDocumentToBytes(generateTransactionReceiptDocument(transaction))
            writePdfToDownloads(context, fileName, bytes)
        }
    }

    suspend fun createTransactionReceiptShareUri(
        context: Context,
        transaction: WalletTransaction
    ): Result<Pair<Uri, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val safeRef = sanitizeFilePart(transaction.reference)
            val fileName = "SmartLink_Receipt_${safeRef}.pdf"
            val bytes = renderDocumentToBytes(generateTransactionReceiptDocument(transaction))
            val uri = writePdfToCacheForSharing(context, fileName, bytes)
            uri to fileName
        }
    }

    fun sharePdf(
        context: Context,
        uri: Uri,
        subject: String,
        fallbackBytes: ByteArray? = null,
        fallbackFileName: String? = null
    ) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, subject))
        }.onFailure {
            if (fallbackBytes != null && !fallbackFileName.isNullOrBlank()) {
                val safeUri = writePdfToCacheForSharing(context, fallbackFileName, fallbackBytes)
                val retry = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_STREAM, safeUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(retry, subject))
            }
        }
    }

    fun emailPdf(
        context: Context,
        uri: Uri,
        recipientEmail: String,
        subject: String,
        bodyText: String,
        fallbackBytes: ByteArray? = null,
        fallbackFileName: String? = null
    ) {
        val emailIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            if (recipientEmail.isNotBlank()) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail))
            }
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, bodyText)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(emailIntent, "Send PDF to Email"))
        }.onFailure {
            if (fallbackBytes != null && !fallbackFileName.isNullOrBlank()) {
                val safeUri = writePdfToCacheForSharing(context, fallbackFileName, fallbackBytes)
                val retry = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    if (recipientEmail.isNotBlank()) {
                        putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail))
                    }
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, bodyText)
                    putExtra(Intent.EXTRA_STREAM, safeUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(retry, "Send PDF to Email"))
            }
        }
    }

    fun openPdf(
        context: Context,
        uri: Uri,
        title: String,
        fallbackBytes: ByteArray? = null,
        fallbackFileName: String? = null
    ) {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(viewIntent, title)
        runCatching {
            context.startActivity(chooser)
        }.onFailure {
            if (fallbackBytes != null && !fallbackFileName.isNullOrBlank()) {
                val safeUri = writePdfToCacheForSharing(context, fallbackFileName, fallbackBytes)
                val retry = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(safeUri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching {
                    context.startActivity(Intent.createChooser(retry, title))
                }.onFailure {
                    sharePdf(context, safeUri, title)
                }
            } else {
                sharePdf(context, uri, title)
            }
        }
    }

    private fun generateVerificationSlipDocument(
        context: Context,
        record: VerificationRecord,
        templatePdfBytes: ByteArray? = null
    ): PdfDocument {
        val data = IdentitySlipPdfOverlay.fromVerificationRecord(record)
        return IdentitySlipPdfOverlay.generateIdentitySlipDocument(
            context = context,
            templatePdfBytes = templatePdfBytes,
            data = data
        )
    }

    private fun generateTransactionReceiptDocument(transaction: WalletTransaction): PdfDocument {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val navy = Color.rgb(15, 45, 92)
        val emerald = Color.rgb(16, 185, 129)
        val amber = Color.rgb(217, 119, 6)
        val crimson = Color.rgb(220, 38, 38)
        val statusColor = when (transaction.status) {
            TransactionStatus.SUCCESS -> emerald
            TransactionStatus.PENDING -> amber
            else -> crimson
        }

        // Background
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), Paint().apply { color = Color.WHITE })

        // Header
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 92f, Paint().apply { color = navy })
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = 11f
        }
        canvas.drawText("SMARTLINK NG • OFFICIAL TRANSACTION RECEIPT", 36f, 40f, titlePaint)
        canvas.drawText("Smart Link Computer Business (CAC RC 9347502) • https://smartlinkng.com.ng", 36f, 64f, subPaint)

        // Summary Banner
        val summaryRect = RectF(36f, 116f, PAGE_WIDTH - 36f, 224f)
        canvas.drawRoundRect(
            summaryRect,
            14f,
            14f,
            Paint().apply { color = Color.argb(22, Color.red(statusColor), Color.green(statusColor), Color.blue(statusColor)) }
        )
        val svcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val amtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = statusColor
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(transaction.serviceName, 56f, 148f, svcPaint)
        canvas.drawText(Formatters.formatNaira(transaction.amount + transaction.fee, true), 56f, 184f, amtPaint)
        canvas.drawText("${transaction.status.name}  •  ${Formatters.formatDateTime(transaction.createdAt)}", 56f, 208f, statusPaint)

        var y = 248f
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 11f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Token / PIN Box if present
        if (transaction.tokenOrPin.isNotBlank()) {
            val tokenRect = RectF(36f, y, PAGE_WIDTH - 36f, y + 66f)
            canvas.drawRoundRect(tokenRect, 12f, 12f, Paint().apply { color = Color.rgb(239, 246, 255) })
            canvas.drawRoundRect(tokenRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navy
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            })
            canvas.drawText("ISSUED TOKEN / e-PIN / TRACKING", 52f, y + 24f, labelPaint)
            canvas.drawText(
                ellipsizeToWidth(transaction.tokenOrPin, amtPaint.apply { textSize = 14f }, (PAGE_WIDTH - 104).toFloat()),
                52f,
                y + 48f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = navy
                    textSize = 14f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                }
            )
            y += 88f
        }

        // Receipt details table
        val rows = buildList {
            add("Transaction Reference" to transaction.reference)
            add("Transaction Type" to transaction.type.name.replace("_", " "))
            add("Description" to transaction.description)
            if (transaction.recipientDetails.isNotBlank()) {
                add(com.example.ui.components.recipientLabelForTransaction(transaction.type) to transaction.recipientDetails)
            }
            add("Service Amount" to Formatters.formatNaira(transaction.amount, true))
            if (transaction.fee > 0.0) add("Convenience Fee" to Formatters.formatNaira(transaction.fee, true))
            add("Total Settled" to Formatters.formatNaira(transaction.amount + transaction.fee, true))
            add("Balance Before" to Formatters.formatNaira(transaction.balanceBefore, true))
            add("Balance After" to Formatters.formatNaira(transaction.balanceAfter, true))
        }

        val dividerPaint = Paint().apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 1f
        }
        rows.forEach { (k, v) ->
            canvas.drawText(k, 40f, y, labelPaint)
            canvas.drawText(ellipsizeToWidth(v, valPaint, 340f), 210f, y, valPaint)
            canvas.drawLine(40f, y + 10f, (PAGE_WIDTH - 40).toFloat(), y + 10f, dividerPaint)
            y += 30f
        }

        // Receipt QR Verification
        val qrPayload = "SMARTLINK_RECEIPT|REF=${transaction.reference}|SVC=${transaction.serviceName}|AMT=${transaction.amount}|STATUS=${transaction.status}"
        val qrBitmap = Formatters.generateQrBitmap(qrPayload, 220)
        if (qrBitmap != null) {
            val qrSize = 112f
            val qrLeft = (PAGE_WIDTH - qrSize) / 2f
            val qrTop = (y + 18f).coerceAtMost(640f)
            canvas.drawBitmap(
                qrBitmap,
                null,
                Rect(qrLeft.toInt(), qrTop.toInt(), (qrLeft + qrSize).toInt(), (qrTop + qrSize).toInt()),
                null
            )
            canvas.drawText("Scan QR to verify receipt authenticity", qrLeft - 24f, qrTop + qrSize + 16f, labelPaint)
        }

        drawFooter(canvas, "Smart Link Computer Business (CAC RC 9347502) • +234 808 549 0982 • support@smartlinkng.com.ng")
        document.finishPage(page)
        return document
    }

    private fun renderDocumentToBytes(document: PdfDocument): ByteArray {
        return ByteArrayOutputStream().use { out ->
            try {
                document.writeTo(out)
                out.toByteArray()
            } finally {
                document.close()
            }
        }
    }

    private fun writePdfToDownloads(context: Context, fileName: String, bytes: ByteArray): PdfExportResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/SmartLinkNG")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Could not create file in Downloads.")
            try {
                resolver.openOutputStream(uri)?.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                } ?: throw IOException("Unable to open Downloads output stream.")
                val clearPending = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(uri, clearPending, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            return PdfExportResult(
                uri = uri,
                fileName = fileName,
                displayLocation = "Downloads/SmartLinkNG/$fileName"
            )
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "SmartLinkNG").apply { mkdirs() }
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { stream ->
                stream.write(bytes)
                stream.flush()
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            return PdfExportResult(
                uri = uri,
                fileName = fileName,
                displayLocation = "SmartLinkNG/$fileName"
            )
        }
    }

    private fun writePdfToCacheForSharing(context: Context, fileName: String, bytes: ByteArray): Uri {
        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { stream ->
            stream.write(bytes)
            stream.flush()
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun drawFooter(canvas: Canvas, text: String) {
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9.5f
        }
        canvas.drawLine(36f, PAGE_HEIGHT - 44f, (PAGE_WIDTH - 36).toFloat(), PAGE_HEIGHT - 44f, Paint().apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 1f
        })
        canvas.drawText(text, 36f, PAGE_HEIGHT - 24f, footerPaint)
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint,
        lineHeight: Float
    ) {
        val words = text.split(" ")
        var line = StringBuilder()
        var y = startY
        words.forEach { word ->
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) <= maxWidth) {
                line = StringBuilder(candidate)
            } else {
                canvas.drawText(line.toString(), x, y, paint)
                y += lineHeight
                line = StringBuilder(word)
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line.toString(), x, y, paint)
        }
    }

    private fun ellipsizeToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 3 && paint.measureText(text.substring(0, end) + "...") > maxWidth) {
            end--
        }
        return if (end > 3) text.substring(0, end) + "..." else text.take(3)
    }

    fun buildVerificationSlipPdfFileName(record: VerificationRecord): String {
        val isBvn = record.serviceType == VerificationType.BVN ||
            record.serviceType == VerificationType.BVN_PHONE
        val isCac = record.serviceType == VerificationType.CAC
        val fmt = record.slipFormat.trim()

        val slipTypeLabel = when {
            isCac -> {
                if (fmt.isNotBlank() && !fmt.equals("Official Registry Report", ignoreCase = true)) {
                    fmt
                } else {
                    "CAC Slip"
                }
            }
            isBvn -> when {
                fmt.contains("Card", ignoreCase = true) && fmt.contains("BVN", ignoreCase = true) -> fmt
                fmt.contains("Card", ignoreCase = true) -> "BVN Premium Card"
                fmt.contains("Regular", ignoreCase = true) -> "BVN Slip"
                fmt.isBlank() || fmt.equals("Official Registry Report", ignoreCase = true) -> "BVN Slip"
                fmt.contains("BVN", ignoreCase = true) -> fmt
                else -> "BVN $fmt"
            }
            else -> when {
                fmt.contains("Regular", ignoreCase = true) -> "Regular Slip"
                fmt.contains("Improved", ignoreCase = true) -> "Improved Slip"
                fmt.contains("Premium", ignoreCase = true) ||
                    fmt.contains("Card", ignoreCase = true) ||
                    fmt.contains("White", ignoreCase = true) -> "Premium Card"
                fmt.isBlank() || fmt.equals("Official Registry Report", ignoreCase = true) -> "NIN Slip"
                else -> fmt
            }
        }

        val cleanSlipType = sanitizeFileLabel(slipTypeLabel, fallback = "Verification Slip")
        val rawId = record.verifiedId.trim().takeIf { it.isNotBlank() && !it.all { ch -> ch == '*' } }
            ?: record.maskedId.trim().takeIf { it.isNotBlank() && !it.all { ch -> ch == '*' } }
            ?: record.trackingId.trim().takeIf { it.isNotBlank() }
            ?: record.reference.trim()
        val cleanId = sanitizeFilePart(rawId)

        return "$cleanSlipType $cleanId.pdf"
    }

    private fun sanitizeFileLabel(raw: String, fallback: String): String {
        return raw.replace(Regex("[^A-Za-z0-9 _-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { fallback }
    }

    private fun sanitizeFilePart(raw: String): String {
        return raw.replace(Regex("[^A-Za-z0-9_-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .ifBlank { "DOC" }
    }
}
