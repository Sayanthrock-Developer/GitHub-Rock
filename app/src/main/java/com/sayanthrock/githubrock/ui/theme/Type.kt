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

/** Slightly tighter tracking gives large titles the calm, compact iOS feel. */
private fun trackingFor(size: Int): TextUnit = when {
    size >= 30 -> (-0.6).sp
    size >= 24 -> (-0.3).sp
    size >= 20 -> (-0.15).sp
    else -> 0.sp
}

fun rockTypography(
    familyStyle: AppFontFamily = AppFontFamily.SystemSans,
    weightStyle: FontWeightStyle = FontWeightStyle.Default
): Typography {
    val family = familyStyle.composeFamily()
    val weights = weightStyle.weights()
    return Typography(
        displaySmall = TextStyle(fontFamily = family, fontWeight = weights.display, fontSize = 34.sp, lineHeight = 42.sp, letterSpacing = trackingFor(34)),
        headlineLarge = TextStyle(fontFamily = family, fontWeight = weights.display, fontSize = 28.sp, lineHeight = 36.sp, letterSpacing = trackingFor(28)),
        headlineMedium = TextStyle(fontFamily = family, fontWeight = weights.display, fontSize = 24.sp, lineHeight = 32.sp, letterSpacing = trackingFor(24)),
        headlineSmall = TextStyle(fontFamily = family, fontWeight = weights.title, fontSize = 21.sp, lineHeight = 28.sp, letterSpacing = trackingFor(21)),
        titleLarge = TextStyle(fontFamily = family, fontWeight = weights.title, fontSize = 20.sp, lineHeight = 27.sp, letterSpacing = trackingFor(20)),
        titleMedium = TextStyle(fontFamily = family, fontWeight = weights.title, fontSize = 16.sp, lineHeight = 23.sp),
        titleSmall = TextStyle(fontFamily = family, fontWeight = weights.title, fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = family, fontWeight = weights.body, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = family, fontWeight = weights.body, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = family, fontWeight = weights.body, fontSize = 12.sp, lineHeight = 17.sp),
        labelLarge = TextStyle(fontFamily = family, fontWeight = weights.label, fontSize = 14.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontFamily = family, fontWeight = weights.label, fontSize = 12.sp, lineHeight = 17.sp),
        labelSmall = TextStyle(fontFamily = family, fontWeight = weights.label, fontSize = 11.sp, lineHeight = 16.sp)
    )
}

val RockTypography = rockTypography()
