package com.sayanthrock.githubrock.ui.screens

import java.io.IOException
import retrofit2.HttpException

/** Why a "Link app to repository" attempt failed, as far as the app can tell. */
enum class LinkFailureKind {
    InvalidLink,
    Network,
    RateLimited,
    NotFound,
    AccessDenied,
    ServerError,
    NoRelease,
    Unknown
}

/**
 * State of one link attempt from the App updates link form.
 *
 * The attempted inputs are kept after a failure so the exact same attempt
 * can be retried with one tap: a transient failure (network, rate limit,
 * server error) must never leave the form greyed out or force retyping,
 * and must never be reported as the link being invalid.
 */
data class LinkAttemptState(
    val running: Boolean = false,
    val error: String? = null,
    val failureKind: LinkFailureKind? = null,
    val attemptedUrl: String = "",
    val attemptedPackageName: String = "",
    val attemptedInstalledVersion: String = "",
    /** True once the source row was saved, even if the release check then failed. */
    val linked: Boolean = false,
    /** URL of the last fully successful attempt, so the form can clear itself. */
    val succeededUrl: String? = null
) {
    /** Retry is offered only after a failure, and never while an attempt runs. */
    val retryEnabled: Boolean
        get() = !running && error != null && attemptedUrl.isNotBlank()

    /** True when [url] is exactly the failed attempt, so Retry repeats it as-is. */
    fun isRetryFor(url: String): Boolean = retryEnabled && url == attemptedUrl
}

object LinkFailureClassifier {

    fun classify(error: Throwable, linked: Boolean): Pair<LinkFailureKind, String> = classify(
        message = error.message,
        httpCode = (error as? HttpException)?.code(),
        isNetworkError = error is IOException,
        isInvalidLink = error is IllegalArgumentException &&
            error.message?.startsWith("Enter a valid") == true,
        linked = linked
    )

    fun classify(
        message: String?,
        httpCode: Int?,
        isNetworkError: Boolean,
        isInvalidLink: Boolean,
        linked: Boolean
    ): Pair<LinkFailureKind, String> {
        val text = message?.trim().orEmpty()
        val kind = when {
            isInvalidLink -> LinkFailureKind.InvalidLink
            isNetworkError -> LinkFailureKind.Network
            httpCode == 429 || text.contains("rate limit", ignoreCase = true) ->
                LinkFailureKind.RateLimited
            httpCode == 404 -> LinkFailureKind.NotFound
            httpCode == 401 || httpCode == 403 -> LinkFailureKind.AccessDenied
            httpCode != null && httpCode in 500..599 -> LinkFailureKind.ServerError
            text.startsWith("No stable release") || text.startsWith("No release found") ||
                text.contains("draft or prerelease", ignoreCase = true) ->
                LinkFailureKind.NoRelease
            else -> LinkFailureKind.Unknown
        }
        val detail = when (kind) {
            LinkFailureKind.InvalidLink ->
                text.ifBlank { "That link could not be recognised." }
            LinkFailureKind.Network ->
                "Could not reach the server, so this attempt did not finish. " +
                    "The link was not rejected as invalid — check your connection " +
                    "and tap Retry to try the same link again."
            LinkFailureKind.RateLimited ->
                "The server rate limit was reached, so this attempt did not finish. " +
                    "The link is not invalid — wait a little, then tap Retry."
            LinkFailureKind.NotFound ->
                "The repository or its releases were not found (404). " +
                    "Check the link is correct and public, or tap Retry if it " +
                    "was only just created."
            LinkFailureKind.AccessDenied ->
                "The server refused the request (${httpCode ?: 403}). " +
                    "The repository may be private or access may be limited. " +
                    "Tap Retry to try the same link again."
            LinkFailureKind.ServerError ->
                "The server had a problem (${httpCode ?: "5xx"}), so this attempt " +
                    "did not finish. The link is not invalid — tap Retry."
            LinkFailureKind.NoRelease ->
                text.ifBlank { "No stable release was found for this source yet." }
            LinkFailureKind.Unknown ->
                (text.ifBlank { "Could not add this app source." }) +
                    " Tap Retry to try the same link again."
        }
        val full = when {
            !linked -> detail
            kind == LinkFailureKind.NoRelease -> "App linked. $detail"
            kind == LinkFailureKind.InvalidLink -> detail
            else -> "App linked, but checking its releases failed. $detail"
        }
        return kind to full
    }
}
