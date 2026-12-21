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

## 3 December 2026 — Material 3 Expressive UI

- Built debug app and instrumentation APK; all 18 existing domain tests passed.
- Android lint: no errors. Warnings concern dependency/toolchain updates, obsolete resource qualifiers and KTX suggestions; see the generated report for the current count.
- Installed the debug app with `adb install -r` on the connected Samsung Android 16 phone, retaining app data.
- Visually inspected onboarding, Today without usage permission, Focus, Limits and Settings under the phone's dynamic dark palette and accessibility font preferences. Captures: [Focus and Limits](verification/2026-12-03/material-expressive.png).
- Ran the dependency-free instrumentation runner `com.unscroll.app.test/com.unscroll.app.OverlaySmokeTest`: overlay composition creation/disposal, restored saved-state owner and resumed/destroyed lifecycle assertions passed. This is a composition/lifecycle smoke check, not an enforcement end-to-end test.
- Did not grant usage/accessibility permissions, create limits, change budgets or run destructive data actions. Populated usage charts, live enforcement, tablet layout, maximum font scaling and light/fallback themes remain unverified on-device. Stopped interactive checks when the phone moved to another app.

Reproduce the overlay smoke check after building/installing both APKs:

```sh
adb shell am instrument -w com.unscroll.app.test/com.unscroll.app.OverlaySmokeTest
```

## 3 December 2026 — supplied reference redesign

- Recreated the supplied reference's gray canvas, pink/lilac/sky/periwinkle cards, circular arrows, illustrations and floating circular navigation. Preserved the existing working routes and features.
- Debug APK builds and all 20 unit tests pass, including two new tests for default appearance and readable text contrast on the light/dark card palettes. Android lint: zero errors.
- Checked Today, Focus, Limits and appearance settings on the connected Samsung phone. Applied Light and disabled Wallpaper colors in Unscroll so the reference palette is visible; system font preferences were retained. Usage access was already available; no permission was granted during this pass. No limit rule or focus session was created.
- Reference captures are under `verification/2026-12-03/reference-*.png`. These are app screenshots, not HTML mockups or fabricated usage data.
- Live enforcement, backup/restore, tablet layouts and maximum font scaling were not exercised during this visual pass. Previously saved wallpaper/dark choices remain supported; fresh/default preferences use the supplied light palette.

## 3 December 2026 — cohesive controls and typography pass

- Bundled Google Fonts Manrope (variable weights 400–700) with its OFL license; all 15 type roles now use it, including dialogs and controls. No runtime font download.
- One documented design system now governs cards, controls, state, type and navigation. Removed the dock backplate/reserved footer, stopwatch ring, dotted sliders, outlined segment/link buttons and gradient graph. Explicit zero elevation applies to card/primary-button interaction states as well as resting state.
- Debug build and all 23 unit tests passed. New chart tests cover empty/zero readings, actual relative proportions, negative input and large values. Theme contrast tests continue to pass for both palettes. Android lint: zero errors (23 dependency/toolchain/KTX/resource-qualifier warnings).
- On the connected Android 16 phone: inspected Focus, paused timer, Settings, data actions, weekly charts and the scrolled daily chart. The phone has 115% font scaling and `fontWeightAdjustment=300`; both were preserved. Native selected/disabled states and font fitting were checked at those settings.
- Exercised the focus stepper from 25 down to 5 minutes and asserted that decrease was disabled at the minimum. Selected 25 again, started a new session, paused, resumed and ended it. Ending this test session did not create completed history. Existing goals/rules were not changed. No backup, restore, delete or permission action was performed.
- Floating tabs overlay scroll content; there is no full-width footer surface or pill-shaped backplate. Bottom scroll clearance keeps the final content reachable above them.
- Evidence and test reports: `verification/2026-12-03/cohesive/`.
- Live enforcement, destructive data operations, tablet/landscape layouts and maximum text scaling remain outside this visual pass. The existing Material Expressive preview dependency is unchanged.

## 3 December 2026 — navigation, overlap, chart scales and motion

