# Permissions and platform access

- `PACKAGE_USAGE_STATS`: user-controlled special access for analytics and budgets. Denial leaves the focus timer usable. Recheck when resuming and querying.
- Optional Accessibility service: `TYPE_WINDOW_STATE_CHANGED` only; `canRetrieveWindowContent=false`, `isAccessibilityTool=false`. No node contents, text/password/message collection or screenshots. Disclosure and affirmative consent are presented before opening service settings from Limits.
- Scoped package visibility: MAIN/LAUNCHER intent queries and the explicit Shizuku helper package; no QUERY_ALL_PACKAGES.
- `POST_NOTIFICATIONS`: optional allowance-ending and focus-completion reminders. Requested on Android 13+ only when the user opts in; denial does not stop timers or blocking.
- `RECEIVE_BOOT_COMPLETED`: reconcile persisted focus state after reboot; the timer pauses for recovery.
- No Internet, exact alarm, DND or foreground-service permission is requested.

Revocation, emergency functions, Settings and uninstall must remain available. Never market accessibility-based blocking as unbreakable. Users may disable it. OEM-specific settings and package variations require testing; safety exemptions currently include known Settings/SystemUI/emergency packages and resolved default dialer/home plus enabled keyboards. Additional OEM system-setting packages may require expansion before production release.

Google Play distribution requires current declarations, policy review and device testing. This preview is not a policy approval. Reference: https://support.google.com/googleplay/android-developer/answer/10964491

Optional launcher suspension uses public `DevicePolicyManager.setPackagesSuspended` with management authority, or a Shizuku UserService after the user starts the helper and explicitly authorizes Unscroll. The Shizuku library declares its own `API_V23` permission; the protected provider requires `INTERACT_ACROSS_USERS_FULL` from its callers, not as an app-granted permission. The service exposes only validated suspend/unsuspend requests in the calling profile. No normal runtime permission grants this capability; legacy Device Admin activation is insufficient. The admin receiver requests no legacy admin policies. Suspension affects notifications/Recents as well as launches and is off by default. See [launcher API investigation and compatibility](LAUNCHER_RESTRICTIONS.md) for scope, recovery and launcher-dependent rendering.
