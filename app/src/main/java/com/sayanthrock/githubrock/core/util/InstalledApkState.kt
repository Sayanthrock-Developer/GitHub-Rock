package com.sayanthrock.githubrock.core.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File

/** Immutable package state used by the Downloads/Library UI. */
data class InstalledApkState(
    val packageName: String,
    val installed: Boolean,
    val installedVersionCode: Long?,
    val installedVersionName: String?,
    val label: String?,
    val icon: Drawable?,
    val launchIntent: Intent?,
    val downloadedVersionCode: Long?,
    val downloadedVersionName: String?
) {
    val isUpdateAvailable: Boolean
        get() = installed && downloadedVersionCode != null && installedVersionCode != null && downloadedVersionCode > installedVersionCode

    val isSameOrOlderVersion: Boolean
        get() = installed && downloadedVersionCode != null && installedVersionCode != null && downloadedVersionCode <= installedVersionCode
}

/** A validated installer handoff: archive/signature checks already done off
 *  the main thread; only startActivity remains, on the main thread. */
class PreparedApkInstall internal constructor(
    internal val candidates: List<Pair<Intent, List<android.content.pm.ResolveInfo>>>,
    internal val uri: Uri?,
    internal val settingsIntent: Intent?
)

/** PackageManager-backed resolver. All calls should be made off the main thread. */
object InstalledApkStateResolver {
    @Suppress("DEPRECATION")
    fun resolve(context: Context, apkFile: File): InstalledApkState? {
        if (!apkFile.isFile || apkFile.length() <= 0L || !apkFile.extension.equals("apk", ignoreCase = true)) return null
        val pm = context.packageManager
        val archive = resolveArchive(pm, apkFile)

        if (archive == null) {
            return InstalledApkState(
                packageName = apkFile.nameWithoutExtension,
                installed = false,
                installedVersionCode = null,
                installedVersionName = null,
                label = apkFile.nameWithoutExtension,
                icon = null,
                launchIntent = null,
                downloadedVersionCode = null,
                downloadedVersionName = null
            )
        }

        archive.applicationInfo?.let {
            it.sourceDir = apkFile.absolutePath
            it.publicSourceDir = apkFile.absolutePath
        }

        val packageName = archive.packageName
        val downloadedVersionCode = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode else archive.versionCode.toLong()
        val installed = runCatching {
            if (Build.VERSION.SDK_INT >= 33) pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            else pm.getPackageInfo(packageName, 0)
        }.getOrNull()
        val installedVersionCode = installed?.let { if (Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong() }
        val installedAppInfo = installed?.applicationInfo
        val label = installedAppInfo?.let { pm.getApplicationLabel(it).toString() }
            ?: archive.applicationInfo?.let { pm.getApplicationLabel(it).toString() }
        val icon = installedAppInfo?.loadIcon(pm) ?: archive.applicationInfo?.loadIcon(pm)
        val launchIntent = installed?.let { pm.getLaunchIntentForPackage(packageName) }

        return InstalledApkState(
            packageName = packageName,
            installed = installed != null,
            installedVersionCode = installedVersionCode,
            installedVersionName = installed?.versionName,
            label = label,
            icon = icon,
            launchIntent = launchIntent,
            downloadedVersionCode = downloadedVersionCode,
            downloadedVersionName = archive.versionName
        )
    }

    @Suppress("DEPRECATION")
    private fun resolveArchive(pm: PackageManager, file: File): PackageInfo? {
        val baseFlags = PackageManager.GET_META_DATA or PackageManager.GET_PERMISSIONS
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            baseFlags or PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            baseFlags or PackageManager.GET_SIGNATURES
        }
        return runCatching { pm.getPackageArchiveInfo(file.absolutePath, flags) }.getOrNull()
            ?: runCatching { pm.getPackageArchiveInfo(file.absolutePath, 0) }.getOrNull()
    }

