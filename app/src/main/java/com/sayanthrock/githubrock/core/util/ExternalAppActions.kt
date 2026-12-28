package com.sayanthrock.githubrock.core.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** Outcome of handing an action to another app. Never fakes success. */
sealed interface ExternalActionResult {
    data object Started : ExternalActionResult
    data class NotInstalled(val appName: String, val installUrl: String) : ExternalActionResult
    data class Failed(val message: String) : ExternalActionResult
}

/**
 * Real handoffs to Obtainium, App Manager and third-party APK installers.
 *
 * Obtainium registers the `obtainium://add/<source-url>` deep link and
 * App Manager registers `app-manager://details?id=<package>`; both are
 * documented by their projects. When the target app is missing the caller
 * shows a clear message with an install link instead of pretending.
 */
object ExternalAppActions {
    const val OBTAINIUM_INSTALL_URL = "https://github.com/ImranR98/Obtainium/releases"
    const val APP_MANAGER_INSTALL_URL = "https://github.com/MuntashirAkon/AppManager/releases"
    const val APK_MIME = "application/vnd.android.package-archive"

    fun obtainiumLink(sourceUrl: String): String =
        "obtainium://add/" + sourceUrl.trim()

    fun appManagerLink(packageName: String): String =
        "app-manager://details?id=" + packageName.trim()

    fun obtainiumUri(sourceUrl: String): Uri = Uri.parse(obtainiumLink(sourceUrl))

    fun appManagerUri(packageName: String): Uri = Uri.parse(appManagerLink(packageName))

    fun openInObtainium(context: Context, sourceUrl: String): ExternalActionResult {
        val source = sourceUrl.trim()
        if (!source.startsWith("https://", ignoreCase = true)) {
            return ExternalActionResult.Failed(
                "This app has no HTTPS source link to give Obtainium."
            )
        }
        return openDeepLink(context, obtainiumUri(source), "Obtainium", OBTAINIUM_INSTALL_URL)
    }

    fun inspectWithAppManager(context: Context, packageName: String?): ExternalActionResult {
        val pkg = packageName?.trim().orEmpty()
        if (pkg.isBlank()) {
            return ExternalActionResult.Failed(
                "Link the installed app first, then App Manager can inspect its package."
            )
        }
        return openDeepLink(context, appManagerUri(pkg), "App Manager", APP_MANAGER_INSTALL_URL)
    }

    /**
     * Opens Android's installer chooser for a downloaded APK so the user can
     * pick a third-party installer. Falls back to the system installer when
     * no chooser target exists, and reports the real error otherwise.
     */
    fun openWithExternalInstaller(context: Context, apkFile: File?): ExternalActionResult {
        if (apkFile == null || !apkFile.isFile || apkFile.length() <= 0L ||
            !apkFile.extension.equals("apk", ignoreCase = true)
        ) {
            return ExternalActionResult.Failed(
                "The downloaded APK file is no longer available. Download it again."
            )
        }
        val uri = runCatching {
            FileProvider.getUriForFile(context, context.packageName + ".files", apkFile)
        }.getOrElse { error ->
            return ExternalActionResult.Failed(
                "Could not share the APK with another installer: " +
                    (error.message ?: error.javaClass.simpleName)
            )
        }
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = ClipData.newRawUri("APK", uri)
        }
        val chooser = Intent.createChooser(viewIntent, "Open with external installer").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri("APK", uri)
        }
        return try {
            context.startActivity(chooser)
            ExternalActionResult.Started
        } catch (notFound: ActivityNotFoundException) {
            // No third-party installer answered: use the system installer.
            val systemIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                setDataAndType(uri, APK_MIME)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                clipData = ClipData.newRawUri("APK", uri)
            }
            try {
                context.startActivity(systemIntent)
                ExternalActionResult.Started
            } catch (error: Exception) {
                ExternalActionResult.Failed(
                    "No installer app could open this APK: " +
                        (error.message ?: error.javaClass.simpleName)
                )
            }
        } catch (error: Exception) {
            ExternalActionResult.Failed(
                "External installer could not open: " +
                    (error.message ?: error.javaClass.simpleName)
            )
        }
    }

    private fun openDeepLink(
        context: Context,
        uri: Uri,
        appName: String,
        installUrl: String
    ): ExternalActionResult {
        val intent = Intent(Intent.ACTION_VIEW, uri)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        @Suppress("DEPRECATION")
        val resolved = runCatching {
            context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrNull()
        if (resolved == null) {
            return ExternalActionResult.NotInstalled(appName, installUrl)
        }
        return try {
            context.startActivity(intent)
            ExternalActionResult.Started
        } catch (notFound: ActivityNotFoundException) {
            ExternalActionResult.NotInstalled(appName, installUrl)
        } catch (error: Exception) {
            ExternalActionResult.Failed(
                "$appName could not open: " + (error.message ?: error.javaClass.simpleName)
            )
        }
    }
}
