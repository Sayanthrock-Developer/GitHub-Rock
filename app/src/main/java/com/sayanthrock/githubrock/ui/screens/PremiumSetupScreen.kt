package com.sayanthrock.githubrock.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.settings.AppearancePreferences
import com.sayanthrock.githubrock.data.settings.DesignPreset
import com.sayanthrock.githubrock.data.settings.LoadingStyle
import com.sayanthrock.githubrock.data.settings.NavigationBarStyle
import com.sayanthrock.githubrock.data.settings.RockSurfaceStyle
import com.sayanthrock.githubrock.data.settings.ThemeMode
import com.sayanthrock.githubrock.data.settings.ThemeStyle
import com.sayanthrock.githubrock.notifications.NotificationPermission
import com.sayanthrock.githubrock.ui.DeviceAuthState
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.theme.RockBorderWidth
import com.sayanthrock.githubrock.ui.theme.RockElevation
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.tabular
import kotlinx.coroutines.delay

/** Setup Experience steps, in order. Pure logic, unit-tested. */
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

/** True when the setup palette should use the dark surface scheme. */
fun setupUsesDarkPalette(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
    ThemeMode.System -> systemDark
}

/** One-tap theme options offered in Express Setup. Pure and unit-testable. */
data class QuickThemeOption(
    val mode: ThemeMode,
    val trueBlack: Boolean,
    val label: String
)

val quickThemeOptions: List<QuickThemeOption> = listOf(
    QuickThemeOption(ThemeMode.System, false, "System"),
    QuickThemeOption(ThemeMode.Light, false, "Light"),
    QuickThemeOption(ThemeMode.Dark, false, "Dark"),
    QuickThemeOption(ThemeMode.Dark, true, "AMOLED")
)

fun quickThemeLabel(mode: ThemeMode, trueBlack: Boolean): String = when {
    mode == ThemeMode.Dark && trueBlack -> "AMOLED"
    mode == ThemeMode.Dark -> "Dark"
    mode == ThemeMode.Light -> "Light"
    else -> "System"
}

fun nextQuickThemeOption(mode: ThemeMode, trueBlack: Boolean): QuickThemeOption {
    val currentIndex = quickThemeOptions.indexOfFirst {
        it.mode == mode && it.trueBlack == (mode == ThemeMode.Dark && trueBlack)
    }
    return quickThemeOptions[(currentIndex + 1) % quickThemeOptions.size]
}

val quickStartTabOptions: List<Pair<String, String>> = listOf(
    "home" to "Home",
    "repositories" to "Repos",
    "builds" to "Builds",
    "downloads" to "Downloads",
    "explore" to "Explore",
    "profile" to "Profile"
)

fun quickStartTabLabel(route: String): String =
    quickStartTabOptions.firstOrNull { it.first == route }?.second ?: "Home"

fun nextQuickStartTab(current: String): String {
    val currentIndex = quickStartTabOptions.indexOfFirst { it.first == current }
    return quickStartTabOptions[(currentIndex + 1) % quickStartTabOptions.size].first
}

private data class SetupPalette(
    val background: Color,
    val secondary: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val border: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val accent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val onAccent: Color
)

@Composable
private fun setupPalette(dark: Boolean, amoled: Boolean): SetupPalette {
    val scheme = MaterialTheme.colorScheme
    return SetupPalette(
        background = if (amoled && dark) Color.Black else scheme.background,
        secondary = if (amoled && dark) Color.Black else scheme.surfaceContainerLowest,
        surface = if (amoled && dark) scheme.surfaceContainerLowest else scheme.surfaceContainerLow,
        surfaceHigh = scheme.surfaceContainerHigh,
        border = scheme.outlineVariant,
        primaryText = scheme.onBackground,
        secondaryText = scheme.onSurfaceVariant,
        accent = scheme.primary,
        accentContainer = scheme.primaryContainer,
        onAccentContainer = scheme.onPrimaryContainer,
        onAccent = scheme.onPrimary
    )
}

