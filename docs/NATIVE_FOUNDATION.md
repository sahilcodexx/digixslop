# Native Android foundation

This increment adds only a buildable native shell: Gradle setup, one Android application module, adaptive/monochrome launcher assets, a Material 3 theme and a welcome screen with light/dark previews.

The welcome screen identifies itself as a foundation preview. It does not show sample usage statistics, ask for permissions or offer unavailable actions.

## Build

Use JDK 17 and Android SDK platform 36. Set `ANDROID_HOME`, or create an untracked `local.properties` with your SDK path.

```sh
./gradlew assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Minimum supported Android version is API 28. The Gradle wrapper checks the pinned distribution checksum.

## Deferred to later increments

Usage tracking, database, permission flows, application rules, blocking service, focus timer, analytics navigation and backup/export are not part of this branch yet. No application data is stored, and no special Android access is requested.

## Review status

This source includes preview composables, but rendered visual review and installation/device tests have not been performed for this increment. Compilation does not establish visual approval or compatibility with a physical device.

Build verification: `assembleDebug` passed for this standalone foundation on 28 November 2026. This checks the smaller source set independently of the full local preview. No new device, screenshot or feature-test results are claimed.
