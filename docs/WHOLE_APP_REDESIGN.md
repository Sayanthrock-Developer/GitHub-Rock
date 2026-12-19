# Whole-app redesign (Rock 2.0)

One coherent new look for the whole GitHub Rock app, applied through the
shared design system so every screen changes together — Home/Explore,
Repositories, Builds, Downloads, Profile, Settings/Tweaks, repository
detail/hub, Login/Setup, Notifications and App info all consume these
shared theme/component layers. Screens were not each rewritten; they
inherit the new look from:

- `ui/theme/Theme.kt` — larger Material shapes; the default Clean style
  gets a tinted canvas, lifted cards and accent-tinted outlines in light
  and dark. Every other theme style keeps its own palette, so selecting
  a theme still makes everything look different. AMOLED true-black and
  surface/nav styles are unchanged in behaviour.
- `ui/theme/Type.kt` — larger display/headline/title/body type with
  airier line heights, respecting the chosen font family and weight.
- `ui/theme/RockSurface.kt` — larger card/sheet/navigation radii and an
  accent-tinted card border in every theme.
- `ui/theme/RockSpacing.kt` — wider 18 dp screen gutter (curved-edge safe).
- `ui/components/GlassComponents.kt` — every GlassCard gains a soft
  accent wash, an accent keyline and soft shadow. Gradient only, never
  per-item real-time blur, so lists stay smooth.
- `ui/components/StandardComponents.kt` — headers with accent bar,
  section headers with accent dot, settings rows that wrap instead of
  truncating, squircle search bar, solid-primary selected filter pills,
  rounded segmented bar, accent-bordered stat tiles.
- `ui/components/RepositoryVisuals.kt` — repository gallery cards wrap
  long names, show more description, pill metrics.
- `ui/navigation/RockNavigationChrome.kt` — taller floating bar, larger
  radius, solid primary selected indicator with onPrimary content, soft
  shadow; all navigation styles, badges and labels preserved.
- Profile Repositories screen — new toolbar (header, clearable search,
  wrapping All/Sources/Forks/Apps filters with real counts) and new
  repository cards (avatar, wrapping name, badges, topics, metrics,
  IST updated date), plus a clear-search empty state.

Every existing option, action, state and callback is preserved. No fake
data or toggles were added.
