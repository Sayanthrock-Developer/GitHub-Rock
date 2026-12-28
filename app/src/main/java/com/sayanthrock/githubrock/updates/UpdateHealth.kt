package com.sayanthrock.githubrock.updates

import com.sayanthrock.githubrock.data.local.TrackedAppEntity

/** One real problem with a tracked app's update setup. No invented data. */
enum class UpdateHealthIssue {
    /** Linked source, but the app is not installed on this phone. */
    NotInstalled,

    /** Source added (e.g. starred/scan) without linking an installed package. */
    NotLinked,

    /** Installed, but no trusted signing-certificate hash is recorded yet. */
    NoCertificateHash,

    /** Several tracked sources point at the same installed package. */
    MultipleSources
}

data class UpdateHealthSummary(
    val total: Int,
    val notInstalled: Int,
    val notLinked: Int = 0,
    val noCertificateHash: Int,
    val multipleSources: Int,
    val healthy: Int
)

/**
 * Update-health checks over the tracked-app library, computed only from
 * stored records (installed version, trusted certificate, package links).
 */
object UpdateHealth {
    fun isInstalled(app: TrackedAppEntity): Boolean =
        !app.packageName.isNullOrBlank() && !app.installedVersionName.isNullOrBlank()

    fun issuesFor(app: TrackedAppEntity, all: List<TrackedAppEntity>): Set<UpdateHealthIssue> {
        val issues = mutableSetOf<UpdateHealthIssue>()
        if (app.packageName.isNullOrBlank()) issues += UpdateHealthIssue.NotLinked
        else if (!isInstalled(app)) issues += UpdateHealthIssue.NotInstalled
        if (isInstalled(app) && app.trustedCertificateSha256.isNullOrBlank()) {
            issues += UpdateHealthIssue.NoCertificateHash
        }
        val pkg = app.packageName?.takeIf(String::isNotBlank)
        if (pkg != null && all.count { it.packageName == pkg } > 1) {
            issues += UpdateHealthIssue.MultipleSources
        }
        return issues
    }

    fun summarize(apps: List<TrackedAppEntity>): UpdateHealthSummary {
        var notInstalled = 0
        var notLinked = 0
        var noCertificateHash = 0
        var multipleSources = 0
        var healthy = 0
        apps.forEach { app ->
            val issues = issuesFor(app, apps)
            if (UpdateHealthIssue.NotInstalled in issues) notInstalled++
            if (UpdateHealthIssue.NotLinked in issues) notLinked++
            if (UpdateHealthIssue.NoCertificateHash in issues) noCertificateHash++
            if (UpdateHealthIssue.MultipleSources in issues) multipleSources++
            if (issues.isEmpty()) healthy++
        }
        return UpdateHealthSummary(
            total = apps.size,
            notInstalled = notInstalled,
            notLinked = notLinked,
            noCertificateHash = noCertificateHash,
            multipleSources = multipleSources,
            healthy = healthy
        )
    }

    /** The persisted "hide non-installed apps" health option. */
    fun visible(apps: List<TrackedAppEntity>, hideNonInstalled: Boolean): List<TrackedAppEntity> =
        if (!hideNonInstalled) apps
        else apps.filter(::isInstalled)
}
