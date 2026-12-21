# Unscroll: soft shapes, clear numbers

The supplied playful reference is the design direction for every screen, not just the home cards. Keep the mascot, icy gray canvas, pink/lilac/blue/periwinkle palette, dark circular actions and generous rounded corners. Remove visual styles that belong to a different app: stopwatch rings, outlined segmented controls, dotted sliders, gradient area graphs, framed link buttons and full-width footer slabs.

## Rules

- **Type:** bundled Manrope from Google Fonts, regular body text, medium titles, tabular display numbers. One scale defined in Theme.kt. Font scaling and system accessibility settings remain supported. No network font loading.
- **Color:** blue for usage/goals, pink for focus, lilac for boundaries, white for reading/list surfaces; ink for action and text. Dark mode keeps blue, pink and lilac feature cards in softened pastel tones with dark ink, against neutral charcoal reading surfaces. Colored cards use their paired container foregrounds; artwork and arrow actions inherit that ink. Wallpaper colors remain an explicit option.
- **Surfaces:** one rounded surface per task. 32 dp card corners, 36 dp hero corners, circular icon controls and pill choices. Zero decorative elevation. No ornamental borders or shadows. Hover state-layer alpha is zero throughout the app; restrained tap feedback and visible keyboard focus remain. Settings row press feedback is clipped to the shared small shape. Group related settings inside one white surface, not one capsule per row.
- **Controls:** dark primary buttons; quiet text actions; filled white/pastel choices with centered labels, a dark selected state and heavier selected type. No leading selection icon that shifts labels. Use the same minute stepper for the focus duration and daily goal. +/- controls align with the number itself; the unit occupies a separate full-width line. The daily goal shows compact whole hours and 2h/3h/4h quick choices. No sliders or outlined segmented controls. The installed-app picker uses white rows with 8 dp gaps, without borders or elevation. Refresh feedback stays in the top-bar refresh control; no separate progress line changes the dashboard layout.
- **Navigation:** four icon tabs inside one compact black pill, floating over scrolling content. No full-width white/gray footer slab. Only the selected tab has a lilac circular fill and a filled icon; inactive outlined icons sit directly on the ink dock with no separate backgrounds. No double selection rim. Home, Leaderboard, Lock and Timer share 24 dp icon boxes. The black pill remains ink in both themes. Bottom scroll clearance keeps final content reachable. The top bar uses a theme-colored eased 32 dp fade into the scroll viewport rather than a hard bottom edge; initial content clears that fade. Usage refresh stays in the Today/Insights top-bar actions with a disabled/loading state while refreshing. Tablets retain a rail.
- **Data:** rounded usage bars on white, a vertical time scale (peak / midpoint / zero), and a complete 00–24 hourly axis or centered weekdays. Empty future hours remain empty; zero stays zero. Sub-minute remaining allowance reads <1m, never 0m remaining. No interpolated/smoothed fictional readings, gradient fill, redundant goal progress line or unrelated chart decoration.
- **Motion:** Material 3 Expressive supplies the shared spatial/effects spring tokens through `AppMotion`. The dock coordinates indicator position, icon crossfades and tint in one selection transition. Keyed app and restriction rows animate placement and appearance with Material specs. Panels animate content size; focus idle/running and pause/resume content crossfade while the authoritative timer remains elapsed-time based. Search reserves its clear-action space and fades the action. Choice colors, duration changes and disclosure expansion share the motion scheme. Card press/release and reactive illustrations use spatial springs and draw-layer transforms, with a dedicated travelling contour loop only in onboarding. Chart entry retains its bounded 120 ms stagger; live readings have no added delay. Compose duration scaling, including disabled animations, remains in control.

## Content and actions, by priority

### Today
1. Check-in and edit daily goal.
2. Monitored apps and add limit.
3. Focus / limits action cards.
4. Actual screen time, daily chart, remaining allowance and app breakdown; permission or error state when needed.

### Focus
1. Session duration or remaining time, inside one pink panel.
2. Duration stepper and quick choices before starting; pause/resume/end while active.
3. Start action.
4. Expandable About focus sessions explanation and completed history.

Artwork and actions own separate Row/Column areas, so buttons never overlap an illustration. Optional estimates/timer/retention explanations sit in labeled expandable About panels. Required permission and data-loss disclosures remain explicit.

No separate hero plus unrelated stopwatch panel. The number is the focal point; the mascot is secondary.

### Insights
1. Weekly average and seven actual daily readings in one white panel.
2. Busiest hour, when supported by data.
3. App breakdown and retention note.

### Settings
1. Appearance choices and two preference rows in one white group.
2. Daily goal in a blue panel with the same stepper as Focus.
3. Permissions, privacy and backup navigation in one white list.
4. Quiet version label.

### Limits, permissions, privacy and data
1. State and next action.
2. Existing rules, permissions or data actions in grouped white surfaces.
3. Required disclosure and data-loss confirmations remain explicit.

The reference's unsupported overnight blocks, streaks and cooldown features are not invented. Existing routes, daily limits, timer behavior, permissions, export/restore and destructive confirmations remain reachable.

## Verification

Theme tests cover text contrast in both palettes. Chart tests cover empty, zero, mixed and large values. Minute controls retain the existing 5–120 minute focus range in five-minute steps and 30–480 minute daily goal range in thirty-minute steps. Visual checks must include Focus, Insights, Settings, a scrolled dashboard and navigation over content. Compilation alone does not establish visual quality.

## Sources and dependency

