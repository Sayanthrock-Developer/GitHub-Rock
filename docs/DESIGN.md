# GitHub Rock design language — Material 3 Expressive

One newest design language for the whole app. Screens choose semantic roles;
they never invent their own radius, spacing, border or colour. Every existing
option stays — only the visual language changes.

## Principles

- **2027 Material 3 Expressive (default) with Cobalt/Violet/Mint tonal roles.**
  Rich indigo-tinted `surfaceContainer` hierarchy (`#0E0F18` dark / `#F4F4FF` light),
  vibrant cobalt primary (`#96B8FF` dark / `#2D5BFF` light), iris/violet secondary,
  and mint-emerald tertiary — plus dynamic wallpaper colour when enabled.
  GitHub Primer styling stays selectable under **Appearance → Design style → GitHub**.
- **Borderless tonal separation & organic silhouettes.** Cards sit borderless on
  `surfaceContainerLow`, controls on `surfaceContainer`, elevated/navigation on
  `surfaceContainerHigh`, sheets on `surfaceContainerLow`, code on
  `surfaceContainerLowest`. Featured avatars/badges use scalloped organic shapes
  (`M3OrganicShape`), grouped lists use outer `28 dp` / inner `6 dp` corners
  (`m3GroupedItemShape`), and determinate progress bars use animated waves
  (`M3ExpressiveWavyProgress`).
- **Transparent iOS-style navigation bar** stays: only the capsule itself,
  content scrolls under it, no full background band, and the last item on
  every screen stays fully visible above it. The capsule and its immediate
  search pill use LiquidGlass 1.0.0 (`dev.shayxo.liquidglass:liquidglass`,
  Apache-2.0) refraction on Android 13+ when Reduce Motion is off and the
  device is not low-performance/battery-saver; below Android 13, with
  Reduce Motion, on low-performance devices, and in the flat GitHub theme
  the existing translucent capsule is the fallback. Glass refraction is
  tab-bar-only: repository and other long lists never receive it, because
  a few glass pieces are fine but long glass-card lists can struggle.
- **Blue file names open readable pages.** Repository file names use the
  primary colour; tapping one opens that exact file in-app to read.
- **Scaling first.** Phone-scaled spacing/type, 48 dp tap targets, adaptive
  density/font scale preserved; one-screen login/setup still fits.

## Tokens (single source of truth)

Defined in `ui/theme/RockSpacing.kt`, `ui/theme/RockSurface.kt` and
`ui/theme/Theme.kt`:

| Token | Values |
| --- | --- |
| Spacing (`RockSpacing`) | 4 / 8 / 12 / 16 / 22 / 28 / 36 dp, screen gutter 18 |
| Radius (`RockRadius`) | xs 8 · sm 14 · md 20 (cards) · lg 28 · xl 36 · pill |
| Border (`RockBorderWidth`) | 1 dp, soft `outlineVariant` |
| Elevation (`RockElevation`) | flat 0 · raised 3 · overlay 8 |
| Type (`rockTypography`) | Complete compact M3 scale (display 36/32/27 through label 11.5), semibold titles, tabular numerals |
| Colour | Role-based M3; container/on-container, fixed, inverse, tint, scrim derived tonally; dynamic wallpaper colour preserved |

Material `Shapes` and `RockShapes` resolve to the same expressive radius
scale, so built-in components and custom cards match. The Appearance shape
preset scales the whole scale together; no option is removed.

## Rules for new screens

1. Use `RockRadius` / `RockSpacing` tokens — no literal radii.
2. Use colour roles — no hardcoded hex outside `ui/theme`.
3. One accent action per surface; everything else tonal/neutral.
4. Keep tap targets at least 48 dp and primary text at `bodyMedium`+.
5. Every button must do a real in-app action where the GitHub API allows;
   website-only or paid-only actions say so honestly instead of faking it.

## Default neat style (every screen)

- Header: `headlineSmall` semibold title + `bodyMedium` muted subtitle.
- Section header: small uppercase muted label.
- Rows: tonal icon chip (`surfaceContainerHigh`), accent only when selected.
- Empty/loading/error: tonal bordered card, semibold title, one action.
- Buttons/chips/dialogs/sheets share the expressive radius scale;
  selected = `primaryContainer`.
- While scrolling, only the navigation bar stays; search returns on stop.

## GitHub theme

