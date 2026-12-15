# Roadmap — honest feature status

The complete 27-screen product is not finished. This commit delivers an early vertical slice.

| Phase | Delivered | Remaining |
|---|---|---|
| Foundation | Native project, Hilt ViewModel injection, version catalog, M3 theme, onboarding, four destinations, rail/settings | Full provider modules, repository interfaces, native splash, rendered preview review, more motion, full font-size review |
| Usage | Real event reconstruction, daily/hourly estimates, opening/unlock estimates, Room day replacement | Incremental historical retention, archived-history fallback, multi-window/device audits, sessions table, categories |
| Analytics | Today, seven-day chart, recorded-day average, ranked apps, app details/hourly charts, two-week comparisons, archived daily fallback, searchable usage list | Monthly filters, heatmaps, categories, rule effectiveness |
| Blocking | Pure engine, individual/shared daily and persistent allowances, weekday/overnight schedule editor, focus-selected blocking, boundary checks, Home/manage exits | Broader live/OEM tests, opening/session/delay/cooldown editors, temporary access, strict friction |
| Focus | Custom timer, presets, serialized pause/resume, monotonic persistence, background completion reconciliation, idempotent history, selected app blocking, optional completion notifications | Pomodoro/breaks, DND, presets persistence, labels, partial-session history |
| Personalization/data | Goal target, themes, JSON/CSV, validated restore, history/full reset, native Usage/Focus/Top apps/App limits widgets | Goals/challenges/streaks, weekly report, retention, date-selective deletion |
| Production | Domain/widget regression and Room migration tests, isolated on-device feature smoke checks, optimized preview variant; build/visual results tracked separately | Integration/UI/device tests, performance/battery profiling, Play policy audit, signed release |

Next priority: broaden live boundary/permission/OEM tests for the new saved restrictions, validate notification delivery with user opt-in, and profile foreground performance. Then complete intentional opening and temporary-access flows. Avoid claiming all seven phases are complete.
