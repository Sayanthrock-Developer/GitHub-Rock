package com.sayanthrock.githubrock.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GitHubNotification(
    val id: String,
    val unread: Boolean,
    val reason: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("last_read_at") val lastReadAt: String? = null,
    val subject: GitHubNotificationSubject,
    val repository: GitHubNotificationRepository,
    val url: String? = null
)

@Serializable
data class GitHubNotificationSubject(
    val title: String,
    val url: String? = null,
    @SerialName("latest_comment_url") val latestCommentUrl: String? = null,
    val type: String
)

@Serializable
data class GitHubNotificationRepository(
    val id: Long,
    val name: String,
    @SerialName("full_name") val fullName: String,
    val owner: GitHubNotificationOwner,
    @SerialName("html_url") val htmlUrl: String? = null,
    val private: Boolean = false
)

@Serializable
data class GitHubNotificationOwner(
    val login: String,
    @SerialName("avatar_url") val avatarUrl: String? = null
)

/**
 * Browser URL for a notification thread. The API subject URL points at
 * api.github.com, which renders raw JSON in a browser, so convert it to the
 * matching github.com page (issues, pull requests, commits, releases).
 */
fun GitHubNotification.htmlUrl(): String {
    val api = subject.url?.trim().orEmpty()
    val match = Regex("""^https://api\.github\.com/repos/([^/]+)/([^/]+)/(.+)$""").find(api)
    if (match != null) {
        val (owner, repo, rest) = match.destructured
        val page = when {
            rest.startsWith("pulls/") -> "pull/" + rest.removePrefix("pulls/")
            rest.startsWith("commits/") -> "commit/" + rest.removePrefix("commits/")
            else -> rest
        }
        return "https://github.com/$owner/$repo/$page"
    }
    return repository.htmlUrl?.takeIf(String::isNotBlank)
        ?: "https://github.com/${repository.fullName}"
}

/** Exact in-app destination for a notification thread. */
data class NotificationTarget(val section: String, val targetId: String? = null)

fun GitHubNotification.target(): NotificationTarget {
    val api = subject.url?.trim().orEmpty()
    val match = Regex("""^https://api\.github\.com/repos/[^/]+/[^/]+/(issues|pulls|releases|commits|discussions)/([^/]+)$""").find(api)
    if (match != null) {
        val section = when (match.groupValues[1]) {
            "pulls" -> "pulls"; "issues" -> "issues"; "releases" -> "releases"
            "commits" -> "commits"; else -> "discussions"
        }
        return NotificationTarget(section, match.groupValues[2])
    }
    return NotificationTarget(when {
        subject.type.equals("Issue", true) -> "issues"
        subject.type.equals("PullRequest", true) -> "pulls"
        subject.type.equals("Release", true) -> "releases"
        subject.type.equals("Discussion", true) -> "discussions"
        subject.type.equals("Commit", true) -> "commits"
        subject.type.equals("CheckSuite", true) -> "actions"
        else -> "overview"
    })
}
