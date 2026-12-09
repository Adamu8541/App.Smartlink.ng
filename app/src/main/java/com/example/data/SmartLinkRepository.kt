package com.example.data

import android.content.Context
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
import com.example.network.BvnVerifyApiRequest
import com.example.network.CablePayApiRequest
import com.example.network.CableVerifyApiRequest
import com.example.network.CacVerifyApiRequest
import com.example.network.CloudSyncState
import com.example.network.CreateApiKeyRequest
import com.example.network.DataPurchaseApiRequest
import com.example.network.ElectricityPayApiRequest
import com.example.network.ElectricityVerifyApiRequest
import com.example.network.ExpressLoginRequest
import com.example.network.ExpressRegisterRequest
import com.example.network.JsonExtract.bool
import com.example.network.JsonExtract.dbl
import com.example.network.JsonExtract.deepDbl
import com.example.network.JsonExtract.obj
import com.example.network.JsonExtract.str
import com.example.network.ManualServiceApiRequest
import com.example.network.NetworkModule
import com.example.network.NinVerifyApiRequest
import com.example.network.ProviderHealthInfo
import com.example.network.SecretsConfig
import com.example.network.SupabaseRecoverRequest
import com.example.network.SupabaseRefreshRequest
import com.example.network.SupabaseSignInRequest
import com.example.network.SupabaseSignUpRequest
import com.example.network.TinVerifyApiRequest
import com.example.network.VninVerifyApiRequest
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.abs

class SmartLinkRepository(context: Context) {

    private val db = SmartLinkDatabaseHelper(context.applicationContext)
    private val backendApi = NetworkModule.backendApi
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

    private val _isDarkMode = MutableStateFlow(false)
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    private val _cloudSyncState = MutableStateFlow(CloudSyncState())
    val cloudSyncState: StateFlow<CloudSyncState> = _cloudSyncState.asStateFlow()

    private var cachedLiveVirtualAccount: VirtualAccountInfo? = null

    init {
        seedDemoAccountsIfNeeded()
        _isDarkMode.value = db.getPref("dark_mode") == "true"
        val savedUid = db.getPref("active_user_uid")
        if (!savedUid.isNullOrBlank()) {
            db.getUserByUid(savedUid)?.let { loadUserSession(it) }
        }
        updateCloudSyncSessionFlag()
    }

    private fun isDemoAccount(email: String): Boolean {
        val clean = email.trim().lowercase()
        return clean == "user@smartlinkng.com.ng" || clean == "admin@smartlinkng.com.ng"
    }

    private fun activeBearerToken(): String? {
        val sessionToken = db.getPref("backend_access_token")?.takeIf { it.isNotBlank() }
        val apiKey = SecretsConfig.developerApiKey
        return when {
            sessionToken != null -> "Bearer $sessionToken"
            apiKey != null -> "Bearer $apiKey"
            else -> null
        }
    }

    private fun isLiveSessionActive(): Boolean {
        val user = _currentUser.value ?: return false
        if (isDemoAccount(user.email)) return SecretsConfig.hasDeveloperApiKey
        return !db.getPref("backend_access_token").isNullOrBlank() || SecretsConfig.hasDeveloperApiKey
    }

    private fun updateCloudSyncSessionFlag() {
        _cloudSyncState.value = _cloudSyncState.value.copy(
            isLiveSession = isLiveSessionActive(),
            backendHost = SecretsConfig.displayBackendHost,
            supabaseConfigured = SecretsConfig.isSupabaseConfigured
        )
    }

    private fun seedDemoAccountsIfNeeded() {
        val demoEmail = "user@smartlinkng.com.ng"
        if (db.getUserByEmail(demoEmail) == null) {
            val demoUser = UserProfile(
                uid = "USR-DEMO-001",
                email = demoEmail,
                fullName = "Abubakar Muhammad",
                phoneNumber = "08031234567",
                role = UserRole.CUSTOMER,
                walletBalance = 25000.0,
                referralCode = "SML-934750",
                hasTransactionPin = true,
                pinRequiredForTransactions = false,
                transactionPin = "1234"
            )
            db.insertUser(demoUser, "SmartLink@2026")
            seedInitialHistory(demoUser)
        }
        val adminEmail = "admin@smartlinkng.com.ng"
        if (db.getUserByEmail(adminEmail) == null) {
            val adminUser = UserProfile(
                uid = "ADM-SUPER-001",
                email = adminEmail,
                fullName = "SmartLink Administrator",
                phoneNumber = "08085490982",
                role = UserRole.SUPER_ADMIN,
                walletBalance = 150000.0,
                referralCode = "SML-ADMIN",
                hasTransactionPin = true,
                pinRequiredForTransactions = false,
                transactionPin = "1234"
            )
            db.insertUser(adminUser, "Admin@2026")
            seedInitialHistory(adminUser)
        }
    }

    private fun seedInitialHistory(user: UserProfile) {
        val now = System.currentTimeMillis()
        db.insertTransaction(
            WalletTransaction(
                id = "TXN-SEED-${user.uid}-1",
                userId = user.uid,
                reference = "SL-FUND-901827",
                type = TransactionType.WALLET_FUNDING,
                serviceName = "Virtual Bank Funding",
                description = "Instant transfer via PalmPay Virtual Account",
                amount = user.walletBalance,
                balanceBefore = 0.0,
                balanceAfter = user.walletBalance,
                status = TransactionStatus.SUCCESS,
                recipientDetails = "PalmPay Gateway",
                portal = "VIRTUAL_ACCOUNT",
                createdAt = now - 3_600_000L * 18
            )
        )
        db.insertApiKey(
            DeveloperApiKey(
                id = "KEY-SEED-${user.uid}",
                userId = user.uid,
                name = "Default Production Key",
                prefix = "sml_live_",
                maskedKey = "sml_live_••••••••89a4",
                environment = "LIVE",
                status = "ACTIVE",
                createdAt = now - 3_600_000L * 48
            )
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
            return
        }
        val isAdmin = user.role == UserRole.ADMIN || user.role == UserRole.SUPER_ADMIN || user.role == UserRole.STAFF
        _transactions.value = db.getTransactionsForUser(user.uid)
        _verifications.value = db.getVerificationsForUser(user.uid)
        _cacApplications.value = db.getCacApplicationsForUser(user.uid, includeAll = isAdmin)
        _apiKeys.value = db.getApiKeysForUser(user.uid)
    }

