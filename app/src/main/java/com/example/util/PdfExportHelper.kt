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

    suspend fun saveVerificationSlipPdf(
        context: Context,
        record: VerificationRecord,
        serverPdfBytes: ByteArray? = null
    ): Result<PdfExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val safeRef = sanitizeFilePart(record.reference)
            val fileName = "SmartLink_Slip_${safeRef}.pdf"
            val bytes = serverPdfBytes ?: renderDocumentToBytes(generateVerificationSlipDocument(record))
            writePdfToDownloads(context, fileName, bytes)
        }
    }

    suspend fun createVerificationSlipShareUri(
        context: Context,
        record: VerificationRecord,
        serverPdfBytes: ByteArray? = null
    ): Result<Pair<Uri, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val safeRef = sanitizeFilePart(record.reference)
            val fileName = "SmartLink_Slip_${safeRef}.pdf"
            val bytes = serverPdfBytes ?: renderDocumentToBytes(generateVerificationSlipDocument(record))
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

    fun sharePdf(context: Context, uri: Uri, subject: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, subject))
    }

    fun openPdf(context: Context, uri: Uri, title: String) {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(viewIntent, title)
        runCatching {
            context.startActivity(chooser)
        }.onFailure {
            sharePdf(context, uri, title)
        }
    }

    private fun generateVerificationSlipDocument(record: VerificationRecord): PdfDocument {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val isCardSlip = record.slipFormat.contains("CARD", ignoreCase = true) ||
            record.slipFormat.contains("WHITE", ignoreCase = true)

        val accentColor = if (isCardSlip) Color.rgb(15, 45, 92) else Color.rgb(11, 31, 58)
        val tintBg = Color.rgb(248, 250, 252)

        // Page background
        val bgPaint = Paint().apply { color = Color.WHITE }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)

        // Top Institutional Header Banner
        val headerPaint = Paint().apply { color = accentColor }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, headerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255)
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        canvas.drawText("FEDERAL REPUBLIC OF NIGERIA", 36f, 34f, subPaint)
        canvas.drawText(record.serviceTitle.uppercase(), 36f, 58f, titlePaint)
        canvas.drawText("SmartLink NG Official Verification Slip • Format: ${record.slipFormat}", 36f, 78f, subPaint)

        // Outer Slip Frame / Card Layout
        val cardTop = 122f
        val cardLeft = 36f
        val cardRight = PAGE_WIDTH - 36f
        val cardBottom = if (isCardSlip) 460f else 570f

        val cardFillPaint = Paint().apply { color = tintBg }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val cardRect = RectF(cardLeft, cardTop, cardRight, cardBottom)
        canvas.drawRoundRect(cardRect, 14f, 14f, cardFillPaint)
        canvas.drawRoundRect(cardRect, 14f, 14f, cardBorderPaint)

        // Inner Sub-header inside slip
        val subBarPaint = Paint().apply { color = Color.argb(24, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)) }
        canvas.drawRoundRect(RectF(cardLeft + 12f, cardTop + 12f, cardRight - 12f, cardTop + 62f), 10f, 10f, subBarPaint)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(11, 31, 58)
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 10.5f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        canvas.drawText(record.fullName, cardLeft + 24f, cardTop + 34f, namePaint)
        canvas.drawText("VERIFIED ID: ${record.verifiedId}   |   TRACKING: ${record.trackingId}", cardLeft + 24f, cardTop + 52f, monoPaint)

        // Demographic & Registry Rows
        val qrPayload = "SMARTLINK_VERIFICATION|REF=${record.reference}|TRK=${record.trackingId}|TYPE=${record.serviceType.name}|NAME=${record.fullName}|ID=${record.maskedId}"
        val qrBitmap = Formatters.generateQrBitmap(qrPayload, 240)

        var y = cardTop + 92f
        val rows = listOf(
            "Reference Number" to record.reference,
            "Tracking ID" to record.trackingId,
            "Gender" to record.gender,
            "Date of Birth / Reg" to record.dateOfBirth,
            "Phone Number" to record.phoneNumber,
            "State / LGA" to "${record.stateOfOrigin} / ${record.lga}",
            "Address" to record.address,
            "Provider Gateway" to record.providerName,
            "Issued At" to Formatters.formatDateTime(record.createdAt)
        )

        val textMaxX = if (qrBitmap != null) cardRight - 170f else cardRight - 24f
        val linePaint = Paint().apply {
            color = Color.argb(40, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
            strokeWidth = 1f
        }

        rows.forEach { (label, rawVal) ->
            canvas.drawText(label, cardLeft + 24f, y, labelPaint)
            val truncated = ellipsizeToWidth(rawVal, valuePaint, textMaxX - (cardLeft + 150f))
            canvas.drawText(truncated, cardLeft + 150f, y, valuePaint)
            canvas.drawLine(cardLeft + 24f, y + 8f, textMaxX, y + 8f, linePaint)
            y += 28f
        }

        // Embedded QR Seal on Right
        if (qrBitmap != null) {
            val qrSize = 128f
            val qrLeft = cardRight - qrSize - 24f
            val qrTop = cardTop + 88f
            val qrBoxPaint = Paint().apply { color = Color.WHITE }
            canvas.drawRoundRect(
                RectF(qrLeft - 6f, qrTop - 6f, qrLeft + qrSize + 6f, qrTop + qrSize + 24f),
                8f, 8f, qrBoxPaint
            )
            canvas.drawBitmap(
                qrBitmap,
                null,
                Rect(qrLeft.toInt(), qrTop.toInt(), (qrLeft + qrSize).toInt(), (qrTop + qrSize).toInt()),
                null
            )
            val scanHint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 8.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            canvas.drawText("SCAN QR TO VERIFY", qrLeft + 14f, qrTop + qrSize + 14f, scanHint)
        }

        // If CR80 Card Slip, also render Cut-out Card Back Panel
        if (isCardSlip) {
            val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(148, 163, 184)
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
                pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
            }
            val backTop = 486f
            val backBottom = 678f
            canvas.drawRoundRect(RectF(cardLeft, backTop, cardRight, backBottom), 14f, 14f, dashPaint)
            canvas.drawText("CR80 CARD REVERSE — PRINT & CUT ALONG DASHED LINE", cardLeft + 24f, backTop + 30f, monoPaint)
            canvas.drawText("DISCLAIMER & NDPA 2023 VERIFICATION NOTICE", cardLeft + 24f, backTop + 56f, valuePaint)
            drawWrappedText(
                canvas = canvas,
                text = "This digital identity slip was generated via SmartLink NG (Smart Link Computer Business, CAC RC 9347502) in accordance with the Nigeria Data Protection Act (NDPA) 2023 with explicit data-owner consent. Always confirm authenticity using the embedded QR reference (${record.reference}).",
                x = cardLeft + 24f,
                startY = backTop + 80f,
                maxWidth = (cardRight - cardLeft) - 48f,
                paint = labelPaint,
                lineHeight = 16f
            )
        }

        // Bottom Legal Footer
        drawFooter(canvas, "Smart Link Computer Business (CAC RC 9347502) • Support: +234 808 549 0982 • Smartlinkcomputerbusiness@gmail.com")

        document.finishPage(page)
        return document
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
            if (transaction.recipientDetails.isNotBlank()) add("Recipient / Meter / ID" to transaction.recipientDetails)
            add("Service Amount" to Formatters.formatNaira(transaction.amount, true))
            if (transaction.fee > 0.0) add("Convenience Fee" to Formatters.formatNaira(transaction.fee, true))
            add("Total Settled" to Formatters.formatNaira(transaction.amount + transaction.fee, true))
            add("Balance Before" to Formatters.formatNaira(transaction.balanceBefore, true))
            add("Balance After" to Formatters.formatNaira(transaction.balanceAfter, true))
            add("Execution Portal" to transaction.portal)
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

        drawFooter(canvas, "Smart Link Computer Business (CAC RC 9347502) • +234 808 549 0982 • Smartlinkcomputerbusiness@gmail.com")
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

    private fun sanitizeFilePart(raw: String): String {
        return raw.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "DOC" }
    }
}
