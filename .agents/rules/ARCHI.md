# Architecture — Data Pulse (ARCHI.md)

## Allowed Dependency Graph

```text
feature  -->  domain  <--  data
   |            ^
   v            |
core (designsystem / locale / notification / util)
```

## CI-Enforced Invariants

1. **`domain/` is 100% pure Kotlin**: zero imports from `android.*`, `androidx.*`, or Room.
2. **`core/` never depends on `feature/` or `data/`**.
3. **ViewModels never touch `RoomDatabase` or DAOs directly**: they only use ports from `domain/repository/`, with heavy computations offloaded to `Dispatchers.Default`.
4. **Lightweight manual dependency injection** via `di/AppContainer.kt` (`lazy` database and repositories, zero heavy DI frameworks).
5. **`SpeedMonitorService` lifecycle**:
   - Started after the first Compose frame renders for instant app launch.
   - Pauses immediately on `ACTION_SCREEN_OFF`, network loss, or an excluded SSID.
   - Automatic session reset on **Wi-Fi ↔ Mobile** switches (after flushing pending deltas), or per the configured `SessionResetPolicy`.
   - Diff key includes `downBytesPerSec` and `upBytesPerSec` separately, plus forced refresh on every settings change (units, throughput display, icon scale).
   - Atomic selective reset (`Session`, `Mobile`, `Wi-Fi`) with automatic pruning of empty days in Room.
   - Network monitor backed by `applicationContext` only, and a single status-bar `Bitmap` buffer recycled on service destruction (`AtomicBoolean`).
