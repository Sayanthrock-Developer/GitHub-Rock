package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.icons.RockIcon

import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ForkRight
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.sayanthrock.githubrock.core.model.GitHubContributionDay
import com.sayanthrock.githubrock.core.model.GitHubProfileDetails
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.GitHubUser
import com.sayanthrock.githubrock.ui.components.GlassCard
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class ProfileRepositoryFilter(val title: String) {
    All("All"),
    Sources("Sources"),
    Forks("Forks"),
    Apps("Apps")
}

internal fun filterProfileRepositories(
    repositories: List<GitHubRepositoryModel>,
    query: String,
    filter: ProfileRepositoryFilter
): List<GitHubRepositoryModel> {
    val normalizedQuery = query.trim()
    return repositories.asSequence()
        .filter { repository ->
            normalizedQuery.isBlank() || listOfNotNull(
                repository.name,
                repository.fullName,
                repository.description,
                repository.language,
                repository.topics.joinToString(" ")
            ).any { it.contains(normalizedQuery, ignoreCase = true) }
        }
        .filter { repository ->
            when (filter) {
                ProfileRepositoryFilter.All -> true
                ProfileRepositoryFilter.Sources -> !repository.fork
                ProfileRepositoryFilter.Forks -> repository.fork
                ProfileRepositoryFilter.Apps -> repository.isInstallableProfileRepository()
            }
        }
        .sortedByDescending { it.updatedAt }
        .toList()
}

internal fun GitHubRepositoryModel.isInstallableProfileRepository(): Boolean {
    val searchable = buildList {
        add(name)
        add(description.orEmpty())
        add(language.orEmpty())
        addAll(topics)
    }.joinToString(" ").lowercase(Locale.ROOT)
    return listOf("android", "apk", "application", "mobile-app", "compose").any(searchable::contains)
}

