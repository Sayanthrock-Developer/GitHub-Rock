package com.sayanthrock.githubrock.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.OAuthCredential
import com.google.firebase.auth.OAuthProvider
import com.sayanthrock.githubrock.BuildConfig
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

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

    // Reject placeholders / truncated values instead of showing a
    // "configured" Firebase login that can only fail at runtime.
    private val PROJECT_ID_PATTERN = Regex("^[a-z][a-z0-9-]{4,28}[a-z0-9]$")
    private val APP_ID_PATTERN = Regex("^1:[0-9]+:android:[0-9a-fA-F]+$")
    private val API_KEY_PATTERN = Regex("^AIza[0-9A-Za-z_-]{20,}$")

    internal fun isConfiguredValues(projectId: String, appId: String, apiKey: String): Boolean =
        PROJECT_ID_PATTERN.matches(projectId.trim()) &&
            APP_ID_PATTERN.matches(appId.trim()) &&
            API_KEY_PATTERN.matches(apiKey.trim())

    internal fun authDomainFor(projectId: String): String =
        "${projectId.trim()}.firebaseapp.com"

    /** Exact callback the GitHub OAuth App must register for Firebase. */
    internal fun authHandlerUrlFor(projectId: String): String =
        "https://${authDomainFor(projectId)}/__/auth/handler"

    internal fun buildOptions(projectId: String, appId: String, apiKey: String): FirebaseOptions {
        val cleanProjectId = projectId.trim()
        require(isConfiguredValues(cleanProjectId, appId, apiKey)) {
            "Firebase configuration is incomplete."
        }
        // Android FirebaseOptions has no setAuthDomain(); Firebase Auth
        // derives the OAuth redirect domain from the project ID
        // (see authDomainFor), so setting the project ID is sufficient.
        return FirebaseOptions.Builder()
            .setProjectId(cleanProjectId)
            .setApplicationId(appId.trim())
            .setApiKey(apiKey.trim())
            .build()
    }
}

/**
 * Guards one pending browser sign-in result against duplicate delivery.
 * The same pending task is delivered at most once, even across repeated
 * activity resumes after it completes, so a cancelled or failed sign-in
 * is reported once honestly instead of looping on every resume.
 */
internal class PendingDeliveryGuard {
    private val inFlight = AtomicBoolean(false)
    @Volatile private var lastClaimed: Any? = null

    fun tryClaim(token: Any): Boolean {
        if (lastClaimed === token) return false
        if (!inFlight.compareAndSet(false, true)) return false
        if (lastClaimed === token) {
            inFlight.set(false)
            return false
        }
        lastClaimed = token
        return true
    }

    fun release() {
        inFlight.set(false)
    }
}

/**
 * Launches Firebase Authentication's browser-based GitHub OAuth flow and
 * hands the resulting GitHub OAuth access token back to GitHub Rock's
 * encrypted [com.sayanthrock.githubrock.core.security.TokenStore].
 */
object FirebaseGitHubAuthClient {
    internal const val GITHUB_PROVIDER_ID = "github.com"

    internal val GITHUB_SCOPES: List<String> =
        GITHUB_OAUTH_SCOPES.split(' ').filter { it.isNotBlank() }

    private const val AUTH_APP_NAME = "github-rock-auth"
    private val pendingDeliveryGuard = PendingDeliveryGuard()

    fun ensureAuth(context: Context): FirebaseAuth? {
        if (!FirebaseGitHubAuthConfig.isConfigured) return null
        val appContext = context.applicationContext
        val options = FirebaseGitHubAuthConfig.buildOptions(
            projectId = FirebaseGitHubAuthConfig.projectId,
            appId = FirebaseGitHubAuthConfig.appId,
            apiKey = FirebaseGitHubAuthConfig.apiKey
        )
        val apps = FirebaseApp.getApps(appContext)
        val defaultApp = apps.firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
        // The google-services plugin auto-initialises the default app. Use it
        // only when it really is this build's registered app; a stale default
        // (wrong package/app ID) must not silently hijack sign-in.
        if (defaultApp != null && optionsMatch(defaultApp.options, options)) {
            return FirebaseAuth.getInstance(defaultApp)
        }
        val namedApp = apps.firstOrNull { it.name == AUTH_APP_NAME }
            ?: FirebaseApp.initializeApp(appContext, options, AUTH_APP_NAME)
        return FirebaseAuth.getInstance(namedApp)
    }

    internal fun optionsMatch(actual: FirebaseOptions, expected: FirebaseOptions): Boolean =
        actual.projectId == expected.projectId &&
            actual.applicationId == expected.applicationId &&
            actual.apiKey == expected.apiKey

    internal fun buildGitHubProvider(auth: FirebaseAuth? = null): OAuthProvider {
        val builder = if (auth != null) {
            OAuthProvider.newBuilder(GITHUB_PROVIDER_ID, auth)
        } else {
            OAuthProvider.newBuilder(GITHUB_PROVIDER_ID)
        }
        return builder
            // GitHub's OAuth authorize endpoint does not support OIDC
            // parameters such as prompt=select_account; sending only the
            // scopes keeps the request within GitHub's documented API.
            .setScopes(GITHUB_SCOPES)
            .build()
    }

