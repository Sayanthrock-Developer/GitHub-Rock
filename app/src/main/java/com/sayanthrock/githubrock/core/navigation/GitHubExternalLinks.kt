package com.sayanthrock.githubrock.core.navigation

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.browser.customtabs.CustomTabsServiceConnection
import androidx.browser.customtabs.CustomTabsSession
import java.net.URI

const val GITHUB_ACCOUNT_SECURITY_URL = "https://github.com/settings/security"

object GitHubUrlPolicy {
    private val repositorySegment = Regex("[A-Za-z0-9_.-]+")
    private val repositoryHosts = setOf("github.com", "www.github.com")
    private val trustedHosts = repositoryHosts + "gist.github.com"
    private val reservedRoots = setOf("about", "account", "apps", "collections", "contact", "customer-stories", "enterprise", "events", "explore", "features", "gist", "issues", "login", "marketplace", "new", "notifications", "organizations", "orgs", "pricing", "pulls", "readme", "security", "settings", "signup", "site", "sponsors", "team", "topics", "trending", "users")

    fun isGitHubHttpsUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return false
        return uri.scheme?.equals("https", ignoreCase = true) == true && uri.host?.lowercase() in trustedHosts && uri.userInfo == null && uri.fragment == null
    }

    fun isRepositoryUrl(rawUrl: String): Boolean {
        if (!isGitHubHttpsUrl(rawUrl)) return false
        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return false
        if (uri.host?.lowercase() !in repositoryHosts) return false
        val segments = uri.path.orEmpty().split('/').filter(String::isNotBlank)
        if (segments.size < 2 || segments.first().lowercase() in reservedRoots) return false
        return repositorySegment.matches(segments[0]) && repositorySegment.matches(segments[1])
    }

    /** GitHub's device verification page, optionally with the one-time code pre-filled. */
    fun isGitHubDeviceVerificationUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return false
        if (uri.scheme?.equals("https", ignoreCase = true) != true) return false
        if (uri.host?.lowercase() !in repositoryHosts) return false
        if ((uri.port != -1 && uri.port != 443) || uri.userInfo != null || uri.fragment != null) return false
        if (uri.path != "/login/device") return false
        val query = uri.query.orEmpty()
        return query.isBlank() || query.matches(Regex("user_code=[A-Za-z0-9-]+"))
    }

    /** Only the configured GitHub Rock backend OAuth start endpoint may be handed to a browser intent. */
    fun isBackendOAuthStartUrl(rawUrl: String, configuredBackendBaseUrl: String? = null): Boolean {
        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return false
        if (uri.scheme?.equals("https", ignoreCase = true) != true ||
            uri.userInfo != null ||
            uri.fragment != null ||
            uri.query.orEmpty().isBlank()
        ) return false

        val expectedUri = configuredBackendBaseUrl
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { rawBase ->
                runCatching { URI(rawBase) }.getOrNull()?.takeIf {
                    it.scheme?.equals("https", ignoreCase = true) == true &&
                        !it.host.isNullOrBlank() &&
                        it.userInfo == null &&
                        it.query == null &&
                        it.fragment == null
                }
            }
        val expectedHost = expectedUri?.host ?: "auth.githubrock.app"
        val expectedPort = expectedUri?.port?.takeIf { it != -1 } ?: 443
        val basePath = expectedUri?.path?.trimEnd('/').orEmpty()
        val actualPort = if (uri.port == -1) 443 else uri.port
        return uri.host?.equals(expectedHost, ignoreCase = true) == true &&
            actualPort == expectedPort &&
            uri.path == "$basePath/v1/auth/github/start"
    }

}

internal fun isExternalBrowserPackage(candidatePackage: String?, applicationPackage: String): Boolean = !candidatePackage.isNullOrBlank() && candidatePackage != applicationPackage

/** Partial Custom Tab height: a minimized browser sheet, never a fake overlay. */
internal fun partialCustomTabHeightPx(screenHeightPx: Int): Int =
    (screenHeightPx * 0.72f).toInt().coerceIn(screenHeightPx / 2, (screenHeightPx * 0.9f).toInt().coerceAtLeast(screenHeightPx / 2))

object GitHubExternalLinkLauncher {
    @Volatile private var customTabsSession: CustomTabsSession? = null
    @Volatile private var bindingCustomTabs = false

    /**
     * Binds the browser Custom Tabs service before the user taps Open.
     * Partial-height sheets need a bound session on supporting browsers;
     * without one the same intent safely degrades to a full Custom Tab.
     * No verification URL or code is sent during warmup.
     */
    fun prepareAuthentication(context: Context) {
        if (customTabsSession != null || bindingCustomTabs) return
        val browserPackage = findCustomTabsPackage(context) ?: return
        bindingCustomTabs = true
        val connection = object : CustomTabsServiceConnection() {
            override fun onCustomTabsServiceConnected(name: ComponentName, client: CustomTabsClient) {
                runCatching { client.warmup(0L) }
                customTabsSession = runCatching { client.newSession(null) }.getOrNull()
                bindingCustomTabs = false
            }

            override fun onServiceDisconnected(name: ComponentName) {
                customTabsSession = null
                bindingCustomTabs = false
            }
        }
        val bound = runCatching {
            CustomTabsClient.bindCustomTabsService(context.applicationContext, browserPackage, connection)
        }.getOrDefault(false)
        if (!bound) bindingCustomTabs = false
    }

