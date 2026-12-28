package com.sayanthrock.githubrock.core.security

import java.security.MessageDigest

enum class SigningDriftStatus(val wireValue: String) {
    /** Downloaded cert equals the trusted/installed cert. */
    MATCH("match"),
    /** Cert changed but Android signing lineage proves rotation from the trusted cert. */
    ROTATED_WITH_LINEAGE("rotated_with_lineage"),
    /** No baseline yet; trust may be established after explicit user review. */
    FIRST_SEEN_UNTRUSTED("first_seen_untrusted"),
    /** Cert differs from trusted/installed with no lineage proof. Suspicious. */
    CERTIFICATE_CHANGED("certificate_changed"),
    /** APK package differs from the expected/tracked package. */
    PACKAGE_MISMATCH("package_mismatch"),
    /** APK is older than the installed/previous version. */
    DOWNGRADE("downgrade"),
    /** Cert could not be read (unsigned/corrupt/legacy row). */
    UNAVAILABLE("unavailable"),
    /** Legacy download recorded before trust tracking; not a trust baseline. */
    LEGACY_UNTRUSTED("legacy_untrusted");

    companion object {
        fun fromWire(value: String?): SigningDriftStatus =
            entries.firstOrNull { it.wireValue == value } ?: UNAVAILABLE
    }
}

enum class InstallDecision {
    /** Safe to hand to the installer. */
    ALLOW,
    /** Blocked until the user explicitly reviews and approves. */
    REQUIRE_REVIEW,
    /** Blocked; user approval in-app cannot make this safe. */
    BLOCK
}

data class SigningAssessment(
    val status: SigningDriftStatus,
    val decision: InstallDecision,
    val packageName: String?,
    val currentCertificateSha256: String?,
    val trustedCertificateSha256: String?,
    val warning: String?,
    /** True when approving should record [currentCertificateSha256] as trusted. */
    val establishesTrustOnApproval: Boolean = false,
    /** True when the new cert may replace the trusted one automatically (lineage rotation). */
    val updatesTrustAutomatically: Boolean = false
) {
    val isBlocked: Boolean get() = decision != InstallDecision.ALLOW
    val canBeApprovedByUser: Boolean get() = decision == InstallDecision.REQUIRE_REVIEW
}

/** Normalises a certificate fingerprint to lowercase hex without separators. */
fun normaliseCertificateSha256(raw: String?): String? {
    val cleaned = raw?.trim()?.lowercase()?.replace(":", "")?.replace(" ", "")
        ?.removePrefix("sha256")?.takeIf(String::isNotEmpty) ?: return null
    return cleaned.takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }
}

fun certificatesEqual(a: String?, b: String?): Boolean {
    val left = normaliseCertificateSha256(a) ?: return false
    val right = normaliseCertificateSha256(b) ?: return false
    return MessageDigest.isEqual(
        left.toByteArray(Charsets.US_ASCII), right.toByteArray(Charsets.US_ASCII)
    )
}

/**
 * Pure signing-drift policy. Android-specific extraction lives in
 * [ApkSigningInspector]; everything here is unit-testable on the JVM.
 *
 * Policy:
 * - package mismatch -> BLOCK (approval cannot fix it).
 * - downgrade -> BLOCK, unless the user deliberately chose this downgrade
 *   (separate Downgrade flow, explicit confirmation): then, with a matching
 *   certificate, REQUIRE_REVIEW with uninstall-then-install guidance.
 *   Android still refuses to install it over the newer app; the installer
 *   pre-check enforces that until the newer app is uninstalled.
 * - cert change without lineage -> REQUIRE_REVIEW (blocked by default;
 *   only an explicit, informed user approval may proceed, and that approval
 *   re-baselines trust).
 * - cert rotation proven by signing-certificate lineage -> ALLOW and the
 *   trusted cert advances to the new one.
 * - first sight with no baseline -> REQUIRE_REVIEW unless the download was
 *   checksum-VERIFIED or matches the installed app, in which case trust is
 *   established automatically (trust on first use with evidence).
 * - unreadable cert -> REQUIRE_REVIEW, never silently allowed.
 */
