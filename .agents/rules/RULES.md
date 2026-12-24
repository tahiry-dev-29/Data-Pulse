# Development Rules — Data Pulse (RULES.md)

1. **Code Purity & File Size:**
   - Every `.kt` file under `app/src/main/` must stay **≤ 350 lines**.
   - Prefer short, cohesive, testable functions.
   - Never hardcode business values inside Composables.
2. **Strict Privacy, Zero Sockets & Lightweight Footprint:**
   - Zero ad SDKs, zero analytics, zero Firebase, and **zero `INTERNET` permission**.
   - **Never** call socket-based APIs (`NetworkInterface.getNetworkInterfaces()`, `java.net.*`, `ifaddrs`) in `app/src/main/` — they fail with `EPERM` without `INTERNET`.
   - `BIND_NOTIFICATION_LISTENER_SERVICE` (`HotspotClientNotificationListener`) is strictly **opt-in**, restricted by a trusted system-package allowlist + Hotspot keyword check, keeps only an in-memory `Int?` count (text discarded immediately), and never inspects, logs, or stores personal notifications.
   - Never fabricate connected Hotspot device counts or display `(0)` — show `(1)`, `(2)`, etc. only when a real source reports `> 0`.
   - CSV export exclusively via Android Storage Access Framework (`CreateDocument`).
3. **Design, Notification & Accessibility:**
   - **Light-only** in-app theme (minimalist light palette with `Alata` / `Instrument Sans` / `Spline Sans Mono`; dark colors are reserved exclusively for the Android notification shade via `res/values-night/colors.xml`).
   - Minimum `48.dp x 48.dp` touch targets on all interactive controls.
   - Tabular numerals (`tnum`) on all counters and numeric columns.
   - Status-bar speed icon scale is calibrated to **`40%–120%`** (default **`100%`**) using bundled `Spline Sans Mono` bold digits and `Instrument Sans` bold unit.
   - Day reset dialog exposes **`00:00`**, **`06:00`**, and **`12:00`** only.
   - Default refresh interval is **`1_000L` (1 s)**.
   - All user-facing strings externalized with **100% EN/FR parity** in `res/values/strings.xml` and `res/values-fr/strings.xml`, using the official **Data Pulse** name everywhere.
4. **TDD, CI & Build Security:**
   - Every new business calculation in `domain/` must include JUnit unit tests (including Unicode/accented French boundary cases for parsers).
   - Pin **every** Robolectric test class with `@Config(sdk = [36])` and keep `app/src/test/resources/robolectric.properties` at `sdk=36` (Robolectric 4.16.1 does not support API 37).
   - Keep Gradle Wrapper pinned to **`>= 9.9.4`** to mitigate the 12 published Gradle 9.3.1 security advisories.
   - Run heavy calculations off the UI thread (`Dispatchers.Default`), start the foreground service post-frame, use `applicationContext` only in system monitors, and recycle the single `Bitmap` buffer in `onDestroy()`.
