package com.sayanthrock.githubrock.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sayanthrock.githubrock.core.navigation.GitHubExternalLinkLauncher
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.notifications.NotificationPermission
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.theme.RockBorderWidth
import com.sayanthrock.githubrock.ui.theme.RockElevation
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing

@Composable
fun SetupGuardScreen(
    onSetupComplete: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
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

    val ready = notificationGranted && canInstallPackages

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RockSpacing.md, vertical = RockSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
            ) {
                RockBrandMark(size = 48.dp, radius = RockRadius.md)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Setup"),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = tr("Get GitHub Rock ready"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground
                    )
                }
                Surface(
                    shape = RoundedCornerShape(RockRadius.sm),
                    color = colors.surfaceContainerHigh,
                    border = BorderStroke(RockBorderWidth, colors.outlineVariant),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        GitHubMarkIcon(size = 20.dp, tint = colors.onSurface)
                    }
                }
            }

            Text(
                text = tr("All permissions below are optional. GitHub Rock works without them, and you can change each one anytime in Android Settings."),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )

            ExpressBentoCard(contentPadding = PaddingValues(RockSpacing.md)) {
                SetupGuardPermissionRow(
                    icon = RockIcon.Notifications.vector(),
                    title = tr("Notifications"),
                    badge = tr("OPTIONAL"),
                    description = tr("Builds, downloads and important activity."),
                    granted = notificationGranted,
                    actionLabel = tr(
                        if (notificationAction == NotificationPermission.Action.OPEN_SETTINGS) "Open settings" else "Allow"
                    ),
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
                HorizontalDivider(color = colors.outlineVariant)
                SetupGuardPermissionRow(
                    icon = RockIcon.Download.vector(),
                    title = tr("Install downloaded apps"),
                    badge = tr("OUTSIDE PLAY ONLY"),
                    description = tr("Only needed if you manually install APKs downloaded from GitHub releases. Leave off when using Google Play."),
                    granted = canInstallPackages,
                    actionLabel = tr("Settings"),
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

            ExpressBentoCard(contentPadding = PaddingValues(RockSpacing.md)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                ) {
                    Surface(
                        shape = RoundedCornerShape(RockRadius.sm),
                        color = if (ready) colors.primaryContainer else colors.surfaceContainerHigh,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (ready) RockIcon.Check.vector() else RockIcon.Settings.vector(),
                                contentDescription = null,
                                tint = if (ready) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (ready) tr("Everything is ready") else tr("Optional steps remaining"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            text = if (ready) tr("GitHub Rock is ready to use.") else tr("You can continue now and adjust these later in Android Settings."),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            Button(
                onClick = onSetupComplete,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = RoundedCornerShape(RockRadius.md),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = RockElevation.flat)
            ) {
                Text(tr("Continue"), fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(RockSpacing.xxs))
                Icon(
                    imageVector = RockIcon.ArrowForward.vector(),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }

            PolicyFooterLinks(
                onOpenUrl = { url -> GitHubExternalLinkLauncher.open(context, url) },
                caption = tr("Permissions are requested only when needed.")
            )

            Spacer(Modifier.height(RockSpacing.xs))
        }
    }
}

@Composable
private fun SetupGuardPermissionRow(
    icon: ImageVector,
    title: String,
    badge: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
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
                color = if (granted) colors.primaryContainer else colors.surfaceContainerHigh,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (granted) colors.onPrimaryContainer else colors.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    ExpressStatusPill(
                        label = if (granted) tr("ALLOWED") else badge,
                        containerColor = if (granted) colors.primaryContainer else colors.surfaceContainerHigh,
                        contentColor = if (granted) colors.onPrimaryContainer else colors.onSurfaceVariant
                    )
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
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
                border = BorderStroke(RockBorderWidth, colors.outlineVariant)
            ) {
                Text(actionLabel, color = colors.onSurface, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}