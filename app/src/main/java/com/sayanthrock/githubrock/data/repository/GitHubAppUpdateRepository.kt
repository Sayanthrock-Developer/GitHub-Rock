package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.forge.ForgeApiClient
import com.sayanthrock.githubrock.core.forge.ForgeUrlParser
import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.model.ReleaseAsset
import retrofit2.HttpException
import com.sayanthrock.githubrock.core.util.ReleaseAssetClassifier
import com.sayanthrock.githubrock.core.util.ReleasePlatform
import com.sayanthrock.githubrock.data.settings.AppPreferences
import kotlinx.coroutines.flow.first
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.source.AppSourceKind
import com.sayanthrock.githubrock.data.source.AppSourceProviders
import okhttp3.OkHttpClient
import okhttp3.Request
import com.sayanthrock.githubrock.updates.UpdateManifests
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Named
import java.net.URI
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class AppReleaseCheck(
    val trackedApp: TrackedAppEntity,
    val release: Release,
    val apkUrl: String?,
    val updateAvailable: Boolean
)

/**
 * First-party GitHub Releases source adapter for the multi-app updater.
 * Other providers can implement the same source contract without copying Obtainium code.
 */
@Singleton
class GitHubAppUpdateRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: GitHubRestApi,
    private val trackedApps: TrackedAppDao,
    private val preferences: AppPreferences,
    @Named("authClient") private val publicSourceClient: OkHttpClient,
    // AppModule-provided client: per-host forge PAT attached only on exact host match.
    private val forgeApi: ForgeApiClient
) {
    private val checkMutex = Mutex()
    // Serializes find-then-insert so concurrent ensure/add (duplicate badge
    // ViewModels, SelfUpdateCard, double taps) cannot create duplicate rows.
    private val addMutex = Mutex()

    suspend fun addRepository(sourceUrl: String): TrackedAppEntity =
        addMutex.withLock { addRepositoryLocked(sourceUrl) }

    private suspend fun addRepositoryLocked(sourceUrl: String): TrackedAppEntity {
        val sourceKind = AppSourceProviders.detect(sourceUrl)
        val storePackage = if (sourceKind == AppSourceKind.FDROID ||
            sourceKind == AppSourceKind.IZZYONDROID
        ) AppSourceProviders.packageName(sourceUrl) else null
        val directApk = if (sourceKind == AppSourceKind.DIRECT_APK) {
            runCatching {
                val uri = URI(sourceUrl.trim().let { if ("://" in it) it else "https://$it" })
                val fileName = uri.path.substringAfterLast('/').ifBlank { "app.apk" }
                (uri.host ?: "direct-apk") to
                    fileName.removeSuffix(".apk").removeSuffix(".APK")
            }.getOrNull()
        } else null
        val selfHostedHosts = preferences.forgeHosts.first()
        val forge = ForgeUrlParser.parse(sourceUrl, selfHostedHosts)
        val gitLab = if (forge == null && AppSourceProviders.detect(sourceUrl) == AppSourceKind.GITLAB_RELEASES) {
            parseGitLabRepository(sourceUrl)
        } else null
        val parsed = when {
            storePackage != null ->
                (if (sourceKind == AppSourceKind.FDROID) "F-Droid" else "IzzyOnDroid") to storePackage
            directApk != null -> directApk
            else -> forge?.let { it.owner to it.repository }
                ?: gitLab
                ?: parseGitHubRepository(sourceUrl)
        } ?: throw IllegalArgumentException(
            "Enter a valid HTTPS GitHub, GitLab, Codeberg, Forgejo or Gitea repository URL, " +
                "an F-Droid or IzzyOnDroid package page, or a direct HTTPS APK link. " +
                "For a self-hosted forge, add its host under Tweaks > Network first."
        )
        val canonicalUrl = when {
            storePackage != null || directApk != null ->
                AppSourceProviders.normalize(sourceUrl) ?: sourceUrl.trim()
            else -> forge?.sourceUrl
                ?: gitLab?.let { AppSourceProviders.normalize(sourceUrl) }
                ?: "https://github.com/${parsed.first}/${parsed.second}"
        }
        val existing = trackedApps.findBySource(parsed.first, parsed.second)
        if (existing != null && existing.sourceUrl.equals(canonicalUrl, ignoreCase = true)) {
            if (storePackage != null && existing.packageName.isNullOrBlank()) {
                trackedApps.updateInstalledVersion(existing.id, storePackage, null, null)
                return existing.copy(packageName = storePackage)
            }
            return existing
        }
        val created = TrackedAppEntity(
            sourceUrl = canonicalUrl,
            owner = parsed.first,
            repository = parsed.second,
            packageName = storePackage
        )
        val id = trackedApps.upsert(created)
        return created.copy(id = id)
    }

    /**
     * Track a second app shipped from the same repository (for example a
     * repository publishing both an Auth and a Photos APK). The new row
     * shares the source but carries its own APK file filter, so update
     * checks and downloads pick that app's file instead of the first
     * app's. The package name is learned later from the downloaded APK;
     * it is never guessed here. Adding the same filter twice returns the
     * existing row instead of creating a duplicate.
     */
    suspend fun addAnotherAppFromRepository(
        app: TrackedAppEntity,
        assetPattern: String
    ): TrackedAppEntity = addMutex.withLock {
        val pattern = assetPattern.trim()
        require(pattern.isNotBlank()) {
            "Enter an APK file filter for the other app, for example photos or *photos*.apk."
        }
        val siblings = trackedApps.findAllBySource(app.owner, app.repository)
            .filter { it.sourceUrl.equals(app.sourceUrl, ignoreCase = true) }
        findSameRepositoryApp(siblings, app.sourceUrl, pattern)?.let { return@withLock it }
        val created = TrackedAppEntity(
            sourceUrl = app.sourceUrl,
            owner = app.owner,
            repository = app.repository,
            includePrereleases = app.includePrereleases,
            assetPattern = pattern
        )
        created.copy(id = trackedApps.upsert(created))
    }

    /**
     * GitHub Rock tracks itself for updates: without this, the app's own
     * new GitHub Release was never checked (only user-added apps were),
     * so no update badge/popup could ever appear for GitHub Rock itself.
     * Idempotent; an existing row (including a user-paused/ignored one)
     * is kept as-is apart from refreshing the installed version.
     */
    suspend fun ensureSelfTracked(
        packageName: String,
        versionName: String?,
        versionCode: Long?
    ): TrackedAppEntity = addMutex.withLock {
        // Identity is the GitHub source URL, not just owner/repo: a tracked
        // Codeberg/forge mirror with the same owner/repo must not be hijacked
        // as the self row (its package would be overwritten and self-update
        // would be checked against the wrong host).
        val selfUrl = "https://github.com/$SELF_OWNER/$SELF_REPOSITORY"
        val existing = trackedApps.findAllBySource(SELF_OWNER, SELF_REPOSITORY)
            .firstOrNull { it.sourceUrl.equals(selfUrl, ignoreCase = true) }
        val app = existing ?: addRepositoryLocked(selfUrl)
        if (packageName.isNotBlank() && versionName != null) {
            setInstalledVersion(app.id, packageName, versionName, versionCode)
            return@withLock app.copy(
                packageName = packageName,
                installedVersionName = versionName,
                installedVersionCode = versionCode
            )
        }
        app
    }

    suspend fun checkForUpdate(id: Long): AppReleaseCheck = checkMutex.withLock {
        checkForUpdateLocked(id, mutableMapOf())
    }

    /** Batch check reusing one release request per source within the batch. */
    suspend fun checkForUpdates(ids: List<Long>): List<Result<AppReleaseCheck>> =
        checkMutex.withLock {
            val releaseCache = mutableMapOf<String, Result<Release>>()
            var rateLimited: Exception? = null
            ids.map { id ->
                // Once GitHub rate-limits the batch, every further check is
                // doomed and only burns quota/time (101-app check-all showed
                // 24 failures). Fail the rest fast with the same reason.
                rateLimited?.let { return@map Result.failure(it) }
                try {
                    Result.success(checkForUpdateLocked(id, releaseCache))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (error.message?.contains("rate limit", ignoreCase = true) == true) {
                        rateLimited = error
                    }
                    Result.failure(error)
                }
            }
        }

    private suspend fun checkForUpdateLocked(
        id: Long,
        releaseCache: MutableMap<String, Result<Release>>
    ): AppReleaseCheck {
        val app = trackedApps.findById(id) ?: throw IllegalArgumentException("Tracked app no longer exists.")
        val forge = ForgeUrlParser.parse(app.sourceUrl, preferences.forgeHosts.first())
        val cacheKey = app.sourceUrl.lowercase(java.util.Locale.ROOT) + "|" + app.includePrereleases + "|" + app.assetPattern.orEmpty() + "|" + app.pinnedAssetVariant.orEmpty()
        val cached = releaseCache[cacheKey]
        if (cached != null) return finishCheck(app, forge, cached.getOrThrow())
        val fetched = try {
            Result.success(fetchRelease(app, forge))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
        releaseCache[cacheKey] = fetched
        return finishCheck(app, forge, fetched.getOrThrow())
    }

    private suspend fun fetchRelease(
        app: TrackedAppEntity,
        forge: com.sayanthrock.githubrock.core.forge.ForgeRepositoryRef?
    ): Release {
        val release = when {
            forge != null -> {
                val releases = forgeApi.releases(forge)
                // Obtainium-style fallback: if the newest release has no APK
                // matching this app's filter, use the newest older release
                // that does, instead of reporting no update file.
                pickReleaseWithApk(releases, app.includePrereleases, app.assetPattern, app.pinnedAssetVariant)
                    ?: pickRelease(releases, app.includePrereleases)
                    ?: throw IllegalStateException(
                        if (app.includePrereleases) "No release found on ${forge.host}."
                        else "No stable release found on ${forge.host}."
                    )
            }
            AppSourceProviders.detect(app.sourceUrl) in setOf(
                AppSourceKind.GITLAB_RELEASES,
                AppSourceKind.FDROID,
                AppSourceKind.IZZYONDROID,
                AppSourceKind.DIRECT_APK
            ) -> {
                // Plain client with no auth interceptor: no GitHub token is
                // ever sent to GitLab, F-Droid, IzzyOnDroid or direct hosts.
                val provider = AppSourceProviders.provider(app.sourceUrl)
                    ?: throw IllegalStateException("Update provider is unavailable for this source.")
                val metadata = provider.latestRelease(app.sourceUrl, publicSourceClient, app.assetPattern)
                val apkAsset = metadata.apkUrl?.let { url ->
                    ReleaseAsset(
                        id = 0L,
                        name = metadata.apkName
                            ?: url.substringBefore('?').substringAfterLast('/')
                                .ifBlank { "release.apk" },
                        size = metadata.apkSize ?: 0L,
                        downloadUrl = url,
                        browserDownloadUrl = url,
                        digest = metadata.digest,
                        updatedAt = metadata.publishedAt
                    )
                }
                Release(
                    id = 0L,
                    tagName = metadata.version.orEmpty(),
                    name = metadata.version,
                    body = metadata.notes,
                    publishedAt = metadata.publishedAt,
                    htmlUrl = metadata.releaseUrl,
                    assets = listOfNotNull(apkAsset)
                )
            }
            else -> githubReleaseWithFallback(app)
        }
        return release
    }

    private suspend fun finishCheck(
        app: TrackedAppEntity,
        forge: com.sayanthrock.githubrock.core.forge.ForgeRepositoryRef?,
        release: Release
    ): AppReleaseCheck {
        if (release.draft || (release.prerelease && !app.includePrereleases)) {
            throw IllegalStateException("The latest public release is a draft or prerelease.")
        }
        val apkAsset = selectApkAsset(release.assets, app.assetPattern, pinnedVariant = app.pinnedAssetVariant)
        val apk = apkAsset?.browserDownloadUrl?.takeIf(String::isNotBlank)
            ?: apkAsset?.downloadUrl?.takeIf(String::isNotBlank)
        val version = release.tagName.ifBlank { release.name.orEmpty() }
        require(version.isNotBlank()) { "The source did not provide a release version." }
        val releaseUrl = release.htmlUrl
            ?: forge?.releaseUrl(release.tagName)
            ?: "https://github.com/${app.owner}/${app.repository}/releases/tag/${release.tagName}"
        val checkedAt = System.currentTimeMillis()
        if (apkAsset == null && !app.latestApkUrl.isNullOrBlank()) {
            // The newest release has no installable APK (source-only release,
            // asset-filter mismatch, or the rate-limit Atom fallback which
            // carries no assets). Do not erase a previously found,
            // still-downloadable update or its rebuilt-detection identity.
            trackedApps.updateRelease(
                app.id, app.latestVersionName ?: version, app.latestReleaseUrl ?: releaseUrl,
                app.latestReleasePublishedAt, app.latestApkUrl, app.releaseNotes, checkedAt,
                assetId = app.latestAssetId, assetName = app.latestAssetName,
                assetSize = app.latestAssetSize, assetUpdatedAt = app.latestAssetUpdatedAt,
                assetDigest = app.latestAssetDigest, rebuilt = app.rebuiltUpdateAvailable
            )
            pendingEtags.remove(app.id)?.let { (kind, etag) -> saveEtag(app, kind, etag) }
            val preserved = app.copy(lastCheckedAt = checkedAt)
            return AppReleaseCheck(
                preserved, release, preserved.latestApkUrl,
                isNewerVersion(preserved.latestVersionName, app.installedVersionName) ||
                    preserved.rebuiltUpdateAvailable
            )
        }
        // 304 path rebuilds the release from the stored row, so the asset
        // identity always matches and isRebuiltRelease would clear a real
        // rebuilt-update flag on every unchanged check. Preserve it.
        val rebuilt = isRebuiltRelease(app, version, apkAsset) ||
            (app.rebuiltUpdateAvailable && sameVersion(app.latestVersionName, version) &&
                assetIdentity(apkAsset) == assetIdentity(app))
        trackedApps.updateRelease(
            app.id, version, releaseUrl, release.publishedAt, apk, release.body, checkedAt,
            assetId = apkAsset?.id?.takeIf { it != 0L }, assetName = apkAsset?.name,
            assetSize = apkAsset?.size?.takeIf { it > 0 }, assetUpdatedAt = apkAsset?.updatedAt,
            assetDigest = apkAsset?.digest, rebuilt = rebuilt, prerelease = release.prerelease
        )
        pendingEtags.remove(app.id)?.let { (kind, etag) -> saveEtag(app, kind, etag) }
        val refreshed = app.copy(
            latestVersionName = version,
            latestReleaseUrl = releaseUrl,
            latestReleasePublishedAt = release.publishedAt,
            latestApkUrl = apk,
            releaseNotes = release.body,
            lastCheckedAt = checkedAt,
            latestAssetId = apkAsset?.id?.takeIf { it != 0L },
            latestAssetName = apkAsset?.name,
            latestAssetSize = apkAsset?.size?.takeIf { it > 0 },
            latestAssetUpdatedAt = apkAsset?.updatedAt,
            latestAssetDigest = apkAsset?.digest,
            rebuiltUpdateAvailable = rebuilt,
            latestIsPrerelease = release.prerelease
        )
        return AppReleaseCheck(refreshed, release, apk, isNewerVersion(version, app.installedVersionName) || rebuilt)
    }



    // Stored ETags for conditional release checks. The request goes through
    // the GitHub client whose AuthInterceptor attaches the signed-in user's
    // token on api.github.com (HTTPS, never Guest, never other hosts), so an
    // unchanged release answers 304 and costs no primary rate-limit quota.
    // Without a token a 304 still counts, so the token must ride along.
    // The token itself is never stored or logged here; only ETags are kept.
    private val etagPrefs get() = context.getSharedPreferences("release-etags", Context.MODE_PRIVATE)
    // ETags are only persisted after finishCheck succeeds. Saving them at
    // fetch time poisoned the next check: a null body / draft / blank
    // version threw in finishCheck, then every later check sent the ETag,
    // got 304 and rebuilt the stale row forever.
    private val pendingEtags = mutableMapOf<Long, Pair<String, String>>()
    private fun etagKey(app: TrackedAppEntity, kind: String) =
        "$kind:${app.owner.lowercase()}/${app.repository.lowercase()}:${app.includePrereleases}:${app.assetPattern.orEmpty()}:${app.pinnedAssetVariant.orEmpty()}"
    private fun storedEtag(app: TrackedAppEntity, kind: String): String? =
        if (app.latestVersionName.isNullOrBlank() || app.latestApkUrl.isNullOrBlank()) null
        else etagPrefs.getString(etagKey(app, kind), null)
    private fun saveEtag(app: TrackedAppEntity, kind: String, etag: String?) {
        if (!etag.isNullOrBlank()) etagPrefs.edit().putString(etagKey(app, kind), etag).apply()
    }
    /** Release rebuilt from the tracked row when GitHub answers 304 (unchanged). */
    private fun unchangedRelease(app: TrackedAppEntity): Release = Release(
        id = 0L, tagName = app.latestVersionName.orEmpty(), name = app.latestVersionName,
        body = app.releaseNotes, prerelease = app.latestIsPrerelease,
        publishedAt = app.latestReleasePublishedAt, htmlUrl = app.latestReleaseUrl,
        assets = listOfNotNull(app.latestApkUrl?.let { url ->
            ReleaseAsset(id = app.latestAssetId ?: 0L,
                name = app.latestAssetName ?: url.substringAfterLast('/'),
                size = app.latestAssetSize ?: 0L, downloadUrl = url,
                browserDownloadUrl = url, digest = app.latestAssetDigest,
                updatedAt = app.latestAssetUpdatedAt)
        })
    )
    private suspend fun latestReleaseConditional(app: TrackedAppEntity): Release {
        val response = api.latestReleaseConditional(app.owner, app.repository, storedEtag(app, "latest"))
        if (response.code() == 304) return unchangedRelease(app)
        if (!response.isSuccessful) throw HttpException(response)
        response.headers()["ETag"]?.takeIf(String::isNotBlank)
            ?.let { pendingEtags[app.id] = "latest" to it }
        return response.body() ?: throw IllegalStateException("Empty latest-release response.")
    }
    private suspend fun releasesConditional(app: TrackedAppEntity): List<Release>? {
        val response = api.releasesConditional(app.owner, app.repository, 30, storedEtag(app, "list"))
        if (response.code() == 304) return null // unchanged; caller uses stored row
        if (!response.isSuccessful) throw HttpException(response)
        response.headers()["ETag"]?.takeIf(String::isNotBlank)
            ?.let { pendingEtags[app.id] = "list" to it }
        return response.body() ?: emptyList()
    }

    /**
     * GitHub release lookup with a shared-IP fallback: when the REST API
     * is rate-limited (anonymous quota is shared per public IP), read a
     * predictable release manifest through the direct latest-release
     * download route, then the releases Atom feed. A failed fallback is
     * a failed check, never "up to date".
     */
    private suspend fun githubReleaseWithFallback(app: TrackedAppEntity): Release {
        try {
            return if (app.includePrereleases) {
                val releases = releasesConditional(app)
                if (releases == null) unchangedRelease(app)
                else pickReleaseWithApk(releases, app.includePrereleases, app.assetPattern, app.pinnedAssetVariant)
                    ?: pickRelease(releases, true)
                    ?: throw IllegalStateException("No release found for ${app.owner}/${app.repository}.")
            } else try {
                val latest = latestReleaseConditional(app)
                if (selectApkAsset(latest.assets, app.assetPattern, pinnedVariant = app.pinnedAssetVariant) != null) latest
                else {
                    // Latest release has no matching APK (e.g. source-only
                    // release): fall back to the newest older stable
                    // release that has one.
                    val releases = runCatching { api.releases(app.owner, app.repository) }
                        .getOrDefault(emptyList())
                    pickReleaseWithApk(releases, app.includePrereleases, app.assetPattern, app.pinnedAssetVariant) ?: latest
                }
            } catch (notFound: HttpException) {
                if (notFound.code() != 404) throw notFound
                val releases = api.releases(app.owner, app.repository)
                pickReleaseWithApk(releases, app.includePrereleases, app.assetPattern, app.pinnedAssetVariant)
                    ?: pickRelease(releases, false)
                    ?: throw IllegalStateException("No stable release found for ${app.owner}/${app.repository}.")
            }
        } catch (error: HttpException) {
            val remaining = error.response()?.headers()?.get("x-ratelimit-remaining")
            val body = runCatching { error.response()?.errorBody()?.string() }.getOrNull()
            if (!UpdateManifests.isRateLimited(error.code(), body ?: error.message(), remaining)) {
                throw error
            }
            val reset = error.response()?.headers()?.get("x-ratelimit-reset")?.toLongOrNull()
            val retryAfter = error.response()?.headers()?.get("retry-after")?.toLongOrNull()
            return fallbackRelease(app) ?: throw IllegalStateException(
                "Update check failed: GitHub rate limit reached" +
                    (UpdateManifests.resetLabelIst(reset)?.let { " (resets $it)" } ?: "") +
                    (retryAfter?.let { " (retry after $it sec)" } ?: "") +
                    ", and no update manifest or releases feed was available. " +
                    "This does not mean the app is up to date."
            )
        }
    }

    // Plain client: no auth interceptor, so no GitHub token is ever sent
    // to download hosts. Redirects are followed manually and restricted.
    private val fallbackClient: OkHttpClient by lazy {
        OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).build()
    }
    private data class CachedText(val etag: String?, val lastModified: String?, val body: String)
    private val fallbackCache = mutableMapOf<String, CachedText>()

    private suspend fun fallbackRelease(app: TrackedAppEntity): Release? =
        withContext(Dispatchers.IO) {
            for (name in UpdateManifests.manifestNames(app.repository)) {
                val url = UpdateManifests.latestDownloadUrl(app.owner, app.repository, name)
                val body = runCatching { getTextConditional(url, 256 * 1024) }.getOrNull() ?: continue
                val manifest = UpdateManifests.parse(body) ?: continue
                if (!matchesAssetPattern(manifest.asset, app.assetPattern)) continue
                val assetUrl = UpdateManifests.latestDownloadUrl(app.owner, app.repository, manifest.asset)
                return@withContext Release(
                    id = 0L,
                    tagName = manifest.version,
                    name = manifest.version,
                    htmlUrl = "https://github.com/${app.owner}/${app.repository}/releases/latest",
                    assets = listOf(
                        ReleaseAsset(
                            id = 0L,
                            name = manifest.asset,
                            size = manifest.size,
                            downloadUrl = assetUrl,
                            browserDownloadUrl = assetUrl,
                            digest = "sha256:" + manifest.sha256
                        )
                    )
                )
            }
            val feed = runCatching {
                getTextConditional(
                    UpdateManifests.releasesAtomUrl(app.owner, app.repository),
                    512 * 1024
                )
            }.getOrNull()
            val tag = feed?.let { UpdateManifests.latestTagFromAtom(it, app.includePrereleases) } ?: return@withContext null
            Release(
                id = 0L,
                tagName = tag,
                name = tag,
                htmlUrl = "https://github.com/${app.owner}/${app.repository}/releases/tag/$tag",
                assets = emptyList()
            )
        }

    /** Conditional GET with ETag/Last-Modified cache and safe redirects. */
    private fun getTextConditional(startUrl: String, maxBytes: Int): String? {
        var url = startUrl
        repeat(6) {
            if (!UpdateManifests.isPermittedRedirect(url)) return null
            val cached = fallbackCache[startUrl]
            val request = Request.Builder().url(url)
                .header("Accept", "application/json, application/atom+xml, text/plain")
                .apply {
                    cached?.etag?.let { header("If-None-Match", it) }
                    cached?.lastModified?.let { header("If-Modified-Since", it) }
                }
                .build()
            fallbackClient.newCall(request).execute().use { response ->
                when {
                    response.code == 304 -> return cached?.body
                    response.code in 301..308 -> {
                        val location = response.header("Location") ?: return null
                        url = java.net.URI(url).resolve(location).toString()
                    }
                    response.isSuccessful -> {
                        val bytes = response.body?.bytes() ?: return null
                        if (bytes.size > maxBytes) return null
                        val body = bytes.toString(Charsets.UTF_8)
                        fallbackCache[startUrl] = CachedText(
                            response.header("ETag"),
                            response.header("Last-Modified"),
                            body
                        )
                        return body
                    }
                    else -> return null
                }
            }
        }
        return null
    }

    suspend fun setInstalledVersion(
        id: Long,
        packageName: String,
        versionName: String?,
        versionCode: Long? = null
    ) = trackedApps.updateInstalledVersion(id, packageName, versionName, versionCode)

    suspend fun remove(id: Long) = trackedApps.delete(id)

    companion object {
        /**
         * The already-tracked app from [sourceUrl] whose APK file filter
         * matches [assetPattern] (trimmed, case-insensitive), or null.
         * A blank filter never matches: the first app from a repository
         * usually has no filter, and a second app must name its file.
         */
        fun findSameRepositoryApp(
            rows: List<TrackedAppEntity>,
            sourceUrl: String,
            assetPattern: String
        ): TrackedAppEntity? {
            val pattern = assetPattern.trim()
            if (pattern.isBlank()) return null
            return rows.firstOrNull { row ->
                row.sourceUrl.equals(sourceUrl, ignoreCase = true) &&
                    row.assetPattern?.trim().equals(pattern, ignoreCase = true)
            }
        }

        /** Accepts gitlab.com/group/subgroup/repo with optional release-page suffix. */
        fun parseGitLabRepository(raw: String): Pair<String, String>? = runCatching {
            val uri = URI(raw.trim().let { if ("://" in it) it else "https://$it" })
            if (!uri.scheme.equals("https", true) || !uri.host.equals("gitlab.com", true)) return null
            val parts = uri.path.trim('/').split('/').filter(String::isNotBlank)
                .takeWhile { it != "-" }
            if (parts.size < 2) return null
            val owner = parts.dropLast(1).joinToString("/")
            val repo = parts.last().removeSuffix(".git")
            if (owner.split('/').any { !it.matches(Regex("[A-Za-z0-9_.-]{1,64}")) } ||
                !repo.matches(Regex("[A-Za-z0-9_.-]{1,100}"))) return null
            owner to repo
        }.getOrNull()

        /** Accepts github.com/owner/repo with optional .git suffix and trailing path. */
        fun parseGitHubRepository(raw: String): Pair<String, String>? = runCatching {
            val uri = URI(raw.trim().let { if ("://" in it) it else "https://$it" })
            if (!uri.scheme.equals("https", true) || !uri.host.equals("github.com", true)) return null
            val parts = uri.path.trim('/').split('/').filter(String::isNotBlank)
            if (parts.size < 2) return null
            val owner = parts[0]
            val repo = parts[1].removeSuffix(".git")
            if (!owner.matches(Regex("[A-Za-z0-9-]{1,39}")) ||
                !repo.matches(Regex("[A-Za-z0-9_.-]{1,100}"))) return null
            owner to repo
        }.getOrNull()

        /**
         * Compares common semantic version tags. Unknown/non-numeric tags are treated as
         * not newer rather than guessing and prompting users to install an arbitrary build.
         */
        fun isNewerVersion(latest: String?, installed: String?): Boolean {
            if (latest.isNullOrBlank() || installed.isNullOrBlank()) return false
            val latestVersion = parseVersion(latest) ?: return false
            val installedVersion = parseVersion(installed) ?: return false
            val length = maxOf(latestVersion.first.size, installedVersion.first.size)
            for (index in 0 until length) {
                val left = latestVersion.first.getOrElse(index) { 0L }
                val right = installedVersion.first.getOrElse(index) { 0L }
                if (left != right) return left > right
            }
            val latestPre = latestVersion.second
            val installedPre = installedVersion.second
            if (latestPre == null) return installedPre != null
            if (installedPre == null) return false
            val count = minOf(latestPre.size, installedPre.size)
            for (index in 0 until count) {
                val left = latestPre[index]
                val right = installedPre[index]
                if (left == right) continue
                val leftNumber = left.toLongOrNull()
                val rightNumber = right.toLongOrNull()
                return when {
                    leftNumber != null && rightNumber != null -> leftNumber > rightNumber
                    leftNumber != null -> false
                    rightNumber != null -> true
                    // Natural compare so beta10 > beta2 and rc10 > rc2;
                    // plain lexical order got those backwards.
                    else -> compareNatural(left, right) > 0
                }
            }
            return latestPre.size > installedPre.size
        }

        /** Newest release (channel rules applied) that actually has a selectable APK. */
        fun pickReleaseWithApk(
            releases: List<Release>,
            includePrereleases: Boolean,
            assetPattern: String?,
            pinnedVariant: String? = null
        ): Release? = releases.firstOrNull { release ->
            !release.draft && (includePrereleases || !release.prerelease) &&
                selectApkAsset(release.assets, assetPattern, pinnedVariant = pinnedVariant) != null
        }

        /**
         * Stable variant key for one APK file name: architecture, format and
         * flavour words (foss/play/fdroid/lite/...). Version numbers and the
         * app name are left out, so the same variant matches across releases.
         */
        fun assetVariantKey(name: String): String {
            val info = ReleaseAssetClassifier.classify(name)
            val lower = name.lowercase()
            val flavours = listOf(
                "nonfoss", "foss", "fdroid", "play", "github", "lite", "full",
                "pro", "free", "debug", "release", "universal"
            ).filter { flavour ->
                lower.split(Regex("[^a-z0-9]+")).contains(flavour)
            }
            return (listOf(info.architecture, info.format) + flavours)
                .joinToString("|") { it.lowercase() }
        }

        /** Short human label for a pinned variant key, e.g. "ARM64 · APK · foss". */
        fun assetVariantLabel(key: String?): String? =
            key?.split("|")?.filter(String::isNotBlank)
                ?.joinToString(" · ") { part -> part.replaceFirstChar { ch -> ch.uppercaseChar() } }
                ?.takeIf(String::isNotBlank)

        /** First non-draft release; prereleases only when the app's channel allows them. */

        fun pickRelease(releases: List<Release>, includePrereleases: Boolean): Release? =
            releases.firstOrNull { !it.draft && (includePrereleases || !it.prerelease) }

        /** Asset filter: plain text matches as substring, * is a wildcard. Case-insensitive. */
        fun matchesAssetPattern(name: String, pattern: String?): Boolean {
            val filter = pattern?.trim().orEmpty()
            if (filter.isEmpty()) return true
            if (!filter.contains('*')) return name.contains(filter, ignoreCase = true)
            val regex = filter.split('*').joinToString(".*") { Regex.escape(it) }
            return Regex(regex, RegexOption.IGNORE_CASE).matches(name)
        }

        /**
         * Pick the installable Android APK from a release: prefer the device
         * architecture/universal build (via the shared classifier) instead of
         * simply the largest file, and never pick Alpine/apk-tools packages.
         */
        fun selectApkAsset(
            assets: List<ReleaseAsset>,
            assetPattern: String? = null,
            supportedAbis: List<String> = deviceAbis(),
            pinnedVariant: String? = null
        ): ReleaseAsset? {
            val apks = assets.filter { asset ->
                asset.name.endsWith(".apk", ignoreCase = true) &&
                    ReleaseAssetClassifier.classify(asset.name).platform == ReleasePlatform.Android &&
                    !asset.name.contains("apk-tools", ignoreCase = true) &&
                    !asset.browserDownloadUrl.isNullOrBlank() &&
                    matchesAssetPattern(asset.name, assetPattern)
            }
            // A pinned variant wins over the automatic choice, so updates keep
            // the same kind of APK the user picked. If that variant is gone
            // from this release, fall back to the automatic choice instead of
            // blocking the update. A user file filter above stays strict.
            val pinned = pinnedVariant?.takeIf(String::isNotBlank)?.let { variant ->
                apks.filter { assetVariantKey(it.name) == variant }
            }.orEmpty()
            val pool = pinned.ifEmpty { apks }
            return ReleaseAssetClassifier.preferredAsset(pool, ReleasePlatform.Android, supportedAbis)
                ?: pool.maxByOrNull { it.size }
        }

        /** Device ABIs in preference order; empty when unavailable (unit tests). */
        fun deviceAbis(): List<String> =
            runCatching { android.os.Build.SUPPORTED_ABIS?.toList().orEmpty() }
                .getOrDefault(emptyList())

        /** Stable identity of one release file; null when nothing identifies it. */
        fun assetIdentity(assetId: Long?, name: String?, size: Long?, updatedAt: String?, digest: String?): String? {
            val parts = listOf(
                assetId?.takeIf { it != 0L }?.toString(),
                digest?.trim()?.lowercase()?.takeIf(String::isNotBlank),
                name?.takeIf(String::isNotBlank),
                size?.takeIf { it > 0 }?.toString(),
                updatedAt?.takeIf(String::isNotBlank)
            )
            if (parts.all { it == null }) return null
            return parts.joinToString("|") { it.orEmpty() }
        }

        fun assetIdentity(app: TrackedAppEntity): String? = assetIdentity(
            app.latestAssetId, app.latestAssetName, app.latestAssetSize,
            app.latestAssetUpdatedAt, app.latestAssetDigest
        )

        fun assetIdentity(asset: ReleaseAsset?): String? = asset?.let {
            assetIdentity(it.id, it.name, it.size, it.updatedAt, it.digest)
        }

        /**
         * True only when the same version's release file genuinely changed since the
         * last check: a trusted digest change, a new asset id, or size+updated time
         * both changing. First sighting, unchanged files, newer versions, and a file
         * the user skipped never count.
         */
        fun isRebuiltRelease(previous: TrackedAppEntity, version: String, asset: ReleaseAsset?): Boolean {
            if (asset == null) return false
            if (previous.latestVersionName.isNullOrBlank()) return false
            if (!sameVersion(previous.latestVersionName, version)) return false
            if (isNewerVersion(version, previous.installedVersionName)) return false
            val identity = assetIdentity(asset) ?: return false
            if (identity == previous.skippedAssetIdentity) return false
            val prevDigest = previous.latestAssetDigest?.trim()?.lowercase()?.takeIf(String::isNotBlank)
            val newDigest = asset.digest?.trim()?.lowercase()?.takeIf(String::isNotBlank)
            if (prevDigest != null && newDigest != null) return prevDigest != newDigest
            val prevId = previous.latestAssetId?.takeIf { it != 0L }
            val newId = asset.id.takeIf { it != 0L }
            if (prevId != null && newId != null) return prevId != newId
            val prevSize = previous.latestAssetSize?.takeIf { it > 0 }
            val newSize = asset.size.takeIf { it > 0 }
            return prevSize != null && newSize != null && prevSize != newSize &&
                !previous.latestAssetUpdatedAt.isNullOrBlank() &&
                !asset.updatedAt.isNullOrBlank() &&
                previous.latestAssetUpdatedAt != asset.updatedAt
        }

        fun sameVersion(a: String?, b: String?): Boolean {
            if (a.isNullOrBlank() || b.isNullOrBlank()) return false
            val na = parseVersion(a); val nb = parseVersion(b)
            if (na != null && nb != null) {
                // 1.2 and 1.2.0 are the same version.
                val length = maxOf(na.first.size, nb.first.size)
                val coreEqual = (0 until length).all {
                    na.first.getOrElse(it) { 0L } == nb.first.getOrElse(it) { 0L }
                }
                return coreEqual && na.second == nb.second
            }
            return a.trim().removePrefix("v").removePrefix("V") ==
                b.trim().removePrefix("v").removePrefix("V")
        }

        /** Honest verification wording: never "verified" before a trusted checksum check. */
        fun verificationLabel(digest: String?): String =
            if (!digest.isNullOrBlank() && digest.trim().lowercase().startsWith("sha256:"))
                "SHA-256 checksum available — verified after download"
            else "No trusted checksum — not verified"

        fun formatAssetSize(size: Long?): String {
            if (size == null || size <= 0) return "size unknown"
            val units = listOf("B", "KB", "MB", "GB")
            var value = size.toDouble(); var unit = 0
            while (value >= 1024 && unit < units.lastIndex) { value /= 1024; unit++ }
            return if (unit == 0) "$size B" else String.format(java.util.Locale.US, "%.1f %s", value, units[unit])
        }

        /** Chunk-wise natural ordering: digit runs compare numerically. */
        private fun compareNatural(a: String, b: String): Int {
            val chunk = Regex("\\d+|\\D+")
            val left = chunk.findAll(a).map { it.value }.toList()
            val right = chunk.findAll(b).map { it.value }.toList()
            for (index in 0 until minOf(left.size, right.size)) {
                val l = left[index]; val r = right[index]
                if (l == r) continue
                val ln = l.toLongOrNull(); val rn = r.toLongOrNull()
                return if (ln != null && rn != null) ln.compareTo(rn) else l.compareTo(r)
            }
            return left.size.compareTo(right.size)
        }

        /**
         * Parses real version strings and release tags, including a channel
         * label before the version (stable-1.2.3, beta_v2, release-2026.1, nightly-20261228 (Komi #1372: a nightly tag must not parse as unknown and read as a downgrade))
         * and real APK versionName suffixes (1.2.3 (45), 1.2.3+45).
         * A bare date-like or hash-like token is not treated as a version
         * unless it is the whole tag or follows a channel label.
         */
        private fun parseVersion(value: String): Pair<List<Long>, List<String>?>? {
            val raw = value.trim().substringBefore('(').trim()
            // Prefer a dotted version anywhere in the tag.
            val dotted = Regex("\\d+(\\.\\d+)+").find(raw)
            val candidate = when {
                dotted != null -> raw.substring(dotted.range.first)
                else -> {
                    // Single-number version after a channel label, e.g.
                    // stable-2, beta_v3, or a plain v2 tag.
                    val labelled = Regex(
                        "(?i)(?:^|[-_ ])(?:stable|beta|alpha|rc|release|channel|prod|production|final|nightly|dev|canary|snapshot|preview|insider|experimental|pre|v)[-_ ]?v?(\\d+)(?:[-+].*)?$"
                    ).find(raw)
                    val plain = Regex("(?i)^v?(\\d+)(?:[-+].*)?$").find(raw)
                    val number = labelled?.groupValues?.get(1) ?: plain?.groupValues?.get(1)
                        ?: return null
                    val suffix = raw.substringAfter(number, "")
                    number + suffix
                }
            }
            val normalized = candidate.removePrefix("v").removePrefix("V").substringBefore('+')
            val core = normalized.substringBefore('-')
            if (core.isBlank() || !core.matches(Regex("\\d+(\\.\\d+)*"))) return null
            val numbers = core.split('.').map { it.toLongOrNull() ?: return null }
            val pre = normalized.substringAfter('-', "").takeIf(String::isNotBlank)
                ?.split('.')?.map { it.trim() }?.filter(String::isNotBlank)
            return numbers to pre
        }

        private fun numericVersion(value: String): List<Long>? {
            val normalized = value.trim().removePrefix("v").removePrefix("V")
            val core = normalized.substringBefore('-').substringBefore('+')
            if (core.isBlank() || !core.matches(Regex("\\d+(\\.\\d+)*"))) return null
            return core.split('.').map { it.toLongOrNull() ?: return null }
        }
    }
}

/** GitHub Rock's own release source for automatic self-update checks. */
const val SELF_OWNER = "Sayanthrock-Developer"
const val SELF_REPOSITORY = "GitHub-Rock"