    fun toggleDarkMode() {
        val next = !_isDarkMode.value
        _isDarkMode.value = next
        db.setPref("dark_mode", next.toString())
    }

    suspend fun syncCloudData(): Result<CloudSyncState> = withContext(Dispatchers.IO) {
        _cloudSyncState.value = _cloudSyncState.value.copy(isSyncing = true, lastError = null)
        try {
            // 1. Always fetch public gateway status & services catalog from hosted backend
            var serviceCount = _cloudSyncState.value.liveServicesCount
            val providersList = mutableListOf<ProviderHealthInfo>()

            runCatching { backendApi.getServicesCatalog() }.getOrNull()?.let { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body()
                    val arr = body?.get("services") as? JsonArray ?: body?.get("data") as? JsonArray
                    if (arr != null) serviceCount = arr.size
                }
            }

            runCatching { backendApi.getProvidersStatus() }.getOrNull()?.let { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body()
                    val arr = (body?.get("providers") as? JsonArray) ?: (body?.get("data") as? JsonArray)
                    arr?.forEach { elem ->
                        val o = runCatching { elem.jsonObject }.getOrNull() ?: return@forEach
                        val name = o.str("name", "provider", "id") ?: return@forEach
                        val status = o.str("status", "state") ?: "UNKNOWN"
                        val latency = o["latencyMs"]?.jsonPrimitive?.intOrNull ?: o["latency"]?.jsonPrimitive?.intOrNull
                        providersList.add(ProviderHealthInfo(name, status, latency))
                    }
                }
            }

