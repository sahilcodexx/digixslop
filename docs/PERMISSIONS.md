# Permissions and platform access

- `PACKAGE_USAGE_STATS`: user-controlled special access for analytics and budgets. Denial leaves the focus timer usable. Recheck when resuming and querying.
- Optional Accessibility service: `TYPE_WINDOW_STATE_CHANGED` only; `canRetrieveWindowContent=false`, `isAccessibilityTool=false`. No node contents, text/password/message collection or screenshots. Disclosure and affirmative consent are presented before opening service settings from Limits.
- Scoped package visibility: only MAIN/LAUNCHER intent queries; no QUERY_ALL_PACKAGES.
- No Internet, notification, exact alarm, DND, boot receiver or foreground-service permission in this preview.

Revocation, emergency functions, Settings and uninstall must remain available. Never market accessibility-based blocking as unbreakable. Users may disable it. OEM-specific settings and package variations require testing; safety exemptions currently include known Settings/SystemUI/emergency packages and resolved default dialer/home plus installed keyboards. Additional OEM system-setting packages may require expansion before production release.

Google Play distribution requires current declarations, policy review and device testing. This preview is not a policy approval. Reference: https://support.google.com/googleplay/android-developer/answer/10964491
