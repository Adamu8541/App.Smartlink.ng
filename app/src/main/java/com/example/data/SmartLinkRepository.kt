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
import com.example.util.Formatters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import kotlin.math.abs

class SmartLinkRepository(context: Context) {

    private val db = SmartLinkDatabaseHelper(context.applicationContext)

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

    init {
        seedDemoAccountsIfNeeded()
        _isDarkMode.value = db.getPref("dark_mode") == "true"
        val savedUid = db.getPref("active_user_uid")
        if (!savedUid.isNullOrBlank()) {
            db.getUserByUid(savedUid)?.let { loadUserSession(it) }
        }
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

    fun signIn(email: String, password: String): Result<UserProfile> {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isEmpty() || password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Email and password are required."))
        }
        val user = db.getUserByEmailAndPassword(cleanEmail, password)
            ?: return Result.failure(IllegalArgumentException("Invalid email or password. Try user@smartlinkng.com.ng / SmartLink@2026"))
        loadUserSession(user)
        return Result.success(user)
    }

    fun register(
        fullName: String,
        email: String,
        phone: String,
        password: String
    ): Result<UserProfile> {
        val cleanName = fullName.trim()
        val emailCheck = Formatters.validateEmail(email)
        if (cleanName.length < 3) return Result.failure(IllegalArgumentException("Enter your full legal name."))
        if (!emailCheck.valid) return Result.failure(IllegalArgumentException(emailCheck.error))
        val phoneCheck = Formatters.validateNigerianPhone(phone)
        if (!phoneCheck.valid) return Result.failure(IllegalArgumentException(phoneCheck.error))
        if (password.length < 6) return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        if (db.getUserByEmail(emailCheck.formattedValue) != null) {
            return Result.failure(IllegalArgumentException("An account with this email already exists."))
        }

        val uid = "USR-${UUID.randomUUID().toString().take(8).uppercase()}"
        val newUser = UserProfile(
            uid = uid,
            email = emailCheck.formattedValue,
            fullName = cleanName,
            phoneNumber = phoneCheck.formattedValue,
            role = UserRole.CUSTOMER,
            walletBalance = 5000.0,
            referralCode = "SML-${(100000..999999).random()}"
        )
        db.insertUser(newUser, password)
        db.insertTransaction(
            WalletTransaction(
                id = "TXN-WELCOME-${System.currentTimeMillis()}",
                userId = uid,
                reference = "SL-WELCOME-${(100000..999999).random()}",
                type = TransactionType.WALLET_FUNDING,
                serviceName = "Welcome Wallet Bonus",
                description = "Starter digital wallet credit upon registration",
                amount = 5000.0,
                balanceBefore = 0.0,
                balanceAfter = 5000.0,
                portal = "SYSTEM_CREDIT"
            )
        )
        loadUserSession(newUser)
        return Result.success(newUser)
    }

    fun resetPassword(email: String, newPassword: String): Result<Unit> {
        if (newPassword.length < 6) return Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        val updated = db.updatePasswordByEmail(email, newPassword)
        return if (updated) Result.success(Unit)
        else Result.failure(IllegalArgumentException("No account found for that email address."))
    }

    fun signOut() {
        db.setPref("active_user_uid", null)
        _currentUser.value = null
        refreshUserCollections(null)
    }

    fun getVirtualAccount(user: UserProfile): VirtualAccountInfo {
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

    // TODO: Wire live bank webhook / card payment gateway verification via Retrofit when live backend URL is configured
    fun fundWallet(amount: Double, channel: String): Result<WalletTransaction> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not signed in"))
        if (amount < 100.0) return Result.failure(IllegalArgumentException("Minimum funding amount is ₦100."))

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
        return Result.success(tx)
    }

    fun validateCustomer(category: BillCategoryType, provider: BillProvider, customerId: String): CustomerValidationInfo {
        val clean = customerId.trim()
        if (clean.length < 6) {
            return CustomerValidationInfo(false, errorMessage = "Enter a valid ${if (category == BillCategoryType.ELECTRICITY) "meter" else "account/IUC"} number (min 6 digits).")
        }
        val names = listOf("ABUBAKAR MUHAMMAD", "CHINEDU OKAFOR", "FATIMA YUSUF", "ADEBAYO OGUNLEYE", "AISHA USMAN")
        val idx = abs(clean.hashCode()) % names.size
        return CustomerValidationInfo(
            valid = true,
            customerName = names[idx],
            customerAddress = "Plot ${10 + (idx * 4)}, Abuja / Lagos Service Zone (${provider.code})",
            accountStatus = "ACTIVE"
        )
    }

