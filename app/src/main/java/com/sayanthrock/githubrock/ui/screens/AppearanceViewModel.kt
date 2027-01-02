package com.sayanthrock.githubrock.ui.screens

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.data.settings.AccentColor
import com.sayanthrock.githubrock.data.settings.AnimationStyle
import com.sayanthrock.githubrock.data.settings.AppFontFamily
import com.sayanthrock.githubrock.data.settings.AppPreferences
import com.sayanthrock.githubrock.data.settings.BackgroundImageFit
import com.sayanthrock.githubrock.data.settings.BackgroundImagePosition
import com.sayanthrock.githubrock.data.settings.BackgroundImageStore
import com.sayanthrock.githubrock.data.settings.AppearancePreferences
import com.sayanthrock.githubrock.data.settings.DesignPreset
import com.sayanthrock.githubrock.data.settings.DisplaySize
import com.sayanthrock.githubrock.data.settings.DisplayBackgroundStyle
import com.sayanthrock.githubrock.data.settings.DisplayRefreshRate
import com.sayanthrock.githubrock.data.settings.GlassBlur
import com.sayanthrock.githubrock.data.settings.FontSize
import com.sayanthrock.githubrock.data.settings.FontWeightStyle
import com.sayanthrock.githubrock.data.settings.LoadingLocation
import com.sayanthrock.githubrock.data.settings.LoadingStyle
import com.sayanthrock.githubrock.data.settings.NavigationBarStyle
import com.sayanthrock.githubrock.data.settings.RemoteImageAnimation
import com.sayanthrock.githubrock.data.settings.RemoteImageNetworkPolicy
import com.sayanthrock.githubrock.data.settings.RemoteImageOverride
import com.sayanthrock.githubrock.data.settings.RemoteImagePlaceholder
import com.sayanthrock.githubrock.data.settings.RemoteImageQuality
import com.sayanthrock.githubrock.data.settings.RemoteImageShape
import com.sayanthrock.githubrock.data.settings.RemoteImageSize
import com.sayanthrock.githubrock.data.settings.ThemeMode
import com.sayanthrock.githubrock.data.settings.RockSurfaceStyle
import com.sayanthrock.githubrock.data.settings.RockShapePreset
import com.sayanthrock.githubrock.core.download.DownloadMirrorSettings
import com.sayanthrock.githubrock.data.settings.ThemeStyle
import com.sayanthrock.githubrock.updates.ScheduledUpdateCheckSettings
import com.sayanthrock.githubrock.updates.UpdateCheckScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@HiltViewModel
class AppearanceViewModel @Inject constructor(
    private val preferences: AppPreferences,
    private val backgroundImageStore: BackgroundImageStore,
    private val updateCheckScheduler: UpdateCheckScheduler
) : ViewModel() {
    // A failed settings write (corrupted store, disk full) must not close
    // the app when a Customize option is tapped.
    private fun launchSafe(block: suspend () -> Unit) = viewModelScope.launch {
        try { block() } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* keep the screen alive; value stays unchanged */ }
    }

    val state: StateFlow<AppearancePreferences> = preferences.appearance.stateIn(viewModelScope, SharingStarted.Eagerly, AppearancePreferences())
    val forgeHosts: StateFlow<Set<String>> = preferences.forgeHosts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    val downloadsWifiOnly: StateFlow<Boolean> = preferences.downloadsWifiOnly.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val downloadsSaveToPublicFolder: StateFlow<Boolean> = preferences.downloadsSaveToPublicFolder.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val downloadsExportFolderUri: StateFlow<String?> = preferences.downloadsExportFolderUri.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val deleteApkAfterInstall: StateFlow<Boolean> = preferences.deleteApkAfterInstall.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val pendingUpdatesBadge: StateFlow<Boolean> = preferences.pendingUpdatesBadge.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    fun setDownloadsWifiOnly(enabled: Boolean) = launchSafe { preferences.setDownloadsWifiOnly(enabled) }
    fun setDownloadsSaveToPublicFolder(enabled: Boolean) = launchSafe { preferences.setDownloadsSaveToPublicFolder(enabled) }
    fun setDownloadsExportFolderUri(uri: String?) = launchSafe { preferences.setDownloadsExportFolderUri(uri); if (!uri.isNullOrBlank()) preferences.setDownloadsSaveToPublicFolder(true) }
    fun setDeleteApkAfterInstall(enabled: Boolean) = launchSafe { preferences.setDeleteApkAfterInstall(enabled) }
    fun setPendingUpdatesBadge(enabled: Boolean) = launchSafe { preferences.setPendingUpdatesBadge(enabled) }
    val scheduledUpdateChecks: StateFlow<ScheduledUpdateCheckSettings> =
        preferences.scheduledUpdateChecks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScheduledUpdateCheckSettings())
    fun setScheduledUpdateChecks(settings: ScheduledUpdateCheckSettings) = launchSafe {
        preferences.setScheduledUpdateChecks(settings)
        updateCheckScheduler.apply(settings)
    }
    fun checkTrackedAppsNow() = launchSafe { updateCheckScheduler.checkNow() }
    val downloadMirror: StateFlow<DownloadMirrorSettings> =
        preferences.downloadMirror.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadMirrorSettings())
    fun setDownloadMirror(settings: DownloadMirrorSettings) = launchSafe { preferences.setDownloadMirror(settings) }
    fun resetDownloadMirror() = launchSafe { preferences.resetDownloadMirror() }
    fun addForgeHost(host: String) = launchSafe { preferences.addForgeHost(host) }
    fun removeForgeHost(host: String) = launchSafe { preferences.removeForgeHost(host) }

    fun applyDesignPreset(preset: DesignPreset) = launchSafe { preferences.applyDesignPreset(preset) }
    fun setThemeMode(mode: ThemeMode) = launchSafe { preferences.setThemeMode(mode) }
    fun setSurfaceStyle(style: RockSurfaceStyle) = launchSafe { preferences.setSurfaceStyle(style) }
    fun setShapePreset(preset: RockShapePreset) = launchSafe { preferences.setShapePreset(preset) }
    fun setShapeScale(value: Float) = launchSafe { preferences.setShapeScale(value) }
    fun setSurfaceOpacity(value: Float) = launchSafe { preferences.setSurfaceOpacity(value) }
    fun setSurfaceBorder(value: Float) = launchSafe { preferences.setSurfaceBorder(value) }
    fun setSurfaceElevation(value: Float) = launchSafe { preferences.setSurfaceElevation(value) }
    fun setSurfaceBlur(value: Float) = launchSafe { preferences.setSurfaceBlur(value) }
    fun setSurfaceContrast(value: Float) = launchSafe { preferences.setSurfaceContrast(value) }
    fun setBackgroundDepth(value: Float) = launchSafe { preferences.setBackgroundDepth(value) }
    fun setThemeStyle(style: ThemeStyle) = launchSafe { preferences.setThemeStyle(style) }
    fun setGlassBlur(blur: GlassBlur) = launchSafe { preferences.setGlassBlur(blur) }
    fun setDisplayBackgroundStyle(style: DisplayBackgroundStyle) = launchSafe { preferences.setDisplayBackgroundStyle(style) }
    fun setGlowAnimated(enabled: Boolean) = launchSafe { preferences.setGlowAnimated(enabled) }
    fun setBackgroundImage(uri: Uri) = launchSafe {
        preferences.setBackgroundImagePath(backgroundImageStore.copyFromGallery(uri))
    }
    fun removeBackgroundImage() = launchSafe {
        backgroundImageStore.remove()
        preferences.setBackgroundImagePath(null)
    }
    fun setBackgroundImageDim(value: Float) = launchSafe { preferences.setBackgroundImageDim(value) }
    fun setBackgroundImageBlur(value: Float) = launchSafe { preferences.setBackgroundImageBlur(value) }
    fun setBackgroundImageFit(fit: BackgroundImageFit) = launchSafe { preferences.setBackgroundImageFit(fit) }
    fun setBackgroundImagePosition(position: BackgroundImagePosition) = launchSafe {
        preferences.setBackgroundImagePosition(position)
    }
    fun setAccentColor(color: AccentColor) = launchSafe { preferences.setAccentColor(color) }
    fun setSystemDynamicAccent() = launchSafe { preferences.setSystemDynamicAccent() }
    fun setCustomAccentHex(hex: String) = launchSafe { preferences.setCustomAccentHex(hex) }
    fun setDisplaySize(size: DisplaySize) = launchSafe { preferences.setDisplaySize(size) }
    fun setRefreshRate(rate: DisplayRefreshRate) = launchSafe { preferences.setRefreshRate(rate) }
    fun setFontSize(size: FontSize) = launchSafe { preferences.setFontSize(size) }
    fun setFontWeight(weight: FontWeightStyle) = launchSafe { preferences.setFontWeight(weight) }
    fun setFontFamily(family: AppFontFamily) = launchSafe { preferences.setFontFamily(family) }
    fun setAppLanguage(tag: String?) = launchSafe {
        preferences.setAppLanguage(tag)
        // Content translation (release notes / What's new) follows the app language.
        preferences.setWhatsNewTranslationLanguage(tag?.substringBefore('-'))
    }
    fun setLoadingStyle(style: LoadingStyle) = launchSafe { preferences.setLoadingStyle(style) }
    fun setLoadingStyleForLocation(location: LoadingLocation, style: LoadingStyle?) = launchSafe { preferences.setLoadingStyleForLocation(location, style) }
    fun resetLoadingLocationStyles() = launchSafe { preferences.resetLoadingLocationStyles() }
    fun setAnimationStyle(style: AnimationStyle) = launchSafe { preferences.setAnimationStyle(style) }
    fun setAnimationSpeed(speed: Float) = launchSafe { preferences.setAnimationSpeed(speed) }
    fun setNavigationBarStyle(style: NavigationBarStyle) = launchSafe { preferences.setNavigationBarStyle(style) }
    fun setNavigationItems(routes: List<String>) = launchSafe { preferences.setNavigationItems(routes) }
    fun setStartTab(route: String) = launchSafe { preferences.setStartTab(route) }
    /** True once the stored appearance (incl. start tab) has actually loaded. */
    val appearanceLoaded: StateFlow<Boolean> = preferences.appearance
        .map { true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    fun resetNavigation() = launchSafe { preferences.resetNavigation() }
    fun setDynamicColor(enabled: Boolean) = launchSafe { preferences.setDynamicColor(enabled) }
    fun setTrueBlack(enabled: Boolean) = launchSafe { preferences.setTrueBlack(enabled) }
    fun setShowImages(enabled: Boolean) = launchSafe { preferences.setShowImages(enabled) }
    fun setRemoteImagesEnabled(enabled: Boolean) = launchSafe { preferences.setRemoteImagesEnabled(enabled) }
    fun setRemoteImageAvatarOverride(value: RemoteImageOverride) = launchSafe { preferences.setRemoteImageAvatarOverride(value) }
    fun setRemoteImageRepositoryArtworkOverride(value: RemoteImageOverride) = launchSafe { preferences.setRemoteImageRepositoryArtworkOverride(value) }
    fun setRemoteImageProfileRepositoryOverride(value: RemoteImageOverride) = launchSafe { preferences.setRemoteImageProfileRepositoryOverride(value) }
    fun setRemoteImageNetworkPolicy(value: RemoteImageNetworkPolicy) = launchSafe { preferences.setRemoteImageNetworkPolicy(value) }
    fun setRemoteImageQuality(value: RemoteImageQuality) = launchSafe { preferences.setRemoteImageQuality(value) }
    fun setRemoteImageCache(enabled: Boolean) = launchSafe { preferences.setRemoteImageCache(enabled) }
    fun setRemoteImageShape(value: RemoteImageShape) = launchSafe { preferences.setRemoteImageShape(value) }
    fun setRemoteImageSize(value: RemoteImageSize) = launchSafe { preferences.setRemoteImageSize(value) }
    fun setRemoteImagePlaceholder(value: RemoteImagePlaceholder) = launchSafe { preferences.setRemoteImagePlaceholder(value) }
    fun setRemoteImageAnimation(value: RemoteImageAnimation) = launchSafe { preferences.setRemoteImageAnimation(value) }
    fun resetRemoteImageSettings() = launchSafe { preferences.resetRemoteImageSettings() }
    fun setWorkflowPreview(enabled: Boolean) = launchSafe { preferences.setWorkflowPreview(enabled) }
    fun setWorkflowStepDetails(enabled: Boolean) = launchSafe { preferences.setWorkflowStepDetails(enabled) }
    fun setStatusColors(enabled: Boolean) = launchSafe { preferences.setStatusColors(enabled) }
    fun setActionsControls(enabled: Boolean) = launchSafe { preferences.setActionsControls(enabled) }
    fun setRepositoryManager(enabled: Boolean) = launchSafe { preferences.setRepositoryManager(enabled) }
    fun setFileTools(enabled: Boolean) = launchSafe { preferences.setFileTools(enabled) }
    fun setCompactCards(enabled: Boolean) = launchSafe { preferences.setCompactCards(enabled) }
    fun setReduceMotion(enabled: Boolean) = launchSafe { preferences.setReduceMotion(enabled) }

    fun resetAppearance() = launchSafe { backgroundImageStore.remove(); preferences.resetAppearance() }
}
