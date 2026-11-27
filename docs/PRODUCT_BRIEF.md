# Product brief

Unscroll helps people understand their app habits, interrupt automatic scrolling and make room for focused time. Students, professionals and anyone seeking a healthier relationship with their phone are the initial audience.

## Core experience

Four primary destinations: Today, Insights, Limits and Focus. Settings belongs in the top app bar. Usage access enables real analytics; optional Accessibility access enables supported app blocking. The focus timer should remain usable without either permission.

Prioritize clear usage estimates, one easy-to-configure daily limit and a dependable focus timer before expanding the feature list. Later increments add intentional opening pauses, schedules, shared budgets and richer analytics.

## Engineering direction

Native Android, Kotlin, Jetpack Compose and Material 3. Start with one application module. Keep platform access, domain rules and presentation separate. Use Room for structured records, DataStore for preferences and lifecycle-aware StateFlow for UI state. Keep the rule engine independently testable.

## Privacy and cost

Core functionality stays local, with no mandatory authentication, backend, ads or paid AI API. User-controlled backup and export must be explicit. Do not add recurring hosting costs to the core architecture.

## Safety and honesty

Never obstruct emergency functions, essential settings, permission revocation or uninstalling. Blocking is voluntary and subject to Android limitations. Request permissions progressively with clear explanations and consent. Usage totals and opening counts must be labeled as estimates where appropriate.

No sample statistics may appear as real user data. Do not claim device compatibility, visual approval or production readiness without verification.
