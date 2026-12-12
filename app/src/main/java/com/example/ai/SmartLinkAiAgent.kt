package com.example.ai

import android.util.Log
import com.example.data.CatalogData
import com.example.model.CacFilingApplication
import com.example.model.ReconciliationReport
import com.example.model.UserProfile
import com.example.model.VerificationRecord
import com.example.model.VirtualAccountInfo
import com.example.model.WalletTransaction
import com.example.network.AiChatHistoryTurnDto
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

private const val TAG = "SmartLinkAiAgent"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val REMOTE_CONFIG_FETCH_TIMEOUT_MS = 2_000L
private const val REMOTE_CONFIG_KEY_FREE_MODELS = "ai_free_model_candidates"

private val FAILOVER_HTTP_STATUS_REGEX = Regex("\\b(?:404|429|503|504)\\b")
private val NON_FAILOVER_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val FAILOVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
    "unreachable",
    "unable to resolve host",
    "failed to connect",
    "connection reset",
    "network",
    "not found",
    "not supported",
    "no longer available",
    "deprecated",
    "retired",
    "does not exist",
    "unknown model",
    "invalid model",
    "model_not_found"
)

private val ACTION_TAG_REGEX = Regex("\\[ACTION:([A-Z0-9_:\\-]+)\\]")

sealed interface AiSuggestedAction {
    data class ReconcileTransfer(val reference: String = "") : AiSuggestedAction
    data object ContactAdmin : AiSuggestedAction
    data object OpenWalletFunding : AiSuggestedAction
    data class OpenBills(val category: String, val provider: String) : AiSuggestedAction
    data class OpenService(val serviceId: String, val label: String) : AiSuggestedAction
    data object OpenHistory : AiSuggestedAction
    data object OpenLegal : AiSuggestedAction
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val actions: List<AiSuggestedAction> = emptyList(),
    val reconciliationReport: ReconciliationReport? = null,
    val modelLabel: String? = null,
    val switchedFromModel: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

sealed interface AiChatUiState {
    data object Idle : AiChatUiState
    data class Loading(val modelLabel: String) : AiChatUiState
    data class Streaming(val partialText: String, val modelLabel: String) : AiChatUiState
    data class Error(val message: String) : AiChatUiState
}

private data class ModelCacheKey(
    val modelId: String,
    val thinkingLevel: ThinkingLevel?
)

data class AiStreamOutcome(
    val cleanText: String,
    val actions: List<AiSuggestedAction>,
    val modelId: String,
    val modelDisplayName: String,
    val didAutoSwitch: Boolean
)

class SmartLinkAiAgent {

    companion object {
        const val ADMIN_WHATSAPP_DISPLAY = "+234 808 549 0982"
        const val ADMIN_EMAIL = "support@smartlinkng.com.ng"
        const val MAX_INPUT_CHARS = 600
        const val GENERIC_ROUTER_LABEL = "Smart Link AI"
        private const val MAX_HISTORY_TURNS = 10

        // Built-in active free-tier fallback pool (non-billing Gemini text models only).
        // Can be overridden or extended remotely via Firebase Remote Config key `ai_free_model_candidates`
        // without releasing a new APK when Google updates or renames models.
        private val DEFAULT_FREE_MODEL_IDS = listOf(
            "gemini-4-hydrogen",
            "gemini-3.5-flash-lite"
        )

        private val BLOCKED_OR_PAID_SUBSTRINGS = listOf(
            "argon",
            "-pro",
            "image",
            "nano-banana",
            "tts",
            "3.8",
            "2.5",
            "2.0",
            "1.5",
            "gemini-pro"
        )
    }

    private val modelCache = ConcurrentHashMap<ModelCacheKey, GenerativeModel>()
    @Volatile
    private var remoteConfigDefaultsApplied = false
    @Volatile
    private var cachedModelCandidates: List<String>? = null