            // 2. Refresh Supabase token if needed and sync user's wallet & transactions
            refreshSupabaseSessionIfPossible()
            val bearer = activeBearerToken()
            val initialUser = _currentUser.value
            if (bearer != null && initialUser != null && (!isDemoAccount(initialUser.email) || SecretsConfig.hasDeveloperApiKey)) {
                var activeUser: com.example.model.UserProfile = initialUser
                fetchBestBackendBalance(bearer, activeUser.uid)?.let { liveBal ->
                    val updated = activeUser.copy(walletBalance = liveBal)
                    db.updateUser(updated)
                    _currentUser.value = updated
                    activeUser = updated
                }

                runCatching { backendApi.getOrCreateVirtualAccount(bearer) }.getOrNull()?.let { resp ->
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

                val supabaseUid = db.getPref("supabase_uid")?.takeIf { it.isNotBlank() } ?: activeUser.uid

                val txRows = mutableListOf<JsonObject>()
                val txCalls: List<suspend () -> Response<JsonObject>> = listOf(
                    { backendApi.getTransactions(bearer) },
                    { backendApi.getTransactionsV1(bearer) },
                    { backendApi.getWalletTransactions(bearer) },
                    { backendApi.getWalletsTransactions(bearer) }
                )
                for (call in txCalls) {
                    val resp = runCatching { call() }.getOrNull()
                    if (resp != null && resp.isSuccessful) {
                        val arr = extractArrayFromJson(
                            resp.body(),
                            "transactions", "walletTransactions", "wallet_transactions", "history", "items", "rows", "records", "data"
                        )
                        if (arr != null && arr.isNotEmpty()) {
                            arr.forEach { elem -> runCatching { elem.jsonObject }.getOrNull()?.let { txRows.add(it) } }
                            break
                        }
                    }
                }
                val supApi = supabaseApi
                val anonKey = SecretsConfig.supabaseAnonKey
                if (txRows.isEmpty() && supApi != null && anonKey != null) {
                    val supTxResp = runCatching { supApi.getSupabaseTransactions(anonKey, bearer, "eq.$supabaseUid") }.getOrNull()
                    if (supTxResp != null && supTxResp.isSuccessful) {
                        supTxResp.body()?.forEach { elem -> runCatching { elem.jsonObject }.getOrNull()?.let { txRows.add(it) } }
                    }
                    if (txRows.isEmpty()) {
                        val supWalletTxResp = runCatching { supApi.getSupabaseWalletTransactions(anonKey, bearer, "eq.$supabaseUid") }.getOrNull()
                        if (supWalletTxResp != null && supWalletTxResp.isSuccessful) {
                            supWalletTxResp.body()?.forEach { elem -> runCatching { elem.jsonObject }.getOrNull()?.let { txRows.add(it) } }
                        }
                    }
                }

                txRows.forEach { o ->
                    val ref = o.str("reference", "ref", "txRef", "id") ?: return@forEach
                    val txId = o.str("id", "_id") ?: "TXN-$ref"
                    val rawAmt = o.dbl("amount", "totalAmount", "total") ?: 0.0
                    val amt = abs(rawAmt)
                    val fee = abs(o.dbl("fee", "charge") ?: 0.0)
                    val statusStr = (o.str("status", "state") ?: "SUCCESS").uppercase()
                    val txStatus = when {
                        statusStr.contains("PEND") || statusStr.contains("PROC") -> TransactionStatus.PENDING
                        statusStr.contains("FAIL") || statusStr.contains("ERR") || statusStr.contains("REV") -> TransactionStatus.FAILED
                        else -> TransactionStatus.SUCCESS
                    }
                    val typeStr = (o.str("type", "txType", "category") ?: "VTU_DATA").uppercase()
                    val txType = mapBackendTxType(typeStr)
                    db.insertTransaction(
                        WalletTransaction(
                            id = txId,
                            userId = activeUser.uid,
                            reference = ref,
                            type = txType,
                            serviceName = o.str("serviceName", "service_name", "title", "service") ?: "Cloud Transaction",
                            description = o.str("description", "details", "narration") ?: ref,
                            amount = amt,
                            fee = fee,
                            balanceBefore = o.dbl("balanceBefore", "balance_before") ?: activeUser.walletBalance,
                            balanceAfter = o.dbl("balanceAfter", "balance_after") ?: activeUser.walletBalance,
                            status = txStatus,
                            recipientDetails = o.str("recipient", "recipientDetails", "recipient_details", "target") ?: "",
                            tokenOrPin = o.str("token", "tokenOrPin", "token_or_pin", "pin") ?: "",
                            portal = o.str("portal") ?: "CLOUD_SYNC",
                            createdAt = parseTimestampMillis(o)
                        )
                    )
                }

                val verRows = mutableListOf<JsonObject>()
                val verCalls: List<suspend () -> Response<JsonObject>> = listOf(
                    { backendApi.getVerificationsV1(bearer) },
                    { backendApi.getVerifications(bearer) }
                )
                for (call in verCalls) {
                    val resp = runCatching { call() }.getOrNull()
                    if (resp != null && resp.isSuccessful) {
                        val arr = extractArrayFromJson(
                            resp.body(),
                            "verifications", "slips", "records", "items", "rows", "data"
                        )
                        if (arr != null && arr.isNotEmpty()) {
                            arr.forEach { elem -> runCatching { elem.jsonObject }.getOrNull()?.let { verRows.add(it) } }
                            break
                        }
                    }
                }
                if (verRows.isEmpty() && supApi != null && anonKey != null) {
                    val supVerResp = runCatching { supApi.getSupabaseVerifications(anonKey, bearer, "eq.$supabaseUid") }.getOrNull()
                    if (supVerResp != null && supVerResp.isSuccessful) {
                        supVerResp.body()?.forEach { elem -> runCatching { elem.jsonObject }.getOrNull()?.let { verRows.add(it) } }
                    }
                }
                verRows.forEach { o ->
                    val ref = o.str("reference", "trackingId", "tracking_id", "id") ?: return@forEach
                    val verId = o.str("id", "slipId", "slip_id") ?: "VER-$ref"
                    val rawType = (o.str("serviceType", "service_type", "type") ?: "NIN").uppercase()
                    val vType = when {
                        rawType.contains("BVN") && rawType.contains("PHONE") -> VerificationType.BVN_PHONE
                        rawType.contains("BVN") -> VerificationType.BVN
                        rawType.contains("CAC") -> VerificationType.CAC
                        rawType.contains("TIN") -> VerificationType.TIN
                        rawType.contains("BANK") -> VerificationType.BANK_ACCOUNT
                        rawType.contains("PASS") -> VerificationType.PASSPORT
                        else -> VerificationType.NIN
                    }
                    val verifiedVal = o.str("verifiedId", "verified_id", "nin", "bvn", "rcNumber", "accountNumber") ?: "*********"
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
                            slipFormat = o.str("slipFormat", "slip_format", "format") ?: "Official Registry Report",
                            fee = o.dbl("fee", "amount") ?: 0.0,
                            status = (o.str("status") ?: "SUCCESS").uppercase(),
                            providerName = o.str("providerName", "provider_name", "provider") ?: "SmartLink Registry",
                            createdAt = parseTimestampMillis(o)
                        )
                    )
                }

                val filingRows = mutableListOf<JsonObject>()
                runCatching { backendApi.getManualServices(bearer) }.getOrNull()?.let { resp ->
                    if (resp.isSuccessful) {
                        val arr = extractArrayFromJson(resp.body(), "submissions", "requests", "filings", "manualServices", "items", "rows", "data")
                        arr?.forEach { elem -> runCatching { elem.jsonObject }.getOrNull()?.let { filingRows.add(it) } }
                    }
                }
                if (filingRows.isEmpty() && supApi != null && anonKey != null) {
                    val supManualResp = runCatching { supApi.getSupabaseManualServices(anonKey, bearer, "eq.$supabaseUid") }.getOrNull()
                    if (supManualResp != null && supManualResp.isSuccessful) {
                        supManualResp.body()?.forEach { elem -> runCatching { elem.jsonObject }.getOrNull()?.let { filingRows.add(it) } }
                    }
                }
                filingRows.forEach { o ->
                    val filingId = o.str("id", "reference") ?: return@forEach
                    db.insertCacApplication(
                        CacFilingApplication(
                            id = filingId,
                            userId = activeUser.uid,
                            serviceId = o.str("serviceId", "service_id") ?: "manual_service",
                            serviceName = o.str("serviceName", "service_name", "title") ?: "Corporate Filing",
                            proposedName1 = o.str("proposedName1", "proposed_name_1", "businessName", "targetName") ?: o.str("serviceName", "service_name") ?: filingId,
                            proposedName2 = o.str("proposedName2", "proposed_name_2") ?: "",
                            natureOfBusiness = o.str("natureOfBusiness", "nature_of_business", "category") ?: "General Filing",
                            applicantName = o.str("applicantName", "applicant_name", "fullName") ?: activeUser.fullName,
                            applicantPhone = o.str("applicantPhone", "applicant_phone", "phone") ?: activeUser.phoneNumber,
                            fee = o.dbl("fee", "amount") ?: 0.0,
                            status = (o.str("status") ?: "PENDING").uppercase(),
                            comments = o.str("comments", "notes", "adminNote") ?: "Synced from SmartLink Desk.",
                            createdAt = parseTimestampMillis(o)
                        )
                    )
                }

