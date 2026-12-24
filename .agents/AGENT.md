# Data Pulse — Agent Entry Point (.agents/AGENT.md)

This folder centralizes the engineering rules, architecture invariants, optimization guidelines, and TDD practices for **Data Pulse**.

## Required Reading Before Any Modification

1. `.agents/rules/RULES.md` — Clean Code conventions, file size limits, accessibility, security (Gradle ≥ 9.9.4, zero sockets, zero `INTERNET`), and opt-in Notification Access privacy rules.
2. `.agents/rules/ARCHI.md` — Strict layer boundaries (`feature → domain ← data` + `core`), notification slot rules, Hotspot detection priority, and service lifecycle invariants.
3. `.agents/rules/IDEAS.md` — Future feature ideas compatible with the project scope.
4. `.agents/skills/` — Specialized guides for clean architecture, TDD/CI (API 36 Robolectric pinning), battery/RAM optimization, and UX copywriting.

## Required Verification

- Run `python3 scripts/check_architecture.py` to validate import boundaries and the ≤ 350 lines per Kotlin file limit.
- Verify EN/FR string parity between `app/src/main/res/values/strings.xml` and `app/src/main/res/values-fr/strings.xml`.
- Run `./gradlew :app:testDebugUnitTest --no-daemon` after any modification in `domain/`, `data/`, or `service/`.
- Build with `compile_applet` (and run `./gradlew :app:lintDebug --no-daemon` when touching manifest/resources/permissions).
