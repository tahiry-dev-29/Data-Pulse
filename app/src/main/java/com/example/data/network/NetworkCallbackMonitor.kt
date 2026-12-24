package com.example.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.example.domain.model.NetworkKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveNetworkInfo(
    val kind: NetworkKind = NetworkKind.NONE,
    val ssid: String? = null,
    val networkId: String? = null,
    val isVpnActive: Boolean = false
)

/**
 * Battery-friendly connectivity observer powered by [ConnectivityManager.NetworkCallback].
 * Zero polling when offline.
 */
class NetworkCallbackMonitor(context: Context) {

    private val appContext = context.applicationContext

    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _networkState = MutableStateFlow(ActiveNetworkInfo())
    val networkState: StateFlow<ActiveNetworkInfo> = _networkState.asStateFlow()

    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshCurrentNetwork()
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            _networkState.value = mapCapabilities(network, capabilities)
        }

        override fun onLost(network: Network) {
            refreshCurrentNetwork()
        }

        override fun onUnavailable() {
            _networkState.value = ActiveNetworkInfo(NetworkKind.NONE, null, null)
        }
    }

    fun start() {
        if (registered) return
        refreshCurrentNetwork()
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(callback)
            registered = true
        }
    }

    fun stop() {
        if (!registered) return
        runCatching { connectivityManager.unregisterNetworkCallback(callback) }
        registered = false
    }

    fun refreshCurrentNetwork() {
        val active = connectivityManager.activeNetwork
        val caps = active?.let { connectivityManager.getNetworkCapabilities(it) }
        _networkState.value = if (active != null && caps != null) mapCapabilities(active, caps) else ActiveNetworkInfo()
    }

    private fun mapCapabilities(network: Network, caps: NetworkCapabilities): ActiveNetworkInfo {
        val kind = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkKind.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkKind.MOBILE
            else -> NetworkKind.NONE
        }
        val ssid = if (kind == NetworkKind.WIFI) extractSsid(caps) else null
        val networkId = if (kind != NetworkKind.NONE) network.networkHandle.toString() else null
        val isVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        return ActiveNetworkInfo(kind = kind, ssid = ssid, networkId = networkId, isVpnActive = isVpn)
    }

    @Suppress("DEPRECATION")
    private fun extractSsid(caps: NetworkCapabilities): String? {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            (caps.transportInfo as? WifiInfo)?.ssid
        } else {
            val wifiManager = appContext
                .getSystemService(Context.WIFI_SERVICE) as? WifiManager
            wifiManager?.connectionInfo?.ssid
        }
        val cleaned = raw?.trim()?.removeSurrounding("\"") ?: return null
        return if (cleaned.isEmpty() || cleaned.equals("<unknown ssid>", ignoreCase = true)) null else cleaned
    }
}
