package com.sayanthrock.githubrock.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.core.model.DeviceCodeResponse
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.auth.GitHubAppConfig
import com.sayanthrock.githubrock.ui.DeviceAuthState
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.theme.RockBorderWidth
import com.sayanthrock.githubrock.ui.theme.RockElevation
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import kotlinx.coroutines.delay

private data class PermissionItem(val title: String, val description: String)

private val permissionItems = listOf(
    PermissionItem("Repositories", "Access the repositories you authorize GitHub Rock to use."),
    PermissionItem("Issues & pull requests", "Work with issue and pull request data."),
    PermissionItem("Actions / Builds", "View and manage supported GitHub Actions workflows."),
    PermissionItem("Releases & downloads", "Access release assets and download information."),
    PermissionItem("Profile & notifications", "Read your profile and supported notification data.")
)

@Composable
fun LoginScreenV2(
    configured: Boolean,
    loading: Boolean,
    auth: DeviceAuthState,
    onLogin: () -> Unit,
    onDeviceCodeLogin: () -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    onCheckAuthorization: () -> Unit,
    onGuest: () -> Unit,
    onBrowserLogin: () -> Unit = onLogin,
    browserLoginConfigured: Boolean = false,
    onCancelBrowserLogin: () -> Unit = {},
    onTokenLogin: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val code = auth.code
    val authorizationUrl = auth.authorizationUrl
    var copiedDeviceCode by remember { mutableStateOf<String?>(null) }
    var manualCopyConfirmed by remember(code?.deviceCode) { mutableStateOf(false) }
    var openedGitHub by remember(code?.deviceCode) { mutableStateOf(false) }
    var remainingSeconds by remember(code?.deviceCode, code?.expiresIn) {
        mutableStateOf(code?.expiresIn?.toLong()?.coerceAtLeast(0L) ?: 0L)
    }

    fun copyCodeToClipboard(userCode: String) {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("GitHub verification code", userCode))
        }
    }

    LaunchedEffect(code?.deviceCode) {
        val deviceCode = code?.deviceCode ?: return@LaunchedEffect
        if (copiedDeviceCode == deviceCode) return@LaunchedEffect
        val userCode = code.userCode.takeIf(String::isNotBlank) ?: return@LaunchedEffect
        copyCodeToClipboard(userCode)
        copiedDeviceCode = deviceCode
    }

    LaunchedEffect(code?.deviceCode, code?.expiresIn) {
        val current = code ?: run {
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(WindowInsets.navigationBars.asPaddingValues())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RockSpacing.md, vertical = RockSpacing.lg)
                .animateContentSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RockSpacing.md)
        ) {
            RockGitHubHeroLockup(
                title = tr("GitHub Rock"),
                subtitle = tr("Your GitHub. Your style."),
                showBridge = true,
                compact = code != null || authorizationUrl != null
            )

            AnimatedVisibility(
                visible = code == null && authorizationUrl == null && auth.error == null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                ExpressTrustStrip()
            }

            AnimatedVisibility(visible = authorizationUrl != null, enter = fadeIn(), exit = fadeOut()) {
                BrowserAuthorizationCard(
                    authorizationUrl = authorizationUrl,
                    status = auth.status,
                    onOpen = onOpenGitHubUrl,
                    onRestart = onBrowserLogin,
                    onCancel = onCancelBrowserLogin,
                    cancelText = tr("Cancel browser sign-in")
                )
            }

            AnimatedVisibility(visible = code != null, enter = fadeIn(), exit = fadeOut()) {
                if (code != null) {
                    AuthorizationCard(
                        code = code,
                        loading = loading,
                        status = auth.status,
                        onCheckAuthorization = onCheckAuthorization,
                        onOpenGitHubUrl = { url ->
                            openedGitHub = true
                            onOpenGitHubUrl(url)
                        },
                        onCopyCode = {
                            copyCodeToClipboard(code.userCode)
                            copiedDeviceCode = code.deviceCode
                            manualCopyConfirmed = true
                        },
                        copied = copiedDeviceCode == code.deviceCode || manualCopyConfirmed,
                        openedGitHub = openedGitHub,
                        remainingSeconds = remainingSeconds,
                        onRestart = onDeviceCodeLogin,
                        onGuest = onGuest
                    )
                }
            }

            AnimatedVisibility(
                visible = authorizationUrl == null && code == null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                when {
                    auth.error != null -> ErrorCard(
                        message = auth.error,
                        onRetry = when {
                            auth.retryWithToken -> onCancelBrowserLogin
                            auth.retryWithBrowser && browserLoginConfigured -> onBrowserLogin
                            else -> onDeviceCodeLogin
                        },
                        onBackToOptions = onCancelBrowserLogin,
                        onGuest = onGuest
                    )
                    else -> WelcomeCard(
                        configured = configured,
                        loading = loading,
                        status = auth.status,
                        onDeviceCodeLogin = onDeviceCodeLogin,
                        onGuest = onGuest,
                        onBrowserLogin = onBrowserLogin,
                        browserLoginConfigured = browserLoginConfigured,
                        onTokenLogin = onTokenLogin,
                        onOpenGitHubUrl = onOpenGitHubUrl
                    )
                }
            }

            PolicyFooterLinks(
                onOpenUrl = onOpenGitHubUrl,
                caption = tr("GitHub Rock · secure developer access")
            )
        }
    }
}

