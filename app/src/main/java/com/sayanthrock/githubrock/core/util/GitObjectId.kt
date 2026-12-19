package com.sayanthrock.githubrock.core.util

/**
 * Git object IDs: 40 hex characters for SHA-1 repositories, 64 for
 * SHA-256 repositories (public preview since 2026-12-03). Never truncate
 * a stored ID to 40 characters; short display stays short for both.
 */
object GitObjectId {
    private val hex = Regex("^[0-9a-fA-F]+$")

    fun isValid(id: String): Boolean =
        (id.length == 40 || id.length == 64) && hex.matches(id)

    fun isSha256(id: String): Boolean = id.length == 64 && hex.matches(id)

    fun isSha1(id: String): Boolean = id.length == 40 && hex.matches(id)

    /** Short display form (7 chars) for both algorithms; full ID unchanged. */
    fun short(id: String): String = if (isValid(id)) id.take(7) else id
}