Appearance > Design style > **GitHub** applies Primer product principles in
GitHub Rock's own implementation: flat neutral canvas, bordered solid
surfaces, compact radii, green primary actions, blue secondary links and
matching code colours in light and dark mode. It removes no option; choosing
another design style restores that style's surface, shape and background
choices.

## 2027 Material 3 Expressive motion & optics

Implemented in `ui/motion/FluidDesignMath.kt` and `ui/motion/FluidMotionPrimitives.kt`,
and applied across **Home**, **Repositories**, **Builds**, **Downloads**,
**Profile**, **Settings**, and **Explore** (honouring `reduceMotion` and
`lowPerformance`):

1. **Clear glass lens tab pill** — `PremiumBottomBar` / `PremiumNavItem` slide a
   refractive crystal lens that magnifies, lifts, and bends icons optically as
   it glides across them (`FluidDesignMath.lensTransformForItem`).
2. **Progressive 0→20 px top-edge header blur** — `RockProgressiveBlurHeaderBox`
   and `RockFloatingHeaderBar` blur scrolled content strongest near the top
   edge using Compose `GraphicsLayer` + `RenderEffect` on API 31+ with a
   multi-stop frosted gradient fallback on API 29–30.
3. **Morphing search dock** — tapping the circular Search button shrinks the
   tab bar to one active-tab pill while morphing the button into an inline
   glass search bar with an origin-growing OS picker.
4. **Flick-velocity carousel snap** — `rememberVelocitySnapFlingBehavior` uses
   release speed to pick which card `HomeFeaturedCarousel` lands on.
5. **Half-speed elastic overscroll** — `Modifier.elasticOverscroll` drags at
   0.5× speed past the edge with asymptotic damping and springs back on release.
6. **Tilt-reactive glass highlights** — `ProvideTiltSpecular` publishes a
   single lifecycle-aware gravity/accelerometer vector via `LocalTiltSpecular`,
   shifting specular blooms on `GlassCard`, the tab lens, switch knobs, and
   the live island.
7. **Origin-growing menus** — `RockOriginMenu` / `RockOriginMenuItem` grow
   directly out of the tapped button's `TransformOrigin` and close back into it.
8. **Droplet switch knob** — `RockDropSwitch` squashes and stretches its knob
   like a liquid drop proportional to slide velocity.
9. **1-second hold-to-book button** — `RockHoldBookButton` fills over 1 s while
   held (persisted via `BookmarkStore`); releasing early drains proportionally.
10. **Dynamic live island** — `ProvideLiveIsland` / `RockLiveIsland` grows from
    a top safe-edge pill into a live card after booking or actions, then
    shrinks smoothly back.


## Material 3 Expressive component follow-up (2026/27)

The merged #684 redesign already provides the cobalt/violet/mint tonal roles,
dynamic wallpaper colour, organic shapes, grouped containers, wavy build
progress and the fluid-motion system above. This follow-up uses the official
Compose Material 3 Expressive APIs for the remaining design-system pieces:

- **Motion scheme:** `MaterialTheme` now uses `MotionScheme.expressive()`
  spring physics for built-in components. Reduce Motion and the GitHub
  (Primer) design style use `MotionScheme.standard()` instead; custom Rock
  motion still honours Reduce Motion and low-performance settings.
- **Emphasized typography:** every baseline type style has its Material 3
  Expressive emphasized variant at the same compact size, line height and
  tracking, one weight step stronger. Screen/section/hero headers and the
  selected connected-button label use the emphasized styles, so hierarchy
  improves without growing one-screen login/setup or dense lists.
- **Connected button groups:** `RockSegmentedBar` is now the official
  `ButtonGroup` with connected `ToggleButton`s (leading/middle/trailing
  shapes, checked shape morphing, pressed-width animation, 48 dp targets and
  an overflow menu for narrow screens/large fonts). Its API and mutually
  exclusive selection behaviour are unchanged, so My/Public and every other
  segmented option keep working exactly as before.
- **Loading:** the default Spinner style is the official contained loading
  indicator (shape morphing in a tonal container), determinate ring progress
  morphs with the measured value, and Linear/determinate bars use the wavy
  progress indicator. Reduce Motion keeps static/flat indicators, and every
  other selectable loading style is preserved.
- **Navigation stays GitHub Rock's own:** the transparent iOS-style capsule
  navigation bar (no background band, content scrolling under it, search
  returning when scrolling stops) is kept instead of replacing it with a
  floating toolbar, because that behaviour is a standing product rule.
