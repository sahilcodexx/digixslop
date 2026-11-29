# Unscroll — Complete Android Digital Wellbeing App Plan

> Product specification, Material Design requirements, engineering architecture, development roadmap, acceptance criteria and master prompt for an AI coding agent.

**Project name:** Unscroll (working name)  
**Platform:** Native Android  
**Language:** Kotlin  
**UI:** Jetpack Compose, Material Design 3 and Material 3 Expressive where stable and appropriate  
**Business constraint:** No mandatory paid hosting or recurring infrastructure expense.  
**Document status:** Proposed specification, not an implemented or tested application.

---

## Part 1 — Product plan

### 1. Product vision

Build a premium, privacy-first digital wellbeing application that helps people understand their phone usage, interrupt unconscious scrolling, reduce distractions and develop healthier digital habits. It should be a genuine everyday consumer product, not a tutorial or a generic screen-time dashboard.

Reference products: ScreenZen, Opal, StayFree, AppBlock and Android Digital Wellbeing. Study their interaction patterns without copying proprietary assets, branding or layouts.

Target users include students, professionals, people who struggle with excessive social media usage, and anyone who wants more intentional phone use.

Core differentiators:

- A polished, expressive, truly native Material 3 experience.
- Intentional pauses before opening distracting apps.
- Shared time budgets across groups of apps, not just individual limits.
- Flexible focus sessions, schedules and understandable analytics.
- Local-first storage, optional permissions and transparent limitations.
- No mandatory login, subscriptions, advertising, cloud database or paid AI API.

Success means users can understand their daily habits quickly, configure a restriction without confusion, and complete a focus session with confidence. Measure product outcomes with local, user-visible statistics; do not introduce remote tracking merely to measure engagement.

### 2. Product scope and cost

| Area | Proposed decision |
|---|---|
| App name | Unscroll, changeable later |
| Platform | Native Android |
| Minimum SDK | API 28 proposed; verify compatibility before implementation |
| Target SDK | Latest appropriate stable SDK; verify current distribution policy |
| Architecture | MVVM, unidirectional data flow, pragmatic Clean Architecture |
| Local storage | Room and DataStore |
| Account | Not required for core features |
| Backend | None required |
| Internet | Not required for core features |
| Monthly hosting | ₹0 for the proposed local architecture |
| Distribution | Signed APK / GitHub Releases initially; Google Play optional |

There may still be one-time distribution fees, device-testing costs or costs for optional cloud features. No budget is assumed for those extras. Do not enable paid cloud infrastructure by default.

### 3. Design philosophy — non-negotiable

**UI and UX are first-class requirements. Visual quality is not a final polish task. Design and review every feature as part of implementation.**

The app must not look like a website inside an APK, a generic AI-generated dashboard, a collection of randomly styled cards or a copied competitor interface. Use the official Material Design system as the primary source of truth for all applicable foundations, styles, components, motion, layout, accessibility and interaction guidance.

Official design references:

- https://m3.material.io/
- https://m3.material.io/foundations
- https://m3.material.io/styles
- https://m3.material.io/components
- https://developer.android.com/develop/ui/compose/designsystems/material3
- https://developer.android.com/jetpack/androidx/releases/compose-material3
- https://developer.android.com/develop/ui/compose

#### Visual identity

Use a calm, minimal and expressive design with a refined sage-green fallback accent, neutral tonal surfaces, expressive Material shapes, system light/dark modes, optional true-black mode and wallpaper-derived dynamic colors on supported Android versions. These are proposed creative choices, not fixed user requirements.

| Design area | Requirement |
|---|---|
| Colors | Semantic Material color roles; primary/secondary/tertiary containers; surface hierarchy; accessible success, warning and error states |
| Typography | Official Material type scale; legible numerical statistics; clear hierarchy |
| Shapes | Centralized shape system and consistent component-specific corner radii |
| Spacing | Consistent spacing tokens; intentional whitespace; no arbitrary padding |
| Elevation | Material tonal elevation; avoid excessive shadows |
| Motion | Meaningful transitions, expressive motion and feedback; avoid distracting animation |
| Icons | Consistent Material iconography; meaningful descriptions |
| States | Pressed, focused, selected, disabled, loading, empty and error states |
| Accessibility | Contrast, touch targets, TalkBack semantics, font scaling, reduced motion where applicable |
| Adaptivity | Compact, medium and expanded layouts; landscape and tablets; edge-to-edge and insets |

Prefer official components: Scaffold, Surface, MaterialTheme, NavigationBar, NavigationRail, adaptive navigation, TopAppBar, LargeTopAppBar, Card variants, Button variants, FABs, chips, segmented buttons, lists, switches, checkboxes, radio buttons, sliders, progress indicators, search, text fields, modal bottom sheets, dialogs, menus, snackbars, date/time pickers, tooltips, tabs and dividers. Use newer Expressive components only when supported and useful. **Apply the entire relevant design system; do not force every available component into the app.**

### 4. Navigation and screen concepts

Four primary destinations: **Today**, **Insights**, **Limits**, **Focus**. Settings are accessible through the top app bar. Use adaptive navigation for larger screens and preserve navigation state and scroll position.

#### Today — dashboard

