package com.sayanthrock.githubrock.core.security

import com.sayanthrock.githubrock.data.local.DownloadEntity

/**
 * Single install gate every install entry point must consult immediately
 * before handing an APK to the system installer (Downloads list, actions
 * sheet, tracked-app update, detail screen). Defence in depth: the worker
 * already withholds the installable state, this also covers legacy rows and
 * any future entry point.
 */
object InstallGate {
    fun blockReason(item: DownloadEntity): String? = when {
        item.checksumVerificationStatus == ChecksumVerificationStatus.FAILED.wireValue ->
            "SHA-256 verification failed for this file. Download it again; it will not be installed."
        item.installBlocked ->
            item.signingWarning ?: "Installing this file is blocked by signing verification."
        else -> null
    }

    fun canInstall(item: DownloadEntity): Boolean = blockReason(item) == null
}
