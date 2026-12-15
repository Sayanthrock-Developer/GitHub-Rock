package com.sayanthrock.githubrock.core.security

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import java.io.File
import java.security.MessageDigest

data class ApkSigningIdentity(
    val packageName: String,
    val versionCode: Long,
    val versionName: String?,
    /** SHA-256 of the current signing certificate(s); first signer when several. */
    val certificateSha256: String?,
    val allCertificateSha256: Set<String>,
    /** Past certificates from Android signing lineage (rotation history). */
    val lineageCertificateSha256: Set<String>,
    val hasMultipleSigners: Boolean
)

/**
 * Extracts signing identity from a downloaded APK and from the installed app
 * using PackageManager. Certificate fingerprints are SHA-256 of the DER
 * certificate bytes, matching `keytool -printcert` / apksigner output.
 * All calls should be made off the main thread.
 */
object ApkSigningInspector {

    fun inspectArchive(context: Context, apkFile: File): ApkSigningIdentity? {
        if (!apkFile.isFile || apkFile.length() <= 0L) return null
        val info = archiveInfo(context.packageManager, apkFile) ?: return null
        return identityOf(info)
    }

    fun inspectInstalled(context: Context, packageName: String): ApkSigningIdentity? {
        if (packageName.isBlank()) return null
        val info = installedInfo(context.packageManager, packageName) ?: return null
        return identityOf(info)
    }

    @Suppress("DEPRECATION")
    fun identityOf(info: PackageInfo): ApkSigningIdentity {
        val current: List<Signature>
        val lineage: List<Signature>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            current = signingInfo?.apkContentsSigners?.toList().orEmpty()
            lineage = if (signingInfo != null && signingInfo.hasPastSigningCertificates()) {
                signingInfo.signingCertificateHistory?.toList().orEmpty()
            } else {
                emptyList()
            }
        } else {
            current = info.signatures?.toList().orEmpty()
            lineage = emptyList()
        }
        val currentHashes = current.map { certificateSha256(it) }.toSet()
        // signingCertificateHistory includes the current cert; lineage for
        // drift purposes is strictly the *past* certificates.
        val lineageHashes = lineage.map { certificateSha256(it) }.toSet() - currentHashes
        return ApkSigningIdentity(
            packageName = info.packageName.orEmpty(),
            versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION") info.versionCode.toLong()
            },
            versionName = info.versionName,
            certificateSha256 = currentHashes.firstOrNull(),
            allCertificateSha256 = currentHashes,
            lineageCertificateSha256 = lineageHashes,
            hasMultipleSigners = currentHashes.size > 1
        )
    }

    fun certificateSha256(signature: Signature): String =
        MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
            .joinToString("") { "%02x".format(it) }

    @Suppress("DEPRECATION")
    private fun archiveInfo(pm: PackageManager, file: File): PackageInfo? {
        val flags = signingFlags()
        return runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageArchiveInfo(file.absolutePath, flags)
            }
        }.getOrNull() ?: runCatching { pm.getPackageArchiveInfo(file.absolutePath, 0) }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun installedInfo(pm: PackageManager, packageName: String): PackageInfo? {
        val flags = signingFlags()
        return runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageInfo(packageName, flags)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun signingFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
}
