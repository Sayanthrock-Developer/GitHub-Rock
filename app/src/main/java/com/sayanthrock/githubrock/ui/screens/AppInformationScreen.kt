package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.R
import com.sayanthrock.githubrock.core.model.AppInformation
import com.sayanthrock.githubrock.core.util.AppInformationProvider
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.icons.RockIcon

private val RockBlue = Color(0xFF297CF6)
private const val DEVELOPER_GITHUB_URL = "https://github.com/SayanthRock"

@Composable
fun AppInformationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val information = remember(context) { AppInformationProvider.read(context) }
    var showCapabilities by rememberSaveable { mutableStateOf(false) }

    if (showCapabilities) {
        AndroidCapabilityCenterScreen(onBack = { showCapabilities = false })
        return
    }

    AppInformationContent(
        information = information,
        onBack = onBack,
        onOpenCapabilities = { showCapabilities = true },
        onOpenSystemSettings = {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                )
            )
        },
        onFollowDeveloper = {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DEVELOPER_GITHUB_URL)))
            } catch (_: ActivityNotFoundException) {
                // No browser available; stay on this screen instead of crashing.
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppInformationContent(
    information: AppInformation,
    onBack: () -> Unit,
    onOpenCapabilities: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onFollowDeveloper: () -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("App information"), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), contentDescription = tr("Back")) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    tr("App info"),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                )
            }
            item { AppHero(information, onFollowDeveloper) }
            item { SectionTitle(tr("Application")) }
            item {
                InformationCard(
                    listOf(
                        "Version" to "${information.versionName} (${information.versionCode})",
                        "Application ID" to information.applicationId,
                        "Build type" to information.buildType,
                        "Requested permissions" to information.requestedPermissions.toString(),
                        "First installed" to information.firstInstalled,
                        "Last updated" to information.lastUpdated
                    )
                )
            }
            item { SectionTitle(tr("Current build")) }
            item {
                InformationCard(
                    listOf(
                        "Git commit" to information.gitCommit.take(12),
                        "Git ref" to information.gitRef,
                        "Built (UTC)" to information.buildTimestampUtc
                    )
                )
            }
            item { SectionTitle(tr("SDK information")) }
            item {
                InformationCard(
                    listOf(
                        "Minimum Android" to "API ${information.minimumSdk}",
                        "Compile Android" to "API ${information.compileSdk}",
                        "Target Android" to "API ${information.targetSdk}",
                        "Current device" to "Android ${information.androidVersion} · API ${information.deviceSdk}",
                        "Security patch" to information.securityPatch
                    )
                )
            }
            item { SectionTitle(tr("Device")) }
            item {
                InformationCard(
                    listOf(
                        "Model" to information.device,
                        "Supported ABIs" to information.supportedAbis.joinToString().ifBlank { "Not reported" }
                    )
                )
            }
            item {
                FilledTonalButton(
                    onClick = onOpenCapabilities,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(RockIcon.Security.vector(), contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text(tr("Android capabilities & permissions"), fontWeight = FontWeight.Bold)
                }
            }
            item {
                OutlinedButton(
                    onClick = onOpenSystemSettings,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(RockIcon.OpenInNew.vector(), contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text(tr("Open Android app settings"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AppHero(information: AppInformation, onFollowDeveloper: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_rock_logo),
                    contentDescription = tr("GitHub Rock application logo"),
                    modifier = Modifier.size(76.dp).clip(RoundedCornerShape(22.dp))
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        information.appName,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        information.versionName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        tr("Native GitHub client for repositories, issues, pull requests, builds, and app updates."),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Button(
                onClick = onFollowDeveloper,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .semantics { contentDescription = "Follow @SayanthRock on GitHub" },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D1117), contentColor = Color.White)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_github_mark),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = Color.White
                )
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Text(tr("Follow @SayanthRock on GitHub"), fontWeight = FontWeight.ExtraBold)
                    Text(
                        tr("Opens the developer profile on GitHub"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(width = 5.dp, height = 22.dp).clip(CircleShape).background(RockBlue))
        Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun InformationCard(rows: List<Pair<String, String>>) {
    GlassCard {
        Column {
            rows.forEachIndexed { index, (label, value) ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                            .background(RockBlue.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(RockIcon.Info.vector(), contentDescription = null, tint = RockBlue, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(tr(label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (index < rows.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                }
            }
        }
    }
}
