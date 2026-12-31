package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sayanthrock.githubrock.R
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.theme.RockBorderWidth
import com.sayanthrock.githubrock.ui.theme.RockElevation
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.tabular

internal const val GITHUB_ROCK_PRIVACY_URL =
    "https://github.com/Sayanthrock-Developer/GitHub-Rock/blob/main/PRIVACY.md"
internal const val GITHUB_ROCK_TERMS_URL =
    "https://github.com/Sayanthrock-Developer/GitHub-Rock/blob/main/TERMS.md"
internal const val GITHUB_ROCK_SECURITY_URL =
    "https://github.com/Sayanthrock-Developer/GitHub-Rock/blob/main/SECURITY.md"

/** Formats a device-flow countdown timer cleanly with zero-padded minutes and seconds. */
internal fun formatAuthCountdown(remainingSeconds: Long): String {
    val safe = remainingSeconds.coerceAtLeast(0L)
    val minutes = safe / 60L
    val seconds = safe % 60L
    return "%02d:%02d".format(minutes, seconds)
}

/**
 * Flat, high-contrast Bento card shared by the 2027 Setup and Login screens.
 * Separation comes from a single hairline border rather than drop shadows or
 * decorative glows, so Light, Dark, and AMOLED palettes stay crisp.
 */
@Composable
internal fun ExpressBentoCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    radius: Dp = RockRadius.lg,
    contentPadding: PaddingValues = PaddingValues(RockSpacing.md),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(radius),
        color = containerColor,
        border = BorderStroke(RockBorderWidth, borderColor),
        tonalElevation = RockElevation.flat,
        shadowElevation = RockElevation.flat
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.sm),
            content = content
        )
    }
}

/** Small uppercase section label matching Primer Material typography. */
@Composable
internal fun ExpressSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: String? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall.tabular,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/** Compact status pill using tabular numerals for counters and timers. */
@Composable
internal fun ExpressStatusPill(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    borderColor: Color? = null,
    leadingIcon: ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(RockRadius.pill),
        color = containerColor,
        border = borderColor?.let { BorderStroke(RockBorderWidth, it) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = RockSpacing.xs, vertical = RockSpacing.xxs),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.tabular,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Monochrome official GitHub mark (`ic_github_mark`). Always rendered with
 * explicit theme-aware [tint] and clear surrounding space so it stays legible
 * on Light, Dark, AMOLED, and primary buttons without modifying the mark.
 */
@Composable
internal fun GitHubMarkIcon(
    size: Dp = 20.dp,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    Icon(
        painter = painterResource(R.drawable.ic_github_mark),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size)
    )
}

/** GitHub Rock's own launcher icon, kept visually separate from GitHub's mark. */
@Composable
internal fun RockBrandMark(
    size: Dp = 56.dp,
    radius: Dp = RockRadius.md,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(R.drawable.ic_rock_logo),
        contentDescription = tr("GitHub Rock logo"),
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(radius))
            .border(RockBorderWidth, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(radius))
    )
}

/**
 * Distinct dual-mark hero lockup: GitHub Rock's app icon bridged to the
 * official GitHub mark, with a clear independent-client disclosure for
 * trademark and Google Play clarity.
 */
@Composable
internal fun RockGitHubHeroLockup(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    showBridge: Boolean = true,
    compact: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val markSize = if (compact) 48.dp else 56.dp
    val markRadius = if (compact) RockRadius.sm else RockRadius.md

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) RockSpacing.xs else RockSpacing.sm)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            RockBrandMark(size = markSize, radius = markRadius)
            if (showBridge) {
                Surface(
                    shape = CircleShape,
                    color = colors.surfaceContainerHigh,
                    border = BorderStroke(RockBorderWidth, colors.outlineVariant),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = RockIcon.Sync.vector(),
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(markRadius),
                    color = colors.surfaceContainerHigh,
                    border = BorderStroke(RockBorderWidth, colors.outlineVariant),
                    modifier = Modifier.size(markSize)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        GitHubMarkIcon(
                            size = if (compact) 26.dp else 30.dp,
                            tint = colors.onSurface,
                            contentDescription = tr("GitHub")
                        )
                    }
                }
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
        ) {
            Text(
                text = title,
                style = if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        ExpressStatusPill(
            label = tr("Independent client · not affiliated with GitHub, Inc."),
            containerColor = colors.surfaceContainerLow,
            contentColor = colors.onSurfaceVariant,
            borderColor = colors.outlineVariant
        )
    }
}

