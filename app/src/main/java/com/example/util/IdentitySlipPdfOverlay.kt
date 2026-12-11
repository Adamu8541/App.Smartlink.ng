package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Base64
import com.example.model.VerificationRecord
import com.example.model.VerificationType
import com.example.network.NetworkModule
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

/**
 * Direct Kotlin port of identitySlipPdfOverlay.ts for Android.
 *
 * Uses calibrated A4 PDF point coordinates (595.276 x 841.89 pt, origin bottom-left in PDF
 * mapped accurately to Android Canvas top-left coordinates: yCanvas = PAGE_HEIGHT - yPdf).
 *
 * Supports both:
 *  1. Overlaying directly onto an authentic fixed PDF template (rendered via PdfRenderer) when supplied.
 *  2. Self-contained vector template + calibrated overlay rendering when no template PDF bytes are passed,
 *     plus Universal Certificate PDF fallback for non-template services (e.g. CAC).
 */
object IdentitySlipPdfOverlay {

    const val PAGE_WIDTH = 595.276f
    const val PAGE_HEIGHT = 841.89f
    private const val PAGE_WIDTH_INT = 595
    private const val PAGE_HEIGHT_INT = 842

    data class BoxSpec(
        val x: Float,
        val y: Float,
        val width: Float,
        val height: Float
    )

    data class TextSpec(
        val x: Float,
        val y: Float,
        val size: Float,
        val color: Int,
        val bold: Boolean = false
    )

    data class DiagonalTextSpec(
        val x: Float,
        val y: Float,
        val angle: Float,
        val size: Float,
        val color: Int
    )

    data class GroupedNumberSpec(
        val startX: Float,
        val y: Float,
        val size: Float,
        val color: Int,
        val groupGapPt: Float,
        val groups: List<Int>,
        val bold: Boolean = false
    )

    data class PointSpec(val x: Float, val y: Float)

    data class IdentitySlipData(
        val firstName: String? = null,
        val lastName: String? = null,
        val surname: String? = null,
        val middleName: String? = null,
        val otherName: String? = null,
        val otherNames: String? = null,
        val fullName: String? = null,
        val gender: String? = null,
        val dateOfBirth: String? = null,
        val dob: String? = null,
        val birthdate: String? = null,
        val birthDate: String? = null,
        val photoUrl: String? = null,
        val photo: String? = null,
        val rawPhoto: String? = null,
        val image: String? = null,
        val base64Image: String? = null,
        val picture: String? = null,
        val avatar: String? = null,
        val applicantPhoto: String? = null,
        val photoUrlAlias: String? = null,
        val bvn: String? = null,
        val nin: String? = null,
        val idNumber: String? = null,
        val phoneNumber: String? = null,
        val phone: String? = null,
        val telephone: String? = null,
        val mobile: String? = null,
        val maritalStatus: String? = null,
        val enrolmentInstitution: String? = null,
        val enrolmentBranch: String? = null,
        val originState: String? = null,
        val originLga: String? = null,
        val residenceState: String? = null,
        val residenceLga: String? = null,
        val trackingId: String? = null,
        val address: String? = null,
        val addressLine1: String? = null,
        val addressLine2: String? = null,
        val lga: String? = null,
        val state: String? = null,
        val providerReference: String? = null,
        val engineTransactionId: String? = null,
        val verificationDateMillis: Long? = null,
        val qrPayload: String? = null,
        val slipType: String? = null,
        val serviceTitle: String? = null,
        val service: String? = null,
        val reference: String? = null,
        val receiptNumber: String? = null,
        val providerName: String? = null,
        val verifiedId: String? = null,
        val maskedId: String? = null,
        val fields: List<Pair<String, String>>? = null,
        val rawFields: Map<String, String> = emptyMap()
    )

    private fun rgbFloat(r: Float, g: Float, b: Float): Int = Color.rgb(
        (r * 255f).toInt().coerceIn(0, 255),
        (g * 255f).toInt().coerceIn(0, 255),
        (b * 255f).toInt().coerceIn(0, 255)
    )

    object Config {
        val photo = BoxSpec(x = 202.4f, y = 601.2f, width = 55.6f, height = 63.2f)
        val firstName = TextSpec(x = 268.0f, y = 623.6f, size = 6.5f, color = rgbFloat(0.05f, 0.05f, 0.1f), bold = false)
        val lastName = TextSpec(x = 268.0f, y = 641.0f, size = 6.5f, color = rgbFloat(0.05f, 0.05f, 0.1f), bold = false)
        val dateOfBirth = TextSpec(x = 268.0f, y = 604.0f, size = 8f, color = rgbFloat(0.05f, 0.05f, 0.1f), bold = false)
        val gender = TextSpec(x = 340.0f, y = 604.0f, size = 8f, color = rgbFloat(0.05f, 0.05f, 0.1f), bold = false)
        val issueDate = TextSpec(x = 369.5f, y = 600.9f, size = 7f, color = rgbFloat(0.05f, 0.05f, 0.1f), bold = false)
        val idNumber = GroupedNumberSpec(
            startX = 237.0f,
            y = 563.0f,
            size = 20f,
            color = Color.BLACK,
            groupGapPt = 12f,
            groups = listOf(4, 3, 4),
            bold = false
        )
        val qr = BoxSpec(x = 362.83f, y = 634.96f, width = 56.69f, height = 56.69f)
        val bottomRightDiagonalNin = DiagonalTextSpec(
            x = 396.0f,
            y = 558.0f,
            angle = 55f,
            size = 6.0f,
            color = rgbFloat(0.55f, 0.55f, 0.55f)
        )
        val engineRef = TextSpec(x = 364.5f, y = 625.5f, size = 6f, color = rgbFloat(0.55f, 0.55f, 0.55f), bold = false)
        val diagonalNinLine1 = PointSpec(x = 233.0f, y = 582.2f)
        val diagonalNinLine2 = PointSpec(x = 218.35f, y = 582.2f)
        const val diagonalNinAngle = 55f
        const val diagonalNinDistancePt = 12f
        const val diagonalNinSize = 6f
        val diagonalNinColor = rgbFloat(0.55f, 0.55f, 0.55f)
    }

    object RegularSlipConfig {
        val trackingId = TextSpec(x = 78.89f, y = 718.07f, size = 11.34f, color = Color.BLACK, bold = false)
        val nin = TextSpec(x = 89.86f, y = 689.42f, size = 11.34f, color = Color.BLACK, bold = false)
        val dateOfBirth = TextSpec(x = 98.0f, y = 644.44f, size = 11.34f, color = Color.BLACK, bold = false)
        val surname = TextSpec(x = 264.18f, y = 718.07f, size = 11.34f, color = Color.BLACK, bold = false)
        val firstName = TextSpec(x = 273.69f, y = 689.42f, size = 11.34f, color = Color.BLACK, bold = false)
        val middleName = TextSpec(x = 285.04f, y = 661.67f, size = 11.34f, color = Color.BLACK, bold = false)
        val gender = TextSpec(x = 256.40f, y = 633.91f, size = 11.34f, color = Color.BLACK, bold = false)
        val addressLine1 = TextSpec(x = 351.64f, y = 718.07f, size = 11.34f, color = Color.BLACK, bold = false)
        val addressLine2 = TextSpec(x = 351.64f, y = 689.42f, size = 11.34f, color = Color.BLACK, bold = false)
        val addressLine3 = TextSpec(x = 351.64f, y = 661.67f, size = 11.34f, color = Color.BLACK, bold = false)
        val photo = BoxSpec(x = 483.47f, y = 627.08f, width = 85.68f, height = 107.10f)
    }

    object BvnCardConfig {
        val photo = BoxSpec(x = 208.35f, y = 593.29f, width = 50.46f, height = 62.36f)
        val surname = TextSpec(x = 267.31f, y = 644.58f, size = 9.0f, color = Color.BLACK, bold = false)
        val firstOtherNames = TextSpec(x = 267.31f, y = 624.74f, size = 9.0f, color = Color.BLACK, bold = false)
        val dateOfBirth = TextSpec(x = 267.31f, y = 603.89f, size = 8.0f, color = Color.BLACK, bold = false)
        val gender = TextSpec(x = 325.98f, y = 603.48f, size = 9.0f, color = Color.BLACK, bold = false)
        val issueDate = TextSpec(x = 369.92f, y = 612.08f, size = 6.0f, color = Color.BLACK, bold = false)
        val bvnNumber = TextSpec(x = 260.79f, y = 572.10f, size = 15.0f, color = Color.BLACK, bold = false)
    }

    object BvnSlipConfig {
        val photo = BoxSpec(x = 108.20f, y = 433.64f, width = 182.50f, height = 161.40f)
        val headerDate = TextSpec(x = 395.00f, y = 616.30f, size = 9.5f, color = Color.BLACK, bold = false)
        const val VALUE_X = 225.05f
        const val MAX_WIDTH = 225.0f
        const val FONT_SIZE = 9.5f
        val TABLE_COLOR = Color.BLACK

        data class RowSpec(val key: String, val label: String, val y: Float, val isBold: Boolean = false)

        val rows = listOf(
            RowSpec("bvn", "BVN", 394.85f, false),
            RowSpec("firstName", "First Name", 373.61f, false),
            RowSpec("middleName", "Middle Name", 352.49f, false),
            RowSpec("lastName", "Last Name", 331.25f, false),
            RowSpec("dateOfBirth", "Date of Birth", 310.01f, false),
            RowSpec("gender", "Gender", 288.89f, false),
            RowSpec("maritalStatus", "Marital Status", 267.62f, false),
            RowSpec("phoneNumber", "Phone Number", 246.38f, false),
            RowSpec("enrolmentInstitution", "Enrolment Institution", 225.26f, false),
            RowSpec("enrolmentBranch", "Enrolment Branch", 204.02f, false),
            RowSpec("originState", "Origin State", 182.78f, false),
            RowSpec("originLga", "Origin LGA", 161.66f, false),
            RowSpec("residenceState", "Residence State", 140.42f, false),
            RowSpec("residenceLga", "Residence LGA", 119.18f, false),
            RowSpec("residentialAddress", "Residential Address", 98.04f, false)
        )
    }

    // ---------------------------------------------------------------
    // Small helpers
    // ---------------------------------------------------------------

    fun sanitizeWinAnsiText(value: Any?): String {
        if (value == null) return ""
        var s = value.toString()
        s = s
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("[\u2018\u2019\u201A\u201B\u02BC\u02BB]"), "'")
            .replace(Regex("[\u201C\u201D\u201E\u201F]"), "\"")
            .replace(Regex("[\u2013\u2014\u2015]"), "-")
            .replace("\u2026", "...")
            .replace("\u00A0", " ")
            .replace("\u20A6", "NGN ")
            .replace("\u0198", "K")
            .replace("\u0199", "k")
            .replace("\u0181", "B")
            .replace("\u0253", "b")
            .replace("\u018A", "D")
            .replace("\u0257", "d")
            .replace("\u01B3", "Y")
            .replace("\u01B4", "y")
            .replace("\u018F", "E")
            .replace("\u0259", "e")

