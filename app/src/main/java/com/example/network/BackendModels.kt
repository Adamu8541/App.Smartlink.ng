package com.example.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class CloudSyncState(
    val isLiveSession: Boolean = false,
    val backendHost: String = SecretsConfig.displayBackendHost,
    val supabaseConfigured: Boolean = SecretsConfig.isSupabaseConfigured,
    val isSyncing: Boolean = false,
    val lastSyncedAt: Long? = null,
    val liveServicesCount: Int = 0,
    val providerStatuses: List<ProviderHealthInfo> = emptyList(),
    val lastError: String? = null
)

@Serializable
data class ProviderHealthInfo(
    val name: String,
    val status: String,
    val latencyMs: Int? = null
)

// --- Supabase Auth GoTrue REST DTOs ---

@Serializable
data class SupabaseSignInRequest(
    val email: String,
    val password: String
)

@Serializable
data class SupabaseSignUpRequest(
    val email: String,
    val password: String,
    val data: Map<String, String> = emptyMap()
)

@Serializable
data class SupabaseRecoverRequest(
    val email: String
)

@Serializable
data class SupabaseRefreshRequest(
    @SerialName("refresh_token") val refreshToken: String
)

@Serializable
data class SupabaseUserDto(
    val id: String = "",
    val email: String? = null,
    val phone: String? = null,
    @SerialName("user_metadata") val userMetadata: JsonObject? = null
)

@Serializable
data class SupabaseAuthResponse(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Long = 0,
    @SerialName("token_type") val tokenType: String? = null,
    val user: SupabaseUserDto? = null,
    val msg: String? = null,
    val message: String? = null,
    @SerialName("error_description") val errorDescription: String? = null,
    val error: String? = null
)

// --- Hosted Express + Turso Auth & Wallet DTOs ---

@Serializable
data class ExpressLoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class ExpressRegisterRequest(
    val fullName: String,
    val email: String,
    val phoneNumber: String,
    val phone: String = phoneNumber,
    val password: String,
    val referralCode: String = ""
)

@Serializable
data class EmailOnlyRequest(
    val email: String
)

@Serializable
data class PhoneOnlyRequest(
    val phoneNumber: String,
    val phone: String = phoneNumber
)

@Serializable
data class ForgotPasswordRequest(
    val email: String,
    val clientOrigin: String = "https://smartlinkng.com.ng"
)

@Serializable
data class ResetPasswordOtpRequest(
    val token: String,
    val code: String,
    val rawCode: String,
    val password: String,
    val newPassword: String,
    val email: String
)

@Serializable
data class SecurityOtpRequest(
    val email: String,
    val userId: String,
    val purpose: String = "SECURITY_UPDATE",
    val clientOrigin: String = "https://smartlinkng.com.ng"
)

@Serializable
data class VerifyOtpRequest(
    val email: String,
    val otp: String,
    val code: String = otp,
    val token: String = otp,
    val type: String = "recovery"
)

@Serializable
data class SetTransactionPinOtpRequest(
    val userId: String,
    val email: String,
    val otp: String,
    val code: String = otp,
    val token: String = otp,
    val pin: String,
    val newPin: String = pin,
    val transactionPin: String = pin
)

@Serializable
data class SyncSupabaseUserRequest(
    val id: String,
    val uid: String,
    val email: String,
    val fullName: String = "",
    val phoneNumber: String = "",
    val referralCode: String = "",
    val isVerified: Boolean = true
)

@Serializable
data class SupabaseVerifyOtpRequest(
    val type: String = "recovery",
    val email: String,
    val token: String
)

@Serializable
data class SupabaseUpdateUserRequest(
    val password: String
)

@Serializable
data class NinVerifyApiRequest(
    val nin: String,
    val generateSlip: Boolean = true,
    val format: String = "standard",
    val includeRawData: Boolean = false,
    val provider: String = "identro",
    val preferProvider: String = provider,
    val noFailoverOnInvalid: Boolean = true,
    val userId: String? = null
)

@Serializable
data class BvnVerifyApiRequest(
    val bvn: String,
    val generateSlip: Boolean = true,
    val format: String = "bvn_slip",
    val provider: String = "identro",
    val preferProvider: String = provider,
    val noFailoverOnInvalid: Boolean = true,
    val userId: String? = null
)

