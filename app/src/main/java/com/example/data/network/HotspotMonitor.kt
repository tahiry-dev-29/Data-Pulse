package com.example.data.network

import android.app.AppOpsManager
import android.content.Context
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Process
import com.example.domain.repository.HotspotInspectionSnapshot
import com.example.domain.repository.HotspotInspector
import java.io.File
import java.lang.reflect.Proxy
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Non-root hotspot state, Usage Access, and connected client count inspector.
 * Strictly avoids socket-based APIs (e.g. NetworkInterface.getNetworkInterfaces) because
 * Data Pulse intentionally omits android.permission.INTERNET.
 */
class HotspotMonitor(context: Context) : HotspotInspector {

    private val appContext = context.applicationContext
    private val callbackClientCount = AtomicInteger(-1)
    private val callbackTetheredActive = AtomicBoolean(false)
    private val hasTetheredCallback = AtomicBoolean(false)
    private var tetheringCallbackProxy: Any? = null
    private var tetheringManagerRef: Any? = null
    @Volatile private var stateChangedListener: (() -> Unit)? = null

    override fun setStateChangedListener(listener: (() -> Unit)?) {
        stateChangedListener = listener
        HotspotClientNotificationListener.setChangeListener(listener)
    }

    override fun isClientNotificationAccessEnabled(): Boolean =
        HotspotClientNotificationListener.isAccessEnabled(appContext)

    @Suppress("DEPRECATION")
    override fun hasUsageAccessPermission(): Boolean {
        val appOps = appContext.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), appContext.packageName)
        } else {
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), appContext.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    override fun startObservingClients() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || tetheringCallbackProxy != null) return
        runCatching {
            val manager = appContext.getSystemService("tethering") ?: return
            val callbackClass = Class.forName("android.net.TetheringManager\$TetheringEventCallback")
            val proxy = Proxy.newProxyInstance(
                callbackClass.classLoader,
                arrayOf(callbackClass)
            ) { proxyObj, method, args ->
                when (method.name) {
                    "equals" -> proxyObj === args?.firstOrNull()
                    "hashCode" -> System.identityHashCode(proxyObj)
                    "toString" -> "DataPulseTetheringEventCallback"
                    "onClientsChanged" -> {
                        val clients = args?.firstOrNull() as? Collection<*>
                        if (clients != null) {
                            val count = clients.size.coerceAtLeast(0)
                            val previous = callbackClientCount.getAndSet(count)
                            if (previous != count) stateChangedListener?.invoke()
                        }
                        null
                    }
                    "onTetheredInterfacesChanged" -> {
                        val ifaces = args?.firstOrNull() as? Collection<*>
                        if (ifaces != null) {
                            val active = ifaces.any { item -> item is String && isSoftApInterfaceName(item) }
                            val hadCallback = hasTetheredCallback.getAndSet(true)
                            val prevActive = callbackTetheredActive.getAndSet(active)
                            if (!hadCallback || prevActive != active) stateChangedListener?.invoke()
                        }
                        null
                    }
                    else -> null
                }
            }
            val directExecutor = Executor { command -> command.run() }
            val register = manager.javaClass.getMethod("registerTetheringEventCallback", Executor::class.java, callbackClass)
            register.invoke(manager, directExecutor, proxy)
            tetheringManagerRef = manager
            tetheringCallbackProxy = proxy
        }
    }

    override fun stopObservingClients() {
        val manager = tetheringManagerRef
        val proxy = tetheringCallbackProxy
        tetheringManagerRef = null
        tetheringCallbackProxy = null
        stateChangedListener = null
        HotspotClientNotificationListener.setChangeListener(null)
        callbackClientCount.set(-1)
        hasTetheredCallback.set(false)
        callbackTetheredActive.set(false)
        if (manager != null && proxy != null) {
            runCatching {
                val callbackClass = Class.forName("android.net.TetheringManager\$TetheringEventCallback")
                val unregister = manager.javaClass.getMethod("unregisterTetheringEventCallback", callbackClass)
                unregister.invoke(manager, proxy)
            }
        }
    }

    override fun isHotspotEnabled(): Boolean {
        if (hasTetheredCallback.get()) {
            return callbackTetheredActive.get() || checkWifiApEnabledViaWifiManager()
        }
        if (checkWifiApEnabledViaWifiManager()) return true
        return checkStickyHotspotIntents()
    }

    override fun inspect(activeTrafficDetected: Boolean): HotspotInspectionSnapshot {
        val hasUsageAccess = hasUsageAccessPermission()
        val hotspotActive = activeTrafficDetected || isHotspotEnabled()
        val clientCount = if (hotspotActive) readConnectedClientCount() else null
        return HotspotInspectionSnapshot(
            isHotspotActive = hotspotActive,
            hasUsageAccessPermission = hasUsageAccess,
            connectedClientCount = clientCount
        )
    }

    private fun readConnectedClientCount(): Int? {
        val fromNotification = HotspotClientNotificationListener.getCachedClientCount()
        if (fromNotification != null && fromNotification > 0) return fromNotification
        val fromCallback = callbackClientCount.get()
        if (fromCallback > 0) return fromCallback
        val fromArp = runCatching {
            val arp = File("/proc/net/arp")
            if (!arp.canRead()) return@runCatching null
            arp.useLines { parseArpClientCount(it) }
        }.getOrNull()
        if (fromArp != null && fromArp > 0) return fromArp
        return null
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
            active.any { iface -> isSoftApInterfaceName(iface) }
        }.getOrDefault(false)
    }

    companion object {
        const val ACTION_WIFI_AP_STATE_CHANGED = "android.net.wifi.WIFI_AP_STATE_CHANGED"
        const val EXTRA_WIFI_AP_STATE = "wifi_state"
        const val WIFI_AP_STATE_ENABLED = 13
        const val WIFI_AP_STATE_DISABLED = 11
        const val WIFI_AP_STATE_DISABLING = 10
        const val ACTION_TETHER_STATE_CHANGED = "android.net.conn.TETHER_STATE_CHANGED"
        const val EXTRA_TETHER_ARRAY = "tetherArray"
        const val EXTRA_ACTIVE_ARRAY = "activeArray"
        private val SOFT_AP_IFACE_PREFIXES = listOf("ap", "swlan", "softap", "wlan1", "wlan2", "rndis")
        private const val EMPTY_MAC = "00:00:00:00:00:00"

        fun isSoftApInterfaceName(name: String): Boolean {
            val lower = name.lowercase()
            return SOFT_AP_IFACE_PREFIXES.any { lower.startsWith(it) }
        }

        fun parseArpClientCount(lines: Sequence<String>): Int {
            var count = 0
            lines.drop(1).forEach { raw ->
                val parts = raw.trim().split(Regex("\\s+"))
                if (parts.size >= 6) {
                    val flags = parts[2]
                    val mac = parts[3]
                    val device = parts[5]
                    if (isSoftApInterfaceName(device) && mac != EMPTY_MAC && flags != "0x0") {
                        count++
                    }
                }
            }
            return count
        }
    }
}
