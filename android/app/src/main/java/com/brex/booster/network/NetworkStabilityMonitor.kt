package com.brex.booster.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Event-driven network path monitor. It does not send pings or change routing. */
data class NetworkSnapshot(
    val enabled: Boolean = false,
    val connected: Boolean = false,
    val validated: Boolean = false,
    val transport: String = "Unavailable",
    val metered: Boolean = false,
    val changeCount: Int = 0,
    val description: String = "Network monitoring is disabled."
)

class NetworkStabilityMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val mutableState = MutableStateFlow(NetworkSnapshot())
    val state: StateFlow<NetworkSnapshot> = mutableState.asStateFlow()

    @Volatile
    private var enabled = false
    @Volatile
    private var callbackRegistered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = update(network)

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            publish(networkCapabilities)
        }

        override fun onLost(network: Network) {
            val active = runCatching { manager?.activeNetwork }.getOrNull()
            if (active == null) {
                publishOffline()
            } else {
                update(active)
            }
        }

        override fun onUnavailable() = publishOffline()
    }

    @Synchronized
    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        if (value) start() else stop()
    }

    @Synchronized
    fun start() {
        if (!enabled || callbackRegistered) return
        val connectivityManager = manager
        if (connectivityManager == null) {
            mutableState.value = NetworkSnapshot(enabled = true, description = "Connectivity information is unavailable.")
            return
        }
        try {
            connectivityManager.registerDefaultNetworkCallback(callback)
            callbackRegistered = true
            update(connectivityManager.activeNetwork)
        } catch (error: Exception) {
            mutableState.value = NetworkSnapshot(
                enabled = true,
                description = "Could not monitor network changes: ${error.message ?: error.javaClass.simpleName}"
            )
        }
    }

    @Synchronized
    fun stop() {
        if (callbackRegistered) {
            runCatching { manager?.unregisterNetworkCallback(callback) }
            callbackRegistered = false
        }
        mutableState.value = NetworkSnapshot(
            enabled = false,
            description = "Network monitoring is disabled."
        )
    }

    fun close() = stop()

    private fun update(network: Network?) {
        if (!enabled) return
        val capabilities = network?.let { candidate ->
            runCatching { manager?.getNetworkCapabilities(candidate) }.getOrNull()
        }
        if (capabilities == null) publishOffline() else publish(capabilities)
    }

    private fun publish(capabilities: NetworkCapabilities) {
        if (!enabled) return
        val connected = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val transport = when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Other network"
        }
        val description = when {
            !connected -> "Network is connected, but Android reports no internet capability."
            validated -> "$transport · Internet validated by Android."
            else -> "$transport · Waiting for Android to validate internet access."
        }
        updateState(
            connected = connected,
            validated = validated,
            transport = transport,
            metered = runCatching { manager?.isActiveNetworkMetered == true }.getOrDefault(false),
            description = description
        )
    }

    private fun publishOffline() {
        if (!enabled) return
        updateState(
            connected = false,
            validated = false,
            transport = "Offline",
            metered = false,
            description = "No active default network is available."
        )
    }

    private fun updateState(
        connected: Boolean,
        validated: Boolean,
        transport: String,
        metered: Boolean,
        description: String
    ) {
        val previous = mutableState.value
        val changed = previous.connected != connected || previous.validated != validated || previous.transport != transport
        mutableState.value = NetworkSnapshot(
            enabled = enabled,
            connected = connected,
            validated = validated,
            transport = transport,
            metered = metered,
            changeCount = previous.changeCount + if (changed && previous.description != "Network monitoring is disabled.") 1 else 0,
            description = description
        )
    }
}