```text
Unscroll                                      Settings
Friday, 27 November

Today's screen time
3h 42m                        18% less than yesterday
[ Hourly usage chart ]

48 phone unlocks               1h 20m focus time

Most used apps                               See all
Instagram             1h 12m   [progress]
YouTube                 54m   [progress]
WhatsApp                38m   [progress]

[ Start focus session ]

Today       Insights       Limits       Focus
```

The figures above are illustrative only. Production screens must display real data, with clear handling of incomplete or unavailable statistics.

#### Insights

Date range selector, average daily screen time, comparison with the previous period, accessible bar/line charts, hourly heatmap, category breakdown, app rankings and short deterministic insights such as peak usage hours. Allow drill-down into individual apps.

#### Limits

Active rules, remaining time, next schedule, grouped app budgets and quick creation. Use Material lists, filter chips, switches, a rule editor, an app picker, time/date pickers and sheets as appropriate. Explain when rules overlap.

#### Intentional pause screen

```text
[ Instagram icon ]
Take a moment.
You've opened Instagram 18 times today.
[ 10-second progress countdown ]
Why are you opening this app?
( ) Reply to a message
( ) Check something specific
( ) Take a short break
( ) Just checking
[ Return to my day ]
[ Continue for 5 minutes ]
```

The countdown and temporary access must be real in the Android implementation. Never shame the user, misrepresent a timer or show a continue option that the configured rule does not permit.

#### Focus

Large readable timer, configurable presets (e.g. 25/50/90 minutes), blocked-app selection, break duration, start/pause/end actions, a session summary and focus history. Make timer state transitions expressive but calm.

### 5. Complete feature inventory

#### A. Screen-time tracking

- Daily, weekly and monthly usage; average daily duration and period comparisons.
- Individual app usage, hourly distribution, foreground sessions and history.
- Estimated app opening counts, longest sessions and device unlock counts where available.
- Application categories and editable custom groups.
- Historical usage import, incremental sync and deduplication.
- Distinguish physical screen-interactive time from summed app foreground durations; mark estimates and unavailable data.

#### B. Analytics and insights

- Daily/weekly/monthly filters, accessible bar/line charts and heatmaps.
- Usage by category, most-used apps, peak distraction hours and nighttime patterns.
- Opening frequency, focus history, goal completion and restriction effectiveness.
- Week-over-week comparison and weekly report.
- Local deterministic statistics and explanatory summaries; no paid AI API.
- Avoid invented metrics such as exact time saved. Label any estimates clearly.

#### C. Application blocking and rules

| Rule | Example |
|---|---|
| Daily duration | Instagram: 30 minutes per day |
| Daily launches | YouTube: five openings per day |
| Schedule | Block games Monday–Friday, 9 AM–5 PM |
| Session duration | 15 minutes per session |
| Opening delay | Pause for 10 seconds before entering an app |
| Shared group budget | 60 minutes across selected social apps |
| Bedtime | Block entertainment after 11 PM |
| Focus restriction | Block selected apps during focus |
| Cooldown | Wait 20 minutes between sessions |
| Strict mode | Voluntary additional friction before ending a restriction |
| Temporary allowance | Permit a short session only if the rule permits it |
| Safety exceptions | Never obstruct emergency functions or permission controls |

Support create, edit, duplicate, enable, disable and delete. Define predictable precedence for overlapping rules. Strict mode must be voluntary and must not prevent disabling permissions or uninstalling the app. Ordinary Android apps cannot guarantee unbreakable blocking.

#### D. Intentional opening

- User-configurable pause durations, real countdown and optional opening reasons.
- Show recent opening count, rule reason and permitted remaining time.
- Return action and optional limited-duration access.
- Prevent duplicate overlays and repeated interruption loops.
- Remove the interruption promptly when no longer applicable.

#### E. Focus and Pomodoro

- Custom durations, reusable presets, short/long breaks and Pomodoro cycles.
- Session labels, selected blocked apps, optional DND integration.
- Start, pause, resume, complete and manually end a session.
- Session persistence and restoration, completion notifications and focus history.
- Daily focus goals and session summaries.

#### F. Goals and challenges

- Daily screen-time goals, shared social media budgets, app-specific goals and daily focus goals.
- Optional seven-day detox, reduced social media usage, morning and bedtime routines.
- Meaningful progress, milestones, streaks and personal records based on actual data.
- No guilt-based messaging or manipulative engagement mechanics.

#### G. Notifications and widgets

- Optional approaching-limit reminders, daily goal reminders, focus completion, scheduled focus reminders and weekly reports.
- Independent notification preferences and appropriate channels.
- Native Jetpack Glance widgets: screen time, shared budget, active focus, daily goal and selected app limits.
- Efficient updates; no unnecessary polling or promises of exact widget refresh timing.

#### H. Privacy and data management

- Data stays on-device by default; no required account, ads or tracking SDKs.
- JSON backup/restore, CSV export, validation and schema versioning.
- Selective history deletion, full reset and configurable retention.
- Use Storage Access Framework; prevent unintended cloud backup of sensitive data.
- Clear privacy information and permission health status.

### 6. Screen inventory (27 screens)

