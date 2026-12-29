package com.sayanthrock.githubrock.data.auth

import com.sayanthrock.githubrock.BuildConfig
import java.net.URLEncoder

/**
 * Public identity of the Sayanth Rock Mobile GitHub App
 * (https://github.com/apps/sayanth-rock-mobile), used for GitHub login.
 *
 * A GitHub App client ID is a public identifier, not a secret. The client
 * secret and private key must never be bundled in the Android app; browser
 * authorization-code exchange therefore stays on the trusted backend.
 */
object GitHubAppConfig {
    const val APP_NAME = "Sayanth Rock Mobile"
    const val CALLBACK_URI = "githubrock://oauth/callback"

    val slug: String get() = BuildConfig.GITHUB_APP_SLUG.ifBlank { "sayanth-rock-mobile" }
    val appId: String get() = BuildConfig.GITHUB_APP_ID
    val clientId: String get() = BuildConfig.GITHUB_APP_CLIENT_ID

    /**
     * Fine-grained permissions GitHub-Rock features require from this GitHub
     * App. The public app registration already grants these (verified via
     * GET /apps/sayanth-rock-mobile); they are listed here for in-app
     * guidance. GitHub Apps have no notifications permission, so the
     * Notifications API is not available to a GitHub App user token.
     */
    val requiredPermissions: List<String> = listOf(
        "metadata:read", "contents:write", "issues:write", "pull_requests:write",
        "actions:write", "workflows:write", "checks:write", "statuses:write",
        "deployments:write", "discussions:write", "packages:write", "pages:write",
        "administration:write", "secrets:write", "environments:write",
        "repository_projects:write", "organization_projects:write",
        "members:read", "profile:write", "emails:write", "followers:write",
        "starring:write", "watching:write", "gists:write", "blocking:write"
    )

    val publicPageUrl: String get() = "https://github.com/apps/$slug"
    val installUrl: String get() = "https://github.com/apps/$slug/installations/new"
    val manageInstallationsUrl: String get() = "https://github.com/settings/installations"

    /** Every GitHub-side access control the user may need to edit. */
    val authorizedAppsUrl: String get() = "https://github.com/settings/applications"
    val personalAccessTokensUrl: String get() = "https://github.com/settings/tokens"
    val sshAndGpgKeysUrl: String get() = "https://github.com/settings/keys"
    val securitySettingsUrl: String get() = "https://github.com/settings/security"
    /** Review or revoke this app's access for the signed-in user. */
    val reviewAccessUrl: String? get() = clientId.takeIf { it.isNotBlank() }?.let { "https://github.com/settings/connections/applications/$it" }

    /**
     * Page where the user reviews Permissions, taps Revoke access, and
     * grants Organization access (Grant) for each organization. GitHub
     * shows all three on the same connection page; only the user can tap
     * Grant/Revoke there — the app cannot grant itself org access.
     */
    val organizationAccessUrl: String
        get() = reviewAccessUrl ?: "https://github.com/settings/applications"

    /** SAML SSO sign-in page for an organization that requires it. */
    fun organizationSsoUrl(organization: String): String {
        val login = organization.trim().removePrefix("@")
        // Only a plain organization login may form the path; anything else
        // falls back to GitHub's security settings instead of building a
        // crafted URL from untrusted text.
        return if (login.matches(Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?$"))) {
            "https://github.com/orgs/$login/sso"
        } else {
            "https://github.com/settings/security"
        }
    }

    /** GitHub App client IDs start with "Iv"; classic OAuth App IDs start with "Ov". */
    fun isGitHubAppClientId(clientId: String): Boolean =
        clientId.trim().startsWith("Iv")

    /**
     * GitHub Apps do not accept OAuth scopes for user access tokens; the only
     * supported scope value is `offline_access`, which requests an expiring
     * user token plus a refresh token. Classic OAuth Apps keep their scopes.
     */
    fun deviceFlowScope(clientId: String, oauthAppScopes: String): String =
        if (isGitHubAppClientId(clientId)) "offline_access" else oauthAppScopes

    /**
     * Browser authorization URL for the GitHub App account chooser
     * (Continue / Select another account / Use a different account).
     * Requires `githubrock://oauth/callback` to be registered as a Callback
     * URL in the GitHub App settings; the returned code must be exchanged on
     * the trusted backend because GitHub requires the client secret there.
     */
    fun authorizeUrl(state: String, codeChallenge: String): String {
        fun enc(value: String) = URLEncoder.encode(value, Charsets.UTF_8.name())
        return "https://github.com/login/oauth/authorize" +
            "?client_id=${enc(clientId)}" +
            "&redirect_uri=${enc(CALLBACK_URI)}" +
            "&state=${enc(state)}" +
            "&scope=offline_access" +
            "&code_challenge=${enc(codeChallenge)}" +
            "&code_challenge_method=S256" +
            "&prompt=select_account"
    }
}
