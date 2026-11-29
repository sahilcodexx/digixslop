# Database

Room schema version 1, exported through KSP into `app/schemas`.

| Table | Key | Fields |
|---|---|---|
| daily_usage | date + packageName | label, durationMs, openings |
| blocking_rules | auto id | packageName, label, minutes, enabled |
| focus_sessions | auto id | endedAt, durationMs, label, completed |

Per-day imports use delete-and-upsert in a transaction, so repeated queries cannot double-count. Limits and focus history are reactive flows. No destructive migration fallback is enabled. Add migrations and migration tests before changing a shipped schema.

DataStore keeps onboarding, dynamic colors, theme, true-black, app-time goal, focus remaining/total duration, monotonic anchor, boot count and running flag.

The broader specification's hourly/session/category/schedule/allowance/goal/challenge tables are not yet implemented. Hourly figures are currently calculated from events in memory.
