package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.model.GitHubNotification
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.core.security.TokenStore
import com.sayanthrock.githubrock.notifications.GitHubNotificationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Notifications belong to the signed-in account; guests have none. */
class NotificationsAuthException : IllegalStateException("GitHub authentication is required to load notifications.")

@Singleton
class GitHubNotificationsRepository @Inject constructor(
    private val githubApi: GitHubRestApi,
    private val tokenStore: TokenStore,
    private val systemNotifications: GitHubNotificationManager
) {
    private fun requireSession() {
        if (tokenStore.guestMode() || tokenStore.read()?.accessToken.isNullOrBlank()) {
            throw NotificationsAuthException()
        }
    }

    suspend fun load(page: Int, perPage: Int = 50): List<GitHubNotification> =
        withContext(Dispatchers.IO) { requireSession(); githubApi.notifications(page = page, perPage = perPage) }

    suspend fun loadUnread(perPage: Int = 50): List<GitHubNotification> =
        withContext(Dispatchers.IO) { requireSession(); githubApi.notifications(all = false, page = 1, perPage = perPage) }

    suspend fun unreadCount(): Int = loadUnread().count { it.unread }

    suspend fun markRead(id: String): Boolean = withContext(Dispatchers.IO) {
        requireSession()
        githubApi.markNotificationRead(id).isSuccessful.also { ok ->
            if (ok) systemNotifications.cancel(id)
        }
    }

    fun clearSystemNotifications() = systemNotifications.cancelAllGitHub()

    suspend fun markAllRead(): Boolean = withContext(Dispatchers.IO) {
        requireSession()
        githubApi.markNotificationsRead().isSuccessful.also { ok ->
            if (ok) systemNotifications.cancelAllGitHub()
        }
    }
}
