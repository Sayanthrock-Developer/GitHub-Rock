package com.sayanthrock.githubrock.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Code scanning AI Scan enablement for a repository.
 * API: GET/PATCH /repos/{owner}/{repo}/code-scanning/ai-scan
 * Weekly scheduling (`scheduled_repository_scan`) is a public preview
 * for GitHub Team and Enterprise Cloud. The REST reference may not echo
 * `scheduled_repository_scan` yet, so it is nullable.
 */
@Serializable
data class AiScanEnablement(
    @SerialName("pr_scan") val prScan: String? = null,
    @SerialName("repository_scan") val repositoryScan: String? = null,
    @SerialName("scheduled_repository_scan") val scheduledRepositoryScan: String? = null
) {
    val weeklyEnabled: Boolean get() = scheduledRepositoryScan == "enabled"
    val repositoryScanEnabled: Boolean get() = repositoryScan == "enabled"
}

@Serializable
data class AiScanUpdateRequest(
    @SerialName("scheduled_repository_scan") val scheduledRepositoryScan: String
)

/** Honest AI Scan state: real API data, or why it is unavailable. */
sealed interface AiScanState {
    data class Available(val enablement: AiScanEnablement) : AiScanState
    data class Unavailable(val reason: String) : AiScanState
}

object AiScanLinks {
    fun codeScanningUrl(owner: String, repo: String): String =
        "https://github.com/$owner/$repo/security/code-scanning"
}
