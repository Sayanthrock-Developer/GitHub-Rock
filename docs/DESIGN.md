# GitHub Rock design language — Material 3 Expressive

One newest design language for the whole app. Screens choose semantic roles;
they never invent their own radius, spacing, border or colour. Every existing
option stays — only the visual language changes.

## Principles

- **Material 3 Expressive structure, GitHub Primer colour roles.** Tonal
  surface-container layers, larger friendly radii, generous spacing, one
  blue accent (`#2F81F7` dark / `#0969DA` light) plus the user's selected
  accent/dynamic colour. Accent means interactive or selected.
- **Tonal separation, soft edges.** Cards sit on `surfaceContainerLow`,
  controls on `surfaceContainer`, elevated/navigation on
  `surfaceContainerHigh`, sheets on `surfaceContainerLow`, code on
  `surfaceContainerLowest`, with a soft 1 dp `outlineVariant` edge.
- **Transparent iOS-style navigation bar** stays: only the capsule itself,
  content scrolls under it, no full background band, and the last item on
  every screen stays fully visible above it.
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
