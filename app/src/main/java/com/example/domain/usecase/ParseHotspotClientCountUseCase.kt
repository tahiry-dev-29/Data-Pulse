package com.example.domain.usecase

import java.util.Locale

/**
 * Pure Kotlin parser extracting connected Hotspot client counts from system
 * Hotspot/tethering notifications (EN, FR, and common OEM formats).
 * Returns null for unrelated notifications so personal or system alerts are ignored.
 */
class ParseHotspotClientCountUseCase {

    fun parse(title: String?, text: String?, subText: String? = null, bigText: String? = null): Int? {
        val combined = listOfNotNull(title, text, subText, bigText)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        if (combined.isEmpty()) return null

        val lower = combined.lowercase(Locale.ROOT)
        val hasHotspotContext = HOTSPOT_KEYWORDS.any { lower.contains(it) }
        if (!hasHotspotContext) return null

        if (ZERO_COUNT_REGEX.containsMatchIn(lower)) return 0

        FRACTION_COUNT_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { count ->
            return count.coerceIn(0, MAX_REASONABLE_CLIENTS)
        }
        LEADING_COUNT_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { count ->
            return count.coerceIn(0, MAX_REASONABLE_CLIENTS)
        }
        TRAILING_COUNT_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { count ->
            return count.coerceIn(0, MAX_REASONABLE_CLIENTS)
        }
        SHORT_CONNECTED_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { count ->
            return count.coerceIn(0, MAX_REASONABLE_CLIENTS)
        }
        return null
    }

    companion object {
        private const val MAX_REASONABLE_CLIENTS = 64

        private val HOTSPOT_KEYWORDS = listOf(
            "hotspot",
            "tether",
            "tethering",
            "point d'accès",
            "point d’accès",
            "point d'acces",
            "partage de connexion",
            "partage connexion",
            "partage wi-fi",
            "partage wifi",
            "mobile hotspot",
            "portable hotspot",
            "wi-fi hotspot",
            "wifi hotspot",
            "softap",
            "zone wi-fi",
            "zona wi-fi",
            "hotspot mobile"
        )

        private val ZERO_COUNT_REGEX = Regex(
            """(?:\b(?:no\s+devices?|no\s+clients?|no\s+one\s+connected|aucun\s+appareil|aucun\s+client|aucun\s+utilisateur|pas\s+d['’]appareil)\b|\b0\s+(?:devices?|clients?|appareils?|connected|connect[eé]e?s?)(?![\p{L}\p{N}]))"""
        )

        // Matches: "1 device connected", "2 connected devices", "1 appareil connecté", "2 appareils connectés", "3 clients connected"
        private val LEADING_COUNT_REGEX = Regex(
            """\b(\d{1,2})\s+(?:(?:connected|active|tethered)\s+)?(?:devices?|clients?|users?|appareils?|connect[eé]e?s?|utilisateurs?)(?![\p{L}\p{N}])"""
        )

        // Matches: "Connected devices: 2", "Appareils connectés : 3", "Clients: 1", "Devices connected - 2"
        private val TRAILING_COUNT_REGEX = Regex(
            """(?:connected\s+devices?|devices?\s+connected|connected\s+clients?|clients?|appareils?\s+connect[eé]e?s?|connect[eé]e?s?|users?)\s*[:=\-–]\s*(\d{1,2})\b"""
        )

        // Matches: "1/10", "2 / 8" inside a hotspot-contextual notification
        private val FRACTION_COUNT_REGEX = Regex("""\b(\d{1,2})\s*/\s*(\d{1,2})\b""")

        // Matches: "1 connected", "2 connecté", "3 connectés"
        private val SHORT_CONNECTED_REGEX = Regex("""\b(\d{1,2})\s+(?:connected|connect[eé]e?s?)(?![\p{L}\p{N}])""")
    }
}
