package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.RepositorySearchOptions
import com.sayanthrock.githubrock.core.model.RepositorySort
import com.sayanthrock.githubrock.data.repository.GitHubRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
    )

    enum class ExploreMode(val title: String, val description: String) {
        Trending("Trending", "Repositories gaining attention"),
        Popular("Popular", "Highly starred projects"),
        New("Recently created", "Fresh projects worth discovering"),
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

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

    private fun optionsFor(mode: ExploreMode, query: String, page: Int): RepositorySearchOptions = when (mode) {
        // Trending is daily: highly starred and pushed in the last day, so the
        // list keeps changing instead of showing the same all-time chart.
        ExploreMode.Trending -> RepositorySearchOptions(
            query = query.ifBlank { "stars:>1000 pushed:>${LocalDate.now().minusDays(1)}" },
            sort = RepositorySort.Stars, page = page, perPage = PAGE_SIZE
        )
        ExploreMode.Popular -> RepositorySearchOptions(query = query.ifBlank { "stars:>500" }, sort = RepositorySort.Stars, page = page, perPage = PAGE_SIZE)
        ExploreMode.New -> RepositorySearchOptions(query = query.ifBlank { "created:>${LocalDate.now().minusDays(30)}" }, sort = RepositorySort.Updated, page = page, perPage = PAGE_SIZE)
    }

    fun load(mode: ExploreMode = _state.value.mode, query: String = _state.value.query, refresh: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(mode = mode, query = query, loading = !refresh, refreshing = refresh, error = null, page = 1, endReached = false) }
            runCatching { repository.publicRepositories(optionsFor(mode, query, 1)) }
                .onSuccess { repos -> _state.update { it.copy(repositories = repos, loading = false, refreshing = false, endReached = repos.size < PAGE_SIZE, lastUpdated = LocalTime.now().format(TIME_FORMAT)) } }
                .onFailure { error -> _state.update { it.copy(loading = false, refreshing = false, error = error.message ?: "Unable to load GitHub discovery.") } }
        }
    }

    /** Unlimited scrolling: fetch the next page and append new repositories. */
    fun loadMore() {
        val current = _state.value
        if (current.loading || current.loadingMore || current.endReached || current.repositories.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(loadingMore = true) }
            val nextPage = current.page + 1
            runCatching { repository.publicRepositories(optionsFor(current.mode, current.query, nextPage)) }
                .onSuccess { repos ->
                    _state.update { state ->
                        val merged = (state.repositories + repos).distinctBy { it.id }
                        state.copy(repositories = merged, page = nextPage, loadingMore = false, endReached = repos.size < PAGE_SIZE || merged.size == state.repositories.size)
                    }
                }
                .onFailure { _state.update { it.copy(loadingMore = false, endReached = true) } }
        }
    }

    private companion object {
        const val PAGE_SIZE = 30
        val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }

    fun search(query: String) = load(_state.value.mode, query)
    fun refresh() = load(refresh = true)
    fun clearError() = _state.update { it.copy(error = null) }
}
