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

    suspend fun prepareAndDownloadVerificationSlip(
        context: Context,
        record: VerificationRecord,
        serverPdfBytes: ByteArray? = null
    ): Result<Pair<PdfExportResult, ByteArray>> = withContext(Dispatchers.IO) {
        runCatching {
            val safeRef = sanitizeFilePart(record.reference)
            val fileName = "SmartLink_Slip_${safeRef}.pdf"
            val bytes = serverPdfBytes ?: renderDocumentToBytes(generateVerificationSlipDocument(record))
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
            val safeRef = sanitizeFilePart(record.reference)
            val fileName = "SmartLink_Slip_${safeRef}.pdf"
            val bytes = serverPdfBytes ?: renderDocumentToBytes(generateVerificationSlipDocument(record))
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

    private fun decodePortraitBitmap(photoBase64: String): Bitmap? {
        val raw = photoBase64.trim()
            .removeSurrounding("\"")
            .replace("\\/", "/")
            .replace("\\n", "")
            .replace("\\r", "")
        if (raw.isEmpty()) return null
        val afterPrefix = raw.substringAfter("base64,", raw)
            .replace("\\s+".toRegex(), "")
            .replace('-', '+')
            .replace('_', '/')
        if (afterPrefix.isEmpty()) return null
        val rem = afterPrefix.length % 4
        val padded = if (rem == 0) afterPrefix else afterPrefix + "=".repeat(4 - rem)
        val bytes = runCatching {
            android.util.Base64.decode(padded, android.util.Base64.DEFAULT)
        }.getOrElse {
            runCatching { android.util.Base64.decode(padded, android.util.Base64.URL_SAFE) }.getOrNull()
        } ?: return null
        if (bytes.isEmpty()) return null
        return runCatching {
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun formatGrouped11(id: String): String {
        val digits = id.filter { it.isDigit() }
        return if (digits.length == 11) {
            "${digits.substring(0, 4)} ${digits.substring(4, 7)} ${digits.substring(7, 11)}"
        } else {
            id
        }
    }

    private fun splitFullName(fullName: String): Triple<String, String, String> {
        val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when (parts.size) {
            0 -> Triple("VERIFIED", "HOLDER", "")
            1 -> Triple(parts[0], "", "")
            2 -> Triple(parts[0], parts[1], "")
            else -> Triple(parts.first(), parts[1], parts.drop(2).joinToString(" "))
        }
    }

    private fun generateVerificationSlipDocument(record: VerificationRecord): PdfDocument {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val isBvn = record.serviceType == com.example.model.VerificationType.BVN ||
            record.serviceType == com.example.model.VerificationType.BVN_PHONE
        val isPremiumNin = !isBvn && (
            record.slipFormat.contains("Premium", ignoreCase = true) ||
                record.slipFormat.contains("Card", ignoreCase = true) ||
                record.slipFormat.contains("White", ignoreCase = true)
            )
        val isBvnCard = isBvn && record.slipFormat.contains("Card", ignoreCase = true)

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), Paint().apply { color = Color.WHITE })

        val portrait = decodePortraitBitmap(record.photoBase64)
        val qrPayload = "SMARTLINK_VERIFICATION|REF=${record.reference}|TRK=${record.trackingId}|TYPE=${record.serviceType.name}|NAME=${record.fullName}|ID=${record.maskedId}"
        val qrBitmap = Formatters.generateQrBitmap(qrPayload, 260)

        when {
            isPremiumNin -> drawNinPremiumCardOverlay(canvas, record, portrait, qrBitmap)
            !isBvn -> drawNinRegularSlipOverlay(canvas, record, portrait, qrBitmap)
            isBvnCard -> drawBvnCardOverlay(canvas, record, portrait, qrBitmap)
            else -> drawBvnSlipOverlay(canvas, record, portrait, qrBitmap)
        }

        drawFooter(canvas, "SmartLink NG • Ref: ${record.reference} • +234 808 549 0982 • support@smartlinkng.com.ng")
        document.finishPage(page)
        return document
    }

    private fun drawNinPremiumCardOverlay(
        canvas: Canvas,
        record: VerificationRecord,
        portrait: Bitmap?,
        qrBitmap: Bitmap?
    ) {
        val nimcGreen = Color.rgb(0, 114, 63)
        val deepInk = Color.rgb(15, 23, 42)
        val mutedInk = Color.rgb(71, 85, 105)
        val names = Formatters.resolveOverlayNames(
            surname = record.surname,
            firstName = record.firstName,
            otherName = record.middleName,
            fullName = record.fullName
        )
        val surname = names.topSurnameLine
        val givenNames = names.givenNamesLine

        // Top Institutional Header Banner
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 74f, Paint().apply { color = nimcGreen })
        canvas.drawText("FEDERAL REPUBLIC OF NIGERIA", 36f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255); textSize = 10.5f
        })
        canvas.drawText("DIGITAL NIN SLIP — PREMIUM CR80 CARD", 36f, 54f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 16.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        // CR80 Front Card Frame
        val cardLeft = 42f
        val cardTop = 106f
        val cardRight = PAGE_WIDTH - 42f
        val cardBottom = 418f
        val cardRect = RectF(cardLeft, cardTop, cardRight, cardBottom)
        canvas.drawRoundRect(cardRect, 16f, 16f, Paint().apply { color = Color.rgb(244, 251, 247) })
        canvas.drawRoundRect(cardRect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = nimcGreen; style = Paint.Style.STROKE; strokeWidth = 2.2f
        })

        // Card header
        canvas.drawText("FEDERAL REPUBLIC OF NIGERIA", cardLeft + 24f, cardTop + 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = nimcGreen; textSize = 16f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        canvas.drawText("DIGITAL NIN SLIP", cardLeft + 24f, cardTop + 54f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deepInk; textSize = 12.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        // Left Portrait Box
        val photoRect = Rect(
            (cardLeft + 24f).toInt(),
            (cardTop + 76f).toInt(),
            (cardLeft + 138f).toInt(),
            (cardTop + 216f).toInt()
        )
        drawPortraitBox(canvas, photoRect, portrait, nimcGreen, "PHOTO")

        // Center Overlaid Identity Fields
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk; textSize = 9.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deepInk; textSize = 12.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val colX = cardLeft + 158f
        canvas.drawText("SURNAME/NOM", colX, cardTop + 92f, labelPaint)
        canvas.drawText(ellipsizeToWidth(surname, valPaint, 195f), colX, cardTop + 109f, valPaint)

        canvas.drawText("GIVEN NAMES/PRENOMS", colX, cardTop + 136f, labelPaint)
        if (givenNames.isNotBlank()) {
            canvas.drawText(ellipsizeToWidth(givenNames, valPaint, 195f), colX, cardTop + 153f, valPaint)
        }

        canvas.drawText("DATE OF BIRTH", colX, cardTop + 180f, labelPaint)
        canvas.drawText(record.dateOfBirth, colX, cardTop + 197f, valPaint)

        canvas.drawText("SEX/SEXE", colX + 125f, cardTop + 180f, labelPaint)
        canvas.drawText(record.gender.take(1).uppercase().ifBlank { "M" }, colX + 125f, cardTop + 197f, valPaint)

        // Right QR + NGA + Issue Date
        if (qrBitmap != null) {
            val qrSize = 104f
            val qrLeft = cardRight - qrSize - 24f
            val qrTop = cardTop + 28f
            canvas.drawBitmap(qrBitmap, null, Rect(qrLeft.toInt(), qrTop.toInt(), (qrLeft + qrSize).toInt(), (qrTop + qrSize).toInt()), null)
            canvas.drawText("NGA", qrLeft + 26f, qrTop + qrSize + 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = deepInk; textSize = 20f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            })
            canvas.drawText("ISSUE DATE", qrLeft + 12f, qrTop + qrSize + 44f, labelPaint)
            canvas.drawText(Formatters.formatShortDate(record.createdAt), qrLeft + 4f, qrTop + qrSize + 60f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = deepInk; textSize = 10.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
        }

        // Bottom Centered Grouped 11-Digit NIN
        canvas.drawText("National Identification Number (NIN)", cardLeft + 136f, cardBottom - 54f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deepInk; textSize = 11f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        canvas.drawText(formatGrouped11(record.verifiedId), cardLeft + 116f, cardBottom - 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deepInk; textSize = 27f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })

        // Reverse Cut-Out Card Panel
        drawReverseCardPanel(canvas, cardLeft, 444f, cardRight, 650f, nimcGreen, record)
    }

    private fun drawNinRegularSlipOverlay(
        canvas: Canvas,
        record: VerificationRecord,
        portrait: Bitmap?,
        qrBitmap: Bitmap?
    ) {
        val headerBg = Color.rgb(20, 48, 86)
        val deepInk = Color.rgb(15, 23, 42)
        val mutedInk = Color.rgb(71, 85, 105)
        val (surname, firstName, middleName) = splitFullName(record.fullName)

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 84f, Paint().apply { color = headerBg })
        canvas.drawText("National Identity Management System", 36f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 18f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        canvas.drawText("Federal Republic of Nigeria • National Identification Number Slip (NINS)", 36f, 58f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255); textSize = 11f
        })

        val boxLeft = 36f
        val boxTop = 110f
        val boxRight = PAGE_WIDTH - 36f
        val boxBottom = 510f
        canvas.drawRoundRect(RectF(boxLeft, boxTop, boxRight, boxBottom), 12f, 12f, Paint().apply { color = Color.rgb(251, 250, 245) })
        canvas.drawRoundRect(RectF(boxLeft, boxTop, boxRight, boxBottom), 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85); style = Paint.Style.STROKE; strokeWidth = 1.6f
        })

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk; textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deepInk; textSize = 11.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint().apply { color = Color.rgb(203, 213, 225); strokeWidth = 1f }

        // Column 1 (Tracking, NIN, Issue Date) & Column 2 (Surname, First, Middle, Gender)
        val c1X = boxLeft + 16f
        val c2X = boxLeft + 192f
        val c3X = boxRight - 148f

        canvas.drawLine(c2X - 10f, boxTop + 14f, c2X - 10f, boxTop + 230f, linePaint)
        canvas.drawLine(c3X - 10f, boxTop + 14f, c3X - 10f, boxTop + 230f, linePaint)

        canvas.drawText("Tracking ID", c1X, boxTop + 34f, labelPaint)
        canvas.drawText(record.trackingId, c1X, boxTop + 52f, valPaint)
        canvas.drawLine(c1X, boxTop + 66f, c3X - 18f, boxTop + 66f, linePaint)

        canvas.drawText("NIN", c1X, boxTop + 90f, labelPaint)
        canvas.drawText(record.verifiedId, c1X, boxTop + 110f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(185, 28, 28); textSize = 13f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })
        canvas.drawLine(c1X, boxTop + 124f, c3X - 18f, boxTop + 124f, linePaint)

        canvas.drawText("Issue Date", c1X, boxTop + 148f, labelPaint)
        canvas.drawText(Formatters.formatShortDate(record.createdAt), c1X, boxTop + 166f, valPaint)

        canvas.drawText("Surname", c2X, boxTop + 34f, labelPaint)
        canvas.drawText(ellipsizeToWidth(surname, valPaint, 145f), c2X, boxTop + 52f, valPaint)
        canvas.drawText("First Name", c2X, boxTop + 90f, labelPaint)
        canvas.drawText(ellipsizeToWidth(firstName.ifBlank { surname }, valPaint, 145f), c2X, boxTop + 110f, valPaint)
        canvas.drawText("Middle Name", c2X, boxTop + 148f, labelPaint)
        canvas.drawText(ellipsizeToWidth(middleName.ifBlank { "-" }, valPaint, 145f), c2X, boxTop + 166f, valPaint)
        canvas.drawLine(c2X - 10f, boxTop + 180f, c3X - 18f, boxTop + 180f, linePaint)
        canvas.drawText("Gender", c2X, boxTop + 202f, labelPaint)
        canvas.drawText(record.gender, c2X, boxTop + 220f, valPaint)

        // Column 3: Address + Portrait
        drawPortraitBox(
            canvas,
            Rect(c3X.toInt(), (boxTop + 18f).toInt(), (boxRight - 16f).toInt(), (boxTop + 156f).toInt()),
            portrait,
            headerBg,
            "PHOTO"
        )
        canvas.drawText("Address", c3X, boxTop + 178f, labelPaint)
        drawWrappedText(canvas, record.address, c3X, boxTop + 194f, 132f, valPaint.apply { textSize = 9.5f }, 13f)

        canvas.drawLine(boxLeft + 14f, boxTop + 244f, boxRight - 14f, boxTop + 244f, linePaint)

        if (qrBitmap != null) {
            val qrSize = 112f
            canvas.drawBitmap(qrBitmap, null, Rect((boxLeft + 20f).toInt(), (boxTop + 260f).toInt(), (boxLeft + 20f + qrSize).toInt(), (boxTop + 260f + qrSize).toInt()), null)
        }
        drawWrappedText(
            canvas,
            "Note: This verified NINS slip was retrieved via SmartLink NG with explicit NDPA 2023 owner consent. Phone: ${record.phoneNumber} | DOB: ${record.dateOfBirth}.",
            boxLeft + 152f,
            boxTop + 286f,
            boxRight - boxLeft - 172f,
            labelPaint,
            15f
        )
    }

    private fun drawBvnSlipOverlay(
        canvas: Canvas,
        record: VerificationRecord,
        portrait: Bitmap?,
        qrBitmap: Bitmap?
    ) {
        val navy = Color.rgb(15, 45, 92)
        val deepInk = Color.rgb(15, 23, 42)
        val mutedInk = Color.rgb(71, 85, 105)
        val (surname, firstName, middleName) = splitFullName(record.fullName)

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 88f, Paint().apply { color = navy })
        canvas.drawText("BANK VERIFICATION NUMBER (BVN) SLIP", 36f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 18f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        canvas.drawText("The Bank Verification Number has successfully been verified.", 36f, 64f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255); textSize = 11.5f
        })

        canvas.drawText("Verified Date: ${Formatters.formatDateTime(record.createdAt)}", 36f, 114f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk; textSize = 10.5f
        })

        // Left Portrait + QR
        drawPortraitBox(canvas, Rect(36, 130, 184, 304), portrait, navy, "PASSPORT")
        if (qrBitmap != null) {
            canvas.drawBitmap(qrBitmap, null, Rect(48, 326, 172, 450), null)
            canvas.drawText("SCAN QR TO VERIFY", 52f, 466f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navy; textSize = 9f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            })
        }

        // Right Personal Information Table
        val tableLeft = 204f
        val tableRight = PAGE_WIDTH - 36f
        val tableTop = 130f
        canvas.drawRect(tableLeft, tableTop, tableRight, tableTop + 28f, Paint().apply { color = Color.rgb(241, 245, 249) })
        canvas.drawText("Personal Information", tableLeft + 105f, tableTop + 19f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deepInk; textSize = 12f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        val rows = listOf(
            "BVN" to record.verifiedId,
            "First Name" to firstName.ifBlank { surname },
            "Last Name" to surname,
            "Middle Name" to middleName.ifBlank { "-" },
            "Phone" to record.phoneNumber,
            "Date of Birth" to record.dateOfBirth,
            "Gender" to record.gender,
            "State / LGA" to "${record.stateOfOrigin} / ${record.lga}",
            "Address" to record.address
        )

        val borderPaint = Paint().apply { color = Color.rgb(148, 163, 184); style = Paint.Style.STROKE; strokeWidth = 1f }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedInk; textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = deepInk; textSize = 10.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }

        var y = tableTop + 28f
        val rowH = 34f
        rows.forEach { (k, v) ->
            canvas.drawRect(tableLeft, y, tableRight, y + rowH, borderPaint)
            canvas.drawLine(tableLeft + 115f, y, tableLeft + 115f, y + rowH, borderPaint)
            canvas.drawText(k, tableLeft + 10f, y + 21f, labelPaint)
            canvas.drawText(ellipsizeToWidth(v, valPaint, tableRight - tableLeft - 128f), tableLeft + 124f, y + 21f, valPaint)
            y += rowH
        }
    }

    private fun drawBvnCardOverlay(
        canvas: Canvas,
        record: VerificationRecord,
        portrait: Bitmap?,
        qrBitmap: Bitmap?
    ) {
        val navy = Color.rgb(23, 37, 84)
        val emerald = Color.rgb(0, 132, 61)
        val deepInk = Color.rgb(15, 23, 42)
        val mutedInk = Color.rgb(71, 85, 105)
        val (surname, firstName, middleName) = splitFullName(record.fullName)
        val otherNames = listOf(firstName, middleName).filter { it.isNotBlank() }.joinToString(", ")

        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 74f, Paint().apply { color = navy })
        canvas.drawText("BANK VERIFICATION NUMBER", 36f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255); textSize = 10.5f
        })
        canvas.drawText("BVN PLASTIC CR80 CARD", 36f, 54f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 16.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        val cardLeft = 42f
        val cardTop = 106f
        val cardRight = PAGE_WIDTH - 42f
        val cardBottom = 418f
        val cardRect = RectF(cardLeft, cardTop, cardRight, cardBottom)
        canvas.drawRoundRect(cardRect, 16f, 16f, Paint().apply { color = Color.WHITE })
        canvas.drawRoundRect(cardRect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; style = Paint.Style.STROKE; strokeWidth = 2.2f
        })

        canvas.drawText("Bank Verification Number", cardLeft + 24f, cardTop + 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 17f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        canvas.drawText("NGA", cardRight - 84f, cardTop + 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald; textSize = 20f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        drawPortraitBox(
            canvas,
            Rect((cardLeft + 24f).toInt(), (cardTop + 62f).toInt(), (cardLeft + 138f).toInt(), (cardTop + 206f).toInt()),
            portrait,
            navy,
            "PHOTO"
        )

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedInk; textSize = 9.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = deepInk; textSize = 12.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val colX = cardLeft + 158f

        canvas.drawText("SURNAME", colX, cardTop + 86f, labelPaint)
        canvas.drawText(ellipsizeToWidth(surname, valPaint, 210f), colX, cardTop + 104f, valPaint)

        canvas.drawText("FIRST NAME / OTHER NAME", colX, cardTop + 132f, labelPaint)
        canvas.drawText(ellipsizeToWidth(otherNames.ifBlank { surname }, valPaint, 210f), colX, cardTop + 150f, valPaint)

        canvas.drawText("DATE OF BIRTH", colX, cardTop + 178f, labelPaint)
        canvas.drawText(record.dateOfBirth, colX, cardTop + 196f, valPaint)

        canvas.drawText("GENDER", colX + 124f, cardTop + 178f, labelPaint)
        canvas.drawText(record.gender.take(1).uppercase().ifBlank { "M" }, colX + 124f, cardTop + 196f, valPaint)

        canvas.drawText("ISSUE DATE", colX + 204f, cardTop + 178f, labelPaint)
        canvas.drawText(Formatters.formatShortDate(record.createdAt), colX + 204f, cardTop + 196f, valPaint.apply { textSize = 10.5f })

        if (qrBitmap != null) {
            val qrSize = 72f
            val qrLeft = cardRight - qrSize - 24f
            canvas.drawBitmap(qrBitmap, null, Rect(qrLeft.toInt(), (cardTop + 54f).toInt(), (qrLeft + qrSize).toInt(), (cardTop + 54f + qrSize).toInt()), null)
        }

        canvas.drawText("Bank Verification Number (BVN)", cardLeft + 150f, cardBottom - 54f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deepInk; textSize = 12f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        canvas.drawText(formatGrouped11(record.verifiedId), cardLeft + 116f, cardBottom - 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deepInk; textSize = 27f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })

        drawReverseCardPanel(canvas, cardLeft, 444f, cardRight, 650f, navy, record)
    }

    private fun drawPortraitBox(canvas: Canvas, rect: Rect, portrait: Bitmap?, accentColor: Int, fallbackLabel: String) {
        canvas.drawRect(rect, Paint().apply { color = Color.rgb(226, 232, 240) })
        if (portrait != null && portrait.width > 0 && portrait.height > 0) {
            val targetRatio = rect.width().toFloat() / rect.height().toFloat().coerceAtLeast(1f)
            val srcRatio = portrait.width.toFloat() / portrait.height.toFloat().coerceAtLeast(1f)
            val srcRect = if (srcRatio > targetRatio) {
                val cropW = (portrait.height * targetRatio).toInt().coerceAtLeast(1)
                val left = ((portrait.width - cropW) / 2).coerceAtLeast(0)
                Rect(left, 0, (left + cropW).coerceAtMost(portrait.width), portrait.height)
            } else {
                val cropH = (portrait.width / targetRatio).toInt().coerceAtLeast(1)
                val top = ((portrait.height - cropH) / 2).coerceAtLeast(0)
                Rect(0, top, portrait.width, (top + cropH).coerceAtMost(portrait.height))
            }
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(portrait, srcRect, rect, bitmapPaint)
        } else {
            val centerX = (rect.left + rect.right) / 2f
            val centerY = (rect.top + rect.bottom) / 2f
            canvas.drawText(fallbackLabel, centerX - 20f, centerY + 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139); textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            })
        }
        canvas.drawRect(rect, Paint().apply {
            color = accentColor; style = Paint.Style.STROKE; strokeWidth = 1.4f
        })
    }

    private fun drawReverseCardPanel(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        accentColor: Int,
        record: VerificationRecord
    ) {
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
            pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor; textSize = 11.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42); textSize = 11f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(71, 85, 105); textSize = 10f }

        canvas.drawRoundRect(RectF(left, top, right, bottom), 14f, 14f, dashPaint)
        canvas.drawText("CR80 CARD REVERSE — PRINT & CUT ALONG DASHED LINE", left + 22f, top + 28f, monoPaint)
        canvas.drawText("DISCLAIMER & NDPA 2023 VERIFICATION NOTICE", left + 22f, top + 54f, valuePaint)
        drawWrappedText(
            canvas = canvas,
            text = "Generated via SmartLink NG with explicit NDPA 2023 owner consent. Tracking: ${record.trackingId} • Phone: ${record.phoneNumber} • Address: ${record.address}. Verify authenticity via QR Reference ${record.reference}.",
            x = left + 22f,
            startY = top + 78f,
            maxWidth = (right - left) - 44f,
            paint = labelPaint,
            lineHeight = 16f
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
            if (transaction.recipientDetails.isNotBlank()) add("Recipient / Meter / ID" to transaction.recipientDetails)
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

    private fun sanitizeFilePart(raw: String): String {
        return raw.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "DOC" }
    }
}
