package com.sayanthrock.githubrock.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.settings.AppPreferences
import com.sayanthrock.githubrock.data.settings.SettingsBackup
import com.sayanthrock.githubrock.data.settings.SettingsBackupException
import com.sayanthrock.githubrock.data.settings.SettingsBackupPreview
import com.sayanthrock.githubrock.ui.components.StandardSettingsDivider
import com.sayanthrock.githubrock.ui.components.StandardSettingsRow
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.updates.UpdateCheckScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class SettingsBackupViewModel @Inject constructor(
    private val preferences: AppPreferences,
    private val updateCheckScheduler: UpdateCheckScheduler
) : ViewModel() {

    suspend fun exportSettings(): String = preferences.exportSettings()

    /** Parses and type-checks only; nothing is applied until [importSettings]. */
    fun previewImport(json: String): SettingsBackupPreview = preferences.previewImportSettings(json)

    /** Applies a confirmed preview in one atomic edit, then re-syncs update checks. */
    suspend fun importSettings(preview: SettingsBackupPreview): Int {
        val applied = preferences.importSettings(preview)
        updateCheckScheduler.syncFromPreferences()
        return applied
    }
}

/**
 * Export/import rows for Settings > Data & Storage.
 *
 * Export writes a versioned JSON file the user chooses with the system file
 * picker. Import reads a chosen file, shows a preview of exactly what will
 * change (and what is skipped), and applies nothing until the user confirms.
 * Tokens, search history, biometric lock, forge hosts and custom mirror
 * prefixes are never in the file; see SettingsBackup.
 */
@Composable
fun SettingsBackupRows(
    viewModel: SettingsBackupViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<SettingsBackupPreview?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            message = try {
                val payload = viewModel.exportSettings()
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: throw SettingsBackupException("Could not open the chosen file.")
                    stream.bufferedWriter().use { it.write(payload) }
                }
                tr("Settings backup saved. Tokens, search history, biometric lock and forge hosts are not included.")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                error.message ?: tr("Could not save the settings backup.")
            } finally {
                busy = false
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: throw SettingsBackupException("Could not open the chosen file.")
                    stream.bufferedReader().use { reader ->
                        val buffer = CharArray(SettingsBackup.MAX_BACKUP_CHARS + 1)
                        var total = 0
                        while (total < buffer.size) {
                            val read = reader.read(buffer, total, buffer.size - total)
                            if (read < 0) break
                            total += read
                        }
                        String(buffer, 0, total)
                    }
                }
                preview = viewModel.previewImport(json)
                message = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                message = error.message ?: tr("This file is not a valid settings backup.")
            } finally {
                busy = false
            }
        }
    }

    StandardSettingsDivider()
    StandardSettingsRow(
        icon = RockIcon.Storage.vector(),
        title = tr("Export settings backup"),
        subtitle = tr("Save appearance, navigation, downloads and other settings to a JSON file"),
        enabled = !busy,
        onClick = { exportLauncher.launch("github-rock-settings-backup.json") }
    )
    StandardSettingsDivider()
    StandardSettingsRow(
        icon = RockIcon.UploadFile.vector(),
        title = tr("Import settings backup"),
        subtitle = tr("Preview a backup file first; nothing changes until you confirm"),
        enabled = !busy,
        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }
    )
    message?.let { text ->
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }

    preview?.let { pending ->
        AlertDialog(
            onDismissRequest = { if (!busy) preview = null },
            title = { Text(tr("Import settings backup?")) },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
                ) {
                    val exported = pending.exportedAtEpochMs?.let {
                        DateFormat.getDateTimeInstance().format(Date(it))
                    }
                    Text(
                        buildString {
                            append(tr("These settings will replace your current ones:"))
                            if (exported != null) append("\n").append(tr("Exported")).append(": ").append(exported)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    pending.entries.forEach { entry ->
                        Text(
                            "${entry.label}: ${entry.displayValue}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (pending.skipped.isNotEmpty()) {
                        Text(
                            tr("Skipped (not applied):"),
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        pending.skipped.forEach { skipped ->
                            Text(
                                skipped,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        tr("Tokens, search history, biometric lock, forge hosts and custom mirror prefixes are never imported."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            message = try {
                                val applied = viewModel.importSettings(pending)
                                preview = null
                                tr("Settings imported") + " ($applied)"
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                error.message ?: tr("Could not import the settings backup.")
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text(tr("Import")) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { preview = null }) {
                    Text(tr("Cancel"))
                }
            }
        )
    }
}
