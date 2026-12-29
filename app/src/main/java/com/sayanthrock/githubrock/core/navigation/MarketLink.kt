package com.sayanthrock.githubrock.core.navigation

import java.net.URI
import java.net.URLDecoder

/**
 * Parses store links other apps hand to a market handler (Komi #1272):
 * `market://details?id=<package>` and the Play web form
 * `https://play.google.com/store/apps/details?id=<package>`.
 * Returns the validated Android package id, or null for anything else —
 * an invalid id must surface as an honest message, never a guessed search.
 */
object MarketLink {
    private val packageIdPattern =
        Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

    fun isValidPackageId(value: String?): Boolean =
        value != null && packageIdPattern.matches(value.trim())

    fun parsePackageId(url: String?): String? {
        val raw = url?.trim()?.takeIf(String::isNotBlank) ?: return null
        val uri = runCatching { URI(raw) }.getOrNull() ?: return null
        val isMarket = uri.scheme.equals("market", true) &&
            uri.host.equals("details", true)
        val isPlayWeb = uri.scheme.equals("https", true) &&
            uri.host.equals("play.google.com", true) &&
            uri.path == "/store/apps/details"
        if (!isMarket && !isPlayWeb) return null
        val id = uri.rawQuery.orEmpty().split('&')
            .firstOrNull { it.substringBefore('=') == "id" }
            ?.substringAfter('=', "")
            ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
            ?.trim()
        return id?.takeIf(::isValidPackageId)
    }
}
