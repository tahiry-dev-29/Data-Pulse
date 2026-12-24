package com.example.domain

import com.example.domain.usecase.ParseHotspotClientCountUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParseHotspotClientCountUseCaseTest {

    private val parser = ParseHotspotClientCountUseCase()

    @Test
    fun parsesEnglishHotspotFormats() {
        assertEquals(1, parser.parse("Mobile Hotspot active", "1 device connected"))
        assertEquals(3, parser.parse("Hotspot", "3 devices connected"))
        assertEquals(2, parser.parse("Wi-Fi hotspot", "2 connected devices"))
        assertEquals(4, parser.parse("Tethering", "Connected devices: 4"))
        assertEquals(2, parser.parse("Portable hotspot", "Clients: 2"))
        assertEquals(1, parser.parse("Mobile Hotspot", "1 / 10 connected"))
    }

    @Test
    fun parsesFrenchHotspotFormats() {
        assertEquals(1, parser.parse("Point d'accès mobile actif", "1 appareil connecté"))
        assertEquals(2, parser.parse("Partage de connexion", "2 appareils connectés"))
        assertEquals(3, parser.parse("Point d’accès Wi-Fi", "Appareils connectés : 3"))
        assertEquals(1, parser.parse("Partage de connexion", "1 connecté"))
        assertEquals(2, parser.parse("Hotspot mobile", "2 / 8"))
    }

    @Test
    fun parsesZeroClientPhrasesAsZero() {
        assertEquals(0, parser.parse("Mobile Hotspot", "No devices connected"))
        assertEquals(0, parser.parse("Point d'accès", "Aucun appareil connecté"))
        assertEquals(0, parser.parse("Hotspot", "0 devices connected"))
        assertEquals(0, parser.parse("Partage de connexion", "0 connecté"))
    }

    @Test
    fun rejectsUnrelatedNotifications() {
        assertNull(parser.parse("Battery", "85% remaining"))
        assertNull(parser.parse("USB debugging connected", "Tap to disable"))
        assertNull(parser.parse("Wi-Fi connected", "HomeWiFi • 2 devices"))
        assertNull(parser.parse("Alice", "On arrive à 2 personnes"))
        assertNull(parser.parse("Data usage", "1.2 GB used today"))
        assertNull(parser.parse(null, null))
    }

    @Test
    fun returnsNullWhenHotspotNotificationHasNoCount() {
        assertNull(parser.parse("Mobile Hotspot active", "Tap to configure"))
        assertNull(parser.parse("Partage de connexion actif", "Appuyez pour configurer"))
    }
}
