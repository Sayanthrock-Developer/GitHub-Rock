package com.sayanthrock.githubrock.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sayanthrock.githubrock.R
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.settings.AppearancePreferences
import com.sayanthrock.githubrock.data.settings.NavigationBarStyle
import com.sayanthrock.githubrock.data.settings.RockSurfaceStyle
import com.sayanthrock.githubrock.data.settings.ThemeMode
import com.sayanthrock.githubrock.data.settings.ThemeStyle
import com.sayanthrock.githubrock.notifications.NotificationPermission
import com.sayanthrock.githubrock.ui.DeviceAuthState
import com.sayanthrock.githubrock.ui.components.ExpressiveActionButton
import com.sayanthrock.githubrock.ui.components.ExpressiveButtonVariant
import com.sayanthrock.githubrock.ui.components.ExpressiveInlinePillButton
import com.sayanthrock.githubrock.ui.components.ExpressiveLayer
import com.sayanthrock.githubrock.ui.components.ExpressiveLayerTray
import com.sayanthrock.githubrock.ui.components.ExpressiveLayoutScale
import com.sayanthrock.githubrock.ui.components.ExpressivePopIcon
import com.sayanthrock.githubrock.ui.components.ExpressiveSegmentedRow
import com.sayanthrock.githubrock.ui.components.ExpressiveWaveEntrance
import com.sayanthrock.githubrock.ui.components.expressiveLayerBorder
import com.sayanthrock.githubrock.ui.components.expressiveOrbitRim
import com.sayanthrock.githubrock.ui.components.pressNudgeX
import com.sayanthrock.githubrock.ui.components.rememberExpressiveAmbientEnabled
import com.sayanthrock.githubrock.ui.components.rememberExpressiveLayoutScale
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import com.sayanthrock.githubrock.ui.motion.LocalRockMotion
import com.sayanthrock.githubrock.ui.motion.RockMotion
import com.sayanthrock.githubrock.ui.theme.RockElevation
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.RockSurfaceRole
import com.sayanthrock.githubrock.ui.theme.rockSurfaceColor
import kotlinx.coroutines.launch

/** Setup steps kept as pure logic for existing tests and callers. */
enum class SetupStep { Welcome, Connect, Appearance, Permissions, Complete }

fun setupStepAt(index: Int): SetupStep =
    SetupStep.entries[index.coerceIn(0, SetupStep.entries.lastIndex)]

fun setupNextIndex(index: Int): Int = (index + 1).coerceAtMost(SetupStep.entries.lastIndex)

fun setupPreviousIndex(index: Int): Int = (index - 1).coerceAtLeast(0)

/** Setup navigation choices mapped onto the real persisted navigation styles. */
enum class SetupNavigationChoice(val label: String, val style: NavigationBarStyle) {
    Signature("Signature", NavigationBarStyle.Signature),
    Premium("Premium", NavigationBarStyle.Premium),
    Classic("Classic", NavigationBarStyle.Classic),
    Compact("Compact", NavigationBarStyle.Compact),
    IconOnly("Icon only", NavigationBarStyle.IconOnly),
    GlassDock("Glass Dock", NavigationBarStyle.GlassDock),
    NeonGlow("Neon Glow", NavigationBarStyle.NeonGlow),
    PillLabel("Pill Label", NavigationBarStyle.PillLabel),
    DotIndicator("Dot Indicator", NavigationBarStyle.DotIndicator),
    GradientBar("Gradient Bar", NavigationBarStyle.GradientBar)
}

fun setupNavigationChoiceFor(style: NavigationBarStyle): SetupNavigationChoice =
    SetupNavigationChoice.entries.firstOrNull { it.style == style }
        ?: SetupNavigationChoice.GlassDock

/** True when the setup palette should use the dark colours. */
fun setupUsesDarkPalette(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
    ThemeMode.System -> systemDark
}

private enum class SetupThemeChoice(val label: String, val description: String) {
    System("System Default", "Follows your device appearance"),
    Light("Light", "Bright neutral surface palette"),
    Dark("Dark", "Layered dark surfaces for low light"),
    Amoled("AMOLED", "True black background for OLED screens")
}

private enum class SetupSheetKind {
    Theme, DesignStyle, SurfaceStyle
}

private data class SheetOption(
    val label: String,
    val description: String
)

private data class SheetPayload(
    val title: String,
    val subtitle: String,
    val options: List<SheetOption>,
    val selected: String
)

