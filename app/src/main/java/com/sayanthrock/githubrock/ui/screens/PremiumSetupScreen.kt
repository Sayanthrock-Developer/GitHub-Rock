package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.notifications.NotificationPermission
import com.sayanthrock.githubrock.core.translation.tr

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sayanthrock.githubrock.data.settings.AppearancePreferences
import com.sayanthrock.githubrock.data.settings.LoadingStyle
import com.sayanthrock.githubrock.data.settings.NavigationBarStyle
import com.sayanthrock.githubrock.data.settings.RockSurfaceStyle
import com.sayanthrock.githubrock.data.settings.ThemeMode
import com.sayanthrock.githubrock.data.settings.ThemeStyle
import com.sayanthrock.githubrock.ui.DeviceAuthState
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.icons.RockIcon

/** Setup Experience 2.0 steps, in order. Pure logic, unit-tested. */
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

/** True when the setup palette should use the dark luxury colours. */
fun setupUsesDarkPalette(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
    ThemeMode.System -> systemDark
}

private data class SetupPalette(
    val background: Color,
    val secondary: Color,
    val surface: Color,
    val border: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val accent: Color
)

private fun setupPalette(dark: Boolean, amoled: Boolean): SetupPalette = if (dark) {
    SetupPalette(
        background = if (amoled) Color.Black else Color(0xFF0B0D10),
        secondary = Color(0xFF111418),
        surface = Color(0xFF191D22),
        border = Color(0xFF30363D),
        primaryText = Color.White,
        secondaryText = Color(0xFF9AA4B2),
        accent = Color(0xFF2F81F7)
    )
} else {
    SetupPalette(
        background = Color(0xFFF6F8FA),
        secondary = Color.White,
        surface = Color.White,
        border = Color(0xFFD0D7DE),
        primaryText = Color(0xFF1F2328),
        secondaryText = Color(0xFF59636E),
        accent = Color(0xFF0969DA)
    )
}

private val SetupCardShape = RoundedCornerShape(20.dp)

