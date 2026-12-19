package com.sayanthrock.githubrock.data.repository

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** Real GitHub Pages site state from `GET /repos/{owner}/{repo}/pages`. */
data class PagesSite(
    val status: String?,
    val htmlUrl: String?,
    val buildType: String?,
    val sourceBranch: String?,
    val sourcePath: String?,
    val customDomain: String?,
    val httpsEnforced: Boolean?,
    val httpsCertificateState: String?,
    val public: Boolean?
)

data class PagesBuild(
    val id: Long?,
    val status: String?,
    val createdAt: String?,
    val updatedAt: String?,
    val errorMessage: String?,
    val commit: String?
)

class PagesException(message: String) : IllegalStateException(message)

internal fun parsePagesSite(body: JsonObject): PagesSite {
    val source = body["source"] as? JsonObject
    val certificate = body["https_certificate"] as? JsonObject
    return PagesSite(
        status = body["status"]?.jsonPrimitive?.contentOrNull,
        htmlUrl = body["html_url"]?.jsonPrimitive?.contentOrNull,
        buildType = body["build_type"]?.jsonPrimitive?.contentOrNull,
        sourceBranch = source?.get("branch")?.jsonPrimitive?.contentOrNull,
        sourcePath = source?.get("path")?.jsonPrimitive?.contentOrNull,
        customDomain = body["cname"]?.jsonPrimitive?.contentOrNull,
        httpsEnforced = body["https_enforced"]?.jsonPrimitive?.booleanOrNull,
        httpsCertificateState = certificate?.get("state")?.jsonPrimitive?.contentOrNull,
        public = body["public"]?.jsonPrimitive?.booleanOrNull
    )
}

internal fun parsePagesBuild(body: JsonObject): PagesBuild {
    val error = body["error"] as? JsonObject
    return PagesBuild(
        id = body["id"]?.jsonPrimitive?.longOrNull,
        status = body["status"]?.jsonPrimitive?.contentOrNull,
        createdAt = body["created_at"]?.jsonPrimitive?.contentOrNull,
        updatedAt = body["updated_at"]?.jsonPrimitive?.contentOrNull,
        errorMessage = error?.get("message")?.jsonPrimitive?.contentOrNull,
        commit = body["commit"]?.jsonPrimitive?.contentOrNull
    )
}

internal fun parsePagesBuilds(body: JsonArray): List<PagesBuild> =
    body.mapNotNull { (it as? JsonObject)?.let(::parsePagesBuild) }

/** Honest Pages error text; never invents a site status. */
internal fun pagesErrorMessage(code: Int, body: String?): String {
    val text = body.orEmpty()
    return when {
        code == 404 -> "No GitHub Pages site was returned for this repository. " +
            "Pages may not be enabled, or this account cannot see it."
        code == 403 && text.contains("Resource not accessible", ignoreCase = true) ->
            "GitHub refused this for the app token. Pages changes need the " +
                "Pages write permission (and Administration write to enable or " +
                "change the source), approved on the installation for this repository."
        code == 403 -> "GitHub denied this Pages request (403). You may need " +
            "repository admin/maintainer access or the Pages permission."
        code == 401 -> "Your GitHub session expired or was revoked. Please sign in again."
        code == 409 -> "GitHub Pages is already enabled for this repository. Refresh to see it."
        code == 422 -> "GitHub rejected these Pages settings (422). Check the " +
            "branch, path (only / or /docs), and custom domain."
        code == 429 -> "GitHub rate limit reached. Wait for the reset, then try again."
        else -> "GitHub Pages request failed (HTTP $code)."
    }
}

private val pagesIstFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy · h:mm a 'IST'", Locale.ENGLISH)
        .withZone(ZoneId.of("Asia/Kolkata"))

internal fun formatPagesTimeIst(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    return runCatching { pagesIstFormatter.format(Instant.parse(iso)) }.getOrNull()
}
