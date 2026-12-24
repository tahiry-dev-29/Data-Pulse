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

enum class NotificationFontSize(
    val iconValueScale: Float,
    val iconUnitScale: Float
) {
    SMALL(iconValueScale = 1.06f, iconUnitScale = 1.04f),
    NORMAL(iconValueScale = 1.22f, iconUnitScale = 1.18f),
    LARGE(iconValueScale = 1.38f, iconUnitScale = 1.32f),
    EXTRA_LARGE(iconValueScale = 1.54f, iconUnitScale = 1.46f)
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
