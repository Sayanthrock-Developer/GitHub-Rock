package com.sayanthrock.githubrock.feature.automatch

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.ui.components.GlassCard

/**
 * Tracked Apps -> Add Application -> Auto-Match.
 * Coordinator hook: add an "Auto-Match" entry in TrackedAppsScreen's
 * Add Application UI that navigates/shows this composable.
 */
@Composable
fun AutoMatchScreen(
    onBack: () -> Unit = {},
    viewModel: AutoMatchViewModel = hiltViewModel()
) {
    val candidates by viewModel.candidates.collectAsStateWithLifecycle()
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val scanned by viewModel.scanned.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Auto-Match installed apps", style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "GitHub Rock checks launcher-visible, non-system apps against the " +
            "F-Droid / IzzyOnDroid indexes and suggests upstream repositories. " +
            "Nothing is trusted or added until you confirm each match.",
            style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = viewModel::scan, enabled = !scanning) {
                Text(if (scanned) "Scan again" else "Scan installed apps")
            }
            if (scanning) {
                Spacer(Modifier.width(12.dp)); CircularProgressIndicator(Modifier.size(20.dp))
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = onBack) { Text("Back") }
        }
        message?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(12.dp))
        // Group multiple candidates per installed app together.
        val grouped = remember(candidates) { candidates.groupBy { it.installed.packageName } }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            grouped.forEach { (_, group) ->
                items(group, key = { it.key }) { candidate ->
                    MatchCard(candidate,
                        onConfirm = { viewModel.confirm(candidate) },
                        onReject = { viewModel.reject(candidate) })
                }
            }
        }
    }
}

@Composable
private fun MatchCard(candidate: MatchCandidate, onConfirm: () -> Unit, onReject: () -> Unit) {
    val context = LocalContext.current
    val icon = remember(candidate.installed.packageName) {
        runCatching {
            val drawable = context.packageManager
                .getApplicationIcon(candidate.installed.packageName)
            val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, 96, 96); drawable.draw(Canvas(bmp)); bmp
        }.getOrNull()
    }
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon?.let { Image(it.asImageBitmap(), contentDescription = null,
                    modifier = Modifier.size(40.dp)) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(candidate.installed.label, fontWeight = FontWeight.Bold)
                    Text(candidate.installed.packageName,
                        style = MaterialTheme.typography.bodySmall)
                    Text("Installed: ${candidate.installed.versionName ?: "unknown"}" +
                        (candidate.installed.versionCode?.let { " ($it)" } ?: ""),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Suggested repository: ${candidate.entry.sourceRepoUrl ?: "none in index"}",
                style = MaterialTheme.typography.bodyMedium)
            Text("Confidence: ${candidate.confidence.name} " +
                "(${(candidate.score * 100).toInt()}%)" +
                if (candidate.alreadyTracked) " · Already tracked" else "",
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            candidate.evidence.forEach { line ->
                Text("• $line", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(10.dp))
            Row {
                Button(onClick = onConfirm, enabled = !candidate.alreadyTracked &&
                    candidate.entry.sourceRepoUrl != null) { Text("Confirm") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = onReject) { Text("Reject") }
            }
        }
    }
}
