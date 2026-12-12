package com.example.model

import kotlinx.serialization.Serializable

@Serializable
enum class UserRole {
    CUSTOMER,
    AGENT_VENDOR,
    STAFF,
    ADMIN,
    SUPER_ADMIN
}

@Serializable
data class UserProfile(
    val uid: String,
    val email: String,
    val fullName: String,
    val phoneNumber: String = "",
    val role: UserRole = UserRole.CUSTOMER,
    val walletBalance: Double = 0.0,
    val referralCode: String = "",
    val hasTransactionPin: Boolean = false,
    val pinRequiredForTransactions: Boolean = false,
    val transactionPin: String = "",
    val isVerified: Boolean = true,
    val status: String = "ACTIVE",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
enum class ServiceCategory(val label: String) {
    ALL("All Solutions"),
    IDENTITY("NIN & Identity"),
    BANKING("BVN & Banking"),
    VTU("Data & Utilities"),
    EDUCATION("Exam PINs & Cards"),
    CAC("CAC & Corporate"),
    ICT("ICT & Portals")
}

@Serializable
enum class FieldType {
    TEXT,
    NUMBER,
    EMAIL,
    PHONE,
    SELECT,
    TEXTAREA,
    DATE
}

@Serializable
data class ServiceField(
    val name: String,
    val label: String,
    val type: FieldType = FieldType.TEXT,
    val placeholder: String = "",
    val required: Boolean = true,
    val options: List<String> = emptyList(),
    val helpText: String = ""
)

@Serializable
data class ServiceItem(
    val id: String,
    val name: String,
    val category: ServiceCategory,
    val description: String,
    val price: Double? = null,
    val priceLabel: String? = null,
    val actionLabel: String,
    val badge: String? = null,
    val isWhatsAppDesk: Boolean = false,
    val processingTime: String = "Instant",
    val fields: List<ServiceField> = emptyList()
)

@Serializable
enum class BillCategoryType(val label: String, val requiresValidation: Boolean, val eta: String) {
    DATA("Data Bundles", false, "Instant (~1.5s)"),
    ELECTRICITY("Electricity Tokens", true, "Instant (~2.0s)"),
    CABLE_TV("Cable TV", true, "Instant (~1.8s)"),
    EDUCATION("Exam PINs", false, "Instant (~1.0s)")
}

@Serializable
data class BillProvider(
    val id: String,
    val code: String,
    val name: String,
    val category: BillCategoryType,
    val supportedMeterTypes: List<String> = emptyList()
)

@Serializable
data class BillPlan(
    val id: String,
    val providerCode: String,
    val planName: String,
    val dataType: String = "",
    val validity: String = "",
    val amount: Double,
    val category: BillCategoryType
)

@Serializable
data class CustomerValidationInfo(
    val valid: Boolean,
    val customerName: String = "",
    val customerAddress: String = "",
    val accountStatus: String = "ACTIVE",
    val errorMessage: String? = null
)

@Serializable
enum class VerificationType(val title: String, val category: String, val defaultFee: Double) {
    NIN("NIN Identity Verification", "IDENTITY", 500.0),
    NIN_PHONE("NIN With Phone Number (Coming Soon)", "IDENTITY", 500.0),
    NIN_DEMOGRAPHY("NIN Demography Lookup (Coming Soon)", "IDENTITY", 600.0),
    BVN("BVN Banking Verification", "IDENTITY", 500.0),
    BVN_PHONE("BVN Phone Retrieval", "IDENTITY", 500.0),
    CAC("CAC Corporate Verification", "CORPORATE", 500.0)
}

@Serializable
data class SlipFormatOption(
    val id: String,
    val name: String,
    val badge: String,
    val price: Double,
    val dimensions: String,
    val description: String
)

@Serializable
data class VerificationRecord(
    val id: String,
    val userId: String,
    val serviceType: VerificationType,
    val serviceTitle: String,
    val reference: String,
    val trackingId: String,
    val verifiedId: String,
    val maskedId: String,
    val fullName: String,
    val gender: String,
    val dateOfBirth: String,
    val phoneNumber: String,
    val stateOfOrigin: String,
    val lga: String,
    val address: String,
    val slipFormat: String,
    val fee: Double,
    val status: String = "SUCCESS",
    val providerName: String,
    val createdAt: Long = System.currentTimeMillis(),
    val photoBase64: String = "",
    val surname: String = "",
    val firstName: String = "",
    val middleName: String = "",
    val maritalStatus: String = "",
    val enrolmentInstitution: String = "",
    val enrolmentBranch: String = "",
    val originState: String = "",
    val originLga: String = "",
    val residenceState: String = "",
    val residenceLga: String = ""
)

@Serializable
enum class TransactionType {
    WALLET_FUNDING,
    NIN_VERIFICATION,
    BVN_VERIFICATION,
    CAC_VERIFICATION,
    TIN_VERIFICATION,
    BANK_VERIFICATION,
    CAC_REGISTRATION,
    VTU_DATA,
    UTILITY_ELECTRICITY,
    CABLE_TV,
    EDUCATION_PIN,
    BETTING_TOPUP,
    INTERNET_SUB,
    GOVERNMENT_SERVICE,
    ICT_CONSULTATION
}

@Serializable
enum class TransactionStatus {
    SUCCESS,
    PENDING,
    FAILED,
    REVERSED
}

@Serializable
data class WalletTransaction(
    val id: String,
    val userId: String,
    val reference: String,
    val type: TransactionType,
    val serviceName: String,
    val description: String,
    val amount: Double,
    val fee: Double = 0.0,
    val balanceBefore: Double,
    val balanceAfter: Double,
    val status: TransactionStatus = TransactionStatus.SUCCESS,
    val recipientDetails: String = "",
    val tokenOrPin: String = "",
    val portal: String = "WALLET_DEBIT",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class CacFilingApplication(
    val id: String,
    val userId: String,
    val serviceId: String,
    val serviceName: String,
    val proposedName1: String,
    val proposedName2: String,
    val natureOfBusiness: String,
    val applicantName: String,
    val applicantPhone: String,
    val fee: Double,
    val status: String = "PENDING",
    val comments: String = "Submitted for Corporate Registry review",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class VirtualAccountInfo(
    val bankName: String = "PalmPay",
    val accountNumber: String,
    val accountName: String,
    val providerName: String = "SmartLink Banking Gateway",
    val reference: String
)

@Serializable
data class LegalSection(
    val title: String,
    val paragraphs: List<String>,
    val callout: String? = null
)

@Serializable
data class LegalDocument(
    val id: String,
    val title: String,
    val shortTitle: String,
    val category: String,
    val summary: String,
    val version: String,
    val lastUpdated: String,
    val highlights: List<String>,
    val sections: List<LegalSection>
)

@Serializable
data class ActivityEvent(
    val id: String,
    val userId: String,
    val category: String,
    val title: String,
    val description: String,
    val status: String = "SUCCESS",
    val reference: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
enum class ReconciliationOutcome {
    BALANCE_CREDITED,
    MATCHED_SUCCESS,
    PENDING_PROCESSING,
    FAILED_OR_REVERSED,
    NOT_FOUND_NEEDS_ADMIN
}

@Serializable
data class ReconciliationReport(
    val outcome: ReconciliationOutcome,
    val queryReference: String = "",
    val expectedAmount: Double? = null,
    val previousBalance: Double,
    val syncedBalance: Double,
    val balanceDelta: Double,
    val matchedTransaction: WalletTransaction? = null,
    val recentFundingCount: Int = 0,
    val summary: String,
    val needsAdminEscalation: Boolean,
    val checkedAt: Long = System.currentTimeMillis()
)
