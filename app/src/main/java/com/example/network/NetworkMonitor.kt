package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.concurrent.Volatile

enum class NetworkBannerStatus {
    HIDDEN,
    OFFLINE,
    BACK_ONLINE,
    POOR
}

data class NetworkStatusUiState(
    val bannerStatus: NetworkBannerStatus = NetworkBannerStatus.HIDDEN
)

interface NetworkTrafficListener {
    fun onTrafficObserved(
        durationMs: Long,
        isTimeout: Boolean,
        isConnectivityFailure: Boolean,
        excludeLatencyCheck: Boolean
    )
}

/**
 * Lightweight bridge allowing OkHttp requests in NetworkModule to feed real-world
 * latency and connectivity failures into [NetworkMonitor] without circular dependencies.
 */
object NetworkQualityTracker {
    @Volatile
    private var listener: NetworkTrafficListener? = null

    fun attach(listener: NetworkTrafficListener?) {
        this.listener = listener
    }

    fun report(
        durationMs: Long,
        isTimeout: Boolean = false,
        isConnectivityFailure: Boolean = false,
        excludeLatencyCheck: Boolean = false
    ) {
        listener?.onTrafficObserved(
            durationMs = durationMs,
            isTimeout = isTimeout,
            isConnectivityFailure = isConnectivityFailure,
            excludeLatencyCheck = excludeLatencyCheck
        )
    }
}

