# Data Pulse

**Data Pulse** is a lightweight personal Android utility that monitors live internet speed and daily Mobile/Wi-Fi data usage offline, with no ads and no tracking.

## Key features

- **Persistent two-line live notification:**
  - Line 1: real-time `Down` and `Up` throughput (`B/s` or `b/s`, with `Auto`, `KB`, `MB`, or `GB` display units).
  - Line 2: current `Session`, today's `Mobile`, and today's `Wi-Fi` totals.
  - Quick actions: `Pause` / `Resume` and `Stop`.
- **Dynamic status-bar speed icon:** displays real-time **Download** speed, updates immediately when you change units, and offers a continuous scale slider from **40% to 200%** in 5% steps (default **80%**).
- **Dashboard and daily history:** summary cards for `Session`, `Today`, `This week`, and `This month` (with compact `%` badge and monthly mobile quota bar), plus a daily table (`Date`, `Mobile`, `Wi-Fi`, `Total`) with `30d`, `90d`, and `All` filters, pinned period totals, and CSV export via Android's Storage Access Framework (`CreateDocument`).
- **Configurable session reset and selective counter reset:** reset the session automatically on any network change, only on Wi-Fi/Mobile switches, or manually. Erase any combination of `Session`, `Mobile`, and `Wi-Fi` counters from the reset dialog.
- **Battery, memory, and startup efficiency:**
  - Starts the foreground service after the first Compose frame draws.
  - Runs rollup and state calculations off the UI thread (`Dispatchers.Default`).
  - Uses `applicationContext` inside the network callback monitor.
  - Pauses polling when the screen is off, the device is offline, or the current Wi-Fi SSID is excluded.
  - Batches Room (SQLite) flushes every 60 seconds and reuses a single `Bitmap` buffer recycled on service destruction.
- **Window close confirmation:** pressing Back on the dashboard asks before closing the window while keeping live monitoring active in the notification bar.
- **About screen:** includes version details, changelog, developer links, FAQ, privacy policy, terms of use, and a generated list of open-source licenses.
- **Light minimal theme and zero `INTERNET` permission:** uses a light teal/amber Material 3 palette (dark notification text tokens apply only to the Android notification shade via `res/values-night/colors.xml`), follows system language automatically (English and French), and makes no external network calls.
