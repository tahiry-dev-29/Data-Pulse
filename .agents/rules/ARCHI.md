# Architecture — Data Pulse (ARCHI.md)

## Allowed Dependency Graph

```text
feature  -->  domain  <--  data
   |            ^
   v            |
core (designsystem / locale / notification / util)
```

## CI-Enforced Invariants

1. **`domain/` is 100% pure Kotlin**: zero imports from `android.*`, `androidx.*`, `data`, `feature`, `core`, or `service`.
2. **`core/` never depends on `feature/` or `data/`**.
3. **ViewModels never touch `RoomDatabase` or DAOs directly**: they only use ports from `domain/repository/`, with heavy computations offloaded to `Dispatchers.Default`.
4. **Lightweight manual dependency injection** via `di/AppContainer.kt` (`lazy` database and repositories, zero heavy DI frameworks).
5. **Notification Slot & Auto-Hide Rules (`ResolveNotificationSlotsUseCase`)**:
   - Wi-Fi off & Hotspot off → show Wi-Fi icon with today's Wi-Fi total.
   - Wi-Fi on & Hotspot off → show Wi-Fi slot only.
   - Wi-Fi off & Hotspot on → replace Wi-Fi with Hotspot slot + configured metric (`TODAY_TOTAL` default, `SESSION_TOTAL`, or `LIVE_SPEED`).
   - Wi-Fi on & Hotspot on → show both Wi-Fi and Hotspot slots side by side.
   - Status-bar speed icon always displays active Wi-Fi or Mobile speed (drops immediately to `0` when disabled/paused).
   - `showOnlyWhenConnected` hides the notification (`stopForeground(STOP_FOREGROUND_REMOVE)` + `cancel()`) only when `networkKind == NONE && !isHotspotActive`.
6. **Connected Hotspot Device Count (`HotspotMonitor`)**:
   - Source priority (`> 0` only, never fake, never display `(0)`):
     1. `HotspotClientNotificationListener` (opt-in, trusted system packages only, parsed via pure `ParseHotspotClientCountUseCase`).
     2. `TetheringManager.TetheringEventCallback` (safe dynamic `Proxy` handling `equals`/`hashCode`/`toString`, Binder IPC only — zero socket/`ifaddrs`).
     3. Readable `/proc/net/arp` (legacy/permissive devices).
   - Push callback (`setStateChangedListener`) immediately triggers service snapshot & notification refresh when Hotspot state or client count changes.
7. **`SpeedMonitorService`, `ServiceNotificationController` & `SystemEventsReceiver`**:
   - Started post-frame from `MainActivity` with `fromUi = true` (`startService` fallback to `startForegroundService`) to prevent offline cold-start notification flashes; background receivers (`BootReceiver`) use `startForegroundService` (`EXTRA_EXPECT_FOREGROUND = true`).
   - `ServiceNotificationController` centralizes synchronized `promoteToForeground()`, diff-key deduplication, `hide()`, and `invalidate()`.
   - `SystemEventsReceiver` listens (`RECEIVER_NOT_EXPORTED`) for screen on/off, `WIFI_STATE_CHANGED` (distinguishing `DISABLING` vs `DISABLED`), `WIFI_AP_STATE_CHANGED`, and `TETHER_STATE_CHANGED`.
   - `NetworkCallbackMonitor` requires `NET_CAPABILITY_INTERNET`, ignores stale `lostNetwork` handles in `onLost()`, supports `ignoreWifi` on `WIFI_STATE_DISABLED`, and resolves underlying transport for VPN-only callbacks.
   - `TrafficSamplerEngine` guards `lastCounters` with `counterLock`, ignores sub-`150ms` windows (`MIN_SAMPLE_WINDOW_MS`), uses drift-compensated polling, and `TrafficStatsProvider` queries `UID_TETHERING` only when Hotspot is active or trailing.
   - Shared cross-thread service fields (`settings`, `settingsLoaded`, `cachedPersisted`) are `@Volatile`; single status-bar `Bitmap` buffer is recycled on service destruction.
