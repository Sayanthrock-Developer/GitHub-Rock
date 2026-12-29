package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.settings.safeGetBoolean
import com.sayanthrock.githubrock.core.settings.safeGetString
import com.sayanthrock.githubrock.core.settings.safeGetStringSet

import android.content.Context
import androidx.lifecycle.ViewModel
import com.sayanthrock.githubrock.core.model.GitHubEvent
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.RepositorySearchOptions
import com.sayanthrock.githubrock.core.model.RepositoryPaging
import com.sayanthrock.githubrock.core.model.RepositorySort
import com.sayanthrock.githubrock.core.model.RepositoryTypeFilter
import com.sayanthrock.githubrock.data.repository.GitHubRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@HiltViewModel
class ExploreViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val repository: GitHubRepository,
) : ViewModel() {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    data class State(
        val repositories: List<GitHubRepositoryModel> = emptyList(),
        val query: String = "",
        val loading: Boolean = false,
        val refreshing: Boolean = false,
        val error: String? = null,
        val mode: ExploreMode = ExploreMode.Trending,
        val page: Int = 1,
        val loadingMore: Boolean = false,
        val endReached: Boolean = false,
        val lastUpdated: String? = null,
        /** Clean results: archived/disabled repositories hidden by default. */
        val hideArchived: Boolean = true,
        val hideForks: Boolean = false,
        val period: TrendingPeriod = TrendingPeriod.Today,
        val language: String? = null,
        /** Best-effort English descriptions filter (no search qualifier). */
        val englishOnly: Boolean = false,
        val activityFilters: Set<ActivityFilter> = ActivityFilter.entries.toSet(),
        val activity: List<GitHubEvent> = emptyList(),
        val activityLoaded: Boolean = false,
        val starredIds: Set<Long> = emptySet(),
        val starringIds: Set<Long> = emptySet(),
        val contributorCounts: Map<Long, Int> = emptyMap(),
        val starMessage: String? = null,
    ) {
        val visibleActivity: List<GitHubEvent>
            get() = activity.filter { activityMatches(it.type, activityFilters) }
    }

    enum class ExploreMode(val title: String, val description: String) {
        Trending("Trending", "Repositories gaining attention"),
        Popular("Popular", "Highly starred projects"),
        New("Recently created", "Fresh projects worth discovering"),
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()
    private var loadJob: Job? = null
    private var pollJob: Job? = null
    private var generation = 0L
    private var loadMoreRetryAfterMillis = 0L

    init {
        _state.update {
            it.copy(
                period = runCatching {
                    TrendingPeriod.valueOf(prefs.safeGetString(KEY_PERIOD, null) ?: "")
                }.getOrDefault(TrendingPeriod.Today),
                language = prefs.safeGetString(KEY_LANGUAGE, null)?.takeIf(String::isNotBlank),
                englishOnly = prefs.safeGetBoolean(KEY_ENGLISH, false),
                hideArchived = prefs.safeGetBoolean(KEY_HIDE_ARCHIVED, true),
                hideForks = prefs.safeGetBoolean(KEY_HIDE_FORKS, false),
                activityFilters = prefs.safeGetStringSet(KEY_ACTIVITY, null)
                    ?.mapNotNull { name -> ActivityFilter.entries.firstOrNull { f -> f.name == name } }
                    ?.toSet() ?: ActivityFilter.entries.toSet(),
            )
        }
        load()
        loadActivity()
    }

    /** Re-checks trending every minute only while ExploreScreen is active in the foreground. */
    fun setActive(active: Boolean) {
        if (active) {
            if (pollJob?.isActive == true) return
            pollJob = viewModelScope.launch {
                while (true) {
                    delay(60_000)
                    if (!_state.value.loading && !_state.value.loadingMore) load(refresh = true)
                }
            }
        } else {
            pollJob?.cancel()
            pollJob = null
        }
    }

    fun setCleanResults(hideArchived: Boolean = _state.value.hideArchived, hideForks: Boolean = _state.value.hideForks) {
        if (hideArchived == _state.value.hideArchived && hideForks == _state.value.hideForks) return
        prefs.edit().putBoolean(KEY_HIDE_ARCHIVED, hideArchived).putBoolean(KEY_HIDE_FORKS, hideForks).apply()
        _state.update { it.copy(hideArchived = hideArchived, hideForks = hideForks) }
        load()
    }

    private fun optionsFor(mode: ExploreMode, query: String, page: Int): RepositorySearchOptions {
        val type = if (_state.value.hideForks) RepositoryTypeFilter.Sources else RepositoryTypeFilter.All
        return RepositorySearchOptions(
            query = exploreQuery(mode, query, _state.value.period),
            language = _state.value.language,
            sort = if (mode == ExploreMode.New) RepositorySort.Updated else RepositorySort.Stars,
            type = type, hideArchived = _state.value.hideArchived, page = page, perPage = PAGE_SIZE
        )
    }

    fun setPeriod(period: TrendingPeriod) {
        if (period == _state.value.period) return
        prefs.edit().putString(KEY_PERIOD, period.name).apply()
        _state.update { it.copy(period = period) }
        load()
    }

    fun setLanguage(language: String?) {
        if (language == _state.value.language) return
        prefs.edit().putString(KEY_LANGUAGE, language).apply()
        _state.update { it.copy(language = language) }
        load()
    }

    fun setEnglishOnly(englishOnly: Boolean) {
        prefs.edit().putBoolean(KEY_ENGLISH, englishOnly).apply()
        _state.update { it.copy(englishOnly = englishOnly) }
    }

    /** Saved from the Filter Activity sheet; persisted across restarts. */
    fun saveActivityFilters(filters: Set<ActivityFilter>) {
        prefs.edit().putStringSet(KEY_ACTIVITY, filters.map { it.name }.toSet()).apply()
        _state.update { it.copy(activityFilters = filters) }
    }

    fun clearAllFilters() {
        prefs.edit()
            .putString(KEY_PERIOD, TrendingPeriod.Today.name)
            .remove(KEY_LANGUAGE)
            .putBoolean(KEY_ENGLISH, false)
            .putBoolean(KEY_HIDE_ARCHIVED, false)
            .putBoolean(KEY_HIDE_FORKS, false)
            .apply()
        _state.update {
            it.copy(
                period = TrendingPeriod.Today, language = null, englishOnly = false,
                hideArchived = false, hideForks = false,
            )
        }
        load()
    }

    private fun loadActivity() {
        viewModelScope.launch {
            val events = repository.activityFeed()
            _state.update { it.copy(activity = events, activityLoaded = true) }
        }
    }

    /** Star/unstar for real; guest or failure shows a clear message. */
    fun toggleStar(repositoryModel: GitHubRepositoryModel) {
        if (repositoryModel.id in _state.value.starringIds) return
        val currentlyStarred = repositoryModel.id in _state.value.starredIds
        _state.update { it.copy(starringIds = it.starringIds + repositoryModel.id, starMessage = null) }
        viewModelScope.launch {
            // If we have never checked, ask GitHub first so the toggle is real.
            val known = if (currentlyStarred) true
                else repository.isRepositoryStarred(repositoryModel.owner.login, repositoryModel.name)
            val target = !(known ?: false)
            val ok = repository.setRepositoryStarred(repositoryModel.owner.login, repositoryModel.name, target)
            _state.update { state ->
                state.copy(
                    starringIds = state.starringIds - repositoryModel.id,
                    starredIds = when {
                        ok && target -> state.starredIds + repositoryModel.id
                        ok -> state.starredIds - repositoryModel.id
                        else -> state.starredIds
                    },
                    starMessage = when {
                        ok && target -> "Starred ${repositoryModel.fullName}"
                        ok -> "Unstarred ${repositoryModel.fullName}"
                        else -> "Could not star — sign in to GitHub and check your connection."
                    },
                )
            }
        }
    }

    fun clearStarMessage() = _state.update { it.copy(starMessage = null) }

    /** Real contributor counts for the first cards, fetched concurrently and batched. */
    private fun loadContributorCounts(repositories: List<GitHubRepositoryModel>) {
        val missing = repositories.take(CONTRIBUTOR_CARD_LIMIT)
            .filter { it.id !in _state.value.contributorCounts }
        if (missing.isEmpty()) return
        viewModelScope.launch {
            val fetched = coroutineScope {
                missing.map { repo ->
                    async {
                        val count = runCatching {
                            repository.contributorCount(repo.owner.login, repo.name)
                        }.getOrNull()
                        if (count != null) repo.id to count else null
                    }
                }.awaitAll().filterNotNull().toMap()
            }
            if (fetched.isNotEmpty()) {
                _state.update { it.copy(contributorCounts = it.contributorCounts + fetched) }
            }
        }
    }

    fun load(mode: ExploreMode = _state.value.mode, query: String = _state.value.query, refresh: Boolean = false) {
        // Automatic refresh of the same list merges the fresh first page into
        // the pages already loaded, so scrolling is never thrown away.
        val sameList = refresh && mode == _state.value.mode && query == _state.value.query &&
            _state.value.repositories.isNotEmpty()
        generation++
        val requestGeneration = generation
        loadJob?.cancel()
        if (!sameList) loadMoreRetryAfterMillis = 0L
        loadJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    mode = mode, query = query,
                    loading = !refresh, refreshing = refresh, error = null,
                    page = if (sameList) it.page else 1,
                    loadingMore = false,
                    endReached = if (sameList) it.endReached else false
                )
            }
            try {
                val page = repository.publicRepositoriesPage(optionsFor(mode, query, 1))
                if (requestGeneration != generation) return@launch
                _state.update { state ->
                    state.copy(
                        repositories = if (sameList) RepositoryPaging.mergeRefresh(page.repositories, state.repositories) else page.repositories,
                        loading = false, refreshing = false,
                        endReached = if (sameList) state.endReached else !page.hasMore,
                        lastUpdated = LocalTime.now().format(TIME_FORMAT)
                    )
                }
                loadContributorCounts(_state.value.repositories)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (requestGeneration == generation) {
                    _state.update { it.copy(loading = false, refreshing = false, error = error.exploreMessage()) }
                }
            }
        }
    }

    /**
     * Automatic unlimited scrolling: fetch the next page and append new
     * repositories. A failed page never marks the end; it backs off
     * (longer when rate limited) and can be retried by scrolling again.
     */
    fun loadMore() {
        val current = _state.value
        if (current.loading || current.refreshing || current.loadingMore || current.endReached || current.repositories.isEmpty()) return
        if (System.currentTimeMillis() < loadMoreRetryAfterMillis) return
        val requestGeneration = generation
        val nextPage = current.page + 1
        _state.update { it.copy(loadingMore = true) }
        loadJob = viewModelScope.launch {
            try {
                val page = repository.publicRepositoriesPage(optionsFor(current.mode, current.query, nextPage))
                if (requestGeneration != generation) return@launch
                _state.update { state ->
                    state.copy(
                        repositories = RepositoryPaging.merge(state.repositories, page.repositories),
                        page = nextPage, loadingMore = false,
                        endReached = !page.hasMore
                    )
                }
                loadContributorCounts(_state.value.repositories)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (requestGeneration != generation) return@launch
                val rateLimited = error is retrofit2.HttpException && error.code() in setOf(403, 429)
                loadMoreRetryAfterMillis = System.currentTimeMillis() + if (rateLimited) 60_000L else 10_000L
                _state.update { it.copy(loadingMore = false, error = error.exploreMessage()) }
            }
        }
    }

    private companion object {
        const val PREFS_NAME = "explore_filters"
        const val KEY_PERIOD = "period"
        const val KEY_LANGUAGE = "language"
        const val KEY_ENGLISH = "english_only"
        const val KEY_HIDE_ARCHIVED = "hide_archived"
        const val KEY_HIDE_FORKS = "hide_forks"
        const val KEY_ACTIVITY = "activity_filters"
        const val CONTRIBUTOR_CARD_LIMIT = 10
        const val PAGE_SIZE = RepositoryPaging.PAGE_SIZE
        val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }

    fun search(query: String) = load(_state.value.mode, query)
    fun refresh() = load(refresh = true)
    fun clearError() = _state.update { it.copy(error = null) }
}


private fun Throwable.exploreMessage(): String = when (this) {
    is retrofit2.HttpException -> when (code()) {
        403, 429 -> "GitHub API rate limit reached. Automatic loading will retry shortly."
        in 500..599 -> "GitHub is temporarily unavailable. Please retry."
        else -> "GitHub request failed (HTTP ${code()})."
    }
    is java.io.IOException -> "Network unavailable. Check your connection and retry."
    else -> message ?: "Unable to load GitHub discovery."
}