| # | Screen | Purpose |
|---|---|---|
| 1 | Splash | Native Android splash |
| 2 | Welcome | Explain value and privacy |
| 3 | Onboarding | Select goals and initial preferences |
| 4 | Permissions | Explain and request access progressively |
| 5 | Today | Dashboard |
| 6 | Insights | Historical analytics |
| 7 | All applications | Search and filter apps |
| 8 | App details | History and restrictions |
| 9 | Categories | Manage app groups |
| 10 | Limits | Rule list and status |
| 11 | Create/edit limit | Rule type and configuration |
| 12 | Schedule editor | Days and times |
| 13 | App picker | Choose apps or groups |
| 14 | Focus | Timer and presets |
| 15 | Active focus | Session controls |
| 16 | Focus summary | Completed session |
| 17 | Focus history | Previous sessions |
| 18 | Goals | Targets and progress |
| 19 | Challenges | Optional wellbeing challenges |
| 20 | Block screen | Active restriction explanation |
| 21 | Pause screen | Intentional opening |
| 22 | Weekly report | Personalized summary |
| 23 | Settings | Appearance and preferences |
| 24 | Permission health | Current capability and service status |
| 25 | Data management | Export, backup, restore and reset |
| 26 | Privacy | Local data and access explanation |
| 27 | About | Version, licenses and project information |

---

## Part 2 — Engineering plan

### 7. Technology stack

| Technology | Purpose |
|---|---|
| Kotlin | Native Android implementation |
| Jetpack Compose | Declarative native UI |
| Material 3 / Material 3 Expressive | Design system, components and motion |
| Gradle Kotlin DSL / Version Catalog | Build and dependency management |
| Coroutines / StateFlow | Async work and reactive UI state |
| Hilt | Dependency injection |
| Navigation Compose | Navigation and state restoration |
| Room | Local structured persistence |
| DataStore | Settings and preferences |
| UsageStatsManager / UsageEvents | Usage statistics and events |
| AccessibilityService | Optional permitted foreground app detection and blocking |
| PackageManager | App metadata and icons |
| WorkManager | Deferrable aggregation and maintenance |
| Jetpack Glance | Home screen widgets |
| JUnit / Compose UI Testing | Unit and UI tests |

Use compatible stable dependencies. Verify current official SDK and library requirements at implementation time. Avoid gratuitous dependencies, hybrid frameworks and premature multi-module complexity.

### 8. Architecture

```mermaid
flowchart TD
    UI[Compose UI and navigation] --> VM[ViewModels / StateFlow]
    VM --> DOMAIN[Use cases and domain models]
    DOMAIN --> REPO[Repository interfaces]
    REPO --> DATA[Repository implementations]
    DATA --> ROOM[Room]
    DATA --> PREF[DataStore]
    DATA --> USAGE[Android usage APIs]
    SERVICE[Optional AccessibilityService] --> ENGINE[Pure Kotlin rule engine]
    ENGINE --> REPO
    SERVICE --> OVERLAY[Permitted restriction UI]
    WORK[WorkManager / scheduling] --> REPO
    WIDGET[Glance widgets] --> REPO
```

Use immutable UI state, unidirectional data flow, lifecycle-aware collection, platform data sources and independently testable domain logic. Service and UI should share the same rule evaluation logic. Do not couple business logic to composables or Android framework classes unnecessarily.

### 9. Suggested repository structure

```text
Unscroll/
├── app/
│   └── src/
│       ├── main/
│       │   ├── java/com/unscroll/app/
│       │   │   ├── MainActivity.kt
│       │   │   ├── UnscrollApplication.kt
│       │   │   ├── core/
│       │   │   │   ├── designsystem/{theme,components,icons,motion}/
│       │   │   │   ├── navigation/
│       │   │   │   ├── permissions/
│       │   │   │   ├── common/
│       │   │   │   └── util/
│       │   │   ├── data/
│       │   │   │   ├── local/{database,dao,entity}/
│       │   │   │   ├── datastore/
│       │   │   │   ├── datasource/
│       │   │   │   ├── mapper/
│       │   │   │   └── repository/
│       │   │   ├── domain/{model,repository,usecase,engine}/
│       │   │   ├── feature/
│       │   │   │   ├── onboarding/
│       │   │   │   ├── dashboard/
│       │   │   │   ├── insights/
│       │   │   │   ├── appdetails/
│       │   │   │   ├── limits/
│       │   │   │   ├── focus/
│       │   │   │   ├── goals/
│       │   │   │   ├── challenges/
│       │   │   │   ├── blocking/
│       │   │   │   └── settings/
│       │   │   ├── service/{accessibility,monitoring,notifications}/
│       │   │   ├── worker/
│       │   │   ├── widget/
│       │   │   └── di/
│       │   ├── res/
│       │   └── AndroidManifest.xml
│       ├── test/
│       └── androidTest/
├── gradle/libs.versions.toml
├── docs/
├── README.md
├── build.gradle.kts
└── settings.gradle.kts
```

The braces above are shorthand for directories. Begin with one Gradle application module; split modules only when justified.

### 10. Database design

| Table | Key fields |
|---|---|
| installed_apps | package_name, label, category |
| daily_usage | package_name, local_date, duration, launch_count |
| hourly_usage | package_name, hour_bucket, duration |
| usage_sessions | package_name, start_time, end_time |
| daily_device_stats | date, screen_time, unlock_count |
| blocking_rules | id, name, type, enabled, limit, allowance_policy |
| rule_apps | rule_id, package_name |
| rule_schedules | rule_id, days, start_time, end_time |
| block_events | package_name, timestamp, rule_id, action |
| temporary_access | rule_id, package_name, expires_at |
| focus_sessions | id, start_time, duration, status, label |
| focus_presets | id, name, duration, break_duration |
| goals | id, target, metric, period |
| challenges | id, type, progress, start_date, completion |
| daily_summaries | date, totals, completed_goals |