/** High-contrast primary button carrying the official GitHub logo. */
@Composable
internal fun GitHubPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    semanticsLabel: String = label,
    trailingIcon: ImageVector? = null
) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics { contentDescription = semanticsLabel },
        shape = RoundedCornerShape(RockRadius.md),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
            disabledContainerColor = colors.surfaceContainerHighest,
            disabledContentColor = colors.onSurfaceVariant
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = RockElevation.flat,
            pressedElevation = RockElevation.flat
        )
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = colors.onPrimary
            )
        } else {
            GitHubMarkIcon(
                size = 20.dp,
                tint = if (enabled) colors.onPrimary else colors.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(RockSpacing.xs))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (trailingIcon != null && !loading) {
            Spacer(Modifier.width(RockSpacing.xxs))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Compact row of factual security assurances grounded in PRIVACY.md & manifest. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExpressTrustStrip(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val items = listOf(
        RockIcon.Lock.vector() to tr("No password"),
        RockIcon.Security.vector() to tr("Keystore encrypted"),
        RockIcon.Check.vector() to tr("HTTPS only")
    )
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
    ) {
        items.forEach { (icon, label) ->
            ExpressStatusPill(
                label = label,
                containerColor = colors.surfaceContainerLow,
                contentColor = colors.onSurfaceVariant,
                borderColor = colors.outlineVariant,
                leadingIcon = icon
            )
        }
    }
}

/**
 * Shared 2027 Device Flow one-time code panel with live countdown pill,
 * horizontal 3-step tracker, and tap-to-copy surface.
 */
@Composable
internal fun DeviceCodeHeroPanel(
    userCode: String,
    remainingSeconds: Long,
    copied: Boolean,
    openedGitHub: Boolean,
    onCopyCode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val expired = remainingSeconds <= 0L

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickStepChip(
                number = "1",
                label = tr("Copy"),
                active = true,
                done = copied,
                modifier = Modifier.weight(1f)
            )
            QuickStepChip(
                number = "2",
                label = tr("Open"),
                active = copied && !openedGitHub,
                done = openedGitHub,
                modifier = Modifier.weight(1f)
            )
            QuickStepChip(
                number = "3",
                label = tr("Approve"),
                active = openedGitHub,
                done = false,
                modifier = Modifier.weight(1f)
            )
        }

        Surface(
            onClick = onCopyCode,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "One-time code $userCode. Tap to copy." },
            shape = RoundedCornerShape(RockRadius.md),
            color = colors.surfaceContainerLowest,
            border = BorderStroke(
                width = RockBorderWidth,
                color = if (expired) colors.error.copy(alpha = 0.65f) else colors.outlineVariant
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = RockSpacing.md, vertical = RockSpacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    Text(
                        text = tr("ONE-TIME CODE"),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurfaceVariant
                    )
                    ExpressStatusPill(
                        label = if (expired) tr("Code expired") else "Expires in ${formatAuthCountdown(remainingSeconds)}",
                        containerColor = if (expired) colors.errorContainer else colors.surfaceContainerHigh,
                        contentColor = if (expired) colors.onErrorContainer else colors.onSurfaceVariant
                    )
                }
                Text(
                    text = userCode,
                    style = MaterialTheme.typography.displaySmall.tabular.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 3.sp,
                        fontSize = 30.sp,
                        lineHeight = 36.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = if (expired) colors.onSurfaceVariant else colors.onSurface,
                    textAlign = TextAlign.Center
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
                ) {
                    Icon(
                        imageVector = if (copied) RockIcon.Check.vector() else RockIcon.Copy.vector(),
                        contentDescription = null,
                        tint = if (copied) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (copied) tr("Copied automatically · tap to copy again") else tr("Tap code to copy"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (copied) colors.primary else colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickStepChip(
    number: String,
    label: String,
    active: Boolean,
    done: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val bg = when {
        done -> colors.primaryContainer
        active -> colors.surfaceContainerHigh
        else -> colors.surfaceContainerLow
    }
    val border = when {
        done -> colors.primary.copy(alpha = 0.45f)
        active -> colors.outline
        else -> colors.outlineVariant
    }
    val ink = when {
        done -> colors.onPrimaryContainer
        active -> colors.onSurface
        else -> colors.onSurfaceVariant
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(RockRadius.sm),
        color = bg,
        border = BorderStroke(RockBorderWidth, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = RockSpacing.xs, vertical = RockSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xxs, Alignment.CenterHorizontally)
        ) {
            if (done) {
                Icon(
                    imageVector = RockIcon.Check.vector(),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(13.dp)
                )
            } else {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelSmall.tabular,
                    fontWeight = FontWeight.Bold,
                    color = ink
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active || done) FontWeight.Bold else FontWeight.Medium,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Play-Store friendly legal and trademark footer with accessible 48 dp link
 * targets to Privacy Policy, Terms of Service, and Security disclosures.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PolicyFooterLinks(
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = null
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
    ) {
        if (!caption.isNullOrBlank()) {
            Text(
                text = caption,
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.Center
        ) {
            PolicyFooterLink(tr("Privacy Policy")) { onOpenUrl(GITHUB_ROCK_PRIVACY_URL) }
            Text("·", color = colors.outlineVariant, modifier = Modifier.align(Alignment.CenterVertically))
            PolicyFooterLink(tr("Terms")) { onOpenUrl(GITHUB_ROCK_TERMS_URL) }
            Text("·", color = colors.outlineVariant, modifier = Modifier.align(Alignment.CenterVertically))
            PolicyFooterLink(tr("Security")) { onOpenUrl(GITHUB_ROCK_SECURITY_URL) }
        }
        Text(
            text = tr("GitHub is a trademark of GitHub, Inc. GitHub Rock is not affiliated with or endorsed by GitHub, Inc."),
            color = colors.onSurfaceVariant.copy(alpha = 0.8f),
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = RockSpacing.sm)
        )
    }
}

@Composable
private fun PolicyFooterLink(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(RockRadius.sm))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = RockSpacing.xs),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

/** Small pill spacer helper for consistent vertical rhythm in Bento headers. */
@Composable
internal fun BrandAccentRule(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(36.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
    )
}
