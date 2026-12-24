package com.sayanthrock.githubrock.feature.automatch

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

/**
 * Scans user-visible, non-system apps WITHOUT QUERY_ALL_PACKAGES.
 * Relies on the existing manifest <queries> for MAIN/LAUNCHER, so Android
 * package-visibility rules are respected: only launcher-visible apps appear.
 * Apps without a launcher entry will not be found (documented limitation).
 */
class InstalledAppScanner(private val context: Context) {

    fun scan(onLookedAt: (Int) -> Unit = {}): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= 33)
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
            else pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        }.getOrDefault(emptyList())

        var lookedAt = 0
        return resolved.mapNotNull { resolve ->
            lookedAt++; onLookedAt(lookedAt)
            val pkg = resolve.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName) return@mapNotNull null
            val info = runCatching {
                @Suppress("DEPRECATION")
                if (Build.VERSION.SDK_INT >= 33)
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(
                        (PackageManager.GET_SIGNING_CERTIFICATES).toLong()))
                else pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
            }.getOrNull() ?: return@mapNotNull null
            val appInfo = info.applicationInfo ?: return@mapNotNull null
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            if (isSystem) return@mapNotNull null
            InstalledAppInfo(
                label = resolve.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() }
                    ?: pm.getApplicationLabel(appInfo).toString(),
                packageName = pkg,
                versionName = info.versionName,
                versionCode = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
                    else @Suppress("DEPRECATION") info.versionCode.toLong(),
                isSystemApp = false,
                signerSha256 = signerSha256(info),
                installerPackage = runCatching {
                    if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName
                    else @Suppress("DEPRECATION") pm.getInstallerPackageName(pkg)
                }.getOrNull()
            )
        }.distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    private fun signerSha256(info: android.content.pm.PackageInfo): String? = runCatching {
        val cert = if (Build.VERSION.SDK_INT >= 28)
            info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        else @Suppress("DEPRECATION") info.signatures?.firstOrNull()?.toByteArray()
        cert?.let { MessageDigest.getInstance("SHA-256").digest(it)
            .joinToString("") { b -> "%02x".format(b) } }
    }.getOrNull()
}
