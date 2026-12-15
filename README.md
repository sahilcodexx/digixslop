# Unscroll

A native, local-first Android digital wellbeing app built with Kotlin, Jetpack Compose and Material 3. No account, server, ads, analytics SDK, Internet permission or recurring hosting costs.

**Status: functional preview, not the complete product specification.** The attached plan is preserved in [docs/PRODUCT_REQUIREMENTS.md](docs/PRODUCT_REQUIREMENTS.md). The debug APK builds, all 50 unit tests pass. Native feature checks cover isolated data stores, timer controls and widget rendering; see the testing record for exact scope. The shared playful UI was checked on an Android 16 phone with enlarged/bold text enabled; see [testing](docs/TESTING.md) for exact scope. See [roadmap](docs/ROADMAP.md) and [limitations](docs/KNOWN_LIMITATIONS.md) before using or distributing.

## Implemented

- Welcome flow and progressive permission explanations.
- Four primary destinations, navigation restoration, settings and navigation rail on larger screens.
- Usage access integration with real foreground-event estimates, daily/hourly activity, opening/unlock event estimates app details, hourly app charts and recorded-history weekly comparisons. No fictional production data.
- Room persistence with replace-per-day imports to prevent repeat imports from accumulating totals.
- App-first Limits screen: search installed apps, set/edit each app’s time allowance, and manage saved limits. New individual limits default to no automatic reset. Shared allowances and schedules are in the secondary menu.
- Individual or shared app allowances: daily reset or persistent “Until I change it” counters, plus weekday/overnight schedules. Create, edit, pause and remove restrictions with optional accessibility-based enforcement.
- Separate pure Kotlin engine for daily/shared budgets, opening/session limits, schedules, delays, cooldowns and focus precedence. Daily/shared/persistent allowances, schedules and focus restrictions are connected to saved rules and the blocking service. Opening/session/delay/cooldown editors remain future work.
- Custom 5–120 minute focus sessions, serialized pause/resume/end, persisted monotonic timing, background completion reconciliation, explicit pause after reboot and idempotent completed-session history, selected app blocking while running and optional completion reminders.
- Playful pastel design with bundled Manrope typography, flat grouped controls, floating black navigation pill, rounded usage bars and a numeric focus timer. Matching dark mode, optional wallpaper colors, true-black mode and an adjustable daily app-time goal.
- Versioned JSON backup/restore with validation before replacement, CSV usage export, delete history and full reset through Android Storage Access Framework.
- Native Daily usage, Focus time, Top apps and App limits home-screen widgets, matching app colors and bundled typography. Add them from Settings → Home-screen widgets or the launcher widget picker. Usage refresh/Insights, focus start/pause/resume/end, daily top apps and configured limit/setup summaries use real app state.

## Build

Requires JDK 17, Android SDK platform 36, Android build tools and network access to Google Maven/Maven Central. Minimum Android 9 (API 28).

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Open the folder in Android Studio, let Gradle sync, then run the `app` configuration. For command-line builds set `ANDROID_HOME` or create an untracked `local.properties` with `sdk.dir=/path/to/android-sdk`.

`./gradlew assembleRelease` generates an **unsigned** release APK. Configure your own signing securely before distributing; no release credentials or keystores are included. Debug APKs are for evaluation only.

## Permissions

Usage access enables analytics and time budgets. Blocking is separately optional: read the disclosure in Limits, affirm consent, then enable **Unscroll app blocking** in Android Accessibility settings. Disable either permission at any time. Essential settings, calling apps, keyboards and the launcher are exempt. No content retrieval is enabled. Notification reminders are opt-in in Settings; Android 13+ asks for notification permission only when you enable one.

## Product and engineering notes

- [Architecture](docs/ARCHITECTURE.md)
- [Design system](docs/DESIGN_SYSTEM.md)
- [Database](docs/DATABASE_SCHEMA.md)
- [Permissions](docs/PERMISSIONS.md)
- [Privacy](docs/PRIVACY.md)
- [Testing](docs/TESTING.md)
- [Roadmap](docs/ROADMAP.md)
- [Known limitations](docs/KNOWN_LIMITATIONS.md)

Dependencies retain their upstream licenses. Original product specification and original application source live in this repository; the owner has not yet chosen a distribution license.


## Responsiveness builds

Use the `performance` variant for smoothness checks. It is non-debuggable, optimized and resource-shrunk, with the local debug signing key so it can replace the development APK without clearing data. It is a local preview, not a production-signed release.

```sh
./gradlew assemblePerformance
```

The APK is `app/build/outputs/apk/performance/app-performance.apk`. Debug builds keep tooling overhead. Android animation scaling, including disabled animations, is respected.
