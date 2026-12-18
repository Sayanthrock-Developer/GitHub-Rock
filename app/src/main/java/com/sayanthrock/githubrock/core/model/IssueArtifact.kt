package com.sayanthrock.githubrock.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Issue artifacts (generally available 2026-12-10).
 * REST: /repos/{owner}/{repo}/issues/{issue_number}/artifacts[/{artifact_number}]
 * Types: generic (Markdown), plan, link, embedded_html.
 * Issue artifacts only — pull request artifacts are a separate feature.
 */
@Serializable
data class IssueArtifact(
    val id: Long = 0,
    val number: Int = 0,
    val type: String = "generic",
    val name: String = "",
    val body: String = "",
    @SerialName("body_html") val bodyHtml: String? = null,
    val description: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
    val creator: Owner? = null,
    @SerialName("updated_by_actor") val updatedBy: Owner? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
) {
    val typeLabel: String get() = when (type) {
        "plan" -> "Plan"
        "link" -> "Link"
        "embedded_html" -> "HTML"
        else -> "Markdown"
    }
}

@Serializable
data class IssueArtifactRequest(
    val type: String = "generic",
    val name: String,
    val body: String
)

@Serializable
data class IssueArtifactUpdateRequest(
    val name: String? = null,
    val body: String? = null
)

object IssueArtifactLinks {
    val types = listOf("generic", "plan", "link", "embedded_html")

    fun typeLabel(type: String): String = when (type) {
        "plan" -> "Plan"
        "link" -> "Link"
        "embedded_html" -> "HTML"
        else -> "Markdown"
    }

    fun artifactUrl(owner: String, repo: String, issueNumber: Int, artifactNumber: Int): String =
        "https://github.com/$owner/$repo/issues/$issueNumber/artifacts/$artifactNumber"

    fun issueUrl(owner: String, repo: String, issueNumber: Int): String =
        "https://github.com/$owner/$repo/issues/$issueNumber"
}
