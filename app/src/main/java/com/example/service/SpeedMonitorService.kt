package com.example.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.DataPulseApp
import com.example.MainActivity
import com.example.core.notification.DataPulseNotificationBuilder
import com.example.data.network.NetworkCallbackMonitor
import com.example.domain.model.DailyTraffic
import com.example.domain.model.MonitorStatus
import com.example.domain.model.NetworkKind
import com.example.domain.model.SessionStats
import com.example.domain.model.UserSettings
import com.example.domain.usecase.NetworkConnectionSnapshot
import com.example.feature.dialog.QuickStatsActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Minimal battery-optimized foreground service orchestrating connectivity, screen-state,
 * [TrafficSamplerEngine], and persistent notifications.
 */
class SpeedMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val isStopping = AtomicBoolean(false)

    private lateinit var notificationBuilder: DataPulseNotificationBuilder
    private lateinit var notificationManager: NotificationManager
    private lateinit var networkMonitor: NetworkCallbackMonitor
    private lateinit var sampler: TrafficSamplerEngine

    private var pollingJob: Job? = null
    private var activePollIntervalMs: Long = 0L
    private var settings: UserSettings = UserSettings()
    private var cachedPersisted: List<DailyTraffic> = emptyList()
    private var lastNotificationKey: String? = null
    private var screenOn: Boolean = true
    private var currentActiveNetwork: NetworkKind = NetworkKind.NONE
    private var currentIsVpnActive: Boolean = false
    private var lastActiveSnapshot: NetworkConnectionSnapshot? = null

    private val appContainer get() = (application as DataPulseApp).container

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (isStopping.get()) return
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenOn = false
                    stopPolling()
                }
                Intent.ACTION_SCREEN_ON -> {
                    screenOn = true
                    updatePollingState()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        notificationBuilder = DataPulseNotificationBuilder(this)
        notificationBuilder.ensureChannel()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        networkMonitor = NetworkCallbackMonitor(this)
        sampler = TrafficSamplerEngine(appContainer)

        registerScreenReceiver()
        networkMonitor.start()

        appContainer.monitorCoordinator.update {
            it.copy(
                status = MonitorStatus.RUNNING,
                session = SessionStats(startedAtMs = appContainer.clock.currentTimeMillis())
            )
        }
        promoteToForeground()
        observeDependencies()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_AND_EXIT -> {
                performStopAndExit()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                val paused = appContainer.monitorCoordinator.state.value.status == MonitorStatus.PAUSED
                setPaused(!paused)
            }
            ACTION_CLEAR_SESSION -> {
                appContainer.monitorCoordinator.resetSession(appContainer.clock.currentTimeMillis(), currentActiveNetwork)
                lastNotificationKey = null
                refreshNotification(force = true)
            }
            ACTION_RESET_STATS -> {
                serviceScope.launch {
                    sampler.clearSelectiveStats(
                        clearSession = intent.getBooleanExtra(EXTRA_CLEAR_SESSION, true),
                        clearMobile = intent.getBooleanExtra(EXTRA_CLEAR_MOBILE, true),
                        clearWifi = intent.getBooleanExtra(EXTRA_CLEAR_WIFI, true),
                        clearHotspot = intent.getBooleanExtra(EXTRA_CLEAR_HOTSPOT, true),
                        startingHourOfDay = settings.startingHourOfDay,
                        activeNetwork = currentActiveNetwork
                    )
                    lastNotificationKey = null
                    refreshNotification(force = true)
                }
            }
            else -> if (!isStopping.get()) setPaused(false)
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopPolling()
        runCatching { unregisterReceiver(screenReceiver) }
        networkMonitor.stop()
        notificationBuilder.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observeDependencies() {
        serviceScope.launch {
            appContainer.settingsRepository.settings
                .map { it.copy(totalPlaytimeMs = 0L) }
                .distinctUntilChanged()
                .collect { updated ->
                    settings = updated
                    updateExcludedFlag()
                    updatePollingState()
                    refreshNotification(force = true)
                }
        }
        serviceScope.launch {
            appContainer.trafficRepository.observeAllDaily().collectLatest { list ->
                cachedPersisted = list
                refreshNotification(force = false)
            }
        }
        serviceScope.launch {
            networkMonitor.networkState.collectLatest { info ->
                if (isStopping.get()) return@collectLatest
                val snapshot = NetworkConnectionSnapshot(info.kind, info.ssid, info.networkId)
                val shouldReset = appContainer.sessionResetUseCase.shouldResetSession(
                    settings.sessionResetPolicy, lastActiveSnapshot, snapshot
                )
                if (shouldReset) {
                    sampler.flushPendingToDb(settings.startingHourOfDay)
                    appContainer.monitorCoordinator.resetSession(appContainer.clock.currentTimeMillis(), info.kind)
                }
                if (info.kind != NetworkKind.NONE) lastActiveSnapshot = snapshot
                currentActiveNetwork = info.kind
                currentIsVpnActive = info.isVpnActive
                appContainer.monitorCoordinator.update {
                    val session = if (it.session.networkKind == NetworkKind.NONE && info.kind != NetworkKind.NONE) {
                        it.session.copy(networkKind = info.kind)
                    } else it.session
                    it.copy(networkKind = info.kind, currentSsid = info.ssid, session = session)
                }
                updateExcludedFlag()
                updatePollingState()
                refreshNotification(force = true)
            }
        }
    }

    private fun updateExcludedFlag() {
        val currentSsid = appContainer.monitorCoordinator.state.value.currentSsid
        val excluded = currentSsid != null && settings.excludedWifiSsids.any {
            it.equals(currentSsid, ignoreCase = true)
        }
        appContainer.monitorCoordinator.update { it.copy(isSsidExcluded = excluded) }
    }

    private fun setPaused(paused: Boolean) {
        if (isStopping.get()) return
        appContainer.monitorCoordinator.update {
            it.copy(
                status = if (paused) MonitorStatus.PAUSED else MonitorStatus.RUNNING,
                downBytesPerSec = if (paused) 0L else it.downBytesPerSec,
                upBytesPerSec = if (paused) 0L else it.upBytesPerSec
            )
        }
        if (paused) serviceScope.launch { sampler.flushPendingToDb(settings.startingHourOfDay) }
        updatePollingState()
        refreshNotification(force = true)
    }

    private fun updatePollingState() {
        val live = appContainer.monitorCoordinator.state.value
        val shouldPoll = !isStopping.get() && screenOn &&
            live.status == MonitorStatus.RUNNING &&
            live.networkKind != NetworkKind.NONE && !live.isSsidExcluded

        val intervalMs = settings.refreshIntervalMs.coerceIn(UserSettings.MIN_REFRESH_INTERVAL_MS, UserSettings.MAX_REFRESH_INTERVAL_MS)
        if (shouldPoll) {
            if (pollingJob?.isActive == true && activePollIntervalMs != intervalMs) stopPolling()
            if (pollingJob?.isActive != true) {
                activePollIntervalMs = intervalMs
                sampler.primeBaseline()
                sampler.refreshHotspotSnapshot()
                pollingJob = serviceScope.launch {
                    while (isActive && !isStopping.get()) {
                        sampler.sampleOnce(currentActiveNetwork, settings.startingHourOfDay, currentIsVpnActive)
                        refreshNotification(force = false)
                        delay(intervalMs)
                    }
                }
            }
        } else {
            stopPolling()
            sampler.refreshHotspotSnapshot()
            appContainer.monitorCoordinator.update {
                it.copy(downBytesPerSec = 0L, upBytesPerSec = 0L, hotspotDownBytesPerSec = 0L, hotspotUpBytesPerSec = 0L)
            }
        }
    }

    private fun performStopAndExit() {
        if (!isStopping.compareAndSet(false, true)) return
        stopPolling()
        networkMonitor.stop()
        serviceScope.launch {
            sampler.flushPendingToDb(settings.startingHourOfDay)
            appContainer.monitorCoordinator.markStopped()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private fun promoteToForeground() {
        val notification = buildCurrentNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(DataPulseNotificationBuilder.NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(DataPulseNotificationBuilder.NOTIFICATION_ID, notification)
        }
    }

    private fun refreshNotification(force: Boolean) {
        if (isStopping.get()) return
        val live = appContainer.monitorCoordinator.state.value
        if (settings.showOnlyWhenConnected && live.networkKind == NetworkKind.NONE && !force) return

        val todayKey = appContainer.rollupStatsUseCase.compute(
            records = appContainer.rollupStatsUseCase.mergePending(cachedPersisted, live.pendingFlush),
            todayEpochDay = sampler.currentLogicalDay(settings.startingHourOfDay),
            session = live.session,
            monthlyLimitBytes = settings.monthlyLimitBytes
        ).today

        val key = DataPulseNotificationBuilder.buildDiffKey(live, todayKey.mobileBytes, todayKey.wifiBytes, todayKey.hotspotBytes, settings)
        if (!force && key == lastNotificationKey) return
        lastNotificationKey = key
        runCatching { notificationManager.notify(DataPulseNotificationBuilder.NOTIFICATION_ID, buildCurrentNotification()) }
    }

    private fun buildCurrentNotification(): Notification {
        val live = appContainer.monitorCoordinator.state.value
        val merged = appContainer.rollupStatsUseCase.mergePending(cachedPersisted, live.pendingFlush)
        val summary = appContainer.rollupStatsUseCase.compute(
            records = merged,
            todayEpochDay = sampler.currentLogicalDay(settings.startingHourOfDay),
            session = live.session,
            monthlyLimitBytes = settings.monthlyLimitBytes
        )
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val toggleIntent = Intent(this, SpeedMonitorService::class.java).apply { action = ACTION_TOGGLE_PAUSE }
        val stopIntent = Intent(this, SpeedMonitorService::class.java).apply { action = ACTION_STOP_AND_EXIT }
        val contentIntent = DataPulseNotificationBuilder.createTapPendingIntent(this, settings.tapAction, MainActivity::class.java, QuickStatsActivity::class.java, toggleIntent)
        val pausePi = PendingIntent.getService(this, 20, toggleIntent, flags)
        val stopPi = PendingIntent.getService(this, 21, stopIntent, flags)
        return notificationBuilder.build(live, summary, settings, contentIntent, pausePi, stopPi)
    }

    private fun registerScreenReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    companion object {
        const val ACTION_START = "com.example.datapulse.START"
        const val ACTION_TOGGLE_PAUSE = "com.example.datapulse.TOGGLE_PAUSE"
        const val ACTION_CLEAR_SESSION = "com.example.datapulse.CLEAR_SESSION"
        const val ACTION_RESET_STATS = "com.example.datapulse.RESET_STATS"
        const val ACTION_STOP_AND_EXIT = "com.example.datapulse.STOP_AND_EXIT"
        const val EXTRA_CLEAR_SESSION = "extra_clear_session"
        const val EXTRA_CLEAR_MOBILE = "extra_clear_mobile"
        const val EXTRA_CLEAR_WIFI = "extra_clear_wifi"
        const val EXTRA_CLEAR_HOTSPOT = "extra_clear_hotspot"

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, SpeedMonitorService::class.java).apply { action = ACTION_START })
        }

        fun sendAction(context: Context, action: String) {
            runCatching { context.startService(Intent(context, SpeedMonitorService::class.java).apply { this.action = action }) }
        }

        fun sendResetStats(context: Context, clearSession: Boolean, clearMobile: Boolean, clearWifi: Boolean, clearHotspot: Boolean = true) {
            val intent = Intent(context, SpeedMonitorService::class.java).apply {
                action = ACTION_RESET_STATS
                putExtra(EXTRA_CLEAR_SESSION, clearSession)
                putExtra(EXTRA_CLEAR_MOBILE, clearMobile)
                putExtra(EXTRA_CLEAR_WIFI, clearWifi)
                putExtra(EXTRA_CLEAR_HOTSPOT, clearHotspot)
            }
            runCatching { context.startService(intent) }
        }
    }
}
