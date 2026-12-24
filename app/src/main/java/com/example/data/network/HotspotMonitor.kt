package com.example.data.network

import android.app.AppOpsManager
import android.content.Context
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Process
import com.example.domain.repository.HotspotInspectionSnapshot
import com.example.domain.repository.HotspotInspector

/**
 * Non-root hotspot state and Usage Access permission inspector.
 */
class HotspotMonitor(context: Context) : HotspotInspector {

    private val appContext = context.applicationContext

    @Suppress("DEPRECATION")
    override fun hasUsageAccessPermission(): Boolean {
        val appOps = appContext.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                appContext.packageName
            )
        } else {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                appContext.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    override fun isHotspotEnabled(): Boolean {
        if (checkWifiApEnabledViaWifiManager()) return true
        return checkStickyHotspotIntents()
    }

    override fun inspect(activeTrafficDetected: Boolean): HotspotInspectionSnapshot {
        val hasUsageAccess = hasUsageAccessPermission()
        val hotspotActive = activeTrafficDetected || isHotspotEnabled()
        return HotspotInspectionSnapshot(
            isHotspotActive = hotspotActive,
            hasUsageAccessPermission = hasUsageAccess
        )
    }

    private fun checkWifiApEnabledViaWifiManager(): Boolean {
        val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return false
        val enabledByBoolean = runCatching {
            val method = wifiManager.javaClass.getDeclaredMethod("isWifiApEnabled")
            method.isAccessible = true
            (method.invoke(wifiManager) as? Boolean) == true
        }.getOrDefault(false)
        if (enabledByBoolean) return true

        return runCatching {
            val stateMethod = wifiManager.javaClass.getDeclaredMethod("getWifiApState")
            stateMethod.isAccessible = true
            (stateMethod.invoke(wifiManager) as? Int) == WIFI_AP_STATE_ENABLED
        }.getOrDefault(false)
    }

    private fun checkStickyHotspotIntents(): Boolean {
        val apStateSticky = runCatching {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            val intent = appContext.registerReceiver(null, IntentFilter(ACTION_WIFI_AP_STATE_CHANGED))
            intent?.getIntExtra(EXTRA_WIFI_AP_STATE, -1) == WIFI_AP_STATE_ENABLED
        }.getOrDefault(false)
        if (apStateSticky) return true

        return runCatching {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            val intent = appContext.registerReceiver(null, IntentFilter(ACTION_TETHER_STATE_CHANGED))
            val active = (
                intent?.getStringArrayListExtra(EXTRA_TETHER_ARRAY).orEmpty() +
                    intent?.getStringArrayListExtra(EXTRA_ACTIVE_ARRAY).orEmpty()
                )
            active.any { iface ->
                val lower = iface.lowercase()
                SOFT_AP_IFACE_PREFIXES.any { lower.startsWith(it) }
            }
        }.getOrDefault(false)
    }

    companion object {
        private const val ACTION_WIFI_AP_STATE_CHANGED = "android.net.wifi.WIFI_AP_STATE_CHANGED"
        private const val EXTRA_WIFI_AP_STATE = "wifi_state"
        private const val WIFI_AP_STATE_ENABLED = 13
        private const val ACTION_TETHER_STATE_CHANGED = "android.net.conn.TETHER_STATE_CHANGED"
        private const val EXTRA_TETHER_ARRAY = "tetherArray"
        private const val EXTRA_ACTIVE_ARRAY = "activeArray"
        private val SOFT_AP_IFACE_PREFIXES = listOf("ap", "swlan", "softap", "wlan1", "wlan2", "rndis")
    }
}
