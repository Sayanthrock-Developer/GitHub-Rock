package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.core.network.GitHubGraphQlApi
import com.sayanthrock.githubrock.core.network.GraphQlRequest
import com.sayanthrock.githubrock.core.security.TokenStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** One real GitHub star list (UserList) with the repositories GitHub returned. */
data class GitHubStarList(
    val id: String,
    val name: String,
    val description: String? = null,
    val isPrivate: Boolean = false,
    val totalCount: Int = 0,
    val repositories: List<GitHubRepositoryModel> = emptyList()
)

/**
 * Real GitHub star lists through the official GraphQL API:
 * `viewer.lists`, `createUserList`, `deleteUserList` and
 * `updateUserListsForItem`. Behaviour only; no other app's code is used.
 *
 * Honest limits: one page of up to [MAX_LISTS] lists and up to
 * [MAX_ITEMS_PER_LIST] repositories per list is loaded, and the UI says so
 * when GitHub reports more. Writing needs a sign-in GitHub accepts for user
 * lists (for example the classic OAuth `user` scope GitHub Rock requests);
 * GitHub App / fine-grained tokens may be refused, and that refusal is
 * surfaced unchanged instead of faking success locally.
 */
@Singleton
class StarListsRepository @Inject constructor(
    private val graphQlApi: GitHubGraphQlApi,
    private val tokenStore: TokenStore
) {
    suspend fun starLists(): List<GitHubStarList> = withContext(Dispatchers.IO) {
        requireSignedIn()
        val response = graphQlApi.query(GraphQlRequest(STAR_LISTS_QUERY))
        check(response.errors.isEmpty()) { friendlyStarListError(response.errors.firstOrNull()?.message, "load star lists") }
        val viewer = response.data?.get("viewer") as? JsonObject
            ?: throw IllegalStateException("GitHub did not return your star lists. Refresh and try again.")
        parseStarLists(viewer["lists"] as? JsonObject)
    }

    suspend fun createStarList(name: String, description: String?, isPrivate: Boolean): GitHubStarList =
        withContext(Dispatchers.IO) {
            requireSignedIn()
            val cleanName = name.trim()
            require(cleanName.isNotEmpty()) { "Give the list a name first." }
            require(cleanName.length <= MAX_NAME_LENGTH) {
                "List names can be at most $MAX_NAME_LENGTH characters."
            }
            val cleanDescription = description?.trim()?.takeIf(String::isNotBlank)
                ?.take(MAX_DESCRIPTION_LENGTH)
            val response = graphQlApi.query(
                GraphQlRequest(buildCreateStarListMutation(cleanName, cleanDescription, isPrivate))
            )
            check(response.errors.isEmpty()) {
                friendlyStarListError(response.errors.firstOrNull()?.message, "create this star list")
            }
            val list = (response.data?.get("createUserList") as? JsonObject)?.get("list") as? JsonObject
                ?: throw IllegalStateException("GitHub did not confirm the new list. Refresh to check.")
            parseStarList(list)
        }

    suspend fun deleteStarList(listId: String) = withContext(Dispatchers.IO) {
        requireSignedIn()
        val response = graphQlApi.query(GraphQlRequest(buildDeleteStarListMutation(requireListId(listId))))
        check(response.errors.isEmpty()) {
            friendlyStarListError(response.errors.firstOrNull()?.message, "delete this star list")
        }
        check(response.data?.get("deleteUserList") is JsonObject) {
            "GitHub did not confirm deleting the list. Refresh to check."
        }
    }

    /**
     * Sets exactly which of the viewer's lists [repositoryNodeId] belongs to
     * and returns the list ids GitHub confirmed.
     */
    suspend fun setRepositoryLists(
        repositoryNodeId: String,
        listIds: List<String>
    ): List<String> = withContext(Dispatchers.IO) {
        requireSignedIn()
        val itemId = requireListId(repositoryNodeId)
        val ids = listIds.distinct().map(::requireListId)
        val response = graphQlApi.query(
            GraphQlRequest(buildUpdateUserListsForItemMutation(itemId, ids))
        )
        check(response.errors.isEmpty()) {
            friendlyStarListError(response.errors.firstOrNull()?.message, "update this repository's lists")
        }
        val payload = response.data?.get("updateUserListsForItem") as? JsonObject
            ?: throw IllegalStateException("GitHub did not confirm the list change. Refresh to check.")
        (payload["lists"] as? JsonArray).orEmpty()
            .mapNotNull { ((it as? JsonObject)?.get("id"))?.jsonPrimitive?.contentOrNull }
    }

    private fun requireSignedIn() {
        check(!tokenStore.read()?.accessToken.isNullOrBlank()) {
            "Sign in to GitHub to use star lists."
        }
    }

    companion object {
        const val MAX_LISTS = 100
        const val MAX_ITEMS_PER_LIST = 100
        const val MAX_NAME_LENGTH = 100
        const val MAX_DESCRIPTION_LENGTH = 280
    }
}