                runCatching { backendApi.listDeveloperKeys(bearer) }.getOrNull()?.let { resp ->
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
                refreshUserCollections(activeUser)
            } else if (initialUser != null) {
                refreshUserCollections(initialUser)
            }

            val next = CloudSyncState(
                isLiveSession = isLiveSessionActive(),
                backendHost = SecretsConfig.displayBackendHost,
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

    suspend fun signIn(email: String, password: String): Result<UserProfile> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isEmpty() || password.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Email and password are required."))
        }

        // Explicit local demo accounts stay isolated from production Supabase/Express servers
        if (isDemoAccount(cleanEmail)) {
            val demoUser = db.getUserByEmailAndPassword(cleanEmail, password)
                ?: return@withContext Result.failure(IllegalArgumentException("Invalid demo credentials."))
            db.setPref("backend_access_token", null)
            db.setPref("supabase_refresh_token", null)
            loadUserSession(demoUser)
            return@withContext Result.success(demoUser)
        }

        // 1. Try Supabase Auth if configured in AI Studio Secrets (.env)
        val supApi = supabaseApi
        val anonKey = SecretsConfig.supabaseAnonKey
        if (supApi != null && anonKey != null) {
            val supResp = runCatching {
                supApi.signInWithPassword(anonKey, SupabaseSignInRequest(cleanEmail, password))
            }.getOrElse { ex ->
                return@withContext Result.failure(IllegalStateException("Unable to reach Supabase Auth: ${ex.localizedMessage}"))
            }

            if (supResp.isSuccessful) {
                val body = supResp.body()
                val token = body?.accessToken
                val supUser = body?.user
                if (!token.isNullOrBlank() && supUser != null) {
                    db.setPref("backend_access_token", token)
                    body.refreshToken?.let { db.setPref("supabase_refresh_token", it) }
                    if (supUser.id.isNotBlank()) db.setPref("supabase_uid", supUser.id)
                    val profile = hydrateBackendUser(
                        uid = supUser.id.ifBlank { "SUP-${UUID.randomUUID().toString().take(8)}" },
                        email = supUser.email ?: cleanEmail,
                        fallbackName = supUser.userMetadata?.str("full_name", "fullName") ?: cleanEmail.substringBefore("@"),
                        fallbackPhone = supUser.userMetadata?.str("phone", "phoneNumber") ?: supUser.phone.orEmpty(),
                        bearer = "Bearer $token",
                        metadataBalanceHint = extractWalletBalanceFromJson(supUser.userMetadata)
                    )
                    loadUserSession(profile)
                    syncCloudData()
                    return@withContext Result.success(profile)
                }
            } else {
                val errText = parseErrorBody(supResp, "Supabase sign-in failed (${supResp.code()}).")
                return@withContext Result.failure(IllegalArgumentException(errText))
            }
        }

        // 2. Fallback: Hosted Express Backend (/api/auth/login)
        val expResp = runCatching {
            backendApi.loginExpress(ExpressLoginRequest(cleanEmail, password))
        }.getOrElse { ex ->
            return@withContext Result.failure(
                IllegalStateException("Network error connecting to ${SecretsConfig.displayBackendHost}: ${ex.localizedMessage}")
            )
        }

        if (expResp.isSuccessful) {
            val body = expResp.body() ?: JsonObject(emptyMap())
            val dataObj = body.obj("data") ?: body
            val token = dataObj.str("token", "accessToken", "access_token")
            val userObj = dataObj.obj("user") ?: dataObj
            if (!token.isNullOrBlank()) {
                db.setPref("backend_access_token", token)
            }
            val uid = userObj.str("id", "uid") ?: "USR-${UUID.randomUUID().toString().take(8).uppercase()}"
            val profile = hydrateBackendUser(
                uid = uid,
                email = userObj.str("email") ?: cleanEmail,
                fallbackName = userObj.str("fullName", "full_name", "name") ?: cleanEmail.substringBefore("@"),
                fallbackPhone = userObj.str("phone", "phoneNumber", "phone_number") ?: "",
                bearer = token?.let { "Bearer $it" }
            )
            loadUserSession(profile)
            syncCloudData()
            return@withContext Result.success(profile)
        }

