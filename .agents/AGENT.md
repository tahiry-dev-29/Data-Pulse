# Data Pulse — Agent Entry Point (.agents/AGENT.md)

This folder centralizes the engineering rules, architecture invariants, optimization guidelines, and TDD practices for **Data Pulse**.

## Required Reading Before Any Modification

1. `.agents/rules/RULES.md` — Clean Code conventions, file size limits, accessibility, security, and zero-tracking policy.
2. `.agents/rules/ARCHI.md` — Strict layer boundaries (`feature → domain ← data` + `core`) and service lifecycle invariants.
3. `.agents/rules/IDEAS.md` — Future feature ideas compatible with the project scope.
4. `.agents/skills/` — Specialized guides for clean architecture, TDD, battery/RAM optimization, and UX copywriting.

## Required Verification

- Run `python3 scripts/check_architecture.py` to validate import boundaries and the ≤ 350 lines per Kotlin file limit.
- Run `./gradlew :app:testDebugUnitTest --no-daemon` after any modification in `domain/`, `data/`, or `service/`.
