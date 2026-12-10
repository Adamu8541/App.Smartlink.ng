package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CatalogData
import com.example.data.SmartLinkRepository
import com.example.model.ActivityEvent
import com.example.model.BillCategoryType
import com.example.model.BillPlan
import com.example.model.BillProvider
import com.example.model.CacFilingApplication
import com.example.model.CustomerValidationInfo
import com.example.model.DeveloperApiKey
import com.example.model.ServiceItem
import com.example.model.UserProfile
import com.example.model.VerificationRecord
import com.example.model.VerificationType
import com.example.model.VirtualAccountInfo
import com.example.model.WalletTransaction
import com.example.network.CloudSyncState
import com.example.util.BiometricAuthHelper
import com.example.util.PdfExportHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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
    val apiKeys: StateFlow<List<DeveloperApiKey>> = repository.apiKeys
    val activityEvents: StateFlow<List<ActivityEvent>> = repository.activityEvents
    val isDarkMode: StateFlow<Boolean> = repository.isDarkMode
    val cloudSyncState: StateFlow<CloudSyncState> = repository.cloudSyncState
    val biometricEnabled: StateFlow<Boolean> = repository.biometricEnabled
    val biometricSavedEmail: StateFlow<String?> = repository.biometricSavedEmail

    private val _hideBalance = MutableStateFlow(false)
    val hideBalance: StateFlow<Boolean> = _hideBalance.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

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

    private val _newlyGeneratedApiKey = MutableStateFlow<String?>(null)
    val newlyGeneratedApiKey: StateFlow<String?> = _newlyGeneratedApiKey.asStateFlow()

    private val _showBiometricSetupPrompt = MutableStateFlow(false)
    val showBiometricSetupPrompt: StateFlow<Boolean> = _showBiometricSetupPrompt.asStateFlow()

    private val _activeLiveApiKeyMask = MutableStateFlow(repository.getActiveLiveDeveloperKeyMask())
    val activeLiveApiKeyMask: StateFlow<String?> = _activeLiveApiKeyMask.asStateFlow()

    private val _customBackendUrl = MutableStateFlow(repository.getCustomBackendUrl())
    val customBackendUrl: StateFlow<String> = _customBackendUrl.asStateFlow()

    private val _customBackendProvidersOnly = MutableStateFlow(repository.isCustomBackendProvidersOnly())
    val customBackendProvidersOnly: StateFlow<Boolean> = _customBackendProvidersOnly.asStateFlow()

    init {
        viewModelScope.launch {
            repository.syncCloudData()
        }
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
            _isBusy.value = true
            try {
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
            } finally {
                _isBusy.value = false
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

    fun dismissGeneratedApiKey() {
        _newlyGeneratedApiKey.value = null
    }

    fun refreshData() {
        repository.refreshUserCollections()
        viewModelScope.launch {
            val res = repository.syncCloudData()
            res.onSuccess { state ->
                _statusMessage.value = if (state.isLiveSession) {
                    "Synced live ledger & ${state.providerStatuses.size} gateway statuses."
                } else {
                    "Synced ${state.providerStatuses.size} gateway statuses."
                }
            }.onFailure { err ->
                _statusMessage.value = "Local cache refreshed; cloud sync note: ${err.message}"
            }
        }
    }

    fun refreshHistorySilently() {
        repository.refreshUserCollections()
        viewModelScope.launch {
            repository.syncCloudData()
        }
    }

    fun getVirtualAccount(user: UserProfile): VirtualAccountInfo = repository.getVirtualAccount(user)

    suspend fun signIn(
        email: String,
        password: String,
        rememberForBiometric: Boolean = false
    ): Result<UserProfile> {
        _isBusy.value = true
        return try {
            val result = repository.signIn(email, password, rememberForBiometric = rememberForBiometric)
            result.onSuccess { user ->
                _activeLiveApiKeyMask.value = repository.getActiveLiveDeveloperKeyMask()
                maybeTriggerBiometricSetupPrompt(user)
            }.onFailure {
                _statusMessage.value = it.message
            }
            result
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun signInWithBiometric(): Result<UserProfile> {
        _isBusy.value = true
        return try {
            val result = repository.signInWithSavedBiometric()
            result.onSuccess {
                _showBiometricSetupPrompt.value = false
            }.onFailure {
                _statusMessage.value = it.message
            }
            result
        } finally {
            _isBusy.value = false
        }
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
        _isBusy.value = true
        return try {
            val result = repository.signIn(email, password, rememberForBiometric = true)
            result.onSuccess {
                _showBiometricSetupPrompt.value = false
                _statusMessage.value = "Biometric fingerprint sign-in enabled for $email."
            }.onFailure {
                _statusMessage.value = it.message
            }
            result
        } finally {
            _isBusy.value = false
        }
    }

    fun disableBiometricSignIn() {
        repository.disableBiometricSignIn()
        _statusMessage.value = "Biometric fingerprint sign-in disabled."
    }

    suspend fun register(fullName: String, email: String, phone: String, password: String): Result<UserProfile> {
        _isBusy.value = true
        return try {
            val result = repository.register(fullName, email, phone, password)
            result.onSuccess { user ->
                _activeLiveApiKeyMask.value = repository.getActiveLiveDeveloperKeyMask()
                _statusMessage.value = "Welcome to SmartLink NG!"
                maybeTriggerBiometricSetupPrompt(user)
            }.onFailure {
                _statusMessage.value = it.message
            }
            result
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun requestPasswordResetOtp(email: String): Result<String> {
        _isBusy.value = true
        return try {
            val result = repository.requestPasswordResetOtp(email)
            result.onSuccess { msg ->
                _statusMessage.value = msg
            }.onFailure { err ->
                _statusMessage.value = err.message
            }
            result
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun verifyOtpAndResetPassword(
        email: String,
        otpCode: String,
        newPassword: String
    ): Result<String> {
        _isBusy.value = true
        return try {
            val result = repository.verifyOtpAndResetPassword(email, otpCode, newPassword)
            result.onSuccess { msg ->
                _statusMessage.value = msg
            }.onFailure { err ->
                _statusMessage.value = err.message
            }
            result
        } finally {
            _isBusy.value = false
        }
    }

    fun signOut() {
        repository.signOut()
        _showBiometricSetupPrompt.value = false
        _selectedReceiptTx.value = null
        _selectedVerificationRecord.value = null
        _downloadedSlipModal.value = null
        _activeLiveApiKeyMask.value = repository.getActiveLiveDeveloperKeyMask()
    }

    suspend fun fundWallet(amount: Double, channel: String): Result<WalletTransaction> {
        _isBusy.value = true
        return try {
            val res = repository.fundWallet(amount, channel)
            res.onSuccess { tx ->
                _statusMessage.value = "Wallet credited via $channel!"
                _selectedReceiptTx.value = tx
            }.onFailure {
                _statusMessage.value = it.message
            }
            res
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun loadBillPlans(category: BillCategoryType, providerCode: String): List<BillPlan> {
        return repository.fetchLiveBillPlans(category, providerCode)
    }

    suspend fun validateCustomer(category: BillCategoryType, provider: BillProvider, customerId: String): CustomerValidationInfo {
        return repository.validateCustomer(category, provider, customerId)
    }

    suspend fun payBill(
        category: BillCategoryType,
        provider: BillProvider,
        plan: BillPlan?,
        customerId: String,
        amount: Double,
        meterType: String?,
        pinInput: String?
    ): Result<WalletTransaction> {
        _isBusy.value = true
        return try {
            val res = repository.executeBillPayment(category, provider, plan, customerId, amount, meterType, pinInput)
            res.onSuccess { tx ->
                _selectedReceiptTx.value = tx
                _statusMessage.value = "${tx.serviceName} completed successfully!"
            }.onFailure {
                _statusMessage.value = it.message
            }
            res
        } finally {
            _isBusy.value = false
        }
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
    ): Result<VerificationRecord> {
        _isBusy.value = true
        _verificationStepIndex.value = 1
        return try {
            _verificationStepIndex.value = 2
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
            _activeLiveApiKeyMask.value = repository.getActiveLiveDeveloperKeyMask()
            res.onSuccess { record ->
                if (serviceType == VerificationType.CAC) {
                    _selectedVerificationRecord.value = record
                    _statusMessage.value = "${serviceType.title} verified!"
                } else {
                    // For all NIN & BVN slips/cards: do NOT show returned data preview.
                    // Immediately overlay (including portrait) and auto-download PDF to device, then open action modal.
                    _verificationStepIndex.value = 3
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
                        _statusMessage.value = "${slipFormat} downloaded to ${exportRes.displayLocation}"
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
            _isBusy.value = false
        }
    }

    suspend fun submitManualService(service: ServiceItem, fieldValues: Map<String, String>): Result<CacFilingApplication> {
        _isBusy.value = true
        return try {
            val res = repository.submitManualService(service, fieldValues)
            res.onSuccess { app ->
                _statusMessage.value = "Submitted ${app.serviceName} (${app.id})."
            }.onFailure {
                _statusMessage.value = it.message
            }
            res
        } finally {
            _isBusy.value = false
        }
    }

    fun updateSecurity(
        newPhone: String? = null,
        newEmail: String? = null,
        newPassword: String? = null,
        newPin: String? = null,
        togglePinRequired: Boolean? = null
    ): Result<UserProfile> {
        val res = repository.updateSecurityProfile(newPhone, newEmail, newPassword, newPin, togglePinRequired)
        res.onSuccess {
            _statusMessage.value = "Account security settings updated."
        }.onFailure {
            _statusMessage.value = it.message
        }
        return res
    }

    fun createApiKey(name: String, env: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.createDeveloperApiKey(name, env)
                res.onSuccess { (_, secret) ->
                    _newlyGeneratedApiKey.value = secret
                    _activeLiveApiKeyMask.value = repository.getActiveLiveDeveloperKeyMask()
                    _statusMessage.value = if (env.equals("LIVE", ignoreCase = true)) {
                        "Live Developer API Key generated and activated for verification."
                    } else {
                        "Sandbox Developer API Key generated."
                    }
                }.onFailure {
                    _statusMessage.value = it.message
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveExistingApiKey(rawKey: String): Boolean {
        val res = repository.saveExistingDeveloperApiKey(rawKey)
        return res.fold(
            onSuccess = {
                _activeLiveApiKeyMask.value = repository.getActiveLiveDeveloperKeyMask()
                _statusMessage.value = "Live Developer API Key saved and activated."
                true
            },
            onFailure = { err ->
                _statusMessage.value = err.message
                false
            }
        )
    }

    suspend fun saveCustomBackendUrl(rawUrl: String?, providersOnly: Boolean): Result<CloudSyncState> {
        _isBusy.value = true
        return try {
            val res = repository.saveCustomBackendUrl(rawUrl, providersOnly)
            res.onSuccess { state ->
                _customBackendUrl.value = repository.getCustomBackendUrl()
                _customBackendProvidersOnly.value = repository.isCustomBackendProvidersOnly()
                val providersInfo = if (state.providerStatuses.isNotEmpty()) {
                    " • ${state.providerStatuses.size} providers active"
                } else ""
                _statusMessage.value = if (_customBackendUrl.value.isNotBlank()) {
                    "Connected to ${state.backendHost}$providersInfo"
                } else {
                    "Server reset to default (${state.backendHost})."
                }
            }.onFailure { err ->
                _statusMessage.value = err.message
            }
            res
        } finally {
            _isBusy.value = false
        }
    }

    fun revokeApiKey(keyId: String) {
        viewModelScope.launch {
            repository.revokeDeveloperApiKey(keyId)
            _activeLiveApiKeyMask.value = repository.getActiveLiveDeveloperKeyMask()
            _statusMessage.value = "API key revoked."
        }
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
}
