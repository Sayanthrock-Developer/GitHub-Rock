package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.core.security.ChecksumSource
import com.sayanthrock.githubrock.core.security.ChecksumVerificationStatus
import com.sayanthrock.githubrock.core.security.SigningDriftStatus
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.ui.theme.RockSpacing

/**
 * Download details -> Security Verification.
 *
 * Shows the expected vs calculated SHA-256, where the expected digest came
 * from, the signing-certificate drift status with trusted/current
 * fingerprints, any warning, and — only for reviewable states — an explicit
 * approve action. A download is labelled "Verified" only when a trusted
 * digest actually matched; "unavailable" is shown honestly as unverified.
 */
@Composable
fun SecurityVerificationSection(
    item: DownloadEntity,
    modifier: Modifier = Modifier,
    onApproveSigningChange: (() -> Unit)? = null
) {
    val checksumStatus = ChecksumVerificationStatus.fromWire(item.checksumVerificationStatus)
    val signingStatus = SigningDriftStatus.fromWire(item.signingDriftStatus)
    var showInspection by rememberSaveable(item.id) { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            Modifier.padding(RockSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
            ) {
                Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    tr("Security Verification"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            StatusLine(
                icon = when (checksumStatus) {
                    ChecksumVerificationStatus.VERIFIED -> Icons.Default.CheckCircle
                    ChecksumVerificationStatus.FAILED -> Icons.Default.ErrorOutline
                    ChecksumVerificationStatus.PENDING,
                    ChecksumVerificationStatus.VERIFYING -> Icons.Default.Security
                    ChecksumVerificationStatus.UNAVAILABLE -> Icons.Default.HelpOutline
                },
                color = when (checksumStatus) {
                    ChecksumVerificationStatus.VERIFIED -> MaterialTheme.colorScheme.primary
                    ChecksumVerificationStatus.FAILED -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                text = tr(
                    when (checksumStatus) {
                        ChecksumVerificationStatus.VERIFIED -> "SHA-256 verified"
                        ChecksumVerificationStatus.FAILED -> "SHA-256 verification failed"
                        ChecksumVerificationStatus.VERIFYING -> "Verifying SHA-256…"
                        ChecksumVerificationStatus.PENDING -> "SHA-256 verification pending"
                        ChecksumVerificationStatus.UNAVAILABLE ->
                            "SHA-256 unavailable — this file is not checksum-verified"
                    }
                )
            )
            if (checksumStatus == ChecksumVerificationStatus.VERIFYING) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            HashRow(tr("Expected SHA-256"), item.expectedSha256)
            HashRow(tr("Calculated SHA-256"), item.sha256)
            DetailRow(tr("Digest source"), tr(checksumSourceLabel(item.checksumSource)))

            HorizontalDivider()

            StatusLine(
                icon = when (signingStatus) {
                    SigningDriftStatus.MATCH,
                    SigningDriftStatus.ROTATED_WITH_LINEAGE -> Icons.Default.CheckCircle
                    SigningDriftStatus.CERTIFICATE_CHANGED,
                    SigningDriftStatus.PACKAGE_MISMATCH,
                    SigningDriftStatus.DOWNGRADE -> Icons.Default.WarningAmber
                    else -> Icons.Default.HelpOutline
                },
                color = when (signingStatus) {
                    SigningDriftStatus.MATCH,
                    SigningDriftStatus.ROTATED_WITH_LINEAGE -> MaterialTheme.colorScheme.primary
                    SigningDriftStatus.CERTIFICATE_CHANGED,
                    SigningDriftStatus.PACKAGE_MISMATCH,
                    SigningDriftStatus.DOWNGRADE -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                text = tr(signingStatusLabel(signingStatus))
            )
            HashRow(tr("Trusted certificate SHA-256"), item.trustedCertificateSha256)
            HashRow(tr("Downloaded certificate SHA-256"), item.certificateSha256)

            item.signingWarning?.takeIf(String::isNotBlank)?.let { warning ->
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                ) {
                    Text(
                        tr(warning),
                        Modifier.padding(RockSpacing.sm),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            if (item.installBlocked && item.signingReviewable && onApproveSigningChange != null) {
                Text(
                    tr("Installing is blocked until you review this change. Approving records the downloaded certificate as trusted for future updates."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onApproveSigningChange,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(tr("I reviewed this — trust this certificate"))
                }
            } else if (item.installBlocked) {
                Text(
                    tr("Installing this file is blocked for your safety."),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            }

            TextButton(onClick = { showInspection = !showInspection }) {
                Text(tr(if (showInspection) "Hide detailed inspection" else "Detailed inspection"))
            }
            if (showInspection) {
                DetailRow(tr("Package"), item.packageName)
                DetailRow(tr("Version"), item.versionName?.let { "$it (${item.versionCode ?: "?"})" })
                DetailRow(tr("SDK"), item.minSdk?.let { "API $it–${item.targetSdk ?: "?"}" })
                DetailRow(tr("Signature schemes"), item.signatureSchemes)
                DetailRow(tr("Architectures"), item.architectures)
                DetailRow(tr("Security risk"), item.securityRisk)
                item.securityReasons?.takeIf(String::isNotBlank)?.let {
                    DetailRow(tr("Risk reasons"), it)
                }
                DetailRow(tr("Permissions"), item.permissions?.lineSequence()?.count { line -> line.isNotBlank() }?.toString())
            }
        }
    }
}

@Composable
private fun StatusLine(icon: ImageVector, color: Color, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
    ) {
        Icon(icon, contentDescription = null, Modifier.size(19.dp), tint = color)
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun HashRow(label: String, value: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer {
            Text(
                value?.takeIf(String::isNotBlank) ?: tr("Unavailable"),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value?.takeIf(String::isNotBlank) ?: tr("Unavailable"), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.2f))
    }
}

private fun checksumSourceLabel(wire: String?): String = when (ChecksumSource.fromWire(wire)) {
    ChecksumSource.GITHUB_ASSET_DIGEST -> "GitHub release asset digest"
    ChecksumSource.FORGE_ASSET_DIGEST -> "Forge release asset digest"
    ChecksumSource.RELEASE_CHECKSUM_FILE -> "Release checksum file"
    ChecksumSource.CALLER_SUPPLIED -> "Supplied with the download request"
    ChecksumSource.NONE -> "None published"
}

private fun signingStatusLabel(status: SigningDriftStatus): String = when (status) {
    SigningDriftStatus.MATCH -> "Signing certificate matches the trusted certificate"
    SigningDriftStatus.ROTATED_WITH_LINEAGE -> "Signing certificate rotated (lineage verified)"
    SigningDriftStatus.FIRST_SEEN_UNTRUSTED -> "First download — certificate not yet trusted"
    SigningDriftStatus.CERTIFICATE_CHANGED -> "Signing certificate changed"
    SigningDriftStatus.PACKAGE_MISMATCH -> "Package name mismatch"
    SigningDriftStatus.DOWNGRADE -> "Downgrade blocked"
    SigningDriftStatus.UNAVAILABLE -> "Signing certificate unavailable"
    SigningDriftStatus.LEGACY_UNTRUSTED -> "Downloaded before trust tracking — certificate not trusted yet"
}
