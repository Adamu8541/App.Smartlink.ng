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
    val noFailoverOnInvalid: Boolean = true
)

@Serializable
data class VninVerifyApiRequest(
    val vnin: String,
    val generateSlip: Boolean = true,
    val format: String = "standard"
)

@Serializable
data class BvnVerifyApiRequest(
    val bvn: String,
    val generateSlip: Boolean = true,
    val format: String = "bvn_slip",
    val provider: String = "identro",
    val preferProvider: String = provider,
    val noFailoverOnInvalid: Boolean = true
)

@Serializable
data class CacVerifyApiRequest(
    val rcNumber: String,
    val companyType: String = "LTD"
)

@Serializable
data class TinVerifyApiRequest(
    val tin: String
)

@Serializable
data class BankResolveApiRequest(
    val accountNumber: String,
    val bankCode: String
)

@Serializable
data class DataPurchaseApiRequest(
    val network: String,
    val phone: String,
    val planId: String
)

@Serializable
data class ElectricityVerifyApiRequest(
    val disco: String,
    val meterNumber: String,
    val meterType: String = "PREPAID"
)

@Serializable
data class ElectricityPayApiRequest(
    val disco: String,
    val meterNumber: String,
    val meterType: String = "PREPAID",
    val amount: Double,
    val phone: String = ""
)

@Serializable
data class CableVerifyApiRequest(
    val provider: String,
    val smartcardNumber: String
)

@Serializable
data class CablePayApiRequest(
    val provider: String,
    val smartcardNumber: String,
    val packageCode: String,
    val phone: String = ""
)

@Serializable
data class ManualServiceApiRequest(
    val serviceId: String,
    val serviceName: String,
    val fields: Map<String, String>
)

@Serializable
data class CreateApiKeyRequest(
    val name: String,
    val environment: String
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
