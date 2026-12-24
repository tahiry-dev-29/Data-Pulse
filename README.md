# Data Pulse

![Version](https://img.shields.io/badge/version-0.1.0-0D9488)
![Platform](https://img.shields.io/badge/platform-Android%207.0%2B%20(API%2024--37)-3DDC84)
![Kotlin](https://img.shields.io/badge/kotlin-2.4.21-7F52FF)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4)
![Privacy](https://img.shields.io/badge/INTERNET%20permission-none-111827)

**Data Pulse** is an offline-first Android utility that monitors live download and upload speeds alongside daily Mobile and Wi-Fi data usage. It reads local OS traffic counters (`TrafficStats`), requires no `INTERNET` permission, and contains no ads, analytics, or tracking SDKs.

> For a concise product overview, see [ABOUT.md](ABOUT.md).

## Key Features

- **Real-time persistent notification** — Two-line custom notification showing live `Down` and `Up` rates (`B/s` or `b/s`, with `Auto`, `KB`, `MB`, or `GB` display units) and `Session`, today's `Mobile`, and today's `Wi-Fi` totals, with `Pause` / `Resume` and `Stop` actions.
- **Dynamic status-bar speed icon** — Renders live **Download** speed into a monochrome bitmap icon with an adjustable scale slider (`40%`–`200%`, step `5%`, default `80%`).
- **Dashboard & daily history** — Live speed sparkline, summary cards (`Session`, `Today`, `This week`, `This month`) with optional monthly mobile quota progress bar and 80% alert, and a filterable history table (`30d`, `90d`, `All`) with pinned period summaries.
- **Selective reset & session policies** — Automatically reset the session on any network change, only on Wi-Fi/Mobile switches, or manually. Erase any combination of `Session`, `Mobile`, and `Wi-Fi` counters from the confirmation dialog.
- **CSV export** — Exports full daily history (`date`, RX/TX Mobile, RX/TX Wi-Fi, totals) via Android's Storage Access Framework (`CreateDocument`).
- **Quick summary dialog** — Optional compact overlay launched from the notification tap action (`Open app`, `Quick summary`, or `Pause / Resume`).
- **Battery & memory efficiency** — Post-frame service launch, polling paused when screen is off/offline/SSID excluded, 60-second batched Room flushes, single reused `Bitmap` buffer recycled on service destroy, and rollups computed on `Dispatchers.Default`.
- **About & transparency** — Displays version info, changelog, developer links, FAQ, privacy policy, terms of use, and a Gradle-generated list of runtime open-source licenses (`open_source_licenses.json`).
- **Bilingual UI** — Follows the system locale automatically (English and French).

## Permissions

Data Pulse declares only minimal permissions in [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml):

| Permission | Purpose |
| --- | --- |
| `ACCESS_NETWORK_STATE` | Detect connectivity state and Wi-Fi/Mobile transitions |
| `ACCESS_WIFI_STATE` | Match excluded Wi-Fi SSIDs |
| `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE` | Keep live monitoring active |
| `POST_NOTIFICATIONS` | Display the live speed notification (runtime prompt on Android 13+) |
| `RECEIVE_BOOT_COMPLETED` | Optional auto-start after device reboot |

`INTERNET` is intentionally omitted.

## Technology Stack

Versions are managed centrally in [`gradle/libs.versions.toml`](gradle/libs.versions.toml) and [`app/build.gradle.kts`](app/build.gradle.kts):

| Category | Technology | Version |
| --- | --- | --- |
| Language | Kotlin | `2.4.21` |
| Build system | Android Gradle Plugin (Kotlin DSL) | `9.1.1` |
| Code generation | KSP | `2.3.14` |
| SDK range | `minSdk 24` · `compileSdk 37` · `targetSdk 37` | — |
| UI | Jetpack Compose BOM + Material 3 | `2026.06.01` |
| Lifecycle & Activity | `lifecycle-*` · `activity-compose` | `2.8.7` · `1.10.1` |
| Async | Kotlin Coroutines (`core`, `android`) | `1.10.2` |
| Local database | Room (`runtime`, `ktx`, `compiler`) | `2.7.0` |
| Preferences | Jetpack DataStore Preferences | `1.1.7` |
| Typography | Bundled `Alata`, `Instrument Sans`, `Spline Sans Mono` | — |
| Testing | JUnit 4 · Robolectric · Compose UI Test · Coroutines Test | `4.13.2` · `4.16.1` |

## Project Architecture

Data Pulse follows Clean Architecture / DDD with strict one-way layer boundaries enforced by CI:

```text
feature  -->  domain  <--  data
   |            ^
   v            |
core (designsystem / locale / notification / util)
```

Key architectural invariants documented in [`.agents/rules/ARCHI.md`](.agents/rules/ARCHI.md):

1. **`domain/` is pure Kotlin** — zero `android.*`, `androidx.*`, Room, `data/`, `core/`, `feature/`, or `service/` imports.
2. **`core/` never depends on `feature/` or `data/`**.
3. **ViewModels never access `RoomDatabase` or DAOs directly** — they consume repository ports from `domain/repository/` and offload work to `Dispatchers.Default`.
4. **Lightweight manual DI** — lazy singletons wired in `di/AppContainer.kt` without a heavy DI framework.
5. **Foreground service discipline** — `SpeedMonitorService` starts after the first Compose frame, pauses on screen-off/offline/excluded SSID, batches writes every 60 seconds, guards notifications behind a diff key, and recycles its status-bar `Bitmap` buffer on destruction.

## Project Structure

```text
.
├── .agents/                          # Engineering rules, architecture invariants, and skills
│   ├── AGENT.md
│   ├── rules/
│   │   ├── ARCHI.md
│   │   ├── IDEAS.md
│   │   └── RULES.md
│   └── skills/
├── .github/workflows/ci.yml          # GitHub Actions verification pipeline
├── ABOUT.md                          # Product summary
├── scripts/check_architecture.py     # Layer boundary & <= 350-line file check
└── app/src/
    ├── main/
    │   ├── AndroidManifest.xml
    │   ├── java/com/example/
    │   │   ├── DataPulseApp.kt       # Application entry point
    │   │   ├── MainActivity.kt       # Edge-to-edge Compose host & SAF CSV export
    │   │   ├── core/                 # Design system, locale, notification builder, utilities
    │   │   ├── data/                 # Room DB/DAO, TrafficStats, NetworkCallback, DataStore
    │   │   ├── di/                   # Manual dependency container
    │   │   ├── domain/               # Pure Kotlin models, repository ports, use cases
    │   │   ├── feature/              # dashboard/, settings/, about/, dialog/
    │   │   └── service/              # SpeedMonitorService, coordinator, sampler, BootReceiver
    │   └── res/                      # Strings (EN/FR), fonts, drawables, notification layout
    └── test/                         # Unit, domain, Robolectric, and Compose tests
```

## Getting Started

### Prerequisites

- Android Studio (latest stable compatible with AGP `9.1.1`) or command-line Android SDK with API 37
- JDK 21 (matches CI configuration; bytecode targets Java 11)
- Python 3 (for the architecture verification script)

### Build & Run

1. Clone the repository:

   ```bash
   git clone https://github.com/tahiry-dev-29/data-pulse.git
   cd data-pulse
   ```

2. Run architecture checks and tests:

   ```bash
   python3 scripts/check_architecture.py
   ./gradlew :app:testDebugUnitTest --no-daemon
   ```

3. Build the debug APK:

   ```bash
   ./gradlew :app:assembleDebug
   ```

4. Open the project in Android Studio and deploy to an Android 7.0+ (`API 24+`) device or emulator.

> No API keys or `.env` configuration are required because Data Pulse operates entirely offline.

## Development Workflow

GitHub Actions ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) runs three verification steps on pushes and pull requests to `main`:

1. `python3 scripts/check_architecture.py` — validates dependency boundaries and the 350-line Kotlin file limit.
2. `./gradlew :app:testDebugUnitTest --no-daemon` — runs JUnit and Robolectric test suites.
3. `./gradlew :app:lintDebug --no-daemon` — runs Android Lint.

Before making changes, review [`.agents/AGENT.md`](.agents/AGENT.md), [`.agents/rules/RULES.md`](.agents/rules/RULES.md), and [`.agents/rules/ARCHI.md`](.agents/rules/ARCHI.md).

## Coding Standards

- Keep every Kotlin file in `app/src/main/java/com/example/` at **350 lines or fewer**.
- Keep `domain/` free of Android and framework dependencies; place side effects behind `domain/repository/` interfaces in `data/`.
- Maintain the light-only in-app Material 3 theme (dark colors are scoped exclusively to Android notification resources in `res/values-night/colors.xml`).
- Reserve at least `48.dp x 48.dp` touch targets for all interactive controls and apply tabular numerals (`tnum`) to numeric counters and table columns.
- Externalize all user-facing strings in both `app/src/main/res/values/strings.xml` and `app/src/main/res/values-fr/strings.xml`, following [`.agents/skills/better-writing/SKILL.md`](.agents/skills/better-writing/SKILL.md).
- Keep the app ad-free, analytics-free, and free of the `INTERNET` permission.

## Testing

Tests run locally on the JVM without an emulator:

- **Domain unit tests** (`app/src/test/java/com/example/domain/DomainUseCasesTest.kt`) — speed delta calculation, counter reset handling after reboot, logical day rollover with custom `startingHourOfDay`, Monday–Sunday calendar week vs. rolling 7-day totals, byte/bit and fixed unit formatting, CSV generation, and session reset policies.
- **Database & coordinator tests** (`app/src/test/java/com/example/ExampleRobolectricTest.kt`) — in-memory Room persistence, delta merging, selective counter clearing with empty-day pruning, and session reset on network switch.
- **About screen UI tests** (`app/src/test/java/com/example/feature/about/AboutScreenTest.kt`) — version badge rendering, external link and email intents, error handling when target apps are unavailable, and URL scheme validation.

Run all unit and Robolectric tests:

```bash
./gradlew :app:testDebugUnitTest --no-daemon
```

## Contributing

1. Check [`.agents/rules/IDEAS.md`](.agents/rules/IDEAS.md) for planned improvements or open an issue describing your change.
2. Follow the layer rules and TDD guidelines in [`.agents/skills/`](.agents/skills/).
3. Add unit or Robolectric tests for any changes in `domain/`, `data/`, `service/`, or user-facing dialogs/screens.
4. Confirm all checks pass before opening a pull request:
   - `python3 scripts/check_architecture.py`
   - `./gradlew :app:testDebugUnitTest --no-daemon`
   - `./gradlew :app:lintDebug --no-daemon`

## License

No `LICENSE` file is currently included in this repository.  
© 2026 **RANDRIAMALALA Tahirinirina Kevin**. All rights reserved.

Third-party runtime dependencies and their licenses are generated automatically at build time by the `generateOpenSourceLicenses` Gradle task and displayed inside **Settings → About → Open-source licenses**.