        val errMsg = parseJsonResponseError(
            expResp,
            "Sign-in rejected by ${SecretsConfig.displayBackendHost} (${expResp.code()}). Check credentials or add SUPABASE_URL & SUPABASE_ANON_KEY in Secrets."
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

    private suspend fun fetchBestBackendBalance(bearer: String, uid: String): Double? {
        val balanceCalls: List<suspend () -> Response<JsonObject>> = listOf(
            { backendApi.getWalletBalance(bearer) },
            { backendApi.getWalletsBalance(bearer) },
            { backendApi.getWalletsMe(bearer) },
            { backendApi.getWalletsRoot(bearer) },
            { backendApi.getWalletBalanceAlt(bearer) },
            { backendApi.getWalletRoot(bearer) },
            { backendApi.getAuthProfile(bearer) }
        )
        for (call in balanceCalls) {
            val resp = runCatching { call() }.getOrNull()
            if (resp != null && resp.isSuccessful) {
                extractWalletBalanceFromJson(resp.body())?.let { return it }
            }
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
            fetchBestBackendBalance(bearer, uid)?.let { balance = it }
        }

        val existing = db.getUserByEmail(email)
        val profile = UserProfile(
            uid = existing?.uid ?: uid,
            email = email,
            fullName = fullName,
            phoneNumber = phone,
            role = role,
            walletBalance = balance,
            referralCode = existing?.referralCode ?: "SML-${abs(uid.hashCode()).toString().take(6).padStart(6, '4')}",
            hasTransactionPin = existing?.hasTransactionPin ?: false,
            pinRequiredForTransactions = existing?.pinRequiredForTransactions ?: false,
            transactionPin = existing?.transactionPin.orEmpty()
        )
        if (existing == null) {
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

        // 1. Try Supabase Auth Sign Up if configured
        val supApi = supabaseApi
        val anonKey = SecretsConfig.supabaseAnonKey
        if (supApi != null && anonKey != null) {
            val supResp = runCatching {
                supApi.signUp(
                    anonKey,
                    SupabaseSignUpRequest(
                        email = emailCheck.formattedValue,
                        password = password,
                        data = mapOf("full_name" to cleanName, "phone" to phoneCheck.formattedValue)
                    )
                )
            }.getOrElse { ex ->
                return@withContext Result.failure(IllegalStateException("Supabase signup network error: ${ex.localizedMessage}"))
            }

            if (supResp.isSuccessful) {
                val body = supResp.body()
                val token = body?.accessToken
                val supUser = body?.user
                if (token.isNullOrBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Account created! Please check ${emailCheck.formattedValue} to confirm your email, then sign in.")
                    )
                }
                db.setPref("backend_access_token", token)
                body.refreshToken?.let { db.setPref("supabase_refresh_token", it) }
                val profile = hydrateBackendUser(
                    uid = supUser?.id?.takeIf { it.isNotBlank() } ?: "SUP-${UUID.randomUUID().toString().take(8)}",
                    email = emailCheck.formattedValue,
                    fallbackName = cleanName,
                    fallbackPhone = phoneCheck.formattedValue,
                    bearer = "Bearer $token"
                )
                loadUserSession(profile)
                syncCloudData()
                return@withContext Result.success(profile)
            } else {
                val msg = parseErrorBody(supResp, "Supabase registration failed (${supResp.code()}).")
                return@withContext Result.failure(IllegalArgumentException(msg))
            }
        }

        // 2. Fallback: Hosted Express Backend (/api/auth/register)
        val expResp = runCatching {
            backendApi.registerExpress(
                ExpressRegisterRequest(cleanName, emailCheck.formattedValue, phoneCheck.formattedValue, password)
            )
        }.getOrElse { ex ->
            return@withContext Result.failure(IllegalStateException("Network error: ${ex.localizedMessage}"))
        }

        if (expResp.isSuccessful) {
            val body = expResp.body() ?: JsonObject(emptyMap())
            val dataObj = body.obj("data") ?: body
            val token = dataObj.str("token", "accessToken", "access_token")
            val userObj = dataObj.obj("user") ?: dataObj
            if (!token.isNullOrBlank()) db.setPref("backend_access_token", token)
            val profile = hydrateBackendUser(
                uid = userObj.str("id", "uid") ?: "USR-${UUID.randomUUID().toString().take(8).uppercase()}",
                email = emailCheck.formattedValue,
                fallbackName = cleanName,
                fallbackPhone = phoneCheck.formattedValue,
                bearer = token?.let { "Bearer $it" }
            )
            loadUserSession(profile)
            syncCloudData()
            return@withContext Result.success(profile)
        }

        val errMsg = parseJsonResponseError(
            expResp,
            "Registration error (${expResp.code()}). Add SUPABASE_URL & SUPABASE_ANON_KEY in AI Studio Secrets or sign in with Demo Credentials."
        )
        Result.failure(IllegalArgumentException(errMsg))
    }

    suspend fun resetPassword(email: String, newPassword: String): Result<Unit> = withContext(Dispatchers.IO) {
        val emailCheck = Formatters.validateEmail(email)
        if (!emailCheck.valid) return@withContext Result.failure(IllegalArgumentException(emailCheck.error))

        val supApi = supabaseApi
        val anonKey = SecretsConfig.supabaseAnonKey
        if (!isDemoAccount(emailCheck.formattedValue) && supApi != null && anonKey != null) {
            val resp = runCatching {
                supApi.recoverPassword(anonKey, SupabaseRecoverRequest(emailCheck.formattedValue))
            }.getOrElse { ex ->
                return@withContext Result.failure(IllegalStateException("Network error: ${ex.localizedMessage}"))
            }
            return@withContext if (resp.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalArgumentException(parseJsonResponseError(resp, "Unable to send recovery email.")))
            }
        }

        if (newPassword.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }
        val updated = db.updatePasswordByEmail(emailCheck.formattedValue, newPassword)
        if (updated) Result.success(Unit)
        else Result.failure(IllegalArgumentException("No local demo account found. Configure Supabase Secrets for cloud password recovery."))
    }