object SigningDriftPolicy {
    fun assess(
        packageName: String?,
        expectedPackageName: String?,
        currentCertificateSha256: String?,
        /** Certs in this APK's signing lineage (past certs), normalised or raw. */
        lineageCertificateSha256: Set<String> = emptySet(),
        trustedCertificateSha256: String?,
        installedCertificateSha256: String? = null,
        versionCode: Long? = null,
        installedVersionCode: Long? = null,
        previousVersionCode: Long? = null,
        checksumVerified: Boolean = false,
        /** True only from the separate, explicitly confirmed Downgrade flow. */
        deliberateDowngrade: Boolean = false
    ): SigningAssessment {
        val current = normaliseCertificateSha256(currentCertificateSha256)
        val trusted = normaliseCertificateSha256(trustedCertificateSha256)
        val installed = normaliseCertificateSha256(installedCertificateSha256)
        val baseline = trusted ?: installed
        val lineage = lineageCertificateSha256.mapNotNull(::normaliseCertificateSha256).toSet()

        fun result(
            status: SigningDriftStatus,
            decision: InstallDecision,
            warning: String?,
            establishes: Boolean = false,
            updates: Boolean = false
        ) = SigningAssessment(status, decision, packageName, current, baseline, warning, establishes, updates)

        if (!expectedPackageName.isNullOrBlank() && !packageName.isNullOrBlank() &&
            !packageName.equals(expectedPackageName, ignoreCase = true)
        ) {
            return result(
                SigningDriftStatus.PACKAGE_MISMATCH, InstallDecision.BLOCK,
                "This APK is for package \"$packageName\", not \"$expectedPackageName\". " +
                    "It will not be installed as an update to the expected app."
            )
        }

        val floor = listOfNotNull(installedVersionCode, previousVersionCode).maxOrNull()
        if (versionCode != null && floor != null && versionCode < floor) {
            if (!deliberateDowngrade) {
                return result(
                    SigningDriftStatus.DOWNGRADE, InstallDecision.BLOCK,
                    "This APK (version code $versionCode) is older than the installed/previous " +
                        "version (version code $floor). Android does not allow downgrading; " +
                        "uninstall the app first if you really want the older version."
                )
            }
            // Deliberate downgrade: a changed/unreadable certificate still
            // goes through the certificate checks below (never waved
            // through); only a matching/lineage certificate reaches the
            // reviewable downgrade result here.
            val certMatches = current != null &&
                (baseline == null || certificatesEqual(current, baseline) || baseline in lineage)
            if (certMatches) {
                return result(
                    SigningDriftStatus.DOWNGRADE, InstallDecision.REQUIRE_REVIEW,
                    "You chose to downgrade to version code $versionCode (installed/previous " +
                        "version code $floor). Android will not install it over the newer app: " +
                        "uninstall the newer app first (its data is usually deleted), then " +
                        "install this APK from Downloads. Approve here only if that is what " +
                        "you want."
                )
            }
        }

        if (current == null) {
            return result(
                SigningDriftStatus.UNAVAILABLE, InstallDecision.REQUIRE_REVIEW,
                "The APK signing certificate could not be read. It may be unsigned or corrupt. " +
                    "Review carefully before installing."
            )
        }

        if (baseline == null) {
            return if (checksumVerified) {
                result(
                    SigningDriftStatus.FIRST_SEEN_UNTRUSTED, InstallDecision.ALLOW,
                    "First download of this app. Its SHA-256 matched the release digest, " +
                        "so its signing certificate is now recorded as trusted.",
                    establishes = true, updates = true
                )
            } else {
                result(
                    SigningDriftStatus.FIRST_SEEN_UNTRUSTED, InstallDecision.REQUIRE_REVIEW,
                    "First download of this app and no trusted signing certificate or verified " +
                        "checksum is available yet. Review the certificate before trusting it.",
                    establishes = true
                )
            }
        }

        if (certificatesEqual(current, baseline)) {
            return result(SigningDriftStatus.MATCH, InstallDecision.ALLOW, null,
                establishes = trusted == null, updates = trusted == null)
        }

        if (baseline in lineage) {
            return result(
                SigningDriftStatus.ROTATED_WITH_LINEAGE, InstallDecision.ALLOW,
                "The signing certificate was rotated, and Android's signing lineage proves " +
                    "it descends from the previously trusted certificate. Trust has been " +
                    "updated to the new certificate.",
                establishes = true, updates = true
            )
        }

        return result(
            SigningDriftStatus.CERTIFICATE_CHANGED, InstallDecision.REQUIRE_REVIEW,
            "The signing certificate changed and no signing lineage links it to the " +
                "previously trusted certificate. This can mean a different developer, a " +
                "repackaged app, or a compromised release. Installing is blocked until " +
                "you explicitly approve the new certificate; Android will also refuse " +
                "to update an installed app signed with a different key.",
            establishes = true
        )
    }

    /**
     * Decides whether the live installed app's signing certificate may update
     * a tracked app's stored trust baseline.
     *
     * - Unreadable installed signer: never erase or alter the baseline.
     * - No stored baseline yet: adopt the installed app's real signer (`installed_app`).
     * - Same signer: no update needed.
     * - Different signer with valid Android signing lineage proving rotation from
     *   the stored baseline: advance the baseline (`lineage_rotation`).
     * - Different signer without lineage proof: keep the stored baseline so the
     *   signing-drift warning and explicit user review remain active.
     */
    fun resolveInstalledTrustUpdate(
        trustedCertificateSha256: String?,
        installedCertificateSha256: String?,
        installedLineageCertificateSha256: Set<String> = emptySet()
    ): Pair<String, String>? {
        val installed = normaliseCertificateSha256(installedCertificateSha256) ?: return null
        val trusted = normaliseCertificateSha256(trustedCertificateSha256)
            ?: return installed to "installed_app"
        if (certificatesEqual(installed, trusted)) return null
        val lineage = installedLineageCertificateSha256
            .mapNotNull(::normaliseCertificateSha256)
            .toSet()
        return if (trusted in lineage) installed to "lineage_rotation" else null
    }
}