- Debug APK builds, all 25 unit tests pass, lint reports zero errors (23 existing warnings). Added axis-unit and sub-minute remaining-goal label tests.
- Kept the compact ink navigation pill; restored its selected accent rim. No full-width footer surface was added. Goal hero, action cards and page banners allocate independent space to text, art and actions instead of overlaying them.
- Daily charts now show 00, 06, 12, 18 and 24 with a right-side time scale. Weekly labels remain centered beneath seven bars. Actual zero/future hours remain empty. A positive sub-minute goal remainder displays <1m, not 0m.
- Optional timer, usage-estimate and retention notes are now named expandable About panels. The duplicate daily-goal card was removed; the goal remains visible and editable in the hero. Required permission and destructive-data disclosures remain visible.
- Native Material motion specs now drive card/nav press compression, chart bar entry/update, duration-value changes, disclosure expansion/arrow rotation, navigation color and a one-shot mascot settling motion. No idle animation loops, synthetic readings or timer timing changes.
- On-phone checks: inspected home, daily and weekly charts, compact black navigation and collapsed/expanded About focus sessions. Verified complete axis labels and a clear gap between mascot shoes and hero action. Kept the device's 115%/bold typography settings.
- The phone's animator_duration_scale and transition_animation_scale are both 0.0. Final/reduced-motion states were verified at those settings. No global animation settings were changed; a request to enable 1x for motion preview is pending the user's choice. Temporal choreography is therefore not claimed as visually verified.
- No rules, budgets, timers, data actions or permissions were changed in this pass. Tablet/landscape, maximum font scale and live enforcement were not exercised.
- Captures and test reports: `verification/2026-12-03/motion/`.

## 3 December 2026 — alignment and hover cleanup

- Resumed after the Zeron restart by checking existing source, successful build log and installed UI; did not repeat completed edits/build/install.
- Debug APK built successfully; all 26 unit tests passed and lint reported zero errors (23 existing warnings). Added compact goal-duration coverage for 30m, 3h, 3h 30m and 8h.
- Replaced start-aligned chip internals with the shared centered radio-style pill. Selection uses stronger type and ink fill without a leading checkmark shifting the label. Focus and goal +/- buttons align against the numeric value; units occupy a separate line.
- Goal card uses a compact large duration, aligned controls and 2h/3h/4h quick choices, retaining 30–480 minute adjustments. Navigation uses Home, Leaderboard, Lock and Timer icons with consistent 24 dp bounds; removed the double selected rim.
- App-wide ripple configuration has zero hover alpha, restrained press alpha and retained keyboard-focus feedback. Preference-row press feedback is clipped to the shared small shape; physical card/button elevation remains zero.
- On-phone geometry assertions: focus preset text horizontal centers were within 0.5 px of their controls; focus and goal value/control vertical centers were within 1 px. Goal quick-choice labels were also centered within 1 px. Captures retain the phone's 115% and bold-text accessibility preferences.
- Injected a mouse MOVE and compared the settings-row crop before/after: no pixel change. The before/after screenshots are retained as a bounded check, not a claim about every pointer/device combination.
- No goal, rule, timer, data or phone-setting changes were made while verifying this pass. Tablet/landscape and live enforcement were not repeated. Motion timing remains unverified with the phone's system animations disabled.
- Evidence: `verification/2026-12-03/alignment/`.

## 3 December 2026 — Aro motion reference

- Inspected the user's local Aro app read-only: CSS motion tokens, pop-in and full-screen transitions, lyric-line staggering and interruptible horizontal scrolling. No Aro files were changed and no animation dependency was added.
- Native Material components now share Aro's 340 ms settling curve. Shared card/tab presses contract over 150 ms and release with a restrained 300 ms overshoot. Choice colors animate, focus/goal values slide in the adjustment direction, chart entrances stagger over at most 120 ms, and subsequent chart updates have no stagger delay. Routes use a bounded 10 dp entry; mascots settle once. Layout, palette, type and zero-elevation/hover rules are preserved.
- Debug APK built and installed successfully with app data retained. All 29 unit tests passed; lint reports zero errors and 23 existing warnings. New timing tests sample the actual Compose animation specs to check layout bounds/settling, bounded release overshoot and chart entry/live-update delays.
- Inspected installed Settings and Limits at their final states, including centered goal controls, selected choices and the compact black navigation. The phone changed routes during inspection; further scripted Focus interaction checks were stopped. No goal, rule, session, data or permission changes were made.
- The phone's animator and transition duration scales remain 0.0. Static/reduced-motion states were checked; animated choreography, rapid interaction and frame pacing have not been visually verified on hardware. No phone-wide settings were changed. Tablet/landscape and live enforcement were not repeated.
- Evidence: `verification/2026-12-03/aro-motion/` (captures, timing-test XML, build log and lint report).


