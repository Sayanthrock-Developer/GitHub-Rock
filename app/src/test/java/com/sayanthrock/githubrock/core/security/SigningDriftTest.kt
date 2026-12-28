package com.sayanthrock.githubrock.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SigningDriftTest {
    private val trusted = "a".repeat(64)
    private val rotated = "b".repeat(64)
    private val stranger = "c".repeat(64)

    private fun assess(
        current: String? = trusted,
        trustedCert: String? = trusted,
        lineage: Set<String> = emptySet(),
        checksumVerified: Boolean = false,
        expectedPackage: String? = "com.example.app",
        pkg: String? = "com.example.app",
        version: Long? = 20,
        installedVersion: Long? = 10,
        deliberateDowngrade: Boolean = false
    ) = SigningDriftPolicy.assess(
        packageName = pkg,
        expectedPackageName = expectedPackage,
        currentCertificateSha256 = current,
        lineageCertificateSha256 = lineage,
        trustedCertificateSha256 = trustedCert,
        versionCode = version,
        installedVersionCode = installedVersion,
        checksumVerified = checksumVerified,
        deliberateDowngrade = deliberateDowngrade
    )

    @Test fun matchingCertificateAllows() {
        val result = assess()
        assertEquals(SigningDriftStatus.MATCH, result.status)
        assertEquals(InstallDecision.ALLOW, result.decision)
    }

    @Test fun certificateFormattingIsNormalised() {
        val colonised = trusted.chunked(2).joinToString(":").uppercase()
        assertTrue(certificatesEqual(colonised, trusted))
        assertEquals(trusted, normaliseCertificateSha256("SHA256:$colonised"))
        assertEquals(null, normaliseCertificateSha256("not-a-cert"))
    }

    @Test fun rotationWithLineageAllowsAndAdvancesTrust() {
        val result = assess(current = rotated, lineage = setOf(trusted))
        assertEquals(SigningDriftStatus.ROTATED_WITH_LINEAGE, result.status)
        assertEquals(InstallDecision.ALLOW, result.decision)
        assertTrue(result.updatesTrustAutomatically)
    }

    @Test fun certificateChangeWithoutLineageBlocksForReview() {
        val result = assess(current = stranger)
        assertEquals(SigningDriftStatus.CERTIFICATE_CHANGED, result.status)
        assertEquals(InstallDecision.REQUIRE_REVIEW, result.decision)
        assertTrue(result.isBlocked)
        assertTrue(result.canBeApprovedByUser)
        assertTrue(result.establishesTrustOnApproval)
    }

    @Test fun lineageOfUnrelatedCertDoesNotHelp() {
        val result = assess(current = stranger, lineage = setOf(rotated))
        assertEquals(InstallDecision.REQUIRE_REVIEW, result.decision)
    }

    @Test fun firstSeenNeedsReviewUnlessChecksumVerified() {
        val unverified = assess(trustedCert = null, installedVersion = null)
        assertEquals(SigningDriftStatus.FIRST_SEEN_UNTRUSTED, unverified.status)
        assertEquals(InstallDecision.REQUIRE_REVIEW, unverified.decision)

        val verified = assess(trustedCert = null, installedVersion = null, checksumVerified = true)
        assertEquals(InstallDecision.ALLOW, verified.decision)
        assertTrue(verified.updatesTrustAutomatically)
    }

    @Test fun packageMismatchIsHardBlock() {
        val result = assess(pkg = "com.evil.app")
        assertEquals(SigningDriftStatus.PACKAGE_MISMATCH, result.status)
        assertEquals(InstallDecision.BLOCK, result.decision)
        assertFalse(result.canBeApprovedByUser)
    }

    @Test fun downgradeIsHardBlock() {
        val result = assess(version = 5, installedVersion = 10)
        assertEquals(SigningDriftStatus.DOWNGRADE, result.status)
        assertEquals(InstallDecision.BLOCK, result.decision)
        assertFalse(result.canBeApprovedByUser)
    }

    @Test fun deliberateDowngradeWithMatchingCertIsReviewable() {
        val result = assess(version = 5, installedVersion = 10, deliberateDowngrade = true)
        assertEquals(SigningDriftStatus.DOWNGRADE, result.status)
        assertEquals(InstallDecision.REQUIRE_REVIEW, result.decision)
        assertTrue(result.canBeApprovedByUser)
    }

    @Test fun deliberateDowngradeWrongPackageStillHardBlock() {
        val result = assess(
            pkg = "com.evil.app", version = 5, installedVersion = 10,
            deliberateDowngrade = true
        )
        assertEquals(SigningDriftStatus.PACKAGE_MISMATCH, result.status)
        assertEquals(InstallDecision.BLOCK, result.decision)
        assertFalse(result.canBeApprovedByUser)
    }

    @Test fun deliberateDowngradeChangedCertStillNeedsCertReview() {
        val result = assess(
            current = stranger, version = 5, installedVersion = 10,
            deliberateDowngrade = true
        )
        assertEquals(SigningDriftStatus.CERTIFICATE_CHANGED, result.status)
        assertEquals(InstallDecision.REQUIRE_REVIEW, result.decision)
    }

    @Test fun unreadableCertificateRequiresReview() {
        val result = assess(current = null)
        assertEquals(SigningDriftStatus.UNAVAILABLE, result.status)
        assertEquals(InstallDecision.REQUIRE_REVIEW, result.decision)
    }

    @Test fun installedTrustBaselineAdoptsFirstSignerAndNeverErases() {
        assertEquals(
            null,
            SigningDriftPolicy.resolveInstalledTrustUpdate(trusted, null)
        )
        assertEquals(
            trusted to "installed_app",
            SigningDriftPolicy.resolveInstalledTrustUpdate(null, trusted)
        )
        assertEquals(
            null,
            SigningDriftPolicy.resolveInstalledTrustUpdate(trusted, trusted)
        )
        assertEquals(
            rotated to "lineage_rotation",
            SigningDriftPolicy.resolveInstalledTrustUpdate(trusted, rotated, setOf(trusted))
        )
        assertEquals(
            null,
            SigningDriftPolicy.resolveInstalledTrustUpdate(trusted, stranger, emptySet())
        )
    }
}
