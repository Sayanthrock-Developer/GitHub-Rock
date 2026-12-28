package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.GitHubNotification
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.data.repository.GitHubNotificationsRepository
import com.sayanthrock.githubrock.data.repository.NotificationsAuthException
import com.sayanthrock.githubrock.data.auth.classifyGitHubAuthError
import com.sayanthrock.githubrock.data.settings.AppPreferences
import com.sayanthrock.githubrock.notifications.GitHubNotificationManager
import com.sayanthrock.githubrock.notifications.NotificationSyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface NotificationsFilter { data object All : NotificationsFilter; data object Unread : NotificationsFilter }

data class GitHubNotificationsState(
    val items: List<GitHubNotification> = emptyList(),
    val filter: NotificationsFilter = NotificationsFilter.All,
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = true,
    val actionError: String? = null
) {
    val visibleItems get() = if (filter is NotificationsFilter.Unread) items.filter { it.unread } else items
    val unreadCount get() = items.count { it.unread }
}

@HiltViewModel
class GitHubNotificationsViewModel @Inject constructor(private val repository: GitHubNotificationsRepository) : ViewModel() {
    private val _state = MutableStateFlow(GitHubNotificationsState())
    val state: StateFlow<GitHubNotificationsState> = _state.asStateFlow()
    private var page = 0
    private var loadJob: Job? = null
    private var markingAllRead = false

    init { refresh() }