    private val systemInstructionText: String by lazy {
        val servicesSummary = CatalogData.smartLinkServices.joinToString("\n") { svc ->
            val priceText = svc.price?.let { Formatters.formatNaira(it) } ?: (svc.priceLabel ?: "Custom")
            "- [${svc.id}] ${svc.name} (${svc.category.label}) • $priceText • ${svc.description}"
        }
        """
        You are Smart Link AI, the official text-only assistant inside the Smart Link NG Android app (operated by Smart Link Computer Business, CAC RC 9347502).

        CORE RULES:
        1. TEXT-ONLY & NO UPLOADS: You only communicate via text. Never ask the user to upload files or photos into this chat. Never mention underlying AI model names, providers, or routing internals—always speak simply as Smart Link AI.
        2. STRICT HONESTY & SCOPE: Answer only using the verified Smart Link NG catalog, policies, and the sanitized user context provided in this prompt. Never fabricate NIN/BVN/CAC verification results, DisCo electricity tokens, WAEC/NECO/JAMB PINs, or payment confirmations.
        3. SECURITY & PRIVACY: Never ask for passwords, 4-digit Transaction PINs, or full 11-digit NIN/BVN numbers. You cannot debit the user's wallet directly—guide them to the right screen where they confirm with PIN/biometrics and NDPA 2023 owner consent.
        4. PAYMENT & TRANSFER RECONCILIATION: When a user asks about a missing bank transfer, uncredited virtual account deposit, pending bill/VTU payment, or transaction reconciliation, explain how Smart Link NG reconciles against the cloud ledger and ALWAYS append [ACTION:RECONCILE] (or [ACTION:RECONCILE:REF_HERE] if they gave a reference) so they can run live reconciliation or review the result.
        5. BEYOND KNOWLEDGE & ADMIN ESCALATION: If a question is outside Smart Link NG's verified data, requires manual dispute resolution, human intervention, account review, or the user explicitly asks to chat/contact Admin or Support, politely say an Admin can help and provide BOTH exact Admin contact details:
           - WhatsApp: $ADMIN_WHATSAPP_DISPLAY
           - Email: $ADMIN_EMAIL
           And ALWAYS append [ACTION:ADMIN] at the end of your reply.
        6. ACTION TAGS (optional, place on their own line at the end only when helpful):
           - [ACTION:RECONCILE] or [ACTION:RECONCILE:REFERENCE]
           - [ACTION:ADMIN]
           - [ACTION:FUND_WALLET]
           - [ACTION:BILLS:DATA:MTN] (or ELECTRICITY:IKEDC, CABLE_TV:DSTV, EDUCATION:WAEC)
           - [ACTION:SERVICE:id_nin_ver] (or id_bvn_ver, id_cac_verification, cac_biz_name, cac_ltd_co, ict_website)
           - [ACTION:HISTORY]
           - [ACTION:LEGAL]

        Keep replies concise, clear, warm, and mobile-friendly (under 180 words unless detailed guidance is requested).

        SMART LINK NG SERVICE CATALOG:
        $servicesSummary
        """.trimIndent()
    }

    private val sharedSystemInstruction: Content by lazy {
        content {
            text(systemInstructionText)
        }
    }

    private fun defaultThinkingLevelFor(modelId: String): ThinkingLevel? {
        val normalized = modelId.lowercase()
        return when {
            "flash-lite" in normalized -> ThinkingLevel.MINIMAL
            "hydrogen" in normalized || "flash" in normalized -> ThinkingLevel.LOW
            else -> ThinkingLevel.LOW
        }
    }

    private fun isAllowedFreeModelId(modelId: String): Boolean {
        val clean = modelId.trim().lowercase()
        if (clean.isBlank() || !clean.startsWith("gemini-")) return false
        return BLOCKED_OR_PAID_SUBSTRINGS.none { blocked -> blocked in clean }
    }

    private fun parseCandidateList(raw: String): List<String> {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return emptyList()
        val parsed = if (trimmed.startsWith("[")) {
            runCatching {
                val arr = JSONArray(trimmed)
                (0 until arr.length()).mapNotNull { idx ->
                    arr.optString(idx).trim().takeIf { it.isNotBlank() }
                }
            }.getOrDefault(emptyList())
        } else {
            trimmed.split(',', '\n', ';')
                .map { it.trim() }
                .filter { it.isNotBlank() }
        }
        return parsed.filter(::isAllowedFreeModelId)
    }

