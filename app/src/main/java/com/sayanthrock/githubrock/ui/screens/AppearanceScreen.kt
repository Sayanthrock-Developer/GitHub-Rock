package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.core.translation.tr

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ViewCompact
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.data.settings.AccentColor
import com.sayanthrock.githubrock.data.settings.AnimationStyle
import com.sayanthrock.githubrock.data.settings.AppFontFamily
import com.sayanthrock.githubrock.data.settings.AppLanguages
import com.sayanthrock.githubrock.data.settings.AppearancePreferences
import com.sayanthrock.githubrock.data.settings.BackgroundImageFit
import com.sayanthrock.githubrock.data.settings.BackgroundImagePosition
import com.sayanthrock.githubrock.data.settings.DisplaySize
import com.sayanthrock.githubrock.data.settings.DisplayBackgroundStyle
import com.sayanthrock.githubrock.data.settings.DisplayRefreshRate
import com.sayanthrock.githubrock.data.settings.GlassBlur
import com.sayanthrock.githubrock.data.settings.FontSize
import com.sayanthrock.githubrock.data.settings.FontWeightStyle
import com.sayanthrock.githubrock.data.settings.LoadingLocation
import com.sayanthrock.githubrock.data.settings.LoadingStyle
import com.sayanthrock.githubrock.data.settings.loadingStyleFor
import com.sayanthrock.githubrock.data.settings.NavigationBarStyle
import com.sayanthrock.githubrock.data.settings.NavigationItems
import com.sayanthrock.githubrock.data.settings.RemoteImagePlaceholder
import com.sayanthrock.githubrock.data.settings.RemoteImageQuality
import com.sayanthrock.githubrock.data.settings.RemoteImageShape
import com.sayanthrock.githubrock.data.settings.RemoteImageSize
import com.sayanthrock.githubrock.data.settings.RockSurfaceStyle
import com.sayanthrock.githubrock.data.settings.RockShapePreset
import com.sayanthrock.githubrock.data.settings.ThemeMode
import com.sayanthrock.githubrock.data.settings.ThemeStyle
import com.sayanthrock.githubrock.core.download.DownloadMirrorSettings
import com.sayanthrock.githubrock.updates.ScheduledUpdateCheckSettings
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.RockExpressiveHeroCard
import com.sayanthrock.githubrock.ui.components.RockEyebrowLabel
import com.sayanthrock.githubrock.ui.components.StandardScreenHeader
import com.sayanthrock.githubrock.ui.components.StandardSectionHeader
import com.sayanthrock.githubrock.ui.components.StandardSettingsDivider
import com.sayanthrock.githubrock.ui.components.StandardSettingsGroup
import com.sayanthrock.githubrock.ui.components.StandardSettingsRow
import com.sayanthrock.githubrock.ui.components.rockTopAppBarColors
import com.sayanthrock.githubrock.ui.navigation.TopDestinationV2
import com.sayanthrock.githubrock.ui.navigation.customizableTopDestinations
import com.sayanthrock.githubrock.ui.theme.LocalCodeColors
import com.sayanthrock.githubrock.ui.theme.composeFamily
import com.sayanthrock.githubrock.ui.theme.RockDarkText
import com.sayanthrock.githubrock.ui.theme.RockLightText
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.parseAccentHex
import com.sayanthrock.githubrock.ui.motion.RockDropSwitch
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppearanceScreen(
    onBack: () -> Unit,
    startAtNavigation: Boolean = false,
    viewModel: AppearanceViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val forgeHosts by viewModel.forgeHosts.collectAsStateWithLifecycle()
    val downloadsWifiOnly by viewModel.downloadsWifiOnly.collectAsStateWithLifecycle()
    val downloadsSaveToPublicFolder by viewModel.downloadsSaveToPublicFolder.collectAsStateWithLifecycle()
    val downloadsExportFolderUri by viewModel.downloadsExportFolderUri.collectAsStateWithLifecycle()
    val deleteApkAfterInstall by viewModel.deleteApkAfterInstall.collectAsStateWithLifecycle()
    val pendingUpdatesBadge by viewModel.pendingUpdatesBadge.collectAsStateWithLifecycle()
    val scheduledUpdateChecks by viewModel.scheduledUpdateChecks.collectAsStateWithLifecycle()
    val downloadMirror by viewModel.downloadMirror.collectAsStateWithLifecycle()
    AppearanceContent(
        state = state,
        onBack = onBack,
        startAtNavigation = startAtNavigation,
        onThemeMode = viewModel::setThemeMode,
        onSurfaceStyle = viewModel::setSurfaceStyle,
        onShapePreset = viewModel::setShapePreset,
        onShapeScale = viewModel::setShapeScale,
        onSurfaceOpacity = viewModel::setSurfaceOpacity,
        onSurfaceBorder = viewModel::setSurfaceBorder,
        onSurfaceElevation = viewModel::setSurfaceElevation,
        onSurfaceBlur = viewModel::setSurfaceBlur,
        onSurfaceContrast = viewModel::setSurfaceContrast,
        onBackgroundDepth = viewModel::setBackgroundDepth,
        onAccentColor = viewModel::setAccentColor,
        onDynamicColor = viewModel::setDynamicColor,
        onTrueBlack = viewModel::setTrueBlack,
        onCustomAccentHex = viewModel::setCustomAccentHex,
        onSystemDynamicAccent = viewModel::setSystemDynamicAccent,
        onThemeStyle = viewModel::setThemeStyle,
        onGlassBlur = viewModel::setGlassBlur,
        onDisplayBackgroundStyle = viewModel::setDisplayBackgroundStyle,
        onGlowAnimated = viewModel::setGlowAnimated,
        onBackgroundImage = viewModel::setBackgroundImage,
        onRemoveBackgroundImage = viewModel::removeBackgroundImage,
        onBackgroundImageDim = viewModel::setBackgroundImageDim,
        onBackgroundImageBlur = viewModel::setBackgroundImageBlur,
        onBackgroundImageFit = viewModel::setBackgroundImageFit,
        onBackgroundImagePosition = viewModel::setBackgroundImagePosition,
        onDisplaySize = viewModel::setDisplaySize,
        onRefreshRate = viewModel::setRefreshRate,
        onFontSize = viewModel::setFontSize,
        onFontWeight = viewModel::setFontWeight,
        onFontFamily = viewModel::setFontFamily,
        onAppLanguage = viewModel::setAppLanguage,
        onLoadingStyle = viewModel::setLoadingStyle,
        onLoadingStyleForLocation = viewModel::setLoadingStyleForLocation,
        onResetLoadingLocationStyles = viewModel::resetLoadingLocationStyles,
        onAnimationStyle = viewModel::setAnimationStyle,
        onAnimationSpeed = viewModel::setAnimationSpeed,
        onReduceMotion = viewModel::setReduceMotion,
        onShowImages = viewModel::setShowImages,
        onRemoteImageQuality = viewModel::setRemoteImageQuality,
        onRemoteImageSize = viewModel::setRemoteImageSize,
        onRemoteImageShape = viewModel::setRemoteImageShape,
        onRemoteImagePlaceholder = viewModel::setRemoteImagePlaceholder,
        onNavigationBarStyle = viewModel::setNavigationBarStyle,
        onNavigationItems = viewModel::setNavigationItems,
        onStartTab = viewModel::setStartTab,
        onResetNavigation = viewModel::resetNavigation,
        onReset = viewModel::resetAppearance,
        forgeHosts = forgeHosts,
        onAddForgeHost = viewModel::addForgeHost,
        onRemoveForgeHost = viewModel::removeForgeHost,
        downloadsWifiOnly = downloadsWifiOnly,
        onDownloadsWifiOnly = viewModel::setDownloadsWifiOnly,
        downloadsSaveToPublicFolder = downloadsSaveToPublicFolder,
        onDownloadsSaveToPublicFolder = viewModel::setDownloadsSaveToPublicFolder,
        downloadsExportFolderUri = downloadsExportFolderUri,
        onDownloadsExportFolderUri = viewModel::setDownloadsExportFolderUri,
        deleteApkAfterInstall = deleteApkAfterInstall,
        onDeleteApkAfterInstall = viewModel::setDeleteApkAfterInstall,
        pendingUpdatesBadge = pendingUpdatesBadge,
        onPendingUpdatesBadge = viewModel::setPendingUpdatesBadge,
        scheduledUpdateChecks = scheduledUpdateChecks,
        onScheduledUpdateChecks = viewModel::setScheduledUpdateChecks,
        onCheckTrackedAppsNow = viewModel::checkTrackedAppsNow,
        downloadMirror = downloadMirror,
        onDownloadMirror = viewModel::setDownloadMirror,
        onResetDownloadMirror = viewModel::resetDownloadMirror,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceContent(
    state: AppearancePreferences,
    onBack: () -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onSurfaceStyle: (RockSurfaceStyle) -> Unit = {},
    onShapePreset: (RockShapePreset) -> Unit = {},
    onShapeScale: (Float) -> Unit = {},
    onSurfaceOpacity: (Float) -> Unit = {},
    onSurfaceBorder: (Float) -> Unit = {},
    onSurfaceElevation: (Float) -> Unit = {},
    onSurfaceBlur: (Float) -> Unit = {},
    onSurfaceContrast: (Float) -> Unit = {},
    onBackgroundDepth: (Float) -> Unit = {},
    onAccentColor: (AccentColor) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onTrueBlack: (Boolean) -> Unit,
    onCustomAccentHex: (String) -> Unit = {},
    onSystemDynamicAccent: () -> Unit = {},
    onThemeStyle: (ThemeStyle) -> Unit = {},
    onGlassBlur: (GlassBlur) -> Unit = {},
    onDisplayBackgroundStyle: (DisplayBackgroundStyle) -> Unit = {},
    onGlowAnimated: (Boolean) -> Unit = {},
    onBackgroundImage: (Uri) -> Unit = {},
    onRemoveBackgroundImage: () -> Unit = {},
    onBackgroundImageDim: (Float) -> Unit = {},
    onBackgroundImageBlur: (Float) -> Unit = {},
    onBackgroundImageFit: (BackgroundImageFit) -> Unit = {},
    onBackgroundImagePosition: (BackgroundImagePosition) -> Unit = {},
    onDisplaySize: (DisplaySize) -> Unit = {},
    onRefreshRate: (DisplayRefreshRate) -> Unit = {},
    onFontSize: (FontSize) -> Unit = {},
    onFontWeight: (FontWeightStyle) -> Unit = {},
    onFontFamily: (AppFontFamily) -> Unit = {},
    onAppLanguage: (String?) -> Unit = {},
    onLoadingStyle: (LoadingStyle) -> Unit = {},
    onLoadingStyleForLocation: (LoadingLocation, LoadingStyle?) -> Unit = { _, _ -> },
    onResetLoadingLocationStyles: () -> Unit = {},
    onAnimationStyle: (AnimationStyle) -> Unit = {},
    onAnimationSpeed: (Float) -> Unit = {},
    onReduceMotion: (Boolean) -> Unit = {},
    onShowImages: (Boolean) -> Unit = {},
    onRemoteImageQuality: (RemoteImageQuality) -> Unit = {},
    onRemoteImageSize: (RemoteImageSize) -> Unit = {},
    onRemoteImageShape: (RemoteImageShape) -> Unit = {},
    onRemoteImagePlaceholder: (RemoteImagePlaceholder) -> Unit = {},
    onNavigationBarStyle: (NavigationBarStyle) -> Unit = {},
    onNavigationItems: (List<String>) -> Unit = {},
    onStartTab: (String) -> Unit = {},
    onResetNavigation: () -> Unit = {},
    onReset: () -> Unit = {},
    forgeHosts: Set<String> = emptySet(),
    onAddForgeHost: (String) -> Unit = {},
    onRemoveForgeHost: (String) -> Unit = {},
    downloadsWifiOnly: Boolean = false,
    onDownloadsWifiOnly: (Boolean) -> Unit = {},
    downloadsSaveToPublicFolder: Boolean = false,
    onDownloadsSaveToPublicFolder: (Boolean) -> Unit = {},
    downloadsExportFolderUri: String? = null,
    onDownloadsExportFolderUri: (String?) -> Unit = {},
    deleteApkAfterInstall: Boolean = false,
    onDeleteApkAfterInstall: (Boolean) -> Unit = {},
    pendingUpdatesBadge: Boolean = true,
    onPendingUpdatesBadge: (Boolean) -> Unit = {},
    scheduledUpdateChecks: ScheduledUpdateCheckSettings = ScheduledUpdateCheckSettings(),
    onScheduledUpdateChecks: (ScheduledUpdateCheckSettings) -> Unit = {},
    onCheckTrackedAppsNow: () -> Unit = {},
    downloadMirror: DownloadMirrorSettings = DownloadMirrorSettings(),
    onDownloadMirror: (DownloadMirrorSettings) -> Unit = {},
    onResetDownloadMirror: () -> Unit = {},
    startAtNavigation: Boolean = false,
) {
    var confirmReset by remember { mutableStateOf(false) }
    var showAccentPicker by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(startAtNavigation) {
        if (startAtNavigation) {
            listState.scrollToItem(12)
        }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(tr("Settings")) },
                navigationIcon = {
                    Surface(
                        onClick = onBack,
                        modifier = Modifier.padding(start = 12.dp).size(44.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.ArrowBack, "Back", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                },
                colors = rockTopAppBarColors(),
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, RockSpacing.sm, 16.dp, RockSpacing.md + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.md),
        ) {
            item {
                RockExpressiveHeroCard {
                    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                        RockEyebrowLabel(tr("APPEARANCE"))
                        Text(tr("Customize your experience"), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                        Text(tr("Choose the visual system, scale, typography, loading style, animation, and code presentation."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                            listOf(state.themeStyle.displayName, state.themeMode.name + " mode", state.fontFamily.name).forEach { label ->
                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = .76f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))) {
                                    Text(label, Modifier.padding(horizontal = RockSpacing.sm, vertical = 6.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
            item { LanguageSettingCard(state.appLanguageTag) { showLanguagePicker = true } }
            item { AppearanceSectionHeader(tr("Theme")) }
            item { ThemePreview(state) }
            item { ChoiceCard(tr("Design style"), tr("Material 3 Expressive or Liquid Glass first · every existing style stays available"), Icons.Default.Palette, (listOf(ThemeStyle.Clean, ThemeStyle.LiquidGlass) + ThemeStyle.entries.filter { it != ThemeStyle.Clean && it != ThemeStyle.LiquidGlass }).map { it to it.displayName }, state.themeStyle, onThemeStyle) }
            item { AccentPicker(state, onAccentColor, onSystemDynamicAccent, onCustomAccentHex) { showAccentPicker = true } }
            item { ThemeControls(state, onThemeMode, onDynamicColor, onTrueBlack, onShowImages, onRemoteImageQuality, onRemoteImageSize, onRemoteImageShape, onRemoteImagePlaceholder) }
            item { SurfaceAndShapeControls(state, onSurfaceStyle, onShapePreset, onShapeScale, onSurfaceOpacity, onSurfaceBorder, onSurfaceElevation, onSurfaceBlur, onSurfaceContrast, onBackgroundDepth) }
            item { AppearanceSectionHeader(tr("Liquid Glass (Beta)")) }
            item { ChoiceCard(tr("Blur"), tr("Glass translucency and sheen intensity"), Icons.Default.Palette, GlassBlur.entries.map { it to it.name }, state.glassBlur, onGlassBlur) }
            item { ChoiceCard(tr("Display background style"), tr("Background shown behind every screen"), Icons.Default.Image, DisplayBackgroundStyle.entries.map { it to it.displayName }, state.displayBackgroundStyle, onDisplayBackgroundStyle) }
            item {
                BackgroundImageCard(
                    state = state,
                    onPick = onBackgroundImage,
                    onRemove = onRemoveBackgroundImage,
                    onDim = onBackgroundImageDim,
                    onBlur = onBackgroundImageBlur,
                    onFit = onBackgroundImageFit,
                    onPosition = onBackgroundImagePosition
                )
            }
            item { GlassCard { ToggleRow(Icons.Default.PlayArrow, tr("Glow animated"), tr("Slow animated background glow · off with reduce motion"), state.glowAnimated, onGlowAnimated) } }
            item { AppearanceSectionHeader(tr("Navigation")) }
            item { NavigationBarStyleControl(state.navigationBarStyle, onNavigationBarStyle) }
            item { NavigationBarItemsControl(state.navigationItems, onNavigationItems, onResetNavigation) }
            item { ChoiceCard(tr("Start tab"), tr("Tab shown first when GitHub Rock opens"), Icons.Default.Home, listOf("home" to "Home", "explore" to "Explore", "repositories" to "Repositories", "builds" to "Builds", "downloads" to "Downloads", "profile" to "Profile", "settings" to "Settings"), state.startTab, onStartTab) }
            item { GlassCard { ToggleRow(Icons.Default.Download, tr("Pending updates badge"), tr("Show the number of pending app updates on the Downloads tab"), pendingUpdatesBadge, onPendingUpdatesBadge) } }
            item { AppearanceSectionHeader(tr("Display size")) }
            item { ChoiceCard(tr("Interface scale"), tr("Changes controls, cards, spacing, and navigation app-wide"), Icons.Default.ViewCompact, listOf(DisplaySize.Large to "Large", DisplaySize.Standard to "Standard", DisplaySize.Small to "Small"), state.displaySize, onDisplaySize) }
            item { AppearanceSectionHeader(tr("Refresh rate")) }
            item { DisplayRefreshRateControl(state.refreshRate, onRefreshRate) }
            item { AppearanceSectionHeader(tr("Fonts")) }
            item { FontFamilyControl(state.fontFamily, onFontFamily) }
            item { ChoiceCard(tr("Font size"), tr("Readable text scale"), Icons.Default.FormatSize, listOf(FontSize.Small to "Small", FontSize.Default to "Default", FontSize.Large to "Large"), state.fontSize, onFontSize) }
            item { ChoiceCard(tr("Font weight"), tr("Light, default, or stronger text"), Icons.Default.FormatSize, listOf(FontWeightStyle.Light to "Light", FontWeightStyle.Default to "Default", FontWeightStyle.Bold to "Bold"), state.fontWeight, onFontWeight) }
            item { TypographyPreview() }
            item { AppearanceSectionHeader(tr("Animation")) }
            item { AnimationStyleControl(state.animationStyle, state.animationSpeed, state.reduceMotion, onAnimationStyle, onAnimationSpeed, onReduceMotion) }
            item { AppearanceSectionHeader(tr("Tweaks")) }
            item { AppearanceSectionHeader(tr("Network")) }
            item { ForgeHostsCard(forgeHosts, onAddForgeHost, onRemoveForgeHost) }
            item { GlassCard { ToggleRow(Icons.Default.Wifi, tr("Downloads on Wi-Fi only"), tr("Downloads wait for an unmetered network instead of using mobile data"), downloadsWifiOnly, onDownloadsWifiOnly) } }
            item { ScheduledUpdateChecksCard(scheduledUpdateChecks, onScheduledUpdateChecks, onCheckTrackedAppsNow) }
            item { DownloadMirrorCard(downloadMirror, onDownloadMirror, onResetDownloadMirror) }
            item { GlassCard { ToggleRow(Icons.Default.Folder, tr("Save APKs to Download folder"), tr("Also export completed APKs to Download/GitHubRock"), downloadsSaveToPublicFolder, onDownloadsSaveToPublicFolder) } }
            item { DownloadFolderCard(downloadsExportFolderUri, downloadsSaveToPublicFolder, onDownloadsExportFolderUri) }
            item { GlassCard { ToggleRow(Icons.Default.Delete, tr("Delete APK after install"), tr("Remove the internal APK file once installation succeeds"), deleteApkAfterInstall, onDeleteApkAfterInstall) } }
            item { AppearanceSectionHeader(tr("Loading")) }
            item { ChoiceCard(tr("Loading animation"), tr("Applied across the app"), Icons.Default.PlayArrow, LoadingStyle.entries.map { it to it.displayName }, state.loadingStyle, onLoadingStyle) }
            item { GlassCard { Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) { AppLoadingIndicator(state.loadingStyle, state.reduceMotion); Text(tr("Live loading preview"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) } } }
            item { AppearanceSectionHeader(tr("Loading animation by location")) }
            item { GlassCard { Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) { Text(tr("Choose a different animation for each place"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); Text(tr("Places set to Use global follow the loading animation above. Pick any other style to use it only in that place."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) } } }
            items(LoadingLocation.entries, key = { it.name }) { location ->
                LoadingLocationCard(
                    location = location,
                    selected = state.loadingStyleByLocation[location],
                    resolved = state.loadingStyleFor(location),
                    globalStyle = state.loadingStyle,
                    reduceMotion = state.reduceMotion,
                    onSelected = { style -> onLoadingStyleForLocation(location, style) }
                )
            }
            item { OutlinedButton(onClick = onResetLoadingLocationStyles, Modifier.fillMaxWidth().height(52.dp)) { Icon(Icons.Default.RestartAlt, null); Spacer(Modifier.width(RockSpacing.xs)); Text(tr("Reset all locations to global")) } }
            item { OutlinedButton(onClick = { confirmReset = true }, Modifier.fillMaxWidth().height(52.dp)) { Icon(Icons.Default.RestartAlt, null); Spacer(Modifier.width(RockSpacing.xs)); Text(tr("Reset settings")) } }
        }
    }
    if (confirmReset) AlertDialog(onDismissRequest = { confirmReset = false }, title = { Text(tr("Reset settings?")) }, text = { Text(tr("Theme, accent, dynamic colors, AMOLED, remote images, navigation, display, fonts, loading, and animation will return to defaults.")) }, confirmButton = { Button(onClick = { confirmReset = false; onReset() }) { Text(tr("Reset")) } }, dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(tr("Cancel")) } })
    if (showLanguagePicker) {
        LanguagePickerDialog(
            selectedTag = state.appLanguageTag,
            onDismiss = { showLanguagePicker = false },
            onSelect = { tag ->
                showLanguagePicker = false
                onAppLanguage(tag)
            },
        )
    }
    if (showAccentPicker) AccentColorPickerDialog(state.customAccentHex.ifBlank { "#52D3DC" }, state.recentAccentColors, { showAccentPicker = false }) { hex -> showAccentPicker = false; onCustomAccentHex(hex) }
}


@Composable
private fun ForgeHostsCard(
    forgeHosts: Set<String>,
    onAddForgeHost: (String) -> Unit,
    onRemoveForgeHost: (String) -> Unit
) {
    var hostInput by remember { mutableStateOf("") }
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Text(tr("Codeberg / Forgejo / Gitea"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                tr("Paste a Codeberg, Forgejo or Gitea repository URL in App updates to track releases and updates. ") +
                    "Add a self-hosted Forgejo/Gitea host here first, for example git.example.com.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                TextField(
                    value = hostInput,
                    onValueChange = { hostInput = it },
                    modifier = Modifier.weight(1f),
                    label = { Text(tr("Self-hosted host")) },
                    placeholder = { Text(tr("git.example.com")) },
                    singleLine = true
                )
                Button(
                    onClick = { onAddForgeHost(hostInput); hostInput = "" },
                    enabled = hostInput.isNotBlank()
                ) { Text(tr("Add host")) }
            }
            if (forgeHosts.isEmpty()) {
                Text(tr("No self-hosted hosts added. Codeberg works without setup."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            } else {
                forgeHosts.sorted().forEach { host ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(host, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { onRemoveForgeHost(host) }) { Text(tr("Remove")) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceSectionHeader(title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        Box(Modifier.size(width = 4.dp, height = 24.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LanguageSettingCard(selectedTag: String?, onOpenPicker: () -> Unit) {
    val locales = LocalConfiguration.current.locales
    val currentLocale = remember(locales) { if (locales.isEmpty) Locale.getDefault() else locales[0] }
    val selectedLabel = selectedTag
        ?.let(Locale::forLanguageTag)
        ?.getDisplayName(currentLocale)
        ?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(currentLocale) else it.toString() }
        ?: "Follow system"

    GlassCard {
        StandardSettingsRow(Icons.Default.TextFields, tr("Language"), selectedLabel) {
            OutlinedButton(onClick = onOpenPicker) { Text(tr("Change")) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguagePickerDialog(
    selectedTag: String?,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val locales = LocalConfiguration.current.locales
    val currentLocale = remember(locales) { if (locales.isEmpty) Locale.getDefault() else locales[0] }
    val languages = remember(currentLocale) { AppLanguages.available(currentLocale) }
    val filtered = remember(query, languages) {
        val normalized = query.trim()
        if (normalized.isBlank()) languages else languages.filter {
it.displayName.contains(normalized, ignoreCase = true) ||
                it.nativeName.contains(normalized, ignoreCase = true) ||
                it.englishName.contains(normalized, ignoreCase = true) ||
                it.tag.contains(normalized, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Language")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                Text(
                    tr("Choose a language for the whole app, or follow the system language. First translation of each screen needs internet; after that it is cached and works offline."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text(tr("Search languages")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    Modifier.fillMaxWidth().height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs),
                ) {
                    item {
                        LanguageChoiceRow(
                            label = "Follow system",
                            secondary = "Use Android's current language",
                            selected = selectedTag == null,
                            onClick = { onSelect(null); onDismiss() },
                        )
                    }
                    items(filtered) { language ->
                        LanguageChoiceRow(
                            label = language.displayName,
                            secondary = "${language.nativeName} · ${language.tag}",
                            selected = selectedTag == language.tag,
                            onClick = { onSelect(language.tag); onDismiss() },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Close")) } },
    )
}

@Composable
private fun LanguageChoiceRow(
    label: String,
    secondary: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(RockSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                Text(secondary, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            if (selected) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun FontFamilyControl(selected: AppFontFamily, onSelected: (AppFontFamily) -> Unit) {
    val options = listOf(
        Triple(AppFontFamily.SystemSans, "System Sans", "Native Android interface typography"),
        Triple(AppFontFamily.Serif, "Serif", "Editorial and reading-focused typography"),
        Triple(AppFontFamily.Monospace, "Developer Mono", "Developer-focused fixed-width typography"),
        Triple(AppFontFamily.Inter, "Inter", "Clean, highly readable modern interface typography"),
        Triple(AppFontFamily.Poppins, "Poppins", "Rounded geometric style with a friendly feel"),
        Triple(AppFontFamily.SpaceGrotesk, "Space Grotesk", "Distinctive tech style for a futuristic look"),
        Triple(AppFontFamily.PlayfairDisplay, "Playfair Display", "Premium editorial serif with elegant headlines"),
        Triple(AppFontFamily.JetBrainsMono, "JetBrains Mono", "Developer mono designed for code and data"),
    )
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                Icon(Icons.Default.TextFields, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(tr("Font family"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(tr("Choose the app-wide interface typeface. Code surfaces keep their dedicated code font."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
            options.forEach { (family, label, description) ->
                val isSelected = selected == family
                Surface(
                    modifier = Modifier.fillMaxWidth().selectable(isSelected, true, Role.RadioButton) { onSelected(family) },
                    shape = MaterialTheme.shapes.large,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(2.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(Modifier.fillMaxWidth().padding(RockSpacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                        Column(Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.titleMedium, fontFamily = family.composeFamily(), fontWeight = FontWeight.Bold)
                            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isSelected) Icon(Icons.Default.Check, "Selected", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun NavigationBarStyleControl(
    selected: NavigationBarStyle,
    onSelected: (NavigationBarStyle) -> Unit
) = GlassCard {
    val descriptions = mapOf(
        NavigationBarStyle.Signature to "New neat bar; every tab gets its own selected style",
        NavigationBarStyle.Premium to "Floating dock with a sliding active indicator",
        NavigationBarStyle.Classic to "Floating capsule bar with clear labels",
        NavigationBarStyle.Compact to "Smaller dock that gives content more room",
        NavigationBarStyle.IconOnly to "Minimal icons; labels remain available to screen readers",
        NavigationBarStyle.GlassDock to "Translucent floating dock with a soft glass surface",
        NavigationBarStyle.NeonGlow to "Floating dock with a glowing accent outline and indicator",
        NavigationBarStyle.PillLabel to "Rounded pill bar that labels only the selected tab",
        NavigationBarStyle.DotIndicator to "Clean bar with a small dot under the selected tab",
        NavigationBarStyle.GradientBar to "Floating capsule with a gradient accent surface",
    )
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Icon(Icons.Default.ViewCompact, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(tr("Navigation style"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(tr("Choose how the app's main destinations appear. Your tab order and visibility are kept."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        NavigationBarStyle.entries.forEach { style ->
            val active = selected == style
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { onSelected(style) },
                shape = MaterialTheme.shapes.large,
                color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(if (active) 2.dp else 1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(Modifier.fillMaxWidth().padding(RockSpacing.sm), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                    NavigationStyleMiniPreview(style)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(style.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(descriptions.getValue(style), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (active) Icon(Icons.Default.Check, "Selected", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun NavigationStyleMiniPreview(style: NavigationBarStyle) {
    Surface(
        Modifier.width(76.dp).height(if (style == NavigationBarStyle.Compact) 34.dp else 42.dp),
        shape = when (style) {
            NavigationBarStyle.Signature -> RoundedCornerShape(RockRadius.lg)
            NavigationBarStyle.Classic -> MaterialTheme.shapes.medium
            NavigationBarStyle.Compact -> RoundedCornerShape(RockRadius.md)
            NavigationBarStyle.IconOnly -> CircleShape
            NavigationBarStyle.Premium -> RoundedCornerShape(RockRadius.lg)
            NavigationBarStyle.GlassDock -> RoundedCornerShape(RockRadius.lg)
            NavigationBarStyle.NeonGlow -> RoundedCornerShape(RockRadius.md)
            NavigationBarStyle.PillLabel -> CircleShape
            NavigationBarStyle.DotIndicator -> RoundedCornerShape(RockRadius.xl)
            NavigationBarStyle.GradientBar -> MaterialTheme.shapes.medium
        },
        // Translucent capsule like the real bar: only the bar itself, no
        // background band behind it.
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        val previewDestinations = listOf(
            TopDestinationV2.Home, TopDestinationV2.Repositories, TopDestinationV2.Profile
        )
        Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
            previewDestinations.forEachIndexed { index, destination ->
                val selected = index == 1
                Surface(
                    shape = CircleShape,
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            if (selected) destination.selectedIcon else destination.icon,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (style != NavigationBarStyle.IconOnly &&
                            (style != NavigationBarStyle.PillLabel || selected)) {
                            Text(
                                destination.label,
                                fontSize = 6.sp,
                                maxLines = 1,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavigationBarItemsControl(selectedRoutes: List<String>, onRoutesChanged: (List<String>) -> Unit, onReset: () -> Unit) {
    val visible = selectedRoutes.mapNotNull { route -> customizableTopDestinations.firstOrNull { it.route == route } }
    val hidden = customizableTopDestinations.filter { destination -> destination.route !in selectedRoutes }
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                Icon(Icons.Default.ViewCompact, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(tr("Navigation tabs"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Show ${NavigationItems.MIN}–${NavigationItems.MAX} destinations, reorder them, or hide the ones you never open.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
            visible.forEachIndexed { index, destination ->
                NavigationTabRow(
                    destination = destination,
                    visible = true,
                    canMoveUp = index > 0,
                    canMoveDown = index < visible.lastIndex,
                    canToggle = visible.size > NavigationItems.MIN,
                    onMoveUp = { onRoutesChanged(selectedRoutes.swap(index, index - 1)) },
                    onMoveDown = { onRoutesChanged(selectedRoutes.swap(index, index + 1)) },
                    onToggle = { onRoutesChanged(selectedRoutes - destination.route) },
                )
            }
            if (hidden.isNotEmpty()) {
                Text(tr("Hidden"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                hidden.forEach { destination ->
                    NavigationTabRow(
                        destination = destination,
                        visible = false,
                        canMoveUp = false,
                        canMoveDown = false,
                        canToggle = visible.size < NavigationItems.MAX,
                        onToggle = { onRoutesChanged(selectedRoutes + destination.route) },
                    )
                }
            }
            TextButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.RestartAlt, null, Modifier.size(18.dp))
                Spacer(Modifier.width(RockSpacing.xxs))
                Text(tr("Reset navigation"))
            }
        }
    }
}

@Composable
private fun NavigationTabRow(
    destination: TopDestinationV2,
    visible: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canToggle: Boolean,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
    onToggle: () -> Unit,
) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = if (visible) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xxs),
        ) {
            Icon(destination.icon, null, tint = if (visible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
            Text(tr(destination.accessibilityLabel), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            if (visible) {
                IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.KeyboardArrowUp, "Move ${destination.accessibilityLabel} up") }
                IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.KeyboardArrowDown, "Move ${destination.accessibilityLabel} down") }
            }
            RockDropSwitch(checked = visible, onCheckedChange = { onToggle() }, enabled = canToggle)
        }
    }
}

private fun List<String>.swap(from: Int, to: Int): List<String> {
    if (from !in indices || to !in indices) return this
    return toMutableList().also { list -> val item = list[from]; list[from] = list[to]; list[to] = item }
}

@Composable
private fun AnimationStyleControl(selected: AnimationStyle, speed: Float, reduceMotion: Boolean, onSelected: (AnimationStyle) -> Unit, onSpeed: (Float) -> Unit, onReduceMotion: (Boolean) -> Unit) {
    val safeSpeed = if (speed.isFinite()) speed.coerceIn(0.5f, 1.5f) else 1f
    var draftSpeed by remember(safeSpeed) { mutableFloatStateOf(safeSpeed) }
    LaunchedEffect(draftSpeed, safeSpeed) {
        if (draftSpeed != safeSpeed) {
            kotlinx.coroutines.delay(90)
            onSpeed(draftSpeed)
        }
    }
    val styles = listOf(
        AnimationStyle.Spring,
        AnimationStyle.Liquid,
        AnimationStyle.Cinematic,
        AnimationStyle.Magnetic,
        AnimationStyle.RockFlow,
    )
    var previewExpanded by remember { mutableStateOf(false) }
    val previewSize by animateDpAsState(
        targetValue = if (previewExpanded) 76.dp else 44.dp,
        animationSpec = when (selected) {
            AnimationStyle.Liquid, AnimationStyle.Magnetic -> spring(stiffness = 360f, dampingRatio = 0.78f)
            AnimationStyle.Cinematic -> tween(durationMillis = if (reduceMotion) 0 else (340f / safeSpeed).toInt().coerceAtLeast(1))
            AnimationStyle.RockFlow -> tween(durationMillis = if (reduceMotion) 0 else (180f / safeSpeed).toInt().coerceAtLeast(1))
            AnimationStyle.Spring -> spring(stiffness = 500f, dampingRatio = 0.82f)
        },
        label = "animation-settings-preview",
    )
    val descriptions = mapOf(
        AnimationStyle.Spring to "Balanced, natural movement for everyday use",
        AnimationStyle.Liquid to "Fluid transitions with soft, flowing motion",
        AnimationStyle.Cinematic to "Smooth, deliberate transitions between screens",
        AnimationStyle.Magnetic to "Quick, precise movement with a crisp settle",
        AnimationStyle.RockFlow to "Lightweight, fast transitions with minimal delay",
    )
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Text(tr("Choose your animation style"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(tr("Select one of five motion styles. Your choice applies across navigation and supported screen transitions."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            styles.forEach { style ->
                val isSelected = selected == style
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(selected = isSelected, enabled = !reduceMotion, role = Role.RadioButton) { onSelected(style) },
                    shape = MaterialTheme.shapes.large,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
                    ) {
                        RadioButton(selected = isSelected, onClick = { onSelected(style) }, enabled = !reduceMotion)
                        Column(Modifier.weight(1f)) {
                            Text(style.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(descriptions.getValue(style), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isSelected) Icon(Icons.Default.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.weight(1f).height(88.dp), contentAlignment = Alignment.Center) {
                    Surface(Modifier.size(previewSize), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Animation preview", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
                OutlinedButton(onClick = { previewExpanded = !previewExpanded }, enabled = !reduceMotion) {
                    Text(if (previewExpanded) "Reset preview" else "Play preview")
                }
            }
            StandardSettingsDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Animation speed"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(if (draftSpeed < 0.85f) "Slow" else if (draftSpeed > 1.15f) "Fast" else "Normal", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Text("${(draftSpeed * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
            }
            Slider(
                value = draftSpeed,
                onValueChange = { if (it.isFinite()) draftSpeed = it.coerceIn(0.5f, 1.5f) },
                onValueChangeFinished = { onSpeed(draftSpeed) },
                valueRange = 0.5f..1.5f,
                enabled = !reduceMotion
            )
            StandardSettingsDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Reduce motion"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(tr("Minimize movement and transition effects throughout the app"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                RockDropSwitch(checked = reduceMotion, onCheckedChange = onReduceMotion)
            }
            Text(if (reduceMotion) "Motion is minimized. Style, preview, and speed are temporarily inactive." else "Settings save automatically and apply across the interface.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable private fun ThemePreview(state: AppearancePreferences) = GlassCard { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) { Surface(Modifier.size(52.dp), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Palette, null, tint = MaterialTheme.colorScheme.primary) } }; Column(Modifier.weight(1f)) { Text(state.themeStyle.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text("${state.themeMode.name} mode · ${state.displaySize.name} display · ${state.fontSize.name} text", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }; Surface(Modifier.size(38.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = .13f)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Check, "Selected theme", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp)) } } } }

@Composable private fun <T> ChoiceCard(title: String, subtitle: String, icon: ImageVector, choices: List<Pair<T, String>>, selected: T, onSelected: (T) -> Unit) = GlassCard { Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) { Surface(Modifier.size(44.dp), shape = RoundedCornerShape(RockRadius.md), color = MaterialTheme.colorScheme.primary.copy(alpha = .13f)) { Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp)) } }; Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) } }; Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(RockRadius.lg), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))) { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(RockSpacing.xs), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) { choices.forEach { (v, label) -> FilterChip(selected == v, { onSelected(v) }, label = { Text(label) }, leadingIcon = if (selected == v) ({ Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }) else null) } } } } }

@Composable
private fun AccentPicker(
    state: AppearancePreferences,
    onSelected: (AccentColor) -> Unit,
    onSystemDynamic: () -> Unit,
    onCustomHex: (String) -> Unit,
    onOpenPicker: () -> Unit,
) {
    val presets = listOf(
        AccentColor.DefaultGitHubRock, AccentColor.Red, AccentColor.Orange,
        AccentColor.Yellow, AccentColor.Green, AccentColor.Teal, AccentColor.Cyan,
        AccentColor.Blue, AccentColor.Indigo, AccentColor.Purple, AccentColor.Pink,
    )
    val customColor = parseAccentHex(state.customAccentHex) ?: MaterialTheme.colorScheme.primary
    val dynamicSelected = state.dynamicColor
    val customSelected = state.accentColor == AccentColor.Custom && !dynamicSelected
    val activeAccent = MaterialTheme.colorScheme.primary

    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                Surface(
                    Modifier.size(44.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = activeAccent.copy(alpha = .14f),
                    border = BorderStroke(1.dp, activeAccent.copy(alpha = .28f)),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.ColorLens, null, tint = activeAccent, modifier = Modifier.size(22.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(tr("Accent color"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (dynamicSelected) "System Dynamic is active" else "Choose the color that drives GitHub Rock",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Surface(
                Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = dynamicSelected,
                        enabled = true,
                        role = Role.RadioButton,
                        onClick = onSystemDynamic,
                    )
                    .semantics { contentDescription = "Use System Dynamic accent color" },
                shape = MaterialTheme.shapes.large,
                color = if (dynamicSelected) activeAccent.copy(alpha = .12f)
                else MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    if (dynamicSelected) 2.dp else 1.dp,
                    if (dynamicSelected) activeAccent else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(RockSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
                ) {
                    Surface(Modifier.size(42.dp), shape = CircleShape, color = activeAccent) {
                        Box(contentAlignment = Alignment.Center) {
                            if (dynamicSelected) {
                                Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                            } else {
                                Text(tr("A"), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(tr("System Dynamic"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            tr("Use your Android wallpaper palette automatically"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (dynamicSelected) {
                        Text(tr("ACTIVE"), color = activeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Text(tr("Preset colors"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
            ) {
                presets.forEach { accent ->
                    val selected = !dynamicSelected && state.accentColor == accent
                    Surface(
                        Modifier
                            .size(46.dp)
                            .selectable(
                                selected = selected,
                                enabled = true,
                                role = Role.RadioButton,
                                onClick = { onSelected(accent) },
                            )
                            .semantics { contentDescription = "Use ${accent.displayName} accent" },
                        shape = CircleShape,
                        color = accent.previewColor,
                        border = BorderStroke(
                            if (selected) 3.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        if (selected) {
                            Box(contentAlignment = Alignment.Center) {
                                Surface(
                                    Modifier.size(22.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = .92f),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Check, null, tint = accent.previewColor, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                Surface(
                    Modifier
                        .size(46.dp)
                        .selectable(
                            selected = customSelected,
                            enabled = true,
                            role = Role.Button,
                            onClick = onOpenPicker,
                        )
                        .semantics { contentDescription = "Open custom accent color picker" },
                    shape = CircleShape,
                    color = customColor,
                    border = BorderStroke(
                        if (customSelected) 3.dp else 1.dp,
                        if (customSelected) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(tr("+"), fontWeight = FontWeight.Bold, color = readableOn(customColor))
                    }
                }
            }

            if (state.recentAccentColors.isNotEmpty()) {
                Text(tr("Recent"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
                ) {
                    state.recentAccentColors.forEach { hex ->
                        val color = parseAccentHex(hex) ?: return@forEach
                        Surface(
                            Modifier
                                .size(34.dp)
                                .selectable(false, true, Role.Button) { onCustomHex(hex) }
                                .semantics { contentDescription = "Use recent accent $hex" },
                            shape = CircleShape,
                            color = color,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {}
                    }
                }
            }

            if (customSelected) {
                Text(
                    "${state.customAccentHex} · custom accent",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private fun readableOn(color: Color): Color = if (0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue > 0.55f) RockLightText else RockDarkText

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun AccentColorPickerDialog(initialHex: String, recentColors: List<String>, onDismiss: () -> Unit, onApply: (String) -> Unit) {
    val initial = parseAccentHex(initialHex) ?: Color(0xFF52D3DC)
    val hsv = remember(initialHex) { FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) } }
    var hue by remember(initialHex) { mutableFloatStateOf(hsv[0].takeIf { it.isFinite() }?.coerceIn(0f, 360f) ?: 0f) }
    var saturation by remember(initialHex) { mutableFloatStateOf(hsv[1].takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f) }
    var brightness by remember(initialHex) { mutableFloatStateOf(hsv[2].takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f) }
    var hexText by remember(initialHex) { mutableStateOf(initialHex.uppercase(java.util.Locale.US)) }
    var pickerWidth by remember { mutableIntStateOf(0) }
    var pickerHeight by remember { mutableIntStateOf(0) }
    val safeHue = if (hue.isFinite()) hue.coerceIn(0f, 360f) else 0f
    val safeSaturation = if (saturation.isFinite()) saturation.coerceIn(0f, 1f) else 0f
    val safeBrightness = if (brightness.isFinite()) brightness.coerceIn(0f, 1f) else 0f
    val selected = Color.hsv(safeHue, safeSaturation, safeBrightness)
    val hueColor = Color.hsv(safeHue, 1f, 1f)
    val valid = parseAccentHex(hexText) != null
    fun updateFromPoint(point: Offset) {
        if (pickerWidth <= 0 || pickerHeight <= 0 || !point.x.isFinite() || !point.y.isFinite()) return
        saturation = (point.x / pickerWidth.toFloat()).coerceIn(0f, 1f)
        brightness = (1f - point.y / pickerHeight.toFloat()).coerceIn(0f, 1f)
        hexText = selectedHex(safeHue, saturation, brightness)
    }
    fun updateFromHex(text: String) {
        val normalized = text.take(9).uppercase(java.util.Locale.US)
        hexText = normalized
        val color = parseAccentHex(normalized) ?: return
        val next = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), next)
        hue = next[0].takeIf { it.isFinite() }?.coerceIn(0f, 360f) ?: 0f
        saturation = next[1].takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        brightness = next[2].takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(tr("Custom accent color")) }, text = { Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        Canvas(Modifier.fillMaxWidth().height(180.dp).onSizeChanged { pickerWidth = it.width; pickerHeight = it.height }.pointerInput(hueColor, pickerWidth, pickerHeight) { detectTapGestures { point -> updateFromPoint(point) } }.pointerInput(hueColor, pickerWidth, pickerHeight) { detectDragGestures(onDragStart = { point -> updateFromPoint(point) }, onDrag = { change, _ -> updateFromPoint(change.position); change.consume() }) }.semantics { contentDescription = "Saturation and brightness color picker" }) {
            drawRect(Brush.horizontalGradient(listOf(Color.White, hueColor))); drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black))); val x = safeSaturation * size.width; val y = (1f - safeBrightness) * size.height; drawCircle(Color.White, 9.dp.toPx(), center = Offset(x, y))
        }
        Slider(value = safeHue, onValueChange = { nextHue -> val clamped = if (nextHue.isFinite()) nextHue.coerceIn(0f, 360f) else 0f; hue = clamped; hexText = selectedHex(clamped, safeSaturation, safeBrightness) }, valueRange = 0f..360f, modifier = Modifier.semantics { contentDescription = "Hue slider" })
        TextField(value = hexText, onValueChange = ::updateFromHex, label = { Text(tr("HEX")) }, singleLine = true, supportingText = { Text(tr("Use #RRGGBB or #AARRGGBB")) }, isError = hexText.isNotBlank() && !valid, modifier = Modifier.fillMaxWidth())
        Surface(Modifier.fillMaxWidth().height(52.dp), color = selected, shape = MaterialTheme.shapes.medium) {}
        if (recentColors.isNotEmpty()) { Text(tr("Recent"), style = MaterialTheme.typography.labelLarge); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) { recentColors.forEach { recent -> val color = parseAccentHex(recent) ?: return@forEach; Surface(Modifier.size(34.dp).selectable(false, true, Role.Button) { updateFromHex(recent) }, shape = CircleShape, color = color, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {} } } }
    } }, confirmButton = { Button(onClick = { if (valid) onApply(hexText) }, enabled = valid) { Text(tr("Apply")) } }, dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } })
}

private fun selectedHex(hue: Float, saturation: Float, brightness: Float): String {
    val safeHue = if (hue.isFinite()) hue.coerceIn(0f, 360f) else 0f
    val safeSaturation = if (saturation.isFinite()) saturation.coerceIn(0f, 1f) else 0f
    val safeBrightness = if (brightness.isFinite()) brightness.coerceIn(0f, 1f) else 0f
    val color = Color.hsv(safeHue, safeSaturation, safeBrightness)
    return "#%02X%02X%02X".format(
        java.util.Locale.US,
        (color.red * 255f).toInt().coerceIn(0, 255),
        (color.green * 255f).toInt().coerceIn(0, 255),
        (color.blue * 255f).toInt().coerceIn(0, 255),
    )
}

@Composable private fun ThemeControls(state: AppearancePreferences, onThemeMode: (ThemeMode) -> Unit, onDynamicColor: (Boolean) -> Unit, onTrueBlack: (Boolean) -> Unit, onShowImages: (Boolean) -> Unit, onRemoteImageQuality: (RemoteImageQuality) -> Unit, onRemoteImageSize: (RemoteImageSize) -> Unit, onRemoteImageShape: (RemoteImageShape) -> Unit = {}, onRemoteImagePlaceholder: (RemoteImagePlaceholder) -> Unit = {}) = StandardSettingsGroup {
    Column(Modifier.fillMaxWidth().padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm), verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Icon(Icons.Default.DarkMode, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(tr("Color mode"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(tr("System follows Android. Light and Dark stay fixed."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        ColorModePreviewSelector(state.themeMode, onThemeMode, onTrueBlack)
        Text(
            when (state.themeMode) {
                ThemeMode.System -> "Adaptive · follows your Android light/dark setting"
                ThemeMode.Light -> "Fixed Light · stays light until you change it"
                ThemeMode.Dark -> "Fixed Dark · stays dark until you change it"
            },
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
    }
    StandardSettingsDivider()
    ToggleRow(Icons.Default.Image, tr("Show remote images"), tr("Avatars and repository artwork"), state.showImages, onShowImages)
    Column(Modifier.fillMaxWidth().padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm), verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        Text(tr("Image quality"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(tr("Avatar sharpness and data use"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
            listOf(
                RemoteImageQuality.Low to tr("Low"),
                RemoteImageQuality.Balanced to tr("Balanced"),
                RemoteImageQuality.High to tr("High"),
            ).forEach { (quality, label) ->
                FilterChip(
                    selected = state.remoteImages.quality == quality,
                    onClick = { onRemoteImageQuality(quality) },
                    label = { Text(label) },
                    leadingIcon = if (state.remoteImages.quality == quality) ({ Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }) else null,
                )
            }
        }
        Text(tr("Avatar image size"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(tr("Size requested for GitHub avatars"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
            listOf(
                RemoteImageSize.Small to tr("Small"),
                RemoteImageSize.Medium to tr("Medium"),
                RemoteImageSize.Large to tr("Large"),
            ).forEach { (size, label) ->
                FilterChip(
                    selected = state.remoteImages.size == size,
                    onClick = { onRemoteImageSize(size) },
                    label = { Text(label) },
                    leadingIcon = if (state.remoteImages.size == size) ({ Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }) else null,
                )
            }
        }
        Text(tr("Avatar shape"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(tr("Rounded, square, or follow the theme shape"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
            listOf(
                RemoteImageShape.Rounded to tr("Rounded"),
                RemoteImageShape.Square to tr("Square"),
                RemoteImageShape.Adaptive to tr("Adaptive"),
            ).forEach { (shape, label) ->
                FilterChip(
                    selected = state.remoteImages.shape == shape,
                    onClick = { onRemoteImageShape(shape) },
                    label = { Text(label) },
                    leadingIcon = if (state.remoteImages.shape == shape) ({ Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }) else null,
                )
            }
        }
        Text(tr("Avatar placeholder"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(tr("Shown while an avatar loads or images are off"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
            listOf(
                RemoteImagePlaceholder.Initials to tr("Initials"),
                RemoteImagePlaceholder.Icon to tr("Icon"),
                RemoteImagePlaceholder.None to tr("None"),
            ).forEach { (placeholder, label) ->
                FilterChip(
                    selected = state.remoteImages.placeholder == placeholder,
                    onClick = { onRemoteImagePlaceholder(placeholder) },
                    label = { Text(label) },
                    leadingIcon = if (state.remoteImages.placeholder == placeholder) ({ Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }) else null,
                )
            }
        }
    }
    StandardSettingsDivider()
    ToggleRow(Icons.Default.ColorLens, tr("System dynamic color"), tr("Use the Android wallpaper palette"), state.dynamicColor, onDynamicColor)
    StandardSettingsDivider()
    ToggleRow(Icons.Default.DarkMode, tr("AMOLED"), tr("True black #000000 in dark mode only"), state.trueBlack && state.themeMode == ThemeMode.Dark, onTrueBlack)
}

@Composable
private fun ColorModePreviewSelector(
    selectedMode: ThemeMode,
    onSelected: (ThemeMode) -> Unit,
    onTrueBlack: (Boolean) -> Unit,
) {
    val modes = listOf(
        ThemeMode.System to "System",
        ThemeMode.Light to "Light",
        ThemeMode.Dark to "Dark",
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        modes.forEach { (mode, label) ->
            val selected = selectedMode == mode
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .selectable(
                        selected = selected,
                        enabled = true,
                        role = Role.RadioButton,
                        onClick = {
                            onSelected(mode)
                            if (mode != ThemeMode.Dark) onTrueBlack(false)
                        },
                    )
                    .semantics { contentDescription = "$label color mode" },
                shape = MaterialTheme.shapes.large,
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    if (selected) 2.dp else 1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(RockSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xs),
                ) {
                    ModeMiniPreview(mode, selected)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                        if (selected) Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        when (mode) {
                            ThemeMode.System -> "Follows Android"
                            ThemeMode.Light -> "Always light"
                            ThemeMode.Dark -> "Always dark"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeMiniPreview(mode: ThemeMode, selected: Boolean) {
    val lightSurface = Color(0xFFF3F5F7)
    val lightCard = Color(0xFFFFFFFF)
    val darkSurface = Color(0xFF111418)
    val darkCard = Color(0xFF1B2026)
    // Preview cards use fixed light/dark surfaces, so their filler bars need a
    // fixed ink that matches the preview rather than the app's current theme.
    val previewInk = when (mode) {
        ThemeMode.System -> MaterialTheme.colorScheme.onSurface
        ThemeMode.Light -> Color(0xFF1F2328)
        ThemeMode.Dark -> Color(0xFFF0F3F6)
    }
    Box(Modifier.fillMaxWidth().height(58.dp), contentAlignment = Alignment.Center) {
        when (mode) {
            ThemeMode.System -> Row(Modifier.fillMaxWidth().height(58.dp)) {
                Surface(Modifier.weight(1f).fillMaxSize(), color = lightSurface, shape = MaterialTheme.shapes.medium) {}
                Surface(Modifier.weight(1f).fillMaxSize(), color = darkSurface, shape = MaterialTheme.shapes.medium) {}
            }
            ThemeMode.Light -> Surface(Modifier.fillMaxSize(), color = lightSurface, shape = MaterialTheme.shapes.medium) {}
            ThemeMode.Dark -> Surface(Modifier.fillMaxSize(), color = darkSurface, shape = MaterialTheme.shapes.medium) {}
        }
        Surface(
            Modifier.size(width = 42.dp, height = 28.dp),
            color = when (mode) {
                ThemeMode.System -> MaterialTheme.colorScheme.surface
                ThemeMode.Light -> lightCard
                ThemeMode.Dark -> darkCard
            },
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(Modifier.fillMaxSize().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(Modifier.width(4.dp).fillMaxSize(), color = MaterialTheme.colorScheme.primary, shape = CircleShape) {}
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(Modifier.fillMaxWidth().height(4.dp), color = previewInk.copy(alpha = .45f), shape = CircleShape) {}
                    Surface(Modifier.width(22.dp).height(3.dp), color = previewInk.copy(alpha = .45f), shape = CircleShape) {}
                }
            }
        }
        if (selected) {
            Surface(Modifier.size(22.dp).align(Alignment.TopEnd), shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Check, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}

@Composable
private fun SurfaceAndShapeControls(
    state: AppearancePreferences,
    onSurfaceStyle: (RockSurfaceStyle) -> Unit,
    onShapePreset: (RockShapePreset) -> Unit,
    onShapeScale: (Float) -> Unit,
    onSurfaceOpacity: (Float) -> Unit,
    onSurfaceBorder: (Float) -> Unit,
    onSurfaceElevation: (Float) -> Unit,
    onSurfaceBlur: (Float) -> Unit,
    onSurfaceContrast: (Float) -> Unit,
    onBackgroundDepth: (Float) -> Unit,
) {
    StandardSettingsGroup {
        Column(Modifier.fillMaxWidth().padding(RockSpacing.md), verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Text(tr("Surface treatment"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(tr("One global surface language for cards, sheets, navigation, inputs, loading, and states."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                RockSurfaceStyle.entries.forEach { style ->
                    FilterChip(selected = state.surfaceStyle == style, onClick = { onSurfaceStyle(style) }, label = { Text(style.name) })
                }
            }
            Surface(Modifier.fillMaxWidth().height(92.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = state.surfaceOpacity), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = state.surfaceBorder)), tonalElevation = state.surfaceElevation.dp) {
                Column(Modifier.padding(RockSpacing.md), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                    Text(tr("Live surface preview"), fontWeight = FontWeight.SemiBold)
                    Text("${state.surfaceStyle.name} · ${state.surfaceOpacity.asPercent()} ${tr("opacity")} · ${state.surfaceElevation.oneDecimal()}dp ${tr("elevation")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(tr("Surface controls"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            AppearanceSlider(tr("Opacity"), state.surfaceOpacity, 0.55f..1f, onSurfaceOpacity)
            AppearanceSlider(tr("Border"), state.surfaceBorder, 0f..1f, onSurfaceBorder)
            AppearanceSlider(tr("Elevation"), state.surfaceElevation, 0f..12f, onSurfaceElevation, showDp = true)
            AppearanceSlider(tr("Blur"), state.surfaceBlur, 0f..24f, onSurfaceBlur, showDp = true)
            AppearanceSlider(tr("Contrast"), state.surfaceContrast, 0.85f..1.15f, onSurfaceContrast)
            AppearanceSlider(tr("Background depth"), state.backgroundDepth, 0f..0.30f, onBackgroundDepth)
            Text(tr("Shape"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                RockShapePreset.entries.forEach { preset ->
                    FilterChip(selected = state.shapePreset == preset, onClick = { onShapePreset(preset) }, label = { Text(preset.name) })
                }
            }
            AppearanceSlider(tr("Corner radius"), state.shapeScale, 0.08f..1f, onShapeScale)
            Surface(Modifier.fillMaxWidth().height(68.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .42f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .35f))) {
                Box(contentAlignment = Alignment.Center) {
                    Text("${state.shapePreset.name} · ${(state.shapeScale * 100).toInt()}% ${tr("radius scale")}", color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun AppearanceSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onValueChange: (Float) -> Unit, showDp: Boolean = false) {
    val clamped = if (value.isFinite()) value.coerceIn(range.start, range.endInclusive) else range.start
    var draft by remember(clamped) { mutableFloatStateOf(clamped) }
    LaunchedEffect(draft, clamped) {
        if (draft != clamped) {
            kotlinx.coroutines.delay(90)
            onValueChange(draft)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(if (showDp) "${draft.oneDecimal()}dp" else "${draft.asPercent()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = draft,
            onValueChange = { if (it.isFinite()) draft = it.coerceIn(range.start, range.endInclusive) },
            onValueChangeFinished = { onValueChange(draft) },
            valueRange = range
        )
    }
}

private fun Float.asPercent(): String = "${((if (isFinite()) this else 0f) * 100f).toInt()}%"
internal fun Float.oneDecimal(): String = String.format(Locale.US, "%.1f", if (isFinite()) this else 0f)

@Composable private fun TypographyPreview() = GlassCard { Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) { Text(tr("Interface preview"), style = MaterialTheme.typography.headlineSmall); Text(tr("Clean typography preview"), style = MaterialTheme.typography.titleMedium); Text(tr("Repositories, workflows, releases, and code remain readable at every selected size."), color = MaterialTheme.colorScheme.onSurfaceVariant) } }
@Composable private fun ToggleRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) { StandardSettingsRow(icon, title, subtitle) { RockDropSwitch(checked, onCheckedChange) } }


@Composable
private fun LoadingLocationCard(
    location: LoadingLocation,
    selected: LoadingStyle?,
    resolved: LoadingStyle,
    globalStyle: LoadingStyle,
    reduceMotion: Boolean,
    onSelected: (LoadingStyle?) -> Unit
) = GlassCard {
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Column(Modifier.weight(1f)) {
                Text(tr(location.displayName), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    if (selected == null) tr("Use global") + " · " + globalStyle.displayName else selected.displayName,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Surface(
                Modifier.width(96.dp),
                shape = RoundedCornerShape(RockRadius.md),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
            ) {
                AppLoadingIndicator(style = resolved, reduceMotion = reduceMotion, compact = true)
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            FilterChip(
                selected = selected == null,
                onClick = { onSelected(null) },
                label = { Text(tr("Use global")) },
                leadingIcon = if (selected == null) ({ Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }) else null
            )
            LoadingStyle.entries.forEach { style ->
                FilterChip(
                    selected = selected == style,
                    onClick = { onSelected(style) },
                    label = { Text(style.displayName) },
                    leadingIcon = if (selected == style) ({ Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }) else null
                )
            }
        }
    }
}

private val LoadingLocation.displayName: String get() = when (this) {
    LoadingLocation.Home -> "Home"
    LoadingLocation.Explore -> "Explore & Search"
    LoadingLocation.Repositories -> "Repositories"
    LoadingLocation.Builds -> "Builds"
    LoadingLocation.Downloads -> "Downloads & App updates"
    LoadingLocation.Profile -> "Profile"
    LoadingLocation.Repository -> "Repository, Issues & Pull Requests"
    LoadingLocation.Account -> "Account"
    LoadingLocation.Notifications -> "Notifications"
    LoadingLocation.Settings -> "Settings"
    LoadingLocation.Login -> "Login"
    LoadingLocation.Setup -> "Setup"
}

private val LoadingStyle.displayName: String get() = when (this) { LoadingStyle.Spinner -> "Spinner"; LoadingStyle.Linear -> "Linear"; LoadingStyle.Pulse -> "Pulse"; LoadingStyle.Skeleton -> "Skeleton"; LoadingStyle.Liquid -> "Liquid"; LoadingStyle.Orbit -> "Orbit"; LoadingStyle.Shimmer -> "Shimmer"; LoadingStyle.Morph -> "Morph"; LoadingStyle.RockRing -> "Rock Ring"; LoadingStyle.AuroraWave -> "Aurora wave"; LoadingStyle.CometTrail -> "Comet trail"; LoadingStyle.Ripple -> "Ripple"; LoadingStyle.Helix -> "Helix"; LoadingStyle.Prism -> "Prism"; LoadingStyle.SignatureDots -> "Signature dots"; LoadingStyle.WaveRing -> "Wave ring"; LoadingStyle.FinishRing -> "Finish ring"; LoadingStyle.LeapfrogDots -> "Leapfrog dots"; LoadingStyle.InchwormBar -> "Inchworm bar"; LoadingStyle.SkeletonReveal -> "Skeleton reveal" }
private val AnimationStyle.displayName: String get() = when (this) { AnimationStyle.Liquid -> "Liquid"; AnimationStyle.Spring -> "Spring"; AnimationStyle.Cinematic -> "Cinematic"; AnimationStyle.Magnetic -> "Magnetic"; AnimationStyle.RockFlow -> "Rock Flow" }
private val ThemeStyle.displayName: String get() = when (this) { ThemeStyle.Clean -> "Material 3 Expressive"; ThemeStyle.RockSignature -> "iPhone style"; ThemeStyle.LiquidGlass -> "Liquid Glass"; ThemeStyle.LiquidGlassBeta -> "Liquid Glass (Beta)"; ThemeStyle.Studio -> "Studio"; ThemeStyle.Midnight -> "Midnight"; ThemeStyle.Aurora -> "Aurora"; ThemeStyle.HighContrast -> "High contrast"; ThemeStyle.Obsidian -> "Obsidian"; ThemeStyle.Nebula -> "Nebula"; ThemeStyle.SolarFlare -> "Solar flare"; ThemeStyle.OceanDepth -> "Ocean depth"; ThemeStyle.Sakura -> "Sakura"; ThemeStyle.RoyalGold -> "Royal gold"; ThemeStyle.EmeraldForest -> "Emerald forest"; ThemeStyle.CrimsonNoir -> "Crimson noir"; ThemeStyle.ArcticIce -> "Arctic ice"; ThemeStyle.SunsetDune -> "Sunset dune"; ThemeStyle.ElectricLime -> "Electric lime"; ThemeStyle.Monochrome -> "Monochrome"; ThemeStyle.GitHub -> "GitHub" }
private val AppFontFamily.displayName: String get() = when (this) { AppFontFamily.SystemSans -> "System sans"; AppFontFamily.Serif -> "Serif"; AppFontFamily.Monospace -> "Monospace"; AppFontFamily.Inter -> "Inter"; AppFontFamily.Poppins -> "Poppins"; AppFontFamily.SpaceGrotesk -> "Space Grotesk"; AppFontFamily.PlayfairDisplay -> "Playfair Display"; AppFontFamily.JetBrainsMono -> "JetBrains Mono" }
private val NavigationBarStyle.displayName: String get() = when (this) { NavigationBarStyle.Signature -> "Signature"; NavigationBarStyle.Premium -> "Premium"; NavigationBarStyle.Classic -> "Classic"; NavigationBarStyle.Compact -> "Compact"; NavigationBarStyle.IconOnly -> "Icon only"; NavigationBarStyle.GlassDock -> "Glass Dock"; NavigationBarStyle.NeonGlow -> "Neon Glow"; NavigationBarStyle.PillLabel -> "Pill Label"; NavigationBarStyle.DotIndicator -> "Dot Indicator"; NavigationBarStyle.GradientBar -> "Gradient Bar" }
private val AccentColor.displayName: String get() = when (this) { AccentColor.DefaultGitHubRock -> "Default GitHub Rock"; AccentColor.Red -> "Red"; AccentColor.Orange -> "Orange"; AccentColor.Yellow -> "Yellow"; AccentColor.Green -> "Green"; AccentColor.Teal -> "Teal"; AccentColor.Cyan -> "Cyan"; AccentColor.Blue -> "Blue"; AccentColor.Indigo -> "Indigo"; AccentColor.Purple -> "Purple"; AccentColor.Pink -> "Pink"; AccentColor.Custom -> "Custom"; AccentColor.Violet -> "Violet"; AccentColor.Emerald -> "Emerald"; AccentColor.Rose -> "Rose"; AccentColor.Coral -> "Coral"; AccentColor.Amber -> "Amber" }
private val AccentColor.previewColor: Color get() = when (this) { AccentColor.DefaultGitHubRock -> Color(0xFF52D3DC); AccentColor.Red -> Color(0xFFFF4D4D); AccentColor.Orange -> Color(0xFFFFA657); AccentColor.Yellow -> Color(0xFFF2CC60); AccentColor.Green -> Color(0xFF56D364); AccentColor.Teal -> Color(0xFF5DD6C7); AccentColor.Cyan -> Color(0xFF52D3DC); AccentColor.Blue -> Color(0xFF79B8FF); AccentColor.Indigo -> Color(0xFFB7A1FF); AccentColor.Purple -> Color(0xFFD0A8FF); AccentColor.Pink -> Color(0xFFFF9BC1); AccentColor.Custom -> Color(0xFF52D3DC); AccentColor.Violet -> Color(0xFFBC8CFF); AccentColor.Emerald -> Color(0xFF56D364); AccentColor.Rose -> Color(0xFFFF8FB3); AccentColor.Coral -> Color(0xFFFF9B8F); AccentColor.Amber -> Color(0xFFF2CC60) }

private val DisplayBackgroundStyle.displayName: String get() = when (this) { DisplayBackgroundStyle.Auto -> "Auto"; DisplayBackgroundStyle.Glow -> "Glow"; DisplayBackgroundStyle.Gradient -> "Gradient"; DisplayBackgroundStyle.Plain -> "Plain"; DisplayBackgroundStyle.GlassCanvas -> "Glass canvas" }


/** Lets the user choose where completed downloads are exported (Komi-style download location). */
@Composable
private fun DownloadFolderCard(folderUri: String?, saveToPublicFolder: Boolean, onFolderUri: (String?) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val grantFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    // Release a replaced/cleared folder's persisted grant so grants do not accumulate (Android caps them per app).
    val releaseGrant: (String) -> Unit = { old ->
        runCatching { context.contentResolver.releasePersistableUriPermission(android.net.Uri.parse(old), grantFlags) }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, grantFlags) }
            folderUri?.takeIf { it.isNotBlank() && it != uri.toString() }?.let(releaseGrant)
            onFolderUri(uri.toString())
        }
    }
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
            Text(tr("Download location"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                when {
                    !folderUri.isNullOrBlank() -> tr("Completed downloads are exported to your chosen folder.")
                    saveToPublicFolder -> tr("Completed downloads are exported to Download/GitHubRock. Choose a folder to save them somewhere else.")
                    else -> tr("Completed downloads are not exported. Choose a folder to export them.")
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                Button(onClick = { picker.launch(null) }) { Text(tr("Choose folder")) }
                if (!folderUri.isNullOrBlank()) {
                    OutlinedButton(onClick = { releaseGrant(folderUri); onFolderUri(null) }) { Text(tr("Use default")) }
                }
            }
        }
    }
}

@Composable
private fun BackgroundImageCard(
    state: AppearancePreferences,
    onPick: (Uri) -> Unit,
    onRemove: () -> Unit,
    onDim: (Float) -> Unit,
    onBlur: (Float) -> Unit,
    onFit: (BackgroundImageFit) -> Unit,
    onPosition: (BackgroundImagePosition) -> Unit
) {
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onPick) }
    val preview by produceState<ImageBitmap?>(initialValue = null, state.backgroundImagePath) {
        value = state.backgroundImagePath?.let { path ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(path)
                    if (!file.isFile) return@runCatching null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 720) sample *= 2
                    BitmapFactory.decodeFile(
                        file.absolutePath,
                        BitmapFactory.Options().apply { inSampleSize = sample }
                    )?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Text(tr("Background image"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                tr("Choose a photo from your gallery. A smaller private copy is saved, so no broad storage permission is needed."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            preview?.let { bitmap ->
                Image(
                    bitmap = bitmap,
                    contentDescription = tr("Background image preview"),
                    modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(RockRadius.md)),
                    contentScale = if (state.backgroundImageFit == BackgroundImageFit.Crop) {
                        ContentScale.Crop
                    } else {
                        ContentScale.Fit
                    }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                Button(onClick = {
                    picker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Spacer(Modifier.width(RockSpacing.xxs))
                    Text(tr(if (state.backgroundImagePath == null) "Choose from gallery" else "Change image"))
                }
                if (state.backgroundImagePath != null) {
                    OutlinedButton(onClick = onRemove) { Text(tr("Remove")) }
                }
            }
            if (state.backgroundImagePath != null) {
                Text(tr("Dim for readability") + " ${(state.backgroundImageDim * 100).toInt()}%")
                Slider(
                    value = state.backgroundImageDim,
                    onValueChange = onDim,
                    valueRange = 0f..0.85f
                )
                Text(tr("Image blur") + " ${state.backgroundImageBlur.toInt()} dp")
                Slider(
                    value = state.backgroundImageBlur,
                    onValueChange = onBlur,
                    valueRange = 0f..24f
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                    BackgroundImageFit.entries.forEach { fit ->
                        FilterChip(
                            selected = state.backgroundImageFit == fit,
                            onClick = { onFit(fit) },
                            label = { Text(tr(fit.name)) }
                        )
                    }
                    BackgroundImagePosition.entries.forEach { position ->
                        FilterChip(
                            selected = state.backgroundImagePosition == position,
                            onClick = { onPosition(position) },
                            label = { Text(tr(position.name)) }
                        )
                    }
                }
            }
        }
    }
}
