package com.sayanthrock.githubrock.ui.theme

import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.data.settings.*
import com.sayanthrock.githubrock.ui.layout.adaptiveDensityScale
import com.sayanthrock.githubrock.ui.layout.adaptiveFontScale
import com.wexpa.liquidglass.LiquidGlassTheme
import kotlin.math.pow

val LocalRemoteImagesEnabled = staticCompositionLocalOf { true }
val LocalRemoteImageShape = staticCompositionLocalOf { RemoteImageShape.Rounded }
val LocalRemoteImagePlaceholder = staticCompositionLocalOf { RemoteImagePlaceholder.Initials }
val LocalLoadingStyle = staticCompositionLocalOf { LoadingStyle.Spinner }
val LocalLoadingStyleByLocation = staticCompositionLocalOf<Map<LoadingLocation, LoadingStyle>> { emptyMap() }

/**
 * Makes loading indicators inside [content] use the animation chosen for
 * [location], falling back to the global style when none was chosen.
 */
@Composable
fun ProvideLoadingLocation(location: LoadingLocation?, content: @Composable () -> Unit) {
    val global = LocalLoadingStyle.current
    val byLocation = LocalLoadingStyleByLocation.current
    CompositionLocalProvider(LocalLoadingStyle provides (location?.let { byLocation[it] } ?: global)) { content() }
}
val LocalReduceMotion = staticCompositionLocalOf { false }

/**
 * True only when the LiquidGlass 1.0.0 tab-bar refraction may run: Android 13+
 * (AGSL shaders), Reduce Motion off, not a low-performance/battery-saver
 * device, and not the flat GitHub theme. The navigation bar is the only
 * consumer; repository/long lists never get glass refraction.
 */
val LocalLiquidGlassTabBar = staticCompositionLocalOf { false }
val LocalObsidianBlueprint = staticCompositionLocalOf { false }
val LocalCodeColorStyle = staticCompositionLocalOf { CodeColorStyle.Classic }
val LocalLogDisplayStyle = staticCompositionLocalOf { LogDisplayStyle.Terminal }

/**
 * Theme-aware warning ink. Amber needs a darker tone in light mode and a lighter
 * tone in dark mode to stay legible on both backgrounds.
 */
@Composable
fun rockWarningColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        Color(0xFFE3B341)
    } else {
        Color(0xFF9A6700)
    }

data class CodeColors(val keyword: Color, val string: Color, val comment: Color, val number: Color, val type: Color, val property: Color)
val LocalCodeColors = staticCompositionLocalOf { CodeColors(Color(0xFF79B8FF), Color(0xFF85E89D), Color(0xFF8B949E), Color(0xFFFFAB70), Color(0xFFBC8CFF), Color(0xFFFF7B72)) }

private data class AccentPalette(val dark: Color, val darkContainer: Color, val light: Color, val lightContainer: Color, val onDark: Color, val onDarkContainer: Color, val onLight: Color, val onLightContainer: Color)
private fun AccentPalette(dark: Color, darkContainer: Color, light: Color, lightContainer: Color) = AccentPalette(dark, darkContainer, light, lightContainer, Color(0xFF071012), dark, Color.White, Color(0xFF102A2D))

private fun AccentColor.palette(): AccentPalette = when (this) {
    AccentColor.DefaultGitHubRock -> AccentPalette(
        dark = Color(0xFF96B8FF),
        darkContainer = Color(0xFF1E3F99),
        light = Color(0xFF2D5BFF),
        lightContainer = Color(0xFFDCE3FF),
        onDark = Color(0xFF051E5C),
        onDarkContainer = Color(0xFFDCE7FF),
        onLight = Color.White,
        onLightContainer = Color(0xFF081F73)
    )
    AccentColor.Cyan -> AccentPalette(Color(0xFF52D3DC), Color(0xFF143F43), Color(0xFF007A83), Color(0xFFB7EEF1))
    AccentColor.Red, AccentColor.Coral -> AccentPalette(Color(0xFFFF8B86), Color(0xFF5A2422), Color(0xFFB42318), Color(0xFFFFE2DE))
    AccentColor.Orange -> AccentPalette(Color(0xFFFFA657), Color(0xFF553018), Color(0xFFBC4C00), Color(0xFFFFE2C6))
    AccentColor.Yellow, AccentColor.Amber -> AccentPalette(Color(0xFFF2CC60), Color(0xFF4E3D0D), Color(0xFF7A5D00), Color(0xFFFFEDB0))
    AccentColor.Green, AccentColor.Emerald -> AccentPalette(Color(0xFF56D364), Color(0xFF173D25), Color(0xFF1A7F37), Color(0xFFDAFBE1))
    AccentColor.Teal -> AccentPalette(Color(0xFF5DD6C7), Color(0xFF123D39), Color(0xFF087F73), Color(0xFFC5F3EC))
    AccentColor.Blue -> AccentPalette(Color(0xFF79B8FF), Color(0xFF173B63), Color(0xFF0969DA), Color(0xFFDDF4FF))
    AccentColor.Indigo, AccentColor.Violet -> AccentPalette(Color(0xFFB7A1FF), Color(0xFF34215E), Color(0xFF5E5CE6), Color(0xFFE8E5FF))
    AccentColor.Purple -> AccentPalette(Color(0xFFD0A8FF), Color(0xFF43215F), Color(0xFF8250DF), Color(0xFFEFE3FF))
    AccentColor.Pink, AccentColor.Rose -> AccentPalette(Color(0xFFFF9BC1), Color(0xFF5A2338), Color(0xFFBF3989), Color(0xFFFFE5F1))
    AccentColor.Custom -> AccentColor.DefaultGitHubRock.palette()
}

internal fun parseAccentHex(value: String): Color? {
    val raw = value.trim().removePrefix("#")
    if (raw.length != 6 && raw.length != 8) return null
    if (!raw.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    return runCatching { Color(AndroidColor.parseColor("#$raw")) }.getOrNull()?.copy(alpha = 1f)
}

private fun customPalette(hex: String): AccentPalette? {
    val base = parseAccentHex(hex) ?: return null
    val luminance = .2126f * base.red + .7152f * base.green + .0722f * base.blue
    val darkPrimary = if (luminance < .48f) base.copy(red = (base.red + .18f).coerceAtMost(1f), green = (base.green + .18f).coerceAtMost(1f), blue = (base.blue + .18f).coerceAtMost(1f)) else base.copy(red = base.red * .82f, green = base.green * .82f, blue = base.blue * .82f)
    val lightPrimary = if (luminance > .52f) base.copy(red = base.red * .65f, green = base.green * .65f, blue = base.blue * .65f) else base
    val darkContainer = Color(base.red * .30f, base.green * .30f, base.blue * .30f, 1f)
    val lightContainer = Color(base.red * .16f + .84f, base.green * .16f + .84f, base.blue * .16f + .84f, 1f)
    val onDark = Color.White
    val onLight = if (relativeLuminance(lightPrimary) > .55f) RockLightText else RockDarkText
    val onDarkContainer = Color.White
    val onLightContainer = RockLightText
    return AccentPalette(darkPrimary, darkContainer, lightPrimary, lightContainer, onDark, onDarkContainer, onLight, onLightContainer)
}

private fun relativeLuminance(color: Color): Float {
    fun channel(value: Float): Float = if (value <= .03928f) value / 12.92f else (((value + .055f) / 1.055f).toDouble().pow(2.4)).toFloat()
    return .2126f * channel(color.red) + .7152f * channel(color.green) + .0722f * channel(color.blue)
}

private fun accentPalette(accentColor: AccentColor, customAccentHex: String?): AccentPalette = if (accentColor == AccentColor.Custom) customAccentHex?.let(::customPalette) ?: accentColor.palette() else accentColor.palette()
internal fun darkColors(accentColor: AccentColor, customAccentHex: String?) = accentPalette(accentColor, customAccentHex).let { a ->
    darkColorScheme(
        primary = a.dark,
        onPrimary = a.onDark,
        primaryContainer = a.darkContainer,
        onPrimaryContainer = a.onDarkContainer,
        secondary = Color(0xFFCBB8FF),
        onSecondary = Color(0xFF2D176B),
        secondaryContainer = Color(0xFF42317B),
        onSecondaryContainer = Color(0xFFEBE2FF),
        tertiary = Color(0xFF6FE39A),
        onTertiary = Color(0xFF04391B),
        tertiaryContainer = Color(0xFF135230),
        onTertiaryContainer = Color(0xFFB7F7CA),
        background = Color(0xFF0E0F18),
        surface = Color(0xFF12131F),
        surfaceVariant = Color(0xFF202338),
        surfaceContainerLowest = Color(0xFF090A11),
        surfaceContainerLow = Color(0xFF161828),
        surfaceContainer = Color(0xFF1D2034),
        surfaceContainerHigh = Color(0xFF262A44),
        surfaceContainerHighest = Color(0xFF313655),
        outline = Color(0xFF4A4E70),
        outlineVariant = Color(0xFF2D314B),
        error = Color(0xFFFF8F8A),
        onBackground = Color(0xFFE8E9F6),
        onSurface = Color(0xFFE8E9F6),
        onSurfaceVariant = Color(0xFFB7BBD4)
    )
}
internal fun lightColors(accentColor: AccentColor, customAccentHex: String?) = accentPalette(accentColor, customAccentHex).let { a ->
    lightColorScheme(
        primary = a.light,
        onPrimary = a.onLight,
        primaryContainer = a.lightContainer,
        onPrimaryContainer = a.onLightContainer,
        secondary = Color(0xFF6941C6),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFECDCFF),
        onSecondaryContainer = Color(0xFF290868),
        tertiary = Color(0xFF0B875B),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFC2F7DC),
        onTertiaryContainer = Color(0xFF003822),
        background = Color(0xFFF4F4FF),
        surface = Color(0xFFF9F9FF),
        surfaceVariant = Color(0xFFE5E6F8),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFECEEFF),
        surfaceContainer = Color(0xFFE5E6FA),
        surfaceContainerHigh = Color(0xFFDCDEF5),
        surfaceContainerHighest = Color(0xFFD2D4EE),
        outline = Color(0xFF747896),
        outlineVariant = Color(0xFFC8CBE2),
        error = RockLightRed,
        onBackground = Color(0xFF181A2C),
        onSurface = Color(0xFF181A2C),
        onSurfaceVariant = Color(0xFF4A4E6B)
    )
}

