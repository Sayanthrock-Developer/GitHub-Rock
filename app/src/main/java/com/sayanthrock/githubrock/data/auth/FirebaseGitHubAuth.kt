package com.sayanthrock.githubrock.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.OAuthCredential
import com.google.firebase.auth.OAuthProvider
import com.sayanthrock.githubrock.BuildConfig

/**
 * Firebase Authentication configuration derived at build time from
 * `google-services.json` or Gradle/environment properties. Only public
 * Firebase identifiers are stored here; the GitHub OAuth client secret
 * lives solely in the Firebase Authentication console.
 */
object FirebaseGitHubAuthConfig {
    val projectId: String get() = BuildConfig.FIREBASE_PROJECT_ID.trim()
    val appId: String get() = BuildConfig.FIREBASE_APP_ID.trim()
    val apiKey: String get() = BuildConfig.FIREBASE_API_KEY.trim()

    val isConfigured: Boolean
        get() = isConfiguredValues(projectId, appId, apiKey)

    internal fun isConfiguredValues(projectId: String, appId: String, apiKey: String): Boolean =
        projectId.isNotBlank() && appId.isNotBlank() && apiKey.isNotBlank()

    internal fun authDomainFor(projectId: String): String =
        "${projectId.trim()}.firebaseapp.com"

    internal fun buildOptions(projectId: String, appId: String, apiKey: String): FirebaseOptions {
        val cleanProjectId = projectId.trim()
        require(isConfiguredValues(cleanProjectId, appId, apiKey)) {
            "Firebase configuration is incomplete."
        }
        return FirebaseOptions.Builder()
            .setProjectId(cleanProjectId)
            .setApplicationId(appId.trim())
            .setApiKey(apiKey.trim())
            .build()
    }
}

/**
 * Launches Firebase Authentication's browser-based GitHub OAuth flow and
 * hands the resulting GitHub OAuth access token back to GitHub Rock's
 * encrypted [com.sayanthrock.githubrock.core.security.TokenStore].
 */
object FirebaseGitHubAuthClient {
    internal const val GITHUB_PROVIDER_ID = "github.com"
    internal const val PROMPT_PARAM = "prompt"
    internal const val PROMPT_SELECT_ACCOUNT = "select_account"

    internal val GITHUB_SCOPES: List<String> =
        GITHUB_OAUTH_SCOPES.split(' ').filter { it.isNotBlank() }

    fun ensureAuth(context: Context): FirebaseAuth? {
        if (!FirebaseGitHubAuthConfig.isConfigured) return null
        val appContext = context.applicationContext
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(
                appContext,
                FirebaseGitHubAuthConfig.buildOptions(
                    projectId = FirebaseGitHubAuthConfig.projectId,
                    appId = FirebaseGitHubAuthConfig.appId,
                    apiKey = FirebaseGitHubAuthConfig.apiKey
                )
            )
        }
        return FirebaseAuth.getInstance()
    }

    internal fun buildGitHubProvider(auth: FirebaseAuth? = null): OAuthProvider {
        val builder = if (auth != null) {
            OAuthProvider.newBuilder(GITHUB_PROVIDER_ID, auth)
        } else {
            OAuthProvider.newBuilder(GITHUB_PROVIDER_ID)
        }
        return builder
            .setScopes(GITHUB_SCOPES)
            .addCustomParameter(PROMPT_PARAM, PROMPT_SELECT_ACCOUNT)
            .build()
    }

    fun consumePendingResult(
        activity: Activity,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ): Boolean {
        val auth = ensureAuth(activity) ?: return false
        val pending = auth.pendingAuthResult ?: return false
        pending
            .addOnSuccessListener(activity) { result -> deliverAuthResult(auth, result, onSuccess, onError) }
            .addOnFailureListener(activity) { error -> onError(formatErrorMessage(error)) }
        return true
    }

    fun startSignIn(
        activity: Activity,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val auth = ensureAuth(activity)
        if (auth == null) {
            onError("Firebase GitHub sign-in is not configured in this build.")
            return
        }
        val pending = auth.pendingAuthResult
        if (pending != null) {
            pending
                .addOnSuccessListener(activity) { result -> deliverAuthResult(auth, result, onSuccess, onError) }
                .addOnFailureListener(activity) { error -> onError(formatErrorMessage(error)) }
            return
        }
        auth.startActivityForSignInWithProvider(activity, buildGitHubProvider(auth))
            .addOnSuccessListener(activity) { result -> deliverAuthResult(auth, result, onSuccess, onError) }
            .addOnFailureListener(activity) { error -> onError(formatErrorMessage(error)) }
    }

    private fun deliverAuthResult(
        auth: FirebaseAuth,
        result: AuthResult,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val accessToken = (result.credential as? OAuthCredential)
            ?.accessToken
            ?.takeIf { it.isNotBlank() }
        // Keep GitHub Rock's Keystore TokenStore as the single account source of truth.
        runCatching { auth.signOut() }
        if (accessToken == null) {
            onError("GitHub did not return an access token. Please try signing in again.")
        } else {
            onSuccess(accessToken)
        }
    }

    internal fun formatErrorMessage(error: Exception): String {
        val raw = error.message.orEmpty()
        return when {
            error is FirebaseAuthUserCollisionException ->
                "This email is already linked to another sign-in method in Firebase."
            raw.contains("INVALID_APP_ID", ignoreCase = true) ->
                "Firebase rejected this APK's package ID (debug builds use .debug). Install the release APK (com.sayanthrock.githubrock) with its SHA-1 registered in Firebase Console, or go back and sign in with Continue with GitHub (One-time code)."
            raw.contains("INVALID_CERT_HASH", ignoreCase = true) ->
                "Firebase rejected this APK's signing certificate. Add the release SHA-1 fingerprint in Firebase Console -> Project Settings -> Your apps, or go back and sign in with Continue with GitHub (One-time code)."
            raw.contains("canceled", ignoreCase = true) || raw.contains("cancelled", ignoreCase = true) ->
                "GitHub sign-in was cancelled."
            raw.contains("network", ignoreCase = true) ->
                "Network error while contacting Firebase Authentication. Check your connection and try again."
            raw.isNotBlank() -> raw
            else -> "Firebase GitHub sign-in failed."
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
