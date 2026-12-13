package com.sayanthrock.githubrock.data.local

import com.sayanthrock.githubrock.core.model.DashboardPayload
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.GitHubUser
import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.core.model.RateLimit
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class DashboardCacheStoreTest {
    private lateinit var tempDir: java.io.File
    private lateinit var store: DashboardCacheStore

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("dashboard-cache-test").toFile()
        store = DashboardCacheStore(
            cacheRoot = tempDir,
            json = Json {
                ignoreUnknownKeys = true
                explicitNulls = false
                encodeDefaults = true
            }
        )
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    private fun samplePayload(login: String, repoName: String) = DashboardPayload(
        profile = GitHubUser(login = login, id = 42L, name = "User $login"),
        rateLimit = RateLimit(limit = 5000, remaining = 4999, reset = 1_800_000_000L),
        repositories = listOf(
            GitHubRepositoryModel(
                id = 100L,
                name = repoName,
                fullName = "$login/$repoName",
                owner = Owner(login = login),
                stars = 12
            )
        )
    )

    @Test
    fun cachesAndRestoresDashboardPerAccountAndOrganization() = runBlocking {
        val personal = samplePayload("alice", "personal-app")
        val org = samplePayload("alice", "org-app")

        store.write("alice", null, personal)
        store.write("alice", "rock-org", org)

        assertEquals(personal, store.read("alice", null))
        assertEquals(org, store.read("alice", "rock-org"))
        assertNull(store.read("bob", null))
    }

    @Test
    fun clearAccountRemovesOnlyTargetAccountCache() = runBlocking {
        val alice = samplePayload("alice", "alice-repo")
        val bob = samplePayload("bob", "bob-repo")

        store.write("alice", null, alice)
        store.write("alice", "rock-org", alice)
        store.write("bob", null, bob)

        store.clearAccount("alice")

        assertNull(store.read("alice", null))
        assertNull(store.read("alice", "rock-org"))
        assertEquals(bob, store.read("bob", null))
    }
}