    fun refresh() {
        loadJob?.cancel()
        page = 0
        _state.update { it.copy(loading = true, loadingMore = false, error = null, actionError = null, hasMore = true) }
        loadJob = viewModelScope.launch {
            try {
                val result = repository.load(1)
                page = 1
                _state.update { it.copy(items = result, loading = false, hasMore = result.size >= PAGE_SIZE) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _state.update { state -> state.copy(loading = false, error = message(error)) }
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.loading || current.loadingMore || !current.hasMore) return
        _state.update { it.copy(loadingMore = true, error = null) }
        loadJob = viewModelScope.launch {
            val next = page + 1
            try {
                val result = repository.load(next)
                page = next
                _state.update { it.copy(items = (it.items + result).distinctBy { item -> item.id }, loadingMore = false, hasMore = result.size >= PAGE_SIZE) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _state.update { state -> state.copy(loadingMore = false, error = message(error)) }
            }
        }
    }

    fun setFilter(filter: NotificationsFilter) { _state.update { it.copy(filter = filter) } }

    fun markRead(id: String) {
        if (_state.value.items.none { it.id == id && it.unread }) return
        viewModelScope.launch {
            runCatching { repository.markRead(id) }
                .onSuccess { ok -> if (ok) _state.update { s -> s.copy(items = s.items.map { if (it.id == id) it.copy(unread = false) else it }, actionError = null) } else _state.update { it.copy(actionError = "GitHub could not mark this notification as read.") } }
                .onFailure { error -> _state.update { state -> state.copy(actionError = message(error)) } }
        }
    }

    fun markAllRead() {
        // Guard against double taps sending duplicate PUT /notifications,
        // and clear any stale action error once GitHub confirms.
        if (_state.value.unreadCount == 0 || markingAllRead) return
        markingAllRead = true
        viewModelScope.launch {
            try {
                runCatching { repository.markAllRead(_state.value.items.mapNotNull { it.updatedAt }.maxOrNull()) }
                    .onSuccess { ok -> if (ok) _state.update { s -> s.copy(items = s.items.map { it.copy(unread = false) }, actionError = null) } else _state.update { it.copy(actionError = "GitHub could not mark notifications as read.") } }
                    .onFailure { error -> _state.update { state -> state.copy(actionError = message(error)) } }
            } finally {
                markingAllRead = false
            }
        }
    }

    private fun message(error: Throwable) = when (error) {
        is NotificationsAuthException -> "Sign in to a GitHub account to see notifications."
        // A GitHub App user token (ghu_) has no notifications permission;
        // say so honestly instead of claiming the user is signed out.
        is retrofit2.HttpException -> classifyGitHubAuthError(
            error, accessToken = repository.currentAccessToken(), notificationsEndpoint = true
        ).message
        else -> "Unable to reach GitHub. Check your connection and try again."
    }

    private companion object {
        const val PAGE_SIZE = 50
    }
}

enum class SubscriptionSort { LeastRecent, MostRecent }

data class ManageNotificationsState(
    val subscriptions: List<GitHubNotification> = emptyList(),
    val watched: List<GitHubRepositoryModel> = emptyList(),
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val error: String? = null,
    val reasonFilter: String? = null,
    val repositoryFilter: String? = null,
    val sort: SubscriptionSort = SubscriptionSort.LeastRecent
) {
    val repositories get() = subscriptions.map { it.repository.fullName }.distinct().sorted()
    val visibleSubscriptions get() = subscriptions
        .filter { reasonFilter == null || it.reason == reasonFilter }
        .filter { repositoryFilter == null || it.repository.fullName == repositoryFilter }
        .sortedWith(if (sort == SubscriptionSort.LeastRecent) compareBy { it.updatedAt } else compareByDescending { it.updatedAt })
}

@HiltViewModel
class ManageNotificationsViewModel @Inject constructor(private val repository: GitHubNotificationsRepository) : ViewModel() {
    private val _state = MutableStateFlow(ManageNotificationsState())
    val state: StateFlow<ManageNotificationsState> = _state.asStateFlow()

    fun load(force: Boolean = false) {
        if (_state.value.loading || (_state.value.loaded && !force)) return
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val subs = repository.loadSubscriptions()
                val watched = repository.loadWatched()
                _state.update { it.copy(subscriptions = subs, watched = watched, loading = false, loaded = true) }
            } catch (error: CancellationException) { throw error }
            catch (error: Throwable) { _state.update { it.copy(loading = false, error = manageMessage(error)) } }
        }
    }
    fun setReason(value: String?) { _state.update { it.copy(reasonFilter = value) } }
    fun setRepository(value: String?) { _state.update { it.copy(repositoryFilter = value) } }
    fun setSort(value: SubscriptionSort) { _state.update { it.copy(sort = value) } }

    fun unsubscribe(item: GitHubNotification) = act {
        if (item.reason == "manual") repository.unsubscribeThread(item.id)
        else repository.unwatch(item.repository.owner.login, item.repository.name)
    }
    fun unwatch(repo: GitHubRepositoryModel) = act { repository.unwatch(repo.owner.login, repo.name) }
    fun setWatchMode(repo: GitHubRepositoryModel, ignore: Boolean) = act { repository.setWatchMode(repo.owner.login, repo.name, ignore) }

    private fun act(block: suspend () -> Boolean) {
        viewModelScope.launch {
            try {
                if (block()) load(force = true)
                else _state.update { it.copy(error = "GitHub could not update that subscription.") }
            } catch (error: CancellationException) { throw error }
            catch (error: Throwable) { _state.update { it.copy(error = manageMessage(error)) } }
        }
    }
    private fun manageMessage(error: Throwable) = when (error) {
        is NotificationsAuthException -> "Sign in to a GitHub account to manage subscriptions. Guests cannot use this."
        is retrofit2.HttpException -> classifyGitHubAuthError(
            error, accessToken = repository.currentAccessToken(), notificationsEndpoint = true
        ).message
        else -> "Unable to reach GitHub. Check your connection and try again."
    }
}

/** Settings > Notifications toggle for system notifications. */
@HiltViewModel
class NotificationSettingsViewModel @Inject constructor(
    private val preferences: AppPreferences,
    private val scheduler: NotificationSyncScheduler,
    private val systemNotifications: GitHubNotificationManager
) : ViewModel() {
    private val _enabled = MutableStateFlow(true)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    init {
        viewModelScope.launch { preferences.notificationsEnabled.collect { _enabled.value = it } }
    }

    fun setEnabled(value: Boolean) {
        _enabled.value = value
        viewModelScope.launch {
            preferences.setNotificationsEnabled(value)
            if (value) {
                systemNotifications.createChannel()
                scheduler.ensureScheduled()
                scheduler.syncNow()
            } else {
                scheduler.cancel()
                systemNotifications.cancelAllGitHub()
            }
        }
    }
}
