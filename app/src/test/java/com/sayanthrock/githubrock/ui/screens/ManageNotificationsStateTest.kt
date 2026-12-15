package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.model.GitHubNotification
import com.sayanthrock.githubrock.core.model.GitHubNotificationOwner
import com.sayanthrock.githubrock.core.model.GitHubNotificationRepository
import com.sayanthrock.githubrock.core.model.GitHubNotificationSubject
import org.junit.Assert.assertEquals
import org.junit.Test

class ManageNotificationsStateTest {
    private fun item(id: String, reason: String, repo: String, updated: String) = GitHubNotification(
        id = id, unread = true, reason = reason, updatedAt = updated,
        subject = GitHubNotificationSubject("T$id", null, null, "Issue"),
        repository = GitHubNotificationRepository(1, repo.substringAfter('/'), repo, GitHubNotificationOwner(repo.substringBefore('/')))
    )

    @Test fun leastRecentFirstAndFilters() {
        val state = ManageNotificationsState(subscriptions = listOf(
            item("2", "manual", "a/one", "2026-12-02T00:00:00Z"),
            item("1", "subscribed", "a/two", "2026-12-01T00:00:00Z")
        ))
        assertEquals(listOf("1", "2"), state.visibleSubscriptions.map { it.id })
        assertEquals(listOf("2"), state.copy(reasonFilter = "manual").visibleSubscriptions.map { it.id })
        assertEquals(listOf("1"), state.copy(repositoryFilter = "a/two").visibleSubscriptions.map { it.id })
        assertEquals(listOf("2", "1"), state.copy(sort = SubscriptionSort.MostRecent).visibleSubscriptions.map { it.id })
    }
}
