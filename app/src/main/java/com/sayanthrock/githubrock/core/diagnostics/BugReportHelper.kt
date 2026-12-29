package com.sayanthrock.githubrock.core.diagnostics

import android.net.Uri
import android.os.Build
import com.sayanthrock.githubrock.BuildConfig

enum class FeedbackCategory(
    val label: String,
    val titlePrefix: String,
    val githubLabel: String?
) {
    Bug(label = "Bug", titlePrefix = "[Bug]", githubLabel = "bug"),
    FeatureRequest(label = "Feature request", titlePrefix = "[Feature]", githubLabel = "enhancement"),
    ChangeRequest(label = "Change request", titlePrefix = "[Change request]", githubLabel = "enhancement"),
    Other(label = "Other", titlePrefix = "[Feedback]", githubLabel = null)
}

enum class FeedbackTopic(val label: String) {
    InstallUpdate("Install / Update"),
    SearchDiscovery("Search & Discovery"),
    RepoDetails("Repo details"),
    AuthAccount("Auth & Account"),
    UiUx("UI / UX"),
    TranslationLanguage("Translation / Language"),
    Performance("Performance"),
    Other("Other")
}

object BugReportHelper {
    const val REPOSITORY_OWNER = "Sayanthrock-Developer"
    const val REPOSITORY_NAME = "GitHub-Rock"

    fun formatIssueTitle(
        rawTitle: String,
        category: FeedbackCategory = FeedbackCategory.Bug
    ): String {
        val trimmed = rawTitle.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith(category.titlePrefix)) trimmed else "${category.titlePrefix}: $trimmed"
    }

    fun buildIssueBody(
        description: String,
        includeDeviceInfo: Boolean = true,
        category: FeedbackCategory? = null,
        topic: FeedbackTopic? = null
    ): String = buildString {
        appendLine(description.trim())
        val hasMetadata = category != null || topic != null
        if (hasMetadata || includeDeviceInfo) {
            appendLine()
            appendLine("---")
        }
        if (hasMetadata) {
            appendLine("**Feedback Details**")
            category?.let { appendLine("- Category: ${it.label}") }
            topic?.let { appendLine("- Topic: ${it.label}") }
        }
        if (includeDeviceInfo) {
            if (hasMetadata) appendLine()
            appendLine("**App & Device Info**")
            appendLine("- App version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TYPE})")
            appendLine("- Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("- Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        }
    }.trim()

    fun newIssueBrowserUrl(
        title: String,
        body: String,
        labels: List<String> = emptyList()
    ): String = buildString {
        append("https://github.com/$REPOSITORY_OWNER/$REPOSITORY_NAME/issues/new")
        append("?title=${Uri.encode(title.trim())}")
        append("&body=${Uri.encode(body.trim())}")
        if (labels.isNotEmpty()) {
            append("&labels=${Uri.encode(labels.joinToString(","))}")
        }
    }

    fun issueBrowserUrl(issueNumber: Int): String =
        "https://github.com/$REPOSITORY_OWNER/$REPOSITORY_NAME/issues/$issueNumber"
}
