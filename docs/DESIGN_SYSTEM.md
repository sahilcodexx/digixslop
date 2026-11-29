# Design system

Calm, native Material 3. Sage primary; semantic color roles throughout. Official typography and components rather than web-style widgets. Neutral tonal surfaces, 24–32 dp containers and generous whitespace. System/light/dark choice, wallpaper colors on API 31+, optional true-black background. No fabricated statistics.

Official references reviewed:
- https://developer.android.com/develop/ui/compose/designsystems/material3
- https://developer.android.com/jetpack/androidx/releases/compose-kotlin
- https://m3.material.io/

Use Scaffold, top app bar, bottom navigation/rail, Material buttons, switches, chips, slider, dialogs, bottom sheets and progress indicators. Typography creates hierarchy: display numbers, headline screen introduction, title sections, body descriptions, label metadata. Charts have textual accessibility summaries and do not encode meaning only through color.

Layout uses window insets and a navigation rail from 720 dp. Most screens scroll; lists are lazy. This is an initial adaptive layout, not yet a fully validated tablet or foldable experience. The accessibility overlay currently uses native Android Views for a service-safe exit screen and needs a visual design pass for theme parity.

Visual validation is recorded in TESTING.md. No screen is considered visually complete solely because the APK compiles. App rows use cached PackageManager icons with initial fallbacks for uninstalled/inaccessible packages. Launcher branding uses a temporary vector with adaptive and monochrome variants; the brand itself still needs visual review.