    private suspend fun resolveFreeModelCandidates(): List<String> {
        cachedModelCandidates?.let { return it }

        val remoteIds = runCatching {
            val rc = Firebase.remoteConfig
            if (!remoteConfigDefaultsApplied) {
                rc.setConfigSettingsAsync(
                    remoteConfigSettings {
                        minimumFetchIntervalInSeconds = 3600L
                    }
                )
                rc.setDefaultsAsync(
                    mapOf(
                        REMOTE_CONFIG_KEY_FREE_MODELS to DEFAULT_FREE_MODEL_IDS.joinToString(",")
                    )
                )
                remoteConfigDefaultsApplied = true
            }
            withTimeoutOrNull(REMOTE_CONFIG_FETCH_TIMEOUT_MS) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    rc.fetchAndActivate().addOnCompleteListener { task ->
                        if (cont.isActive) {
                            cont.resume(task.isSuccessful)
                        }
                    }
                }
            }
            parseCandidateList(rc.getString(REMOTE_CONFIG_KEY_FREE_MODELS))
        }.getOrDefault(emptyList())

        return (remoteIds + DEFAULT_FREE_MODEL_IDS)
            .distinct()
            .also { cachedModelCandidates = it }
    }

    private fun getOrCreateModel(modelId: String, thinkingLevel: ThinkingLevel?): GenerativeModel {
        val key = ModelCacheKey(modelId = modelId, thinkingLevel = thinkingLevel)
        return modelCache.getOrPut(key) {
            Firebase.ai.generativeModel(
                modelName = modelId,
                systemInstruction = sharedSystemInstruction,
                generationConfig = generationConfig {
                    maxOutputTokens = 2048
                    if (thinkingLevel != null) {
                        thinkingConfig = thinkingConfig {
                            this.thinkingLevel = thinkingLevel
                        }
                    }
                }
            )
        }
    }

    private fun isThinkingConfigUnsupportedError(e: Exception): Boolean {
        val msg = e.message.orEmpty().lowercase()
        return ("400" in msg || "invalid" in msg || "unsupported" in msg) &&
            ("thinking" in msg || "thinkinglevel" in msg || "thinking_level" in msg)
    }

    private fun shouldFailoverToNextModel(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException || e is IOException) {
            return true
        }
        val message = e.message.orEmpty().lowercase()
        if ("app check" in message || NON_FAILOVER_HTTP_STATUS_REGEX.containsMatchIn(message)) {
            return false
        }
        if (e is ServerException) {
            return FAILOVER_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                FAILOVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return FAILOVER_HTTP_STATUS_REGEX.containsMatchIn(message) ||
            FAILOVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }

    fun sanitizeUserInput(raw: String): String {
        return raw.trim()
            .take(MAX_INPUT_CHARS)
            // Mask accidental 11-digit NIN/BVN numbers not starting with 0 (preserve Nigerian 080/090/070/081 phone numbers)
            .replace(Regex("\\b[1-9]\\d{10}\\b"), "[REDACTED_11_DIGIT_ID]")
            .replace(Regex("(?i)(pin\\s*(is|:|=)?\\s*)\\d{4}\\b"), "$1****")
    }

    fun buildSanitizedContext(
        user: UserProfile,
        virtualAccount: VirtualAccountInfo,
        transactions: List<WalletTransaction>,
        verifications: List<VerificationRecord>,
        filings: List<CacFilingApplication>,
        lastReconciliation: ReconciliationReport?
    ): String {
        val firstName = user.fullName.trim().split(Regex("\\s+")).firstOrNull().orEmpty().ifBlank { "User" }
        val recentTx = transactions.take(8).joinToString("\n") { tx ->
            "- ${tx.reference} | ${tx.serviceName} | ${Formatters.formatNaira(tx.amount)} | ${tx.status.name} | ${Formatters.formatDateTime(tx.createdAt)}"
        }.ifBlank { "- None in the last 24 hours." }

        val recentVer = verifications.take(5).joinToString("\n") { v ->
            "- ${v.serviceTitle} | ${v.maskedId} | ${v.status} | ${v.reference}"
        }.ifBlank { "- None in the last 24 hours." }

        val recentFilings = filings.take(5).joinToString("\n") { f ->
            "- ${f.serviceName} (${f.proposedName1}) | ${f.status} | ${Formatters.formatNaira(f.fee)}"
        }.ifBlank { "- None." }

        val reconSummary = lastReconciliation?.let { r ->
            "Outcome=${r.outcome.name}, SyncedBalance=${Formatters.formatNaira(r.syncedBalance)}, Delta=${Formatters.formatNaira(r.balanceDelta)}, Summary=${r.summary}"
        } ?: "No reconciliation run yet in this session."

        return """
            [VERIFIED_USER_CONTEXT]
            First Name: $firstName
            Wallet Balance: ${Formatters.formatNaira(user.walletBalance, true)}
            Dedicated Virtual Account: ${virtualAccount.bankName} • ${virtualAccount.accountNumber}
            Recent Transactions (max 8):
            $recentTx
            Recent Verifications (masked IDs, max 5):
            $recentVer
            Recent CAC Filings (max 5):
            $recentFilings
            Latest Reconciliation Check: $reconSummary
            [/VERIFIED_USER_CONTEXT]
        """.trimIndent()
    }

    private suspend fun executeModelAttempt(
        modelId: String,
        thinkingLevel: ThinkingLevel?,
        timeoutMs: Long,
        recentHistory: List<Content>,
        promptWithContext: String,
        onPartialText: (cleanPartial: String, routerLabel: String) -> Unit
    ): String {
        val model = getOrCreateModel(modelId = modelId, thinkingLevel = thinkingLevel)
        return withTimeout(timeoutMs) {
            val chat = model.startChat(history = recentHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(promptWithContext).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    val preview = stripActionTagsForStreaming(buffer.toString())
                    if (preview.isNotBlank()) {
                        onPartialText(preview, GENERIC_ROUTER_LABEL)
                    }
                }
            }
            buffer.toString()
        }
    }

    suspend fun streamReply(
        historyMessages: List<AiChatMessage>,
        sanitizedUserPrompt: String,
        sanitizedContext: String,
        backendChatCaller: (suspend (userMessage: String, systemInstruction: String, context: String, history: List<AiChatHistoryTurnDto>) -> Result<String>)? = null,
        onRouterState: (routerLabel: String, didAutoSwitch: Boolean) -> Unit,
        onPartialText: (cleanPartial: String, routerLabel: String) -> Unit
    ): AiStreamOutcome {
        val recentTurns = historyMessages
            .filter { it.text.isNotBlank() }
            .takeLast(MAX_HISTORY_TURNS)

        val isClientAiConfigured = runCatching { FirebaseApp.getInstance() }.isSuccess
        if (!isClientAiConfigured) {
            if (backendChatCaller != null) {
                onRouterState(GENERIC_ROUTER_LABEL, false)
                val backendHistory = recentTurns.map { msg ->
                    AiChatHistoryTurnDto(
                        role = if (msg.isUser) "user" else "model",
                        text = msg.text
                    )
                }
                val serverResult = backendChatCaller(
                    sanitizedUserPrompt,
                    systemInstructionText,
                    sanitizedContext,
                    backendHistory
                )
                val serverReply = serverResult.getOrNull()?.trim().orEmpty()
                if (serverReply.isNotBlank()) {
                    val (cleanText, actions) = parseResponseAndActions(serverReply)
                    return AiStreamOutcome(
                        cleanText = cleanText,
                        actions = actions,
                        modelId = "backend-router",
                        modelDisplayName = GENERIC_ROUTER_LABEL,
                        didAutoSwitch = false
                    )
                }
            }
            throw IOException(
                "Smart Link AI server could not be reached right now. Please check your connection or contact Admin via WhatsApp ($ADMIN_WHATSAPP_DISPLAY) or Email ($ADMIN_EMAIL)."
            )
        }

        val recentHistory = recentTurns.map { msg ->
            content(if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }

        val promptWithContext = "$sanitizedContext\n\nUser message: $sanitizedUserPrompt"
        val candidates = resolveFreeModelCandidates()

        var lastError: Exception? = null
        var didAutoSwitch = false

        for ((index, modelId) in candidates.withIndex()) {
            currentCoroutineContext().ensureActive()
            onRouterState(GENERIC_ROUTER_LABEL, didAutoSwitch)
            val initialLevel = defaultThinkingLevelFor(modelId)
            val attemptTimeoutMs = if (index == 0) PRIMARY_TIMEOUT_MS else FALLBACK_TIMEOUT_MS

            try {
                val rawResponse = try {
                    executeModelAttempt(
                        modelId = modelId,
                        thinkingLevel = initialLevel,
                        timeoutMs = attemptTimeoutMs,
                        recentHistory = recentHistory,
                        promptWithContext = promptWithContext,
                        onPartialText = onPartialText
                    )
                } catch (e: Exception) {
                    if (initialLevel != null && isThinkingConfigUnsupportedError(e)) {
                        Log.w(TAG, "Model $modelId rejected thinkingLevel=$initialLevel; retrying with SDK default.", e)
                        executeModelAttempt(
                            modelId = modelId,
                            thinkingLevel = null,
                            timeoutMs = attemptTimeoutMs,
                            recentHistory = recentHistory,
                            promptWithContext = promptWithContext,
                            onPartialText = onPartialText
                        )
                    } else {
                        throw e
                    }
                }

                if (rawResponse.isBlank()) {
                    throw IOException("Empty response received.")
                }

                val (cleanText, actions) = parseResponseAndActions(rawResponse)
                return AiStreamOutcome(
                    cleanText = cleanText,
                    actions = actions,
                    modelId = modelId,
                    modelDisplayName = GENERIC_ROUTER_LABEL,
                    didAutoSwitch = didAutoSwitch
                )
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Free model candidate #$index timed out; switching if another free model is available.", e)
                lastError = e
                didAutoSwitch = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!shouldFailoverToNextModel(e) || index == candidates.lastIndex) {
                    throw e
                }
                Log.w(TAG, "Free model candidate #$index hit limit/unavailable error; auto-switching to next available free model.", e)
                lastError = e
                didAutoSwitch = true
            }
        }

        throw lastError ?: IllegalStateException("Smart Link AI could not be reached right now.")
    }

    private fun stripActionTagsForStreaming(raw: String): String {
        return raw.replace(ACTION_TAG_REGEX, "")
            .replace(Regex("\\[ACTION:[^\\]]*$"), "")
            .trim()
    }

    private fun parseResponseAndActions(raw: String): Pair<String, List<AiSuggestedAction>> {
        val actions = mutableListOf<AiSuggestedAction>()
        ACTION_TAG_REGEX.findAll(raw).forEach { match ->
            val token = match.groupValues[1]
            val parts = token.split(":")
            when (parts.firstOrNull()) {
                "RECONCILE" -> {
                    val ref = parts.getOrNull(1).orEmpty()
                    if (actions.none { it is AiSuggestedAction.ReconcileTransfer }) {
                        actions.add(AiSuggestedAction.ReconcileTransfer(ref))
                    }
                }
                "ADMIN" -> {
                    if (actions.none { it is AiSuggestedAction.ContactAdmin }) {
                        actions.add(AiSuggestedAction.ContactAdmin)
                    }
                }
                "FUND_WALLET" -> {
                    if (actions.none { it is AiSuggestedAction.OpenWalletFunding }) {
                        actions.add(AiSuggestedAction.OpenWalletFunding)
                    }
                }
                "BILLS" -> {
                    val cat = parts.getOrNull(1) ?: "DATA"
                    val prov = parts.getOrNull(2) ?: "MTN"
                    actions.add(AiSuggestedAction.OpenBills(cat, prov))
                }
                "SERVICE" -> {
                    val serviceId = parts.getOrNull(1) ?: "id_nin_ver"
                    val svc = CatalogData.smartLinkServices.firstOrNull { it.id == serviceId }
                    if (svc != null) {
                        actions.add(AiSuggestedAction.OpenService(svc.id, svc.actionLabel))
                    }
                }
                "HISTORY" -> {
                    if (actions.none { it is AiSuggestedAction.OpenHistory }) {
                        actions.add(AiSuggestedAction.OpenHistory)
                    }
                }
                "LEGAL" -> {
                    if (actions.none { it is AiSuggestedAction.OpenLegal }) {
                        actions.add(AiSuggestedAction.OpenLegal)
                    }
                }
            }
        }

        val cleanText = raw.replace(ACTION_TAG_REGEX, "").trim()
        // Safety fallback: if text mentions admin contact details but omitted tag, surface Admin contact card anyway
        if ((cleanText.contains(ADMIN_WHATSAPP_DISPLAY) || cleanText.contains(ADMIN_EMAIL, ignoreCase = true)) &&
            actions.none { it is AiSuggestedAction.ContactAdmin }
        ) {
            actions.add(AiSuggestedAction.ContactAdmin)
        }
        return cleanText to actions
    }
}
