# Liquid Aurora Redesign

Liquid Aurora is GitHub Rock's default visual direction, applied through the
shared design system so every screen inherits the updated look while keeping
all 20 theme styles, 10 navigation bar styles, fonts, and presets selectable.

## Default Tokens (`AppPreferences.kt` & `Theme.kt`)

- **Theme style**: `ThemeStyle.LiquidGlass` (refined midnight-navy dark canvas `#060C18`, aurora-ice light canvas `#EEF6FF`, stepped translucent glass containers, indigo secondary, teal tertiary)
- **Display background**: `DisplayBackgroundStyle.GlassCanvas` with `glowAnimated = true` (single root 3-orb radial wash; respects reduced-motion)
- **Glass blur**: `GlassBlur.Medium` (`12dp` simulated translucency with readable contrast floors; zero per-item real-time blur)
- **Shape preset**: `RockShapePreset.ExtraRounded` (`scale = 0.82f`)
- **Navigation bar**: `NavigationBarStyle.GlassDock`

## Shared Component Updates

- **`DisplayBackground.kt`**: Lifted the single root 3-orb radial Aurora glow slightly so layered glass surfaces read clearly across Dark, Light, and AMOLED modes.
- **`RockNavigationChrome.kt`**: Upgraded `GlassDock` with a contrast-safe translucent surface (`0.76f`), `.liquidGlassSpecular(barShape)` refractive rim, `CircleShape` active pill with a `primary` → `secondary` horizontal gradient, and crisp `onPrimary` active iconography.
- **`StandardComponents.kt`**: Added `.liquidGlassSpecular(headerShape)` and soft elevation to `StandardScreenHeader` so the curved floating top header matches cards and the navigation dock.

## Compatibility

- All existing `ThemeStyle` (20), `NavigationBarStyle` (10), `DisplayBackgroundStyle` (5), `GlassBlur` (4), `RockShapePreset` (6), font, and preset choices remain intact and persisted.
- Users with saved preferences keep their explicit choices; fresh installs and `resetAppearance()` inherit Liquid Aurora.
