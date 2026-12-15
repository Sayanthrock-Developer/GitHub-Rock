package com.sayanthrock.githubrock.core.security

import java.io.File
import java.security.MessageDigest

/** Where an expected SHA-256 came from. Only trusted sources may yield VERIFIED. */
enum class ChecksumSource(val wireValue: String, val trusted: Boolean) {
    GITHUB_ASSET_DIGEST("github_asset_digest", true),
    FORGE_ASSET_DIGEST("forge_asset_digest", true),
    RELEASE_CHECKSUM_FILE("release_checksum_file", true),
    CALLER_SUPPLIED("caller_supplied", true),
    NONE("none", false);

    companion object {
        fun fromWire(value: String?): ChecksumSource =
            entries.firstOrNull { it.wireValue == value } ?: NONE
    }
}

enum class ChecksumVerificationStatus(val wireValue: String) {
    PENDING("pending"),
    VERIFYING("verifying"),
    VERIFIED("verified"),
    FAILED("failed"),
    UNAVAILABLE("unavailable");

    companion object {
        fun fromWire(value: String?): ChecksumVerificationStatus =
            entries.firstOrNull { it.wireValue == value } ?: UNAVAILABLE
    }
}

data class ChecksumVerificationResult(
    val status: ChecksumVerificationStatus,
    val expectedSha256: String?,
    val calculatedSha256: String?,
    val source: ChecksumSource,
    val failureReason: String? = null
) {
    /** True only when a trusted expected digest matched the calculated digest. */
    val isVerified: Boolean get() = status == ChecksumVerificationStatus.VERIFIED
}

/**
 * Parses and verifies release-asset SHA-256 digests.
 *
 * GitHub (and Forgejo/Gitea/Codeberg asset APIs that mirror it) expose the
 * digest as `sha256:<64 hex chars>`. A bare 64-char hex string is also
 * accepted for checksum files / caller-supplied values. Anything else —
 * other algorithms (`sha512:...`, `md5:...`), truncated, or non-hex values —
 * is rejected as unusable rather than guessed at, so a malformed digest can
 * never produce a false "verified" result.
 */
object AssetDigest {
    private val HEX_64 = Regex("^[0-9a-fA-F]{64}$")

    /** Returns the normalised lowercase hex digest, or null if unusable. */
    fun parse(rawDigest: String?): String? {
        val raw = rawDigest?.trim()?.takeIf(String::isNotEmpty) ?: return null
        val hex = when {
            raw.startsWith("sha256:", ignoreCase = true) -> raw.substringAfter(':').trim()
            raw.contains(':') -> return null // sha512:/md5:/unknown algorithm
            else -> raw
        }
        return hex.takeIf { HEX_64.matches(it) }?.lowercase()
    }

    fun isValid(rawDigest: String?): Boolean = parse(rawDigest) != null

    /**
     * Extracts the digest for [fileName] from checksum-file text. Supports
     * `sha256sum` format (`<hex>  <name>`, `<hex> *<name>`), `<name> <hex>`,
     * and a file containing only a digest. Returns null when no line clearly
     * belongs to [fileName] (a lone digest with no name is accepted only when
     * it is the sole digest in the file).
     */
    fun parseChecksumFile(text: String, fileName: String): String? {
        val target = fileName.substringAfterLast('/').lowercase()
        val loneDigests = mutableListOf<String>()
        for (line in text.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val tokens = trimmed.split(Regex("\\s+")).filter(String::isNotEmpty)
            val digestToken = tokens.firstOrNull { parse(it) != null } ?: continue
            val nameTokens = tokens.filter { it != digestToken }
                .map { it.removePrefix("*").substringAfterLast('/').lowercase() }
            when {
                nameTokens.any { it == target } -> return parse(digestToken)
                nameTokens.isEmpty() -> loneDigests += digestToken
            }
        }
        return loneDigests.singleOrNull()?.let(::parse)
    }

