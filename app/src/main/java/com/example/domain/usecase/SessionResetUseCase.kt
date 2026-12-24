package com.example.domain.usecase

import com.example.domain.model.NetworkKind
import com.example.domain.model.SessionResetPolicy

/**
 * Snapshot of the active network used to evaluate session reset transitions.
 */
data class NetworkConnectionSnapshot(
    val kind: NetworkKind = NetworkKind.NONE,
    val ssid: String? = null,
    val networkId: String? = null
)

/**
 * Pure domain rule deciding when a connectivity transition resets the active session.
 */
class SessionResetUseCase {
    fun shouldResetSession(
        policy: SessionResetPolicy,
        lastActive: NetworkConnectionSnapshot?,
        current: NetworkConnectionSnapshot
    ): Boolean {
        if (current.kind == NetworkKind.NONE) return false
        if (lastActive == null || lastActive.kind == NetworkKind.NONE) return false

        return when (policy) {
            SessionResetPolicy.MANUAL_ONLY -> false
            SessionResetPolicy.WIFI_MOBILE_SWITCH ->
                lastActive.kind != current.kind
            SessionResetPolicy.NETWORK_CHANGE -> {
                if (lastActive.kind != current.kind) return true
                if (current.kind == NetworkKind.WIFI) {
                    if (lastActive.networkId != null && current.networkId != null &&
                        lastActive.networkId != current.networkId
                    ) {
                        return true
                    }
                    if (lastActive.ssid != null && current.ssid != null &&
                        !lastActive.ssid.equals(current.ssid, ignoreCase = true)
                    ) {
                        return true
                    }
                }
                false
            }
        }
    }
}
