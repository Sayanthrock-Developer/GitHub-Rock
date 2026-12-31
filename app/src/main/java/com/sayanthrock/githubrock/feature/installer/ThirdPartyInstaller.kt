package com.sayanthrock.githubrock.feature.installer

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.FileProvider

data class ThirdPartyInstallerApp(val label: String, val packageName: String)

/**
 * AppMarket-style third-party installer handoff: the downloaded APK is
 * handed to another installer app already on the device (chosen in
 * Settings, or Android's chooser every time). GitHub Rock never installs
 * silently here; the receiving app asks the user to confirm, and any
 * failure falls back to the standard installer with the reason shown.
 */
class ThirdPartyInstaller(private val context: Context) {

    fun availableInstallers(): List<ThirdPartyInstallerApp> {
        val probe = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("content://placeholder/app.apk"), APK_MIME)
        }
        @Suppress("DEPRECATION")
        val resolved = runCatching {
            context.packageManager.queryIntentActivities(
                probe, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrDefault(emptyList())
        return resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(context.packageManager)
                    ?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                ThirdPartyInstallerApp(label, pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun install(request: InstallRequest, chosenPackage: String?): InstallOutcome {
        if (!request.userConfirmed)
            return InstallOutcome.Failed("Install cancelled: no user confirmation.")
        val file = request.apkFile
        if (!file.isFile || file.length() <= 0L || !file.extension.equals("apk", true))
            return InstallOutcome.Failed("APK file is missing or invalid. Download it again.")
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context, context.packageName + ".files", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_ACTIVITY_NEW_TASK)
                clipData = android.content.ClipData.newRawUri("APK", uri)
                if (!chosenPackage.isNullOrBlank()) setPackage(chosenPackage)
            }
            val target = if (chosenPackage.isNullOrBlank())
                // Chooser itself needs the read grant + ClipData, or the
                // chosen installer receives a URI it cannot open on
                // Android 15 and the install fails silently there.
                Intent.createChooser(intent, "Install with")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    .apply { clipData = android.content.ClipData.newRawUri("APK", uri) }
            else intent
            if (context.packageManager.resolveActivity(
                    target, PackageManager.MATCH_DEFAULT_ONLY) == null &&
                !chosenPackage.isNullOrBlank()) {
                return InstallOutcome.FellBackToStandard(
                    "The chosen installer app is no longer available; " +
                    "using the standard installer.")
            }
            context.startActivity(target)
            InstallOutcome.Started(InstallerMode.THIRD_PARTY)
        }.getOrElse { e ->
            InstallOutcome.FellBackToStandard(
                "Third-party installer handoff failed " +
                "(${e.message ?: e.javaClass.simpleName}); using the standard installer.")
        }
    }

    companion object { const val APK_MIME = "application/vnd.android.package-archive" }
}
