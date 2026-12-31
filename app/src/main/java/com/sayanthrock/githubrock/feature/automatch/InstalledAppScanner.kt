package com.sayanthrock.githubrock.feature.automatch

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

/**
 * Scans non-system installed apps using QUERY_ALL_PACKAGES, including apps
 * without a launcher entry, for auto-match/update tracking.
 */
class InstalledAppScanner(private val context: Context) {

    fun scan(onLookedAt: (Int) -> Unit = {}): List<InstalledAppInfo> {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val installed = runCatching {
            if (Build.VERSION.SDK_INT >= 33)
                pm.getInstalledApplications(
                    PackageManager.ApplicationInfoFlags.of(0L)
                )
            else pm.getInstalledApplications(0)
        }.getOrDefault(emptyList())

        var lookedAt = 0
        return installed.mapNotNull { installedInfo ->
            lookedAt++; onLookedAt(lookedAt)
            val pkg = installedInfo.packageName
            if (pkg == context.packageName) return@mapNotNull null
            val info = runCatching {
                @Suppress("DEPRECATION")
                if (Build.VERSION.SDK_INT >= 33)
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(
                        (PackageManager.GET_SIGNING_CERTIFICATES or
                            PackageManager.GET_META_DATA).toLong()))
                else pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES or
                    PackageManager.GET_META_DATA)
            }.getOrNull() ?: return@mapNotNull null
            val appInfo = info.applicationInfo ?: return@mapNotNull null
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            if (isSystem) return@mapNotNull null
            val hint = ManifestHint.extract(metaDataStrings(appInfo.metaData))
            InstalledAppInfo(
                label = pm.getApplicationLabel(appInfo).toString()
                    .takeIf { it.isNotBlank() } ?: pkg,
                packageName = pkg,
                versionName = info.versionName,
                versionCode = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
                    else @Suppress("DEPRECATION") info.versionCode.toLong(),
                isSystemApp = false,
                signerSha256 = signerSha256(info),
                installerPackage = runCatching {
                    if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName
                    else @Suppress("DEPRECATION") pm.getInstallerPackageName(pkg)
                }.getOrNull(),
                manifestRepoUrl = hint?.second,
                manifestHintKey = hint?.first
            )
        }.distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    /** String meta-data only; other types cannot be a repository hint. */
    private fun metaDataStrings(bundle: android.os.Bundle?): Map<String, String> =
        runCatching {
            bundle?.keySet()?.mapNotNull { key ->
                (bundle.get(key) as? String)?.let { key to it }
            }?.toMap().orEmpty()
        }.getOrDefault(emptyMap())

    private fun signerSha256(info: android.content.pm.PackageInfo): String? = runCatching {
        val cert = if (Build.VERSION.SDK_INT >= 28)
            info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        else @Suppress("DEPRECATION") info.signatures?.firstOrNull()?.toByteArray()
        cert?.let { MessageDigest.getInstance("SHA-256").digest(it)
            .joinToString("") { b -> "%02x".format(b) } }
    }.getOrNull()
}
