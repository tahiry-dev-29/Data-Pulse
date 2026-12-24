package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import com.example.data.network.HotspotMonitor

/**
 * Listens to screen, Wi-Fi state, and Hotspot/tethering system broadcasts for instant updates.
 */
class SystemEventsReceiver(
    private val context: Context,
    private val onScreenChanged: (screenOn: Boolean) -> Unit,
    private val onWifiDisabledOrDisabling: (isDisabled: Boolean) -> Unit,
    private val onHotspotStateChanged: (explicitActive: Boolean?) -> Unit
) {
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> onScreenChanged(false)
                Intent.ACTION_SCREEN_ON -> onScreenChanged(true)
                WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                    val state = intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_UNKNOWN)
                    if (state == WifiManager.WIFI_STATE_DISABLING || state == WifiManager.WIFI_STATE_DISABLED) {
                        onWifiDisabledOrDisabling(state == WifiManager.WIFI_STATE_DISABLED)
                    }
                }
                HotspotMonitor.ACTION_WIFI_AP_STATE_CHANGED -> {
                    val apState = intent.getIntExtra(HotspotMonitor.EXTRA_WIFI_AP_STATE, -1)
                    val explicitActive = when (apState) {
                        HotspotMonitor.WIFI_AP_STATE_ENABLED -> true
                        HotspotMonitor.WIFI_AP_STATE_DISABLED,
                        HotspotMonitor.WIFI_AP_STATE_DISABLING -> false
                        else -> null
                    }
                    onHotspotStateChanged(explicitActive)
                }
                HotspotMonitor.ACTION_TETHER_STATE_CHANGED -> {
                    val hasTetherArrays = intent.hasExtra(HotspotMonitor.EXTRA_TETHER_ARRAY) ||
                        intent.hasExtra(HotspotMonitor.EXTRA_ACTIVE_ARRAY)
                    val active = (
                        intent.getStringArrayListExtra(HotspotMonitor.EXTRA_TETHER_ARRAY).orEmpty() +
                            intent.getStringArrayListExtra(HotspotMonitor.EXTRA_ACTIVE_ARRAY).orEmpty()
                        )
                    val hasSoftAp = active.any { HotspotMonitor.isSoftApInterfaceName(it) }
                    val explicitActive = when {
                        hasSoftAp -> true
                        hasTetherArrays -> false
                        else -> null
                    }
                    onHotspotStateChanged(explicitActive)
                }
            }
        }
    }

    fun register() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(HotspotMonitor.ACTION_WIFI_AP_STATE_CHANGED)
            addAction(HotspotMonitor.ACTION_TETHER_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        registered = true
    }

    fun unregister() {
        if (!registered) return
        runCatching { context.unregisterReceiver(receiver) }
        registered = false
    }
}
