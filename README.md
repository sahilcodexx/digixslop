# Unscroll

A native, local-first Android digital wellbeing app built with Kotlin, Jetpack Compose and Material 3. No account, server, ads, analytics SDK, Internet permission or recurring hosting costs.

**Status: functional preview, not the complete product specification.** The attached plan is preserved in [docs/PRODUCT_REQUIREMENTS.md](docs/PRODUCT_REQUIREMENTS.md). The debug APK builds, all 32 unit tests pass. The current lint check is blocked by uncached tool dependencies; see the testing record for details. The shared playful UI was checked on an Android 16 phone with enlarged/bold text enabled; see [testing](docs/TESTING.md) for exact scope. See [roadmap](docs/ROADMAP.md) and [limitations](docs/KNOWN_LIMITATIONS.md) before using or distributing.

## Implemented

- Welcome flow and progressive permission explanations.
- Four primary destinations, navigation restoration, settings and navigation rail on larger screens.
- Usage access integration with real foreground-event estimates, daily/hourly activity, opening/unlock event estimates and seven-day insights. No fictional production data.
- Room persistence with replace-per-day imports to prevent repeat imports from accumulating totals.
- Per-app daily limits: select installed launcher apps, create/edit/toggle/remove rules, optional accessibility-based enforcement and local-midnight reset.
- Separate pure Kotlin engine for daily/shared budgets, opening/session limits, schedules, delays, cooldowns and focus precedence. Only daily app-time rules are connected to the production UI/service in this preview.
- Custom 5–120 minute focus sessions, monotonic timing, pause/resume, process-death persistence, explicit recovery after reboot and completed-session history.
- Playful pastel design with bundled Manrope typography, flat grouped controls, floating black navigation pill, rounded usage bars and a numeric focus timer. Matching dark mode, optional wallpaper colors, true-black mode and an adjustable daily app-time goal.
- Versioned JSON backup/restore, CSV usage export, delete history and full reset through Android Storage Access Framework.

## Build

Requires JDK 17, Android SDK platform 36, Android build tools and network access to Google Maven/Maven Central. Minimum Android 9 (API 28).

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Open the folder in Android Studio, let Gradle sync, then run the `app` configuration. For command-line builds set `ANDROID_HOME` or create an untracked `local.properties` with `sdk.dir=/path/to/android-sdk`.

`./gradlew assembleRelease` generates an **unsigned** release APK. Configure your own signing securely before distributing; no release credentials or keystores are included. Debug APKs are for evaluation only.

## Permissions

Usage access enables analytics and daily budgets. Blocking is separately optional: read the disclosure in Limits, affirm consent, then enable **Unscroll app blocking** in Android Accessibility settings. Disable either permission at any time. Essential settings, calling apps, keyboards and the launcher are exempt. No content retrieval is enabled.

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
