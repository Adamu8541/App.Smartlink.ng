package com.example.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.model.ActivityEvent
import com.example.model.CacFilingApplication
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.VerificationRecord
import com.example.model.VerificationType
import com.example.model.WalletTransaction

class SmartLinkDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {
    companion object {
        private const val DATABASE_NAME = "smartlink_ng.db"
        private const val DATABASE_VERSION = 7
    }

    init {
        runCatching { setWriteAheadLoggingEnabled(true) }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE users (
                uid TEXT PRIMARY KEY,
                email TEXT UNIQUE NOT NULL,
                password TEXT NOT NULL,
                full_name TEXT NOT NULL,
                phone_number TEXT NOT NULL,
                role TEXT NOT NULL,
                wallet_balance REAL NOT NULL,
                referral_code TEXT NOT NULL,
                has_transaction_pin INTEGER NOT NULL DEFAULT 0,
                pin_required INTEGER NOT NULL DEFAULT 0,
                transaction_pin TEXT NOT NULL DEFAULT '',
                status TEXT NOT NULL DEFAULT 'ACTIVE',
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE transactions (
                id TEXT PRIMARY KEY,
                user_id TEXT NOT NULL,
                reference TEXT NOT NULL,
                type TEXT NOT NULL,
                service_name TEXT NOT NULL,
                description TEXT NOT NULL,
                amount REAL NOT NULL,
                fee REAL NOT NULL,
                balance_before REAL NOT NULL,
                balance_after REAL NOT NULL,
                status TEXT NOT NULL,
                recipient_details TEXT NOT NULL,
                token_or_pin TEXT NOT NULL,
                portal TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE verifications (
                id TEXT PRIMARY KEY,
                user_id TEXT NOT NULL,
                service_type TEXT NOT NULL,
                service_title TEXT NOT NULL,
                reference TEXT NOT NULL,
                tracking_id TEXT NOT NULL,
                verified_id TEXT NOT NULL,
                masked_id TEXT NOT NULL,
                full_name TEXT NOT NULL,
                gender TEXT NOT NULL,
                date_of_birth TEXT NOT NULL,
                phone_number TEXT NOT NULL,
                state_of_origin TEXT NOT NULL,
                lga TEXT NOT NULL,
                address TEXT NOT NULL,
                slip_format TEXT NOT NULL,
                fee REAL NOT NULL,
                status TEXT NOT NULL,
                provider_name TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                photo_base64 TEXT NOT NULL DEFAULT '',
                surname TEXT NOT NULL DEFAULT '',
                first_name TEXT NOT NULL DEFAULT '',
                middle_name TEXT NOT NULL DEFAULT '',
                marital_status TEXT NOT NULL DEFAULT '',
                enrolment_institution TEXT NOT NULL DEFAULT '',
                enrolment_branch TEXT NOT NULL DEFAULT '',
                origin_state TEXT NOT NULL DEFAULT '',
                origin_lga TEXT NOT NULL DEFAULT '',
                residence_state TEXT NOT NULL DEFAULT '',
                residence_lga TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE cac_applications (
                id TEXT PRIMARY KEY,
                user_id TEXT NOT NULL,
                service_id TEXT NOT NULL,
                service_name TEXT NOT NULL,
                proposed_name_1 TEXT NOT NULL,
                proposed_name_2 TEXT NOT NULL,
                nature_of_business TEXT NOT NULL,
                applicant_name TEXT NOT NULL,
                applicant_phone TEXT NOT NULL,
                fee REAL NOT NULL,
                status TEXT NOT NULL,
                comments TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE app_prefs (
                pref_key TEXT PRIMARY KEY,
                pref_value TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS activity_events (
                id TEXT PRIMARY KEY,
                user_id TEXT NOT NULL,
                category TEXT NOT NULL,
                title TEXT NOT NULL,
                description TEXT NOT NULL,
                status TEXT NOT NULL,
                reference TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        createPerformanceIndexes(db)
    }

    private fun createPerformanceIndexes(db: SQLiteDatabase) {
        runCatching { db.execSQL("CREATE INDEX IF NOT EXISTS idx_transactions_user_created ON transactions(user_id, created_at DESC)") }
        runCatching { db.execSQL("CREATE INDEX IF NOT EXISTS idx_verifications_user_created ON verifications(user_id, created_at DESC)") }
        runCatching { db.execSQL("CREATE INDEX IF NOT EXISTS idx_cac_user_created ON cac_applications(user_id, created_at DESC)") }
        runCatching { db.execSQL("CREATE INDEX IF NOT EXISTS idx_activity_user_created ON activity_events(user_id, created_at DESC)") }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS activity_events (
                    id TEXT PRIMARY KEY,
                    user_id TEXT NOT NULL,
                    category TEXT NOT NULL,
                    title TEXT NOT NULL,
                    description TEXT NOT NULL,
                    status TEXT NOT NULL,
                    reference TEXT NOT NULL,
                    created_at INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }
        if (oldVersion < 3) {
            runCatching {
                db.execSQL("ALTER TABLE verifications ADD COLUMN photo_base64 TEXT NOT NULL DEFAULT ''")
            }
        }
        if (oldVersion < 4) {
            runCatching {
                db.execSQL("DROP TABLE IF EXISTS api_keys")
            }
        }
        if (oldVersion < 5) {
            runCatching { db.execSQL("ALTER TABLE verifications ADD COLUMN surname TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE verifications ADD COLUMN first_name TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE verifications ADD COLUMN middle_name TEXT NOT NULL DEFAULT ''") }
        }
        if (oldVersion < 6) {
            runCatching { db.execSQL("ALTER TABLE verifications ADD COLUMN marital_status TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE verifications ADD COLUMN enrolment_institution TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE verifications ADD COLUMN enrolment_branch TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE verifications ADD COLUMN origin_state TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE verifications ADD COLUMN origin_lga TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE verifications ADD COLUMN residence_state TEXT NOT NULL DEFAULT ''") }
            runCatching { db.execSQL("ALTER TABLE verifications ADD COLUMN residence_lga TEXT NOT NULL DEFAULT ''") }
        }
        if (oldVersion < 7) {
            createPerformanceIndexes(db)
        }
    }

    fun runInTransaction(block: () -> Unit) {
        val db = writableDatabase
        db.beginTransactionNonExclusive()
        try {
            block()
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getPref(key: String): String? {
        readableDatabase.rawQuery(
            "SELECT pref_value FROM app_prefs WHERE pref_key = ?",
            arrayOf(key)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    fun setPref(key: String, value: String?) {
        if (value == null) {
            writableDatabase.delete("app_prefs", "pref_key = ?", arrayOf(key))
        } else {
            val cv = ContentValues().apply {
                put("pref_key", key)
                put("pref_value", value)
            }
            writableDatabase.insertWithOnConflict("app_prefs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun getUserByEmailAndPassword(email: String, password: String): UserProfile? {
        readableDatabase.rawQuery(
            "SELECT * FROM users WHERE lower(email) = lower(?) AND password = ? LIMIT 1",
            arrayOf(email.trim(), password)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursorToUser(cursor) else null
        }
    }

    fun getUserByEmail(email: String): UserProfile? {
        readableDatabase.rawQuery(
            "SELECT * FROM users WHERE lower(email) = lower(?) LIMIT 1",
            arrayOf(email.trim())
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursorToUser(cursor) else null
        }
    }

    fun getUserByUid(uid: String): UserProfile? {
        readableDatabase.rawQuery(
            "SELECT * FROM users WHERE uid = ? LIMIT 1",
            arrayOf(uid)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursorToUser(cursor) else null
        }
    }

    fun insertUser(user: UserProfile, password: String) {
        val cv = ContentValues().apply {
            put("uid", user.uid)
            put("email", user.email.trim().lowercase())
            put("password", password)
            put("full_name", user.fullName)
            put("phone_number", user.phoneNumber)
            put("role", user.role.name)
            put("wallet_balance", user.walletBalance)
            put("referral_code", user.referralCode)
            put("has_transaction_pin", if (user.hasTransactionPin) 1 else 0)
            put("pin_required", if (user.pinRequiredForTransactions) 1 else 0)
            put("transaction_pin", user.transactionPin)
            put("status", user.status)
            put("created_at", user.createdAt)
        }
        writableDatabase.insertWithOnConflict("users", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun updateUser(user: UserProfile, newPassword: String? = null) {
        val cv = ContentValues().apply {
            put("email", user.email.trim().lowercase())
            put("full_name", user.fullName)
            put("phone_number", user.phoneNumber)
            put("role", user.role.name)
            put("wallet_balance", user.walletBalance)
            put("has_transaction_pin", if (user.hasTransactionPin) 1 else 0)
            put("pin_required", if (user.pinRequiredForTransactions) 1 else 0)
            put("transaction_pin", user.transactionPin)
            put("status", user.status)
            if (newPassword != null) {
                put("password", newPassword)
            }
        }
        writableDatabase.update("users", cv, "uid = ?", arrayOf(user.uid))
    }

    fun updatePasswordByEmail(email: String, newPassword: String): Boolean {
        val cv = ContentValues().apply { put("password", newPassword) }
        return writableDatabase.update("users", cv, "lower(email) = lower(?)", arrayOf(email.trim())) > 0
    }

    fun getAllUsers(): List<UserProfile> {
        val list = mutableListOf<UserProfile>()
        readableDatabase.rawQuery("SELECT * FROM users ORDER BY created_at DESC", null).use { c ->
            while (c.moveToNext()) list.add(cursorToUser(c))
        }
        return list
    }

    fun deleteDemoAccounts(): List<String> {
        val demoUids = mutableListOf("USR-DEMO-001", "ADM-SUPER-001")
        readableDatabase.rawQuery(
            "SELECT uid FROM users WHERE lower(email) IN ('user@smartlinkng.com.ng', 'admin@smartlinkng.com.ng')",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val uid = c.getString(0)
                if (uid !in demoUids) demoUids.add(uid)
            }
        }
        demoUids.forEach { uid ->
            writableDatabase.delete("transactions", "user_id = ?", arrayOf(uid))
            writableDatabase.delete("verifications", "user_id = ?", arrayOf(uid))
            writableDatabase.delete("cac_applications", "user_id = ?", arrayOf(uid))
            writableDatabase.delete("activity_events", "user_id = ?", arrayOf(uid))
            writableDatabase.delete("users", "uid = ?", arrayOf(uid))
        }
        writableDatabase.delete(
            "users",
            "lower(email) IN ('user@smartlinkng.com.ng', 'admin@smartlinkng.com.ng')",
            null
        )
        return demoUids
    }

    fun deleteHistoryOlderThan(userId: String, cutoffMillis: Long): Int {
        var deleted = 0
        val args = arrayOf(userId, cutoffMillis.toString())
        deleted += writableDatabase.delete("transactions", "user_id = ? AND created_at < ?", args)
        deleted += writableDatabase.delete("verifications", "user_id = ? AND created_at < ?", args)
        deleted += writableDatabase.delete("cac_applications", "user_id = ? AND created_at < ?", args)
        deleted += writableDatabase.delete("activity_events", "user_id = ? AND created_at < ?", args)
        return deleted
    }

    fun insertActivityEvent(event: ActivityEvent) {
        val cv = ContentValues().apply {
            put("id", event.id)
            put("user_id", event.userId)
            put("category", event.category)
            put("title", event.title)
            put("description", event.description)
            put("status", event.status)
            put("reference", event.reference)
            put("created_at", event.createdAt)
        }
        writableDatabase.insertWithOnConflict("activity_events", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getActivityEventsForUser(userId: String): List<ActivityEvent> {
        val list = mutableListOf<ActivityEvent>()
        readableDatabase.rawQuery(
            "SELECT * FROM activity_events WHERE user_id = ? ORDER BY created_at DESC",
            arrayOf(userId)
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    ActivityEvent(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        userId = c.getString(c.getColumnIndexOrThrow("user_id")),
                        category = c.getString(c.getColumnIndexOrThrow("category")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        description = c.getString(c.getColumnIndexOrThrow("description")),
                        status = c.getString(c.getColumnIndexOrThrow("status")),
                        reference = c.getString(c.getColumnIndexOrThrow("reference")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return list
    }

    fun insertTransaction(tx: WalletTransaction) {
        val cv = ContentValues().apply {
            put("id", tx.id)
            put("user_id", tx.userId)
            put("reference", tx.reference)
            put("type", tx.type.name)
            put("service_name", tx.serviceName)
            put("description", tx.description)
            put("amount", tx.amount)
            put("fee", tx.fee)
            put("balance_before", tx.balanceBefore)
            put("balance_after", tx.balanceAfter)
            put("status", tx.status.name)
            put("recipient_details", tx.recipientDetails)
            put("token_or_pin", tx.tokenOrPin)
            put("portal", tx.portal)
            put("created_at", tx.createdAt)
        }
        writableDatabase.insertWithOnConflict("transactions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getTransactionsForUser(userId: String): List<WalletTransaction> {
        val list = mutableListOf<WalletTransaction>()
        readableDatabase.rawQuery(
            "SELECT * FROM transactions WHERE user_id = ? ORDER BY created_at DESC",
            arrayOf(userId)
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    WalletTransaction(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        userId = c.getString(c.getColumnIndexOrThrow("user_id")),
                        reference = c.getString(c.getColumnIndexOrThrow("reference")),
                        type = runCatching { TransactionType.valueOf(c.getString(c.getColumnIndexOrThrow("type"))) }
                            .getOrDefault(TransactionType.VTU_DATA),
                        serviceName = c.getString(c.getColumnIndexOrThrow("service_name")),
                        description = c.getString(c.getColumnIndexOrThrow("description")),
                        amount = c.getDouble(c.getColumnIndexOrThrow("amount")),
                        fee = c.getDouble(c.getColumnIndexOrThrow("fee")),
                        balanceBefore = c.getDouble(c.getColumnIndexOrThrow("balance_before")),
                        balanceAfter = c.getDouble(c.getColumnIndexOrThrow("balance_after")),
                        status = runCatching { TransactionStatus.valueOf(c.getString(c.getColumnIndexOrThrow("status"))) }
                            .getOrDefault(TransactionStatus.SUCCESS),
                        recipientDetails = c.getString(c.getColumnIndexOrThrow("recipient_details")),
                        tokenOrPin = c.getString(c.getColumnIndexOrThrow("token_or_pin")),
                        portal = c.getString(c.getColumnIndexOrThrow("portal")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return list
    }

    fun insertVerification(v: VerificationRecord) {
        val resolvedPhoto = if (v.photoBase64.isNotBlank()) {
            v.photoBase64
        } else {
            readableDatabase.rawQuery(
                "SELECT photo_base64 FROM verifications WHERE id = ? LIMIT 1",
                arrayOf(v.id)
            ).use { c ->
                if (c.moveToFirst()) c.getString(0).orEmpty() else ""
            }
        }
        val cv = ContentValues().apply {
            put("id", v.id)
            put("user_id", v.userId)
            put("service_type", v.serviceType.name)
            put("service_title", v.serviceTitle)
            put("reference", v.reference)
            put("tracking_id", v.trackingId)
            put("verified_id", v.verifiedId)
            put("masked_id", v.maskedId)
            put("full_name", v.fullName)
            put("gender", v.gender)
            put("date_of_birth", v.dateOfBirth)
            put("phone_number", v.phoneNumber)
            put("state_of_origin", v.stateOfOrigin)
            put("lga", v.lga)
            put("address", v.address)
            put("slip_format", v.slipFormat)
            put("fee", v.fee)
            put("status", v.status)
            put("provider_name", v.providerName)
            put("created_at", v.createdAt)
            put("photo_base64", resolvedPhoto)
            put("surname", v.surname)
            put("first_name", v.firstName)
            put("middle_name", v.middleName)
            put("marital_status", v.maritalStatus)
            put("enrolment_institution", v.enrolmentInstitution)
            put("enrolment_branch", v.enrolmentBranch)
            put("origin_state", v.originState)
            put("origin_lga", v.originLga)
            put("residence_state", v.residenceState)
            put("residence_lga", v.residenceLga)
        }
        writableDatabase.insertWithOnConflict("verifications", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getVerificationsForUser(userId: String): List<VerificationRecord> {
        val list = mutableListOf<VerificationRecord>()
        readableDatabase.rawQuery(
            "SELECT * FROM verifications WHERE user_id = ? ORDER BY created_at DESC",
            arrayOf(userId)
        ).use { c ->
            while (c.moveToNext()) {
                val photoIdx = c.getColumnIndex("photo_base64")
                val surnameIdx = c.getColumnIndex("surname")
                val firstNameIdx = c.getColumnIndex("first_name")
                val middleNameIdx = c.getColumnIndex("middle_name")
                val maritalIdx = c.getColumnIndex("marital_status")
                val instIdx = c.getColumnIndex("enrolment_institution")
                val branchIdx = c.getColumnIndex("enrolment_branch")
                val originStateIdx = c.getColumnIndex("origin_state")
                val originLgaIdx = c.getColumnIndex("origin_lga")
                val resStateIdx = c.getColumnIndex("residence_state")
                val resLgaIdx = c.getColumnIndex("residence_lga")
                list.add(
                    VerificationRecord(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        userId = c.getString(c.getColumnIndexOrThrow("user_id")),
                        serviceType = runCatching { VerificationType.valueOf(c.getString(c.getColumnIndexOrThrow("service_type"))) }
                            .getOrDefault(VerificationType.NIN),
                        serviceTitle = c.getString(c.getColumnIndexOrThrow("service_title")),
                        reference = c.getString(c.getColumnIndexOrThrow("reference")),
                        trackingId = c.getString(c.getColumnIndexOrThrow("tracking_id")),
                        verifiedId = c.getString(c.getColumnIndexOrThrow("verified_id")),
                        maskedId = c.getString(c.getColumnIndexOrThrow("masked_id")),
                        fullName = c.getString(c.getColumnIndexOrThrow("full_name")),
                        gender = c.getString(c.getColumnIndexOrThrow("gender")),
                        dateOfBirth = c.getString(c.getColumnIndexOrThrow("date_of_birth")),
                        phoneNumber = c.getString(c.getColumnIndexOrThrow("phone_number")),
                        stateOfOrigin = c.getString(c.getColumnIndexOrThrow("state_of_origin")),
                        lga = c.getString(c.getColumnIndexOrThrow("lga")),
                        address = c.getString(c.getColumnIndexOrThrow("address")),
                        slipFormat = c.getString(c.getColumnIndexOrThrow("slip_format")),
                        fee = c.getDouble(c.getColumnIndexOrThrow("fee")),
                        status = c.getString(c.getColumnIndexOrThrow("status")),
                        providerName = c.getString(c.getColumnIndexOrThrow("provider_name")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")),
                        photoBase64 = if (photoIdx >= 0) c.getString(photoIdx).orEmpty() else "",
                        surname = if (surnameIdx >= 0) c.getString(surnameIdx).orEmpty() else "",
                        firstName = if (firstNameIdx >= 0) c.getString(firstNameIdx).orEmpty() else "",
                        middleName = if (middleNameIdx >= 0) c.getString(middleNameIdx).orEmpty() else "",
                        maritalStatus = if (maritalIdx >= 0) c.getString(maritalIdx).orEmpty() else "",
                        enrolmentInstitution = if (instIdx >= 0) c.getString(instIdx).orEmpty() else "",
                        enrolmentBranch = if (branchIdx >= 0) c.getString(branchIdx).orEmpty() else "",
                        originState = if (originStateIdx >= 0) c.getString(originStateIdx).orEmpty() else "",
                        originLga = if (originLgaIdx >= 0) c.getString(originLgaIdx).orEmpty() else "",
                        residenceState = if (resStateIdx >= 0) c.getString(resStateIdx).orEmpty() else "",
                        residenceLga = if (resLgaIdx >= 0) c.getString(resLgaIdx).orEmpty() else ""
                    )
                )
            }
        }
        return list
    }

    fun insertCacApplication(app: CacFilingApplication) {
        val cv = ContentValues().apply {
            put("id", app.id)
            put("user_id", app.userId)
            put("service_id", app.serviceId)
            put("service_name", app.serviceName)
            put("proposed_name_1", app.proposedName1)
            put("proposed_name_2", app.proposedName2)
            put("nature_of_business", app.natureOfBusiness)
            put("applicant_name", app.applicantName)
            put("applicant_phone", app.applicantPhone)
            put("fee", app.fee)
            put("status", app.status)
            put("comments", app.comments)
            put("created_at", app.createdAt)
        }
        writableDatabase.insertWithOnConflict("cac_applications", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getCacApplicationsForUser(userId: String, includeAll: Boolean): List<CacFilingApplication> {
        val list = mutableListOf<CacFilingApplication>()
        val sql = if (includeAll) {
            "SELECT * FROM cac_applications ORDER BY created_at DESC"
        } else {
            "SELECT * FROM cac_applications WHERE user_id = ? ORDER BY created_at DESC"
        }
        val args = if (includeAll) null else arrayOf(userId)
        readableDatabase.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                list.add(
                    CacFilingApplication(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        userId = c.getString(c.getColumnIndexOrThrow("user_id")),
                        serviceId = c.getString(c.getColumnIndexOrThrow("service_id")),
                        serviceName = c.getString(c.getColumnIndexOrThrow("service_name")),
                        proposedName1 = c.getString(c.getColumnIndexOrThrow("proposed_name_1")),
                        proposedName2 = c.getString(c.getColumnIndexOrThrow("proposed_name_2")),
                        natureOfBusiness = c.getString(c.getColumnIndexOrThrow("nature_of_business")),
                        applicantName = c.getString(c.getColumnIndexOrThrow("applicant_name")),
                        applicantPhone = c.getString(c.getColumnIndexOrThrow("applicant_phone")),
                        fee = c.getDouble(c.getColumnIndexOrThrow("fee")),
                        status = c.getString(c.getColumnIndexOrThrow("status")),
                        comments = c.getString(c.getColumnIndexOrThrow("comments")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return list
    }

    fun updateCacStatus(id: String, status: String, comments: String) {
        val cv = ContentValues().apply {
            put("status", status)
            put("comments", comments)
        }
        writableDatabase.update("cac_applications", cv, "id = ?", arrayOf(id))
    }

    private fun cursorToUser(c: android.database.Cursor): UserProfile {
        return UserProfile(
            uid = c.getString(c.getColumnIndexOrThrow("uid")),
            email = c.getString(c.getColumnIndexOrThrow("email")),
            fullName = c.getString(c.getColumnIndexOrThrow("full_name")),
            phoneNumber = c.getString(c.getColumnIndexOrThrow("phone_number")),
            role = runCatching { UserRole.valueOf(c.getString(c.getColumnIndexOrThrow("role"))) }
                .getOrDefault(UserRole.CUSTOMER),
            walletBalance = c.getDouble(c.getColumnIndexOrThrow("wallet_balance")),
            referralCode = c.getString(c.getColumnIndexOrThrow("referral_code")),
            hasTransactionPin = c.getInt(c.getColumnIndexOrThrow("has_transaction_pin")) == 1,
            pinRequiredForTransactions = c.getInt(c.getColumnIndexOrThrow("pin_required")) == 1,
            transactionPin = c.getString(c.getColumnIndexOrThrow("transaction_pin")),
            status = c.getString(c.getColumnIndexOrThrow("status")),
            createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"))
        )
    }
}
