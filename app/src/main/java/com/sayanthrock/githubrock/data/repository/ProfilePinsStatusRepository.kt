package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.model.GitHubPinnedRepository
import com.sayanthrock.githubrock.core.model.GitHubUserStatus
import com.sayanthrock.githubrock.core.network.GitHubGraphQlApi
import com.sayanthrock.githubrock.core.network.GraphQlRequest
import com.sayanthrock.githubrock.core.security.TokenStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Real GitHub profile status and pinned-repository operations.
 *
 * Status uses the public GraphQL `changeUserStatus` mutation (needs a
 * sign-in whose token can write the user profile, e.g. the classic OAuth
 * `user` scope GitHub Rock already requests; GitHub App / fine-grained
 * tokens may be refused by GitHub and that refusal is surfaced as-is).
 *
 * Pinned repositories are read through `pinnedItems` / `pinnableItems`.
 * Saving tries the GraphQL pinned-items update with the exact ordered
 * node IDs the user chose; if GitHub's API refuses it for this account or
 * token, the GitHub error is thrown unchanged so the UI can show it and
 * offer opening the GitHub profile instead. Nothing is faked locally.
 */
@Singleton
class ProfilePinsStatusRepository @Inject constructor(
    private val graphQlApi: GitHubGraphQlApi,
    private val tokenStore: TokenStore
) {
    suspend fun pinnableRepositories(login: String): List<GitHubPinnedRepository> =
        withContext(Dispatchers.IO) {
            requireSignedIn()
            require(LOGIN_PATTERN.matches(login)) { "This GitHub login is not valid." }
            val query = """
                query PinnableRepositories {
                  user(login: "$login") {
                    pinnableItems(first: 100, types: REPOSITORY) {
                      nodes {
                        ... on Repository {
                          id name nameWithOwner description url isPrivate stargazerCount
                          primaryLanguage { name }
                        }
                      }
                    }
                  }
                }
            """.trimIndent()
            val response = graphQlApi.query(GraphQlRequest(query))
            check(response.errors.isEmpty()) {
                response.errors.firstOrNull()?.message
                    ?: "GitHub could not load repositories you can pin."
            }
            val user = response.data?.get("user") as? JsonObject
                ?: throw IllegalStateException("GitHub did not return this profile.")
            GitHubProfileDetailsParser.parsePinnedRepositories(
                user["pinnableItems"] as? JsonObject
            )
        }

    /** Saves the exact ordered pinned set (max 6). Returns GitHub's resulting pins. */
    suspend fun updatePinnedRepositories(
        orderedNodeIds: List<String>
    ): List<GitHubPinnedRepository> = withContext(Dispatchers.IO) {
        requireSignedIn()
        val ids = orderedNodeIds.distinct()
        require(ids.size <= MAX_PINNED) { "GitHub allows at most $MAX_PINNED pinned repositories." }
        require(ids.all { NODE_ID_PATTERN.matches(it) }) {
            "One of the selected repositories has an invalid GitHub ID. Refresh and try again."
        }
        val response = graphQlApi.query(GraphQlRequest(buildUpdatePinnedItemsMutation(ids)))
        check(response.errors.isEmpty()) {
            val detail = response.errors.firstOrNull()?.message.orEmpty()
            "GitHub did not allow changing pinned repositories from this sign-in" +
                (if (detail.isBlank()) "." else ": $detail") +
                " Your pins were not changed. You can edit them on your GitHub profile page."
        }
        val payload = response.data?.get("updatePinnedItems") as? JsonObject
            ?: throw IllegalStateException(
                "GitHub did not confirm the pinned change. Refresh your profile to check."
            )
        GitHubProfileDetailsParser.parsePinnedRepositories(
            payload["pinnedItems"] as? JsonObject
        )
    }

    suspend fun changeStatus(
        emoji: String?,
        message: String?,
        limitedAvailability: Boolean
    ): GitHubUserStatus? = withContext(Dispatchers.IO) {
        requireSignedIn()
        val cleanEmoji = emoji?.trim()?.takeIf(String::isNotBlank)?.take(MAX_EMOJI_LENGTH)
        val cleanMessage = message?.trim()?.takeIf(String::isNotBlank)?.take(MAX_MESSAGE_LENGTH)
        val response = graphQlApi.query(
            GraphQlRequest(buildChangeUserStatusMutation(cleanEmoji, cleanMessage, limitedAvailability))
        )
        check(response.errors.isEmpty()) {
            val detail = response.errors.firstOrNull()?.message.orEmpty()
            "GitHub did not allow changing your status from this sign-in" +
                (if (detail.isBlank()) "." else ": $detail") +
                " Sign in again and approve profile access, then retry."
        }
        val payload = response.data?.get("changeUserStatus") as? JsonObject
        val status = payload?.get("status") as? JsonObject ?: return@withContext null
        GitHubUserStatus(
            emoji = status.stringValue("emoji")?.takeIf(String::isNotBlank),
            message = status.stringValue("message")?.takeIf(String::isNotBlank),
            limitedAvailability =
                status["indicatesLimitedAvailability"]?.jsonPrimitive?.booleanOrNull == true,
            expiresAt = status.stringValue("expiresAt")?.takeIf(String::isNotBlank)
        )
    }

    /** Clears the status by sending an empty changeUserStatus input, as GitHub expects. */
    suspend fun clearStatus(): GitHubUserStatus? = changeStatus(null, null, false)

    private fun requireSignedIn() {
        check(!tokenStore.read()?.accessToken.isNullOrBlank()) {
            "Sign in to GitHub to change your profile status and pinned repositories."
        }
    }

    private fun JsonObject.stringValue(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull

    companion object {
        const val MAX_PINNED = 6
        const val MAX_MESSAGE_LENGTH = 80
        const val MAX_EMOJI_LENGTH = 32
        private val LOGIN_PATTERN = Regex("[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?")
        private val NODE_ID_PATTERN = Regex("[A-Za-z0-9_\\-=]{4,128}")
    }
}

internal fun escapeGraphQlString(value: String): String = buildString {
    value.forEach { char ->
        when (char) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (char.code < 0x20) append("\\u%04x".format(char.code)) else append(char)
        }
    }
}

internal fun buildChangeUserStatusMutation(
    emoji: String?,
    message: String?,
    limitedAvailability: Boolean
): String {
    val fields = buildList {
        emoji?.let { add("emoji: \"${escapeGraphQlString(it)}\"") }
        message?.let { add("message: \"${escapeGraphQlString(it)}\"") }
        add("limitedAvailability: $limitedAvailability")
    }
    return "mutation { changeUserStatus(input: {${fields.joinToString(", ")}}) " +
        "{ status { emoji message indicatesLimitedAvailability expiresAt } } }"
}

internal fun buildUpdatePinnedItemsMutation(orderedNodeIds: List<String>): String {
    val ids = orderedNodeIds.joinToString(", ") { "\"${escapeGraphQlString(it)}\"" }
    return "mutation { updatePinnedItems(input: {itemIds: [$ids]}) { pinnedItems(first: 6, types: REPOSITORY) " +
        "{ nodes { ... on Repository { id name nameWithOwner description url isPrivate stargazerCount " +
        "primaryLanguage { name } } } } } }"
}
