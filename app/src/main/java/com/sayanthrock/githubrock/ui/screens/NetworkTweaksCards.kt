package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.core.download.DownloadMirror
import com.sayanthrock.githubrock.core.download.DownloadMirrorSettings
import com.sayanthrock.githubrock.core.download.MirrorProbe
import com.sayanthrock.githubrock.core.download.MirrorProbeResult
import kotlinx.coroutines.launch
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.updates.ScheduledUpdateCheckSettings

/** Settings > Tweaks > Network: scheduled background update checks (discovery only). */
@OptIn(ExperimentalLayoutApi::class)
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
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScheduledUpdateCheckSettings.ALLOWED_INTERVALS_MINUTES.forEach { minutes ->
                        FilterChip(
                            selected = settings.normalizedIntervalMinutes == minutes,
                            onClick = { onSettingsChange(settings.copy(intervalMinutes = minutes)) },
                            label = { Text(ScheduledUpdateCheckSettings.labelFor(minutes)) }
                        )
                    }
                }
                Text(
                    tr("Fastest is 15 min (Android background limit). Opening the app checks at once. Instant push needs a webhook + FCM server; without it, Android may delay background checks."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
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

/**
 * Settings > Tweaks > Network: full Download Mirror screen.
 * Direct GitHub is the default; Pick fastest / Test selected run real probes
 * (measured ms, honest "(down)"), and the selection is persisted.
 */
@Composable
fun DownloadMirrorCard(
    settings: DownloadMirrorSettings,
    onSettingsChange: (DownloadMirrorSettings) -> Unit,
    onRestoreDefaults: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var customInput by remember(settings.effectiveCustomPrefix) { mutableStateOf(settings.effectiveCustomPrefix) }
    var error by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<Map<String, MirrorProbeResult>>(emptyMap()) }
    var probing by remember { mutableStateOf(false) }
    var showCustom by remember { mutableStateOf(false) }
    val selection = settings.effectiveSelectionId
    // Tapping a row only marks it; nothing changes until Apply is pressed.
    var pendingSelection by remember(selection) { mutableStateOf(selection) }
    val hasPendingChange = pendingSelection != selection ||
        customInput.trim() != settings.effectiveCustomPrefix.trim()
    val fastestId = MirrorProbe.fastestId(results.values.toList()) ?: settings.fastestId

    fun applyResults(list: List<MirrorProbeResult>, selectPickFastest: Boolean) {
        results = results + list.associateBy { it.id }
        val fastest = MirrorProbe.fastestId(results.values.toList() + list)
        if (selectPickFastest && fastest == null) {
            error = "All mirrors are unreachable right now. Direct GitHub will be used."
        }
        if (selectPickFastest || (selection == DownloadMirror.PICK_FASTEST_ID && pendingSelection == DownloadMirror.PICK_FASTEST_ID)) {
            onSettingsChange(settings.copy(
                selectionId = DownloadMirror.PICK_FASTEST_ID,
                customPrefix = customInput.trim(),
                fastestId = fastest
            ))
        }
    }
    fun probeAll(selectPickFastest: Boolean) {
        if (probing) return
        probing = true
        scope.launch {
            val list = MirrorProbe.probeAll(customInput.trim())
            probing = false
            applyResults(list, selectPickFastest)
        }
    }
    // Real timings on open, like the reference screen; nothing is faked.
    LaunchedEffect(Unit) { probeAll(selectPickFastest = false) }

    @Composable
    fun MirrorRow(id: String, title: String, subtitle: String) {
        val result = results[id]
        val status = when {
            probing && result == null -> tr("Testing…")
            result != null -> result.label(id == fastestId)
            id == DownloadMirror.PICK_FASTEST_ID && fastestId != null ->
                tr("Fastest now: ") + (DownloadMirror.presetById(fastestId)?.label
                    ?: if (fastestId == DownloadMirror.DIRECT_ID) tr("Direct GitHub") else tr("Custom mirror"))
            else -> subtitle
        }
        val isPending = pendingSelection == id
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(RockRadius.md),
            color = if (isPending) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (isPending) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable {
                error = null
                pendingSelection = id
                if (id == DownloadMirror.CUSTOM_ID) showCustom = true
            }.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (id == fastestId && id != DownloadMirror.PICK_FASTEST_ID && selection != id)
                        "$title · " + tr("fastest") else title,
                    fontWeight = FontWeight.SemiBold
                )
                Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
                if (result == null && subtitle != status && id != DownloadMirror.PICK_FASTEST_ID) {
                    Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            RadioButton(selected = isPending, onClick = null)
        }
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Download Mirror"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                tr("Used for downloading release assets. GitHub API calls always go direct. Most users should leave this on Direct GitHub."),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
            )
            Text(tr("Official"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            MirrorRow(DownloadMirror.PICK_FASTEST_ID, tr("Pick fastest"),
                tr("Time every mirror, pick the fastest"))
            MirrorRow(DownloadMirror.DIRECT_ID, tr("Direct GitHub"), tr("No mirror"))
            Text(tr("Community"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            DownloadMirror.communityPresets.forEach { preset ->
                MirrorRow(
                    preset.id, preset.label,
                    if (preset.releaseAssets) tr("Community mirror")
                    else tr("Repository files only — release assets stay direct")
                )
            }
            MirrorRow(DownloadMirror.CUSTOM_ID, tr("Custom mirror…"), tr("Your own https prefix"))
            if (showCustom || pendingSelection == DownloadMirror.CUSTOM_ID || selection == DownloadMirror.CUSTOM_ID || customInput.isNotBlank()) {
                TextField(
                    value = customInput,
                    onValueChange = { customInput = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr("Mirror prefix (https)")) },
                    placeholder = { Text("https://mirror.example.com/") },
                    supportingText = {
                        Text(error ?: tr("The original URL is appended to the prefix, or use {url} where the original URL should go."))
                    },
                    isError = error != null,
                    singleLine = true
                )
                Button(
                    onClick = {
                        error = DownloadMirror.validatePrefix(customInput)
                        if (error == null) {
                            pendingSelection = DownloadMirror.CUSTOM_ID
                            onSettingsChange(settings.copy(
                                selectionId = DownloadMirror.CUSTOM_ID, customPrefix = customInput.trim()))
                        }
                    },
                    enabled = customInput.isNotBlank()
                ) { Text(tr("Save custom mirror")) }
            }
            Button(
                onClick = {
                    error = null
                    when (pendingSelection) {
                        DownloadMirror.PICK_FASTEST_ID -> probeAll(selectPickFastest = true)
                        DownloadMirror.CUSTOM_ID -> {
                            error = DownloadMirror.validatePrefix(customInput)
                            if (error == null) onSettingsChange(settings.copy(
                                selectionId = DownloadMirror.CUSTOM_ID,
                                customPrefix = customInput.trim()))
                        }
                        else -> onSettingsChange(settings.copy(
                            selectionId = pendingSelection,
                            customPrefix = customInput.trim()))
                    }
                },
                enabled = hasPendingChange && !probing,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(RockRadius.md)
            ) {
                Text(
                    when {
                        probing && pendingSelection == DownloadMirror.PICK_FASTEST_ID -> tr("Testing…")
                        hasPendingChange -> tr("Apply")
                        else -> tr("Applied")
                    },
                    fontWeight = FontWeight.Bold
                )
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            OutlinedButton(
                onClick = {
                    if (pendingSelection == DownloadMirror.PICK_FASTEST_ID) probeAll(selectPickFastest = false)
                    else if (!probing) {
                        probing = true
                        scope.launch {
                            val result = MirrorProbe.probe(pendingSelection, customInput.trim())
                            probing = false
                            applyResults(listOf(result), selectPickFastest = false)
                        }
                    }
                },
                enabled = !probing,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (probing) tr("Testing…") else tr("Test selected")) }
            Text(
                tr("Mirrors are third-party services and only see the public file URL — your GitHub token is never sent to them. Private assets cannot use a mirror and fall back to Direct GitHub. Mirror content is unverified unless a SHA-256 from the original release matches."),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
            )
            TextButton(onClick = { uriHandler.openUri(DownloadMirror.GH_PROXY_PROJECT_URL) }) {
                Text(tr("All mirrors broken? You can host your own in 5 minutes — see docs."))
            }
            TextButton(onClick = { customInput = ""; error = null; showCustom = false; pendingSelection = DownloadMirror.DIRECT_ID; onRestoreDefaults() }) {
                Text(tr("Restore defaults"))
            }
        }
    }
}