@Composable
private fun WelcomeCard(
    configured: Boolean,
    loading: Boolean,
    status: String?,
    onDeviceCodeLogin: () -> Unit,
    onGuest: () -> Unit,
    onBrowserLogin: () -> Unit,
    browserLoginConfigured: Boolean,
    onTokenLogin: (String) -> Unit = {},
    onOpenGitHubUrl: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var tokenExpanded by remember { mutableStateOf(false) }
    var permissionsExpanded by remember { mutableStateOf(false) }
    var token by remember { mutableStateOf("") }

    fun pasteTokenFromClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val pasted = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
            ?.trim()
            .orEmpty()
        if (pasted.isNotEmpty()) token = pasted
    }

    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        ExpressBentoCard(
            contentPadding = PaddingValues(RockSpacing.lg)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = tr("Application Login"),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
                ExpressStatusPill(
                    label = tr("FAST"),
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer
                )
            }
            Text(
                text = tr("Sign in securely with GitHub. GitHub Rock never asks for your GitHub password."),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )

            SecurityRow()

            // Primary fast login: official GitHub logo + one-time Device Flow.
            GitHubPrimaryButton(
                label = if (loading) tr("Preparing sign-in…") else tr("Continue with GitHub"),
                onClick = onDeviceCodeLogin,
                enabled = configured && !loading,
                loading = loading,
                semanticsLabel = "Continue with GitHub",
                trailingIcon = RockIcon.ArrowForward.vector()
            )
            if (loading && !status.isNullOrBlank()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
                ) {
                    AppLoadingIndicator(compact = true)
                    Text(
                        text = status,
                        color = colors.primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Text(
                text = tr("Quick sign-in · approve the pre-filled one-time code on GitHub and return to the app."),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )

            HorizontalDivider(color = colors.outlineVariant)

            ExpressSectionLabel(text = tr("Supported login options"))

            // Responsive 2-column Bento row for fast sign-in methods.
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val twoColumns = browserLoginConfigured && maxWidth >= 340.dp
                if (twoColumns) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                    ) {
                        QuickMethodTile(
                            title = tr("One-time code"),
                            subtitle = tr("Enter the code on GitHub"),
                            leadingIcon = null,
                            useGitHubMark = true,
                            enabled = configured && !loading,
                            semanticsLabel = "Sign in with a one-time code",
                            onClick = onDeviceCodeLogin,
                            modifier = Modifier.weight(1f)
                        )
                        QuickMethodTile(
                            title = tr("Browser sign-in"),
                            subtitle = tr("Approve in browser"),
                            leadingIcon = RockIcon.OpenInBrowser.vector(),
                            useGitHubMark = false,
                            enabled = !loading,
                            semanticsLabel = "Sign in in browser",
                            onClick = onBrowserLogin,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                        QuickMethodRow(
                            title = tr("One-time code"),
                            subtitle = tr("Enter the code on GitHub"),
                            leadingIcon = null,
                            useGitHubMark = true,
                            enabled = configured && !loading,
                            semanticsLabel = "Sign in with a one-time code",
                            onClick = onDeviceCodeLogin
                        )
                        if (browserLoginConfigured) {
                            QuickMethodRow(
                                title = tr("Browser sign-in"),
                                subtitle = tr("Approve on GitHub in your browser"),
                                leadingIcon = RockIcon.OpenInBrowser.vector(),
                                useGitHubMark = false,
                                enabled = !loading,
                                semanticsLabel = "Sign in in browser",
                                onClick = onBrowserLogin
                            )
                        }
                    }
                }
            }

            // Expandable last-resort PAT option with one-tap clipboard paste.
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Sign in with a personal access token" },
                shape = RoundedCornerShape(RockRadius.md),
                color = colors.surfaceContainer,
                border = BorderStroke(RockBorderWidth, colors.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(RockRadius.sm))
                            .clickable(enabled = !loading, role = Role.Button) {
                                tokenExpanded = !tokenExpanded
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                    ) {
                        Surface(
                            modifier = Modifier.size(36.dp),
                            shape = RoundedCornerShape(RockRadius.sm),
                            color = colors.surfaceContainerHighest
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = RockIcon.Lock.vector(),
                                    contentDescription = null,
                                    tint = colors.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("Personal access token"),
                                color = colors.onSurface,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = tr("Paste a token created on GitHub"),
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Icon(
                            imageVector = if (tokenExpanded) RockIcon.ExpandLess.vector() else RockIcon.ExpandMore.vector(),
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    AnimatedVisibility(
                        visible = tokenExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier.padding(top = RockSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                        ) {
                            OutlinedTextField(
                                value = token,
                                onValueChange = { token = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "GitHub personal access token" },
                                label = { Text(tr("Token")) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                enabled = !loading,
                                trailingIcon = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (token.isNotEmpty()) {
                                            IconButton(
                                                onClick = { token = "" },
                                                enabled = !loading
                                            ) {
                                                Icon(
                                                    imageVector = RockIcon.Close.vector(),
                                                    contentDescription = tr("Clear token"),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = ::pasteTokenFromClipboard,
                                            enabled = !loading
                                        ) {
                                            Icon(
                                                imageVector = RockIcon.Copy.vector(),
                                                contentDescription = tr("Paste token from clipboard"),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            )
                            Text(
                                text = tr("The token is checked with GitHub and stored encrypted on this device via Android Keystore. Never send it in chat."),
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        val submitted = token
                                        token = ""
                                        onTokenLogin(submitted)
                                    },
                                    enabled = token.isNotBlank() && !loading,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .semantics { contentDescription = "Sign in with token" },
                                    shape = RoundedCornerShape(RockRadius.md),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primary,
                                        contentColor = colors.onPrimary
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(
                                        defaultElevation = RockElevation.flat
                                    )
                                ) {
                                    Text(tr("Sign in with token"), fontWeight = FontWeight.Bold)
                                }
                                TextButton(
                                    onClick = { onOpenGitHubUrl(GitHubAppConfig.personalAccessTokensUrl) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = tr("Create token"),
                                        color = colors.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!configured) {
                Surface(
                    shape = RoundedCornerShape(RockRadius.md),
                    color = colors.errorContainer.copy(alpha = 0.65f),
                    border = BorderStroke(RockBorderWidth, colors.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = tr("GitHub authorization is not configured in this build. Public repository access remains available."),
                        color = colors.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(RockSpacing.sm)
                    )
                }
            }

            // Clear guest/public access option for fast exploration & Play review.
            Surface(
                onClick = onGuest,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .semantics { contentDescription = "Continue with public repositories" },
                shape = RoundedCornerShape(RockRadius.md),
                color = colors.surface,
                border = BorderStroke(RockBorderWidth, colors.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                ) {
                    Icon(
                        imageVector = RockIcon.Public.vector(),
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("Continue without an account"),
                            color = colors.onSurface,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = tr("Browse public repositories, releases & downloads"),
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Icon(
                        imageVector = RockIcon.ChevronRight.vector(),
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Collapsible transparency card describing GitHub permissions requested.
        ExpressBentoCard(contentPadding = PaddingValues(horizontal = RockSpacing.md, vertical = RockSpacing.xs)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(RockRadius.sm))
                    .clickable(role = Role.Button) { permissionsExpanded = !permissionsExpanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    Icon(
                        imageVector = RockIcon.Info.vector(),
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = tr("What authorization enables"),
                        color = colors.onSurface,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Icon(
                    imageVector = if (permissionsExpanded) RockIcon.ExpandLess.vector() else RockIcon.ExpandMore.vector(),
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            AnimatedVisibility(
                visible = permissionsExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier.padding(bottom = RockSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    PermissionList()
                    TextButton(
                        onClick = { onOpenGitHubUrl(GitHubAppConfig.authorizedAppsUrl) },
                        modifier = Modifier
                            .align(Alignment.Start)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = tr("Manage or revoke access on GitHub"),
                            color = colors.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickMethodTile(
    title: String,
    subtitle: String,
    leadingIcon: ImageVector?,
    useGitHubMark: Boolean,
    enabled: Boolean,
    semanticsLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 84.dp)
            .semantics { contentDescription = semanticsLabel },
        shape = RoundedCornerShape(RockRadius.md),
        color = colors.surfaceContainer,
        border = BorderStroke(RockBorderWidth, colors.outlineVariant)
    ) {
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
                    modifier = Modifier.size(32.dp),
                    shape = RoundedCornerShape(RockRadius.sm),
                    color = colors.surfaceContainerHighest
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (useGitHubMark) {
                            GitHubMarkIcon(
                                size = 18.dp,
                                tint = if (enabled) colors.onSurface else colors.onSurfaceVariant
                            )
                        } else if (leadingIcon != null) {
                            Icon(
                                imageVector = leadingIcon,
                                contentDescription = null,
                                tint = if (enabled) colors.onSurface else colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Icon(
                    imageVector = RockIcon.ArrowForward.vector(),
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickMethodRow(
    title: String,
    subtitle: String,
    leadingIcon: ImageVector?,
    useGitHubMark: Boolean,
    enabled: Boolean,
    semanticsLabel: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics { contentDescription = semanticsLabel },
        shape = RoundedCornerShape(RockRadius.md),
        color = colors.surfaceContainer,
        border = BorderStroke(RockBorderWidth, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = RoundedCornerShape(RockRadius.sm),
                color = colors.surfaceContainerHighest
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (useGitHubMark) {
                        GitHubMarkIcon(
                            size = 18.dp,
                            tint = if (enabled) colors.onSurface else colors.onSurfaceVariant
                        )
                    } else if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = if (enabled) colors.onSurface else colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Icon(
                imageVector = RockIcon.ArrowForward.vector(),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PermissionList() {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        permissionItems.forEach { item ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
            ) {
                Surface(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
                    shape = CircleShape,
                    color = colors.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = RockIcon.Check.vector(),
                            contentDescription = null,
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = tr(item.title),
                        color = colors.onSurface,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = tr(item.description),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun SecurityRow() {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(RockRadius.md),
        color = colors.surfaceContainer,
        border = BorderStroke(RockBorderWidth, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(RockSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(RockRadius.sm),
                color = colors.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = RockIcon.Security.vector(),
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tr("Secure application login"),
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = tr("Device Flow · no OAuth client secret in the app"),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Icon(
                imageVector = RockIcon.Check.vector(),
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun BrowserAuthorizationCard(
    authorizationUrl: String?,
    status: String?,
    onOpen: (String) -> Unit,
    onRestart: () -> Unit,
    title: String = "Waiting for GitHub",
    openText: String = "Open GitHub authorization",
    waitingText: String = "Authorization is waiting for your GitHub approval.",
    onCancel: (() -> Unit)? = null,
    cancelText: String = "Cancel sign-in"
) {
    val colors = MaterialTheme.colorScheme
    val url = authorizationUrl ?: return
    ExpressBentoCard(contentPadding = PaddingValues(RockSpacing.lg)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(RockRadius.sm),
                color = colors.surfaceContainerHighest,
                border = BorderStroke(RockBorderWidth, colors.outlineVariant)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    GitHubMarkIcon(size = 24.dp, tint = colors.onSurface)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr(title),
                    color = colors.onSurface,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = status ?: tr("Approve GitHub Rock in your browser. Return to the app when authorization is complete."),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(RockRadius.md),
            color = colors.surfaceContainer,
            border = BorderStroke(RockBorderWidth, colors.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(RockSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                AppLoadingIndicator(compact = true)
                Text(
                    text = tr(waitingText),
                    color = colors.onSurface,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
        }
        GitHubPrimaryButton(
            label = tr(openText),
            onClick = { onOpen(url) },
            semanticsLabel = "$openText page again",
            trailingIcon = RockIcon.OpenInBrowser.vector()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            TextButton(
                onClick = onRestart,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text(tr("Start over"), color = colors.onSurfaceVariant)
            }
            if (onCancel != null) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(cancelText, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun AuthorizationCard(
    code: DeviceCodeResponse,
    loading: Boolean,
    status: String?,
    onCheckAuthorization: () -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    onCopyCode: () -> Unit,
    copied: Boolean,
    openedGitHub: Boolean,
    remainingSeconds: Long,
    onRestart: () -> Unit,
    onGuest: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ExpressBentoCard(contentPadding = PaddingValues(RockSpacing.lg)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(RockRadius.sm),
                color = colors.surfaceContainerHighest,
                border = BorderStroke(RockBorderWidth, colors.outlineVariant)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    GitHubMarkIcon(size = 24.dp, tint = colors.onSurface)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("Authorize GitHub Rock"),
                    color = colors.onSurface,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = status ?: tr("Complete the one-time authorization in GitHub."),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        DeviceCodeHeroPanel(
            userCode = code.userCode,
            remainingSeconds = remainingSeconds,
            copied = copied,
            openedGitHub = openedGitHub,
            onCopyCode = onCopyCode
        )

        GitHubPrimaryButton(
            label = tr("Open GitHub authorization"),
            onClick = { onOpenGitHubUrl(code.directVerificationUri) },
            semanticsLabel = "Open GitHub authorization page",
            trailingIcon = RockIcon.OpenInBrowser.vector()
        )

        Button(
            onClick = onCheckAuthorization,
            enabled = !loading,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .semantics { contentDescription = "Check GitHub authorization" },
            shape = RoundedCornerShape(RockRadius.md),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.surfaceContainerHigh,
                contentColor = colors.onSurface
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = RockElevation.flat)
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = colors.primary
                )
            } else {
                Icon(
                    imageVector = RockIcon.Check.vector(),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(RockSpacing.xs))
            Text(
                text = if (loading) tr("Checking authorization…") else tr("I already authorized"),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            OutlinedButton(
                onClick = onCopyCode,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Copy GitHub verification code" },
                shape = RoundedCornerShape(RockRadius.md),
                border = BorderStroke(RockBorderWidth, colors.outlineVariant)
            ) {
                Icon(
                    imageVector = if (copied) RockIcon.Check.vector() else RockIcon.Copy.vector(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (copied) colors.primary else colors.onSurface
                )
                Spacer(Modifier.width(RockSpacing.xxs))
                Text(
                    text = if (copied) tr("Copied") else tr("Copy code"),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onRestart,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text(tr("Start over"), color = colors.onSurfaceVariant)
            }
        }

        TextButton(
            onClick = onGuest,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .heightIn(min = 48.dp)
        ) {
            Text(
                text = tr("Continue without an account"),
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ErrorCard(
    message: String,
    onRetry: () -> Unit,
    onBackToOptions: () -> Unit = {},
    onGuest: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    ExpressBentoCard(contentPadding = PaddingValues(RockSpacing.lg)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = CircleShape,
                color = colors.errorContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = RockIcon.Error.vector(),
                        contentDescription = null,
                        tint = colors.onErrorContainer,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Text(
                text = tr("Authorization needs another try"),
                color = colors.onSurface,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .semantics { contentDescription = "Retry GitHub authorization" },
                shape = RoundedCornerShape(RockRadius.md),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = RockElevation.flat)
            ) {
                Icon(imageVector = RockIcon.Refresh.vector(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(RockSpacing.xs))
                Text(tr("Try again"), fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onBackToOptions,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Back to login options" },
                shape = RoundedCornerShape(RockRadius.md),
                border = BorderStroke(RockBorderWidth, colors.outlineVariant)
            ) {
                Text(tr("Back to login options"), fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            }
            if (onGuest != null) {
                TextButton(
                    onClick = onGuest,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("Continue without an account"), color = colors.onSurfaceVariant)
                }
            }
        }
    }
}