/**
 * 2027 Express Bento Setup Experience:
 * Welcome (Quick Setup Hub) -> Connect GitHub (Device Flow, never a PAT) ->
 * Appearance Studio -> Optional Permissions -> Launchpad.
 *
 * Users can tap any step segment to jump directly, configure key options
 * right from the Welcome hub, or skip straight into the app at any time.
 * All permissions remain strictly optional and transparently disclosed for
 * Google Play compliance. Every control writes through real persisted state.
 */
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
    onNavigationStyle: (NavigationBarStyle) -> Unit = {},
    onApplyDesignPreset: (DesignPreset) -> Unit = {},
    onStartTab: (String) -> Unit = {},
    onBrowserLogin: (() -> Unit)? = null,
    browserLoginConfigured: Boolean = false,
    onGuestContinue: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var stepIndex by rememberSaveable { mutableStateOf(0) }
    val step = setupStepAt(stepIndex)
    val dark = setupUsesDarkPalette(appearance.themeMode, isSystemInDarkTheme())
    val palette = setupPalette(dark, appearance.trueBlack && dark)
    val reduceMotion = appearance.reduceMotion

    var notificationGranted by remember {
        mutableStateOf(NotificationPermission.canPost(context))
    }
    var notificationDeniedInSession by rememberSaveable { mutableStateOf(false) }
    var canInstallPackages by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()
        )
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationGranted = NotificationPermission.canPost(context)
        canInstallPackages =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()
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

    val triggerNotificationsPrompt: () -> Unit = {
        when (notificationAction) {
            NotificationPermission.Action.REQUEST_PERMISSION ->
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            NotificationPermission.Action.OPEN_SETTINGS ->
                NotificationPermission.openSettings(context)
            NotificationPermission.Action.NONE ->
                notificationGranted = NotificationPermission.canPost(context)
        }
    }

    val openInstallSettings: () -> Unit = {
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

    fun copyDeviceCode(userCode: String) {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("GitHub verification code", userCode))
        }
    }

    var copiedCode by rememberSaveable { mutableStateOf<String?>(null) }
    var manualCopyConfirmed by remember(auth.code?.deviceCode) { mutableStateOf(false) }
    var openedGitHub by remember(auth.code?.deviceCode) { mutableStateOf(false) }
    var remainingSeconds by remember(auth.code?.deviceCode, auth.code?.expiresIn) {
        mutableStateOf(auth.code?.expiresIn?.toLong()?.coerceAtLeast(0L) ?: 0L)
    }
    val userCode = auth.code?.userCode

    LaunchedEffect(userCode) {
        if (userCode != null && copiedCode != userCode) {
            copyDeviceCode(userCode)
            copiedCode = userCode
        }
    }

    LaunchedEffect(auth.code?.deviceCode, auth.code?.expiresIn) {
        val current = auth.code ?: run {
            remainingSeconds = 0L
            return@LaunchedEffect
        }
        val deadline = System.currentTimeMillis() + current.expiresIn.coerceAtLeast(0) * 1_000L
        while (true) {
            val remaining = ((deadline - System.currentTimeMillis()) / 1_000L).coerceAtLeast(0L)
            remainingSeconds = remaining
            if (remaining == 0L) break
            delay(1_000L)
        }
    }

    BackHandler(enabled = stepIndex > 0) { stepIndex = setupPreviousIndex(stepIndex) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .navigationBarsPadding()
                .padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            SetupProgressHeader(
                stepIndex = stepIndex,
                palette = palette,
                onSelectStep = { target -> stepIndex = target },
                onSkipAll = {
                    onCancelConnect()
                    onSetupComplete()
                }
            )

            Box(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .animateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.md)
                ) {
                    when (step) {
                        SetupStep.Welcome -> WelcomeExpressHubStep(
                            palette = palette,
                            appearance = appearance,
                            connected = connected,
                            profileLogin = profileLogin,
                            notificationGranted = notificationGranted,
                            onJumpToConnect = { stepIndex = SetupStep.Connect.ordinal },
                            onCycleTheme = {
                                val next = nextQuickThemeOption(appearance.themeMode, appearance.trueBlack)
                                onThemeMode(next.mode)
                                onTrueBlack(next.trueBlack)
                            },
                            onToggleNotifications = triggerNotificationsPrompt,
                            onCycleStartTab = { onStartTab(nextQuickStartTab(appearance.startTab)) },
                            onOpenPolicyUrl = onOpenGitHubUrl
                        )

                        SetupStep.Connect -> ConnectExpressStep(
                            palette = palette,
                            appearance = appearance,
                            auth = auth,
                            connected = connected,
                            profileLogin = profileLogin,
                            loginConfigured = loginConfigured,
                            authLoading = authLoading,
                            codeCopied = (userCode != null && copiedCode == userCode) || manualCopyConfirmed,
                            openedGitHub = openedGitHub,
                            remainingSeconds = remainingSeconds,
                            onConnectGitHub = onConnectGitHub,
                            onCancelConnect = onCancelConnect,
                            onCheckAuthorization = onCheckAuthorization,
                            onOpenGitHubUrl = { url ->
                                openedGitHub = true
                                onOpenGitHubUrl(url)
                            },
                            onCopyCode = {
                                userCode?.let {
                                    copyDeviceCode(it)
                                    copiedCode = it
                                    manualCopyConfirmed = true
                                }
                            },
                            onBrowserLogin = onBrowserLogin,
                            browserLoginConfigured = browserLoginConfigured,
                            onGuestContinue = onGuestContinue
                        )

                        SetupStep.Appearance -> AppearanceStudioStep(
                            palette = palette,
                            appearance = appearance,
                            onThemeMode = onThemeMode,
                            onThemeStyle = onThemeStyle,
                            onTrueBlack = onTrueBlack,
                            onSurfaceStyle = onSurfaceStyle,
                            onNavigationStyle = onNavigationStyle,
                            onApplyDesignPreset = onApplyDesignPreset,
                            onStartTab = onStartTab
                        )

                        SetupStep.Permissions -> PermissionsComplianceStep(
                            palette = palette,
                            connected = connected,
                            profileLogin = profileLogin,
                            notificationGranted = notificationGranted,
                            notificationActionLabel = if (
                                notificationAction == NotificationPermission.Action.OPEN_SETTINGS
                            ) "Open settings" else "Allow",
                            canInstallPackages = canInstallPackages,
                            onAllowNotifications = triggerNotificationsPrompt,
                            onSetupInstall = openInstallSettings
                        )

                        SetupStep.Complete -> CompleteLaunchpadStep(
                            palette = palette,
                            appearance = appearance,
                            reduceMotion = reduceMotion,
                            connected = connected,
                            profileLogin = profileLogin,
                            notificationGranted = notificationGranted,
                            onEditStep = { target -> stepIndex = target.ordinal },
                            onOpenPolicyUrl = onOpenGitHubUrl
                        )
                    }
                    Spacer(Modifier.height(RockSpacing.xxs))
                }
            }

            SetupExpressFooter(
                palette = palette,
                step = step,
                connected = connected,
                onBack = { stepIndex = setupPreviousIndex(stepIndex) },
                onNext = { stepIndex = setupNextIndex(stepIndex) },
                onSkipConnect = {
                    onCancelConnect()
                    stepIndex = setupNextIndex(stepIndex)
                },
                onFinishNow = {
                    onCancelConnect()
                    onSetupComplete()
                },
                onFinish = onSetupComplete
            )
        }
    }
}

