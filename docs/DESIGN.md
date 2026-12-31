# GitHub Rock design language — Primer Material

One design language for the whole app. Screens choose semantic roles;
they never invent their own radius, spacing, border or colour.

## Principles

- **Material 3 structure, GitHub Primer colour roles.** Neutral canvas,
  flat bordered surfaces, one blue accent (`#2F81F7` dark / `#0969DA`
  light). Accent colour means interactive or selected — it is never
  sprayed on every card edge.
- **No decoration by default.** No animated glow, no gradient canvas,
  no translucent-everything glass, no wallpaper dynamic colour. Those
  remain selectable in Appearance for people who want them.
- **Separation by border, not shadow.** Cards sit flat with a single
  1 dp `outlineVariant` border.
- **Transparent iOS-style navigation bar** stays: content scrolls
  under it, no full background band behind it.

## Tokens (single source of truth)

Defined in `ui/theme/RockSpacing.kt`, `ui/theme/RockSurface.kt` and
`ui/theme/Theme.kt`:

| Token | Values |
| --- | --- |
| Spacing (`RockSpacing`) | 4 / 8 / 12 / 16 / 20 / 24 / 32 dp, screen gutter 16 |
| Radius (`RockRadius`) | xs 6 · sm 10 · md 14 (cards) · lg 20 · xl 28 · pill |
| Border (`RockBorderWidth`) | 1 dp, `outlineVariant` |
| Elevation (`RockElevation`) | flat 0 · raised 2 · overlay 6 |
| Type (`rockTypography`) | Complete compact M3 scale (display 36/32/27 through label 11.5), semibold titles, tabular numerals for counts |
| Colour | Primer dark `#0D1117 / #161B22 / #30363D`, light `#F6F8FA / #FFFFFF / #D0D7DE` |

Material `Shapes` and `RockShapes` resolve to the same radius scale,
so built-in components and custom cards match. The shape preset in
Appearance scales the whole scale together; Rounded is the default
(6 / 10 / 14 / 20 / 28 dp, matching `RockRadius`).

Colour is role-based Material 3, not screen-local hex: primary,
secondary, tertiary and error each have container/on-container roles;
fixed/fixed-dim, inverse, surface dim/bright, surface tint and scrim are
derived tonally from the selected style's key colours so no Compose
baseline colour leaks into a selectable theme. Dynamic wallpaper colour
with the default Clean style preserves Android's complete tonal scheme;
choosing another style keeps that style's canvas and derives its missing
roles from its own key colours. Every on-role is contrast-checked after
style, true-black and glass transforms.

## Rules for new screens

1. Use `RockRadius` / `RockSpacing` tokens — no literal radii, no
   odd-number padding.
2. Use colour roles (`surface`, `outlineVariant`, `onSurfaceVariant`,
   `primary`…) — no hardcoded hex outside `ui/theme`.
3. One accent action per surface; everything else neutral.
4. Keep tap targets at least 48 dp and text at `bodyMedium` or above
   for primary content.

## Default neat style (every screen)

- Screen header: plain `headlineSmall` semibold title + `bodyMedium`
  muted subtitle on the canvas. No header card, gradient or glow.
- Section header: small uppercase muted label, GitHub-style. Content
  carries the emphasis.
- List/settings rows: neutral icon chip (`surfaceContainerHigh`),
  accent only for the selected state or the one primary action.
- Empty/loading/error states: flat bordered card, neutral icon chip,
  semibold title, muted explanation, one tonal action.
- Buttons/chips/dialogs/sheets use the same radius scale and flat
  surfaces; selected = `primaryContainer`, never a coloured border
  sprayed on unselected items.
- While scrolling, only the navigation bar stays: the search row
  collapses into it and returns when scrolling stops.