    /** Signing certificate bytes as comparable strings; empty when unavailable. */
    @Suppress("DEPRECATION")
    internal fun signingCertificates(info: PackageInfo): Set<String> = runCatching {
        if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners
                ?.map { android.util.Base64.encodeToString(it.toByteArray(), android.util.Base64.NO_WRAP) }
                ?.toSet().orEmpty()
        } else {
            info.signatures
                ?.map { android.util.Base64.encodeToString(it.toByteArray(), android.util.Base64.NO_WRAP) }
                ?.toSet().orEmpty()
        }
    }.getOrDefault(emptySet())

    /** All certificates in the APK signing lineage (rotation history). */
    internal fun signingCertificateHistory(info: PackageInfo): Set<String> = runCatching {
        if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.signingCertificateHistory
                ?.map { android.util.Base64.encodeToString(it.toByteArray(), android.util.Base64.NO_WRAP) }
                ?.toSet().orEmpty()
        } else emptySet()
    }.getOrDefault(emptySet())

    fun launchInstalledApp(context: Context, state: InstalledApkState): Boolean {
        val intent = state.launchIntent ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    /**
     * Validates the downloaded APK for Android's package installer. This does
     * the blocking archive parse and signature comparison, so call it off the
     * main thread, then hand the result to [launchPrepared] on the main
     * thread. Revalidating immediately before the handoff prevents a stale,
     * missing, non-APK, or replaced file from being presented as installable.
     */
    @Suppress("DEPRECATION")
    fun prepareInstaller(context: Context, apkFile: File, expectedPackage: String? = null): Result<PreparedApkInstall> = runCatching {
        require(apkFile.isFile && apkFile.length() > 0L) {
            "The downloaded APK file is no longer available. Download it again."
        }
        require(apkFile.extension.equals("apk", ignoreCase = true)) {
            "Only APK files can be installed."
        }

        val packageManager = context.packageManager
        val archive = resolveArchive(packageManager, apkFile)
            ?: error("Android could not parse the downloaded APK. Download it again.")
        require(archive.packageName.isNotBlank()) { "Downloaded APK has no package name." }
        require(expectedPackage.isNullOrBlank() || archive.packageName == expectedPackage) {
            "This APK is ${archive.packageName}, not the expected $expectedPackage. " +
                "Download the correct update again."
        }

        // Clear pre-checks so downgrade / signature problems are explained
        // instead of failing silently inside the system installer.
        val installed = runCatching {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(
                archive.packageName,
                if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
                else PackageManager.GET_SIGNATURES
            )
        }.getOrNull()
        if (installed != null) {
            val archiveCode = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode
                else archive.versionCode.toLong()
            val installedCode = if (Build.VERSION.SDK_INT >= 28) installed.longVersionCode
                else installed.versionCode.toLong()
            require(archiveCode >= installedCode) {
                "This APK (${archive.versionName ?: archiveCode}) is older than the installed " +
                    "version (${installed.versionName ?: installedCode}). Android does not allow " +
                    "downgrading; uninstall the app first if you really want the older version."
            }
            val archiveCerts = signingCertificates(archive)
            val installedCerts = signingCertificates(installed)
            // Key rotation: a rotated APK's current signer differs from the
            // installed signer, but its signing-certificate history contains
            // the old key and Android accepts the update. Exact-set equality
            // blocked every such update as a signature mismatch.
            val archiveLineage = signingCertificateHistory(archive)
            require(
                archiveCerts.isEmpty() || installedCerts.isEmpty() ||
                    archiveCerts.intersect(installedCerts).isNotEmpty() ||
                    archiveLineage.intersect(installedCerts).isNotEmpty()
            ) {
                "This APK is signed with a different key than the installed app, so Android " +
                    "cannot update it. Uninstall the existing app first, then install this APK."
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                android.net.Uri.parse("package:" + context.packageName)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val fallbackSettingsIntent = Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:" + context.packageName)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val targetSettings = sequenceOf(settingsIntent, fallbackSettingsIntent)
                .firstOrNull { packageManager.resolveActivity(it, PackageManager.MATCH_DEFAULT_ONLY) != null }
            requireNotNull(targetSettings) {
                "Enable Install unknown apps for GitHub Rock in Android Settings, then tap Install again."
            }
            return@runCatching PreparedApkInstall(emptyList(), null, targetSettings)
        }

        /*
         * Prefer ACTION_VIEW with the APK MIME type on API 29+ (ACTION_INSTALL_PACKAGE is
         * deprecated and resolves to broken trampolines on some OEMs), and fall back to
         * ACTION_INSTALL_PACKAGE if needed. Try each resolved intent in order so a
         * trampoline failure on one action seamlessly falls through to the other.
         */
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", apkFile)
        val intents = listOf(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                clipData = android.content.ClipData.newRawUri("APK", uri)
            },
            Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                clipData = android.content.ClipData.newRawUri("APK", uri)
            }
        )

        val candidates = intents.mapNotNull { intent ->
            val activities = packageManager.queryIntentActivities(
                intent,
                PackageManager.MATCH_DEFAULT_ONLY
            )
            if (activities.isEmpty()) null else intent to activities
        }

        require(candidates.isNotEmpty()) {
            "Android package installer is unavailable for APK files on this device."
        }

        PreparedApkInstall(candidates, uri, null)
    }

    /** Main-thread half: only grant + startActivity, no APK parsing. */
    fun launchPrepared(context: Context, prepared: PreparedApkInstall): Result<Unit> = runCatching {
        prepared.settingsIntent?.let { settings ->
            context.startActivity(settings)
            throw UnknownSourcesException(
                "Enable Install unknown apps for GitHub Rock, then tap Install again."
            )
        }
        val uri = requireNotNull(prepared.uri) { "APK file is missing or invalid. Download it again." }
        var lastLaunchError: Throwable? = null
        var launched = false
        for ((installIntent, installerActivities) in prepared.candidates) {
            installerActivities.forEach { resolveInfo ->
                val targetPackage = resolveInfo.activityInfo?.packageName ?: return@forEach
                runCatching {
                    context.grantUriPermission(
                        targetPackage,
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            val startResult = runCatching { context.startActivity(installIntent) }
            if (startResult.isSuccess) {
                launched = true
                break
            }
            lastLaunchError = startResult.exceptionOrNull()
        }
        if (!launched) {
            throw lastLaunchError ?: IllegalStateException(
                "Android package installer could not be opened on this device."
            )
        }
    }

    /** Blocking convenience for non-coroutine callers; prefer prepare+launch. */
    fun launchInstaller(context: Context, apkFile: File): Result<Unit> =
        prepareInstaller(context, apkFile).fold(
            onSuccess = { launchPrepared(context, it) },
            onFailure = { Result.failure(it) }
        )

}

/** Install blocked only by the unknown-sources grant; Settings was opened. */
class UnknownSourcesException(message: String) : Exception(message)
