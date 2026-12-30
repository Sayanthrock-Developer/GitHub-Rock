package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.notifications.NotificationPermission
import com.sayanthrock.githubrock.core.translation.tr

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sayanthrock.githubrock.ui.icons.RockIcon

@Composable
fun SetupGuardScreen(
    onSetupComplete: () -> Unit
) {
    val context = LocalContext.current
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

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(RockRadius.md),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = RockIcon.Security.vector(),
                        contentDescription = null,
                        modifier = Modifier.padding(12.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.padding(horizontal = 8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Setup"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = tr("Get GitHub Rock ready"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Text(
                text = tr("Complete these quick permissions so downloads, installs, and notifications work as expected."),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RockRadius.lg),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                    SetupPermissionRow(
                        icon = RockIcon.Notifications.vector(),
                        title = "Notifications",
                        description = "Builds, downloads and important activity.",
                        granted = notificationGranted,
                        actionLabel = if (
                            notificationAction == NotificationPermission.Action.OPEN_SETTINGS
                        ) "Open settings" else "Allow",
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
                    HorizontalDivider()
                    SetupPermissionRow(
                        icon = RockIcon.Download.vector(),
                        title = "Install downloaded apps",
                        description = "Let Android install APKs downloaded by GitHub Rock.",
                        granted = canInstallPackages,
                        actionLabel = "Open settings",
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

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RockRadius.md),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (ready) RockIcon.Check.vector() else RockIcon.Settings.vector(),
                        contentDescription = null,
                        tint = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.padding(horizontal = 6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (ready) "Everything is ready" else "Finish the remaining steps",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (ready) "GitHub Rock is ready to use." else "You can also change these permissions later in Android Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            Button(
                onClick = onSetupComplete,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RockRadius.md)
            ) {
                Text(tr("Continue"))
            }

            Text(
                text = tr("Permissions are requested only when needed. GitHub Rock does not access private data through this setup."),
                modifier = Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SetupPermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(RockRadius.md),
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.padding(10.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
        Spacer(Modifier.padding(horizontal = 6.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp)
        ) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (granted) {
            Icon(
                imageVector = RockIcon.Check.vector(),
                contentDescription = tr("Ready"),
                tint = MaterialTheme.colorScheme.primary
            )
        } else {
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(RockRadius.sm)
            ) {
                Text(actionLabel)
            }
        }
    }
}