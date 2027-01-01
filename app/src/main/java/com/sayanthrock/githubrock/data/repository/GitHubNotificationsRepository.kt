package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.model.GitHubNotification
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.core.security.TokenStore
import com.sayanthrock.githubrock.data.auth.DeviceFlowAuthRepository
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
    private val systemNotifications: GitHubNotificationManager,
    private val authRepository: DeviceFlowAuthRepository
) {
    private suspend fun requireSession() {
        if (tokenStore.guestMode() || tokenStore.read()?.accessToken.isNullOrBlank()) {
            throw NotificationsAuthException()
        }
        // Expiring GitHub App user tokens last 8 hours; refresh before use
        // so background sync does not keep calling with a dead token.
        if (!authRepository.refreshIfNeeded()) throw NotificationsAuthException()
    }

    suspend fun load(page: Int, perPage: Int = 50): List<GitHubNotification> =
        withContext(Dispatchers.IO) { requireSession(); githubApi.notifications(page = page, perPage = perPage) }

    /**
     * Unread threads, paged instead of silently capped at the first page,
     * so the unread badge and the background summary count stay truthful
     * past 50 unread. Capped at [MAX_UNREAD_PAGES] pages (300 threads at
     * the default page size, matching the sync worker's seen-id cap);
     * beyond that the count is a floor, not an exact total.
     */
    suspend fun loadUnread(perPage: Int = 50): List<GitHubNotification> =
        withContext(Dispatchers.IO) {
            requireSession()
            val all = mutableListOf<GitHubNotification>()
            for (page in 1..MAX_UNREAD_PAGES) {
                val batch = githubApi.notifications(all = false, page = page, perPage = perPage)
                all += batch
                if (batch.size < perPage) break
            }
            all.distinctBy { it.id }
        }

    suspend fun unreadCount(): Int = loadUnread().count { it.unread }

    suspend fun markRead(id: String): Boolean = withContext(Dispatchers.IO) {
        requireSession()
        githubApi.markNotificationRead(id).isSuccessful.also { ok ->
            if (ok) systemNotifications.cancel(id)
        }
    }

    /** Mark as done removes the thread from the inbox (DELETE thread). */
    suspend fun markDone(id: String): Boolean = withContext(Dispatchers.IO) {
        requireSession()
        githubApi.markNotificationDone(id).isSuccessful.also { ok ->
            if (ok) systemNotifications.cancel(id)
        }
    }

    /**
     * Reply from a notification: posts a real comment on the issue or pull
     * request (the issues comments endpoint serves both). Only offered for
     * those subject types; other threads get no Reply action at all.
     */
    suspend fun replyToThread(owner: String, repo: String, number: Int, body: String): Boolean =
        withContext(Dispatchers.IO) {
            requireSession()
            if (body.isBlank()) return@withContext false
            runCatching { githubApi.addIssueComment(owner, repo, number, mapOf("body" to body)) }.isSuccess
        }

    fun currentAccessToken(): String? = tokenStore.read()?.accessToken

    fun clearSystemNotifications() = systemNotifications.cancelAllGitHub()

    /** Manual (reason=manual) and watched-repository (reason=subscribed) threads. */
    suspend fun loadSubscriptions(): List<GitHubNotification> = withContext(Dispatchers.IO) {
        requireSession()
        val all = mutableListOf<GitHubNotification>()
        for (page in 1..10) {
            val batch = githubApi.notifications(page = page, perPage = 50)
            all += batch
            if (batch.size < 50) break
        }
        all.distinctBy { it.id }.filter { it.reason == "manual" || it.reason == "subscribed" }
    }

    suspend fun unsubscribeThread(id: String): Boolean = withContext(Dispatchers.IO) {
        requireSession(); githubApi.unsubscribeNotificationThread(id).isSuccessful
    }

    suspend fun loadWatched(): List<GitHubRepositoryModel> = withContext(Dispatchers.IO) {
        requireSession()
        val all = mutableListOf<GitHubRepositoryModel>()
        for (page in 1..10) {
            val batch = githubApi.watchedRepositories(page = page)
            all += batch
            if (batch.size < 100) break
        }
        all.distinctBy { it.id }
    }

    suspend fun unwatch(owner: String, repo: String): Boolean = withContext(Dispatchers.IO) {
        requireSession(); githubApi.unwatchRepository(owner, repo).isSuccessful
    }

    /** Public API supports all-activity or ignore; custom event types are web-only. */
    suspend fun setWatchMode(owner: String, repo: String, ignore: Boolean): Boolean = withContext(Dispatchers.IO) {
        requireSession()
        runCatching {
            githubApi.watchRepository(owner, repo, JsonObject(mapOf(
                "subscribed" to JsonPrimitive(!ignore), "ignored" to JsonPrimitive(ignore)
            )))
        }.isSuccess
    }

    /**
     * Mark everything read up to [lastReadAt] (the newest thread the user
     * actually saw), so a notification arriving during the tap is not
     * silently marked read unseen. Null marks up to now.
     */
    suspend fun markAllRead(lastReadAt: String? = null): Boolean = withContext(Dispatchers.IO) {
        requireSession()
        val body = if (lastReadAt.isNullOrBlank()) JsonObject(emptyMap())
            else JsonObject(mapOf("last_read_at" to JsonPrimitive(lastReadAt)))
        githubApi.markNotificationsRead(body).isSuccessful.also { ok ->
            if (ok) systemNotifications.cancelAllGitHub()
        }
    }

    private companion object {
        const val MAX_UNREAD_PAGES = 6
    }
}