@Serializable
data class CacVerifyApiRequest(
    val rcNumber: String,
    val companyType: String = "LTD",
    val userId: String? = null
)

@Serializable
data class DataPurchaseApiRequest(
    val network: String,
    val phone: String,
    val planId: String,
    val userId: String? = null
)

@Serializable
data class ElectricityVerifyApiRequest(
    val disco: String,
    val meterNumber: String,
    val meterType: String = "PREPAID",
    val userId: String? = null
)

@Serializable
data class ElectricityPayApiRequest(
    val disco: String,
    val meterNumber: String,
    val meterType: String = "PREPAID",
    val amount: Double,
    val phone: String = "",
    val userId: String? = null
)

@Serializable
data class CableVerifyApiRequest(
    val provider: String,
    val smartcardNumber: String,
    val userId: String? = null
)

@Serializable
data class CablePayApiRequest(
    val provider: String,
    val smartcardNumber: String,
    val packageCode: String,
    val phone: String = "",
    val userId: String? = null
)

@Serializable
data class VerifyEngineApiRequest(
    val userId: String,
    val service: String,
    val targetId: String,
    val extraFields: JsonObject = JsonObject(emptyMap()),
    val fee: Double,
    val slipType: String,
    val autoEmailToRegistered: Boolean = false,
    val providerId: String? = null,
    val preferredProvider: String? = null
)

@Serializable
data class CacServiceVerifyRequest(
    val userId: String,
    val verificationType: String,
    val registrationNumber: String,
    val businessName: String = "",
    val referenceNote: String = "Mobile App Verification",
    val verificationPurpose: String = "KYC Compliance",
    val consent: Boolean = true
)

@Serializable
data class BillsValidateCustomerRequest(
    val category: String,
    val providerCode: String,
    val customerId: String,
    val meterType: String? = null
)

@Serializable
data class BillsPayApiRequest(
    val userId: String,
    val category: String,
    val providerCode: String,
    val providerName: String,
    val customerId: String,
    val customerName: String = "",
    val amount: Double,
    val charge: Double = 0.0,
    val meterType: String? = null,
    val planId: String? = null,
    val planName: String? = null,
    val phoneNumber: String = "",
    val network: String = providerCode
)

@Serializable
data class ServicesVtuApiRequest(
    val userId: String,
    val type: String = "DATA",
    val provider: String,
    val phoneNumber: String,
    val amount: Double,
    val extra: String = ""
)

@Serializable
data class ServicesBillApiRequest(
    val userId: String,
    val category: String,
    val provider: String,
    val customerId: String,
    val meterType: String? = null,
    val plan: String? = null,
    val amount: Double,
    val phoneNumber: String = ""
)

@Serializable
data class ServicesEducationApiRequest(
    val userId: String,
    val cardType: String,
    val quantity: Int = 1,
    val amount: Double,
    val profileCode: String,
    val phoneNumber: String = ""
)

@Serializable
data class SlipOverlayPdfRequest(
    val userId: String,
    val slipId: String = "",
    val slipType: String,
    val serviceTitle: String = "",
    val providerName: String = "",
    val reference: String = "",
    val trackingId: String = "",
    val fullName: String = "",
    val surname: String = "",
    val firstName: String = "",
    val middleName: String = "",
    val otherName: String = "",
    val otherNames: String = "",
    val givenNames: String = "",
    val nin: String = "",
    val bvn: String = "",
    val gender: String = "",
    val dateOfBirth: String = "",
    val phoneNumber: String = "",
    val stateOfOrigin: String = "",
    val lga: String = "",
    val address: String = "",
    val maritalStatus: String = "",
    val enrolmentInstitution: String = "",
    val enrolmentBranch: String = "",
    val originState: String = "",
    val originLga: String = "",
    val residenceState: String = "",
    val residenceLga: String = "",
    val idNumber: String = "",
    val photo: String = "",
    val photoBase64: String = "",
    val passport: String = "",
    val image: String = "",
    val portrait: String = ""
)

@Serializable
data class GenerateVirtualAccountRequest(
    val userId: String,
    val userEmail: String? = null,
    val email: String? = null,
    val userName: String? = null,
    val fullName: String? = null,
    val phone: String? = null,
    val phoneNumber: String? = null,
    val forceRegenerate: Boolean = false
)

