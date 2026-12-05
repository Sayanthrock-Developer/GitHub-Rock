# Soft polish pass

A focused UI/UX pass across the five main tabs and the core repository, profile,
settings and download surfaces. The goal is a calmer, more iOS-like feel without
changing GitHub Rock's charcoal/accent identity or removing features.

## Foundation

- Added `RockSpacing` (`ui/theme/RockSpacing.kt`) as the single 4/8/12/16/20/24/32 dp
  spacing scale. Screen gutters are 16 dp and top-level content padding now comes
  from the same tokens.
- Capped typography at `FontWeight.Bold` (700). The "Bold" preference no longer
  reaches ExtraBold/Black, and direct `FontWeight.Black`/`ExtraBold` usages in
  screens were folded into Bold.
- Tightened large-title tracking slightly and reduced the display/headline sizes
  so long repository names fit better on narrow phones.
- `StandardScreenHeader` is now the common large title (`headlineLarge`, Bold,
  supporting subtitle) for Home, Repositories, Builds, Profile and other screens.
- `GlassCard` and settings rows consume the spacing scale instead of one-off values.

## Navigation

- Fresh installs (no saved choice) default to the quiet `Ios` navigation bar.
  Existing users who picked a style keep their saved style.
- The five bottom-bar destinations, accessibility labels, selection semantics,
  slide gesture and six selectable styles are unchanged.
- `Explore` is now reachable from the Home large-title row instead of adding a
  sixth tab. The existing Explore screen, search and filters are reused.

## Tabs

- **Home**: shared large title with a short subtitle, an Explore entry point,
  spacing-token layout. The silent `.take(30)` feed cap was removed so the count
  shown in the results header matches the list.
- **Repositories**: shared large title and count subtitle, tokenised content
  padding and section gaps; search/filter/create/hidden flows untouched.
- **Builds**: inherits the larger shared header; no workflow behaviour changed.
- **Downloads**: tokenised padding, softer header hierarchy and body copy; the
  filter, action sheet, install/inspect and empty states are unchanged.
- **Profile**: shared large title and subtitle, tokenised gutters and group gaps.

## Details and settings

- Repository hub content uses the shared screen gutters and section rhythm,
  including the release picker, platform tiles, asset rows, protection card,
  stats, README markdown blocks and the translation dialogs.
- Native profile uses the same gutters and section spacing.
- Account settings uses tokenised padding and keeps the existing settings groups.
- Appearance settings now places its top-level list spacing, accent picker,
  font family cards, color-mode preview, surface controls and typography preview
  on the shared scale.
- Build detail sheet, workflow code panel, run frame and status messages use the
  same spacing tokens.
- Detail top bars keep their opaque theme background for consistent contrast.

## Verification

- `./gradlew :app:compileDebugKotlin --offline`
- `./gradlew :app:testDebugUnitTest --offline`
- `./gradlew :app:compileDebugAndroidTestKotlin --offline`

All three pass with JDK 17. On-device visual checks still need a connected phone
or emulator; no device was available during this pass.

## Deferred

- On-device screenshot review of every theme, nav style, font size and display
  size combination.
- Removing unreachable legacy screens. `RepositoryDetailScreen` is still used by
  `RepositoryDetailSectionScreen`, and `RepositoryShowcaseScreen` has an
  instrumentation test, so cleanup needs a separate, verified change.
