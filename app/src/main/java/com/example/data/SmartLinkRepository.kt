package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.model.ActivityEvent
import com.example.model.BillCategoryType
import com.example.model.BillPlan
import com.example.model.BillProvider
import com.example.model.CacFilingApplication
import com.example.model.CustomerValidationInfo
import com.example.model.ReconciliationOutcome
import com.example.model.ReconciliationReport
import com.example.model.ServiceItem
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.VerificationRecord
import com.example.model.VerificationType
import com.example.model.VirtualAccountInfo
import com.example.model.WalletTransaction
import com.example.network.AiChatHistoryTurnDto
import com.example.network.AiServerChatRequest
import com.example.network.BillsPayApiRequest
import com.example.network.BillsValidateCustomerRequest
import com.example.network.BvnVerifyApiRequest
import com.example.network.CablePayApiRequest
import com.example.network.CableVerifyApiRequest
import com.example.network.CacServiceVerifyRequest
import com.example.network.CacVerifyApiRequest
import com.example.network.CloudSyncState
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
import com.example.network.SecurityOtpRequest
import com.example.network.ServicesBillApiRequest
import com.example.network.ServicesEducationApiRequest
import com.example.network.ServicesVtuApiRequest
import com.example.network.SetTransactionPinOtpRequest
import com.example.network.SlipOverlayPdfRequest
import com.example.network.SmartLinkBackendApi
import com.example.network.SupabaseRecoverRequest
import com.example.network.SupabaseRefreshRequest
import com.example.network.SupabaseSignInRequest
import com.example.network.SupabaseUpdateUserRequest
import com.example.network.SupabaseVerifyOtpRequest
import com.example.network.SyncSupabaseUserRequest
import com.example.network.VerifyEngineApiRequest
import com.example.network.VerifyOtpRequest
import com.example.util.BiometricAuthHelper
import com.example.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.Request
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

class SmartLinkRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = SmartLinkDatabaseHelper(appContext)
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

    private val _sessionTimeoutMinutes = MutableStateFlow(DEFAULT_SESSION_TIMEOUT_MINUTES)
    val sessionTimeoutMinutes: StateFlow<Int> = _sessionTimeoutMinutes.asStateFlow()

    private val historyRetentionMillis = 24L * 60L * 60L * 1000L
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var sessionPasswordForBiometric: String? = null
    private var cachedLiveVirtualAccount: VirtualAccountInfo? = null
    private val missingSyncEndpoints = ConcurrentHashMap.newKeySet<String>()
    private val missingBillEndpoints = ConcurrentHashMap.newKeySet<String>()
    private val missingAuthEndpoints = ConcurrentHashMap.newKeySet<String>()
    private val billProvidersCache = ConcurrentHashMap<String, List<BillProvider>>()
    private val billPlansCache = ConcurrentHashMap<String, Pair<Long, List<BillPlan>>>()
    private val validatedCustomerCache = ConcurrentHashMap<String, Pair<Long, CustomerValidationInfo>>()

    @Volatile
    private var verifyEngineMissingOnBackend: Boolean = false

    @Volatile
    private var overlaySlipPdfMissingOnBackend: Boolean = false

    @Volatile
    private var downloadSlipPdfMissingOnBackend: Boolean = false

    @Volatile
    private var lastCatalogSyncMillis: Long = 0L

    @Volatile
    private var lastFullSyncMillis: Long = 0L

    @Volatile
    private var lastLocalPurgeMillis: Long = 0L

    @Volatile
    private var aiRouterCooldownUntilMillis: Long = 0L

    @Volatile
    private var syncInFlight: Boolean = false

    private val activeServiceTxCount = AtomicInteger(0)

    fun isServiceTransactionInFlight(): Boolean = activeServiceTxCount.get() > 0

    @Volatile
    private var lastActivityMillis: Long = 0L

    @Volatile
    private var lastPersistedActivityMillis: Long = 0L

    @Volatile
    private var startupSessionExpiredMessage: String? = null

    companion object {
        const val DEFAULT_SESSION_TIMEOUT_SECONDS = 420
        const val DEFAULT_SESSION_TIMEOUT_MINUTES = DEFAULT_SESSION_TIMEOUT_SECONDS / 60
        const val DEFAULT_SESSION_TIMEOUT_MILLIS = DEFAULT_SESSION_TIMEOUT_SECONDS * 1000L
        val SESSION_TIMEOUT_OPTIONS_MINUTES = listOf(1, 3, 5, 7, 10, 15, 30)
    }

    init {
        val savedCustomBackend = db.getPref("custom_backend_base_url")?.trim()?.takeIf { it.isNotBlank() }
        val providersOnly = db.getPref("custom_backend_providers_only") == "true"
        SecretsConfig.updateRuntimeBackend(savedCustomBackend, providersOnly)
        db.setPref("smartlink_live_api_key", null)

        val savedTimeout = (db.getPref("session_timeout_minutes")?.toIntOrNull() ?: DEFAULT_SESSION_TIMEOUT_MINUTES)
            .coerceIn(1, 30)
        _sessionTimeoutMinutes.value = savedTimeout

        val removedDemoUids = db.deleteDemoAccounts()
        _isDarkMode.value = db.getPref("dark_mode") == "true"
        refreshBiometricState()
        val savedUid = db.getPref("active_user_uid")
        if (!savedUid.isNullOrBlank()) {
            if (savedUid in removedDemoUids) {
                clearSessionPrefs()
            } else {
                val now = System.currentTimeMillis()
                val lastSavedActivity = db.getPref("last_activity_timestamp")?.toLongOrNull()
                val lastBackgroundTs = db.getPref("last_background_timestamp")?.toLongOrNull()
                val timeoutMs = savedTimeout * 60_000L
                val isTimedOut = (lastSavedActivity != null && now - lastSavedActivity >= timeoutMs) ||
                    (lastBackgroundTs != null && now - lastBackgroundTs >= timeoutMs)
                if (isTimedOut) {
                    clearSessionPrefs()
                    startupSessionExpiredMessage = "Session expired after $savedTimeout minute(s) (${savedTimeout * 60} seconds) of inactivity. Please sign in again."
                } else {
                    db.getUserByUid(savedUid)?.let { loadUserSession(it) }
                }
            }
        }
        updateCloudSyncSessionFlag()
    }

    private fun clearSessionPrefs() {
        db.setPref("active_user_uid", null)
        db.setPref("backend_access_token", null)
        db.setPref("supabase_refresh_token", null)
        db.setPref("supabase_uid", null)
        db.setPref("last_activity_timestamp", null)
        db.setPref("last_background_timestamp", null)
        NetworkModule.clearSessionCookies()
    }

    fun consumeStartupSessionExpiredMessage(): String? {
        val msg = startupSessionExpiredMessage
        startupSessionExpiredMessage = null
        return msg
    }

    fun setSessionTimeoutMinutes(minutes: Int) {
        val valid = if (minutes in SESSION_TIMEOUT_OPTIONS_MINUTES) minutes else minutes.coerceIn(1, 30)
        _sessionTimeoutMinutes.value = valid
        db.setPref("session_timeout_minutes", valid.toString())
        recordUserActivity(forcePersist = true)
    }

    fun recordUserActivity(forcePersist: Boolean = false) {
        if (_currentUser.value == null) return
        val now = System.currentTimeMillis()
        lastActivityMillis = now
        db.setPref("last_background_timestamp", null)
        if (forcePersist || now - lastPersistedActivityMillis >= 10_000L) {
            lastPersistedActivityMillis = now
            db.setPref("last_activity_timestamp", now.toString())
        }
    }

    fun persistActivityOnBackground() {
        if (_currentUser.value == null) return
        val now = System.currentTimeMillis()
        val activityTs = lastActivityMillis.takeIf { it > 0L } ?: now
        lastPersistedActivityMillis = activityTs
        db.setPref("last_activity_timestamp", activityTs.toString())
        db.setPref("last_background_timestamp", now.toString())
    }

    fun checkSessionTimeout(): String? {
        if (_currentUser.value == null) return null
        val now = System.currentTimeMillis()
        val timeoutMin = _sessionTimeoutMinutes.value
        val timeoutMs = timeoutMin * 60_000L
        val savedActivity = db.getPref("last_activity_timestamp")?.toLongOrNull() ?: 0L
        val latestActivity = maxOf(lastActivityMillis, savedActivity)
        val savedBackground = db.getPref("last_background_timestamp")?.toLongOrNull()

        val inactiveExpired = latestActivity > 0L && (now - latestActivity) >= timeoutMs
        val backgroundExpired = savedBackground != null && (now - savedBackground) >= timeoutMs
        if (inactiveExpired || backgroundExpired) {
            signOut()
            return "Session expired after $timeoutMin minute(s) (${timeoutMin * 60} seconds) of inactivity. Please sign in again."
        }
        return null
    }

    fun onForegroundResume(): String? {
        val expired = checkSessionTimeout()
        if (expired == null && _currentUser.value != null) {
            db.setPref("last_background_timestamp", null)
        }
        return expired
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

    private fun activeBearerToken(): String? = sessionBearerToken()

    private fun isLiveSessionActive(): Boolean {
        if (_currentUser.value == null) return false
        return !db.getPref("backend_access_token").isNullOrBlank() ||
            !db.getPref("active_user_uid").isNullOrBlank()
    }

    fun getCustomBackendUrl(): String = SecretsConfig.customBackendUrl.orEmpty()

    fun isCustomBackendProvidersOnly(): Boolean = SecretsConfig.useCustomUrlForProvidersOnly

    private fun resetEndpointDiscoveryCaches() {
        verifyEngineMissingOnBackend = false
        overlaySlipPdfMissingOnBackend = false
        downloadSlipPdfMissingOnBackend = false
        lastCatalogSyncMillis = 0L
        lastFullSyncMillis = 0L
        aiRouterCooldownUntilMillis = 0L
        missingSyncEndpoints.clear()
        missingBillEndpoints.clear()
        missingAuthEndpoints.clear()
        billProvidersCache.clear()
        billPlansCache.clear()
        validatedCustomerCache.clear()
    }

    suspend fun saveCustomBackendUrl(rawUrl: String?, providersOnly: Boolean): Result<CloudSyncState> = withContext(Dispatchers.IO) {
        val cleaned = rawUrl?.trim().orEmpty()
        if (cleaned.isEmpty()) {
            db.setPref("custom_backend_base_url", null)
            db.setPref("custom_backend_providers_only", "false")
            SecretsConfig.updateRuntimeBackend(null, false)
            cachedLiveVirtualAccount = null
            resetEndpointDiscoveryCaches()
            updateCloudSyncSessionFlag()
            return@withContext syncCloudData()
        }

        val normalized = SecretsConfig.normalizeBaseUrl(cleaned)
            ?: return@withContext Result.failure(IllegalArgumentException("Enter a valid server domain URL (e.g. https://smartlinkng.com.ng)."))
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
        resetEndpointDiscoveryCaches()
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
        lastActivityMillis = 0L
        lastPersistedActivityMillis = 0L
        db.setPref("last_background_timestamp", null)
        _currentUser.value = user
        db.setPref("active_user_uid", user.uid)
        recordUserActivity(forcePersist = true)
        refreshUserCollections(user)
        updateCloudSyncSessionFlag()
    }

    fun refreshUserCollections(user: UserProfile? = _currentUser.value) {
        if (user == null) {
            _transactions.value = emptyList()
            _verifications.value = emptyList()
            _cacApplications.value = emptyList()
            _activityEvents.value = emptyList()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastLocalPurgeMillis >= 60_000L) {
            lastLocalPurgeMillis = now
            db.deleteHistoryOlderThan(user.uid, cutoffMillis24h())
        }
        val isAdmin = user.role == UserRole.ADMIN || user.role == UserRole.SUPER_ADMIN || user.role == UserRole.STAFF
        _transactions.value = db.getTransactionsForUser(user.uid)
        _verifications.value = db.getVerificationsForUser(user.uid)
        _cacApplications.value = db.getCacApplicationsForUser(user.uid, includeAll = isAdmin)
        _activityEvents.value = db.getActivityEventsForUser(user.uid)
    }

    fun toggleDarkMode() {
        val next = !_isDarkMode.value
        _isDarkMode.value = next
        db.setPref("dark_mode", next.toString())
    }

    fun triggerBackgroundCloudSync() {
        backgroundScope.launch {
            syncCloudData(forceCatalog = false)
        }
    }

    private fun triggerBackgroundBalanceRefresh(userId: String, bearer: String?) {
        backgroundScope.launch {
            val liveBal = fetchBestBackendBalance(bearer, userId) ?: return@launch
            val current = _currentUser.value
            if (current != null && current.uid == userId && abs(current.walletBalance - liveBal) > 0.001) {
                val updated = current.copy(walletBalance = liveBal)
                db.updateUser(updated)
                _currentUser.value = updated
            }
        }
    }

    private fun isJwtExpiredOrExpiringSoon(jwt: String?, leewayMillis: Long = 90_000L): Boolean {
        val clean = jwt?.trim().orEmpty()
        if (clean.isEmpty()) return false
        val parts = clean.split(".")
        if (parts.size != 3) return false // Non-JWT opaque Express token
        return runCatching {
            val payloadBytes = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
            val obj = NetworkModule.json.parseToJsonElement(String(payloadBytes, Charsets.UTF_8)).jsonObject
            val expSec = obj["exp"]?.jsonPrimitive?.longOrNull ?: return@runCatching false
            (expSec * 1000L) <= (System.currentTimeMillis() + leewayMillis)
        }.getOrDefault(false)
    }

    private inline fun <T> trackSyncEndpoint(key: String, resp: Response<T>?): Response<T>? {
        if (resp != null && (resp.code() == 404 || resp.code() == 405)) {
            missingSyncEndpoints.add(key)
        }
        return resp
    }

    suspend fun syncCloudData(
        forceCatalog: Boolean = false,
        minIntervalMillis: Long = 0L,
        allowDuringServiceTx: Boolean = false
    ): Result<CloudSyncState> = withContext(Dispatchers.IO) {
        val checkNow = System.currentTimeMillis()
        if (!allowDuringServiceTx && activeServiceTxCount.get() > 0) {
            return@withContext Result.success(_cloudSyncState.value)
        }
        if (syncInFlight && !forceCatalog) {
            return@withContext Result.success(_cloudSyncState.value)
        }
        if (!forceCatalog && minIntervalMillis > 0L && lastFullSyncMillis > 0L && (checkNow - lastFullSyncMillis) < minIntervalMillis) {
            return@withContext Result.success(_cloudSyncState.value)
        }
        syncInFlight = true
        _cloudSyncState.value = _cloudSyncState.value.copy(isSyncing = true, lastError = null)
        try {
            val now = System.currentTimeMillis()
            val shouldFetchCatalog = forceCatalog ||
                lastCatalogSyncMillis == 0L ||
                (now - lastCatalogSyncMillis) >= 28_000L

            var serviceCount = _cloudSyncState.value.liveServicesCount
            val providersList = _cloudSyncState.value.providerStatuses.toMutableList()

            if (shouldFetchCatalog) {
                coroutineScope {
                    val settingsDef = async { runCatching { providerApi.getPublicSettings() }.getOrNull() }
                    val engineDef = async {
                        if ("engine_status" in missingSyncEndpoints) null
                        else trackSyncEndpoint("engine_status", runCatching {
                            providerApi.getProviderEngineStatus(sessionBearerToken(), _currentUser.value?.uid)
                        }.getOrNull())
                    }
                    val provStatusDef = async {
                        if ("providers_status" in missingSyncEndpoints) null
                        else trackSyncEndpoint("providers_status", runCatching { providerApi.getProvidersStatus() }.getOrNull())
                    }

                    val settingsResp = settingsDef.await()
                    if (settingsResp != null && settingsResp.isSuccessful) {
                        val catalog = settingsResp.body()?.get("servicesCatalog") as? JsonArray
                        if (catalog != null && catalog.isNotEmpty()) {
                            serviceCount = catalog.size
                        }
                    }
                    if (serviceCount == 0 && "services_catalog" !in missingSyncEndpoints) {
                        trackSyncEndpoint("services_catalog", runCatching { providerApi.getServicesCatalog() }.getOrNull())?.let { resp ->
                            if (resp.isSuccessful) {
                                val body = resp.body()
                                val arr = body?.get("services") as? JsonArray ?: body?.get("data") as? JsonArray
                                if (arr != null) serviceCount = arr.size
                            }
                        }
                    }

                    val nextProviders = mutableListOf<ProviderHealthInfo>()
                    engineDef.await()?.let { resp ->
                        if (resp.isSuccessful) {
                            val provObj = resp.body()?.obj("provider")
                            val name = provObj?.str("name", "id")
                            val status = provObj?.str("status")
                            if (!name.isNullOrBlank()) {
                                nextProviders.add(ProviderHealthInfo(name, status ?: "ACTIVE", null))
                            }
                        }
                    }
                    provStatusDef.await()?.let { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body()
                            val arr = (body?.get("providers") as? JsonArray) ?: (body?.get("data") as? JsonArray)
                            arr?.forEach { elem ->
                                val o = runCatching { elem.jsonObject }.getOrNull() ?: return@forEach
                                val name = o.str("name", "provider", "id") ?: return@forEach
                                val status = o.str("status", "state") ?: "UNKNOWN"
                                val latency = o["latencyMs"]?.jsonPrimitive?.intOrNull ?: o["latency"]?.jsonPrimitive?.intOrNull
                                if (nextProviders.none { it.name.equals(name, ignoreCase = true) }) {
                                    nextProviders.add(ProviderHealthInfo(name, status, latency))
                                }
                            }
                        }
                    }
                    if (nextProviders.isNotEmpty()) {
                        providersList.clear()
                        providersList.addAll(nextProviders)
                    }
                    lastCatalogSyncMillis = System.currentTimeMillis()
                }
            }

            // 2. Refresh Supabase token ONLY if expiring soon, then sync user's wallet, VA & history IN PARALLEL
            refreshSupabaseSessionIfPossible(force = false)
            val bearer = activeBearerToken()
            val initialUser = _currentUser.value
            if (initialUser != null) {
                var activeUser: UserProfile = initialUser
                val supabaseUid = db.getPref("supabase_uid")?.takeIf { it.isNotBlank() }
                val candidateUids = listOfNotNull(activeUser.uid, supabaseUid).distinct()
                val cutoffMs = cutoffMillis24h()
                db.deleteHistoryOlderThan(activeUser.uid, cutoffMs)

                // Run cloud 24h cleanup at most once per 30 minutes in background (never block UI)
                val lastCloudPurge = db.getPref("last_cloud_purge_${activeUser.uid}")?.toLongOrNull() ?: 0L
                if (now - lastCloudPurge >= 30 * 60_000L) {
                    db.setPref("last_cloud_purge_${activeUser.uid}", now.toString())
                    backgroundScope.launch {
                        purgeExpiredHistory(activeUser, candidateUids, bearer, cutoffMs)
                    }
                }

                val existingVerPhotos = db.getVerificationsForUser(activeUser.uid)
                    .associate { it.id to it.photoBase64 }

                val txRows = mutableListOf<Pair<String?, JsonObject>>()
                val verRows = mutableListOf<JsonObject>()
                val eventRows = mutableListOf<Pair<String, JsonObject>>()
                val filingRows = mutableListOf<JsonObject>()

                coroutineScope {
                    val balanceDef = async { fetchBestBackendBalance(bearer, activeUser.uid) }

                    val vaDef = async {
                        if (cachedLiveVirtualAccount != null) return@async null
                        val vaCalls: List<Pair<String, suspend () -> Response<JsonObject>>> = listOf(
                            "va_uid" to {
                                backendApi.getVirtualAccountByUid(
                                    bearer = bearer,
                                    userIdHeader = activeUser.uid,
                                    userId = activeUser.uid,
                                    email = activeUser.email,
                                    fullName = activeUser.fullName,
                                    phone = activeUser.phoneNumber
                                )
                            },
                            "va_alt_uid" to {
                                backendApi.getVirtualAccountAltByUid(
                                    bearer = bearer,
                                    userIdHeader = activeUser.uid,
                                    userId = activeUser.uid,
                                    email = activeUser.email,
                                    fullName = activeUser.fullName,
                                    phone = activeUser.phoneNumber
                                )
                            },
                            "va_gen" to {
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
                            "va_create_alt" to {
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
                        for ((key, call) in vaCalls) {
                            if (key in missingSyncEndpoints) continue
                            val resp = trackSyncEndpoint(key, runCatching { call() }.getOrNull())
                            if (resp != null && resp.isSuccessful) {
                                val body = resp.body()
                                val dataObj = body?.obj("account", "virtualAccount", "data") ?: body
                                val acctNum = dataObj?.str("accountNumber", "account_number", "nuban")
                                if (!acctNum.isNullOrBlank()) {
                                    return@async VirtualAccountInfo(
                                        bankName = dataObj.str("bankName", "bank_name") ?: "PalmPay",
                                        accountNumber = acctNum,
                                        accountName = dataObj.str("accountName", "account_name")
                                            ?: "SMARTLINK / ${activeUser.fullName.uppercase()}",
                                        providerName = dataObj.str("provider", "providerName")
                                            ?: body?.str("provider")
                                            ?: "SmartLink Banking Gateway",
                                        reference = dataObj.str("reference") ?: "SL-${activeUser.uid}"
                                    )
                                }
                            }
                        }
                        if (bearer != null && "va_v1" !in missingSyncEndpoints) {
                            trackSyncEndpoint("va_v1", runCatching { backendApi.getOrCreateVirtualAccount(bearer) }.getOrNull())?.let { resp ->
                                if (resp.isSuccessful) {
                                    val body = resp.body()
                                    val dataObj = body?.obj("data", "account", "virtualAccount") ?: body
                                    val acctNum = dataObj?.str("accountNumber", "account_number", "nuban")
                                    if (!acctNum.isNullOrBlank()) {
                                        return@async VirtualAccountInfo(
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
                        null
                    }

                    // Launch all Express & Supabase history queries in parallel
                    val expressUidJobs = candidateUids.map { uid ->
                        async {
                            val localTx = mutableListOf<Pair<String?, JsonObject>>()
                            val localVer = mutableListOf<JsonObject>()
                            val localEvt = mutableListOf<Pair<String, JsonObject>>()

                            coroutineScope {
                                val fundingDef = async {
                                    if ("funding_history" in missingSyncEndpoints) null
                                    else trackSyncEndpoint("funding_history", runCatching { backendApi.getFundingHistoryByUserId(bearer, uid, uid) }.getOrNull())
                                }
                                val userHistDef = async {
                                    if ("user_history" in missingSyncEndpoints) null
                                    else trackSyncEndpoint("user_history", runCatching { backendApi.getUserHistory(bearer, uid, uid) }.getOrNull())
                                }
                                val walletHistDef = async {
                                    if ("wallet_history" in missingSyncEndpoints) null
                                    else trackSyncEndpoint("wallet_history", runCatching { backendApi.getWalletHistoryByUid(bearer, uid, uid) }.getOrNull())
                                }
                                val txHistDef = async {
                                    if ("tx_history" in missingSyncEndpoints) null
                                    else trackSyncEndpoint("tx_history", runCatching { backendApi.getTransactionHistoryByUserId(bearer, uid, uid) }.getOrNull())
                                }
                                val billsHistDef = async {
                                    if ("bills_history" in missingSyncEndpoints) null
                                    else trackSyncEndpoint("bills_history", runCatching { backendApi.getBillsHistoryByUserId(bearer, uid, uid) }.getOrNull())
                                }
                                val verifyHistDef = async {
                                    if ("verify_history" in missingSyncEndpoints) null
                                    else trackSyncEndpoint("verify_history", runCatching { backendApi.getVerifyHistoryByUid(bearer, uid, uid) }.getOrNull())
                                }
                                val verifySlipsDef = async {
                                    if ("verify_slips" in missingSyncEndpoints) null
                                    else trackSyncEndpoint("verify_slips", runCatching { backendApi.getVerificationSlipsByUserId(bearer, uid, uid) }.getOrNull())
                                }
                                val activityDef = async {
                                    if ("activity_logs" in missingSyncEndpoints) null
                                    else trackSyncEndpoint("activity_logs", runCatching { backendApi.getActivityLogsByUserId(bearer, uid, uid) }.getOrNull())
                                }
                                val notifDef = async {
                                    if ("notifications" in missingSyncEndpoints) null
                                    else trackSyncEndpoint("notifications", runCatching { backendApi.getNotificationsByUserId(bearer, uid, uid) }.getOrNull())
                                }

                                fundingDef.await()?.let { resp ->
                                    if (resp.isSuccessful) {
                                        extractArrayFromJson(
                                            resp.body(),
                                            "fundingHistory", "funding_history", "deposits", "walletFunding", "transactions", "history", "items", "rows", "records", "results", "data"
                                        )?.forEach { elem ->
                                            runCatching { elem.jsonObject }.getOrNull()?.let { localTx.add("WALLET_FUNDING" to it) }
                                        }
                                    }
                                }
                                userHistDef.await()?.let { resp ->
                                    if (resp.isSuccessful) {
                                        val body = resp.body()
                                        extractArrayFromJson(body, "transactions")?.forEach { elem ->
                                            runCatching { elem.jsonObject }.getOrNull()?.let { localTx.add(null to it) }
                                        }
                                        extractArrayFromJson(body, "vtuServices")?.forEach { elem ->
                                            runCatching { elem.jsonObject }.getOrNull()?.let { localTx.add("VTU" to it) }
                                        }
                                        extractArrayFromJson(body, "walletLogs")?.forEach { elem ->
                                            runCatching { elem.jsonObject }.getOrNull()?.let {
                                                localTx.add("WALLET_LOG" to it)
                                                localEvt.add("WALLET_LOG" to it)
                                            }
                                        }
                                        extractArrayFromJson(body, "verifications")?.forEach { elem ->
                                            runCatching { elem.jsonObject }.getOrNull()?.let { localVer.add(it) }
                                        }
                                        extractArrayFromJson(body, "activityLogs")?.forEach { elem ->
                                            runCatching { elem.jsonObject }.getOrNull()?.let { localEvt.add("ACTIVITY" to it) }
                                        }
                                        extractArrayFromJson(body, "logins")?.forEach { elem ->
                                            runCatching { elem.jsonObject }.getOrNull()?.let { localEvt.add("LOGIN" to it) }
                                        }
                                        extractArrayFromJson(body, "notifications")?.forEach { elem ->
                                            runCatching { elem.jsonObject }.getOrNull()?.let { localEvt.add("NOTIFICATION" to it) }
                                        }
                                    }
                                }
                                listOf("WALLET_LOG" to walletHistDef, null to txHistDef, "VTU" to billsHistDef).forEach { (hint, def) ->
                                    def.await()?.let { resp ->
                                        if (resp.isSuccessful) {
                                            extractArrayFromJson(
                                                resp.body(),
                                                "transactions", "history", "walletTransactions", "wallet_transactions", "items", "rows", "records", "results", "data"
                                            )?.forEach { elem ->
                                                runCatching { elem.jsonObject }.getOrNull()?.let { localTx.add(hint to it) }
                                            }
                                        }
                                    }
                                }
                                listOf(verifyHistDef, verifySlipsDef).forEach { def ->
                                    def.await()?.let { resp ->
                                        if (resp.isSuccessful) {
                                            extractArrayFromJson(
                                                resp.body(),
                                                "history", "slips", "verificationSlips", "verification_slips", "verifications", "records", "rows", "results", "items", "data"
                                            )?.forEach { elem ->
                                                runCatching { elem.jsonObject }.getOrNull()?.let { localVer.add(it) }
                                            }
                                        }
                                    }
                                }
                                activityDef.await()?.let { resp ->
                                    if (resp.isSuccessful) {
                                        extractArrayFromJson(resp.body(), "logs", "activityLogs", "items", "rows", "results", "data")?.forEach { elem ->
                                            runCatching { elem.jsonObject }.getOrNull()?.let { localEvt.add("ACTIVITY" to it) }
                                        }
                                    }
                                }
                                notifDef.await()?.let { resp ->
                                    if (resp.isSuccessful) {
                                        extractArrayFromJson(resp.body(), "notifications", "items", "rows", "results", "data")?.forEach { elem ->
                                            runCatching { elem.jsonObject }.getOrNull()?.let { localEvt.add("NOTIFICATION" to it) }
                                        }
                                    }
                                }
                            }
                            Triple(localTx, localVer, localEvt)
                        }
                    }

                    val supApi = supabaseApi
                    val anonKey = SecretsConfig.supabaseAnonKey
                    val supUidJobs = if (supApi != null && anonKey != null && bearer != null) {
                        candidateUids.map { uid ->
                            async {
                                val filter = "eq.$uid"
                                val sTx = mutableListOf<Pair<String?, JsonObject>>()
                                val sVer = mutableListOf<JsonObject>()
                                val sEvt = mutableListOf<Pair<String, JsonObject>>()
                                val sFil = mutableListOf<JsonObject>()
                                coroutineScope {
                                    val tDef = async { if ("sup_tx" in missingSyncEndpoints) null else trackSyncEndpoint("sup_tx", runCatching { supApi.getSupabaseTransactions(anonKey, bearer, filter) }.getOrNull()) }
                                    val wtDef = async { if ("sup_wtx" in missingSyncEndpoints) null else trackSyncEndpoint("sup_wtx", runCatching { supApi.getSupabaseWalletTransactions(anonKey, bearer, filter) }.getOrNull()) }
                                    val wlDef = async { if ("sup_wled" in missingSyncEndpoints) null else trackSyncEndpoint("sup_wled", runCatching { supApi.getSupabaseWalletLedger(anonKey, bearer, filter) }.getOrNull()) }
                                    val vDef = async { if ("sup_ver" in missingSyncEndpoints) null else trackSyncEndpoint("sup_ver", runCatching { supApi.getSupabaseVerifications(anonKey, bearer, filter) }.getOrNull()) }
                                    val vrDef = async { if ("sup_vrec" in missingSyncEndpoints) null else trackSyncEndpoint("sup_vrec", runCatching { supApi.getSupabaseVerificationRecords(anonKey, bearer, filter) }.getOrNull()) }
                                    val cacDef = async { if ("sup_cac" in missingSyncEndpoints) null else trackSyncEndpoint("sup_cac", runCatching { supApi.getSupabaseCacApplications(anonKey, bearer, filter) }.getOrNull()) }
                                    val manDef = async { if ("sup_man" in missingSyncEndpoints) null else trackSyncEndpoint("sup_man", runCatching { supApi.getSupabaseManualServices(anonKey, bearer, filter) }.getOrNull()) }
                                    val actDef = async { if ("sup_act" in missingSyncEndpoints) null else trackSyncEndpoint("sup_act", runCatching { supApi.getSupabaseActivityLogs(anonKey, bearer, filter) }.getOrNull()) }

                                    tDef.await()?.let { r -> if (r.isSuccessful) r.body()?.forEach { e -> runCatching { e.jsonObject }.getOrNull()?.let { sTx.add(null to it) } } }
                                    wtDef.await()?.let { r -> if (r.isSuccessful) r.body()?.forEach { e -> runCatching { e.jsonObject }.getOrNull()?.let { sTx.add("WALLET_LOG" to it) } } }
                                    wlDef.await()?.let { r ->
                                        if (r.isSuccessful) r.body()?.forEach { e ->
                                            runCatching { e.jsonObject }.getOrNull()?.let {
                                                sTx.add("WALLET_LOG" to it)
                                                sEvt.add("WALLET_LOG" to it)
                                            }
                                        }
                                    }
                                    vDef.await()?.let { r -> if (r.isSuccessful) r.body()?.forEach { e -> runCatching { e.jsonObject }.getOrNull()?.let { sVer.add(it) } } }
                                    vrDef.await()?.let { r -> if (r.isSuccessful) r.body()?.forEach { e -> runCatching { e.jsonObject }.getOrNull()?.let { sVer.add(it) } } }
                                    cacDef.await()?.let { r -> if (r.isSuccessful) r.body()?.forEach { e -> runCatching { e.jsonObject }.getOrNull()?.let { sFil.add(it) } } }
                                    manDef.await()?.let { r -> if (r.isSuccessful) r.body()?.forEach { e -> runCatching { e.jsonObject }.getOrNull()?.let { sFil.add(it) } } }
                                    actDef.await()?.let { r -> if (r.isSuccessful) r.body()?.forEach { e -> runCatching { e.jsonObject }.getOrNull()?.let { sEvt.add("ACTIVITY" to it) } } }
                                }
                                listOf(sTx, sVer, sEvt, sFil)
                            }
                        }
                    } else emptyList()

                    balanceDef.await()?.let { liveBal ->
                        if (allowDuringServiceTx || activeServiceTxCount.get() == 0) {
                            val updated = activeUser.copy(walletBalance = liveBal)
                            db.updateUser(updated)
                            _currentUser.value = updated
                            activeUser = updated
                        }
                    }
                    vaDef.await()?.let { va ->
                        cachedLiveVirtualAccount = va
                    }

                    expressUidJobs.awaitAll().forEach { (eTx, eVer, eEvt) ->
                        txRows.addAll(eTx)
                        verRows.addAll(eVer)
                        eventRows.addAll(eEvt)
                    }
                    supUidJobs.awaitAll().forEach { parts ->
                        @Suppress("UNCHECKED_CAST")
                        txRows.addAll(parts[0] as List<Pair<String?, JsonObject>>)
                        @Suppress("UNCHECKED_CAST")
                        verRows.addAll(parts[1] as List<JsonObject>)
                        @Suppress("UNCHECKED_CAST")
                        eventRows.addAll(parts[2] as List<Pair<String, JsonObject>>)
                        @Suppress("UNCHECKED_CAST")
                        filingRows.addAll(parts[3] as List<JsonObject>)
                    }
                }

                // Resolve any missing verification photo URLs in parallel before opening the SQLite transaction
                val seenVerKeys = HashSet<String>()
                val dedupedVerRows = verRows.mapNotNull { o ->
                    val createdAt = parseTimestampMillis(o)
                    if (createdAt < cutoffMs) return@mapNotNull null
                    val ref = o.str("reference", "trackingId", "tracking_id", "slip_id", "id") ?: return@mapNotNull null
                    val verId = o.str("id", "slipId", "slip_id") ?: "VER-$ref"
                    if (!seenVerKeys.add(verId)) return@mapNotNull null
                    Triple(verId, ref, createdAt to o)
                }

                val resolvedPhotoMap: Map<String, String> = coroutineScope {
                    dedupedVerRows.map { (verId, _, pair) ->
                        async {
                            val existingPhoto = existingVerPhotos[verId].orEmpty()
                            if (existingPhoto.isNotBlank()) {
                                verId to existingPhoto
                            } else {
                                val cand = extractPhotoCandidate(pair.second)
                                val photo = when {
                                    cand.isNullOrBlank() -> ""
                                    isLikelyBase64Image(cand) -> normalizeBase64(cand)
                                    else -> withTimeoutOrNull(4_000L) { resolvePhotoToBase64(cand, bearer) }.orEmpty()
                                }
                                verId to photo
                            }
                        }
                    }.awaitAll().toMap()
                }

                // Persist all synced records inside a single SQLite transaction (1 fsync instead of 50+)
                if (!allowDuringServiceTx && activeServiceTxCount.get() > 0) {
                    val skipped = _cloudSyncState.value.copy(
                        isSyncing = false,
                        liveServicesCount = serviceCount,
                        providerStatuses = providersList,
                        lastError = null
                    )
                    _cloudSyncState.value = skipped
                    return@withContext Result.success(skipped)
                }
                db.runInTransaction {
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
                        val rawPortal = o.str("portal", "provider", "channel", "payment_method", "paymentMethod") ?: "SmartLink NG"
                        val portalStr = sanitizePortalLabel(rawPortal)
                        val typeStr = (o.str("entry_type", "entryType", "service_type", "serviceType", "type", "txType", "service_category", "category") ?: "").uppercase()
                        val txType = mapBackendTxType(
                            raw = typeStr,
                            serviceName = serviceNameStr,
                            description = descStr,
                            portal = rawPortal,
                            sourceHint = sourceHint,
                            rawAmount = rawAmt
                        )
                        db.insertTransaction(
                            WalletTransaction(
                                id = txId,
                                userId = activeUser.uid,
                                reference = ref,
                                type = txType,
                                serviceName = sanitizeUserMessage(serviceNameStr),
                                description = sanitizeUserMessage(descStr),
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

                    dedupedVerRows.forEach { (verId, ref, pair) ->
                        val (createdAt, o) = pair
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
                        val rawSurname = o.str("surname", "lastname", "last_name", "family_name")
                        val rawFirstName = o.str("firstName", "firstname", "first_name", "given_name")
                        val rawOtherName = o.str("middleName", "middlename", "middle_name", "otherName", "othername", "other_name", "otherNames", "othernames", "other_names")
                        val rawFullName = o.str("fullName", "full_name", "name")
                        val slipFmt = o.str("slipFormat", "slip_format", "slip_type", "format") ?: "Official Registry Report"
                        val isPremiumNinSync = vType != VerificationType.BVN &&
                            vType != VerificationType.BVN_PHONE &&
                            vType != VerificationType.CAC &&
                            (slipFmt.contains("Premium", true) || slipFmt.contains("Card", true) || slipFmt.contains("White", true))
                        val syncedNames = Formatters.resolveOverlayNames(
                            surname = rawSurname,
                            firstName = rawFirstName,
                            otherName = rawOtherName,
                            fullName = rawFullName
                        )
                        val displayFullName = if (isPremiumNinSync) {
                            syncedNames.canonicalFullName.ifBlank { "VERIFIED IDENTITY HOLDER" }.uppercase()
                        } else {
                            (rawFullName ?: syncedNames.canonicalFullName.ifBlank { "Verified Identity Holder" }).uppercase()
                        }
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
                                fullName = displayFullName,
                                gender = o.str("gender") ?: "N/A",
                                dateOfBirth = o.str("dateOfBirth", "date_of_birth", "dob") ?: "N/A",
                                phoneNumber = o.str("phoneNumber", "phone_number", "phone") ?: "N/A",
                                stateOfOrigin = o.str("stateOfOrigin", "state_of_origin", "state") ?: "FCT Abuja",
                                lga = o.str("lga") ?: "N/A",
                                address = o.str("address") ?: "Verified Registry Address",
                                slipFormat = slipFmt,
                                fee = o.dbl("fee", "amount") ?: 0.0,
                                status = (o.str("status") ?: "SUCCESS").uppercase(),
                                providerName = sanitizeProviderLabel(o.str("providerName", "provider_name", "provider")),
                                createdAt = createdAt,
                                photoBase64 = resolvedPhotoMap[verId].orEmpty(),
                                surname = syncedNames.topSurnameLine.uppercase(),
                                firstName = syncedNames.firstName.uppercase(),
                                middleName = syncedNames.otherName.uppercase(),
                                maritalStatus = o.str("maritalStatus", "marital_status") ?: "",
                                enrolmentInstitution = o.str("enrolmentInstitution", "enrolment_institution", "institution", "bank") ?: "",
                                enrolmentBranch = o.str("enrolmentBranch", "enrolment_branch", "branch") ?: "",
                                originState = o.str("originState", "origin_state", "stateOfOrigin", "state_of_origin", "state") ?: "",
                                originLga = o.str("originLga", "origin_lga", "lgaOfOrigin", "lga_of_origin", "lga") ?: "",
                                residenceState = o.str("residenceState", "residence_state", "stateOfResidence", "state_of_residence", "state") ?: "",
                                residenceLga = o.str("residenceLga", "residence_lga", "lgaOfResidence", "lga_of_residence", "lga") ?: ""
                            )
                        )
                    }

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
                                title = sanitizeUserMessage(title.replace("_", " ")),
                                description = sanitizeUserMessage(desc),
                                status = (o.str("status") ?: "SUCCESS").uppercase(),
                                reference = o.str("reference", "log_id", "resource_id") ?: "",
                                createdAt = createdAt
                            )
                        )
                    }
                }

                lastLocalPurgeMillis = System.currentTimeMillis()
                refreshUserCollections(activeUser)
            }

            val completedAt = System.currentTimeMillis()
            lastFullSyncMillis = completedAt
            val next = CloudSyncState(
                isLiveSession = isLiveSessionActive(),
                backendHost = SecretsConfig.displayProviderHost,
                supabaseConfigured = SecretsConfig.isSupabaseConfigured,
                isSyncing = false,
                lastSyncedAt = completedAt,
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
        } finally {
            syncInFlight = false
        }
    }

    private suspend fun purgeExpiredHistory(
        activeUser: UserProfile,
        candidateUids: List<String>,
        bearer: String?,
        cutoffMs: Long
    ) {
        db.deleteHistoryOlderThan(activeUser.uid, cutoffMs)
        val cutoffIso = formatUtcIso(cutoffMs)

        val supApi = supabaseApi
        val anonKey = SecretsConfig.supabaseAnonKey
        coroutineScope {
            if (supApi != null && anonKey != null && bearer != null) {
                val ltFilter = "lt.$cutoffIso"
                for (uid in candidateUids) {
                    val eqFilter = "eq.$uid"
                    listOf<suspend () -> Unit>(
                        { runCatching { supApi.deleteSupabaseTransactionsOlderThan(anonKey, bearer, eqFilter, ltFilter) } },
                        { runCatching { supApi.deleteSupabaseWalletTransactionsOlderThan(anonKey, bearer, eqFilter, ltFilter) } },
                        { runCatching { supApi.deleteSupabaseWalletLedgerOlderThan(anonKey, bearer, eqFilter, ltFilter) } },
                        { runCatching { supApi.deleteSupabaseVerificationsOlderThan(anonKey, bearer, eqFilter, ltFilter) } },
                        { runCatching { supApi.deleteSupabaseVerificationRecordsOlderThan(anonKey, bearer, eqFilter, ltFilter) } },
                        { runCatching { supApi.deleteSupabaseCacApplicationsOlderThan(anonKey, bearer, eqFilter, ltFilter) } },
                        { runCatching { supApi.deleteSupabaseManualServicesOlderThan(anonKey, bearer, eqFilter, ltFilter) } },
                        { runCatching { supApi.deleteSupabaseActivityLogsOlderThan(anonKey, bearer, eqFilter, ltFilter) } }
                    ).map { fn -> async { fn() } }.awaitAll()
                }
            }

            for (uid in candidateUids) {
                val body = HistoryCleanupRequest(
                    userId = uid,
                    olderThanHours = 24,
                    beforeIso = cutoffIso,
                    cutoffTimestampMs = cutoffMs
                )
                listOf<suspend () -> Unit>(
                    { runCatching { backendApi.deleteExpiredUserHistory(bearer, uid, uid, 24, cutoffIso) } },
                    { runCatching { backendApi.cleanupUserHistory(bearer, uid, uid, body) } },
                    { runCatching { backendApi.deleteExpiredHistoryGlobal(bearer, uid, uid, 24, cutoffIso) } },
                    { runCatching { backendApi.postExpiredHistoryCleanup(bearer, uid, body) } },
                    { runCatching { backendApi.deleteExpiredWalletHistory(bearer, uid, uid, 24, cutoffIso) } },
                    { runCatching { backendApi.deleteExpiredVerifyHistory(bearer, uid, uid, 24, cutoffIso) } }
                ).map { fn -> async { fn() } }.awaitAll()
            }
        }
    }

    private suspend fun refreshSupabaseSessionIfPossible(force: Boolean = false) {
        val api = supabaseApi ?: return
        val anonKey = SecretsConfig.supabaseAnonKey ?: return
        val refreshToken = db.getPref("supabase_refresh_token")?.takeIf { it.isNotBlank() } ?: return
        if (!force && !isJwtExpiredOrExpiringSoon(db.getPref("backend_access_token"))) {
            return
        }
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
                    val bearer = "Bearer $token"

                    // Run syncSupabaseUser + quick balance lookup concurrently instead of 7 sequential calls
                    val (syncResp, quickBalance) = coroutineScope {
                        val syncDef = async {
                            withTimeoutOrNull(4_000L) {
                                runCatching {
                                    backendApi.syncSupabaseUser(
                                        bearer,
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
                            }
                        }
                        val balDef = async {
                            withTimeoutOrNull(2_500L) {
                                fetchBestBackendBalance(bearer, supUser.id)
                            }
                        }
                        syncDef.await() to balDef.await()
                    }
                    val syncedUserObj = if (syncResp != null && syncResp.isSuccessful) {
                        syncResp.body()?.obj("user", "data")
                    } else null

                    val resolvedUid = syncedUserObj?.str("uid", "id")
                        ?: supUser.id.ifBlank { "SUP-${UUID.randomUUID().toString().take(8)}" }
                    val balHint = quickBalance
                        ?: extractWalletBalanceFromJson(syncedUserObj)
                        ?: extractWalletBalanceFromJson(supUser.userMetadata)

                    val profile = hydrateBackendUser(
                        uid = resolvedUid,
                        email = syncedUserObj?.str("email") ?: supUser.email ?: cleanEmail,
                        fallbackName = syncedUserObj?.str("fullName", "full_name", "name") ?: fallbackName,
                        fallbackPhone = syncedUserObj?.str("phoneNumber", "phone_number", "phone") ?: fallbackPhone,
                        bearer = bearer,
                        metadataBalanceHint = balHint,
                        skipBlockingProfileCalls = (syncedUserObj != null || balHint != null)
                    )
                    sessionPasswordForBiometric = password
                    loadUserSession(profile)
                    if (rememberForBiometric || (_biometricEnabled.value && _biometricSavedEmail.value.equals(cleanEmail, ignoreCase = true))) {
                        saveBiometricCredentials(cleanEmail, password)
                    }
                    triggerBackgroundCloudSync()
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
            val balHint = extractWalletBalanceFromJson(userObj) ?: extractWalletBalanceFromJson(dataObj)
            val resolvedName = userObj.str("fullName", "full_name", "name") ?: cleanEmail.substringBefore("@")
            val resolvedPhone = userObj.str("phoneNumber", "phone_number", "phone") ?: ""
            val profile = hydrateBackendUser(
                uid = uid,
                email = userObj.str("email") ?: cleanEmail,
                fallbackName = resolvedName,
                fallbackPhone = resolvedPhone,
                bearer = token?.let { "Bearer $it" },
                metadataBalanceHint = balHint,
                skipBlockingProfileCalls = (balHint != null && resolvedName.isNotBlank())
            )
            sessionPasswordForBiometric = password
            loadUserSession(profile)
            if (rememberForBiometric || (_biometricEnabled.value && _biometricSavedEmail.value.equals(cleanEmail, ignoreCase = true))) {
                saveBiometricCredentials(cleanEmail, password)
            }
            triggerBackgroundCloudSync()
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

    private suspend fun fetchBestBackendBalance(bearer: String?, uid: String): Double? = coroutineScope {
        val supApi = supabaseApi
        val anonKey = SecretsConfig.supabaseAnonKey
        val supUid = db.getPref("supabase_uid")?.takeIf { it.isNotBlank() } ?: uid

        val walletBalDef = async {
            runCatching { backendApi.getWalletBalanceByUid(bearer, uid, uid) }.getOrNull()?.let { resp ->
                if (resp.isSuccessful) extractWalletBalanceFromJson(resp.body()) else null
            }
        }
        val authMeDef = async {
            if (bearer == null) null
            else runCatching { backendApi.getAuthProfile(bearer) }.getOrNull()?.let { resp ->
                if (resp.isSuccessful) extractWalletBalanceFromJson(resp.body()) else null
            }
        }
        val supWalletDef = async {
            if (bearer != null && supApi != null && anonKey != null && supUid.isNotBlank()) {
                runCatching { supApi.getSupabaseWallets(anonKey, bearer, "eq.$supUid") }.getOrNull()?.let { resp ->
                    if (resp.isSuccessful) {
                        val first = resp.body()?.firstOrNull()?.let { runCatching { it.jsonObject }.getOrNull() }
                        extractWalletBalanceFromJson(first)
                    } else null
                }
            } else null
        }

        walletBalDef.await()?.let { return@coroutineScope it }
        authMeDef.await()?.let { return@coroutineScope it }
        supWalletDef.await()?.let { return@coroutineScope it }

        // Fallback secondary profile checks in parallel if none of the primary balance endpoints returned a number
        val profileByUidDef = async {
            runCatching { backendApi.getAuthProfileByUid(bearer, uid, uid) }.getOrNull()?.let { resp ->
                if (resp.isSuccessful) extractWalletBalanceFromJson(resp.body()) else null
            }
        }
        val supProfileDef = async {
            if (bearer != null && supApi != null && anonKey != null && supUid.isNotBlank()) {
                runCatching { supApi.getSupabaseProfiles(anonKey, bearer, "eq.$supUid") }.getOrNull()?.let { resp ->
                    if (resp.isSuccessful) {
                        val first = resp.body()?.firstOrNull()?.let { runCatching { it.jsonObject }.getOrNull() }
                        extractWalletBalanceFromJson(first)
                    } else null
                }
            } else null
        }
        profileByUidDef.await() ?: supProfileDef.await()
    }

    private suspend fun hydrateBackendUser(
        uid: String,
        email: String,
        fallbackName: String,
        fallbackPhone: String,
        bearer: String?,
        metadataBalanceHint: Double? = null,
        skipBlockingProfileCalls: Boolean = false
    ): UserProfile {
        var balance = metadataBalanceHint ?: db.getUserByEmail(email)?.walletBalance ?: 0.0
        var fullName = fallbackName
        var phone = fallbackPhone
        var role = UserRole.CUSTOMER
        var resolvedUid = uid

        if (!skipBlockingProfileCalls) {
            withTimeoutOrNull(2_000L) {
                coroutineScope {
                    val profileDef = async {
                        if (bearer != null) runCatching { backendApi.getAuthProfile(bearer) }.getOrNull()
                        else runCatching { backendApi.getAuthProfileByUid(bearer, uid, uid) }.getOrNull()
                    }
                    val balDef = async {
                        if (metadataBalanceHint == null) fetchBestBackendBalance(bearer, uid) else null
                    }
                    profileDef.await()?.let { resp ->
                        if (resp.isSuccessful) {
                            val o = resp.body()?.obj("user", "data") ?: resp.body()
                            if (o != null) {
                                o.str("uid", "id")?.let { resolvedUid = it }
                                o.str("fullName", "full_name", "name")?.let { fullName = it }
                                o.str("phone", "phoneNumber", "phone_number")?.let { phone = it }
                                extractWalletBalanceFromJson(resp.body())?.let { balance = it }
                                o.str("role")?.uppercase()?.let { r ->
                                    role = runCatching { UserRole.valueOf(r) }.getOrDefault(UserRole.CUSTOMER)
                                }
                            }
                        }
                    }
                    balDef.await()?.let { balance = it }
                }
            }
        }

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

        // 1 & 2. Check cloud database for existing email & phone in parallel
        val (emailCheckResult, phoneExistsResp) = coroutineScope {
            val emailDef = async {
                runCatching { backendApi.checkEmailExists(EmailOnlyRequest(cleanEmail)) }
            }
            val phoneDef = async {
                withTimeoutOrNull(3_500L) {
                    runCatching { backendApi.checkPhoneExists(PhoneOnlyRequest(phoneNumber = cleanPhone)) }.getOrNull()
                }
            }
            emailDef.await() to phoneDef.await()
        }
        val emailExistsResp = emailCheckResult.getOrElse { ex ->
            return@withContext Result.failure(
                IllegalStateException("Unable to verify account details. Check your internet connection: ${ex.localizedMessage}")
            )
        }
        if (emailExistsResp.isSuccessful && emailExistsResp.body()?.bool("exists") == true) {
            return@withContext Result.failure(
                IllegalArgumentException("This email is already associated with another account. Sign in instead.")
            )
        }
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

            val supApi = supabaseApi
            val anonKey = SecretsConfig.supabaseAnonKey

            if (!activeToken.isNullOrBlank()) {
                // We already have a valid session token from registerExpress: enter dashboard immediately
                // and link Supabase Auth metadata in the background.
                db.setPref("backend_access_token", activeToken)
                if (supApi != null && anonKey != null) {
                    backgroundScope.launch {
                        attachSupabaseSessionInBackground(
                            supApi = supApi,
                            anonKey = anonKey,
                            cleanEmail = cleanEmail,
                            cleanName = cleanName,
                            cleanPhone = cleanPhone,
                            password = password,
                            fallbackToken = activeToken
                        )
                        syncCloudData(forceCatalog = false)
                    }
                } else {
                    triggerBackgroundCloudSync()
                }
            } else if (supApi != null && anonKey != null) {
                // Fallback only if Express did not return a token directly
                var supSignIn = withTimeoutOrNull(4_000L) {
                    runCatching {
                        supApi.signInWithPassword(anonKey, SupabaseSignInRequest(cleanEmail, password))
                    }.getOrNull()
                }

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
                        backgroundScope.launch {
                            runCatching {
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
                            }
                            syncCloudData(forceCatalog = false)
                        }
                    }
                }
                if (!activeToken.isNullOrBlank()) {
                    db.setPref("backend_access_token", activeToken)
                }
            } else {
                triggerBackgroundCloudSync()
            }

            val balHint = extractWalletBalanceFromJson(userObj) ?: 0.0
            val profile = hydrateBackendUser(
                uid = resolvedUid,
                email = userObj.str("email") ?: cleanEmail,
                fallbackName = userObj.str("fullName", "full_name", "name") ?: cleanName,
                fallbackPhone = userObj.str("phoneNumber", "phone_number", "phone") ?: cleanPhone,
                bearer = activeToken?.let { "Bearer $it" },
                metadataBalanceHint = balHint,
                skipBlockingProfileCalls = true
            )
            sessionPasswordForBiometric = password
            loadUserSession(profile)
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

    private suspend fun attachSupabaseSessionInBackground(
        supApi: com.example.network.SupabaseAuthApi,
        anonKey: String,
        cleanEmail: String,
        cleanName: String,
        cleanPhone: String,
        password: String,
        fallbackToken: String?
    ) {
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
            val supToken = supBody?.accessToken?.takeIf { it.isNotBlank() } ?: fallbackToken
            if (!supToken.isNullOrBlank()) {
                db.setPref("backend_access_token", supToken)
            }
            supBody?.refreshToken?.takeIf { it.isNotBlank() }?.let { refreshTok ->
                db.setPref("supabase_refresh_token", refreshTok)
            }
            supBody?.user?.id?.takeIf { it.isNotBlank() }?.let { supId ->
                db.setPref("supabase_uid", supId)
                runCatching {
                    backendApi.syncSupabaseUser(
                        supToken?.let { "Bearer $it" },
                        SyncSupabaseUserRequest(
                            id = supId,
                            uid = supId,
                            email = cleanEmail,
                            fullName = cleanName,
                            phoneNumber = cleanPhone,
                            isVerified = true
                        )
                    )
                }
            }
        }
    }

    private suspend fun sendForgotPasswordOtpOnly(cleanEmail: String): Result<String> {
        val forgotResp = runCatching {
            backendApi.forgotPassword(ForgotPasswordRequest(email = cleanEmail))
        }.getOrElse { ex ->
            val supApi = supabaseApi
            val anonKey = SecretsConfig.supabaseAnonKey
            if (supApi != null && anonKey != null) {
                val supResp = runCatching {
                    supApi.recoverPassword(anonKey, SupabaseRecoverRequest(cleanEmail))
                }.getOrNull()
                if (supResp != null && supResp.isSuccessful) {
                    return Result.success(
                        "A 6-digit verification code (OTP) has been sent to $cleanEmail. Check your inbox and spam folder."
                    )
                }
            }
            return Result.failure(
                IllegalStateException("Unable to reach recovery service: ${ex.localizedMessage}")
            )
        }

        if (forgotResp.isSuccessful && forgotResp.body()?.bool("success") != false) {
            return Result.success(
                "A 6-digit verification code (OTP) has been sent to $cleanEmail. Check your inbox and spam folder."
            )
        }

        val errMsg = parseJsonResponseError(forgotResp, "Unable to send OTP verification code.")
        if (forgotResp.code() == 404 || errMsg.contains("not found", ignoreCase = true) || errMsg.contains("not registered", ignoreCase = true)) {
            return Result.failure(
                IllegalArgumentException("No account found for $cleanEmail. Please verify the email or create an account.")
            )
        }
        return Result.failure(IllegalArgumentException(errMsg))
    }

    suspend fun requestPasswordResetOtp(email: String): Result<String> = withContext(Dispatchers.IO) {
        val emailCheck = Formatters.validateEmail(email)
        if (!emailCheck.valid) return@withContext Result.failure(IllegalArgumentException(emailCheck.error))
        val cleanEmail = emailCheck.formattedValue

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

        sendForgotPasswordOtpOnly(cleanEmail)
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

        // Run Supabase recovery verification and Express OTP reset concurrently
        val (supabaseUpdated, resetResult) = coroutineScope {
            val supDef = async {
                var updated = false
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
                            updated = true
                        }
                    }
                }
                updated
            }
            val expDef = async {
                runCatching {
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
                }
            }
            supDef.await() to expDef.await()
        }

        val resetResp = resetResult.getOrElse { ex ->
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
        clearSessionPrefs()
        lastActivityMillis = 0L
        lastPersistedActivityMillis = 0L
        lastFullSyncMillis = 0L
        sessionPasswordForBiometric = null
        cachedLiveVirtualAccount = null
        validatedCustomerCache.clear()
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

    suspend fun fetchLiveBillProviders(
        category: BillCategoryType
    ): List<BillProvider> = withContext(Dispatchers.IO) {
        val fallbackProviders = CatalogData.billProviders.filter { it.category == category }
        val bearer = sessionBearerToken()
        val uid = _currentUser.value?.uid

        val resp = withTimeoutOrNull(4_500L) {
            runCatching {
                providerApi.getLiveBillProviders(
                    category = category.name,
                    bearer = bearer,
                    userIdHeader = uid
                )
            }.getOrNull()
        }

        val arr = if (resp != null && resp.isSuccessful) {
            extractArrayFromJson(resp.body(), "providers", "data", "items", "discos", "networks")
        } else null

        if (arr == null || arr.isEmpty()) {
            return@withContext billProvidersCache[category.name]?.ifEmpty { fallbackProviders } ?: fallbackProviders
        }

        val mapped = arr.mapNotNull { elem ->
            val o = runCatching { elem.jsonObject }.getOrNull() ?: return@mapNotNull null
            val activeFlag = o.bool("isActive") ?: o.bool("active") ?: o.bool("enabled")
            val statusStr = o.str("status", "state")?.uppercase().orEmpty()
            if (activeFlag == false || statusStr in listOf("INACTIVE", "DISABLED", "OFFLINE", "MAINTENANCE")) {
                return@mapNotNull null
            }
            val code = (o.str("code", "providerCode", "provider", "id") ?: return@mapNotNull null).uppercase()
            val name = o.str("name", "providerName", "title") ?: code
            val id = (o.str("id", "providerId") ?: code).lowercase()
            val meterTypes = if (category == BillCategoryType.ELECTRICITY) {
                listOf("PREPAID", "POSTPAID")
            } else emptyList()
            BillProvider(
                id = id,
                code = code,
                name = name,
                category = category,
                supportedMeterTypes = meterTypes
            )
        }.distinctBy { it.code.uppercase() }

        if (mapped.isNotEmpty()) {
            billProvidersCache[category.name] = mapped
            mapped
        } else {
            billProvidersCache[category.name]?.ifEmpty { fallbackProviders } ?: fallbackProviders
        }
    }

    private fun parsePlanElement(
        elem: JsonElement,
        category: BillCategoryType,
        defaultProviderCode: String
    ): BillPlan? {
        val o = runCatching { elem.jsonObject }.getOrNull() ?: return null
        val activeFlag = o.bool("isActive") ?: o.bool("active") ?: o.bool("enabled")
        val statusStr = o.str("status", "state")?.uppercase().orEmpty()
        if (activeFlag == false || statusStr in listOf("INACTIVE", "DISABLED", "OFFLINE")) {
            return null
        }
        val prov = (o.str("providerCode", "provider", "network", "disco", "examType") ?: defaultProviderCode).uppercase()
        if (defaultProviderCode.isNotBlank() &&
            !prov.equals(defaultProviderCode, ignoreCase = true) &&
            !prov.contains(defaultProviderCode, ignoreCase = true)
        ) {
            return null
        }
        val id = o.str("planCode", "providerPlanId", "planId", "code", "id") ?: return null
        val rawName = o.str("planName", "name", "title", "bouquetName") ?: return null
        val amount = listOfNotNull(
            o.dbl("sellingPrice"),
            o.dbl("userPrice"),
            o.dbl("price"),
            o.dbl("amount"),
            o.dbl("planPrice"),
            o.dbl("tariff")
        ).firstOrNull { it > 0.0 } ?: return null

        val cleanName = if (category == BillCategoryType.EDUCATION) {
            rawName
                .replace(Regex("\\s*[-•|(]?\\s*\\d+\\s*days?\\s*\\)?", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s{2,}"), " ")
                .trim()
        } else {
            rawName.trim()
        }
        val dType = (o.str("dataType", "type", "networkType", "planType")
            ?: when (category) {
                BillCategoryType.CABLE_TV -> "BOUQUET"
                BillCategoryType.ELECTRICITY -> "TOKEN"
                else -> "DIRECT"
            }).uppercase()
        val validity = if (category == BillCategoryType.EDUCATION) {
            ""
        } else {
            o.str("validity", "duration")?.trim().orEmpty().ifBlank {
                if (category == BillCategoryType.ELECTRICITY) "Instant Token" else "30 Days"
            }
        }
        return BillPlan(
            id = id,
            providerCode = defaultProviderCode.uppercase(),
            planName = cleanName,
            dataType = dType,
            validity = validity,
            amount = amount,
            category = category
        )
    }

    suspend fun fetchLiveBillPlans(
        category: BillCategoryType,
        providerCode: String,
        forceRefresh: Boolean = true
    ): List<BillPlan> = withContext(Dispatchers.IO) {
        val cleanProvider = providerCode.uppercase()
        val cacheKey = "${category.name}:$cleanProvider"
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            billPlansCache[cacheKey]?.let { (cachedAt, cachedPlans) ->
                if (now - cachedAt < 15_000L) {
                    return@withContext cachedPlans
                }
            }
        }

        val fallbackPlans = CatalogData.billPlans.filter {
            it.category == category && it.providerCode.equals(cleanProvider, ignoreCase = true)
        }
        val bearer = sessionBearerToken()
        val uid = _currentUser.value?.uid

        // 1. Primary live provider plans endpoint: GET /api/bills/plans
        var arr: JsonArray? = null
        val primaryResp = withTimeoutOrNull(5_000L) {
            runCatching {
                providerApi.getLiveBillPlans(
                    provider = cleanProvider,
                    category = category.name,
                    bearer = bearer,
                    userIdHeader = uid
                )
            }.getOrNull()
        }
        if (primaryResp != null && primaryResp.isSuccessful) {
            arr = extractArrayFromJson(primaryResp.body(), "plans", "data", "items", "bouquets", "packages")
        }

        // 2. Category-specific live provider fallback endpoints
        if (arr == null || arr.isEmpty()) {
            val altResp = withTimeoutOrNull(5_000L) {
                runCatching {
                    when (category) {
                        BillCategoryType.DATA -> providerApi.getDataPlans(
                            network = cleanProvider,
                            bearer = bearer,
                            userIdHeader = uid
                        )
                        BillCategoryType.CABLE_TV -> providerApi.getCablePlans(
                            provider = cleanProvider,
                            bearer = bearer,
                            userIdHeader = uid
                        )
                        else -> null
                    }
                }.getOrNull()
            }
            if (altResp != null && altResp.isSuccessful) {
                arr = extractArrayFromJson(altResp.body(), "plans", "data", "items", "bouquets", "packages")
            }
        }

        val mappedFromPlans = arr?.mapNotNull { elem ->
            parsePlanElement(elem, category, cleanProvider)
        }?.distinctBy { it.id }.orEmpty()

        // 3. For Exam PINs & Services, also check /api/public/settings & /api/v1/services for live price updates
        if (mappedFromPlans.isNotEmpty()) {
            billPlansCache[cacheKey] = now to mappedFromPlans
            return@withContext mappedFromPlans
        }

        if (category == BillCategoryType.EDUCATION || category == BillCategoryType.ELECTRICITY) {
            val settingsResp = withTimeoutOrNull(4_500L) {
                runCatching { providerApi.getPublicSettings() }.getOrNull()
            }
            val catalogArr = if (settingsResp != null && settingsResp.isSuccessful) {
                extractArrayFromJson(settingsResp.body(), "servicesCatalog", "services", "billPlans", "plans")
            } else null

            val liveMappedFromCatalog = if (!catalogArr.isNullOrEmpty() && category == BillCategoryType.EDUCATION) {
                fallbackPlans.map { basePlan ->
                    val match = catalogArr.firstOrNull { elem ->
                        val o = runCatching { elem.jsonObject }.getOrNull() ?: return@firstOrNull false
                        val id = o.str("id", "code", "serviceId").orEmpty()
                        val name = o.str("name", "title", "serviceName").orEmpty()
                        id.contains(cleanProvider, ignoreCase = true) ||
                            name.contains(cleanProvider, ignoreCase = true)
                    }?.let { runCatching { it.jsonObject }.getOrNull() }
                    val updatedPrice = match?.let { o ->
                        listOfNotNull(
                            o.dbl("sellingPrice"),
                            o.dbl("price"),
                            o.dbl("amount"),
                            o.dbl("userPrice")
                        ).firstOrNull { it > 0.0 }
                    }
                    if (updatedPrice != null) basePlan.copy(amount = updatedPrice, validity = "") else basePlan.copy(validity = "")
                }
            } else {
                emptyList()
            }

            if (liveMappedFromCatalog.isNotEmpty()) {
                billPlansCache[cacheKey] = now to liveMappedFromCatalog
                return@withContext liveMappedFromCatalog
            }
        }

        billPlansCache[cacheKey]?.second?.ifEmpty { fallbackPlans } ?: fallbackPlans
    }

    suspend fun validateCustomer(
        category: BillCategoryType,
        provider: BillProvider,
        customerId: String
    ): CustomerValidationInfo {
        activeServiceTxCount.incrementAndGet()
        return try {
            withContext(Dispatchers.IO) {
        val clean = customerId.trim()
        val idCheck = Formatters.validateBillCustomerId(category, clean)
        if (!idCheck.valid) {
            return@withContext CustomerValidationInfo(
                valid = false,
                errorMessage = idCheck.error
            )
        }

        val cacheKey = "${category.name}:${provider.code}:$clean"
        val now = System.currentTimeMillis()
        validatedCustomerCache[cacheKey]?.let { (cachedAt, cachedInfo) ->
            if (now - cachedAt < 5 * 60_000L && cachedInfo.valid) {
                return@withContext cachedInfo
            }
        }

        val user = _currentUser.value
        val sessionBearer = sessionBearerToken()

        if ((category == BillCategoryType.ELECTRICITY || category == BillCategoryType.CABLE_TV)) {
            // 1. Primary Render server user endpoint: POST /api/bills/validate-customer
            if ("validate_customer" !in missingBillEndpoints) {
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

                if (directResp != null && (directResp.code() == 404 || directResp.code() == 405)) {
                    missingBillEndpoints.add("validate_customer")
                } else if (directResp != null) {
                    val body = directResp.body()
                    if (directResp.isSuccessful && body?.bool("valid") != false) {
                        val data = body?.obj("data") ?: body
                        val name = data?.str("customerName", "customer_name", "name")
                        if (!name.isNullOrBlank()) {
                            val info = CustomerValidationInfo(
                                valid = true,
                                customerName = name,
                                customerAddress = data.str("customerAddress", "address") ?: provider.name,
                                accountStatus = data.str("status", "accountStatus") ?: "ACTIVE"
                            )
                            validatedCustomerCache[cacheKey] = now to info
                            return@withContext info
                        }
                    }
                    if (directResp.code() != 401 && directResp.code() != 403) {
                        return@withContext CustomerValidationInfo(
                            valid = false,
                            errorMessage = parseJsonResponseError(directResp, "Customer validation failed (${directResp.code()}).")
                        )
                    }
                }
            }

            // 2. Fallback to user-session verify routes if /api/bills/validate-customer is missing
            val fallbackKey = if (category == BillCategoryType.ELECTRICITY) "verify_elec" else "verify_cable"
            if (sessionBearer != null && fallbackKey !in missingBillEndpoints) {
                val resp = runCatching {
                    when (category) {
                        BillCategoryType.ELECTRICITY -> providerApi.verifyElectricityMeterUserSession(
                            bearer = sessionBearer,
                            body = ElectricityVerifyApiRequest(disco = provider.code, meterNumber = clean, userId = user?.uid),
                            userIdHeader = user?.uid
                        )
                        BillCategoryType.CABLE_TV -> providerApi.verifyCableSmartcardUserSession(
                            bearer = sessionBearer,
                            body = CableVerifyApiRequest(provider = provider.code, smartcardNumber = clean, userId = user?.uid),
                            userIdHeader = user?.uid
                        )
                        else -> null
                    }
                }.getOrNull()
                if (resp != null && (resp.code() == 404 || resp.code() == 405)) {
                    missingBillEndpoints.add(fallbackKey)
                } else if (resp != null && resp.isSuccessful) {
                    val data = resp.body()?.obj("data") ?: resp.body()
                    val info = CustomerValidationInfo(
                        valid = true,
                        customerName = data?.str("customerName", "customer_name", "name") ?: "Verified Customer",
                        customerAddress = data?.str("customerAddress", "address") ?: provider.name,
                        accountStatus = data?.str("status", "accountStatus") ?: "ACTIVE"
                    )
                    validatedCustomerCache[cacheKey] = now to info
                    return@withContext info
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
        } finally {
            activeServiceTxCount.decrementAndGet()
        }
    }

    private suspend fun sendBillPaymentRequest(
        sessionBearer: String,
        user: UserProfile,
        category: BillCategoryType,
        provider: BillProvider,
        plan: BillPlan?,
        cleanCustomer: String,
        amount: Double,
        charge: Double,
        meterType: String?
    ): Pair<Response<JsonObject>?, Throwable?> {
        var networkErr: Throwable? = null
        var resp: Response<JsonObject>? = null

        // 1. Primary Render server user endpoint: POST /api/bills/pay
        if ("pay_engine" !in missingBillEndpoints) {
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
                if (resp != null && (resp.code() == 404 || resp.code() == 405)) {
                    missingBillEndpoints.add("pay_engine")
                }
            } catch (ex: Exception) {
                networkErr = ex
            }
        }

        // 1b. Secondary Render internal routes (/api/services/vtu, /api/services/bill, /api/services/education)
        val svcKey = "services_${category.name.lowercase()}"
        if ((resp == null || resp.code() == 404 || resp.code() == 405) && svcKey !in missingBillEndpoints) {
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
            if (altResp != null && (altResp.code() == 404 || altResp.code() == 405)) {
                missingBillEndpoints.add(svcKey)
            } else if (altResp != null) {
                resp = altResp
            }
        }

        // 2. Secondary user-session endpoints if previous routes were 404
        val legacyKey = "legacy_${category.name.lowercase()}"
        if ((resp == null || resp.code() == 404 || resp.code() == 405) &&
            legacyKey !in missingBillEndpoints &&
            (category == BillCategoryType.DATA || category == BillCategoryType.ELECTRICITY || category == BillCategoryType.CABLE_TV)
        ) {
            val idempotency = UUID.randomUUID().toString()
            val sessionAltResp = runCatching {
                when (category) {
                    BillCategoryType.DATA -> providerApi.purchaseDataUserSession(
                        bearer = sessionBearer,
                        idempotencyKey = idempotency,
                        body = DataPurchaseApiRequest(
                            network = provider.code,
                            phone = cleanCustomer,
                            planId = plan?.id ?: "1",
                            userId = user.uid
                        ),
                        userIdHeader = user.uid
                    )
                    BillCategoryType.ELECTRICITY -> providerApi.payElectricityUserSession(
                        bearer = sessionBearer,
                        idempotencyKey = idempotency,
                        body = ElectricityPayApiRequest(
                            disco = provider.code,
                            meterNumber = cleanCustomer,
                            meterType = meterType ?: "PREPAID",
                            amount = amount,
                            phone = user.phoneNumber,
                            userId = user.uid
                        ),
                        userIdHeader = user.uid
                    )
                    BillCategoryType.CABLE_TV -> providerApi.payCableUserSession(
                        bearer = sessionBearer,
                        idempotencyKey = idempotency,
                        body = CablePayApiRequest(
                            provider = provider.code,
                            smartcardNumber = cleanCustomer,
                            packageCode = plan?.id ?: "default",
                            phone = user.phoneNumber,
                            userId = user.uid
                        ),
                        userIdHeader = user.uid
                    )
                    else -> null
                }
            }.getOrNull()
            if (sessionAltResp != null && (sessionAltResp.code() == 404 || sessionAltResp.code() == 405)) {
                missingBillEndpoints.add(legacyKey)
            } else if (sessionAltResp != null) {
                resp = sessionAltResp
            }
        }

        return resp to networkErr
    }

    suspend fun executeBillPayment(
        category: BillCategoryType,
        provider: BillProvider,
        plan: BillPlan?,
        customerId: String,
        amount: Double,
        meterType: String?,
        pinInput: String?
    ): Result<WalletTransaction> {
        activeServiceTxCount.incrementAndGet()
        return try {
            withContext(Dispatchers.IO) {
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
        if (category == BillCategoryType.ELECTRICITY) {
            val elecCheck = Formatters.validateElectricityAmount(amount)
            if (!elecCheck.valid) {
                return@withContext Result.failure(IllegalArgumentException(elecCheck.error))
            }
        }

        val idCheck = Formatters.validateBillCustomerId(category, customerId)
        if (!idCheck.valid) {
            return@withContext Result.failure(IllegalArgumentException(idCheck.error))
        }

        val charge = if (category == BillCategoryType.CABLE_TV) 100.0 else 0.0
        val total = amount + charge
        val txType = when (category) {
            BillCategoryType.DATA -> TransactionType.VTU_DATA
            BillCategoryType.ELECTRICITY -> TransactionType.UTILITY_ELECTRICITY
            BillCategoryType.CABLE_TV -> TransactionType.CABLE_TV
            BillCategoryType.EDUCATION -> TransactionType.EDUCATION_PIN
        }
        val title = plan?.planName ?: "${provider.name} ${category.label}"

        refreshSupabaseSessionIfPossible(force = false)
        var sessionBearer = sessionBearerToken()

        if (isLiveSessionActive()) {
            val cleanCustomer = customerId.trim()
            if (sessionBearer == null) {
                return@withContext Result.failure(
                    IllegalStateException("Your SmartLink NG session has expired. Please sign out and sign in again to continue.")
                )
            }
            var (resp, networkErr) = sendBillPaymentRequest(
                sessionBearer = sessionBearer,
                user = user,
                category = category,
                provider = provider,
                plan = plan,
                cleanCustomer = cleanCustomer,
                amount = amount,
                charge = charge,
                meterType = meterType
            )

            if (resp != null && resp.code() == 401) {
                refreshSupabaseSessionIfPossible(force = true)
                sessionBearerToken()?.let { refreshedBearer ->
                    sessionBearer = refreshedBearer
                    val retryResult = sendBillPaymentRequest(
                        sessionBearer = refreshedBearer,
                        user = user,
                        category = category,
                        provider = provider,
                        plan = plan,
                        cleanCustomer = cleanCustomer,
                        amount = amount,
                        charge = charge,
                        meterType = meterType
                    )
                    resp = retryResult.first
                    networkErr = retryResult.second
                }
            }

            if (resp == null && networkErr != null) {
                return@withContext Result.failure(IllegalStateException("Payment gateway network error: ${sanitizeUserMessage(networkErr?.localizedMessage ?: "Connection failed")}"))
            }

            val finalResp = resp
            if (finalResp != null && finalResp.isSuccessful && finalResp.body()?.bool("success") != false) {
                val body = finalResp.body()
                val data = body?.obj("data") ?: body
                val ref = body?.str("smartlinkReference", "reference", "transactionId")
                    ?: data?.str("smartlinkReference", "reference", "id")
                    ?: "SL-BILL-${(100000..999999).random()}"
                val token = data?.str("token", "stsToken", "pin", "providerReference")
                    ?: body?.str("token", "stsToken", "pin")
                    ?: ""
                val before = user.walletBalance
                val responseBalance = body?.deepDbl("balanceAfter", "walletBalance", "balance")
                val after = responseBalance ?: (before - total).coerceAtLeast(0.0)
                val updatedUser = user.copy(walletBalance = after)
                db.updateUser(updatedUser)
                if (responseBalance == null) {
                    triggerBackgroundBalanceRefresh(user.uid, sessionBearer)
                }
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
                    portal = "SmartLink NG"
                )
                db.insertTransaction(tx)
                loadUserSession(updatedUser)
                return@withContext Result.success(tx)
            } else if (finalResp != null) {
                val bodyErr = finalResp.body()?.str("errorMessage", "error", "message")?.let { sanitizeUserMessage(it) }
                val errMsg = bodyErr?.takeIf { it.isNotBlank() }
                    ?: parseJsonResponseError(finalResp, "Payment failed (${finalResp.code()}).")
                return@withContext Result.failure(IllegalStateException(errMsg))
            } else {
                return@withContext Result.failure(
                    IllegalStateException("Unable to reach the ${category.label.lowercase()} payment service right now. Please try again shortly.")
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
            portal = "SmartLink NG"
        )
        db.insertTransaction(tx)
        loadUserSession(updatedUser)
        Result.success(tx)
            }
        } finally {
            activeServiceTxCount.decrementAndGet()
        }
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
        val cleanMessage = sanitizeUserMessage(rawMessage)

        if (httpCode == 408 || httpCode == 429 || httpCode >= 500 || outageMarkers.any { combined.contains(it) }) {
            return ProviderAttemptResult(
                kind = ProviderOutcomeKind.PROVIDER_UNREACHABLE,
                errorObj = errObj,
                message = cleanMessage,
                httpCode = httpCode
            )
        }

        if (httpCode == 400 || httpCode == 422) {
            return ProviderAttemptResult(
                kind = ProviderOutcomeKind.INVALID_OR_NOT_FOUND,
                errorObj = errObj,
                message = cleanMessage,
                httpCode = httpCode
            )
        }

        return ProviderAttemptResult(
            kind = ProviderOutcomeKind.OTHER_ERROR,
            errorObj = errObj,
            message = cleanMessage,
            httpCode = httpCode
        )
    }

    private fun isApiKeyAuthError(attempt: ProviderAttemptResult): Boolean {
        val msg = attempt.message.lowercase()
        return attempt.httpCode == 401 ||
            attempt.httpCode == 403 ||
            msg.contains("unauthorized")
    }

    private fun buildSessionOrProviderErrorMessage(rawServerMessage: String?): String {
        val detail = rawServerMessage?.takeIf { it.isNotBlank() }?.let { sanitizeUserMessage(it) }
        return if (detail != null) {
            "$detail. If your login session expired, sign out and sign back in."
        } else {
            "Unable to authenticate your SmartLink session. Please sign out and sign back in to reconnect."
        }
    }

    private suspend fun callUserSessionVerificationEndpoint(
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
                VerificationType.NIN -> providerApi.verifyNinUserSession(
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
                    userIdHeader = userId
                )
                VerificationType.BVN, VerificationType.BVN_PHONE -> providerApi.verifyBvnUserSession(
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
                    userIdHeader = userId
                )
                VerificationType.CAC -> providerApi.verifyCacUserSession(
                    bearer = bearerHeader,
                    idempotencyKey = idempotency,
                    body = CacVerifyApiRequest(rcNumber = cleanId, userId = userId),
                    userIdHeader = userId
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
        if (verifyEngineMissingOnBackend && serviceType != VerificationType.CAC) {
            return null
        }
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
                if (serviceType != VerificationType.CAC) {
                    verifyEngineMissingOnBackend = true
                }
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
                return engineAttempt
            }
            val sessionAttempt = callUserSessionVerificationEndpoint(
                bearerHeader = sessionBearer,
                userId = userId,
                serviceType = serviceType,
                cleanId = cleanId,
                formatKey = formatKey,
                providerName = providerName
            )
            if (!isApiKeyAuthError(sessionAttempt)) {
                return sessionAttempt
            }
            return ProviderAttemptResult(
                kind = ProviderOutcomeKind.OTHER_ERROR,
                errorObj = sessionAttempt.errorObj,
                message = buildSessionOrProviderErrorMessage(sessionAttempt.message),
                httpCode = sessionAttempt.httpCode
            )
        }

        return ProviderAttemptResult(
            kind = ProviderOutcomeKind.OTHER_ERROR,
            message = buildSessionOrProviderErrorMessage(null),
            httpCode = 401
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
                portal = "SmartLink NG"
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
    ): Result<VerificationRecord> {
        activeServiceTxCount.incrementAndGet()
        return try {
            withContext(Dispatchers.IO) {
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

        refreshSupabaseSessionIfPossible(force = false)
        var sessionBearer = sessionBearerToken()
            ?: return@withContext Result.failure(
                IllegalStateException("Your SmartLink NG session has expired. Please sign out and sign in again to verify.")
            )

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
        var primaryAttempt = callVerificationProvider(
            userId = user.uid,
            serviceType = serviceType,
            cleanId = cleanId,
            slipFormat = slipFormat,
            formatKey = formatKey,
            fee = fee,
            providerName = if (supportsFailover) "identro" else "cac",
            explicitEngineProviderId = null
        )

        if (primaryAttempt.httpCode == 401) {
            refreshSupabaseSessionIfPossible(force = true)
            sessionBearerToken()?.let { refreshedBearer ->
                sessionBearer = refreshedBearer
                primaryAttempt = callVerificationProvider(
                    userId = user.uid,
                    serviceType = serviceType,
                    cleanId = cleanId,
                    slipFormat = slipFormat,
                    formatKey = formatKey,
                    fee = fee,
                    providerName = if (supportsFailover) "identro" else "cac",
                    explicitEngineProviderId = null
                )
            }
        }

        var resolvedProviderLabel = if (supportsFailover) "SmartLink Registry" else "CAC Registry"
        var finalAttempt = primaryAttempt

        if (primaryAttempt.kind == ProviderOutcomeKind.INVALID_OR_NOT_FOUND) {
            // STRICT RULE: Do NOT contact backup channel when ID is invalid or record not found!
            if (serviceType == VerificationType.NIN || serviceType == VerificationType.BVN || serviceType == VerificationType.BVN_PHONE) {
                applyInvalidIdFeeDeduction(user, sessionBearer, serviceType, cleanId, slipFormat, "SmartLink Registry", primaryAttempt)
                return@withContext Result.failure(
                    IllegalArgumentException(
                        "Invalid ${serviceType.name.replace("_", " ")} or record not found. A ₦50 lookup fee has been deducted from your wallet."
                    )
                )
            }
            return@withContext Result.failure(
                IllegalArgumentException(sanitizeUserMessage(primaryAttempt.message).ifBlank { "Record not found or invalid ID." })
            )
        }

        if (primaryAttempt.kind == ProviderOutcomeKind.OTHER_ERROR) {
            return@withContext Result.failure(IllegalStateException(sanitizeUserMessage(primaryAttempt.message)))
        }

        // 2. Failover ONLY when primary channel failed / was unreachable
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
            resolvedProviderLabel = "SmartLink Registry"

            when (backupAttempt.kind) {
                ProviderOutcomeKind.INVALID_OR_NOT_FOUND -> {
                    applyInvalidIdFeeDeduction(user, sessionBearer, serviceType, cleanId, slipFormat, "SmartLink Registry", backupAttempt)
                    return@withContext Result.failure(
                        IllegalArgumentException(
                            "Invalid ${serviceType.name.replace("_", " ")} or record not found. A ₦50 lookup fee has been deducted from your wallet."
                        )
                    )
                }
                ProviderOutcomeKind.PROVIDER_UNREACHABLE -> {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Verification service is currently unreachable. No fee was deducted. Please try again shortly."
                        )
                    )
                }
                ProviderOutcomeKind.OTHER_ERROR -> {
                    return@withContext Result.failure(IllegalStateException(sanitizeUserMessage(backupAttempt.message)))
                }
                ProviderOutcomeKind.SUCCESS -> Unit
            }
        } else if (primaryAttempt.kind == ProviderOutcomeKind.PROVIDER_UNREACHABLE) {
            return@withContext Result.failure(
                IllegalStateException("Verification service is currently unreachable: ${sanitizeUserMessage(primaryAttempt.message)}")
            )
        }

        val body = finalAttempt.body
        val primaryData = body?.obj("data", "slipData", "slip_data", "verificationData", "verification_data", "result") ?: body
        val nestedEntity = primaryData?.obj("entity", "record", "ninData", "bvnData", "nin", "bvn", "bioData", "biodata", "holder", "applicant", "result", "raw")
        val data = nestedEntity ?: primaryData

        val rawSurname = data?.str("surname", "lastname", "last_name", "family_name")
            ?: primaryData?.str("surname", "lastname", "last_name", "family_name")
            ?: body?.str("surname", "lastname", "last_name", "family_name")
        val rawFirstName = data?.str("firstName", "firstname", "first_name", "given_name")
            ?: primaryData?.str("firstName", "firstname", "first_name", "given_name")
            ?: body?.str("firstName", "firstname", "first_name", "given_name")
        val rawOtherName = data?.str("middleName", "middlename", "middle_name", "otherName", "othername", "other_name", "otherNames", "othernames", "other_names")
            ?: primaryData?.str("middleName", "middlename", "middle_name", "otherName", "othername", "other_name", "otherNames", "othernames", "other_names")
            ?: body?.str("middleName", "middlename", "middle_name", "otherName", "othername", "other_name", "otherNames", "othernames", "other_names")
        val rawFullName = data?.str("fullName", "full_name", "accountName", "companyName", "name")
            ?: primaryData?.str("fullName", "full_name", "accountName", "companyName", "name")
            ?: body?.str("fullName", "full_name", "accountName", "companyName", "name")

        val isPremiumNinSlip = serviceType != VerificationType.BVN &&
            serviceType != VerificationType.BVN_PHONE &&
            serviceType != VerificationType.CAC &&
            (slipFormat.contains("Premium", true) || slipFormat.contains("Card", true) || slipFormat.contains("White", true))

        val resolvedNames = Formatters.resolveOverlayNames(
            surname = rawSurname,
            firstName = rawFirstName,
            otherName = rawOtherName,
            fullName = rawFullName ?: extraName.takeIf { it.isNotBlank() }
        )

        val fullName = if (isPremiumNinSlip) {
            resolvedNames.canonicalFullName.ifBlank { extraName.ifBlank { "Verified Identity Holder" } }
        } else {
            rawFullName
                ?: listOfNotNull(rawSurname, rawFirstName, rawOtherName)
                    .joinToString(" ")
                    .ifBlank { extraName.ifBlank { "Verified Identity Holder" } }
        }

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
        val responseBalance = body?.deepDbl("balanceAfter", "walletBalance", "balance")
        val after = responseBalance ?: (before - fee).coerceAtLeast(0.0)
        val updatedUser = user.copy(walletBalance = after)
        db.updateUser(updatedUser)
        if (responseBalance == null) {
            triggerBackgroundBalanceRefresh(user.uid, sessionBearer)
        }

        val rawResolvedProvider = data?.str("provider", "providerName", "gateway")
            ?: primaryData?.str("provider", "providerName", "gateway")
            ?: body?.str("provider", "providerName")
            ?: resolvedProviderLabel
        val resolvedProvider = sanitizeProviderLabel(rawResolvedProvider)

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
            photoBase64 = cleanPhoto,
            surname = resolvedNames.topSurnameLine.uppercase(),
            firstName = resolvedNames.firstName.uppercase(),
            middleName = resolvedNames.otherName.uppercase(),
            maritalStatus = data?.str("maritalStatus", "marital_status")
                ?: primaryData?.str("maritalStatus", "marital_status") ?: "",
            enrolmentInstitution = data?.str("enrolmentInstitution", "enrolment_institution", "institution", "bank")
                ?: primaryData?.str("enrolmentInstitution", "enrolment_institution", "institution", "bank") ?: "",
            enrolmentBranch = data?.str("enrolmentBranch", "enrolment_branch", "branch")
                ?: primaryData?.str("enrolmentBranch", "enrolment_branch", "branch") ?: "",
            originState = data?.str("originState", "origin_state", "stateOfOrigin", "state_of_origin", "birthstate", "state")
                ?: primaryData?.str("originState", "origin_state", "stateOfOrigin", "state_of_origin", "birthstate", "state") ?: "",
            originLga = data?.str("originLga", "origin_lga", "lgaOfOrigin", "lga_of_origin", "birthlga", "lga")
                ?: primaryData?.str("originLga", "origin_lga", "lgaOfOrigin", "lga_of_origin", "birthlga", "lga") ?: "",
            residenceState = data?.str("residenceState", "residence_state", "stateOfResidence", "state_of_residence", "state")
                ?: primaryData?.str("residenceState", "residence_state", "stateOfResidence", "state_of_residence", "state") ?: "",
            residenceLga = data?.str("residenceLga", "residence_lga", "lgaOfResidence", "lga_of_residence", "lga")
                ?: primaryData?.str("residenceLga", "residence_lga", "lgaOfResidence", "lga_of_residence", "lga") ?: ""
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
            portal = "SmartLink NG"
        )
        loadUserSession(updatedUser)
        Result.success(record)
            }
        } finally {
            activeServiceTxCount.decrementAndGet()
        }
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

    private fun isValidPhotoString(raw: String): Boolean {
        val t = raw.trim().removeSurrounding("\"")
        if (t.isBlank()) return false
        val lower = t.lowercase()
        if (lower in setOf("null", "none", "n/a", "na", "undefined", "false", "true", "-", "[object object]")) {
            return false
        }
        return t.startsWith("http://", true) ||
            t.startsWith("https://", true) ||
            t.startsWith("data:image", true) ||
            t.startsWith("/") ||
            t.length >= 32
    }

    private fun isLikelyBase64Image(raw: String): Boolean {
        val trimmed = raw.trim().removeSurrounding("\"")
        if (trimmed.isBlank()) return false
        if (trimmed.startsWith("data:image/", ignoreCase = true)) return true
        val stripped = trimmed
            .replace("\\/", "/")
            .replace("\\n", "")
            .replace("\\r", "")
            .replace("\\s+".toRegex(), "")
        if (
            stripped.startsWith("/9j/") ||
            stripped.startsWith("iVBOR", ignoreCase = false) ||
            stripped.startsWith("R0lGOD", ignoreCase = false) ||
            stripped.startsWith("UklGR", ignoreCase = false)
        ) {
            return true
        }
        return !stripped.startsWith("http://", true) &&
            !stripped.startsWith("https://", true) &&
            !stripped.contains("://") &&
            stripped.length >= 100 &&
            stripped.all { it.isLetterOrDigit() || it == '+' || it == '/' || it == '=' || it == '-' || it == '_' }
    }

    private fun decodeByteArrayJsonObject(obj: JsonObject): String? {
        val arr = obj["data"] as? JsonArray ?: return null
        if (arr.size < 64) return null
        val bytes = ByteArray(arr.size)
        for (i in arr.indices) {
            val v = (arr[i] as? JsonPrimitive)?.intOrNull ?: return null
            bytes[i] = v.toByte()
        }
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun extractPhotoCandidate(root: JsonElement?, depth: Int = 0): String? {
        if (root == null || depth > 6) return null
        val photoKeys = setOf(
            "photo", "photobase64", "photo_base64", "passport", "passportphoto", "passport_photo",
            "passporturl", "passport_url", "passportimage", "passport_image", "passportbase64", "passport_base64",
            "portrait", "portraitimage", "portrait_image", "portraitbase64", "portrait_base64", "portraiturl", "portrait_url",
            "image", "imagebase64", "image_base64", "photourl", "photo_url", "imageurl", "image_url",
            "photograph", "picture", "picturebase64", "picture_base64", "pictureurl", "picture_url",
            "avatar", "headshot", "face", "faceimage", "face_image", "facialimage", "facial_image",
            "facialphoto", "facial_photo", "biometricphoto", "biometric_photo", "base64image", "base64_image",
            "ninphoto", "nin_photo", "ninimage", "nin_image", "bvnphoto", "bvn_photo", "bvnimage", "bvn_image",
            "userphoto", "user_photo", "profilephoto", "profile_photo", "profileimage", "profile_image",
            "holderphoto", "holder_photo", "slipphoto", "slip_photo", "selfie", "selfieurl", "selfie_url",
            "img", "photo_data", "photodata", "imagedata", "image_data", "photoimg", "photo_img"
        )
        when (root) {
            is JsonObject -> {
                for ((key, value) in root) {
                    if (key.lowercase() in photoKeys) {
                        when (value) {
                            is JsonPrimitive -> {
                                val text = value.contentOrNull?.trim().orEmpty()
                                if (isValidPhotoString(text)) return text
                            }
                            is JsonObject -> {
                                decodeByteArrayJsonObject(value)?.let { return it }
                                val nested = value.str("base64", "data", "url", "uri", "src", "value", "image", "photo", "content")
                                if (!nested.isNullOrBlank() && isValidPhotoString(nested)) return nested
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
                if (depth == 0) {
                    return scanAnyBase64ImageSignature(root)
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

    private fun scanAnyBase64ImageSignature(root: JsonElement?, depth: Int = 0): String? {
        if (root == null || depth > 6) return null
        when (root) {
            is JsonPrimitive -> {
                val text = root.contentOrNull?.trim().orEmpty()
                if (text.length >= 64 && (
                        text.startsWith("data:image/", ignoreCase = true) ||
                            text.startsWith("/9j/") ||
                            text.startsWith("iVBOR") ||
                            text.startsWith("R0lGOD") ||
                            text.startsWith("UklGR")
                        )
                ) {
                    return text
                }
            }
            is JsonObject -> {
                for ((_, value) in root) {
                    val found = scanAnyBase64ImageSignature(value, depth + 1)
                    if (!found.isNullOrBlank()) return found
                }
            }
            is JsonArray -> {
                for (elem in root) {
                    val found = scanAnyBase64ImageSignature(elem, depth + 1)
                    if (!found.isNullOrBlank()) return found
                }
            }
        }
        return null
    }

    private fun normalizeBase64(raw: String): String {
        val cleaned = raw.trim()
            .removeSurrounding("\"")
            .replace("\\/", "/")
            .replace("\\n", "")
            .replace("\\r", "")
        val stripped = cleaned
            .substringAfter("base64,", cleaned)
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
        if (!isValidPhotoString(raw)) return ""
        if (isLikelyBase64Image(raw)) {
            return normalizeBase64(raw)
        }
        val isHttpUrl = raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("https://", ignoreCase = true)
        val isRelativePath = raw.startsWith("/") && !raw.startsWith("/9j/")
        if (isHttpUrl || isRelativePath) {
            val fullUrl = if (isRelativePath) {
                SecretsConfig.providerApiBaseUrl.trimEnd('/') + raw
            } else {
                raw
            }
            val fetched = runCatching {
                val reqBuilder = Request.Builder().url(fullUrl).get()
                if (!sessionBearer.isNullOrBlank() && fullUrl.startsWith(SecretsConfig.providerApiBaseUrl.trimEnd('/'), ignoreCase = true)) {
                    reqBuilder.header("Authorization", sessionBearer)
                }
                val call = NetworkModule.httpClient.newCall(reqBuilder.build())
                call.timeout().timeout(6, TimeUnit.SECONDS)
                call.execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val ctype = resp.header("Content-Type")?.lowercase().orEmpty()
                    val bytes = resp.body?.bytes() ?: return@use null
                    ctype to bytes
                }
            }.getOrNull()
            if (fetched != null) {
                val (ctype, downloadedBytes) = fetched
                if (downloadedBytes.isNotEmpty()) {
                    if (ctype.contains("json") || ctype.contains("text")) {
                        val asText = downloadedBytes.toString(Charsets.UTF_8).trim()
                        val jsonExtracted = runCatching {
                            val elem = NetworkModule.json.parseToJsonElement(asText)
                            extractPhotoCandidate(elem)
                        }.getOrNull()
                        val target = jsonExtracted ?: asText
                        if (isLikelyBase64Image(target)) {
                            return normalizeBase64(target)
                        }
                    } else {
                        return Base64.encodeToString(downloadedBytes, Base64.NO_WRAP)
                    }
                }
            }
            return ""
        }
        return normalizeBase64(raw)
    }

    suspend fun fetchServerSlipPdfBytes(slipId: String): ByteArray? = withContext(Dispatchers.IO) {
        if (!isLiveSessionActive()) return@withContext null
        if (overlaySlipPdfMissingOnBackend && downloadSlipPdfMissingOnBackend) {
            return@withContext null
        }
        val user = _currentUser.value
        val sessionBearer = sessionBearerToken() ?: return@withContext null
        val record = _verifications.value.firstOrNull { it.id == slipId }
            ?: user?.let { db.getVerificationsForUser(it.uid).firstOrNull { rec -> rec.id == slipId } }

        withTimeoutOrNull(3_500L) {
            // 1. Primary server slip endpoint: POST /api/slips/generate-overlay-pdf (send photo once, not 5x)
            if (user != null && record != null && !overlaySlipPdfMissingOnBackend) {
                val isBvn = record.serviceType == VerificationType.BVN || record.serviceType == VerificationType.BVN_PHONE
                val slipTypeParam = when {
                    isBvn && record.slipFormat.contains("Card", ignoreCase = true) -> "BVN_CARD"
                    isBvn -> "BVN_SLIP"
                    record.slipFormat.contains("Regular", ignoreCase = true) -> "NIN_REGULAR"
                    else -> "NIN_PREMIUM_WHITE"
                }
                val isNinPremium = slipTypeParam == "NIN_PREMIUM_WHITE"
                val names = if (isNinPremium) {
                    Formatters.resolveOverlayNames(
                        surname = record.surname,
                        firstName = record.firstName,
                        otherName = record.middleName,
                        fullName = record.fullName
                    )
                } else null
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
                            fullName = names?.canonicalFullName?.ifBlank { record.fullName } ?: record.fullName,
                            surname = names?.topSurnameLine.orEmpty(),
                            firstName = names?.firstName.orEmpty(),
                            middleName = names?.otherName.orEmpty(),
                            otherName = names?.otherName.orEmpty(),
                            otherNames = names?.givenNamesLine.orEmpty(),
                            givenNames = names?.givenNamesLine.orEmpty(),
                            nin = if (!isBvn) record.verifiedId else "",
                            bvn = if (isBvn) record.verifiedId else "",
                            gender = record.gender,
                            dateOfBirth = record.dateOfBirth,
                            phoneNumber = record.phoneNumber,
                            stateOfOrigin = record.stateOfOrigin,
                            lga = record.lga,
                            address = record.address,
                            maritalStatus = record.maritalStatus,
                            enrolmentInstitution = record.enrolmentInstitution,
                            enrolmentBranch = record.enrolmentBranch,
                            originState = record.originState.ifBlank { record.stateOfOrigin },
                            originLga = record.originLga.ifBlank { record.lga },
                            residenceState = record.residenceState.ifBlank { record.stateOfOrigin },
                            residenceLga = record.residenceLga.ifBlank { record.lga },
                            idNumber = record.verifiedId,
                            photo = photoDataUri
                        )
                    )
                }.getOrNull()
                if (overlayResp != null) {
                    if (overlayResp.code() == 404 || overlayResp.code() == 405) {
                        overlaySlipPdfMissingOnBackend = true
                    } else if (overlayResp.isSuccessful) {
                        val contentType = overlayResp.headers()["content-type"]?.lowercase().orEmpty()
                        if (!contentType.contains("html") && !contentType.contains("json")) {
                            val bytes = overlayResp.body()?.bytes()
                            if (isValidPdfBytes(bytes)) return@withTimeoutOrNull bytes
                        }
                    }
                }
            }

            // 2. Fallback GET endpoint via user session
            if (!downloadSlipPdfMissingOnBackend) {
                val sessionResp = runCatching {
                    providerApi.downloadSlipPdfUserSession(sessionBearer, slipId, user?.uid)
                }.getOrNull()
                if (sessionResp != null) {
                    if (sessionResp.code() == 404 || sessionResp.code() == 405) {
                        downloadSlipPdfMissingOnBackend = true
                    } else if (sessionResp.isSuccessful) {
                        val bytes = sessionResp.body()?.bytes()
                        if (isValidPdfBytes(bytes)) return@withTimeoutOrNull bytes
                    }
                }
            }
            null
        }
    }

    suspend fun submitManualService(
        service: ServiceItem,
        fieldValues: Map<String, String>
    ): Result<CacFilingApplication> {
        activeServiceTxCount.incrementAndGet()
        return try {
            withContext(Dispatchers.IO) {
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

        refreshSupabaseSessionIfPossible(force = false)
        val bearer = sessionBearerToken()
        var filingId = "FIL-${(100000..999999).random()}"

        val cleanFields = fieldValues.entries
            .associate { (k, v) -> k to v.trim() }
            .filterValues { it.isNotBlank() }

        val applicantName = cleanFields["proprietorName"]
            ?: cleanFields["directorName"]
            ?: cleanFields["fullName"]
            ?: cleanFields["orgName"]
            ?: user.fullName
        val applicantPhone = cleanFields["proprietorPhone"]
            ?: cleanFields["directorPhone"]
            ?: cleanFields["contactPhone"]
            ?: cleanFields["phone"]
            ?: user.phoneNumber
        val contactEmail = cleanFields["contactEmail"]
            ?: cleanFields["email"]
            ?: user.email
        val proposed1 = cleanFields["proposedName1"]
            ?: cleanFields["orgName"]
            ?: cleanFields["currentName"]
            ?: service.name
        val proposed2 = cleanFields["proposedName2"]
            ?: cleanFields["projectType"]
            ?: cleanFields["newValue"]
            ?: ""
        val nature = cleanFields["natureOfBusiness"]
            ?: cleanFields["scope"]
            ?: cleanFields["fieldToModify"]
            ?: service.category.label

        val emailSubject = "SmartLink NG ${service.name} Request — $proposed1"
        val emailMessage = buildString {
            appendLine("New ${service.name} request submitted from SmartLink NG Android App.")
            appendLine("Applicant: $applicantName")
            appendLine("Reply-To Email: $contactEmail")
            appendLine("Account Email: ${user.email}")
            if (applicantPhone.isNotBlank()) appendLine("Phone / WhatsApp: $applicantPhone")
            appendLine("User ID: ${user.uid}")
            appendLine()
            appendLine("Request Details:")
            service.fields.forEach { field ->
                val value = cleanFields[field.name]
                if (!value.isNullOrBlank()) {
                    appendLine("- ${field.label}: $value")
                }
            }
        }

        val req = ManualServiceApiRequest(
            userId = user.uid,
            serviceId = service.id,
            serviceName = service.name,
            fee = fee,
            userEmail = user.email,
            email = contactEmail,
            userName = user.fullName,
            fullName = applicantName,
            applicantName = applicantName,
            applicantPhone = applicantPhone,
            phone = applicantPhone,
            serviceCategory = service.category.label,
            applicationType = service.name,
            proposedName1 = proposed1,
            proposedName2 = proposed2.takeIf { it.isNotBlank() },
            natureOfBusiness = nature,
            solutionFormat = cleanFields["solutionFormat"],
            targetCategory = cleanFields["targetCategory"],
            orgName = cleanFields["orgName"],
            projectType = cleanFields["projectType"],
            scope = cleanFields["scope"],
            contactPhone = applicantPhone,
            contactEmail = contactEmail,
            adminEmail = "support@smartlinkng.com.ng",
            notifyEmail = "support@smartlinkng.com.ng",
            to = "support@smartlinkng.com.ng",
            replyTo = contactEmail,
            sendEmail = true,
            notifyAdmin = true,
            emailAdmin = true,
            subject = emailSubject,
            message = emailMessage,
            formData = cleanFields,
            fields = cleanFields
        )

        val liveActive = isLiveSessionActive()
        if (liveActive || bearer != null) {
            if (liveActive && bearer == null) {
                return@withContext Result.failure(
                    IllegalStateException("Your SmartLink NG session has expired. Please sign out and sign in again to submit.")
                )
            }

            val candidates = mutableListOf<Pair<String, suspend () -> Response<JsonObject>>>()
            if (service.id.startsWith("ict_")) {
                candidates.add("manual_ict" to { backendApi.submitIctBuildRequest(bearer, req, user.uid) })
            }
            candidates.addAll(
                listOf(
                    "manual_primary" to { backendApi.submitManualServicePrimary(bearer, req, user.uid) },
                    "manual_base" to { backendApi.submitManualService(bearer, req, user.uid) },
                    "manual_services_alt" to { backendApi.submitManualServicesAlt(bearer, req, user.uid) },
                    "manual_services_base" to { backendApi.submitManualServicesBase(bearer, req, user.uid) },
                    "manual_v1" to { backendApi.submitManualV1(bearer, req, user.uid) }
                )
            )

            suspend fun tryDispatchOnce(): Response<JsonObject>? {
                for ((key, call) in candidates) {
                    if (key in missingBillEndpoints) continue
                    val attempt = runCatching { call() }.getOrNull()
                    if (attempt != null && (attempt.code() == 404 || attempt.code() == 405)) {
                        missingBillEndpoints.add(key)
                        continue
                    }
                    if (attempt != null) {
                        return attempt
                    }
                }
                return null
            }

            var resp = tryDispatchOnce()
            if (resp == null) {
                kotlinx.coroutines.delay(1_200L)
                resp = tryDispatchOnce()
            }

            if (resp == null) {
                if (liveActive) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Could not deliver your ${service.name} request to the server. Please check your connection, try again, or tap Send Copy via Email App."
                        )
                    )
                }
            } else if (!resp.isSuccessful) {
                return@withContext Result.failure(
                    IllegalStateException(parseJsonResponseError(resp, "Request submission failed (${resp.code()})."))
                )
            } else {
                resp.body()?.obj("data")?.str("id", "reference")?.let { filingId = it }
                    ?: resp.body()?.str("id", "reference")?.let { filingId = it }
            }
        }

        if (fee > 0.0 && user.walletBalance < fee) {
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
            if (liveActive) {
                triggerBackgroundBalanceRefresh(user.uid, bearer)
            }
        }

        val app = CacFilingApplication(
            id = filingId,
            userId = user.uid,
            serviceId = service.id,
            serviceName = service.name,
            proposedName1 = proposed1,
            proposedName2 = proposed2,
            natureOfBusiness = nature,
            applicantName = applicantName,
            applicantPhone = applicantPhone,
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
                    portal = if (liveActive) "LIVE_MANUAL_DESK" else "MANUAL_DESK"
                )
            )
        }

        loadUserSession(updatedUser)
        Result.success(app)
            }
        } finally {
            activeServiceTxCount.decrementAndGet()
        }
    }

    suspend fun requestSecurityOtp(purpose: String = "SECURITY_UPDATE"): Result<String> = withContext(Dispatchers.IO) {
        val user = _currentUser.value ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        val cleanEmail = user.email.trim().lowercase()
        val bearer = sessionBearerToken()

        if ("sec_otp" !in missingAuthEndpoints) {
            val secResp = runCatching {
                backendApi.requestSecurityOtp(
                    bearer = bearer,
                    userIdHeader = user.uid,
                    body = SecurityOtpRequest(email = cleanEmail, userId = user.uid, purpose = purpose)
                )
            }.getOrNull()

            if (secResp != null && (secResp.code() == 404 || secResp.code() == 405)) {
                missingAuthEndpoints.add("sec_otp")
            } else if (secResp != null) {
                if (secResp.isSuccessful && secResp.body()?.bool("success") != false) {
                    val msg = secResp.body()?.str("message")
                        ?: "A 6-digit verification OTP has been sent to $cleanEmail. Check your inbox and spam folder."
                    return@withContext Result.success(msg)
                }
                return@withContext Result.failure(
                    IllegalArgumentException(parseJsonResponseError(secResp, "Unable to send security OTP to $cleanEmail."))
                )
            }
        }

        sendForgotPasswordOtpOnly(cleanEmail)
    }

    suspend fun verifyOtpAndChangePassword(
        otpCode: String,
        newPassword: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val user = _currentUser.value ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        val result = verifyOtpAndResetPassword(user.email, otpCode, newPassword)
        result.onSuccess {
            sessionPasswordForBiometric = newPassword
            if (_biometricEnabled.value && _biometricSavedEmail.value.equals(user.email, ignoreCase = true)) {
                saveBiometricCredentials(user.email, newPassword)
            }
        }
        result
    }

    suspend fun verifyOtpAndSetTransactionPin(
        otpCode: String,
        newPin: String
    ): Result<UserProfile> = withContext(Dispatchers.IO) {
        val user = _currentUser.value ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
        val otpCheck = Formatters.validateOtp(otpCode)
        if (!otpCheck.valid) {
            return@withContext Result.failure(IllegalArgumentException(otpCheck.error))
        }
        val pinCheck = Formatters.validatePin(newPin)
        if (!pinCheck.valid) {
            return@withContext Result.failure(IllegalArgumentException(pinCheck.error))
        }

        val cleanOtp = otpCheck.formattedValue
        val cleanPin = pinCheck.formattedValue
        val cleanEmail = user.email.trim().lowercase()

        refreshSupabaseSessionIfPossible(force = false)
        val bearer = sessionBearerToken()
        val req = SetTransactionPinOtpRequest(
            userId = user.uid,
            email = cleanEmail,
            otp = cleanOtp,
            pin = cleanPin
        )

        var serverOtpVerified = false
        var primaryResp: Response<JsonObject>? = null
        if ("set_pin" !in missingAuthEndpoints) {
            val r = runCatching { backendApi.setTransactionPinWithOtp(bearer, user.uid, req) }.getOrNull()
            if (r != null && (r.code() == 404 || r.code() == 405)) {
                missingAuthEndpoints.add("set_pin")
            } else {
                primaryResp = r
            }
        }

        if (primaryResp == null && "set_pin_alt" !in missingAuthEndpoints) {
            val r = runCatching { backendApi.setPinAltWithOtp(bearer, user.uid, req) }.getOrNull()
            if (r != null && (r.code() == 404 || r.code() == 405)) {
                missingAuthEndpoints.add("set_pin_alt")
            } else {
                primaryResp = r
            }
        }

        if (primaryResp != null) {
            if (primaryResp.isSuccessful && primaryResp.body()?.bool("success") != false) {
                serverOtpVerified = true
            } else {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        parseJsonResponseError(primaryResp, "Invalid or expired OTP code. Please verify or request a new OTP.")
                    )
                )
            }
        }

        if (!serverOtpVerified && "verify_otp" !in missingAuthEndpoints) {
            val verifyResp = runCatching {
                backendApi.verifyOtp(VerifyOtpRequest(email = cleanEmail, otp = cleanOtp))
            }.getOrNull()
            if (verifyResp != null && (verifyResp.code() == 404 || verifyResp.code() == 405)) {
                missingAuthEndpoints.add("verify_otp")
            } else if (verifyResp != null) {
                if (verifyResp.isSuccessful && verifyResp.body()?.bool("success") != false) {
                    serverOtpVerified = true
                } else {
                    return@withContext Result.failure(
                        IllegalArgumentException(
                            parseJsonResponseError(verifyResp, "Invalid or expired OTP code. Please verify or request a new OTP.")
                        )
                    )
                }
            }
        }

        if (!serverOtpVerified) {
            val supApi = supabaseApi
            val anonKey = SecretsConfig.supabaseAnonKey
            if (supApi != null && anonKey != null) {
                val supVerify = runCatching {
                    supApi.verifyOtp(anonKey, SupabaseVerifyOtpRequest(type = "recovery", email = cleanEmail, token = cleanOtp))
                }.getOrNull()
                if (supVerify != null && supVerify.isSuccessful && !supVerify.body()?.accessToken.isNullOrBlank()) {
                    serverOtpVerified = true
                }
            }
        }

        if (!serverOtpVerified) {
            return@withContext Result.failure(
                IllegalStateException("OTP verification is required on the server before saving your Transaction PIN. Please check your 6-digit code or request a new OTP.")
            )
        }

        val updated = user.copy(
            hasTransactionPin = true,
            transactionPin = cleanPin,
            pinRequiredForTransactions = true
        )
        db.updateUser(updated)
        loadUserSession(updated)
        Result.success(updated)
    }

    fun setPinRequiredForTransactions(pinRequired: Boolean): Result<UserProfile> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not signed in."))
        if (pinRequired && !user.hasTransactionPin) {
            return Result.failure(IllegalArgumentException("Set a 4-digit PIN via email OTP first before enabling PIN protection."))
        }
        val updated = user.copy(pinRequiredForTransactions = pinRequired)
        db.updateUser(updated)
        loadUserSession(updated)
        return Result.success(updated)
    }

    suspend fun reconcilePaymentOrTransfer(
        reference: String? = null,
        expectedAmount: Double? = null
    ): Result<ReconciliationReport> = withContext(Dispatchers.IO) {
        val activeUser = _currentUser.value
            ?: return@withContext Result.failure(IllegalStateException("Please sign in to reconcile a payment or transfer."))

        val cleanRef = reference?.trim().orEmpty()
        val previousBalance = activeUser.walletBalance

        // Force-sync cloud wallet balance, virtual account deposits, and transaction history
        val syncResult = syncCloudData(
            forceCatalog = false,
            minIntervalMillis = 0L,
            allowDuringServiceTx = true
        )
        if (syncResult.isFailure && !isNetworkConnected(appContext)) {
            return@withContext Result.failure(
                IllegalStateException("No internet connection. Please reconnect to reconcile your transfer or payment with the cloud ledger.")
            )
        }

        val updatedUser = _currentUser.value ?: activeUser
        val syncedBalance = updatedUser.walletBalance
        val balanceDelta = syncedBalance - previousBalance
        val txList = _transactions.value

        var directMatchedTx: WalletTransaction? = null
        if (cleanRef.isNotBlank()) {
            val bearer = activeBearerToken()
            if (!bearer.isNullOrBlank()) {
                val directResp = runCatching { backendApi.getTransactionByReference(bearer, cleanRef) }.getOrNull()
                if (directResp != null && directResp.isSuccessful) {
                    val body = directResp.body()
                    val obj = body?.obj("transaction", "data", "result") ?: body
                    if (obj != null) {
                        val foundRef = obj.str("reference", "txRef", "transaction_id", "id") ?: cleanRef
                        val rawAmt = obj.dbl("amount", "total_amount", "totalAmount", "total") ?: (expectedAmount ?: 0.0)
                        val statusStr = (obj.str("status", "state") ?: "SUCCESS").uppercase()
                        val txStatus = when {
                            statusStr.contains("PEND") || statusStr.contains("PROC") -> TransactionStatus.PENDING
                            statusStr.contains("FAIL") || statusStr.contains("ERR") -> TransactionStatus.FAILED
                            statusStr.contains("REV") -> TransactionStatus.REVERSED
                            else -> TransactionStatus.SUCCESS
                        }
                        val serviceNameStr = obj.str("serviceName", "service_name", "title", "service") ?: "Reconciled Transaction"
                        val descStr = obj.str("description", "details", "narration") ?: foundRef
                        val rawPortal = obj.str("portal", "provider", "channel", "payment_method") ?: "SmartLink NG"
                        val txType = mapBackendTxType(
                            raw = (obj.str("entry_type", "type", "service_type") ?: "").uppercase(),
                            serviceName = serviceNameStr,
                            description = descStr,
                            portal = rawPortal,
                            sourceHint = null,
                            rawAmount = rawAmt
                        )
                        directMatchedTx = WalletTransaction(
                            id = obj.str("id", "_id") ?: "REC-$foundRef",
                            userId = updatedUser.uid,
                            reference = foundRef,
                            type = txType,
                            serviceName = sanitizeUserMessage(serviceNameStr),
                            description = sanitizeUserMessage(descStr),
                            amount = abs(rawAmt),
                            fee = abs(obj.dbl("fee", "charge") ?: 0.0),
                            balanceBefore = obj.dbl("wallet_balance_before", "balanceBefore") ?: syncedBalance,
                            balanceAfter = obj.dbl("wallet_balance_after", "balanceAfter") ?: syncedBalance,
                            status = txStatus,
                            recipientDetails = obj.str("recipient", "recipientDetails", "phone", "meter_number") ?: "",
                            tokenOrPin = obj.str("token", "pin") ?: "",
                            portal = sanitizePortalLabel(rawPortal),
                            createdAt = parseTimestampMillis(obj)
                        )
                    }
                }
            }
        }

        val matchedFromLedger = directMatchedTx ?: when {
            cleanRef.isNotBlank() -> txList.firstOrNull { tx ->
                tx.reference.equals(cleanRef, ignoreCase = true) ||
                    tx.id.equals(cleanRef, ignoreCase = true) ||
                    tx.reference.contains(cleanRef, ignoreCase = true) ||
                    tx.description.contains(cleanRef, ignoreCase = true)
            }
            expectedAmount != null && expectedAmount > 0.0 -> {
                txList.firstOrNull { tx ->
                    tx.type == TransactionType.WALLET_FUNDING && abs(tx.amount - expectedAmount) < 1.0
                } ?: txList.firstOrNull { tx ->
                    abs(tx.amount - expectedAmount) < 1.0
                }
            }
            else -> {
                txList.firstOrNull { tx -> tx.status == TransactionStatus.PENDING }
                    ?: txList.firstOrNull { tx -> tx.type == TransactionType.WALLET_FUNDING }
                    ?: txList.firstOrNull()
            }
        }

        val fundingCount = txList.count { it.type == TransactionType.WALLET_FUNDING }

        val (outcome, summary, needsAdmin) = when {
            balanceDelta >= 1.0 -> {
                Triple(
                    ReconciliationOutcome.BALANCE_CREDITED,
                    "Reconciliation succeeded: your wallet balance increased by ${Formatters.formatNaira(balanceDelta)} to ${Formatters.formatNaira(syncedBalance)}.",
                    false
                )
            }
            matchedFromLedger != null && matchedFromLedger.status == TransactionStatus.PENDING -> {
                Triple(
                    ReconciliationOutcome.PENDING_PROCESSING,
                    "Transaction ${matchedFromLedger.reference} (${matchedFromLedger.serviceName}, ${Formatters.formatNaira(matchedFromLedger.amount)}) is currently PENDING confirmation from the payment gateway or provider. If it stays pending after 15 minutes, please escalate to Admin.",
                    true
                )
            }
            matchedFromLedger != null && (matchedFromLedger.status == TransactionStatus.FAILED || matchedFromLedger.status == TransactionStatus.REVERSED) -> {
                Triple(
                    ReconciliationOutcome.FAILED_OR_REVERSED,
                    "Transaction ${matchedFromLedger.reference} (${matchedFromLedger.serviceName}, ${Formatters.formatNaira(matchedFromLedger.amount)}) is marked ${matchedFromLedger.status.name}. If your wallet or bank was debited without value, contact Admin with this reference for manual reconciliation.",
                    true
                )
            }
            matchedFromLedger != null -> {
                Triple(
                    ReconciliationOutcome.MATCHED_SUCCESS,
                    "Confirmed on cloud ledger: ${matchedFromLedger.serviceName} (${matchedFromLedger.reference}) for ${Formatters.formatNaira(matchedFromLedger.amount)} is SUCCESS. Current synced balance is ${Formatters.formatNaira(syncedBalance)}.",
                    false
                )
            }
            cleanRef.isNotBlank() || (expectedAmount != null && expectedAmount > 0.0) -> {
                val queryLabel = buildString {
                    if (cleanRef.isNotBlank()) append("ref \"$cleanRef\"")
                    if (expectedAmount != null && expectedAmount > 0.0) {
                        if (isNotEmpty()) append(" / ")
                        append(Formatters.formatNaira(expectedAmount))
                    }
                }
                Triple(
                    ReconciliationOutcome.NOT_FOUND_NEEDS_ADMIN,
                    "Cloud wallet and history sync completed (Balance: ${Formatters.formatNaira(syncedBalance)}), but no matching deposit or payment was found for $queryLabel. Please share your bank transfer receipt/session ID with Admin for manual reconciliation.",
                    true
                )
            }
            else -> {
                Triple(
                    ReconciliationOutcome.MATCHED_SUCCESS,
                    "Wallet and transaction ledger synced cleanly. Current balance: ${Formatters.formatNaira(syncedBalance)} ($fundingCount recent funding record(s) in the last 24 hours). Provide a transaction reference or transfer amount if you need to trace a missing deposit.",
                    false
                )
            }
        }

        Result.success(
            ReconciliationReport(
                outcome = outcome,
                queryReference = cleanRef,
                expectedAmount = expectedAmount,
                previousBalance = previousBalance,
                syncedBalance = syncedBalance,
                balanceDelta = balanceDelta,
                matchedTransaction = matchedFromLedger,
                recentFundingCount = fundingCount,
                summary = summary,
                needsAdminEscalation = needsAdmin
            )
        )
    }

    suspend fun requestBackendAiChat(
        userMessage: String,
        systemInstruction: String,
        context: String,
        history: List<AiChatHistoryTurnDto>
    ): Result<String> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (now < aiRouterCooldownUntilMillis) {
            return@withContext Result.failure(IllegalStateException("Backend AI router endpoint unavailable; falling back."))
        }

        val activeUser = _currentUser.value
            ?: return@withContext Result.failure(IllegalStateException("No active user session."))
        val bearer = activeBearerToken()

        val response = withTimeoutOrNull(18_000L) {
            runCatching {
                backendApi.chatWithAiRouter(
                    bearer = bearer,
                    userIdHeader = activeUser.uid,
                    body = AiServerChatRequest(
                        userMessage = userMessage,
                        systemInstruction = systemInstruction,
                        context = context,
                        history = history
                    )
                )
            }.getOrNull()
        } ?: return@withContext Result.failure(java.io.IOException("Backend AI router timed out or unreachable."))

        if (!response.isSuccessful) {
            if (response.code() == 404 || response.code() == 501) {
                aiRouterCooldownUntilMillis = System.currentTimeMillis() + 5L * 60L * 1000L
            }
            return@withContext Result.failure(
                IllegalStateException("Backend AI router returned HTTP ${response.code()}.")
            )
        }

        val body = response.body()
        if (body?.bool("success", "ok") == false || !body?.str("error").isNullOrBlank()) {
            return@withContext Result.failure(
                IllegalStateException(body?.str("error", "message") ?: "Backend AI router returned an error.")
            )
        }
        val dataObj = body?.obj("data", "result")
        val reply = body?.str("reply", "text", "message", "answer", "content")
            ?: dataObj?.str("reply", "text", "message", "answer", "content")

        val clean = reply?.trim().orEmpty()
        val lower = clean.lowercase()
        if (clean.isBlank() || (("configure" in lower || "missing" in lower || "not set" in lower) && "key" in lower)) {
            return@withContext Result.failure(IllegalStateException("Backend AI router unavailable or missing key."))
        }
        Result.success(clean)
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

    private fun sanitizeUserMessage(raw: String): String {
        val cleaned = raw
            .replace(Regex("https?://[^\\s]*onrender\\.com[^\\s]*", RegexOption.IGNORE_CASE), "SmartLink service")
            .replace(Regex("\\b(supabase|turso|identro|lumiid|bigisub|onrender|render)\\b", RegexOption.IGNORE_CASE), "SmartLink service")
            .replace(Regex("(SmartLink service\\s*[/,&]+\\s*)+SmartLink service", RegexOption.IGNORE_CASE), "SmartLink service")
            .replace(Regex("SmartLink service\\s+service", RegexOption.IGNORE_CASE), "SmartLink service")
            .trim()
        return cleaned.ifBlank { raw }
    }

    private fun sanitizeProviderLabel(raw: String?): String {
        val value = raw?.trim().orEmpty()
        if (value.isBlank()) return "SmartLink Registry"
        val lower = value.lowercase()
        val sensitive = listOf("supabase", "turso", "identro", "lumiid", "bigisub", "render", "express", "gotrue")
        return if (sensitive.any { lower.contains(it) }) "SmartLink Registry" else value
    }

    private fun sanitizePortalLabel(raw: String?): String {
        val value = raw?.trim().orEmpty()
        if (value.isBlank()) return "SmartLink NG"
        val lower = value.lowercase()
        val sensitive = listOf("supabase", "turso", "identro", "lumiid", "bigisub", "render", "express", "cloud_sync", "bill_payment_engine")
        return if (sensitive.any { lower.contains(it) }) "SmartLink NG" else value
    }

    private fun parseErrorBody(resp: Response<*>, fallback: String): String {
        val raw = runCatching { resp.errorBody()?.string() }.getOrNull() ?: return fallback
        val msg = runCatching {
            val elem = NetworkModule.json.parseToJsonElement(raw).jsonObject
            elem.str("error_description", "msg", "message", "error") ?: fallback
        }.getOrDefault(fallback)
        return sanitizeUserMessage(msg)
    }

    private fun parseJsonResponseError(resp: Response<JsonObject>, fallback: String): String {
        val raw = runCatching { resp.errorBody()?.string() }.getOrNull() ?: return fallback
        val msg = runCatching {
            val elem = NetworkModule.json.parseToJsonElement(raw).jsonObject
            elem.str("error", "message", "error_description", "msg") ?: fallback
        }.getOrDefault(fallback)
        return sanitizeUserMessage(msg)
    }

    private fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