/**
 * Full-screen Material 3 Expressive (2027) animation-first setup studio.
 *
 * Features an orbit-rim GitHub logo mark with tap-to-spin, fluid wave
 * entrances, animated value-chip swaps, animated permission transitions,
 * concentric 5-level tonal layering and spring click-burst controls — fixed
 * full-screen with zero main-screen scroll.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumSetupScreen(
    appearance: AppearancePreferences,
    onThemeMode: (ThemeMode) -> Unit,
    onThemeStyle: (ThemeStyle) -> Unit,
    onTrueBlack: (Boolean) -> Unit,
    onSetupComplete: () -> Unit,
    auth: DeviceAuthState = DeviceAuthState(),
    connected: Boolean = false,
    profileLogin: String? = null,
    loginConfigured: Boolean = true,
    authLoading: Boolean = false,
    onConnectGitHub: () -> Unit = {},
    onCancelConnect: () -> Unit = {},
    onCheckAuthorization: () -> Unit = {},
    onOpenGitHubUrl: (String) -> Unit = {},
    onSurfaceStyle: (RockSurfaceStyle) -> Unit = {},
    onNavigationStyle: (NavigationBarStyle) -> Unit = {}
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val dark = setupUsesDarkPalette(appearance.themeMode, isSystemInDarkTheme())
    val trueBlack = appearance.trueBlack && dark
    val isAmoled = colors.background == Color.Black
    val ambient = rememberExpressiveAmbientEnabled()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    var notificationGranted by remember {
        mutableStateOf(NotificationPermission.canPost(context))
    }
    var notificationDeniedInSession by rememberSaveable { mutableStateOf(false) }
    var canInstallPackages by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                context.packageManager.canRequestPackageInstalls()
        )
    }
    var activeSheet by remember { mutableStateOf<SetupSheetKind?>(null) }

    // Playful tap-to-spin logo mark
    val logoSpin = remember { Animatable(0f) }
    val logoInteraction = remember { MutableInteractionSource() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationGranted = NotificationPermission.canPost(context)
        canInstallPackages =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                context.packageManager.canRequestPackageInstalls()
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) notificationDeniedInSession = true
        notificationGranted = NotificationPermission.canPost(context)
    }
    val notificationAction = NotificationPermission.decideAction(
        state = NotificationPermission.state(context),
        deniedInSession = notificationDeniedInSession,
        showRationale = NotificationPermission.showRationale(context)
    )

    val themeChoice = when {
        appearance.themeMode == ThemeMode.System -> SetupThemeChoice.System
        appearance.themeMode == ThemeMode.Light -> SetupThemeChoice.Light
        trueBlack -> SetupThemeChoice.Amoled
        else -> SetupThemeChoice.Dark
    }
    val designChoices = listOf(
        Triple("Material 3 Expressive", ThemeStyle.Clean, "Google Material 3 Expressive design"),
        Triple("Liquid Glass", ThemeStyle.LiquidGlass, "Translucent glass layers over soft glow"),
        Triple("Signature", ThemeStyle.RockSignature, "High-contrast surfaces and crisp accents")
    )
    val designLabel = designChoices.firstOrNull { it.second == appearance.themeStyle }?.first
        ?: appearance.themeStyle.name

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        val fontScale = LocalDensity.current.fontScale
        val scale = remember(maxWidth, maxHeight, fontScale) {
            rememberExpressiveLayoutScale(maxWidth, maxHeight, fontScale)
        }
        val headerBadgeSize = if (scale.compactHeight) 40.dp else 46.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = scale.contentMaxWidth)
                .align(Alignment.TopCenter)
                .padding(horizontal = scale.gutter, vertical = scale.verticalPad),
            verticalArrangement = Arrangement.spacedBy(scale.sectionGap)
        ) {
            // Layer 3 orbit-rim GitHub logo mark + untruncated header
            ExpressiveWaveEntrance(index = 0, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(headerBadgeSize)
                            .then(
                                if (scale.compactHeight || isAmoled) Modifier else Modifier.expressiveOrbitRim(
                                    primary = colors.primary,
                                    tertiary = colors.tertiary,
                                    cornerRadius = RockRadius.md,
                                    enabled = true
                                )
                            )
                            .clickable(
                                interactionSource = logoInteraction,
                                indication = null
                            ) {
                                runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                if (ambient) {
                                    scope.launch {
                                        logoSpin.snapTo(0f)
                                        logoSpin.animateTo(360f, spring(dampingRatio = 0.56f, stiffness = 250f))
                                    }
                                }
                            },
                        shape = RoundedCornerShape(RockRadius.md),
                        color = colors.primaryContainer,
                        border = expressiveLayerBorder(ExpressiveLayer.Elevated, highlighted = true),
                        shadowElevation = if (isAmoled || scale.compactHeight) RockElevation.flat else RockElevation.raised
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_github_mark),
                                contentDescription = tr("GitHub Rock logo"),
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier
                                    .size(if (scale.compactHeight) 22.dp else 26.dp)
                                    .graphicsLayer { rotationZ = logoSpin.value }
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            tr("Set up GitHub Rock"),
                            style = when {
                                scale.compactHeight || scale.narrow -> MaterialTheme.typography.titleLarge
                                scale.spacious -> MaterialTheme.typography.headlineLarge
                                else -> MaterialTheme.typography.headlineMedium
                            },
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            tr("Everything on one screen. Nothing is required."),
                            style = if (scale.compactHeight) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = if (scale.compactHeight) 1 else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // Layer 1 tray -> Layer 2 interactive Appearance rows
            ExpressiveWaveEntrance(index = 1, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(if (scale.compactHeight) 4.dp else 6.dp)
                ) {
                    SetupSectionLabel(tr("Appearance"))
                    ExpressiveLayerTray(padding = scale.trayPadding) {
                        Column(verticalArrangement = Arrangement.spacedBy(scale.groupItemGap)) {
                            SetupSelectorRow(
                                index = 0,
                                count = 3,
                                icon = RockIcon.Palette.vector(),
                                label = tr("Theme"),
                                value = themeChoice.label,
                                scale = scale,
                                onClick = { activeSheet = SetupSheetKind.Theme }
                            )
                            SetupSelectorRow(
                                index = 1,
                                count = 3,
                                icon = RockIcon.AutoAwesome.vector(),
                                label = tr("Design style"),
                                value = designLabel,
                                scale = scale,
                                onClick = { activeSheet = SetupSheetKind.DesignStyle }
                            )
                            SetupSelectorRow(
                                index = 2,
                                count = 3,
                                icon = RockIcon.Tune.vector(),
                                label = tr("Surface style"),
                                value = appearance.surfaceStyle.name,
                                scale = scale,
                                onClick = { activeSheet = SetupSheetKind.SurfaceStyle }
                            )
                        }
                    }
                }
            }

            // Layer 1 tray -> Layer 2 Permissions rows with animated status swaps
            ExpressiveWaveEntrance(index = 2, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(if (scale.compactHeight) 4.dp else 6.dp)
                ) {
                    SetupSectionLabel(tr("Permissions"))
                    ExpressiveLayerTray(padding = scale.trayPadding) {
                        Column(verticalArrangement = Arrangement.spacedBy(scale.groupItemGap)) {
                            SetupPermissionRow(
                                index = 0,
                                count = 2,
                                icon = RockIcon.Notifications.vector(),
                                label = tr("Notifications"),
                                value = if (notificationGranted) tr("Allowed") else tr("Optional"),
                                granted = notificationGranted,
                                actionLabel = if (
                                    notificationAction == NotificationPermission.Action.OPEN_SETTINGS
                                ) tr("Open settings") else tr("Allow"),
                                scale = scale,
                                onAction = {
                                    when (notificationAction) {
                                        NotificationPermission.Action.REQUEST_PERMISSION ->
                                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        NotificationPermission.Action.OPEN_SETTINGS ->
                                            NotificationPermission.openSettings(context)
                                        NotificationPermission.Action.NONE ->
                                            notificationGranted = NotificationPermission.canPost(context)
                                    }
                                }
                            )
                            SetupPermissionRow(
                                index = 1,
                                count = 2,
                                icon = RockIcon.InstallMobile.vector(),
                                label = tr("Install downloaded apps"),
                                value = if (canInstallPackages) tr("Allowed") else tr("Optional"),
                                granted = canInstallPackages,
                                actionLabel = tr("Set up"),
                                scale = scale,
                                onAction = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        if (runCatching {
                                                context.startActivity(
                                                    Intent(
                                                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                        Uri.parse("package:${context.packageName}")
                                                    )
                                                )
                                            }.isFailure
                                        ) {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(
                                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                        Uri.fromParts("package", context.packageName, null)
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Bottom action dock with shimmer + shockwave + pill-to-squircle morph
            ExpressiveWaveEntrance(index = 3, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    ExpressiveActionButton(
                        onClick = onSetupComplete,
                        variant = ExpressiveButtonVariant.Primary,
                        minHeight = scale.primaryButtonHeight,
                        description = "Enter GitHub Rock",
                        modifier = Modifier.fillMaxWidth()
                    ) { iconNudge ->
                        Text(
                            tr("Enter GitHub Rock"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Spacer(Modifier.width(RockSpacing.xs))
                        Icon(
                            RockIcon.ArrowForward.vector(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(18.dp)
                                .pressNudgeX(iconNudge)
                        )
                    }
                    if (!scale.compactHeight) {
                        Text(
                            tr("You can change everything later in Settings."),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    // Layer 4 overlay modal bottom sheet with staggered animated options.
    activeSheet?.let { kind ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val payload = when (kind) {
            SetupSheetKind.Theme -> SheetPayload(
                title = tr("Theme"),
                subtitle = tr("Choose light, dark, AMOLED, or follow the system."),
                options = SetupThemeChoice.entries.map { SheetOption(it.label, it.description) },
                selected = themeChoice.label
            )
            SetupSheetKind.DesignStyle -> SheetPayload(
                title = tr("Design style"),
                subtitle = tr("Pick the visual character for surfaces across the app."),
                options = designChoices.map { SheetOption(it.first, it.third) },
                selected = designLabel
            )
            SetupSheetKind.SurfaceStyle -> SheetPayload(
                title = tr("Surface style"),
                subtitle = tr("Adjust how cards and controls separate from the background."),
                options = RockSurfaceStyle.entries.map { style ->
                    SheetOption(style.name, surfaceStyleDescription(style))
                },
                selected = appearance.surfaceStyle.name
            )
        }

        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            sheetState = sheetState,
            containerColor = colors.surfaceContainerLow.copy(alpha = 1f),
            tonalElevation = RockElevation.overlay,
            shape = RoundedCornerShape(topStart = RockRadius.xl, topEnd = RockRadius.xl)
        ) {
            SetupOptionSheetContent(
                title = payload.title,
                subtitle = payload.subtitle,
                options = payload.options,
                selectedLabel = payload.selected,
                onSelect = { label ->
                    when (kind) {
                        SetupSheetKind.Theme -> {
                            when (SetupThemeChoice.entries.firstOrNull { it.label == label }) {
                                SetupThemeChoice.System -> { onThemeMode(ThemeMode.System); onTrueBlack(false) }
                                SetupThemeChoice.Light -> { onThemeMode(ThemeMode.Light); onTrueBlack(false) }
                                SetupThemeChoice.Dark -> { onThemeMode(ThemeMode.Dark); onTrueBlack(false) }
                                SetupThemeChoice.Amoled -> { onThemeMode(ThemeMode.Dark); onTrueBlack(true) }
                                null -> Unit
                            }
                        }
                        SetupSheetKind.DesignStyle -> {
                            designChoices.firstOrNull { it.first == label }?.let { onThemeStyle(it.second) }
                        }
                        SetupSheetKind.SurfaceStyle -> {
                            RockSurfaceStyle.entries.firstOrNull { it.name == label }?.let(onSurfaceStyle)
                        }
                    }
                    activeSheet = null
                }
            )
        }
    }
}

private fun surfaceStyleDescription(style: RockSurfaceStyle): String = when (style) {
    RockSurfaceStyle.Solid -> "Crisp opaque surfaces with sharp contrast"
    RockSurfaceStyle.Soft -> "Subtle tonal separation and soft depth"
    RockSurfaceStyle.Glass -> "Translucent layered glass surfaces"
    RockSurfaceStyle.Frosted -> "Denser frosted glass with stronger edges"
    RockSurfaceStyle.Adaptive -> "Soft in dark mode, solid in light mode"
}

@Composable
private fun SetupSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.9.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = RockSpacing.xs)
    )
}

@Composable
private fun SetupSelectorRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    label: String,
    value: String,
    scale: ExpressiveLayoutScale,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ExpressiveSegmentedRow(
        index = index,
        count = count,
        onClick = onClick,
        description = "$label: $value",
        minHeight = scale.rowMinHeight,
        contentPadding = PaddingValues(
            horizontal = if (scale.narrow) RockSpacing.sm else RockSpacing.md,
            vertical = RockSpacing.xs
        )
    ) { trailingNudge ->
        Surface(
            modifier = Modifier.size(scale.iconWellSize),
            shape = RoundedCornerShape(RockRadius.sm),
            color = rockSurfaceColor(RockSurfaceRole.Elevated)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = RoundedCornerShape(RockRadius.pill),
            color = rockSurfaceColor(RockSurfaceRole.Elevated),
            border = expressiveLayerBorder(ExpressiveLayer.Elevated)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                AnimatedContent(
                    targetState = value,
                    transitionSpec = {
                        (slideInVertically(spring(dampingRatio = 0.72f, stiffness = 420f)) { it / 2 } + fadeIn()) togetherWith
                            (slideOutVertically(tween(110)) { -it / 2 } + fadeOut())
                    },
                    label = "selectorValueSwap"
                ) { currentValue ->
                    Text(
                        currentValue,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    RockIcon.ChevronRight.vector(),
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier
                        .size(15.dp)
                        .pressNudgeX(trailingNudge)
                )
            }
        }
    }
}

@Composable
private fun SetupPermissionRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    label: String,
    value: String,
    granted: Boolean,
    actionLabel: String,
    scale: ExpressiveLayoutScale,
    onAction: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val motion = LocalRockMotion.current
    val restTop = if (count <= 1 || index == 0) RockRadius.lg else RockRadius.xs
    val restBottom = if (count <= 1 || index == count - 1) RockRadius.lg else RockRadius.xs
    val shape = RoundedCornerShape(
        topStart = restTop,
        topEnd = restTop,
        bottomStart = restBottom,
        bottomEnd = restBottom
    )
    val badgeBg by animateColorAsState(
        targetValue = if (granted) colors.primaryContainer else rockSurfaceColor(RockSurfaceRole.Elevated),
        animationSpec = RockMotion.content(motion),
        label = "permIconBg"
    )
    val badgeTint by animateColorAsState(
        targetValue = if (granted) colors.onPrimaryContainer else colors.onSurfaceVariant,
        animationSpec = RockMotion.content(motion),
        label = "permIconTint"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = scale.rowMinHeight + if (scale.compactHeight) 0.dp else 4.dp),
        shape = shape,
        color = rockSurfaceColor(RockSurfaceRole.Interactive),
        border = expressiveLayerBorder(ExpressiveLayer.Item, highlighted = granted)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (scale.narrow) RockSpacing.sm else RockSpacing.md,
                    vertical = RockSpacing.xs
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Surface(
                modifier = Modifier.size(scale.iconWellSize),
                shape = RoundedCornerShape(RockRadius.sm),
                color = badgeBg
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ExpressivePopIcon(key = granted) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = badgeTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    value,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (granted) colors.primary else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AnimatedContent(
                targetState = granted,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = 0.56f, stiffness = 420f), initialScale = 0.72f) + fadeIn()) togetherWith
                        (scaleOut(tween(110), targetScale = 0.78f) + fadeOut())
                },
                label = "permBadgeSwap"
            ) { isGranted ->
                if (isGranted) {
                    Surface(
                        shape = RoundedCornerShape(RockRadius.pill),
                        color = colors.primaryContainer,
                        border = expressiveLayerBorder(ExpressiveLayer.Elevated, highlighted = true)
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = RockSpacing.sm,
                                vertical = RockSpacing.xxs + 2.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                RockIcon.Check.vector(selected = true),
                                contentDescription = tr("Allowed"),
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                tr("Allowed"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onPrimaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                } else {
                    ExpressiveInlinePillButton(
                        text = actionLabel,
                        onClick = onAction,
                        highlighted = true,
                        description = "$actionLabel: $label"
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupOptionSheetContent(
    title: String,
    subtitle: String,
    options: List<SheetOption>,
    selectedLabel: String,
    onSelect: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = RockSpacing.screen)
            .padding(bottom = RockSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
        ExpressiveLayerTray(padding = RockSpacing.xxs) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                options.forEachIndexed { index, option ->
                    val isSelected = option.label == selectedLabel
                    ExpressiveWaveEntrance(index = index.coerceAtMost(5), modifier = Modifier.fillMaxWidth()) {
                        ExpressiveSegmentedRow(
                            index = index,
                            count = options.size,
                            onClick = { onSelect(option.label) },
                            selectedItem = isSelected,
                            role = Role.RadioButton,
                            description = option.label,
                            minHeight = 56.dp,
                            contentPadding = PaddingValues(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
                            containerColor = colors.surfaceContainerHigh
                        ) { _ ->
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    option.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    option.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSelected) {
                                        colors.onPrimaryContainer.copy(alpha = 0.85f)
                                    } else {
                                        colors.onSurfaceVariant
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isSelected) {
                                ExpressivePopIcon(key = option.label) {
                                    Icon(
                                        RockIcon.Check.vector(selected = true),
                                        contentDescription = tr("Selected"),
                                        tint = colors.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