    fun executeBillPayment(
        category: BillCategoryType,
        provider: BillProvider,
        plan: BillPlan?,
        customerId: String,
        amount: Double,
        meterType: String?,
        pinInput: String?
    ): Result<WalletTransaction> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Please sign in first."))
        if (user.pinRequiredForTransactions && user.hasTransactionPin && user.transactionPin != pinInput) {
            return Result.failure(IllegalArgumentException("Incorrect 4-digit Transaction PIN."))
        }
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Enter a valid amount greater than ₦0."))

        if (category == BillCategoryType.DATA) {
            val phoneCheck = Formatters.validateNigerianPhone(customerId)
            if (!phoneCheck.valid) return Result.failure(IllegalArgumentException(phoneCheck.error))
        } else if (customerId.trim().length < 5) {
            return Result.failure(IllegalArgumentException("Please enter a valid Customer / Meter / IUC ID."))
        }

        val charge = if (category == BillCategoryType.ELECTRICITY || category == BillCategoryType.CABLE_TV) 100.0 else 0.0
        val total = amount + charge
        if (user.walletBalance < total) {
            return Result.failure(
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

        val txType = when (category) {
            BillCategoryType.DATA -> TransactionType.VTU_DATA
            BillCategoryType.ELECTRICITY -> TransactionType.UTILITY_ELECTRICITY
            BillCategoryType.CABLE_TV -> TransactionType.CABLE_TV
            BillCategoryType.EDUCATION -> TransactionType.EDUCATION_PIN
            BillCategoryType.INTERNET -> TransactionType.INTERNET_SUB
            BillCategoryType.BETTING -> TransactionType.BETTING_TOPUP
        }

        val title = plan?.planName ?: "${provider.name} ${category.label}"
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
        return Result.success(tx)
    }

    fun executeVerification(
        serviceType: VerificationType,
        primaryInput: String,
        slipFormat: String,
        fee: Double,
        extraName: String = "",
        extraGender: String = "Male",
        extraDob: String = "15-04-1994",
        extraBank: String = ""
    ): Result<VerificationRecord> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Please sign in first."))
        val validation = Formatters.validateVerificationInput(serviceType, primaryInput)
        if (!validation.valid) {
            return Result.failure(IllegalArgumentException(validation.error))
        }
        if (user.walletBalance < fee) {
            return Result.failure(
                IllegalStateException(
                    "Insufficient balance. Required ${Formatters.formatNaira(fee)}, available ${Formatters.formatNaira(user.walletBalance)}."
                )
            )
        }

        val cleanId = validation.formattedValue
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
                userId = user.uid,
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
                portal = "VERIFICATION_ENGINE"
            )
        )

        loadUserSession(updatedUser)
        return Result.success(record)
    }

    fun submitManualService(
        service: ServiceItem,
        fieldValues: Map<String, String>
    ): Result<CacFilingApplication> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Please sign in first."))
        val fee = service.price ?: 0.0
        if (user.walletBalance < fee) {
            return Result.failure(
                IllegalStateException(
                    "Insufficient wallet balance. Fee is ${Formatters.formatNaira(fee)}, available ${Formatters.formatNaira(user.walletBalance)}."
                )
            )
        }

        val missing = service.fields.firstOrNull { it.required && fieldValues[it.name].isNullOrBlank() }
        if (missing != null) {
            return Result.failure(IllegalArgumentException("${missing.label} is required."))
        }

        val before = user.walletBalance
        val after = before - fee
        val updatedUser = user.copy(walletBalance = after)
        db.updateUser(updatedUser)

        val filingId = "FIL-${(100000..999999).random()}"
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
                portal = "MANUAL_DESK"
            )
        )

        loadUserSession(updatedUser)
        return Result.success(app)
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

    fun createDeveloperApiKey(name: String, env: String): Result<Pair<DeveloperApiKey, String>> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Not signed in."))
        val cleanName = name.trim().ifEmpty { "SmartLink Integration Key" }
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
        return Result.success(key to fullKey)
    }

    fun revokeDeveloperApiKey(keyId: String) {
        db.deleteApiKey(keyId)
        refreshUserCollections()
    }

    fun updateCacApplicationStatus(appId: String, status: String) {
        val comment = if (status == "APPROVED") "Approved by SmartLink Compliance Desk" else "Requires additional documentation"
        db.updateCacStatus(appId, status, comment)
        refreshUserCollections()
    }
}