        s = runCatching {
            Normalizer.normalize(s, Normalizer.Form.NFKD).replace(Regex("[\\u0300-\\u036f]"), "")
        }.getOrDefault(s)

        return s
            .replace(Regex("[^\\x20-\\x7E\\xA0-\\xFF]"), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    private fun safeTextWidth(paint: Paint, text: String?, size: Float): Float {
        val clean = sanitizeWinAnsiText(text)
        if (clean.isEmpty()) return 0f
        paint.textSize = size
        return paint.measureText(clean)
    }

    private fun safeDrawText(
        canvas: Canvas,
        text: String?,
        x: Float,
        yPdf: Float,
        size: Float,
        color: Int,
        bold: Boolean = false,
        angleDegrees: Float? = null
    ) {
        val clean = sanitizeWinAnsiText(text)
        if (clean.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = size
            this.typeface = Typeface.create(
                Typeface.SANS_SERIF,
                if (bold) Typeface.BOLD else Typeface.NORMAL
            )
        }
        val yCanvas = PAGE_HEIGHT - yPdf
        if (angleDegrees != null && angleDegrees != 0f) {
            canvas.save()
            canvas.translate(x, yCanvas)
            // PDF rotate(degrees) is counter-clockwise; Android Canvas.rotate(degrees) is clockwise.
            canvas.rotate(-angleDegrees)
            canvas.drawText(clean, 0f, 0f, paint)
            canvas.restore()
        } else {
            canvas.drawText(clean, x, yCanvas, paint)
        }
    }

    private fun decodeProviderImage(photoInput: String): Bitmap? {
        val raw = photoInput.trim()
            .removeSurrounding("\"")
            .replace("\\/", "/")
        if (raw.isEmpty()) return null

        if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
            val fetched = runCatching {
                val req = Request.Builder().url(raw).get().build()
                NetworkModule.httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val bytes = resp.body?.bytes() ?: return@use null
                    if (bytes.isEmpty()) return@use null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }.getOrNull()
            if (fetched != null) return fetched
        }

        val commaIdx = raw.indexOf(',')
        val base64Part = if (commaIdx != -1 && raw.substring(0, commaIdx).contains("base64", ignoreCase = true)) {
            raw.substring(commaIdx + 1)
        } else {
            raw
        }

        var clean = base64Part
            .replace("\\n", "")
            .replace("\\r", "")
            .replace(Regex("\\s+"), "")
            .replace('-', '+')
            .replace('_', '/')
            .replace(Regex("[^A-Za-z0-9+/=]"), "")

        if (clean.isEmpty()) return null
        while (clean.length % 4 != 0) clean += "="

        val bytes = runCatching { Base64.decode(clean, Base64.DEFAULT) }
            .getOrElse { runCatching { Base64.decode(clean, Base64.URL_SAFE) }.getOrNull() }
            ?: return null
        if (bytes.isEmpty()) return null
        return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
    }

