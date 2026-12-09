package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.data.CatalogData
import com.example.data.SmartLinkRepository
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SmartLinkViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SmartLinkRepository(application)

    val currentUser: StateFlow<UserProfile?> = repository.currentUser
    val transactions: StateFlow<List<WalletTransaction>> = repository.transactions
    val verifications: StateFlow<List<VerificationRecord>> = repository.verifications
    val cacApplications: StateFlow<List<CacFilingApplication>> = repository.cacApplications
    val apiKeys: StateFlow<List<DeveloperApiKey>> = repository.apiKeys
    val isDarkMode: StateFlow<Boolean> = repository.isDarkMode

    private val _hideBalance = MutableStateFlow(false)
    val hideBalance: StateFlow<Boolean> = _hideBalance.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _selectedReceiptTx = MutableStateFlow<WalletTransaction?>(null)
    val selectedReceiptTx: StateFlow<WalletTransaction?> = _selectedReceiptTx.asStateFlow()

    private val _selectedVerificationRecord = MutableStateFlow<VerificationRecord?>(null)
    val selectedVerificationRecord: StateFlow<VerificationRecord?> = _selectedVerificationRecord.asStateFlow()

    private val _newlyGeneratedApiKey = MutableStateFlow<String?>(null)
    val newlyGeneratedApiKey: StateFlow<String?> = _newlyGeneratedApiKey.asStateFlow()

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
        _selectedVerificationRecord.value = record
    }

    fun dismissVerificationSlip() {
        _selectedVerificationRecord.value = null
    }

    fun dismissGeneratedApiKey() {
        _newlyGeneratedApiKey.value = null
    }

    fun refreshData() {
        repository.refreshUserCollections()
        _statusMessage.value = "Wallet ledger and verification records synchronized."
    }

    fun getVirtualAccount(user: UserProfile): VirtualAccountInfo = repository.getVirtualAccount(user)

    fun signIn(email: String, password: String): Result<UserProfile> {
        val result = repository.signIn(email, password)
        result.onFailure { _statusMessage.value = it.message }
        return result
    }

    fun register(fullName: String, email: String, phone: String, password: String): Result<UserProfile> {
        val result = repository.register(fullName, email, phone, password)
        result.onSuccess {
            _statusMessage.value = "Welcome to SmartLink NG! ₦5,000 starter credit added."
        }.onFailure {
            _statusMessage.value = it.message
        }
        return result
    }

    fun resetPassword(email: String, newPassword: String): Result<Unit> {
        val result = repository.resetPassword(email, newPassword)
        result.onSuccess {
            _statusMessage.value = "Password reset successfully. You can now sign in."
        }.onFailure {
            _statusMessage.value = it.message
        }
        return result
    }

    fun signOut() {
        repository.signOut()
        _selectedReceiptTx.value = null
        _selectedVerificationRecord.value = null
    }

    fun fundWallet(amount: Double, channel: String): Result<WalletTransaction> {
        val res = repository.fundWallet(amount, channel)
        res.onSuccess { tx ->
            _statusMessage.value = "Wallet credited via $channel!"
            _selectedReceiptTx.value = tx
        }.onFailure {
            _statusMessage.value = it.message
        }
        return res
    }

    fun validateCustomer(category: BillCategoryType, provider: BillProvider, customerId: String): CustomerValidationInfo {
        return repository.validateCustomer(category, provider, customerId)
    }

    fun payBill(
        category: BillCategoryType,
        provider: BillProvider,
        plan: BillPlan?,
        customerId: String,
        amount: Double,
        meterType: String?,
        pinInput: String?
    ): Result<WalletTransaction> {
        val res = repository.executeBillPayment(category, provider, plan, customerId, amount, meterType, pinInput)
        res.onSuccess { tx ->
            _selectedReceiptTx.value = tx
            _statusMessage.value = "${tx.serviceName} completed successfully!"
        }.onFailure {
            _statusMessage.value = it.message
        }
        return res
    }

    fun runVerification(
        serviceType: VerificationType,
        primaryInput: String,
        slipFormat: String,
        fee: Double,
        extraName: String = "",
        extraGender: String = "Male",
        extraDob: String = "15-04-1994",
        extraBank: String = ""
    ): Result<VerificationRecord> {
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
            _selectedVerificationRecord.value = record
            _statusMessage.value = "${serviceType.title} verified!"
        }.onFailure {
            _statusMessage.value = it.message
        }
        return res
    }

    fun submitManualService(service: ServiceItem, fieldValues: Map<String, String>): Result<CacFilingApplication> {
        val res = repository.submitManualService(service, fieldValues)
        res.onSuccess { app ->
            _statusMessage.value = "Submitted ${app.serviceName} (${app.id})."
        }.onFailure {
            _statusMessage.value = it.message
        }
        return res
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
        val res = repository.createDeveloperApiKey(name, env)
        res.onSuccess { (_, secret) ->
            _newlyGeneratedApiKey.value = secret
            _statusMessage.value = "Developer API Key generated."
        }.onFailure {
            _statusMessage.value = it.message
        }
    }

    fun revokeApiKey(keyId: String) {
        repository.revokeDeveloperApiKey(keyId)
        _statusMessage.value = "API key revoked."
    }

    fun updateCacStatus(appId: String, status: String) {
        repository.updateCacApplicationStatus(appId, status)
        _statusMessage.value = "Filing $appId marked as $status."
    }

    fun findServiceById(serviceId: String): ServiceItem {
        return CatalogData.smartLinkServices.firstOrNull { it.id == serviceId }
            ?: CatalogData.smartLinkServices.first()
    }
}