    fun signOut() {
        db.setPref("active_user_uid", null)
        db.setPref("backend_access_token", null)
        db.setPref("supabase_refresh_token", null)
        db.setPref("supabase_uid", null)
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

        if (isLiveSessionActive() && !isDemoAccount(user.email)) {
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

    suspend fun validateCustomer(
        category: BillCategoryType,
        provider: BillProvider,
        customerId: String
    ): CustomerValidationInfo = withContext(Dispatchers.IO) {
        val clean = customerId.trim()
        if (clean.length < 6) {
            return@withContext CustomerValidationInfo(
                valid = false,
                errorMessage = "Enter a valid ${if (category == BillCategoryType.ELECTRICITY) "meter" else "account/IUC"} number (min 6 digits)."
            )
        }

        val bearer = activeBearerToken()
        if (bearer != null && (category == BillCategoryType.ELECTRICITY || category == BillCategoryType.CABLE_TV)) {
            val resp = runCatching {
                when (category) {
                    BillCategoryType.ELECTRICITY -> backendApi.verifyElectricityMeter(
                        bearer,
                        ElectricityVerifyApiRequest(disco = provider.code, meterNumber = clean)
                    )
                    BillCategoryType.CABLE_TV -> backendApi.verifyCableSmartcard(
                        bearer,
                        CableVerifyApiRequest(provider = provider.code, smartcardNumber = clean)
                    )
                    else -> null
                }
            }.getOrNull()

            if (resp != null) {
                if (resp.isSuccessful) {
                    val data = resp.body()?.obj("data") ?: resp.body()
                    return@withContext CustomerValidationInfo(
                        valid = true,
                        customerName = data?.str("customerName", "customer_name", "name") ?: "Verified Customer",
                        customerAddress = data?.str("customerAddress", "address") ?: provider.name,
                        accountStatus = data?.str("status", "accountStatus") ?: "ACTIVE"
                    )
                } else if (isLiveSessionActive()) {
                    return@withContext CustomerValidationInfo(
                        valid = false,
                        errorMessage = parseJsonResponseError(resp, "Customer validation failed (${resp.code()}).")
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
        if (user.pinRequiredForTransactions && user.hasTransactionPin && user.transactionPin != pinInput) {
            return@withContext Result.failure(IllegalArgumentException("Incorrect 4-digit Transaction PIN."))
        }
        if (amount <= 0.0) return@withContext Result.failure(IllegalArgumentException("Enter a valid amount greater than ₦0."))

        if (category == BillCategoryType.DATA) {
            val phoneCheck = Formatters.validateNigerianPhone(customerId)
            if (!phoneCheck.valid) return@withContext Result.failure(IllegalArgumentException(phoneCheck.error))
        } else if (customerId.trim().length < 5) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a valid Customer / Meter / IUC ID."))
        }

        val charge = if (category == BillCategoryType.ELECTRICITY || category == BillCategoryType.CABLE_TV) 100.0 else 0.0
        val total = amount + charge
        val txType = when (category) {
            BillCategoryType.DATA -> TransactionType.VTU_DATA
            BillCategoryType.ELECTRICITY -> TransactionType.UTILITY_ELECTRICITY
            BillCategoryType.CABLE_TV -> TransactionType.CABLE_TV
            BillCategoryType.EDUCATION -> TransactionType.EDUCATION_PIN
            BillCategoryType.INTERNET -> TransactionType.INTERNET_SUB
            BillCategoryType.BETTING -> TransactionType.BETTING_TOPUP
        }
        val title = plan?.planName ?: "${provider.name} ${category.label}"

        val bearer = activeBearerToken()
        if (isLiveSessionActive() && bearer != null &&
            (category == BillCategoryType.DATA || category == BillCategoryType.ELECTRICITY || category == BillCategoryType.CABLE_TV)
        ) {
            val idempotency = UUID.randomUUID().toString()
            val resp = runCatching {
                when (category) {
                    BillCategoryType.DATA -> backendApi.purchaseData(
                        bearer,
                        idempotency,
                        DataPurchaseApiRequest(
                            network = provider.code,
                            phone = customerId.trim(),
                            planId = plan?.id ?: "1"
                        )
                    )
                    BillCategoryType.ELECTRICITY -> backendApi.payElectricity(
                        bearer,
                        idempotency,
                        ElectricityPayApiRequest(
                            disco = provider.code,
                            meterNumber = customerId.trim(),
                            meterType = meterType ?: "PREPAID",
                            amount = amount,
                            phone = user.phoneNumber
                        )
                    )
                    BillCategoryType.CABLE_TV -> backendApi.payCable(
                        bearer,
                        idempotency,
                        CablePayApiRequest(
                            provider = provider.code,
                            smartcardNumber = customerId.trim(),
                            packageCode = plan?.id ?: "default",
                            phone = user.phoneNumber
                        )
                    )
                    else -> null
                }
            }.getOrElse { ex ->
                return@withContext Result.failure(IllegalStateException("Payment gateway network error: ${ex.localizedMessage}"))
            }

            if (resp != null && resp.isSuccessful) {
                val body = resp.body()
                val data = body?.obj("data") ?: body
                val ref = data?.str("reference") ?: body?.str("reference") ?: "SL-BILL-${(100000..999999).random()}"
                val token = data?.str("token", "stsToken", "pin") ?: ""
                val before = user.walletBalance
                val after = data?.dbl("balanceAfter", "walletBalance", "balance") ?: (before - total).coerceAtLeast(0.0)
                val updatedUser = user.copy(walletBalance = after)
                db.updateUser(updatedUser)
                val tx = WalletTransaction(
                    id = data?.str("id") ?: "TXN-${UUID.randomUUID().toString().take(8).uppercase()}",
                    userId = user.uid,
                    reference = ref,
                    type = txType,
                    serviceName = title,
                    description = "$title for ${customerId.trim()}",
                    amount = amount,
                    fee = charge,
                    balanceBefore = before,
                    balanceAfter = after,
                    status = TransactionStatus.SUCCESS,
                    recipientDetails = customerId.trim(),
                    tokenOrPin = token,
                    portal = "LIVE_BACKEND_API"
                )
                db.insertTransaction(tx)
                loadUserSession(updatedUser)
                return@withContext Result.success(tx)
            } else if (resp != null) {
                return@withContext Result.failure(IllegalStateException(parseJsonResponseError(resp, "Payment failed (${resp.code()}).")))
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

        val bearer = activeBearerToken()
        if (isLiveSessionActive() && bearer != null) {
            val idempotency = UUID.randomUUID().toString()
            val formatKey = when {
                slipFormat.contains("Premium", true) -> "premium"
                slipFormat.contains("Regular", true) -> "regular"
                slipFormat.contains("Card", true) -> "bvn_card"
                else -> "standard"
            }
            val resp = runCatching {
                when (serviceType) {
                    VerificationType.NIN -> backendApi.verifyNin(bearer, idempotency, NinVerifyApiRequest(cleanId, true, formatKey))
                    VerificationType.BVN -> backendApi.verifyBvn(bearer, idempotency, BvnVerifyApiRequest(cleanId, true, formatKey))
                    VerificationType.CAC -> backendApi.verifyCac(bearer, idempotency, CacVerifyApiRequest(cleanId))
                    VerificationType.TIN -> backendApi.verifyTin(bearer, idempotency, TinVerifyApiRequest(cleanId))
                    VerificationType.BANK_ACCOUNT -> backendApi.resolveBank(bearer, idempotency, BankResolveApiRequest(cleanId, "058"))
                    else -> null
                }
            }.getOrElse { ex ->
                return@withContext Result.failure(IllegalStateException("Verification gateway network error: ${ex.localizedMessage}"))
            }

            if (resp != null) {
                if (resp.isSuccessful) {
                    val body = resp.body()
                    val data = body?.obj("data") ?: body
                    val fullName = data?.str("fullName", "full_name", "accountName", "companyName")
                        ?: listOfNotNull(
                            data?.str("firstName", "firstname"),
                            data?.str("middleName", "middlename"),
                            data?.str("surname", "lastname")
                        ).joinToString(" ").ifBlank { extraName.ifBlank { "Verified Identity Holder" } }
                    val tracking = data?.str("trackingId", "tracking_id") ?: "TRK-${(10000000..99999999).random()}"
                    val ref = body?.str("reference") ?: data?.str("reference") ?: "SML-VER-${(100000..999999).random()}"
                    val before = user.walletBalance
                    val after = data?.dbl("balanceAfter", "walletBalance") ?: (before - fee).coerceAtLeast(0.0)
                    val updatedUser = user.copy(walletBalance = after)
                    db.updateUser(updatedUser)

                    val record = VerificationRecord(
                        id = data?.str("slipId", "id") ?: "VER-${UUID.randomUUID().toString().take(8).uppercase()}",
                        userId = user.uid,
                        serviceType = serviceType,
                        serviceTitle = serviceType.title,
                        reference = ref,
                        trackingId = tracking,
                        verifiedId = cleanId,
                        maskedId = Formatters.maskId(cleanId),
                        fullName = fullName.uppercase(),
                        gender = data?.str("gender") ?: extraGender,
                        dateOfBirth = data?.str("dateOfBirth", "birthdate", "dob") ?: extraDob,
                        phoneNumber = data?.str("phone", "phoneNumber", "telephoneno") ?: "N/A",
                        stateOfOrigin = data?.str("stateOfOrigin", "residence_state", "state") ?: "FCT Abuja",
                        lga = data?.str("lga", "residence_lga") ?: "AMAC",
                        address = data?.str("address", "residence_AdressLine1") ?: extraBank.ifBlank { "Verified Registry Address" },
                        slipFormat = slipFormat,
                        fee = fee,
                        status = "SUCCESS",
                        providerName = data?.str("provider") ?: "SmartLink Live Registry"
                    )
                    db.insertVerification(record)
                    recordVerificationTransaction(user.uid, serviceType, ref, cleanId, slipFormat, fee, before, after, tracking, "LIVE_BACKEND_API")
                    loadUserSession(updatedUser)
                    return@withContext Result.success(record)
                } else {
                    return@withContext Result.failure(IllegalStateException(parseJsonResponseError(resp, "Verification failed (${resp.code()}).")))
                }
            }
        }

        // Local sandbox mode
        if (user.walletBalance < fee) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Insufficient balance. Required ${Formatters.formatNaira(fee)}, available ${Formatters.formatNaira(user.walletBalance)}."
                )
            )
        }

        val seed = abs(cleanId.hashCode())
        val sampleNames = listOf(
            "ABUBAKAR MUHAMMAD UMAR",
            "FATIMA ZAINAB YUSUF",
            "CHUKWUEMEKA EMMANUEL OKAFOR",
            "ADEWALE BABATUNDE OGUNLEYE",
            "AISHA BELLO SANI"
        )
        val states = listOf(
            "Kano" to "Nassarawa",
            "Lagos" to "Ikeja",
            "FCT Abuja" to "AMAC",
            "Kaduna" to "Zaria",
            "Rivers" to "Port Harcourt"
        )
        val resolvedName = when {
            serviceType == VerificationType.CAC -> cleanId.uppercase()
            extraName.isNotBlank() -> extraName.uppercase()
            else -> sampleNames[seed % sampleNames.size]
        }
        val (state, lga) = states[seed % states.size]
        val tracking = "TRK-${(10000000..99999999).random()}"
        val ref = "SML-VER-${(100000..999999).random()}"

        val before = user.walletBalance
        val after = before - fee
        val updatedUser = user.copy(walletBalance = after)
        db.updateUser(updatedUser)

        val record = VerificationRecord(
            id = "VER-${UUID.randomUUID().toString().take(8).uppercase()}",
            userId = user.uid,
            serviceType = serviceType,
            serviceTitle = serviceType.title,
            reference = ref,
            trackingId = tracking,
            verifiedId = cleanId,
            maskedId = Formatters.maskId(cleanId),
            fullName = resolvedName,
            gender = if (serviceType == VerificationType.CAC || serviceType == VerificationType.TIN) "Corporate" else extraGender,
            dateOfBirth = if (serviceType == VerificationType.CAC) "2021-08-19 (Reg)" else extraDob,
            phoneNumber = if (serviceType == VerificationType.NIN_PHONE || serviceType == VerificationType.BVN_PHONE) cleanId else "0803${(1000000..9999999).random()}",
            stateOfOrigin = state,
            lga = lga,
            address = if (extraBank.isNotBlank()) "$extraBank • $state, Nigeria" else "No. ${(12..98).random()} Civic Center Road, $lga, $state",
            slipFormat = slipFormat,
            fee = fee,
            status = "SUCCESS",
            providerName = "SmartLink Official Registry Gateway"
        )
        db.insertVerification(record)
        recordVerificationTransaction(user.uid, serviceType, ref, cleanId, slipFormat, fee, before, after, tracking, "VERIFICATION_ENGINE")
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
            VerificationType.TIN -> TransactionType.TIN_VERIFICATION
            VerificationType.BANK_ACCOUNT -> TransactionType.BANK_VERIFICATION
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

    suspend fun fetchServerSlipPdfBytes(slipId: String): ByteArray? = withContext(Dispatchers.IO) {
        val bearer = activeBearerToken() ?: return@withContext null
        if (!isLiveSessionActive()) return@withContext null
        val resp = runCatching { backendApi.downloadSlipPdf(bearer, slipId) }.getOrNull() ?: return@withContext null
        if (!resp.isSuccessful) return@withContext null
        resp.body()?.bytes()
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

        val bearer = activeBearerToken()
        var filingId = "FIL-${(100000..999999).random()}"
        if (isLiveSessionActive() && bearer != null) {
            val resp = runCatching {
                backendApi.submitManualService(bearer, ManualServiceApiRequest(service.id, service.name, fieldValues))
            }.getOrNull()
            if (resp != null && !resp.isSuccessful) {
                return@withContext Result.failure(IllegalStateException(parseJsonResponseError(resp, "Manual filing submission failed (${resp.code()}).")))
            }
            resp?.body()?.obj("data")?.str("id", "reference")?.let { filingId = it }
        } else if (user.walletBalance < fee) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Insufficient wallet balance. Fee is ${Formatters.formatNaira(fee)}, available ${Formatters.formatNaira(user.walletBalance)}."
                )
            )
        }

        val before = user.walletBalance
        val after = (before - fee).coerceAtLeast(0.0)
        val updatedUser = user.copy(walletBalance = after)
        db.updateUser(updatedUser)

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
        loadUserSession(updated)
        return Result.success(updated)
    }

    suspend fun createDeveloperApiKey(name: String, env: String): Result<Pair<DeveloperApiKey, String>> = withContext(Dispatchers.IO) {
        val user = _currentUser.value ?: return@withContext Result.failure(IllegalStateException("Not signed in."))
        val cleanName = name.trim().ifEmpty { "SmartLink Integration Key" }
        val bearer = activeBearerToken()
        if (isLiveSessionActive() && bearer != null) {
            val resp = runCatching {
                backendApi.createDeveloperKey(bearer, CreateApiKeyRequest(cleanName, env))
            }.getOrNull()
            if (resp != null && resp.isSuccessful) {
                val data = resp.body()?.obj("data") ?: resp.body()
                val fullKey = data?.str("key", "secretKey", "apiKey")
                if (!fullKey.isNullOrBlank()) {
                    val key = DeveloperApiKey(
                        id = data.str("id") ?: "KEY-${UUID.randomUUID().toString().take(8).uppercase()}",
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
        }

        val prefix = if (env == "SANDBOX") "sml_test_" else "sml_live_"
        val secret = UUID.randomUUID().toString().replace("-", "").take(24)
        val fullKey = "$prefix$secret"
        val key = DeveloperApiKey(
            id = "KEY-${UUID.randomUUID().toString().take(8).uppercase()}",
            userId = user.uid,
            name = cleanName,
            prefix = prefix,
            maskedKey = "$prefix••••••••${secret.takeLast(4)}",
            environment = env
        )
        db.insertApiKey(key)
        refreshUserCollections(user)
        Result.success(key to fullKey)
    }

    suspend fun revokeDeveloperApiKey(keyId: String) = withContext(Dispatchers.IO) {
        val bearer = activeBearerToken()
        if (isLiveSessionActive() && bearer != null) {
            runCatching { backendApi.revokeDeveloperKey(bearer, keyId) }
        }
        db.deleteApiKey(keyId)
        refreshUserCollections()
    }

    fun updateCacApplicationStatus(appId: String, status: String) {
        val comment = if (status == "APPROVED") "Approved by SmartLink Compliance Desk" else "Requires additional documentation"
        db.updateCacStatus(appId, status, comment)
        refreshUserCollections()
    }

    private fun extractArrayFromJson(body: JsonObject?, vararg keys: String): JsonArray? {
        if (body == null) return null
        for (k in keys) {
            (body[k] as? JsonArray)?.let { return it }
        }
        val nested = body.obj("data", "result", "payload")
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

    private fun mapBackendTxType(raw: String): TransactionType {
        return when {
            raw.contains("FUND") || raw.contains("DEPOSIT") || raw.contains("CREDIT") -> TransactionType.WALLET_FUNDING
            raw.contains("BVN") -> TransactionType.BVN_VERIFICATION
            raw.contains("CAC_REG") -> TransactionType.CAC_REGISTRATION
            raw.contains("CAC") -> TransactionType.CAC_VERIFICATION
            raw.contains("TIN") -> TransactionType.TIN_VERIFICATION
            raw.contains("BANK") -> TransactionType.BANK_VERIFICATION
            raw.contains("ELEC") || raw.contains("POWER") -> TransactionType.UTILITY_ELECTRICITY
            raw.contains("CABLE") || raw.contains("TV") -> TransactionType.CABLE_TV
            raw.contains("EDU") || raw.contains("PIN") -> TransactionType.EDUCATION_PIN
            raw.contains("BET") -> TransactionType.BETTING_TOPUP
            raw.contains("NET") -> TransactionType.INTERNET_SUB
            raw.contains("DATA") || raw.contains("VTU") -> TransactionType.VTU_DATA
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