@Composable
internal fun ProfileDashboardHeader(
    profile: GitHubUser?,
    isOwnProfile: Boolean,
    canFollow: Boolean,
    followStateLoaded: Boolean,
    isFollowing: Boolean,
    followUpdating: Boolean,
    onToggleFollow: () -> Unit,
    onRepositories: (() -> Unit)?,
    onFollowers: (() -> Unit)?,
    onFollowing: (() -> Unit)?
) {
    GlassCard(contentPadding = PaddingValues(0.dp)) {
        Column {
            // Premium gradient hero band; tonal only, no per-item blur (no lag).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = .30f),
                                MaterialTheme.colorScheme.tertiary.copy(alpha = .22f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = .14f)
                            )
                        )
                    )
                    .padding(horizontal = 18.dp, vertical = 18.dp)
            ) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val compact = maxWidth < 340.dp
                    val avatarSize = if (compact) 68.dp else 84.dp
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(avatarSize + 6.dp)
                                .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = .55f), RoundedCornerShape(RockRadius.xl))
                                .padding(4.dp)
                        ) {
                            if (!profile?.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = profile?.avatarUrl,
                                    contentDescription = "${profile?.login} profile picture",
                                    modifier = Modifier.size(avatarSize).clip(RoundedCornerShape(RockRadius.lg))
                                )
                            } else {
                                Surface(
                                    modifier = Modifier.size(avatarSize),
                                    shape = RoundedCornerShape(RockRadius.lg),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            profile?.login?.take(2)?.uppercase(Locale.ROOT) ?: "GH",
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(if (compact) 12.dp else 16.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                profile?.name ?: profile?.login ?: "GitHub profile",
                                style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            profile?.login?.let {
                                Text(
                                    "@$it",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isOwnProfile) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = .16f)
                                ) {
                                    Text(
                                        tr("Your profile"),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                profile?.bio?.takeIf(String::isNotBlank)?.let { bio ->
                    Text(
                        bio,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProfileMetric(
                        value = profile?.publicRepos ?: 0,
                        label = "Repos",
                        onClick = onRepositories,
                        modifier = Modifier.weight(1f)
                    )
                    ProfileMetric(
                        value = profile?.followers ?: 0,
                        label = "Followers",
                        onClick = onFollowers,
                        modifier = Modifier.weight(1f)
                    )
                    ProfileMetric(
                        value = profile?.following ?: 0,
                        label = "Following",
                        onClick = onFollowing,
                        modifier = Modifier.weight(1f)
                    )
                }

                when {
                    canFollow -> Button(
                        onClick = onToggleFollow,
                        enabled = followStateLoaded && !followUpdating,
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        if (!followStateLoaded || followUpdating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                if (isFollowing) Icons.Default.PersonRemove else Icons.Default.PersonAdd,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (isFollowing) "Unfollow" else "Follow", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileMetric(
    value: Int,
    label: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                value.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ContributionActivityCard(details: GitHubProfileDetails?) {
    val days = details?.contributionDays.orEmpty()
    val total = details?.contributionsLastYear ?: days.sumOf(GitHubContributionDay::count)
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Title takes remaining width and wraps; total is a pill that can
            // never overlap it at any DPI / font scale.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr("Contribution activity"),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = .14f)
                ) {
                    Text(
                        "$total this year",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            if (days.isEmpty()) {
                Text(
                    tr("Contribution details are unavailable for this profile."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                ContributionGrid(days)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Less"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    repeat(5) { index ->
                        Surface(
                            modifier = Modifier.size(13.dp),
                            shape = RoundedCornerShape(RockRadius.xs),
                            color = contributionColor(index)
                        ) {}
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(tr("More"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ContributionGrid(days: List<GitHubContributionDay>) {
    val visibleDays = days.takeLast(182)
    val weeks = visibleDays.chunked(7)
    // Cell size is derived from the actual available width so the whole
    // heatmap always fits neatly — no horizontal scrolling, no clipping,
    // at any DPI or font scale.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 3.dp
        val cell = if (weeks.isEmpty()) 12.dp else
            ((maxWidth - gap * (weeks.size - 1)) / weeks.size).coerceIn(7.dp, 15.dp)
        val radius = (cell.value / 3.5f).dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            weeks.forEach { week ->
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    week.forEach { day ->
                        val level = contributionLevel(day)
                        Surface(
                            modifier = Modifier
                                .size(cell)
                                .semantics { contentDescription = "${day.date}: ${day.count} contributions" },
                            shape = RoundedCornerShape(radius),
                            color = contributionColor(level)
                        ) {}
                    }
                    repeat(7 - week.size) {
                        Spacer(Modifier.size(cell))
                    }
                }
            }
        }
    }
}

private fun contributionLevel(day: GitHubContributionDay): Int = when (day.level.uppercase(Locale.ROOT)) {
    "FOURTH_QUARTILE" -> 4
    "THIRD_QUARTILE" -> 3
    "SECOND_QUARTILE" -> 2
    "FIRST_QUARTILE" -> 1
    else -> if (day.count > 0) 1 else 0
}

@Composable
private fun contributionColor(level: Int): Color = when (level.coerceIn(0, 4)) {
    0 -> MaterialTheme.colorScheme.surfaceContainerHighest
    1 -> MaterialTheme.colorScheme.primary.copy(alpha = .24f)
    2 -> MaterialTheme.colorScheme.primary.copy(alpha = .42f)
    3 -> MaterialTheme.colorScheme.primary.copy(alpha = .68f)
    else -> MaterialTheme.colorScheme.primary
}

@Composable
internal fun ProfileIdentitySummary(
    profile: GitHubUser?,
    details: GitHubProfileDetails?,
    onOpenUrl: (String) -> Unit
) {
    val localTime = remember {
        ZonedDateTime.now().format(DateTimeFormatter.ofPattern("h:mm a · 'GMT'XXX", Locale.getDefault()))
    }
    val items = buildList {
        profile?.company?.takeIf(String::isNotBlank)?.let { add(IdentityItem(Icons.Default.Business, it, null)) }
        profile?.location?.takeIf(String::isNotBlank)?.let { add(IdentityItem(Icons.Default.LocationOn, it, null)) }
        add(IdentityItem(Icons.Default.Schedule, localTime, null))
        details?.pronouns?.takeIf(String::isNotBlank)?.let { add(IdentityItem(Icons.Default.Check, it, null)) }
    }
    val blog = profile?.blog?.takeIf(String::isNotBlank)
    val orcid = details?.orcid

    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items.forEach { item -> IdentityChip(item) }
            }
            blog?.let { value ->
                ProfileLinkRow(
                    label = value,
                    onClick = { onOpenUrl(value.asHttpsUrl()) }
                )
            }
            orcid?.let { account ->
                ProfileLinkRow(
                    label = "ORCID · ${account.displayName}",
                    onClick = { onOpenUrl(account.url) }
                )
            }
        }
    }
}

private data class IdentityItem(val icon: ImageVector, val label: String, val url: String?)

@Composable
private fun IdentityChip(item: IdentityItem) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(item.icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(item.label, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun ProfileLinkRow(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primary.copy(alpha = .08f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(19.dp), tint = MaterialTheme.colorScheme.primary)
            Text(
                label,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ProfileRepositoryToolbar(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedFilter: ProfileRepositoryFilter,
    onFilterChange: (ProfileRepositoryFilter) -> Unit,
    shown: Int,
    total: Int,
    filterCounts: Map<ProfileRepositoryFilter, Int> = emptyMap()
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(RockRadius.md),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(
                    Icons.Default.Code,
                    contentDescription = null,
                    modifier = Modifier.padding(8.dp).size(20.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    tr("Repositories"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Showing $shown of $total repositories",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Text(
                    total.toString(),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = tr("Clear search"))
                    }
                }
            } else {
                null
            },
            placeholder = { Text(tr("Search repositories…")) },
            singleLine = true,
            shape = RoundedCornerShape(RockRadius.lg)
        )
        // FlowRow wraps every filter onto the screen instead of cutting the
        // last chip off at the edge, at any font scale.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ProfileRepositoryFilter.entries.forEach { filter ->
                val selected = selectedFilter == filter
                Surface(
                    onClick = { onFilterChange(filter) },
                    shape = RoundedCornerShape(50),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (selected) Icons.Default.Check else filter.icon(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(tr(filter.title), fontWeight = FontWeight.Bold)
                        filterCounts[filter]?.let { count ->
                            Text(
                                count.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = .85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun ProfileRepositoryFilter.icon(): ImageVector = when (this) {
    ProfileRepositoryFilter.All -> Icons.Default.Code
    ProfileRepositoryFilter.Sources -> Icons.Default.Code
    ProfileRepositoryFilter.Forks -> Icons.Default.ForkRight
    ProfileRepositoryFilter.Apps -> Icons.Default.InstallMobile
}

@Composable
internal fun ProfileRepositoryCard(repository: GitHubRepositoryModel, onClick: () -> Unit) {
    GlassCard(onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (repository.owner.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = repository.owner.avatarUrl,
                        contentDescription = "${repository.owner.login} profile picture",
                        modifier = Modifier.size(46.dp).clip(RoundedCornerShape(RockRadius.md))
                    )
                } else {
                    Surface(
                        modifier = Modifier.size(46.dp),
                        shape = RoundedCornerShape(RockRadius.md),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(22.dp))
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        repository.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        repository.fullName,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .65f),
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = "Open ${repository.name}",
                        modifier = Modifier.padding(6.dp).size(18.dp)
                    )
                }
            }

            val badges = buildList {
                if (repository.isInstallableProfileRepository()) add(tr("APP"))
                if (repository.private) add(tr("Private"))
                if (repository.fork) add(tr("Fork"))
                if (repository.isTemplate) add(tr("Template"))
                if (repository.archived) add(tr("Archived"))
            }
            if (badges.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    badges.forEach { badge ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = .10f),
                            contentColor = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                badge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Text(
                repository.description?.takeIf(String::isNotBlank)
                    ?: tr("No repository description."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )

            if (repository.topics.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repository.topics.take(3).forEach { topic -> RepositoryTag("#$topic") }
                    if (repository.topics.size > 3) {
                        RepositoryTag("+${repository.topics.size - 3}")
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repository.language?.takeIf(String::isNotBlank)?.let { language ->
                    RepositoryTag(language)
                }
                RepositoryTag("★ ${repository.stars}")
                RepositoryTag("Forks ${repository.forks}")
                if (repository.openIssues > 0) {
                    RepositoryTag("Issues ${repository.openIssues}")
                }
                profileRepositoryUpdatedLabel(repository.updatedAt)?.let { updated ->
                    RepositoryTag(updated)
                }
            }
        }
    }
}

/** Real last-updated date from the API timestamp, in Indian time; null when absent/unparseable. */
internal fun profileRepositoryUpdatedLabel(updatedAt: String): String? {
    if (updatedAt.isBlank()) return null
    return runCatching {
        val parsed = ZonedDateTime.parse(updatedAt)
            .withZoneSameInstant(java.time.ZoneId.of("Asia/Kolkata"))
        "Updated " + parsed.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
    }.getOrNull()
}

@Composable
private fun RepositoryTag(label: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
internal fun ProfilePersonCard(person: GitHubUser, onClick: () -> Unit) {
    GlassCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
                .clickable { onClick() }
                .semantics { contentDescription = "Open ${person.login} profile" }
        ) {
            AsyncImage(
                model = person.avatarUrl,
                contentDescription = "${person.login} profile picture",
                modifier = Modifier.size(58.dp).clip(RoundedCornerShape(RockRadius.lg))
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(person.name ?: person.login, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("@${person.login}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                person.bio?.takeIf(String::isNotBlank)?.let {
                    Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Icon(
                RockIcon.ChevronRight.vector(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun String.asHttpsUrl(): String = if (startsWith("https://", ignoreCase = true)) this else "https://$this"