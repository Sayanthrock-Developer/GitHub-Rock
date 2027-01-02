package com.sayanthrock.githubrock

import android.app.LocaleManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.sayanthrock.githubrock.core.navigation.GitHubExternalLinkLauncher
import com.sayanthrock.githubrock.core.settings.safeGetInt
import com.sayanthrock.githubrock.core.navigation.GitHubUrlPolicy
import com.sayanthrock.githubrock.core.translation.GoogleTranslationService
import com.sayanthrock.githubrock.core.translation.ProvideUiTranslation
import com.sayanthrock.githubrock.core.util.applyDisplayRefreshRate
import com.sayanthrock.githubrock.core.util.resolveActiveDisplay
import com.sayanthrock.githubrock.data.settings.AppPreferences
import com.sayanthrock.githubrock.data.settings.AppearancePreferences
import com.sayanthrock.githubrock.data.settings.DisplayRefreshRate
import com.sayanthrock.githubrock.data.settings.ThemeMode
import com.sayanthrock.githubrock.ui.GitHubRockRoot
import com.sayanthrock.githubrock.ui.MainViewModel
import com.sayanthrock.githubrock.ui.motion.detectMotionCapabilities
import com.sayanthrock.githubrock.ui.theme.GitHubRockTheme
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    companion object {
        /**
         * Latest githubrock:// deep link (for example a tapped system
         * notification). Navigation Compose only reads the activity intent
         * when the graph is first created, so a tap while the app is
         * already running (singleTop -> onNewIntent) must be handed to the
         * NavController explicitly or nothing opens.
         */
        val pendingDeepLink = MutableStateFlow<String?>(null)
    }

    @Inject lateinit var appPreferences: AppPreferences
    @Inject lateinit var translationService: GoogleTranslationService
    @Inject lateinit var packageInstallTracker: com.sayanthrock.githubrock.data.repository.PackageInstallTracker
    private val viewModel: MainViewModel by viewModels()
    private var selectedRefreshRate: DisplayRefreshRate = DisplayRefreshRate.Automatic
    private var refreshRateLoaded = false
    private var activeDisplayId: Int? = null
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = reapplyIfActiveDisplayChanged()
        override fun onDisplayRemoved(displayId: Int) = reapplyIfActiveDisplayChanged()
        override fun onDisplayChanged(displayId: Int) {
            if (refreshRateLoaded && (activeDisplayId == null || activeDisplayId == displayId)) {
                applyRefreshRate(selectedRefreshRate)
            }
        }
    }

    private fun reapplyIfActiveDisplayChanged() {
        if (!refreshRateLoaded) return
        val currentId = resolveActiveDisplay(window?.decorView?.display)?.displayId
        if (currentId != null && currentId != activeDisplayId) {
            applyRefreshRate(selectedRefreshRate)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Window/activity transitions are handled by Compose navigation. Removing
        // the platform animation avoids a double animation and the black/white
        // starting-window flash on slower devices.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
        // Explicitly keep the system navigation region transparent on devices/ROMs
        // that may otherwise apply a legacy navigation-bar surface.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        // Render into short-edge cutout areas; Compose safe-drawing insets and
        // the curved-edge guard keep content readable on curved displays.
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode =
                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.navigationBarDividerColor = Color.TRANSPARENT
        }
        applyImmersiveNavigationBar()
        if (consumeOAuthCallback(intent)) setIntent(Intent())
        captureDeepLink(intent)
        if (redirectNonRepositoryGitHubUrl(intent)) {
            finish()
            return
        }
        lifecycleScope.launch {
            runCatching {
                appPreferences.appearance.map { it.refreshRate }.distinctUntilChanged().collect { selection ->
                    selectedRefreshRate = selection
                    refreshRateLoaded = true
                    runCatching { applyRefreshRate(selection) }
                }
            }
        }
        lifecycleScope.launch {
          runCatching {
            val initialLanguageTag = appPreferences.appLanguageTag.first()
            applyAppLanguage(initialLanguageTag)
            var appliedLanguageTag = initialLanguageTag
            appPreferences.appLanguageTag
                .distinctUntilChanged()
                .collect { languageTag ->
                    if (languageTag == appliedLanguageTag) return@collect
                    appliedLanguageTag = languageTag
                    applyAppLanguage(languageTag)
                    recreate()
                }
          }
        }

        // Fast cold start: record the navigation epoch off the main thread so
        // SharedPreferences/DiagnosticsStore disk I/O never delays frame 1.
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val epochPrefs = getSharedPreferences("navigation_epoch", MODE_PRIVATE)
                val lastVersion = epochPrefs.safeGetInt("version_code", 0)
                if (lastVersion != BuildConfig.VERSION_CODE) {
                    com.sayanthrock.githubrock.core.diagnostics.DiagnosticsStore(this@MainActivity).record(
                        com.sayanthrock.githubrock.core.diagnostics.DiagnosticCategory.LOG,
                        "navigation epoch $lastVersion -> ${BuildConfig.VERSION_CODE}; saved back stack not restored"
                    )
                    epochPrefs.edit().putInt("version_code", BuildConfig.VERSION_CODE).apply()
                }
            }
        }
        val motionCapabilities = detectMotionCapabilities(this)
        setContent {
            val appearance = appPreferences.appearance.collectAsStateWithLifecycle(
                initialValue = AppearancePreferences(showImages = false)
            ).value
            val useDarkTheme = when (appearance.themeMode) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            // Dynamic wallpaper colors are enabled only by the explicit System Dynamic accent choice.
            val useSystemDynamicColors = appearance.themeMode == ThemeMode.System && appearance.dynamicColor
            val view = LocalView.current
            GitHubRockTheme(
                darkTheme = useDarkTheme,
                dynamicColor = useSystemDynamicColors,
                // True black is an explicit appearance preference. Do not force it for every dark theme.
                trueBlack = appearance.trueBlack,
                surfaceStyle = com.sayanthrock.githubrock.data.settings.RockSurfaceStyle.fromStored(appearance.surfaceStyle.name),
                shapePreset = com.sayanthrock.githubrock.data.settings.RockShapePreset.fromStored(appearance.shapePreset.name),
                shapeScale = appearance.shapeScale,
                surfaceOpacity = appearance.surfaceOpacity,
                surfaceBorder = appearance.surfaceBorder,
                surfaceElevation = appearance.surfaceElevation,
                surfaceBlur = appearance.surfaceBlur,
                surfaceContrast = appearance.surfaceContrast,
                backgroundDepth = appearance.backgroundDepth,
                glassBlur = appearance.glassBlur,
                displayBackgroundStyle = appearance.displayBackgroundStyle,
                glowAnimated = appearance.glowAnimated,
                accentColor = appearance.accentColor,
                customAccentHex = appearance.customAccentHex,
                themeStyle = appearance.themeStyle,
                displaySize = appearance.displaySize,
                fontSize = appearance.fontSize,
                fontWeight = appearance.fontWeight,
                fontFamily = appearance.fontFamily,
                loadingStyle = appearance.loadingStyle,
                loadingStyleByLocation = appearance.loadingStyleByLocation,
                codeColorStyle = appearance.codeColorStyle,
                logDisplayStyle = appearance.logDisplayStyle,
                reduceMotion = appearance.reduceMotion || motionCapabilities.animationsDisabled,
                showImages = appearance.showImages,
                remoteImageShape = appearance.remoteImages.shape,
                remoteImagePlaceholder = appearance.remoteImages.placeholder,
                backgroundImagePath = appearance.backgroundImagePath,
                backgroundImageDim = appearance.backgroundImageDim,
                backgroundImageBlur = appearance.backgroundImageBlur,
                backgroundImageFit = appearance.backgroundImageFit,
                backgroundImagePosition = appearance.backgroundImagePosition
            ) {
                SideEffect {
                    // Keep the system bottom navigation bar hidden (transient swipe to reveal)
                    // and sync status-bar icon contrast with the resolved Compose theme.
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = !useDarkTheme
                        isAppearanceLightNavigationBars = !useDarkTheme
                        systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        hide(WindowInsetsCompat.Type.navigationBars())
                    }
                }
                ProvideUiTranslation(appearance.appLanguageTag, translationService) {
                    GitHubRockRoot(viewModel)
                }
            }
        }
    }

    /** Hides the system bottom navigation bar for clean full-screen display. */
    private fun applyImmersiveNavigationBar() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.navigationBars())
        }
    }

    /** Requests a refresh rate for this activity window; Android may choose another supported mode. */
    private fun applyRefreshRate(selection: DisplayRefreshRate) {
        activeDisplayId = applyDisplayRefreshRate(selection)
    }

    override fun onStart() {
        super.onStart()
        getSystemService(DisplayManager::class.java)?.registerDisplayListener(
            displayListener,
            Handler(Looper.getMainLooper()),
        )
        if (refreshRateLoaded) applyRefreshRate(selectedRefreshRate)
    }

    override fun onStop() {
        getSystemService(DisplayManager::class.java)?.unregisterDisplayListener(displayListener)
        super.onStop()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (refreshRateLoaded) applyRefreshRate(selectedRefreshRate)
    }

    override fun onResume() {
        super.onResume()
        // The first DataStore value is applied by the collector. Avoid overriding it
        // with the default Automatic value during initial activity startup.
        if (refreshRateLoaded) applyRefreshRate(selectedRefreshRate)
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { packageInstallTracker.reconcileInstalledDownloads() }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveNavigationBar()
            if (refreshRateLoaded) applyRefreshRate(selectedRefreshRate)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (refreshRateLoaded) applyRefreshRate(selectedRefreshRate)
    }

    private fun applyAppLanguage(tag: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = getSystemService(LocaleManager::class.java)
            localeManager.applicationLocales = if (tag.isNullOrBlank()) {
                android.os.LocaleList.getEmptyLocaleList()
            } else {
                android.os.LocaleList.forLanguageTags(tag)
            }
            return
        }

        val configuration = Configuration(resources.configuration)
        if (tag.isNullOrBlank()) {
            configuration.setLocale(Locale.getDefault())
        } else {
            configuration.setLocale(Locale.forLanguageTag(tag))
        }
        resources.updateConfiguration(configuration, resources.displayMetrics)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (consumeOAuthCallback(intent)) {
            setIntent(Intent())
        } else if (!redirectNonRepositoryGitHubUrl(intent)) {
            captureDeepLink(intent)
            setIntent(intent)
        }
    }

    private fun captureDeepLink(incomingIntent: Intent) {
        val uri = incomingIntent.data ?: return
        if (uri.scheme.equals("githubrock", true) &&
            !uri.host.equals("oauth", true)
        ) {
            pendingDeepLink.value = uri.toString()
        }
    }

    private fun consumeOAuthCallback(incomingIntent: Intent): Boolean {
        val uri = incomingIntent.data ?: return false
        if (uri.scheme.equals("githubrock", true) && uri.host.equals("oauth", true) && uri.path == "/callback") {
            viewModel.handleSharedOAuthCallback(uri)
            incomingIntent.data = null
            return true
        }
        return false
    }

    private fun redirectNonRepositoryGitHubUrl(incomingIntent: Intent): Boolean {
        val url = incomingIntent.dataString ?: return false
        if (!GitHubUrlPolicy.isGitHubHttpsUrl(url) || GitHubUrlPolicy.isRepositoryUrl(url)) return false
        val opened = GitHubExternalLinkLauncher.open(this, url)
        if (opened) incomingIntent.data = null
        return opened
    }
}
