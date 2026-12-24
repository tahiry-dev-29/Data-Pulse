---
name: datapulse-tdd-optimization
description: Guides TDD verification, CI alignment, and ultra-low battery/RAM engineering for DataPulse foreground service.
---

# TDD & Battery Optimization Skill

1. Always test boundary cases first: reboot counter reset (`current < previous`), Monday–Sunday calendar week rollover, custom `startingHourOfDay` (`00:00`/`06:00`/`12:00`), byte/bit formatting, and Unicode/French Hotspot notification parsing (including ensuring `10 connected` never matches `0 connected`).
2. Keep Robolectric tests pinned to API 36 (`@Config(sdk = [36])` and `app/src/test/resources/robolectric.properties` `sdk=36`); Robolectric 4.16.1 does not support API 37.
3. Verify `Only when connected` transitions through `ServiceNotificationController`, `SystemEventsReceiver`, and `NetworkCallbackMonitor` (offline, Wi-Fi, Mobile, Hotspot on/off, IMS/no-internet, stale `onLost`).
4. Reuse `Bitmap`/`Canvas` buffers in status-bar rendering, guard `notify()` behind a diff key, throttle `UID_TETHERING` IPC to active/trailing Hotspot, and use drift-compensated polling with `MIN_SAMPLE_WINDOW_MS = 150L`.
5. Pause polling whenever screen is off or network is absent/excluded; batch Room writes every 60 s instead of per-second SQLite transactions.
6. Never use `NetworkInterface.getNetworkInterfaces()` or any socket API (`ifaddrs` fails with `EPERM` without `INTERNET`).
