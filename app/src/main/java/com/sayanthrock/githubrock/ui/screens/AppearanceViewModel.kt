package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.data.settings.AccentColor
import com.sayanthrock.githubrock.data.settings.AnimationStyle
import com.sayanthrock.githubrock.data.settings.AppFontFamily
import com.sayanthrock.githubrock.data.settings.AppPreferences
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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AppearanceViewModel @Inject constructor(
    private val preferences: AppPreferences,
    private val updateCheckScheduler: UpdateCheckScheduler
) : ViewModel() {
    val state: StateFlow<AppearancePreferences> = preferences.appearance.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppearancePreferences())
    val forgeHosts: StateFlow<Set<String>> = preferences.forgeHosts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    val downloadsWifiOnly: StateFlow<Boolean> = preferences.downloadsWifiOnly.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val downloadsSaveToPublicFolder: StateFlow<Boolean> = preferences.downloadsSaveToPublicFolder.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val deleteApkAfterInstall: StateFlow<Boolean> = preferences.deleteApkAfterInstall.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val pendingUpdatesBadge: StateFlow<Boolean> = preferences.pendingUpdatesBadge.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    fun setDownloadsWifiOnly(enabled: Boolean) = viewModelScope.launch { preferences.setDownloadsWifiOnly(enabled) }
    fun setDownloadsSaveToPublicFolder(enabled: Boolean) = viewModelScope.launch { preferences.setDownloadsSaveToPublicFolder(enabled) }
    fun setDeleteApkAfterInstall(enabled: Boolean) = viewModelScope.launch { preferences.setDeleteApkAfterInstall(enabled) }
    fun setPendingUpdatesBadge(enabled: Boolean) = viewModelScope.launch { preferences.setPendingUpdatesBadge(enabled) }
    val scheduledUpdateChecks: StateFlow<ScheduledUpdateCheckSettings> =
        preferences.scheduledUpdateChecks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScheduledUpdateCheckSettings())
    fun setScheduledUpdateChecks(settings: ScheduledUpdateCheckSettings) = viewModelScope.launch {
        preferences.setScheduledUpdateChecks(settings)
        updateCheckScheduler.apply(settings)
    }
    fun checkTrackedAppsNow() = viewModelScope.launch { updateCheckScheduler.checkNow() }
    val downloadMirror: StateFlow<DownloadMirrorSettings> =
        preferences.downloadMirror.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadMirrorSettings())
    fun setDownloadMirror(settings: DownloadMirrorSettings) = viewModelScope.launch { preferences.setDownloadMirror(settings) }
    fun resetDownloadMirror() = viewModelScope.launch { preferences.resetDownloadMirror() }
    fun addForgeHost(host: String) = viewModelScope.launch { preferences.addForgeHost(host) }
    fun removeForgeHost(host: String) = viewModelScope.launch { preferences.removeForgeHost(host) }

    fun applyDesignPreset(preset: DesignPreset) = viewModelScope.launch { preferences.applyDesignPreset(preset) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferences.setThemeMode(mode) }
    fun setSurfaceStyle(style: RockSurfaceStyle) = viewModelScope.launch { preferences.setSurfaceStyle(style) }
    fun setShapePreset(preset: RockShapePreset) = viewModelScope.launch { preferences.setShapePreset(preset) }
    fun setShapeScale(value: Float) = viewModelScope.launch { preferences.setShapeScale(value) }
    fun setSurfaceOpacity(value: Float) = viewModelScope.launch { preferences.setSurfaceOpacity(value) }
    fun setSurfaceBorder(value: Float) = viewModelScope.launch { preferences.setSurfaceBorder(value) }
    fun setSurfaceElevation(value: Float) = viewModelScope.launch { preferences.setSurfaceElevation(value) }
    fun setSurfaceBlur(value: Float) = viewModelScope.launch { preferences.setSurfaceBlur(value) }
    fun setSurfaceContrast(value: Float) = viewModelScope.launch { preferences.setSurfaceContrast(value) }
    fun setBackgroundDepth(value: Float) = viewModelScope.launch { preferences.setBackgroundDepth(value) }
    fun setThemeStyle(style: ThemeStyle) = viewModelScope.launch { preferences.setThemeStyle(style) }
    fun setGlassBlur(blur: GlassBlur) = viewModelScope.launch { preferences.setGlassBlur(blur) }
    fun setDisplayBackgroundStyle(style: DisplayBackgroundStyle) = viewModelScope.launch { preferences.setDisplayBackgroundStyle(style) }
    fun setGlowAnimated(enabled: Boolean) = viewModelScope.launch { preferences.setGlowAnimated(enabled) }
    fun setAccentColor(color: AccentColor) = viewModelScope.launch { preferences.setAccentColor(color) }
    fun setSystemDynamicAccent() = viewModelScope.launch { preferences.setSystemDynamicAccent() }
    fun setCustomAccentHex(hex: String) = viewModelScope.launch { preferences.setCustomAccentHex(hex) }
    fun setDisplaySize(size: DisplaySize) = viewModelScope.launch { preferences.setDisplaySize(size) }
    fun setRefreshRate(rate: DisplayRefreshRate) = viewModelScope.launch { preferences.setRefreshRate(rate) }
    fun setFontSize(size: FontSize) = viewModelScope.launch { preferences.setFontSize(size) }
    fun setFontWeight(weight: FontWeightStyle) = viewModelScope.launch { preferences.setFontWeight(weight) }
    fun setFontFamily(family: AppFontFamily) = viewModelScope.launch { preferences.setFontFamily(family) }
    fun setAppLanguage(tag: String?) = viewModelScope.launch {
        preferences.setAppLanguage(tag)
        // Content translation (release notes / What's new) follows the app language.
        preferences.setWhatsNewTranslationLanguage(tag?.substringBefore('-'))
    }
    fun setLoadingStyle(style: LoadingStyle) = viewModelScope.launch { preferences.setLoadingStyle(style) }
    fun setLoadingStyleForLocation(location: LoadingLocation, style: LoadingStyle?) = viewModelScope.launch { preferences.setLoadingStyleForLocation(location, style) }
    fun resetLoadingLocationStyles() = viewModelScope.launch { preferences.resetLoadingLocationStyles() }
    fun setAnimationStyle(style: AnimationStyle) = viewModelScope.launch { preferences.setAnimationStyle(style) }
    fun setAnimationSpeed(speed: Float) = viewModelScope.launch { preferences.setAnimationSpeed(speed) }
    fun setNavigationBarStyle(style: NavigationBarStyle) = viewModelScope.launch { preferences.setNavigationBarStyle(style) }
    fun setNavigationItems(routes: List<String>) = viewModelScope.launch { preferences.setNavigationItems(routes) }
    fun resetNavigation() = viewModelScope.launch { preferences.resetNavigation() }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { preferences.setDynamicColor(enabled) }
    fun setTrueBlack(enabled: Boolean) = viewModelScope.launch { preferences.setTrueBlack(enabled) }
    fun setShowImages(enabled: Boolean) = viewModelScope.launch { preferences.setShowImages(enabled) }
    fun setRemoteImagesEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setRemoteImagesEnabled(enabled) }
    fun setRemoteImageAvatarOverride(value: RemoteImageOverride) = viewModelScope.launch { preferences.setRemoteImageAvatarOverride(value) }
    fun setRemoteImageRepositoryArtworkOverride(value: RemoteImageOverride) = viewModelScope.launch { preferences.setRemoteImageRepositoryArtworkOverride(value) }
    fun setRemoteImageProfileRepositoryOverride(value: RemoteImageOverride) = viewModelScope.launch { preferences.setRemoteImageProfileRepositoryOverride(value) }
    fun setRemoteImageNetworkPolicy(value: RemoteImageNetworkPolicy) = viewModelScope.launch { preferences.setRemoteImageNetworkPolicy(value) }
    fun setRemoteImageQuality(value: RemoteImageQuality) = viewModelScope.launch { preferences.setRemoteImageQuality(value) }
    fun setRemoteImageCache(enabled: Boolean) = viewModelScope.launch { preferences.setRemoteImageCache(enabled) }
    fun setRemoteImageShape(value: RemoteImageShape) = viewModelScope.launch { preferences.setRemoteImageShape(value) }
    fun setRemoteImageSize(value: RemoteImageSize) = viewModelScope.launch { preferences.setRemoteImageSize(value) }
    fun setRemoteImagePlaceholder(value: RemoteImagePlaceholder) = viewModelScope.launch { preferences.setRemoteImagePlaceholder(value) }
    fun setRemoteImageAnimation(value: RemoteImageAnimation) = viewModelScope.launch { preferences.setRemoteImageAnimation(value) }
    fun resetRemoteImageSettings() = viewModelScope.launch { preferences.resetRemoteImageSettings() }
    fun setWorkflowPreview(enabled: Boolean) = viewModelScope.launch { preferences.setWorkflowPreview(enabled) }
    fun setWorkflowStepDetails(enabled: Boolean) = viewModelScope.launch { preferences.setWorkflowStepDetails(enabled) }
    fun setStatusColors(enabled: Boolean) = viewModelScope.launch { preferences.setStatusColors(enabled) }
    fun setActionsControls(enabled: Boolean) = viewModelScope.launch { preferences.setActionsControls(enabled) }
    fun setRepositoryManager(enabled: Boolean) = viewModelScope.launch { preferences.setRepositoryManager(enabled) }
    fun setFileTools(enabled: Boolean) = viewModelScope.launch { preferences.setFileTools(enabled) }
    fun setCompactCards(enabled: Boolean) = viewModelScope.launch { preferences.setCompactCards(enabled) }
    fun setReduceMotion(enabled: Boolean) = viewModelScope.launch { preferences.setReduceMotion(enabled) }

    fun resetAppearance() = viewModelScope.launch { preferences.resetAppearance() }
}