Add appropriate primary keys, unique constraints, indexes, foreign keys and transactions. Define deterministic time-bucket keys, account for time zone/DST transitions, and make usage imports idempotent. Do not double-count overlapping or repeated imports. Use non-destructive migrations. Store theme, onboarding, dynamic color and notification preferences in DataStore.

### 11. Usage tracking engine

- Query Android usage data with user-granted usage access. Do not promise history beyond what the OS retains.
- Reconstruct sessions cautiously from supported events, distinguish screen time from foreground app time and label incomplete estimates.
- Handle duplicate events, interrupted sessions, missing events, device restarts, process death, midnight, time zone changes, DST, package updates, uninstallations, split screen and permission revocation.
- Avoid continuous polling. Aggregate incrementally, use efficient database queries and test reconciliation.

### 12. Rule engine

```mermaid
flowchart TD
    A[Foreground app event] --> B{Essential safety exception?}
    B -->|Yes| C[Allow]
    B -->|No| D[Load applicable rules and session state]
    D --> E{Any active restriction?}
    E -->|No| C
    E -->|Yes| F{Valid temporary allowance for each applicable rule?}
    F -->|Yes| C
    F -->|No| G[Show permitted restriction or pause UI]
    G --> H[Record relevant local event]
```

Proposed precedence: essential safety exceptions first; then active restrictions and their explicitly permitted allowances. When multiple rules apply, a temporary allowance for one must not silently bypass another. Evaluate stricter applicable rules deterministically and explain the reason to the user. Test midnight-crossing schedules, daily resets, focus state, cooldown, permission changes, rule updates and repeated foreground events.

### 13. Android permissions and background execution

| Access | Use | Requirement |
|---|---|---|
| Usage access | Read app usage | Required for tracking |
| Accessibility service | Opt-in foreground detection / blocking | Optional |
| Notification permission | Reminders and session notifications | Optional |
| DND access | Focus integration | Optional |
| Boot completed | Restore eligible state | If justified |
| Package visibility | Discover relevant installed apps | Minimize scope |

The app is not a privileged system Digital Wellbeing app or device owner. Do not promise unbreakable restrictions. Use minimal accessibility event scope and package/window-state information, not text, passwords, messages, screenshots or accessibility node contents. Do not retrieve window content unless a future justified feature receives separate review. Provide prominent disclosure and affirmative consent; do not declare the app as a disability accessibility tool. Never prevent emergency access, essential settings, uninstalling or revoking permissions.

Use permitted overlay mechanisms and handle service disconnection. Provide an analytics-only experience when accessibility is disabled. Background activity launches, foreground services, exact alarms and OEM battery restrictions require careful review. WorkManager is not for precise timers or continuous monitoring. Persist timer state using appropriate clock sources and reconcile after restart/time changes. Verify physical-device behavior before claiming compatibility.

### 14. Privacy and security

Use the least privilege possible; avoid internet permission unless a justified feature needs it. No advertisements, unnecessary analytics, or raw personal content collection. Validate backup imports, protect sensitive local data and prevent inadvertent backup to cloud storage. Expose clear controls for consent, retention, export and deletion. Never commit signing keys, credentials or secrets. Review dependencies and their licenses.

### 15. Performance and accessibility

Keep startup fast and navigation responsive. Use lazy lists, cached icons, efficient database indexes, appropriate coroutine dispatchers and minimal recomposition. Avoid aggressive polling and wakeups. Profile actual device battery and rendering performance; do not invent benchmarks. Support large text, TalkBack, accessible chart summaries, adequate contrast, accessible touch targets, keyboard/switch navigation where applicable, edge-to-edge and adaptive layouts.

---

## Part 3 — Implementation roadmap

### Phase 1: Foundation and design system

- [ ] Inspect or initialize the Kotlin project and development environment.
- [ ] Configure Gradle, version catalog, Hilt and Navigation Compose.
- [ ] Review official Material references and record component choices.
- [ ] Implement centralized theme, typography, color roles, shapes, spacing and motion.
- [ ] Build reusable Material components and Compose previews.
- [ ] Implement system/light/dark/dynamic theme modes.
- [ ] Implement onboarding and primary navigation.
- [ ] Establish screenshot gallery and visual review workflow.
- [ ] Build and test the initial vertical slice.

### Phase 2: Screen-time engine

- [ ] Implement permission management and denied/revoked states.
- [ ] Integrate UsageStatsManager and UsageEvents.
- [ ] Discover supported installed apps and cache metadata/icons.
- [ ] Implement Room, DAOs and repositories.
- [ ] Implement daily/hourly aggregation and session reconstruction.
- [ ] Handle duplicates, missing data, midnight and time zones.
- [ ] Validate real usage data on a physical Android device.

### Phase 3: Dashboard and analytics

- [ ] Build Today dashboard with real usage data.
- [ ] Build Insights, date filters and daily/weekly/monthly views.
- [ ] Implement accessible charts, heatmaps and local insights.
- [ ] Build app picker, app details and custom categories.
- [ ] Handle loading, empty, error and permission-denied states.
- [ ] Review all screens in light, dark and dynamic colors.

### Phase 4: Blocking and intentional pauses