## 5 December 2026 — navigation selection, refresh placement and header fade

- Only the selected bottom tab receives a lilac circle; inactive outlined icons sit directly on the black dock. Existing roles, labels, touch targets and press feedback remain.
- Usage refresh moved from the end of the Today app list to the Today/Insights top bar. Its existing refresh action is disabled while busy and shows a progress indicator. The inline error retry remains available.
- The top bar draws a theme-colored scrim fading out over 24 dp of the scroll viewport. Shared screens and app search initially clear the fade; the blocking overlay retains its separate inset.
- Built and installed the APK using the user's AGP 9.2.1 / Gradle 9.5.1 toolchain. All 29 unit tests passed. The initial lint attempt failed on Google Maven DNS resolution; offline lint could not find the new tool dependency. The online retry was cancelled after several minutes downloading lint dependencies; lint did not complete for this pass.
- On the connected Android 16 phone, inspected the active-only dock, top-bar refresh and cards/chart bars fading under the header while scrolled. Invoked refresh from the header. No goal, limit, focus session, phone setting or data action was changed. Cleared the welcome screen to inspect the app; no permission was granted. Further tab checks were limited by concurrent route changes on the phone.
- Tablet/landscape, maximum font scaling, dark-mode appearance and live blocking were not repeated.


## 5 December 2026 — picker spacing, refresh stability and coordinated page motion

- Added 8 dp gaps between installed-app picker rows and gave each row a flat white surface. Search and app selection behavior are unchanged.
- Removed the duplicate dashboard progress line and its layout shift. Refresh feedback remains in the labeled, disabled-while-busy top-bar action; inline error retry remains available. Updated both Today previews for the simplified signature.
- Navigation now crossfades with short directional horizontal slides for entering and exiting pages, with reversed direction on back and direction matching tab order. Header content and dock visibility animate alongside the page. Each root destination retains its own bottom inset so an outgoing scrolled page does not reflow when Settings opens.
- Extended the header fade to 32 dp with eased opacity stops and matching initial clearance.
- Debug APK builds successfully and is installed. All 32 unit tests pass, including three new direction tests for tab order, detail push/back and initial/unknown routes. The offline lint attempt was blocked by missing Kotlin compiler/reflect/stdlib and Play SDK proto tool artifacts, so lint is not claimed to pass.
- Inspected the installed app's final root-page layout. Further scripted picker/navigation checks were curtailed by concurrent phone navigation. No rule, goal, focus session, permission or data operation was performed.
- The device still has animator/transition scales at 0.0; the request to enable normal 1x motion has not been answered. Animated playback, frame pacing, dark/tablet/landscape layouts and picker row geometry were not verified on hardware in this pass. System animation settings were preserved.


## 6 December 2026 — responsiveness, working feature flows and native widgets

