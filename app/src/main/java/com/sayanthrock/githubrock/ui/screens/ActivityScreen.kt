package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.GitHubEvent
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.core.settings.safeGetStringSet
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.repository.GitHubRepository
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.RockEmptyStateCard
import com.sayanthrock.githubrock.ui.components.RockScreenHeroHeader
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import com.sayanthrock.githubrock.ui.icons.RockIcon
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ActivityViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val repository: GitHubRepository,
) : ViewModel() {
    data class State(
        val loading: Boolean = true,
        val refreshing: Boolean = false,
        /** Null when signed out or the feed could not be loaded. */
        val events: List<GitHubEvent>? = null,
        val filters: Set<ActivityFilter> = ActivityFilter.entries.toSet(),
    )

    private val prefs = context.getSharedPreferences("explore_filters", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(State(filters = loadFilters()))
    val state: StateFlow<State> = _state.asStateFlow()

    init { refresh() }

    private fun loadFilters(): Set<ActivityFilter> =
        prefs.safeGetStringSet("activity_filters", null)
            ?.mapNotNull { name -> ActivityFilter.entries.firstOrNull { it.name == name } }
            ?.toSet() ?: ActivityFilter.entries.toSet()

    fun refresh() {
        _state.update { it.copy(refreshing = !it.loading, filters = loadFilters()) }
        viewModelScope.launch {
            val events = repository.activityFeedOrNull()
            _state.update { it.copy(loading = false, refreshing = false, events = events) }
        }
    }

    /** Same saved Filter Activity choices as Explore. */
    fun saveFilters(filters: Set<ActivityFilter>) {
        prefs.edit().putStringSet("activity_filters", filters.map { it.name }.toSet()).apply()
        _state.update { it.copy(filters = filters) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(
    onBack: () -> Unit,
    onOpenRepo: (GitHubRepositoryModel) -> Unit,
    viewModel: ActivityViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showFilterSheet by remember { mutableStateOf(false) }

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = viewModel::refresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = StandardScreenPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                RockScreenHeroHeader(
                    title = tr("Activity"),
                    eyebrow = tr("HOME"),
                    subtitle = tr("Announcements, releases, stars and more from people you follow"),
                    onBack = onBack,
                )
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tr("Showing ${state.filters.size} of ${ActivityFilter.entries.size} activity types"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { showFilterSheet = true }) {
                        Icon(RockIcon.Tune.vector(), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Filter Activity"))
                    }
                }
            }

            when {
                state.loading -> item {
                    GlassCard {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppLoadingIndicator(Modifier.width(56.dp), compact = true)
                            Text(tr("Loading activity…"), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                state.events == null -> item {
                    RockEmptyStateCard(
                        icon = RockIcon.Announcement.vector(),
                        title = tr("Sign in to see activity"),
                        subtitle = tr("Activity comes from people you follow on GitHub. Guest mode has no activity feed."),
                        actionLabel = tr("Try again"),
                        onAction = viewModel::refresh,
                    )
                }
                state.filters.isEmpty() -> item {
                    RockEmptyStateCard(
                        icon = RockIcon.Tune.vector(),
                        title = tr("All activity types are off"),
                        subtitle = tr("Turn some on in Filter Activity and tap SAVE."),
                        actionLabel = tr("Filter Activity"),
                        onAction = { showFilterSheet = true },
                    )
                }
                else -> {
                    val events = state.events.orEmpty()
                    ActivityFilter.entries.filter { it in state.filters }.forEach { filter ->
                        val sectionEvents = events.filter { it.type in filter.eventTypes }
                        item(key = "header-${filter.name}") {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(shape = RoundedCornerShape(RockRadius.sm), color = MaterialTheme.colorScheme.primaryContainer) {
                                    Icon(
                                        activitySectionIcon(filter).vector(),
                                        contentDescription = null,
                                        modifier = Modifier.padding(8.dp).size(20.dp),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                Text(filter.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    sectionEvents.size.toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (sectionEvents.isEmpty()) {
                            item(key = "empty-${filter.name}") {
                                Text(
                                    tr("No ${filter.label.lowercase()} activity yet."),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            items(sectionEvents, key = { "${filter.name}-${it.id}" }) { event ->
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { event.toRepositoryModel()?.let(onOpenRepo) },
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            "${event.actor.login} ${activitySectionVerb(event.type)} ${event.repo.name}",
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            relativeRepositoryTime(event.createdAt),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }

    if (showFilterSheet) {
        var draft by remember(state.filters) { mutableStateOf(state.filters) }
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Filter Activity"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        viewModel.saveFilters(draft)
                        showFilterSheet = false
                    }) { Text(tr("SAVE"), fontWeight = FontWeight.Bold) }
                }
                ActivityFilter.entries.forEach { filter ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { draft = if (filter in draft) draft - filter else draft + filter }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(
                            checked = filter in draft,
                            onCheckedChange = { checked -> draft = if (checked) draft + filter else draft - filter },
                        )
                        Surface(shape = RoundedCornerShape(RockRadius.sm), color = MaterialTheme.colorScheme.primaryContainer) {
                            Icon(
                                activitySectionIcon(filter).vector(),
                                contentDescription = null,
                                modifier = Modifier.padding(8.dp).size(20.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Text(filter.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

private fun GitHubEvent.toRepositoryModel(): GitHubRepositoryModel? {
    val parts = repo.name.split("/", limit = 2)
    if (parts.size != 2 || parts.any(String::isBlank)) return null
    return GitHubRepositoryModel(
        id = repo.id,
        name = parts[1],
        fullName = repo.name,
        owner = Owner(parts[0]),
    )
}

private fun activitySectionIcon(filter: ActivityFilter): RockIcon = when (filter) {
    ActivityFilter.Announcements -> RockIcon.Announcement
    ActivityFilter.Releases -> RockIcon.Tag
    ActivityFilter.Stars -> RockIcon.Star
    ActivityFilter.Repositories -> RockIcon.Repositories
    ActivityFilter.Follows -> RockIcon.PersonAdd
    ActivityFilter.Recommendations -> RockIcon.AutoAwesome
}

private fun activitySectionVerb(eventType: String): String = when (eventType) {
    "ReleaseEvent" -> "released"
    "WatchEvent" -> "starred"
    "ForkEvent" -> "forked"
    "CreateEvent" -> "created"
    "PublicEvent" -> "made public"
    "MemberEvent" -> "added a member to"
    "FollowEvent" -> "followed"
    else -> "updated"
}
