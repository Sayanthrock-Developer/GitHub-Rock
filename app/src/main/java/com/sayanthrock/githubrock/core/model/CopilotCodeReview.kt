package com.sayanthrock.githubrock.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Repository Copilot code review settings.
 * API: GET/PATCH /repos/{owner}/{repo}/copilot/code-review/settings
 * (X-GitHub-Api-Version: 2026-03-10).
 *
 * These settings tune how Copilot reviews pull requests; they do not
 * enable Copilot code review. Reading needs Administration: read and
 * updating needs Administration: write for GitHub App / fine-grained
 * tokens. Copilot itself needs an eligible plan (Pro, Pro+, Max,
 * Business or Enterprise). Organization/enterprise endpoints do not
 * support GitHub Apps or fine-grained tokens and are not used here.
 */
@Serializable
data class CopilotReviewEffort(
    /** Null when the repository inherits its effort. */
    val configured: String? = null,
    val effective: String? = null
)

@Serializable
data class CopilotCodeReviewSettings(
    @SerialName("review_effort") val reviewEffort: CopilotReviewEffort = CopilotReviewEffort(),
    @SerialName("available_review_efforts") val availableReviewEfforts: List<String> = emptyList(),
    /**
     * Which severities Copilot leaves out: `no_filter` keeps every
     * comment, `low` leaves out low-severity comments, and
     * `low_and_medium` leaves out low- and medium-severity comments.
     * Null when the severity filter is not available for this repository.
     */
    @SerialName("severity_filter") val severityFilter: String? = null,
    @SerialName("custom_instructions_enabled") val customInstructionsEnabled: Boolean? = null,
    @SerialName("mcp_enabled") val mcpEnabled: Boolean? = null,
    /** Null when public repository search is not available here. */
    @SerialName("cross_repo_context_enabled") val crossRepoContextEnabled: Boolean? = null
)

/**
 * Partial update: omitted (null) settings are not changed by GitHub.
 * Set [reviewEffort] to `inherit` to clear the repository value.
 */
@Serializable
data class CopilotCodeReviewUpdateRequest(
    @SerialName("review_effort") val reviewEffort: String? = null,
    @SerialName("severity_filter") val severityFilter: String? = null,
    @SerialName("custom_instructions_enabled") val customInstructionsEnabled: Boolean? = null,
    @SerialName("mcp_enabled") val mcpEnabled: Boolean? = null,
    @SerialName("cross_repo_context_enabled") val crossRepoContextEnabled: Boolean? = null
)

/** Honest state: real API data, or why it is unavailable. */
sealed interface CopilotCodeReviewState {
    data class Available(val settings: CopilotCodeReviewSettings) : CopilotCodeReviewState
    data class Unavailable(val reason: String) : CopilotCodeReviewState
}

object CopilotCodeReviewOptions {
    const val INHERIT = "inherit"

    /** severity_filter value to plain-English label (value = left out). */
    val severityFilters: List<Pair<String, String>> = listOf(
        "no_filter" to "Show all severities",
        "low" to "Hide low severity",
        "low_and_medium" to "Hide low and medium severity"
    )

    fun effortLabel(effort: String): String = when (effort) {
        INHERIT -> "Inherit (organization / GitHub default)"
        else -> effort.replaceFirstChar { it.uppercase() }
    }

    fun severityLabel(value: String): String =
        severityFilters.firstOrNull { it.first == value }?.second ?: value

    fun settingsUrl(owner: String, repo: String): String =
        "https://github.com/$owner/$repo/settings/copilot/code-review"
}
