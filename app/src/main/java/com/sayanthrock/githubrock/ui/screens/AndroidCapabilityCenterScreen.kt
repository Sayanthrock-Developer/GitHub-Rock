package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.notifications.NotificationPermission
import com.sayanthrock.githubrock.core.translation.tr

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sayanthrock.githubrock.core.util.Android17Support
import com.sayanthrock.githubrock.feature.installer.DhizukuGrant
import com.sayanthrock.githubrock.feature.installer.DhizukuGrantCheck
import com.sayanthrock.githubrock.feature.installer.DhizukuGrantStatus
import com.sayanthrock.githubrock.feature.installer.InstallerMode
import com.sayanthrock.githubrock.feature.installer.PrivilegedAvailability
import com.sayanthrock.githubrock.feature.installer.ShizukuInstaller
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.StandardScreenHeader
import com.sayanthrock.githubrock.ui.components.StandardSectionHeader
import com.sayanthrock.githubrock.ui.icons.RockIcon

internal data class AndroidCapabilityState(
    val notificationsEnabled: Boolean,
    val apkInstallAllowed: Boolean,
    val batteryUnrestricted: Boolean,
    val deviceSdk: Int = Build.VERSION.SDK_INT,
    val targetSdk: Int = 36,
    val localNetworkAllowed: Boolean = true,
    val shizukuInstalled: Boolean = false,
    val shizukuRunning: Boolean = false,
    val shizukuAllowed: Boolean = false,
    /** Dhizuku grant is its own test; Shizuku authorization never fills it. */
    val dhizukuGrant: DhizukuGrant = DhizukuGrant(DhizukuGrantStatus.NOT_AVAILABLE)
) {
    /** Local-network approval only exists for Android 17 + targetSdk 37. */
    val localNetworkRequired: Boolean
        get() = deviceSdk >= Android17Support.API_LEVEL &&
            targetSdk >= Android17Support.API_LEVEL

    /**
     * Battery card is ready either way: "System managed" is a working state
     * and unrestricted usage is only an optional extra, so the count must
     * match the card instead of requiring unrestricted.
     */
    val batteryReady: Boolean get() = true

    /** Not required on this Android version counts as ready, like the card. */
    val localNetworkReady: Boolean
        get() = !localNetworkRequired || localNetworkAllowed

    /**
     * Core ready count, matching the core cards exactly: downloads,
     * notifications, APK install, battery (system-managed or unrestricted)
     * and local network (not-required or allowed). Optional Shizuku/Dhizuku
     * are counted separately below, so a phone without them can still be
     * fully core-ready instead of never reaching the total.
     */
    val coreReadyCount: Int
        get() = listOf(
            true,
            notificationsEnabled,
            apkInstallAllowed,
            batteryReady,
            localNetworkReady
        ).count { it }

    /** Optional advanced installers; not needed for normal use. */
    val optionalReadyCount: Int
        get() = listOf(shizukuAllowed, dhizukuGrant.granted).count { it }

    companion object {
        const val CORE_TOTAL = 5
        const val OPTIONAL_TOTAL = 2
        const val SHIZUKU_PERMISSION = "moe.shizuku.manager.permission.API_V23"
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val DHIZUKU_PERMISSION = "com.rosan.dhizuku.permission.API"
        const val DHIZUKU_PACKAGE = "com.rosan.dhizuku"
    }
}

