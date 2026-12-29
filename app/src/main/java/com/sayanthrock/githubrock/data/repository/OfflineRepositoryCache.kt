package com.sayanthrock.githubrock.data.repository

import android.content.Context
import com.sayanthrock.githubrock.core.model.GitHubIssue
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.security.TokenStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Last successful repository hub load, kept for offline reading. */
@Serializable
data class OfflineHubSnapshot(
    val savedAtEpochMillis: Long,
    val repository: GitHubRepositoryModel,
    val readme: String? = null,
    val releases: List<Release> = emptyList()
)

/** First page of one issue list ("open" or "closed"), kept for offline reading. */
@Serializable
data class OfflineIssuesSnapshot(
    val savedAtEpochMillis: Long,
    val state: String,
    val issues: List<GitHubIssue> = emptyList()
)

/**
 * True only for a transport failure (no connection, timeout, DNS). HTTP
 * answers such as 403/404 are never offline failures: the server replied,
 * so a saved copy must not mask revoked private access or a deleted repo.
 */
internal fun Throwable.isOfflineSnapshotFailure(): Boolean = this is IOException

internal fun offlineSavedCopyLabel(
    savedAtEpochMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault()
): String {
    val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy, h:mm a", Locale.ENGLISH)
    val time = formatter.format(Instant.ofEpochMilli(savedAtEpochMillis).atZone(zoneId))
    return "Offline — saved copy from $time"
}

/**
 * File-based JSON snapshots in `filesDir/offline-cache/`, following the
 * feed-cache pattern in FeedDataRepository. No Room migration is involved.
 *
 * Safety rules:
 * - Snapshots belong to one account scope (the active account, or guest).
 *   The first cache access after the scope changes deletes every snapshot
 *   from the previous scope, so a private repository saved under one
 *   account is never readable under another. Logout also clears eagerly.
 * - File names are hashes; owner/repo/account never appear in plain text.
 * - At most [MAX_REPOSITORIES] repositories are kept, least recently used
 *   first out. Corrupt or mismatched files are deleted, never shown.
 */
@Singleton
class OfflineRepositoryCache internal constructor(
    private val rootDir: File,
    private val scopeProvider: () -> String,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        tokenStore: TokenStore
    ) : this(
        rootDir = File(context.filesDir, DIRECTORY_NAME),
        scopeProvider = {
            if (tokenStore.guestMode()) GUEST_SCOPE
            else tokenStore.activeAccountId()?.let { "account:$it" } ?: GUEST_SCOPE
        }
    )

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val lock = Any()

    suspend fun saveHub(
        repository: GitHubRepositoryModel,
        readme: String?,
        releases: List<Release>
    ) = withContext(Dispatchers.IO) {
        val snapshot = OfflineHubSnapshot(nowMillis(), repository, readme, releases)
        writeSnapshot(
            fileName = fileName(repository.owner.login, repository.name, "hub"),
            body = json.encodeToString(snapshot)
        )
    }

    suspend fun hubSnapshot(owner: String, repo: String): OfflineHubSnapshot? =
        withContext(Dispatchers.IO) {
            readSnapshot(fileName(owner, repo, "hub")) { body ->
                json.decodeFromString<OfflineHubSnapshot>(body)
                    .takeIf { it.repository.fullName.equals("$owner/$repo", ignoreCase = true) }
            }
        }

    suspend fun saveIssues(owner: String, repo: String, state: String, issues: List<GitHubIssue>) =
        withContext(Dispatchers.IO) {
            val snapshot = OfflineIssuesSnapshot(nowMillis(), state, issues)
            writeSnapshot(
                fileName = fileName(owner, repo, "issues-$state"),
                body = json.encodeToString(snapshot)
            )
        }

    suspend fun issuesSnapshot(owner: String, repo: String, state: String): OfflineIssuesSnapshot? =
        withContext(Dispatchers.IO) {
            readSnapshot(fileName(owner, repo, "issues-$state")) { body ->
                json.decodeFromString<OfflineIssuesSnapshot>(body).takeIf { it.state == state }
            }
        }

    /** Deletes every snapshot. Called on logout and account-context switches. */
    fun clearAll() {
        synchronized(lock) {
            rootDir.listFiles()?.forEach { child -> runCatching { child.deleteRecursively() } }
        }
    }

    private fun fileName(owner: String, repo: String, kind: String): String {
        val repoKey = sha256("${scopeProvider()}|${owner.lowercase()}/${repo.lowercase()}")
        return "$repoKey.$kind.json"
    }

    private fun writeSnapshot(fileName: String, body: String) {
        if (body.length > MAX_SNAPSHOT_CHARS) return
        synchronized(lock) {
            ensureScopeLocked()
            runCatching {
                rootDir.mkdirs()
                val target = File(rootDir, fileName)
                val temp = File(rootDir, "$fileName.tmp")
                temp.writeText(body)
                if (!temp.renameTo(target)) {
                    target.writeText(body)
                    temp.delete()
                }
                target.setLastModified(nowMillis())
            }
            pruneLocked(keepRepoKey = fileName.substringBefore('.'))
        }
    }

    private fun <T> readSnapshot(fileName: String, decode: (String) -> T?): T? =
        synchronized(lock) {
            ensureScopeLocked()
            val file = File(rootDir, fileName)
            if (!file.isFile) return@synchronized null
            val snapshot = runCatching { decode(file.readText()) }.getOrNull()
            if (snapshot == null) {
                runCatching { file.delete() }
                null
            } else {
                // Reading counts as use for the LRU cap; the saved-at time
                // inside the snapshot is untouched, so the banner stays honest.
                runCatching { file.setLastModified(nowMillis()) }
                snapshot
            }
        }

    /**
     * If the account scope changed since snapshots were written (account
     * switch, guest switch, new sign-in), delete them before any read or
     * write. A missing marker with files present is treated the same way:
     * unknown ownership is never shown.
     */
    private fun ensureScopeLocked() {
        val marker = File(rootDir, SCOPE_MARKER)
        val current = sha256(scopeProvider())
        val recorded = runCatching { marker.takeIf { it.isFile }?.readText()?.trim() }.getOrNull()
        if (recorded == current) return
        rootDir.listFiles()?.forEach { child -> runCatching { child.deleteRecursively() } }
        runCatching {
            rootDir.mkdirs()
            marker.writeText(current)
        }
    }

    private fun pruneLocked(keepRepoKey: String) {
        val files = rootDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?: return
        val byRepo = files.groupBy { it.name.substringBefore('.') }
        if (byRepo.size <= MAX_REPOSITORIES) return
        val oldestFirst = byRepo.entries
            .filter { it.key != keepRepoKey }
            .sortedBy { entry -> entry.value.maxOf { it.lastModified() } }
        var excess = byRepo.size - MAX_REPOSITORIES
        for ((_, repoFiles) in oldestFirst) {
            if (excess <= 0) break
            repoFiles.forEach { runCatching { it.delete() } }
            excess--
        }
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    companion object {
        const val DIRECTORY_NAME = "offline-cache"
        const val MAX_REPOSITORIES = 20
        private const val GUEST_SCOPE = "guest"
        private const val SCOPE_MARKER = ".scope"
        // A snapshot bigger than this (huge README/release notes) is simply
        // not saved; the live screen is unaffected.
        private const val MAX_SNAPSHOT_CHARS = 8_388_608
    }
}
