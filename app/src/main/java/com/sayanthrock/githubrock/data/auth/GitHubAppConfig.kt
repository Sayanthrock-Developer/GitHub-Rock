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

    val publicPageUrl: String get() = "https://github.com/apps/$slug"
    val installUrl: String get() = "https://github.com/apps/$slug/installations/new"
    val manageInstallationsUrl: String get() = "https://github.com/settings/installations"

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
