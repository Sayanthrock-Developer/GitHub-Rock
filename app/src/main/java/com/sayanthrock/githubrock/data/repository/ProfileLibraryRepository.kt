package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.data.local.RepositoryDao
import com.sayanthrock.githubrock.data.settings.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Owns profile-library network access and local persistence/settings boundaries. */
@Singleton
class ProfileLibraryRepository @Inject constructor(
    private val api: GitHubRestApi,
    private val repositoryDao: RepositoryDao,
    private val preferences: AppPreferences
) {
    /**
     * All starred repositories, page by page (Komi #1210). The old single
     * call silently stopped at the first 100, so long star lists looked
     * stuck/incomplete. Bounded at [MAX_STARRED_PAGES] pages (1,000 repos)
     * so a huge account cannot spin forever; duplicates across pages
     * (stars added while paging) are de-duplicated by id.
     */
    suspend fun starredRepositories(): List<GitHubRepositoryModel> =
        withContext(Dispatchers.IO) {
            val all = LinkedHashMap<Long, GitHubRepositoryModel>()
            var page = 1
            while (page <= MAX_STARRED_PAGES) {
                val batch = api.starredRepositories(perPage = STARRED_PAGE_SIZE, page = page)
                batch.forEach { all.putIfAbsent(it.id, it) }
                if (batch.size < STARRED_PAGE_SIZE) break
                page++
            }
            all.values.toList()
        }

    suspend fun repository(owner: String, name: String): GitHubRepositoryModel? =
        withContext(Dispatchers.IO) { runCatching { api.repository(owner, name) }.getOrNull() }

    suspend fun recentlyViewed(limit: Int = 100): List<GitHubRepositoryModel> =
        withContext(Dispatchers.IO) { repositoryDao.recent(limit).map(RepositoryEntityMapper::toModel) }

    suspend fun removeRecentlyViewed(fullName: String) =
        withContext(Dispatchers.IO) { repositoryDao.deleteByFullName(fullName) }

    suspend fun clearRecentlyViewed() =
        withContext(Dispatchers.IO) { repositoryDao.clear() }

    suspend fun searchRepositories(query: String): List<GitHubRepositoryModel> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isBlank()) emptyList()
            else api.searchRepositories(query = trimmed, perPage = 25).items
        }

    val favouriteKeys: Flow<Set<String>> = preferences.favoriteRepositories

    suspend fun toggleFavourite(fullName: String) {
        preferences.toggleFavoriteRepository(fullName)
    }

    private object RepositoryEntityMapper {
        fun toModel(entity: com.sayanthrock.githubrock.data.local.RepositoryEntity) = GitHubRepositoryModel(
            id = entity.id,
            name = entity.name,
            fullName = entity.fullName,
            owner = Owner(login = entity.owner),
            description = entity.description,
            private = entity.isPrivate,
            htmlUrl = "https://github.com/${entity.fullName}",
            language = entity.language,
            stars = entity.stars,
            updatedAt = entity.updatedAt
        )
    }
}

private const val STARRED_PAGE_SIZE = 100
private const val MAX_STARRED_PAGES = 10