    fun consumePendingResult(
        activity: Activity,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ): Boolean {
        val auth = ensureAuth(activity) ?: return false
        val pending = auth.pendingAuthResult ?: return false
        if (!pendingDeliveryGuard.tryClaim(pending)) return true
        pending.addOnCompleteListener { pendingDeliveryGuard.release() }
        pending
            .addOnSuccessListener { result ->
                pendingDeliveryGuard.release()
                deliverAuthResult(auth, result, onSuccess, onError)
            }
            .addOnFailureListener { error ->
                pendingDeliveryGuard.release()
                onError(formatErrorMessage(error, activity))
            }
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
        // A completed pending result is stale (for example a cancelled
        // browser attempt). Claiming it again would make this tap do
        // nothing, so only an in-flight pending result is consumed here;
        // otherwise a fresh sign-in starts below.
        if (pending != null && !pending.isComplete) {
            if (pendingDeliveryGuard.tryClaim(pending)) {
                pending.addOnCompleteListener { pendingDeliveryGuard.release() }
                pending
                    .addOnSuccessListener { result ->
                        pendingDeliveryGuard.release()
                        deliverAuthResult(auth, result, onSuccess, onError)
                    }
                    .addOnFailureListener { error ->
                        pendingDeliveryGuard.release()
                        onError(formatErrorMessage(error, activity))
                    }
            }
            return
        }
        // NOTE: listeners must not be activity-scoped here. Opening the
        // Custom Tab stops the activity, which detaches activity-scoped
        // Task listeners before Firebase delivers the result; the login
        // screen then stayed stuck on "Preparing sign-in..." forever.
        auth.startActivityForSignInWithProvider(activity, buildGitHubProvider(auth))
            .addOnSuccessListener { result -> deliverAuthResult(auth, result, onSuccess, onError) }
            .addOnFailureListener { error -> onError(formatErrorMessage(error, activity)) }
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

    internal fun formatErrorMessage(error: Exception, context: Context? = null): String {
        val raw = error.message.orEmpty()
        val errorCode = (error as? FirebaseAuthException)?.errorCode.orEmpty()
        val installedDetails = context?.let(::describeInstalledSigningIdentity)
        val detailSuffix = if (installedDetails != null) " ($installedDetails)" else ""
        return when {
            error is FirebaseAuthUserCollisionException ->
                "This email is already linked to another sign-in method in Firebase."
            errorCode.equals("ERROR_INVALID_APP_ID", ignoreCase = true) ||
                raw.contains("INVALID_APP_ID", ignoreCase = true) ->
                "Firebase rejected this APK's package ID$detailSuffix. Install the release APK (com.sayanthrock.githubrock) with its SHA-1 registered in Firebase Console, or go back and sign in with Continue with GitHub (One-time code)."
            errorCode.equals("ERROR_INVALID_CERT_HASH", ignoreCase = true) ||
                raw.contains("INVALID_CERT_HASH", ignoreCase = true) ||
                raw.contains("package certificate hash", ignoreCase = true) ->
                "Firebase rejected this APK's signing certificate$detailSuffix. Ensure this exact Package and SHA-1 are saved in Firebase Console -> Project Settings -> Your apps, or tap Back to login options and use Continue with GitHub (One-time code)."
            raw.contains("API key not valid", ignoreCase = true) ->
                "Firebase rejected this build's API key$detailSuffix. Install the latest build, or go back and sign in with Continue with GitHub (One-time code)."
            errorCode.equals("ERROR_OPERATION_NOT_ALLOWED", ignoreCase = true) ||
                raw.contains("operation is not allowed", ignoreCase = true) ->
                "GitHub sign-in is not enabled in Firebase Authentication. Enable the GitHub provider in Firebase Console, or use Continue with GitHub (One-time code)."
            errorCode.equals("ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL", ignoreCase = true) ->
                "This email is already linked to another sign-in method in Firebase."
            errorCode.equals("ERROR_USER_DISABLED", ignoreCase = true) ->
                "This Firebase account is disabled. Use Continue with GitHub (One-time code)."
            errorCode.equals("ERROR_TOO_MANY_REQUESTS", ignoreCase = true) ->
                "Too many sign-in attempts. Wait a few minutes and try again, or use Continue with GitHub (One-time code)."
            raw.contains("redirect_uri", ignoreCase = true) ||
                raw.contains("unauthorized domain", ignoreCase = true) ||
                raw.contains("auth domain", ignoreCase = true) ->
                "Firebase rejected the sign-in redirect$detailSuffix. Check the GitHub OAuth callback is ${FirebaseGitHubAuthConfig.authHandlerUrlFor(FirebaseGitHubAuthConfig.projectId)}, or use Continue with GitHub (One-time code)."
            errorCode.equals("ERROR_INVALID_CREDENTIAL", ignoreCase = true) ||
                raw.contains("invalid credential", ignoreCase = true) ->
                "GitHub sign-in was rejected by Firebase. Check the GitHub OAuth app secret saved in Firebase Console, or use Continue with GitHub (One-time code)."
            errorCode.equals("ERROR_WEB_CONTEXT_CANCELED", ignoreCase = true) ||
                raw.contains("canceled", ignoreCase = true) || raw.contains("cancelled", ignoreCase = true) ->
                "GitHub sign-in was cancelled."
            raw.contains("network", ignoreCase = true) ->
                "Network error while contacting Firebase Authentication. Check your connection and try again."
            raw.isNotBlank() -> raw
            else -> "Firebase GitHub sign-in failed."
        }
    }

    private fun describeInstalledSigningIdentity(context: Context): String? = runCatching {
        val pkg = context.packageName
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            context.packageManager.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
        }
        val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            val signers = if (signingInfo?.hasMultipleSigners() == true) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo?.signingCertificateHistory
            }
            signers?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        } ?: return@runCatching "Package: $pkg"
        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        val sha1 = digest.joinToString(":") { byte -> "%02X".format(byte) }
        "Package: $pkg | SHA-1: $sha1"
    }.getOrNull()
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
