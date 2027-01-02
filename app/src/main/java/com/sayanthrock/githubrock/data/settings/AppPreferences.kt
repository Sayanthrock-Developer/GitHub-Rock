package com.sayanthrock.githubrock.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.sayanthrock.githubrock.core.copilot.CopilotModelChoice
import com.sayanthrock.githubrock.core.download.DownloadMirror
import com.sayanthrock.githubrock.core.download.DownloadMirrorSettings
import com.sayanthrock.githubrock.core.translation.TranslatorProvider
import com.sayanthrock.githubrock.core.translation.TranslatorSettings
import com.sayanthrock.githubrock.updates.ScheduledUpdateCheckSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import java.io.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.catch

// A corrupted preferences file (killed mid-write, restored backup, storage
// error) is replaced with empty preferences instead of throwing
// CorruptionException into every collector and closing the app on open.
// Settings fall back to defaults; accounts/tokens live in a separate store.
private val Context.dataStore by preferencesDataStore(
    name = "github_rock_preferences",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

/**
 * Stable on-phone keys for unsent issue / pull-request comment drafts.
 * Owner and repository are case-insensitive on GitHub, so they are stored
 * lower-case; issue and pull-request drafts never share a key.
 */
object CommentDraftKey {
    fun issue(owner: String, repo: String, number: Int): String? = build("issue", owner, repo, number)
    fun pull(owner: String, repo: String, number: Int): String? = build("pull", owner, repo, number)

    private fun build(kind: String, owner: String, repo: String, number: Int): String? {
        val cleanOwner = owner.trim().lowercase()
        val cleanRepo = repo.trim().lowercase()
        if (cleanOwner.isBlank() || cleanRepo.isBlank() || number <= 0) return null
        if ('/' in cleanOwner || '/' in cleanRepo) return null
        return "$kind:$cleanOwner/$cleanRepo#$number"
    }
}

enum class ThemeMode { System, Light, Dark; companion object { fun fromStored(value: String?): ThemeMode = entries.firstOrNull { it.name == value } ?: System } }
enum class RockSurfaceStyle { Solid, Soft, Glass, Frosted, Adaptive; companion object { fun fromStored(value: String?): RockSurfaceStyle = entries.firstOrNull { it.name == value } ?: Adaptive } }
enum class RockShapePreset(val scale: Float) { Sharp(0.08f), Compact(0.28f), Rounded(0.50f), Soft(0.68f), ExtraRounded(0.82f), Pill(1f); companion object { fun fromStored(value: String?): RockShapePreset = entries.firstOrNull { it.name == value } ?: Rounded } }
enum class ThemeStyle { Clean, RockSignature, LiquidGlass, LiquidGlassBeta, Studio, Midnight, Aurora, HighContrast, Obsidian, Nebula, SolarFlare, OceanDepth, Sakura, RoyalGold, EmeraldForest, CrimsonNoir, ArcticIce, SunsetDune, ElectricLime, Monochrome, GitHub; companion object { fun fromStored(value: String?): ThemeStyle = entries.firstOrNull { it.name == value } ?: Clean } }
enum class GlassBlur { Off, Low, Medium, High; companion object { fun fromStored(value: String?): GlassBlur = entries.firstOrNull { it.name == value } ?: Off } }
enum class DisplayBackgroundStyle { Auto, Glow, Gradient, Plain, GlassCanvas; companion object { fun fromStored(value: String?): DisplayBackgroundStyle = entries.firstOrNull { it.name == value } ?: Plain } }
enum class BackgroundImageFit { Crop, Fit; companion object { fun fromStored(value: String?): BackgroundImageFit = entries.firstOrNull { it.name == value } ?: Crop } }
enum class BackgroundImagePosition { Center, Top, Bottom; companion object { fun fromStored(value: String?): BackgroundImagePosition = entries.firstOrNull { it.name == value } ?: Center } }
enum class AccentColor { DefaultGitHubRock, Red, Orange, Yellow, Green, Teal, Cyan, Blue, Indigo, Purple, Pink, Custom, Violet, Emerald, Rose, Coral, Amber; companion object { fun fromStored(value: String?): AccentColor = entries.firstOrNull { it.name == value } ?: DefaultGitHubRock } }
enum class DisplaySize { Small, Standard, Large; companion object { fun fromStored(value: String?): DisplaySize = entries.firstOrNull { it.name == value } ?: Standard } }
/**
 * App-level display refresh rate preference.
 *
 * Uses a sealed model instead of a fixed enum so every refresh rate reported
 * by a device display (including 144 Hz, 165 Hz, or LTPO rates) can be
 * selected and persisted without losing backwards compatibility with legacy
 * stored keys such as `"Automatic"` or `"Hz120"`.
 */
sealed interface DisplayRefreshRate {
    val hz: Int?
    val storageKey: String

    data object Automatic : DisplayRefreshRate {
        override val hz: Int? = null
        override val storageKey: String = "Automatic"
    }

    data class Fixed(val targetHz: Int) : DisplayRefreshRate {
        init {
            require(targetHz > 0) { "Refresh rate must be positive, got $targetHz" }
        }

        override val hz: Int = targetHz
        override val storageKey: String = "Hz$targetHz"
    }

    companion object {
        val Hz165 = Fixed(165)
        val Hz144 = Fixed(144)
        val Hz120 = Fixed(120)
        val Hz90 = Fixed(90)
        val Hz60 = Fixed(60)
        val Hz50 = Fixed(50)
        val Hz48 = Fixed(48)
        val Hz45 = Fixed(45)

        val entries: List<DisplayRefreshRate> = listOf(Automatic, Hz120, Hz90, Hz60, Hz50, Hz48, Hz45)

        fun forHz(hz: Int?): DisplayRefreshRate =
            if (hz == null || hz <= 0) Automatic else Fixed(hz)

        fun fromStored(value: String?): DisplayRefreshRate {
            val trimmed = value?.trim().orEmpty()
            if (trimmed.isEmpty() || trimmed.equals("Automatic", ignoreCase = true)) {
                return Automatic
            }
            val parsed = if (trimmed.startsWith("Hz", ignoreCase = true)) {
                trimmed.drop(2).toIntOrNull()
            } else {
                trimmed.toIntOrNull()
            }
            return if (parsed != null && parsed > 0) Fixed(parsed) else Automatic
        }
    }
}
enum class FontSize { Small, Default, Large; companion object { fun fromStored(value: String?): FontSize = entries.firstOrNull { it.name == value } ?: Default } }
enum class FontWeightStyle { Light, Default, Bold; companion object { fun fromStored(value: String?): FontWeightStyle = entries.firstOrNull { it.name == value } ?: Default } }
enum class AppFontFamily { SystemSans, Serif, Monospace, Inter, Poppins, SpaceGrotesk, PlayfairDisplay, JetBrainsMono; companion object { fun fromStored(value: String?): AppFontFamily = entries.firstOrNull { it.name == value } ?: SystemSans } }
enum class LoadingStyle { Spinner, Linear, Pulse, Skeleton, Liquid, Orbit, Shimmer, Morph, RockRing, AuroraWave, CometTrail, Ripple, Helix, Prism, SignatureDots, WaveRing, FinishRing, LeapfrogDots, InchwormBar, SkeletonReveal; companion object { fun fromStored(value: String?): LoadingStyle = entries.firstOrNull { it.name == value } ?: Spinner } }

/** App locations that show loading and can each use their own animation. */
enum class LoadingLocation {
    Home, Explore, Repositories, Builds, Downloads, Profile, Repository,
    Account, Notifications, Settings, Login, Setup;
    companion object { fun fromStored(value: String?): LoadingLocation? = entries.firstOrNull { it.name == value } }
}

/** Per-location loading styles, stored as "Home=WaveRing;Builds=Helix". */
object LoadingLocationStyles {
    fun encode(styles: Map<LoadingLocation, LoadingStyle>): String =
        LoadingLocation.entries.mapNotNull { location -> styles[location]?.let { "${location.name}=${it.name}" } }.joinToString(";")
    fun decode(value: String?): Map<LoadingLocation, LoadingStyle> {
        if (value.isNullOrBlank()) return emptyMap()
        return value.split(';').mapNotNull { entry ->
            val parts = entry.split('=', limit = 2)
            if (parts.size != 2) return@mapNotNull null
            val location = LoadingLocation.fromStored(parts[0].trim()) ?: return@mapNotNull null
            val style = LoadingStyle.entries.firstOrNull { it.name == parts[1].trim() } ?: return@mapNotNull null
            location to style
        }.toMap()
    }
}
/**
 * One-tap design presets. Each preset writes existing appearance keys in a
 * single DataStore edit, so the whole app changes together with no flicker.
 * Accent, language and navigation items are never touched, so the user's own
 * choices survive a preset.
 */
enum class DesignPreset { EasyForEveryone, VividGlass, CalmFocus }

enum class AnimationStyle { Liquid, Spring, Cinematic, Magnetic, RockFlow; companion object { fun fromStored(value: String?): AnimationStyle = entries.firstOrNull { it.name == value } ?: Spring } }
enum class CodeColorStyle { Classic, Ocean, Sunset, Monochrome, GitHub; companion object { fun fromStored(value: String?): CodeColorStyle = entries.firstOrNull { it.name == value } ?: Classic } }
enum class LogDisplayStyle { Dialog, Terminal; companion object { fun fromStored(value: String?): LogDisplayStyle = entries.firstOrNull { it.name == value } ?: Terminal } }
enum class NavigationBarStyle {
    Signature, Premium, Classic, Compact, IconOnly, GlassDock, NeonGlow, PillLabel, DotIndicator, GradientBar;
    companion object {
        fun fromStored(value: String?): NavigationBarStyle =
            entries.firstOrNull { it.name == value } ?: GlassDock
    }
}

/**
 * Navigation bar destinations, persisted as their stable route names.
 * The bar always shows between [MIN] and [MAX] destinations in the user's order.
 */
object NavigationItems {
    const val MIN = 3
    const val MAX = 6
    private const val SEPARATOR = ","

    val available: List<String> = listOf("home", "explore", "repositories", "builds", "downloads", "profile", "settings")
    // Settings is in the bar by default: Home -> Settings is one tap, no Profile detour.
    val default: List<String> = listOf("home", "repositories", "builds", "downloads", "profile", "settings")
    private val legacyDefault: List<String> = listOf("home", "repositories", "builds", "downloads", "profile")

    /** Drops unknown or duplicate routes, caps the list, and tops it up to the minimum. */
    fun normalize(values: Iterable<String>): List<String> {
        val unique = values.map(String::trim).filter { it in available }.distinct().take(MAX).toMutableList()
        if (unique.isEmpty()) return default
        default.forEach { route -> if (unique.size < MIN && route !in unique) unique += route }
        return unique.take(MAX)
    }

    fun encode(values: Iterable<String>): String = normalize(values).joinToString(SEPARATOR)

    fun decode(value: String?): List<String> {
        if (value.isNullOrBlank()) return default
        val stored = value.split(SEPARATOR).map(String::trim)
        // Users still on the old five-item default get Settings added once;
        // a customised bar is left exactly as the user arranged it.
        return if (stored == legacyDefault) default else normalize(stored)
    }

    /** Start tab (Komi #1048): a top-level route, Home when unset/unknown. */
    fun startTabFromStored(value: String?): String =
        value?.trim()?.takeIf { it in available } ?: "home"
}

data class AppearancePreferences(
    val themeMode: ThemeMode = ThemeMode.System,
    val surfaceStyle: RockSurfaceStyle = RockSurfaceStyle.Adaptive,
    val shapePreset: RockShapePreset = RockShapePreset.Rounded,
    val shapeScale: Float = RockShapePreset.Rounded.scale,
    val surfaceOpacity: Float = 1f,
    val surfaceBorder: Float = 1f,
    val surfaceElevation: Float = 0f,
    val surfaceBlur: Float = 0f,
    val surfaceContrast: Float = 1f,
    val backgroundDepth: Float = 0.08f,
    val themeStyle: ThemeStyle = ThemeStyle.Clean,
    val glassBlur: GlassBlur = GlassBlur.Off,
    val displayBackgroundStyle: DisplayBackgroundStyle = DisplayBackgroundStyle.Plain,
    val backgroundImagePath: String? = null,
    val backgroundImageDim: Float = 0.45f,
    val backgroundImageBlur: Float = 0f,
    val backgroundImageFit: BackgroundImageFit = BackgroundImageFit.Crop,
    val backgroundImagePosition: BackgroundImagePosition = BackgroundImagePosition.Center,
    val glowAnimated: Boolean = false,
    val accentColor: AccentColor = AccentColor.DefaultGitHubRock,
    val customAccentHex: String = "",
    val recentAccentColors: List<String> = emptyList(),
    val displaySize: DisplaySize = DisplaySize.Standard,
    val refreshRate: DisplayRefreshRate = DisplayRefreshRate.Automatic,
    val fontSize: FontSize = FontSize.Default,
    val fontWeight: FontWeightStyle = FontWeightStyle.Default,
    val fontFamily: AppFontFamily = AppFontFamily.SystemSans,
    val appLanguageTag: String? = null,
    val loadingStyle: LoadingStyle = LoadingStyle.Spinner,
    val loadingStyleByLocation: Map<LoadingLocation, LoadingStyle> = emptyMap(),
    val animationStyle: AnimationStyle = AnimationStyle.Spring,
    val animationSpeed: Float = 1f,
    val codeColorStyle: CodeColorStyle = CodeColorStyle.Classic,
    val logDisplayStyle: LogDisplayStyle = LogDisplayStyle.Terminal,
    // Transparent iOS-style navigation dock; all 10 navigation styles remain selectable.
    val navigationBarStyle: NavigationBarStyle = NavigationBarStyle.GlassDock,
    val navigationItems: List<String> = NavigationItems.default,
    val startTab: String = "home",
    val dynamicColor: Boolean = false,
    val trueBlack: Boolean = false,
    val showImages: Boolean = true,
    val remoteImages: RemoteImageSettings = RemoteImageSettings(),
    val workflowPreview: Boolean = true,
    val workflowStepDetails: Boolean = true,
    val statusColors: Boolean = true,
    val actionsControls: Boolean = true,
    val repositoryManager: Boolean = true,
    val fileTools: Boolean = true,
    val compactCards: Boolean = false,
    val reduceMotion: Boolean = false
)

/** Location style when chosen, otherwise the global loading style. */
fun AppearancePreferences.loadingStyleFor(location: LoadingLocation?): LoadingStyle =
    location?.let { loadingStyleByLocation[it] } ?: loadingStyle

@Singleton
class AppPreferences @Inject constructor(@ApplicationContext private val context: Context) {
    // A corrupted preferences file must never close the app when a screen
    // (Customize, Downloads settings) starts collecting: fall back to
    // defaults for that read instead of crashing the collector.
    private val safeData = context.dataStore.data.catch { error ->
        // Corruption is already replaced by the corruption handler above;
        // any other IO failure reads as defaults for this collection
        // instead of crashing it (the old retryWhen loop re-emitted empty
        // preferences every second forever on a persistently bad file).
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    /**
     * Every settings write goes through here. A failed edit (corrupt store,
     * disk full, IO error) must never propagate into viewModelScope /
     * rememberCoroutineScope and close the app on a Settings tap; the value
     * simply stays unchanged. Cancellation is always rethrown.
     * Returns true when the edit was applied.
     */
    private suspend fun safeEdit(transform: suspend (androidx.datastore.preferences.core.MutablePreferences) -> Unit): Boolean =
        try {
            context.dataStore.edit(transform)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            false
        } catch (_: Exception) {
            false
        }

    // A value stored with an unexpected type by an older build reads as
    // absent (default) instead of crashing the collector. The type check is
    // reified and inline so it runs here, not at the typed call site.
    private inline fun <reified T> Preferences.safe(key: Preferences.Key<T>): T? =
        this[key] as? T

    val appearance: Flow<AppearancePreferences> = safeData.map { preferences ->
        AppearancePreferences(
            themeMode = ThemeMode.fromStored(preferences.safe(THEME_MODE)),
            surfaceStyle = RockSurfaceStyle.fromStored(preferences.safe(SURFACE_STYLE)),
            shapePreset = RockShapePreset.fromStored(preferences.safe(SHAPE_PRESET)),
            shapeScale = (preferences.safe(SHAPE_SCALE) ?: RockShapePreset.Rounded.scale).coerceFiniteIn(RockShapePreset.Rounded.scale, 0.08f, 1f),
            surfaceOpacity = (preferences.safe(SURFACE_OPACITY) ?: 1f).coerceFiniteIn(1f, 0.55f, 1f),
            surfaceBorder = (preferences.safe(SURFACE_BORDER) ?: 0.38f).coerceFiniteIn(0.38f, 0f, 1f),
            surfaceElevation = (preferences.safe(SURFACE_ELEVATION) ?: 2f).coerceFiniteIn(2f, 0f, 12f),
            surfaceBlur = (preferences.safe(SURFACE_BLUR) ?: 0f).coerceFiniteIn(0f, 0f, 24f),
            surfaceContrast = (preferences.safe(SURFACE_CONTRAST) ?: 1f).coerceFiniteIn(1f, 0.85f, 1.15f),
            backgroundDepth = (preferences.safe(BACKGROUND_DEPTH) ?: 0.08f).coerceFiniteIn(0.08f, 0f, 0.30f),
            themeStyle = ThemeStyle.fromStored(preferences.safe(THEME_STYLE)),
            glassBlur = GlassBlur.fromStored(preferences.safe(GLASS_BLUR)),
            displayBackgroundStyle = DisplayBackgroundStyle.fromStored(preferences.safe(DISPLAY_BACKGROUND_STYLE)),
            backgroundImagePath = preferences.safe(BACKGROUND_IMAGE_PATH)?.takeIf(String::isNotBlank),
            backgroundImageDim = (preferences.safe(BACKGROUND_IMAGE_DIM) ?: 0.45f).coerceFiniteIn(0.45f, 0f, 0.85f),
            backgroundImageBlur = (preferences.safe(BACKGROUND_IMAGE_BLUR) ?: 0f).coerceFiniteIn(0f, 0f, 24f),
            backgroundImageFit = BackgroundImageFit.fromStored(preferences.safe(BACKGROUND_IMAGE_FIT)),
            backgroundImagePosition = BackgroundImagePosition.fromStored(preferences.safe(BACKGROUND_IMAGE_POSITION)),
            glowAnimated = preferences.safe(GLOW_ANIMATED) ?: false,
            accentColor = AccentColor.fromStored(preferences.safe(ACCENT_COLOR)),
            customAccentHex = preferences.safe(CUSTOM_ACCENT_HEX).orEmpty(),
            recentAccentColors = parseRecentAccentColors(preferences.safe(RECENT_ACCENT_COLORS)),
            displaySize = DisplaySize.fromStored(preferences.safe(DISPLAY_SIZE)),
            refreshRate = DisplayRefreshRate.fromStored(preferences.safe(DISPLAY_REFRESH_RATE)),
            fontSize = FontSize.fromStored(preferences.safe(FONT_SIZE)),
            fontWeight = FontWeightStyle.fromStored(preferences.safe(FONT_WEIGHT)),
            fontFamily = AppFontFamily.fromStored(preferences.safe(FONT_FAMILY)),
            appLanguageTag = preferences.safe(APP_LANGUAGE_TAG),
            loadingStyle = LoadingStyle.fromStored(preferences.safe(LOADING_STYLE)),
            loadingStyleByLocation = LoadingLocationStyles.decode(preferences.safe(LOADING_STYLE_BY_LOCATION)),
            animationStyle = AnimationStyle.fromStored(preferences.safe(ANIMATION_STYLE)),
            animationSpeed = (preferences.safe(ANIMATION_SPEED) ?: 1f).coerceFiniteIn(1f, 0.5f, 1.5f),
            codeColorStyle = CodeColorStyle.fromStored(preferences.safe(CODE_COLOR_STYLE)),
            logDisplayStyle = LogDisplayStyle.fromStored(preferences.safe(LOG_DISPLAY_STYLE)),
            navigationBarStyle = NavigationBarStyle.fromStored(preferences.safe(NAVIGATION_BAR_STYLE)),
            navigationItems = NavigationItems.decode(preferences.safe(NAVIGATION_ITEMS)),
            startTab = NavigationItems.startTabFromStored(preferences.safe(START_TAB)),
            dynamicColor = preferences.safe(DYNAMIC_COLOR) ?: false,
            trueBlack = preferences.safe(TRUE_BLACK) ?: false,
            showImages = preferences.safe(SHOW_IMAGES) ?: true,
            remoteImages = RemoteImageSettings(
                allEnabled = preferences.safe(REMOTE_IMAGES_ALL) ?: (preferences.safe(SHOW_IMAGES) ?: true),
                avatarOverride = RemoteImageOverride.fromStored(preferences.safe(REMOTE_IMAGES_AVATARS)),
                repositoryArtworkOverride = RemoteImageOverride.fromStored(preferences.safe(REMOTE_IMAGES_REPOSITORY_ARTWORK)),
                profileRepositoryOverride = RemoteImageOverride.fromStored(preferences.safe(REMOTE_IMAGES_PROFILE_REPOSITORY)),
                networkPolicy = RemoteImageNetworkPolicy.fromStored(preferences.safe(REMOTE_IMAGES_NETWORK)),
                quality = RemoteImageQuality.fromStored(preferences.safe(REMOTE_IMAGES_QUALITY)),
                cacheImages = preferences.safe(REMOTE_IMAGES_CACHE) ?: true,
                shape = RemoteImageShape.fromStored(preferences.safe(REMOTE_IMAGES_SHAPE)),
                size = RemoteImageSize.fromStored(preferences.safe(REMOTE_IMAGES_SIZE)),
                placeholder = RemoteImagePlaceholder.fromStored(preferences.safe(REMOTE_IMAGES_PLACEHOLDER)),
                animation = RemoteImageAnimation.fromStored(preferences.safe(REMOTE_IMAGES_ANIMATION))
            ),
            workflowPreview = preferences.safe(WORKFLOW_PREVIEW) ?: true,
            workflowStepDetails = preferences.safe(WORKFLOW_STEP_DETAILS) ?: true,
            statusColors = preferences.safe(STATUS_COLORS) ?: true,
            actionsControls = preferences.safe(ACTIONS_CONTROLS) ?: true,
            repositoryManager = preferences.safe(REPOSITORY_MANAGER) ?: true,
            fileTools = preferences.safe(FILE_TOOLS) ?: true,
            compactCards = preferences.safe(COMPACT_CARDS) ?: false,
            reduceMotion = preferences.safe(REDUCE_MOTION) ?: false
        )
    }.catch { error ->
        if (error is CancellationException) throw error
        emit(AppearancePreferences())
    }
    val dynamicColor: Flow<Boolean> = appearance.map { it.dynamicColor }
    val appLanguageTag: Flow<String?> = appearance.map { it.appLanguageTag }
    val biometricLock: Flow<Boolean> = safeData.map { it.safe(BIOMETRIC_LOCK) ?: false }
    val favoriteRepositories: Flow<Set<String>> = safeData.map { it.safe(FAVORITE_REPOSITORIES).orEmpty() }
    val hiddenRepositories: Flow<Set<String>> = safeData.map { it.safe(HIDDEN_REPOSITORIES).orEmpty() }
    val repositorySearchHistory: Flow<List<String>> = safeData.map { preferences -> preferences.safe(REPOSITORY_SEARCH_HISTORY)?.split(HISTORY_SEPARATOR)?.map(String::trim)?.filter(String::isNotBlank).orEmpty() }
    val whatsNewTranslationLanguage: Flow<String?> = safeData.map { it.safe(WHATS_NEW_TRANSLATION_LANGUAGE) }
    /** Self-hosted Forgejo/Gitea hosts added under Tweaks > Network. */
    val forgeHosts: Flow<Set<String>> = safeData.map { it.safe(FORGE_HOSTS).orEmpty() }
    /** System notifications for new GitHub threads (Settings > Notifications). */
    val notificationsEnabled: Flow<Boolean> = safeData.map { it.safe(NOTIFICATIONS_ENABLED) ?: true }
    /** Home My/Public separation. Default ON; OFF shows one combined list. */
    val separateMyPublicRepositories: Flow<Boolean> =
        safeData.map { it.safe(SEPARATE_MY_PUBLIC_REPOSITORIES) ?: true }
    /** When true, downloads wait for an unmetered (Wi-Fi) network. */
    val downloadsWifiOnly: Flow<Boolean> = safeData.map { it.safe(DOWNLOADS_WIFI_ONLY) ?: false }
    /** When true, completed APK downloads are also exported to Download/GitHubRock. */
    val downloadsSaveToPublicFolder: Flow<Boolean> = safeData.map { it.safe(DOWNLOADS_SAVE_TO_PUBLIC_FOLDER) ?: false }
    /** User-chosen SAF folder (tree URI) for exported downloads; null = Download/GitHubRock. */
    val downloadsExportFolderUri: Flow<String?> = safeData.map { it.safe(DOWNLOADS_EXPORT_FOLDER_URI) }
    /** When true, the app-internal APK file is removed once installation succeeds. */
    val deleteApkAfterInstall: Flow<Boolean> = safeData.map { it.safe(DELETE_APK_AFTER_INSTALL) ?: false }
    /** When true, the Downloads navigation tab shows a badge for pending app updates. */
    val pendingUpdatesBadge: Flow<Boolean> = safeData.map { it.safe(PENDING_UPDATES_BADGE) ?: true }
    /** Scheduled background tracked-app update checks (Tweaks > Network). Off by default. */
    val scheduledUpdateChecks: Flow<ScheduledUpdateCheckSettings> = safeData.map {
        ScheduledUpdateCheckSettings.fromStored(
            enabled = it.safe(UPDATE_CHECKS_ENABLED) ?: true,
            intervalMinutes = it.safe(UPDATE_CHECKS_INTERVAL_MINUTES),
            legacyIntervalHours = it.safe(UPDATE_CHECKS_INTERVAL_HOURS),
            wifiOnly = it.safe(UPDATE_CHECKS_WIFI_ONLY) ?: false
        )
    }
    /** Download Mirror selection (Tweaks > Network). Direct GitHub by default. */
    val downloadMirror: Flow<DownloadMirrorSettings> = safeData.map {
        DownloadMirrorSettings(
            enabled = it.safe(DOWNLOAD_MIRROR_ENABLED) ?: false,
            prefix = it.safe(DOWNLOAD_MIRROR_PREFIX).orEmpty(),
            selectionId = it.safe(DOWNLOAD_MIRROR_SELECTION).orEmpty(),
            customPrefix = it.safe(DOWNLOAD_MIRROR_CUSTOM_PREFIX).orEmpty(),
            fastestId = it.safe(DOWNLOAD_MIRROR_FASTEST)
        )
    }
    /** Update health: hide tracked apps that are not installed on this phone. */
    val hideNonInstalledApps: Flow<Boolean> = safeData.map { it.safe(HIDE_NON_INSTALLED_APPS) ?: false }
    /** Dedupe keys for update-available notifications already shown. */
    val notifiedUpdateKeys: Flow<Set<String>> = safeData.map { it.safe(NOTIFIED_UPDATE_KEYS).orEmpty() }
    /** Thread ids already notified, prefixed with the account login. */
    val notificationSeenIds: Flow<Set<String>> = safeData.map { it.safe(NOTIFICATION_SEEN_IDS).orEmpty() }
    /**
     * Translator feature choices (provider/model, target language and the
     * auto-translate toggle). Editable at any time from Translator settings;
     * this does not change the app UI language.
     */
    val translatorSettings: Flow<TranslatorSettings> = safeData.map { preferences ->
        TranslatorSettings(
            provider = TranslatorProvider.fromStored(preferences.safe(TRANSLATOR_PROVIDER)),
            targetLanguage = preferences.safe(TRANSLATOR_TARGET_LANGUAGE)
                ?.takeIf { TranslatorSettings.isOfferedTarget(it) }
                ?: TranslatorSettings().targetLanguage,
            autoTranslate = preferences.safe(TRANSLATOR_AUTO_TRANSLATE) ?: false,
        )
    }
    /** Preferred Copilot Fusion effort/model-picker choice. */
    val copilotModelChoice: Flow<CopilotModelChoice> = safeData.map {
        CopilotModelChoice.fromStored(it.safe(COPILOT_MODEL_CHOICE))
    }

    /**
     * One-time move to the Primer Material design language. Older builds
     * defaulted to liquid glass, animated glow, extra-rounded shapes and
     * wallpaper dynamic colour, often stored without the user choosing
     * them. Reset only those appearance keys once; every style, accent
     * and shape stays selectable afterwards in Appearance.
     */
    suspend fun migrateDesignLanguageIfNeeded() = safeEdit { preferences ->
        if ((preferences.safe(DESIGN_LANGUAGE_VERSION) ?: 0) < 2) {
            preferences[THEME_STYLE] = ThemeStyle.Clean.name
            preferences[DISPLAY_BACKGROUND_STYLE] = DisplayBackgroundStyle.Plain.name
            preferences[GLASS_BLUR] = GlassBlur.Off.name
            preferences[GLOW_ANIMATED] = false
            preferences[SHAPE_PRESET] = RockShapePreset.Rounded.name
            preferences[SHAPE_SCALE] = RockShapePreset.Rounded.scale
            preferences[SURFACE_BORDER] = 1f
            preferences[SURFACE_ELEVATION] = 0f
            preferences[DYNAMIC_COLOR] = false
            preferences[DESIGN_LANGUAGE_VERSION] = 2
        }
    }

    suspend fun applyDesignPreset(preset: DesignPreset) = safeEdit { preferences ->
        when (preset) {
            DesignPreset.EasyForEveryone -> {
                // Biggest text and buttons, strongest contrast, no transparency
                // or movement: easiest to read and tap for everyone, one-handed.
                preferences[THEME_STYLE] = ThemeStyle.HighContrast.name
                preferences[FONT_SIZE] = FontSize.Large.name
                preferences[FONT_WEIGHT] = FontWeightStyle.Bold.name
                preferences[DISPLAY_SIZE] = DisplaySize.Large.name
                preferences[GLASS_BLUR] = GlassBlur.Off.name
                preferences[DISPLAY_BACKGROUND_STYLE] = DisplayBackgroundStyle.Plain.name
                preferences[SURFACE_OPACITY] = 1f
                preferences[SURFACE_BORDER] = 1f
                preferences[SURFACE_CONTRAST] = 1.15f
                preferences[SHAPE_PRESET] = RockShapePreset.ExtraRounded.name
                preferences[SHAPE_SCALE] = RockShapePreset.ExtraRounded.scale
                preferences[REDUCE_MOTION] = true
                preferences[GLOW_ANIMATED] = false
                preferences[COMPACT_CARDS] = false
            }
            DesignPreset.VividGlass -> {
                preferences[THEME_STYLE] = ThemeStyle.LiquidGlassBeta.name
                preferences[GLASS_BLUR] = GlassBlur.High.name
                preferences[DISPLAY_BACKGROUND_STYLE] = DisplayBackgroundStyle.GlassCanvas.name
                preferences[GLOW_ANIMATED] = true
                preferences[SHAPE_PRESET] = RockShapePreset.Pill.name
                preferences[SHAPE_SCALE] = RockShapePreset.Pill.scale
                preferences[REDUCE_MOTION] = false
            }
            DesignPreset.CalmFocus -> {
                preferences[THEME_STYLE] = ThemeStyle.Clean.name
                preferences[DISPLAY_BACKGROUND_STYLE] = DisplayBackgroundStyle.Plain.name
                preferences[GLASS_BLUR] = GlassBlur.Off.name
                preferences[GLOW_ANIMATED] = false
                preferences[ANIMATION_STYLE] = AnimationStyle.RockFlow.name
                preferences[ANIMATION_SPEED] = 0.8f
                preferences[COMPACT_CARDS] = true
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) = safeEdit { it[THEME_MODE] = mode.name }
    suspend fun setSurfaceStyle(style: RockSurfaceStyle) = safeEdit { it[SURFACE_STYLE] = style.name }
    suspend fun setShapePreset(preset: RockShapePreset) = safeEdit { it[SHAPE_PRESET] = preset.name; it[SHAPE_SCALE] = preset.scale }
    private fun Float.coerceFiniteIn(default: Float, min: Float, max: Float): Float =
        if (isFinite()) coerceIn(min, max) else default

    suspend fun setShapeScale(scale: Float) = safeEdit { it[SHAPE_SCALE] = scale.coerceFiniteIn(RockShapePreset.ExtraRounded.scale, 0.08f, 1f) }
    suspend fun setSurfaceOpacity(value: Float) = safeEdit { it[SURFACE_OPACITY] = value.coerceFiniteIn(1f, 0.55f, 1f) }
    suspend fun setSurfaceBorder(value: Float) = safeEdit { it[SURFACE_BORDER] = value.coerceFiniteIn(0.38f, 0f, 1f) }
    suspend fun setSurfaceElevation(value: Float) = safeEdit { it[SURFACE_ELEVATION] = value.coerceFiniteIn(2f, 0f, 12f) }
    suspend fun setSurfaceBlur(value: Float) = safeEdit { it[SURFACE_BLUR] = value.coerceFiniteIn(0f, 0f, 24f) }
    suspend fun setSurfaceContrast(value: Float) = safeEdit { it[SURFACE_CONTRAST] = value.coerceFiniteIn(1f, 0.85f, 1.15f) }
    suspend fun setBackgroundDepth(value: Float) = safeEdit { it[BACKGROUND_DEPTH] = value.coerceFiniteIn(0.08f, 0f, 0.30f) }
    suspend fun setThemeStyle(style: ThemeStyle) = safeEdit { it[THEME_STYLE] = style.name }
    suspend fun setGlassBlur(blur: GlassBlur) = safeEdit { it[GLASS_BLUR] = blur.name }
    suspend fun setDisplayBackgroundStyle(style: DisplayBackgroundStyle) = safeEdit { it[DISPLAY_BACKGROUND_STYLE] = style.name }
    suspend fun setBackgroundImagePath(path: String?) = safeEdit { preferences ->
        if (path.isNullOrBlank()) preferences.remove(BACKGROUND_IMAGE_PATH) else preferences[BACKGROUND_IMAGE_PATH] = path
    }
    suspend fun setBackgroundImageDim(value: Float) = safeEdit { it[BACKGROUND_IMAGE_DIM] = value.coerceFiniteIn(0.45f, 0f, 0.85f) }
    suspend fun setBackgroundImageBlur(value: Float) = safeEdit { it[BACKGROUND_IMAGE_BLUR] = value.coerceFiniteIn(0f, 0f, 24f) }
    suspend fun setBackgroundImageFit(fit: BackgroundImageFit) = safeEdit { it[BACKGROUND_IMAGE_FIT] = fit.name }
    suspend fun setBackgroundImagePosition(position: BackgroundImagePosition) = safeEdit { it[BACKGROUND_IMAGE_POSITION] = position.name }
    suspend fun setGlowAnimated(enabled: Boolean) = safeEdit { it[GLOW_ANIMATED] = enabled }
    suspend fun setAccentColor(color: AccentColor) = safeEdit { it[ACCENT_COLOR] = color.name; if (color != AccentColor.Custom) it[CUSTOM_ACCENT_HEX] = it[CUSTOM_ACCENT_HEX].orEmpty(); it[DYNAMIC_COLOR] = false }
    suspend fun setSystemDynamicAccent() = safeEdit { it[DYNAMIC_COLOR] = true; it[ACCENT_COLOR] = AccentColor.DefaultGitHubRock.name }
    suspend fun setCustomAccentHex(hex: String): Boolean {
        val normalized = normalizeHex(hex) ?: return false
        safeEdit { it[ACCENT_COLOR] = AccentColor.Custom.name; it[DYNAMIC_COLOR] = false; it[CUSTOM_ACCENT_HEX] = normalized; val current = parseRecentAccentColors(it[RECENT_ACCENT_COLORS]); it[RECENT_ACCENT_COLORS] = encodeRecentAccentColors(buildList { add(normalized); current.filterNot { existing -> existing.equals(normalized, ignoreCase = true) }.forEach(::add) }) }
        return true
    }
    suspend fun setDynamicColor(enabled: Boolean) = safeEdit { it[DYNAMIC_COLOR] = enabled; if (enabled) it[ACCENT_COLOR] = AccentColor.DefaultGitHubRock.name }
    suspend fun setDisplaySize(size: DisplaySize) = safeEdit { it[DISPLAY_SIZE] = size.name }
    suspend fun setRefreshRate(rate: DisplayRefreshRate) = safeEdit { it[DISPLAY_REFRESH_RATE] = rate.storageKey }
    suspend fun setFontSize(size: FontSize) = safeEdit { it[FONT_SIZE] = size.name }
    suspend fun setFontWeight(weight: FontWeightStyle) = safeEdit { it[FONT_WEIGHT] = weight.name }
    suspend fun setFontFamily(family: AppFontFamily) = safeEdit { it[FONT_FAMILY] = family.name }
    suspend fun setAppLanguage(tag: String?) = safeEdit { preferences ->
        if (tag.isNullOrBlank()) preferences.remove(APP_LANGUAGE_TAG) else preferences[APP_LANGUAGE_TAG] = tag
    }
    suspend fun setLoadingStyle(style: LoadingStyle) = safeEdit { it[LOADING_STYLE] = style.name }
    suspend fun setLoadingStyleForLocation(location: LoadingLocation, style: LoadingStyle?) = safeEdit { preferences ->
        val updated = LoadingLocationStyles.decode(preferences[LOADING_STYLE_BY_LOCATION]).toMutableMap()
        if (style == null) updated.remove(location) else updated[location] = style
        if (updated.isEmpty()) preferences.remove(LOADING_STYLE_BY_LOCATION)
        else preferences[LOADING_STYLE_BY_LOCATION] = LoadingLocationStyles.encode(updated)
    }
    suspend fun resetLoadingLocationStyles() = safeEdit { it.remove(LOADING_STYLE_BY_LOCATION) }
    suspend fun setAnimationStyle(style: AnimationStyle) = safeEdit { it[ANIMATION_STYLE] = style.name }
    suspend fun setAnimationSpeed(speed: Float) = safeEdit { it[ANIMATION_SPEED] = speed.coerceFiniteIn(1f, 0.5f, 1.5f) }
    suspend fun setCodeColorStyle(style: CodeColorStyle) = safeEdit { it[CODE_COLOR_STYLE] = style.name }
    suspend fun setLogDisplayStyle(style: LogDisplayStyle) = safeEdit { it[LOG_DISPLAY_STYLE] = style.name }
    suspend fun setNavigationBarStyle(style: NavigationBarStyle) = safeEdit { it[NAVIGATION_BAR_STYLE] = style.name }
    suspend fun setNavigationItems(routes: List<String>) = safeEdit { it[NAVIGATION_ITEMS] = NavigationItems.encode(routes) }
    suspend fun setStartTab(route: String) = safeEdit {
        it[START_TAB] = NavigationItems.startTabFromStored(route)
    }
    suspend fun resetNavigation() = safeEdit { it.remove(NAVIGATION_ITEMS); it.remove(NAVIGATION_BAR_STYLE); it.remove(START_TAB) }
    suspend fun setTrueBlack(enabled: Boolean) = safeEdit { it[TRUE_BLACK] = enabled }
    suspend fun setShowImages(enabled: Boolean) = safeEdit { it[SHOW_IMAGES] = enabled; it[REMOTE_IMAGES_ALL] = enabled }
    suspend fun setRemoteImagesEnabled(enabled: Boolean) = safeEdit { it[REMOTE_IMAGES_ALL] = enabled; it[SHOW_IMAGES] = enabled }
    suspend fun setRemoteImageAvatarOverride(value: RemoteImageOverride) = safeEdit { it[REMOTE_IMAGES_AVATARS] = value.name }
    suspend fun setRemoteImageRepositoryArtworkOverride(value: RemoteImageOverride) = safeEdit { it[REMOTE_IMAGES_REPOSITORY_ARTWORK] = value.name }
    suspend fun setRemoteImageProfileRepositoryOverride(value: RemoteImageOverride) = safeEdit { it[REMOTE_IMAGES_PROFILE_REPOSITORY] = value.name }
    suspend fun setRemoteImageNetworkPolicy(value: RemoteImageNetworkPolicy) = safeEdit { it[REMOTE_IMAGES_NETWORK] = value.name }
    suspend fun setRemoteImageQuality(value: RemoteImageQuality) = safeEdit { it[REMOTE_IMAGES_QUALITY] = value.name }
    suspend fun setRemoteImageCache(enabled: Boolean) = safeEdit { it[REMOTE_IMAGES_CACHE] = enabled }
    suspend fun setRemoteImageShape(value: RemoteImageShape) = safeEdit { it[REMOTE_IMAGES_SHAPE] = value.name }
    suspend fun setRemoteImageSize(value: RemoteImageSize) = safeEdit { it[REMOTE_IMAGES_SIZE] = value.name }
    suspend fun setRemoteImagePlaceholder(value: RemoteImagePlaceholder) = safeEdit { it[REMOTE_IMAGES_PLACEHOLDER] = value.name }
    suspend fun setRemoteImageAnimation(value: RemoteImageAnimation) = safeEdit { it[REMOTE_IMAGES_ANIMATION] = value.name }
    suspend fun resetRemoteImageSettings() = safeEdit { it.remove(REMOTE_IMAGES_ALL); it.remove(REMOTE_IMAGES_AVATARS); it.remove(REMOTE_IMAGES_REPOSITORY_ARTWORK); it.remove(REMOTE_IMAGES_PROFILE_REPOSITORY); it.remove(REMOTE_IMAGES_NETWORK); it.remove(REMOTE_IMAGES_QUALITY); it.remove(REMOTE_IMAGES_CACHE); it.remove(REMOTE_IMAGES_SHAPE); it.remove(REMOTE_IMAGES_SIZE); it.remove(REMOTE_IMAGES_PLACEHOLDER); it.remove(REMOTE_IMAGES_ANIMATION) }
    suspend fun setWorkflowPreview(enabled: Boolean) = safeEdit { it[WORKFLOW_PREVIEW] = enabled }
    suspend fun setWorkflowStepDetails(enabled: Boolean) = safeEdit { it[WORKFLOW_STEP_DETAILS] = enabled }
    suspend fun setStatusColors(enabled: Boolean) = safeEdit { it[STATUS_COLORS] = enabled }
    suspend fun setActionsControls(enabled: Boolean) = safeEdit { it[ACTIONS_CONTROLS] = enabled }
    suspend fun setRepositoryManager(enabled: Boolean) = safeEdit { it[REPOSITORY_MANAGER] = enabled }
    suspend fun setFileTools(enabled: Boolean) = safeEdit { it[FILE_TOOLS] = enabled }
    suspend fun setCompactCards(enabled: Boolean) = safeEdit { it[COMPACT_CARDS] = enabled }
    suspend fun setReduceMotion(enabled: Boolean) = safeEdit { it[REDUCE_MOTION] = enabled }
    suspend fun setBiometricLock(enabled: Boolean) = safeEdit { it[BIOMETRIC_LOCK] = enabled }
    suspend fun setNotificationsEnabled(enabled: Boolean) = safeEdit { it[NOTIFICATIONS_ENABLED] = enabled }
    suspend fun setSeparateMyPublicRepositories(enabled: Boolean) =
        safeEdit { it[SEPARATE_MY_PUBLIC_REPOSITORIES] = enabled }
    suspend fun setDownloadsWifiOnly(enabled: Boolean) = safeEdit { it[DOWNLOADS_WIFI_ONLY] = enabled }
    suspend fun setDownloadsSaveToPublicFolder(enabled: Boolean) = safeEdit { it[DOWNLOADS_SAVE_TO_PUBLIC_FOLDER] = enabled }
    suspend fun setDownloadsExportFolderUri(uri: String?) = safeEdit { if (uri.isNullOrBlank()) it.remove(DOWNLOADS_EXPORT_FOLDER_URI) else it[DOWNLOADS_EXPORT_FOLDER_URI] = uri }
    suspend fun setDeleteApkAfterInstall(enabled: Boolean) = safeEdit { it[DELETE_APK_AFTER_INSTALL] = enabled }
    suspend fun setPendingUpdatesBadge(enabled: Boolean) = safeEdit { it[PENDING_UPDATES_BADGE] = enabled }
    suspend fun setScheduledUpdateChecks(settings: ScheduledUpdateCheckSettings) = safeEdit {
        it[UPDATE_CHECKS_ENABLED] = settings.enabled
        it[UPDATE_CHECKS_INTERVAL_MINUTES] = settings.normalizedIntervalMinutes
        it[UPDATE_CHECKS_WIFI_ONLY] = settings.wifiOnly
    }
    /** Stores the selection; a Custom selection needs a valid https prefix. */
    suspend fun setDownloadMirror(settings: DownloadMirrorSettings): Boolean {
        val selection = settings.effectiveSelectionId
        if (selection == DownloadMirror.CUSTOM_ID &&
            DownloadMirror.validatePrefix(settings.effectiveCustomPrefix) != null) return false
        if (settings.customPrefix.isNotBlank() &&
            DownloadMirror.validatePrefix(settings.customPrefix) != null) return false
        safeEdit {
            it[DOWNLOAD_MIRROR_SELECTION] = selection
            it[DOWNLOAD_MIRROR_CUSTOM_PREFIX] = settings.effectiveCustomPrefix.trim()
            settings.fastestId?.let { fastest -> it[DOWNLOAD_MIRROR_FASTEST] = fastest }
                ?: it.remove(DOWNLOAD_MIRROR_FASTEST)
            // Legacy fields kept in sync for any older reader.
            it[DOWNLOAD_MIRROR_ENABLED] = settings.resolvedPrefix != null
            it[DOWNLOAD_MIRROR_PREFIX] = settings.resolvedPrefix.orEmpty()
        }
        return true
    }
    /** Restore defaults: Direct GitHub, custom prefix and probe result cleared. */
    suspend fun resetDownloadMirror() = safeEdit {
        it.remove(DOWNLOAD_MIRROR_ENABLED); it.remove(DOWNLOAD_MIRROR_PREFIX)
        it.remove(DOWNLOAD_MIRROR_SELECTION); it.remove(DOWNLOAD_MIRROR_CUSTOM_PREFIX)
        it.remove(DOWNLOAD_MIRROR_FASTEST)
    }
    suspend fun setNotifiedUpdateKeys(keys: Set<String>) = safeEdit { it[NOTIFIED_UPDATE_KEYS] = keys }
    suspend fun setHideNonInstalledApps(hide: Boolean) = safeEdit { it[HIDE_NON_INSTALLED_APPS] = hide }
    suspend fun setNotificationSeenIds(ids: Set<String>) = safeEdit { it[NOTIFICATION_SEEN_IDS] = ids }
    suspend fun setCopilotModelChoice(choice: CopilotModelChoice) = safeEdit {
        it[COPILOT_MODEL_CHOICE] = choice.storedValue
    }
    suspend fun setTranslatorSettings(settings: TranslatorSettings) = safeEdit {
        it[TRANSLATOR_PROVIDER] = settings.provider.id
        it[TRANSLATOR_TARGET_LANGUAGE] = settings.normalizedTargetLanguage
        it[TRANSLATOR_AUTO_TRANSLATE] = settings.autoTranslate
    }
    suspend fun setTranslatorProvider(provider: TranslatorProvider) = safeEdit {
        it[TRANSLATOR_PROVIDER] = provider.id
    }
    suspend fun setTranslatorTargetLanguage(language: String) = safeEdit {
        if (TranslatorSettings.isOfferedTarget(language)) {
            it[TRANSLATOR_TARGET_LANGUAGE] =
                com.sayanthrock.githubrock.core.translation.GoogleTranslationService
                    .normalizeLanguageCode(language)
        }
    }
    suspend fun setTranslatorAutoTranslate(enabled: Boolean) = safeEdit {
        it[TRANSLATOR_AUTO_TRANSLATE] = enabled
    }
    suspend fun addForgeHost(host: String) {
        val normalized = com.sayanthrock.githubrock.core.forge.ForgeHosts.normalizeHost(host) ?: return
        safeEdit { it[FORGE_HOSTS] = it[FORGE_HOSTS].orEmpty() + normalized }
    }
    suspend fun removeForgeHost(host: String) {
        val normalized = com.sayanthrock.githubrock.core.forge.ForgeHosts.normalizeHost(host) ?: return
        safeEdit { it[FORGE_HOSTS] = it[FORGE_HOSTS].orEmpty() - normalized }
    }

    suspend fun addRepositorySearch(query: String) {
        val normalized = query.trim().replace(HISTORY_SEPARATOR, " ").takeIf(String::isNotBlank) ?: return
        safeEdit { preferences -> val current = preferences[REPOSITORY_SEARCH_HISTORY]?.split(HISTORY_SEPARATOR)?.filter(String::isNotBlank).orEmpty(); val updated = buildList { add(normalized); current.filterNot { it.equals(normalized, ignoreCase = true) }.forEach(::add) }.take(MAX_SEARCH_HISTORY); preferences[REPOSITORY_SEARCH_HISTORY] = updated.joinToString(HISTORY_SEPARATOR) }
    }
    suspend fun clearRepositorySearchHistory() = safeEdit { it.remove(REPOSITORY_SEARCH_HISTORY) }

    /** Unsent comment draft kept on this phone for one issue or pull request. */
    fun commentDraft(key: String): Flow<String> =
        safeData.map { it.safe(stringPreferencesKey("comment_draft_$key")).orEmpty() }

    /** Blank text removes the draft; very long drafts are capped, never sent anywhere. */
    suspend fun setCommentDraft(key: String, text: String) {
        val preferenceKey = stringPreferencesKey("comment_draft_$key")
        safeEdit { preferences ->
            if (text.isBlank()) preferences.remove(preferenceKey)
            else preferences[preferenceKey] = text.take(MAX_COMMENT_DRAFT_LENGTH)
        }
    }
    suspend fun clearCommentDraft(key: String) = setCommentDraft(key, "")
    suspend fun setWhatsNewTranslationLanguage(language: String?) = safeEdit { preferences ->
        if (language.isNullOrBlank() || language == "en") preferences.remove(WHATS_NEW_TRANSLATION_LANGUAGE)
        else preferences[WHATS_NEW_TRANSLATION_LANGUAGE] = language
    }

    /**
     * Versioned JSON backup of allowlisted settings only (see SettingsBackup).
     * Secrets live in separate encrypted stores and are never read here.
     */
    suspend fun exportSettings(): String {
        val preferences = safeData.first()
        val values = preferences.asMap().entries.mapNotNull { (key, raw) ->
            val spec = SettingsBackup.specFor(key.name) ?: return@mapNotNull null
            val value = when (spec.kind) {
                SettingsBackupKind.BOOLEAN -> (raw as? Boolean)?.let { SettingsBackupValue.Bool(it) }
                SettingsBackupKind.STRING -> (raw as? String)?.let { SettingsBackupValue.Text(it) }
                SettingsBackupKind.FLOAT -> (raw as? Float)?.let { SettingsBackupValue.FloatVal(it) }
                SettingsBackupKind.INT -> (raw as? Int)?.let { SettingsBackupValue.IntVal(it) }
                SettingsBackupKind.STRING_SET -> (raw as? Set<*>)
                    ?.let { set -> set.filterIsInstance<String>().takeIf { it.size == set.size } }
                    ?.let { SettingsBackupValue.TextSet(it.toSet()) }
            } ?: return@mapNotNull null
            key.name to value
        }.toMap()
        return SettingsBackup.encode(values, System.currentTimeMillis())
    }

    /** Parses and type-checks a backup file; applies nothing. */
    fun previewImportSettings(json: String): SettingsBackupPreview =
        SettingsBackup.decode(json)

    /**
     * Applies a user-confirmed preview in one atomic DataStore edit.
     * Entries are re-validated against the allowlist here, so a preview built
     * anywhere else still cannot write an excluded or mistyped key.
     * Returns how many settings were applied.
     */
    suspend fun importSettings(preview: SettingsBackupPreview): Int {
        val valid = preview.entries.mapNotNull { entry ->
            val spec = SettingsBackup.specFor(entry.key) ?: return@mapNotNull null
            if (spec.kind != entry.kind) return@mapNotNull null
            val value = spec.validate(entry.value) ?: return@mapNotNull null
            spec to value
        }
        val applied = safeEdit { preferences ->
            valid.forEach { (spec, value) ->
                when (value) {
                    is SettingsBackupValue.Bool ->
                        preferences[booleanPreferencesKey(spec.key)] = value.value
                    is SettingsBackupValue.Text ->
                        preferences[stringPreferencesKey(spec.key)] = value.value
                    is SettingsBackupValue.FloatVal ->
                        preferences[floatPreferencesKey(spec.key)] = value.value
                    is SettingsBackupValue.IntVal ->
                        preferences[intPreferencesKey(spec.key)] = value.value
                    is SettingsBackupValue.TextSet ->
                        preferences[stringSetPreferencesKey(spec.key)] = value.value
                }
            }
        }
        return if (applied) valid.size else 0
    }
    suspend fun resetAppearance() = safeEdit { preferences ->
        preferences.remove(APP_LANGUAGE_TAG); preferences.remove(THEME_MODE); preferences.remove(SURFACE_STYLE); preferences.remove(SHAPE_PRESET); preferences.remove(SHAPE_SCALE); preferences.remove(SURFACE_OPACITY); preferences.remove(SURFACE_BORDER); preferences.remove(SURFACE_ELEVATION); preferences.remove(SURFACE_BLUR); preferences.remove(SURFACE_CONTRAST); preferences.remove(BACKGROUND_DEPTH); preferences.remove(THEME_STYLE); preferences.remove(GLASS_BLUR); preferences.remove(DISPLAY_BACKGROUND_STYLE); preferences.remove(BACKGROUND_IMAGE_PATH); preferences.remove(BACKGROUND_IMAGE_DIM); preferences.remove(BACKGROUND_IMAGE_BLUR); preferences.remove(BACKGROUND_IMAGE_FIT); preferences.remove(BACKGROUND_IMAGE_POSITION); preferences.remove(GLOW_ANIMATED); preferences.remove(ACCENT_COLOR); preferences.remove(CUSTOM_ACCENT_HEX); preferences.remove(RECENT_ACCENT_COLORS); preferences.remove(DISPLAY_SIZE); preferences.remove(DISPLAY_REFRESH_RATE); preferences.remove(FONT_SIZE); preferences.remove(FONT_WEIGHT); preferences.remove(FONT_FAMILY); preferences.remove(LOADING_STYLE); preferences.remove(LOADING_STYLE_BY_LOCATION); preferences.remove(ANIMATION_STYLE); preferences.remove(ANIMATION_SPEED); preferences.remove(CODE_COLOR_STYLE); preferences.remove(LOG_DISPLAY_STYLE); preferences.remove(NAVIGATION_BAR_STYLE); preferences.remove(NAVIGATION_ITEMS); preferences.remove(START_TAB); preferences.remove(DYNAMIC_COLOR); preferences.remove(TRUE_BLACK); preferences.remove(SHOW_IMAGES); preferences.remove(REMOTE_IMAGES_ALL); preferences.remove(REMOTE_IMAGES_AVATARS); preferences.remove(REMOTE_IMAGES_REPOSITORY_ARTWORK); preferences.remove(REMOTE_IMAGES_PROFILE_REPOSITORY); preferences.remove(REMOTE_IMAGES_NETWORK); preferences.remove(REMOTE_IMAGES_QUALITY); preferences.remove(REMOTE_IMAGES_CACHE); preferences.remove(REMOTE_IMAGES_SHAPE); preferences.remove(REMOTE_IMAGES_SIZE); preferences.remove(REMOTE_IMAGES_PLACEHOLDER); preferences.remove(REMOTE_IMAGES_ANIMATION); preferences.remove(WORKFLOW_PREVIEW); preferences.remove(WORKFLOW_STEP_DETAILS); preferences.remove(STATUS_COLORS); preferences.remove(ACTIONS_CONTROLS); preferences.remove(REPOSITORY_MANAGER); preferences.remove(FILE_TOOLS); preferences.remove(COMPACT_CARDS); preferences.remove(REDUCE_MOTION)
    }
    suspend fun toggleFavoriteRepository(fullName: String) {
        val normalized = fullName.trim().takeIf { it.count { character -> character == '/' } == 1 } ?: return
        safeEdit { preferences -> val current = preferences[FAVORITE_REPOSITORIES].orEmpty().toMutableSet(); val existing = current.firstOrNull { it.equals(normalized, ignoreCase = true) }; if (existing == null) current += normalized else current -= existing; preferences[FAVORITE_REPOSITORIES] = current }
    }
    suspend fun monitoredWorkflowRun(monitorKey: String): Long? = safeData.first().safe(longPreferencesKey("workflow_monitor_$monitorKey"))
    suspend fun setMonitoredWorkflowRun(monitorKey: String, runId: Long) { safeEdit { it[longPreferencesKey("workflow_monitor_$monitorKey")] = runId } }
    suspend fun clearMonitoredWorkflowRun(monitorKey: String) { safeEdit { it.remove(longPreferencesKey("workflow_monitor_$monitorKey")) } }

    suspend fun setRepositoryHidden(fullName: String, hidden: Boolean) {
        val normalized = fullName.trim().takeIf { it.count { character -> character == '/' } == 1 } ?: return
        safeEdit { preferences ->
            val current = preferences[HIDDEN_REPOSITORIES].orEmpty().toMutableSet()
            val existing = current.firstOrNull { it.equals(normalized, ignoreCase = true) }
            if (hidden) {
                if (existing == null) current += normalized
            } else {
                existing?.let(current::remove)
            }
            preferences[HIDDEN_REPOSITORIES] = current
        }
    }

    private companion object {
        const val HISTORY_SEPARATOR = "\u001F"
        const val MAX_SEARCH_HISTORY = 8
        const val MAX_COMMENT_DRAFT_LENGTH = 20_000
        const val MAX_ACCENT_HISTORY = 8
        val APP_LANGUAGE_TAG = stringPreferencesKey("app_language_tag"); val THEME_MODE = stringPreferencesKey("theme_mode"); val SURFACE_STYLE = stringPreferencesKey("surface_style"); val SHAPE_PRESET = stringPreferencesKey("shape_preset"); val SHAPE_SCALE = androidx.datastore.preferences.core.floatPreferencesKey("shape_scale"); val SURFACE_OPACITY = androidx.datastore.preferences.core.floatPreferencesKey("surface_opacity"); val SURFACE_BORDER = androidx.datastore.preferences.core.floatPreferencesKey("surface_border"); val SURFACE_ELEVATION = androidx.datastore.preferences.core.floatPreferencesKey("surface_elevation"); val SURFACE_BLUR = androidx.datastore.preferences.core.floatPreferencesKey("surface_blur"); val SURFACE_CONTRAST = androidx.datastore.preferences.core.floatPreferencesKey("surface_contrast"); val BACKGROUND_DEPTH = androidx.datastore.preferences.core.floatPreferencesKey("background_depth"); val THEME_STYLE = stringPreferencesKey("theme_style"); val DESIGN_LANGUAGE_VERSION = intPreferencesKey("design_language_version"); val GLASS_BLUR = stringPreferencesKey("glass_blur"); val DISPLAY_BACKGROUND_STYLE = stringPreferencesKey("display_background_style"); val GLOW_ANIMATED = booleanPreferencesKey("glow_animated"); val ACCENT_COLOR = stringPreferencesKey("accent_color"); val CUSTOM_ACCENT_HEX = stringPreferencesKey("custom_accent_hex"); val RECENT_ACCENT_COLORS = stringPreferencesKey("recent_accent_colors"); val DISPLAY_SIZE = stringPreferencesKey("display_size"); val DISPLAY_REFRESH_RATE = stringPreferencesKey("display_refresh_rate"); val FONT_SIZE = stringPreferencesKey("font_size"); val FONT_WEIGHT = stringPreferencesKey("font_weight"); val FONT_FAMILY = stringPreferencesKey("font_family"); val LOADING_STYLE = stringPreferencesKey("loading_style"); val LOADING_STYLE_BY_LOCATION = stringPreferencesKey("loading_style_by_location"); val ANIMATION_STYLE = stringPreferencesKey("animation_style"); val ANIMATION_SPEED = androidx.datastore.preferences.core.floatPreferencesKey("animation_speed"); val CODE_COLOR_STYLE = stringPreferencesKey("code_color_style"); val LOG_DISPLAY_STYLE = stringPreferencesKey("log_display_style"); val NAVIGATION_BAR_STYLE = stringPreferencesKey("navigation_bar_style"); val NAVIGATION_ITEMS = stringPreferencesKey("navigation_items"); val START_TAB = stringPreferencesKey("start_tab"); val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color"); val TRUE_BLACK = booleanPreferencesKey("true_black"); val SHOW_IMAGES = booleanPreferencesKey("show_images")
        val BACKGROUND_IMAGE_PATH = stringPreferencesKey("background_image_path"); val BACKGROUND_IMAGE_DIM = floatPreferencesKey("background_image_dim"); val BACKGROUND_IMAGE_BLUR = floatPreferencesKey("background_image_blur"); val BACKGROUND_IMAGE_FIT = stringPreferencesKey("background_image_fit"); val BACKGROUND_IMAGE_POSITION = stringPreferencesKey("background_image_position")
        val HIDDEN_REPOSITORIES = stringSetPreferencesKey("hidden_repositories"); val REMOTE_IMAGES_ALL = booleanPreferencesKey("remote_images_all"); val REMOTE_IMAGES_AVATARS = stringPreferencesKey("remote_images_avatars"); val REMOTE_IMAGES_REPOSITORY_ARTWORK = stringPreferencesKey("remote_images_repository_artwork"); val REMOTE_IMAGES_PROFILE_REPOSITORY = stringPreferencesKey("remote_images_profile_repository"); val REMOTE_IMAGES_NETWORK = stringPreferencesKey("remote_images_network"); val REMOTE_IMAGES_QUALITY = stringPreferencesKey("remote_images_quality"); val REMOTE_IMAGES_CACHE = booleanPreferencesKey("remote_images_cache"); val REMOTE_IMAGES_SHAPE = stringPreferencesKey("remote_images_shape"); val REMOTE_IMAGES_SIZE = stringPreferencesKey("remote_images_size"); val REMOTE_IMAGES_PLACEHOLDER = stringPreferencesKey("remote_images_placeholder"); val REMOTE_IMAGES_ANIMATION = stringPreferencesKey("remote_images_animation")
        val WHATS_NEW_TRANSLATION_LANGUAGE = stringPreferencesKey("whats_new_translation_language")
        val FORGE_HOSTS = stringSetPreferencesKey("forge_hosts")
        val DOWNLOADS_WIFI_ONLY = booleanPreferencesKey("downloads_wifi_only")
        val DOWNLOADS_SAVE_TO_PUBLIC_FOLDER = booleanPreferencesKey("downloads_save_to_public_folder")
        val DOWNLOADS_EXPORT_FOLDER_URI = stringPreferencesKey("downloads_export_folder_uri")
        val DELETE_APK_AFTER_INSTALL = booleanPreferencesKey("delete_apk_after_install")
        val PENDING_UPDATES_BADGE = booleanPreferencesKey("pending_updates_badge")
        val HIDE_NON_INSTALLED_APPS = booleanPreferencesKey("hide_non_installed_apps")
        val UPDATE_CHECKS_ENABLED = booleanPreferencesKey("scheduled_update_checks_enabled")
        val UPDATE_CHECKS_INTERVAL_HOURS = androidx.datastore.preferences.core.intPreferencesKey("scheduled_update_checks_interval_hours")
        val UPDATE_CHECKS_INTERVAL_MINUTES = androidx.datastore.preferences.core.intPreferencesKey("scheduled_update_checks_interval_minutes")
        val UPDATE_CHECKS_WIFI_ONLY = booleanPreferencesKey("scheduled_update_checks_wifi_only")
        val DOWNLOAD_MIRROR_ENABLED = booleanPreferencesKey("download_mirror_enabled")
        val DOWNLOAD_MIRROR_PREFIX = stringPreferencesKey("download_mirror_prefix")
        val DOWNLOAD_MIRROR_SELECTION = stringPreferencesKey("download_mirror_selection")
        val DOWNLOAD_MIRROR_CUSTOM_PREFIX = stringPreferencesKey("download_mirror_custom_prefix")
        val DOWNLOAD_MIRROR_FASTEST = stringPreferencesKey("download_mirror_fastest")
        val NOTIFIED_UPDATE_KEYS = stringSetPreferencesKey("notified_update_keys")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled"); val NOTIFICATION_SEEN_IDS = stringSetPreferencesKey("notification_seen_ids")
        val SEPARATE_MY_PUBLIC_REPOSITORIES = booleanPreferencesKey("separate_my_public_repositories")
        val COPILOT_MODEL_CHOICE = stringPreferencesKey("copilot_model_choice")
        val TRANSLATOR_PROVIDER = stringPreferencesKey("translator_provider")
        val TRANSLATOR_TARGET_LANGUAGE = stringPreferencesKey("translator_target_language")
        val TRANSLATOR_AUTO_TRANSLATE = booleanPreferencesKey("translator_auto_translate")
        val WORKFLOW_PREVIEW = booleanPreferencesKey("workflow_preview"); val WORKFLOW_STEP_DETAILS = booleanPreferencesKey("workflow_step_details"); val STATUS_COLORS = booleanPreferencesKey("status_colors"); val ACTIONS_CONTROLS = booleanPreferencesKey("actions_controls"); val REPOSITORY_MANAGER = booleanPreferencesKey("repository_manager"); val FILE_TOOLS = booleanPreferencesKey("file_tools"); val COMPACT_CARDS = booleanPreferencesKey("compact_cards"); val REDUCE_MOTION = booleanPreferencesKey("reduce_motion"); val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock"); val FAVORITE_REPOSITORIES = stringSetPreferencesKey("favorite_repositories"); val REPOSITORY_SEARCH_HISTORY = stringPreferencesKey("repository_search_history")
        fun normalizeHex(value: String): String? { val raw = value.trim().removePrefix("#"); if (raw.length != 6 && raw.length != 8) return null; if (!raw.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null; return "#${raw.uppercase()}" }
        fun parseRecentAccentColors(value: String?): List<String> = value.orEmpty().split(HISTORY_SEPARATOR).mapNotNull(::normalizeHex).distinct().take(MAX_ACCENT_HISTORY)
        fun encodeRecentAccentColors(values: List<String>): String = values.mapNotNull(::normalizeHex).distinct().take(MAX_ACCENT_HISTORY).joinToString(HISTORY_SEPARATOR)
    }
}
