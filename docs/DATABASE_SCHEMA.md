# Database

Room schema version 2, exported through KSP into `app/schemas`.

| Table | Key | Fields |
|---|---|---|
| daily_usage | date + packageName | label, durationMs, openings |
| blocking_rules | auto id | packageName, label, minutes, enabled, mode, members, days, startMinute, endMinute, usedMs, checkpointAt |
| focus_sessions | auto id | endedAt, durationMs, label, completed |

Per-day imports use delete-and-upsert in a transaction, so repeated queries cannot double-count. Limits and focus history are reactive flows. No destructive migration fallback is enabled. Migration 1→2 adds default daily configuration and zero counters without deleting existing usage/rules/history. An isolated native migration test verifies legacy rows survive.

DataStore keeps onboarding, dynamic colors, theme, true-black, app-time goal, focus remaining/total duration, monotonic anchor, boot count and running flag, selected focus packages and two opt-in reminder settings.

Rule member packages and schedule days/times are stored on blocking_rules; persistent consumption is independent of daily usage/history deletion. JSON version 2 preserves this configuration and consumed counters; version 1 backups remain readable as daily rules.

The broader specification's hourly/session/category/goal/challenge tables are not yet implemented. Hourly figures are currently calculated from events in memory.
