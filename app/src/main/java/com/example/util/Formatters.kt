package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import com.example.model.BillCategoryType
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

    fun filterDigits(input: String, maxLength: Int): String {
        return input.filter { it.isDigit() }.take(maxLength)
    }

    fun filterNigerianPhoneInput(input: String): String {
        val digits = input.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return digits.dropWhile { it != '0' }.take(11)
    }

    fun formatExpiryInput(input: String, previousValue: String = ""): String {
        var digits = input.filter { it.isDigit() }.take(4)
        if (input.length < previousValue.length && previousValue.endsWith("/") && digits.length == 2 && !input.contains("/")) {
            digits = digits.dropLast(1)
        }
        return if (digits.length > 2) "${digits.take(2)}/${digits.drop(2)}" else digits
    }

    fun validateNin(nin: String): ValidationResult {
        val clean = nin.trim()
        if (clean.isEmpty()) return ValidationResult(false, "NIN is required.")
        if (!clean.matches(Regex("^\\d{11}$"))) {
            return ValidationResult(false, "NIN must be exactly 11 numeric digits (digits only).")
        }
        return ValidationResult(true, formattedValue = clean)
    }

    fun validateBvn(bvn: String): ValidationResult {
        val clean = bvn.trim()
        if (clean.isEmpty()) return ValidationResult(false, "BVN is required.")
        if (!clean.matches(Regex("^\\d{11}$"))) {
            return ValidationResult(false, "BVN must be exactly 11 numeric digits (digits only).")
        }
        return ValidationResult(true, formattedValue = clean)
    }

    fun validateNigerianPhone(phone: String): ValidationResult {
        val clean = phone.trim()
        if (clean.isEmpty()) return ValidationResult(false, "Phone number is required.")
        if (!clean.matches(Regex("^\\d+$"))) {
            return ValidationResult(false, "Phone number must contain numbers only.")
        }
        if (!clean.startsWith("0")) {
            return ValidationResult(false, "Phone number must start with 0.")
        }
        if (clean.length != 11) {
            return ValidationResult(false, "Phone number must be exactly 11 digits starting with 0 (e.g., 08031234567).")
        }
        return ValidationResult(true, formattedValue = clean)
    }

    fun validateOtp(otp: String): ValidationResult {
        val clean = otp.trim()
        if (clean.isEmpty()) return ValidationResult(false, "OTP code is required.")
        if (!clean.matches(Regex("^\\d{6}$"))) {
            return ValidationResult(false, "OTP code must be exactly 6 numeric digits.")
        }
        return ValidationResult(true, formattedValue = clean)
    }

    fun validatePin(pin: String): ValidationResult {
        val clean = pin.trim()
        if (clean.isEmpty()) return ValidationResult(false, "Transaction PIN is required.")
        if (!clean.matches(Regex("^\\d{4}$"))) {
            return ValidationResult(false, "Transaction PIN must be exactly 4 numeric digits.")
        }
        return ValidationResult(true, formattedValue = clean)
    }

    fun validateEmail(email: String): ValidationResult {
        val clean = email.trim().lowercase()
        if (clean.isEmpty()) return ValidationResult(false, "Email address is required.")
        if (!clean.matches(Regex("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$"))) {
            return ValidationResult(false, "Please enter a valid email address.")
        }
        return ValidationResult(true, formattedValue = clean)
    }

    fun validateCardDetails(cardNumber: String, expiry: String, cvv: String): ValidationResult {
        val rawCard = cardNumber.trim()
        if (!rawCard.matches(Regex("^\\d{16}$"))) {
            return ValidationResult(false, "Card number must be exactly 16 numeric digits.")
        }
        val expDigits = expiry.filter { it.isDigit() }
        val month = expDigits.take(2).toIntOrNull() ?: 0
        if (expDigits.length != 4 || month !in 1..12) {
            return ValidationResult(false, "Card expiry must be 4 numeric digits (MM/YY).")
        }
        val rawCvv = cvv.trim()
        if (!rawCvv.matches(Regex("^\\d{3}$"))) {
            return ValidationResult(false, "CVV must be exactly 3 numeric digits.")
        }
        return ValidationResult(true, formattedValue = rawCard)
    }

    fun validateBillCustomerId(category: BillCategoryType, customerId: String): ValidationResult {
        val clean = customerId.trim()
        return when (category) {
            BillCategoryType.DATA -> validateNigerianPhone(clean)
            BillCategoryType.ELECTRICITY -> {
                if (!clean.matches(Regex("^\\d{10,13}$"))) {
                    ValidationResult(false, "Meter number must be 10 to 13 numeric digits (digits only).")
                } else {
                    ValidationResult(true, formattedValue = clean)
                }
            }
            BillCategoryType.CABLE_TV -> {
                if (!clean.matches(Regex("^\\d{10,11}$"))) {
                    ValidationResult(false, "Smartcard / IUC number must be 10 to 11 numeric digits (digits only).")
                } else {
                    ValidationResult(true, formattedValue = clean)
                }
            }
            BillCategoryType.EDUCATION -> {
                if (!clean.matches(Regex("^\\d+$"))) {
                    ValidationResult(false, "Phone / Profile code must contain numeric digits only.")
                } else if (clean.length == 11) {
                    validateNigerianPhone(clean)
                } else if (clean.length == 10) {
                    ValidationResult(true, formattedValue = clean)
                } else {
                    ValidationResult(false, "Enter a 10-digit profile code or 11-digit phone starting with 0.")
                }
            }
        }
    }

    const val MIN_ELECTRICITY_AMOUNT = 1000.0

    fun validateElectricityAmount(amount: Double): ValidationResult {
        if (amount < MIN_ELECTRICITY_AMOUNT) {
            return ValidationResult(false, "Minimum electricity purchase amount is ₦1,000.")
        }
        return ValidationResult(true, formattedValue = amount.toLong().toString())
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

    data class OverlayNameParts(
        val surname: String,
        val firstName: String,
        val otherName: String
    ) {
        val topSurnameLine: String
            get() = surname

        val givenNamesLine: String
            get() = when {
                firstName.isNotBlank() && otherName.isNotBlank() -> "$firstName $otherName"
                firstName.isNotBlank() -> firstName
                otherName.isNotBlank() -> otherName
                else -> ""
            }

        val canonicalFullName: String
            get() = listOf(topSurnameLine, givenNamesLine)
                .filter { it.isNotBlank() }
                .joinToString(" ")
    }

    fun resolveOverlayNames(
        surname: String? = null,
        firstName: String? = null,
        otherName: String? = null,
        fullName: String? = null
    ): OverlayNameParts {
        val ignoredPlaceholders = setOf("null", "none", "n/a", "na", "nil", "-", "--", "undefined")

        fun tokenize(raw: String?): List<String> = raw
            .orEmpty()
            .replace(",", " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { token ->
                token.isNotBlank() && token.lowercase(Locale.ROOT) !in ignoredPlaceholders
            }

        fun dedupePreserveOrder(tokens: List<String>, excludeLower: Set<String> = emptySet()): List<String> {
            val seen = HashSet<String>(excludeLower)
            val out = ArrayList<String>(tokens.size)
            for (t in tokens) {
                val key = t.lowercase(Locale.ROOT)
                if (seen.add(key)) {
                    out.add(t)
                }
            }
            return out
        }

        val sTokens = dedupePreserveOrder(tokenize(surname))
        val fTokens = tokenize(firstName)
        val oTokens = tokenize(otherName)

        // If surname field holds multiple words while first & other are empty, treat as full name
        if (sTokens.size > 1 && fTokens.isEmpty() && oTokens.isEmpty()) {
            val resolvedSurname = sTokens.first()
            val rest = dedupePreserveOrder(sTokens.drop(1), setOf(resolvedSurname.lowercase(Locale.ROOT)))
            return OverlayNameParts(
                surname = resolvedSurname,
                firstName = rest.firstOrNull().orEmpty(),
                otherName = rest.drop(1).joinToString(" ")
            )
        }

        if (sTokens.isNotEmpty() || fTokens.isNotEmpty() || oTokens.isNotEmpty()) {
            val fallbackTokens = dedupePreserveOrder(tokenize(fullName))
            val resolvedSurname = if (sTokens.isNotEmpty()) {
                sTokens.joinToString(" ")
            } else {
                val givenSet = (fTokens + oTokens).map { it.lowercase(Locale.ROOT) }.toSet()
                fallbackTokens.firstOrNull { it.lowercase(Locale.ROOT) !in givenSet }
                    ?: fallbackTokens.firstOrNull().orEmpty()
            }

            val surnameExclude = tokenize(resolvedSurname).map { it.lowercase(Locale.ROOT) }.toSet()
            val givenRaw = if (fTokens.isNotEmpty() || oTokens.isNotEmpty()) {
                dedupePreserveOrder(fTokens + oTokens, surnameExclude)
            } else {
                dedupePreserveOrder(fallbackTokens, surnameExclude)
            }

            return OverlayNameParts(
                surname = resolvedSurname,
                firstName = givenRaw.firstOrNull().orEmpty(),
                otherName = givenRaw.drop(1).joinToString(" ")
            )
        }

        val allTokens = dedupePreserveOrder(tokenize(fullName))
        return when (allTokens.size) {
            0 -> OverlayNameParts("", "", "")
            1 -> OverlayNameParts(allTokens[0], "", "")
            2 -> OverlayNameParts(allTokens[0], allTokens[1], "")
            else -> OverlayNameParts(
                surname = allTokens[0],
                firstName = allTokens[1],
                otherName = allTokens.drop(2).joinToString(" ")
            )
        }
    }
}
