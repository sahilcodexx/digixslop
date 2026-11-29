# Known limitations

- Early preview; not production-ready or the full requested product.
- Foreground-event estimates can differ from Android Digital Wellbeing. Activity resumes are estimated openings, not exact launches; unlock events depend on device reporting. Summed app activity is not physical screen-on time.
- Missing/delayed events, multi-window, screen-off ordering, background activity and retention can affect reconstruction. Carry-in state uses one day of lookback. No-event history may mean unavailable data.
- Analytics currently rereads the last seven local days; it does not yet fall back to older imported Room snapshots. Later imports may overwrite estimates for a day. Incremental/retention-aware imports are planned.
- Daily app-time limits are the only restriction type wired to real enforcement. Other engine types are foundations, not available product features.
- Accessibility overlays and usage event delivery need physical-device and OEM testing. Delays or bypasses are possible. Settings/permission revocation/uninstall must remain accessible.
- Focus reconciles completion when the Focus screen is visible; no background notification or exact alarm. A reboot pauses at the last persisted duration; elapsed time since that snapshot and powered-off time are not reconstructed. Ended partial sessions are not saved.
- Backups are unencrypted. Room replacement is atomic, but preferences and Room are separate stores. A failure between them is not a cross-store transaction.
- Reset/history deletion can be followed by a new Android usage import. Android's system usage history is separate.
- Data retention, widgets, goals/challenges beyond one usage target, app icons/details, categories, monthly analytics and advanced restriction UIs remain unimplemented.
- Launcher uses temporary adaptive/monochrome vectors; custom splash branding and service overlay design parity remain work.
- No signing credentials, signed production release, Google Play approval or physical-device compatibility claim.
- Daily-limit boundary wake-ups are calculated when an app/rule changes. Manual date/time or time-zone changes while the same app remains foreground need additional broadcast-based reconciliation before production release.
- The debug APK includes unshrunk Material icon libraries and is larger than a future optimized release; release shrinking and performance validation remain work.
