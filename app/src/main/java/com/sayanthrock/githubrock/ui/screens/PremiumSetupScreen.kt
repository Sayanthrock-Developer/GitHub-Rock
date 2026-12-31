package com.sayanthrock.githubrock.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.settings.AppearancePreferences
import com.sayanthrock.githubrock.data.settings.LoadingStyle
import com.sayanthrock.githubrock.data.settings.NavigationBarStyle
import com.sayanthrock.githubrock.data.settings.RockSurfaceStyle
import com.sayanthrock.githubrock.data.settings.ThemeMode
import com.sayanthrock.githubrock.data.settings.ThemeStyle
import com.sayanthrock.githubrock.notifications.NotificationPermission
import com.sayanthrock.githubrock.ui.DeviceAuthState
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import com.sayanthrock.githubrock.ui.theme.RockBorderWidth
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing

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

private enum class SetupThemeChoice(val label: String) {
    System("System Default"), Light("Light"), Dark("Dark"), Amoled("AMOLED")
}

/**
 * One-screen setup. There are no steps and no scrolling: connect, appearance,
 * navigation and the two real permissions all live on this single screen as
 * compact 48 dp rows, and every choice writes through the existing
 * DataStore-backed preferences. Nothing is required — finishing without
 * connecting simply continues to the login/guest screen.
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
    val colors = MaterialTheme.colorScheme
    // Touch the palette inputs so theme changes recompose this screen.
    val dark = setupUsesDarkPalette(appearance.themeMode, isSystemInDarkTheme())
    val trueBlack = appearance.trueBlack && dark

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

    var copiedCode by rememberSaveable { mutableStateOf<String?>(null) }
    val userCode = auth.code?.userCode
    LaunchedEffect(userCode) {
        if (userCode != null && copiedCode != userCode) {
            clipboard.setText(AnnotatedString(userCode))
            copiedCode = userCode
        }
    }

    val themeChoice = when {
        appearance.themeMode == ThemeMode.System -> SetupThemeChoice.System
        appearance.themeMode == ThemeMode.Light -> SetupThemeChoice.Light
        trueBlack -> SetupThemeChoice.Amoled
        else -> SetupThemeChoice.Dark
    }
    val designChoices = listOf(
        "Signature" to ThemeStyle.RockSignature,
        "Liquid Glass" to ThemeStyle.LiquidGlass,
        "Clean" to ThemeStyle.Clean
    )
    val designLabel = designChoices.firstOrNull { it.second == appearance.themeStyle }?.first
        ?: appearance.themeStyle.name
    val navChoice = setupNavigationChoiceFor(appearance.navigationBarStyle)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        val fontScale = LocalDensity.current.fontScale
        // Tight height or large font: drop only the preview/note. Rows stay
        // 48 dp and text stays readable, so the screen never scrolls.
        val tight = maxHeight < 620.dp || fontScale > 1.15f
        val showPreview = !tight && auth.code == null && auth.error == null
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(RockRadius.md),
                    color = colors.primaryContainer,
                    border = BorderStroke(RockBorderWidth, colors.outlineVariant)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            RockIcon.Code.vector(),
                            contentDescription = tr("GitHub Rock logo"),
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        tr("Set up GitHub Rock"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        tr("Everything on one screen. Nothing is required."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Connect
            SetupCard {
                ConnectSection(
                    auth = auth,
                    connected = connected,
                    profileLogin = profileLogin,
                    loginConfigured = loginConfigured,
                    authLoading = authLoading,
                    codeCopied = userCode != null && copiedCode == userCode,
                    reduceMotion = appearance.reduceMotion,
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
            }

            // Appearance + permissions, one flat list
            SetupCard {
                SelectorRow(
                    icon = RockIcon.Palette.vector(),
                    label = tr("Theme"),
                    value = themeChoice.label,
                    options = SetupThemeChoice.entries.map { it.label },
                    selectedOption = themeChoice.label,
                    onSelect = { label ->
                        when (SetupThemeChoice.entries.first { it.label == label }) {
                            SetupThemeChoice.System -> { onThemeMode(ThemeMode.System); onTrueBlack(false) }
                            SetupThemeChoice.Light -> { onThemeMode(ThemeMode.Light); onTrueBlack(false) }
                            SetupThemeChoice.Dark -> { onThemeMode(ThemeMode.Dark); onTrueBlack(false) }
                            SetupThemeChoice.Amoled -> { onThemeMode(ThemeMode.Dark); onTrueBlack(true) }
                        }
                    }
                )
                RowDivider()
                SelectorRow(
                    icon = RockIcon.Palette.vector(),
                    label = tr("Design style"),
                    value = designLabel,
                    options = designChoices.map { it.first },
                    selectedOption = designLabel,
                    onSelect = { label ->
                        designChoices.firstOrNull { it.first == label }?.let { onThemeStyle(it.second) }
                    }
                )
                RowDivider()
                SelectorRow(
                    icon = RockIcon.Palette.vector(),
                    label = tr("Surface style"),
                    value = appearance.surfaceStyle.name,
                    options = RockSurfaceStyle.entries.map { it.name },
                    selectedOption = appearance.surfaceStyle.name,
                    onSelect = { label ->
                        RockSurfaceStyle.entries.firstOrNull { it.name == label }?.let(onSurfaceStyle)
                    }
                )
                RowDivider()
                SelectorRow(
                    icon = RockIcon.Home.vector(),
                    label = tr("Navigation style"),
                    value = navChoice.label,
                    options = SetupNavigationChoice.entries.map { it.label },
                    selectedOption = navChoice.label,
                    onSelect = { label ->
                        SetupNavigationChoice.entries.firstOrNull { it.label == label }
                            ?.let { onNavigationStyle(it.style) }
                    }
                )
                RowDivider()
                PermissionRow(
                    icon = RockIcon.Notifications.vector(),
                    label = tr("Notifications"),
                    value = if (notificationGranted) tr("Allowed") else tr("Optional"),
                    granted = notificationGranted,
                    actionLabel = if (
                        notificationAction == NotificationPermission.Action.OPEN_SETTINGS
                    ) tr("Open settings") else tr("Allow"),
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
                RowDivider()
                PermissionRow(
                    icon = RockIcon.InstallMobile.vector(),
                    label = tr("Install downloaded apps"),
                    value = if (canInstallPackages) tr("Allowed") else tr("Optional"),
                    granted = canInstallPackages,
                    actionLabel = tr("Set up"),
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

            if (showPreview) {
                PreviewStrip(appearance = appearance, navLabel = navChoice.label)
            }

            Spacer(Modifier.weight(1f))

            Button(
                onClick = onSetupComplete,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Enter GitHub Rock" },
                shape = RoundedCornerShape(RockRadius.sm),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                )
            ) {
                Text(
                    tr("Enter GitHub Rock"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            if (!tight) {
                Text(
                    tr("You can change everything later in Settings."),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun SetupCard(content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RockRadius.md),
        color = colors.surface,
        border = BorderStroke(RockBorderWidth, colors.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xxs)) {
            content()
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun RowIcon(icon: ImageVector) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.size(32.dp),
        shape = RoundedCornerShape(RockRadius.sm),
        color = colors.surfaceContainerHigh
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SelectorRow(
    icon: ImageVector,
    label: String,
    value: String,
    options: List<String>,
    selectedOption: String,
    onSelect: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { expanded = true }
                .semantics {
                    contentDescription = "$label: $value"
                    role = Role.Button
                }
                .padding(vertical = RockSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            RowIcon(icon)
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                RockIcon.ArrowForward.vector(),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            option,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (option == selectedOption) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    },
                    leadingIcon = {
                        if (option == selectedOption) {
                            Icon(RockIcon.Check.vector(), contentDescription = tr("Selected"), modifier = Modifier.size(18.dp))
                        } else {
                            Spacer(Modifier.size(18.dp))
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics {
                            contentDescription = option
                            selected = option == selectedOption
                        }
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    label: String,
    value: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = RockSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        RowIcon(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (granted) {
            Icon(
                RockIcon.Check.vector(),
                contentDescription = tr("Allowed"),
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
        } else {
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "$actionLabel: $label" },
                shape = RoundedCornerShape(RockRadius.sm),
                border = BorderStroke(RockBorderWidth, colors.outlineVariant)
            ) {
                Text(actionLabel, color = colors.onSurface, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ConnectSection(
    auth: DeviceAuthState,
    connected: Boolean,
    profileLogin: String?,
    loginConfigured: Boolean,
    authLoading: Boolean,
    codeCopied: Boolean,
    reduceMotion: Boolean,
    onConnectGitHub: () -> Unit,
    onCancelConnect: () -> Unit,
    onCheckAuthorization: () -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    onCopyCode: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val deviceCode = auth.code
    Column(
        modifier = Modifier.padding(vertical = RockSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
    ) {
        Row(
            modifier = Modifier.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            RowIcon(RockIcon.Security.vector())
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    tr("Connect GitHub"),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    when {
                        connected && profileLogin != null -> "Connected as @$profileLogin"
                        connected -> tr("GitHub account connected")
                        !loginConfigured -> tr("Not configured in this build")
                        else -> tr("Optional — sign in later or continue as guest")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            when {
                connected -> Icon(
                    RockIcon.Check.vector(),
                    contentDescription = tr("Connected"),
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
                deviceCode == null -> Button(
                    onClick = onConnectGitHub,
                    enabled = loginConfigured && !authLoading,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Connect GitHub Account" },
                    shape = RoundedCornerShape(RockRadius.sm),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text(
                        if (auth.error != null) tr("Try again") else tr("Connect"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
        if (deviceCode != null && !connected) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
            ) {
                Text(
                    deviceCode.userCode,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                    modifier = Modifier.semantics {
                        contentDescription = "One-time code ${deviceCode.userCode}"
                    }
                )
                Text(
                    if (codeCopied) tr("Code copied. Paste it on GitHub.")
                    else tr("Copy the code, then open GitHub."),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                Button(
                    onClick = { onOpenGitHubUrl(deviceCode.verificationUri) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Open GitHub authorization" },
                    shape = RoundedCornerShape(RockRadius.sm),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text(tr("Open GitHub"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onCopyCode,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(RockRadius.sm),
                    border = BorderStroke(RockBorderWidth, colors.outlineVariant)
                ) {
                    Text(tr("Copy code"), color = colors.onSurface, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onCheckAuthorization,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(RockRadius.sm),
                    border = BorderStroke(RockBorderWidth, colors.outlineVariant)
                ) {
                    Text(tr("Check status"), color = colors.onSurface, maxLines = 1)
                }
            }
            TextButton(
                onClick = onCancelConnect,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .heightIn(min = 48.dp)
            ) {
                Text(tr("Cancel"), color = colors.onSurfaceVariant)
            }
        } else {
            auth.error?.let { error ->
                Text(
                    error,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (authLoading || auth.status != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                ) {
                    AppLoadingIndicator(
                        compact = true,
                        style = LoadingStyle.RockRing,
                        reduceMotion = reduceMotion
                    )
                    Text(
                        auth.status ?: tr("Connecting…"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (authLoading) {
                        TextButton(onClick = onCancelConnect, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(tr("Cancel"), color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewStrip(appearance: AppearancePreferences, navLabel: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RockRadius.md),
        color = colors.surfaceContainerLow,
        border = BorderStroke(RockBorderWidth, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Text(
                tr("Preview"),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                "${appearance.themeMode.name} · ${appearance.surfaceStyle.name} · $navLabel",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            listOf(RockIcon.Home, RockIcon.Repositories, RockIcon.Builds, RockIcon.Downloads, RockIcon.Profile)
                .forEachIndexed { index, icon ->
                    Icon(
                        icon.vector(selected = index == 0),
                        contentDescription = null,
                        tint = if (index == 0) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
        }
    }
}
