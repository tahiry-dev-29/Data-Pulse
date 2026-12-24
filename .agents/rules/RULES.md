# Development Rules — Data Pulse (RULES.md)

1. **Code Purity & File Size:**
   - Every `.kt` file under `app/src/main/` must stay **≤ 350 lines**.
   - Prefer short, cohesive, testable functions.
   - Never hardcode business values inside Composables.
2. **Strict Privacy & Lightweight Footprint:**
   - Zero ad SDKs, zero analytics, zero Firebase, and zero `INTERNET` permission.
   - CSV export exclusively via Android Storage Access Framework (`CreateDocument`).
3. **Design & Accessibility:**
   - **Light-only** in-app theme (minimalist light palette with `Alata` / `Instrument Sans` / `Spline Sans Mono`; dark colors are reserved exclusively for the Android notification shade via `res/values-night/colors.xml`).
   - Minimum `48.dp x 48.dp` touch targets on all interactive controls.
   - Tabular numerals (`tnum`) on all counters and numeric columns.
   - All user-facing strings externalized in `res/values/strings.xml` and `res/values-fr/strings.xml`, using the official **Data Pulse** name everywhere.
4. **TDD, Performance & Memory:**
   - Every new business calculation in `domain/` must include JUnit unit tests.
   - All repository and lifecycle logic must be testable on the JVM (JUnit / Robolectric), including selective counter resets (`Session`, `Mobile`, `Wi-Fi`).
   - Run heavy calculations off the UI thread (`Dispatchers.Default`), start the foreground service post-frame, use `applicationContext` only in system monitors, and recycle the single `Bitmap` buffer in `onDestroy()`.