/**
 * Setup Experience 2.0: Welcome -> Connect GitHub (existing Device Flow,
 * never a personal access token) -> Appearance -> Permissions -> Complete.
 * Every choice writes through the existing DataStore-backed preferences and
 * every button performs its real action; nothing here is simulated.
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
    onNavigationStyle: (NavigationBarStyle) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var stepIndex by rememberSaveable { mutableStateOf(0) }
    val step = setupStepAt(stepIndex)
    val dark = setupUsesDarkPalette(appearance.themeMode, isSystemInDarkTheme())
    val palette = setupPalette(dark, appearance.trueBlack && dark)
    val reduceMotion = appearance.reduceMotion

    // "Granted" here means a notification would really be shown: runtime
    // permission plus the app-level system notification toggle.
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

    // Copy the one-time code exactly once when a fresh code arrives.
    var copiedCode by rememberSaveable { mutableStateOf<String?>(null) }
    val userCode = auth.code?.userCode
    LaunchedEffect(userCode) {
        if (userCode != null && copiedCode != userCode) {
            clipboard.setText(AnnotatedString(userCode))
            copiedCode = userCode
        }
    }

    BackHandler(enabled = stepIndex > 0) { stepIndex = setupPreviousIndex(stepIndex) }

    val isGlassBackground = !appearance.trueBlack && (
        appearance.themeStyle == ThemeStyle.LiquidGlass ||
            appearance.themeStyle == ThemeStyle.LiquidGlassBeta ||
            appearance.themeStyle == ThemeStyle.Aurora
        )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        palette.secondary.copy(alpha = if (isGlassBackground) 0.70f else 1f),
                        palette.background.copy(alpha = if (isGlassBackground) 0.76f else 1f),
                        palette.background.copy(alpha = if (isGlassBackground) 0.80f else 1f),
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SetupProgress(stepIndex = stepIndex, palette = palette)
            Box(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (step) {
                        SetupStep.Welcome -> WelcomeStep(palette, reduceMotion)
                        SetupStep.Connect -> ConnectStep(
                            palette = palette,
                            appearance = appearance,
                            auth = auth,
                            connected = connected,
                            profileLogin = profileLogin,
                            loginConfigured = loginConfigured,
                            authLoading = authLoading,
                            codeCopied = userCode != null && copiedCode == userCode,
                            onConnectGitHub = onConnectGitHub,
                            onCancelConnect = onCancelConnect,
                            onCheckAuthorization = onCheckAuthorization,
                            onOpenGitHubUrl = onOpenGitHubUrl,
                            onCopyCode = {
                                userCode?.let {
                                    clipboard.setText(AnnotatedString(it))
                                    copiedCode = it
                                }
                            }
                        )
                        SetupStep.Appearance -> AppearanceStep(
                            palette = palette,
                            appearance = appearance,
                            onThemeMode = onThemeMode,
                            onThemeStyle = onThemeStyle,
                            onTrueBlack = onTrueBlack,
                            onSurfaceStyle = onSurfaceStyle,
                            onNavigationStyle = onNavigationStyle
                        )
                        SetupStep.Permissions -> PermissionsStep(
                            palette = palette,
                            connected = connected,
                            profileLogin = profileLogin,
                            notificationGranted = notificationGranted,
                            notificationActionLabel = if (
                                notificationAction == NotificationPermission.Action.OPEN_SETTINGS
                            ) "Open settings" else "Allow",
                            canInstallPackages = canInstallPackages,
                            onAllowNotifications = {
                                when (notificationAction) {
                                    NotificationPermission.Action.REQUEST_PERMISSION ->
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    NotificationPermission.Action.OPEN_SETTINGS ->
                                        NotificationPermission.openSettings(context)
                                    NotificationPermission.Action.NONE ->
                                        notificationGranted = NotificationPermission.canPost(context)
                                }
                            },
                            onSetupInstall = {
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
                        SetupStep.Complete -> CompleteStep(
                            palette = palette,
                            reduceMotion = reduceMotion,
                            connected = connected,
                            profileLogin = profileLogin,
                            notificationGranted = notificationGranted,
                            canInstallPackages = canInstallPackages
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
            SetupFooter(
                palette = palette,
                step = step,
                connected = connected,
                onBack = { stepIndex = setupPreviousIndex(stepIndex) },
                onNext = { stepIndex = setupNextIndex(stepIndex) },
                onSkipConnect = {
                    onCancelConnect()
                    stepIndex = setupNextIndex(stepIndex)
                },
                onFinish = onSetupComplete
            )
        }
    }
}

@Composable
private fun SetupProgress(stepIndex: Int, palette: SetupPalette) {
    val stepNames = listOf(
        tr("Welcome"), tr("Connect GitHub"), tr("Appearance"),
        tr("Permissions"), tr("Complete")
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SetupStep.entries.forEachIndexed { index, _ ->
                val done = index < stepIndex
                val current = index == stepIndex
                Surface(
                    shape = CircleShape,
                    color = if (done || current) palette.accent else palette.surface,
                    modifier = Modifier
                        .size(if (current) 34.dp else 28.dp)
                        .border(1.dp, if (done || current) palette.accent else palette.border, CircleShape)
                        .semantics {
                            contentDescription = "Step ${index + 1} of ${SetupStep.entries.size}: ${stepNames[index]}"
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (done) {
                            Icon(
                                RockIcon.Check.vector(),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        } else {
                            Text(
                                "${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (current) Color.White else palette.secondaryText
                            )
                        }
                    }
                }
                if (index < SetupStep.entries.lastIndex) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(if (done) palette.accent else palette.border)
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stepNames[stepIndex],
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.primaryText
            )
            Surface(shape = CircleShape, color = palette.accent.copy(alpha = 0.14f)) {
                Text(
                    text = "${stepIndex + 1} / ${SetupStep.entries.size}",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.accent
                )
            }
        }
        Text(
            text = tr("You can go back at any time. Your choices are saved on this device."),
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondaryText
        )
    }
}

@Composable
private fun SetupFooter(
    palette: SetupPalette,
    step: SetupStep,
    connected: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSkipConnect: () -> Unit,
    onFinish: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.surface.copy(alpha = 0.88f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.border, RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when (step) {
                SetupStep.Welcome -> GlassButton(palette, tr("Get Started"), onNext)
                SetupStep.Connect -> {
                    GlassButton(
                        palette,
                        if (connected) tr("Continue") else tr("Continue without connecting"),
                        onNext
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onBack, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text(tr("Back"), color = palette.secondaryText)
                        }
                        if (!connected) {
                            TextButton(onClick = onSkipConnect, modifier = Modifier.weight(1f).height(48.dp)) {
                                Text(tr("Skip for now"), color = palette.secondaryText)
                            }
                        }
                    }
                }
                SetupStep.Appearance, SetupStep.Permissions -> {
                    GlassButton(palette, tr("Continue"), onNext)
                    TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text(tr("Back"), color = palette.secondaryText)
                    }
                }
                SetupStep.Complete -> {
                    GlassButton(palette, tr("Enter GitHub Rock"), onFinish)
                    TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text(tr("Back"), color = palette.secondaryText)
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassButton(palette: SetupPalette, label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .border(1.dp, palette.accent.copy(alpha = 0.55f), CircleShape),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.accent.copy(alpha = 0.88f),
            contentColor = Color.White
        )
    ) {
        Text(label, fontWeight = FontWeight.Bold)
        Text("  ›", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RockLogo(palette: SetupPalette, size: Int, reduceMotion: Boolean) {
    var shown by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.86f,
        animationSpec = tween(if (reduceMotion) 0 else 450),
        label = "logoScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 450),
        label = "logoAlpha"
    )
    Surface(
        modifier = Modifier
            .size(size.dp)
            .scale(scale)
            .alpha(alpha)
            .border(1.dp, palette.border, RoundedCornerShape((size / 3).dp)),
        shape = RoundedCornerShape((size / 3).dp),
        color = palette.surface.copy(alpha = 0.72f)
    ) {
        Icon(
            imageVector = RockIcon.Code.vector(),
            contentDescription = tr("GitHub Rock logo"),
            modifier = Modifier.padding((size / 4).dp),
            tint = palette.primaryText
        )
    }
}

@Composable
private fun StepTitle(palette: SetupPalette, title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .widthIn(min = 44.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(palette.accent)
        )
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = palette.primaryText
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondaryText
        )
    }
}

@Composable
private fun GlassCard(
    palette: SetupPalette,
    surfaceStyle: RockSurfaceStyle = RockSurfaceStyle.Glass,
    content: @Composable () -> Unit
) {
    val alpha = when (surfaceStyle) {
        RockSurfaceStyle.Solid -> 1f
        RockSurfaceStyle.Soft -> 0.92f
        RockSurfaceStyle.Glass -> 0.72f
        RockSurfaceStyle.Frosted -> 0.55f
        RockSurfaceStyle.Adaptive -> 0.85f
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.border, SetupCardShape),
        shape = SetupCardShape,
        color = palette.surface.copy(alpha = alpha)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) { content() }
    }
}

@Composable
private fun WelcomeStep(palette: SetupPalette, reduceMotion: Boolean) {
    Spacer(Modifier.height(24.dp))
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        RockLogo(palette, size = 96, reduceMotion = reduceMotion)
        Text(
            tr("GitHub Rock"),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = palette.primaryText,
            textAlign = TextAlign.Center
        )
        Text(
            tr("Your repositories, builds and downloads — beautifully native on Android."),
            style = MaterialTheme.typography.bodyLarge,
            color = palette.secondaryText,
            textAlign = TextAlign.Center
        )
    }
    GlassCard(palette) {
        SectionLabel(palette, tr("What you get"))
        StatusRow(palette, RockIcon.Security.vector(), tr("Secure GitHub sign-in"), tr("Device Flow in your browser. No password or token is typed here."), null)
        StatusRow(palette, RockIcon.Palette.vector(), tr("Make it yours"), tr("Themes, surfaces and navigation preview live as you choose."), null)
        StatusRow(palette, RockIcon.Check.vector(), tr("Nothing fake"), tr("Every option works and is saved on this device."), null)
    }
}

@Composable
private fun ConnectStep(
    palette: SetupPalette,
    appearance: AppearancePreferences,
    auth: DeviceAuthState,
    connected: Boolean,
    profileLogin: String?,
    loginConfigured: Boolean,
    authLoading: Boolean,
    codeCopied: Boolean,
    onConnectGitHub: () -> Unit,
    onCancelConnect: () -> Unit,
    onCheckAuthorization: () -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    onCopyCode: () -> Unit
) {
    StepTitle(
        palette,
        tr("Connect GitHub"),
        tr("Approve GitHub Rock in your browser with a one-time code. You never type a password or token here.")
    )
    val deviceCode = auth.code
    GlassCard(palette, appearance.surfaceStyle) {
        when {
            connected -> {
                StatusRow(
                    palette,
                    RockIcon.Check.vector(),
                    if (profileLogin != null) "Connected as @$profileLogin" else tr("GitHub account connected"),
                    tr("You are ready. Continue to personalise the app."),
                    true
                )
            }
            deviceCode != null -> {
                Text(
                    tr("Your one-time code"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primaryText
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.accent.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                Text(
                    deviceCode.userCode,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.primaryText,
                    modifier = Modifier.semantics {
                        contentDescription = "One-time code ${deviceCode.userCode}"
                    }
                )
                    }
                }
                Text(
                    tr("1. Copy code   2. Open GitHub   3. Approve"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    if (codeCopied) tr("Code copied. Paste it on GitHub.") else tr("Copy the code, then open GitHub."),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
                auth.status?.let {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppLoadingIndicator(
                            compact = true,
                            style = LoadingStyle.RockRing,
                            reduceMotion = appearance.reduceMotion
                        )
                        Text(it, style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                    }
                }
                GlassButton(palette, tr("Open GitHub authorization")) {
                    onOpenGitHubUrl(deviceCode.verificationUri)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onCopyCode, modifier = Modifier.weight(1f)) {
                        Text(tr("Copy code"))
                    }
                    OutlinedButton(onClick = onCheckAuthorization, modifier = Modifier.weight(1f)) {
                        Text(tr("Check status"))
                    }
                }
                TextButton(onClick = onCancelConnect, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Cancel"), color = palette.secondaryText)
                }
            }
            else -> {
                auth.error?.let {
                    StatusRow(palette, RockIcon.ErrorOutline.vector(), tr("Connection failed"), it, false)
                }
                if (authLoading || auth.status != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppLoadingIndicator(
                            compact = true,
                            style = LoadingStyle.RockRing,
                            reduceMotion = appearance.reduceMotion
                        )
                        Text(
                            auth.status ?: tr("Connecting…"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondaryText
                        )
                    }
                }
                if (!loginConfigured) {
                    Text(
                        tr("GitHub sign-in is not configured in this build. You can continue and sign in later from the login screen."),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                }
                GlassButton(
                    palette,
                    if (auth.error != null) tr("Try again") else tr("Connect GitHub Account"),
                    onConnectGitHub
                )
                if (authLoading) {
                    TextButton(onClick = onCancelConnect, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Cancel"), color = palette.secondaryText)
                    }
                }
            }
        }
    }
    Text(
        tr("Skipping is fine — you can connect later, or continue as guest."),
        style = MaterialTheme.typography.bodySmall,
        color = palette.secondaryText
    )
}

@Composable
private fun AppearanceStep(
    palette: SetupPalette,
    appearance: AppearancePreferences,
    onThemeMode: (ThemeMode) -> Unit,
    onThemeStyle: (ThemeStyle) -> Unit,
    onTrueBlack: (Boolean) -> Unit,
    onSurfaceStyle: (RockSurfaceStyle) -> Unit,
    onNavigationStyle: (NavigationBarStyle) -> Unit
) {
    StepTitle(
        palette,
        tr("Appearance"),
        tr("Preview changes immediately. Everything is saved and can be changed later in Settings.")
    )
    AppearancePreview(palette, appearance)
    SectionLabel(palette, tr("Theme"))
    ChoiceRow(palette, "System Default", appearance.themeMode == ThemeMode.System) {
        onThemeMode(ThemeMode.System); onTrueBlack(false)
    }
    ChoiceRow(palette, "Light", appearance.themeMode == ThemeMode.Light) {
        onThemeMode(ThemeMode.Light); onTrueBlack(false)
    }
    ChoiceRow(palette, "Dark", appearance.themeMode == ThemeMode.Dark && !appearance.trueBlack) {
        onThemeMode(ThemeMode.Dark); onTrueBlack(false)
    }
    ChoiceRow(palette, "AMOLED", appearance.themeMode == ThemeMode.Dark && appearance.trueBlack) {
        onThemeMode(ThemeMode.Dark); onTrueBlack(true)
    }
    SectionLabel(palette, tr("Surface style"))
    RockSurfaceStyle.entries.forEach { style ->
        ChoiceRow(palette, style.name, appearance.surfaceStyle == style) { onSurfaceStyle(style) }
    }
    SectionLabel(palette, tr("Navigation style"))
    SetupNavigationChoice.entries.forEach { choice ->
        ChoiceRow(
            palette,
            choice.label,
            setupNavigationChoiceFor(appearance.navigationBarStyle) == choice &&
                appearance.navigationBarStyle == choice.style
        ) { onNavigationStyle(choice.style) }
    }
    SectionLabel(palette, tr("Design style"))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StyleChip(palette, "Signature", ThemeStyle.RockSignature, appearance.themeStyle, onThemeStyle, Modifier.weight(1f))
        StyleChip(palette, "Liquid Glass", ThemeStyle.LiquidGlass, appearance.themeStyle, onThemeStyle, Modifier.weight(1f))
        StyleChip(palette, "Clean", ThemeStyle.Clean, appearance.themeStyle, onThemeStyle, Modifier.weight(1f))
    }
    GlassCard(palette, appearance.surfaceStyle) {
        Text(
            tr("Loading effect"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.primaryText
        )
        AppLoadingIndicator(
            compact = true,
            style = LoadingStyle.RockRing,
            reduceMotion = appearance.reduceMotion
        )
    }
}

@Composable
private fun AppearancePreview(palette: SetupPalette, appearance: AppearancePreferences) {
    val navChoice = setupNavigationChoiceFor(appearance.navigationBarStyle)
    GlassCard(palette, appearance.surfaceStyle) {
        Text(
            tr("Preview"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.primaryText
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.border, RoundedCornerShape(18.dp)),
            shape = RoundedCornerShape(18.dp),
            color = palette.background
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "GitHub Rock",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.primaryText
                )
                Text(
                    "${appearance.themeMode.name} · ${appearance.surfaceStyle.name} · ${navChoice.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText
                )
                val navShape = when (navChoice) {
                    SetupNavigationChoice.Signature, SetupNavigationChoice.GlassDock,
                    SetupNavigationChoice.PillLabel, SetupNavigationChoice.IconOnly -> CircleShape
                    SetupNavigationChoice.Classic, SetupNavigationChoice.GradientBar -> RoundedCornerShape(18.dp)
                    SetupNavigationChoice.DotIndicator -> RoundedCornerShape(24.dp)
                    SetupNavigationChoice.Compact -> RoundedCornerShape(14.dp)
                    else -> RoundedCornerShape(20.dp)
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.border, navShape),
                    shape = navShape,
                    color = palette.surface.copy(
                        alpha = 0.88f
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf(RockIcon.Home, RockIcon.Repositories, RockIcon.Builds, RockIcon.Downloads, RockIcon.Profile)
                            .forEachIndexed { index, icon ->
                                Icon(
                                    icon.vector(selected = index == 0),
                                    contentDescription = null,
                                    tint = if (index == 0) palette.accent else palette.secondaryText,
                                    modifier = Modifier.size(if (navChoice == SetupNavigationChoice.Compact) 18.dp else 22.dp)
                                )
                            }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionsStep(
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
        palette,
        tr("Permissions & configuration"),
        tr("Only allow what you need. Each status below is checked live on this device.")
    )
    GlassCard(palette) {
        PermissionRow(
            palette,
            RockIcon.Notifications.vector(),
            tr("Notifications"),
            tr("Build and download updates. Optional."),
            notificationGranted,
            tr(notificationActionLabel),
            onAllowNotifications
        )
        PermissionRow(
            palette,
            RockIcon.InstallMobile.vector(),
            tr("Install downloaded apps"),
            tr("Lets Android install APKs you download in GitHub Rock. Optional."),
            canInstallPackages,
            tr("Set up"),
            onSetupInstall
        )
    }
    SectionLabel(palette, tr("Configuration check"))
    GlassCard(palette) {
        StatusRow(
            palette,
            RockIcon.AccountCircle.vector(),
            tr("GitHub account"),
            if (connected) {
                if (profileLogin != null) "Connected as @$profileLogin" else tr("Connected")
            } else {
                tr("Not connected yet — sign in later or continue as guest.")
            },
            connected
        )
        StatusRow(
            palette,
            RockIcon.Palette.vector(),
            tr("Appearance"),
            tr("Saved on this device."),
            true
        )
        StatusRow(
            palette,
            RockIcon.Notifications.vector(),
            tr("Notifications"),
            if (notificationGranted) tr("Allowed") else tr("Not allowed — you can enable it later."),
            notificationGranted
        )
        StatusRow(
            palette,
            RockIcon.Download.vector(),
            tr("App installs"),
            if (canInstallPackages) tr("Allowed") else tr("Not allowed — Android will ask when you install."),
            canInstallPackages
        )
    }
}

@Composable
private fun CompleteStep(
    palette: SetupPalette,
    reduceMotion: Boolean,
    connected: Boolean,
    profileLogin: String?,
    notificationGranted: Boolean,
    canInstallPackages: Boolean
) {
    Spacer(Modifier.height(16.dp))
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            RockLogo(palette, size = 96, reduceMotion = reduceMotion)
            Surface(
                shape = CircleShape,
                color = palette.accent,
                modifier = Modifier.scale(if (reduceMotion) 1f else 1f)
            ) {
                    Icon(
                        RockIcon.Check.vector(),
                        contentDescription = tr("Setup complete"),
                        tint = Color.White,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(22.dp)
                    )
            }
        }
        Text(
            tr("You're all set"),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = palette.primaryText,
            textAlign = TextAlign.Center
        )
        Text(
            tr("GitHub Rock is configured and ready."),
            style = MaterialTheme.typography.bodyLarge,
            color = palette.secondaryText,
            textAlign = TextAlign.Center
        )
    }
    GlassCard(palette) {
        StatusRow(
            palette,
            RockIcon.AccountCircle.vector(),
            tr("GitHub account"),
            if (connected) {
                if (profileLogin != null) "Connected as @$profileLogin" else tr("Connected")
            } else {
                tr("Not connected — sign in or continue as guest next.")
            },
            connected
        )
        StatusRow(palette, RockIcon.Palette.vector(), tr("Appearance"), tr("Saved on this device."), true)
        StatusRow(
            palette,
            RockIcon.Notifications.vector(),
            tr("Notifications"),
            if (notificationGranted) tr("Allowed") else tr("Off for now"),
            notificationGranted
        )
        StatusRow(
            palette,
            RockIcon.InstallMobile.vector(),
            tr("App installs"),
            if (canInstallPackages) tr("Allowed") else tr("Android will ask when needed"),
            canInstallPackages
        )
        StatusRow(palette, RockIcon.Check.vector(), tr("Setup"), tr("Complete"), true)
    }
}

@Composable
private fun SectionLabel(palette: SetupPalette, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 4.dp, height = 18.dp)
                .clip(CircleShape)
                .background(palette.accent)
        )
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.primaryText
        )
    }
}

@Composable
private fun ChoiceRow(
    palette: SetupPalette,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SetupCardShape)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.accent else palette.border,
                shape = SetupCardShape
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = if (selected) "$label, selected" else label },
        shape = SetupCardShape,
        color = if (selected) palette.accent.copy(alpha = 0.16f) else palette.surface.copy(alpha = 0.72f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.primaryText
            )
            Surface(
                shape = CircleShape,
                color = if (selected) palette.accent else Color.Transparent,
                modifier = Modifier
                    .size(24.dp)
                    .border(1.5.dp, if (selected) palette.accent else palette.border, CircleShape)
            ) {
                if (selected) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            RockIcon.Check.vector(),
                            contentDescription = tr("Selected"),
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StyleChip(
    palette: SetupPalette,
    label: String,
    value: ThemeStyle,
    selected: ThemeStyle,
    onSelected: (ThemeStyle) -> Unit,
    modifier: Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .border(
                1.dp,
                if (selected == value) palette.accent else palette.border,
                shape
            )
            .clickable { onSelected(value) },
        shape = shape,
        color = if (selected == value) palette.accent.copy(alpha = 0.16f)
        else palette.surface.copy(alpha = 0.72f)
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 15.dp),
            style = MaterialTheme.typography.labelLarge,
            color = palette.primaryText
        )
    }
}

@Composable
private fun StatusRow(
    palette: SetupPalette,
    icon: ImageVector,
    title: String,
    description: String,
    ok: Boolean?
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(shape = CircleShape, color = palette.accent.copy(alpha = 0.13f)) {
            Icon(
                icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.padding(9.dp).size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.primaryText
            )
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText
            )
        }
        if (ok != null) {
            Icon(
                if (ok) RockIcon.Check.vector() else RockIcon.ErrorOutline.vector(),
                contentDescription = if (ok) tr("Ready") else tr("Needs attention"),
                tint = if (ok) palette.accent else palette.secondaryText,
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
    description: String,
    granted: Boolean,
    actionLabel: String,
    action: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(shape = CircleShape, color = palette.accent.copy(alpha = 0.13f)) {
            Icon(
                icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.padding(9.dp).size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.primaryText
            )
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText
            )
        }
        if (granted) {
            Icon(
                RockIcon.Check.vector(),
                contentDescription = tr("Allowed"),
                tint = palette.accent
            )
        } else {
            OutlinedButton(onClick = action, modifier = Modifier.height(48.dp), shape = RoundedCornerShape(12.dp)) {
                Text(actionLabel, color = palette.primaryText)
            }
        }
    }
}
