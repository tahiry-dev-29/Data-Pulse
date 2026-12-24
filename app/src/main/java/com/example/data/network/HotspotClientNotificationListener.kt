package com.example.data.network

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.domain.usecase.ParseHotspotClientCountUseCase
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Strictly offline, opt-in NotificationListenerService that extracts ONLY the connected
 * Hotspot client count integer from trusted Android/OEM system notifications.
 * Personal app notifications are rejected immediately by package allowlist and never read or stored.
 */
class HotspotClientNotificationListener : NotificationListenerService() {

    private val parser = ParseHotspotClientCountUseCase()

    override fun onListenerConnected() {
        super.onListenerConnected()
        scanActiveNotifications()
    }

    override fun onListenerDisconnected() {
        clearCachedCount()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || !isTrustedSystemPackage(sbn.packageName)) return
        val extras = sbn.notification?.extras ?: return
        val count = parser.parse(
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
            bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        )
        if (count != null) {
            updateCachedCount(sbn.key, count)
        } else if (sbn.key == activeHotspotKey.get()) {
            // Same system notification updated without a count -> clear stale value.
            clearCachedCount()
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.key == activeHotspotKey.get()) {
            clearCachedCount()
        }
    }

    private fun scanActiveNotifications() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        var foundKey: String? = null
        var foundCount: Int? = null
        for (sbn in active) {
            if (!isTrustedSystemPackage(sbn.packageName)) continue
            val extras = sbn.notification?.extras ?: continue
            val count = parser.parse(
                title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
                text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
                subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
                bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            )
            if (count != null) {
                foundKey = sbn.key
                foundCount = count
                if (count > 0) break
            }
        }
        if (foundKey != null && foundCount != null) {
            updateCachedCount(foundKey, foundCount)
        } else {
            clearCachedCount()
        }
    }

    companion object {
        private val cachedClientCount = AtomicInteger(-1)
        private val activeHotspotKey = AtomicReference<String?>(null)
        @Volatile private var changeListener: (() -> Unit)? = null

        val TRUSTED_SYSTEM_PACKAGES: Set<String> = setOf(
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.android.networkstack.tethering",
            "com.google.android.networkstack.tethering",
            "com.samsung.android.settings",
            "com.samsung.android.smartmirroring",
            "com.sec.android.app.settings",
            "com.miui.securitycenter",
            "com.miui.systemui",
            "com.oplus.wirelesssettings",
            "com.coloros.wirelesssettings",
            "com.oneplus.settings",
            "com.huawei.systemmanager",
            "com.transsion.settings",
            "com.vivo.settings"
        )

        fun isTrustedSystemPackage(packageName: String?): Boolean {
            if (packageName.isNullOrBlank()) return false
            if (packageName in TRUSTED_SYSTEM_PACKAGES) return true
            return packageName.startsWith("com.android.networkstack") ||
                packageName.startsWith("com.google.android.networkstack")
        }

        fun getCachedClientCount(): Int? = cachedClientCount.get().takeIf { it >= 0 }

        fun setChangeListener(listener: (() -> Unit)?) {
            changeListener = listener
        }

        internal fun updateCachedCount(key: String, count: Int) {
            val clamped = count.coerceAtLeast(0)
            activeHotspotKey.set(key)
            val previous = cachedClientCount.getAndSet(clamped)
            if (previous != clamped) changeListener?.invoke()
        }

        internal fun clearCachedCount() {
            activeHotspotKey.set(null)
            val previous = cachedClientCount.getAndSet(-1)
            if (previous != -1) changeListener?.invoke()
        }

        fun isAccessEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val target = ComponentName(context, HotspotClientNotificationListener::class.java)
            val targetShort = target.flattenToShortString()
            val targetFull = target.flattenToString()
            return flat.split(':').any { entry ->
                entry.equals(targetFull, ignoreCase = true) ||
                    entry.equals(targetShort, ignoreCase = true)
            }
        }
    }
}
