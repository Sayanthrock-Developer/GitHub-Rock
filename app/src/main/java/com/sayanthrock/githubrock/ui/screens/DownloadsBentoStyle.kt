package com.sayanthrock.githubrock.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.core.util.ApkInspection
import com.sayanthrock.githubrock.ui.theme.RockBorderWidth
import com.sayanthrock.githubrock.ui.theme.RockElevation
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.tabular

/**
 * Modern App-Store Bento visual primitives shared by the Downloads workspace
 * and the Repository Releases/Downloads picker.
 *
 * Strictly flat, opaque matte surfaces with crisp hairline borders — no glass
 * translucency, animated glow, or decorative gradient washes. Every colour
 * resolves through [MaterialTheme.colorScheme] so Light, Dark and AMOLED
 * themes stay high-contrast automatically.
 */
@Composable
internal fun BentoSurface(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    borderWidth: Dp = RockBorderWidth,
    radius: Dp = RockRadius.lg,
    contentPadding: PaddingValues = PaddingValues(RockSpacing.md),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(radius)
    val solidContainer = containerColor.copy(alpha = 1f)
    val stroke = BorderStroke(borderWidth, borderColor)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = solidContainer,
            border = stroke,
            tonalElevation = RockElevation.flat,
            shadowElevation = RockElevation.flat
        ) {
            Box(Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = solidContainer,
            border = stroke,
            tonalElevation = RockElevation.flat,
            shadowElevation = RockElevation.flat
        ) {
            Box(Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
internal fun BentoSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium.tabular,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun BentoTagPill(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    borderColor: Color? = null,
    leadingIcon: ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(RockRadius.xs),
        color = containerColor.copy(alpha = 1f),
        border = borderColor?.let { BorderStroke(RockBorderWidth, it) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = RockSpacing.xs, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = contentColor
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.tabular,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun BentoMetricCell(
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.onSurface,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val bg = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    val border = if (highlighted) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val labelColor = if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val valueColor = if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        accent
    }
    BentoSurface(
        modifier = modifier,
        containerColor = bg,
        borderColor = border,
        radius = RockRadius.md,
        contentPadding = PaddingValues(horizontal = RockSpacing.sm, vertical = RockSpacing.sm),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.tabular,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = labelColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

internal enum class BentoButtonTone {
    Primary, Secondary, Outlined, Destructive
}

@Composable
internal fun BentoActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: BentoButtonTone = BentoButtonTone.Primary,
    enabled: Boolean = true,
    minHeight: Dp = 44.dp
) {
    val scheme = MaterialTheme.colorScheme
    val (bg, fg, border) = when (tone) {
        BentoButtonTone.Primary -> Triple(scheme.primary, scheme.onPrimary, null)
        BentoButtonTone.Secondary -> Triple(scheme.surfaceContainerHighest, scheme.onSurface, scheme.outlineVariant)
        BentoButtonTone.Outlined -> Triple(scheme.surface, scheme.onSurface, scheme.outlineVariant)
        BentoButtonTone.Destructive -> Triple(scheme.errorContainer, scheme.onErrorContainer, scheme.error.copy(alpha = 0.35f))
    }
    val alpha = if (enabled) 1f else 0.45f
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = minHeight),
        shape = RoundedCornerShape(RockRadius.sm),
        color = bg.copy(alpha = alpha),
        border = border?.let { BorderStroke(RockBorderWidth, it.copy(alpha = alpha)) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xs),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = fg.copy(alpha = alpha)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = fg.copy(alpha = alpha),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun BentoQuickTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BentoSurface(
        modifier = modifier.heightIn(min = 68.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        radius = RockRadius.md,
        contentPadding = PaddingValues(RockSpacing.sm),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(RockRadius.sm))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun BentoFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null
) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (selected) scheme.onSurface else scheme.surface
    val fg = if (selected) scheme.surface else scheme.onSurface
    val border = if (selected) scheme.onSurface else scheme.outlineVariant
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 36.dp),
        shape = RoundedCornerShape(RockRadius.sm),
        color = bg.copy(alpha = 1f),
        border = BorderStroke(RockBorderWidth, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                softWrap = false
            )
            if (count != null) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall.tabular,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) scheme.surface.copy(alpha = 0.78f) else scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Built-in APK Inspector dialog — gives complete package, SDK, architecture,
 * SHA-256, signing-certificate, risk and permissions details inside GitHub
 * Rock so no external app manager is needed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BentoApkInspectorDialog(
    apk: ApkInspection,
    onDismiss: () -> Unit,
    canUninstall: Boolean = false,
    onUninstall: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val copy: (String, String) -> Unit = { label, value ->
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(RockRadius.lg),
        icon = {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = if (apk.riskReasons.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    apk.appName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    tr("Built-in APK Inspector"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
            ) {
                if (apk.riskReasons.isNotEmpty()) {
                    BentoSurface(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                        radius = RockRadius.sm,
                        contentPadding = PaddingValues(RockSpacing.sm)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    tr("Review before installing"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            apk.riskReasons.forEach { reason ->
                                Text(
                                    "• $reason",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
                BentoSurface(
                    containerColor = MaterialTheme.colorScheme.surface,
                    radius = RockRadius.sm,
                    contentPadding = PaddingValues(RockSpacing.sm)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                        BentoInspectorRow(tr("Package"), apk.packageName, onCopy = { copy("Package name", apk.packageName) })
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        BentoInspectorRow(tr("Version"), "${apk.versionName} (${apk.versionCode})")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        BentoInspectorRow(tr("Android SDK"), "Min API ${apk.minSdk} · Target API ${apk.targetSdk}")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        BentoInspectorRow(tr("File size"), formatBentoBytes(apk.fileSize))
                        if (apk.architectures.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            BentoInspectorRow(tr("Architectures"), apk.architectures.joinToString(", "))
                        }
                        if (apk.signatureSchemes.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            BentoInspectorRow(
                                tr("Signing"),
                                apk.signatureSchemes.joinToString(" · ") + if (apk.debugSigned) " (Debug)" else ""
                            )
                        }
                    }
                }
                BentoHashBlock(
                    label = tr("APK SHA-256"),
                    value = apk.sha256,
                    onCopy = { copy("APK SHA-256", apk.sha256) }
                )
                apk.certificateSha256?.takeIf(String::isNotBlank)?.let { cert ->
                    BentoHashBlock(
                        label = tr("Signing certificate SHA-256"),
                        value = cert,
                        onCopy = { copy("Certificate SHA-256", cert) }
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                    Text(
                        "${tr("Permissions")} (${apk.permissions.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (apk.permissions.isEmpty()) {
                        Text(
                            tr("No runtime or install permissions declared."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val deltaSet = apk.permissionDelta.toSet()
                        BentoSurface(
                            containerColor = MaterialTheme.colorScheme.surface,
                            radius = RockRadius.sm,
                            contentPadding = PaddingValues(RockSpacing.sm)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                                apk.permissions.forEach { perm ->
                                    val isNew = perm in deltaSet
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = perm.removePrefix("android.permission."),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = if (isNew) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isNew) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isNew) {
                                            BentoTagPill(
                                                label = tr("NEW"),
                                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = if (canUninstall && onUninstall != null) {
            {
                TextButton(onClick = onUninstall) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(tr("Uninstall"), color = MaterialTheme.colorScheme.error)
                }
            }
        } else null,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr("Close")) }
        }
    )
}

@Composable
private fun BentoInspectorRow(
    label: String,
    value: String,
    onCopy: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.tabular,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        if (onCopy != null) {
            IconButton(
                onClick = onCopy,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    Icons.Default.ContentCopy,
                    contentDescription = "Copy $label",
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BentoHashBlock(
    label: String,
    value: String,
    onCopy: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = tr("Copy"),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(RockRadius.xs))
                    .clickable(role = Role.Button, onClick = onCopy)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        BentoSurface(
            containerColor = MaterialTheme.colorScheme.surface,
            radius = RockRadius.sm,
            contentPadding = PaddingValues(RockSpacing.sm)
        ) {
            SelectionContainer {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

internal fun requestPackageUninstall(context: Context, packageName: String): Result<Unit> = runCatching {
    require(packageName.isNotBlank()) { "Package name is unavailable." }
    require(packageName != context.packageName) { "GitHub Rock cannot uninstall itself." }
    context.startActivity(
        Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

internal fun formatBentoBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L).toDouble()
    return when {
        safe >= 1024 * 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f GB", safe / (1024 * 1024 * 1024))
        safe >= 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f MB", safe / (1024 * 1024))
        safe >= 1024 -> String.format(java.util.Locale.US, "%.1f KB", safe / 1024)
        else -> "${safe.toLong()} B"
    }
}

internal fun compactDownloadSource(raw: String): String {
    val trimmed = raw.trim()
    return when {
        trimmed.contains("ghfast.top", ignoreCase = true) -> "ghfast.top mirror"
        trimmed.contains("mirror", ignoreCase = true) -> trimmed.substringAfter("Mirror:", trimmed).substringBefore("·").trim().ifBlank { "Mirror" }
        trimmed.contains("github.com", ignoreCase = true) -> "GitHub direct"
        trimmed.contains("·") -> trimmed.substringBefore("·").trim()
        else -> trimmed
    }
}
