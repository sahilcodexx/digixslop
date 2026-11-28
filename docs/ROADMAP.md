# Development roadmap

This branch contains planning plus a minimal native shell with launcher assets, theme and welcome screen. The remaining items below describe future increments, not completed functionality.

1. **Native foundation:** Android project, version catalog, Compose theme and welcome shell are present. Full navigation, onboarding and permission explanations remain planned.
2. **Real usage:** platform data source, Room storage, idempotent imports, daily/hourly estimates and permission-revocation handling.
3. **Today and Insights:** real-data dashboard, weekly trends, searchable usage and honest empty/error states.
4. **Daily app limits:** tested Kotlin rule engine, app picker, limit editor, opt-in blocking service and essential-app exemptions.
5. **Focus:** custom durations, monotonic timing, pause/resume, persisted state and session history.
6. **Local data controls:** settings, versioned backup/restore, export and deletion.
7. **Advanced product features:** intentional opening pauses, schedules, shared budgets, Pomodoro, goals, challenges and widgets.
8. **Production review:** rendered UI checks, physical-device blocking tests, performance/battery profiling, policy review and signed release preparation.

Keep each increment coherent and reviewable. Record what was actually built and tested. Do not mark a feature complete solely because source files exist or Kotlin compiles.
