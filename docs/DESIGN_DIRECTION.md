# Design direction

The experience should feel calm, encouraging and unmistakably native to Android. UI quality belongs in every development increment.

## Foundations

Use official Material 3 semantic color roles, typography and components. The fallback accent is sage green with neutral tonal surfaces. Support system, light and dark appearances, wallpaper-derived dynamic colors where supported and an optional true-black background.

Use consistent spacing, intentional whitespace and a small shape vocabulary. Emphasize the most useful number or action on each screen. Avoid excessive gradients, shadows, nested cards and decorative clutter.

## Interaction

Use a Material navigation bar on compact screens and appropriate navigation on wider screens. Prefer standard top app bars, buttons, chips, switches, dialogs and sheets. Motion should clarify state changes without slowing the task.

Permissions, denied access, loading, empty data and errors need deliberate designs. Restrictions should explain the user's chosen boundary and offer a clear safe exit, without guilt or misleading timers.

## Accessibility and review

Support large text, TalkBack descriptions, accessible touch targets and system insets. Charts need textual summaries and must not rely on color alone. Review compact and wide layouts in light and dark modes.

Before approving a major screen, render it, inspect its spacing and hierarchy, check interaction states and capture an actual screenshot where tooling permits. Document unavailable checks rather than fabricating results.

References: [Material 3](https://m3.material.io/) and [Material 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3).
