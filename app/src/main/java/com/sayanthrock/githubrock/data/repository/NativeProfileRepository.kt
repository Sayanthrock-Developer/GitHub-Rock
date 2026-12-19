package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.model.GitHubOrganizationAccount
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.GitHubUser
import com.sayanthrock.githubrock.core.network.GitHubProfileApi
import com.sayanthrock.githubrock.core.util.runCatchingPreservingCancellation
import java.util.Locale
import javax.inject.Inject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException

@Singleton
class NativeProfileRepository @Inject constructor(
    private val api: GitHubProfileApi,
    private val artworkResolver: RepositoryArtworkResolver
) {
    suspend fun profile(login: String): GitHubUser = withContext(Dispatchers.IO) {
        api.user(login)
    }

    suspend fun repositories(login: String): List<GitHubRepositoryModel> = withContext(Dispatchers.IO) {
        val userRepositories = runCatchingPreservingCancellation { api.repositories(login) }
        val repositories = userRepositories.getOrElse { error ->
            if (error is HttpException && error.code() == 404) {
                api.organizationRepositories(login)
            } else {
                throw error
            }
        }
        artworkResolver.attach(repositories)
    }

    suspend fun organizationRepositories(login: String): List<GitHubRepositoryModel> = withContext(Dispatchers.IO) {
        artworkResolver.attach(api.organizationRepositories(login))
    }

    /**
     * Organizations for the signed-in user, from two real sources:
     * `GET /user/orgs` (all pages; includes private memberships the
     * token may see) unioned with organizations where the GitHub App is
     * installed (`GET /user/installations`). The second source covers an
     * existing organization that `/user/orgs` hides because the
     * organization has not granted access or the token lacks the
     * Members permission. If one source fails and the other succeeds,
     * the successful list is shown; if both fail, the `/user/orgs`
     * error is reported honestly instead of an empty list.
     */
    suspend fun organizations(): List<GitHubOrganizationAccount> = withContext(Dispatchers.IO) {
        val memberships = runCatchingPreservingCancellation { allOrganizationPages() }
        val installed = runCatchingPreservingCancellation { allInstallationOrganizationPages() }
        when {
            memberships.isSuccess || installed.isSuccess -> mergeOrganizations(
                memberships.getOrDefault(emptyList()),
                installed.getOrDefault(emptyList())
            )
            else -> throw memberships.exceptionOrNull()
                ?: installed.exceptionOrNull()
                ?: IllegalStateException("Organizations could not be loaded.")
        }
    }

    private suspend fun allOrganizationPages(): List<GitHubOrganizationAccount> {
        val all = mutableListOf<GitHubOrganizationAccount>()
        var page = 1
        while (true) {
            val batch = api.organizations(perPage = 100, page = page)
            all += batch
            if (batch.size < 100) return all
            page++
        }
    }

    private suspend fun allInstallationOrganizationPages(): List<GitHubOrganizationAccount> {
        val all = mutableListOf<GitHubOrganizationAccount>()
        var page = 1
        while (true) {
            val body = api.userInstallations(perPage = 100, page = page)
            val batch = parseInstallationOrganizations(body)
            all += batch
            val total = body["total_count"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
            val returned = (body["installations"] as? JsonArray)?.size ?: 0
            if (returned < 100 || (total != null && page * 100 >= total)) return all
            page++
        }
    }

    suspend fun followers(login: String): List<GitHubUser> = withContext(Dispatchers.IO) {
        api.followers(login)
    }

    suspend fun following(login: String): List<GitHubUser> = withContext(Dispatchers.IO) {
        api.following(login)
    }

    suspend fun isFollowing(login: String): Boolean = withContext(Dispatchers.IO) {
        api.followingStatus(login).isSuccessful
    }

    suspend fun setFollowing(login: String, following: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (following) api.follow(login).isSuccessful else api.unfollow(login).isSuccessful
    }
}

/** Organizations (not personal accounts) from a `/user/installations` body. */
internal fun parseInstallationOrganizations(body: JsonObject): List<GitHubOrganizationAccount> =
    (body["installations"] as? JsonArray)
        ?.mapNotNull { item ->
            val account = ((item as? JsonObject)?.get("account") as? JsonObject)
                ?: return@mapNotNull null
            if (account["type"]?.jsonPrimitive?.contentOrNull != "Organization") {
                return@mapNotNull null
            }
            val login = account["login"]?.jsonPrimitive?.contentOrNull
                ?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            GitHubOrganizationAccount(
                login = login,
                id = account["id"]?.jsonPrimitive?.longOrNull ?: 0L,
                avatarUrl = account["avatar_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                description = null,
                htmlUrl = account["html_url"]?.jsonPrimitive?.contentOrNull
                    ?: "https://github.com/$login"
            )
        }
        .orEmpty()

/** Union by login (case-insensitive), membership entry wins, sorted by login. */
internal fun mergeOrganizations(
    memberships: List<GitHubOrganizationAccount>,
    installed: List<GitHubOrganizationAccount>
): List<GitHubOrganizationAccount> =
    (memberships + installed)
        .distinctBy { it.login.lowercase(Locale.ROOT) }
        .sortedBy { it.login.lowercase(Locale.ROOT) }
