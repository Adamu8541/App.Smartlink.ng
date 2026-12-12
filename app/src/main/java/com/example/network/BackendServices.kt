package com.example.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.ConnectionPool
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

interface SupabaseAuthApi {
    @POST("auth/v1/token?grant_type=password")
    suspend fun signInWithPassword(
        @Header("apikey") apiKey: String,
        @Body body: SupabaseSignInRequest
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/signup")
    suspend fun signUp(
        @Header("apikey") apiKey: String,
        @Body body: SupabaseSignUpRequest
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/token?grant_type=refresh_token")
    suspend fun refreshToken(
        @Header("apikey") apiKey: String,
        @Body body: SupabaseRefreshRequest
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/recover")
    suspend fun recoverPassword(
        @Header("apikey") apiKey: String,
        @Body body: SupabaseRecoverRequest
    ): Response<JsonObject>

    @POST("auth/v1/verify")
    suspend fun verifyOtp(
        @Header("apikey") apiKey: String,
        @Body body: SupabaseVerifyOtpRequest
    ): Response<SupabaseAuthResponse>

    @PUT("auth/v1/user")
    suspend fun updateUser(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Body body: SupabaseUpdateUserRequest
    ): Response<JsonObject>

    @GET("auth/v1/user")
    suspend fun getUser(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String
    ): Response<SupabaseUserDto>

    @GET("rest/v1/wallets")
    suspend fun getSupabaseWallets(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "*"
    ): Response<JsonArray>

    @GET("rest/v1/profiles")
    suspend fun getSupabaseProfiles(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("id") idFilter: String,
        @Query("select") select: String = "*"
    ): Response<JsonArray>

    @GET("rest/v1/transactions")
    suspend fun getSupabaseTransactions(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc"
    ): Response<JsonArray>

    @GET("rest/v1/wallet_transactions")
    suspend fun getSupabaseWalletTransactions(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc"
    ): Response<JsonArray>

    @GET("rest/v1/wallet_ledger")
    suspend fun getSupabaseWalletLedger(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc"
    ): Response<JsonArray>

    @GET("rest/v1/verifications")
    suspend fun getSupabaseVerifications(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc"
    ): Response<JsonArray>

    @GET("rest/v1/verification_records")
    suspend fun getSupabaseVerificationRecords(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc"
    ): Response<JsonArray>

    @GET("rest/v1/cac_applications")
    suspend fun getSupabaseCacApplications(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc"
    ): Response<JsonArray>

    @GET("rest/v1/manual_services")
    suspend fun getSupabaseManualServices(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc"
    ): Response<JsonArray>

    @GET("rest/v1/activity_logs")
    suspend fun getSupabaseActivityLogs(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc"
    ): Response<JsonArray>

    // 24-hour retention auto-purge endpoints on Supabase PostgREST
    @DELETE("rest/v1/transactions")
    suspend fun deleteSupabaseTransactionsOlderThan(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("created_at") createdAtFilter: String
    ): Response<ResponseBody>

    @DELETE("rest/v1/wallet_transactions")
    suspend fun deleteSupabaseWalletTransactionsOlderThan(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("created_at") createdAtFilter: String
    ): Response<ResponseBody>

    @DELETE("rest/v1/wallet_ledger")
    suspend fun deleteSupabaseWalletLedgerOlderThan(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("created_at") createdAtFilter: String
    ): Response<ResponseBody>

    @DELETE("rest/v1/verifications")
    suspend fun deleteSupabaseVerificationsOlderThan(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("created_at") createdAtFilter: String
    ): Response<ResponseBody>

    @DELETE("rest/v1/verification_records")
    suspend fun deleteSupabaseVerificationRecordsOlderThan(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("created_at") createdAtFilter: String
    ): Response<ResponseBody>

    @DELETE("rest/v1/cac_applications")
    suspend fun deleteSupabaseCacApplicationsOlderThan(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("created_at") createdAtFilter: String
    ): Response<ResponseBody>

    @DELETE("rest/v1/manual_services")
    suspend fun deleteSupabaseManualServicesOlderThan(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("created_at") createdAtFilter: String
    ): Response<ResponseBody>

    @DELETE("rest/v1/activity_logs")
    suspend fun deleteSupabaseActivityLogsOlderThan(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("created_at") createdAtFilter: String
    ): Response<ResponseBody>
}

interface SmartLinkBackendApi {

    // Public catalog & gateway health endpoints
    @GET("api/public/settings")
    suspend fun getPublicSettings(): Response<JsonObject>

    @GET("api/provider-engine/status")
    suspend fun getProviderEngineStatus(
        @Header("Authorization") bearer: String? = null,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @GET("api/v1/services")
    suspend fun getServicesCatalog(): Response<JsonObject>

    @GET("api/v1/providers/status")
    suspend fun getProvidersStatus(): Response<JsonObject>

    @GET("api/bills/providers")
    suspend fun getLiveBillProviders(
        @Query("category") category: String,
        @Header("Authorization") bearer: String? = null,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @GET("api/bills/plans")
    suspend fun getLiveBillPlans(
        @Query("provider") provider: String,
        @Query("category") category: String,
        @Header("Authorization") bearer: String? = null,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @GET("api/v1/vtu/data/plans")
    suspend fun getDataPlans(
        @Query("network") network: String = "ALL",
        @Header("Authorization") bearer: String? = null,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @GET("api/v1/bills/cable/plans")
    suspend fun getCablePlans(
        @Query("provider") provider: String = "ALL",
        @Header("Authorization") bearer: String? = null,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    // Express / Turso auth & OTP password recovery endpoints
    @POST("api/auth/login")
    suspend fun loginExpress(@Body body: ExpressLoginRequest): Response<JsonObject>

    @POST("api/auth/register")
    suspend fun registerExpress(@Body body: ExpressRegisterRequest): Response<JsonObject>

    @POST("api/auth/check-email-exists")
    suspend fun checkEmailExists(@Body body: EmailOnlyRequest): Response<JsonObject>

    @POST("api/auth/check-phone-exists")
    suspend fun checkPhoneExists(@Body body: PhoneOnlyRequest): Response<JsonObject>

    @POST("api/auth/forgot-password")
    suspend fun forgotPassword(@Body body: ForgotPasswordRequest): Response<JsonObject>

    @POST("api/auth/reset-password")
    suspend fun resetPasswordWithOtp(@Body body: ResetPasswordOtpRequest): Response<JsonObject>

    @POST("api/auth/security-otp")
    suspend fun requestSecurityOtp(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Body body: SecurityOtpRequest
    ): Response<JsonObject>

    @POST("api/auth/verify-otp")
    suspend fun verifyOtp(@Body body: VerifyOtpRequest): Response<JsonObject>

    @POST("api/auth/transaction-pin")
    suspend fun setTransactionPinWithOtp(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Body body: SetTransactionPinOtpRequest
    ): Response<JsonObject>

    @POST("api/auth/set-pin")
    suspend fun setPinAltWithOtp(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Body body: SetTransactionPinOtpRequest
    ): Response<JsonObject>

    @POST("api/auth/sync-supabase-user")
    suspend fun syncSupabaseUser(
        @Header("Authorization") bearer: String?,
        @Body body: SyncSupabaseUserRequest
    ): Response<JsonObject>

    @POST("api/auth/verify-account-now")
    suspend fun verifyAccountNow(@Body body: EmailOnlyRequest): Response<JsonObject>

    @GET("api/auth/profile")
    suspend fun getAuthProfileByUid(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String?,
        @Query("uid") uid: String
    ): Response<JsonObject>

    @GET("api/auth/me")
    suspend fun getAuthProfile(@Header("Authorization") bearer: String): Response<JsonObject>

    // Wallet, History & Events (Turso Express routes)
    @GET("api/wallet/balance/{userId}")
    suspend fun getWalletBalanceByUid(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Path("userId") userId: String
    ): Response<JsonObject>

    @GET("api/wallet/virtual-account/{userId}")
    suspend fun getVirtualAccountByUid(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Path("userId") userId: String,
        @Query("email") email: String? = null,
        @Query("fullName") fullName: String? = null,
        @Query("phone") phone: String? = null
    ): Response<JsonObject>

    @GET("api/virtual-account/{userId}")
    suspend fun getVirtualAccountAltByUid(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Path("userId") userId: String,
        @Query("email") email: String? = null,
        @Query("fullName") fullName: String? = null,
        @Query("phone") phone: String? = null
    ): Response<JsonObject>

    @POST("api/wallet/virtual-account/generate")
    suspend fun generateWalletVirtualAccount(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Body body: GenerateVirtualAccountRequest
    ): Response<JsonObject>

    @POST("api/virtual-account/create")
    suspend fun createVirtualAccountAlt(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Body body: GenerateVirtualAccountRequest
    ): Response<JsonObject>

    @POST("api/v1/wallet/virtual-account")
    suspend fun getOrCreateVirtualAccount(
        @Header("Authorization") bearer: String
    ): Response<JsonObject>

    @GET("api/user-history/{userId}")
    suspend fun getUserHistory(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Path("userId") userId: String
    ): Response<JsonObject>

    @DELETE("api/user-history/{userId}")
    suspend fun deleteExpiredUserHistory(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Path("userId") userId: String,
        @Query("olderThanHours") olderThanHours: Int = 24,
        @Query("before") beforeIso: String
    ): Response<ResponseBody>

    @POST("api/user-history/{userId}/cleanup")
    suspend fun cleanupUserHistory(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Path("userId") userId: String,
        @Body body: HistoryCleanupRequest
    ): Response<ResponseBody>

    @DELETE("api/history/cleanup")
    suspend fun deleteExpiredHistoryGlobal(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Query("userId") userId: String,
        @Query("olderThanHours") olderThanHours: Int = 24,
        @Query("before") beforeIso: String
    ): Response<ResponseBody>

    @POST("api/history/cleanup")
    suspend fun postExpiredHistoryCleanup(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Body body: HistoryCleanupRequest
    ): Response<ResponseBody>

    @DELETE("api/wallet/history/{userId}")
    suspend fun deleteExpiredWalletHistory(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Path("userId") userId: String,
        @Query("olderThanHours") olderThanHours: Int = 24,
        @Query("before") beforeIso: String
    ): Response<ResponseBody>

    @DELETE("api/verify/history/{userId}")
    suspend fun deleteExpiredVerifyHistory(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Path("userId") userId: String,
        @Query("olderThanHours") olderThanHours: Int = 24,
        @Query("before") beforeIso: String
    ): Response<ResponseBody>

    @GET("api/wallet/history/{userId}")
    suspend fun getWalletHistoryByUid(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Path("userId") userId: String
    ): Response<JsonElement>

    @GET("api/transaction/history")
    suspend fun getTransactionHistoryByUserId(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Query("userId") userId: String
    ): Response<JsonElement>

    @GET("api/wallet/funding-history")
    suspend fun getFundingHistoryByUserId(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Query("userId") userId: String
    ): Response<JsonElement>

    @GET("api/bills/history")
    suspend fun getBillsHistoryByUserId(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Query("userId") userId: String
    ): Response<JsonElement>

    @GET("api/verify/history/{userId}")
    suspend fun getVerifyHistoryByUid(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Path("userId") userId: String
    ): Response<JsonElement>

    @GET("api/verification/slips")
    suspend fun getVerificationSlipsByUserId(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Query("userId") userId: String
    ): Response<JsonElement>

    @GET("api/activity-logs")
    suspend fun getActivityLogsByUserId(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Query("userId") userId: String,
        @Query("pageSize") pageSize: Int = 50
    ): Response<JsonElement>

    @GET("api/notifications")
    suspend fun getNotificationsByUserId(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Query("userId") userId: String,
        @Query("pageSize") pageSize: Int = 50
    ): Response<JsonElement>

    @GET("api/v1/transactions/{reference}")
    suspend fun getTransactionByReference(
        @Header("Authorization") bearer: String,
        @Path("reference") reference: String
    ): Response<JsonObject>

    // Identity & KYB Verification endpoints (Live SmartLink Render engine + User Session)
    @POST("api/verify/engine")
    suspend fun verifyIdentityEngine(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Body body: VerifyEngineApiRequest
    ): Response<JsonObject>

    @POST("api/services/cac-verify")
    suspend fun verifyCacService(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Body body: CacServiceVerifyRequest
    ): Response<JsonObject>

    @POST("api/nin/verify")
    suspend fun verifyNinUserSession(
        @Header("Authorization") bearer: String?,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: NinVerifyApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/verify/nin")
    suspend fun verifyNinAltUserSession(
        @Header("Authorization") bearer: String?,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: NinVerifyApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/bvn/verify")
    suspend fun verifyBvnUserSession(
        @Header("Authorization") bearer: String?,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: BvnVerifyApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/verify/bvn")
    suspend fun verifyBvnAltUserSession(
        @Header("Authorization") bearer: String?,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: BvnVerifyApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/cac/verify")
    suspend fun verifyCacUserSession(
        @Header("Authorization") bearer: String?,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: CacVerifyApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/verify/cac")
    suspend fun verifyCacAltUserSession(
        @Header("Authorization") bearer: String?,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: CacVerifyApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @Streaming
    @POST("api/slips/generate-overlay-pdf")
    suspend fun generateOverlaySlipPdf(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Body body: SlipOverlayPdfRequest
    ): Response<ResponseBody>

    @Streaming
    @GET("api/slips/{slipId}/pdf")
    suspend fun downloadSlipPdfUserSession(
        @Header("Authorization") bearer: String,
        @Path("slipId") slipId: String,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<ResponseBody>

    // VTU & Utility Bills (SmartLink Render user endpoints + /api/v1/*)
    @POST("api/bills/validate-customer")
    suspend fun validateBillCustomer(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String?,
        @Body body: BillsValidateCustomerRequest
    ): Response<JsonObject>

    @POST("api/bills/pay")
    suspend fun payBillEngine(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Body body: BillsPayApiRequest
    ): Response<JsonObject>

    @POST("api/services/vtu")
    suspend fun purchaseServicesVtu(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Body body: ServicesVtuApiRequest
    ): Response<JsonObject>

    @POST("api/services/bill")
    suspend fun purchaseServicesBill(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Body body: ServicesBillApiRequest
    ): Response<JsonObject>

    @POST("api/services/education")
    suspend fun purchaseServicesEducation(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Body body: ServicesEducationApiRequest
    ): Response<JsonObject>

    @POST("api/vtu/data")
    suspend fun purchaseDataUserSession(
        @Header("Authorization") bearer: String?,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: DataPurchaseApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/bills/electricity/verify")
    suspend fun verifyElectricityMeterUserSession(
        @Header("Authorization") bearer: String?,
        @Body body: ElectricityVerifyApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/bills/electricity/pay")
    suspend fun payElectricityUserSession(
        @Header("Authorization") bearer: String?,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: ElectricityPayApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/bills/cable/verify")
    suspend fun verifyCableSmartcardUserSession(
        @Header("Authorization") bearer: String?,
        @Body body: CableVerifyApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/bills/cable/pay")
    suspend fun payCableUserSession(
        @Header("Authorization") bearer: String?,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: CablePayApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    // Manual Services
    @POST("api/manual-services/submit")
    suspend fun submitManualServicePrimary(
        @Header("Authorization") bearer: String?,
        @Body body: ManualServiceApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/manual-services")
    suspend fun submitManualService(
        @Header("Authorization") bearer: String?,
        @Body body: ManualServiceApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/services/manual/submit")
    suspend fun submitManualServicesAlt(
        @Header("Authorization") bearer: String?,
        @Body body: ManualServiceApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/services/manual")
    suspend fun submitManualServicesBase(
        @Header("Authorization") bearer: String?,
        @Body body: ManualServiceApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/v1/manual-services/submit")
    suspend fun submitManualV1(
        @Header("Authorization") bearer: String?,
        @Body body: ManualServiceApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/ict/request")
    suspend fun submitIctBuildRequest(
        @Header("Authorization") bearer: String?,
        @Body body: ManualServiceApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    // Server-side Multi-Provider AI Router (Google AI Studio + OpenAI + fallback providers)
    @POST("api/ai/chat")
    suspend fun chatWithAiRouter(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Body body: AiServerChatRequest
    ): Response<JsonObject>
}

object NetworkModule {

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
    }

    private val cookieStore = ConcurrentHashMap<String, List<Cookie>>()

    private val sessionCookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (cookies.isEmpty()) return
            val existing = cookieStore[url.host].orEmpty().toMutableList()
            cookies.forEach { incoming ->
                existing.removeAll { it.name == incoming.name }
                existing.add(incoming)
            }
            cookieStore[url.host] = existing
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            return cookieStore[url.host].orEmpty().filter { it.expiresAt >= now }
        }
    }

    fun clearSessionCookies() {
        cookieStore.clear()
    }

    private val networkQualityInterceptor = Interceptor { chain ->
        val request = chain.request()
        val path = request.url.encodedPath
        val excludeLatency = path.contains("ai/chat", ignoreCase = true) ||
            path.contains("pdf", ignoreCase = true)
        val startNs = System.nanoTime()
        try {
            val response = chain.proceed(request)
            val durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            NetworkQualityTracker.report(
                durationMs = durationMs,
                isTimeout = false,
                isConnectivityFailure = false,
                excludeLatencyCheck = excludeLatency
            )
            response
        } catch (timeout: SocketTimeoutException) {
            val durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            NetworkQualityTracker.report(
                durationMs = durationMs,
                isTimeout = true,
                isConnectivityFailure = false,
                excludeLatencyCheck = excludeLatency
            )
            throw timeout
        } catch (io: IOException) {
            val durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            val isConnectivity = io is UnknownHostException ||
                io is ConnectException ||
                io is NoRouteToHostException
            NetworkQualityTracker.report(
                durationMs = durationMs,
                isTimeout = false,
                isConnectivityFailure = isConnectivity,
                excludeLatencyCheck = excludeLatency
            )
            throw io
        }
    }

    val httpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            // BASIC level logs method, URL, status code only — never headers or payloads containing tokens/PINs
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .cookieJar(sessionCookieJar)
            .connectionPool(ConnectionPool(10, 5, TimeUnit.MINUTES))
            .retryOnConnectionFailure(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(networkQualityInterceptor)
            .addInterceptor(logging)
            .build()
    }

    private val okHttpClient: OkHttpClient
        get() = httpClient

    private val apiCacheLock = Any()
    private val backendApiCache = mutableMapOf<String, SmartLinkBackendApi>()

    fun backendApiFor(baseUrl: String): SmartLinkBackendApi {
        val normalized = SecretsConfig.normalizeBaseUrl(baseUrl) ?: SecretsConfig.apiBaseUrl
        synchronized(apiCacheLock) {
            return backendApiCache.getOrPut(normalized) {
                Retrofit.Builder()
                    .baseUrl(normalized)
                    .client(okHttpClient)
                    .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                    .build()
                    .create(SmartLinkBackendApi::class.java)
            }
        }
    }

    val backendApi: SmartLinkBackendApi
        get() = backendApiFor(SecretsConfig.apiBaseUrl)

    val providerBackendApi: SmartLinkBackendApi
        get() = backendApiFor(SecretsConfig.providerApiBaseUrl)

    fun supabaseAuthApiOrNull(): SupabaseAuthApi? {
        val baseUrl = SecretsConfig.supabaseUrl ?: return null
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(SupabaseAuthApi::class.java)
    }
}
