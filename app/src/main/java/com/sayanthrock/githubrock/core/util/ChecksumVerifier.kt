package com.sayanthrock.githubrock.core.util

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

object ChecksumVerifier {
    private val sha256Pattern = Regex("(?i)(?<![0-9a-f])[0-9a-f]{64}(?![0-9a-f])")
    private val exactSha256Pattern = Regex("(?i)^[0-9a-f]{64}$")
    private val hexPattern = Regex("(?i)[0-9a-f]+")

    fun sha256(file: File): String = file.inputStream().use(::sha256)

    fun sha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Extracts a SHA-256 digest from a raw digest or common checksum-file formats.
     * Supports formats such as:
     *   <digest>
     *   <digest>  filename.apk
     *   SHA256 (filename.apk) = <digest>
     */
    fun parseExpected(expected: String): String? =
        sha256Pattern.find(expected.trim())?.value?.lowercase()

    /**
     * Parses a GitHub release asset `digest` (e.g. `sha256:<64-hex>`) or raw
     * 64-character SHA-256 hex digest. Non-SHA-256 algorithms return null so they
     * are never treated as an expected SHA-256 checksum.
     */
    fun parseGitHubSha256Digest(digest: String?): String? {
        val trimmed = digest?.trim()?.takeIf(String::isNotEmpty) ?: return null
        val colonIndex = trimmed.indexOf(':')
        val hex = if (colonIndex >= 0) {
            val algorithm = trimmed.substring(0, colonIndex).trim()
            if (!algorithm.equals("sha256", ignoreCase = true)) return null
            trimmed.substring(colonIndex + 1).trim()
        } else {
            trimmed
        }
        return hex.takeIf { exactSha256Pattern.matches(it) }?.lowercase()
    }

    fun matches(actual: String, expected: String): Boolean {
        val normalizedActual = parseExpected(actual)
        val normalizedExpected = parseExpected(expected)
        if (normalizedActual != null && normalizedExpected != null) {
            return MessageDigest.isEqual(
                normalizedActual.toByteArray(Charsets.US_ASCII),
                normalizedExpected.toByteArray(Charsets.US_ASCII)
            )
        }

        // Preserve exact, case-insensitive comparisons for non-SHA values while
        // rejecting arbitrary malformed checksum text rather than treating it as a digest.
        val rawActual = actual.trim()
        val rawExpected = expected.trim()
        if (rawActual.isEmpty() || rawExpected.isEmpty()) return false
        if (!hexPattern.matches(rawActual) || !hexPattern.matches(rawExpected)) return false
        return rawActual.equals(rawExpected, ignoreCase = true)
    }
}
