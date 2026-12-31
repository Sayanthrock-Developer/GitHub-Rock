package com.sayanthrock.githubrock.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sayanthrock.githubrock.core.model.DeviceCodeResponse
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.DeviceAuthState
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import com.sayanthrock.githubrock.ui.theme.RockBorderWidth
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import kotlinx.coroutines.delay

/**
 * One-screen login. No scrolling: every real sign-in option fits on a small
 * phone, and the layout only sheds non-essential text (never touch targets,
 * which stay at least 48 dp) when the height or the system font scale is
 * tight. The keyboard is the only thing that may push content, via imePadding.
 */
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
    val code = auth.code
    val authorizationUrl = auth.authorizationUrl
    var copiedDeviceCode by remember { mutableStateOf<String?>(null) }
    var remainingSeconds by remember { mutableStateOf(0L) }
    var tokenExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(code?.deviceCode) {
        val deviceCode = code?.deviceCode ?: return@LaunchedEffect
        if (copiedDeviceCode == deviceCode) return@LaunchedEffect
        val userCode = code.userCode.takeIf(String::isNotBlank) ?: return@LaunchedEffect
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("GitHub verification code", userCode))
        copiedDeviceCode = deviceCode
    }

    LaunchedEffect(code?.deviceCode, code?.expiresIn) {
        val current = code ?: run { remainingSeconds = 0L; return@LaunchedEffect }
        val deadline = System.currentTimeMillis() + current.expiresIn.coerceAtLeast(0) * 1_000L
        while (true) {
            val remaining = ((deadline - System.currentTimeMillis()) / 1_000L).coerceAtLeast(0L)
            remainingSeconds = remaining
            if (remaining == 0L) break
            delay(1_000L)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
    ) {
        val fontScale = LocalDensity.current.fontScale
        // Tight = small height or large system font. Only decoration is
        // dropped; every control keeps its 48 dp touch target and readable
        // text, so nothing needs scrolling even at large font scales.
        val tight = maxHeight < 600.dp || fontScale > 1.15f
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            if (!tokenExpanded) {
                RockLogoHeader(tight = tight)
            }
            when {
                authorizationUrl != null -> BrowserAuthorizationCard(
                    authorizationUrl = authorizationUrl,
                    status = auth.status,
                    onOpen = onOpenGitHubUrl,
                    onRestart = onBrowserLogin,
                    onCancel = onCancelBrowserLogin,
                    tight = tight
                )
                code != null -> AuthorizationCard(
                    code = code,
                    loading = loading,
                    status = auth.status,
                    onCheckAuthorization = onCheckAuthorization,
                    onOpenGitHubUrl = onOpenGitHubUrl,
                    context = context,
                    copied = copiedDeviceCode == code.deviceCode,
                    remainingSeconds = remainingSeconds,
                    onRestart = onDeviceCodeLogin,
                    onGuest = onGuest,
                    tight = tight
                )
                auth.error != null -> ErrorCard(
                    message = auth.error,
                    onRetry = when {
                        auth.retryWithToken -> onCancelBrowserLogin
                        auth.retryWithBrowser && browserLoginConfigured -> onBrowserLogin
                        else -> onDeviceCodeLogin
                    },
                    onBackToOptions = onCancelBrowserLogin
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
                    onOpenGitHubUrl = onOpenGitHubUrl,
                    tokenExpanded = tokenExpanded,
                    onTokenExpandedChange = { tokenExpanded = it },
                    tight = tight
                )
            }
            if (!tight && !tokenExpanded) {
                Text(
                    tr("GitHub Rock · secure developer access"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RockLogoHeader(tight: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        Surface(
            modifier = Modifier.size(if (tight) 40.dp else 48.dp),
            shape = RoundedCornerShape(RockRadius.md),
            color = colors.primaryContainer,
            border = BorderStroke(RockBorderWidth, colors.outlineVariant)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    RockIcon.Code.vector(),
                    contentDescription = tr("GitHub Rock"),
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Column {
            Text(
                tr("GitHub Rock"),
                style = MaterialTheme.typography.titleLarge,
                color = colors.onBackground,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.semantics { heading() }
            )
            if (!tight) {
                Text(
                    tr("Your GitHub. Your style."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FlatCard(content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RockRadius.md),
        color = colors.surface,
        border = BorderStroke(RockBorderWidth, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(RockSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) { content() }
    }
}

@Composable
private fun LoginOptionRow(
    icon: RockIcon,
    title: String,
    subtitle: String,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                contentDescription = description
                role = Role.Button
            },
        shape = RoundedCornerShape(RockRadius.sm),
        color = colors.surfaceContainerHigh,
        border = BorderStroke(RockBorderWidth, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Icon(icon.vector(), contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(RockIcon.ArrowForward.vector(), contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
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
    onTokenLogin: (String) -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    tokenExpanded: Boolean,
    onTokenExpandedChange: (Boolean) -> Unit,
    tight: Boolean
) {
    val colors = MaterialTheme.colorScheme
    var token by remember { mutableStateOf("") }
    FlatCard {
        Text(
            tr("Application Login"),
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.semantics { heading() }
        )
        if (!tokenExpanded) {
            Text(
                tr("Sign in securely with GitHub. GitHub Rock never asks for your GitHub password."),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (tight) 2 else 3,
                overflow = TextOverflow.Ellipsis
            )
            // Primary: one-time device code with automatic polling. Never
            // blocked by the optional browser OAuth backend configuration.
            Button(
                onClick = onDeviceCodeLogin,
                enabled = configured && !loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Continue with GitHub" },
                shape = RoundedCornerShape(RockRadius.sm),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.onPrimary)
                } else {
                    Icon(RockIcon.Security.vector(), contentDescription = null, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(RockSpacing.xs))
                Text(
                    if (loading) "Preparing sign-in…" else "Continue with GitHub",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            if (loading && !status.isNullOrBlank()) {
                Text(
                    status,
                    color = colors.primary,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            LoginOptionRow(
                icon = RockIcon.Security,
                title = tr("One-time code"),
                subtitle = tr("Enter the code on GitHub"),
                description = "Sign in with a one-time code",
                enabled = configured && !loading,
                onClick = onDeviceCodeLogin
            )
            // Optional browser OAuth, only when its backend is configured so
            // it can never appear as a dead option.
            if (browserLoginConfigured) {
                LoginOptionRow(
                    icon = RockIcon.OpenInBrowser,
                    title = tr("Browser sign-in"),
                    subtitle = tr("Approve on GitHub in your browser"),
                    description = "Sign in in browser",
                    enabled = !loading,
                    onClick = onBrowserLogin
                )
            }
        }
        // Personal access token paste.
        LoginOptionRow(
            icon = RockIcon.Security,
            title = tr("Personal access token"),
            subtitle = tr("Paste a token created on GitHub"),
            description = "Sign in with a personal access token",
            enabled = !loading,
            onClick = { onTokenExpandedChange(!tokenExpanded) }
        )
        if (tokenExpanded) {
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
                enabled = !loading
            )
            Text(
                tr("The token is checked with GitHub and stored encrypted on this device. Never send it in chat."),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Button(
                onClick = { onTokenLogin(token); token = "" },
                enabled = token.isNotBlank() && !loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Sign in with token" },
                shape = RoundedCornerShape(RockRadius.sm),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
            ) {
                Text(tr("Sign in with token"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            TextButton(
                onClick = { onOpenGitHubUrl("https://github.com/settings/tokens") },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .heightIn(min = 48.dp)
            ) {
                Text(tr("Create a token on GitHub"), color = colors.primary, fontWeight = FontWeight.SemiBold)
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
        TextButton(
            onClick = onGuest,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { contentDescription = "Continue with public repositories" }
        ) {
            Text(
                tr("Continue without an account"),
                color = colors.onSurface,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
        if (!configured) {
            Text(
                tr("GitHub authorization is not configured in this build. Public repository access remains available."),
                color = colors.error,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BrowserAuthorizationCard(
    authorizationUrl: String,
    status: String?,
    onOpen: (String) -> Unit,
    onRestart: () -> Unit,
    onCancel: () -> Unit,
    tight: Boolean
) {
    val colors = MaterialTheme.colorScheme
    FlatCard {
        Text(
            tr("Waiting for GitHub"),
            color = colors.onSurface,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            status ?: "Approve GitHub Rock in your browser. Return to the app when authorization is complete.",
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = if (tight) 2 else 3,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            AppLoadingIndicator(compact = true)
            Text(
                tr("Authorization is waiting for your GitHub approval."),
                color = colors.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Button(
            onClick = { onOpen(authorizationUrl) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { contentDescription = "Open GitHub authorization page again" },
            shape = RoundedCornerShape(RockRadius.sm),
            colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
        ) {
            Icon(RockIcon.OpenInBrowser.vector(), contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(RockSpacing.xs))
            Text(tr("Open GitHub authorization"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = onRestart, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("Start over"), color = colors.onSurfaceVariant)
            }
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("Cancel browser sign-in"), color = colors.onSurfaceVariant)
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
    context: Context,
    copied: Boolean,
    remainingSeconds: Long,
    onRestart: () -> Unit,
    onGuest: () -> Unit,
    tight: Boolean
) {
    val colors = MaterialTheme.colorScheme
    FlatCard {
        Text(
            tr("Authorize GitHub Rock"),
            color = colors.onSurface,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            status ?: "Complete the one-time authorization in GitHub.",
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = if (tight) 2 else 3,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(RockRadius.sm),
            color = colors.surfaceContainerLow,
            border = BorderStroke(RockBorderWidth, colors.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
            ) {
                Text(
                    tr("ONE-TIME CODE"),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.5.sp
                )
                Text(
                    code.userCode,
                    color = colors.onSurface,
                    fontSize = 28.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    maxLines = 1,
                    modifier = Modifier.semantics { contentDescription = "One-time code ${code.userCode}" }
                )
                val minutes = remainingSeconds / 60
                val seconds = remainingSeconds % 60
                Text(
                    if (remainingSeconds > 0L) "Expires in %02d:%02d".format(minutes, seconds) else "Code expired",
                    color = if (remainingSeconds > 0L) colors.onSurfaceVariant else colors.error,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("GitHub verification code", code.userCode))
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Copy GitHub verification code" }
                ) {
                    Icon(RockIcon.Copy.vector(), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(RockSpacing.xs))
                    Text(if (copied) "Copied automatically" else "Copy code")
                }
            }
        }
        Button(
            onClick = { onOpenGitHubUrl(code.directVerificationUri) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { contentDescription = "Open GitHub authorization page" },
            shape = RoundedCornerShape(RockRadius.sm),
            colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
        ) {
            Icon(RockIcon.OpenInBrowser.vector(), contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(RockSpacing.xs))
            Text(tr("Open GitHub authorization"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        OutlinedButton(
            onClick = onCheckAuthorization,
            enabled = !loading,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { contentDescription = "Check GitHub authorization" },
            shape = RoundedCornerShape(RockRadius.sm),
            border = BorderStroke(RockBorderWidth, colors.outlineVariant)
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.primary)
            } else {
                Icon(RockIcon.Check.vector(), contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(RockSpacing.xs))
            Text(
                if (loading) "Checking authorization…" else "I already authorized",
                color = colors.onSurface,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = onRestart, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("Start over"), color = colors.onSurfaceVariant)
            }
            TextButton(onClick = onGuest, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("Continue without an account"), color = colors.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit, onBackToOptions: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FlatCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Icon(RockIcon.Error.vector(), contentDescription = null, tint = colors.error, modifier = Modifier.size(24.dp))
            Text(
                tr("Authorization needs another try"),
                color = colors.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }
            )
        }
        Text(
            message,
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
        Button(
            onClick = onRetry,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { contentDescription = "Retry GitHub authorization" },
            shape = RoundedCornerShape(RockRadius.sm),
            colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
        ) {
            Text(tr("Try again"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
        OutlinedButton(
            onClick = onBackToOptions,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { contentDescription = "Back to login options" },
            shape = RoundedCornerShape(RockRadius.sm),
            border = BorderStroke(RockBorderWidth, colors.outlineVariant)
        ) {
            Text(tr("Back to login options"), color = colors.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}