    /** Constant-time comparison of two digests in any accepted format. */
    fun matches(calculated: String?, expected: String?): Boolean {
        val a = parse(calculated) ?: return false
        val b = parse(expected) ?: return false
        return MessageDigest.isEqual(a.toByteArray(Charsets.US_ASCII), b.toByteArray(Charsets.US_ASCII))
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

    /**
     * Streams [file] through SHA-256, reporting 0..100 progress (only when
     * the size is known). Throws on unreadable/corrupt input so callers can
     * distinguish "could not verify" from "mismatch".
     */
    fun sha256(file: File, onProgress: ((percent: Int) -> Unit)? = null): String {
        require(file.isFile) { "File to verify is missing: ${file.name}" }
        val total = file.length()
        val digest = MessageDigest.getInstance("SHA-256")
        var read = 0L
        var lastPercent = -1
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
                read += count
                if (onProgress != null && total > 0L) {
                    val percent = ((read * 100L) / total).toInt().coerceIn(0, 100)
                    if (percent != lastPercent) {
                        lastPercent = percent
                        onProgress(percent)
                    }
                }
            }
        }
        check(total == 0L || read == total) { "File changed while verifying: ${file.name}" }
        onProgress?.invoke(100)
        return digest.digest().toHex()
    }

    /**
     * Verifies [file] against [expectedRawDigest] from [source].
     * No trusted expected digest -> UNAVAILABLE (never VERIFIED).
     * Mismatch or unreadable file -> FAILED.
     */
    fun verify(
        file: File,
        expectedRawDigest: String?,
        source: ChecksumSource,
        onProgress: ((percent: Int) -> Unit)? = null
    ): ChecksumVerificationResult {
        val expected = parse(expectedRawDigest)
        if (expected == null || !source.trusted) {
            val calculated = runCatching { sha256(file, onProgress) }.getOrNull()
            return ChecksumVerificationResult(
                status = ChecksumVerificationStatus.UNAVAILABLE,
                expectedSha256 = expected,
                calculatedSha256 = calculated,
                source = if (expected == null) ChecksumSource.NONE else source,
                failureReason = if (expected == null) {
                    "No trusted SHA-256 digest was published for this asset."
                } else {
                    "The available digest did not come from a trusted source."
                }
            )
        }
        val calculated = runCatching { sha256(file, onProgress) }.getOrElse { error ->
            return ChecksumVerificationResult(
                status = ChecksumVerificationStatus.FAILED,
                expectedSha256 = expected,
                calculatedSha256 = null,
                source = source,
                failureReason = "The downloaded file could not be read for verification: ${error.message}"
            )
        }
        return if (matches(calculated, expected)) {
            ChecksumVerificationResult(ChecksumVerificationStatus.VERIFIED, expected, calculated, source)
        } else {
            ChecksumVerificationResult(
                status = ChecksumVerificationStatus.FAILED,
                expectedSha256 = expected,
                calculatedSha256 = calculated,
                source = source,
                failureReason = "SHA-256 mismatch: the file does not match the digest published with the release. It may be corrupt or tampered with."
            )
        }
    }

    /** Suspend variant of [sha256] so callers can publish progress (e.g. a
     *  WorkManager foreground notification) while hashing a large file. */
    suspend fun sha256WithProgress(
        file: File,
        onProgress: suspend (percent: Int) -> Unit
    ): String {
        require(file.isFile) { "File to verify is missing: ${file.name}" }
        val total = file.length()
        val digest = MessageDigest.getInstance("SHA-256")
        var read = 0L
        var lastPercent = -1
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
                read += count
                if (total > 0L) {
                    val percent = ((read * 100L) / total).toInt().coerceIn(0, 100)
                    if (percent != lastPercent) {
                        lastPercent = percent
                        onProgress(percent)
                    }
                }
            }
        }
        check(total == 0L || read == total) { "File changed while verifying: ${file.name}" }
        onProgress(100)
        return digest.digest().toHex()
    }

    /** Suspend variant of [verify] with progress reporting. Same policy:
     *  no trusted digest -> UNAVAILABLE, mismatch/unreadable -> FAILED. */
    suspend fun verifyWithProgress(
        file: File,
        expectedRawDigest: String?,
        source: ChecksumSource,
        onProgress: suspend (percent: Int) -> Unit
    ): ChecksumVerificationResult {
        val expected = parse(expectedRawDigest)
        if (expected == null || !source.trusted) {
            val calculated = runCatching { sha256WithProgress(file, onProgress) }.getOrNull()
            return ChecksumVerificationResult(
                status = ChecksumVerificationStatus.UNAVAILABLE,
                expectedSha256 = expected,
                calculatedSha256 = calculated,
                source = if (expected == null) ChecksumSource.NONE else source,
                failureReason = if (expected == null) {
                    "No trusted SHA-256 digest was published for this asset."
                } else {
                    "The available digest did not come from a trusted source."
                }
            )
        }
        val calculated = runCatching { sha256WithProgress(file, onProgress) }.getOrElse { error ->
            return ChecksumVerificationResult(
                status = ChecksumVerificationStatus.FAILED,
                expectedSha256 = expected,
                calculatedSha256 = null,
                source = source,
                failureReason = "The downloaded file could not be read for verification: ${error.message}"
            )
        }
        return if (matches(calculated, expected)) {
            ChecksumVerificationResult(ChecksumVerificationStatus.VERIFIED, expected, calculated, source)
        } else {
            ChecksumVerificationResult(
                status = ChecksumVerificationStatus.FAILED,
                expectedSha256 = expected,
                calculatedSha256 = calculated,
                source = source,
                failureReason = "SHA-256 mismatch: the file does not match the digest published with the release. It may be corrupt or tampered with."
            )
        }
    }

    internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