@Composable
private fun SetupProgressHeader(
    stepIndex: Int,
    palette: SetupPalette,
    onSelectStep: (Int) -> Unit,
    onSkipAll: () -> Unit
) {
    val shortLabels = listOf(
        tr("Hub"), tr("Connect"), tr("Style"), tr("Access"), tr("Ready")
    )
    val fullLabels = listOf(
        tr("Welcome"), tr("Connect GitHub"), tr("Appearance"),
        tr("Permissions"), tr("Complete")
    )
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            RockBrandMark(size = 28.dp, radius = RockRadius.xs)
            Text(
                text = tr("GitHub Rock"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.primaryText,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            ExpressStatusPill(
                label = "${stepIndex + 1} / ${SetupStep.entries.size}",
                containerColor = palette.accentContainer,
                contentColor = palette.onAccentContainer
            )
            if (stepIndex < SetupStep.entries.lastIndex) {
                TextButton(
                    onClick = onSkipAll,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = tr("Skip"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.secondaryText
                    )
                }
            }
        }

        // Interactive 5-segment jump bar: jump to any setup step in 1 tap.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
        ) {
            SetupStep.entries.forEachIndexed { index, _ ->
                val done = index < stepIndex
                val current = index == stepIndex
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(RockRadius.sm))
                        .clickable(role = Role.Tab) { onSelectStep(index) }
                        .padding(vertical = RockSpacing.xxs, horizontal = 2.dp)
                        .semantics {
                            contentDescription = "Step ${index + 1} of ${SetupStep.entries.size}: ${fullLabels[index]}"
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs, Alignment.CenterVertically)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    current || done -> palette.accent
                                    else -> palette.border
                                }
                            )
                    )
                    Text(
                        text = shortLabels[index],
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            current -> palette.primaryText
                            done -> palette.accent
                            else -> palette.secondaryText
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeExpressHubStep(
    palette: SetupPalette,
    appearance: AppearancePreferences,
    connected: Boolean,
    profileLogin: String?,
    notificationGranted: Boolean,
    onJumpToConnect: () -> Unit,
    onCycleTheme: () -> Unit,
    onToggleNotifications: () -> Unit,
    onCycleStartTab: () -> Unit,
    onOpenPolicyUrl: (String) -> Unit
) {
    Spacer(Modifier.height(RockSpacing.xxs))
    RockGitHubHeroLockup(
        title = tr("GitHub Rock"),
        subtitle = tr("Your repositories, builds and downloads — fast and native on Android."),
        showBridge = true
    )
    ExpressTrustStrip()

    ExpressSectionLabel(
        text = tr("Quick setup"),
        trailing = tr("Tap any tile")
    )

    // 2x2 Bento Quick-Action Grid: configure everything quickly right from step 1.
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            QuickSetupBentoTile(
                palette = palette,
                title = tr("GitHub"),
                value = when {
                    connected && !profileLogin.isNullOrBlank() -> "@$profileLogin"
                    connected -> tr("Connected")
                    else -> tr("Connect now")
                },
                badge = if (connected) tr("ON") else tr("1-TAP"),
                highlighted = connected,
                useGitHubMark = true,
                icon = null,
                onClick = onJumpToConnect,
                modifier = Modifier.weight(1f)
            )
            QuickSetupBentoTile(
                palette = palette,
                title = tr("Theme"),
                value = tr(quickThemeLabel(appearance.themeMode, appearance.trueBlack)),
                badge = tr("CYCLE"),
                highlighted = false,
                useGitHubMark = false,
                icon = RockIcon.Palette.vector(),
                onClick = onCycleTheme,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            QuickSetupBentoTile(
                palette = palette,
                title = tr("Notifications"),
                value = if (notificationGranted) tr("Allowed") else tr("Optional"),
                badge = if (notificationGranted) tr("ON") else tr("ALLOW"),
                highlighted = notificationGranted,
                useGitHubMark = false,
                icon = RockIcon.Notifications.vector(),
                onClick = onToggleNotifications,
                modifier = Modifier.weight(1f)
            )
            QuickSetupBentoTile(
                palette = palette,
                title = tr("Start tab"),
                value = tr(quickStartTabLabel(appearance.startTab)),
                badge = tr("CYCLE"),
                highlighted = false,
                useGitHubMark = false,
                icon = RockIcon.Home.vector(),
                onClick = onCycleStartTab,
                modifier = Modifier.weight(1f)
            )
        }
    }

    ExpressBentoCard(
        containerColor = palette.surface,
        borderColor = palette.border,
        contentPadding = PaddingValues(RockSpacing.md)
    ) {
        ExpressSectionLabel(text = tr("Built for speed & trust"))
        SetupTruthRow(
            palette = palette,
            icon = RockIcon.Security.vector(),
            title = tr("OAuth Device Flow"),
            description = tr("Approve on GitHub in your browser. Passwords are never typed here."),
            ok = null
        )
        SetupTruthRow(
            palette = palette,
            icon = RockIcon.Lock.vector(),
            title = tr("Encrypted on device"),
            description = tr("Sessions stay in Android Keystore-backed storage with backups disabled."),
            ok = null
        )
        SetupTruthRow(
            palette = palette,
            icon = RockIcon.Check.vector(),
            title = tr("No forced account"),
            description = tr("Skip anytime to browse public repositories and releases right away."),
            ok = null
        )
    }

    PolicyFooterLinks(onOpenUrl = onOpenPolicyUrl)
}

