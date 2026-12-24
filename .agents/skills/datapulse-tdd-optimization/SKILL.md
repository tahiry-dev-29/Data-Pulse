---
name: datapulse-tdd-optimization
description: Guides TDD verification and ultra-low battery/RAM engineering for DataPulse foreground service.
---

# TDD & Battery Optimization Skill

1. Always test boundary cases first: reboot counter reset (`current < previous`), Monday–Sunday calendar week rollover, custom `startingHourOfDay` shifts, and byte/bit formatting.
2. Reuse `Bitmap`/`Canvas` buffers in status-bar rendering and guard `notify()` behind a state key check.
3. Pause 1 s polling whenever screen is off or network is absent/excluded.
4. Batch Room writes every 60 s instead of per-second SQLite transactions.
