package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.DataPulseTheme
import com.example.feature.about.AboutScreen
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.dashboard.DashboardViewModel
import com.example.feature.settings.SettingsScreen
import com.example.feature.settings.SettingsViewModel
import com.example.service.SpeedMonitorService
import kotlinx.coroutines.launch

private enum class AppScreen { DASHBOARD, SETTINGS, ABOUT }

class MainActivity : ComponentActivity() {

    private val dashboardVm: DashboardViewModel by viewModels {
        DashboardViewModel.Factory((application as DataPulseApp).container)
    }

    private val settingsVm: SettingsViewModel by viewModels {
        SettingsViewModel.Factory((application as DataPulseApp).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
        )

        setContent {
            DataPulseTheme {
                var currentScreen by remember { mutableStateOf(AppScreen.DASHBOARD) }
                var notifGranted by remember { mutableStateOf(hasNotificationPermission()) }
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()

                val dashboardState by dashboardVm.uiState.collectAsStateWithLifecycle()
                val settings by settingsVm.settings.collectAsStateWithLifecycle()
                val totalPlaytimeMs by settingsVm.totalPlaytimeMs.collectAsStateWithLifecycle()
                val playtimeTracker = remember { (application as DataPulseApp).container.playtimeTracker }
                val hotspotInspector = remember { (application as DataPulseApp).container.hotspotInspector }
                var hotspotClientAccessEnabled by remember { mutableStateOf(hotspotInspector.isClientNotificationAccessEnabled()) }
                val lifecycleOwner = LocalLifecycleOwner.current

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> {
                                dashboardVm.refreshHotspotState()
                                hotspotClientAccessEnabled = hotspotInspector.isClientNotificationAccessEnabled()
                                playtimeTracker.onForegroundStarted()
                            }
                            Lifecycle.Event.ON_PAUSE -> playtimeTracker.onForegroundStoppedAsync()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        playtimeTracker.onForegroundStoppedAsync()
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    notifGranted = granted
                    if (granted) {
                        SpeedMonitorService.start(this, fromUi = true)
                    }
                }

                // Zero-permission Storage Access Framework CSV export
                val csvExportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("text/csv")
                ) { uri ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    val ok = runCatching {
                        val content = dashboardVm.buildCsvContent()
                        contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(content.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot open output stream")
                    }.isSuccess
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            getString(if (ok) R.string.toast_csv_exported else R.string.toast_csv_failed)
                        )
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = {
                        SnackbarHost(snackbarHostState) { data ->
                            Snackbar(
                                shape = CircleShape,
                                containerColor = MaterialTheme.colorScheme.inverseSurface,
                                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                Text(
                                    text = data.visuals.message,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Crossfade(
                        targetState = currentScreen,
                        label = "datapulse_screen_transition",
                        modifier = Modifier.padding(innerPadding)
                    ) { screen ->
                        when (screen) {
                            AppScreen.DASHBOARD -> DashboardScreen(
                                uiState = dashboardState,
                                formatter = dashboardVm.formatter,
                                showNotificationPermissionBanner = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifGranted,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onTogglePause = {
                                    SpeedMonitorService.sendAction(this, SpeedMonitorService.ACTION_TOGGLE_PAUSE)
                                },
                                onStartService = { SpeedMonitorService.start(this, fromUi = true) },
                                onOpenSettings = { currentScreen = AppScreen.SETTINGS },
                                onClearSession = {
                                    SpeedMonitorService.sendAction(this, SpeedMonitorService.ACTION_CLEAR_SESSION)
                                    scope.launch { snackbarHostState.showSnackbar(getString(R.string.toast_session_cleared)) }
                                },
                                onConfirmClearStats = { clearSession, clearMobile, clearWifi, clearHotspot ->
                                    SpeedMonitorService.sendResetStats(
                                        context = this,
                                        clearSession = clearSession,
                                        clearMobile = clearMobile,
                                        clearWifi = clearWifi,
                                        clearHotspot = clearHotspot
                                    )
                                    scope.launch { snackbarHostState.showSnackbar(getString(R.string.toast_stats_cleared)) }
                                },
                                onExportCsv = { csvExportLauncher.launch("data_pulse_history.csv") },
                                onStopAndExit = {
                                    SpeedMonitorService.sendAction(this, SpeedMonitorService.ACTION_STOP_AND_EXIT)
                                    finishAffinity()
                                },
                                onExitWindow = { finish() },
                                onSelectRange = dashboardVm::setHistoryRange
                            )
                            AppScreen.SETTINGS -> SettingsScreen(
                                settings = settings,
                                totalPlaytimeText = settingsVm.formatDuration.formatPlaytime(totalPlaytimeMs),
                                onBack = { currentScreen = AppScreen.DASHBOARD },
                                onSpeedUnitChange = settingsVm::setSpeedUnit,
                                onDataDisplayUnitChange = settingsVm::setDataDisplayUnit,
                                onNotificationIconScaleChange = settingsVm::setNotificationIconScalePercent,
                                onMonthlyLimitChange = settingsVm::setMonthlyLimitMb,
                                onStartingHourChange = settingsVm::setStartingHour,
                                onHideLockscreenChange = settingsVm::setHideLockscreen,
                                onOnlyConnectedChange = settingsVm::setShowOnlyWhenConnected,
                                onTapActionChange = settingsVm::setTapAction,
                                onHotspotDisplayChange = settingsVm::setHotspotNotificationDisplay,
                                hotspotClientAccessEnabled = hotspotClientAccessEnabled,
                                onSessionResetPolicyChange = settingsVm::setSessionResetPolicy,
                                onRefreshIntervalChange = settingsVm::setRefreshIntervalMs,
                                onAutoBootChange = settingsVm::setAutoStartOnBoot,
                                onExcludedSsidsChange = settingsVm::setExcludedSsidsFromCsv,
                                onOpenAbout = { currentScreen = AppScreen.ABOUT }
                            )
                            AppScreen.ABOUT -> AboutScreen(
                                onBack = { currentScreen = AppScreen.SETTINGS },
                                onShowMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Start monitoring right after the first frame draws so launch stays instantaneous
        if (hasNotificationPermission()) {
            window.decorView.post {
                if (!isFinishing && !isDestroyed) {
                    SpeedMonitorService.start(this, fromUi = true)
                }
            }
        }
    }

    private fun hasNotificationPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
}