internal fun shapesFor(scale: Float): Shapes {
    val safe = if (scale.isFinite()) scale.coerceIn(0f, 1f) else 0.72f
    fun radius(max: Float): androidx.compose.ui.unit.Dp = (max * safe).dp
    return Shapes(
        extraSmall = RoundedCornerShape(radius(12f)),
        small = RoundedCornerShape(radius(20f)),
        medium = RoundedCornerShape(radius(24f)),
        large = RoundedCornerShape(radius(32f)),
        extraLarge = RoundedCornerShape(radius(40f))
    )
}


/** Linear tonal blend used to derive container/fixed roles from a key colour. */
private fun blend(base: Color, overlay: Color, overlayFraction: Float): Color {
    val f = overlayFraction.coerceIn(0f, 1f)
    return Color(
        red = base.red + (overlay.red - base.red) * f,
        green = base.green + (overlay.green - base.green) * f,
        blue = base.blue + (overlay.blue - base.blue) * f,
        alpha = 1f
    )
}

/**
 * Completes every Material 3 colour role from the resolved key colours.
 *
 * Several selectable styles intentionally override only their canvas and key
 * colours. Without this step, Compose's baseline container, inverse, fixed,
 * error-container, tint and scrim roles leak into those styles (for example a
 * baseline violet error container inside a green or monochrome theme). Deriving
 * the remaining roles tonally from primary/secondary/tertiary/error keeps each
 * existing Appearance option intact while making built-in Material components
 * and custom Rock surfaces speak the same colour language.
 *
 * Dynamic wallpaper colour with the default Clean style bypasses this function:
 * Android already supplies a complete tonal scheme there.
 */
internal fun ColorScheme.completeMaterial3Roles(dark: Boolean): ColorScheme {
    fun container(role: Color): Color = blend(surface, role, if (dark) 0.30f else 0.16f)
    fun onContainer(role: Color): Color =
        if (dark) blend(role, Color.White, 0.62f) else blend(role, Color.Black, 0.58f)
    fun fixed(role: Color): Color = blend(Color.White, role, 0.28f)
    fun fixedDim(role: Color): Color = blend(Color.White, role, 0.44f)
    fun onFixed(role: Color): Color = blend(Color.Black, role, 0.30f)
    fun onFixedVariant(role: Color): Color = blend(Color.Black, role, 0.48f)

    val primaryFixedRole = fixed(primary)
    return copy(
        primaryContainer = container(primary),
        onPrimaryContainer = onContainer(primary),
        secondaryContainer = container(secondary),
        onSecondaryContainer = onContainer(secondary),
        tertiaryContainer = container(tertiary),
        onTertiaryContainer = onContainer(tertiary),
        errorContainer = container(error),
        onErrorContainer = onContainer(error),
        primaryFixed = primaryFixedRole,
        primaryFixedDim = fixedDim(primary),
        onPrimaryFixed = onFixed(primary),
        onPrimaryFixedVariant = onFixedVariant(primary),
        secondaryFixed = fixed(secondary),
        secondaryFixedDim = fixedDim(secondary),
        onSecondaryFixed = onFixed(secondary),
        onSecondaryFixedVariant = onFixedVariant(secondary),
        tertiaryFixed = fixed(tertiary),
        tertiaryFixedDim = fixedDim(tertiary),
        onTertiaryFixed = onFixed(tertiary),
        onTertiaryFixedVariant = onFixedVariant(tertiary),
        surfaceDim = if (dark) surfaceContainerLowest else surfaceContainerHigh,
        surfaceBright = if (dark) surfaceContainerHighest else surface,
        surfaceTint = primary,
        inverseSurface = onSurface,
        inverseOnSurface = surface,
        inversePrimary = if (dark) primaryFixedRole else primary,
        scrim = Color.Black
    )
}

private fun contrastRatio(foreground: Color, background: Color): Float {
    val lighter = maxOf(relativeLuminance(foreground), relativeLuminance(background))
    val darker = minOf(relativeLuminance(foreground), relativeLuminance(background))
    return (lighter + 0.05f) / (darker + 0.05f)
}

internal fun ColorScheme.ensureTextContrast(): ColorScheme {
    val darkInk = Color(0xFF0B0D10)
    val lightInk = Color.White

    // Pick the candidate when it passes WCAG AA; otherwise fall back to whichever
    // of black/white is more readable on the resolved background. This keeps
    // custom accents and dynamic wallpapers legible in both light and dark mode.
    fun readable(candidate: Color, background: Color, minimum: Float): Color = when {
        contrastRatio(candidate, background) >= minimum -> candidate
        contrastRatio(lightInk, background) >= contrastRatio(darkInk, background) -> lightInk
        else -> darkInk
    }

    val safeOnBackground = readable(onBackground, background, 4.5f)
    val safeOnSurface = readable(onSurface, surface, 4.5f)
    val safeOnSurfaceVariant = readable(onSurfaceVariant, surfaceVariant, 4.5f)
    val safeOnPrimary = readable(onPrimary, primary, 4.5f)
    val safeOnPrimaryContainer = readable(onPrimaryContainer, primaryContainer, 4.5f)
    val safeOnSecondary = readable(onSecondary, secondary, 4.5f)
    val safeOnSecondaryContainer = readable(onSecondaryContainer, secondaryContainer, 4.5f)
    val safeOnTertiary = readable(onTertiary, tertiary, 4.5f)
    val safeOnTertiaryContainer = readable(onTertiaryContainer, tertiaryContainer, 4.5f)
    val safeOnError = readable(onError, error, 4.5f)
    val safeOnErrorContainer = readable(onErrorContainer, errorContainer, 4.5f)
    val safeInverseOnSurface = readable(inverseOnSurface, inverseSurface, 4.5f)
    val safeInversePrimary = readable(inversePrimary, inverseSurface, 3f)

    return copy(
        onBackground = safeOnBackground,
        onSurface = safeOnSurface,
        onSurfaceVariant = safeOnSurfaceVariant,
        onPrimary = safeOnPrimary,
        onPrimaryContainer = safeOnPrimaryContainer,
        onSecondary = safeOnSecondary,
        onSecondaryContainer = safeOnSecondaryContainer,
        onTertiary = safeOnTertiary,
        onTertiaryContainer = safeOnTertiaryContainer,
        onError = safeOnError,
        onErrorContainer = safeOnErrorContainer,
        onPrimaryFixed = readable(onPrimaryFixed, primaryFixed, 4.5f),
        onPrimaryFixedVariant = readable(onPrimaryFixedVariant, primaryFixed, 4.5f),
        onSecondaryFixed = readable(onSecondaryFixed, secondaryFixed, 4.5f),
        onSecondaryFixedVariant = readable(onSecondaryFixedVariant, secondaryFixed, 4.5f),
        onTertiaryFixed = readable(onTertiaryFixed, tertiaryFixed, 4.5f),
        onTertiaryFixedVariant = readable(onTertiaryFixedVariant, tertiaryFixed, 4.5f),
        inverseOnSurface = safeInverseOnSurface,
        inversePrimary = safeInversePrimary
    )
}

