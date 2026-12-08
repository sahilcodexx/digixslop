# Known limitations

- Early preview; not production-ready or the full requested product.
- Foreground-event estimates can differ from Android Digital Wellbeing. Activity resumes are estimated openings, not exact launches; unlock events depend on device reporting. Summed app activity is not physical screen-on time.
- Missing/delayed events, multi-window, screen-off ordering, background activity and retention can affect reconstruction. Carry-in state uses one day of lookback. No-event history may mean unavailable data.
- Analytics currently rereads the last seven local days; it does not yet fall back to older imported Room snapshots. Later imports may overwrite estimates for a day. Incremental/retention-aware imports are planned.
- Daily app-time limits are the only restriction type wired to real enforcement. Other engine types are foundations, not available product features.
- Accessibility overlays and usage event delivery need physical-device and OEM testing. Delays or bypasses are possible. Settings/permission revocation/uninstall must remain accessible.
- Focus reconciles completion through an application observer and a persisted elapsed-time alarm, including after process recreation. Android can delay the inexact alarm and launcher widget refresh during idle; no notification or exact-alarm permission is requested. A reboot pauses at the persisted snapshot. Ended partial sessions are not saved.
- Backups are unencrypted. Room replacement is atomic, but preferences and Room are separate stores. A failure between them is not a cross-store transaction.
- Reset/history deletion can be followed by a new Android usage import. Android's system usage history is separate.
- Widgets support daily usage, focus controls, daily top apps and configured app-limit summaries, with responsive native layouts. Periodic usage refresh is scheduled by Android (at least 30 minutes); manual Refresh requests a new reading. Focus widgets show an end time and link to the live timer rather than publishing a stale countdown.
- Data retention, goals/challenges beyond one usage target, app details, categories, monthly analytics and advanced restriction UIs remain unimplemented.
- Launcher uses temporary adaptive/monochrome vectors. The blocking overlay shares the app theme; custom splash branding remains work.
- No signing credentials, signed production release, Google Play approval or physical-device compatibility claim.
- Daily-limit boundary wake-ups are calculated when an app/rule changes. Manual date/time or time-zone changes while the same app remains foreground need additional broadcast-based reconciliation before production release.
- Debug APKs retain unshrunk tooling/icon code. The non-debuggable `performance` variant uses R8 and resource shrinking. Frame pacing and interaction latency have not been benchmarked; system animation scales on the available phone are still 0.0.
