# Architecture

One application module, API 28+, compile/target API 36, JVM 17. Kotlin + Compose + Material 3, Navigation Compose, StateFlow, lifecycle-aware collection, Room/KSP and DataStore. Dependencies use the Gradle version catalog.

`UnscrollApplication` is a small application-scoped composition root. `UnscrollViewModel` owns UI state and asynchronous commands. Room and DataStore expose flows. Android usage APIs live in `UsageDataSource`; accessibility detection lives in `BlockingService`. The domain package contains no Android imports.

Hilt initializes the application/activity graph and creates the injected ViewModel. Data dependencies are still managed by application-scoped lazy factories; migrate them to Hilt provider modules and repository interfaces as additional features are introduced. Do not claim full Clean Architecture layering yet: the initial ViewModel accesses platform data and DAOs directly. Keep future features behind repository interfaces as the app grows.

## Usage

Query a one-day lookback for carry-in foreground state, deduplicate and sort events, close a session on app change/pause/screen off, clip to local day bounds, then aggregate by app and local hour. Read seven days on manual refresh/resume. Re-imports replace the same date in a Room transaction; they never increment old totals. A per-ViewModel guard prevents concurrent refreshes. System retention is limited; a no-event day is not proof of zero use. Historical Room data is retained but the present Insights UI queries Android's latest event view; historical fallback and incremental imports remain work.

## Blocking

A user-consented service listens only to window-state changes. It maps stored daily rules into the domain engine, reads actual current-day usage off the main thread and schedules one check at the earliest remaining time boundary. No second-by-second background polling. A non-focusable accessibility overlay provides Home and manage-limit exits. Settings, launcher, keyboard and dialer packages are exempt before rules are evaluated. Overlay is dismissed on transition/service interruption, rule removal or lost usage access at the next evaluation. A separate midnight wake-up reevaluates blocked rules. Revocation handling and OEM behavior still require device validation.

The engine's precedence is: safety exceptions; then every enabled applicable rule independently, in stable type/id order. An allowance bypasses only its explicitly permitting rule, never another rule. The first failing rule supplies the explanation. Shared budgets sum the selected packages. Overnight schedules use the previous day's membership after midnight; end boundaries are exclusive. Start=end means an overnight/full-day window on selected days. Daily counters are supplied per local date rather than reset inside the pure engine.

## Focus

Persist remaining duration, full duration, monotonic anchor, boot count and running state. Rendering reads elapsed realtime; UI coroutines do not increment or decrement authoritative stored time. Pause snapshots remaining time; resume replaces anchor. Same-boot process death is supported. Different-boot detection pauses the session at its last persisted duration for manual recovery. Unsnapshotted pre-reboot elapsed time cannot be recovered precisely. Completion is reconciled while the Focus screen is visible; no exact alarm, background completion notification or focus foreground service is promised.

## Backup

SAF only. Export version 1 JSON or CSV. Validate file size, version, row counts, values and uniqueness before replacing Room data transactionally. Preferences are saved after Room transaction; cross-store atomicity is not guaranteed. Active clocks are stopped on restore. Backups are unencrypted user files. Restore and export currently read/write whole documents; the 10 MB import limit is deliberate.
