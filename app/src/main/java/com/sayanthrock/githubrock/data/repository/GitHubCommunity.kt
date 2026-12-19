package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.network.GitHubGraphQlApi
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.core.network.GraphQlRequest
import com.sayanthrock.githubrock.core.util.runCatchingPreservingCancellation
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

data class CommunityItem(
    val title: String,
    val subtitle: String?,
    val url: String?
)

data class CommunityData(
    val discussionsEnabled: Boolean?,
    val discussions: List<CommunityItem>,
    val projects: List<CommunityItem>,
    val packages: List<CommunityItem>,
    val codespaces: List<CommunityItem>,
    val securitySummary: List<CommunityItem>,
    val notes: List<String>
)

private fun JsonObject.strOrNull(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)

internal fun parseDiscussionNodes(data: JsonObject?): Pair<Boolean?, List<CommunityItem>> {
    val repo = (data?.get("repository") as? JsonObject) ?: return Pair<Boolean?, List<CommunityItem>>(null, emptyList())
    val enabled = repo["hasDiscussionsEnabled"]?.jsonPrimitive?.booleanOrNull
    val nodes = ((repo["discussions"] as? JsonObject)?.get("nodes") as? JsonArray)
        .orEmpty()
    val items = nodes.mapNotNull { node ->
        val obj = node as? JsonObject ?: return@mapNotNull null
        val title = obj.strOrNull("title") ?: return@mapNotNull null
        val category = (obj["category"] as? JsonObject)?.strOrNull("name")
        val author = (obj["author"] as? JsonObject)?.strOrNull("login")
        val comments = ((obj["comments"] as? JsonObject)?.get("totalCount"))
            ?.jsonPrimitive?.intOrNull
        CommunityItem(
            title = title,
            subtitle = listOfNotNull(
                category,
                author?.let { "@$it" },
                comments?.let { "$it comments" },
                obj.strOrNull("updatedAt")?.take(10)
            ).joinToString(" · ").takeIf { it.isNotBlank() },
            url = obj.strOrNull("url")
        )
    }
    return enabled to items
}

internal fun parseProjectNodes(data: JsonObject?): List<CommunityItem> {
    val repo = (data?.get("repository") as? JsonObject) ?: return emptyList()
    val nodes = ((repo["projectsV2"] as? JsonObject)?.get("nodes") as? JsonArray)
        .orEmpty()
    return nodes.mapNotNull { node ->
        val obj = node as? JsonObject ?: return@mapNotNull null
        val title = obj.strOrNull("title") ?: return@mapNotNull null
        CommunityItem(
            title = title,
            subtitle = listOfNotNull(
                obj.strOrNull("shortDescription"),
                if (obj["closed"]?.jsonPrimitive?.booleanOrNull == true) "closed" else "open",
                obj.strOrNull("updatedAt")?.take(10)
            ).joinToString(" · ").takeIf { it.isNotBlank() },
            url = obj.strOrNull("url")
        )
    }
}

internal fun parsePackages(items: List<JsonObject>): List<CommunityItem> =
    items.mapNotNull { obj ->
        val name = obj.strOrNull("name") ?: return@mapNotNull null
        CommunityItem(
            title = name,
            subtitle = listOfNotNull(
                obj.strOrNull("package_type"),
                obj.strOrNull("visibility"),
                obj.strOrNull("updated_at")?.take(10)
            ).joinToString(" · ").takeIf { it.isNotBlank() },
            url = obj.strOrNull("html_url")
        )
    }

internal fun parseCodespaces(body: JsonObject?): List<CommunityItem> {
    val list = (body?.get("codespaces") as? JsonArray).orEmpty()
    return list.mapNotNull { node ->
        val obj = node as? JsonObject ?: return@mapNotNull null
        val name = obj.strOrNull("display_name") ?: obj.strOrNull("name")
            ?: return@mapNotNull null
        CommunityItem(
            title = name,
            subtitle = listOfNotNull(
                obj.strOrNull("state"),
                (obj["repository"] as? JsonObject)?.strOrNull("full_name"),
                obj.strOrNull("last_used_at")?.take(10)
            ).joinToString(" · ").takeIf { it.isNotBlank() },
            url = obj.strOrNull("web_url")
        )
    }
}

private val safeName = Regex("[A-Za-z0-9_.-]+")

