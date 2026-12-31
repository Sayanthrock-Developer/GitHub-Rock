package com.sayanthrock.githubrock.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// GitHub Rock dark foundation: layered near-black surfaces for readable dark mode.
// Pure black remains available only through the explicit True black appearance option.
val RockDarkBackground = Color(0xFF0D1117)
val RockDarkSurface = Color(0xFF161B22)
val RockDarkSurfaceHigh = Color(0xFF21262D)
val RockDarkText = Color(0xFFE6EDF3)
val RockDarkMuted = Color(0xFF9198A1)
val RockDarkBorder = Color(0xFF30363D)

// GitHub Rock light foundation: layered neutral surfaces; pure white is reserved for explicit high-contrast/content use.
val RockLightBackground = Color(0xFFF6F8FA)
val RockLightSurface = Color(0xFFFFFFFF)
val RockLightSurfaceHigh = Color(0xFFF0F3F6)
val RockLightText = Color(0xFF1F2328)
val RockLightMuted = Color(0xFF59636E)
val RockLightBorder = Color(0xFFD0D7DE)

val RockGreen = Color(0xFF3FB950)
val RockLightGreen = Color(0xFF1A7F37)
val RockRed = Color(0xFFF85149)
val RockLightRed = Color(0xFFCF222E)

// GitHub Rock brand palette: dark-mode-first deep slate/charcoal surfaces,
// vibrant purple primary, and cyan secondary/tertiary accents. The dark
// primary is the Material 3 tone-80 role; the light primary is tone 40.
val RockBrandPurpleDark = Color(0xFFBB86FC)
val RockBrandPurple = Color(0xFF9D4EDD)
val RockBrandPurpleLight = Color(0xFF7B2CBF)
val RockBrandCyan = Color(0xFF00E5FF)
val RockBrandBackground = Color(0xFF0F111A)
val RockBrandSurface = Color(0xFF181B28)

/** Complete Material 3 dark scheme used by the default GitHub Rock theme. */
val RockDarkColorScheme = darkColorScheme(
    primary = RockBrandPurpleDark,
    onPrimary = Color(0xFF2A0A4A),
    primaryContainer = Color(0xFF4A148C),
    onPrimaryContainer = Color(0xFFEADDFF),
    inversePrimary = RockBrandPurpleLight,
    secondary = RockBrandCyan,
    onSecondary = Color(0xFF00363D),
    secondaryContainer = Color(0xFF004F5C),
    onSecondaryContainer = Color(0xFFB2F5FF),
    tertiary = Color(0xFFD0A8FF),
    onTertiary = Color(0xFF38125E),
    tertiaryContainer = Color(0xFF5A189A),
    onTertiaryContainer = Color(0xFFF0DFFF),
    background = RockBrandBackground,
    onBackground = Color(0xFFE6E1F5),
    surface = RockBrandSurface,
    onSurface = Color(0xFFE6E1F5),
    surfaceVariant = Color(0xFF252A3D),
    onSurfaceVariant = Color(0xFFC9C3D8),
    surfaceTint = RockBrandPurpleDark,
    inverseSurface = Color(0xFFE6E1F5),
    inverseOnSurface = RockBrandSurface,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8B93A7),
    outlineVariant = Color(0xFF3A4054),
    scrim = Color.Black,
    surfaceBright = Color(0xFF343B52),
    surfaceDim = RockBrandBackground,
    surfaceContainer = RockBrandSurface,
    surfaceContainerHigh = Color(0xFF222738),
    surfaceContainerHighest = Color(0xFF2D3348),
    surfaceContainerLow = Color(0xFF121522),
    surfaceContainerLowest = Color(0xFF0A0C14),
    primaryFixed = Color(0xFFEADDFF),
    primaryFixedDim = Color(0xFFD0BCFF),
    onPrimaryFixed = Color(0xFF21005D),
    onPrimaryFixedVariant = Color(0xFF4F378B),
    secondaryFixed = Color(0xFFB2F5FF),
    secondaryFixedDim = Color(0xFF80DEEA),
    onSecondaryFixed = Color(0xFF00363D),
    onSecondaryFixedVariant = Color(0xFF004F5C),
    tertiaryFixed = Color(0xFFF0DFFF),
    tertiaryFixedDim = Color(0xFFDCC6FF),
    onTertiaryFixed = Color(0xFF2A0A4A),
    onTertiaryFixedVariant = Color(0xFF5A189A)
)

/** Complete Material 3 light scheme matching the dark brand palette. */
val RockLightColorScheme = lightColorScheme(
    primary = RockBrandPurpleLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEADDFF),
    onPrimaryContainer = Color(0xFF4F378B),
    inversePrimary = RockBrandPurpleDark,
    secondary = Color(0xFF006B7A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB2F5FF),
    onSecondaryContainer = Color(0xFF00363D),
    tertiary = RockBrandPurple,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF0DFFF),
    onTertiaryContainer = Color(0xFF38125E),
    background = Color(0xFFF8F7FC),
    onBackground = Color(0xFF1B1B24),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1B24),
    surfaceVariant = Color(0xFFE6E1F0),
    onSurfaceVariant = Color(0xFF49454F),
    surfaceTint = RockBrandPurpleLight,
    inverseSurface = Color(0xFF2F3038),
    inverseOnSurface = Color(0xFFF2F0F7),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4D0),
    scrim = Color.Black,
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDDD9E6),
    surfaceContainer = Color(0xFFF1EDF8),
    surfaceContainerHigh = Color(0xFFEAE5F3),
    surfaceContainerHighest = Color(0xFFE2DCEC),
    surfaceContainerLow = Color(0xFFF6F3FB),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    primaryFixed = Color(0xFFEADDFF),
    primaryFixedDim = Color(0xFFD0BCFF),
    onPrimaryFixed = Color(0xFF21005D),
    onPrimaryFixedVariant = Color(0xFF4F378B),
    secondaryFixed = Color(0xFFB2F5FF),
    secondaryFixedDim = Color(0xFF80DEEA),
    onSecondaryFixed = Color(0xFF00363D),
    onSecondaryFixedVariant = Color(0xFF004F5C),
    tertiaryFixed = Color(0xFFF0DFFF),
    tertiaryFixedDim = Color(0xFFDCC6FF),
    onTertiaryFixed = Color(0xFF2A0A4A),
    onTertiaryFixedVariant = Color(0xFF5A189A)
)
