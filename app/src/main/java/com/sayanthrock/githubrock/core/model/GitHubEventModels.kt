package com.sayanthrock.githubrock.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One item from GitHub's received-events (activity feed) API. */
@Serializable
data class GitHubEvent(
    val id: String = "",
    val type: String = "",
    val actor: Owner = Owner(""),
    val repo: EventRepository = EventRepository(),
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class EventRepository(
    val id: Long = 0,
    val name: String = "",
)
