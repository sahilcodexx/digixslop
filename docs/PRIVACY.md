# Privacy

Core data lives in this app's private Room database and DataStore. No remote account, backend, telemetry, advertising SDK or Internet permission is present. Android cloud backup is disabled.

Stored: estimated daily per-app foreground duration and openings, labels/package identifiers, individual/shared rules, schedules, persistent consumed counters/checkpoints, selected focus apps, reminder preferences, completed focus sessions, theme/preferences and active focus timing state. Unlock event estimates and hourly usage are currently in-memory values from Android.

Optional app blocking receives package/window transition events, without retrieving screen contents. Accessibility text, screenshots, passwords and messages are neither requested nor stored.

Users may export a versioned JSON backup or CSV through Android's file picker, validate and restore a local backup, delete imported history or reset the app. Deleting imported history preserves restrictions and their persistent consumed counters. Full reset clears them. Optional notifications can show a rule label and remaining allowance on Android’s notification surfaces; visibility remains under Android notification settings.

Exported files contain sensitive app-usage patterns and are unencrypted. File destinations selected by the user may include cloud document providers; Unscroll does not manage or pay for those services. Automatic data retention and selective date deletion remain planned.

Android independently retains usage events, so deleting Unscroll's imported history does not delete Android's records; a later import can recreate recent rows. Clearing app storage/uninstall deletes private app data; files exported by the user remain wherever saved.
