package com.example.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import com.example.MainActivity
import com.example.core.notification.DataPulseNotificationBuilder
import com.example.domain.model.DailyTraffic
import com.example.domain.model.LiveMonitorState
import com.example.domain.model.UserSettings
import com.example.domain.usecase.ResolveNotificationSlotsUseCase
import com.example.domain.usecase.RollupStatsUseCase
import com.example.feature.dialog.QuickStatsActivity

/**
 * Owns foreground promotion, diff-key deduplication, and offline auto-hide removal
 * for [SpeedMonitorService]'s persistent notification.
 */
class ServiceNotificationController(
    private val service: Service,
    private val rollupStatsUseCase: RollupStatsUseCase,
    private val slotResolver: ResolveNotificationSlotsUseCase = ResolveNotificationSlotsUseCase(),
    private val notificationBuilder: DataPulseNotificationBuilder = DataPulseNotificationBuilder(service),
    private val notificationManager: NotificationManager =
        service.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
) {
    private val lock = Any()
    @Volatile private var lastNotificationKey: String? = null
    @Volatile var isInForeground: Boolean = false
        private set

    init {
        notificationBuilder.ensureChannel()
    }

    fun promoteToForeground(
        live: LiveMonitorState,
        records: List<DailyTraffic>,
        todayEpochDay: Long,
        settings: UserSettings
    ) {
        synchronized(lock) {
            val notification = buildNotification(live, records, todayEpochDay, settings)
            val promoted = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    service.startForeground(
                        DataPulseNotificationBuilder.NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                } else {
                    service.startForeground(DataPulseNotificationBuilder.NOTIFICATION_ID, notification)
                }
            }.isSuccess
            if (promoted) {
                isInForeground = true
            } else {
                runCatching { notificationManager.notify(DataPulseNotificationBuilder.NOTIFICATION_ID, notification) }
            }
        }
    }

    fun refresh(
        live: LiveMonitorState,
        records: List<DailyTraffic>,
        todayEpochDay: Long,
        settings: UserSettings,
        force: Boolean
    ) {
        synchronized(lock) {
            if (slotResolver.shouldHideNotification(live, settings.showOnlyWhenConnected)) {
                hideLocked()
                return
            }
            val today = rollupStatsUseCase.compute(
                records = records,
                todayEpochDay = todayEpochDay,
                session = live.session,
                monthlyLimitBytes = settings.monthlyLimitBytes
            ).today
            val key = DataPulseNotificationBuilder.buildDiffKey(
                live = live,
                todayMobileBytes = today.mobileBytes,
                todayWifiBytes = today.wifiBytes,
                todayHotspotBytes = today.hotspotBytes,
                settings = settings
            )
            if (!force && isInForeground && key == lastNotificationKey) return
            lastNotificationKey = key
            if (!isInForeground) {
                promoteToForeground(live, records, todayEpochDay, settings)
            } else {
                val notification = buildNotification(live, records, todayEpochDay, settings)
                runCatching { notificationManager.notify(DataPulseNotificationBuilder.NOTIFICATION_ID, notification) }
            }
        }
    }

    fun hide() = synchronized(lock) { hideLocked() }

    fun invalidate() = synchronized(lock) { lastNotificationKey = null }

    fun release() {
        notificationBuilder.release()
    }

    private fun hideLocked() {
        lastNotificationKey = null
        if (isInForeground) {
            service.stopForeground(Service.STOP_FOREGROUND_REMOVE)
            isInForeground = false
        }
        notificationManager.cancel(DataPulseNotificationBuilder.NOTIFICATION_ID)
    }

    private fun buildNotification(
        live: LiveMonitorState,
        records: List<DailyTraffic>,
        todayEpochDay: Long,
        settings: UserSettings
    ): Notification {
        val summary = rollupStatsUseCase.compute(
            records = records,
            todayEpochDay = todayEpochDay,
            session = live.session,
            monthlyLimitBytes = settings.monthlyLimitBytes
        )
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val toggleIntent = Intent(service, SpeedMonitorService::class.java).apply {
            action = SpeedMonitorService.ACTION_TOGGLE_PAUSE
        }
        val stopIntent = Intent(service, SpeedMonitorService::class.java).apply {
            action = SpeedMonitorService.ACTION_STOP_AND_EXIT
        }
        val contentIntent = DataPulseNotificationBuilder.createTapPendingIntent(
            context = service,
            tapAction = settings.tapAction,
            mainActivityClass = MainActivity::class.java,
            quickDialogClass = QuickStatsActivity::class.java,
            togglePauseIntent = toggleIntent
        )
        val pausePi = PendingIntent.getService(service, 20, toggleIntent, flags)
        val stopPi = PendingIntent.getService(service, 21, stopIntent, flags)
        return notificationBuilder.build(live, summary, settings, contentIntent, pausePi, stopPi)
    }
}