- [ ] Implement pure Kotlin rule engine and precedence tests.
- [ ] Implement optional minimal-access AccessibilityService and consent flow.
- [ ] Build rule editor, app picker and active rule list.
- [ ] Implement daily time limits and opening delays.
- [ ] Implement launch limits, scheduled restrictions and temporary allowances.
- [ ] Add shared budgets, cooldowns and bedtime rules.
- [ ] Implement restriction UI, safety exceptions and permission health.
- [ ] Test real blocking, permission revocation, duplicate overlays and overlapping rules.

### Phase 5: Focus and Pomodoro

- [ ] Design expressive focus timer and presets.
- [ ] Implement focus/break sessions, controls and state restoration.
- [ ] Integrate focus restrictions and optional DND.
- [ ] Implement completion notifications and session history.
- [ ] Test backgrounding, process death, restarts and clock changes.

### Phase 6: Goals, widgets and customization

- [ ] Add goals, challenges, milestones and weekly reports.
- [ ] Add Glance widgets and notification preferences.
- [ ] Add appearance settings and personalization.
- [ ] Add JSON backup/restore, CSV export and deletion controls.
- [ ] Complete privacy, about and license information.

### Phase 7: Production readiness

- [ ] Run unit, database, ViewModel and Compose UI tests.
- [ ] Review each screen against Material Design and accessibility guidance.
- [ ] Test on multiple screen sizes and actual Android devices where available.
- [ ] Check OEM background restrictions (Samsung, Xiaomi, OnePlus, etc.).
- [ ] Profile startup, rendering, memory and battery behavior.
- [ ] Review current Android and Google Play policies.
- [ ] Audit data handling and dependencies.
- [ ] Generate debug APK and appropriately signed release APK.
- [ ] Prepare README, documentation, screenshots and known limitations.

**MVP release gate:** exceptional Material 3 UI, onboarding and permissions, real usage tracking, daily/weekly insights, per-app duration limits, opening delays, focus timer and local persistence. Add the rest incrementally. A small number of excellent features is preferable to a large number of unfinished ones.

---

## Part 4 — Master prompt for your AI coding agent

Copy everything between **BEGIN MASTER PROMPT** and **END MASTER PROMPT** into Codex, Claude Code, Cursor, or another coding agent. Alternatively, provide this entire Markdown file to the agent and instruct it to follow Part 4 while treating Parts 1–3 as the detailed specification.

### BEGIN MASTER PROMPT

# MASTER DEVELOPMENT PROMPT: UNSCROLL

## 1. Role and objective

Act as a senior Android software engineer, product designer, Material Design specialist, UX engineer, software architect and QA engineer. Design and develop a complete, production-quality native Android digital wellbeing application named Unscroll. It must be a real everyday consumer product, not a tutorial, demonstration, prototype, basic portfolio project or generic screen-time dashboard. Study ScreenZen, Opal, StayFree, AppBlock and Android Digital Wellbeing for product understanding while creating an original identity. The app should help users understand and reduce excessive phone usage, interrupt mindless scrolling and improve focus. Follow the product requirements, screen inventory, architecture and roadmap in this document.

## 2. Non-negotiable technical requirements

- Native Kotlin and Jetpack Compose only for application UI; no React Native, Flutter, WebView-based UI or hybrid frameworks.
- Official Material Design 3 components; Material 3 Expressive wherever stable and appropriate.
- Gradle Kotlin DSL and Version Catalog; compatible stable dependencies; verify current official documentation and SDK requirements.
- Proposed minimum SDK 28; document any change. Target the latest appropriate stable SDK and verify distribution requirements.
- MVVM, pragmatic Clean Architecture, unidirectional data flow, immutable UI state, Coroutines, StateFlow and lifecycle-aware state collection.
- Hilt, Room, DataStore, Navigation Compose, WorkManager for eligible deferrable tasks and Glance for widgets.
- No mandatory paid backend, account registration, external AI API, subscription or recurring infrastructure expense. Core functionality must operate offline.
- Do not introduce Internet permission or remote services without a documented, justified feature requirement.

## 3. UI/UX IS A CRITICAL REQUIREMENT — DO NOT IGNORE

**THE USER INTERFACE AND USER EXPERIENCE ARE AMONG THE HIGHEST PRIORITIES OF THIS PROJECT. DO NOT TREAT DESIGN AS SECONDARY TO FUNCTIONALITY.**

Do not create a website-style dashboard, generic AI-generated interface, inconsistent typography, arbitrary colors, excessive gradients, decorative cards everywhere or meaningless animations. The app must feel like a premium, professionally designed native Android application.

Before implementing screens, study the complete relevant official Material Design 3 guidance, including foundations, styles, components, adaptive layouts, interaction, accessibility and motion. Use the official references as the primary source of truth for every UI decision:

- https://m3.material.io/
- https://m3.material.io/foundations
- https://m3.material.io/styles
- https://m3.material.io/components
- https://developer.android.com/develop/ui/compose/designsystems/material3
- https://developer.android.com/jetpack/androidx/releases/compose-material3
- https://developer.android.com/develop/ui/compose

If browsing is unavailable, document that limitation. Do not claim to have reviewed a reference you could not access.

Use the entire relevant Material Design system, not merely Material buttons and cards. Implement a centralized design system covering semantic color roles, container colors, tonal surfaces and elevation, success/warning/error states, light/dark/dynamic color schemes, complete typography scale, consistent shapes and spacing, motion specifications, Material iconography, accessible contrast, focus and interaction states, loading states and error states.

