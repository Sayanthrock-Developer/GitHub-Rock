package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.data.repository.RecentRepositoriesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Persisted recently viewed repositories. This includes public repositories that
 * are opened from Explore/search even when they are not part of the signed-in
 * account's repository list.
 */
@HiltViewModel
class RecentRepositoriesViewModel @Inject constructor(
    repository: RecentRepositoriesRepository
) : ViewModel() {
    // A Room open/migration failure on an upgrade-in-place phone must
    // degrade to "no recents", never crash the post-login UI: this flow
    // is first collected only after login, so an uncaught throw here
    // looks exactly like "setup works, everything after login closes".
    val repositories: StateFlow<List<GitHubRepositoryModel>> = repository
        .observeRecent(MAX_RECENT)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private companion object {
        const val MAX_RECENT = 10
    }
}
