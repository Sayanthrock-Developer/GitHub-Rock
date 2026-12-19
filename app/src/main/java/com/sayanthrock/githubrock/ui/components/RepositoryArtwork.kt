package com.sayanthrock.githubrock.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.ui.theme.LocalRemoteImagesEnabled
import com.sayanthrock.githubrock.ui.theme.RockShapes
import com.sayanthrock.githubrock.ui.theme.RockSurfaceAlpha
import com.sayanthrock.githubrock.ui.theme.RockSurfaceRole
import com.sayanthrock.githubrock.ui.theme.rockSurfaceBorder
import com.sayanthrock.githubrock.ui.theme.rockSurfaceColor

/** Opens a repository owner's profile inside GitHub Rock when a host navigation graph provides it. */
val LocalOpenGitHubProfile = staticCompositionLocalOf<((String) -> Unit)?> { null }

/**
 * Branded repository artwork with resilient remote-image loading and deterministic fallbacks.
 *
 * The preview uses the same URL resolver as repository cards: an explicit HTTPS preview first,
 * followed by GitHub's generated Open Graph artwork. If that image fails, the owner's avatar is
 * used before falling back to the native GitHub Rock artwork treatment.
 */
@Composable
fun RepositoryArtwork(
    repository: GitHubRepositoryModel,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val showImages = LocalRemoteImagesEnabled.current
    val openProfile = LocalOpenGitHubProfile.current
    val previewHeight = if (compact) 148.dp else 224.dp
    val identityHeight = if (compact) 44.dp else 56.dp
    val artworkHeight = previewHeight + identityHeight
    val previewDescription = "${repository.fullName} repository preview image"
    val ownerAvatar = repository.owner.avatarUrl.trim().takeIf { it.startsWith("https://") }
    val previewUrl = repository.repositoryPreviewImageUrl()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(artworkHeight)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = RockSurfaceAlpha.Medium),
                        MaterialTheme.colorScheme.secondary.copy(alpha = RockSurfaceAlpha.Low),
                        MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(previewHeight)
        ) {
            if (showImages) {
                SubcomposeAsyncImage(
                    model = previewUrl,
                    contentDescription = previewDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = {
                        if (ownerAvatar != null) {
                            AsyncImage(
                                model = ownerAvatar,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().alpha(RockSurfaceAlpha.Low)
                            )
                        } else {
                            RepositoryArtworkFallback(repository)
                        }
                    },
                    error = {
                        if (ownerAvatar != null) {
                            AsyncImage(
                                model = ownerAvatar,
                                contentDescription = previewDescription,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().alpha(RockSurfaceAlpha.Medium)
                            )
                        } else {
                            RepositoryArtworkFallback(repository)
                        }
                    },
                    success = { SubcomposeAsyncImageContent() }
                )
            } else {
                RepositoryArtworkFallback(repository)
            }

            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                MaterialTheme.colorScheme.background.copy(alpha = RockSurfaceAlpha.Low)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (repository.isTemplate) RepositoryArtworkBadge("Template")
                if (repository.fork) RepositoryArtworkBadge("Fork")
                if (repository.private) RepositoryArtworkBadge("Private")
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(identityHeight)
                .clickable(
                    enabled = openProfile != null,
                    onClickLabel = "Open @${repository.owner.login} GitHub profile",
                    role = Role.Button
                ) {
                    openProfile?.invoke(repository.owner.login)
                },
            shape = RoundedCornerShape(RockShapes.SmallCard),
            color = rockSurfaceColor(RockSurfaceRole.Card),
            border = rockSurfaceBorder()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = if (compact) 14.dp else 108.dp, end = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GitHubAvatar(
                    imageUrl = repository.owner.avatarUrl,
                    fallbackText = repository.owner.login,
                    contentDescription = "@${repository.owner.login} GitHub account profile image",
                    modifier = Modifier.size(if (compact) 28.dp else 32.dp),
                    shape = RoundedCornerShape(RockShapes.Control)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        "@${repository.owner.login}",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!compact) {
                        Text(
                            repository.language ?: "GitHub repository",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RepositoryArtworkFallback(repository: GitHubRepositoryModel) {
    Box(
        modifier = Modifier.fillMaxSize().background(rockSurfaceColor(RockSurfaceRole.Interactive)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            repository.name,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RepositoryArtworkBadge(label: String) {
    Surface(
        shape = RoundedCornerShape(RockShapes.Pill),
        color = rockSurfaceColor(RockSurfaceRole.Interactive),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = RockSurfaceAlpha.Border))
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}