@Singleton
class GitHubCommunityRepository @Inject constructor(
    private val api: GitHubRestApi,
    private val graphQl: GitHubGraphQlApi
) {
    suspend fun load(owner: String, repo: String, signedIn: Boolean): CommunityData =
        withContext(Dispatchers.IO) {
            require(safeName.matches(owner) && safeName.matches(repo)) {
                "Invalid repository name."
            }
            val notes = mutableListOf<String>()

            val discussionsResult = runCatchingPreservingCancellation {
                val query = """
                    { repository(owner: "$owner", name: "$repo") {
                        hasDiscussionsEnabled
                        discussions(first: 10, orderBy: {field: UPDATED_AT, direction: DESC}) {
                          nodes { title url updatedAt category { name }
                                  author { login } comments { totalCount } }
                        } } }
                """.trimIndent()
                val response = graphQl.query(GraphQlRequest(query))
                if (response.errors.isNotEmpty()) {
                    throw IllegalStateException(response.errors.first().message)
                }
                parseDiscussionNodes(response.data)
            }
            val (discussionsEnabled, discussions) = discussionsResult
                .getOrElse {
                    notes += "Discussions could not be loaded: ${it.message ?: "unknown error"}"
                    Pair<Boolean?, List<CommunityItem>>(null, emptyList())
                }

            val projects = runCatchingPreservingCancellation {
                val query = """
                    { repository(owner: "$owner", name: "$repo") {
                        projectsV2(first: 10, orderBy: {field: UPDATED_AT, direction: DESC}) {
                          nodes { title url closed updatedAt shortDescription } } } }
                """.trimIndent()
                val response = graphQl.query(GraphQlRequest(query))
                if (response.errors.isNotEmpty()) {
                    throw IllegalStateException(response.errors.first().message)
                }
                parseProjectNodes(response.data)
            }.getOrElse {
                notes += "Projects could not be loaded: ${it.message ?: "unknown error"}"
                emptyList()
            }

            val packages = runCatchingPreservingCancellation {
                val types = listOf("container", "npm", "maven", "nuget", "rubygems", "docker")
                val all = mutableListOf<JsonObject>()
                for (type in types) {
                    val userResponse = api.userPackages(owner, type)
                    val body = when {
                        userResponse.isSuccessful -> userResponse.body().orEmpty()
                        userResponse.code() == 404 -> {
                            val orgResponse = api.orgPackages(owner, type)
                            if (orgResponse.isSuccessful) orgResponse.body().orEmpty()
                            else emptyList()
                        }
                        else -> emptyList()
                    }
                    all += body
                }
                parsePackages(all).distinctBy { it.title.lowercase(java.util.Locale.ROOT) + it.subtitle.orEmpty() }
            }.getOrElse {
                notes += "Packages could not be loaded: ${it.message ?: "unknown error"}"
                emptyList()
            }

            val codespaces = if (!signedIn) {
                notes += "Sign in to see your Codespaces."
                emptyList()
            } else {
                runCatchingPreservingCancellation {
                    val response = api.userCodespaces()
                    if (response.isSuccessful) {
                        parseCodespaces(response.body())
                    } else {
                        throw IllegalStateException(
                            "GitHub returned HTTP ${response.code()} (Codespaces needs the codespace scope/permission)."
                        )
                    }
                }.getOrElse {
                    notes += "Codespaces could not be loaded: ${it.message ?: "unknown error"}"
                    emptyList()
                }
            }

            val security = mutableListOf<CommunityItem>()
            suspend fun alertCount(
                label: String,
                fetch: suspend () -> retrofit2.Response<List<JsonObject>>
            ) {
                val result = runCatchingPreservingCancellation { fetch() }
                val response = result.getOrNull()
                security += when {
                    response == null -> CommunityItem(
                        label, "could not be loaded", null
                    )
                    response.isSuccessful -> CommunityItem(
                        label,
                        "${response.body().orEmpty().size} open alerts shown (first 100)",
                        "https://github.com/$owner/$repo/security"
                    )
                    response.code() == 404 -> CommunityItem(
                        label, "not enabled or not visible to this account", null
                    )
                    response.code() == 403 -> CommunityItem(
                        label,
                        "permission required (security alerts access)",
                        "https://github.com/$owner/$repo/security"
                    )
                    else -> CommunityItem(label, "HTTP ${response.code()}", null)
                }
            }
            alertCount("Dependabot alerts") { api.dependabotAlerts(owner, repo) }
            alertCount("Code scanning alerts") { api.codeScanningAlerts(owner, repo) }
            alertCount("Secret scanning alerts") { api.secretScanningAlerts(owner, repo) }

            CommunityData(
                discussionsEnabled = discussionsEnabled,
                discussions = discussions,
                projects = projects,
                packages = packages,
                codespaces = codespaces,
                securitySummary = security,
                notes = notes
            )
        }
}