- Chart height animation now invalidates its Canvas drawing instead of recomposing the chart legend/layout for every bar/frame. The dock has one moving selection layer in its own composable. Shorter 180/150 ms page/effect timings and 70 ms press feedback replace the longer transitions; the toolbar remains mounted with only its title crossfading. Settings update optimistically while serialized writes persist them. App labels are cached and usage refresh work stays on IO; rapid Activity resumes reuse a recent reading when access is unchanged.
- One mutex-serialized FocusController serves screen, widgets and background reconciliation. Completed history uses a stable session ID, so retrying after a crash between stores does not duplicate history. Restore/reset/history mutations share that lock. Editing an existing app limit preserves its enabled state and choosing an existing app edits its current rule.
- Added Daily usage and Focus time widget providers, launcher metadata, pin actions from Settings, real data refresh, explicit intents and immutable PendingIntents. Native typography/colors are shared with the app. Responsive layouts keep related text grouped and show real hourly bars on tall Usage widgets.
- JSON restore validates all preference fields before the Room replacement begins. Native isolated-store checks cover start/pause/resume/end, reboot handling, completion and retried completion; preferences; rule CRUD; JSON round-trip and rejected malformed restore; CSV quoting; and history/reset preservation. These first native checks passed on the connected Android 16 phone using temporary Room/DataStore/files, without changing the user's records or timer.
- All 39 JVM tests pass. Debug, Android-test and optimized performance APKs build. The performance APK is roughly 3.1 MB versus roughly 66 MB for debug. The full lint run now completes after fetching the previously missing dependencies; report counts are recorded with the final check.
- Initial native widget previews passed at two compact sizes but missed the user's tall layout. Expanded geometry checks exposed compact-footer overflow; the corrected compact sizing and four-size geometry checks subsequently passed on Android. The user then rejected the generic visual design. The final redesign reuses the actual app mascot/flower drawing code, grouped statistics surface, Material icons and arrow action anatomy; this final illustrated design builds and its Material-path checks pass, but its visual/four-size native recheck remains pending because the phone disconnected. Earlier native geometry results are not presented as verification of the final redesign.
- System animator/transition/window scales were 0.0 and were not changed. Animated playback/frame pacing and live permission-dependent blocking were not verified in this pass. Native widget binding/rendering is not a claim of exhaustive launcher/OEM compatibility. The initial implementation was left uncommitted; the user subsequently requested five commits and a push.


## 9 December 2026 — compact widgets, dark cards and two new widget options

- Tall Usage statistics now fit their text/chart instead of stretching an empty reading panel. The illustrated header uses the remaining height; supported RemoteViews spacers keep compact footers anchored. Refresh sits beside the statistics. Empty summary states omit the reading box and use the shared mascot.
- The default dark palette keeps softened blue, pink, lilac and periwinkle feature cards with dark ink, and neutral charcoal reading surfaces. Shared card artwork, arrow actions, focus controls and widget controls use the foreground of their actual surface. Light colors and optional wallpaper/true-black settings remain supported.
- Added Top apps and App limits providers, real daily top-app cache, app icons, rule/setup summaries, launcher registration and pin actions. Top apps links to All apps; limits refresh when saved rules change. Setup states do not claim blocking is enabled without its prerequisites.
- All 41 JVM tests pass, including contrast across grayscale tones, Material icon paths and limit setup/action states. Debug and Android-test packages build. The final FeatureSmokeTest passes on the connected Samsung Android 16 phone: isolated data/timer flows, four registered providers, both widget palettes, narrow/tall sizing, long populated rows, a full-day metric, chart geometry, natural statistics height and 48 dp anchored footer actions. Temporary geometry fixtures are never published as usage readings.
- Visually checked the app's revised dark cards on the phone and restored its original Light selection. System animation scales and permissions were not changed. This pass supersedes the earlier pending check of the illustrated widget layout. The user subsequently reported that their testing worked well.
- An optimized build/lint run passed before the final XML spacing adjustment. The final optimized rebuild attempts were interrupted with exit 143; a completed optimized build/lint of the final tree is not claimed. No additional rebuild was run after the user's request to commit and push. Broader OEM/launcher, maximum font scaling, TalkBack and frame-pacing coverage remain outside this pass.


## 15 December 2026 — selected-app restrictions and connected features