Prefer official components over custom implementations. Use Scaffold, Surface, NavigationBar, NavigationRail, adaptive navigation, TopAppBar and LargeTopAppBar, Card variants, filled/tonal/outlined/text buttons, icon buttons, FABs and extended FABs, filter/assist/input/suggestion chips, segmented buttons, lists, switches, radio buttons, checkboxes, sliders, progress indicators, search bars, text fields, modal bottom sheets, dialogs, menus, snackbars, date/time pickers, tooltips, tabs, dividers and supported Expressive button groups and motion patterns as appropriate. Do not force every component into the app just to use it. Select components according to their intended Material use and user needs. Do not introduce unnecessary experimental dependencies.

## 4. Visual identity

Communicate calmness, focus, clarity and intentionality. Use a refined sage-green fallback palette, neutral tonal surfaces and expressive Material shapes. Support wallpaper-derived dynamic colors on compatible Android versions, system/light/dark themes, optional true-black mode and a dynamic color toggle. Provide a native splash screen, adaptive launcher icon and monochrome icon where supported. Avoid excessive gradients, shadows, inconsistent corner radii, nested cards and decorative clutter. Use strong visual hierarchy, intentional whitespace and meaningful transitions, including timer state changes, navigation, selections, expanding sections and goal completion. Do not make animations distracting or slow.

## 5. Accessibility and adaptive design

Support compact, medium and expanded screens, tablets, landscape, edge-to-edge rendering, system bar/cutout insets, large fonts, TalkBack, descriptions for non-decorative icons, accessible touch targets, accessible contrast, reduced motion where applicable, and keyboard/switch navigation where applicable. Never convey information solely through color. Do not hardcode the layout for a single device resolution. Provide accessible textual summaries for charts.

## 6. Navigation

Implement four primary destinations: Today, Insights, Limits and Focus. Settings must be accessible from the top app bar. Use appropriate adaptive navigation components, Android back navigation, navigation state restoration, typed routes where supported, saved screen state and preserved scroll position. Implement the complete 27-screen inventory in the product plan incrementally.

## 7. Onboarding and permissions

Create a polished onboarding experience that explains the value proposition, local data handling, required usage access, optional blocking access, how to disable or revoke permissions and how the app works without accessibility permission. Offer initial goals such as reducing social media usage, improving focus, sleeping earlier or understanding phone habits. Request permissions progressively when features need them, not all at launch. Handle denial and revocation. Provide a usable analytics-only experience without accessibility access. Add a permission health screen with honest capability status.

## 8. Today dashboard

Design a visually excellent dashboard with date, actual screen time, comparison with yesterday, usage goal progress, hourly chart, unlock count where available, estimated app opening count, focus time, most-used apps, shared time budget, active restrictions, quick focus action and personalized local insights. Use real production data. Sample data is allowed only in previews, tests or explicitly labeled demo mode. Implement loading, empty, permission-denied, incomplete-data and error states. Do not claim an exact metric when the platform cannot provide it.

## 9. Usage tracking engine

Use UsageStatsManager and UsageEvents behind a platform data source. Implement daily/hourly aggregation, weekly/monthly history, app usage, estimated opening counts, reconstructed sessions, screen-interactive and unlock-related events where available, categories and historical import. Handle duplicate events, repeated imports, interrupted sessions, restarts, process death, midnight, time zone and daylight saving transitions, missing events, package changes, uninstallations, permission revocation and split-screen/multi-window limitations. Do not assume summed app foreground durations equal physical screen-on time. Label estimates and missing data, including limited system event retention. Use incremental imports and avoid unnecessary polling.

## 10. Analytics and insights

Build an Insights destination with daily, weekly and monthly ranges; screen-time trends; bar and line charts; heatmaps; category breakdowns; per-app history; peak distraction hours; daily averages; app rankings; launch frequency; focus history; goal completion; and period comparisons. Use a maintained Compose-compatible chart library if justified or create reusable Compose Canvas charts. Follow Material color roles and typography, dark and dynamic colors, adaptive layouts and accessible data summaries. Generate insights with deterministic local calculations. Do not require AI APIs or invent exact time-saved statistics. Label estimates explicitly.

## 11. Application management

Create searchable app lists and an app picker showing app icons, names, categories, usage and restriction status. Use PackageManager with scoped package visibility. Avoid broad package visibility unless necessary and compliant. App details must include today's usage, historical trend, launch count where available, session information, active limits, restriction creation and custom category selection. Handle missing icons and uninstalled apps.

## 12. Blocking and restriction engine

Implement an independently testable pure Kotlin rule engine supporting daily usage limits, daily opening limits, session duration limits, scheduled blocking, opening delays, shared app-group budgets, cooldowns, bedtime rules, focus restrictions, temporary access, voluntary strict-mode friction and essential exceptions.

Rules contain ID, name, type, selected apps/groups, enabled state, relevant limits, selected days, schedules and allowance policy. Support create, edit, duplicate, enable, disable and delete. Define deterministic precedence. Safety exceptions always take precedence; temporary access only applies to explicitly permitting rules and must not bypass another active restriction. Handle daily resets, midnight-crossing schedules and state changes. Test all combinations. Never obstruct emergency functions, permission settings, service revocation or uninstalling. Do not describe ordinary Android blocking as unbreakable.

