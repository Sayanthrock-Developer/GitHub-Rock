package com.sayanthrock.githubrock.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.core.util.DeveloperVerificationGuidance

/**
 * Simple steps for Android's developer-verification "advanced flow".
 * Guidance only: GitHub Rock cannot bypass the system check, and cannot
 * tell whether a specific app's developer is registered.
 */
@Composable
fun DeveloperVerificationGuidanceDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var settingsError by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(DeveloperVerificationGuidance.TITLE) },
        text = {
            Column(
                Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    DeveloperVerificationGuidance.SUBTITLE,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(DeveloperVerificationGuidance.INTRO)
                Text(
                    DeveloperVerificationGuidance.ANTI_SCAM_WARNING,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
                DeveloperVerificationGuidance.STEPS.forEachIndexed { index, step ->
                    Text("${index + 1}. $step")
                }
                Text(DeveloperVerificationGuidance.TWO_PERMISSIONS_NOTE)
                settingsError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                var opened = false
                for (action in DeveloperVerificationGuidance.SETTINGS_ACTIONS) {
                    try {
                        context.startActivity(
                            Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                        opened = true
                        break
                    } catch (e: ActivityNotFoundException) {
                        // Try the next, more general Settings screen.
                    } catch (e: Exception) {
                        // Some OEMs throw other errors for missing screens.
                    }
                }
                if (opened) {
                    onDismiss()
                } else {
                    settingsError = "Could not open Settings on this phone. " +
                        "Open Settings > System > Developer options manually."
                }
            }) { Text("Open Developer options") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