internal const val STAR_LISTS_QUERY = """
query StarLists {
  viewer {
    lists(first: 100) {
      totalCount
      nodes {
        id
        name
        description
        isPrivate
        items(first: 100) {
          totalCount
          nodes {
            ... on Repository {
              id
              databaseId
              name
              nameWithOwner
              description
              url
              isPrivate
              stargazerCount
              forkCount
              primaryLanguage { name }
              owner { login }
            }
          }
        }
      }
    }
  }
}
"""

internal fun buildCreateStarListMutation(
    name: String,
    description: String?,
    isPrivate: Boolean
): String {
    val fields = buildList {
        add("name: \"${escapeGraphQlString(name)}\"")
        description?.let { add("description: \"${escapeGraphQlString(it)}\"") }
        add("isPrivate: $isPrivate")
    }
    return "mutation { createUserList(input: {${fields.joinToString(", ")}}) " +
        "{ list { id name description isPrivate items(first: 1) { totalCount } } } }"
}

internal fun buildDeleteStarListMutation(listId: String): String =
    "mutation { deleteUserList(input: {listId: \"${escapeGraphQlString(listId)}\"}) { viewer { login } } }"

internal fun buildUpdateUserListsForItemMutation(itemId: String, listIds: List<String>): String {
    val ids = listIds.joinToString(", ") { "\"${escapeGraphQlString(it)}\"" }
    return "mutation { updateUserListsForItem(input: {itemId: \"${escapeGraphQlString(itemId)}\", " +
        "listIds: [$ids]}) { lists { id name } } }"
}

internal fun requireListId(id: String): String {
    val clean = id.trim()
    check(clean.isNotEmpty() && clean.all { it.isLetterOrDigit() || it == '_' || it == '-' || it == '=' }) {
        "GitHub did not return a valid list id. Refresh and try again."
    }
    return clean
}

internal fun parseStarLists(connection: JsonObject?): List<GitHubStarList> =
    (connection?.get("nodes") as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonObject)?.let(::parseStarListOrNull) }

internal fun parseStarList(node: JsonObject): GitHubStarList =
    parseStarListOrNull(node)
        ?: throw IllegalStateException("GitHub returned a star list without a name. Refresh and try again.")

private fun parseStarListOrNull(node: JsonObject): GitHubStarList? {
    val id = node.stringValue("id")?.takeIf(String::isNotBlank) ?: return null
    val name = node.stringValue("name")?.takeIf(String::isNotBlank) ?: return null
    val items = node["items"] as? JsonObject
    val repositories = (items?.get("nodes") as? JsonArray).orEmpty()
        .mapNotNull { (it as? JsonObject)?.let(::parseStarListRepository) }
    return GitHubStarList(
        id = id,
        name = name,
        description = node.stringValue("description")?.takeIf(String::isNotBlank),
        isPrivate = node["isPrivate"]?.jsonPrimitive?.booleanOrNull == true,
        totalCount = items?.get("totalCount")?.jsonPrimitive?.intOrNull ?: repositories.size,
        repositories = repositories
    )
}

private fun parseStarListRepository(node: JsonObject): GitHubRepositoryModel? {
    val fullName = node.stringValue("nameWithOwner")?.takeIf(String::isNotBlank) ?: return null
    val ownerLogin = (node["owner"] as? JsonObject)?.stringValue("login")
        ?: fullName.substringBefore('/', "")
    if (ownerLogin.isBlank()) return null
    return GitHubRepositoryModel(
        id = node["databaseId"]?.jsonPrimitive?.longOrNull ?: fullName.hashCode().toLong(),
        nodeId = node.stringValue("id").orEmpty(),
        name = node.stringValue("name") ?: fullName.substringAfter('/', fullName),
        fullName = fullName,
        owner = Owner(login = ownerLogin),
        description = node.stringValue("description"),
        private = node["isPrivate"]?.jsonPrimitive?.booleanOrNull == true,
        htmlUrl = node.stringValue("url") ?: "https://github.com/$fullName",
        language = (node["primaryLanguage"] as? JsonObject)?.stringValue("name"),
        stars = node["stargazerCount"]?.jsonPrimitive?.intOrNull ?: 0,
        forks = node["forkCount"]?.jsonPrimitive?.intOrNull ?: 0
    )
}

private fun JsonObject.stringValue(key: String): String? =
    this[key]?.jsonPrimitive?.contentOrNull

/** Turns GitHub's GraphQL error into an honest, actionable message. */
internal fun friendlyStarListError(raw: String?, action: String): String {
    val message = raw?.trim().orEmpty()
    val lower = message.lowercase()
    return when {
        "not authorized" in lower || "permission" in lower || "scope" in lower ||
            "resource not accessible" in lower ->
            "GitHub refused permission to $action from this sign-in. " +
                "Sign in again with browser sign-in and approve profile access, then retry." +
                if (message.isNotEmpty()) " ($message)" else ""
        message.isNotEmpty() -> "GitHub could not $action: $message"
        else -> "GitHub could not $action. Refresh and try again."
    }
}
