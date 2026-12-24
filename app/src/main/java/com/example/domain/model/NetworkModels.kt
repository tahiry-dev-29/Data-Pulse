package com.example.domain.model

enum class NetworkKind {
    WIFI,
    MOBILE,
    NONE
}

enum class SpeedUnit {
    BYTES_PER_SEC,
    BITS_PER_SEC
}

enum class DataDisplayUnit {
    AUTO,
    KB,
    MB,
    GB
}

enum class NotificationTapAction {
    OPEN_APP,
    QUICK_DIALOG,
    TOGGLE_PAUSE
}

enum class HistoryRange(val days: Int?) {
    DAYS_30(30),
    DAYS_90(90),
    ALL(null)
}

enum class MonitorStatus {
    RUNNING,
    PAUSED,
    STOPPED
}

enum class SessionResetPolicy {
    NETWORK_CHANGE,
    WIFI_MOBILE_SWITCH,
    MANUAL_ONLY
}

enum class HotspotNotificationDisplay {
    TODAY_TOTAL,
    SESSION_TOTAL,
    LIVE_SPEED
}