@Composable
private fun QuickSetupBentoTile(
    palette: SetupPalette,
    title: String,
    value: String,
    badge: String,
    highlighted: Boolean,
    useGitHubMark: Boolean,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 96.dp),
        shape = RoundedCornerShape(RockRadius.md),
        color = if (highlighted) palette.accentContainer else palette.surface,
        border = BorderStroke(
            RockBorderWidth,
            if (highlighted) palette.accent.copy(alpha = 0.45f) else palette.border
        ),
        tonalElevation = RockElevation.flat,
        shadowElevation = RockElevation.flat
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(RockSpacing.sm),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(RockRadius.xs),
                    color = if (highlighted) palette.accent.copy(alpha = 0.14f) else palette.surfaceHigh,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (useGitHubMark) {
                            GitHubMarkIcon(
                                size = 18.dp,
                                tint = if (highlighted) palette.onAccentContainer else palette.primaryText
                            )
                        } else if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (highlighted) palette.onAccentContainer else palette.primaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                ExpressStatusPill(
                    label = badge,
                    containerColor = if (highlighted) palette.accent else palette.surfaceHigh,
                    contentColor = if (highlighted) palette.onAccent else palette.secondaryText
                )
            }
            Spacer(Modifier.height(RockSpacing.xs))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (highlighted) palette.onAccentContainer.copy(alpha = 0.85f) else palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (highlighted) palette.onAccentContainer else palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ConnectExpressStep(
    palette: SetupPalette,
    appearance: AppearancePreferences,
    auth: DeviceAuthState,
    connected: Boolean,
    profileLogin: String?,
    loginConfigured: Boolean,
    authLoading: Boolean,
    codeCopied: Boolean,
    openedGitHub: Boolean,
    remainingSeconds: Long,
    onConnectGitHub: () -> Unit,
    onCancelConnect: () -> Unit,
    onCheckAuthorization: () -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    onCopyCode: () -> Unit,
    onBrowserLogin: (() -> Unit)?,
    browserLoginConfigured: Boolean,
    onGuestContinue: (() -> Unit)?
) {
    StepTitle(
        palette = palette,
        title = tr("Connect GitHub"),
        subtitle = tr("Approve GitHub Rock in your browser with a pre-filled one-time code. Never type a password here.")
    )
    val deviceCode = auth.code
    val browserUrl = auth.authorizationUrl

    ExpressBentoCard(containerColor = palette.surface, borderColor = palette.border) {
        when {
            connected -> {
                SetupTruthRow(
                    palette = palette,
                    icon = RockIcon.Check.vector(),
                    title = if (profileLogin != null) "Connected as @$profileLogin" else tr("GitHub account connected"),
                    description = tr("You are ready. Continue to personalize the app or jump straight in."),
                    ok = true
                )
            }

            browserUrl != null -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    AppLoadingIndicator(
                        compact = true,
                        style = LoadingStyle.RockRing,
                        reduceMotion = appearance.reduceMotion
                    )
                    Text(
                        text = auth.status ?: tr("Approve GitHub Rock in your browser to finish connecting."),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText,
                        textAlign = TextAlign.Center
                    )
                }
                GitHubPrimaryButton(
                    label = tr("Open GitHub authorization"),
                    onClick = { onOpenGitHubUrl(browserUrl) },
                    trailingIcon = RockIcon.OpenInBrowser.vector()
                )
                TextButton(
                    onClick = onCancelConnect,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(tr("Cancel"), color = palette.secondaryText)
                }
            }

            deviceCode != null -> {
                DeviceCodeHeroPanel(
                    userCode = deviceCode.userCode,
                    remainingSeconds = remainingSeconds,
                    copied = codeCopied,
                    openedGitHub = openedGitHub,
                    onCopyCode = onCopyCode
                )
                auth.status?.let {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
                    ) {
                        AppLoadingIndicator(
                            compact = true,
                            style = LoadingStyle.RockRing,
                            reduceMotion = appearance.reduceMotion
                        )
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                GitHubPrimaryButton(
                    label = tr("Open GitHub authorization"),
                    onClick = { onOpenGitHubUrl(deviceCode.directVerificationUri) },
                    trailingIcon = RockIcon.OpenInBrowser.vector()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    OutlinedButton(
                        onClick = onCopyCode,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(RockRadius.md),
                        border = BorderStroke(RockBorderWidth, palette.border)
                    ) {
                        Text(
                            text = if (codeCopied) tr("Copied") else tr("Copy code"),
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onCheckAuthorization,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(RockRadius.md),
                        border = BorderStroke(RockBorderWidth, palette.border)
                    ) {
                        Text(
                            text = tr("Check status"),
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TextButton(
                    onClick = onCancelConnect,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(tr("Cancel"), color = palette.secondaryText)
                }
            }

            else -> {
                auth.error?.let {
                    SetupTruthRow(
                        palette = palette,
                        icon = RockIcon.ErrorOutline.vector(),
                        title = tr("Connection failed"),
                        description = it,
                        ok = false
                    )
                }
                if (authLoading || auth.status != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
                    ) {
                        AppLoadingIndicator(
                            compact = true,
                            style = LoadingStyle.RockRing,
                            reduceMotion = appearance.reduceMotion
                        )
                        Text(
                            text = auth.status ?: tr("Connecting…"),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                if (!loginConfigured) {
                    Text(
                        text = tr("GitHub sign-in is not configured in this build. You can continue and browse public repositories right away."),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                }
                GitHubPrimaryButton(
                    label = if (auth.error != null) tr("Try again") else tr("Connect GitHub Account"),
                    onClick = onConnectGitHub,
                    enabled = loginConfigured && !authLoading,
                    loading = authLoading,
                    trailingIcon = RockIcon.ArrowForward.vector()
                )
                if (browserLoginConfigured && onBrowserLogin != null) {
                    OutlinedButton(
                        onClick = onBrowserLogin,
                        enabled = !authLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(RockRadius.md),
                        border = BorderStroke(RockBorderWidth, palette.border)
                    ) {
                        Icon(
                            imageVector = RockIcon.OpenInBrowser.vector(),
                            contentDescription = null,
                            tint = palette.primaryText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(RockSpacing.xs))
                        Text(tr("Browser sign-in"), color = palette.primaryText, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (authLoading) {
                    TextButton(
                        onClick = onCancelConnect,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(tr("Cancel"), color = palette.secondaryText)
                    }
                }
            }
        }
    }

    ExpressTrustStrip()

    if (!connected && onGuestContinue != null) {
        TextButton(
            onClick = onGuestContinue,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(
                imageVector = RockIcon.Public.vector(),
                contentDescription = null,
                tint = palette.secondaryText,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(RockSpacing.xs))
            Text(
                text = tr("Browse public repositories without signing in"),
                color = palette.secondaryText,
                fontWeight = FontWeight.SemiBold
            )
        }
    } else {
        Text(
            text = tr("Skipping is fine — you can connect later, or continue as guest."),
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceStudioStep(
    palette: SetupPalette,
    appearance: AppearancePreferences,
    onThemeMode: (ThemeMode) -> Unit,
    onThemeStyle: (ThemeStyle) -> Unit,
    onTrueBlack: (Boolean) -> Unit,
    onSurfaceStyle: (RockSurfaceStyle) -> Unit,
    onNavigationStyle: (NavigationBarStyle) -> Unit,
    onApplyDesignPreset: (DesignPreset) -> Unit,
    onStartTab: (String) -> Unit
) {
    StepTitle(
        palette = palette,
        title = tr("Appearance"),
        subtitle = tr("One-tap presets and compact controls. Everything previews live and saves on this device.")
    )

    AppearanceLivePreview(palette = palette, appearance = appearance)

    ExpressSectionLabel(text = tr("1-tap presets"))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
    ) {
        PresetPill(
            palette = palette,
            label = tr("Calm Focus"),
            onClick = { onApplyDesignPreset(DesignPreset.CalmFocus) },
            modifier = Modifier.weight(1f)
        )
        PresetPill(
            palette = palette,
            label = tr("Easy Read"),
            onClick = { onApplyDesignPreset(DesignPreset.EasyForEveryone) },
            modifier = Modifier.weight(1f)
        )
        PresetPill(
            palette = palette,
            label = tr("Vivid Glass"),
            onClick = { onApplyDesignPreset(DesignPreset.VividGlass) },
            modifier = Modifier.weight(1f)
        )
    }

    ExpressSectionLabel(text = tr("Theme"))
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        quickThemeOptions.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                pair.forEach { option ->
                    val selected = appearance.themeMode == option.mode &&
                        (option.mode != ThemeMode.Dark || appearance.trueBlack == option.trueBlack)
                    CompactSelectChip(
                        palette = palette,
                        label = tr(option.label),
                        selected = selected,
                        onClick = {
                            onThemeMode(option.mode)
                            onTrueBlack(option.trueBlack)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    ExpressSectionLabel(text = tr("Design style"))
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
    ) {
        listOf(
            "Clean" to ThemeStyle.Clean,
            "Signature" to ThemeStyle.RockSignature,
            "Liquid Glass" to ThemeStyle.LiquidGlass
        ).forEach { (label, style) ->
            CompactSelectChip(
                palette = palette,
                label = tr(label),
                selected = appearance.themeStyle == style,
                onClick = { onThemeStyle(style) }
            )
        }
    }

    ExpressSectionLabel(text = tr("Surface style"))
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
    ) {
        RockSurfaceStyle.entries.forEach { style ->
            CompactSelectChip(
                palette = palette,
                label = style.name,
                selected = appearance.surfaceStyle == style,
                onClick = { onSurfaceStyle(style) }
            )
        }
    }

    ExpressSectionLabel(text = tr("Start tab"))
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
    ) {
        quickStartTabOptions.forEach { (route, label) ->
            CompactSelectChip(
                palette = palette,
                label = tr(label),
                selected = appearance.startTab == route,
                onClick = { onStartTab(route) }
            )
        }
    }

    ExpressSectionLabel(
        text = tr("Navigation style"),
        trailing = setupNavigationChoiceFor(appearance.navigationBarStyle).label
    )
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        SetupNavigationChoice.entries.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                pair.forEach { choice ->
                    val selected = setupNavigationChoiceFor(appearance.navigationBarStyle) == choice &&
                        appearance.navigationBarStyle == choice.style
                    CompactSelectChip(
                        palette = palette,
                        label = choice.label,
                        selected = selected,
                        onClick = { onNavigationStyle(choice.style) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    ExpressBentoCard(containerColor = palette.surface, borderColor = palette.border) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr("Loading effect"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.primaryText
            )
            ExpressStatusPill(
                label = tr("LIVE"),
                containerColor = palette.surfaceHigh,
                contentColor = palette.secondaryText
            )
        }
        AppLoadingIndicator(
            compact = true,
            style = LoadingStyle.RockRing,
            reduceMotion = appearance.reduceMotion
        )
    }
}

@Composable
private fun AppearanceLivePreview(palette: SetupPalette, appearance: AppearancePreferences) {
    val navChoice = setupNavigationChoiceFor(appearance.navigationBarStyle)
    ExpressBentoCard(containerColor = palette.surface, borderColor = palette.border) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(RockRadius.md),
            color = palette.background,
            border = BorderStroke(RockBorderWidth, palette.border)
        ) {
            Column(
                modifier = Modifier.padding(RockSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    RockBrandMark(size = 24.dp, radius = RockRadius.xs)
                    Text(
                        text = tr("GitHub Rock"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                    ExpressStatusPill(
                        label = tr(quickStartTabLabel(appearance.startTab)),
                        containerColor = palette.surfaceHigh,
                        contentColor = palette.secondaryText,
                        leadingIcon = null
                    )
                }
                Text(
                    text = "${quickThemeLabel(appearance.themeMode, appearance.trueBlack)} · ${appearance.surfaceStyle.name} · ${navChoice.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryText
                )
                val navShape = when (navChoice) {
                    SetupNavigationChoice.Signature, SetupNavigationChoice.GlassDock,
                    SetupNavigationChoice.PillLabel, SetupNavigationChoice.IconOnly -> CircleShape
                    SetupNavigationChoice.Classic, SetupNavigationChoice.GradientBar -> RoundedCornerShape(RockRadius.md)
                    SetupNavigationChoice.DotIndicator -> RoundedCornerShape(RockRadius.lg)
                    SetupNavigationChoice.Compact -> RoundedCornerShape(RockRadius.sm)
                    else -> RoundedCornerShape(RockRadius.md)
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = navShape,
                    color = palette.surface,
                    border = BorderStroke(RockBorderWidth, palette.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = RockSpacing.md, vertical = RockSpacing.xs),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf(
                            RockIcon.Home, RockIcon.Repositories, RockIcon.Builds,
                            RockIcon.Downloads, RockIcon.Profile
                        ).forEachIndexed { index, icon ->
                            Icon(
                                icon.vector(selected = index == 0),
                                contentDescription = null,
                                tint = if (index == 0) palette.accent else palette.secondaryText,
                                modifier = Modifier.size(if (navChoice == SetupNavigationChoice.Compact) 18.dp else 20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionsComplianceStep(
    palette: SetupPalette,
    connected: Boolean,
    profileLogin: String?,
    notificationGranted: Boolean,
    notificationActionLabel: String = "Allow",
    canInstallPackages: Boolean,
    onAllowNotifications: () -> Unit,
    onSetupInstall: () -> Unit
) {
    StepTitle(
        palette = palette,
        title = tr("Permissions & privacy"),
        subtitle = tr("All permissions are optional. GitHub Rock works without them, and you stay in control.")
    )

    ExpressBentoCard(containerColor = palette.surface, borderColor = palette.border) {
        PermissionRow(
            palette = palette,
            icon = RockIcon.Notifications.vector(),
            title = tr("Notifications"),
            badge = tr("OPTIONAL"),
            description = tr("Build status, download progress, and release updates."),
            granted = notificationGranted,
            actionLabel = tr(notificationActionLabel),
            onAction = onAllowNotifications
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(RockBorderWidth)
                .background(palette.border)
        )
        PermissionRow(
            palette = palette,
            icon = RockIcon.InstallMobile.vector(),
            title = tr("Install downloaded apps"),
            badge = tr("OUTSIDE PLAY ONLY"),
            description = tr("Only needed if you manually install APKs downloaded from GitHub releases. Leave off when using Google Play."),
            granted = canInstallPackages,
            actionLabel = tr("Settings"),
            onAction = onSetupInstall
        )
    }

    ExpressSectionLabel(text = tr("Privacy & security check"))
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            SummaryBentoTile(
                palette = palette,
                title = tr("GitHub account"),
                value = if (connected && !profileLogin.isNullOrBlank()) "@$profileLogin" else if (connected) tr("Connected") else tr("Guest ready"),
                icon = null,
                useGitHubMark = true,
                onClick = null,
                modifier = Modifier.weight(1f)
            )
            SummaryBentoTile(
                palette = palette,
                title = tr("Token storage"),
                value = tr("Keystore encrypted"),
                icon = RockIcon.Lock.vector(),
                useGitHubMark = false,
                onClick = null,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            SummaryBentoTile(
                palette = palette,
                title = tr("Cloud backup"),
                value = tr("Sensitive data off"),
                icon = RockIcon.Security.vector(),
                useGitHubMark = false,
                onClick = null,
                modifier = Modifier.weight(1f)
            )
            SummaryBentoTile(
                palette = palette,
                title = tr("Transport"),
                value = tr("HTTPS only"),
                icon = RockIcon.Check.vector(),
                useGitHubMark = false,
                onClick = null,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CompleteLaunchpadStep(
    palette: SetupPalette,
    appearance: AppearancePreferences,
    reduceMotion: Boolean,
    connected: Boolean,
    profileLogin: String?,
    notificationGranted: Boolean,
    onEditStep: (SetupStep) -> Unit,
    onOpenPolicyUrl: (String) -> Unit
) {
    var shown by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.9f,
        animationSpec = tween(if (reduceMotion) 0 else 360),
        label = "completeScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 360),
        label = "completeAlpha"
    )

    Spacer(Modifier.height(RockSpacing.xs))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .alpha(alpha),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            RockBrandMark(size = 80.dp, radius = RockRadius.lg)
            Surface(
                shape = CircleShape,
                color = palette.accent,
                border = BorderStroke(2.dp, palette.background),
                modifier = Modifier.offset(x = 4.dp, y = 4.dp)
            ) {
                Icon(
                    imageVector = RockIcon.Check.vector(),
                    contentDescription = tr("Setup complete"),
                    tint = palette.onAccent,
                    modifier = Modifier
                        .padding(RockSpacing.xxs)
                        .size(18.dp)
                )
            }
        }
        Text(
            text = tr("You're all set"),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = palette.primaryText,
            textAlign = TextAlign.Center
        )
        Text(
            text = tr("GitHub Rock is configured and saved on this device. Tap any card to adjust."),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondaryText,
            textAlign = TextAlign.Center
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            SummaryBentoTile(
                palette = palette,
                title = tr("GitHub account"),
                value = when {
                    connected && !profileLogin.isNullOrBlank() -> "@$profileLogin"
                    connected -> tr("Connected")
                    else -> tr("Sign in later")
                },
                icon = null,
                useGitHubMark = true,
                onClick = { onEditStep(SetupStep.Connect) },
                modifier = Modifier.weight(1f)
            )
            SummaryBentoTile(
                palette = palette,
                title = tr("Theme"),
                value = "${tr(quickThemeLabel(appearance.themeMode, appearance.trueBlack))} · ${setupNavigationChoiceFor(appearance.navigationBarStyle).label}",
                icon = RockIcon.Palette.vector(),
                useGitHubMark = false,
                onClick = { onEditStep(SetupStep.Appearance) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            SummaryBentoTile(
                palette = palette,
                title = tr("Notifications"),
                value = if (notificationGranted) tr("Allowed") else tr("Optional"),
                icon = RockIcon.Notifications.vector(),
                useGitHubMark = false,
                onClick = { onEditStep(SetupStep.Permissions) },
                modifier = Modifier.weight(1f)
            )
            SummaryBentoTile(
                palette = palette,
                title = tr("Start tab"),
                value = tr(quickStartTabLabel(appearance.startTab)),
                icon = RockIcon.Home.vector(),
                useGitHubMark = false,
                onClick = { onEditStep(SetupStep.Appearance) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    PolicyFooterLinks(onOpenUrl = onOpenPolicyUrl)
}

@Composable
private fun SetupExpressFooter(
    palette: SetupPalette,
    step: SetupStep,
    connected: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSkipConnect: () -> Unit,
    onFinishNow: () -> Unit,
    onFinish: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(RockRadius.lg),
        color = palette.surface,
        border = BorderStroke(RockBorderWidth, palette.border),
        tonalElevation = RockElevation.flat,
        shadowElevation = RockElevation.flat,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(RockSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
        ) {
            when (step) {
                SetupStep.Welcome -> {
                    SetupPrimaryButton(palette, tr("Get Started"), onNext)
                    TextButton(
                        onClick = onFinishNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = tr("Skip setup & open app"),
                            color = palette.secondaryText,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                SetupStep.Connect -> {
                    SetupPrimaryButton(
                        palette,
                        if (connected) tr("Continue") else tr("Continue without connecting"),
                        onNext
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                    ) {
                        TextButton(
                            onClick = onBack,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(tr("Back"), color = palette.secondaryText)
                        }
                        if (!connected) {
                            TextButton(
                                onClick = onSkipConnect,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(tr("Skip for now"), color = palette.secondaryText)
                            }
                        }
                    }
                }

                SetupStep.Appearance, SetupStep.Permissions -> {
                    SetupPrimaryButton(palette, tr("Continue"), onNext)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                    ) {
                        TextButton(
                            onClick = onBack,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(tr("Back"), color = palette.secondaryText)
                        }
                        TextButton(
                            onClick = onFinishNow,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(tr("Finish now"), color = palette.accent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                SetupStep.Complete -> {
                    SetupPrimaryButton(palette, tr("Enter GitHub Rock"), onFinish)
                    TextButton(
                        onClick = onBack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(tr("Back"), color = palette.secondaryText)
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupPrimaryButton(palette: SetupPalette, label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(RockRadius.md),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.accent,
            contentColor = palette.onAccent
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = RockElevation.flat,
            pressedElevation = RockElevation.flat
        )
    ) {
        Text(label, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(RockSpacing.xxs))
        Icon(
            imageVector = RockIcon.ArrowForward.vector(),
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun StepTitle(palette: SetupPalette, title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
        BrandAccentRule()
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = palette.primaryText
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondaryText
        )
    }
}

@Composable
private fun PresetPill(
    palette: SetupPalette,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(RockRadius.md),
        color = palette.surface,
        border = BorderStroke(RockBorderWidth, palette.border)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = RockSpacing.xs, vertical = RockSpacing.sm),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactSelectChip(
    palette: SetupPalette,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics { contentDescription = if (selected) "$label, selected" else label },
        shape = RoundedCornerShape(RockRadius.md),
        color = if (selected) palette.accentContainer else palette.surface,
        border = BorderStroke(
            width = RockBorderWidth,
            color = if (selected) palette.accent else palette.border
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xxs, Alignment.CenterHorizontally)
        ) {
            if (selected) {
                Icon(
                    imageVector = RockIcon.Check.vector(),
                    contentDescription = null,
                    tint = palette.onAccentContainer,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) palette.onAccentContainer else palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SetupTruthRow(
    palette: SetupPalette,
    icon: ImageVector,
    title: String,
    description: String,
    ok: Boolean?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        Surface(
            shape = RoundedCornerShape(RockRadius.sm),
            color = palette.surfaceHigh,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (ok == false) MaterialTheme.colorScheme.error else palette.primaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.primaryText
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText
            )
        }
        if (ok != null) {
            Icon(
                imageVector = if (ok) RockIcon.Check.vector() else RockIcon.ErrorOutline.vector(),
                contentDescription = if (ok) tr("Ready") else tr("Needs attention"),
                tint = if (ok) palette.accent else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun PermissionRow(
    palette: SetupPalette,
    icon: ImageVector,
    title: String,
    badge: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Surface(
                shape = RoundedCornerShape(RockRadius.sm),
                color = if (granted) palette.accentContainer else palette.surfaceHigh,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (granted) palette.onAccentContainer else palette.primaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.primaryText,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    ExpressStatusPill(
                        label = if (granted) tr("ALLOWED") else badge,
                        containerColor = if (granted) palette.accentContainer else palette.surfaceHigh,
                        contentColor = if (granted) palette.onAccentContainer else palette.secondaryText
                    )
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
            }
        }
        if (!granted) {
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier
                    .align(Alignment.End)
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(RockRadius.md),
                border = BorderStroke(RockBorderWidth, palette.border)
            ) {
                Text(actionLabel, color = palette.primaryText, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SummaryBentoTile(
    palette: SetupPalette,
    title: String,
    value: String,
    icon: ImageVector?,
    useGitHubMark: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(RockSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(RockRadius.xs),
                    color = palette.surfaceHigh,
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (useGitHubMark) {
                            GitHubMarkIcon(size = 16.dp, tint = palette.primaryText)
                        } else if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = palette.primaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                if (onClick != null) {
                    Icon(
                        imageVector = RockIcon.ChevronRight.vector(),
                        contentDescription = null,
                        tint = palette.secondaryText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.primaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.heightIn(min = 84.dp),
            shape = RoundedCornerShape(RockRadius.md),
            color = palette.surface,
            border = BorderStroke(RockBorderWidth, palette.border)
        ) { content() }
    } else {
        Surface(
            modifier = modifier.heightIn(min = 84.dp),
            shape = RoundedCornerShape(RockRadius.md),
            color = palette.surface,
            border = BorderStroke(RockBorderWidth, palette.border)
        ) { content() }
    }
}
