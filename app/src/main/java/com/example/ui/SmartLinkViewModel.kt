package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiChatMessage
import com.example.ai.AiChatUiState
import com.example.ai.AiSuggestedAction
import com.example.ai.SmartLinkAiAgent
import com.example.data.CatalogData
import com.example.data.SmartLinkRepository
import com.example.model.ActivityEvent
import com.example.model.BillCategoryType
import com.example.model.BillPlan
import com.example.model.BillProvider
import com.example.model.CacFilingApplication
import com.example.model.CustomerValidationInfo
import com.example.model.ReconciliationReport
import com.example.model.ServiceItem
import com.example.model.UserProfile
import com.example.model.VerificationRecord
import com.example.model.VerificationType
import com.example.model.VirtualAccountInfo
import com.example.model.WalletTransaction
import com.example.network.CloudSyncState
import com.example.network.NetworkMonitor
import com.example.network.NetworkStatusUiState
import com.example.util.BiometricAuthHelper
import com.example.util.PdfExportHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

data class DownloadedSlipModalState(
    val record: VerificationRecord,
    val downloadedUri: Uri,
    val fileName: String,
    val displayLocation: String,
    val pdfBytes: ByteArray
)

class SmartLinkViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SmartLinkRepository(application)

    val currentUser: StateFlow<UserProfile?> = repository.currentUser
    val transactions: StateFlow<List<WalletTransaction>> = repository.transactions
    val verifications: StateFlow<List<VerificationRecord>> = repository.verifications
    val cacApplications: StateFlow<List<CacFilingApplication>> = repository.cacApplications
    val activityEvents: StateFlow<List<ActivityEvent>> = repository.activityEvents
    val isDarkMode: StateFlow<Boolean> = repository.isDarkMode
    val cloudSyncState: StateFlow<CloudSyncState> = repository.cloudSyncState
    val biometricEnabled: StateFlow<Boolean> = repository.biometricEnabled
    val biometricSavedEmail: StateFlow<String?> = repository.biometricSavedEmail
    val sessionTimeoutMinutes: StateFlow<Int> = repository.sessionTimeoutMinutes
    val supportedTimeoutOptions: List<Int> = SmartLinkRepository.SESSION_TIMEOUT_OPTIONS_MINUTES

    private val networkMonitor = NetworkMonitor(application) {
        viewModelScope.launch {
            if (currentUser.value != null && !_isBusy.value && !repository.isServiceTransactionInFlight()) {
                repository.syncCloudData(
                    minIntervalMillis = 5_000L,
                    allowDuringServiceTx = false
                )
            }
        }
    }
    val networkStatus: StateFlow<NetworkStatusUiState> = networkMonitor.uiState

    private val _hideBalance = MutableStateFlow(false)
    val hideBalance: StateFlow<Boolean> = _hideBalance.asStateFlow()

    private var activeBusyCount = 0
    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _busyMessage = MutableStateFlow("Processing...")
    val busyMessage: StateFlow<String> = _busyMessage.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _selectedReceiptTx = MutableStateFlow<WalletTransaction?>(null)
    val selectedReceiptTx: StateFlow<WalletTransaction?> = _selectedReceiptTx.asStateFlow()

    private val _selectedVerificationRecord = MutableStateFlow<VerificationRecord?>(null)
    val selectedVerificationRecord: StateFlow<VerificationRecord?> = _selectedVerificationRecord.asStateFlow()

    private val _lastAutoSavedSlipPath = MutableStateFlow<String?>(null)
    val lastAutoSavedSlipPath: StateFlow<String?> = _lastAutoSavedSlipPath.asStateFlow()

    private val _downloadedSlipModal = MutableStateFlow<DownloadedSlipModalState?>(null)
    val downloadedSlipModal: StateFlow<DownloadedSlipModalState?> = _downloadedSlipModal.asStateFlow()

    private val _verificationStepIndex = MutableStateFlow(0)
    val verificationStepIndex: StateFlow<Int> = _verificationStepIndex.asStateFlow()

    private val _showBiometricSetupPrompt = MutableStateFlow(false)
    val showBiometricSetupPrompt: StateFlow<Boolean> = _showBiometricSetupPrompt.asStateFlow()

    private val _customBackendUrl = MutableStateFlow(repository.getCustomBackendUrl())
    val customBackendUrl: StateFlow<String> = _customBackendUrl.asStateFlow()

    private val _customBackendProvidersOnly = MutableStateFlow(repository.isCustomBackendProvidersOnly())
    val customBackendProvidersOnly: StateFlow<Boolean> = _customBackendProvidersOnly.asStateFlow()

    private val aiAgent = SmartLinkAiAgent()

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _aiUiState = MutableStateFlow<AiChatUiState>(AiChatUiState.Idle)
    val aiUiState: StateFlow<AiChatUiState> = _aiUiState.asStateFlow()

    private val _aiActiveModelLabel = MutableStateFlow(SmartLinkAiAgent.GENERIC_ROUTER_LABEL)
    val aiActiveModelLabel: StateFlow<String> = _aiActiveModelLabel.asStateFlow()

    private val _aiAutoSwitchNotice = MutableStateFlow<String?>(null)
    val aiAutoSwitchNotice: StateFlow<String?> = _aiAutoSwitchNotice.asStateFlow()

    private val _lastReconciliationReport = MutableStateFlow<ReconciliationReport?>(null)
    val lastReconciliationReport: StateFlow<ReconciliationReport?> = _lastReconciliationReport.asStateFlow()

    private val _isReconciling = MutableStateFlow(false)
    val isReconciling: StateFlow<Boolean> = _isReconciling.asStateFlow()

    init {
        repository.consumeStartupSessionExpiredMessage()?.let { msg ->
            _statusMessage.value = msg
        }
        viewModelScope.launch {
            repository.syncCloudData()
        }
        viewModelScope.launch {
            while (isActive) {
                delay(5_000L)
                if (currentUser.value != null) {
                    checkSessionTimeout()
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                if (currentUser.value != null && !_isBusy.value && !repository.isServiceTransactionInFlight()) {
                    repository.syncCloudData(
                        forceCatalog = true,
                        minIntervalMillis = 28_000L,
                        allowDuringServiceTx = false
                    )
                }
            }
        }
    }

    fun recordUserActivity() {
        val expiredMessage = repository.checkSessionTimeout()
        if (expiredMessage != null) {
            clearActiveSessionModals()
            _statusMessage.value = expiredMessage
            return
        }
        repository.recordUserActivity()
    }

    fun persistActivityOnBackground() {
        networkMonitor.setForeground(false)
        repository.persistActivityOnBackground()
    }

    fun checkSessionTimeout() {
        val expiredMessage = repository.checkSessionTimeout()
        if (expiredMessage != null) {
            clearActiveSessionModals()
            _statusMessage.value = expiredMessage
        }
    }

    fun onForegroundResume() {
        networkMonitor.setForeground(true)
        val expiredMessage = repository.onForegroundResume()
        if (expiredMessage != null) {
            clearActiveSessionModals()
            _statusMessage.value = expiredMessage
        }
    }

    fun recheckNetworkStatus() {
        networkMonitor.recheckNow()
    }

    override fun onCleared() {
        networkMonitor.close()
        super.onCleared()
    }

    fun setSessionTimeoutMinutes(minutes: Int) {
        repository.setSessionTimeoutMinutes(minutes)
        _statusMessage.value = "Session inactivity timeout set to $minutes minute(s) (${minutes * 60} seconds)."
    }

    private fun clearActiveSessionModals() {
        _showBiometricSetupPrompt.value = false
        _selectedReceiptTx.value = null
        _selectedVerificationRecord.value = null
        _downloadedSlipModal.value = null
        resetAiChat()
    }

    fun toggleBalanceVisibility() {
        _hideBalance.value = !_hideBalance.value
    }

    fun toggleDarkMode() {
        repository.toggleDarkMode()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun beginBusy(message: String = "Processing...") {
        activeBusyCount += 1
        _busyMessage.value = message
        _isBusy.value = true
    }

    fun endBusy() {
        activeBusyCount = (activeBusyCount - 1).coerceAtLeast(0)
        if (activeBusyCount == 0) {
            _isBusy.value = false
            _busyMessage.value = "Processing..."
        }
    }

    private suspend inline fun <T> withBusy(
        message: String = "Processing...",
        crossinline block: suspend () -> T
    ): T {
        beginBusy(message)
        return try {
            block()
        } finally {
            endBusy()
        }
    }

    fun postMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun openReceipt(tx: WalletTransaction) {
        _selectedReceiptTx.value = tx
    }

    fun dismissReceipt() {
        _selectedReceiptTx.value = null
    }

    fun openVerificationSlip(record: VerificationRecord) {
        if (record.serviceType == VerificationType.CAC) {
            _lastAutoSavedSlipPath.value = null
            _selectedVerificationRecord.value = record
            return
        }
        viewModelScope.launch {
            withBusy("Preparing verification slip PDF...") {
                val serverBytes = runCatching { repository.fetchServerSlipPdfBytes(record.id) }.getOrNull()
                val downloadRes = PdfExportHelper.prepareAndDownloadVerificationSlip(getApplication(), record, serverBytes)
                downloadRes.onSuccess { (exportRes, bytes) ->
                    _downloadedSlipModal.value = DownloadedSlipModalState(
                        record = record,
                        downloadedUri = exportRes.uri,
                        fileName = exportRes.fileName,
                        displayLocation = exportRes.displayLocation,
                        pdfBytes = bytes
                    )
                    _statusMessage.value = "PDF downloaded to ${exportRes.displayLocation}"
                }.onFailure { err ->
                    _statusMessage.value = "Failed to download PDF: ${err.message}"
                }
            }
        }
    }

    fun dismissVerificationSlip() {
        _lastAutoSavedSlipPath.value = null
        _selectedVerificationRecord.value = null
    }

    fun dismissDownloadedSlipModal() {
        _downloadedSlipModal.value = null
    }

    fun refreshData() {
        repository.refreshUserCollections()
        viewModelScope.launch {
            withBusy("Refreshing account & services...") {
                val res = repository.syncCloudData(forceCatalog = true)
                res.onSuccess { state ->
                    _statusMessage.value = if (state.isLiveSession) {
                        "Synced live history & service catalog."
                    } else {
                        "Synced service catalog."
                    }
                }.onFailure { err ->
                    _statusMessage.value = "Local cache refreshed; cloud sync note: ${err.message}"
                }
            }
        }
    }

    fun refreshHistorySilently() {
        if (_isBusy.value || repository.isServiceTransactionInFlight()) return
        repository.refreshUserCollections()
        viewModelScope.launch {
            repository.syncCloudData(
                forceCatalog = false,
                minIntervalMillis = 15_000L,
                allowDuringServiceTx = false
            )
        }
    }

    fun getVirtualAccount(user: UserProfile): VirtualAccountInfo = repository.getVirtualAccount(user)

    suspend fun signIn(
        email: String,
        password: String,
        rememberForBiometric: Boolean = false
    ): Result<UserProfile> = withBusy("Signing in...") {
        val result = repository.signIn(email, password, rememberForBiometric = rememberForBiometric)
        result.onSuccess { user ->
            maybeTriggerBiometricSetupPrompt(user)
        }.onFailure {
            _statusMessage.value = it.message
        }
        result
    }

    suspend fun signInWithBiometric(): Result<UserProfile> = withBusy("Signing in with fingerprint...") {
        val result = repository.signInWithSavedBiometric()
        result.onSuccess {
            _showBiometricSetupPrompt.value = false
        }.onFailure {
            _statusMessage.value = it.message
        }
        result
    }

    private fun maybeTriggerBiometricSetupPrompt(user: UserProfile) {
        val isCompatible = BiometricAuthHelper.isDeviceFingerprintCompatible(getApplication())
        val alreadyActivated = repository.isBiometricActivatedFor(user.email)
        if (isCompatible && !alreadyActivated) {
            _showBiometricSetupPrompt.value = true
        }
    }

    fun dismissBiometricSetupPrompt() {
        _showBiometricSetupPrompt.value = false
    }

    fun hasSessionPasswordForBiometric(): Boolean = repository.hasSessionPasswordForBiometric()

    fun activateBiometricFromSession(): Boolean {
        val saved = repository.activateBiometricWithSessionPassword()
        if (saved) {
            _showBiometricSetupPrompt.value = false
            val email = currentUser.value?.email.orEmpty()
            _statusMessage.value = if (email.isNotBlank()) {
                "Fingerprint sign-in activated for $email."
            } else {
                "Fingerprint sign-in activated."
            }
        }
        return saved
    }

    suspend fun enableBiometricForCurrentUser(password: String): Result<UserProfile> {
        val email = currentUser.value?.email
            ?: return Result.failure(IllegalStateException("Please sign in first."))
        return withBusy("Linking fingerprint sign-in...") {
            val result = repository.signIn(email, password, rememberForBiometric = true)
            result.onSuccess {
                _showBiometricSetupPrompt.value = false
                _statusMessage.value = "Biometric fingerprint sign-in enabled for $email."
            }.onFailure {
                _statusMessage.value = it.message
            }
            result
        }
    }

    fun disableBiometricSignIn() {
        repository.disableBiometricSignIn()
        _statusMessage.value = "Biometric fingerprint sign-in disabled."
    }

    suspend fun register(fullName: String, email: String, phone: String, password: String): Result<UserProfile> =
        withBusy("Creating your account...") {
            val result = repository.register(fullName, email, phone, password)
            result.onSuccess { user ->
                _statusMessage.value = "Welcome to SmartLink NG!"
                maybeTriggerBiometricSetupPrompt(user)
            }.onFailure {
                _statusMessage.value = it.message
            }
            result
        }

    suspend fun requestPasswordResetOtp(email: String): Result<String> =
        withBusy("Sending 6-digit OTP...") {
            val result = repository.requestPasswordResetOtp(email)
            result.onSuccess { msg ->
                _statusMessage.value = msg
            }.onFailure { err ->
                _statusMessage.value = err.message
            }
            result
        }

    suspend fun verifyOtpAndResetPassword(
        email: String,
        otpCode: String,
        newPassword: String
    ): Result<String> = withBusy("Verifying OTP & resetting password...") {
        val result = repository.verifyOtpAndResetPassword(email, otpCode, newPassword)
        result.onSuccess { msg ->
            _statusMessage.value = msg
        }.onFailure { err ->
            _statusMessage.value = err.message
        }
        result
    }

    fun signOut() {
        repository.signOut()
        clearActiveSessionModals()
    }

    suspend fun fundWallet(amount: Double, channel: String): Result<WalletTransaction> =
        withBusy("Processing wallet funding...") {
            val res = repository.fundWallet(amount, channel)
            res.onSuccess { tx ->
                _statusMessage.value = "Wallet credited via $channel!"
                _selectedReceiptTx.value = tx
            }.onFailure {
                _statusMessage.value = it.message
            }
            res
        }

    suspend fun loadBillProviders(category: BillCategoryType): List<BillProvider> {
        return repository.fetchLiveBillProviders(category)
    }

    suspend fun loadBillPlans(
        category: BillCategoryType,
        providerCode: String,
        forceRefresh: Boolean = true
    ): List<BillPlan> {
        return repository.fetchLiveBillPlans(category, providerCode, forceRefresh = forceRefresh)
    }

    suspend fun validateCustomer(category: BillCategoryType, provider: BillProvider, customerId: String): CustomerValidationInfo =
        withBusy("Verifying customer details...") {
            repository.validateCustomer(category, provider, customerId)
        }

    suspend fun payBill(
        category: BillCategoryType,
        provider: BillProvider,
        plan: BillPlan?,
        customerId: String,
        amount: Double,
        meterType: String?,
        pinInput: String?
    ): Result<WalletTransaction> = withBusy("Processing ${category.label.lowercase()} payment...") {
        val res = repository.executeBillPayment(category, provider, plan, customerId, amount, meterType, pinInput)
        res.onSuccess { tx ->
            _selectedReceiptTx.value = tx
            _statusMessage.value = "${tx.serviceName} completed successfully!"
        }.onFailure {
            _statusMessage.value = it.message
        }
        res
    }

    suspend fun runVerification(
        serviceType: VerificationType,
        primaryInput: String,
        slipFormat: String,
        fee: Double,
        extraName: String = "",
        extraGender: String = "Male",
        extraDob: String = "15-04-1994",
        extraBank: String = ""
    ): Result<VerificationRecord> = withBusy("Processing...") {
        _verificationStepIndex.value = 1
        try {
            val res = repository.executeVerification(
                serviceType = serviceType,
                primaryInput = primaryInput,
                slipFormat = slipFormat,
                fee = fee,
                extraName = extraName,
                extraGender = extraGender,
                extraDob = extraDob,
                extraBank = extraBank
            )
            res.onSuccess { record ->
                if (serviceType == VerificationType.CAC) {
                    _selectedVerificationRecord.value = record
                    _statusMessage.value = "${serviceType.title} verified!"
                } else {
                    val serverBytes = runCatching { repository.fetchServerSlipPdfBytes(record.id) }.getOrNull()
                    val downloadRes = PdfExportHelper.prepareAndDownloadVerificationSlip(
                        getApplication(),
                        record,
                        serverBytes
                    )
                    downloadRes.onSuccess { (exportRes, bytes) ->
                        _lastAutoSavedSlipPath.value = exportRes.displayLocation
                        _downloadedSlipModal.value = DownloadedSlipModalState(
                            record = record,
                            downloadedUri = exportRes.uri,
                            fileName = exportRes.fileName,
                            displayLocation = exportRes.displayLocation,
                            pdfBytes = bytes
                        )
                        _statusMessage.value = "PDF downloaded to ${exportRes.displayLocation}"
                    }.onFailure { err ->
                        _statusMessage.value = "PDF download failed: ${err.message}"
                    }
                }
            }.onFailure {
                _statusMessage.value = it.message
            }
            res
        } finally {
            _verificationStepIndex.value = 0
        }
    }

    suspend fun submitManualService(service: ServiceItem, fieldValues: Map<String, String>): Result<CacFilingApplication> =
        withBusy("Submitting ${service.name}...") {
            val res = repository.submitManualService(service, fieldValues)
            res.onSuccess { app ->
                _statusMessage.value = "${app.serviceName} request submitted successfully."
            }.onFailure {
                _statusMessage.value = it.message
            }
            res
        }

    fun updatePinRequired(pinRequired: Boolean): Result<UserProfile> {
        val res = repository.setPinRequiredForTransactions(pinRequired)
        res.onSuccess {
            _statusMessage.value = if (pinRequired) {
                "4-digit Transaction PIN protection enabled."
            } else {
                "4-digit Transaction PIN protection disabled."
            }
        }.onFailure {
            _statusMessage.value = it.message
        }
        return res
    }

    suspend fun requestSecurityOtp(purpose: String = "SECURITY_UPDATE"): Result<String> =
        withBusy("Sending security OTP...") {
            val res = repository.requestSecurityOtp(purpose)
            res.onSuccess { msg ->
                _statusMessage.value = msg
            }.onFailure { err ->
                _statusMessage.value = err.message
            }
            res
        }

    suspend fun verifyOtpAndChangePassword(otpCode: String, newPassword: String): Result<String> =
        withBusy("Updating password...") {
            val res = repository.verifyOtpAndChangePassword(otpCode, newPassword)
            res.onSuccess { msg ->
                _statusMessage.value = msg
            }.onFailure { err ->
                _statusMessage.value = err.message
            }
            res
        }

    suspend fun verifyOtpAndSetTransactionPin(otpCode: String, newPin: String): Result<UserProfile> =
        withBusy("Saving transaction PIN...") {
            val res = repository.verifyOtpAndSetTransactionPin(otpCode, newPin)
            res.onSuccess {
                _statusMessage.value = "4-digit Transaction PIN saved and verified."
            }.onFailure { err ->
                _statusMessage.value = err.message
            }
            res
        }

    suspend fun saveCustomBackendUrl(rawUrl: String?, providersOnly: Boolean): Result<CloudSyncState> =
        withBusy("Updating server connection...") {
            val res = repository.saveCustomBackendUrl(rawUrl, providersOnly)
            res.onSuccess { state ->
                _customBackendUrl.value = repository.getCustomBackendUrl()
                _customBackendProvidersOnly.value = repository.isCustomBackendProvidersOnly()
                _statusMessage.value = if (_customBackendUrl.value.isNotBlank()) {
                    "Connected to ${state.backendHost}"
                } else {
                    "Server reset to default (${state.backendHost})."
                }
            }.onFailure { err ->
                _statusMessage.value = err.message
            }
            res
        }

    fun updateCacStatus(appId: String, status: String) {
        repository.updateCacApplicationStatus(appId, status)
        _statusMessage.value = "Filing $appId marked as $status."
    }

    suspend fun fetchServerSlipPdfBytes(slipId: String): ByteArray? {
        return repository.fetchServerSlipPdfBytes(slipId)
    }

    fun findServiceById(serviceId: String): ServiceItem {
        return CatalogData.smartLinkServices.firstOrNull { it.id == serviceId }
            ?: CatalogData.smartLinkServices.first()
    }

    fun resetAiChat() {
        _aiMessages.value = emptyList()
        _aiUiState.value = AiChatUiState.Idle
        _aiActiveModelLabel.value = SmartLinkAiAgent.GENERIC_ROUTER_LABEL
        _aiAutoSwitchNotice.value = null
        _lastReconciliationReport.value = null
    }

    fun dismissAiError() {
        if (_aiUiState.value is AiChatUiState.Error) {
            _aiUiState.value = AiChatUiState.Idle
        }
    }

    fun sendAiMessage(rawPrompt: String) {
        val activeUser = currentUser.value ?: return
        val sanitized = aiAgent.sanitizeUserInput(rawPrompt)
        if (sanitized.isBlank()) return
        if (_aiUiState.value is AiChatUiState.Loading || _aiUiState.value is AiChatUiState.Streaming) {
            return
        }

        val userMsg = AiChatMessage(
            id = "ai-u-${UUID.randomUUID()}",
            isUser = true,
            text = sanitized
        )
        val priorHistory = _aiMessages.value
        _aiMessages.value = priorHistory + userMsg
        _aiAutoSwitchNotice.value = null
        _aiUiState.value = AiChatUiState.Loading(_aiActiveModelLabel.value)

        viewModelScope.launch {
            try {
                val contextText = aiAgent.buildSanitizedContext(
                    user = activeUser,
                    virtualAccount = repository.getVirtualAccount(activeUser),
                    transactions = transactions.value,
                    verifications = verifications.value,
                    filings = cacApplications.value,
                    lastReconciliation = _lastReconciliationReport.value
                )
                val outcome = aiAgent.streamReply(
                    historyMessages = priorHistory,
                    sanitizedUserPrompt = sanitized,
                    sanitizedContext = contextText,
                    backendChatCaller = repository::requestBackendAiChat,
                    onRouterState = { routerLabel, _ ->
                        _aiActiveModelLabel.value = routerLabel
                        _aiAutoSwitchNotice.value = null
                        _aiUiState.value = AiChatUiState.Loading(routerLabel)
                    },
                    onPartialText = { partial, routerLabel ->
                        _aiActiveModelLabel.value = routerLabel
                        _aiUiState.value = AiChatUiState.Streaming(partial, routerLabel)
                    }
                )
                val botMsg = AiChatMessage(
                    id = "ai-m-${UUID.randomUUID()}",
                    isUser = false,
                    text = outcome.cleanText,
                    actions = outcome.actions,
                    modelLabel = null,
                    switchedFromModel = null
                )
                _aiMessages.value = _aiMessages.value + botMsg
                _aiUiState.value = AiChatUiState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e("SmartLinkViewModel", "Smart Link AI chat timed out", e)
                _aiUiState.value = AiChatUiState.Error(
                    "Smart Link AI timed out. Please try again or contact Admin via WhatsApp (${SmartLinkAiAgent.ADMIN_WHATSAPP_DISPLAY}) or Email (${SmartLinkAiAgent.ADMIN_EMAIL})."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("SmartLinkViewModel", "Smart Link AI chat generation failed", e)
                val rawErr = e.localizedMessage?.trim().orEmpty()
                val safeErr = rawErr
                    .replace(Regex("(?i)models/gemini-[a-z0-9.\\-]+"), "Smart Link AI")
                    .replace(Regex("(?i)\\bgemini(?:\\s+[0-9.]+(?:\\s+[a-z\\-]+)*)?\\b"), "Smart Link AI")
                    .replace(Regex("(?i)\\bfirebase\\s+ai\\b"), "Smart Link AI")
                _aiUiState.value = AiChatUiState.Error(
                    safeErr.ifBlank {
                        "Unable to reach Smart Link AI right now. You can chat with Admin on WhatsApp (${SmartLinkAiAgent.ADMIN_WHATSAPP_DISPLAY}) or Email (${SmartLinkAiAgent.ADMIN_EMAIL})."
                    }
                )
            }
        }
    }

    fun runPaymentReconciliation(
        reference: String? = null,
        expectedAmount: Double? = null,
        postToAiChat: Boolean = true
    ) {
        if (_isReconciling.value) return
        _isReconciling.value = true
        viewModelScope.launch {
            try {
                val res = repository.reconcilePaymentOrTransfer(reference, expectedAmount)
                res.onSuccess { report ->
                    _lastReconciliationReport.value = report
                    _statusMessage.value = report.summary
                    if (postToAiChat) {
                        val actions = buildList {
                            if (report.needsAdminEscalation) {
                                add(AiSuggestedAction.ContactAdmin)
                            }
                            add(AiSuggestedAction.OpenWalletFunding)
                            add(AiSuggestedAction.OpenHistory)
                        }
                        val msg = AiChatMessage(
                            id = "ai-rec-${UUID.randomUUID()}",
                            isUser = false,
                            text = report.summary,
                            actions = actions,
                            reconciliationReport = report,
                            modelLabel = "Live Cloud Ledger"
                        )
                        _aiMessages.value = _aiMessages.value + msg
                    }
                }.onFailure { err ->
                    val errText = err.message ?: "Unable to complete payment reconciliation right now."
                    _statusMessage.value = errText
                    if (postToAiChat) {
                        _aiMessages.value = _aiMessages.value + AiChatMessage(
                            id = "ai-rec-err-${UUID.randomUUID()}",
                            isUser = false,
                            text = "$errText\n\nIf your transfer was debited and remains unresolved, contact Admin via WhatsApp (${SmartLinkAiAgent.ADMIN_WHATSAPP_DISPLAY}) or Email (${SmartLinkAiAgent.ADMIN_EMAIL}).",
                            actions = listOf(AiSuggestedAction.ContactAdmin),
                            modelLabel = "Live Cloud Ledger"
                        )
                    }
                }
            } finally {
                _isReconciling.value = false
            }
        }
    }
}
