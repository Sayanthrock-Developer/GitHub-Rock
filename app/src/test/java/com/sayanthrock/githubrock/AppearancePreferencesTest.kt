package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.settings.AccentColor
import com.sayanthrock.githubrock.data.settings.AppFontFamily
import com.sayanthrock.githubrock.data.settings.AppearancePreferences
import com.sayanthrock.githubrock.data.settings.BackgroundImageFit
import com.sayanthrock.githubrock.data.settings.BackgroundImagePosition
import com.sayanthrock.githubrock.data.settings.backgroundImageSampleSize
import com.sayanthrock.githubrock.data.settings.CodeColorStyle
import com.sayanthrock.githubrock.data.settings.DisplayBackgroundStyle
import com.sayanthrock.githubrock.data.settings.DisplayRefreshRate
import com.sayanthrock.githubrock.data.settings.DesignPreset
import com.sayanthrock.githubrock.data.settings.DisplaySize
import com.sayanthrock.githubrock.data.settings.GlassBlur
import com.sayanthrock.githubrock.data.settings.FontSize
import com.sayanthrock.githubrock.data.settings.FontWeightStyle
import com.sayanthrock.githubrock.data.settings.LoadingLocation
import com.sayanthrock.githubrock.data.settings.LoadingLocationStyles
import com.sayanthrock.githubrock.data.settings.LoadingStyle
import com.sayanthrock.githubrock.data.settings.loadingStyleFor
import com.sayanthrock.githubrock.data.settings.LogDisplayStyle
import com.sayanthrock.githubrock.data.settings.NavigationBarStyle
import com.sayanthrock.githubrock.data.settings.NavigationItems
import com.sayanthrock.githubrock.data.settings.ThemeMode
import com.sayanthrock.githubrock.data.settings.ThemeStyle
import com.sayanthrock.githubrock.ui.theme.RockSurfaceRole
import com.sayanthrock.githubrock.ui.theme.displayBackgroundAlpha
import com.sayanthrock.githubrock.ui.theme.glassBlurOpacityDelta
import com.sayanthrock.githubrock.ui.theme.glassSurfaceAlphaFactor
import com.sayanthrock.githubrock.ui.theme.liquidGlassSurfaceTokens
import com.sayanthrock.githubrock.ui.theme.resolvedDisplayBackgroundStyle
import com.sayanthrock.githubrock.ui.theme.safeFinite
import com.sayanthrock.githubrock.ui.theme.shapesFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearancePreferencesTest {
    @Test fun storedThemeValuesFallBackSafely() {
        assertEquals(ThemeMode.Dark, ThemeMode.fromStored("Dark"))
        assertEquals(ThemeMode.System, ThemeMode.fromStored("unknown"))
        assertEquals(ThemeMode.System, ThemeMode.fromStored(null))
    }

    @Test fun designPresetsAreTheThreeOneTapLooks() {
        assertEquals(
            listOf(DesignPreset.EasyForEveryone, DesignPreset.VividGlass, DesignPreset.CalmFocus),
            DesignPreset.entries
        )
    }

    @Test fun storedStyleValuesFallBackToPrimer() {
        assertEquals(ThemeStyle.RockSignature, ThemeStyle.fromStored("RockSignature"))
        assertEquals(ThemeStyle.LiquidGlass, ThemeStyle.fromStored("LiquidGlass"))
        assertEquals(ThemeStyle.LiquidGlassBeta, ThemeStyle.fromStored("LiquidGlassBeta"))
        assertEquals(ThemeStyle.Midnight, ThemeStyle.fromStored("Midnight"))
        assertEquals(ThemeStyle.Obsidian, ThemeStyle.fromStored("Obsidian"))
        assertEquals(ThemeStyle.Nebula, ThemeStyle.fromStored("Nebula"))
        assertEquals(ThemeStyle.SolarFlare, ThemeStyle.fromStored("SolarFlare"))
        assertEquals(ThemeStyle.OceanDepth, ThemeStyle.fromStored("OceanDepth"))
        assertEquals(ThemeStyle.Sakura, ThemeStyle.fromStored("Sakura"))
        assertEquals(ThemeStyle.RoyalGold, ThemeStyle.fromStored("RoyalGold"))
        assertEquals(ThemeStyle.EmeraldForest, ThemeStyle.fromStored("EmeraldForest"))
        assertEquals(ThemeStyle.CrimsonNoir, ThemeStyle.fromStored("CrimsonNoir"))
        assertEquals(ThemeStyle.ArcticIce, ThemeStyle.fromStored("ArcticIce"))
        assertEquals(ThemeStyle.SunsetDune, ThemeStyle.fromStored("SunsetDune"))
        assertEquals(ThemeStyle.ElectricLime, ThemeStyle.fromStored("ElectricLime"))
        assertEquals(ThemeStyle.Monochrome, ThemeStyle.fromStored("Monochrome"))
        assertEquals(ThemeStyle.GitHub, ThemeStyle.fromStored("GitHub"))
        assertEquals(21, ThemeStyle.entries.size)
        assertEquals(ThemeStyle.Clean, ThemeStyle.fromStored("unknown"))
        assertEquals(ThemeStyle.Clean, ThemeStyle.fromStored(null))
    }

    @Test fun liquidGlassSurfacesAreVisiblyTranslucentButReadable() {
        // App-wide glass must be clearly visible: card/navigation/sheet alpha
        // well below opaque, yet above the readability floor.
        listOf(RockSurfaceRole.Card, RockSurfaceRole.Navigation, RockSurfaceRole.Sheet).forEach { role ->
            val tokens = liquidGlassSurfaceTokens(role)
            assertTrue(tokens.opacity < 0.9f)
            assertTrue(tokens.opacity >= 0.7f)
            assertTrue(tokens.borderAlpha >= 0.85f)
        }
        assertEquals(1f, liquidGlassSurfaceTokens(RockSurfaceRole.Background).opacity, 0f)
        assertTrue(liquidGlassSurfaceTokens(RockSurfaceRole.Card, beta = true).opacity < liquidGlassSurfaceTokens(RockSurfaceRole.Card).opacity)
    }

    @Test fun glassBlurBackgroundAndGlowOptionsPersistSafely() {
        assertEquals(GlassBlur.Off, AppearancePreferences().glassBlur)
        assertEquals(DisplayBackgroundStyle.Plain, AppearancePreferences().displayBackgroundStyle)
        assertFalse(AppearancePreferences().glowAnimated)
        assertEquals(GlassBlur.Off, GlassBlur.fromStored("Off"))
        assertEquals(GlassBlur.High, GlassBlur.fromStored("High"))
        assertEquals(GlassBlur.Off, GlassBlur.fromStored("unknown"))
        assertEquals(4, GlassBlur.entries.size)
        assertEquals(DisplayBackgroundStyle.Glow, DisplayBackgroundStyle.fromStored("Glow"))
        assertEquals(DisplayBackgroundStyle.GlassCanvas, DisplayBackgroundStyle.fromStored("GlassCanvas"))
        assertEquals(DisplayBackgroundStyle.Plain, DisplayBackgroundStyle.fromStored(null))
        assertEquals(5, DisplayBackgroundStyle.entries.size)
        assertTrue(glassBlurOpacityDelta(GlassBlur.Off) > glassBlurOpacityDelta(GlassBlur.High))
        assertEquals(DisplayBackgroundStyle.GlassCanvas, resolvedDisplayBackgroundStyle(DisplayBackgroundStyle.Auto, liquidGlass = true))
        assertEquals(DisplayBackgroundStyle.Plain, resolvedDisplayBackgroundStyle(DisplayBackgroundStyle.Auto, liquidGlass = false))
        assertEquals(DisplayBackgroundStyle.Gradient, resolvedDisplayBackgroundStyle(DisplayBackgroundStyle.Gradient, liquidGlass = true))
        assertEquals(DisplayBackgroundStyle.GlassCanvas, resolvedDisplayBackgroundStyle(DisplayBackgroundStyle.Plain, liquidGlass = true))
        assertEquals(DisplayBackgroundStyle.Plain, resolvedDisplayBackgroundStyle(DisplayBackgroundStyle.Plain, liquidGlass = false))
        assertTrue(displayBackgroundAlpha(DisplayBackgroundStyle.Plain, true, true, GlassBlur.High) < 1f)
        assertEquals(1f, displayBackgroundAlpha(DisplayBackgroundStyle.Auto, false, false, GlassBlur.High), 0f)
        assertTrue(displayBackgroundAlpha(DisplayBackgroundStyle.Auto, true, false, GlassBlur.High) < displayBackgroundAlpha(DisplayBackgroundStyle.Auto, true, false, GlassBlur.Off))
        assertTrue(displayBackgroundAlpha(DisplayBackgroundStyle.Glow, false, true, GlassBlur.Medium) < displayBackgroundAlpha(DisplayBackgroundStyle.Glow, false, false, GlassBlur.Medium))
        assertTrue(glassSurfaceAlphaFactor(GlassBlur.Off, false) > glassSurfaceAlphaFactor(GlassBlur.High, false))
    }

    @Test fun storedAccentValuesSupportCompletePaletteAndSafeFallback() {
        assertEquals(AccentColor.DefaultGitHubRock, AccentColor.fromStored("DefaultGitHubRock"))
        assertEquals(AccentColor.Red, AccentColor.fromStored("Red"))
        assertEquals(AccentColor.Orange, AccentColor.fromStored("Orange"))
        assertEquals(AccentColor.Yellow, AccentColor.fromStored("Yellow"))
        assertEquals(AccentColor.Green, AccentColor.fromStored("Green"))
        assertEquals(AccentColor.Teal, AccentColor.fromStored("Teal"))
        assertEquals(AccentColor.Cyan, AccentColor.fromStored("Cyan"))
        assertEquals(AccentColor.Blue, AccentColor.fromStored("Blue"))
        assertEquals(AccentColor.Indigo, AccentColor.fromStored("Indigo"))
        assertEquals(AccentColor.Purple, AccentColor.fromStored("Purple"))
        assertEquals(AccentColor.Pink, AccentColor.fromStored("Pink"))
        assertEquals(AccentColor.Custom, AccentColor.fromStored("Custom"))
        assertEquals(AccentColor.Violet, AccentColor.fromStored("Violet"))
        assertEquals(AccentColor.DefaultGitHubRock, AccentColor.fromStored("unknown"))
        assertEquals(AccentColor.DefaultGitHubRock, AccentColor.fromStored(null))
    }

    @Test fun appearanceDefaultsUseDefaultGitHubRockAccent() {
        val preferences = AppearancePreferences()
        assertEquals(AccentColor.DefaultGitHubRock, preferences.accentColor)
        assertEquals("", preferences.customAccentHex)
        assertTrue(preferences.recentAccentColors.isEmpty())
        assertFalse(preferences.dynamicColor)
    }

    @Test fun navigationStylesPersistAndUnknownValuesFallBackSafely() {
        assertEquals(NavigationBarStyle.GlassDock, AppearancePreferences().navigationBarStyle)
        assertEquals(NavigationBarStyle.GlassDock, NavigationBarStyle.fromStored(null))
        assertEquals(NavigationBarStyle.Signature, NavigationBarStyle.fromStored("Signature"))
        assertEquals(NavigationBarStyle.Premium, NavigationBarStyle.fromStored("Premium"))
        assertEquals(NavigationBarStyle.Classic, NavigationBarStyle.fromStored("Classic"))
        assertEquals(NavigationBarStyle.Compact, NavigationBarStyle.fromStored("Compact"))
        assertEquals(NavigationBarStyle.IconOnly, NavigationBarStyle.fromStored("IconOnly"))
        assertEquals(NavigationBarStyle.GlassDock, NavigationBarStyle.fromStored("GlassDock"))
        assertEquals(NavigationBarStyle.NeonGlow, NavigationBarStyle.fromStored("NeonGlow"))
        assertEquals(NavigationBarStyle.PillLabel, NavigationBarStyle.fromStored("PillLabel"))
        assertEquals(NavigationBarStyle.DotIndicator, NavigationBarStyle.fromStored("DotIndicator"))
        assertEquals(NavigationBarStyle.GradientBar, NavigationBarStyle.fromStored("GradientBar"))
        assertEquals(10, NavigationBarStyle.entries.size)
        assertEquals(NavigationBarStyle.GlassDock, NavigationBarStyle.fromStored("unknown"))
    }

    @Test fun navigationItemsKeepOrderDropUnknownRoutesAndRespectLimits() {
        assertEquals(NavigationItems.default, AppearancePreferences().navigationItems)
        assertEquals(NavigationItems.default, NavigationItems.decode(null))
        assertEquals(listOf("profile", "home", "builds"), NavigationItems.decode("profile,home,builds"))
        assertEquals(listOf("home", "builds", "profile"), NavigationItems.decode("home,builds,bogus,home,profile"))
        assertEquals(6, NavigationItems.normalize(listOf("home", "explore", "repositories", "builds", "downloads", "profile", "settings")).size)
        val single = NavigationItems.normalize(listOf("downloads"))
        assertEquals(3, single.size)
        assertTrue("downloads" in single)
        assertEquals(NavigationItems.default, NavigationItems.normalize(emptyList()))
        // Settings is one tap from Home by default, and the old default upgrades.
        assertTrue("settings" in NavigationItems.default)
        assertEquals(NavigationItems.default, NavigationItems.decode("home,repositories,builds,downloads,profile"))
        // A customised bar without Settings stays as arranged.
        assertEquals(listOf("home", "profile", "downloads"), NavigationItems.decode("home,profile,downloads"))
    }

    @Test fun accentHexValidationAcceptsSixAndEightDigitHex() {
        fun valid(value: String): Boolean {
            val raw = value.trim().removePrefix("#")
            return (raw.length == 6 || raw.length == 8) && raw.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        }
        assertTrue(valid("#52D3DC"))
        assertTrue(valid("#FF52D3DC"))
        assertFalse(valid("#52D3D"))
        assertFalse(valid("#GGGGGG"))
        assertFalse(valid("#123456789"))
    }

    @Test fun displayAndTypographyValuesUseStandardFallbacks() {
        assertEquals(DisplaySize.Standard, DisplaySize.fromStored("unknown"))
        assertEquals(FontSize.Default, FontSize.fromStored(null))
        assertEquals(FontWeightStyle.Default, FontWeightStyle.fromStored("unknown"))
        assertEquals(AppFontFamily.SystemSans, AppFontFamily.fromStored(null))
        assertEquals(AppFontFamily.Inter, AppFontFamily.fromStored("Inter"))
        assertEquals(AppFontFamily.Poppins, AppFontFamily.fromStored("Poppins"))
        assertEquals(AppFontFamily.SpaceGrotesk, AppFontFamily.fromStored("SpaceGrotesk"))
        assertEquals(AppFontFamily.PlayfairDisplay, AppFontFamily.fromStored("PlayfairDisplay"))
        assertEquals(AppFontFamily.JetBrainsMono, AppFontFamily.fromStored("JetBrainsMono"))
        assertEquals(8, AppFontFamily.entries.size)
        assertEquals(LoadingStyle.Spinner, LoadingStyle.fromStored("unknown"))
        assertEquals(LoadingStyle.Pulse, LoadingStyle.fromStored("Pulse"))
        assertEquals(LoadingStyle.Liquid, LoadingStyle.fromStored("Liquid"))
        assertEquals(LoadingStyle.Orbit, LoadingStyle.fromStored("Orbit"))
        assertEquals(LoadingStyle.Shimmer, LoadingStyle.fromStored("Shimmer"))
        assertEquals(LoadingStyle.Morph, LoadingStyle.fromStored("Morph"))
        assertEquals(LoadingStyle.RockRing, LoadingStyle.fromStored("RockRing"))
        assertEquals(LoadingStyle.AuroraWave, LoadingStyle.fromStored("AuroraWave"))
        assertEquals(LoadingStyle.CometTrail, LoadingStyle.fromStored("CometTrail"))
        assertEquals(LoadingStyle.Ripple, LoadingStyle.fromStored("Ripple"))
        assertEquals(LoadingStyle.Helix, LoadingStyle.fromStored("Helix"))
        assertEquals(LoadingStyle.Prism, LoadingStyle.fromStored("Prism"))
        assertEquals(LoadingStyle.SignatureDots, LoadingStyle.fromStored("SignatureDots"))
        assertEquals(LoadingStyle.WaveRing, LoadingStyle.fromStored("WaveRing"))
        assertEquals(LoadingStyle.FinishRing, LoadingStyle.fromStored("FinishRing"))
        assertEquals(LoadingStyle.LeapfrogDots, LoadingStyle.fromStored("LeapfrogDots"))
        assertEquals(LoadingStyle.InchwormBar, LoadingStyle.fromStored("InchwormBar"))
        assertEquals(LoadingStyle.SkeletonReveal, LoadingStyle.fromStored("SkeletonReveal"))
        assertEquals(20, LoadingStyle.entries.size)
        assertEquals(CodeColorStyle.Classic, CodeColorStyle.fromStored(null))
        assertEquals(LogDisplayStyle.Terminal, LogDisplayStyle.fromStored(null))
        assertEquals(LogDisplayStyle.Dialog, LogDisplayStyle.fromStored("Dialog"))
    }

    @Test fun allExistingAndNewLoadingOptionsRemainAvailable() {
        assertEquals(
            listOf("Spinner", "Linear", "Pulse", "Skeleton", "Liquid", "Orbit", "Shimmer", "Morph", "RockRing", "AuroraWave", "CometTrail", "Ripple", "Helix", "Prism", "SignatureDots", "WaveRing", "FinishRing", "LeapfrogDots", "InchwormBar", "SkeletonReveal"),
            LoadingStyle.entries.map { it.name }
        )
    }

    @Test fun nativeToolsAreAlwaysAvailableWithoutFeatureControls() {
        val preferences = AppearancePreferences()
        assertEquals(ThemeStyle.Clean, preferences.themeStyle)
        assertEquals(DisplaySize.Standard, preferences.displaySize)
        assertEquals(DisplayRefreshRate.Automatic, preferences.refreshRate)
        assertEquals(DisplayRefreshRate.Fixed(144), DisplayRefreshRate.fromStored("Hz144"))
        assertEquals(DisplayRefreshRate.Automatic, DisplayRefreshRate.fromStored("unknown"))
        assertEquals(FontSize.Default, preferences.fontSize)
        assertEquals(FontWeightStyle.Default, preferences.fontWeight)
        assertEquals(AppFontFamily.SystemSans, preferences.fontFamily)
        assertEquals(LoadingStyle.Spinner, preferences.loadingStyle)
        assertEquals(CodeColorStyle.Classic, preferences.codeColorStyle)
        assertEquals(LogDisplayStyle.Terminal, preferences.logDisplayStyle)
        assertFalse(preferences.dynamicColor)
        assertTrue(preferences.showImages)
        assertTrue(preferences.workflowPreview)
        assertTrue(preferences.workflowStepDetails)
        assertTrue(preferences.statusColors)
        assertTrue(preferences.actionsControls)
        assertTrue(preferences.repositoryManager)
        assertTrue(preferences.fileTools)
        assertFalse(preferences.compactCards)
        assertFalse(preferences.reduceMotion)
    }
    @Test fun perLocationLoadingStylesRoundTripAndFallBackToGlobal() {
        val styles = mapOf(
            LoadingLocation.Home to LoadingStyle.WaveRing,
            LoadingLocation.Builds to LoadingStyle.Helix,
            LoadingLocation.Downloads to LoadingStyle.SignatureDots
        )
        assertEquals(styles, LoadingLocationStyles.decode(LoadingLocationStyles.encode(styles)))
        assertEquals(emptyMap<LoadingLocation, LoadingStyle>(), LoadingLocationStyles.decode(null))
        assertEquals(emptyMap<LoadingLocation, LoadingStyle>(), LoadingLocationStyles.decode(""))
        // Unknown locations/styles are ignored instead of crashing.
        assertEquals(
            mapOf(LoadingLocation.Home to LoadingStyle.Prism),
            LoadingLocationStyles.decode("Home=Prism;Nope=WaveRing;Builds=Nope;broken")
        )
        val preferences = AppearancePreferences(
            loadingStyle = LoadingStyle.Spinner,
            loadingStyleByLocation = styles
        )
        assertEquals(LoadingStyle.WaveRing, preferences.loadingStyleFor(LoadingLocation.Home))
        assertEquals(LoadingStyle.Helix, preferences.loadingStyleFor(LoadingLocation.Builds))
        // Locations without a choice use the global style.
        assertEquals(LoadingStyle.Spinner, preferences.loadingStyleFor(LoadingLocation.Profile))
        assertEquals(LoadingStyle.Spinner, preferences.loadingStyleFor(null))
        assertEquals(12, LoadingLocation.entries.size)
    }

    @Test fun nonFiniteThemeFloatsFallBackSafely() {
        assertEquals(shapesFor(0.72f), shapesFor(Float.NaN))
        assertEquals(shapesFor(0.72f), shapesFor(Float.POSITIVE_INFINITY))
        assertEquals(shapesFor(1f), shapesFor(3f))
        assertEquals(shapesFor(0f), shapesFor(-1f))
        assertEquals(0.5f, Float.NaN.safeFinite(0.5f, 0.1f, 1f), 0f)
        assertEquals(0.5f, Float.POSITIVE_INFINITY.safeFinite(0.5f, 0.1f, 1f), 0f)
        assertEquals(0.5f, Float.NEGATIVE_INFINITY.safeFinite(0.5f, 0.1f, 1f), 0f)
        assertEquals(1f, 5f.safeFinite(0.5f, 0.1f, 1f), 0f)
        assertEquals(0.1f, (-5f).safeFinite(0.5f, 0.1f, 1f), 0f)
    }

    @Test fun galleryBackgroundDefaultsAndSamplingAreSafe() {
        val preferences = AppearancePreferences()
        assertEquals(null, preferences.backgroundImagePath)
        assertEquals(0.45f, preferences.backgroundImageDim, 0f)
        assertEquals(BackgroundImageFit.Crop, preferences.backgroundImageFit)
        assertEquals(BackgroundImagePosition.Center, preferences.backgroundImagePosition)
        assertEquals(1, backgroundImageSampleSize(1200, 800))
        assertEquals(4, backgroundImageSampleSize(6000, 4000))
        assertTrue(displayBackgroundAlpha(DisplayBackgroundStyle.Plain, false, false, GlassBlur.Off, true) < 1f)
    }

}
