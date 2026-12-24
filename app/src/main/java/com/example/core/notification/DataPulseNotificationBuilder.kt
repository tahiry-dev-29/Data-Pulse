package com.example.core.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.domain.model.DashboardSummary
import com.example.domain.model.LiveMonitorState
import com.example.domain.model.MonitorStatus
import com.example.domain.model.NotificationTapAction
import com.example.domain.model.UserSettings
import com.example.domain.usecase.FormatSpeedUseCase

/**
 * Builds DataPulse's persistent 2-line custom RemoteViews notification:
 * Line 1: Down: <down rate>     Up: <up rate>
 * Line 2: [Bolt icon] <session>   [Mobile icon] <today mobile>   [Wi-Fi icon] <today wifi>
 * Status-bar icon: Download speed only, adapted to the selected unit and scaled by notificationIconScalePercent.
 */
class DataPulseNotificationBuilder(
    private val context: Context,
    private val formatter: FormatSpeedUseCase = FormatSpeedUseCase(),
    private val iconRenderer: SpeedIconRenderer = SpeedIconRenderer()
) {
    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notif_channel_desc)
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun build(
        live: LiveMonitorState,
        summary: DashboardSummary,
        settings: UserSettings,
        contentIntent: PendingIntent,
        pauseOrResumeIntent: PendingIntent,
        stopIntent: PendingIntent
    ): Notification {
        val downFormatted = formatter.formatSpeed(live.downBytesPerSec, settings.speedUnit, settings.dataDisplayUnit)
        val upFormatted = formatter.formatSpeed(live.upBytesPerSec, settings.speedUnit, settings.dataDisplayUnit)
        val statusOverride = when {
            live.status == MonitorStatus.PAUSED -> context.getString(R.string.status_paused)
            live.isSsidExcluded -> context.getString(R.string.status_wifi_excluded)
            else -> null
        }
        val speedLine = statusOverride ?: context.getString(
            R.string.notif_speed_down_up_line,
            downFormatted,
            upFormatted
        )
        val downLine = statusOverride ?: context.getString(R.string.notif_down_label, downFormatted)
        val upLine = if (statusOverride == null) context.getString(R.string.notif_up_label, upFormatted) else null

        val sessionValue = formatter.formatBytes(summary.session.totalBytes, settings.dataDisplayUnit)
        val sessionLine = context.getString(R.string.notif_session_line, sessionValue)
        val todayMobile = formatter.formatBytes(summary.today.mobileBytes, settings.dataDisplayUnit)
        val showHotspotSlot = live.isHotspotActive
        val todaySecondary = formatter.formatBytes(
            if (showHotspotSlot) summary.today.hotspotBytes else summary.today.wifiBytes,
            settings.dataDisplayUnit
        )

        val remoteViews = buildRemoteViews(
            downLine = downLine,
            upLine = upLine,
            sessionValue = sessionValue,
            todayMobile = todayMobile,
            todaySecondary = todaySecondary,
            useHotspotIcon = showHotspotSlot
        )

        val visibility = if (settings.hideLockscreenNotification) {
            NotificationCompat.VISIBILITY_SECRET
        } else {
            NotificationCompat.VISIBILITY_PUBLIC
        }

        val iconDownBps = if (live.status == MonitorStatus.PAUSED || live.isSsidExcluded) 0L else live.downBytesPerSec
        val (iconValue, iconUnit) = formatter.formatIconParts(
            bytesPerSec = iconDownBps,
            unit = settings.speedUnit,
            displayUnit = settings.dataDisplayUnit
        )

        val pauseLabel = if (live.status == MonitorStatus.PAUSED) {
            context.getString(R.string.notif_action_resume)
        } else {
            context.getString(R.string.notif_action_pause)
        }

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(iconRenderer.render(iconValue, iconUnit, settings.notificationIconScalePercent))
            .setContentTitle(speedLine)
            .setContentText("$sessionLine  •  $todayMobile  •  $todaySecondary")
            .setCustomContentView(remoteViews)
            .setCustomBigContentView(remoteViews)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setColor(ContextCompat.getColor(context, R.color.dp_teal_primary))
            .setVisibility(visibility)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentIntent)
            .addAction(0, pauseLabel, pauseOrResumeIntent)
            .addAction(0, context.getString(R.string.notif_action_stop), stopIntent)
            .build()
    }

    private fun buildRemoteViews(
        downLine: String,
        upLine: String?,
        sessionValue: String,
        todayMobile: String,
        todaySecondary: String,
        useHotspotIcon: Boolean
    ): RemoteViews = RemoteViews(context.packageName, R.layout.notification_datapulse).apply {
        setTextViewText(R.id.notif_down_text, downLine)
        if (upLine != null) {
            setViewVisibility(R.id.notif_up_text, View.VISIBLE)
            setTextViewText(R.id.notif_up_text, upLine)
        } else {
            setViewVisibility(R.id.notif_up_text, View.GONE)
        }
        setTextViewText(R.id.notif_session_text, sessionValue)
        setTextViewText(R.id.notif_mobile_text, todayMobile)
        setImageViewResource(
            R.id.notif_wifi_icon,
            if (useHotspotIcon) R.drawable.ic_notif_hotspot else R.drawable.ic_notif_wifi
        )
        setTextViewText(R.id.notif_wifi_text, todaySecondary)
    }

    fun release() {
        iconRenderer.release()
    }

    companion object {
        const val CHANNEL_ID = "datapulse_speed_monitor"
        const val NOTIFICATION_ID = 1001

        fun buildDiffKey(
            live: LiveMonitorState,
            todayMobileBytes: Long,
            todayWifiBytes: Long,
            todayHotspotBytes: Long,
            settings: UserSettings
        ): String = listOf(
            live.status,
            live.isSsidExcluded,
            live.isHotspotActive,
            live.downBytesPerSec,
            live.upBytesPerSec,
            live.session.totalBytes,
            todayMobileBytes,
            todayWifiBytes,
            todayHotspotBytes,
            settings.speedUnit,
            settings.dataDisplayUnit,
            settings.notificationIconScalePercent,
            settings.hideLockscreenNotification,
            settings.showOnlyWhenConnected,
            settings.startingHourOfDay,
            settings.monthlyLimitMb,
            settings.excludedWifiSsids,
            settings.tapAction,
            live.networkKind
        ).joinToString("|")

        fun createTapPendingIntent(
            context: Context,
            tapAction: NotificationTapAction,
            mainActivityClass: Class<*>,
            quickDialogClass: Class<*>,
            togglePauseIntent: Intent
        ): PendingIntent {
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return when (tapAction) {
                NotificationTapAction.OPEN_APP -> {
                    val intent = Intent(context, mainActivityClass).apply {
                        addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                    PendingIntent.getActivity(context, 10, intent, flags)
                }
                NotificationTapAction.QUICK_DIALOG -> {
                    val intent = Intent(context, quickDialogClass).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                    PendingIntent.getActivity(context, 11, intent, flags)
                }
                NotificationTapAction.TOGGLE_PAUSE -> {
                    PendingIntent.getService(context, 12, togglePauseIntent, flags)
                }
            }
        }
    }
}