- Added persistent and shared time allowances, weekday/overnight schedules, saved focus app selection, app details/hourly readings, recorded-history weekly comparisons and opt-in allowance/focus notifications. Existing daily rules migrate non-destructively to Room v2. JSON v2 carries new rule/preferences/counter fields; v1 remains readable. Deleting imported history does not reset persistent consumption.
- The user clarified that selecting individual apps must be the primary flow. Limits now opens a searchable installed-app list with Set/Edit limit actions; individual dialogs preselect the app and default to persistent allowances. Saved limits have a separate tab; shared allowances and schedules remain in a secondary menu. Reading installed apps has an explicit loading/error/empty state. Positive sub-minute allowance remainder displays <1m instead of 0m.
- Debug/Android-test APKs build; all 50 JVM tests pass; final debug lint completes with no errors. Tests cover persistent midnight boundaries, shared sums, overnight/DST boundaries, invalid rule/time inputs, remaining labels, per-app editor routing, missing-history comparisons and the existing UI/domain/widget regressions.
- RestrictionSmokeTest passed on the connected Samsung Android 16 device using isolated Room/DataStore/files: v1 migration retains rows, persistent counters survive recreation and edits, pausing/freezing/excluding blocked time and clock rollback preserve consumption, shared accounting works, v1/v2 restore succeeds, invalid restore preserves data and completion callbacks remain once-only. Existing FeatureSmokeTest and OverlaySmokeTest also pass. Explicit testInstrumentationRunner registration keeps all three runners available.
- Visually inspected the installed app list and Instagram's individual time dialog, including off-by-default daily reset, without saving a test rule. The user began testing their own saved limit; subsequent verification did not alter their rules or interrupt that test.
- Optimized builds succeeded for the connected features and app-first flow before the last loading/readability/remaining-label refinements. The last combined optimized rebuild was interrupted with exit 143; the final source is verified by the completed debug/unit/Android-test/lint run. An optimized build of those final presentation refinements is not claimed.
- Full real-app boundary/overlap/OEM enforcement, notification posting after explicit user opt-in, maximum font scaling and frame pacing were not exhaustively tested. Android event retention and delayed inexact alarms remain platform limits. No permission or system animation setting was changed; no commits or push were made.


## 15 December 2026 — compact restriction popup delivered

- Replaced the old full-screen restriction page with a centered Material surface capped at 320 dp, a 32% scrim, grayscale app identity, concise reason and a single row of actions. The underlying app stays visible; the accessibility window still intercepts interaction with the restricted app. Content scrolls when needed.
- Debug/Android-test packages build and all 51 JVM tests pass. Overlay composition/lifecycle instrumentation passes. After instrumentation, reinstalling the final debug package restored the existing accessibility binding; no permission setting was changed.
- Reopened the user's already-exhausted Aro limit on the connected Samsung phone and verified the actual compact popup over Aro. No rule or allowance was edited. Screenshot retained locally at /tmp/unscroll-compact-popup-verified.png rather than publishing the user's media library into the repository.
- Other device sizes, landscape and maximum font scaling were not repeated for this layout. No commit or push was made.

### Launcher package suspension

Run `testDebugUnitTest` for `SuspensionReconcilerTest` and the existing restriction-rule tests. On a dedicated managed test device/profile, grant Unscroll package-access delegation from its owner (or explicitly provision Unscroll as owner), then enable Launcher restrictions in Permission health. Never provision/reset a personal device for this test without explicit consent. Check a disposable third-party app: expired persistent allowance, all shared-budget members, daily midnight rollover, schedule end, focus stop, disabled/deleted rules, increased allowance, reset/restore, and turning suspension off. Verify `ApplicationInfo.FLAG_SUSPENDED`/`PackageManager.isPackageSuspended`, blocked launch and the installed launcher's actual appearance. Repeat on AOSP and OEM launchers and each supported OS; record presentation separately from system suspension. Also test denied capability, pre-existing external suspension, protected-package rejection, process death/boot, failed release and delegation removal/regrant. Release Unscroll's suspensions before removing its authority or test data. Managed-device behavior has not yet been verified on the personal connected phone.

For the Shizuku path, use `SuspensionCommandTest` as well. On a test phone start the official Shizuku helper, authorize Unscroll through its own request UI, then enable launcher suspension. Repeat the same rule/recovery cases and verify actual launcher behavior. Denial, helper stop/restart, ADB reboot, root/shell mode changes and attempts to switch backend with pending suspensions must retain truthful status and recovery. Do not run a second shell-based freezer on the same target. A command-level fixture check may suspend only the instrumentation APK, with an unsuspend in `finally`; this does not establish end-to-end Shizuku authorization or launcher visual coverage.

