package com.sayanthrock.githubrock.data.auth

import java.util.Locale

/**
 * Honest classification of GitHub auth failures for a GitHub App
 * user-to-server token. Access is the overlap of three limits — what the
 * user can access, what the app has permission for, and where the app is
 * installed — so a bare 403/404 must not be reported as one certain cause.
 */
enum class GitHubAuthFailure {
    SessionExpiredOrRevoked,
    SsoAuthorizationRequired,
    AppPermissionOrInstallation,
    RateLimited,
    NotFoundOrNoAccess,
    NotificationsUnavailableForAppToken,
    Other
}

data class GitHubAuthErrorInfo(
    val failure: GitHubAuthFailure,
    val message: String,
    /** One-hour SAML authorization URL from X-GitHub-SSO, when present. */
    val ssoUrl: String? = null,
    /**
     * Permission sets from X-Accepted-GitHub-Permissions, when present.
     * Each inner list is one accepted set (all required together);
     * multiple inner lists are alternatives. Entries are "name: level".
     */
    val requiredPermissions: List<List<String>> = emptyList()
)

/**
 * Parse GitHub's `X-Accepted-GitHub-Permissions` header, which names the
 * fine-grained permission an endpoint accepts, e.g.
 * `pull_requests=write,contents=read; issues=read,contents=read`
 * (comma = all required together, semicolon = alternative sets).
 * Malformed entries are dropped rather than shown to the user.
 */
fun parseAcceptedGitHubPermissions(header: String?): List<List<String>> {
    if (header.isNullOrBlank()) return emptyList()
    val namePattern = Regex("^[a-z][a-z0-9_]*$")
    val levels = setOf("read", "write", "admin")
    return header.split(';').mapNotNull { set ->
        val entries = set.split(',').mapNotNull { entry ->
            val parts = entry.trim().split('=', limit = 2)
            if (parts.size != 2) return@mapNotNull null
            val name = parts[0].trim().lowercase(Locale.ROOT)
            val level = parts[1].trim().lowercase(Locale.ROOT)
            if (!namePattern.matches(name) || level !in levels) null
            else "$name: $level"
        }.distinct()
        entries.takeIf { it.isNotEmpty() }
    }.distinct()
}

private fun acceptedPermissionsNote(sets: List<List<String>>): String {
    if (sets.isEmpty()) return ""
    val rendered = sets.joinToString(" — or — ") { it.joinToString(" + ") }
    val metadataNote = if (sets == listOf(listOf("metadata: read"))) {
        " Metadata is the mandatory basic repository read every GitHub App" +
            " gets; if this still fails, the app is probably not installed" +
            " on that account/repository."
    } else ""
    return " GitHub says this needs: $rendered.$metadataNote"
}

/** GitHub App user access tokens start with `ghu_`. */
fun isGitHubAppUserToken(accessToken: String?): Boolean =
    accessToken?.startsWith("ghu_") == true

fun parseSsoAuthorizationUrl(header: String?): String? {
    if (header.isNullOrBlank()) return null
    val url = header.split(';').map { it.trim() }
        .firstOrNull { it.startsWith("url=", ignoreCase = true) }
        ?.substringAfter('=')?.trim()
        ?: return null
    // Only ever surface a github.com SSO link from the header.
    return url.takeIf {
        it.startsWith("https://github.com/orgs/") && it.contains("/sso")
    }
}

fun classifyGitHubAuthError(
    httpCode: Int,
    responseBody: String? = null,
    ssoHeader: String? = null,
    accessToken: String? = null,
    notificationsEndpoint: Boolean = false,
    acceptedPermissionsHeader: String? = null
): GitHubAuthErrorInfo {
    val body = responseBody.orEmpty()
    val requiredPermissions = parseAcceptedGitHubPermissions(acceptedPermissionsHeader)
    val permissionNote = acceptedPermissionsNote(requiredPermissions)
    val ssoUrl = parseSsoAuthorizationUrl(ssoHeader)
    val ssoMentioned = ssoUrl != null ||
        body.contains("SAML", ignoreCase = true) ||
        body.contains("single sign-on", ignoreCase = true) ||
        body.contains("SSO", ignoreCase = true)
    return when {
        httpCode == 401 -> GitHubAuthErrorInfo(
            GitHubAuthFailure.SessionExpiredOrRevoked,
            "Your GitHub session expired or was revoked. Please sign in again."
        )
        ssoMentioned && httpCode in setOf(403, 404) -> GitHubAuthErrorInfo(
            GitHubAuthFailure.SsoAuthorizationRequired,
            "This organization requires SAML SSO. Start an SSO session for the " +
                "organization on GitHub, then reauthorize Sayanth Rock Mobile and try again.",
            ssoUrl
        )
        notificationsEndpoint && httpCode in setOf(403, 404) &&
            isGitHubAppUserToken(accessToken) -> GitHubAuthErrorInfo(
            GitHubAuthFailure.NotificationsUnavailableForAppToken,
            "GitHub does not offer a notifications permission for GitHub Apps, so a " +
                "Sayanth Rock Mobile sign-in cannot read notifications. Sign in with a " +
                "personal access token or classic OAuth to use notifications."
        )
        body.contains("Resource not accessible by integration", ignoreCase = true) ||
            body.contains("Resource not accessible by personal access token", ignoreCase = true) ->
            GitHubAuthErrorInfo(
                GitHubAuthFailure.AppPermissionOrInstallation,
                "GitHub refused this for the app token. The app may not be installed on " +
                    "that account/repository, or it may lack the permission for this action. " +
                    "Install Sayanth Rock Mobile there or review its access on GitHub." +
                    permissionNote,
                requiredPermissions = requiredPermissions
            )
        httpCode == 429 || (httpCode == 403 &&
            (body.contains("rate limit", ignoreCase = true) ||
                body.contains("secondary rate", ignoreCase = true) ||
                body.contains("abuse", ignoreCase = true))) -> GitHubAuthErrorInfo(
            GitHubAuthFailure.RateLimited,
            "GitHub rate limit reached. Wait for the reset, then try again."
        )
        httpCode == 403 -> GitHubAuthErrorInfo(
            GitHubAuthFailure.AppPermissionOrInstallation,
            "GitHub denied this request (403). With an app token this can mean the app " +
                "is not installed on that account, a permission is missing, or your own " +
                "account does not have access." + permissionNote,
            requiredPermissions = requiredPermissions
        )
        httpCode == 404 -> GitHubAuthErrorInfo(
            GitHubAuthFailure.NotFoundOrNoAccess,
            "Not found, or your account/app cannot access it. GitHub hides resources " +
                "outside the user's access, the app's permissions, or its installation." +
                permissionNote,
            requiredPermissions = requiredPermissions
        )
        else -> GitHubAuthErrorInfo(
            GitHubAuthFailure.Other,
            "GitHub request failed (HTTP $httpCode)."
        )
    }
}

/** Classify a Retrofit failure without leaking the raw body into the UI. */
fun classifyGitHubAuthError(
    error: retrofit2.HttpException,
    accessToken: String? = null,
    notificationsEndpoint: Boolean = false
): GitHubAuthErrorInfo {
    val response = error.response()
    val body = runCatching { response?.errorBody()?.string() }.getOrNull()
    return classifyGitHubAuthError(
        httpCode = error.code(),
        responseBody = body,
        ssoHeader = response?.headers()?.get("X-GitHub-SSO"),
        accessToken = accessToken,
        notificationsEndpoint = notificationsEndpoint,
        acceptedPermissionsHeader = response?.headers()
            ?.get("X-Accepted-GitHub-Permissions")
    )
}
