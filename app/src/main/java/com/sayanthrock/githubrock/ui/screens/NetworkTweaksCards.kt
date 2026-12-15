package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.core.download.DownloadMirror
import com.sayanthrock.githubrock.core.download.DownloadMirrorSettings
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.updates.ScheduledUpdateCheckSettings

/** Settings > Tweaks > Network: scheduled background update checks (discovery only). */
@Composable
fun ScheduledUpdateChecksCard(
    settings: ScheduledUpdateCheckSettings,
    onSettingsChange: (ScheduledUpdateCheckSettings) -> Unit,
    onCheckNow: () -> Unit = {}
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Scheduled update checks"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        tr("Check tracked apps in the background and notify when a new version is available. Downloads and installs always need your tap."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(checked = settings.enabled, onCheckedChange = { onSettingsChange(settings.copy(enabled = it)) })
            }
            if (settings.enabled) {
                Text(tr("Check every"), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScheduledUpdateCheckSettings.ALLOWED_INTERVALS.forEach { hours ->
                        FilterChip(
                            selected = settings.normalizedIntervalHours == hours,
                            onClick = { onSettingsChange(settings.copy(intervalHours = hours)) },
                            label = { Text("$hours h") }
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Wi-Fi only"), fontWeight = FontWeight.SemiBold)
                        Text(
                            tr("Wait for an unmetered network; checks also wait when the battery is low."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(checked = settings.wifiOnly, onCheckedChange = { onSettingsChange(settings.copy(wifiOnly = it)) })
                }
            }
            OutlinedButton(onClick = onCheckNow) { Text(tr("Check tracked apps now")) }
        }
    }
}

/** Settings > Tweaks > Network: opt-in download mirror fallback (off by default). */
@Composable
fun DownloadMirrorCard(
    settings: DownloadMirrorSettings,
    onSettingsChange: (DownloadMirrorSettings) -> Unit,
    onRestoreDefaults: () -> Unit
) {
    var prefixInput by remember(settings.prefix) { mutableStateOf(settings.prefix) }
    var error by remember { mutableStateOf<String?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Download mirror fallback"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        tr("Off by default. When on, a download that fails from the original URL is retried through your mirror. The source is shown on the download, your GitHub token is never sent to the mirror, and nothing installs automatically."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = settings.enabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            error = DownloadMirror.validatePrefix(prefixInput)
                            if (error == null) onSettingsChange(DownloadMirrorSettings(true, prefixInput.trim()))
                        } else {
                            onSettingsChange(settings.copy(enabled = false))
                        }
                    }
                )
            }
            Text(tr("Mirror preset"), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf(
                    "gh-proxy" to DownloadMirror.GH_PROXY_PRESET_PREFIX,
                    "ghfast.top" to DownloadMirror.GHFAST_PRESET_PREFIX,
                    "gh-proxy-go" to DownloadMirror.GH_PROXY_GO_PRESET_PREFIX
                ).forEach { (label, preset) ->
                    FilterChip(
                        selected = prefixInput.trim().trimEnd('/').equals(preset.trimEnd('/'), ignoreCase = true),
                        onClick = { prefixInput = preset; error = null },
                        label = { Text(tr(label)) }
                    )
                }
                FilterChip(
                    selected = prefixInput.isNotBlank() && !DownloadMirror.isPublicPreset(prefixInput),
                    onClick = { if (DownloadMirror.isPublicPreset(prefixInput)) prefixInput = ""; error = null },
                    label = { Text(tr("Custom")) }
                )
            }
            Text(
                tr("Public presets put their prefix before the full GitHub URL and only work for GitHub files. Public services can be slow or overloaded; for heavy use, self-host and enter it as a custom prefix. Selecting a preset does not turn the mirror on."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            TextField(
                value = prefixInput,
                onValueChange = { prefixInput = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(tr("Mirror prefix (https)")) },
                placeholder = { Text("https://mirror.example.com/") },
                supportingText = {
                    Text(error ?: tr("The original URL is appended to the prefix, or use {url} where the original URL should go. Mirror content is unverified unless a SHA-256 from the original release matches."))
                },
                isError = error != null,
                singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        error = DownloadMirror.validatePrefix(prefixInput)
                        if (error == null) onSettingsChange(settings.copy(prefix = prefixInput.trim()))
                    },
                    enabled = prefixInput.isNotBlank()
                ) { Text(tr("Save mirror")) }
                TextButton(onClick = { prefixInput = ""; error = null; onRestoreDefaults() }) {
                    Text(tr("Restore defaults"))
                }
            }
            if (settings.isUsable) {
                Text(
                    tr("Mirror fallback is on: ") + settings.prefix,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
