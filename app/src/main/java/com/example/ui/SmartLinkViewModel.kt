package com.example.ui

import android.app.Application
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
import com.example.util.PdfExportHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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

    private val _newlyGeneratedApiKey = MutableStateFlow<String?>(null)
    val newlyGeneratedApiKey: StateFlow<String?> = _newlyGeneratedApiKey.asStateFlow()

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
        _lastAutoSavedSlipPath.value = null
        _selectedVerificationRecord.value = record
    }

    fun dismissVerificationSlip() {
        _lastAutoSavedSlipPath.value = null
        _selectedVerificationRecord.value = null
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

    suspend fun signIn(email: String, password: String): Result<UserProfile> {
        _isBusy.value = true
        return try {
            val result = repository.signIn(email, password)
            result.onFailure { _statusMessage.value = it.message }
            result
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun register(fullName: String, email: String, phone: String, password: String): Result<UserProfile> {
        _isBusy.value = true
        return try {
            val result = repository.register(fullName, email, phone, password)
            result.onSuccess {
                _statusMessage.value = "Welcome to SmartLink NG!"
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
        _selectedReceiptTx.value = null
        _selectedVerificationRecord.value = null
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
        return try {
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
                val serverBytes = runCatching { repository.fetchServerSlipPdfBytes(record.id) }.getOrNull()
                val exportRes = PdfExportHelper.saveVerificationSlipPdf(getApplication(), record, serverBytes)
                val savedLocation = exportRes.getOrNull()?.displayLocation
                _lastAutoSavedSlipPath.value = savedLocation
                _selectedVerificationRecord.value = record
                _statusMessage.value = if (savedLocation != null) {
                    "${serviceType.title} verified! Slip auto-saved to $savedLocation"
                } else {
                    "${serviceType.title} verified!"
                }
            }.onFailure {
                _statusMessage.value = it.message
            }
            res
        } finally {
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
                    _statusMessage.value = "Developer API Key generated."
                }.onFailure {
                    _statusMessage.value = it.message
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun revokeApiKey(keyId: String) {
        viewModelScope.launch {
            repository.revokeDeveloperApiKey(keyId)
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
