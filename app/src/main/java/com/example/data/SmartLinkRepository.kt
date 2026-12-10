package com.example.data

import android.content.Context
import com.example.model.ActivityEvent
import com.example.model.BillCategoryType
import com.example.model.BillPlan
import com.example.model.BillProvider
import com.example.model.CacFilingApplication
import com.example.model.CustomerValidationInfo
import com.example.model.DeveloperApiKey
import com.example.model.ServiceItem
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.VerificationRecord
import com.example.model.VerificationType
import com.example.model.VirtualAccountInfo
import com.example.model.WalletTransaction
import com.example.network.BankResolveApiRequest
import com.example.network.BillsPayApiRequest
import com.example.network.BillsValidateCustomerRequest
import com.example.network.BvnVerifyApiRequest
import com.example.network.CablePayApiRequest
import com.example.network.CableVerifyApiRequest
import com.example.network.CacServiceVerifyRequest
import com.example.network.CacVerifyApiRequest
import com.example.network.CloudSyncState
import com.example.network.CreateApiKeyRequest
import com.example.network.DataPurchaseApiRequest
import com.example.network.ElectricityPayApiRequest
import com.example.network.ElectricityVerifyApiRequest
import com.example.network.EmailOnlyRequest
import com.example.network.ExpressLoginRequest
import com.example.network.ExpressRegisterRequest
import com.example.network.ForgotPasswordRequest
import com.example.network.GenerateVirtualAccountRequest
import com.example.network.HistoryCleanupRequest
import com.example.network.JsonExtract.bool
import com.example.network.JsonExtract.dbl
import com.example.network.JsonExtract.deepDbl
import com.example.network.JsonExtract.obj
import com.example.network.JsonExtract.str
import com.example.network.ManualServiceApiRequest
import com.example.network.NetworkModule
import com.example.network.NinVerifyApiRequest
import com.example.network.PhoneOnlyRequest
import com.example.network.ProviderHealthInfo
import com.example.network.ResetPasswordOtpRequest
import com.example.network.SecretsConfig
import com.example.network.ServicesBillApiRequest
import com.example.network.ServicesEducationApiRequest
import com.example.network.ServicesVtuApiRequest
import com.example.network.SlipOverlayPdfRequest
import com.example.network.SmartLinkBackendApi
import com.example.network.SupabaseRecoverRequest
import com.example.network.SupabaseRefreshRequest
import com.example.network.SupabaseSignInRequest
import com.example.network.SupabaseUpdateUserRequest
import com.example.network.SupabaseVerifyOtpRequest
import com.example.network.SyncSupabaseUserRequest
import com.example.network.TinVerifyApiRequest
import com.example.network.VerifyEngineApiRequest
import com.example.network.VninVerifyApiRequest
import com.example.util.BiometricAuthHelper
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import android.util.Base64
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Request
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.abs

class SmartLinkRepository(context: Context) {

    private val db = SmartLinkDatabaseHelper(context.applicationContext)
    private val backendApi: SmartLinkBackendApi
        get() = NetworkModule.backendApi
    private val providerApi: SmartLinkBackendApi
        get() = NetworkModule.providerBackendApi
    private val supabaseApi by lazy { NetworkModule.supabaseAuthApiOrNull() }

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    private val _transactions = MutableStateFlow<List<WalletTransaction>>(emptyList())
    val transactions: StateFlow<List<WalletTransaction>> = _transactions.asStateFlow()

    private val _verifications = MutableStateFlow<List<VerificationRecord>>(emptyList())
    val verifications: StateFlow<List<VerificationRecord>> = _verifications.asStateFlow()

    private val _cacApplications = MutableStateFlow<List<CacFilingApplication>>(emptyList())
    val cacApplications: StateFlow<List<CacFilingApplication>> = _cacApplications.asStateFlow()

    private val _apiKeys = MutableStateFlow<List<DeveloperApiKey>>(emptyList())
    val apiKeys: StateFlow<List<DeveloperApiKey>> = _apiKeys.asStateFlow()

    private val _activityEvents = MutableStateFlow<List<ActivityEvent>>(emptyList())
    val activityEvents: StateFlow<List<ActivityEvent>> = _activityEvents.asStateFlow()

    private val _isDarkMode = MutableStateFlow(false)
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    private val _cloudSyncState = MutableStateFlow(CloudSyncState())
    val cloudSyncState: StateFlow<CloudSyncState> = _cloudSyncState.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(false)
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    private val _biometricSavedEmail = MutableStateFlow<String?>(null)
    val biometricSavedEmail: StateFlow<String?> = _biometricSavedEmail.asStateFlow()

    private val historyRetentionMillis = 24L * 60L * 60L * 1000L

    private var sessionPasswordForBiometric: String? = null
    private var cachedLiveVirtualAccount: VirtualAccountInfo? = null

    init {
        val savedCustomBackend = db.getPref("custom_backend_base_url")?.trim()?.takeIf { it.isNotBlank() }
        val providersOnly = db.getPref("custom_backend_providers_only") == "true"
        SecretsConfig.updateRuntimeBackend(savedCustomBackend, providersOnly)

        val removedDemoUids = db.deleteDemoAccounts()
        _isDarkMode.value = db.getPref("dark_mode") == "true"
        refreshBiometricState()
        val savedUid = db.getPref("active_user_uid")
        if (!savedUid.isNullOrBlank()) {
            if (savedUid in removedDemoUids) {
                db.setPref("active_user_uid", null)
                db.setPref("backend_access_token", null)
                db.setPref("supabase_refresh_token", null)
                db.setPref("supabase_uid", null)
            } else {
                db.getUserByUid(savedUid)?.let { loadUserSession(it) }
            }
        }
        updateCloudSyncSessionFlag()
    }

    private fun refreshBiometricState() {
        val enabled = db.getPref("biometric_enabled") == "true"
        val email = db.getPref("biometric_saved_email")?.takeIf { it.isNotBlank() }
        val hasSecret = !db.getPref("biometric_enc_secret").isNullOrBlank() &&
            !db.getPref("biometric_enc_iv").isNullOrBlank()
        _biometricEnabled.value = enabled && email != null && hasSecret
        _biometricSavedEmail.value = if (_biometricEnabled.value) email else null
    }

    fun isBiometricActivatedFor(email: String?): Boolean {
        val clean = email?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
        return _biometricEnabled.value && _biometricSavedEmail.value.equals(clean, ignoreCase = true)
    }

    fun hasSessionPasswordForBiometric(): Boolean = !sessionPasswordForBiometric.isNullOrBlank()

    fun activateBiometricWithSessionPassword(): Boolean {
        val email = _currentUser.value?.email ?: return false
        val pass = sessionPasswordForBiometric?.takeIf { it.isNotEmpty() } ?: return false
        return saveBiometricCredentials(email, pass)
    }

