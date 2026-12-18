package com.sayanthrock.githubrock.core.diagnostics

import android.net.Uri
import android.os.Build
import com.sayanthrock.githubrock.BuildConfig

object BugReportHelper {
    const val REPOSITORY_OWNER = "Sayanthrock-Developer"
    const val REPOSITORY_NAME = "GitHub-Rock"

    fun buildIssueBody(
        description: String,
        includeDeviceInfo: Boolean = true
    ): String = buildString {
        appendLine(description.trim())
        if (includeDeviceInfo) {
            appendLine()
            appendLine("---")
            appendLine("**App & Device Info**")
            appendLine("- App version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TYPE})")
            appendLine("- Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("- Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        }
    }.trim()

    fun newIssueBrowserUrl(title: String, body: String): String =
        "https://github.com/$REPOSITORY_OWNER/$REPOSITORY_NAME/issues/new" +
            "?title=${Uri.encode(title.trim())}" +
            "&body=${Uri.encode(body.trim())}"
}
