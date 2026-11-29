# Verification record

Verified on 27 November 2026 in the cloud workspace. Device and rendered-UI checks remain pending.

## Automated checks

Run:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Domain regressions cover duplicate usage events, carry-in clipping, app switching, overnight schedule boundaries, shared budgets, safety precedence, allowance isolation/expiry, disabled rules, monotonic focus timing, reboot and pause semantics. Final check: **BUILD SUCCESSFUL** (`assembleDebug testDebugUnitTest lintDebug`, 55 seconds on a warm dependency cache). All **18 tests passed**, no failures or errors. Lint: **0 errors, 21 warnings**: 17 dependency/tool version notices, two KTX style suggestions, one redundant SDK/resource condition and one launcher-monochrome detection notice. API 33+ includes a monochrome adaptive icon variant; confirm its appearance on a launcher before distribution. No benchmark or battery measurement is inferred from build time.

The final debug APK signature was verified with `apksigner`. Its compiled manifest was inspected with `aapt`: application ID `com.unscroll.app`, min SDK 28, target SDK 36; usage access and an AndroidX-generated internal receiver permission only. No Internet permission. Installation and launch were not performed because the emulator could not boot.

Actual logs and test/lint reports are preserved in [verification](verification/). A prior build caught stale generated resources after editing during compilation; the final rerun regenerated resources and passed.

## Visual review

An Android emulator and API 35 image were installed. Startup failed because the emulator requires a 6 GB userdata partition plus overhead, exceeding this instance's remaining disk. There is also no `/dev/kvm` acceleration. No emulator screenshots or rendered-screen visual approval are claimed. `docs/screenshots` is reserved for actual captures only.

The implemented Compose source has been reviewed for semantic Material colors, official components, scroll/insets, chart summaries and touch-target-friendly actions. That is not a substitute for rendered review. Light/dark/dynamic colors, large fonts, landscape/tablet behavior, TalkBack and overlay presentation remain unverified.

## Physical-device acceptance checklist

- Fresh install, launch, onboarding; decline permissions; use focus without usage access.
- Grant usage access, return, compare data with known usage. Refresh repeatedly; no accumulating duplicates.
- Revoke usage access while app/service active. No crash or misleading active-enforcement state.
- Create, edit, disable, delete daily limits. Test allowance exhaustion while app remains open and across midnight.
- Review accessibility disclosure; decline, then opt in. Check actual service detection, safe Home exit, Settings, calling, emergency access, keyboards and revocation on OEM devices.
- Test overlapping rules and process/service termination. No duplicate or stuck overlays.
- Start focus, background, kill process, reopen; pause/resume, finish, reboot recovery, wall-clock changes.
- Export JSON and CSV, restore, reject malformed/oversized/version-mismatched backups. Ensure invalid imports do not alter live data.
- Clear history/reset; explain Android reimport separately from local deletion.
- Capture actual screenshots for all main screens in light/dark, with/without permission, and at large font sizes.
- Profile startup, rendering and battery on midrange hardware. No measurements yet.
- Review latest Google Play Accessibility declarations before distribution.

## Full-source integration — 29 November 2026

The remaining local preview source was integrated onto `main` in five commits. `assembleDebug testDebugUnitTest` passed: 18 tests, zero failures or errors. Current build/test reports are in `verification/2026-11-29/`. The earlier lint report above is historical; lint, device and visual checks were not rerun for this source-only upload. No CI pipeline is included, as requested.
