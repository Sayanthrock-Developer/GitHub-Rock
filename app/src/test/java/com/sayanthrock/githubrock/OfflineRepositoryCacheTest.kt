package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.GitHubIssue
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.data.repository.OfflineRepositoryCache
import com.sayanthrock.githubrock.data.repository.isOfflineSnapshotFailure
import com.sayanthrock.githubrock.data.repository.offlineSavedCopyLabel
import java.io.IOException
import java.net.UnknownHostException
import java.time.ZoneId
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class OfflineRepositoryCacheTest {

    private fun repository(owner: String = "octo", name: String = "demo") = GitHubRepositoryModel(
        id = 42L,
        name = name,
        fullName = "$owner/$name",
        owner = Owner(owner),
        description = "Demo",
        private = true,
        defaultBranch = "main"
    )

    private fun issue(number: Int, state: String = "open") = GitHubIssue(
        id = number.toLong(),
        number = number,
        title = "Issue $number",
        state = state,
        body = "Body $number",
        user = Owner("octo")
    )

    @Test
    fun `hub and issues snapshots round trip`() = runBlocking {
        val dir = createTempDirectory("offline-cache-test").toFile()
        try {
            var now = 1_700_000_000_000L
            val cache = OfflineRepositoryCache(dir, { "account:1" }) { now }
            cache.saveHub(repository(), "# Readme", listOf(Release(id = 7L, tagName = "v1.0")))
            cache.saveIssues("octo", "demo", "open", listOf(issue(1), issue(2)))
            cache.saveIssues("octo", "demo", "closed", listOf(issue(3, "closed")))

            now += 60_000L
            val hub = cache.hubSnapshot("Octo", "Demo")
            assertNotNull(hub)
            assertEquals("octo/demo", hub!!.repository.fullName)
            assertTrue(hub.repository.private)
            assertEquals("# Readme", hub.readme)
            assertEquals(listOf("v1.0"), hub.releases.map { it.tagName })
            assertEquals(1_700_000_000_000L, hub.savedAtEpochMillis)

            assertEquals(listOf(1, 2), cache.issuesSnapshot("octo", "demo", "open")!!.issues.map { it.number })
            assertEquals(listOf(3), cache.issuesSnapshot("octo", "demo", "closed")!!.issues.map { it.number })
            assertNull(cache.hubSnapshot("octo", "other"))
            // Owner/repo/account never appear in plain text file names.
            assertTrue(dir.listFiles()!!.none { it.name.contains("octo") || it.name.contains("account") })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `account switch clears previous snapshots before any read`() = runBlocking {
        val dir = createTempDirectory("offline-cache-scope").toFile()
        try {
            var scope = "account:1"
            val cache = OfflineRepositoryCache(dir, { scope }) { 1_000L }
            cache.saveHub(repository(), "secret readme", emptyList())
            assertNotNull(cache.hubSnapshot("octo", "demo"))

            scope = "account:2"
            assertNull(cache.hubSnapshot("octo", "demo"))
            assertTrue(dir.listFiles()!!.none { it.name.endsWith(".json") })

            // Switching back does not resurrect the deleted private copy.
            scope = "account:1"
            assertNull(cache.hubSnapshot("octo", "demo"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `clearAll removes every snapshot`() = runBlocking {
        val dir = createTempDirectory("offline-cache-clear").toFile()
        try {
            val cache = OfflineRepositoryCache(dir, { "guest" }) { 1_000L }
            cache.saveHub(repository(), "readme", emptyList())
            cache.saveIssues("octo", "demo", "open", listOf(issue(1)))
            cache.clearAll()
            assertNull(cache.hubSnapshot("octo", "demo"))
            assertNull(cache.issuesSnapshot("octo", "demo", "open"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `lru cap keeps newest twenty repositories`() = runBlocking {
        val dir = createTempDirectory("offline-cache-lru").toFile()
        try {
            var now = 0L
            val cache = OfflineRepositoryCache(dir, { "guest" }) { now }
            repeat(OfflineRepositoryCache.MAX_REPOSITORIES + 5) { index ->
                now = 1_000L + index
                cache.saveHub(repository(name = "repo$index"), "readme $index", emptyList())
                cache.saveIssues("octo", "repo$index", "open", listOf(issue(index + 1)))
            }
            // Oldest five repositories (hub + issues together) are gone.
            repeat(5) { index ->
                assertNull(cache.hubSnapshot("octo", "repo$index"))
                assertNull(cache.issuesSnapshot("octo", "repo$index", "open"))
            }
            assertNotNull(cache.hubSnapshot("octo", "repo5"))
            assertNotNull(cache.hubSnapshot("octo", "repo24"))
            val repoKeys = dir.listFiles()!!
                .filter { it.name.endsWith(".json") }
                .map { it.name.substringBefore('.') }
                .distinct()
            assertEquals(OfflineRepositoryCache.MAX_REPOSITORIES, repoKeys.size)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `corrupt snapshot is deleted and never shown`() = runBlocking {
        val dir = createTempDirectory("offline-cache-corrupt").toFile()
        try {
            val cache = OfflineRepositoryCache(dir, { "guest" }) { 1_000L }
            cache.saveHub(repository(), "readme", emptyList())
            val file = dir.listFiles()!!.single { it.name.endsWith(".hub.json") }
            file.writeText("{not json")
            assertNull(cache.hubSnapshot("octo", "demo"))
            assertFalse(file.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `only transport failures fall back to a saved copy`() {
        assertTrue(UnknownHostException("no dns").isOfflineSnapshotFailure())
        assertTrue(IOException("timeout").isOfflineSnapshotFailure())
        // The server answered: 404/403 must stay visible, never masked.
        assertFalse(HttpException(Response.error<Any>(404, "".toResponseBody(null))).isOfflineSnapshotFailure())
        assertFalse(HttpException(Response.error<Any>(403, "".toResponseBody(null))).isOfflineSnapshotFailure())
        assertFalse(IllegalStateException("bug").isOfflineSnapshotFailure())
    }

    @Test
    fun `saved copy label shows the saved time`() {
        val label = offlineSavedCopyLabel(0L, ZoneId.of("UTC"))
        assertEquals("Offline — saved copy from 01 Jan 1970, 12:00 AM", label)
    }
}