- **Accessibility:** 48 dp minimum targets on connected buttons, selected
  state is never colour-only (shape + emphasized label + checked semantics),
  contrast-checked colour roles, and adaptive density/font scaling are
  preserved. The Compose BOM moves to 2026.12.00 (Material 3 1.5.0) because
  the previous BOM's Material 3 1.4.0 kept the Expressive components
  internal/absent; the still-experimental loading-indicator APIs are opted
  into explicitly at each use site.

## Material 3 Expressive / Liquid Glass and compact smoothness

Appearance and setup present **Material 3 Expressive** and **Liquid Glass**
first, in that order. Every existing design style remains available after
them, and switching back restores the previous surface and shape choices.
There is no separate Blur or Display background style option: the background
follows the design style, and Liquid Glass always uses the app-wide glass
canvas, so translucent layered surfaces,
specular edges and depth are visible across screens in light and dark mode.
It does not run a real-time blur for every list item; the root canvas,
translucent surfaces and sheen provide the glass depth with a safe fallback,
and Reduce Motion removes animated glow and decorative motion.

The default scale is more compact and neat: screen gutter 16 dp, large
spacing 20/24/30 dp, card radii 18/24/30 dp, smaller display/headline type,
and lower Liquid Glass shape floors. Body text and 48 dp interactive targets
stay readable and accessible; adaptive density/font caps still protect
small screens, large fonts and one-screen login/setup.

Performance rules for this design: animated background glow updates at most
ten times per second with smaller glow areas; download progress publishes at
most about once per 750 ms; completed APK parsing is keyed by completed-file
identity instead of every progress tick; download filter counts use one pass;
active download cards do not run continuous icon-float or determinate shimmer
animations. Phone testing is still required before claiming a lag-free feel.

One-time-code login opens GitHub authorization in a minimized
partial-height Custom Tab browser sheet (about 72% of screen height,
adjustable, background interaction enabled) when the installed browser
supports Partial Custom Tabs. The code remains visible in GitHub-Rock, is
copied automatically, and polling continues behind the sheet; closing it
returns to the same login state. Browsers without partial-height support open
a normal Custom Tab, and devices without a Custom Tabs provider fall back to
the GitHub app/browser for the validated device-verification URL.

Gallery background images use the system photo picker (no broad storage
permission). The chosen image is copied privately at a maximum 1440 px side
with sampled decoding and EXIF rotation, then shown behind Material 3
Expressive and Liquid Glass with preview, Crop/Fit, Center/Top/Bottom,
dim-for-readability and blur controls, plus Remove/reset. Blur uses the
platform blur on Android 12+ and safely falls back to dim-only below that.

## Obsidian Blueprint (2027) — Profile & Settings

- **Selectable preset (`ThemeStyle.ObsidianBlueprint`)**: matte carbon
  (`#0A0B0D`) in dark mode and warm paper (`#F5F5F0`) in light mode, subtle
  28 dp hairline grid drawn on the single root canvas (`RockDisplayBackground`),
  crisp 1 dp outlines, flat elevation, acid-lime (`#C2F84F`) / forest
  (`#2D5A00`) signal accent, and balanced radii (shape scale capped at `0.56f`).
  Material 3 Expressive (`ThemeStyle.Clean`) remains the default; every existing
  style remains selectable.
- **Developer Passport Profile (`ProfileScreen.kt`)**: horizontal hero card
  with mode pill, handle, bio, organic/rounded avatar and tabular 3-cell
  metric strip (`Repos`, `Followers`, `Following`); asymmetric `3:2` / `2:3`
  Bento `Library` grid; compact 2-column `Updates` pair; and indexed hairline
  `App` / `Account` directory (`01`..`04`) without duplicating `Tweaks` and
  `GitHub settings`.
- **Command Settings (`GitHubSettingsScreen.kt`)**: search-first settings
  index with live filtering and inline quick toggles, honest 3-cell trust &
  sync strip (`Alerts`, `Sync`, `Account`), blocked-permission banner,
  undo-safe quick-control switches (`SnackbarHost` Undo), and 5 indexed
  collapsible modules (`01` Identity & Forges, `02` Surface & Optics,
  `03` Signals & Workflows, `04` Runtime & Storage, `05` Security, Backup &
  About). Modules `01` and `02` start expanded so account and `App customization`
  stay immediately reachable.