- User-supplied reference and five annotated problem captures.
- Local polish-ui rules: hierarchy, shared components, spacing, state, contrast and target size.
- Read-only motion reference: `/home/sahilcodex/Documents/aro/public/styles.css` (duration/easing tokens, pop-in and full-screen layout transitions), `js/lyrics.js` (staggered line transitions), `js/horizontal-scroll.js` (interruptible motion and reduced-motion handling). Aro itself is unchanged.
- https://developer.android.com/develop/ui/compose/text/fonts
- https://github.com/google/fonts/tree/main/ofl/manrope (OFL license bundled in assets/licenses).

Existing Material 3 Expressive preview 1.5.0-alpha10 remains compatible with SDK 36 / AGP 8. This pass does not change the build toolchain.


## Home-screen widgets

- Native RemoteViews use the same Manrope font, shared color-scheme resolver, blue usage, pink focus, periwinkle top-app and lilac limit surfaces, ink primary actions and 32 dp corners. No extra widget framework or runtime font download.
- Usage shows actual screen time, goal remainder, update time, Insights and Refresh. Unknown, missing-permission and stale-day readings show a clear reconnect/refresh state, never fabricated totals. Tall usage layouts show the same actual hourly readings as the app in rounded bars.
- Focus offers 25/50 minute starts, pause/resume/end, a persisted session state and a tap to the live timer. It shows an end time during a running session instead of a launcher countdown that can drift or go negative.
- Widgets reuse the actual app drawing functions for the waving mascot and flower, and the same filled Material ImageVectors for controls. Compact Usage pairs its metric with the mascot; tall Usage follows the blue hero, inset white statistics panel and tinted action pill with a dark circular arrow. Focus uses the pink illustrated focus-card structure and working session controls. Related text stays grouped, artwork owns a separate layout region, and all action targets remain at least 48 dp. Native layout checks target 220×160, 340×180, 314×360 and 360×400 dp.
- Configuration/theme changes and app refreshes update installed widgets. Android owns periodic scheduling; a manual refresh requests current data.

- The tall Usage statistics panel fits its text and optional 56 dp chart. Remaining height belongs to the illustrated header, never blank padding inside the reading panel. Compact layouts keep their footer anchored with a supported RemoteViews text spacer.
- Top apps shows up to three actual daily readings, app icons, refresh and All apps. A missing top-app cache asks for a refresh rather than showing a false empty day. App limits shows configured allowances, paused rules and missing usage/blocking access, with a setup/manage action. Both keep reading panels at their natural height, show two rows in smaller sizes and three from 320 dp high, and have a 260 dp minimum height.


## Restriction and focus controls

Limits starts with the installed-app list and a Set limit action on each row. Individual time dialogs identify the selected app, offer minute presets and default Reset daily to off. Saved limits are separate; shared allowances and schedules stay in the secondary menu. Dialog reading surfaces use the neutral surface container in both themes.

The advanced editor's content order is:
1. Selected apps and an optional group name.
2. Daily reset, until changed, or scheduled hours.
3. A shared minute allowance or weekday/start/end inputs.
4. Save restriction, with validation beside the draft; failed saves retain edits.

Use existing flat ContentPanel cards, ChoicePill controls, Material fields/chips/switches, shared app icons, bundled Manrope and semantic theme colors. App selection uses one searchable checkbox list with its confirmation action kept outside the scrolling rows. Focus app selection is saved between sessions and changes after the active session ends. Reminders are opt-in; denied notification access is shown beside the controls. App details reuse the existing bar chart with five hourly axis labels and explicit missing-history coverage.


- **First-launch onboarding:** four screens introduce Unscroll, real usage access, optional app-blocking access, and on-device privacy. Native Material silhouettes provide animated contour illustrations. Permission status refreshes after returning from Settings, access steps are optional, and accessibility setup includes the disclosure before opening Android Settings. The dashboard layout is not redesigned from the onboarding references.

- **Onboarding rhythm:** one heading/body scale, 24 dp content edges, a responsive illustration and a tighter grouped information panel. The footer keeps a stable height; optional access can be skipped in the header. Contour opacity transfers continuously from inner to outer ring over a 2.8-second cycle, crossfading neighbors and wrapping without a flash. Animated phase is read during Canvas drawing; native Compose handles system animation scaling.

- **Scene variety:** canonical Material Cookie7Sided, Cookie6Sided, Cookie4Sided and Cookie9Sided silhouettes distinguish the four onboarding steps. Shapes are used without intermediate morph distortion. Semantic container colors and the softened travelling contour pulse remain shared. Onboarding copy uses short two-line headings, a single explanatory sentence and two native Material ListItems instead of a white text box. Detailed accessibility disclosure stays in the setup dialog.

- **Onboarding entrance:** shape/contour and icon layers enter from opposing sides, alternating by step. Geometry uses slow/default Material spatial springs and opacity uses the effects spec. The icon stays upright; the contour pulse continues independently. Welcome uses the rounded Cookie7Sided silhouette instead of the pointed Flower.

**Habits:** Settings → Habits & safety reuses ContentPanel, PreferenceSwitch, ChoicePill, AppSelectionSheet and native time pickers. Opening pauses and short breaks extend the existing restriction popup; they do not create a second blocking UI. Settings are optional, use the same Material theme and inherit the shared panel/navigation motion. Weekly review appears in Insights and excludes the current partial day. Goal achievements acknowledge recorded days without streak penalties. No new fonts, palette, shadows or dependencies.