/**
 * Obsidian Blueprint (2027) palette: matte carbon or warm paper canvas with
 * crisp hairline surfaces and a single high-contrast acid-lime/forest signal.
 */
internal fun obsidianBlueprintColors(base: ColorScheme, dark: Boolean): ColorScheme = base.copy(
    background = if (dark) Color(0xFF0A0B0D) else Color(0xFFF5F5F0),
    surface = if (dark) Color(0xFF121417) else Color(0xFFFFFFFF),
    surfaceVariant = if (dark) Color(0xFF191C21) else Color(0xFFECECE5),
    surfaceContainerLowest = if (dark) Color(0xFF08090B) else Color(0xFFFFFFFF),
    surfaceContainerLow = if (dark) Color(0xFF121417) else Color(0xFFFFFFFF),
    surfaceContainer = if (dark) Color(0xFF191C21) else Color(0xFFECECE5),
    surfaceContainerHigh = if (dark) Color(0xFF22262D) else Color(0xFFE1E1D8),
    surfaceContainerHighest = if (dark) Color(0xFF2B3038) else Color(0xFFD6D6CB),
    outline = if (dark) Color(0xFF3D434D) else Color(0xFF767B82),
    outlineVariant = if (dark) Color(0xFF262A31) else Color(0xFFCECEC4),
    onBackground = if (dark) Color(0xFFF2F3EE) else Color(0xFF121316),
    onSurface = if (dark) Color(0xFFF2F3EE) else Color(0xFF121316),
    onSurfaceVariant = if (dark) Color(0xFF9BA1AA) else Color(0xFF565B63),
    primary = if (dark) Color(0xFFC2F84F) else Color(0xFF2D5A00),
    onPrimary = if (dark) Color(0xFF0B1200) else Color(0xFFFFFFFF),
    primaryContainer = if (dark) Color(0xFF243308) else Color(0xFFDFF4B8),
    onPrimaryContainer = if (dark) Color(0xFFD6FF80) else Color(0xFF152E00),
    secondary = if (dark) Color(0xFFE5E7E0) else Color(0xFF2F343C),
    onSecondary = if (dark) Color(0xFF141618) else Color(0xFFFFFFFF),
    secondaryContainer = if (dark) Color(0xFF252930) else Color(0xFFE3E4DD),
    onSecondaryContainer = if (dark) Color(0xFFF2F3EE) else Color(0xFF171A1F),
    tertiary = if (dark) Color(0xFF5AE48A) else Color(0xFF0E7A3D),
    onTertiary = if (dark) Color(0xFF042912) else Color(0xFFFFFFFF),
    tertiaryContainer = if (dark) Color(0xFF103A21) else Color(0xFFC8F4D8),
    onTertiaryContainer = if (dark) Color(0xFFA9F7C5) else Color(0xFF06381A),
    error = if (dark) Color(0xFFFF6E6A) else Color(0xFFB91C1C),
    onError = if (dark) Color(0xFF2B0706) else Color(0xFFFFFFFF),
    errorContainer = if (dark) Color(0xFF4A1C1A) else Color(0xFFFDE2E1),
    onErrorContainer = if (dark) Color(0xFFFFDAD8) else Color(0xFF5B0F0F)
)

