package com.sayanthrock.githubrock.core.security

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AssetDigestTest {
    @get:Rule val temp = TemporaryFolder()

    // SHA-256("abc"), a published FIPS 180-4 test vector.
    private val abcSha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"

    @Test fun parsesGitHubDigestFormat() {
        assertEquals(abcSha, AssetDigest.parse("sha256:$abcSha"))
        assertEquals(abcSha, AssetDigest.parse("SHA256:${abcSha.uppercase()}"))
        assertEquals(abcSha, AssetDigest.parse("  sha256:$abcSha  "))
    }

    @Test fun parsesBareHexAndRejectsEverythingElse() {
        assertEquals(abcSha, AssetDigest.parse(abcSha))
        assertNull(AssetDigest.parse(null))
        assertNull(AssetDigest.parse(""))
        assertNull(AssetDigest.parse("sha512:$abcSha"))
        assertNull(AssetDigest.parse("md5:d41d8cd98f00b204e9800998ecf8427e"))
        assertNull(AssetDigest.parse("sha256:abc"))
        assertNull(AssetDigest.parse("sha256:${"z".repeat(64)}"))
        assertNull(AssetDigest.parse(abcSha.dropLast(1)))
    }

    @Test fun checksumFileParsing() {
        val sums = """
            ${"0".repeat(64)}  other.apk
            $abcSha *app-release.apk
        """.trimIndent()
        assertEquals(abcSha, AssetDigest.parseChecksumFile(sums, "app-release.apk"))
        assertNull(AssetDigest.parseChecksumFile(sums, "missing.apk"))
        assertEquals(abcSha, AssetDigest.parseChecksumFile(abcSha, "anything.apk"))
        assertNull(
            AssetDigest.parseChecksumFile("$abcSha\n${"1".repeat(64)}", "anything.apk")
        )
    }

    @Test fun verifyMatchMismatchAndUnavailable() {
        val file = temp.newFile("app.apk").apply { writeBytes("abc".toByteArray()) }

        val verified = AssetDigest.verify(file, "sha256:$abcSha", ChecksumSource.GITHUB_ASSET_DIGEST)
        assertEquals(ChecksumVerificationStatus.VERIFIED, verified.status)
        assertTrue(verified.isVerified)
        assertEquals(abcSha, verified.calculatedSha256)

        val mismatch = AssetDigest.verify(
            file, "sha256:${"0".repeat(64)}", ChecksumSource.GITHUB_ASSET_DIGEST
        )
        assertEquals(ChecksumVerificationStatus.FAILED, mismatch.status)
        assertFalse(mismatch.isVerified)

        // No digest published: calculated hash is reported, never "verified".
        val unavailable = AssetDigest.verify(file, null, ChecksumSource.NONE)
        assertEquals(ChecksumVerificationStatus.UNAVAILABLE, unavailable.status)
        assertFalse(unavailable.isVerified)
        assertEquals(abcSha, unavailable.calculatedSha256)

        // Untrusted source cannot produce VERIFIED even on a match.
        val untrusted = AssetDigest.verify(file, abcSha, ChecksumSource.NONE)
        assertEquals(ChecksumVerificationStatus.UNAVAILABLE, untrusted.status)
    }

    @Test fun verifyMissingFileFails() {
        val result = AssetDigest.verify(
            File(temp.root, "gone.apk"), "sha256:$abcSha", ChecksumSource.FORGE_ASSET_DIGEST
        )
        assertEquals(ChecksumVerificationStatus.FAILED, result.status)
    }

    @Test fun progressReaches100() {
        val file = temp.newFile("big.bin").apply { writeBytes(ByteArray(200_000) { 7 }) }
        val seen = mutableListOf<Int>()
        AssetDigest.sha256(file) { seen += it }
        assertEquals(100, seen.last())
        assertTrue(seen.zipWithNext().all { (a, b) -> b >= a })
    }

    @Test fun matchesIsCaseAndFormatInsensitive() {
        assertTrue(AssetDigest.matches(abcSha.uppercase(), "sha256:$abcSha"))
        assertFalse(AssetDigest.matches(abcSha, "0".repeat(64)))
        assertFalse(AssetDigest.matches(null, abcSha))
    }
}
