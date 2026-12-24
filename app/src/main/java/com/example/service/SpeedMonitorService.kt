package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.DataPulseApp
import com.example.data.network.NetworkCallbackMonitor
import com.example.domain.model.DailyTraffic
import com.example.domain.model.MonitorStatus
import com.example.domain.model.NetworkKind
import com.example.domain.model.SessionStats
import com.example.domain.model.UserSettings
import com.example.domain.usecase.NetworkConnectionSnapshot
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
 * [TrafficSamplerEngine], and [ServiceNotificationController].
 */
class SpeedMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val isStopping = AtomicBoolean(false)

    private lateinit var notificationController: ServiceNotificationController
    private lateinit var networkMonitor: NetworkCallbackMonitor
    private lateinit var sampler: TrafficSamplerEngine
    private lateinit var systemEventsReceiver: SystemEventsReceiver

    private var pollingJob: Job? = null
    private var activePollIntervalMs: Long = 0L
    @Volatile private var settings: UserSettings = UserSettings()
    @Volatile private var settingsLoaded: Boolean = false
    @Volatile private var cachedPersisted: List<DailyTraffic> = emptyList()
    @Volatile private var screenOn: Boolean = true
    @Volatile private var currentActiveNetwork: NetworkKind = NetworkKind.NONE
    @Volatile private var currentIsVpnActive: Boolean = false
    private var lastActiveSnapshot: NetworkConnectionSnapshot? = null

    private val appContainer get() = (application as DataPulseApp).container

    override fun onCreate() {
        super.onCreate()
        notificationController = ServiceNotificationController(
            service = this,
            rollupStatsUseCase = appContainer.rollupStatsUseCase
        )
        networkMonitor = NetworkCallbackMonitor(this)
        sampler = TrafficSamplerEngine(appContainer)
        systemEventsReceiver = SystemEventsReceiver(
            context = this,
            onScreenChanged = { isOn ->
                if (!isStopping.get()) {
                    screenOn = isOn
                    if (isOn) updatePollingState() else stopPolling()
                }
            },
            onWifiDisabledOrDisabling = { isDisabled ->
                if (!isStopping.get()) {
                    if (currentActiveNetwork == NetworkKind.WIFI) {
                        sampler.resetLiveSpeedsForTransition()
                        refreshNotification(force = true)
                    }
                    networkMonitor.refreshCurrentNetwork(ignoreWifi = isDisabled)
                }
            },
            onHotspotStateChanged = { explicitActive ->
                if (!isStopping.get()) {
                    sampler.applyHotspotBroadcastState(explicitActive)
                    updatePollingState()
                    refreshNotification(force = true)
                }
            }
        )
        systemEventsReceiver.register()
        appContainer.hotspotInspector.setStateChangedListener {
            if (!isStopping.get()) {
                sampler.refreshHotspotSnapshot()
                updatePollingState()
                refreshNotification(force = true)
            }
        }
        appContainer.hotspotInspector.startObservingClients()
        networkMonitor.start()
        appContainer.monitorCoordinator.update {
            it.copy(
                status = MonitorStatus.RUNNING,
                session = SessionStats(startedAtMs = appContainer.clock.currentTimeMillis())
            )
        }
        observeDependencies()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_AND_EXIT -> { performStopAndExit(); return START_NOT_STICKY }
            ACTION_TOGGLE_PAUSE -> setPaused(appContainer.monitorCoordinator.state.value.status != MonitorStatus.PAUSED)
            ACTION_CLEAR_SESSION -> {
                appContainer.monitorCoordinator.resetSession(appContainer.clock.currentTimeMillis(), currentActiveNetwork)
                notificationController.invalidate()
                refreshNotification(force = true)
            }
            ACTION_RESET_STATS -> serviceScope.launch {
                sampler.clearSelectiveStats(
                    clearSession = intent.getBooleanExtra(EXTRA_CLEAR_SESSION, true),
                    clearMobile = intent.getBooleanExtra(EXTRA_CLEAR_MOBILE, true),
                    clearWifi = intent.getBooleanExtra(EXTRA_CLEAR_WIFI, true),
                    clearHotspot = intent.getBooleanExtra(EXTRA_CLEAR_HOTSPOT, true),
                    startingHourOfDay = settings.startingHourOfDay,
                    activeNetwork = currentActiveNetwork
                )
                notificationController.invalidate()
                refreshNotification(force = true)
            }
            else -> if (!isStopping.get()) {
                val expectFg = intent?.getBooleanExtra(EXTRA_EXPECT_FOREGROUND, false) == true
                if (expectFg && !notificationController.isInForeground) {
                    val live = appContainer.monitorCoordinator.state.value
                    notificationController.promoteToForeground(
                        live = live,
                        records = appContainer.rollupStatsUseCase.mergePending(cachedPersisted, live.pendingFlush),
                        todayEpochDay = sampler.currentLogicalDay(settings.startingHourOfDay),
                        settings = settings
                    )
                }
                setPaused(false)
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopPolling()
        systemEventsReceiver.unregister()
        appContainer.hotspotInspector.setStateChangedListener(null)
        appContainer.hotspotInspector.stopObservingClients()
        networkMonitor.stop()
        notificationController.release()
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
                    settingsLoaded = true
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
                val networkChanged = info.kind != currentActiveNetwork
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
                if (networkChanged) sampler.resetLiveSpeedsForTransition()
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
                upBytesPerSec = if (paused) 0L else it.upBytesPerSec,
                hotspotDownBytesPerSec = if (paused) 0L else it.hotspotDownBytesPerSec,
                hotspotUpBytesPerSec = if (paused) 0L else it.hotspotUpBytesPerSec
            )
        }
        if (paused) serviceScope.launch { sampler.flushPendingToDb(settings.startingHourOfDay) }
        updatePollingState()
        refreshNotification(force = true)
    }

    private fun updatePollingState() {
        val live = appContainer.monitorCoordinator.state.value
        val hasActiveLink = live.networkKind != NetworkKind.NONE || live.isHotspotActive
        val shouldPoll = !isStopping.get() && screenOn &&
            live.status == MonitorStatus.RUNNING &&
            hasActiveLink && !live.isSsidExcluded

        val intervalMs = settings.refreshIntervalMs.coerceIn(
            UserSettings.MIN_REFRESH_INTERVAL_MS,
            UserSettings.MAX_REFRESH_INTERVAL_MS
        )
        if (shouldPoll) {
            if (pollingJob?.isActive == true && activePollIntervalMs != intervalMs) stopPolling()
            if (pollingJob?.isActive != true) {
                activePollIntervalMs = intervalMs
                sampler.primeBaseline()
                sampler.refreshHotspotSnapshot()
                pollingJob = serviceScope.launch {
                    // Wait one full interval after primeBaseline() so the first reading is accurate.
                    delay(intervalMs)
                    while (isActive && !isStopping.get()) {
                        val cycleStart = appContainer.clock.elapsedRealtimeMillis()
                        sampler.sampleOnce(currentActiveNetwork, settings.startingHourOfDay, currentIsVpnActive)
                        refreshNotification(force = false)
                        val spentMs = (appContainer.clock.elapsedRealtimeMillis() - cycleStart).coerceAtLeast(0L)
                        delay((intervalMs - spentMs).coerceAtLeast(100L))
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
        appContainer.hotspotInspector.setStateChangedListener(null)
        networkMonitor.stop()
        serviceScope.launch {
            sampler.flushPendingToDb(settings.startingHourOfDay)
            appContainer.monitorCoordinator.markStopped()
            notificationController.hide()
            stopSelf()
        }
    }

    private fun stopPolling() { pollingJob?.cancel(); pollingJob = null }

    private fun refreshNotification(force: Boolean) {
        if (isStopping.get() || !settingsLoaded) return
        val live = appContainer.monitorCoordinator.state.value
        notificationController.refresh(
            live = live,
            records = appContainer.rollupStatsUseCase.mergePending(cachedPersisted, live.pendingFlush),
            todayEpochDay = sampler.currentLogicalDay(settings.startingHourOfDay),
            settings = settings,
            force = force
        )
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
        const val EXTRA_EXPECT_FOREGROUND = "extra_expect_foreground"

        fun start(context: Context, fromUi: Boolean = false) {
            val intent = Intent(context, SpeedMonitorService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_EXPECT_FOREGROUND, !fromUi)
            }
            if (fromUi) {
                runCatching { context.startService(intent) }.onFailure {
                    intent.putExtra(EXTRA_EXPECT_FOREGROUND, true)
                    ContextCompat.startForegroundService(context, intent)
                }
            } else {
                ContextCompat.startForegroundService(context, intent)
            }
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
