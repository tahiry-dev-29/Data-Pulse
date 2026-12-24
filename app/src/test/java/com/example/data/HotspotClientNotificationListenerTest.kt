package com.example.data

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.example.data.network.HotspotClientNotificationListener
import com.example.data.network.HotspotMonitor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HotspotClientNotificationListenerTest {

    @After
    fun tearDown() {
        HotspotClientNotificationListener.setChangeListener(null)
        HotspotClientNotificationListener.clearCachedCount()
    }

    @Test
    fun allowlist_acceptsSystemPackagesAndRejectsPersonalApps() {
        assertTrue(HotspotClientNotificationListener.isTrustedSystemPackage("android"))
        assertTrue(HotspotClientNotificationListener.isTrustedSystemPackage("com.android.systemui"))
        assertTrue(HotspotClientNotificationListener.isTrustedSystemPackage("com.android.settings"))
        assertTrue(HotspotClientNotificationListener.isTrustedSystemPackage("com.google.android.networkstack.tethering"))
        assertTrue(HotspotClientNotificationListener.isTrustedSystemPackage("com.samsung.android.settings"))
        assertTrue(HotspotClientNotificationListener.isTrustedSystemPackage("com.miui.securitycenter"))
        assertFalse(HotspotClientNotificationListener.isTrustedSystemPackage("com.whatsapp"))
        assertFalse(HotspotClientNotificationListener.isTrustedSystemPackage("com.google.android.gm"))
        assertFalse(HotspotClientNotificationListener.isTrustedSystemPackage(null))
        assertFalse(HotspotClientNotificationListener.isTrustedSystemPackage(""))
    }

    @Test
    fun hotspotMonitor_readsNotificationCountNotifiesChangesAndHidesZero() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = HotspotMonitor(context)
        var changes = 0
        monitor.setStateChangedListener { changes++ }

        assertNull(monitor.inspect(activeTrafficDetected = true).connectedClientCount)

        HotspotClientNotificationListener.updateCachedCount("sys|hotspot|1", 1)
        assertEquals(1, monitor.inspect(activeTrafficDetected = true).connectedClientCount)
        assertEquals(1, changes)

        // Updating to 0 must NOT surface (0) via connectedClientCount in inspect()
        HotspotClientNotificationListener.updateCachedCount("sys|hotspot|1", 0)
        assertNull(monitor.inspect(activeTrafficDetected = true).connectedClientCount)
        assertEquals(2, changes)

        HotspotClientNotificationListener.updateCachedCount("sys|hotspot|1", 2)
        assertEquals(2, monitor.inspect(activeTrafficDetected = true).connectedClientCount)
        HotspotClientNotificationListener.clearCachedCount()
        assertNull(monitor.inspect(activeTrafficDetected = true).connectedClientCount)
        assertEquals(4, changes)

        monitor.stopObservingClients()
    }

    @Test
    fun isAccessEnabled_reflectsSecureSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", "")
        assertFalse(HotspotClientNotificationListener.isAccessEnabled(context))

        val component = ComponentName(context, HotspotClientNotificationListener::class.java)
        Settings.Secure.putString(
            context.contentResolver,
            "enabled_notification_listeners",
            "com.other.app/com.other.Listener:${component.flattenToShortString()}"
        )
        assertTrue(HotspotClientNotificationListener.isAccessEnabled(context))
    }
}
