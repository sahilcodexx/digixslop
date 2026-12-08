# Roadmap — honest feature status

The complete 27-screen product is not finished. This commit delivers an early vertical slice.

| Phase | Delivered | Remaining |
|---|---|---|
| Foundation | Native project, Hilt ViewModel injection, version catalog, M3 theme, onboarding, four destinations, rail/settings | Full provider modules, repository interfaces, native splash, rendered preview review, more motion, full font-size review |
| Usage | Real event reconstruction, daily/hourly estimates, opening/unlock estimates, Room day replacement | Incremental historical retention, archived-history fallback, multi-window/device audits, sessions table, categories |
| Analytics | Today, seven-day chart, average, ranked apps, peak-hour rule, searchable usage list | Monthly filters, heatmaps, app details, categories, comparisons, rule effectiveness |
| Blocking | Pure engine, daily-limit editor/picker/toggles, optional service, budget-boundary check, Home/manage exits | Device tests, schedules/group/editor UIs, pause/countdown/temporary access, strict friction, broader OEM exemptions |
| Focus | Custom timer, presets, serialized pause/resume, monotonic persistence, background completion reconciliation, idempotent history | Pomodoro/breaks, focus-selected apps, DND, notifications, presets persistence, labels, partial-session history |
| Personalization/data | Goal target, themes, JSON/CSV, validated restore, history/full reset, native Usage/Focus/Top apps/App limits widgets | Goals/challenges/streaks, weekly report, retention, date-selective deletion |
| Production | Domain and widget regression tests, isolated on-device feature smoke checks, optimized preview variant; build/visual results tracked separately | Integration/UI/device tests, performance/battery profiling, Play policy audit, signed release |

Next priority: get the preview on a physical Android phone, review visual quality and validate usage/blocking/permission changes. Then complete intentional opening and schedule/shared-budget flows using the tested engine. Avoid claiming all seven phases are complete.