class NetworkMonitor(
    context: Context,
    private val onConnectionRestored: (() -> Unit)? = null
) : NetworkTrafficListener {

    private enum class RawCondition {
        OFFLINE,
        POOR,
        NORMAL
    }

    private enum class ProbeOutcome {
        NORMAL,
        SLOW,
        TIMEOUT,
        UNREACHABLE
    }

    private data class SystemSnapshot(
        val hasInternetNetwork: Boolean,
        val isValidated: Boolean,
        val systemSaysPoor: Boolean
    )

    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val evaluationMutex = Mutex()

    private val probeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .writeTimeout(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    private val _uiState = MutableStateFlow(NetworkStatusUiState())
    val uiState: StateFlow<NetworkStatusUiState> = _uiState.asStateFlow()

    @Volatile
    private var isInForeground = true

    @Volatile
    private var wasOffline = false

    @Volatile
    private var lastLatencyWasSlow = false

    @Volatile
    private var consecutiveUnreachableCount = 0

    @Volatile
    private var backOnlineHoldUntilMs = 0L

    private var backOnlineDismissJob: Job? = null
    private var monitorLoopJob: Job? = null
    private var callbackRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            lastLatencyWasSlow = false
            consecutiveUnreachableCount = 0
            triggerEvaluation(forceProbe = true)
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val snapshot = inspectCapabilities(networkCapabilities)
            if (!snapshot.hasInternetNetwork) {
                scope.launch {
                    evaluationMutex.withLock {
                        applyCondition(RawCondition.OFFLINE)
                    }
                }
            } else {
                triggerEvaluation(forceProbe = !snapshot.isValidated || snapshot.systemSaysPoor || wasOffline)
            }
        }

        override fun onLost(network: Network) {
            val snapshot = readCurrentSystemSnapshot()
            if (!snapshot.hasInternetNetwork) {
                scope.launch {
                    evaluationMutex.withLock {
                        applyCondition(RawCondition.OFFLINE)
                    }
                }
            } else {
                triggerEvaluation(forceProbe = true)
            }
        }

        override fun onUnavailable() {
            scope.launch {
                evaluationMutex.withLock {
                    applyCondition(RawCondition.OFFLINE)
                }
            }
        }
    }

    init {
        NetworkQualityTracker.attach(this)
        registerCallbacks()

        // Synchronous initial state so offline startup renders immediately without delay
        val initialSnapshot = readCurrentSystemSnapshot()
        if (!initialSnapshot.hasInternetNetwork) {
            wasOffline = true
            _uiState.value = NetworkStatusUiState(NetworkBannerStatus.OFFLINE)
        } else if (initialSnapshot.systemSaysPoor) {
            _uiState.value = NetworkStatusUiState(NetworkBannerStatus.POOR)
        }

        triggerEvaluation(forceProbe = true)
        startMonitorLoop()
    }

    private fun registerCallbacks() {
        val cm = connectivityManager ?: return
        if (callbackRegistered) return
        try {
            cm.registerDefaultNetworkCallback(networkCallback)
            callbackRegistered = true
        } catch (_: Exception) {
            callbackRegistered = false
        }
    }

    fun setForeground(inForeground: Boolean) {
        isInForeground = inForeground
        if (inForeground) {
            triggerEvaluation(forceProbe = true)
        }
    }

    fun recheckNow() {
        lastLatencyWasSlow = false
        triggerEvaluation(forceProbe = true)
    }

    override fun onTrafficObserved(
        durationMs: Long,
        isTimeout: Boolean,
        isConnectivityFailure: Boolean,
        excludeLatencyCheck: Boolean
    ) {
        if (isConnectivityFailure) {
            val snapshot = readCurrentSystemSnapshot()
            if (!snapshot.hasInternetNetwork) {
                scope.launch {
                    evaluationMutex.withLock {
                        applyCondition(RawCondition.OFFLINE)
                    }
                }
            } else {
                triggerEvaluation(forceProbe = true)
            }
            return
        }

        if (isTimeout) {
            lastLatencyWasSlow = true
            triggerEvaluation(forceProbe = true)
            return
        }

        if (!excludeLatencyCheck) {
            if (durationMs >= API_SLOW_THRESHOLD_MS) {
                lastLatencyWasSlow = true
                triggerEvaluation(forceProbe = true)
            } else if (durationMs < PROBE_NORMAL_HYSTERESIS_MS && _uiState.value.bannerStatus == NetworkBannerStatus.POOR) {
                lastLatencyWasSlow = false
                triggerEvaluation(forceProbe = true)
            }
        }
    }

    private fun startMonitorLoop() {
        monitorLoopJob?.cancel()
        monitorLoopJob = scope.launch {
            while (isActive) {
                val interval = when (_uiState.value.bannerStatus) {
                    NetworkBannerStatus.POOR -> POOR_POLL_INTERVAL_MS
                    NetworkBannerStatus.OFFLINE -> OFFLINE_POLL_INTERVAL_MS
                    NetworkBannerStatus.BACK_ONLINE, NetworkBannerStatus.HIDDEN -> NORMAL_POLL_INTERVAL_MS
                }
                delay(interval)
                if (isInForeground) {
                    evaluateNetwork(forceProbe = true)
                }
            }
        }
    }

    private fun triggerEvaluation(forceProbe: Boolean) {
        scope.launch {
            evaluateNetwork(forceProbe = forceProbe)
        }
    }

    private suspend fun evaluateNetwork(forceProbe: Boolean) {
        evaluationMutex.withLock {
            val snapshot = readCurrentSystemSnapshot()
            if (!snapshot.hasInternetNetwork) {
                consecutiveUnreachableCount = 0
                lastLatencyWasSlow = false
                applyCondition(RawCondition.OFFLINE)
                return
            }

            if (!forceProbe) {
                val quickCondition = when {
                    snapshot.systemSaysPoor || lastLatencyWasSlow -> RawCondition.POOR
                    snapshot.isValidated -> RawCondition.NORMAL
                    else -> null
                }
                if (quickCondition != null) {
                    applyCondition(quickCondition)
                    return
                }
            }

            val probeOutcome = runReachabilityProbe()
            val postProbeSnapshot = readCurrentSystemSnapshot()
            if (!postProbeSnapshot.hasInternetNetwork) {
                consecutiveUnreachableCount = 0
                lastLatencyWasSlow = false
                applyCondition(RawCondition.OFFLINE)
                return
            }

            val resolvedCondition = when (probeOutcome) {
                ProbeOutcome.NORMAL -> {
                    consecutiveUnreachableCount = 0
                    lastLatencyWasSlow = false
                    if (postProbeSnapshot.systemSaysPoor) RawCondition.POOR else RawCondition.NORMAL
                }
                ProbeOutcome.SLOW -> {
                    consecutiveUnreachableCount = 0
                    lastLatencyWasSlow = true
                    RawCondition.POOR
                }
                ProbeOutcome.TIMEOUT -> {
                    consecutiveUnreachableCount += 1
                    if (!postProbeSnapshot.isValidated && consecutiveUnreachableCount >= 2) {
                        RawCondition.OFFLINE
                    } else {
                        lastLatencyWasSlow = true
                        RawCondition.POOR
                    }
                }
                ProbeOutcome.UNREACHABLE -> {
                    consecutiveUnreachableCount += 1
                    if (!postProbeSnapshot.isValidated || consecutiveUnreachableCount >= 2) {
                        RawCondition.OFFLINE
                    } else {
                        RawCondition.POOR
                    }
                }
            }
            applyCondition(resolvedCondition)
        }
    }

    private fun applyCondition(condition: RawCondition) {
        val now = System.currentTimeMillis()
        when (condition) {
            RawCondition.OFFLINE -> {
                backOnlineDismissJob?.cancel()
                backOnlineHoldUntilMs = 0L
                wasOffline = true
                if (_uiState.value.bannerStatus != NetworkBannerStatus.OFFLINE) {
                    _uiState.value = NetworkStatusUiState(NetworkBannerStatus.OFFLINE)
                }
            }

            RawCondition.NORMAL -> {
                if (wasOffline) {
                    wasOffline = false
                    showBackOnlineBanner(followUpPoorCheck = false)
                    onConnectionRestored?.invoke()
                } else if (_uiState.value.bannerStatus == NetworkBannerStatus.BACK_ONLINE && now < backOnlineHoldUntilMs) {
                    // Let "You are back online" finish its brief display window
                } else {
                    backOnlineDismissJob?.cancel()
                    backOnlineHoldUntilMs = 0L
                    if (_uiState.value.bannerStatus != NetworkBannerStatus.HIDDEN) {
                        _uiState.value = NetworkStatusUiState(NetworkBannerStatus.HIDDEN)
                    }
                }
            }

            RawCondition.POOR -> {
                if (wasOffline) {
                    wasOffline = false
                    showBackOnlineBanner(followUpPoorCheck = true)
                    onConnectionRestored?.invoke()
                } else if (_uiState.value.bannerStatus == NetworkBannerStatus.BACK_ONLINE && now < backOnlineHoldUntilMs) {
                    // Wait until back-online hold finishes before showing poor connection notice
                } else {
                    backOnlineDismissJob?.cancel()
                    backOnlineHoldUntilMs = 0L
                    if (_uiState.value.bannerStatus != NetworkBannerStatus.POOR) {
                        _uiState.value = NetworkStatusUiState(NetworkBannerStatus.POOR)
                    }
                }
            }
        }
    }

    private fun showBackOnlineBanner(followUpPoorCheck: Boolean) {
        backOnlineDismissJob?.cancel()
        val holdMs = if (followUpPoorCheck) BACK_ONLINE_BEFORE_POOR_MS else BACK_ONLINE_DURATION_MS
        backOnlineHoldUntilMs = System.currentTimeMillis() + holdMs
        _uiState.value = NetworkStatusUiState(NetworkBannerStatus.BACK_ONLINE)
        backOnlineDismissJob = scope.launch {
            delay(holdMs)
            evaluationMutex.withLock {
                backOnlineHoldUntilMs = 0L
                if (_uiState.value.bannerStatus == NetworkBannerStatus.BACK_ONLINE) {
                    val snapshot = readCurrentSystemSnapshot()
                    if (!snapshot.hasInternetNetwork) {
                        wasOffline = true
                        _uiState.value = NetworkStatusUiState(NetworkBannerStatus.OFFLINE)
                    } else if (snapshot.systemSaysPoor || lastLatencyWasSlow) {
                        _uiState.value = NetworkStatusUiState(NetworkBannerStatus.POOR)
                    } else {
                        _uiState.value = NetworkStatusUiState(NetworkBannerStatus.HIDDEN)
                    }
                }
            }
        }
    }

    private fun readCurrentSystemSnapshot(): SystemSnapshot {
        val cm = connectivityManager ?: return SystemSnapshot(
            hasInternetNetwork = false,
            isValidated = false,
            systemSaysPoor = false
        )
        val activeNetwork = cm.activeNetwork ?: return SystemSnapshot(
            hasInternetNetwork = false,
            isValidated = false,
            systemSaysPoor = false
        )
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return SystemSnapshot(
            hasInternetNetwork = false,
            isValidated = false,
            systemSaysPoor = false
        )
        return inspectCapabilities(capabilities)
    }

    private fun inspectCapabilities(capabilities: NetworkCapabilities): SystemSnapshot {
        val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) {
            return SystemSnapshot(hasInternetNetwork = false, isValidated = false, systemSaysPoor = false)
        }
        val isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val downKbps = capabilities.linkDownstreamBandwidthKbps
        val upKbps = capabilities.linkUpstreamBandwidthKbps

        val lowBandwidth = (downKbps in 1..LOW_DOWNSTREAM_KBPS) || (upKbps in 1..LOW_UPSTREAM_KBPS)
        val weakSignal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val signal = capabilities.signalStrength
            if (signal != Int.MIN_VALUE) {
                when {
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> signal <= WEAK_WIFI_DBM
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> signal <= WEAK_CELLULAR_DBM
                    else -> false
                }
            } else {
                false
            }
        } else {
            false
        }

        return SystemSnapshot(
            hasInternetNetwork = true,
            isValidated = isValidated,
            systemSaysPoor = lowBandwidth || weakSignal
        )
    }

    private fun runReachabilityProbe(): ProbeOutcome {
        val primary = probeUrl(CONNECTIVITY_PROBE_URL)
        if (primary == ProbeOutcome.NORMAL || primary == ProbeOutcome.SLOW) return primary

        val backendUrl = SecretsConfig.apiBaseUrl
        if (backendUrl.isNotBlank()) {
            val fallback = probeUrl(backendUrl)
            if (fallback != ProbeOutcome.UNREACHABLE) return fallback
        }
        return primary
    }

    private fun probeUrl(url: String): ProbeOutcome {
        val startNs = System.nanoTime()
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Cache-Control", "no-cache")
                .get()
                .build()
            probeClient.newCall(request).execute().use { response ->
                val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
                if (response.code in 200..499) {
                    val threshold = if (_uiState.value.bannerStatus == NetworkBannerStatus.POOR) {
                        PROBE_NORMAL_HYSTERESIS_MS
                    } else {
                        PROBE_SLOW_THRESHOLD_MS
                    }
                    if (elapsedMs >= threshold) ProbeOutcome.SLOW else ProbeOutcome.NORMAL
                } else {
                    ProbeOutcome.SLOW
                }
            }
        } catch (_: SocketTimeoutException) {
            ProbeOutcome.TIMEOUT
        } catch (_: UnknownHostException) {
            ProbeOutcome.UNREACHABLE
        } catch (_: ConnectException) {
            ProbeOutcome.UNREACHABLE
        } catch (_: NoRouteToHostException) {
            ProbeOutcome.UNREACHABLE
        } catch (_: IOException) {
            ProbeOutcome.UNREACHABLE
        }
    }

    fun close() {
        NetworkQualityTracker.attach(null)
        monitorLoopJob?.cancel()
        backOnlineDismissJob?.cancel()
        val cm = connectivityManager
        if (cm != null && callbackRegistered) {
            try {
                cm.unregisterNetworkCallback(networkCallback)
            } catch (_: Exception) {
            }
            callbackRegistered = false
        }
        scope.cancel()
    }

    companion object {
        private const val CONNECTIVITY_PROBE_URL = "https://clients3.google.com/generate_204"
        private const val PROBE_TIMEOUT_MS = 3_500L
        private const val PROBE_SLOW_THRESHOLD_MS = 1_600L
        private const val PROBE_NORMAL_HYSTERESIS_MS = 1_250L
        private const val API_SLOW_THRESHOLD_MS = 3_800L
        private const val LOW_DOWNSTREAM_KBPS = 320
        private const val LOW_UPSTREAM_KBPS = 90
        private const val WEAK_WIFI_DBM = -86
        private const val WEAK_CELLULAR_DBM = -118
        private const val POOR_POLL_INTERVAL_MS = 4_000L
        private const val OFFLINE_POLL_INTERVAL_MS = 6_000L
        private const val NORMAL_POLL_INTERVAL_MS = 15_000L
        private const val BACK_ONLINE_DURATION_MS = 3_000L
        private const val BACK_ONLINE_BEFORE_POOR_MS = 2_000L
    }
}