    fun saveBiometricCredentials(email: String, password: String): Boolean {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isEmpty() || password.isEmpty()) return false
        val sealed = BiometricAuthHelper.encryptSecret(password) ?: return false
        db.setPref("biometric_enabled", "true")
        db.setPref("biometric_saved_email", cleanEmail)
        db.setPref("biometric_enc_secret", sealed.first)
        db.setPref("biometric_enc_iv", sealed.second)
        refreshBiometricState()
        return true
    }

    fun disableBiometricSignIn() {
        db.setPref("biometric_enabled", "false")
        db.setPref("biometric_saved_email", null)
        db.setPref("biometric_enc_secret", null)
        db.setPref("biometric_enc_iv", null)
        refreshBiometricState()
    }

    private fun cutoffMillis24h(): Long = System.currentTimeMillis() - historyRetentionMillis

    private fun formatUtcIso(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(millis))
    }

    private fun sessionBearerToken(): String? {
        return db.getPref("backend_access_token")?.trim()?.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
    }

    private fun savedUserLiveApiKey(): String? {
        return db.getPref("smartlink_live_api_key")?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun candidateDeveloperApiKeys(): List<String> {
        return listOfNotNull(
            savedUserLiveApiKey(),
            SecretsConfig.developerApiKey?.trim()?.takeIf { it.isNotBlank() }
        ).distinct()
    }

    fun getActiveLiveDeveloperKeyMask(): String? {
        val raw = candidateDeveloperApiKeys().firstOrNull() ?: return null
        return if (raw.length > 12) {
            "${raw.take(9)}••••••••${raw.takeLast(4)}"
        } else {
            "••••${raw.takeLast(4)}"
        }
    }

    private fun activeBearerToken(): String? = sessionBearerToken()

    private fun isLiveSessionActive(): Boolean {
        if (_currentUser.value == null) return false
        return !db.getPref("backend_access_token").isNullOrBlank() ||
            !db.getPref("active_user_uid").isNullOrBlank() ||
            SecretsConfig.hasDeveloperApiKey ||
            !savedUserLiveApiKey().isNullOrBlank()
    }

    fun getCustomBackendUrl(): String = SecretsConfig.customBackendUrl.orEmpty()

    fun isCustomBackendProvidersOnly(): Boolean = SecretsConfig.useCustomUrlForProvidersOnly

    suspend fun saveCustomBackendUrl(rawUrl: String?, providersOnly: Boolean): Result<CloudSyncState> = withContext(Dispatchers.IO) {
        val cleaned = rawUrl?.trim().orEmpty()
        if (cleaned.isEmpty()) {
            db.setPref("custom_backend_base_url", null)
            db.setPref("custom_backend_providers_only", "false")
            SecretsConfig.updateRuntimeBackend(null, false)
            cachedLiveVirtualAccount = null
            updateCloudSyncSessionFlag()
            return@withContext syncCloudData()
        }

        val normalized = SecretsConfig.normalizeBaseUrl(cleaned)
            ?: return@withContext Result.failure(IllegalArgumentException("Enter a valid server domain URL (e.g. https://your-app.onrender.com)."))
        val hostPart = normalized.removePrefix("https://").removePrefix("http://").trimEnd('/').substringBefore('/')
        if (hostPart.isBlank() || (!hostPart.contains('.') && !hostPart.startsWith("localhost"))) {
            return@withContext Result.failure(
                IllegalArgumentException("Enter a valid server domain.")
            )
        }

        db.setPref("custom_backend_base_url", normalized)
        db.setPref("custom_backend_providers_only", providersOnly.toString())
        SecretsConfig.updateRuntimeBackend(normalized, providersOnly)
        cachedLiveVirtualAccount = null
        updateCloudSyncSessionFlag()
        syncCloudData()
    }

    private fun updateCloudSyncSessionFlag() {
        _cloudSyncState.value = _cloudSyncState.value.copy(
            isLiveSession = isLiveSessionActive(),
            backendHost = SecretsConfig.displayProviderHost,
            supabaseConfigured = SecretsConfig.isSupabaseConfigured
        )
    }

    private fun loadUserSession(user: UserProfile) {
        _currentUser.value = user
        db.setPref("active_user_uid", user.uid)
        refreshUserCollections(user)
        updateCloudSyncSessionFlag()
    }

    fun refreshUserCollections(user: UserProfile? = _currentUser.value) {
        if (user == null) {
            _transactions.value = emptyList()
            _verifications.value = emptyList()
            _cacApplications.value = emptyList()
            _apiKeys.value = emptyList()
            _activityEvents.value = emptyList()
            return
        }
        db.deleteHistoryOlderThan(user.uid, cutoffMillis24h())
        val isAdmin = user.role == UserRole.ADMIN || user.role == UserRole.SUPER_ADMIN || user.role == UserRole.STAFF
        _transactions.value = db.getTransactionsForUser(user.uid)
        _verifications.value = db.getVerificationsForUser(user.uid)
        _cacApplications.value = db.getCacApplicationsForUser(user.uid, includeAll = isAdmin)
        _apiKeys.value = db.getApiKeysForUser(user.uid)
        _activityEvents.value = db.getActivityEventsForUser(user.uid)
    }

    fun toggleDarkMode() {
        val next = !_isDarkMode.value
        _isDarkMode.value = next
        db.setPref("dark_mode", next.toString())
    }

    suspend fun syncCloudData(): Result<CloudSyncState> = withContext(Dispatchers.IO) {
        _cloudSyncState.value = _cloudSyncState.value.copy(isSyncing = true, lastError = null)
        try {
            // 1. Always fetch public gateway status & services catalog from active provider/Render backend
            var serviceCount = _cloudSyncState.value.liveServicesCount
            val providersList = mutableListOf<ProviderHealthInfo>()

            runCatching { providerApi.getPublicSettings() }.getOrNull()?.let { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body()
                    val catalog = body?.get("servicesCatalog") as? JsonArray
                    if (catalog != null && catalog.isNotEmpty()) {
                        serviceCount = catalog.size
                    }
                }
            }

            if (serviceCount == 0) {
                runCatching { providerApi.getServicesCatalog() }.getOrNull()?.let { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body()
                        val arr = body?.get("services") as? JsonArray ?: body?.get("data") as? JsonArray
                        if (arr != null) serviceCount = arr.size
                    }
                }
            }

            runCatching {
                providerApi.getProviderEngineStatus(sessionBearerToken(), _currentUser.value?.uid)
            }.getOrNull()?.let { resp ->
                if (resp.isSuccessful) {
                    val provObj = resp.body()?.obj("provider")
                    val name = provObj?.str("name", "id")
                    val status = provObj?.str("status")
                    if (!name.isNullOrBlank()) {
                        providersList.add(ProviderHealthInfo(name, status ?: "ACTIVE", null))
                    }
                }
            }

            runCatching { providerApi.getProvidersStatus() }.getOrNull()?.let { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body()
                    val arr = (body?.get("providers") as? JsonArray) ?: (body?.get("data") as? JsonArray)
                    arr?.forEach { elem ->
                        val o = runCatching { elem.jsonObject }.getOrNull() ?: return@forEach
                        val name = o.str("name", "provider", "id") ?: return@forEach
                        val status = o.str("status", "state") ?: "UNKNOWN"
                        val latency = o["latencyMs"]?.jsonPrimitive?.intOrNull ?: o["latency"]?.jsonPrimitive?.intOrNull
                        if (providersList.none { it.name.equals(name, ignoreCase = true) }) {
                            providersList.add(ProviderHealthInfo(name, status, latency))
                        }
                    }
                }
            }

            // 2. Refresh Supabase token if needed and sync user's wallet, history & events from Turso + Supabase
            refreshSupabaseSessionIfPossible()
            val bearer = activeBearerToken()
            val initialUser = _currentUser.value
            if (initialUser != null) {
                var activeUser: UserProfile = initialUser
                val supabaseUid = db.getPref("supabase_uid")?.takeIf { it.isNotBlank() }
                val candidateUids = listOfNotNull(activeUser.uid, supabaseUid).distinct()

                fetchBestBackendBalance(bearer, activeUser.uid)?.let { liveBal ->
                    val updated = activeUser.copy(walletBalance = liveBal)
                    db.updateUser(updated)
                    _currentUser.value = updated
                    activeUser = updated
                }

                // Virtual Account from Render Express routes (/api/wallet/virtual-account/*, /api/virtual-account/*) or /api/v1
                val vaCalls: List<suspend () -> Response<JsonObject>> = listOf(
                    {
                        backendApi.getVirtualAccountByUid(
                            bearer = bearer,
                            userIdHeader = activeUser.uid,
                            userId = activeUser.uid,
                            email = activeUser.email,
                            fullName = activeUser.fullName,
                            phone = activeUser.phoneNumber
                        )
                    },
                    {
                        backendApi.getVirtualAccountAltByUid(
                            bearer = bearer,
                            userIdHeader = activeUser.uid,
                            userId = activeUser.uid,
                            email = activeUser.email,
                            fullName = activeUser.fullName,
                            phone = activeUser.phoneNumber
                        )
                    },
                    {
                        backendApi.generateWalletVirtualAccount(
                            bearer = bearer,
                            userIdHeader = activeUser.uid,
                            body = GenerateVirtualAccountRequest(
                                userId = activeUser.uid,
                                userEmail = activeUser.email,
                                email = activeUser.email,
                                userName = activeUser.fullName,
                                fullName = activeUser.fullName,
                                phone = activeUser.phoneNumber,
                                phoneNumber = activeUser.phoneNumber
                            )
                        )
                    },
                    {
                        backendApi.createVirtualAccountAlt(
                            bearer = bearer,
                            userIdHeader = activeUser.uid,
                            body = GenerateVirtualAccountRequest(
                                userId = activeUser.uid,
                                userEmail = activeUser.email,
                                email = activeUser.email,
                                userName = activeUser.fullName,
                                fullName = activeUser.fullName,
                                phone = activeUser.phoneNumber,
                                phoneNumber = activeUser.phoneNumber
                            )
                        )
                    }
                )
                for (call in vaCalls) {
                    val resp = runCatching { call() }.getOrNull()
                    if (resp != null && resp.isSuccessful) {
                        val body = resp.body()
                        val dataObj = body?.obj("account", "virtualAccount", "data") ?: body
                        val acctNum = dataObj?.str("accountNumber", "account_number", "nuban")
                        if (!acctNum.isNullOrBlank()) {
                            cachedLiveVirtualAccount = VirtualAccountInfo(
                                bankName = dataObj.str("bankName", "bank_name") ?: "PalmPay",
                                accountNumber = acctNum,
                                accountName = dataObj.str("accountName", "account_name")
                                    ?: "SMARTLINK / ${activeUser.fullName.uppercase()}",
                                providerName = dataObj.str("provider", "providerName")
                                    ?: body?.str("provider")
                                    ?: "SmartLink Banking Gateway",
                                reference = dataObj.str("reference") ?: "SL-${activeUser.uid}"
                            )
                            break
                        }
                    }
                }
                val devApiKey = candidateDeveloperApiKeys().firstOrNull()
                if (cachedLiveVirtualAccount == null && (devApiKey != null || bearer != null)) {
                    val v1Auth = devApiKey?.let { "Bearer $it" } ?: bearer!!
                    runCatching { backendApi.getOrCreateVirtualAccount(v1Auth, devApiKey) }.getOrNull()?.let { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body()
                            val dataObj = body?.obj("data", "account", "virtualAccount") ?: body
                            val acctNum = dataObj?.str("accountNumber", "account_number", "nuban")
                            if (!acctNum.isNullOrBlank()) {
                                cachedLiveVirtualAccount = VirtualAccountInfo(
                                    bankName = dataObj.str("bankName", "bank_name") ?: "PalmPay",
                                    accountNumber = acctNum,
                                    accountName = dataObj.str("accountName", "account_name") ?: "SMARTLINK / ${activeUser.fullName.uppercase()}",
                                    providerName = dataObj.str("provider", "providerName") ?: "SmartLink Banking Gateway",
                                    reference = dataObj.str("reference") ?: "SL-${activeUser.uid}"
                                )
                            }
                        }
                    }
                }

                val cutoffMs = cutoffMillis24h()
                purgeExpiredHistory(activeUser, candidateUids, bearer, cutoffMs)

                // Pair of (sourceHint, JsonObject): sourceHint helps disambiguate funding vs generic endpoints
                val txRows = mutableListOf<Pair<String?, JsonObject>>()
                val verRows = mutableListOf<JsonObject>()
                val eventRows = mutableListOf<Pair<String, JsonObject>>()
                val filingRows = mutableListOf<JsonObject>()

                // A. Query Turso Express backend endpoints for each candidate UID
                for (uid in candidateUids) {
                    // Prioritize dedicated funding history first so funding rows retain WALLET_FUNDING typing
                    runCatching { backendApi.getFundingHistoryByUserId(bearer, uid, uid) }.getOrNull()?.let { resp ->
                        if (resp.isSuccessful) {
                            extractArrayFromJson(
                                resp.body(),
                                "fundingHistory", "funding_history", "deposits", "walletFunding", "transactions", "history", "items", "rows", "records", "results", "data"
                            )?.forEach { elem ->
                                runCatching { elem.jsonObject }.getOrNull()?.let { txRows.add("WALLET_FUNDING" to it) }
                            }
                        }
                    }

                    runCatching { backendApi.getUserHistory(bearer, uid, uid) }.getOrNull()?.let { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body()
                            extractArrayFromJson(body, "transactions")?.forEach { elem ->
                                runCatching { elem.jsonObject }.getOrNull()?.let { txRows.add(null to it) }
                            }
                            extractArrayFromJson(body, "vtuServices")?.forEach { elem ->
                                runCatching { elem.jsonObject }.getOrNull()?.let { txRows.add("VTU" to it) }
                            }
                            extractArrayFromJson(body, "walletLogs")?.forEach { elem ->
                                runCatching { elem.jsonObject }.getOrNull()?.let {
                                    txRows.add("WALLET_LOG" to it)
                                    eventRows.add("WALLET_LOG" to it)
                                }
                            }
                            extractArrayFromJson(body, "verifications")?.forEach { elem ->
                                runCatching { elem.jsonObject }.getOrNull()?.let { verRows.add(it) }
                            }
                            extractArrayFromJson(body, "activityLogs")?.forEach { elem ->
                                runCatching { elem.jsonObject }.getOrNull()?.let { eventRows.add("ACTIVITY" to it) }
                            }
                            extractArrayFromJson(body, "logins")?.forEach { elem ->
                                runCatching { elem.jsonObject }.getOrNull()?.let { eventRows.add("LOGIN" to it) }
                            }
                            extractArrayFromJson(body, "notifications")?.forEach { elem ->
                                runCatching { elem.jsonObject }.getOrNull()?.let { eventRows.add("NOTIFICATION" to it) }
                            }
                        }
                    }

                    val extraTxCalls: List<Pair<String?, suspend () -> Response<JsonElement>>> = listOf(
                        "WALLET_LOG" to { backendApi.getWalletHistoryByUid(bearer, uid, uid) },
                        null to { backendApi.getTransactionHistoryByUserId(bearer, uid, uid) },
                        "VTU" to { backendApi.getBillsHistoryByUserId(bearer, uid, uid) }
                    )
                    for ((hint, call) in extraTxCalls) {
                        val resp = runCatching { call() }.getOrNull()
                        if (resp != null && resp.isSuccessful) {
                            extractArrayFromJson(
                                resp.body(),
                                "transactions", "history", "walletTransactions", "wallet_transactions", "items", "rows", "records", "results", "data"
                            )?.forEach { elem ->
                                runCatching { elem.jsonObject }.getOrNull()?.let { txRows.add(hint to it) }
                            }
                        }
                    }

                    val extraVerCalls: List<suspend () -> Response<JsonElement>> = listOf(
                        { backendApi.getVerifyHistoryByUid(bearer, uid, uid) },
                        { backendApi.getVerificationSlipsByUserId(bearer, uid, uid) }
                    )
                    for (call in extraVerCalls) {
                        val resp = runCatching { call() }.getOrNull()
                        if (resp != null && resp.isSuccessful) {
                            extractArrayFromJson(
                                resp.body(),
                                "history", "slips", "verificationSlips", "verification_slips", "verifications", "records", "rows", "results", "items", "data"
                            )?.forEach { elem ->
                                runCatching { elem.jsonObject }.getOrNull()?.let { verRows.add(it) }
                            }
                        }
                    }

                    runCatching { backendApi.getActivityLogsByUserId(bearer, uid, uid) }.getOrNull()?.let { resp ->
                        if (resp.isSuccessful) {
                            extractArrayFromJson(resp.body(), "logs", "activityLogs", "items", "rows", "results", "data")?.forEach { elem ->
                                runCatching { elem.jsonObject }.getOrNull()?.let { eventRows.add("ACTIVITY" to it) }
                            }
                        }
                    }
                    runCatching { backendApi.getNotificationsByUserId(bearer, uid, uid) }.getOrNull()?.let { resp ->
                        if (resp.isSuccessful) {
                            extractArrayFromJson(resp.body(), "notifications", "items", "rows", "results", "data")?.forEach { elem ->
                                runCatching { elem.jsonObject }.getOrNull()?.let { eventRows.add("NOTIFICATION" to it) }
                            }
                        }
                    }
                }

                // B. Also query Supabase REST tables so records stored in Supabase always appear alongside Turso
                val supApi = supabaseApi
                val anonKey = SecretsConfig.supabaseAnonKey
                if (supApi != null && anonKey != null && bearer != null) {
                    for (uid in candidateUids) {
                        val filter = "eq.$uid"
                        runCatching { supApi.getSupabaseTransactions(anonKey, bearer, filter) }.getOrNull()?.let { r ->
                            if (r.isSuccessful) r.body()?.forEach { e -> runCatching { e.jsonObject }.getOrNull()?.let { txRows.add(null to it) } }
                        }
                        runCatching { supApi.getSupabaseWalletTransactions(anonKey, bearer, filter) }.getOrNull()?.let { r ->
                            if (r.isSuccessful) r.body()?.forEach { e -> runCatching { e.jsonObject }.getOrNull()?.let { txRows.add("WALLET_LOG" to it) } }
                        }
                        runCatching { supApi.getSupabaseWalletLedger(anonKey, bearer, filter) }.getOrNull()?.let { r ->
                            if (r.isSuccessful) r.body()?.forEach { e ->
                                runCatching { e.jsonObject }.getOrNull()?.let {
                                    txRows.add("WALLET_LOG" to it)
                                    eventRows.add("WALLET_LOG" to it)
                                }
                            }
                        }
                        runCatching { supApi.getSupabaseVerifications(anonKey, bearer, filter) }.getOrNull()?.let { r ->
                            if (r.isSuccessful) r.body()?.forEach { e -> runCatching { e.jsonObject }.getOrNull()?.let { verRows.add(it) } }
                        }
                        runCatching { supApi.getSupabaseVerificationRecords(anonKey, bearer, filter) }.getOrNull()?.let { r ->
                            if (r.isSuccessful) r.body()?.forEach { e -> runCatching { e.jsonObject }.getOrNull()?.let { verRows.add(it) } }
                        }
                        runCatching { supApi.getSupabaseCacApplications(anonKey, bearer, filter) }.getOrNull()?.let { r ->
                            if (r.isSuccessful) r.body()?.forEach { e -> runCatching { e.jsonObject }.getOrNull()?.let { filingRows.add(it) } }
                        }
                        runCatching { supApi.getSupabaseManualServices(anonKey, bearer, filter) }.getOrNull()?.let { r ->
                            if (r.isSuccessful) r.body()?.forEach { e -> runCatching { e.jsonObject }.getOrNull()?.let { filingRows.add(it) } }
                        }
                        runCatching { supApi.getSupabaseActivityLogs(anonKey, bearer, filter) }.getOrNull()?.let { r ->
                            if (r.isSuccessful) r.body()?.forEach { e ->
                                runCatching { e.jsonObject }.getOrNull()?.let { eventRows.add("ACTIVITY" to it) }
                            }
                        }
                    }
                }

                // Persist merged transactions (deduplicated by id/reference, enforcing 24h retention)
                val seenTxKeys = HashSet<String>()
                txRows.forEach { (sourceHint, o) ->
                    val createdAt = parseTimestampMillis(o)
                    if (createdAt < cutoffMs) return@forEach
                    val ref = o.str("reference", "transaction_id", "ledger_id", "ref", "txRef", "id") ?: return@forEach
                    val txId = o.str("id", "transaction_id", "ledger_id", "_id") ?: "TXN-$ref"
                    if (!seenTxKeys.add(ref) && !seenTxKeys.add(txId)) return@forEach
                    val rawAmt = o.dbl("amount", "total_amount", "totalAmount", "total") ?: 0.0
                    val amt = abs(rawAmt)
                    val fee = abs(o.dbl("fee", "charge") ?: 0.0)
                    val statusStr = (o.str("status", "state") ?: "SUCCESS").uppercase()
                    val txStatus = when {
                        statusStr.contains("PEND") || statusStr.contains("PROC") -> TransactionStatus.PENDING
                        statusStr.contains("FAIL") || statusStr.contains("ERR") || statusStr.contains("REV") -> TransactionStatus.FAILED
                        else -> TransactionStatus.SUCCESS
                    }
                    val serviceNameStr = o.str("serviceName", "service_name", "title", "service", "entry_type") ?: "Cloud Transaction"
                    val descStr = o.str("description", "details", "narration") ?: ref
                    val portalStr = o.str("portal", "provider", "channel", "payment_method", "paymentMethod") ?: "CLOUD_SYNC"
                    val typeStr = (o.str("entry_type", "entryType", "service_type", "serviceType", "type", "txType", "service_category", "category") ?: "").uppercase()
                    val txType = mapBackendTxType(
                        raw = typeStr,
                        serviceName = serviceNameStr,
                        description = descStr,
                        portal = portalStr,
                        sourceHint = sourceHint,
                        rawAmount = rawAmt
                    )
                    db.insertTransaction(
                        WalletTransaction(
                            id = txId,
                            userId = activeUser.uid,
                            reference = ref,
                            type = txType,
                            serviceName = serviceNameStr,
                            description = descStr,
                            amount = amt,
                            fee = fee,
                            balanceBefore = o.dbl("wallet_balance_before", "balanceBefore", "balance_before") ?: activeUser.walletBalance,
                            balanceAfter = o.dbl("wallet_balance_after", "balanceAfter", "balance_after") ?: activeUser.walletBalance,
                            status = txStatus,
                            recipientDetails = o.str("recipient", "recipientDetails", "recipient_details", "target") ?: "",
                            tokenOrPin = o.str("token", "tokenOrPin", "token_or_pin", "pins", "pin") ?: "",
                            portal = portalStr,
                            createdAt = createdAt
                        )
                    )
                }

                // Persist merged verifications (enforcing 24h retention)
                val seenVerKeys = HashSet<String>()
                verRows.forEach { o ->
                    val createdAt = parseTimestampMillis(o)
                    if (createdAt < cutoffMs) return@forEach
                    val ref = o.str("reference", "trackingId", "tracking_id", "slip_id", "id") ?: return@forEach
                    val verId = o.str("id", "slipId", "slip_id") ?: "VER-$ref"
                    if (!seenVerKeys.add(verId)) return@forEach
                    val rawType = listOfNotNull(
                        o.str("verification_type", "verificationType", "serviceType", "service_type", "type"),
                        o.str("slipFormat", "slip_format", "slip_type", "format"),
                        o.str("serviceTitle", "service_title", "serviceName")
                    ).joinToString(" ").uppercase()
                    val vType = when {
                        rawType.contains("BVN") && rawType.contains("PHONE") -> VerificationType.BVN_PHONE
                        rawType.contains("BVN") -> VerificationType.BVN
                        rawType.contains("CAC") || rawType.contains("RC_") || rawType.contains("CORPORATE") -> VerificationType.CAC
                        rawType.contains("DEMOGRAPH") -> VerificationType.NIN_DEMOGRAPHY
                        rawType.contains("NIN") && rawType.contains("PHONE") -> VerificationType.NIN_PHONE
                        else -> VerificationType.NIN
                    }
                    val verifiedVal = o.str("target_id", "targetId", "verifiedId", "verified_id", "nin", "bvn", "rcNumber", "accountNumber") ?: "*********"
                    db.insertVerification(
                        VerificationRecord(
                            id = verId,
                            userId = activeUser.uid,
                            serviceType = vType,
                            serviceTitle = o.str("serviceTitle", "service_title", "serviceName") ?: vType.title,
                            reference = ref,
                            trackingId = o.str("trackingId", "tracking_id") ?: ref,
                            verifiedId = verifiedVal,
                            maskedId = o.str("maskedId", "masked_id") ?: Formatters.maskId(verifiedVal),
                            fullName = (o.str("fullName", "full_name", "name") ?: "Verified Identity Holder").uppercase(),
                            gender = o.str("gender") ?: "N/A",
                            dateOfBirth = o.str("dateOfBirth", "date_of_birth", "dob") ?: "N/A",
                            phoneNumber = o.str("phoneNumber", "phone_number", "phone") ?: "N/A",
                            stateOfOrigin = o.str("stateOfOrigin", "state_of_origin", "state") ?: "FCT Abuja",
                            lga = o.str("lga") ?: "N/A",
                            address = o.str("address") ?: "Verified Registry Address",
                            slipFormat = o.str("slipFormat", "slip_format", "slip_type", "format") ?: "Official Registry Report",
                            fee = o.dbl("fee", "amount") ?: 0.0,
                            status = (o.str("status") ?: "SUCCESS").uppercase(),
                            providerName = o.str("providerName", "provider_name", "provider") ?: "SmartLink Registry",
                            createdAt = createdAt,
                            photoBase64 = extractPhotoCandidate(o)?.let { cand ->
                                if (cand.startsWith("http", ignoreCase = true) || cand.startsWith("/")) "" else normalizeBase64(cand)
                            }.orEmpty()
                        )
                    )
                }

                // Persist merged CAC/manual filings (enforcing 24h retention)
                filingRows.forEach { o ->
                    val createdAt = parseTimestampMillis(o)
                    if (createdAt < cutoffMs) return@forEach
                    val filingId = o.str("id", "application_id", "reference") ?: return@forEach
                    db.insertCacApplication(
                        CacFilingApplication(
                            id = filingId,
                            userId = activeUser.uid,
                            serviceId = o.str("serviceId", "service_id", "application_type") ?: "manual_service",
                            serviceName = o.str("serviceName", "service_name", "application_type", "title") ?: "Corporate Filing",
                            proposedName1 = o.str("proposedName1", "proposed_name_1", "approved_name", "businessName", "targetName")
                                ?: o.str("serviceName", "service_name") ?: filingId,
                            proposedName2 = o.str("proposedName2", "proposed_name_2") ?: "",
                            natureOfBusiness = o.str("natureOfBusiness", "nature_of_business", "business_type", "category") ?: "General Filing",
                            applicantName = o.str("applicantName", "applicant_name", "fullName") ?: activeUser.fullName,
                            applicantPhone = o.str("applicantPhone", "applicant_phone", "phone") ?: activeUser.phoneNumber,
                            fee = o.dbl("fee", "amount") ?: 0.0,
                            status = (o.str("status") ?: "PENDING").uppercase(),
                            comments = o.str("comments", "notes", "adminNote") ?: "Synced from SmartLink Desk.",
                            createdAt = createdAt
                        )
                    )
                }

                // Persist merged Events (Activity logs, Login events, Wallet logs, Notifications; enforcing 24h retention)
                val seenEventIds = HashSet<String>()
                eventRows.forEach { (defaultCat, o) ->
                    val createdAt = parseTimestampMillis(o)
                    if (createdAt < cutoffMs) return@forEach
                    val evtId = o.str("id", "log_id", "ledger_id", "reference")
                        ?: "EVT-${abs(o.toString().hashCode())}"
                    if (!seenEventIds.add(evtId)) return@forEach
                    val rawCat = (o.str("activityType", "activity_type", "category", "entry_type", "type") ?: defaultCat).uppercase()
                    val category = when {
                        defaultCat == "LOGIN" || rawCat.contains("LOGIN") || rawCat.contains("SIGN") -> "LOGIN"
                        defaultCat == "WALLET_LOG" || rawCat.contains("CREDIT") || rawCat.contains("DEBIT") || rawCat.contains("WALLET") -> "WALLET"
                        defaultCat == "NOTIFICATION" -> "ALERT"
                        else -> "ACTIVITY"
                    }
                    val title = o.str("title", "action", "serviceName", "service_name", "event_type")
                        ?: when (category) {
                            "LOGIN" -> "Account Sign-In Event"
                            "WALLET" -> "Wallet Ledger Event"
                            "ALERT" -> "Account Notification"
                            else -> "Account Activity"
                        }
                    val desc = o.str("description", "message", "details", "resource_type", "ip_address")
                        ?: o.str("action", "status")
                        ?: "Recorded on SmartLink cloud"
                    db.insertActivityEvent(
                        ActivityEvent(
                            id = evtId,
                            userId = activeUser.uid,
                            category = category,
                            title = title.replace("_", " "),
                            description = desc,
                            status = (o.str("status") ?: "SUCCESS").uppercase(),
                            reference = o.str("reference", "log_id", "resource_id") ?: "",
                            createdAt = createdAt
                        )
                    )
                }

                if (bearer != null) {
                    runCatching { backendApi.listDeveloperKeys(bearer, activeUser.uid) }.getOrNull()?.let { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body()
                            val arr = extractArrayFromJson(body, "keys", "data", "items")
                            arr?.forEach { elem ->
                                val o = runCatching { elem.jsonObject }.getOrNull() ?: return@forEach
                                val keyId = o.str("id") ?: return@forEach
                                db.insertApiKey(
                                    DeveloperApiKey(
                                        id = keyId,
                                        userId = activeUser.uid,
                                        name = o.str("name") ?: "API Key",
                                        prefix = o.str("prefix") ?: "sk_live_",
                                        maskedKey = o.str("maskedKey", "masked_key", "keyPreview") ?: "sk_live_••••••",
                                        environment = (o.str("environment", "env") ?: "LIVE").uppercase(),
                                        status = (o.str("status") ?: "ACTIVE").uppercase(),
                                        createdAt = parseTimestampMillis(o)
                                    )
                                )
                            }
                        }
                    }
                }
                refreshUserCollections(activeUser)
            }

            val next = CloudSyncState(
                isLiveSession = isLiveSessionActive(),
                backendHost = SecretsConfig.displayProviderHost,
                supabaseConfigured = SecretsConfig.isSupabaseConfigured,
                isSyncing = false,
                lastSyncedAt = System.currentTimeMillis(),
                liveServicesCount = serviceCount,
                providerStatuses = providersList,
                lastError = null
            )
            _cloudSyncState.value = next
            Result.success(next)
        } catch (e: Exception) {
            val next = _cloudSyncState.value.copy(
                isSyncing = false,
                lastError = e.localizedMessage ?: "Cloud sync failed"
            )
            _cloudSyncState.value = next
            Result.failure(e)
        }
    }

    private suspend fun purgeExpiredHistory(
        activeUser: UserProfile,
        candidateUids: List<String>,
        bearer: String?,
        cutoffMs: Long
    ) {
        // 1. Delete from local SQLite ledger immediately
        db.deleteHistoryOlderThan(activeUser.uid, cutoffMs)
        val cutoffIso = formatUtcIso(cutoffMs)

        // 2. Delete records >24h old directly from Supabase REST tables (if RLS allows user deletes)
        val supApi = supabaseApi
        val anonKey = SecretsConfig.supabaseAnonKey
        if (supApi != null && anonKey != null && bearer != null) {
            val ltFilter = "lt.$cutoffIso"
            for (uid in candidateUids) {
                val eqFilter = "eq.$uid"
                runCatching { supApi.deleteSupabaseTransactionsOlderThan(anonKey, bearer, eqFilter, ltFilter) }
                runCatching { supApi.deleteSupabaseWalletTransactionsOlderThan(anonKey, bearer, eqFilter, ltFilter) }
                runCatching { supApi.deleteSupabaseWalletLedgerOlderThan(anonKey, bearer, eqFilter, ltFilter) }
                runCatching { supApi.deleteSupabaseVerificationsOlderThan(anonKey, bearer, eqFilter, ltFilter) }
                runCatching { supApi.deleteSupabaseVerificationRecordsOlderThan(anonKey, bearer, eqFilter, ltFilter) }
                runCatching { supApi.deleteSupabaseCacApplicationsOlderThan(anonKey, bearer, eqFilter, ltFilter) }
                runCatching { supApi.deleteSupabaseManualServicesOlderThan(anonKey, bearer, eqFilter, ltFilter) }
                runCatching { supApi.deleteSupabaseActivityLogsOlderThan(anonKey, bearer, eqFilter, ltFilter) }
            }
        }

        // 3. Request Turso/Express backend cleanup for records >24h old
        for (uid in candidateUids) {
            val body = HistoryCleanupRequest(
                userId = uid,
                olderThanHours = 24,
                beforeIso = cutoffIso,
                cutoffTimestampMs = cutoffMs
            )
            runCatching { backendApi.deleteExpiredUserHistory(bearer, uid, uid, 24, cutoffIso) }
            runCatching { backendApi.cleanupUserHistory(bearer, uid, uid, body) }
            runCatching { backendApi.deleteExpiredHistoryGlobal(bearer, uid, uid, 24, cutoffIso) }
            runCatching { backendApi.postExpiredHistoryCleanup(bearer, uid, body) }
            runCatching { backendApi.deleteExpiredWalletHistory(bearer, uid, uid, 24, cutoffIso) }
            runCatching { backendApi.deleteExpiredVerifyHistory(bearer, uid, uid, 24, cutoffIso) }
        }
    }

    private suspend fun refreshSupabaseSessionIfPossible() {
        val api = supabaseApi ?: return
        val anonKey = SecretsConfig.supabaseAnonKey ?: return
        val refreshToken = db.getPref("supabase_refresh_token")?.takeIf { it.isNotBlank() } ?: return
        val resp = runCatching { api.refreshToken(anonKey, SupabaseRefreshRequest(refreshToken)) }.getOrNull() ?: return
        if (resp.isSuccessful) {
            val body = resp.body() ?: return
            body.accessToken?.let { db.setPref("backend_access_token", it) }
            body.refreshToken?.let { db.setPref("supabase_refresh_token", it) }
        }
    }

    suspend fun signInWithSavedBiometric(): Result<UserProfile> = withContext(Dispatchers.IO) {
        if (db.getPref("biometric_enabled") != "true") {
            return@withContext Result.failure(
                IllegalStateException("Biometric fingerprint sign-in is not enabled on this device.")
            )
        }
        val savedEmail = db.getPref("biometric_saved_email")?.takeIf { it.isNotBlank() }
        val encSecret = db.getPref("biometric_enc_secret")?.takeIf { it.isNotBlank() }
        val encIv = db.getPref("biometric_enc_iv")?.takeIf { it.isNotBlank() }
        if (savedEmail == null || encSecret == null || encIv == null) {
            return@withContext Result.failure(
                IllegalStateException("Sign in once with your email and password with Fingerprint Sign-In enabled first.")
            )
        }
        val decryptedPassword = BiometricAuthHelper.decryptSecret(encSecret, encIv)
            ?: return@withContext Result.failure(
                IllegalStateException("Saved biometric credentials could not be unlocked. Please sign in with your password once to re-link.")
            )
        signIn(savedEmail, decryptedPassword, rememberForBiometric = true)
    }

    suspend fun signIn(
        email: String,
        password: String,
        rememberForBiometric: Boolean = false
    ): Result<UserProfile> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isEmpty() || password.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Email and password are required."))
        }

        // 1. Try Supabase Auth first
        val supApi = supabaseApi
        val anonKey = SecretsConfig.supabaseAnonKey
        var supabaseErrMessage: String? = null
        if (supApi != null && anonKey != null) {
            var supResp = runCatching {
                supApi.signInWithPassword(anonKey, SupabaseSignInRequest(cleanEmail, password))
            }.getOrNull()

            if (supResp != null && !supResp.isSuccessful) {
                val errBody = parseErrorBody(supResp, "")
                if (errBody.contains("not confirmed", ignoreCase = true) || errBody.contains("email_not_confirmed", ignoreCase = true)) {
                    runCatching { backendApi.verifyAccountNow(EmailOnlyRequest(cleanEmail)) }
                    supResp = runCatching {
                        supApi.signInWithPassword(anonKey, SupabaseSignInRequest(cleanEmail, password))
                    }.getOrNull()
                }
            }

            if (supResp != null && supResp.isSuccessful) {
                val body = supResp.body()
                val token = body?.accessToken
                val supUser = body?.user
                if (!token.isNullOrBlank() && supUser != null) {
                    db.setPref("backend_access_token", token)
                    body.refreshToken?.let { db.setPref("supabase_refresh_token", it) }
                    if (supUser.id.isNotBlank()) db.setPref("supabase_uid", supUser.id)

                    val fallbackName = supUser.userMetadata?.str("full_name", "fullName") ?: cleanEmail.substringBefore("@")
                    val fallbackPhone = supUser.userMetadata?.str("phone", "phoneNumber") ?: supUser.phone.orEmpty()
                    val syncResp = runCatching {
                        backendApi.syncSupabaseUser(
                            "Bearer $token",
                            SyncSupabaseUserRequest(
                                id = supUser.id,
                                uid = supUser.id,
                                email = supUser.email ?: cleanEmail,
                                fullName = fallbackName,
                                phoneNumber = fallbackPhone,
                                isVerified = true
                            )
                        )
                    }.getOrNull()
                    val syncedUserObj = if (syncResp != null && syncResp.isSuccessful) {
                        syncResp.body()?.obj("user", "data")
                    } else null

                    val resolvedUid = syncedUserObj?.str("uid", "id")
                        ?: supUser.id.ifBlank { "SUP-${UUID.randomUUID().toString().take(8)}" }

                    val profile = hydrateBackendUser(
                        uid = resolvedUid,
                        email = syncedUserObj?.str("email") ?: supUser.email ?: cleanEmail,
                        fallbackName = syncedUserObj?.str("fullName", "full_name", "name") ?: fallbackName,
                        fallbackPhone = syncedUserObj?.str("phoneNumber", "phone_number", "phone") ?: fallbackPhone,
                        bearer = "Bearer $token",
                        metadataBalanceHint = extractWalletBalanceFromJson(syncedUserObj) ?: extractWalletBalanceFromJson(supUser.userMetadata)
                    )
                    sessionPasswordForBiometric = password
                    loadUserSession(profile)
                    if (rememberForBiometric || (_biometricEnabled.value && _biometricSavedEmail.value.equals(cleanEmail, ignoreCase = true))) {
                        saveBiometricCredentials(cleanEmail, password)
                    }
                    syncCloudData()
                    return@withContext Result.success(profile)
                }
            } else if (supResp != null) {
                supabaseErrMessage = parseErrorBody(supResp, "")
            }
        }

        // 2. Try Hosted Express + Turso Backend (/api/auth/login)
        val expResp = runCatching {
            backendApi.loginExpress(ExpressLoginRequest(cleanEmail, password))
        }.getOrElse { ex ->
            return@withContext Result.failure(
                IllegalStateException(supabaseErrMessage?.takeIf { it.isNotBlank() }
                    ?: "Network error connecting to server: ${ex.localizedMessage}")
            )
        }

        if (expResp.isSuccessful) {
            val body = expResp.body() ?: JsonObject(emptyMap())
            val dataObj = body.obj("data") ?: body
            val token = dataObj.str("token", "sessionToken", "accessToken", "access_token")
            val userObj = dataObj.obj("user") ?: body.obj("user") ?: dataObj
            if (!token.isNullOrBlank()) {
                db.setPref("backend_access_token", token)
            }
            val uid = userObj.str("uid", "id") ?: "USR-${UUID.randomUUID().toString().take(8).uppercase()}"
            val profile = hydrateBackendUser(
                uid = uid,
                email = userObj.str("email") ?: cleanEmail,
                fallbackName = userObj.str("fullName", "full_name", "name") ?: cleanEmail.substringBefore("@"),
                fallbackPhone = userObj.str("phoneNumber", "phone_number", "phone") ?: "",
                bearer = token?.let { "Bearer $it" },
                metadataBalanceHint = extractWalletBalanceFromJson(userObj)
            )
            sessionPasswordForBiometric = password
            loadUserSession(profile)
            if (rememberForBiometric || (_biometricEnabled.value && _biometricSavedEmail.value.equals(cleanEmail, ignoreCase = true))) {
                saveBiometricCredentials(cleanEmail, password)
            }
            syncCloudData()
            return@withContext Result.success(profile)
        }

        val errMsg = parseJsonResponseError(
            expResp,
            supabaseErrMessage?.takeIf { it.isNotBlank() } ?: "Invalid email or password. Please check your credentials."
        )
        Result.failure(IllegalArgumentException(errMsg))
    }

    private fun extractWalletBalanceFromJson(body: JsonObject?): Double? {
        if (body == null) return null
        body.deepDbl(
            "walletBalance",
            "wallet_balance",
            "balance",
            "ngnBalance",
            "ngn_balance",
            "availableBalance",
            "available_balance",
            "currentBalance",
            "current_balance",
            "balanceNgn",
            "balance_ngn",
            "amount"
        )?.let { return it }
        body.deepDbl("balanceKobo", "balance_kobo")?.let { return it / 100.0 }
        return null
    }

    private suspend fun fetchBestBackendBalance(bearer: String?, uid: String): Double? {
        runCatching { backendApi.getWalletBalanceByUid(bearer, uid, uid) }.getOrNull()?.let { resp ->
            if (resp.isSuccessful) extractWalletBalanceFromJson(resp.body())?.let { return it }
        }
        runCatching { backendApi.getAuthProfileByUid(bearer, uid, uid) }.getOrNull()?.let { resp ->
            if (resp.isSuccessful) extractWalletBalanceFromJson(resp.body())?.let { return it }
        }
        val devApiKey = candidateDeveloperApiKeys().firstOrNull()
        if (devApiKey != null) {
            runCatching { backendApi.getWalletBalance("Bearer $devApiKey", devApiKey) }.getOrNull()?.let { resp ->
                if (resp.isSuccessful) extractWalletBalanceFromJson(resp.body())?.let { return it }
            }
        }
        if (bearer != null) {
            runCatching { backendApi.getAuthProfile(bearer) }.getOrNull()?.let { resp ->
                if (resp.isSuccessful) extractWalletBalanceFromJson(resp.body())?.let { return it }
            }
            val supApi = supabaseApi
            val anonKey = SecretsConfig.supabaseAnonKey
            val supUid = db.getPref("supabase_uid")?.takeIf { it.isNotBlank() } ?: uid
            if (supApi != null && anonKey != null && supUid.isNotBlank()) {
                runCatching { supApi.getSupabaseWallets(anonKey, bearer, "eq.$supUid") }.getOrNull()?.let { resp ->
                    if (resp.isSuccessful) {
                        val first = resp.body()?.firstOrNull()?.let { runCatching { it.jsonObject }.getOrNull() }
                        extractWalletBalanceFromJson(first)?.let { return it }
                    }
                }
                runCatching { supApi.getSupabaseProfiles(anonKey, bearer, "eq.$supUid") }.getOrNull()?.let { resp ->
                    if (resp.isSuccessful) {
                        val first = resp.body()?.firstOrNull()?.let { runCatching { it.jsonObject }.getOrNull() }
                        extractWalletBalanceFromJson(first)?.let { return it }
                    }
                }
            }
        }
        return null
    }

    private suspend fun hydrateBackendUser(
        uid: String,
        email: String,
        fallbackName: String,
        fallbackPhone: String,
        bearer: String?,
        metadataBalanceHint: Double? = null
    ): UserProfile {
        var balance = metadataBalanceHint ?: db.getUserByEmail(email)?.walletBalance ?: 0.0
        var fullName = fallbackName
        var phone = fallbackPhone
        var role = UserRole.CUSTOMER
        var resolvedUid = uid

        runCatching { backendApi.getAuthProfileByUid(bearer, uid, uid) }.getOrNull()?.let { resp ->
            if (resp.isSuccessful) {
                val o = resp.body()?.obj("user", "data") ?: resp.body()
                if (o != null) {
                    o.str("uid", "id")?.let { resolvedUid = it }
                    o.str("fullName", "full_name", "name")?.let { fullName = it }
                    o.str("phoneNumber", "phone_number", "phone")?.let { phone = it }
                    extractWalletBalanceFromJson(resp.body())?.let { balance = it }
                    o.str("role")?.uppercase()?.let { r ->
                        role = runCatching { UserRole.valueOf(r) }.getOrDefault(UserRole.CUSTOMER)
                    }
                }
            }
        }
        if (bearer != null) {
            runCatching { backendApi.getAuthProfile(bearer) }.getOrNull()?.let { resp ->
                if (resp.isSuccessful) {
                    val o = resp.body()?.obj("user", "data") ?: resp.body()
                    if (o != null) {
                        o.str("fullName", "full_name", "name")?.let { fullName = it }
                        o.str("phone", "phoneNumber", "phone_number")?.let { phone = it }
                        extractWalletBalanceFromJson(resp.body())?.let { balance = it }
                        o.str("role")?.uppercase()?.let { r ->
                            role = runCatching { UserRole.valueOf(r) }.getOrDefault(UserRole.CUSTOMER)
                        }
                    }
                }
            }
        }
        fetchBestBackendBalance(bearer, resolvedUid)?.let { balance = it }

        val existing = db.getUserByUid(resolvedUid) ?: db.getUserByEmail(email)
        val profile = UserProfile(
            uid = resolvedUid,
            email = email,
            fullName = fullName,
            phoneNumber = phone,
            role = role,
            walletBalance = balance,
            referralCode = existing?.referralCode ?: "SML-${abs(resolvedUid.hashCode()).toString().take(6).padStart(6, '4')}",
            hasTransactionPin = existing?.hasTransactionPin ?: false,
            pinRequiredForTransactions = existing?.pinRequiredForTransactions ?: false,
            transactionPin = existing?.transactionPin.orEmpty()
        )
        if (existing == null || existing.uid != resolvedUid) {
            db.insertUser(profile, "")
        } else {
            db.updateUser(profile)
        }
        return profile
    }

    suspend fun register(
        fullName: String,
        email: String,
        phone: String,
        password: String
    ): Result<UserProfile> = withContext(Dispatchers.IO) {
        val cleanName = fullName.trim()
        val emailCheck = Formatters.validateEmail(email)
        if (cleanName.length < 3) return@withContext Result.failure(IllegalArgumentException("Enter your full legal name."))
        if (!emailCheck.valid) return@withContext Result.failure(IllegalArgumentException(emailCheck.error))
        val phoneCheck = Formatters.validateNigerianPhone(phone)
        if (!phoneCheck.valid) return@withContext Result.failure(IllegalArgumentException(phoneCheck.error))
        if (password.length < 6) return@withContext Result.failure(IllegalArgumentException("Password must be at least 6 characters."))

        val cleanEmail = emailCheck.formattedValue
        val cleanPhone = phoneCheck.formattedValue

        // 1. Check cloud database (Turso & Supabase) for existing email
        val emailExistsResp = runCatching {
            backendApi.checkEmailExists(EmailOnlyRequest(cleanEmail))
        }.getOrElse { ex ->
            return@withContext Result.failure(
                IllegalStateException("Unable to verify account details. Check your internet connection: ${ex.localizedMessage}")
            )
        }
        if (emailExistsResp.isSuccessful && emailExistsResp.body()?.bool("exists") == true) {
            return@withContext Result.failure(
                IllegalArgumentException("This email is already associated with another account. Sign in instead.")
            )
        }

        // 2. Check cloud database (Turso & Supabase) for existing phone number
        val phoneExistsResp = runCatching {
            backendApi.checkPhoneExists(PhoneOnlyRequest(phoneNumber = cleanPhone))
        }.getOrNull()
        if (phoneExistsResp != null && phoneExistsResp.isSuccessful && phoneExistsResp.body()?.bool("exists") == true) {
            return@withContext Result.failure(
                IllegalArgumentException("This phone number is already associated with another account. Change to another phone number.")
            )
        }

        // 3. Register account via backend (creates user in Turso & Supabase without email confirmation link)
        val expResp = runCatching {
            backendApi.registerExpress(
                ExpressRegisterRequest(
                    fullName = cleanName,
                    email = cleanEmail,
                    phoneNumber = cleanPhone,
                    phone = cleanPhone,
                    password = password
                )
            )
        }.getOrElse { ex ->
            return@withContext Result.failure(IllegalStateException("Network error: ${ex.localizedMessage}"))
        }

        if (expResp.isSuccessful) {
            val body = expResp.body() ?: JsonObject(emptyMap())
            val dataObj = body.obj("data") ?: body
            var activeToken = dataObj.str("token", "sessionToken", "accessToken", "access_token")
            val userObj = dataObj.obj("user") ?: body.obj("user") ?: dataObj
            var resolvedUid = userObj.str("uid", "id")
                ?: "USR-${UUID.randomUUID().toString().take(8).uppercase()}"

            // 4. Auto-login immediately (including Supabase Auth session & user sync without requiring email confirmation)
            val supApi = supabaseApi
            val anonKey = SecretsConfig.supabaseAnonKey
            if (supApi != null && anonKey != null) {
                var supSignIn = runCatching {
                    supApi.signInWithPassword(anonKey, SupabaseSignInRequest(cleanEmail, password))
                }.getOrNull()

                if (supSignIn != null && !supSignIn.isSuccessful) {
                    val errBody = parseErrorBody(supSignIn, "")
                    if (errBody.contains("not confirmed", ignoreCase = true) ||
                        errBody.contains("email_not_confirmed", ignoreCase = true)
                    ) {
                        runCatching { backendApi.verifyAccountNow(EmailOnlyRequest(cleanEmail)) }
                        supSignIn = runCatching {
                            supApi.signInWithPassword(anonKey, SupabaseSignInRequest(cleanEmail, password))
                        }.getOrNull()
                    }
                }

                if (supSignIn != null && supSignIn.isSuccessful) {
                    val supBody = supSignIn.body()
                    supBody?.accessToken?.takeIf { it.isNotBlank() }?.let { supToken ->
                        activeToken = supToken
                    }
                    supBody?.refreshToken?.takeIf { it.isNotBlank() }?.let { refreshTok ->
                        db.setPref("supabase_refresh_token", refreshTok)
                    }
                    supBody?.user?.id?.takeIf { it.isNotBlank() }?.let { supId ->
                        db.setPref("supabase_uid", supId)
                        val syncResp = runCatching {
                            backendApi.syncSupabaseUser(
                                activeToken?.let { "Bearer $it" },
                                SyncSupabaseUserRequest(
                                    id = supId,
                                    uid = supId,
                                    email = cleanEmail,
                                    fullName = cleanName,
                                    phoneNumber = cleanPhone,
                                    isVerified = true
                                )
                            )
                        }.getOrNull()
                        if (syncResp != null && syncResp.isSuccessful) {
                            syncResp.body()?.obj("user", "data")?.str("uid", "id")?.let { syncedUid ->
                                resolvedUid = syncedUid
                            }
                        }
                    }
                }
            }

            if (!activeToken.isNullOrBlank()) {
                db.setPref("backend_access_token", activeToken)
            }

            val profile = hydrateBackendUser(
                uid = resolvedUid,
                email = userObj.str("email") ?: cleanEmail,
                fallbackName = userObj.str("fullName", "full_name", "name") ?: cleanName,
                fallbackPhone = userObj.str("phoneNumber", "phone_number", "phone") ?: cleanPhone,
                bearer = activeToken?.let { "Bearer $it" },
                metadataBalanceHint = extractWalletBalanceFromJson(userObj)
            )
            sessionPasswordForBiometric = password
            loadUserSession(profile)
            syncCloudData()
            return@withContext Result.success(profile)
        }

        val rawErr = parseJsonResponseError(
            expResp,
            "Registration failed (${expResp.code()}). Please verify your details and try again."
        )
        val lowerErr = rawErr.lowercase()
        val friendlyErr = when {
            (lowerErr.contains("phone") || lowerErr.contains("mobile")) &&
                (lowerErr.contains("already") || lowerErr.contains("exist") || lowerErr.contains("linked") ||
                    lowerErr.contains("associated") || lowerErr.contains("taken") || lowerErr.contains("use") ||
                    lowerErr.contains("duplicate")) -> {
                "This phone number is already associated with another account. Change to another phone number."
            }
            expResp.code() == 409 || lowerErr.contains("email") &&
                (lowerErr.contains("already") || lowerErr.contains("exist") || lowerErr.contains("registered") ||
                    lowerErr.contains("associated") || lowerErr.contains("taken") || lowerErr.contains("use") ||
                    lowerErr.contains("duplicate")) ||
                lowerErr.contains("user already registered") ||
                lowerErr.contains("account already exists") -> {
                "This email is already associated with another account. Sign in instead."
            }
            else -> rawErr
        }
        Result.failure(IllegalArgumentException(friendlyErr))
    }

    suspend fun requestPasswordResetOtp(email: String): Result<String> = withContext(Dispatchers.IO) {
        val emailCheck = Formatters.validateEmail(email)
        if (!emailCheck.valid) return@withContext Result.failure(IllegalArgumentException(emailCheck.error))
        val cleanEmail = emailCheck.formattedValue

        // 1. Check account existence across Turso & Supabase via backend
        val existsResp = runCatching {
            backendApi.checkEmailExists(EmailOnlyRequest(cleanEmail))
        }.getOrNull()
        if (existsResp != null && existsResp.isSuccessful) {
            val exists = existsResp.body()?.bool("exists")
            if (exists == false) {
                return@withContext Result.failure(
                    IllegalArgumentException("No account found for $cleanEmail. Please verify the email or create an account.")
                )
            }
        }

        // 2. Request 6-digit OTP via /api/auth/forgot-password
        val forgotResp = runCatching {
            backendApi.forgotPassword(ForgotPasswordRequest(email = cleanEmail))
        }.getOrElse { ex ->
            // Fallback to Supabase /auth/v1/recover if Express network call failed
            val supApi = supabaseApi
            val anonKey = SecretsConfig.supabaseAnonKey
            if (supApi != null && anonKey != null) {
                val supResp = runCatching {
                    supApi.recoverPassword(anonKey, SupabaseRecoverRequest(cleanEmail))
                }.getOrNull()
                if (supResp != null && supResp.isSuccessful) {
                    return@withContext Result.success(
                        "A 6-digit verification code (OTP) has been sent to $cleanEmail. Check your inbox and spam folder."
                    )
                }
            }
            return@withContext Result.failure(
                IllegalStateException("Unable to reach recovery service: ${ex.localizedMessage}")
            )
        }

        if (forgotResp.isSuccessful && forgotResp.body()?.bool("success") != false) {
            return@withContext Result.success(
                "A 6-digit verification code (OTP) has been sent to $cleanEmail. Check your inbox and spam folder."
            )
        }

        val errMsg = parseJsonResponseError(forgotResp, "Unable to send OTP verification code.")
        if (forgotResp.code() == 404 || errMsg.contains("not found", ignoreCase = true) || errMsg.contains("not registered", ignoreCase = true)) {
            return@withContext Result.failure(
                IllegalArgumentException("No account found for $cleanEmail. Please verify the email or create an account.")
            )
        }
        Result.failure(IllegalArgumentException(errMsg))
    }

    suspend fun verifyOtpAndResetPassword(
        email: String,
        otpCode: String,
        newPassword: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val emailCheck = Formatters.validateEmail(email)
        if (!emailCheck.valid) return@withContext Result.failure(IllegalArgumentException(emailCheck.error))
        val cleanEmail = emailCheck.formattedValue
        val otpCheck = Formatters.validateOtp(otpCode)
        if (!otpCheck.valid) {
            return@withContext Result.failure(IllegalArgumentException(otpCheck.error))
        }
        val rawOtp = otpCheck.formattedValue
        val cleanOtp = otpCheck.formattedValue
        if (newPassword.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }

        // 1. If 6-digit OTP & Supabase is available, verify OTP with Supabase GoTrue and update Supabase password too
        var supabaseUpdated = false
        val supApi = supabaseApi
        val anonKey = SecretsConfig.supabaseAnonKey
        if (cleanOtp.matches(Regex("^\\d{6}$")) && supApi != null && anonKey != null) {
            val verifyResp = runCatching {
                supApi.verifyOtp(anonKey, SupabaseVerifyOtpRequest(type = "recovery", email = cleanEmail, token = cleanOtp))
            }.getOrNull()
            val recoveryToken = if (verifyResp != null && verifyResp.isSuccessful) verifyResp.body()?.accessToken else null
            if (!recoveryToken.isNullOrBlank()) {
                val updResp = runCatching {
                    supApi.updateUser(anonKey, "Bearer $recoveryToken", SupabaseUpdateUserRequest(newPassword))
                }.getOrNull()
                if (updResp != null && updResp.isSuccessful) {
                    supabaseUpdated = true
                }
            }
        }

        // 2. Verify OTP and update password in Turso/Express backend
        val resetResp = runCatching {
            backendApi.resetPasswordWithOtp(
                ResetPasswordOtpRequest(
                    token = cleanOtp,
                    code = cleanOtp,
                    rawCode = rawOtp,
                    password = newPassword,
                    newPassword = newPassword,
                    email = cleanEmail
                )
            )
        }.getOrElse { ex ->
            if (supabaseUpdated) {
                db.updatePasswordByEmail(cleanEmail, newPassword)
                return@withContext Result.success("Password updated successfully. You can now sign in.")
            }
            return@withContext Result.failure(IllegalStateException("Network error: ${ex.localizedMessage}"))
        }

        if (resetResp.isSuccessful && resetResp.body()?.bool("success") != false) {
            db.updatePasswordByEmail(cleanEmail, newPassword)
            if (_biometricEnabled.value && _biometricSavedEmail.value == cleanEmail) {
                saveBiometricCredentials(cleanEmail, newPassword)
            }
            val msg = resetResp.body()?.str("message")
                ?: "Your password has been reset successfully. You can now sign in with your new password."
            return@withContext Result.success(msg)
        }

        if (supabaseUpdated) {
            db.updatePasswordByEmail(cleanEmail, newPassword)
            if (_biometricEnabled.value && _biometricSavedEmail.value == cleanEmail) {
                saveBiometricCredentials(cleanEmail, newPassword)
            }
            return@withContext Result.success("Password updated successfully. You can now sign in.")
        }

        val errMsg = parseJsonResponseError(resetResp, "Invalid or expired OTP code. Please check the code or request a new one.")
        Result.failure(IllegalArgumentException(errMsg))
    }

    fun signOut() {
        db.setPref("active_user_uid", null)
        db.setPref("backend_access_token", null)
        db.setPref("supabase_refresh_token", null)
        db.setPref("supabase_uid", null)
        db.setPref("smartlink_live_api_key", null)
        NetworkModule.clearSessionCookies()
        sessionPasswordForBiometric = null
        cachedLiveVirtualAccount = null
        _currentUser.value = null
        refreshUserCollections(null)
        updateCloudSyncSessionFlag()
    }

    fun getVirtualAccount(user: UserProfile): VirtualAccountInfo {
        cachedLiveVirtualAccount?.let { return it }
        val hash = abs(user.uid.hashCode()).toString().padStart(10, '7').take(10)
        val acct = "90$hash".take(10)
        return VirtualAccountInfo(
            bankName = "PalmPay",
            accountNumber = acct,
            accountName = "SMARTLINK / ${user.fullName.uppercase()}",
            providerName = "PalmPay Virtual Banking",
            reference = "SL-${user.uid}"
        )
    }

    suspend fun fundWallet(amount: Double, channel: String): Result<WalletTransaction> = withContext(Dispatchers.IO) {
        val user = _currentUser.value ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
        if (amount < 100.0) return@withContext Result.failure(IllegalArgumentException("Minimum funding amount is ₦100."))

        if (isLiveSessionActive()) {
            return@withContext Result.failure(
                IllegalStateException("For live accounts, transfer to your dedicated ${getVirtualAccount(user).bankName} NUBAN (${getVirtualAccount(user).accountNumber}) and tap Refresh/Sync to verify settlement.")
            )
        }

        val before = user.walletBalance
        val after = before + amount
        val updatedUser = user.copy(walletBalance = after)
        db.updateUser(updatedUser)

        val tx = WalletTransaction(
            id = "TXN-${UUID.randomUUID().toString().take(8).uppercase()}",
            userId = user.uid,
            reference = "SL-FND-${(100000..999999).random()}",
            type = TransactionType.WALLET_FUNDING,
            serviceName = "Wallet Funding",
            description = "Credited ${Formatters.formatNaira(amount, true)} via $channel",
            amount = amount,
            balanceBefore = before,
            balanceAfter = after,
            status = TransactionStatus.SUCCESS,
            recipientDetails = channel,
            portal = channel.uppercase().replace(" ", "_")
        )
        db.insertTransaction(tx)
        loadUserSession(updatedUser)
        Result.success(tx)
    }

    suspend fun fetchLiveBillPlans(
        category: BillCategoryType,
        providerCode: String
    ): List<BillPlan> = withContext(Dispatchers.IO) {
        val resp = runCatching {
            providerApi.getLiveBillPlans(provider = providerCode.uppercase(), category = category.name)
        }.getOrNull()
        val arr = if (resp != null && resp.isSuccessful) {
            extractArrayFromJson(resp.body(), "plans", "data", "items")
        } else null
        if (arr == null || arr.isEmpty()) {
            return@withContext CatalogData.billPlans.filter {
                it.category == category && it.providerCode.equals(providerCode, ignoreCase = true)
            }
        }
        val mapped = arr.mapNotNull { elem ->
            val o = runCatching { elem.jsonObject }.getOrNull() ?: return@mapNotNull null
            val id = o.str("planCode", "providerPlanId", "id") ?: return@mapNotNull null
            val name = o.str("planName", "name", "title") ?: return@mapNotNull null
            val amount = o.dbl("amount", "price", "sellingPrice") ?: return@mapNotNull null
            val dType = (o.str("dataType", "type", "networkType") ?: if (category == BillCategoryType.CABLE_TV) "BOUQUET" else "DIRECT").uppercase()
            val validity = o.str("validity", "duration") ?: "30 Days"
            BillPlan(
                id = id,
                providerCode = (o.str("providerCode", "provider") ?: providerCode).uppercase(),
                planName = name,
                dataType = dType,
                validity = validity,
                amount = amount,
                category = category
            )
        }
        mapped.distinctBy { it.id }.ifEmpty {
            CatalogData.billPlans.filter {
                it.category == category && it.providerCode.equals(providerCode, ignoreCase = true)
            }
        }
    }

    suspend fun validateCustomer(
        category: BillCategoryType,
        provider: BillProvider,
        customerId: String
    ): CustomerValidationInfo = withContext(Dispatchers.IO) {
        val clean = customerId.trim()
        val idCheck = Formatters.validateBillCustomerId(category, clean)
        if (!idCheck.valid) {
            return@withContext CustomerValidationInfo(
                valid = false,
                errorMessage = idCheck.error
            )
        }

        val user = _currentUser.value
        val sessionBearer = sessionBearerToken()

        if ((category == BillCategoryType.ELECTRICITY || category == BillCategoryType.CABLE_TV)) {
            // 1. Primary Render server user endpoint: POST /api/bills/validate-customer
            val directResp = runCatching {
                providerApi.validateBillCustomer(
                    bearer = sessionBearer,
                    userIdHeader = user?.uid,
                    body = BillsValidateCustomerRequest(
                        category = category.name,
                        providerCode = provider.code,
                        customerId = clean,
                        meterType = if (category == BillCategoryType.ELECTRICITY) "PREPAID" else null
                    )
                )
            }.getOrNull()

            if (directResp != null && directResp.code() != 404) {
                val body = directResp.body()
                if (directResp.isSuccessful && body?.bool("valid") != false) {
                    val data = body?.obj("data") ?: body
                    val name = data?.str("customerName", "customer_name", "name")
                    if (!name.isNullOrBlank()) {
                        return@withContext CustomerValidationInfo(
                            valid = true,
                            customerName = name,
                            customerAddress = data.str("customerAddress", "address") ?: provider.name,
                            accountStatus = data.str("status", "accountStatus") ?: "ACTIVE"
                        )
                    }
                }
                if (directResp.code() != 401 && directResp.code() != 403) {
                    return@withContext CustomerValidationInfo(
                        valid = false,
                        errorMessage = parseJsonResponseError(directResp, "Customer validation failed (${directResp.code()}).")
                    )
                }
            }

            // 2. Fallback to /api/v1/bills/*/verify only if explicit Developer API key exists or /api/bills/validate-customer wasn't mounted
            val devApiKey = candidateDeveloperApiKeys().firstOrNull()
            if (devApiKey != null) {
                val resp = runCatching {
                    when (category) {
                        BillCategoryType.ELECTRICITY -> providerApi.verifyElectricityMeter(
                            bearer = "Bearer $devApiKey",
                            body = ElectricityVerifyApiRequest(disco = provider.code, meterNumber = clean, userId = user?.uid),
                            apiKeyHeader = devApiKey,
                            userIdHeader = user?.uid
                        )
                        BillCategoryType.CABLE_TV -> providerApi.verifyCableSmartcard(
                            bearer = "Bearer $devApiKey",
                            body = CableVerifyApiRequest(provider = provider.code, smartcardNumber = clean, userId = user?.uid),
                            apiKeyHeader = devApiKey,
                            userIdHeader = user?.uid
                        )
                        else -> null
                    }
                }.getOrNull()
                if (resp != null && resp.isSuccessful) {
                    val data = resp.body()?.obj("data") ?: resp.body()
                    return@withContext CustomerValidationInfo(
                        valid = true,
                        customerName = data?.str("customerName", "customer_name", "name") ?: "Verified Customer",
                        customerAddress = data?.str("customerAddress", "address") ?: provider.name,
                        accountStatus = data?.str("status", "accountStatus") ?: "ACTIVE"
                    )
                }
            }
        }

        val names = listOf("ABUBAKAR MUHAMMAD", "CHINEDU OKAFOR", "FATIMA YUSUF", "ADEBAYO OGUNLEYE", "AISHA USMAN")
        val idx = abs(clean.hashCode()) % names.size
        CustomerValidationInfo(
            valid = true,
            customerName = names[idx],
            customerAddress = "Plot ${10 + (idx * 4)}, Abuja / Lagos Service Zone (${provider.code})",
            accountStatus = "ACTIVE"
        )
    }

    suspend fun executeBillPayment(
        category: BillCategoryType,
        provider: BillProvider,
        plan: BillPlan?,
        customerId: String,
        amount: Double,
        meterType: String?,
        pinInput: String?
    ): Result<WalletTransaction> = withContext(Dispatchers.IO) {
        val user = _currentUser.value ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        if (user.pinRequiredForTransactions && user.hasTransactionPin) {
            val pinCheck = Formatters.validatePin(pinInput.orEmpty())
            if (!pinCheck.valid) {
                return@withContext Result.failure(IllegalArgumentException(pinCheck.error))
            }
            if (user.transactionPin != pinCheck.formattedValue) {
                return@withContext Result.failure(IllegalArgumentException("Incorrect 4-digit Transaction PIN."))
            }
        }
        if (amount <= 0.0) return@withContext Result.failure(IllegalArgumentException("Enter a valid amount greater than ₦0."))

        val idCheck = Formatters.validateBillCustomerId(category, customerId)
        if (!idCheck.valid) {
            return@withContext Result.failure(IllegalArgumentException(idCheck.error))
        }

        val charge = if (category == BillCategoryType.ELECTRICITY || category == BillCategoryType.CABLE_TV) 100.0 else 0.0
        val total = amount + charge
        val txType = when (category) {
            BillCategoryType.DATA -> TransactionType.VTU_DATA
            BillCategoryType.ELECTRICITY -> TransactionType.UTILITY_ELECTRICITY
            BillCategoryType.CABLE_TV -> TransactionType.CABLE_TV
            BillCategoryType.EDUCATION -> TransactionType.EDUCATION_PIN
        }
        val title = plan?.planName ?: "${provider.name} ${category.label}"

        refreshSupabaseSessionIfPossible()
        val sessionBearer = sessionBearerToken()

        if (isLiveSessionActive()) {
            val cleanCustomer = customerId.trim()
            var networkErr: Throwable? = null
            var resp: Response<JsonObject>? = null

            // 1. Primary Render server user endpoint: POST /api/bills/pay (uses Bigisub/VTU keys on smartlinkng.com.ng)
            if (sessionBearer != null) {
                try {
                    resp = providerApi.payBillEngine(
                        bearer = sessionBearer,
                        userIdHeader = user.uid,
                        body = BillsPayApiRequest(
                            userId = user.uid,
                            category = category.name,
                            providerCode = provider.code,
                            providerName = provider.name,
                            customerId = cleanCustomer,
                            customerName = user.fullName,
                            amount = amount,
                            charge = charge,
                            meterType = if (category == BillCategoryType.ELECTRICITY) (meterType ?: "PREPAID") else null,
                            planId = plan?.id,
                            planName = plan?.planName,
                            phoneNumber = if (category == BillCategoryType.DATA) cleanCustomer else user.phoneNumber,
                            network = provider.code
                        )
                    )
                } catch (ex: Exception) {
                    networkErr = ex
                }

                // 1b. Secondary Render internal routes (/api/services/vtu, /api/services/bill, /api/services/education) if /api/bills/pay is 404
                if (resp != null && resp.code() == 404) {
                    val altResp = runCatching {
                        when (category) {
                            BillCategoryType.DATA -> providerApi.purchaseServicesVtu(
                                bearer = sessionBearer,
                                userIdHeader = user.uid,
                                body = ServicesVtuApiRequest(
                                    userId = user.uid,
                                    type = "DATA",
                                    provider = provider.code,
                                    phoneNumber = cleanCustomer,
                                    amount = amount,
                                    extra = plan?.planName ?: "1GB SME"
                                )
                            )
                            BillCategoryType.ELECTRICITY -> providerApi.purchaseServicesBill(
                                bearer = sessionBearer,
                                userIdHeader = user.uid,
                                body = ServicesBillApiRequest(
                                    userId = user.uid,
                                    category = "ELECTRICITY",
                                    provider = provider.code,
                                    customerId = cleanCustomer,
                                    meterType = meterType ?: "PREPAID",
                                    amount = amount,
                                    phoneNumber = user.phoneNumber
                                )
                            )
                            BillCategoryType.CABLE_TV -> providerApi.purchaseServicesBill(
                                bearer = sessionBearer,
                                userIdHeader = user.uid,
                                body = ServicesBillApiRequest(
                                    userId = user.uid,
                                    category = "CABLE_TV",
                                    provider = provider.code,
                                    customerId = cleanCustomer,
                                    plan = plan?.id ?: plan?.planName,
                                    amount = amount,
                                    phoneNumber = user.phoneNumber
                                )
                            )
                            BillCategoryType.EDUCATION -> providerApi.purchaseServicesEducation(
                                bearer = sessionBearer,
                                userIdHeader = user.uid,
                                body = ServicesEducationApiRequest(
                                    userId = user.uid,
                                    cardType = provider.code,
                                    quantity = 1,
                                    amount = amount,
                                    profileCode = cleanCustomer,
                                    phoneNumber = user.phoneNumber
                                )
                            )
                        }
                    }.getOrNull()
                    if (altResp != null && altResp.code() != 404) {
                        resp = altResp
                    }
                }
            }

            // 2. Fallback to /api/v1/* only if user explicitly has a Developer API key AND internal route wasn't mounted
            val devApiKey = candidateDeveloperApiKeys().firstOrNull()
            if ((resp == null || resp.code() == 404 || resp.code() == 401 || resp.code() == 403) &&
                devApiKey != null &&
                (category == BillCategoryType.DATA || category == BillCategoryType.ELECTRICITY || category == BillCategoryType.CABLE_TV)
            ) {
                val idempotency = UUID.randomUUID().toString()
                val v1Resp = runCatching {
                    when (category) {
                        BillCategoryType.DATA -> providerApi.purchaseData(
                            bearer = "Bearer $devApiKey",
                            idempotencyKey = idempotency,
                            body = DataPurchaseApiRequest(
                                network = provider.code,
                                phone = cleanCustomer,
                                planId = plan?.id ?: "1",
                                userId = user.uid
                            ),
                            apiKeyHeader = devApiKey,
                            userIdHeader = user.uid
                        )
                        BillCategoryType.ELECTRICITY -> providerApi.payElectricity(
                            bearer = "Bearer $devApiKey",
                            idempotencyKey = idempotency,
                            body = ElectricityPayApiRequest(
                                disco = provider.code,
                                meterNumber = cleanCustomer,
                                meterType = meterType ?: "PREPAID",
                                amount = amount,
                                phone = user.phoneNumber,
                                userId = user.uid
                            ),
                            apiKeyHeader = devApiKey,
                            userIdHeader = user.uid
                        )
                        BillCategoryType.CABLE_TV -> providerApi.payCable(
                            bearer = "Bearer $devApiKey",
                            idempotencyKey = idempotency,
                            body = CablePayApiRequest(
                                provider = provider.code,
                                smartcardNumber = cleanCustomer,
                                packageCode = plan?.id ?: "default",
                                phone = user.phoneNumber,
                                userId = user.uid
                            ),
                            apiKeyHeader = devApiKey,
                            userIdHeader = user.uid
                        )
                        else -> null
                    }
                }.getOrNull()
                if (v1Resp != null) resp = v1Resp
            }

            if (resp == null && networkErr != null) {
                return@withContext Result.failure(IllegalStateException("Payment gateway network error: ${networkErr.localizedMessage}"))
            }

            if (resp != null && resp.isSuccessful && resp.body()?.bool("success") != false) {
                val body = resp.body()
                val data = body?.obj("data") ?: body
                val ref = body?.str("smartlinkReference", "reference", "transactionId")
                    ?: data?.str("smartlinkReference", "reference", "id")
                    ?: "SL-BILL-${(100000..999999).random()}"
                val token = data?.str("token", "stsToken", "pin", "providerReference")
                    ?: body?.str("token", "stsToken", "pin")
                    ?: ""
                val before = user.walletBalance
                val after = body?.deepDbl("balanceAfter", "walletBalance", "balance")
                    ?: fetchBestBackendBalance(sessionBearer, user.uid)
                    ?: (before - total).coerceAtLeast(0.0)
                val updatedUser = user.copy(walletBalance = after)
                db.updateUser(updatedUser)
                val tx = WalletTransaction(
                    id = body?.str("transactionId", "id") ?: data?.str("id") ?: "TXN-${UUID.randomUUID().toString().take(8).uppercase()}",
                    userId = user.uid,
                    reference = ref,
                    type = txType,
                    serviceName = title,
                    description = "$title for $cleanCustomer",
                    amount = amount,
                    fee = charge,
                    balanceBefore = before,
                    balanceAfter = after,
                    status = TransactionStatus.SUCCESS,
                    recipientDetails = cleanCustomer,
                    tokenOrPin = token,
                    portal = "SMARTLINK_RENDER_API"
                )
                db.insertTransaction(tx)
                loadUserSession(updatedUser)
                return@withContext Result.success(tx)
            } else if (resp != null) {
                val bodyErr = resp.body()?.str("errorMessage", "error", "message")
                val errMsg = bodyErr?.takeIf { it.isNotBlank() }
                    ?: parseJsonResponseError(resp, "Payment failed (${resp.code()}).")
                return@withContext Result.failure(IllegalStateException(errMsg))
            } else {
                return@withContext Result.failure(
                    IllegalStateException("Your SmartLink NG session has expired. Please sign out and sign in again to continue.")
                )
            }
        }

        // Local sandbox fallback
        if (user.walletBalance < total) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Insufficient wallet balance. Required ${Formatters.formatNaira(total, true)}, available ${Formatters.formatNaira(user.walletBalance, true)}."
                )
            )
        }

        val tokenOrPin = when (category) {
            BillCategoryType.ELECTRICITY -> {
                val p1 = (1000..9999).random()
                val p2 = (1000..9999).random()
                val p3 = (1000..9999).random()
                val p4 = (1000..9999).random()
                val p5 = (1000..9999).random()
                "$p1-$p2-$p3-$p4-$p5 (${String.format("%.1f", amount / 68.5)} kWh)"
            }
            BillCategoryType.EDUCATION -> {
                val pin = (100000000000L..999999999999L).random()
                val serial = "SML${(1000000..9999999).random()}"
                "PIN: $pin | Serial: $serial"
            }
            else -> ""
        }

        val before = user.walletBalance
        val after = before - total
        val updatedUser = user.copy(walletBalance = after)
        db.updateUser(updatedUser)

        val desc = buildString {
            append(title)
            append(" for ")
            append(customerId.trim())
            if (!meterType.isNullOrBlank()) append(" ($meterType)")
        }

        val tx = WalletTransaction(
            id = "TXN-${UUID.randomUUID().toString().take(8).uppercase()}",
            userId = user.uid,
            reference = "SL-BILL-${(100000..999999).random()}",
            type = txType,
            serviceName = title,
            description = desc,
            amount = amount,
            fee = charge,
            balanceBefore = before,
            balanceAfter = after,
            status = TransactionStatus.SUCCESS,
            recipientDetails = customerId.trim(),
            tokenOrPin = tokenOrPin,
            portal = "BILL_PAYMENT_ENGINE"
        )
        db.insertTransaction(tx)
        loadUserSession(updatedUser)
        Result.success(tx)
    }

    private enum class ProviderOutcomeKind {
        SUCCESS,
        INVALID_OR_NOT_FOUND,
        PROVIDER_UNREACHABLE,
        OTHER_ERROR
    }

    private data class ProviderAttemptResult(
        val kind: ProviderOutcomeKind,
        val body: JsonObject? = null,
        val errorObj: JsonObject? = null,
        val message: String = "",
        val httpCode: Int = 0
    )

    private fun parseErrorJsonObject(resp: Response<JsonObject>): JsonObject? {
        val raw = runCatching { resp.errorBody()?.string() }.getOrNull() ?: return null
        return runCatching { NetworkModule.json.parseToJsonElement(raw).jsonObject }.getOrNull()
    }

    private fun classifyVerificationResponse(
        resp: Response<JsonObject>?,
        exception: Throwable?
    ): ProviderAttemptResult {
        if (exception != null) {
            return ProviderAttemptResult(
                kind = ProviderOutcomeKind.PROVIDER_UNREACHABLE,
                message = exception.localizedMessage ?: "Provider unreachable"
            )
        }
        if (resp == null) {
            return ProviderAttemptResult(
                kind = ProviderOutcomeKind.PROVIDER_UNREACHABLE,
                message = "No response from verification provider."
            )
        }

        if (resp.isSuccessful) {
            val body = resp.body()
            val explicitFail = body?.bool("success") == false || body?.bool("found") == false
            if (!explicitFail) {
                return ProviderAttemptResult(
                    kind = ProviderOutcomeKind.SUCCESS,
                    body = body,
                    httpCode = resp.code()
                )
            }
            val msg = body?.str("error", "message", "msg", "statusMessage") ?: "Verification failed"
            val code = body?.str("code", "errorCode", "status")?.uppercase().orEmpty()
            return classifyErrorPayload(resp.code(), body, code, msg)
        }

        val errObj = parseErrorJsonObject(resp)
        val msg = errObj?.str("error", "message", "error_description", "msg")
            ?: "Verification failed (${resp.code()})"
        val code = errObj?.str("code", "errorCode", "status")?.uppercase().orEmpty()
        return classifyErrorPayload(resp.code(), errObj, code, msg)
    }

    private fun classifyErrorPayload(
        httpCode: Int,
        errObj: JsonObject?,
        errCode: String,
        rawMessage: String
    ): ProviderAttemptResult {
        val combined = "$errCode $rawMessage".lowercase()

        // Never failover or deduct ₦50 on user wallet/session issues
        if (httpCode == 401 || httpCode == 403) {
            return ProviderAttemptResult(ProviderOutcomeKind.OTHER_ERROR, errorObj = errObj, message = rawMessage, httpCode = httpCode)
        }
        if (httpCode == 402 || combined.contains("insufficient") || combined.contains("low balance")) {
            return ProviderAttemptResult(ProviderOutcomeKind.OTHER_ERROR, errorObj = errObj, message = rawMessage, httpCode = httpCode)
        }

        // Strict rule: Record not found or invalid ID MUST NOT contact second provider (Lumiid)
        val invalidMarkers = listOf(
            "not found",
            "no record",
            "record not found",
            "does not exist",
            "not exist",
            "invalid nin",
            "invalid bvn",
            "invalid id",
            "invalid number",
            "wrong nin",
            "wrong bvn",
            "no data",
            "data not found",
            "not registered",
            "unregistered",
            "candidate not found",
            "unable to locate",
            "non-existent"
        )
        val isInvalidCode = errCode in setOf("NOT_FOUND", "RECORD_NOT_FOUND", "INVALID_ID", "INVALID_NIN", "INVALID_BVN", "NO_RECORD")
        if (httpCode == 404 || isInvalidCode || invalidMarkers.any { combined.contains(it) }) {
            return ProviderAttemptResult(
                kind = ProviderOutcomeKind.INVALID_OR_NOT_FOUND,
                errorObj = errObj,
                message = rawMessage,
                httpCode = httpCode
            )
        }

        // Provider / network / gateway outage -> eligible for Identro -> Lumiid failover
        val outageMarkers = listOf(
            "identro",
            "lumiid",
            "unreachable",
            "unavailable",
            "timeout",
            "timed out",
            "gateway",
            "upstream",
            "econnrefused",
            "etimedout",
            "connection",
            "provider error",
            "provider failed",
            "service error",
            "temporarily",
            "maintenance",
            "bad gateway",
            "server error",
            "network error",
            "failed to fetch"
        )
        if (httpCode == 408 || httpCode == 429 || httpCode >= 500 || outageMarkers.any { combined.contains(it) }) {
            return ProviderAttemptResult(
                kind = ProviderOutcomeKind.PROVIDER_UNREACHABLE,
                errorObj = errObj,
                message = rawMessage,
                httpCode = httpCode
            )
        }

        if (httpCode == 400 || httpCode == 422) {
            return ProviderAttemptResult(
                kind = ProviderOutcomeKind.INVALID_OR_NOT_FOUND,
                errorObj = errObj,
                message = rawMessage,
                httpCode = httpCode
            )
        }

        return ProviderAttemptResult(
            kind = ProviderOutcomeKind.OTHER_ERROR,
            errorObj = errObj,
            message = rawMessage,
            httpCode = httpCode
        )
    }

    private fun isApiKeyAuthError(attempt: ProviderAttemptResult): Boolean {
        val msg = attempt.message.lowercase()
        return attempt.httpCode == 401 ||
            attempt.httpCode == 403 ||
            msg.contains("api key") ||
            msg.contains("apikey") ||
            msg.contains("revoked") ||
            msg.contains("developer portal") ||
            msg.contains("unauthorized")
    }

    private fun buildSessionOrProviderErrorMessage(rawServerMessage: String?): String {
        val detail = rawServerMessage?.takeIf { it.isNotBlank() }
        return if (detail != null && !detail.contains("developer portal", ignoreCase = true)) {
            "$detail. If your login session expired, sign out and sign back in."
        } else {
            "Unable to authenticate your SmartLink session. Please sign out and sign back in to reconnect."
        }
    }

    private suspend fun ensureOrProvisionLiveApiKey(userId: String, sessionBearer: String): String? {
        val resp = runCatching {
            providerApi.createDeveloperKey(
                bearer = sessionBearer,
                body = CreateApiKeyRequest(name = "SmartLink Android App", environment = "LIVE"),
                userIdHeader = userId
            )
        }.getOrNull()?.takeIf { it.isSuccessful }
            ?: runCatching {
                backendApi.createDeveloperKey(
                    bearer = sessionBearer,
                    body = CreateApiKeyRequest(name = "SmartLink Android App", environment = "LIVE"),
                    userIdHeader = userId
                )
            }.getOrNull()
            ?: return null
        if (!resp.isSuccessful) return null

        val root = resp.body()
        val data = root?.obj("data", "key", "apiKey", "result") ?: root
        val fullKey = data?.str("key", "secretKey", "apiKey", "liveKey", "token")
            ?: root?.str("key", "secretKey", "apiKey", "liveKey")
        if (fullKey.isNullOrBlank()) return null

        db.setPref("smartlink_live_api_key", fullKey)
        val devKey = DeveloperApiKey(
            id = data?.str("id") ?: "KEY-${UUID.randomUUID().toString().take(8).uppercase()}",
            userId = userId,
            name = data?.str("name") ?: "SmartLink Android App",
            prefix = fullKey.take(9),
            maskedKey = "${fullKey.take(9)}••••••••${fullKey.takeLast(4)}",
            environment = "LIVE"
        )
        db.insertApiKey(devKey)
        _currentUser.value?.let { refreshUserCollections(it) }
        return fullKey
    }

    private suspend fun callV1VerificationEndpoint(
        apiKey: String?,
        bearerHeader: String,
        userId: String,
        serviceType: VerificationType,
        cleanId: String,
        formatKey: String,
        providerName: String
    ): ProviderAttemptResult {
        val idempotency = UUID.randomUUID().toString()
        var thrown: Throwable? = null
        val resp = try {
            when (serviceType) {
                VerificationType.NIN -> providerApi.verifyNin(
                    bearer = bearerHeader,
                    idempotencyKey = idempotency,
                    body = NinVerifyApiRequest(
                        nin = cleanId,
                        generateSlip = true,
                        format = formatKey,
                        provider = providerName,
                        preferProvider = providerName,
                        noFailoverOnInvalid = true,
                        userId = userId
                    ),
                    userIdHeader = userId,
                    apiKeyHeader = apiKey
                )
                VerificationType.BVN, VerificationType.BVN_PHONE -> providerApi.verifyBvn(
                    bearer = bearerHeader,
                    idempotencyKey = idempotency,
                    body = BvnVerifyApiRequest(
                        bvn = cleanId,
                        generateSlip = true,
                        format = formatKey,
                        provider = providerName,
                        preferProvider = providerName,
                        noFailoverOnInvalid = true,
                        userId = userId
                    ),
                    userIdHeader = userId,
                    apiKeyHeader = apiKey
                )
                VerificationType.CAC -> providerApi.verifyCac(
                    bearer = bearerHeader,
                    idempotencyKey = idempotency,
                    body = CacVerifyApiRequest(rcNumber = cleanId, userId = userId),
                    userIdHeader = userId,
                    apiKeyHeader = apiKey
                )
                else -> null
            }
        } catch (ex: Exception) {
            thrown = ex
            null
        }
        return classifyVerificationResponse(resp, thrown)
    }

    private suspend fun callRenderEngineVerification(
        sessionBearer: String,
        userId: String,
        serviceType: VerificationType,
        cleanId: String,
        slipFormat: String,
        fee: Double,
        explicitProviderId: String?
    ): ProviderAttemptResult? {
        val isPremium = slipFormat.contains("Premium", ignoreCase = true)
        val isBvnCard = slipFormat.contains("Card", ignoreCase = true)
        val engineSlipType = when (serviceType) {
            VerificationType.BVN, VerificationType.BVN_PHONE -> if (isBvnCard) "BVN_CARD" else "BVN_SLIP_1"
            else -> if (isPremium) "NIN_PREMIUM_WHITE" else "NIN_REGULAR"
        }
        val shortSlipCode = when (engineSlipType) {
            "NIN_PREMIUM_WHITE" -> "PREMIUM"
            "NIN_REGULAR" -> "REGULAR"
            "BVN_CARD" -> "BVN_CARD"
            else -> "BVN_SLIP"
        }

        var thrown: Throwable? = null
        val resp = try {
            when (serviceType) {
                VerificationType.NIN -> {
                    val extra = buildJsonObject {
                        put("nin", cleanId)
                        put("id_number", cleanId)
                        put("idNumber", cleanId)
                        put("slipType", shortSlipCode)
                        put("consent", true)
                        if (!explicitProviderId.isNullOrBlank()) {
                            put("providerId", explicitProviderId)
                            put("preferredProvider", explicitProviderId)
                        }
                    }
                    providerApi.verifyIdentityEngine(
                        bearer = sessionBearer,
                        userIdHeader = userId,
                        body = VerifyEngineApiRequest(
                            userId = userId,
                            service = "NIN",
                            targetId = cleanId,
                            extraFields = extra,
                            fee = fee,
                            slipType = engineSlipType,
                            autoEmailToRegistered = false,
                            providerId = explicitProviderId,
                            preferredProvider = explicitProviderId
                        )
                    )
                }
                VerificationType.BVN, VerificationType.BVN_PHONE -> {
                    val extra = buildJsonObject {
                        if (serviceType == VerificationType.BVN) {
                            put("bvn", cleanId)
                            put("id_number", cleanId)
                            put("idNumber", cleanId)
                        } else {
                            put("phoneNumber", cleanId)
                            put("searchMethod", "BY_PHONE")
                        }
                        put("slipType", shortSlipCode)
                        put("consent", true)
                        if (!explicitProviderId.isNullOrBlank()) {
                            put("providerId", explicitProviderId)
                            put("preferredProvider", explicitProviderId)
                        }
                    }
                    providerApi.verifyIdentityEngine(
                        bearer = sessionBearer,
                        userIdHeader = userId,
                        body = VerifyEngineApiRequest(
                            userId = userId,
                            service = if (serviceType == VerificationType.BVN_PHONE) "BVN_PHONE" else "BVN",
                            targetId = cleanId,
                            extraFields = extra,
                            fee = fee,
                            slipType = engineSlipType,
                            autoEmailToRegistered = false,
                            providerId = explicitProviderId,
                            preferredProvider = explicitProviderId
                        )
                    )
                }
                VerificationType.CAC -> {
                    val verType = when {
                        cleanId.startsWith("BN", ignoreCase = true) -> "BN_NUMBER"
                        cleanId.startsWith("RC", ignoreCase = true) || cleanId.all { it.isDigit() } -> "RC_NUMBER"
                        else -> "BUSINESS_NAME"
                    }
                    providerApi.verifyCacService(
                        bearer = sessionBearer,
                        userIdHeader = userId,
                        body = CacServiceVerifyRequest(
                            userId = userId,
                            verificationType = verType,
                            registrationNumber = cleanId,
                            businessName = cleanId,
                            consent = true
                        )
                    )
                }
                else -> null
            }
        } catch (ex: Exception) {
            thrown = ex
            null
        }

        if (thrown != null) {
            return ProviderAttemptResult(
                kind = ProviderOutcomeKind.PROVIDER_UNREACHABLE,
                message = thrown.localizedMessage ?: "Unable to connect to ${SecretsConfig.displayProviderHost}"
            )
        }
        val r = resp ?: return null
        if (r.code() == 404) {
            val errObj = parseErrorJsonObject(r)
            val hasEngineErrorPayload = errObj?.str("errorCode", "friendlyMessage", "error") != null
            if (!hasEngineErrorPayload) {
                return null // Endpoint unmounted (e.g. custom backend without /api/verify/engine)
            }
            return classifyVerificationResponse(
                Response.error(404, okhttp3.ResponseBody.create(null, errObj.toString())),
                null
            )
        }
        return classifyVerificationResponse(r, null)
    }

    private suspend fun callVerificationProvider(
        userId: String,
        serviceType: VerificationType,
        cleanId: String,
        slipFormat: String,
        formatKey: String,
        fee: Double,
        providerName: String,
        explicitEngineProviderId: String?
    ): ProviderAttemptResult {
        val sessionBearer = sessionBearerToken()

        // 1. Primary path: Call smartlinkng.com.ng Render internal engine directly using Render's server-side env keys
        // (IDENTRO_API_KEY, LUMIID_API_KEY, etc.) and the logged-in user's session JWT + x-user-id.
        if (sessionBearer != null) {
            val engineAttempt = callRenderEngineVerification(
                sessionBearer = sessionBearer,
                userId = userId,
                serviceType = serviceType,
                cleanId = cleanId,
                slipFormat = slipFormat,
                fee = fee,
                explicitProviderId = explicitEngineProviderId
            )
            if (engineAttempt != null) {
                if (!isApiKeyAuthError(engineAttempt)) {
                    return engineAttempt
                }
            }
        }

        // 2. Fallback path: If user explicitly pasted a sk_live_ Developer API key (or Render engine returned 404 on a custom server), try /api/v1/*
        val keysToTry = candidateDeveloperApiKeys().toMutableList()
        var lastAuthAttempt: ProviderAttemptResult? = null
        for (apiKey in keysToTry) {
            val attempt = callV1VerificationEndpoint(
                apiKey = apiKey,
                bearerHeader = "Bearer $apiKey",
                userId = userId,
                serviceType = serviceType,
                cleanId = cleanId,
                formatKey = formatKey,
                providerName = providerName
            )
            if (!isApiKeyAuthError(attempt)) {
                return attempt
            }
            lastAuthAttempt = attempt
        }

        return ProviderAttemptResult(
            kind = ProviderOutcomeKind.OTHER_ERROR,
            errorObj = lastAuthAttempt?.errorObj,
            message = buildSessionOrProviderErrorMessage(lastAuthAttempt?.message),
            httpCode = lastAuthAttempt?.httpCode ?: 401
        )
    }

    private suspend fun applyInvalidIdFeeDeduction(
        user: UserProfile,
        bearer: String?,
        serviceType: VerificationType,
        cleanId: String,
        slipFormat: String,
        providerLabel: String,
        attempt: ProviderAttemptResult
    ) {
        val invalidFee = 50.0
        val before = user.walletBalance
        val backendErrBal = attempt.errorObj?.deepDbl("balanceAfter", "walletBalance", "balance")
        val liveBal = backendErrBal ?: fetchBestBackendBalance(bearer, user.uid)
        val after = when {
            liveBal != null && liveBal <= before - 1.0 -> liveBal.coerceAtLeast(0.0)
            else -> (before - invalidFee).coerceAtLeast(0.0)
        }
        val chargedAmount = (before - after).takeIf { it >= 1.0 } ?: invalidFee

        val updatedUser = user.copy(walletBalance = after)
        db.updateUser(updatedUser)

        val txType = when (serviceType) {
            VerificationType.BVN, VerificationType.BVN_PHONE -> TransactionType.BVN_VERIFICATION
            VerificationType.CAC -> TransactionType.CAC_VERIFICATION
            else -> TransactionType.NIN_VERIFICATION
        }
        val ref = attempt.errorObj?.str("reference", "ref") ?: "SML-NF-${(100000..999999).random()}"
        db.insertTransaction(
            WalletTransaction(
                id = "TXN-${UUID.randomUUID().toString().take(8).uppercase()}",
                userId = user.uid,
                reference = ref,
                type = txType,
                serviceName = "${serviceType.title} (Invalid ID Fee)",
                description = "₦50 lookup charge — No record found for ${Formatters.maskId(cleanId)} ($slipFormat)",
                amount = chargedAmount,
                fee = 0.0,
                balanceBefore = before,
                balanceAfter = after,
                status = TransactionStatus.FAILED,
                recipientDetails = Formatters.maskId(cleanId),
                tokenOrPin = "NO RECORD FOUND",
                portal = providerLabel.uppercase().replace(" ", "_")
            )
        )
        loadUserSession(updatedUser)
    }

    suspend fun executeVerification(
        serviceType: VerificationType,
        primaryInput: String,
        slipFormat: String,
        fee: Double,
        extraName: String = "",
        extraGender: String = "Male",
        extraDob: String = "15-04-1994",
        extraBank: String = ""
    ): Result<VerificationRecord> = withContext(Dispatchers.IO) {
        val user = _currentUser.value ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        if (serviceType == VerificationType.NIN_PHONE || serviceType == VerificationType.NIN_DEMOGRAPHY) {
            return@withContext Result.failure(IllegalStateException("${serviceType.title} is coming soon."))
        }
        val validation = Formatters.validateVerificationInput(serviceType, primaryInput)
        if (!validation.valid) {
            return@withContext Result.failure(IllegalArgumentException(validation.error))
        }
        val cleanId = validation.formattedValue

        if (user.walletBalance < fee) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Insufficient wallet balance. Required ${Formatters.formatNaira(fee)}, available ${Formatters.formatNaira(user.walletBalance)}."
                )
            )
        }

        refreshSupabaseSessionIfPossible()
        val sessionBearer = sessionBearerToken()
        if (sessionBearer == null && candidateDeveloperApiKeys().isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("Your SmartLink NG session has expired. Please sign out and sign in again to verify.")
            )
        }

        val formatKey = when {
            slipFormat.contains("Premium", true) -> "premium"
            slipFormat.contains("Regular", true) -> "regular"
            slipFormat.contains("Card", true) -> "bvn_card"
            else -> "bvn_slip"
        }

        val supportsFailover = serviceType == VerificationType.NIN ||
            serviceType == VerificationType.BVN ||
            serviceType == VerificationType.BVN_PHONE

        // 1. Primary attempt on Render engine (uses active provider / Identro first; nil explicitProviderId lets Render use its exact configured provider ID)
        val primaryAttempt = callVerificationProvider(
            userId = user.uid,
            serviceType = serviceType,
            cleanId = cleanId,
            slipFormat = slipFormat,
            formatKey = formatKey,
            fee = fee,
            providerName = if (supportsFailover) "identro" else "cac",
            explicitEngineProviderId = null
        )

        var resolvedProviderLabel = if (supportsFailover) "Identro" else "CAC Registry"
        var finalAttempt = primaryAttempt

        if (primaryAttempt.kind == ProviderOutcomeKind.INVALID_OR_NOT_FOUND) {
            // STRICT RULE: Do NOT contact second provider (Lumiid) when ID is invalid or record not found!
            if (serviceType == VerificationType.NIN || serviceType == VerificationType.BVN || serviceType == VerificationType.BVN_PHONE) {
                applyInvalidIdFeeDeduction(user, sessionBearer, serviceType, cleanId, slipFormat, "Identro", primaryAttempt)
                return@withContext Result.failure(
                    IllegalArgumentException(
                        "Invalid ${serviceType.name.replace("_", " ")} or record not found. A ₦50 lookup fee has been deducted from your wallet."
                    )
                )
            }
            return@withContext Result.failure(
                IllegalArgumentException(primaryAttempt.message.ifBlank { "Record not found or invalid ID." })
            )
        }

        if (primaryAttempt.kind == ProviderOutcomeKind.OTHER_ERROR) {
            return@withContext Result.failure(IllegalStateException(primaryAttempt.message))
        }

        // 2. Failover to Lumiid ONLY when primary provider failed / was unreachable
        if (primaryAttempt.kind == ProviderOutcomeKind.PROVIDER_UNREACHABLE && supportsFailover) {
            val backupAttempt = callVerificationProvider(
                userId = user.uid,
                serviceType = serviceType,
                cleanId = cleanId,
                slipFormat = slipFormat,
                formatKey = formatKey,
                fee = fee,
                providerName = "lumiid",
                explicitEngineProviderId = "lumiid"
            )
            finalAttempt = backupAttempt
            resolvedProviderLabel = "Lumiid (Failover)"

            when (backupAttempt.kind) {
                ProviderOutcomeKind.INVALID_OR_NOT_FOUND -> {
                    applyInvalidIdFeeDeduction(user, sessionBearer, serviceType, cleanId, slipFormat, "Lumiid", backupAttempt)
                    return@withContext Result.failure(
                        IllegalArgumentException(
                            "Invalid ${serviceType.name.replace("_", " ")} or record not found. A ₦50 lookup fee has been deducted from your wallet."
                        )
                    )
                }
                ProviderOutcomeKind.PROVIDER_UNREACHABLE -> {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Verification providers (Identro and Lumiid) are currently unreachable. No fee was deducted. Please try again shortly."
                        )
                    )
                }
                ProviderOutcomeKind.OTHER_ERROR -> {
                    return@withContext Result.failure(IllegalStateException(backupAttempt.message))
                }
                ProviderOutcomeKind.SUCCESS -> Unit
            }
        } else if (primaryAttempt.kind == ProviderOutcomeKind.PROVIDER_UNREACHABLE) {
            return@withContext Result.failure(
                IllegalStateException("Verification gateway is currently unreachable: ${primaryAttempt.message}")
            )
        }

        val body = finalAttempt.body
        val primaryData = body?.obj("data", "slipData", "slip_data", "verificationData", "verification_data", "result") ?: body
        val nestedEntity = primaryData?.obj("entity", "record", "ninData", "bvnData", "nin", "bvn", "bioData", "biodata", "holder", "applicant", "result", "raw")
        val data = nestedEntity ?: primaryData

        val fullName = data?.str("fullName", "full_name", "accountName", "companyName", "name")
            ?: primaryData?.str("fullName", "full_name", "accountName", "companyName", "name")
            ?: listOfNotNull(
                data?.str("surname", "lastname", "last_name") ?: primaryData?.str("surname", "lastname", "last_name"),
                data?.str("firstName", "firstname", "first_name") ?: primaryData?.str("firstName", "firstname", "first_name"),
                data?.str("middleName", "middlename", "middle_name") ?: primaryData?.str("middleName", "middlename", "middle_name")
            ).joinToString(" ").ifBlank { extraName.ifBlank { "Verified Identity Holder" } }

        val tracking = data?.str("trackingId", "tracking_id", "trackingNo")
            ?: primaryData?.str("trackingId", "tracking_id", "trackingNo")
            ?: "TRK-${(10000000..99999999).random()}"
        val ref = body?.str("reference")
            ?: primaryData?.str("reference")
            ?: data?.str("reference")
            ?: "SML-VER-${(100000..999999).random()}"

        val photoCandidate = extractPhotoCandidate(data)
            ?: extractPhotoCandidate(primaryData)
            ?: extractPhotoCandidate(body)
        val cleanPhoto = resolvePhotoToBase64(photoCandidate, sessionBearer)

        val before = user.walletBalance
        val after = body?.deepDbl("balanceAfter", "walletBalance", "balance")
            ?: fetchBestBackendBalance(sessionBearer, user.uid)
            ?: (before - fee).coerceAtLeast(0.0)
        val updatedUser = user.copy(walletBalance = after)
        db.updateUser(updatedUser)

        val resolvedProvider = data?.str("provider", "providerName", "gateway")
            ?: primaryData?.str("provider", "providerName", "gateway")
            ?: body?.str("provider", "providerName")
            ?: resolvedProviderLabel

        val record = VerificationRecord(
            id = data?.str("slipId", "slip_id", "id")
                ?: primaryData?.str("slipId", "slip_id", "id")
                ?: "VER-${UUID.randomUUID().toString().take(8).uppercase()}",
            userId = user.uid,
            serviceType = serviceType,
            serviceTitle = serviceType.title,
            reference = ref,
            trackingId = tracking,
            verifiedId = cleanId,
            maskedId = Formatters.maskId(cleanId),
            fullName = fullName.uppercase(),
            gender = data?.str("gender", "sex") ?: primaryData?.str("gender", "sex") ?: extraGender,
            dateOfBirth = data?.str("dateOfBirth", "birthdate", "dob", "date_of_birth")
                ?: primaryData?.str("dateOfBirth", "birthdate", "dob", "date_of_birth")
                ?: extraDob,
            phoneNumber = data?.str("phone", "phoneNumber", "phone_number", "telephoneno", "telephone")
                ?: primaryData?.str("phone", "phoneNumber", "phone_number", "telephoneno", "telephone")
                ?: "N/A",
            stateOfOrigin = data?.str("stateOfOrigin", "state_of_origin", "residence_state", "birthstate", "state")
                ?: primaryData?.str("stateOfOrigin", "state_of_origin", "residence_state", "birthstate", "state")
                ?: "FCT Abuja",
            lga = data?.str("lga", "residence_lga", "birthlga", "lgaOfOrigin")
                ?: primaryData?.str("lga", "residence_lga", "birthlga", "lgaOfOrigin")
                ?: "AMAC",
            address = data?.str("address", "residence_AdressLine1", "residence_address", "residentialAddress")
                ?: primaryData?.str("address", "residence_AdressLine1", "residence_address", "residentialAddress")
                ?: extraBank.ifBlank { "Verified Registry Address" },
            slipFormat = slipFormat,
            fee = fee,
            status = "SUCCESS",
            providerName = resolvedProvider,
            photoBase64 = cleanPhoto
        )
        db.insertVerification(record)
        recordVerificationTransaction(
            userId = user.uid,
            serviceType = serviceType,
            ref = ref,
            cleanId = cleanId,
            slipFormat = slipFormat,
            fee = fee,
            before = before,
            after = after,
            tracking = tracking,
            portal = resolvedProvider.uppercase().replace(" ", "_")
        )
        loadUserSession(updatedUser)
        Result.success(record)
    }

    private fun recordVerificationTransaction(
        userId: String,
        serviceType: VerificationType,
        ref: String,
        cleanId: String,
        slipFormat: String,
        fee: Double,
        before: Double,
        after: Double,
        tracking: String,
        portal: String
    ) {
        val txType = when (serviceType) {
            VerificationType.BVN, VerificationType.BVN_PHONE -> TransactionType.BVN_VERIFICATION
            VerificationType.CAC -> TransactionType.CAC_VERIFICATION
            else -> TransactionType.NIN_VERIFICATION
        }
        db.insertTransaction(
            WalletTransaction(
                id = "TXN-${UUID.randomUUID().toString().take(8).uppercase()}",
                userId = userId,
                reference = ref,
                type = txType,
                serviceName = serviceType.title,
                description = "${serviceType.title} (${Formatters.maskId(cleanId)}) • $slipFormat",
                amount = fee,
                balanceBefore = before,
                balanceAfter = after,
                status = TransactionStatus.SUCCESS,
                recipientDetails = Formatters.maskId(cleanId),
                tokenOrPin = tracking,
                portal = portal
            )
        )
    }

    private fun isValidPdfBytes(bytes: ByteArray?): Boolean {
        if (bytes == null || bytes.size < 8) return false
        return bytes[0] == '%'.code.toByte() &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
    }

    private fun extractPhotoCandidate(root: JsonElement?, depth: Int = 0): String? {
        if (root == null || depth > 5) return null
        val photoKeys = setOf(
            "photo", "photobase64", "photo_base64", "passport", "passportphoto", "passport_photo",
            "passporturl", "passport_url", "portrait", "image", "imagebase64", "image_base64",
            "photourl", "photo_url", "imageurl", "image_url", "photograph", "picture", "avatar",
            "headshot", "face", "facialimage", "facial_image", "biometricphoto", "biometric_photo",
            "base64image", "base64_image", "ninphoto", "nin_photo", "bvnphoto", "bvn_photo",
            "userphoto", "user_photo", "img", "photo_data", "photodata", "imagedata", "image_data"
        )
        when (root) {
            is JsonObject -> {
                for ((key, value) in root) {
                    if (key.lowercase() in photoKeys) {
                        when (value) {
                            is JsonPrimitive -> {
                                val text = value.contentOrNull?.trim().orEmpty()
                                if (text.isNotBlank() && !text.equals("null", ignoreCase = true)) {
                                    return text
                                }
                            }
                            is JsonObject -> {
                                val nested = value.str("base64", "data", "url", "uri", "src", "value", "image", "photo")
                                if (!nested.isNullOrBlank()) return nested
                            }
                            else -> Unit
                        }
                    }
                }
                for ((_, value) in root) {
                    if (value is JsonObject || value is JsonArray) {
                        val found = extractPhotoCandidate(value, depth + 1)
                        if (!found.isNullOrBlank()) return found
                    }
                }
            }
            is JsonArray -> {
                for (elem in root) {
                    val found = extractPhotoCandidate(elem, depth + 1)
                    if (!found.isNullOrBlank()) return found
                }
            }
            else -> Unit
        }
        return null
    }

    private fun normalizeBase64(raw: String): String {
        val stripped = raw.trim()
            .removeSurrounding("\"")
            .substringAfter("base64,", raw.trim().removeSurrounding("\""))
            .replace("\\s+".toRegex(), "")
            .replace('-', '+')
            .replace('_', '/')
        if (stripped.isEmpty()) return ""
        val rem = stripped.length % 4
        return if (rem == 0) stripped else stripped + "=".repeat(4 - rem)
    }

    private fun detectImageMimeType(rawBase64: String): String {
        return when {
            rawBase64.startsWith("iVBOR") -> "image/png"
            rawBase64.startsWith("UklGR") -> "image/webp"
            rawBase64.startsWith("R0lGOD") -> "image/gif"
            else -> "image/jpeg"
        }
    }

    private fun resolvePhotoToBase64(candidate: String?, sessionBearer: String?): String {
        val raw = candidate?.trim()?.removeSurrounding("\"").orEmpty()
        if (raw.isBlank() || raw.equals("null", ignoreCase = true)) return ""
        val isUrl = raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("https://", ignoreCase = true) ||
            raw.startsWith("/")
        if (isUrl) {
            val fullUrl = if (raw.startsWith("/")) {
                SecretsConfig.providerApiBaseUrl.trimEnd('/') + raw
            } else {
                raw
            }
            val downloadedBytes = runCatching {
                val reqBuilder = Request.Builder().url(fullUrl).get()
                if (!sessionBearer.isNullOrBlank() && fullUrl.startsWith(SecretsConfig.providerApiBaseUrl.trimEnd('/'), ignoreCase = true)) {
                    reqBuilder.header("Authorization", sessionBearer)
                }
                NetworkModule.httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (resp.isSuccessful) resp.body?.bytes() else null
                }
            }.getOrNull()
            if (downloadedBytes != null && downloadedBytes.isNotEmpty()) {
                return Base64.encodeToString(downloadedBytes, Base64.NO_WRAP)
            }
            return ""
        }
        return normalizeBase64(raw)
    }

    suspend fun fetchServerSlipPdfBytes(slipId: String): ByteArray? = withContext(Dispatchers.IO) {
        if (!isLiveSessionActive()) return@withContext null
        val user = _currentUser.value
        val sessionBearer = sessionBearerToken()
        val record = _verifications.value.firstOrNull { it.id == slipId }
            ?: user?.let { db.getVerificationsForUser(it.uid).firstOrNull { rec -> rec.id == slipId } }

        // 1. Primary Render slip endpoint: POST /api/slips/generate-overlay-pdf
        if (user != null && record != null && sessionBearer != null) {
            val isBvn = record.serviceType == VerificationType.BVN || record.serviceType == VerificationType.BVN_PHONE
            val slipTypeParam = when {
                isBvn && record.slipFormat.contains("Card", ignoreCase = true) -> "BVN_CARD"
                isBvn -> "BVN_SLIP"
                record.slipFormat.contains("Regular", ignoreCase = true) -> "NIN_REGULAR"
                else -> "NIN_PREMIUM_WHITE"
            }
            val rawPhoto = resolvePhotoToBase64(record.photoBase64, sessionBearer)
            val photoDataUri = if (rawPhoto.isNotBlank()) {
                val mime = detectImageMimeType(rawPhoto)
                "data:$mime;base64,$rawPhoto"
            } else {
                ""
            }
            val overlayResp = runCatching {
                providerApi.generateOverlaySlipPdf(
                    bearer = sessionBearer,
                    userIdHeader = user.uid,
                    body = SlipOverlayPdfRequest(
                        userId = user.uid,
                        slipId = record.id,
                        slipType = slipTypeParam,
                        serviceTitle = record.serviceTitle,
                        providerName = record.providerName,
                        reference = record.reference,
                        trackingId = record.trackingId,
                        fullName = record.fullName,
                        nin = if (!isBvn) record.verifiedId else "",
                        bvn = if (isBvn) record.verifiedId else "",
                        gender = record.gender,
                        dateOfBirth = record.dateOfBirth,
                        phoneNumber = record.phoneNumber,
                        stateOfOrigin = record.stateOfOrigin,
                        lga = record.lga,
                        address = record.address,
                        photo = photoDataUri,
                        photoBase64 = rawPhoto,
                        passport = rawPhoto,
                        image = photoDataUri,
                        portrait = photoDataUri
                    )
                )
            }.getOrNull()
            if (overlayResp != null && overlayResp.isSuccessful) {
                val contentType = overlayResp.headers()["content-type"]?.lowercase().orEmpty()
                if (!contentType.contains("html") && !contentType.contains("json")) {
                    val bytes = overlayResp.body()?.bytes()
                    if (isValidPdfBytes(bytes)) return@withContext bytes
                }
            }
        }

        // 2. Fallback GET endpoints
        val devApiKey = candidateDeveloperApiKeys().firstOrNull()
        if (devApiKey != null) {
            val v1Resp = runCatching {
                providerApi.downloadSlipPdf("Bearer $devApiKey", slipId, devApiKey)
            }.getOrNull()
            if (v1Resp != null && v1Resp.isSuccessful) {
                val bytes = v1Resp.body()?.bytes()
                if (isValidPdfBytes(bytes)) return@withContext bytes
            }
        }
        val bearer = sessionBearer ?: return@withContext null
        val sessionResp = runCatching {
            providerApi.downloadSlipPdfUserSession(bearer, slipId, user?.uid)
        }.getOrNull()
        if (sessionResp != null && sessionResp.isSuccessful) {
            val bytes = sessionResp.body()?.bytes()
            if (isValidPdfBytes(bytes)) return@withContext bytes
        }
        val jwtV1Resp = runCatching {
            providerApi.downloadSlipPdf(bearer, slipId, null)
        }.getOrNull() ?: return@withContext null
        if (!jwtV1Resp.isSuccessful) return@withContext null
        val bytes = jwtV1Resp.body()?.bytes()
        if (isValidPdfBytes(bytes)) bytes else null
    }

    suspend fun submitManualService(
        service: ServiceItem,
        fieldValues: Map<String, String>
    ): Result<CacFilingApplication> = withContext(Dispatchers.IO) {
        val user = _currentUser.value ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        val fee = service.price ?: 0.0
        val missing = service.fields.firstOrNull { it.required && fieldValues[it.name].isNullOrBlank() }
        if (missing != null) {
            return@withContext Result.failure(IllegalArgumentException("${missing.label} is required."))
        }
        service.fields.forEach { field ->
            val rawVal = fieldValues[field.name].orEmpty().trim()
            if (rawVal.isNotEmpty() || field.required) {
                when (field.type) {
                    com.example.model.FieldType.NUMBER -> {
                        val check = if (field.name.contains("bvn", ignoreCase = true) || field.label.contains("BVN", ignoreCase = true)) {
                            Formatters.validateBvn(rawVal)
                        } else {
                            Formatters.validateNin(rawVal)
                        }
                        if (!check.valid) return@withContext Result.failure(IllegalArgumentException("${field.label}: ${check.error}"))
                    }
                    com.example.model.FieldType.PHONE -> {
                        val check = Formatters.validateNigerianPhone(rawVal)
                        if (!check.valid) return@withContext Result.failure(IllegalArgumentException("${field.label}: ${check.error}"))
                    }
                    com.example.model.FieldType.EMAIL -> {
                        val check = Formatters.validateEmail(rawVal)
                        if (!check.valid) return@withContext Result.failure(IllegalArgumentException("${field.label}: ${check.error}"))
                    }
                    else -> Unit
                }
            }
        }

        val bearer = sessionBearerToken()
        var filingId = "FIL-${(100000..999999).random()}"
        if (isLiveSessionActive() && bearer != null) {
            val req = ManualServiceApiRequest(
                userId = user.uid,
                serviceId = service.id,
                serviceName = service.name,
                fee = fee,
                formData = fieldValues,
                fields = fieldValues
            )
            val resp = runCatching {
                backendApi.submitManualServicePrimary(bearer, req, user.uid)
            }.getOrNull()?.takeIf { it.code() != 404 }
                ?: runCatching {
                    backendApi.submitManualService(bearer, req, user.uid)
                }.getOrNull()
            if (resp != null && !resp.isSuccessful) {
                return@withContext Result.failure(IllegalStateException(parseJsonResponseError(resp, "Manual filing submission failed (${resp.code()}).")))
            }
            resp?.body()?.obj("data")?.str("id", "reference")?.let { filingId = it }
        } else if (fee > 0.0 && user.walletBalance < fee) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Insufficient wallet balance. Fee is ${Formatters.formatNaira(fee)}, available ${Formatters.formatNaira(user.walletBalance)}."
                )
            )
        }

        val before = user.walletBalance
        val after = if (fee > 0.0) (before - fee).coerceAtLeast(0.0) else before
        val updatedUser = if (fee > 0.0) user.copy(walletBalance = after) else user
        if (fee > 0.0) {
            db.updateUser(updatedUser)
        }

        val app = CacFilingApplication(
            id = filingId,
            userId = user.uid,
            serviceId = service.id,
            serviceName = service.name,
            proposedName1 = fieldValues["proposedName1"] ?: fieldValues["orgName"] ?: fieldValues["currentName"] ?: service.name,
            proposedName2 = fieldValues["proposedName2"] ?: fieldValues["projectType"] ?: fieldValues["newValue"] ?: "",
            natureOfBusiness = fieldValues["natureOfBusiness"] ?: fieldValues["scope"] ?: fieldValues["fieldToModify"] ?: service.category.label,
            applicantName = fieldValues["proprietorName"] ?: fieldValues["directorName"] ?: fieldValues["fullName"] ?: user.fullName,
            applicantPhone = fieldValues["proprietorPhone"] ?: fieldValues["directorPhone"] ?: fieldValues["contactPhone"] ?: fieldValues["phone"] ?: user.phoneNumber,
            fee = fee,
            status = "PENDING",
            comments = "Submitted successfully. Expected processing: ${service.processingTime}."
        )
        db.insertCacApplication(app)

        if (fee > 0.0) {
            val txType = when {
                service.id.startsWith("cac_") -> TransactionType.CAC_REGISTRATION
                service.id.startsWith("gov_") -> TransactionType.GOVERNMENT_SERVICE
                service.id.startsWith("ict_") -> TransactionType.ICT_CONSULTATION
                else -> TransactionType.NIN_VERIFICATION
            }

            db.insertTransaction(
                WalletTransaction(
                    id = "TXN-${UUID.randomUUID().toString().take(8).uppercase()}",
                    userId = user.uid,
                    reference = filingId,
                    type = txType,
                    serviceName = service.name,
                    description = "${service.name} (${app.proposedName1})",
                    amount = fee,
                    balanceBefore = before,
                    balanceAfter = after,
                    status = TransactionStatus.SUCCESS,
                    recipientDetails = app.applicantName,
                    portal = if (isLiveSessionActive()) "LIVE_MANUAL_DESK" else "MANUAL_DESK"
                )
            )
        }

        loadUserSession(updatedUser)
        Result.success(app)
    }

    fun updateSecurityProfile(
        newPhone: String? = null,
        newEmail: String? = null,
        newPassword: String? = null,
        newPin: String? = null,
        togglePinRequired: Boolean? = null
    ): Result<UserProfile> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not signed in."))
        var updated = user

        if (newPhone != null) {
            val check = Formatters.validateNigerianPhone(newPhone)
            if (!check.valid) return Result.failure(IllegalArgumentException(check.error))
            updated = updated.copy(phoneNumber = check.formattedValue)
        }
        if (newEmail != null) {
            val check = Formatters.validateEmail(newEmail)
            if (!check.valid) return Result.failure(IllegalArgumentException(check.error))
            updated = updated.copy(email = check.formattedValue)
        }
        if (newPassword != null && newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }
        if (newPin != null) {
            if (!newPin.matches(Regex("^\\d{4}$"))) {
                return Result.failure(IllegalArgumentException("Transaction PIN must be exactly 4 digits."))
            }
            updated = updated.copy(hasTransactionPin = true, transactionPin = newPin, pinRequiredForTransactions = true)
        }
        if (togglePinRequired != null) {
            if (togglePinRequired && !updated.hasTransactionPin) {
                return Result.failure(IllegalArgumentException("Set a 4-digit PIN first before enabling PIN protection."))
            }
            updated = updated.copy(pinRequiredForTransactions = togglePinRequired)
        }

        db.updateUser(updated, newPassword)
        if (newPassword != null) {
            sessionPasswordForBiometric = newPassword
            if (_biometricEnabled.value && _biometricSavedEmail.value.equals(user.email, ignoreCase = true)) {
                saveBiometricCredentials(updated.email, newPassword)
            }
        }
        loadUserSession(updated)
        return Result.success(updated)
    }

    fun saveExistingDeveloperApiKey(rawKey: String): Result<DeveloperApiKey> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not signed in."))
        val cleanKey = rawKey.trim()
        if (cleanKey.length < 12 || cleanKey.startsWith("eyJ") || cleanKey.contains(" ")) {
            return Result.failure(
                IllegalArgumentException("Enter a valid SmartLink Live API key from your Developer Portal (not a session token).")
            )
        }
        db.setPref("smartlink_live_api_key", cleanKey)
        val prefix = cleanKey.take(9)
        val key = DeveloperApiKey(
            id = "PORTAL-${UUID.randomUUID().toString().take(8).uppercase()}",
            userId = user.uid,
            name = "SmartLink Portal Live Key",
            prefix = prefix,
            maskedKey = "$prefix••••••••${cleanKey.takeLast(4)}",
            environment = "LIVE"
        )
        db.insertApiKey(key)
        refreshUserCollections(user)
        return Result.success(key)
    }

    suspend fun createDeveloperApiKey(name: String, env: String): Result<Pair<DeveloperApiKey, String>> = withContext(Dispatchers.IO) {
        val user = _currentUser.value ?: return@withContext Result.failure(IllegalStateException("Not signed in."))
        val cleanName = name.trim().ifEmpty { "SmartLink Integration Key" }
        val bearer = sessionBearerToken()
        if (isLiveSessionActive() && bearer != null) {
            val resp = runCatching {
                backendApi.createDeveloperKey(bearer, CreateApiKeyRequest(cleanName, env), user.uid)
            }.getOrNull()
            if (resp != null && resp.isSuccessful) {
                val root = resp.body()
                val data = root?.obj("data", "key", "apiKey", "result") ?: root
                val fullKey = data?.str("key", "secretKey", "apiKey", "liveKey", "token")
                    ?: root?.str("key", "secretKey", "apiKey", "liveKey")
                if (!fullKey.isNullOrBlank()) {
                    if (env.equals("LIVE", ignoreCase = true)) {
                        db.setPref("smartlink_live_api_key", fullKey)
                    }
                    val key = DeveloperApiKey(
                        id = data?.str("id") ?: "KEY-${UUID.randomUUID().toString().take(8).uppercase()}",
                        userId = user.uid,
                        name = cleanName,
                        prefix = fullKey.take(9),
                        maskedKey = "${fullKey.take(9)}••••••••${fullKey.takeLast(4)}",
                        environment = env
                    )
                    db.insertApiKey(key)
                    refreshUserCollections(user)
                    return@withContext Result.success(key to fullKey)
                }
            }
            val serverErr = if (resp != null) {
                parseJsonResponseError(resp, "Unable to generate API key on server (${resp.code()}).")
            } else {
                "Unable to reach SmartLink Developer Portal. Check your internet connection."
            }
            return@withContext Result.failure(
                IllegalStateException("$serverErr You can also paste an existing Live API key below.")
            )
        }

        Result.failure(
            IllegalStateException("Sign in to a live SmartLink account to generate or save a Developer API key.")
        )
    }

    suspend fun revokeDeveloperApiKey(keyId: String) = withContext(Dispatchers.IO) {
        val bearer = sessionBearerToken()
        if (isLiveSessionActive() && bearer != null) {
            runCatching { backendApi.revokeDeveloperKey(bearer, keyId, _currentUser.value?.uid) }
        }
        val existing = _apiKeys.value.firstOrNull { it.id == keyId }
        val savedLive = savedUserLiveApiKey()
        if (existing != null && savedLive != null && savedLive.startsWith(existing.prefix)) {
            db.setPref("smartlink_live_api_key", null)
        }
        db.deleteApiKey(keyId)
        refreshUserCollections()
    }

    fun updateCacApplicationStatus(appId: String, status: String) {
        val comment = if (status == "APPROVED") "Approved by SmartLink Compliance Desk" else "Requires additional documentation"
        db.updateCacStatus(appId, status, comment)
        refreshUserCollections()
    }

    private fun extractArrayFromJson(body: JsonElement?, vararg keys: String): JsonArray? {
        if (body == null) return null
        if (body is JsonArray) return body
        val obj = body as? JsonObject ?: return null
        for (k in keys) {
            (obj[k] as? JsonArray)?.let { return it }
        }
        val nested = obj.obj("data", "result", "payload")
        if (nested != null) {
            for (k in keys) {
                (nested[k] as? JsonArray)?.let { return it }
            }
        }
        return null
    }

    private fun parseTimestampMillis(o: JsonObject): Long {
        val numVal = o.dbl("createdAt", "created_at", "timestamp", "createdAtMs")
        if (numVal != null && numVal > 0.0) {
            val l = numVal.toLong()
            return if (l < 10_000_000_000L) l * 1000L else l
        }
        val strVal = o.str("createdAt", "created_at", "timestamp", "updatedAt", "updated_at")
            ?.trim()
            ?.takeIf { it.isNotEmpty() } ?: return System.currentTimeMillis()
        strVal.toLongOrNull()?.let { l ->
            return if (l < 10_000_000_000L) l * 1000L else l
        }
        val normalized = strVal.replace(Regex("\\.\\d+"), "")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss"
        )
        for (pattern in patterns) {
            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = runCatching { sdf.parse(normalized)?.time }.getOrNull()
            if (parsed != null) return parsed
        }
        return System.currentTimeMillis()
    }

    private fun mapBackendTxType(
        raw: String,
        serviceName: String = "",
        description: String = "",
        portal: String = "",
        sourceHint: String? = null,
        rawAmount: Double = 0.0
    ): TransactionType {
        val combined = "$raw $serviceName $description $portal".uppercase()
        val looksLikeDebit = raw.contains("DEBIT") || rawAmount < 0.0
        val looksLikeFunding = raw == "CREDIT" ||
            raw.contains("FUND") ||
            raw.contains("DEPOSIT") ||
            raw.contains("TOPUP") ||
            raw.contains("TOP_UP") ||
            raw.contains("INFLOW") ||
            raw.contains("VIRTUAL_ACCOUNT") ||
            raw.contains("BANK_TRANSFER") ||
            combined.contains("WALLET FUNDING") ||
            combined.contains("WALLET CREDIT") ||
            combined.contains("VIRTUAL ACCOUNT") ||
            combined.contains("PALMPAY") ||
            combined.contains("ASPFIY") ||
            combined.contains("BANK TRANSFER")

        return when {
            sourceHint == "WALLET_FUNDING" && !looksLikeDebit -> TransactionType.WALLET_FUNDING
            looksLikeFunding && !looksLikeDebit -> TransactionType.WALLET_FUNDING
            combined.contains("BVN") -> TransactionType.BVN_VERIFICATION
            combined.contains("CAC_REG") || combined.contains("BUSINESS NAME") -> TransactionType.CAC_REGISTRATION
            combined.contains("CAC") -> TransactionType.CAC_VERIFICATION
            combined.contains("TIN") -> TransactionType.TIN_VERIFICATION
            combined.contains("BANK") || combined.contains("NUBAN") -> TransactionType.BANK_VERIFICATION
            combined.contains("ELEC") || combined.contains("POWER") || combined.contains("DISCO") || combined.contains("METER") -> TransactionType.UTILITY_ELECTRICITY
            combined.contains("CABLE") || combined.contains("DSTV") || combined.contains("GOTV") || combined.contains("STARTIMES") || combined.contains("SHOWMAX") -> TransactionType.CABLE_TV
            combined.contains("EDU") || combined.contains("WAEC") || combined.contains("NECO") || combined.contains("JAMB") || combined.contains("NABTEB") -> TransactionType.EDUCATION_PIN
            combined.contains("BET") -> TransactionType.BETTING_TOPUP
            combined.contains("NET") || combined.contains("SPECTRANET") || combined.contains("SMILE") -> TransactionType.INTERNET_SUB
            combined.contains("DATA") || combined.contains("VTU") || combined.contains("AIRTIME") || combined.contains("SME") -> TransactionType.VTU_DATA
            combined.contains("NIN") || combined.contains("IDENTITY") || combined.contains("SLIP") -> TransactionType.NIN_VERIFICATION
            sourceHint == "VTU" -> TransactionType.VTU_DATA
            else -> TransactionType.NIN_VERIFICATION
        }
    }

    private fun parseErrorBody(resp: Response<*>, fallback: String): String {
        val raw = runCatching { resp.errorBody()?.string() }.getOrNull() ?: return fallback
        return runCatching {
            val elem = NetworkModule.json.parseToJsonElement(raw).jsonObject
            elem.str("error_description", "msg", "message", "error") ?: fallback
        }.getOrDefault(fallback)
    }

    private fun parseJsonResponseError(resp: Response<JsonObject>, fallback: String): String {
        val raw = runCatching { resp.errorBody()?.string() }.getOrNull() ?: return fallback
        return runCatching {
            val elem = NetworkModule.json.parseToJsonElement(raw).jsonObject
            elem.str("error", "message", "error_description", "msg") ?: fallback
        }.getOrDefault(fallback)
    }
}