    private fun drawImageCover(canvas: Canvas, bitmap: Bitmap, box: BoxSpec) {
        if (bitmap.width <= 0 || bitmap.height <= 0 || box.width <= 0f || box.height <= 0f) return

        val left = box.x
        val bottom = PAGE_HEIGHT - box.y
        val top = PAGE_HEIGHT - (box.y + box.height)
        val right = box.x + box.width
        val destClip = RectF(left, top, right, bottom)

        val imgRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
        val boxRatio = box.width / box.height

        val drawWidth: Float
        val drawHeight: Float
        if (imgRatio > boxRatio) {
            drawHeight = box.height
            drawWidth = drawHeight * imgRatio
        } else {
            drawWidth = box.width
            drawHeight = drawWidth / imgRatio
        }
        val drawLeft = left - (drawWidth - box.width) / 2f
        val drawTop = top - (drawHeight - box.height) / 2f
        val drawRect = RectF(drawLeft, drawTop, drawLeft + drawWidth, drawTop + drawHeight)

        canvas.save()
        canvas.clipRect(destClip)
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, null, drawRect, bitmapPaint)
        canvas.restore()
    }

    fun parseFlexibleDate(input: String?): Date? {
        val str = input?.trim().orEmpty()
        if (str.isEmpty()) return null

        // Epoch millis
        if (str.matches(Regex("^\\d{13}$"))) {
            return str.toLongOrNull()?.let { Date(it) }
        }

        // DD/MM/YYYY or DD-MM-YYYY
        Regex("^(\\d{1,2})[/-](\\d{1,2})[/-](\\d{4})$").matchEntire(str)?.let { m ->
            val day = m.groupValues[1].toIntOrNull() ?: return@let
            val month = m.groupValues[2].toIntOrNull() ?: return@let
            val year = m.groupValues[3].toIntOrNull() ?: return@let
            if (month in 1..12 && day in 1..31) {
                return Calendar.getInstance().apply {
                    clear()
                    set(year, month - 1, day, 12, 0, 0)
                }.time
            }
        }

        // YYYY/MM/DD or YYYY-MM-DD (optionally with time)
        Regex("^(\\d{4})[/-](\\d{1,2})[/-](\\d{1,2})(?:[T\\s].*)?$").matchEntire(str)?.let { m ->
            val year = m.groupValues[1].toIntOrNull() ?: return@let
            val month = m.groupValues[2].toIntOrNull() ?: return@let
            val day = m.groupValues[3].toIntOrNull() ?: return@let
            if (month in 1..12 && day in 1..31) {
                return Calendar.getInstance().apply {
                    clear()
                    set(year, month - 1, day, 12, 0, 0)
                }.time
            }
        }

        val patterns = listOf(
            "dd MMM yyyy",
            "dd-MMM-yyyy",
            "d MMM yyyy",
            "MMM dd, yyyy",
            "MMMM dd, yyyy",
            "dd MMMM yyyy",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd HH:mm:ss",
            "EEE MMM dd HH:mm:ss zzz yyyy"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply { isLenient = true }.parse(str)
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    fun formatDateLikeTemplate(input: String?): String {
        val raw = input?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        val d = parseFlexibleDate(raw) ?: return raw
        return SimpleDateFormat("dd MMM yyyy", Locale.US).format(d)
    }

    fun formatDateLikeTemplate(millis: Long): String {
        return SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(millis))
    }

    fun formatBvnSlipDateTime(millisOrDate: Long? = null, rawInput: String? = null): String {
        val d = when {
            millisOrDate != null -> Date(millisOrDate)
            !rawInput.isNullOrBlank() -> parseFlexibleDate(rawInput) ?: Date()
            else -> Date()
        }
        val cal = Calendar.getInstance().apply { time = d }
        val day = cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        val month = SimpleDateFormat("MMM", Locale.US).format(d)
        val year = cal.get(Calendar.YEAR)
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE).toString().padStart(2, '0')
        val ampm = if (hour24 >= 12) "pm" else "am"
        val hour12 = if (hour24 % 12 == 0) 12 else hour24 % 12
        val time = "${hour12.toString().padStart(2, '0')}:${minute}$ampm"
        return "$day $month, $year. $time"
    }

    fun formatDobForSlip(rawDate: String?): String {
        val s = rawDate?.trim().orEmpty()
        if (s.isEmpty()) return ""
        if (Regex("^\\d{1,2}[\\s/-][A-Za-z]{3,9}[\\s/-]\\d{4}$").matches(s) ||
            Regex("^\\d{1,2}[/-]\\d{1,2}[/-]\\d{4}$").matches(s)
        ) {
            return s.uppercase(Locale.US)
        }
        Regex("^(\\d{4})[-/. ](\\d{1,2})[-/. ](\\d{1,2})").find(s)?.let { m ->
            val year = m.groupValues[1]
            val monthNum = m.groupValues[2].toIntOrNull() ?: 0
            val day = m.groupValues[3].padStart(2, '0')
            val months = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
            if (monthNum in 1..12) {
                return "$day ${months[monthNum - 1]} $year"
            }
        }
        return s.uppercase(Locale.US)
    }

    fun generateIdentitySlipQrPayload(
        firstName: String? = null,
        lastName: String? = null,
        surname: String? = null,
        dateOfBirth: String? = null,
        nin: String? = null,
        bvn: String? = null,
        idNumber: String? = null,
        customPayload: String? = null
    ): String {
        val fName = firstName.orEmpty().trim()
        val lName = (lastName?.takeIf { it.isNotBlank() } ?: surname.orEmpty()).trim()
        val dobText = formatDateLikeTemplate(dateOfBirth)
        val id = (nin?.takeIf { it.isNotBlank() }
            ?: bvn?.takeIf { it.isNotBlank() }
            ?: idNumber.orEmpty()).trim()

        val custom = customPayload?.trim().orEmpty()
        if (custom.isNotEmpty()) {
            val hasDob = Regex("date\\s*of\\s*birth|dob", RegexOption.IGNORE_CASE).containsMatchIn(custom)
            return if (!hasDob && dobText.isNotEmpty()) {
                "$custom\nDate of Birth: $dobText"
            } else {
                custom
            }
        }

        return listOf(
            "First Name: $fName",
            "Surname: $lName",
            "Date of Birth: $dobText",
            "NIN: $id"
        ).joinToString("\n")
    }

    private fun generateZeroMarginQrBitmap(content: String, sizePx: Int = 400): Bitmap? {
        return runCatching {
            val hints = mapOf(EncodeHintType.MARGIN to 0)
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bitmap
        }.getOrNull()
    }

    private fun normalizeGender(g: String?): String {
        val trimmed = g?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        val first = trimmed.first().uppercaseChar()
        return if (first == 'M' || first == 'F') first.toString() else trimmed.uppercase(Locale.US)
    }

    private fun drawGroupedNumber(
        canvas: Canvas,
        digits: String,
        cfg: GroupedNumberSpec
    ) {
        val clean = digits.filter { it.isDigit() }
        val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(
                Typeface.SANS_SERIF,
                if (cfg.bold) Typeface.BOLD else Typeface.NORMAL
            )
            textSize = cfg.size
        }
        var cursor = cfg.startX
        var offset = 0
        for (groupLen in cfg.groups) {
            if (offset >= clean.length) break
            val end = (offset + groupLen).coerceAtMost(clean.length)
            val group = clean.substring(offset, end)
            offset += groupLen

            safeDrawText(
                canvas = canvas,
                text = group,
                x = cursor,
                yPdf = cfg.y,
                size = cfg.size,
                color = cfg.color,
                bold = cfg.bold
            )
            val groupWidth = safeTextWidth(measurePaint, group, cfg.size)
            cursor += groupWidth + cfg.groupGapPt
        }
    }

    data class RegularAddressLines(val line1: String, val line2: String, val line3: String)

    fun splitRegularSlipAddress(data: IdentitySlipData): RegularAddressLines {
        val raw = data.rawFields
        val rawState = listOf(
            data.residenceState,
            raw["stateOfResidence"],
            data.state,
            raw["residence_state"],
            raw["state_of_residence"],
            data.originState,
            raw["stateOfOrigin"],
            raw["state_of_origin"],
            raw["state"]
        ).firstOrNull { !it.isNullOrBlank() }.orEmpty().trim()

        val rawLga = listOf(
            data.residenceLga,
            raw["lgaOfResidence"],
            data.lga,
            raw["residence_lga"],
            raw["lga_of_residence"],
            data.originLga,
            raw["lgaOfOrigin"],
            raw["lga_of_origin"],
            raw["town"],
            raw["city"],
            raw["lga"]
        ).firstOrNull { !it.isNullOrBlank() }.orEmpty().trim()

        val rawAddress = listOf(
            data.address,
            raw["residence_address"],
            raw["residential_address"],
            raw["residenceAddress"],
            raw["residentialAddress"],
            data.addressLine1,
            raw["street"],
            raw["home_address"],
            raw["registered_address"]
        ).firstOrNull { !it.isNullOrBlank() }.orEmpty().trim()

        var line1 = rawAddress
        val line2 = rawLga
        val line3 = rawState

        if (line1.isNotEmpty()) {
            var clean = line1
            if (line3.isNotEmpty()) {
                val baseState = line3.replace(Regex("\\s*\\([^)]*\\)"), "").trim()
                if (baseState.isNotEmpty()) {
                    val re = Regex(
                        "[,\\s]+(?:${Pattern.quote(line3)}|${Pattern.quote(baseState)})(?:\\s+STATE)?$",
                        RegexOption.IGNORE_CASE
                    )
                    val testClean = clean.replace(re, "").trim()
                    if (testClean.isNotEmpty()) clean = testClean
                }
            }
            if (line2.isNotEmpty()) {
                val baseLga = line2.replace(Regex("\\s*\\([^)]*\\)"), "").trim()
                if (baseLga.isNotEmpty()) {
                    val re = Regex(
                        "[,\\s]+(?:${Pattern.quote(line2)}|${Pattern.quote(baseLga)})(?:\\s+LGA)?$",
                        RegexOption.IGNORE_CASE
                    )
                    val testClean = clean.replace(re, "").trim()
                    if (testClean.isNotEmpty()) clean = testClean
                }
            }
            line1 = clean
        }

        if (line1.isNotEmpty() &&
            ((line2.isNotEmpty() && line1.equals(line2, ignoreCase = true)) ||
                (line3.isNotEmpty() && line1.equals(line3, ignoreCase = true)))
        ) {
            line1 = ""
        }

        return RegularAddressLines(
            line1 = line1.uppercase(Locale.US),
            line2 = line2.uppercase(Locale.US),
            line3 = line3.uppercase(Locale.US)
        )
    }

    fun getOrCreateTrackingId(data: IdentitySlipData): String {
        val candidate = listOf(
            data.trackingId,
            data.rawFields["trackingId"],
            data.rawFields["tracking_id"],
            data.rawFields["trackingID"]
        ).firstOrNull { !it.isNullOrBlank() }.orEmpty()
        return candidate.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").uppercase(Locale.US)
    }

    private fun extractCandidatePhoto(data: IdentitySlipData): String {
        val raw = data.rawFields
        return listOf(
            data.photoUrl,
            data.photo,
            data.rawPhoto,
            data.image,
            data.base64Image,
            data.picture,
            data.avatar,
            data.applicantPhoto,
            data.photoUrlAlias,
            raw["photoUrl"],
            raw["photo"],
            raw["rawPhoto"],
            raw["image"],
            raw["base64Image"],
            raw["picture"],
            raw["avatar"],
            raw["applicant_photo"],
            raw["photo_url"]
        ).firstOrNull { !it.isNullOrBlank() }.orEmpty().trim()
    }

    private fun extractNamesForOverlay(data: IdentitySlipData): Triple<String, String, String> {
        val raw = data.rawFields
        var rawFirstName = data.firstName.orEmpty().trim()
        var rawLastName = (data.lastName?.takeIf { it.isNotBlank() } ?: data.surname.orEmpty()).trim()
        var rawMiddleName = listOf(
            data.middleName,
            data.otherName,
            data.otherNames,
            raw["middle_name"],
            raw["middlename"],
            raw["other_name"],
            raw["other_names"]
        ).firstOrNull { !it.isNullOrBlank() }.orEmpty().trim()
        val rawFullName = data.fullName.orEmpty().trim()

        val isLastNameMissingOrDuplicate = rawLastName.isEmpty() ||
            (rawFirstName.isNotEmpty() && rawLastName.equals(rawFirstName, ignoreCase = true))

        if (isLastNameMissingOrDuplicate && rawFullName.isNotEmpty()) {
            val parts = rawFullName.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (parts.size >= 2) {
                val distinctParts = parts.filter { p ->
                    rawFirstName.isEmpty() || !p.equals(rawFirstName, ignoreCase = true)
                }
                if (distinctParts.isNotEmpty()) {
                    rawLastName = distinctParts[0]
                    if (rawMiddleName.isEmpty() && distinctParts.size > 1) {
                        rawMiddleName = distinctParts.drop(1).joinToString(" ")
                    }
                } else {
                    rawLastName = parts.getOrElse(1) { parts[0] }
                }
            }
        }

        if (rawFirstName.isEmpty() && rawFullName.isNotEmpty()) {
            val parts = rawFullName.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (parts.size >= 2) {
                if (rawLastName.isNotEmpty()) {
                    val distinct = parts.filter { !it.equals(rawLastName, ignoreCase = true) }
                    rawFirstName = distinct.firstOrNull() ?: parts[1]
                    if (rawMiddleName.isEmpty() && distinct.size > 1) {
                        rawMiddleName = distinct.drop(1).joinToString(" ")
                    }
                } else {
                    rawLastName = parts[0]
                    rawFirstName = parts[1]
                    if (rawMiddleName.isEmpty() && parts.size > 2) {
                        rawMiddleName = parts.drop(2).joinToString(" ")
                    }
                }
            } else {
                rawFirstName = parts.firstOrNull().orEmpty()
            }
        }

        if (rawMiddleName.isEmpty() && rawFullName.isNotEmpty()) {
            val parts = rawFullName.split(Regex("[\\s,]+")).filter { it.isNotBlank() }
            if (parts.size >= 3) {
                val remaining = parts.filter { p ->
                    (rawLastName.isEmpty() || !p.equals(rawLastName, ignoreCase = true)) &&
                        (rawFirstName.isEmpty() || !p.equals(rawFirstName, ignoreCase = true))
                }
                if (remaining.isNotEmpty()) {
                    rawMiddleName = remaining.joinToString(" ")
                }
            }
        }

        if (rawFirstName.isEmpty() && rawLastName.isNotEmpty()) rawFirstName = rawLastName
        if (rawLastName.isEmpty() && rawFirstName.isNotEmpty()) rawLastName = rawFirstName

        return Triple(rawLastName, rawFirstName, rawMiddleName)
    }

    // ---------------------------------------------------------------
    // Template PDF renderer (when templatePdfBytes are provided)
    // ---------------------------------------------------------------

    private fun drawTemplatePageBackdrop(
        context: Context?,
        canvas: Canvas,
        templatePdfBytes: ByteArray
    ): Boolean {
        val cacheBase = context?.cacheDir ?: return false
        val tempFile = File.createTempFile("slip_tpl_", ".pdf", cacheBase)
        return try {
            tempFile.writeBytes(templatePdfBytes)
            ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return false
                    renderer.openPage(0).use { pdfPage ->
                        // Render at 200 DPI (same calibration scale as identitySlipPdfOverlay.ts: pt * 200/72)
                        val scale = 200f / 72f
                        val bmpW = (PAGE_WIDTH_INT * scale).toInt().coerceAtLeast(1)
                        val bmpH = (PAGE_HEIGHT_INT * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        pdfPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                        canvas.drawBitmap(
                            bitmap,
                            null,
                            RectF(0f, 0f, PAGE_WIDTH_INT.toFloat(), PAGE_HEIGHT_INT.toFloat()),
                            paint
                        )
                        bitmap.recycle()
                    }
                }
            }
            true
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    // ---------------------------------------------------------------
    // Public Generators matching identitySlipPdfOverlay.ts
    // ---------------------------------------------------------------

    fun generateIdentitySlipPdfBytes(
        context: Context? = null,
        templatePdfBytes: ByteArray? = null,
        data: IdentitySlipData
    ): ByteArray {
        val document = generateIdentitySlipDocument(context, templatePdfBytes, data)
        return ByteArrayOutputStream().use { out ->
            try {
                document.writeTo(out)
                out.toByteArray()
            } finally {
                document.close()
            }
        }
    }

    fun generateIdentitySlipDocument(
        context: Context? = null,
        templatePdfBytes: ByteArray? = null,
        data: IdentitySlipData
    ): PdfDocument {
        val slipType = data.slipType.orEmpty().uppercase(Locale.US)
        val isBvnSlip = slipType == "BVN_SLIP" ||
            slipType == "BVN_SLIP_1" ||
            slipType.contains("BVN_SLIP") ||
            slipType == "BVN_STANDARD"
        if (isBvnSlip) {
            return generateBvnSlipDocument(context, templatePdfBytes, data)
        }

        val isBvnCard = slipType == "BVN_CARD" ||
            slipType.contains("BVN_CARD") ||
            slipType == "BVN" ||
            slipType == "BVN_PLASTIC"
        if (isBvnCard) {
            return generateBvnCardDocument(context, templatePdfBytes, data)
        }

        val isRegular = slipType == "REGULAR" ||
            slipType == "NIN_REGULAR" ||
            slipType.contains("REGULAR")
        if (isRegular) {
            return generateRegularSlipDocument(context, templatePdfBytes, data)
        }

        val isUniversalOnly = slipType.contains("CAC") ||
            slipType.contains("UNIVERSAL") ||
            slipType.contains("REPORT") ||
            slipType.contains("TIN") ||
            slipType.contains("BANK")
        if (isUniversalOnly && templatePdfBytes == null) {
            return generateUniversalCertificateDocument(data)
        }

        return generatePremiumCardDocument(context, templatePdfBytes, data)
    }

    fun generatePremiumCardDocument(
        context: Context? = null,
        templatePdfBytes: ByteArray? = null,
        data: IdentitySlipData
    ): PdfDocument {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH_INT, PAGE_HEIGHT_INT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        canvas.drawRect(0f, 0f, PAGE_WIDTH_INT.toFloat(), PAGE_HEIGHT_INT.toFloat(), Paint().apply { color = Color.WHITE })

        val hasTemplate = templatePdfBytes != null && drawTemplatePageBackdrop(context, canvas, templatePdfBytes)
        if (!hasTemplate) {
            drawPremiumCardVectorBackdrop(canvas, data)
        }

        // ---- Photo -----------------------------------------------------
        val candidatePhoto = extractCandidatePhoto(data)
        if (candidatePhoto.isNotEmpty()) {
            decodeProviderImage(candidatePhoto)?.let { bmp ->
                drawImageCover(canvas, bmp, Config.photo)
                bmp.recycle()
            }
        }

        // ---- Names & Other/Middle Name Overlay --------------------------
        val (rawLastName, rawFirstName, rawMiddleName) = extractNamesForOverlay(data)
        var combinedFirstName = rawFirstName.replace(Regex("\\s+"), " ").trim()
        val cleanMiddle = rawMiddleName.replace(Regex("\\s+"), " ").trim()

        if (cleanMiddle.isNotEmpty()) {
            val lowerFirst = combinedFirstName.lowercase(Locale.US)
            val lowerMiddle = cleanMiddle.lowercase(Locale.US)
            if (!lowerFirst.contains(lowerMiddle)) {
                combinedFirstName = if (combinedFirstName.isNotEmpty()) {
                    "$combinedFirstName $cleanMiddle"
                } else {
                    cleanMiddle
                }
            }
        }
        combinedFirstName = combinedFirstName.replace(Regex("\\s+"), " ").trim()

        val firstName = combinedFirstName.uppercase(Locale.US)
        val lastName = rawLastName.replace(Regex("\\s+"), " ").trim().uppercase(Locale.US)

        val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val maxNameWidth = 92f

        measurePaint.typeface = Typeface.create(Typeface.SANS_SERIF, if (Config.firstName.bold) Typeface.BOLD else Typeface.NORMAL)
        var firstSize = Config.firstName.size
        val currentFirstWidth = safeTextWidth(measurePaint, firstName, firstSize)
        if (currentFirstWidth > maxNameWidth && currentFirstWidth > 0f) {
            firstSize = maxOf(5.0f, (maxNameWidth / currentFirstWidth) * firstSize)
        }

        measurePaint.typeface = Typeface.create(Typeface.SANS_SERIF, if (Config.lastName.bold) Typeface.BOLD else Typeface.NORMAL)
        var lastSize = Config.lastName.size
        val currentLastWidth = safeTextWidth(measurePaint, lastName, lastSize)
        if (currentLastWidth > maxNameWidth && currentLastWidth > 0f) {
            lastSize = maxOf(5.0f, (maxNameWidth / currentLastWidth) * lastSize)
        }

        safeDrawText(
            canvas,
            firstName,
            Config.firstName.x,
            Config.firstName.y,
            firstSize,
            Config.firstName.color,
            Config.firstName.bold
        )
        safeDrawText(
            canvas,
            lastName,
            Config.lastName.x,
            Config.lastName.y,
            lastSize,
            Config.lastName.color,
            Config.lastName.bold
        )

        // ---- DOB / Gender --------------------------------------------
        val rawDob = listOf(
            data.dateOfBirth,
            data.dob,
            data.birthdate,
            data.birthDate,
            data.rawFields["date_of_birth"],
            data.rawFields["birth_date"]
        ).firstOrNull { !it.isNullOrBlank() }.orEmpty()
        val formattedDob = formatDateLikeTemplate(rawDob)

        safeDrawText(
            canvas,
            formattedDob,
            Config.dateOfBirth.x,
            Config.dateOfBirth.y,
            Config.dateOfBirth.size,
            Config.dateOfBirth.color,
            Config.dateOfBirth.bold
        )
        safeDrawText(
            canvas,
            normalizeGender(data.gender),
            Config.gender.x,
            Config.gender.y,
            Config.gender.size,
            Config.gender.color,
            Config.gender.bold
        )

        // ---- Issue / verification date ---------------------------------
        val issueDateStr = formatDateLikeTemplate(data.verificationDateMillis ?: System.currentTimeMillis())
        safeDrawText(
            canvas,
            issueDateStr,
            Config.issueDate.x,
            Config.issueDate.y,
            Config.issueDate.size,
            Config.issueDate.color,
            Config.issueDate.bold
        )

        // ---- ID number (BVN/NIN), grouped 4-3-4 ------------------------
        val idNumber = listOf(data.nin, data.bvn, data.idNumber)
            .firstOrNull { !it.isNullOrBlank() }
            .orEmpty()
        if (idNumber.isNotEmpty()) {
            drawGroupedNumber(canvas, idNumber, Config.idNumber)
        }

        // ---- QR code (encodes First Name, Surname, Date of Birth, NIN) -
        val qrPayload = generateIdentitySlipQrPayload(
            firstName = firstName,
            lastName = lastName,
            dateOfBirth = formattedDob.ifBlank { rawDob },
            nin = idNumber,
            customPayload = data.qrPayload
        )
        generateZeroMarginQrBitmap(qrPayload, 400)?.let { qrBmp ->
            val left = Config.qr.x
            val bottom = PAGE_HEIGHT - Config.qr.y
            val top = PAGE_HEIGHT - (Config.qr.y + Config.qr.height)
            val right = Config.qr.x + Config.qr.width
            canvas.drawBitmap(qrBmp, null, RectF(left, top, right, bottom), null)
            qrBmp.recycle()
        }

        // ---- Diagonal Security NIN Overlays ----------------------------
        val diagonalNinText = (data.nin?.takeIf { it.isNotBlank() } ?: data.idNumber.orEmpty()).trim()
        if (diagonalNinText.isNotEmpty()) {
            safeDrawText(
                canvas = canvas,
                text = diagonalNinText,
                x = Config.bottomRightDiagonalNin.x,
                yPdf = Config.bottomRightDiagonalNin.y,
                size = Config.bottomRightDiagonalNin.size,
                color = Config.bottomRightDiagonalNin.color,
                bold = false,
                angleDegrees = Config.bottomRightDiagonalNin.angle
            )
            safeDrawText(
                canvas = canvas,
                text = diagonalNinText,
                x = Config.diagonalNinLine1.x,
                yPdf = Config.diagonalNinLine1.y,
                size = Config.diagonalNinSize,
                color = Config.diagonalNinColor,
                bold = false,
                angleDegrees = Config.diagonalNinAngle
            )
            safeDrawText(
                canvas = canvas,
                text = diagonalNinText,
                x = Config.diagonalNinLine2.x,
                yPdf = Config.diagonalNinLine2.y,
                size = Config.diagonalNinSize,
                color = Config.diagonalNinColor,
                bold = false,
                angleDegrees = Config.diagonalNinAngle
            )
        }

        document.finishPage(page)
        return document
    }

    fun generateRegularSlipDocument(
        context: Context? = null,
        templatePdfBytes: ByteArray? = null,
        data: IdentitySlipData
    ): PdfDocument {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH_INT, PAGE_HEIGHT_INT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        canvas.drawRect(0f, 0f, PAGE_WIDTH_INT.toFloat(), PAGE_HEIGHT_INT.toFloat(), Paint().apply { color = Color.WHITE })

        val hasTemplate = templatePdfBytes != null && drawTemplatePageBackdrop(context, canvas, templatePdfBytes)
        if (!hasTemplate) {
            drawRegularSlipVectorBackdrop(canvas, data)
        }

        // 1. Applicant Photo
        val candidatePhoto = extractCandidatePhoto(data)
        if (candidatePhoto.isNotEmpty()) {
            decodeProviderImage(candidatePhoto)?.let { bmp ->
                drawImageCover(canvas, bmp, RegularSlipConfig.photo)
                bmp.recycle()
            }
        }

        // 2. Names Extraction
        val (rawLastName, rawFirstName, rawMiddleName) = extractNamesForOverlay(data)
        val surname = (rawLastName.ifBlank { rawFirstName }).trim().uppercase(Locale.US)
        val firstName = (rawFirstName.ifBlank { rawLastName }).trim().uppercase(Locale.US)
        val middleName = rawMiddleName.trim().uppercase(Locale.US)

        // 3. Tracking ID
        val trackingId = getOrCreateTrackingId(data)
        if (trackingId.isNotEmpty()) {
            safeDrawText(
                canvas,
                trackingId,
                RegularSlipConfig.trackingId.x,
                RegularSlipConfig.trackingId.y,
                RegularSlipConfig.trackingId.size,
                RegularSlipConfig.trackingId.color
            )
        }

        // 4. NIN (11 digits unmasked)
        val rawNin = (data.nin?.takeIf { it.isNotBlank() } ?: data.idNumber.orEmpty()).filter { it.isDigit() }
        if (rawNin.isNotEmpty()) {
            safeDrawText(
                canvas,
                rawNin,
                RegularSlipConfig.nin.x,
                RegularSlipConfig.nin.y,
                RegularSlipConfig.nin.size,
                RegularSlipConfig.nin.color
            )
        }

        // 4b. Date of Birth
        val rawDob = listOf(
            data.dateOfBirth,
            data.dob,
            data.rawFields["birth_date"],
            data.birthDate,
            data.rawFields["dateOfBirth"],
            data.rawFields["dob"]
        ).firstOrNull { !it.isNullOrBlank() }.orEmpty().trim()
        val formattedDob = formatDobForSlip(rawDob)
        if (formattedDob.isNotEmpty()) {
            safeDrawText(
                canvas,
                formattedDob,
                RegularSlipConfig.dateOfBirth.x,
                RegularSlipConfig.dateOfBirth.y,
                RegularSlipConfig.dateOfBirth.size,
                RegularSlipConfig.dateOfBirth.color
            )
        }

        // 5-7. Surname, First Name, Middle Name
        if (surname.isNotEmpty()) {
            safeDrawText(
                canvas,
                surname,
                RegularSlipConfig.surname.x,
                RegularSlipConfig.surname.y,
                RegularSlipConfig.surname.size,
                RegularSlipConfig.surname.color
            )
        }
        if (firstName.isNotEmpty()) {
            safeDrawText(
                canvas,
                firstName,
                RegularSlipConfig.firstName.x,
                RegularSlipConfig.firstName.y,
                RegularSlipConfig.firstName.size,
                RegularSlipConfig.firstName.color
            )
        }
        if (middleName.isNotEmpty()) {
            safeDrawText(
                canvas,
                middleName,
                RegularSlipConfig.middleName.x,
                RegularSlipConfig.middleName.y,
                RegularSlipConfig.middleName.size,
                RegularSlipConfig.middleName.color
            )
        }

        // 8. Gender ("M" or "F")
        val rawGender = (data.gender?.takeIf { it.isNotBlank() } ?: "M").trim()
        val cleanGender = if (rawGender.lowercase(Locale.US).startsWith("f")) "F" else "M"
        safeDrawText(
            canvas,
            cleanGender,
            RegularSlipConfig.gender.x,
            RegularSlipConfig.gender.y,
            RegularSlipConfig.gender.size,
            RegularSlipConfig.gender.color
        )

        // 9. Address (3 lines: Street, LGA, State)
        val addr = splitRegularSlipAddress(data)
        val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        fun drawFittedAddressLine(text: String, spec: TextSpec, maxW: Float = 125f) {
            val cleanText = sanitizeWinAnsiText(text)
            if (cleanText.isEmpty()) return
            var size = spec.size
            val textW = safeTextWidth(measurePaint, cleanText, size)
            if (textW > maxW && textW > 0f) {
                size = maxOf(6.5f, (maxW / textW) * size)
            }
            safeDrawText(canvas, cleanText, spec.x, spec.y, size, spec.color)
        }

        if (addr.line1.isNotEmpty()) drawFittedAddressLine(addr.line1, RegularSlipConfig.addressLine1)
        if (addr.line2.isNotEmpty()) drawFittedAddressLine(addr.line2, RegularSlipConfig.addressLine2)
        if (addr.line3.isNotEmpty()) drawFittedAddressLine(addr.line3, RegularSlipConfig.addressLine3)

        document.finishPage(page)
        return document
    }

    fun generateBvnCardDocument(
        context: Context? = null,
        templatePdfBytes: ByteArray? = null,
        data: IdentitySlipData
    ): PdfDocument {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH_INT, PAGE_HEIGHT_INT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        canvas.drawRect(0f, 0f, PAGE_WIDTH_INT.toFloat(), PAGE_HEIGHT_INT.toFloat(), Paint().apply { color = Color.WHITE })

        val hasTemplate = templatePdfBytes != null && drawTemplatePageBackdrop(context, canvas, templatePdfBytes)
        if (!hasTemplate) {
            drawBvnCardVectorBackdrop(canvas, data)
        }

        // 1. Photo
        val candidatePhoto = extractCandidatePhoto(data)
        if (candidatePhoto.isNotEmpty()) {
            decodeProviderImage(candidatePhoto)?.let { bmp ->
                drawImageCover(canvas, bmp, BvnCardConfig.photo)
                bmp.recycle()
            }
        }

        // 2. Names Extraction (Surname and First + Other Names)
        val (rawLastName, rawFirstName, rawMiddleName) = extractNamesForOverlay(data)
        val surname = (rawLastName.ifBlank { rawFirstName }).trim().uppercase(Locale.US)
        val rawCleanFirstName = rawFirstName.trim().uppercase(Locale.US)
        val rawCleanMiddleName = rawMiddleName.trim().uppercase(Locale.US)
        val rawFullName = data.fullName.orEmpty().trim()

        val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        if (surname.isNotEmpty()) {
            var size = BvnCardConfig.surname.size
            val textWidth = safeTextWidth(measurePaint, surname, size)
            val maxWidth = 135f
            if (textWidth > maxWidth && textWidth > 0f) {
                size = maxOf(6.0f, (maxWidth / textWidth) * size)
            }
            safeDrawText(canvas, surname, BvnCardConfig.surname.x, BvnCardConfig.surname.y, size, BvnCardConfig.surname.color)
        }

        val surnameTokens = surname.split(Regex("[\\s,]+")).map { it.trim().uppercase(Locale.US) }.filter { it.isNotEmpty() }
        val firstTokens = rawCleanFirstName
            .split(Regex("[\\s,]+"))
            .map { it.trim().uppercase(Locale.US) }
            .filter { it.isNotEmpty() && it !in surnameTokens }
        val middleTokens = rawCleanMiddleName
            .split(Regex("[\\s,]+"))
            .map { it.trim().uppercase(Locale.US) }
            .filter { it.isNotEmpty() && it !in surnameTokens && it !in firstTokens }

        var firstOtherNames = ""
        if (firstTokens.isNotEmpty() && middleTokens.isNotEmpty()) {
            firstOtherNames = "${firstTokens.joinToString(" ")}, ${middleTokens.joinToString(" ")}"
        } else if (firstTokens.isNotEmpty()) {
            firstOtherNames = firstTokens.joinToString(" ")
        } else if (middleTokens.isNotEmpty()) {
            firstOtherNames = middleTokens.joinToString(" ")
        } else if (rawFullName.isNotEmpty()) {
            val fullTokens = rawFullName
                .split(Regex("[\\s,]+"))
                .map { it.trim().uppercase(Locale.US) }
                .filter { it.isNotEmpty() && it !in surnameTokens }
            if (fullTokens.isNotEmpty()) {
                firstOtherNames = if (fullTokens.size > 1) {
                    "${fullTokens[0]}, ${fullTokens.drop(1).joinToString(" ")}"
                } else {
                    fullTokens[0]
                }
            }
        }

        if (firstOtherNames.isNotEmpty()) {
            var size = BvnCardConfig.firstOtherNames.size
            val textWidth = safeTextWidth(measurePaint, firstOtherNames, size)
            val maxWidth = 135f
            if (textWidth > maxWidth && textWidth > 0f) {
                size = maxOf(6.0f, (maxWidth / textWidth) * size)
            }
            safeDrawText(
                canvas,
                firstOtherNames,
                BvnCardConfig.firstOtherNames.x,
                BvnCardConfig.firstOtherNames.y,
                size,
                BvnCardConfig.firstOtherNames.color
            )
        }

        // 3. Date of Birth
        val rawDob = listOf(
            data.dateOfBirth,
            data.dob,
            data.birthdate,
            data.birthDate,
            data.rawFields["date_of_birth"],
            data.rawFields["birth_date"]
        ).firstOrNull { !it.isNullOrBlank() }.orEmpty()
        val formattedDob = formatDateLikeTemplate(rawDob)
        if (formattedDob.isNotEmpty()) {
            safeDrawText(
                canvas,
                formattedDob,
                BvnCardConfig.dateOfBirth.x,
                BvnCardConfig.dateOfBirth.y,
                BvnCardConfig.dateOfBirth.size,
                BvnCardConfig.dateOfBirth.color
            )
        }

        // 4. Gender ("M" or "F")
        val rawGender = (data.gender?.takeIf { it.isNotBlank() } ?: "M").trim()
        val cleanGender = if (rawGender.lowercase(Locale.US).startsWith("f")) "F" else "M"
        safeDrawText(
            canvas,
            cleanGender,
            BvnCardConfig.gender.x,
            BvnCardConfig.gender.y,
            BvnCardConfig.gender.size,
            BvnCardConfig.gender.color
        )

        // 5. Issue Date
        val formattedIssueDate = formatDateLikeTemplate(data.verificationDateMillis ?: System.currentTimeMillis())
        if (formattedIssueDate.isNotEmpty()) {
            safeDrawText(
                canvas,
                formattedIssueDate,
                BvnCardConfig.issueDate.x,
                BvnCardConfig.issueDate.y,
                BvnCardConfig.issueDate.size,
                BvnCardConfig.issueDate.color
            )
        }

        // 6. BVN Number ("XXXX XXX XXXX")
        val rawBvn = listOf(data.bvn, data.idNumber, data.rawFields["bvnNumber"])
            .firstOrNull { !it.isNullOrBlank() }
            .orEmpty()
            .filter { it.isDigit() }
        if (rawBvn.isNotEmpty()) {
            val formattedBvn = if (rawBvn.length == 11) {
                "${rawBvn.substring(0, 4)} ${rawBvn.substring(4, 7)} ${rawBvn.substring(7, 11)}"
            } else {
                rawBvn
            }
            safeDrawText(
                canvas,
                formattedBvn,
                BvnCardConfig.bvnNumber.x,
                BvnCardConfig.bvnNumber.y,
                BvnCardConfig.bvnNumber.size,
                BvnCardConfig.bvnNumber.color
            )
        }

        document.finishPage(page)
        return document
    }

    fun generateBvnSlipDocument(
        context: Context? = null,
        templatePdfBytes: ByteArray? = null,
        data: IdentitySlipData
    ): PdfDocument {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH_INT, PAGE_HEIGHT_INT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        canvas.drawRect(0f, 0f, PAGE_WIDTH_INT.toFloat(), PAGE_HEIGHT_INT.toFloat(), Paint().apply { color = Color.WHITE })

        val hasTemplate = templatePdfBytes != null && drawTemplatePageBackdrop(context, canvas, templatePdfBytes)
        if (!hasTemplate) {
            drawBvnSlipVectorBackdrop(canvas)
        }

        // 1. Applicant Photo
        val candidatePhoto = extractCandidatePhoto(data)
        if (candidatePhoto.isNotEmpty()) {
            decodeProviderImage(candidatePhoto)?.let { bmp ->
                drawImageCover(canvas, bmp, BvnSlipConfig.photo)
                bmp.recycle()
            }
        }

        // 2. Header Date with Time
        val formattedHeaderDate = formatBvnSlipDateTime(millisOrDate = data.verificationDateMillis)
        if (formattedHeaderDate.isNotEmpty()) {
            safeDrawText(
                canvas,
                formattedHeaderDate,
                BvnSlipConfig.headerDate.x,
                BvnSlipConfig.headerDate.y,
                BvnSlipConfig.headerDate.size,
                BvnSlipConfig.headerDate.color
            )
        }

        val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun drawTableCell(text: String, y: Float, isBold: Boolean = false) {
            val cleanText = sanitizeWinAnsiText(text)
            if (cleanText.isEmpty()) return
            var size = BvnSlipConfig.FONT_SIZE
            measurePaint.typeface = Typeface.create(
                Typeface.SANS_SERIF,
                if (isBold) Typeface.BOLD else Typeface.NORMAL
            )
            val width = safeTextWidth(measurePaint, cleanText, size)
            if (width > BvnSlipConfig.MAX_WIDTH && width > 0f) {
                size = maxOf(6.0f, (BvnSlipConfig.MAX_WIDTH / width) * size)
            }
            safeDrawText(
                canvas,
                cleanText,
                BvnSlipConfig.VALUE_X,
                y,
                size,
                BvnSlipConfig.TABLE_COLOR,
                isBold
            )
        }

        // 4. Data Extraction
        val raw = data.rawFields
        val rawBvn = listOf(data.bvn, data.idNumber, raw["bvnNumber"])
            .firstOrNull { !it.isNullOrBlank() }
            .orEmpty()
            .trim()
        var rawFirstName = data.firstName.orEmpty().trim().uppercase(Locale.US)
        var rawMiddleName = listOf(data.middleName, data.otherName, data.otherNames, raw["middle_name"])
            .firstOrNull { !it.isNullOrBlank() }
            .orEmpty()
            .trim()
            .uppercase(Locale.US)
        var rawLastName = (data.lastName?.takeIf { it.isNotBlank() } ?: data.surname.orEmpty())
            .trim()
            .uppercase(Locale.US)
        val rawFullName = data.fullName.orEmpty().trim()

        if ((rawLastName.isEmpty() || (rawFirstName.isNotEmpty() && rawLastName.equals(rawFirstName, ignoreCase = true))) &&
            rawFullName.isNotEmpty()
        ) {
            val parts = rawFullName.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (parts.size >= 2) {
                rawLastName = parts[0].uppercase(Locale.US)
                rawFirstName = parts[1].uppercase(Locale.US)
                if (rawMiddleName.isEmpty() && parts.size > 2) {
                    rawMiddleName = parts.drop(2).joinToString(" ").uppercase(Locale.US)
                }
            }
        }

        val rawDob = listOf(
            data.dateOfBirth,
            data.dob,
            data.birthdate,
            data.birthDate,
            raw["date_of_birth"],
            raw["birth_date"]
        ).firstOrNull { !it.isNullOrBlank() }.orEmpty()
        val formattedDob = formatDateLikeTemplate(rawDob)

        val rawGender = (data.gender?.takeIf { it.isNotBlank() } ?: "M").trim()
        val gender = if (rawGender.lowercase(Locale.US).startsWith("f")) "FEMALE" else "MALE"

        val maritalStatus = listOf(
            data.maritalStatus,
            raw["maritalStatus"],
            raw["marital_status"]
        ).firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty().ifBlank { "Single" }

        val phoneNumber = listOf(
            data.phoneNumber,
            data.phone,
            data.telephone,
            data.mobile,
            raw["mobileNumber"],
            raw["phone_number"],
            raw["mobile_number"],
            raw["phoneNo"],
            raw["phone_no"],
            raw["phoneNumber1"],
            raw["telephoneno"],
            raw["telephone_number"]
        ).firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()

        val enrolmentInstitution = listOf(
            data.enrolmentInstitution,
            raw["enrolmentInstitution"],
            raw["institution"],
            raw["bank"],
            raw["enrolment_institution"]
        ).firstOrNull { !it.isNullOrBlank() }?.trim()?.uppercase(Locale.US).orEmpty().ifBlank { "NIBSS" }

        val enrolmentBranch = listOf(
            data.enrolmentBranch,
            raw["enrolmentBranch"],
            raw["branch"],
            raw["enrolment_branch"]
        ).firstOrNull { !it.isNullOrBlank() }?.trim()?.uppercase(Locale.US).orEmpty().ifBlank { "HEAD OFFICE" }

        val originState = listOf(
            data.originState,
            raw["originState"],
            raw["stateOfOrigin"],
            raw["state_of_origin"],
            raw["origin_state"],
            data.state
        ).firstOrNull { !it.isNullOrBlank() }?.trim()?.uppercase(Locale.US).orEmpty()

        val originLga = listOf(
            data.originLga,
            raw["originLga"],
            raw["lgaOfOrigin"],
            raw["lga_of_origin"],
            raw["origin_lga"],
            data.lga
        ).firstOrNull { !it.isNullOrBlank() }?.trim()?.uppercase(Locale.US).orEmpty()

        val residenceState = listOf(
            data.residenceState,
            raw["residenceState"],
            raw["stateOfResidence"],
            raw["residence_state"],
            raw["state_of_residence"],
            data.state
        ).firstOrNull { !it.isNullOrBlank() }?.trim()?.uppercase(Locale.US).orEmpty()

        val residenceLga = listOf(
            data.residenceLga,
            raw["residenceLga"],
            raw["lgaOfResidence"],
            raw["residence_lga"],
            raw["lga_of_residence"],
            data.lga
        ).firstOrNull { !it.isNullOrBlank() }?.trim()?.uppercase(Locale.US).orEmpty()

        val residentialAddress = listOf(
            data.address,
            raw["residence_address"],
            raw["residential_address"],
            data.addressLine1,
            raw["street"]
        ).firstOrNull { !it.isNullOrBlank() }?.trim()?.uppercase(Locale.US).orEmpty()

        val valuesByKey = mapOf(
            "bvn" to rawBvn,
            "firstName" to rawFirstName,
            "middleName" to rawMiddleName,
            "lastName" to rawLastName,
            "dateOfBirth" to formattedDob,
            "gender" to gender,
            "maritalStatus" to maritalStatus,
            "phoneNumber" to phoneNumber,
            "enrolmentInstitution" to enrolmentInstitution,
            "enrolmentBranch" to enrolmentBranch,
            "originState" to originState,
            "originLga" to originLga,
            "residenceState" to residenceState,
            "residenceLga" to residenceLga,
            "residentialAddress" to residentialAddress
        )

        BvnSlipConfig.rows.forEach { row ->
            drawTableCell(valuesByKey[row.key].orEmpty(), row.y, row.isBold)
        }

        document.finishPage(page)
        return document
    }

    fun generateUniversalCertificateDocument(data: IdentitySlipData): PdfDocument {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH_INT, PAGE_HEIGHT_INT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        canvas.drawRect(0f, 0f, PAGE_WIDTH_INT.toFloat(), PAGE_HEIGHT_INT.toFloat(), Paint().apply { color = Color.WHITE })

        val navy = Color.rgb(15, 45, 92)
        val emerald = Color.rgb(5, 150, 105)
        val slateDark = Color.rgb(17, 24, 39)
        val slateMuted = Color.rgb(107, 114, 128)
        val lightBg = Color.rgb(245, 247, 250)
        val borderCol = Color.rgb(229, 231, 235)

        // Top Header Banner (x=0, y_pdf=PAGE_HEIGHT-96, w=PAGE_WIDTH, h=96)
        canvas.drawRect(0f, 0f, PAGE_WIDTH, 96f, Paint().apply { color = navy })
        safeDrawText(canvas, "SMARTLINK NG", 40f, PAGE_HEIGHT - 42f, 18f, Color.WHITE, bold = true)
        val subtitle = if (!data.serviceTitle.isNullOrBlank()) {
            "${data.serviceTitle} - Official Digital Verification Record"
        } else {
            "Official Digital Identity & Compliance Verification Record"
        }
        safeDrawText(canvas, subtitle, 40f, PAGE_HEIGHT - 62f, 10f, rgbFloat(0.85f, 0.9f, 0.98f), bold = false)
        safeDrawText(canvas, "VERIFIED", PAGE_WIDTH - 110f, PAGE_HEIGHT - 52f, 12f, rgbFloat(0.45f, 0.95f, 0.72f), bold = true)

        // Meta Info Box
        var cursorY = PAGE_HEIGHT - 135f
        val metaTop = PAGE_HEIGHT - (cursorY + 12f)
        val metaBottom = PAGE_HEIGHT - (cursorY - 38f)
        canvas.drawRect(40f, metaTop, PAGE_WIDTH - 40f, metaBottom, Paint().apply { color = lightBg })
        canvas.drawRect(40f, metaTop, PAGE_WIDTH - 40f, metaBottom, Paint().apply {
            color = borderCol; style = Paint.Style.STROKE; strokeWidth = 1f
        })

        val refText = sanitizeWinAnsiText(data.providerReference ?: data.reference ?: data.engineTransactionId ?: "N/A")
        val dateText = formatBvnSlipDateTime(millisOrDate = data.verificationDateMillis)
        val portalText = sanitizeWinAnsiText(data.providerName ?: "SmartLink National Verification Gateway")

        safeDrawText(canvas, "Reference: $refText", 52f, cursorY - 4f, 9f, slateDark, bold = true)
        safeDrawText(canvas, "Issued: $dateText", 52f, cursorY - 22f, 8.5f, slateMuted, bold = false)
        safeDrawText(canvas, "Gateway: $portalText", 310f, cursorY - 13f, 8.5f, emerald, bold = false)

        // Optional photo + QR section
        cursorY -= 62f
        val candidatePhoto = extractCandidatePhoto(data)
        val embeddedPhoto = if (candidatePhoto.isNotEmpty()) decodeProviderImage(candidatePhoto) else null
        val qrPayload = generateIdentitySlipQrPayload(
            firstName = data.firstName ?: data.fullName,
            lastName = data.lastName ?: data.surname,
            dateOfBirth = data.dateOfBirth ?: data.dob,
            nin = data.nin ?: data.bvn ?: data.idNumber ?: data.verifiedId ?: refText,
            customPayload = data.qrPayload
        )
        val qrBmp = generateZeroMarginQrBitmap(qrPayload, 260)

        if (embeddedPhoto != null || qrBmp != null) {
            if (embeddedPhoto != null) {
                drawImageCover(canvas, embeddedPhoto, BoxSpec(40f, cursorY - 82f, 72f, 82f))
                embeddedPhoto.recycle()
            }
            if (qrBmp != null) {
                val qrBox = BoxSpec(PAGE_WIDTH - 40f - 78f, cursorY - 82f, 78f, 78f)
                canvas.drawBitmap(
                    qrBmp,
                    null,
                    RectF(
                        qrBox.x,
                        PAGE_HEIGHT - (qrBox.y + qrBox.height),
                        qrBox.x + qrBox.width,
                        PAGE_HEIGHT - qrBox.y
                    ),
                    null
                )
                qrBmp.recycle()
            }
            val nameTitle = sanitizeWinAnsiText(
                data.fullName?.takeIf { it.isNotBlank() }
                    ?: listOfNotNull(data.lastName ?: data.surname, data.firstName, data.middleName)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                        .ifBlank { data.verifiedId ?: "Verified Record" }
            )
            val textX = if (embeddedPhoto != null) 128f else 40f
            safeDrawText(canvas, nameTitle.uppercase(Locale.US), textX, cursorY - 26f, 13f, slateDark, bold = true)
            val idSub = sanitizeWinAnsiText(data.nin ?: data.bvn ?: data.idNumber ?: data.verifiedId ?: data.maskedId ?: "")
            if (idSub.isNotEmpty()) {
                safeDrawText(canvas, "ID / Reference: $idSub", textX, cursorY - 46f, 10f, navy, bold = false)
            }
            cursorY -= 104f
        }

        // Normalized rows
        val rows = mutableListOf<Pair<String, String>>()
        if (!data.fields.isNullOrEmpty()) {
            data.fields.forEach { (label, value) ->
                val cleanVal = sanitizeWinAnsiText(value)
                if (cleanVal.isNotEmpty()) rows.add(sanitizeWinAnsiText(label) to cleanVal)
            }
        } else {
            fun pushIf(label: String, value: String?) {
                val clean = sanitizeWinAnsiText(value)
                if (clean.isNotEmpty()) rows.add(label to clean)
            }
            pushIf(
                "Full Name",
                data.fullName?.takeIf { it.isNotBlank() }
                    ?: listOfNotNull(data.firstName, data.middleName, data.lastName ?: data.surname)
                        .filter { it.isNotBlank() }.joinToString(" ")
            )
            pushIf("First Name", data.firstName)
            pushIf("Middle Name", data.middleName)
            pushIf("Surname / Last Name", data.lastName ?: data.surname)
            pushIf("National ID (NIN)", data.nin)
            pushIf("BVN", data.bvn)
            pushIf("Verification ID", data.idNumber ?: data.verifiedId)
            pushIf("Date of Birth", formatDateLikeTemplate(data.dateOfBirth ?: data.dob))
            pushIf("Gender", data.gender)
            pushIf("Phone Number", data.phoneNumber ?: data.phone)
            pushIf("Tracking ID", data.trackingId)
            pushIf("Address", data.address ?: data.addressLine1)
            pushIf("LGA", data.residenceLga ?: data.lga ?: data.originLga)
            pushIf("State", data.residenceState ?: data.state ?: data.originState)
        }

        safeDrawText(canvas, "VERIFIED RECORD ATTRIBUTES", 40f, cursorY, 10f, navy, bold = true)
        cursorY -= 14f

        val rowHeight = 22f
        val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val maxValWidth = PAGE_WIDTH - 250f
        var idx = 0
        while (idx < rows.size && cursorY > 75f) {
            val (label, value) = rows[idx]
            if (idx % 2 == 0) {
                val rowTop = PAGE_HEIGHT - (cursorY + 6f)
                val rowBottom = PAGE_HEIGHT - (cursorY - rowHeight + 6f)
                canvas.drawRect(40f, rowTop, PAGE_WIDTH - 40f, rowBottom, Paint().apply { color = lightBg })
            }
            safeDrawText(canvas, label, 50f, cursorY - 9f, 8.5f, slateMuted, bold = true)

            var valText = value
            var valSize = 9f
            val measured = safeTextWidth(measurePaint, valText, valSize)
            if (measured > maxValWidth && measured > 0f) {
                valSize = maxOf(7f, (maxValWidth / measured) * valSize)
                if (safeTextWidth(measurePaint, valText, valSize) > maxValWidth && valText.length > 72) {
                    valText = valText.take(72) + "..."
                }
            }
            safeDrawText(canvas, valText, 210f, cursorY - 9f, valSize, slateDark, bold = false)
            cursorY -= rowHeight
            idx++
        }

        val disclaimer = "Generated via SmartLink NG Verification Portal. Verify authenticity using the reference & QR code above."
        val dw = safeTextWidth(measurePaint, disclaimer, 7.5f)
        safeDrawText(canvas, disclaimer, maxOf(20f, (PAGE_WIDTH - dw) / 2f), 28f, 7.5f, slateMuted, bold = false)

        document.finishPage(page)
        return document
    }

    // ---------------------------------------------------------------
    // Standalone Calibrated Vector Backdrops (when no template PDF bytes)
    // Positioned directly around the exact calibrated CONFIG coordinates
    // ---------------------------------------------------------------

    private fun drawPremiumCardVectorBackdrop(canvas: Canvas, data: IdentitySlipData) {
        val nimcGreen = Color.rgb(0, 114, 63)
        val deepInk = Color.rgb(15, 23, 42)
        val mutedInk = Color.rgb(71, 85, 105)

        // Page top banner
        canvas.drawRect(0f, 0f, PAGE_WIDTH_INT.toFloat(), 68f, Paint().apply { color = nimcGreen })
        canvas.drawText("FEDERAL REPUBLIC OF NIGERIA", 36f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255); textSize = 10f
        })
        canvas.drawText("DIGITAL NIN SLIP — PREMIUM CR80 CARD", 36f, 50f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 15.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })

        // Card outer cut-out guide & front CR80 card aligned to CONFIG (x=186..436, yCanvas=114..308)
        val cardRect = RectF(186f, 114f, 436f, 308f)
        canvas.drawRoundRect(cardRect, 10f, 10f, Paint().apply { color = Color.rgb(245, 252, 248) })
        canvas.drawRoundRect(cardRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = nimcGreen; style = Paint.Style.STROKE; strokeWidth = 1.6f
        })

        // Card header (left of QR at x=362.83)
        canvas.drawText("FEDERAL REPUBLIC OF NIGERIA", 202.4f, 134f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = nimcGreen; textSize = 8.6f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        canvas.drawText("DIGITAL NIN SLIP", 202.4f, 147f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deepInk; textSize = 7.2f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })

        // Photo aperture frame aligned to Config.photo
        val photoRect = RectF(
            Config.photo.x,
            PAGE_HEIGHT - (Config.photo.y + Config.photo.height),
            Config.photo.x + Config.photo.width,
            PAGE_HEIGHT - Config.photo.y
        )
        canvas.drawRect(photoRect, Paint().apply { color = Color.rgb(238, 242, 246) })
        canvas.drawRect(photoRect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225); style = Paint.Style.STROKE; strokeWidth = 0.8f
        })

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk; textSize = 4.8f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("SURNAME/NOM", Config.lastName.x, (PAGE_HEIGHT - Config.lastName.y) - 9f, labelPaint)
        canvas.drawText("GIVEN NAMES/PRENOMS", Config.firstName.x, (PAGE_HEIGHT - Config.firstName.y) - 9f, labelPaint)
        canvas.drawText("DATE OF BIRTH", Config.dateOfBirth.x, (PAGE_HEIGHT - Config.dateOfBirth.y) - 9.5f, labelPaint)
        canvas.drawText("SEX/SEXE", Config.gender.x, (PAGE_HEIGHT - Config.gender.y) - 9.5f, labelPaint)

        canvas.drawText("NGA", 379f, 220f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deepInk; textSize = 11f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        canvas.drawText("ISSUE DATE", Config.issueDate.x, (PAGE_HEIGHT - Config.issueDate.y) - 9f, labelPaint)

        canvas.drawText("National Identification Number (NIN)", 240f, 255f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deepInk; textSize = 7.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })

        // Cut-out reverse panel below front card
        drawReverseCardPanel(
            canvas = canvas,
            left = 186f,
            top = 336f,
            right = 436f,
            bottom = 528f,
            accentColor = nimcGreen,
            trackingId = getOrCreateTrackingId(data),
            phoneNumber = data.phoneNumber.orEmpty(),
            address = data.address.orEmpty(),
            reference = (data.reference ?: data.providerReference ?: data.engineTransactionId).orEmpty()
        )
        drawCalibrationFooter(canvas, "SmartLink NG • Ref: ${(data.reference ?: data.providerReference).orEmpty()} • +234 808 549 0982 • support@smartlinkng.com.ng")
    }

    private fun drawRegularSlipVectorBackdrop(canvas: Canvas, data: IdentitySlipData) {
        val headerBg = Color.rgb(20, 48, 86)
        val deepInk = Color.rgb(15, 23, 42)
        val mutedInk = Color.rgb(71, 85, 105)

        canvas.drawRect(0f, 0f, PAGE_WIDTH_INT.toFloat(), 74f, Paint().apply { color = headerBg })
        canvas.drawText("National Identity Management System", 28f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 16.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        canvas.drawText("Federal Republic of Nigeria • National Identification Number Slip (NINS)", 28f, 52f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255); textSize = 10.5f
        })

        val box = RectF(18f, 94f, 578f, 234f)
        canvas.drawRect(box, Paint().apply { color = Color.rgb(252, 251, 247) })
        val borderPaint = Paint().apply { color = Color.rgb(148, 163, 184); style = Paint.Style.STROKE; strokeWidth = 1f }
        canvas.drawRect(box, borderPaint)

        // Vertical column dividers matching RegularSlipConfig columns
        canvas.drawLine(204f, 94f, 204f, 234f, borderPaint)
        canvas.drawLine(344f, 94f, 344f, 234f, borderPaint)
        canvas.drawLine(480f, 94f, 480f, 234f, borderPaint)

        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk; textSize = 9.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("Tracking ID:", 24f, PAGE_HEIGHT - RegularSlipConfig.trackingId.y, lblPaint)
        canvas.drawText("NIN:", 24f, PAGE_HEIGHT - RegularSlipConfig.nin.y, lblPaint)
        canvas.drawText("Date of birth:", 24f, PAGE_HEIGHT - RegularSlipConfig.dateOfBirth.y, lblPaint)

        canvas.drawText("Surname:", 212f, PAGE_HEIGHT - RegularSlipConfig.surname.y, lblPaint)
        canvas.drawText("First Name:", 212f, PAGE_HEIGHT - RegularSlipConfig.firstName.y, lblPaint)
        canvas.drawText("Middle Name:", 212f, PAGE_HEIGHT - RegularSlipConfig.middleName.y, lblPaint)
        canvas.drawText("Gender:", 212f, PAGE_HEIGHT - RegularSlipConfig.gender.y, lblPaint)

        canvas.drawText("Address:", 351.64f, (PAGE_HEIGHT - RegularSlipConfig.addressLine1.y) - 16f, lblPaint)

        // Photo placeholder outline matching RegularSlipConfig.photo
        val photoRect = RectF(
            RegularSlipConfig.photo.x,
            PAGE_HEIGHT - (RegularSlipConfig.photo.y + RegularSlipConfig.photo.height),
            RegularSlipConfig.photo.x + RegularSlipConfig.photo.width,
            PAGE_HEIGHT - RegularSlipConfig.photo.y
        )
        canvas.drawRect(photoRect, Paint().apply { color = Color.rgb(238, 242, 246) })
        canvas.drawRect(photoRect, borderPaint)

        // Note box below slip
        canvas.drawText(
            "NOTE: This NINS slip was verified via SmartLink NG with NDPA 2023 owner consent.",
            24f,
            262f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = deepInk; textSize = 9.5f }
        )
        drawCalibrationFooter(canvas, "SmartLink NG • Ref: ${(data.reference ?: data.providerReference).orEmpty()} • +234 808 549 0982 • support@smartlinkng.com.ng")
    }

    private fun drawBvnCardVectorBackdrop(canvas: Canvas, data: IdentitySlipData) {
        val navy = Color.rgb(23, 37, 84)
        val emerald = Color.rgb(0, 132, 61)
        val mutedInk = Color.rgb(71, 85, 105)

        canvas.drawRect(0f, 0f, PAGE_WIDTH_INT.toFloat(), 68f, Paint().apply { color = navy })
        canvas.drawText("BANK VERIFICATION NUMBER", 36f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255); textSize = 10f
        })
        canvas.drawText("BVN PLASTIC CR80 CARD", 36f, 50f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 15.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })

        val cardRect = RectF(186f, 114f, 436f, 308f)
        canvas.drawRoundRect(cardRect, 10f, 10f, Paint().apply { color = Color.WHITE })
        canvas.drawRoundRect(cardRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; style = Paint.Style.STROKE; strokeWidth = 1.6f
        })

        canvas.drawText("Bank Verification Number", 208.35f, 144f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 11.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        canvas.drawText("NGA", 386f, 144f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald; textSize = 12f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })

        val photoRect = RectF(
            BvnCardConfig.photo.x,
            PAGE_HEIGHT - (BvnCardConfig.photo.y + BvnCardConfig.photo.height),
            BvnCardConfig.photo.x + BvnCardConfig.photo.width,
            PAGE_HEIGHT - BvnCardConfig.photo.y
        )
        canvas.drawRect(photoRect, Paint().apply { color = Color.rgb(238, 242, 246) })
        canvas.drawRect(photoRect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; style = Paint.Style.STROKE; strokeWidth = 0.8f
        })

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk; textSize = 5.2f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("SURNAME", BvnCardConfig.surname.x, (PAGE_HEIGHT - BvnCardConfig.surname.y) - 10f, labelPaint)
        canvas.drawText("FIRST NAME / OTHER NAME", BvnCardConfig.firstOtherNames.x, (PAGE_HEIGHT - BvnCardConfig.firstOtherNames.y) - 10f, labelPaint)
        canvas.drawText("DATE OF BIRTH", BvnCardConfig.dateOfBirth.x, (PAGE_HEIGHT - BvnCardConfig.dateOfBirth.y) - 9.5f, labelPaint)
        canvas.drawText("GENDER", BvnCardConfig.gender.x, (PAGE_HEIGHT - BvnCardConfig.gender.y) - 10f, labelPaint)
        canvas.drawText("ISSUE DATE", BvnCardConfig.issueDate.x, (PAGE_HEIGHT - BvnCardConfig.issueDate.y) - 8f, labelPaint)
        canvas.drawText("BVN", BvnCardConfig.bvnNumber.x, (PAGE_HEIGHT - BvnCardConfig.bvnNumber.y) - 15.5f, labelPaint)

        drawReverseCardPanel(
            canvas = canvas,
            left = 186f,
            top = 336f,
            right = 436f,
            bottom = 528f,
            accentColor = navy,
            trackingId = getOrCreateTrackingId(data),
            phoneNumber = data.phoneNumber.orEmpty(),
            address = data.address.orEmpty(),
            reference = (data.reference ?: data.providerReference ?: data.engineTransactionId).orEmpty()
        )
        drawCalibrationFooter(canvas, "SmartLink NG • Ref: ${(data.reference ?: data.providerReference).orEmpty()} • +234 808 549 0982 • support@smartlinkng.com.ng")
    }

    private fun drawBvnSlipVectorBackdrop(canvas: Canvas) {
        val navy = Color.rgb(15, 45, 92)
        val deepInk = Color.rgb(15, 23, 42)
        val mutedInk = Color.rgb(71, 85, 105)

        canvas.drawRect(0f, 0f, PAGE_WIDTH_INT.toFloat(), 82f, Paint().apply { color = navy })
        canvas.drawText("BANK VERIFICATION NUMBER (BVN) SLIP", 36f, 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 17.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        canvas.drawText("The Bank Verification Number has successfully been verified.", 36f, 60f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255); textSize = 11f
        })

        // Header Date label
        canvas.drawText("Date:", 364f, PAGE_HEIGHT - BvnSlipConfig.headerDate.y, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk; textSize = 9.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })

        // Photo frame aligned to BvnSlipConfig.photo
        val photoRect = RectF(
            BvnSlipConfig.photo.x,
            PAGE_HEIGHT - (BvnSlipConfig.photo.y + BvnSlipConfig.photo.height),
            BvnSlipConfig.photo.x + BvnSlipConfig.photo.width,
            PAGE_HEIGHT - BvnSlipConfig.photo.y
        )
        canvas.drawRect(photoRect, Paint().apply { color = Color.rgb(241, 245, 249) })
        canvas.drawRect(photoRect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184); style = Paint.Style.STROKE; strokeWidth = 1f
        })

        // Personal Information table matching BvnSlipConfig.rows
        val tableLeft = 64f
        val tableRight = 532f
        val firstRowY = PAGE_HEIGHT - BvnSlipConfig.rows.first().y
        val headerTop = firstRowY - 34f
        val headerBottom = firstRowY - 12f
        canvas.drawRect(tableLeft, headerTop, tableRight, headerBottom, Paint().apply { color = Color.rgb(241, 245, 249) })
        canvas.drawText("Personal Information", tableLeft + 160f, headerTop + 15f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deepInk; textSize = 11.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })

        val borderPaint = Paint().apply { color = Color.rgb(203, 213, 225); style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val rowLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk; textSize = 9.2f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rowHalf = 10.62f
        BvnSlipConfig.rows.forEach { row ->
            val cy = PAGE_HEIGHT - row.y
            val rTop = cy - 13f
            val rBot = cy + 8.24f
            canvas.drawRect(tableLeft, rTop, tableRight, rBot, borderPaint)
            canvas.drawLine(BvnSlipConfig.VALUE_X - 8f, rTop, BvnSlipConfig.VALUE_X - 8f, rBot, borderPaint)
            canvas.drawText(row.label, tableLeft + 8f, cy, rowLblPaint)
            // Keep rowHalf unused warning away if needed
            rowHalf.let {}
        }
        drawCalibrationFooter(canvas, "SmartLink NG • +234 808 549 0982 • support@smartlinkng.com.ng")
    }

    private fun drawReverseCardPanel(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        accentColor: Int,
        trackingId: String,
        phoneNumber: String,
        address: String,
        reference: String
    ) {
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 1.0f
            pathEffect = DashPathEffect(floatArrayOf(6f, 5f), 0f)
        }
        canvas.drawRoundRect(RectF(left, top, right, bottom), 10f, 10f, dashPaint)
        canvas.drawText(
            "CR80 CARD REVERSE — PRINT & CUT ALONG DASHED LINE",
            left + 12f,
            top + 20f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor; textSize = 6.8f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        )
        canvas.drawText(
            "DISCLAIMER & NDPA 2023 VERIFICATION NOTICE",
            left + 12f,
            top + 38f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42); textSize = 7.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )
        val note = "Generated via SmartLink NG with explicit NDPA 2023 owner consent. " +
            "Tracking: ${trackingId.ifBlank { "-" }} • Phone: ${phoneNumber.ifBlank { "-" }} • " +
            "Address: ${address.ifBlank { "-" }}. Verify authenticity via Ref ${reference.ifBlank { "-" }}."
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105); textSize = 7.2f
        }
        val words = note.split(" ")
        var line = StringBuilder()
        var y = top + 54f
        val maxW = (right - left) - 24f
        words.forEach { w ->
            val candidate = if (line.isEmpty()) w else "$line $w"
            if (bodyPaint.measureText(candidate) <= maxW) {
                line = StringBuilder(candidate)
            } else {
                canvas.drawText(line.toString(), left + 12f, y, bodyPaint)
                y += 11f
                line = StringBuilder(w)
            }
        }
        if (line.isNotEmpty() && y < bottom - 10f) {
            canvas.drawText(line.toString(), left + 12f, y, bodyPaint)
        }
    }

    private fun drawCalibrationFooter(canvas: Canvas, text: String) {
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9.0f
        }
        canvas.drawLine(36f, PAGE_HEIGHT_INT - 42f, PAGE_WIDTH_INT - 36f, PAGE_HEIGHT_INT - 42f, Paint().apply {
            color = Color.rgb(226, 232, 240); strokeWidth = 1f
        })
        canvas.drawText(sanitizeWinAnsiText(text), 36f, PAGE_HEIGHT_INT - 22f, footerPaint)
    }

    // ---------------------------------------------------------------
    // Conversion from VerificationRecord -> IdentitySlipData
    // ---------------------------------------------------------------

    fun fromVerificationRecord(record: VerificationRecord): IdentitySlipData {
        val isBvn = record.serviceType == VerificationType.BVN ||
            record.serviceType == VerificationType.BVN_PHONE
        val isCac = record.serviceType == VerificationType.CAC

        val slipType = when {
            isCac -> "UNIVERSAL"
            isBvn && record.slipFormat.contains("Card", ignoreCase = true) -> "BVN_CARD"
            isBvn -> "BVN_SLIP"
            record.slipFormat.contains("Regular", ignoreCase = true) -> "NIN_REGULAR"
            else -> "NIN_PREMIUM_WHITE"
        }

        val resolvedNames = Formatters.resolveOverlayNames(
            surname = record.surname,
            firstName = record.firstName,
            otherName = record.middleName,
            fullName = record.fullName
        )

        return IdentitySlipData(
            firstName = resolvedNames.firstName,
            lastName = resolvedNames.topSurnameLine,
            surname = resolvedNames.topSurnameLine,
            middleName = resolvedNames.otherName,
            otherName = resolvedNames.otherName,
            fullName = record.fullName,
            gender = record.gender,
            dateOfBirth = record.dateOfBirth,
            photo = record.photoBase64,
            base64Image = record.photoBase64,
            bvn = if (isBvn) record.verifiedId else null,
            nin = if (!isBvn && !isCac) record.verifiedId else null,
            idNumber = record.verifiedId,
            phoneNumber = record.phoneNumber,
            maritalStatus = record.maritalStatus,
            enrolmentInstitution = record.enrolmentInstitution,
            enrolmentBranch = record.enrolmentBranch,
            originState = record.originState.ifBlank { record.stateOfOrigin },
            originLga = record.originLga.ifBlank { record.lga },
            residenceState = record.residenceState.ifBlank { record.stateOfOrigin },
            residenceLga = record.residenceLga.ifBlank { record.lga },
            trackingId = record.trackingId,
            address = record.address,
            lga = record.lga,
            state = record.stateOfOrigin,
            providerReference = record.reference,
            reference = record.reference,
            verificationDateMillis = record.createdAt,
            slipType = slipType,
            serviceTitle = record.serviceTitle,
            providerName = record.providerName,
            verifiedId = record.verifiedId,
            maskedId = record.maskedId
        )
    }
}
