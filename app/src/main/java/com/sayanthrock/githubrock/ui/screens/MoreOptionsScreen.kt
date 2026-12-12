package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.data.settings.ThemeStyle
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.theme.RockSpacing

/** Feature areas shown in More options, in display order. */
enum class MoreOptionGroup(val title: String) {
    Design("Design style"),
    Appearance("Appearance"),
    BuildsActions("Builds & Actions"),
    DownloadsNotifications("Downloads & notifications"),
    AllFeatures("All features")
}

/**
 * More options: every selectable feature setting in one place.
 * Each toggle/chip writes to the same persisted preferences used by the
 * existing settings screens, and shortcut rows open the full existing
 * screens, so nothing here is a placeholder.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MoreOptionsScreen(
    onBack: () -> Unit,
    onOpenAppearance: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenAccounts: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    appearanceViewModel: AppearanceViewModel = hiltViewModel(),
    notificationSettingsViewModel: NotificationSettingsViewModel = hiltViewModel()
) {
    val appearance by appearanceViewModel.state.collectAsStateWithLifecycle()
    val downloadsWifiOnly by appearanceViewModel.downloadsWifiOnly.collectAsStateWithLifecycle()
    val downloadsSaveToPublicFolder by appearanceViewModel.downloadsSaveToPublicFolder.collectAsStateWithLifecycle()
    val deleteApkAfterInstall by appearanceViewModel.deleteApkAfterInstall.collectAsStateWithLifecycle()
    val pendingUpdatesBadge by appearanceViewModel.pendingUpdatesBadge.collectAsStateWithLifecycle()
    val appNotificationsEnabled by notificationSettingsViewModel.enabled.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(tr("More options"), fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), tr("Back")) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(
                start = RockSpacing.screen,
                top = RockSpacing.sm,
                end = RockSpacing.screen,
                bottom = RockSpacing.xxl + RockSpacing.xxs
            ),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.md)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Box(
                        Modifier.background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = .85f),
                                    MaterialTheme.colorScheme.surfaceContainerLow,
                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = .65f)
                                )
                            )
                        )
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(RockSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                            ) {
                                Surface(
                                    Modifier.size(48.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = .16f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            RockIcon.Tune.vector(selected = true),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(tr("MORE OPTIONS"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Text(tr("All features, selectable"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                tr("Full iPhone-style design: clean grouped lists, rounded cards, large titles and rounded icons across the whole app. Every setting below is saved and applied."),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (appearance.themeStyle != ThemeStyle.RockSignature) {
                                Button(onClick = { appearanceViewModel.setThemeStyle(ThemeStyle.RockSignature) }) {
                                    Text(tr("Apply iPhone style"))
                                }
                            } else {
                                Text(tr("iPhone style is active"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            item { MoreOptionGroupHeader(MoreOptionGroup.Design) }
            item {
                MoreOptionCard {
                    Text(tr("Complete surface system for the whole app"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                    ) {
                        ThemeStyle.entries.forEach { style ->
                            FilterChip(
                                selected = appearance.themeStyle == style,
                                onClick = { appearanceViewModel.setThemeStyle(style) },
                                label = { Text(tr(style.moreOptionsLabel)) }
                            )
                        }
                    }
                }
            }

            item { MoreOptionGroupHeader(MoreOptionGroup.Appearance) }
            item {
                MoreOptionCard {
                    MoreOptionSwitch("True black", "Pure black background in dark mode", appearance.trueBlack, appearanceViewModel::setTrueBlack)
                    MoreOptionSwitch("Dynamic colour", "Use system dynamic accent colours", appearance.dynamicColor, appearanceViewModel::setDynamicColor)
                    MoreOptionSwitch("Show images", "Load avatars and repository artwork", appearance.showImages, appearanceViewModel::setShowImages)
                    MoreOptionSwitch("Animated glow", "Subtle animated background glow", appearance.glowAnimated, appearanceViewModel::setGlowAnimated)
                    MoreOptionSwitch("Reduce motion", "Calmer animations across the app", appearance.reduceMotion, appearanceViewModel::setReduceMotion)
                    MoreOptionSwitch("Compact cards", "Reduce spacing in cards", appearance.compactCards, appearanceViewModel::setCompactCards)
                }
            }

            item { MoreOptionGroupHeader(MoreOptionGroup.BuildsActions) }
            item {
                MoreOptionCard {
                    MoreOptionSwitch("Workflow preview", "Show workflow source and health information", appearance.workflowPreview, appearanceViewModel::setWorkflowPreview)
                    MoreOptionSwitch("Job & step details", "Show jobs and expandable step information", appearance.workflowStepDetails, appearanceViewModel::setWorkflowStepDetails)
                    MoreOptionSwitch("Status colors", "Use success, failure, and running status accents", appearance.statusColors, appearanceViewModel::setStatusColors)
                    MoreOptionSwitch("Actions controls", "Allow refresh, dispatch, cancel, and re-run controls", appearance.actionsControls, appearanceViewModel::setActionsControls)
                    MoreOptionSwitch("Repository manager", "Allow changing the active Builds repository", appearance.repositoryManager, appearanceViewModel::setRepositoryManager)
                    MoreOptionSwitch("File tools", "Enable workflow file copy and creation tools", appearance.fileTools, appearanceViewModel::setFileTools)
                }
            }

            item { MoreOptionGroupHeader(MoreOptionGroup.DownloadsNotifications) }
            item {
                MoreOptionCard {
                    MoreOptionSwitch("Downloads on Wi-Fi only", "Downloads wait for an unmetered network", downloadsWifiOnly, appearanceViewModel::setDownloadsWifiOnly)
                    MoreOptionSwitch("Save APKs to Download folder", "Also export completed APKs to Download/GitHubRock", downloadsSaveToPublicFolder, appearanceViewModel::setDownloadsSaveToPublicFolder)
                    MoreOptionSwitch("Delete APK after install", "Remove the internal APK file once installation succeeds", deleteApkAfterInstall, appearanceViewModel::setDeleteApkAfterInstall)
                    MoreOptionSwitch("Pending updates badge", "Show the number of pending app updates on the Downloads tab", pendingUpdatesBadge, appearanceViewModel::setPendingUpdatesBadge)
                    MoreOptionSwitch("App notifications", "Notify this device about new GitHub notifications", appNotificationsEnabled, notificationSettingsViewModel::setEnabled)
                }
            }

            item { MoreOptionGroupHeader(MoreOptionGroup.AllFeatures) }
            item {
                MoreOptionCard {
                    MoreOptionLink(RockIcon.Palette, "Appearance & language", "Themes, fonts, navigation, and 106 languages", onOpenAppearance)
                    MoreOptionLink(RockIcon.CloudDownload, "Downloads & app updates", "Downloaded releases, artifacts, APKs, and updates", onOpenDownloads)
                    MoreOptionLink(RockIcon.Notifications, "Notifications", "GitHub notifications and preferences", onOpenNotifications)
                    MoreOptionLink(RockIcon.AccountCircle, "Accounts", "Add, switch, and remove accounts", onOpenAccounts)
                    MoreOptionLink(RockIcon.Info, "About GitHub Rock", "Version, licenses, and open-source information", onOpenAbout)
                }
            }
        }
    }
}

@Composable
private fun MoreOptionGroupHeader(group: MoreOptionGroup) {
    Text(
        tr(group.title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = RockSpacing.xs)
    )
}

@Composable
private fun MoreOptionCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            Modifier.fillMaxWidth().padding(RockSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) { content() }
    }
}

@Composable
private fun MoreOptionSwitch(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(tr(title), fontWeight = FontWeight.SemiBold)
            Text(tr(subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun MoreOptionLink(icon: RockIcon, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = .55f)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(RockSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Surface(
                Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = .14f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon.vector(), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tr(title), fontWeight = FontWeight.SemiBold)
                Text(tr(subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(RockIcon.ChevronRight.vector(), contentDescription = tr("Open"), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
    }
}

private val ThemeStyle.moreOptionsLabel: String
    get() = when (this) {
        ThemeStyle.Clean -> "Clean"
        ThemeStyle.RockSignature -> "iPhone style"
        ThemeStyle.LiquidGlass -> "Liquid glass"
        ThemeStyle.LiquidGlassBeta -> "Liquid Glass (Beta)"
        ThemeStyle.Studio -> "Studio"
        ThemeStyle.Midnight -> "Midnight"
        ThemeStyle.Aurora -> "Aurora"
        ThemeStyle.HighContrast -> "High contrast"
        ThemeStyle.Obsidian -> "Obsidian"
        ThemeStyle.Nebula -> "Nebula"
        ThemeStyle.SolarFlare -> "Solar flare"
        ThemeStyle.OceanDepth -> "Ocean depth"
        ThemeStyle.Sakura -> "Sakura"
        ThemeStyle.RoyalGold -> "Royal gold"
        ThemeStyle.EmeraldForest -> "Emerald forest"
        ThemeStyle.CrimsonNoir -> "Crimson noir"
        ThemeStyle.ArcticIce -> "Arctic ice"
        ThemeStyle.SunsetDune -> "Sunset dune"
        ThemeStyle.ElectricLime -> "Electric lime"
    }
