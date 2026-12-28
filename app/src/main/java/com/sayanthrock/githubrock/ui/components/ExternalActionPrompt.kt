package com.sayanthrock.githubrock.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.sayanthrock.githubrock.core.util.ExternalActionResult

/**
 * Clear fallback dialog for external app handoffs: when Obtainium or
 * App Manager is missing the user can install it or close; failures show
 * the real reason. Success shows nothing because the other app opened.
 */
@Composable
fun ExternalActionPrompt(
    result: ExternalActionResult?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    if (result == null || result is ExternalActionResult.Started) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (result) {
                    is ExternalActionResult.NotInstalled -> result.appName + " is not installed"
                    else -> "Action unavailable"
                }
            )
        },
        text = {
            Text(
                when (result) {
                    is ExternalActionResult.NotInstalled ->
                        result.appName + " is not installed on this phone. Install it, then try again."
                    is ExternalActionResult.Failed -> result.message
                    ExternalActionResult.Started -> ""
                }
            )
        },
        confirmButton = {
            if (result is ExternalActionResult.NotInstalled) {
                TextButton(onClick = {
                    onDismiss()
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result.installUrl)))
                    }
                }) { Text("Install " + result.appName) }
            } else {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
        dismissButton = {
            if (result is ExternalActionResult.NotInstalled) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}