## 13. Accessibility-based detection

Implement optional user-authorized AccessibilityService only for permitted app-blocking functionality. Minimize event scope; use relevant package/window state information rather than reading application content. Never collect text, passwords, messages, accessibility node contents or screenshots. Disable window-content retrieval unless a future separately reviewed feature genuinely requires it. Provide prominent disclosure and affirmative consent before opening Android accessibility settings. Do not misclassify the app as a disability accessibility tool. Follow current platform restrictions and Google Play policies. Use permitted overlays where appropriate, handle service disconnection and permission revocation, avoid duplicate overlays and never bypass security or user controls. Do not assume system-app or device-owner privileges. Verify actual device behavior.

References:

- https://developer.android.com/reference/android/accessibilityservice/AccessibilityService
- https://support.google.com/googleplay/android-developer/answer/10964491

## 14. Restriction and intentional pause screens

Design a calm, original Material 3 experience with app icon/name, restriction reason, remaining duration where known, usage information, return action and temporary access only when permitted. Implement configurable opening delays, a real countdown with expressive progress indicators, optional opening reasons and limited-duration access. Prevent repeated interruption loops and remove restriction UI promptly when no longer applicable. Never use deceptive timers, misleading interfaces, shame or guilt.

## 15. Focus and Pomodoro

Support custom durations, presets, Pomodoro cycles, short and long breaks, labels, reusable configurations, blocked-app selection, optional DND, pause/resume, completion, manual ending, history, daily goals and notifications. Persist session state. Use appropriate clock sources and persisted timing information rather than treating a UI coroutine as the authoritative timer. Reconcile backgrounding, process death, device restarts and time changes. Use documented scheduling mechanisms; WorkManager is not an exact countdown timer. Respect notification, foreground service and exact alarm restrictions. Never promise notification delivery precision unsupported by the platform.

## 16. Goals and challenges

Support user-configurable daily screen-time targets, shared social media budgets, per-app goals and daily focus goals. Offer optional detox and bedtime challenges, progress, streaks and milestones based on actual recorded data. Avoid addictive gamification, manipulative notifications and shame-based messaging.

## 17. Notifications and widgets

Provide optional approaching-limit reminders, daily goal reminders, focus completion, weekly reports and scheduled focus reminders. Use independent preferences and notification channels; avoid excessive notifications. Build Glance widgets for screen time, budgets, focus and daily goals. Update efficiently and respect platform limitations.

## 18. Settings and privacy

Implement appearance, dynamic colors, notifications, goals, categories, focus preferences, blocking preferences, permission health, data retention, backup, restore, export, selected-history deletion and full reset. Use versioned JSON backup/restore and CSV export with Storage Access Framework. Validate files and handle invalid or incompatible imports safely. No unnecessary ads, analytics or tracking SDKs. Keep personal information on-device by default, configure backup to prevent unintended cloud copies and document collected/stored data. Do not request Internet permission without justification.

## 19. Database architecture

Create Room entities, DAOs, repositories and migrations for installed app metadata, daily usage, hourly usage, sessions, device stats, rules, rule-app associations, schedules, block events, temporary access, focus sessions, presets, goals, challenges and daily summaries. See the database table inventory in Part 2. Add constraints, indexes, transactions and migrations; prevent duplicate imports. Separate persistence, domain and UI models where useful. Use DataStore for preferences. Make aggregation and rule evaluation deterministic and testable.

## 20. Code quality

Organize by core/design system, data, domain, feature, service, worker, widget and dependency injection packages. Begin with a single app module; avoid premature multi-module complexity. Follow Kotlin conventions, separate platform APIs from business logic, use immutable state and lifecycle-aware flows, avoid passing ViewModels into reusable components, keep composables focused and previewable, handle loading/success/empty/error explicitly, avoid main-thread blocking and unnecessary deprecated APIs. Do not claim a mocked or unfinished implementation is complete. Document important decisions.

## 21. Performance

Optimize for budget and mid-range phones. Smooth scrolling, responsive navigation, efficient lazy lists, icon caching, reasonable memory usage, limited recomposition, efficient database queries, proper coroutine dispatchers and event-driven monitoring. Avoid aggressive polling and unnecessary background wakeups. Measure startup, rendering and battery performance where possible. Do not invent measurements.

## 22. Testing

Implement unit tests for rule evaluation, precedence, usage aggregation, duplicate handling, reset boundaries, midnight-crossing schedules, temporary access expiration, focus state, goals and time zone handling. Add Room, ViewModel and Compose UI tests for critical flows. Test denied and revoked permissions, dark/dynamic colors, large fonts, different screen sizes, process death, restoration and real blocking on actual devices where available. Pay attention to Samsung, Xiaomi, OnePlus and other OEM background restrictions. Never claim physical-device compatibility without testing. Include tests for timer changes, duplicate overlays and safe exit paths.

## 23. MANDATORY VISUAL QUALITY REVIEW

After implementing each major screen:

1. Render in Compose Preview or an emulator.
2. Capture screenshots where tooling permits.
3. Compare with official Material Design guidance.
4. Review spacing, alignment, typography, color, component selection and visual hierarchy.
5. Verify light and dark modes and dynamic colors.
6. Check accessibility, font scaling, insets and interaction states.
7. Correct visual inconsistencies and review again.
8. Add verified screenshots to a screenshot gallery.

