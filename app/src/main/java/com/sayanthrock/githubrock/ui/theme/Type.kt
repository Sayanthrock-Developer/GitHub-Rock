package com.sayanthrock.githubrock.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import com.sayanthrock.githubrock.R
import com.sayanthrock.githubrock.data.settings.AppFontFamily
import com.sayanthrock.githubrock.data.settings.FontWeightStyle

// GitHub Rock uses Jetpack Compose for UI. The system option follows Compose's
// platform default. The named styles use downloadable Google Fonts, so they
// add no bundled font files to the APK and fall back to the platform font
// while a download is unavailable.
@OptIn(ExperimentalTextApi::class)
private val googleFontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

@OptIn(ExperimentalTextApi::class)
private fun googleFontFamily(name: String): FontFamily = FontFamily(
    Font(googleFont = GoogleFont(name), fontProvider = googleFontProvider, weight = FontWeight.Light),
    Font(googleFont = GoogleFont(name), fontProvider = googleFontProvider, weight = FontWeight.Normal),
    Font(googleFont = GoogleFont(name), fontProvider = googleFontProvider, weight = FontWeight.Medium),
    Font(googleFont = GoogleFont(name), fontProvider = googleFontProvider, weight = FontWeight.SemiBold),
    Font(googleFont = GoogleFont(name), fontProvider = googleFontProvider, weight = FontWeight.Bold)
)

private val interFamily by lazy { googleFontFamily("Inter") }
private val poppinsFamily by lazy { googleFontFamily("Poppins") }
private val spaceGroteskFamily by lazy { googleFontFamily("Space Grotesk") }
private val playfairDisplayFamily by lazy { googleFontFamily("Playfair Display") }
private val jetBrainsMonoFamily by lazy { googleFontFamily("JetBrains Mono") }

internal fun AppFontFamily.composeFamily(): FontFamily = when (this) {
    AppFontFamily.SystemSans -> FontFamily.Default
    AppFontFamily.Serif -> FontFamily.Serif
    AppFontFamily.Monospace -> FontFamily.Monospace
    AppFontFamily.Inter -> interFamily
    AppFontFamily.Poppins -> poppinsFamily
    AppFontFamily.SpaceGrotesk -> spaceGroteskFamily
    AppFontFamily.PlayfairDisplay -> playfairDisplayFamily
    AppFontFamily.JetBrainsMono -> jetBrainsMonoFamily
}

private data class WeightSet(
    val display: FontWeight,
    val title: FontWeight,
    val body: FontWeight,
    val label: FontWeight
)

private fun FontWeightStyle.weights(): WeightSet = when (this) {
    FontWeightStyle.Light -> WeightSet(
        display = FontWeight.SemiBold,
        title = FontWeight.Medium,
        body = FontWeight.Light,
        label = FontWeight.Normal
    )
    FontWeightStyle.Default -> WeightSet(
        display = FontWeight.Bold,
        title = FontWeight.SemiBold,
        body = FontWeight.Normal,
        label = FontWeight.Medium
    )
    FontWeightStyle.Bold -> WeightSet(
        // Bold is the ceiling for the whole app. Heavy display weights make
        // long repository names feel shouty on small screens, so the "Bold"
        // preference strengthens body and label weights without exceeding 700.
        display = FontWeight.Bold,
        title = FontWeight.Bold,
        body = FontWeight.Medium,
        label = FontWeight.SemiBold
    )
}

/** Slightly tighter tracking gives large M3 Expressive titles editorial poise. */
private fun trackingFor(size: Int): TextUnit = when {
    size >= 32 -> (-0.75).sp
    size >= 26 -> (-0.5).sp
    size >= 22 -> (-0.3).sp
    size >= 19 -> (-0.15).sp
    else -> 0.sp
}

/** Tabular numerals prevent layout jitter on live download speeds, counts, and ranks. */
val TextStyle.tabular: TextStyle
    get() = copy(fontFeatureSettings = "tnum")

fun rockTypography(
    familyStyle: AppFontFamily = AppFontFamily.SystemSans,
    weightStyle: FontWeightStyle = FontWeightStyle.Default
): Typography {
    val family = familyStyle.composeFamily()
    val weights = weightStyle.weights()
    return Typography(
        // Complete Material 3 type scale. Display sizes stay compact for a
        // dense GitHub client and phone scaling; leaving displayLarge/Medium
        // unset would fall back to Compose's much larger baseline sizes and
        // break the one-screen layouts if a screen adopted them.
        displayLarge = TextStyle(fontFamily = family, fontWeight = weights.display, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = trackingFor(36)),
        displayMedium = TextStyle(fontFamily = family, fontWeight = weights.display, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = trackingFor(32)),
        displaySmall = TextStyle(fontFamily = family, fontWeight = weights.display, fontSize = 27.sp, lineHeight = 33.sp, letterSpacing = trackingFor(27)),
        headlineLarge = TextStyle(fontFamily = family, fontWeight = weights.display, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = trackingFor(24)),
        headlineMedium = TextStyle(fontFamily = family, fontWeight = weights.display, fontSize = 21.sp, lineHeight = 27.sp, letterSpacing = trackingFor(21)),
        headlineSmall = TextStyle(fontFamily = family, fontWeight = weights.title, fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = trackingFor(18)),
        titleLarge = TextStyle(fontFamily = family, fontWeight = weights.title, fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = trackingFor(18)),
        titleMedium = TextStyle(fontFamily = family, fontWeight = weights.title, fontSize = 16.sp, lineHeight = 21.sp),
        titleSmall = TextStyle(fontFamily = family, fontWeight = weights.title, fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.05.sp),
        bodyLarge = TextStyle(fontFamily = family, fontWeight = weights.body, fontSize = 15.5.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = family, fontWeight = weights.body, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = family, fontWeight = weights.body, fontSize = 12.5.sp, lineHeight = 17.5.sp),
        labelLarge = TextStyle(fontFamily = family, fontWeight = weights.label, fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.1.sp),
        labelMedium = TextStyle(fontFamily = family, fontWeight = weights.label, fontSize = 12.5.sp, lineHeight = 16.5.sp, letterSpacing = 0.2.sp),
        labelSmall = TextStyle(fontFamily = family, fontWeight = weights.label, fontSize = 11.5.sp, lineHeight = 15.5.sp, letterSpacing = 0.3.sp)
    )
}

val RockTypography = rockTypography()
