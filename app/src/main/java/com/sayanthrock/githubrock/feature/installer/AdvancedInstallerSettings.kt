package com.sayanthrock.githubrock.feature.installer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.sayanthrock.githubrock.ui.components.DeveloperVerificationGuidanceDialog
import com.sayanthrock.githubrock.ui.components.GlassCard
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class AdvancedInstallerViewModel @Inject constructor(
    private val preferences: InstallerPreferences,
    private val service: InstallerService
) : ViewModel() {
    var mode by mutableStateOf(preferences.mode); private set
    var status by mutableStateOf<InstallerStatus?>(null); private set
    var message by mutableStateOf<String?>(null); private set
    var thirdPartyApps by mutableStateOf<List<ThirdPartyInstallerApp>>(emptyList())
        private set
    var thirdPartyPackage by mutableStateOf(service.thirdPartyPackage())
        private set

    fun refresh() {
        status = service.status()
        thirdPartyApps = service.thirdPartyInstallers()
        thirdPartyPackage = service.thirdPartyPackage()
    }
    fun selectThirdParty(packageName: String?) {
        service.selectThirdPartyPackage(packageName)
        thirdPartyPackage = packageName
        message = if (packageName == null)
            "Android will ask which installer to use each time."
        else "APKs will be handed to the selected installer app."
    }
    fun select(newMode: InstallerMode) {
        // Selecting a privileged mode does NOT authorize anything by itself.
        mode = newMode; preferences.mode = newMode; refresh()
        message = when (newMode) {
            InstallerMode.STANDARD -> "Standard installer selected."
            InstallerMode.THIRD_PARTY ->
                "Third-party installer selected. Choose the app below."
            else -> "Selected ${newMode.name}. It stays inactive until you authorize it below."
        }
    }
    fun authorize() = service.requestAuthorization { granted ->
        refresh()
        message = if (granted) "Authorized. Installs still ask for your confirmation."
            else "Authorization was denied or unavailable. Standard installer will be used."
    }
}

/**
 * Settings -> Installation -> Advanced Installer.
 * Coordinator hook: place this section in the settings screen under an
 * "Installation" heading. Privileged options are shown always but clearly
 * state detection/authorization; Sui appears as its own choice and uses the
 * same API path when present.
 */
@Composable
fun AdvancedInstallerSettings(
    viewModel: AdvancedInstallerViewModel = hiltViewModel()
) {
    LaunchedEffect(Unit) { viewModel.refresh() }
    val status = viewModel.status
    var showVerificationGuidance by remember { mutableStateOf(false) }
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            Text("Advanced Installer", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            Text("Standard is the default. Shizuku/Sui are optional, off until " +
                "you select and authorize them. Third-party hands the APK to " +
                "another installer app. Nothing installs without your confirmation.",
                style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            listOf(
                InstallerMode.STANDARD to "Standard (Android installer)",
                InstallerMode.SHIZUKU to "Shizuku",
                InstallerMode.SUI to "Sui (when supported)",
                InstallerMode.THIRD_PARTY to "Third-party installer app"
            ).forEach { (mode, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = viewModel.mode == mode,
                        onClick = { viewModel.select(mode) })
                    Text(label)
                }
            }
            status?.let {
                Spacer(Modifier.height(4.dp))
                Text(InstallerSelection.explain(viewModel.mode, it),
                    style = MaterialTheme.typography.bodySmall)
                if (it.detail.isNotBlank())
                    Text(it.detail, style = MaterialTheme.typography.bodySmall)
            }
            if (viewModel.mode == InstallerMode.THIRD_PARTY) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = viewModel.thirdPartyPackage == null,
                        onClick = { viewModel.selectThirdParty(null) })
                    Text("Ask every time")
                }
                viewModel.thirdPartyApps.forEach { app ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = viewModel.thirdPartyPackage == app.packageName,
                            onClick = { viewModel.selectThirdParty(app.packageName) })
                        Text(app.label)
                    }
                }
                if (viewModel.thirdPartyApps.isEmpty()) {
                    Text("No other installer app was detected. Android's " +
                        "chooser or the standard installer will be used.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            if ((viewModel.mode == InstallerMode.SHIZUKU ||
                    viewModel.mode == InstallerMode.SUI) &&
                status?.availability == PrivilegedAvailability.RUNNING_NOT_AUTHORIZED) {
                Spacer(Modifier.height(8.dp))
                Button(onClick = viewModel::authorize) {
                    Text("Authorize in ${viewModel.mode.name}")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = viewModel::refresh) { Text("Recheck availability") }
            viewModel.message?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(16.dp))
            Text("Android developer verification (from Jan 2027)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold)
            Text("If Android blocks an install or update because the app's " +
                "developer is not verified, only a system setting can allow " +
                "it. GitHub Rock cannot bypass it, and cannot tell whether " +
                "an app is registered.",
                style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { showVerificationGuidance = true }) {
                Text("View advanced-flow steps")
            }
            if (showVerificationGuidance) {
                DeveloperVerificationGuidanceDialog(
                    onDismiss = { showVerificationGuidance = false }
                )
            }
        }
    }
}