    fun open(context: Context, rawUrl: String): Boolean = if (!GitHubUrlPolicy.isGitHubHttpsUrl(rawUrl)) false else openStandard(context, rawUrl)

    /**
     * Opens GitHub authentication in a browser Custom Tab. The device
     * verification page also falls back to a plain browser intent when no
     * Custom Tabs provider exists, so "Open GitHub" never silently does
     * nothing on devices without one.
     */
    fun openAuthenticationUrl(context: Context, rawUrl: String): Boolean {
        if (!GitHubUrlPolicy.isGitHubHttpsUrl(rawUrl)) return false
        val customTabsPackage = findCustomTabsPackage(context)
        val isDeviceVerification = GitHubUrlPolicy.isGitHubDeviceVerificationUrl(rawUrl)
        // One-time-code login opens as a minimized partial-height browser
        // sheet when the browser supports Partial Custom Tabs. GitHub-Rock
        // and its code stay behind it, polling continues, and closing the
        // sheet returns to the same login state. Browsers that ignore the
        // partial height open a normal Custom Tab instead; that is a real
        // platform fallback, not a fake minimize.
        if (isExternalBrowserPackage(customTabsPackage, context.packageName) &&
            launchCustomTab(
                context,
                rawUrl,
                requireNotNull(customTabsPackage),
                false,
                partialHeight = isDeviceVerification
            )
        ) return true
        // No Custom Tabs provider: the signed-in GitHub app or browser can
        // still handle the strictly validated device-verification link.
        if (isDeviceVerification && launchViewIntent(context, rawUrl)) return true
        return isDeviceVerification && launchBrowserIntent(context, rawUrl)
    }

    fun openOAuthUrl(context: Context, rawUrl: String, configuredBackendBaseUrl: String? = null): Boolean {
        if (!GitHubUrlPolicy.isBackendOAuthStartUrl(rawUrl, configuredBackendBaseUrl)) return false
        val customTabsPackage = findCustomTabsPackage(context)
        if (isExternalBrowserPackage(customTabsPackage, context.packageName) &&
            launchCustomTab(context, rawUrl, requireNotNull(customTabsPackage), false)
        ) return true
        return launchBrowserIntent(context, rawUrl)
    }

    private fun openStandard(context: Context, rawUrl: String): Boolean = if (!GitHubUrlPolicy.isGitHubHttpsUrl(rawUrl)) false else openStandardUnchecked(context, rawUrl)

    private fun openStandardUnchecked(context: Context, rawUrl: String): Boolean {
        val customTabsPackage = findCustomTabsPackage(context)
        if (isExternalBrowserPackage(customTabsPackage, context.packageName) && launchCustomTab(context, rawUrl, requireNotNull(customTabsPackage), false)) return true
        return launchBrowserIntent(context, rawUrl)
    }

    /** Finds a real browser Custom Tabs provider instead of relying on a nullable default-package lookup. */
    private fun findCustomTabsPackage(context: Context): String? {
        val serviceIntent = Intent("android.support.customtabs.action.CustomTabsService")
        val providers = context.packageManager
            .queryIntentServices(serviceIntent, PackageManager.MATCH_ALL)
            .mapNotNull { it.serviceInfo?.packageName }
            .filter { isExternalBrowserPackage(it, context.packageName) }
            .distinct()

        if (providers.isEmpty()) return null

        val defaultBrowser = context.packageManager
            .resolveActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com")).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                },
                PackageManager.MATCH_DEFAULT_ONLY
            )
            ?.activityInfo
            ?.packageName

        return CustomTabsClient.getPackageName(context, providers) ?: providers.firstOrNull { it == defaultBrowser } ?: providers.first()
    }

    private fun launchCustomTab(
        context: Context,
        rawUrl: String,
        browserPackage: String,
        ephemeral: Boolean,
        partialHeight: Boolean = false
    ): Boolean {
        val customTab = CustomTabsIntent.Builder(if (partialHeight) customTabsSession else null).setShowTitle(true).setShareState(CustomTabsIntent.SHARE_STATE_OFF).apply {
            if (ephemeral) setEphemeralBrowsingEnabled(true)
            if (partialHeight) {
                setInitialActivityHeightPx(
                    partialCustomTabHeightPx(context.resources.displayMetrics.heightPixels),
                    CustomTabsIntent.ACTIVITY_HEIGHT_ADJUSTABLE
                )
                setBackgroundInteractionEnabled(true)
            }
        }.build().apply {
            intent.addCategory(Intent.CATEGORY_BROWSABLE)
            intent.setPackage(browserPackage)
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { customTab.launchUrl(context, Uri.parse(rawUrl)); true }.getOrDefault(false)
    }

    private fun launchViewIntent(context: Context, rawUrl: String): Boolean {
        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(viewIntent); true }.getOrDefault(false)
    }

    private fun launchBrowserIntent(context: Context, rawUrl: String): Boolean {
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            selector = Intent(Intent.ACTION_VIEW, Uri.parse("https://")).apply { addCategory(Intent.CATEGORY_BROWSABLE) }
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(browserIntent); true }.getOrDefault(false)
    }
}
