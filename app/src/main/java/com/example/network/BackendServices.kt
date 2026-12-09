package com.example.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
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
}

interface SmartLinkBackendApi {

    // Public catalog & gateway health endpoints
    @GET("api/v1/services")
    suspend fun getServicesCatalog(): Response<JsonObject>

    @GET("api/v1/providers/status")
    suspend fun getProvidersStatus(): Response<JsonObject>

    @GET("api/v1/vtu/data/plans")
    suspend fun getDataPlans(@Query("network") network: String = "ALL"): Response<JsonObject>

    @GET("api/v1/bills/cable/plans")
    suspend fun getCablePlans(@Query("provider") provider: String = "ALL"): Response<JsonObject>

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

    @GET("api/v1/wallet/balance")
    suspend fun getWalletBalance(@Header("Authorization") bearer: String): Response<JsonObject>

    @GET("api/wallet/virtual-account/{userId}")
    suspend fun getVirtualAccountByUid(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Path("userId") userId: String
    ): Response<JsonObject>

    @POST("api/v1/wallet/virtual-account")
    suspend fun getOrCreateVirtualAccount(@Header("Authorization") bearer: String): Response<JsonObject>

    @GET("api/user-history/{userId}")
    suspend fun getUserHistory(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Path("userId") userId: String
    ): Response<JsonObject>

    @GET("api/wallet/history/{userId}")
    suspend fun getWalletHistoryByUid(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Path("userId") userId: String
    ): Response<JsonObject>

    @GET("api/transaction/history")
    suspend fun getTransactionHistoryByUserId(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Query("userId") userId: String
    ): Response<JsonObject>

    @GET("api/wallet/funding-history")
    suspend fun getFundingHistoryByUserId(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Query("userId") userId: String
    ): Response<JsonObject>

    @GET("api/bills/history")
    suspend fun getBillsHistoryByUserId(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Query("userId") userId: String
    ): Response<JsonObject>

    @GET("api/verify/history/{userId}")
    suspend fun getVerifyHistoryByUid(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Path("userId") userId: String
    ): Response<JsonObject>

    @GET("api/verification/slips")
    suspend fun getVerificationSlipsByUserId(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Query("userId") userId: String
    ): Response<JsonObject>

    @GET("api/activity-logs")
    suspend fun getActivityLogsByUserId(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Query("userId") userId: String,
        @Query("pageSize") pageSize: Int = 50
    ): Response<JsonObject>

    @GET("api/notifications")
    suspend fun getNotificationsByUserId(
        @Header("Authorization") bearer: String?,
        @Header("x-user-id") userIdHeader: String,
        @Query("userId") userId: String,
        @Query("pageSize") pageSize: Int = 50
    ): Response<JsonObject>

    @GET("api/v1/transactions/{reference}")
    suspend fun getTransactionByReference(
        @Header("Authorization") bearer: String,
        @Path("reference") reference: String
    ): Response<JsonObject>

    // Identity & KYB Verification endpoints
    @POST("api/v1/nin/verify")
    suspend fun verifyNin(
        @Header("Authorization") bearer: String,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: NinVerifyApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/v1/vnin/verify")
    suspend fun verifyVnin(
        @Header("Authorization") bearer: String,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: VninVerifyApiRequest
    ): Response<JsonObject>

    @POST("api/v1/bvn/verify")
    suspend fun verifyBvn(
        @Header("Authorization") bearer: String,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: BvnVerifyApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/v1/cac/verify")
    suspend fun verifyCac(
        @Header("Authorization") bearer: String,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: CacVerifyApiRequest,
        @Header("x-user-id") userIdHeader: String? = null
    ): Response<JsonObject>

    @POST("api/v1/tin/verify")
    suspend fun verifyTin(
        @Header("Authorization") bearer: String,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: TinVerifyApiRequest
    ): Response<JsonObject>

    @POST("api/v1/bank/resolve")
    suspend fun resolveBank(
        @Header("Authorization") bearer: String,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: BankResolveApiRequest
    ): Response<JsonObject>

    @Streaming
    @GET("api/v1/slips/{slipId}/pdf")
    suspend fun downloadSlipPdf(
        @Header("Authorization") bearer: String,
        @Path("slipId") slipId: String
    ): Response<ResponseBody>

    // VTU & Utility Bills
    @POST("api/v1/vtu/data")
    suspend fun purchaseData(
        @Header("Authorization") bearer: String,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: DataPurchaseApiRequest
    ): Response<JsonObject>

    @POST("api/v1/bills/electricity/verify")
    suspend fun verifyElectricityMeter(
        @Header("Authorization") bearer: String,
        @Body body: ElectricityVerifyApiRequest
    ): Response<JsonObject>

    @POST("api/v1/bills/electricity/pay")
    suspend fun payElectricity(
        @Header("Authorization") bearer: String,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: ElectricityPayApiRequest
    ): Response<JsonObject>

    @POST("api/v1/bills/cable/verify")
    suspend fun verifyCableSmartcard(
        @Header("Authorization") bearer: String,
        @Body body: CableVerifyApiRequest
    ): Response<JsonObject>

    @POST("api/v1/bills/cable/pay")
    suspend fun payCable(
        @Header("Authorization") bearer: String,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: CablePayApiRequest
    ): Response<JsonObject>

    // Manual Services & Developer Keys
    @POST("api/manual-services")
    suspend fun submitManualService(
        @Header("Authorization") bearer: String,
        @Body body: ManualServiceApiRequest
    ): Response<JsonObject>

    @GET("api/developer/keys")
    suspend fun listDeveloperKeys(@Header("Authorization") bearer: String): Response<JsonObject>

    @POST("api/developer/keys")
    suspend fun createDeveloperKey(
        @Header("Authorization") bearer: String,
        @Body body: CreateApiKeyRequest
    ): Response<JsonObject>

    @DELETE("api/developer/keys/{id}")
    suspend fun revokeDeveloperKey(
        @Header("Authorization") bearer: String,
        @Path("id") id: String
    ): Response<JsonObject>
}

object NetworkModule {

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
    }

    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            // BASIC level logs method, URL, status code only — never headers or payloads containing tokens/PINs
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    val backendApi: SmartLinkBackendApi by lazy {
        Retrofit.Builder()
            .baseUrl(SecretsConfig.apiBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(SmartLinkBackendApi::class.java)
    }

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