**Do not mark UI implementation complete solely because Kotlin code compiles.** The actual visual quality must be reviewed. If preview, emulator, screenshots or device tools are unavailable, document exactly which checks remain unverified. Do not fabricate screenshots or results.

## 24. Implementation order

Follow the seven phases in Part 3: foundation and design system; usage tracking; dashboard and analytics; blocking; focus; goals/widgets/backup; production readiness. Build working vertical slices. Keep the project buildable after each stage. Start with the MVP, then add advanced features. Avoid generating disconnected files without a working flow. Do not hide implementation failures behind mock data.

## 25. Documentation deliverables

Create and maintain:

- README.md
- docs/PRODUCT_REQUIREMENTS.md
- docs/ARCHITECTURE.md
- docs/DESIGN_SYSTEM.md
- docs/DATABASE_SCHEMA.md
- docs/PERMISSIONS.md
- docs/PRIVACY.md
- docs/TESTING.md
- docs/ROADMAP.md
- docs/KNOWN_LIMITATIONS.md
- docs/screenshots/ (actual verified visual artifacts when available)

Document build commands, installation, dependencies, architecture, data handling, permissions, limitations, feature status, test results and design decisions. Include debug and release APK generation instructions. Never commit signing credentials, keystores or secrets. Follow open-source dependency licenses.

## 26. Working instructions for the coding agent

First inspect the existing repository, Gradle configuration, Android SDK and development environment. Initialize a native Kotlin project only if no suitable project exists. Preserve existing working functionality. Review official design and platform references, identify technical risks and create an actionable checklist. Then begin actual implementation, not just planning. Create and implement the files, run builds and tests at checkpoints, fix errors where possible, and track completed, incomplete and blocked work accurately. Do not repeatedly ask about minor design choices; make reasonable decisions consistent with this specification and document them. If hardware, permissions, browsing or tooling are unavailable, implement what can be verified and record the outstanding validation. Do not claim to have completed work that was not actually performed.

At the end of each phase, report: implemented functionality, relevant files, build/test results, visual review results, outstanding bugs or limitations and the next prioritized tasks. Commit coherent working increments if repository access and user authorization permit it.

## 27. Definition of done

The application is complete only when it builds, installs and launches where testing is available; uses real device data; has a coherent Material 3 design system; has visually reviewed screens where possible; has working navigation and robust permission handling; respects platform blocking limitations and safety exceptions; maintains correct focus state and local persistence; supports backup/export; has tested critical business logic; has no mandatory paid infrastructure; respects security and privacy; and documents known limitations honestly.

**FINAL PRIORITY: UI AND UX MUST BE EXCEPTIONAL.** Do not sacrifice visual quality to implement more features. Follow official Material Design references throughout the application, including foundations, styles, components, interaction, motion, layout, accessibility and adaptive guidance. Build something people would actually want to install and use every day, not a product that merely satisfies a feature checklist.

Start now: inspect the environment, review Material Design references, establish the design system and architecture, then implement the first working vertical slice. Do not stop at a plan.

### END MASTER PROMPT

---

## Part 5 — Official development references

| Resource | URL |
|---|---|
| Material Design 3 | https://m3.material.io/ |
| Material foundations | https://m3.material.io/foundations |
| Material styles | https://m3.material.io/styles |
| Material components | https://m3.material.io/components |
| Compose Material 3 | https://developer.android.com/develop/ui/compose/designsystems/material3 |
| Material 3 releases | https://developer.android.com/jetpack/androidx/releases/compose-material3 |
| Android architecture | https://developer.android.com/topic/architecture |
| Jetpack Compose | https://developer.android.com/develop/ui/compose |
| UsageStatsManager | https://developer.android.com/reference/android/app/usage/UsageStatsManager |
| UsageEvents | https://developer.android.com/reference/android/app/usage/UsageEvents |
| AccessibilityService | https://developer.android.com/reference/android/accessibilityservice/AccessibilityService |
| Room | https://developer.android.com/training/data-storage/room |
| DataStore | https://developer.android.com/topic/libraries/architecture/datastore |
| WorkManager | https://developer.android.com/topic/libraries/architecture/workmanager |
| Jetpack Glance | https://developer.android.com/develop/ui/compose/glance |
| Package visibility | https://developer.android.com/training/package-visibility |
| Foreground services | https://developer.android.com/develop/background-work/services/fgs |
| Alarms | https://developer.android.com/develop/background-work/services/alarms |
| Google Play accessibility policy | https://support.google.com/googleplay/android-developer/answer/10964491 |

Verify current library versions, policies and reference availability at implementation time. This document does not certify Play Store approval or Android device compatibility.

## Final notes and decisions to verify

- Unscroll is a temporary name. The sage-green fallback palette, minimum SDK 28, four main destinations, local-first approach and initial single-module structure are proposed design/engineering decisions.
- The core architecture has no recurring hosting costs. Optional cloud functionality, distribution fees and physical testing are outside this assumption.
- The UI examples use fictional statistics; they are conceptual wireframes, not implemented screens.
- No app code has been implemented or tested as part of this document. Real-device blocking, background behavior, usage statistics and Play Store compliance remain to be validated.
- The original conversational plan has been consolidated into this Markdown specification; interactive previews and checkboxes are represented as portable text, tables, Mermaid diagrams and Markdown task lists.

**Guiding principle: Build a polished application with seven excellent features before building an average application with seventy features.**
