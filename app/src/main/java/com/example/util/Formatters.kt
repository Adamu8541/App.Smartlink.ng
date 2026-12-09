package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import com.example.model.VerificationType
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ValidationResult(
    val valid: Boolean,
    val error: String? = null,
    val formattedValue: String = ""
)

object Formatters {
    private val nairaFormat: NumberFormat by lazy {
        NumberFormat.getNumberInstance(Locale("en", "NG")).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 2
        }
    }

    private val nairaDecimalFormat: NumberFormat by lazy {
        NumberFormat.getNumberInstance(Locale("en", "NG")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
    }

    fun formatNaira(amount: Double, showDecimals: Boolean = false): String {
        val formatter = if (showDecimals) nairaDecimalFormat else nairaFormat
        return "₦${formatter.format(amount)}"
    }

    fun formatDateTime(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatShortDate(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun maskId(id: String): String {
        val trimmed = id.trim()
        if (trimmed.length < 6) return trimmed.ifEmpty { "****" }
        val start = trimmed.take(3)
        val end = trimmed.takeLast(4)
        val stars = "*".repeat((trimmed.length - 7).coerceAtLeast(3))
        return "$start$stars$end"
    }

    fun validateNin(nin: String): ValidationResult {
        val clean = nin.replace("\\s+".toRegex(), "").trim()
        if (clean.isEmpty()) return ValidationResult(false, "NIN is required.")
        if (!clean.matches(Regex("^\\d{11}$"))) {
            return ValidationResult(false, "NIN must consist of exactly 11 numeric digits (e.g., 12345678901).")
        }
        return ValidationResult(true, formattedValue = clean)
    }

    fun validateBvn(bvn: String): ValidationResult {
        val clean = bvn.replace("\\s+".toRegex(), "").trim()
        if (clean.isEmpty()) return ValidationResult(false, "BVN is required.")
        if (!clean.matches(Regex("^\\d{11}$"))) {
            return ValidationResult(false, "BVN must consist of exactly 11 numeric digits (e.g., 22233344455).")
        }
        return ValidationResult(true, formattedValue = clean)
    }

    fun validateNigerianPhone(phone: String): ValidationResult {
        val clean = phone.replace("[\\s\\-()]".toRegex(), "").trim()
        if (clean.isEmpty()) return ValidationResult(false, "Phone number is required.")
        val normalized = when {
            clean.startsWith("+234") -> "0" + clean.drop(4)
            clean.startsWith("234") && clean.length == 13 -> "0" + clean.drop(3)
            else -> clean
        }
        if (!normalized.matches(Regex("^0[789][01]\\d{8}$"))) {
            return ValidationResult(false, "Enter a valid 11-digit Nigerian phone number (e.g., 08031234567).")
        }
        return ValidationResult(true, formattedValue = normalized)
    }

    fun validateEmail(email: String): ValidationResult {
        val clean = email.trim().lowercase()
        if (clean.isEmpty()) return ValidationResult(false, "Email address is required.")
        if (!clean.matches(Regex("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$"))) {
            return ValidationResult(false, "Please enter a valid email address.")
        }
        return ValidationResult(true, formattedValue = clean)
    }

    fun validateVerificationInput(type: VerificationType, input: String): ValidationResult {
        val clean = input.trim()
        return when (type) {
            VerificationType.NIN -> validateNin(clean)
            VerificationType.BVN -> validateBvn(clean)
            VerificationType.NIN_PHONE, VerificationType.BVN_PHONE -> validateNigerianPhone(clean)
            VerificationType.NIN_DEMOGRAPHY -> {
                if (clean.length < 3) ValidationResult(false, "Full name is required for demographic lookup.")
                else ValidationResult(true, formattedValue = clean)
            }
            VerificationType.CAC -> {
                if (clean.length < 3) ValidationResult(false, "Enter a valid RC/BN number or Business Name.")
                else ValidationResult(true, formattedValue = clean.uppercase())
            }
            VerificationType.TIN -> {
                val stripped = clean.replace("[\\s\\-]".toRegex(), "")
                if (!stripped.matches(Regex("^[a-zA-Z0-9]{8,14}$"))) {
                    ValidationResult(false, "TIN must be 8 to 14 alphanumeric characters (e.g., 12345678-0001).")
                } else {
                    ValidationResult(true, formattedValue = clean.uppercase())
                }
            }
            VerificationType.BANK_ACCOUNT -> {
                if (!clean.matches(Regex("^\\d{10}$"))) {
                    ValidationResult(false, "Bank account number must be exactly 10 digits.")
                } else {
                    ValidationResult(true, formattedValue = clean)
                }
            }
            VerificationType.DRIVER_LICENSE -> {
                val stripped = clean.replace("[\\s\\-]".toRegex(), "")
                if (stripped.length !in 8..15) ValidationResult(false, "Driver license must be 8–15 characters.")
                else ValidationResult(true, formattedValue = stripped.uppercase())
            }
            VerificationType.PASSPORT -> {
                if (!clean.matches(Regex("^[A-Za-z0-9]{7,10}$"))) {
                    ValidationResult(false, "Passport number must be 7–10 alphanumeric characters.")
                } else {
                    ValidationResult(true, formattedValue = clean.uppercase())
                }
            }
            VerificationType.VOTER_CARD -> {
                val stripped = clean.replace("[\\s\\-]".toRegex(), "")
                if (stripped.length !in 10..20) ValidationResult(false, "VIN must be 10–20 characters.")
                else ValidationResult(true, formattedValue = stripped.uppercase())
            }
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 420): Bitmap? {
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
            val navyColor = Color.rgb(15, 45, 92)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) navyColor else Color.WHITE)
                }
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }
}
