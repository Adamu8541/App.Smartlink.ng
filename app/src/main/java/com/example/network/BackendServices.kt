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

    @GET("rest/v1/verifications")
    suspend fun getSupabaseVerifications(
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

    // Express session auth fallback endpoints
    @POST("api/auth/login")
    suspend fun loginExpress(@Body body: ExpressLoginRequest): Response<JsonObject>

    @POST("api/auth/register")
    suspend fun registerExpress(@Body body: ExpressRegisterRequest): Response<JsonObject>

    @GET("api/auth/me")
    suspend fun getAuthProfile(@Header("Authorization") bearer: String): Response<JsonObject>

    // Wallet & transactions
    @GET("api/v1/wallet/balance")
    suspend fun getWalletBalance(@Header("Authorization") bearer: String): Response<JsonObject>

    @GET("api/wallets/balance")
    suspend fun getWalletsBalance(@Header("Authorization") bearer: String): Response<JsonObject>

    @GET("api/wallets/me")
    suspend fun getWalletsMe(@Header("Authorization") bearer: String): Response<JsonObject>

    @GET("api/wallets")
    suspend fun getWalletsRoot(@Header("Authorization") bearer: String): Response<JsonObject>

    @GET("api/wallet/balance")
    suspend fun getWalletBalanceAlt(@Header("Authorization") bearer: String): Response<JsonObject>

    @GET("api/wallet")
    suspend fun getWalletRoot(@Header("Authorization") bearer: String): Response<JsonObject>

    @POST("api/v1/wallet/virtual-account")
    suspend fun getOrCreateVirtualAccount(@Header("Authorization") bearer: String): Response<JsonObject>

    @GET("api/transactions")
    suspend fun getTransactions(@Header("Authorization") bearer: String): Response<JsonObject>

    @GET("api/v1/transactions")
    suspend fun getTransactionsV1(@Header("Authorization") bearer: String): Response<JsonObject>

    @GET("api/wallet/transactions")
    suspend fun getWalletTransactions(@Header("Authorization") bearer: String): Response<JsonObject>

    @GET("api/wallets/transactions")
    suspend fun getWalletsTransactions(@Header("Authorization") bearer: String): Response<JsonObject>

    @GET("api/verifications")
    suspend fun getVerifications(@Header("Authorization") bearer: String): Response<JsonObject>

    @GET("api/v1/verifications")
    suspend fun getVerificationsV1(@Header("Authorization") bearer: String): Response<JsonObject>

    @GET("api/manual-services")
    suspend fun getManualServices(@Header("Authorization") bearer: String): Response<JsonObject>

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
        @Body body: NinVerifyApiRequest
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
        @Body body: BvnVerifyApiRequest
    ): Response<JsonObject>

    @POST("api/v1/cac/verify")
    suspend fun verifyCac(
        @Header("Authorization") bearer: String,
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body body: CacVerifyApiRequest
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