private fun ColorScheme.applyStyle(style: ThemeStyle, dark: Boolean): ColorScheme = when (style) {
    ThemeStyle.Clean -> copy(
        // 2027 Material 3 Expressive (default design language): vibrant cobalt,
        // iris/violet secondary, and mint-emerald tertiary over rich indigo-tinted
        // tonal surface-container steps with zero harsh wireframe feel.
        // Primer product styling remains selectable via Appearance > GitHub.
        background = if (dark) Color(0xFF0E0F18) else Color(0xFFF4F4FF),
        surface = if (dark) Color(0xFF12131F) else Color(0xFFF9F9FF),
        surfaceVariant = if (dark) Color(0xFF202338) else Color(0xFFE5E6F8),
        surfaceContainerLowest = if (dark) Color(0xFF090A11) else Color.White,
        surfaceContainerLow = if (dark) Color(0xFF161828) else Color(0xFFECEEFF),
        surfaceContainer = if (dark) Color(0xFF1D2034) else Color(0xFFE5E6FA),
        surfaceContainerHigh = if (dark) Color(0xFF262A44) else Color(0xFFDCDEF5),
        surfaceContainerHighest = if (dark) Color(0xFF313655) else Color(0xFFD2D4EE),
        outline = if (dark) Color(0xFF4A4E70) else Color(0xFF747896),
        outlineVariant = if (dark) Color(0xFF2D314B) else Color(0xFFC8CBE2),
        onBackground = if (dark) Color(0xFFE8E9F6) else Color(0xFF181A2C),
        onSurface = if (dark) Color(0xFFE8E9F6) else Color(0xFF181A2C),
        onSurfaceVariant = if (dark) Color(0xFFB7BBD4) else Color(0xFF4A4E6B),
        secondary = if (dark) Color(0xFFCBB8FF) else Color(0xFF6941C6),
        tertiary = if (dark) Color(0xFF6FE39A) else Color(0xFF0B875B)
    )
    ThemeStyle.ObsidianBlueprint -> obsidianBlueprintColors(this, dark)
    ThemeStyle.RockSignature -> copy(background = if (dark) Color(0xFF000000) else Color(0xFFF2F2F7), surface = if (dark) Color(0xFF1C1C1E) else Color.White, surfaceVariant = if (dark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA), surfaceContainerLowest = if (dark) Color(0xFF000000) else Color.White, surfaceContainerLow = if (dark) Color(0xFF1C1C1E) else Color.White, surfaceContainer = if (dark) Color(0xFF1C1C1E) else Color.White, surfaceContainerHigh = if (dark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7), surfaceContainerHighest = if (dark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA), outline = if (dark) Color(0xFF48484A) else Color(0xFFC7C7CC), outlineVariant = if (dark) Color(0xFF38383A) else Color(0xFFD1D1D6), onBackground = if (dark) Color.White else Color(0xFF1C1C1E), onSurface = if (dark) Color.White else Color(0xFF1C1C1E), onSurfaceVariant = if (dark) Color(0xFFAEAEB2) else Color(0xFF636366), primary = if (dark) Color(0xFF0A84FF) else Color(0xFF007AFF), onPrimary = Color.White, primaryContainer = if (dark) Color(0xFF0A3D66) else Color(0xFFD6EBFF), onPrimaryContainer = if (dark) Color(0xFFD6EBFF) else Color(0xFF003A66), secondary = if (dark) Color(0xFF30D158) else Color(0xFF248A3D), tertiary = if (dark) Color(0xFFFF9F0A) else Color(0xFFB25000))
    ThemeStyle.LiquidGlass, ThemeStyle.LiquidGlassBeta -> copy(
        // Liquid Aurora: layered translucent glass surfaces over a luminous
        // 3-orb radial wash (drawn in RockDisplayBackground), with crisp
        // refractive outlines and readable contrast floors in light and dark.
        // No per-item real-time blur is used, keeping lists smooth.
        background = if (dark) Color(0xFF060C18) else Color(0xFFEEF6FF),
        surface = if (dark) Color(0xFF0F172A).copy(alpha = .72f) else Color.White.copy(alpha = .76f),
        surfaceVariant = if (dark) Color(0xFF1A2642).copy(alpha = .70f) else Color(0xFFDFEEFF).copy(alpha = .72f),
        surfaceContainerLowest = if (dark) Color(0xFF0A1120).copy(alpha = .80f) else Color.White.copy(alpha = .82f),
        surfaceContainerLow = if (dark) Color(0xFF0F192E).copy(alpha = .74f) else Color(0xFFF3F8FF).copy(alpha = .74f),
        surfaceContainer = if (dark) Color(0xFF14213B).copy(alpha = .76f) else Color(0xFFEAF3FF).copy(alpha = .76f),
        surfaceContainerHigh = if (dark) Color(0xFF1C2D4F).copy(alpha = .82f) else Color(0xFFDDEEFF).copy(alpha = .80f),
        surfaceContainerHighest = if (dark) Color(0xFF253A63).copy(alpha = .86f) else Color(0xFFCCE4FF).copy(alpha = .84f),
        outline = if (dark) Color(0xFF93C5FD).copy(alpha = .58f) else Color(0xFF60A5FA).copy(alpha = .52f),
        outlineVariant = if (dark) Color.White.copy(alpha = .22f) else Color.White.copy(alpha = .85f),
        onBackground = if (dark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
        onSurface = if (dark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
        onSurfaceVariant = if (dark) Color(0xFFC4D4EE) else Color(0xFF334B6E),
        secondary = if (dark) Color(0xFF818CF8) else Color(0xFF4F46E5),
        tertiary = if (dark) Color(0xFF2DD4BF) else Color(0xFF0D9488)
    )
    ThemeStyle.Studio -> copy(background = if (dark) Color(0xFF0B0E12) else Color(0xFFF6F7F9), surface = if (dark) Color(0xFF11161D) else Color.White, surfaceContainer = if (dark) Color(0xFF151B23) else Color(0xFFF0F2F5), surfaceContainerHigh = if (dark) Color(0xFF1B222C) else Color(0xFFE7EBF0))
    ThemeStyle.Midnight -> copy(background = if (dark) Color(0xFF070B14) else Color(0xFFF4F7FC), surface = if (dark) Color(0xFF0D1422) else Color.White, surfaceContainer = if (dark) Color(0xFF121C2D) else Color(0xFFEAF0FA), surfaceContainerHigh = if (dark) Color(0xFF19263A) else Color(0xFFDDE7F5), outlineVariant = primary.copy(alpha = .28f))
    ThemeStyle.Aurora -> copy(background = if (dark) Color(0xFF07110F) else Color(0xFFF4FBF8), surface = if (dark) Color(0xFF0D1A17) else Color.White, surfaceContainer = if (dark) Color(0xFF13231F) else Color(0xFFE8F6F0), surfaceContainerHigh = if (dark) Color(0xFF1A2E29) else Color(0xFFD9EEE6), outlineVariant = tertiary.copy(alpha = .30f))
    ThemeStyle.HighContrast -> copy(background = if (dark) RockDarkBackground else RockLightBackground, surface = if (dark) RockDarkSurface else RockLightSurface, surfaceContainer = if (dark) Color(0xFF0D0D0D) else Color(0xFFF4F4F4), surfaceContainerHigh = if (dark) Color(0xFF161616) else Color(0xFFEAEAEA), outline = if (dark) RockDarkText else RockLightText, outlineVariant = if (dark) Color(0xFFBDBDBD) else Color(0xFF2B2B2B), onBackground = if (dark) RockDarkText else RockLightText, onSurface = if (dark) RockDarkText else RockLightText, onSurfaceVariant = if (dark) Color(0xFFE3E3E3) else Color(0xFF222222))
    ThemeStyle.Obsidian -> copy(background = if (dark) Color(0xFF07080A) else Color(0xFFF5F6F8), surface = if (dark) Color(0xFF0D0F12) else Color(0xFFFCFCFD), surfaceVariant = if (dark) Color(0xFF111419) else Color(0xFFF0F2F5), surfaceContainerLowest = if (dark) Color(0xFF050608) else Color.White, surfaceContainerLow = if (dark) Color(0xFF0A0C0F) else Color(0xFFF7F8FA), surfaceContainer = if (dark) Color(0xFF12151A) else Color(0xFFF0F2F5), surfaceContainerHigh = if (dark) Color(0xFF191D23) else Color(0xFFE7EAF0), surfaceContainerHighest = if (dark) Color(0xFF222730) else Color(0xFFDCE1E8), outline = if (dark) Color(0xFF343B45) else Color(0xFFB8C0CA), outlineVariant = if (dark) Color(0xFF242A32) else Color(0xFFD9DEE5), onBackground = if (dark) Color(0xFFF1F3F5) else Color(0xFF16191D), onSurface = if (dark) Color(0xFFF1F3F5) else Color(0xFF16191D), onSurfaceVariant = if (dark) Color(0xFFAAB2BD) else Color(0xFF59636E))
    ThemeStyle.Nebula -> copy(background = if (dark) Color(0xFF0B0714) else Color(0xFFF7F3FF), surface = if (dark) Color(0xFF150E24) else Color.White, surfaceVariant = if (dark) Color(0xFF1E1533) else Color(0xFFEDE6FF), surfaceContainerLowest = if (dark) Color(0xFF080510) else Color.White, surfaceContainerLow = if (dark) Color(0xFF100A1C) else Color(0xFFFAF7FF), surfaceContainer = if (dark) Color(0xFF150E24) else Color(0xFFF3EEFF), surfaceContainerHigh = if (dark) Color(0xFF201736) else Color(0xFFE9E0FF), surfaceContainerHighest = if (dark) Color(0xFF2A1E47) else Color(0xFFDED1FF), outline = if (dark) Color(0xFF4A3A6B) else Color(0xFFA78BDB), outlineVariant = if (dark) Color(0xFF2E2347) else Color(0xFFD8CCF5), onBackground = if (dark) Color(0xFFF3EEFF) else Color(0xFF21133D), onSurface = if (dark) Color(0xFFF3EEFF) else Color(0xFF21133D), onSurfaceVariant = if (dark) Color(0xFFC9BDE6) else Color(0xFF5B4A7A), secondary = if (dark) Color(0xFFC4B5FD) else Color(0xFF7C3AED), tertiary = if (dark) Color(0xFFF0ABFC) else Color(0xFFC026D3))
    ThemeStyle.SolarFlare -> copy(background = if (dark) Color(0xFF140B06) else Color(0xFFFFF7ED), surface = if (dark) Color(0xFF211209) else Color.White, surfaceVariant = if (dark) Color(0xFF2E1A0D) else Color(0xFFFFEDD5), surfaceContainerLowest = if (dark) Color(0xFF0D0603) else Color.White, surfaceContainerLow = if (dark) Color(0xFF180D06) else Color(0xFFFFF9F2), surfaceContainer = if (dark) Color(0xFF211209) else Color(0xFFFFF1E0), surfaceContainerHigh = if (dark) Color(0xFF2E1A0D) else Color(0xFFFFE4C7), surfaceContainerHighest = if (dark) Color(0xFF3D2412) else Color(0xFFFFD8AE), outline = if (dark) Color(0xFF7A4A26) else Color(0xFFD99A5B), outlineVariant = if (dark) Color(0xFF452A16) else Color(0xFFF2C79B), onBackground = if (dark) Color(0xFFFFF1E6) else Color(0xFF3D1E08), onSurface = if (dark) Color(0xFFFFF1E6) else Color(0xFF3D1E08), onSurfaceVariant = if (dark) Color(0xFFE8C3A3) else Color(0xFF7A4A26), secondary = if (dark) Color(0xFFFDBA74) else Color(0xFFEA580C), tertiary = if (dark) Color(0xFFFCA5A5) else Color(0xFFDC2626))
    ThemeStyle.OceanDepth -> copy(background = if (dark) Color(0xFF04121A) else Color(0xFFEFF9FF), surface = if (dark) Color(0xFF08202E) else Color.White, surfaceVariant = if (dark) Color(0xFF0C2E42) else Color(0xFFE0F2FE), surfaceContainerLowest = if (dark) Color(0xFF020B10) else Color.White, surfaceContainerLow = if (dark) Color(0xFF061824) else Color(0xFFF5FBFF), surfaceContainer = if (dark) Color(0xFF08202E) else Color(0xFFEAF6FF), surfaceContainerHigh = if (dark) Color(0xFF0E344A) else Color(0xFFD9EEFC), surfaceContainerHighest = if (dark) Color(0xFF14455F) else Color(0xFFC7E4F8), outline = if (dark) Color(0xFF2A6B8A) else Color(0xFF7FB3CC), outlineVariant = if (dark) Color(0xFF173F55) else Color(0xFFBFE0F0), onBackground = if (dark) Color(0xFFE6F6FF) else Color(0xFF082F45), onSurface = if (dark) Color(0xFFE6F6FF) else Color(0xFF082F45), onSurfaceVariant = if (dark) Color(0xFFA9CFE0) else Color(0xFF38647A), secondary = if (dark) Color(0xFF7DD3FC) else Color(0xFF0284C7), tertiary = if (dark) Color(0xFF5EEAD4) else Color(0xFF0D9488))
    ThemeStyle.Sakura -> copy(background = if (dark) Color(0xFF170A12) else Color(0xFFFFF5F8), surface = if (dark) Color(0xFF24101C) else Color.White, surfaceVariant = if (dark) Color(0xFF33182A) else Color(0xFFFCE7F1), surfaceContainerLowest = if (dark) Color(0xFF10060D) else Color.White, surfaceContainerLow = if (dark) Color(0xFF1C0B16) else Color(0xFFFFF9FB), surfaceContainer = if (dark) Color(0xFF24101C) else Color(0xFFFFF0F5), surfaceContainerHigh = if (dark) Color(0xFF351A2E) else Color(0xFFFDE2EC), surfaceContainerHighest = if (dark) Color(0xFF45233C) else Color(0xFFFBD0E0), outline = if (dark) Color(0xFF7A4462) else Color(0xFFD89AB4), outlineVariant = if (dark) Color(0xFF4A2A3D) else Color(0xFFF3C6D8), onBackground = if (dark) Color(0xFFFFF0F6) else Color(0xFF45172C), onSurface = if (dark) Color(0xFFFFF0F6) else Color(0xFF45172C), onSurfaceVariant = if (dark) Color(0xFFE8BFD2) else Color(0xFF7A4462), secondary = if (dark) Color(0xFFF9A8D4) else Color(0xFFDB2777), tertiary = if (dark) Color(0xFFFDA4AF) else Color(0xFFE11D48))
    ThemeStyle.RoyalGold -> copy(background = if (dark) Color(0xFF121006) else Color(0xFFFFFBEA), surface = if (dark) Color(0xFF1E190A) else Color.White, surfaceVariant = if (dark) Color(0xFF2A230F) else Color(0xFFFEF3C7), surfaceContainerLowest = if (dark) Color(0xFF0B0903) else Color.White, surfaceContainerLow = if (dark) Color(0xFF171307) else Color(0xFFFFFEF5), surfaceContainer = if (dark) Color(0xFF1E190A) else Color(0xFFFFF8DB), surfaceContainerHigh = if (dark) Color(0xFF2C2510) else Color(0xFFFCEFC0), surfaceContainerHighest = if (dark) Color(0xFF3A3015) else Color(0xFFF9E29A), outline = if (dark) Color(0xFF8A7134) else Color(0xFFC9A94E), outlineVariant = if (dark) Color(0xFF4D3F1B) else Color(0xFFEAD88F), onBackground = if (dark) Color(0xFFFFF8E1) else Color(0xFF3D3005), onSurface = if (dark) Color(0xFFFFF8E1) else Color(0xFF3D3005), onSurfaceVariant = if (dark) Color(0xFFE3D29A) else Color(0xFF6B5716), secondary = if (dark) Color(0xFFFDE68A) else Color(0xFFD97706), tertiary = if (dark) Color(0xFFFCD34D) else Color(0xFFB45309))
    ThemeStyle.EmeraldForest -> copy(background = if (dark) Color(0xFF06120C) else Color(0xFFF2FBF5), surface = if (dark) Color(0xFF0B1E14) else Color.White, surfaceVariant = if (dark) Color(0xFF102A1C) else Color(0xFFDCF2E3), surfaceContainerLowest = if (dark) Color(0xFF040D08) else Color.White, surfaceContainerLow = if (dark) Color(0xFF040D08) else Color(0xFFF7FDF8), surfaceContainer = if (dark) Color(0xFF0B1E14) else Color(0xFFEAF7EE), surfaceContainerHigh = if (dark) Color(0xFF143524) else Color(0xFFD8EFDF), surfaceContainerHighest = if (dark) Color(0xFF1C4630) else Color(0xFFC2E4CC), outline = if (dark) Color(0xFF2E6B4A) else Color(0xFF7FB894), outlineVariant = if (dark) Color(0xFF173D29) else Color(0xFFB9DEC6), onBackground = if (dark) Color(0xFFEAFBF0) else Color(0xFF0B2E1A), onSurface = if (dark) Color(0xFFEAFBF0) else Color(0xFF0B2E1A), onSurfaceVariant = if (dark) Color(0xFFA9D6B8) else Color(0xFF38634A), secondary = if (dark) Color(0xFF6EE7A8) else Color(0xFF059669), tertiary = if (dark) Color(0xFFFDE68A) else Color(0xFFD97706))
    ThemeStyle.CrimsonNoir -> copy(background = if (dark) Color(0xFF140608) else Color(0xFFFFF5F5), surface = if (dark) Color(0xFF210B0E) else Color.White, surfaceVariant = if (dark) Color(0xFF2E1014) else Color(0xFFFCE7E7), surfaceContainerLowest = if (dark) Color(0xFF0D0405) else Color.White, surfaceContainerLow = if (dark) Color(0xFF0D0405) else Color(0xFFFFF9F9), surfaceContainer = if (dark) Color(0xFF210B0E) else Color(0xFFFFF0F0), surfaceContainerHigh = if (dark) Color(0xFF35161B) else Color(0xFFFDE2E2), surfaceContainerHighest = if (dark) Color(0xFF452028) else Color(0xFFFBD0D0), outline = if (dark) Color(0xFF7A3440) else Color(0xFFD89AA2), outlineVariant = if (dark) Color(0xFF4A2028) else Color(0xFFF3C6CB), onBackground = if (dark) Color(0xFFFFF0F1) else Color(0xFF45131A), onSurface = if (dark) Color(0xFFFFF0F1) else Color(0xFF45131A), onSurfaceVariant = if (dark) Color(0xFFE8BFC4) else Color(0xFF7A3440), secondary = if (dark) Color(0xFFFCA5A5) else Color(0xFFDC2626), tertiary = if (dark) Color(0xFFFDBA74) else Color(0xFFEA580C))
    ThemeStyle.ArcticIce -> copy(background = if (dark) Color(0xFF061018) else Color(0xFFF4FAFF), surface = if (dark) Color(0xFF0B1C28) else Color.White, surfaceVariant = if (dark) Color(0xFF102836) else Color(0xFFE1F0FA), surfaceContainerLowest = if (dark) Color(0xFF040B10) else Color.White, surfaceContainerLow = if (dark) Color(0xFF040B10) else Color(0xFFF9FCFF), surfaceContainer = if (dark) Color(0xFF0B1C28) else Color(0xFFEDF6FD), surfaceContainerHigh = if (dark) Color(0xFF14344A) else Color(0xFFDCEFFB), surfaceContainerHighest = if (dark) Color(0xFF1C4660) else Color(0xFFC4E2F5), outline = if (dark) Color(0xFF2E6584) else Color(0xFF84B4CC), outlineVariant = if (dark) Color(0xFF173D52) else Color(0xFFBEDDF0), onBackground = if (dark) Color(0xFFEBF7FF) else Color(0xFF0B2C42), onSurface = if (dark) Color(0xFFEBF7FF) else Color(0xFF0B2C42), onSurfaceVariant = if (dark) Color(0xFFAAD2E8) else Color(0xFF38647E), secondary = if (dark) Color(0xFF7DD3FC) else Color(0xFF0284C7), tertiary = if (dark) Color(0xFFA5F3FC) else Color(0xFF0891B2))
    ThemeStyle.SunsetDune -> copy(background = if (dark) Color(0xFF160C07) else Color(0xFFFFF8F0), surface = if (dark) Color(0xFF24140B) else Color.White, surfaceVariant = if (dark) Color(0xFF331D10) else Color(0xFFFDEBD7), surfaceContainerLowest = if (dark) Color(0xFF0E0704) else Color.White, surfaceContainerLow = if (dark) Color(0xFF0E0704) else Color(0xFFFFFBF5), surfaceContainer = if (dark) Color(0xFF24140B) else Color(0xFFFFF3E4), surfaceContainerHigh = if (dark) Color(0xFF3A2412) else Color(0xFFFBE5C8), surfaceContainerHighest = if (dark) Color(0xFF4A2F17) else Color(0xFFF7D3A8), outline = if (dark) Color(0xFF8A5A30) else Color(0xFFD9A86B), outlineVariant = if (dark) Color(0xFF4D3319) else Color(0xFFF0D3AC), onBackground = if (dark) Color(0xFFFFF3E6) else Color(0xFF452708), onSurface = if (dark) Color(0xFFFFF3E6) else Color(0xFF452708), onSurfaceVariant = if (dark) Color(0xFFEBC9A3) else Color(0xFF7A4E24), secondary = if (dark) Color(0xFFFDBA74) else Color(0xFFEA580C), tertiary = if (dark) Color(0xFFF9A8D4) else Color(0xFFDB2777))
    ThemeStyle.GitHub -> copy(
        // GitHub theme: Primer product principles in GitHub Rock's own
        // implementation. Flat neutral canvas, one-pixel style borders,
        // green primary actions, blue secondary links and no glow or glass.
        // Shapes and surfaces are tightened in GitHubRockTheme below so the
        // whole app changes, while every existing option stays available.
        background = if (dark) Color(0xFF0D1117) else Color.White,
        surface = if (dark) Color(0xFF161B22) else Color.White,
        surfaceVariant = if (dark) Color(0xFF21262D) else Color(0xFFF6F8FA),
        surfaceContainerLowest = if (dark) Color(0xFF010409) else Color.White,
        surfaceContainerLow = if (dark) Color(0xFF0D1117) else Color(0xFFF6F8FA),
        surfaceContainer = if (dark) Color(0xFF161B22) else Color(0xFFF6F8FA),
        surfaceContainerHigh = if (dark) Color(0xFF21262D) else Color(0xFFEAEEF2),
        surfaceContainerHighest = if (dark) Color(0xFF30363D) else Color(0xFFD8DEE4),
        outline = if (dark) Color(0xFF3D444D) else Color(0xFFD1D9E0),
        outlineVariant = if (dark) Color(0xFF30363D) else Color(0xFFD1D9E0),
        onBackground = if (dark) Color(0xFFF0F6FC) else Color(0xFF1F2328),
        onSurface = if (dark) Color(0xFFF0F6FC) else Color(0xFF1F2328),
        onSurfaceVariant = if (dark) Color(0xFF9198A1) else Color(0xFF59636E),
        primary = if (dark) Color(0xFF238636) else Color(0xFF1F883D),
        onPrimary = Color.White,
        primaryContainer = if (dark) Color(0xFF0F2D1A) else Color(0xFFDAFBE1),
        onPrimaryContainer = if (dark) Color(0xFF7EE787) else Color(0xFF116329),
        secondary = if (dark) Color(0xFF4493F8) else Color(0xFF0969DA),
        onSecondary = Color.White,
        secondaryContainer = if (dark) Color(0xFF0C2D6B) else Color(0xFFDDF4FF),
        onSecondaryContainer = if (dark) Color(0xFFA5D6FF) else Color(0xFF0550AE),
        tertiary = if (dark) Color(0xFFAB7DF8) else Color(0xFF8250DF),
        onTertiary = Color.White,
        tertiaryContainer = if (dark) Color(0xFF2E1A47) else Color(0xFFFBEFFF),
        onTertiaryContainer = if (dark) Color(0xFFD2A8FF) else Color(0xFF6639BA),
        error = if (dark) Color(0xFFF85149) else Color(0xFFD1242F),
        onError = Color.White
    )
    ThemeStyle.Monochrome -> copy(background = if (dark) Color(0xFF0A0A0A) else Color(0xFFF5F5F5), surface = if (dark) Color(0xFF141414) else Color.White, surfaceVariant = if (dark) Color(0xFF1F1F1F) else Color(0xFFE8E8E8), surfaceContainerLowest = if (dark) Color(0xFF050505) else Color.White, surfaceContainerLow = if (dark) Color(0xFF101010) else Color(0xFFFAFAFA), surfaceContainer = if (dark) Color(0xFF171717) else Color(0xFFF0F0F0), surfaceContainerHigh = if (dark) Color(0xFF222222) else Color(0xFFE4E4E4), surfaceContainerHighest = if (dark) Color(0xFF2E2E2E) else Color(0xFFD8D8D8), outline = if (dark) Color(0xFF5A5A5A) else Color(0xFF9A9A9A), outlineVariant = if (dark) Color(0xFF333333) else Color(0xFFCCCCCC), onBackground = if (dark) Color(0xFFF2F2F2) else Color(0xFF141414), onSurface = if (dark) Color(0xFFF2F2F2) else Color(0xFF141414), onSurfaceVariant = if (dark) Color(0xFFBDBDBD) else Color(0xFF4D4D4D), primary = if (dark) Color.White else Color(0xFF141414), onPrimary = if (dark) Color.Black else Color.White, primaryContainer = if (dark) Color(0xFF2E2E2E) else Color(0xFFE0E0E0), onPrimaryContainer = if (dark) Color.White else Color(0xFF141414), secondary = if (dark) Color(0xFFCCCCCC) else Color(0xFF404040), onSecondary = if (dark) Color.Black else Color.White, secondaryContainer = if (dark) Color(0xFF262626) else Color(0xFFE8E8E8), onSecondaryContainer = if (dark) Color(0xFFF2F2F2) else Color(0xFF262626), tertiary = if (dark) Color(0xFF9E9E9E) else Color(0xFF616161), onTertiary = if (dark) Color.Black else Color.White, tertiaryContainer = if (dark) Color(0xFF1F1F1F) else Color(0xFFEEEEEE), onTertiaryContainer = if (dark) Color(0xFFE0E0E0) else Color(0xFF333333), error = if (dark) Color(0xFFF2F2F2) else Color(0xFF141414), onError = if (dark) Color.Black else Color.White)
    ThemeStyle.ElectricLime -> copy(background = if (dark) Color(0xFF0D1206) else Color(0xFFFAFFF0), surface = if (dark) Color(0xFF161E0B) else Color.White, surfaceVariant = if (dark) Color(0xFF1F2A10) else Color(0xFFEFF8D7), surfaceContainerLowest = if (dark) Color(0xFF080C04) else Color.White, surfaceContainerLow = if (dark) Color(0xFF080C04) else Color(0xFFFDFFF7), surfaceContainer = if (dark) Color(0xFF161E0B) else Color(0xFFF4FAE0), surfaceContainerHigh = if (dark) Color(0xFF283817) else Color(0xFFE6F2C4), surfaceContainerHighest = if (dark) Color(0xFF35491F) else Color(0xFFD6EAA3), outline = if (dark) Color(0xFF5A7A2E) else Color(0xFFA3C46B), outlineVariant = if (dark) Color(0xFF33451A) else Color(0xFFD9EBAE), onBackground = if (dark) Color(0xFFF7FBEA) else Color(0xFF2A3D0B), onSurface = if (dark) Color(0xFFF7FBEA) else Color(0xFF2A3D0B), onSurfaceVariant = if (dark) Color(0xFFCFE3A3) else Color(0xFF546B2A), secondary = if (dark) Color(0xFFBEF264) else Color(0xFF65A30D), tertiary = if (dark) Color(0xFF5EEAD4) else Color(0xFF0D9488))
}

private fun ColorScheme.applyTrueBlack(dark: Boolean, enabled: Boolean): ColorScheme = if (!dark || !enabled) this else copy(
    // AMOLED is a dedicated dark variant: the canvas and every Material surface
    // collapse to true black while retaining readable dark-theme content tokens.
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color.Black,
    surfaceContainer = Color.Black,
    surfaceContainerHigh = Color.Black,
    surfaceContainerHighest = Color.Black,
    onBackground = RockDarkText,
    onSurface = RockDarkText,
    onSurfaceVariant = RockDarkMuted,
    inverseSurface = Color.White,
    surfaceDim = Color.Black,
    surfaceBright = Color.Black,
    outline = RockDarkBorder,
    outlineVariant = RockDarkBorder
)

private fun codeColors(style: CodeColorStyle, dark: Boolean) = when (style) {
    CodeColorStyle.Classic -> CodeColors(if (dark) Color(0xFF79B8FF) else Color(0xFF0550AE), if (dark) Color(0xFF85E89D) else Color(0xFF116329), if (dark) Color(0xFF8B949E) else Color(0xFF57606A), if (dark) Color(0xFFFFAB70) else Color(0xFF953800), if (dark) Color(0xFFBC8CFF) else Color(0xFF8250DF), if (dark) Color(0xFFFF7B72) else Color(0xFFCF222E))
    CodeColorStyle.Ocean -> CodeColors(if (dark) Color(0xFF58A6FF) else Color(0xFF0550AE), if (dark) Color(0xFF7EE787) else Color(0xFF116329), if (dark) Color(0xFF8B949E) else Color(0xFF57606A), if (dark) Color(0xFF79C0FF) else Color(0xFF0A4A7A), if (dark) Color(0xFFD2A8FF) else Color(0xFF6639BA), if (dark) Color(0xFF39C5CF) else Color(0xFF006D75))
    CodeColorStyle.Sunset -> CodeColors(if (dark) Color(0xFFFF7B72) else Color(0xFFA40E26), if (dark) Color(0xFFF2CC60) else Color(0xFF6F5500), if (dark) Color(0xFF9DA7B3) else Color(0xFF57606A), if (dark) Color(0xFFFFA657) else Color(0xFF953800), if (dark) Color(0xFFD2A8FF) else Color(0xFF6639BA), if (dark) Color(0xFFFF8FB3) else Color(0xFF9E1B59))
    CodeColorStyle.Monochrome -> CodeColors(if (dark) RockDarkText else RockLightText, if (dark) Color(0xFFD0D7DE) else Color(0xFF24292F), if (dark) Color(0xFF8C959F) else Color(0xFF57606A), if (dark) Color(0xFFE6EDF3) else Color(0xFF24292F), if (dark) RockDarkText else RockLightText, if (dark) Color(0xFFC9D1D9) else Color(0xFF24292F))
    CodeColorStyle.GitHub -> CodeColors(if (dark) Color(0xFFFF7B72) else Color(0xFFCF222E), if (dark) Color(0xFFA5D6FF) else Color(0xFF0A3069), if (dark) Color(0xFF8B949E) else Color(0xFF6E778E), if (dark) Color(0xFF79C0FF) else Color(0xFF0550AE), if (dark) Color(0xFFD2A8FF) else Color(0xFF8250DF), if (dark) Color(0xFFFFA657) else Color(0xFF953800))
}

private fun DisplaySize.scale() = when (this) { DisplaySize.Small -> .90f; DisplaySize.Standard -> 1f; DisplaySize.Large -> 1.08f }
internal fun Float.safeFinite(default: Float, min: Float, max: Float): Float = if (isFinite()) coerceIn(min, max) else default
private fun FontSize.scale() = when (this) { FontSize.Small -> .90f; FontSize.Default -> 1f; FontSize.Large -> 1.14f }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GitHubRockTheme(darkTheme: Boolean = true, dynamicColor: Boolean = false, trueBlack: Boolean = false, surfaceStyle: RockSurfaceStyle = RockSurfaceStyle.Adaptive, shapePreset: RockShapePreset = RockShapePreset.Rounded, shapeScale: Float = shapePreset.scale, surfaceOpacity: Float = 1f, surfaceBorder: Float = 0.38f, surfaceElevation: Float = 2f, surfaceBlur: Float = 0f, surfaceContrast: Float = 1f, backgroundDepth: Float = 0.08f, glowAnimated: Boolean = false, accentColor: AccentColor = AccentColor.DefaultGitHubRock, customAccentHex: String? = null, themeStyle: ThemeStyle = ThemeStyle.Clean, displaySize: DisplaySize = DisplaySize.Standard, fontSize: FontSize = FontSize.Default, fontWeight: FontWeightStyle = FontWeightStyle.Default, fontFamily: AppFontFamily = AppFontFamily.SystemSans, loadingStyle: LoadingStyle = LoadingStyle.Spinner, loadingStyleByLocation: Map<LoadingLocation, LoadingStyle> = emptyMap(), codeColorStyle: CodeColorStyle = CodeColorStyle.Classic, logDisplayStyle: LogDisplayStyle = LogDisplayStyle.Terminal, reduceMotion: Boolean = false, lowPerformance: Boolean = false, showImages: Boolean = true, remoteImageShape: RemoteImageShape = RemoteImageShape.Rounded, remoteImagePlaceholder: RemoteImagePlaceholder = RemoteImagePlaceholder.Initials, backgroundImagePath: String? = null, backgroundImageDim: Float = 0.45f, backgroundImageBlur: Float = 0f, backgroundImageFit: BackgroundImageFit = BackgroundImageFit.Crop, backgroundImagePosition: BackgroundImagePosition = BackgroundImagePosition.Center, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val baseDensity = LocalDensity.current
    val systemColors = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val liquidGlassBeta = themeStyle == ThemeStyle.LiquidGlassBeta
    val liquidGlass = themeStyle == ThemeStyle.LiquidGlass || liquidGlassBeta
    val gitHubTheme = themeStyle == ThemeStyle.GitHub
    val obsidianBlueprint = themeStyle == ThemeStyle.ObsidianBlueprint
    val colors = remember(
        context,
        systemColors,
        darkTheme,
        accentColor,
        customAccentHex,
        themeStyle,
        trueBlack,
        liquidGlass,
        liquidGlassBeta,
        backgroundImagePath,
    ) {
        val baseColors = when {
            systemColors && darkTheme -> dynamicDarkColorScheme(context)
            systemColors -> dynamicLightColorScheme(context)
            darkTheme -> darkColors(accentColor, customAccentHex)
            else -> lightColors(accentColor, customAccentHex)
        }
        // Material You dynamic colour already contains complete tonal
        // palettes. With the default Clean style, preserve them instead of
        // repainting the canvas/secondary/tertiary roles Primer-neutral and
        // losing most of the wallpaper colour. An explicitly selected style
        // still wins its canvas, with containers/fixed/inverse roles derived
        // from that style's key colours.
        val styledColors = if (systemColors && themeStyle == ThemeStyle.Clean) {
            baseColors
        } else {
            baseColors.applyStyle(themeStyle, darkTheme).completeMaterial3Roles(darkTheme)
        }
        styledColors
            .applyTrueBlack(darkTheme, trueBlack)
            .withGlassTreatment(liquidGlass, liquidGlassBeta, !backgroundImagePath.isNullOrBlank())
            // Glass surfaces may blend with content beneath them, so validate the final
            // semantic text tokens after every theme/style transformation.
            .ensureTextContrast()
    }
    // Persisted appearance values can outlive app versions. Keep malformed floats
    // out of Compose Density, Shapes, and surface calculations.
    // Liquid glass uses large refractive radii so the whole app looks new.
    val safeShapeScale = shapeScale.safeFinite(shapePreset.scale, 0.08f, 1f).let { if (liquidGlassBeta) maxOf(it, 0.72f) else if (liquidGlass) maxOf(it, 0.62f) else if (themeStyle == ThemeStyle.RockSignature) maxOf(it, 0.78f) else if (gitHubTheme) minOf(it, 0.28f) else if (obsidianBlueprint) minOf(it, 0.56f) else it }
    val safeSurfaceOpacity = if (gitHubTheme || obsidianBlueprint) 1f else surfaceOpacity.safeFinite(1f, 0.55f, 1f)
    val safeSurfaceBorder = if (gitHubTheme) 0.85f else if (obsidianBlueprint) 0.68f else surfaceBorder.safeFinite(0.38f, 0f, 1f)
    val safeSurfaceElevation = if (gitHubTheme || obsidianBlueprint) 0f else surfaceElevation.safeFinite(2f, 0f, 12f)
    val safeSurfaceContrast = surfaceContrast.safeFinite(1f, 0.85f, 1.15f)
    val safeBackgroundDepth = backgroundDepth.safeFinite(0.08f, 0f, 0.30f)
    // DPI fit: cap combined display/font scaling for the actual screen width
    // so large DPI or font choices cannot squeeze content off curved edges.
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val density = remember(baseDensity.density, baseDensity.fontScale, displaySize, fontSize, screenWidthDp) {
        Density(
            baseDensity.density * adaptiveDensityScale(displaySize.scale(), screenWidthDp),
            adaptiveFontScale(baseDensity.fontScale * fontSize.scale(), screenWidthDp)
        )
    }
    val selectionColors = remember(colors.primary, darkTheme) {
        TextSelectionColors(
            handleColor = colors.primary,
            backgroundColor = colors.primary.copy(alpha = if (darkTheme) 0.38f else 0.28f)
        )
    }
    val surfaceCustomization = remember(
        safeSurfaceOpacity,
        safeSurfaceBorder,
        safeSurfaceElevation,
        surfaceBlur,
        safeSurfaceContrast,
        safeBackgroundDepth,
    ) {
        RockSurfaceTokens(
            opacity = safeSurfaceOpacity,
            borderAlpha = safeSurfaceBorder,
            elevation = safeSurfaceElevation.dp,
            blur = surfaceBlur.safeFinite(0f, 0f, 24f).dp,
            contrast = safeSurfaceContrast,
            backgroundDepth = safeBackgroundDepth
        )
    }
    val resolvedCodeColors = remember(codeColorStyle, darkTheme, gitHubTheme) { codeColors(if (gitHubTheme) CodeColorStyle.GitHub else codeColorStyle, darkTheme) }
    val typography = remember(fontFamily, fontWeight) { rockTypography(fontFamily, fontWeight) }
    // Official Material 3 Expressive spring physics for built-in components.
    // Reduce Motion and the calmer GitHub (Primer) style use the standard
    // scheme; custom Rock motion keeps honouring its own reduce-motion and
    // low-performance switches.
    val motionScheme = remember(reduceMotion, gitHubTheme) {
        if (reduceMotion || gitHubTheme) MotionScheme.standard() else MotionScheme.expressive()
    }
    val shapes = remember(safeShapeScale) { shapesFor(safeShapeScale) }
    // LiquidGlass 1.0.0 is used for the tab bar only. Its theme records the
    // backdrop once per frame, so it is only installed when refraction can
    // actually run and stay smooth: Android 13+, Reduce Motion off, and not
    // a low-performance/battery-saver device. The flat GitHub theme keeps
    // its plain bar. Everywhere else the existing translucent capsule is
    // the fallback, with no background band either way.
    val liquidGlassTabBar = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !reduceMotion && !lowPerformance && !gitHubTheme
    CompositionLocalProvider(
        // Plain Compose Text defaults to LocalContentColor. Without a root value,
        // text outside Material Surface can fall back to black in dark mode.
        // Publish the resolved semantic ink once so every screen and custom card
        // inherits the correct foreground for the active theme.
        LocalContentColor provides colors.onBackground,
        LocalRemoteImagesEnabled provides showImages,
        LocalRemoteImageShape provides remoteImageShape,
        LocalRemoteImagePlaceholder provides remoteImagePlaceholder,
        LocalLoadingStyle provides loadingStyle,
        LocalLoadingStyleByLocation provides loadingStyleByLocation,
        LocalReduceMotion provides reduceMotion,
        LocalLiquidGlassTabBar provides liquidGlassTabBar,
        LocalObsidianBlueprint provides obsidianBlueprint,
        LocalCodeColorStyle provides codeColorStyle,
        LocalLogDisplayStyle provides logDisplayStyle,
        LocalCodeColors provides resolvedCodeColors,
        LocalRockSurfaceStyle provides if (liquidGlass) RockSurfaceStyle.Glass else if (gitHubTheme || obsidianBlueprint) RockSurfaceStyle.Solid else surfaceStyle,
        LocalLiquidGlass provides liquidGlass,
        LocalLiquidGlassBeta provides liquidGlassBeta,
        LocalGlowAnimated provides if (gitHubTheme || obsidianBlueprint) false else glowAnimated,
        LocalRockShapeScale provides safeShapeScale,
        LocalRockSurfaceCustomization provides surfaceCustomization,
        LocalDensity provides density,
        LocalTextSelectionColors provides selectionColors
    ) {
        MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes, motionScheme = motionScheme) {
            val displayBackground: @Composable () -> Unit = {
            RockDisplayBackground(
                glowAnimated = if (gitHubTheme || obsidianBlueprint) false else glowAnimated,
                reduceMotion = reduceMotion,
                liquidGlass = liquidGlass,
                liquidGlassBeta = liquidGlassBeta,
                darkTheme = darkTheme,
                obsidianBlueprint = obsidianBlueprint,
                backgroundImagePath = backgroundImagePath,
                backgroundImageDim = backgroundImageDim,
                backgroundImageBlur = backgroundImageBlur,
                backgroundImageFit = backgroundImageFit,
                backgroundImagePosition = backgroundImagePosition
            ) { content() }
            }
            if (liquidGlassTabBar) {
                LiquidGlassTheme(
                    dark = darkTheme,
                    background = colors.background.copy(alpha = 1f),
                    // One glass piece (the tab bar): 0.85 keeps refraction
                    // crisp while returning GPU time on scrolling lists.
                    renderScale = 0.85f,
                ) { displayBackground() }
            } else {
                displayBackground()
            }
        }
    }
}
/**
 * Full-application glass treatment: with Liquid Glass, screen, scaffold and
 * header backgrounds become translucent over the root display canvas, and
 * card/sheet/dialog/navigation surface colours follow. This reaches screens
 * that paint Material background/surface colours directly, without editing
 * every screen or using per-item real-time blur.
 */
private fun ColorScheme.withGlassTreatment(
    liquidGlass: Boolean,
    liquidGlassBeta: Boolean,
    hasBackgroundImage: Boolean = false
): ColorScheme {
    val backgroundAlpha = displayBackgroundAlpha(liquidGlass, liquidGlassBeta, hasBackgroundImage)
    val surfaceFactor = glassSurfaceAlphaFactor(liquidGlassBeta)
    fun Color.scaled(): Color = copy(alpha = (alpha * surfaceFactor).coerceIn(0.62f, 1f))
    return copy(
        background = background.copy(alpha = backgroundAlpha),
        surface = surface.scaled(),
        surfaceVariant = surfaceVariant.scaled(),
        surfaceContainerLowest = surfaceContainerLowest.scaled(),
        surfaceContainerLow = surfaceContainerLow.scaled(),
        surfaceContainer = surfaceContainer.scaled(),
        surfaceContainerHigh = surfaceContainerHigh.scaled(),
        surfaceContainerHighest = surfaceContainerHighest.scaled(),
        primaryContainer = primaryContainer.scaled(),
        secondaryContainer = secondaryContainer.scaled(),
        tertiaryContainer = tertiaryContainer.scaled(),
        errorContainer = errorContainer.scaled(),
        outline = outline.copy(alpha = (outline.alpha * if (liquidGlassBeta) 1.15f else 1f).coerceIn(0f, 1f)),
        outlineVariant = outlineVariant.copy(alpha = (outlineVariant.alpha * if (liquidGlassBeta) 1.2f else 1f).coerceIn(0f, 1f))
    )
}
