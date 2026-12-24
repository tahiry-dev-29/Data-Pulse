---
name: datapulse-clean-architecture
description: Enforces strict DDD layering, pure Kotlin domain, manual DI, and 350-line file limit for DataPulse.
---

# Clean Architecture & DDD Skill

1. Always model concepts using ubiquitous domain language (`DailyTraffic`, `SessionStats`, `NetworkKind`, `TrafficPeriodTotals`).
2. Keep `domain/` completely free of Android, Compose, and Room dependencies.
3. Put side-effectful code (`TrafficStats`, `ConnectivityManager`, Room, DataStore) behind domain interfaces in `data/`.
4. Enforce file length <= 350 lines via `python3 scripts/check_architecture.py`.