@Composable
fun AndroidCapabilityCenterScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var state by remember { mutableStateOf(readAndroidCapabilityState(context)) }

    fun refresh() {
        state = readAndroidCapabilityState(context)
    }

    var notificationDeniedInSession by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) notificationDeniedInSession = true
        refresh()
    }
    val notificationAction = NotificationPermission.decideAction(
        state = NotificationPermission.state(context),
        deniedInSession = notificationDeniedInSession,
        showRationale = NotificationPermission.showRationale(context)
    )
    val localNetworkPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { refresh() }
    var dhizukuDeniedMessage by rememberSaveable { mutableStateOf<String?>(null) }
    val dhizukuPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        dhizukuDeniedMessage = if (granted) {
            null
        } else {
            "Dhizuku permission was denied. GitHub Rock cannot use Dhizuku " +
                "until you approve it in the Dhizuku provider; Shizuku " +
                "authorization alone is not enough."
        }
        refresh()
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AndroidCapabilityCenterContent(
        state = state,
        dhizukuDeniedMessage = dhizukuDeniedMessage,
        onBack = onBack,
        notificationActionLabel = if (notificationAction == NotificationPermission.Action.OPEN_SETTINGS) {
            "Open notification settings"
        } else {
            "Allow notifications"
        },
        onRequestNotifications = {
            when (notificationAction) {
                NotificationPermission.Action.REQUEST_PERMISSION ->
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                NotificationPermission.Action.OPEN_SETTINGS -> openNotificationSettings(context)
                NotificationPermission.Action.NONE -> refresh()
            }
        },
        onRequestLocalNetwork = {
            if (state.localNetworkRequired) {
                localNetworkPermissionLauncher.launch(Android17Support.LOCAL_NETWORK_PERMISSION)
            }
        },
        onRequestShizuku = {
            // Shizuku authorization is Shizuku's own consent dialog over
            // its binder, not an Android runtime-permission request.
            ShizukuInstaller(context).requestAuthorization { refresh() }
        },
        onRequestDhizuku = {
            // Never launch a request Android would deny silently because no
            // installed app defines the permission (Shizuku-only phones).
            if (DhizukuGrantCheck.canRequestApiPermission(state.dhizukuGrant)) {
                dhizukuPermissionLauncher.launch(AndroidCapabilityState.DHIZUKU_PERMISSION)
            } else {
                refresh()
            }
        },
        onOpenInstallPermission = { openUnknownSourcesSettings(context) },
        onOpenBatterySettings = { openBatterySettings(context) },
        onOpenAppSettings = { openAppDetails(context) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AndroidCapabilityCenterContent(
    state: AndroidCapabilityState,
    dhizukuDeniedMessage: String? = null,
    onBack: () -> Unit,
    notificationActionLabel: String = "Allow notifications",
    onRequestNotifications: () -> Unit,
    onRequestLocalNetwork: () -> Unit,
    onRequestShizuku: () -> Unit,
    onRequestDhizuku: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Android capabilities")) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(RockIcon.Back.vector(), contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f),
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 24.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StandardScreenHeader(
                    title = "Permission & capability center",
                    subtitle = "See what GitHub Rock can use and complete the approvals Android requires"
                )
            }
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(58.dp),
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = .12f)
                        ) {
                            Icon(
                                RockIcon.Security.vector(),
                                contentDescription = null,
                                modifier = Modifier.padding(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${state.coreReadyCount} of " +
                                    "${AndroidCapabilityState.CORE_TOTAL} core ready",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Optional advanced: ${state.optionalReadyCount} of " +
                                    "${AndroidCapabilityState.OPTIONAL_TOTAL} ready " +
                                    "(Shizuku, Dhizuku) — not needed for normal use.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                tr("GitHub Rock requests only capabilities that are connected to implemented features."),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { StandardSectionHeader("Core capabilities") }
            item {
                CapabilityCard(
                    icon = RockIcon.Download.vector(),
                    title = "Downloads & background work",
                    description = "Network access, wake lock, foreground data-sync service, resumable WorkManager jobs, and reboot recovery.",
                    ready = true,
                    status = "Ready"
                )
            }
            item {
                CapabilityCard(
                    icon = RockIcon.Notifications.vector(),
                    title = "Notifications",
                    description = "Shows download progress, GitHub activity, app updates, and build results.",
                    ready = state.notificationsEnabled,
                    status = if (state.notificationsEnabled) "Allowed" else "Approval needed",
                    actionLabel = if (state.notificationsEnabled) null else notificationActionLabel,
                    onAction = onRequestNotifications
                )
            }
            item {
                CapabilityCard(
                    icon = RockIcon.InstallMobile.vector(),
                    title = "Install downloaded APKs",
                    description = "Opens Android's package installer. Android still requires confirmation for every installation.",
                    ready = state.apkInstallAllowed,
                    status = if (state.apkInstallAllowed) "Allowed" else "Approval needed",
                    actionLabel = if (state.apkInstallAllowed) null else "Allow APK installs",
                    onAction = onOpenInstallPermission
                )
            }
            item {
                CapabilityCard(
                    icon = RockIcon.BatterySaver.vector(),
                    title = "Battery & background reliability",
                    description = if (state.batteryUnrestricted) {
                        "Unrestricted battery usage is enabled. This can improve reliability for very large downloads and background activity, but may use more battery."
                    } else {
                        "System managed. Android controls background activity to balance reliability and battery life. Unrestricted battery usage is optional for very large downloads."
                    },
                    ready = true,
                    status = if (state.batteryUnrestricted) "Unrestricted (optional)" else "System managed",
                    actionLabel = if (state.batteryUnrestricted) "Open battery settings" else "Allow unrestricted battery",
                    onAction = onOpenBatterySettings
                )
            }

            item {
                CapabilityCard(
                    icon = RockIcon.Security.vector(),
                    title = "Android 17 local network",
                    description = when {
                        state.localNetworkRequired ->
                            "Android 17 requires approval before GitHub Rock can reach a self-hosted Forgejo/Gitea host on your local network. Public GitHub, GitLab and Codeberg hosts do not need this."
                        else ->
                            "No local-network approval is required on this Android version, so GitHub Rock does not declare that permission yet. It will be added with the Android 17 update."
                    },
                    ready = state.localNetworkReady,
                    status = when {
                        !state.localNetworkRequired -> "Not required on this Android version"
                        state.localNetworkAllowed -> "Allowed"
                        else -> "Approval needed"
                    },
                    actionLabel = if (
                        state.localNetworkRequired && !state.localNetworkAllowed
                    ) "Allow local network" else null,
                    onAction = onRequestLocalNetwork
                )
            }

            item { StandardSectionHeader("Optional advanced") }
            item {
                CapabilityCard(
                    icon = RockIcon.Security.vector(),
                    title = "Shizuku / Sui",
                    description = "Optional advanced installer. Shizuku must be installed and running; " +
                        "tap Allow Shizuku and approve in Shizuku's own dialog. Authorization can also be completed in Settings → Installation → Advanced Installer.",
                    ready = state.shizukuAllowed,
                    status = when {
                        state.shizukuAllowed -> "Allowed"
                        !state.shizukuInstalled -> "Shizuku app not found"
                        !state.shizukuRunning -> "Shizuku installed, not running"
                        else -> "Approval needed"
                    },
                    actionLabel = if (state.shizukuRunning && !state.shizukuAllowed) {
                        "Allow Shizuku"
                    } else null,
                    onAction = onRequestShizuku
                )
            }
            item {
                CapabilityCard(
                    icon = RockIcon.Security.vector(),
                    title = "Dhizuku (Device Owner)",
                    description = "Separate from Shizuku: Dhizuku access is granted on its own, " +
                        "even in Shizuku-Next. This test passes only when a Dhizuku provider is " +
                        "the active Device Owner and GitHub Rock holds the Dhizuku API permission. " +
                        state.dhizukuGrant.detail +
                        (dhizukuDeniedMessage?.let { " $it" } ?: ""),
                    ready = state.dhizukuGrant.granted,
                    status = when (state.dhizukuGrant.status) {
                        DhizukuGrantStatus.GRANTED -> "Dhizuku grant verified"
                        DhizukuGrantStatus.NOT_AVAILABLE -> "Dhizuku not available"
                        DhizukuGrantStatus.NOT_GRANTED -> "Dhizuku not granted"
                    },
                    // Only when an installed app defines the permission:
                    // with Shizuku/Shizuku-Next alone the request would be
                    // denied instantly with no dialog (dead button).
                    actionLabel = if (
                        DhizukuGrantCheck.canRequestApiPermission(state.dhizukuGrant)
                    ) {
                        "Allow Dhizuku"
                    } else null,
                    onAction = onRequestDhizuku
                )
            }
            item {
                OutlinedButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(RockIcon.Settings.vector(), contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Open Android app settings"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CapabilityCard(
    icon: ImageVector,
    title: String,
    description: String,
    ready: Boolean,
    status: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (ready) {
                MaterialTheme.colorScheme.primary.copy(alpha = .24f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.Bold)
                    Text(
                        status,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
                Icon(
                    if (ready) RockIcon.Check.vector() else RockIcon.Error.vector(),
                    contentDescription = status,
                    tint = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (actionLabel != null) {
                Button(onClick = onAction, modifier = Modifier.fillMaxWidth()) {
                    Text(actionLabel)
                }
            }
        }
    }
}

internal fun readAndroidCapabilityState(context: Context): AndroidCapabilityState {
    // Runtime permission AND the app-level system toggle: either one off
    // means no notification can be delivered.
    val notificationsEnabled = NotificationPermission.canPost(context)
    val apkInstallAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
        context.packageManager.canRequestPackageInstalls()
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val batteryUnrestricted = powerManager.isIgnoringBatteryOptimizations(context.packageName)

    val targetSdk = context.applicationInfo.targetSdkVersion
    val localNetworkRequired = Build.VERSION.SDK_INT >= Android17Support.API_LEVEL &&
        targetSdk >= Android17Support.API_LEVEL
    val localNetworkAllowed = !localNetworkRequired ||
        ContextCompat.checkSelfPermission(
            context,
            Android17Support.LOCAL_NETWORK_PERMISSION
        ) == PackageManager.PERMISSION_GRANTED
    // Real Shizuku state from its binder: installed, running, authorized.
    val shizukuStatus = ShizukuInstaller(context).status(InstallerMode.SHIZUKU)

    return AndroidCapabilityState(
        notificationsEnabled = notificationsEnabled,
        apkInstallAllowed = apkInstallAllowed,
        batteryUnrestricted = batteryUnrestricted,
        deviceSdk = Build.VERSION.SDK_INT,
        targetSdk = targetSdk,
        localNetworkAllowed = localNetworkAllowed,
        shizukuInstalled = shizukuStatus.availability != PrivilegedAvailability.NOT_INSTALLED,
        shizukuRunning = shizukuStatus.availability == PrivilegedAvailability.READY ||
            shizukuStatus.availability == PrivilegedAvailability.RUNNING_NOT_AUTHORIZED,
        shizukuAllowed = shizukuStatus.availability == PrivilegedAvailability.READY,
        // Own Dhizuku test: Device Owner provider + Dhizuku API permission.
        // The Shizuku binder state above is never used here.
        dhizukuGrant = DhizukuGrantCheck.probe(context)
    )
}

private fun openUnknownSourcesSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        )
    } else {
        Intent(Settings.ACTION_SECURITY_SETTINGS)
    }
    if (runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isFailure) {
        openAppDetails(context)
    }
}

private fun openNotificationSettings(context: Context) {
    val opened = runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }.isSuccess
    if (!opened) openAppDetails(context)
}

private fun openBatterySettings(context: Context) {
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    if (!powerManager.isIgnoringBatteryOptimizations(context.packageName)) {
        // REQUEST_IGNORE_BATTERY_OPTIMIZATIONS: ask Android directly for this app.
        val requested = runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.isSuccess
        if (requested) return
    }
    val opened = runCatching {
        context.startActivity(
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.isSuccess
    if (!opened) openAppDetails(context)
}

private fun openAppDetails(context: Context) {
    runCatching {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