@Serializable
data class ManualServiceApiRequest(
    val userId: String,
    val serviceId: String,
    val serviceName: String,
    val fee: Double = 0.0,
    val userEmail: String? = null,
    val email: String? = null,
    val userName: String? = null,
    val fullName: String? = null,
    val applicantName: String? = null,
    val applicantPhone: String? = null,
    val phone: String? = null,
    val serviceCategory: String? = null,
    val applicationType: String? = null,
    val proposedName1: String? = null,
    val proposedName2: String? = null,
    val natureOfBusiness: String? = null,
    val solutionFormat: String? = null,
    val targetCategory: String? = null,
    val orgName: String? = null,
    val projectType: String? = null,
    val scope: String? = null,
    val contactPhone: String? = null,
    val contactEmail: String? = null,
    val adminEmail: String = "support@smartlinkng.com.ng",
    val notifyEmail: String = "support@smartlinkng.com.ng",
    val to: String = "support@smartlinkng.com.ng",
    val replyTo: String? = null,
    val sendEmail: Boolean = true,
    val notifyAdmin: Boolean = true,
    val emailAdmin: Boolean = true,
    val subject: String? = null,
    val message: String? = null,
    val formData: Map<String, String> = emptyMap(),
    val fields: Map<String, String> = formData
)

@Serializable
data class HistoryCleanupRequest(
    val userId: String,
    val olderThanHours: Int = 24,
    val beforeIso: String,
    val cutoffTimestampMs: Long
)

// Flexible JSON helpers for heterogeneous Express / Supabase / /api/v1 responses

object JsonExtract {
    fun JsonObject.str(vararg keys: String): String? {
        for (k in keys) {
            val v = this[k]
            if (v != null) {
                val prim = runCatching { v.jsonPrimitive.contentOrNull }.getOrNull()
                if (!prim.isNullOrBlank()) return prim
            }
        }
        return null
    }

    fun JsonObject.dbl(vararg keys: String): Double? {
        for (k in keys) {
            val v = this[k] ?: continue
            val direct = runCatching { v.jsonPrimitive.doubleOrNull }.getOrNull()
            if (direct != null) return direct
            val strVal = runCatching { v.jsonPrimitive.contentOrNull }.getOrNull()
            if (!strVal.isNullOrBlank()) {
                val cleaned = strVal.replace("₦", "")
                    .replace("NGN", "", ignoreCase = true)
                    .replace(",", "")
                    .trim()
                cleaned.toDoubleOrNull()?.let { return it }
            }
        }
        return null
    }

    fun JsonObject.deepDbl(vararg keys: String): Double? {
        dbl(*keys)?.let { return it }
        val containers = listOf("data", "wallet", "user", "account", "profile", "result")
        for (c in containers) {
            val child = this[c] as? JsonObject ?: continue
            child.dbl(*keys)?.let { return it }
            for (nestedKey in listOf("wallet", "account", "user", "data")) {
                val grandChild = child[nestedKey] as? JsonObject ?: continue
                grandChild.dbl(*keys)?.let { return it }
            }
        }
        return null
    }

    fun JsonObject.bool(vararg keys: String): Boolean? {
        for (k in keys) {
            val v = this[k]
            if (v != null) {
                val b = runCatching { v.jsonPrimitive.booleanOrNull }.getOrNull()
                if (b != null) return b
            }
        }
        return null
    }

    fun JsonObject.obj(vararg keys: String): JsonObject? {
        for (k in keys) {
            val v = this[k]
            if (v is JsonObject) return v
        }
        return null
    }

    fun extractErrorMessage(element: JsonElement?, fallback: String): String {
        val obj = runCatching { element?.jsonObject }.getOrNull() ?: return fallback
        return obj.str("error", "message", "error_description", "msg") ?: fallback
    }
}

@Serializable
data class AiChatHistoryTurnDto(
    val role: String,
    val text: String
)

@Serializable
data class AiServerChatRequest(
    val userMessage: String,
    val systemInstruction: String,
    val context: String,
    val history: List<AiChatHistoryTurnDto> = emptyList()
)