Verified on 2026-12-15: `assembleDebug testDebugUnitTest lintDebug --offline --max-workers=1` succeeded, with 62 passing tests and lint reporting 0 errors/52 warnings. The connected Android phone successfully suspended and unsuspended only `com.unscroll.app.test`; its native `suspended` state was verified and restored. The updated debug app was installed and launched; the existing accessibility blocker rebound successfully. The official Shizuku helper is not installed in the personal profile, so UserService authorization and real launcher icon rendering remain unverified pending explicit helper setup. No personal app was suspended and no management role was provisioned.

### First-launch onboarding — 2026-12-19

Replaced the single welcome page with four onboarding steps (welcome, real usage access, optional accessibility blocking, privacy). Permission steps recheck on resume and can be skipped; blocking setup shows disclosure before opening Android Settings. Build, the existing 62 unit tests and lint passed (0 lint errors, 52 warnings). A final presentation-only footer adjustment was rebuilt successfully. Installed the debug preview on the connected phone and visually inspected the first onboarding page. Further automated taps stopped because Unscroll was no longer foreground; no permission settings were opened and no grants were changed. Returning from Settings, all page transitions, large-font variants and frame pacing still need dedicated device coverage.

### Onboarding spacing and travelling contour pulse

Built and installed the revised debug preview. All 64 unit tests passed; lint passed. New contour tests verify adjacent-ring handoff, opacity bounds and the wrap from the final ring back to the first. Two phone captures confirm changing pixels in the contour area; the first page was visually inspected for typography, grouping and footer clearance. This is not a frame-pacing benchmark or a full large-font/permission-return matrix.

### Onboarding shape and color variety

Updated four scene-specific native Material shape pairs and semantic container/color pairings. Ring opacity now ranges from 16% to 68%, with tint derived from the scene fill. Build, all 64 tests and lint passed; the updated debug APK was installed. Captured and inspected welcome, usage and blocking on the phone. The walkthrough stopped when Unscroll was no longer foreground, before privacy could be visually inspected; no further taps were sent. No permission grants or onboarding completion were triggered by the check.

### Onboarding copy and canonical silhouettes

Removed the white text panel and replaced its technical statements with two native Material ListItems with leading icons and supporting text. Headings and descriptions are shorter; full accessibility disclosure remains before setup. Scene artwork now uses canonical Material Flower/Cookie6/Cookie4/Cookie9 paths without morph distortion. Build, 64 unit tests and lint passed. Installed the update and inspected the first three scenes on the phone, leaving the blocking introduction open. Navigation used only Skip; no grants were changed. Phone configuration is font scale 1.15 and font-weight adjustment 300; these accessibility settings were preserved. Privacy, dark mode and a wider font/device matrix were not repeated.

## 2026-12-20: habits and essential-app protection

- Offline `assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug` passed: 68 unit tests, zero failures/errors, zero lint errors. Tests include midnight/wake-up boundaries, daylight saving, boot-bound break deadlines, cooldowns and incomplete-week comparisons.
- Debug APK installed on the connected Samsung SM-M346B. `HabitSmokeTest` passed with isolated preferences: saved settings and grants, duplicate break prevention, expiry, cooldown, reboot, per-visit pause state, reset and native tile registration. No user limits, timer or permissions were modified by the test.
- `HabitUiSmokeTest` rendered the real Habits composable in light and dark themes using temporary activity content. Screenshots were reviewed at the phone’s existing enlarged/bold font settings. This caught and removed low-contrast tinted controls and excess setup text. Saved appearance and the unfinished welcome flow were preserved.
- Accessibility was disabled on the phone. Live opening-pause/bedtime overlays, reminder delivery timing, tile taps and privileged launcher release/reapply still need an interactive check with the relevant access enabled. Native suspension behavior continues to depend on the existing backend and launcher support.
- Feature details and defaults: [HABITS.md](HABITS.md). No dependencies or build versions changed.
