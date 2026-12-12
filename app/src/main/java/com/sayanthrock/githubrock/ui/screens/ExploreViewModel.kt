package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val repository: GitHubRepository,
) : ViewModel() {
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
    )

    enum class ExploreMode(val title: String, val description: String) {
        Trending("Trending", "Repositories gaining attention"),
        Popular("Popular", "Highly starred projects"),
        New("Recently created", "Fresh projects worth discovering"),
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()
    private var loadJob: Job? = null
    private var generation = 0L
    private var loadMoreRetryAfterMillis = 0L

    init {
        load()
        // Automatic checking: trending changes through the day, so re-check
        // every minute while Explore is open.
        viewModelScope.launch {
            while (true) {
                delay(60_000)
                if (!_state.value.loading && !_state.value.loadingMore) load(refresh = true)
            }
        }
    }

    fun setCleanResults(hideArchived: Boolean = _state.value.hideArchived, hideForks: Boolean = _state.value.hideForks) {
        if (hideArchived == _state.value.hideArchived && hideForks == _state.value.hideForks) return
        _state.update { it.copy(hideArchived = hideArchived, hideForks = hideForks) }
        load()
    }

    private fun optionsFor(mode: ExploreMode, query: String, page: Int): RepositorySearchOptions {
        val type = if (_state.value.hideForks) RepositoryTypeFilter.Sources else RepositoryTypeFilter.All
        val hideArchived = _state.value.hideArchived
        return when (mode) {
        // Trending is daily: highly starred and pushed in the last day, so the
        // list keeps changing instead of showing the same all-time chart.
        ExploreMode.Trending -> RepositorySearchOptions(
            query = query.ifBlank { "stars:>1000 pushed:>${LocalDate.now().minusDays(1)}" },
            sort = RepositorySort.Stars, type = type, hideArchived = hideArchived, page = page, perPage = PAGE_SIZE
        )
        ExploreMode.Popular -> RepositorySearchOptions(query = query.ifBlank { "stars:>500" }, sort = RepositorySort.Stars, type = type, hideArchived = hideArchived, page = page, perPage = PAGE_SIZE)
        ExploreMode.New -> RepositorySearchOptions(query = query.ifBlank { "created:>${LocalDate.now().minusDays(30)}" }, sort = RepositorySort.Updated, type = type, hideArchived = hideArchived, page = page, perPage = PAGE_SIZE)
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
