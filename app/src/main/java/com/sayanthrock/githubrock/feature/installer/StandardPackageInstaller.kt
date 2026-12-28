package com.sayanthrock.githubrock.feature.installer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import com.sayanthrock.githubrock.core.util.DeveloperVerificationGuidance
import com.sayanthrock.githubrock.core.util.InstalledApkStateResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Receives PackageInstaller session status from the privileged (Shizuku/Sui)
 * path; forwards the system user-action confirmation intent when Android
 * still requires one. Coordinator: register in AndroidManifest.xml as
 * exported=false (see explore-install-HOOKS.md) — without that declaration
 * the PendingIntent broadcast is never delivered and a required system
 * prompt would silently not appear.
 */
class InstallStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
            confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (confirm != null) runCatching { context.startActivity(confirm) }
        }
        // Success/failure is observable via package state; Downloads UI refresh
        // already re-resolves installed state. No silent retry here.
    }
}

/**
 * Standard installer (the default; privileged modes are off unless the user
 * selects and authorizes them). Delegates to the existing, proven
 * [InstalledApkStateResolver.launchInstaller] intent flow so behaviour is
 * identical to today: downgrade, signature-mismatch and
 * unknown-sources checks all run and surface honest errors, and Android's
 * installer UI asks the user to confirm. A raw PackageInstaller session was
 * deliberately NOT used here: it would skip those pre-checks and report
 * failures only via the status receiver, with no user-visible reason.
 */
class StandardPackageInstaller(private val context: Context) {

    suspend fun install(request: InstallRequest): InstallOutcome {
        if (!request.userConfirmed)
            return InstallOutcome.Failed("Install cancelled: no user confirmation.")
        val file = request.apkFile
        if (!file.isFile || file.length() <= 0L || !file.extension.equals("apk", true))
            return InstallOutcome.Failed("APK file is missing or invalid. Download it again.")
        // Archive parse + signature checks on IO; only startActivity on Main,
        // so large APKs never jank or ANR the UI thread.
        val prepared = withContext(Dispatchers.IO) {
            InstalledApkStateResolver.prepareInstaller(context, file)
        }
        val launched = prepared.fold(
            onSuccess = { withContext(Dispatchers.Main.immediate) {
                InstalledApkStateResolver.launchPrepared(context, it)
            } },
            onFailure = { Result.failure(it) }
        )
        return launched
            .fold(
                onSuccess = { InstallOutcome.Started(InstallerMode.STANDARD) },
                onFailure = { e ->
                    val message = e.message ?: "Standard installer failed."
                    // Conditional developer-verification hint only; Android
                    // gives no signal that verification caused this failure,
                    // and already-explained failures get no extra text.
                    val hint = DeveloperVerificationGuidance.failureHint(message)
                    InstallOutcome.Failed(
                        if (hint == null) message else message + "\n\n" + hint
                    )
                },
            )
    }

    companion object {
        const val ACTION_INSTALL_STATUS =
            "com.sayanthrock.githubrock.INSTALL_STATUS"
    }
}
