package com.sayanthrock.githubrock

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Crash-on-tap regression guards (v0.3.4 audit): conditional hooks, corrupt
 * DataStore, unguarded navigation, enum saved-state and unstable side-swipe
 * must not come back.
 */
class CrashGuardContractTest {

    private fun source(path: String): String {
        val candidates = listOf(File("src/main/$path"), File("app/src/main/$path"))
        return candidates.firstOrNull(File::isFile)?.readText()
            ?: error("$path was not found from ${File(".").absolutePath}")
    }

    @Test
    fun rockPressScaleHooksAreUnconditional() {
        val text = source("java/com/sayanthrock/githubrock/ui/motion/RockMotionComponents.kt")
        assertFalse(text.contains("if (!enabled) return@composed"))
        assertTrue(text.contains("rememberUpdatedState(enabled)"))
    }

    @Test
    fun multitaskBarHooksRunBeforeEarlyReturn() {
        val text = source("java/com/sayanthrock/githubrock/ui/navigation/MultitaskBar.kt")
        val scrollState = text.indexOf("val scrollState = rememberScrollState()")
        val earlyReturn = text.indexOf("if (recents.size < 2) return")
        assertTrue(scrollState in 0 until earlyReturn)
        assertTrue(text.contains("safeNavigate(route)"))
    }

    @Test
    fun dataStoreHasCorruptionHandlerAndSafeEdit() {
        val text = source("java/com/sayanthrock/githubrock/data/settings/AppPreferences.kt")
        assertTrue(text.contains("ReplaceFileCorruptionHandler"))
        assertTrue(text.contains("private suspend fun safeEdit"))
        // Only safeEdit itself may touch the raw store edit.
        assertTrue(text.split("context.dataStore.edit").size - 1 == 1)
        assertFalse(text.contains(".retryWhen"))
    }

    @Test
    fun navigationIsGuarded() {
        val nav = source("java/com/sayanthrock/githubrock/ui/navigation/AppNavigationV2.kt")
        assertFalse(nav.contains("navController.navigate("))
        assertFalse(nav.contains("navController::navigateUp"))
        val modern = source("java/com/sayanthrock/githubrock/ui/navigation/ModernNavigationChrome.kt")
        assertFalse(modern.contains("saveState = true"))
        assertFalse(modern.contains("restoreState = true"))
    }

    @Test
    fun navigationCoreIsSimplestStableShape() {
        val root = source("java/com/sayanthrock/githubrock/ui/GitHubRockRoot.kt")
        // v0.3.6 crash revert: one standard controller, no account/generation
        // keying recreating the NavHost after login, and no multitask or
        // side-swipe overlays over the content.
        assertTrue(root.contains("val navController = rememberNavController()"))
        assertFalse(root.contains("navGeneration"))
        assertFalse(root.contains("navAccountKey"))
        assertFalse(root.contains("MultitaskBar("))
        assertFalse(root.contains("sideSwipeNavigation"))
        val nav = source("java/com/sayanthrock/githubrock/ui/navigation/AppNavigationV2.kt")
        assertTrue(nav.contains("enterTransition = { EnterTransition.None }"))
        assertTrue(nav.contains("exitTransition = { ExitTransition.None }"))
    }

    @Test
    fun selfHealGuardsStayInPlace() {
        val safeNav = source("java/com/sayanthrock/githubrock/ui/navigation/SafeNavigation.kt")
        assertTrue(safeNav.contains("plain-fallback"))
        assertFalse(safeNav.contains("navigationFailureHandler"))
        assertFalse(safeNav.contains("destinationChanged"))
        assertTrue(safeNav.contains("DiagnosticsStore"))
        val motion = source("java/com/sayanthrock/githubrock/ui/motion/RockMotionComponents.kt")
        assertFalse(motion.contains(".pointerInput("))
        val translation = source("java/com/sayanthrock/githubrock/core/translation/UiTranslation.kt")
        assertTrue(translation.indexOf("LaunchedEffect(translator, text)") <
            translation.indexOf("if (translator == null"))
        val tokenStore = source("java/com/sayanthrock/githubrock/core/security/SecureTokenStore.kt")
        assertTrue(tokenStore.contains("MAX_ACCOUNTS"))
        assertTrue(tokenStore.contains("safeGetInt(KEY_COUNT"))
    }

    @Test
    fun savedStateEnumsAreStoredByName() {
        val screens = listOf(
            "AppInformationScreen.kt", "FeaturePreviewScreen.kt", "NativeProfileScreen.kt",
            "RepositoriesScreen.kt", "RepositoryHubContent.kt", "RepositoryHubScreen.kt",
        )
        val directEnum = Regex("""mutableStateOf\([A-Z][A-Za-z]*\.[A-Z][A-Za-z]*\)""")
        screens.forEach { name ->
            val text = source("java/com/sayanthrock/githubrock/ui/screens/$name")
            assertFalse("$name stores an enum directly in rememberSaveable", directEnum.containsMatchIn(text))
            assertFalse(text.contains("mutableStateOf<RepoSection?>"))
        }
    }
}
