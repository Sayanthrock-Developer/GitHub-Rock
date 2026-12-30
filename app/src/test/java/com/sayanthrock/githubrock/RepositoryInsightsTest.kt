package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.PopularPath
import com.sayanthrock.githubrock.core.model.PopularReferrer
import com.sayanthrock.githubrock.core.model.RepositoryInsightsPolicy
import com.sayanthrock.githubrock.core.model.TrafficClones
import com.sayanthrock.githubrock.core.model.TrafficViews
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Repository Insights: real GitHub traffic shapes, honest permission errors. */
class RepositoryInsightsTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Test
    fun decodesViewsAndClones() {
        val views = json.decodeFromString<TrafficViews>(
            """{"count":42,"uniques":17,"views":[{"timestamp":"2026-12-29T00:00:00Z","count":5,"uniques":3}]}"""
        )
        assertEquals(42, views.count)
        assertEquals(17, views.uniques)
        assertEquals(5, views.views.single().count)

        val clones = json.decodeFromString<TrafficClones>(
            """{"count":9,"uniques":4,"clones":[{"timestamp":"2026-12-29T00:00:00Z","count":2,"uniques":1}]}"""
        )
        assertEquals(9, clones.count)
        assertEquals(1, clones.clones.single().uniques)
    }

    @Test
    fun decodesPopularPathsAndReferrers() {
        val paths = json.decodeFromString<List<PopularPath>>(
            """[{"path":"/o/r","title":"o/r","count":20,"uniques":8}]"""
        )
        assertEquals("/o/r", paths.single().path)
        assertEquals(20, paths.single().count)

        val referrers = json.decodeFromString<List<PopularReferrer>>(
            """[{"referrer":"Google","count":11,"uniques":6}]"""
        )
        assertEquals("Google", referrers.single().referrer)
        assertEquals(6, referrers.single().uniques)
    }

    @Test
    fun permissionErrorIsHonestAndNeverZeroes() {
        val message = RepositoryInsightsPolicy.trafficErrorMessage(403)
        assertTrue(message.contains("push (admin/write) access"))
        assertTrue(message.contains("No numbers are shown"))
        assertTrue(RepositoryInsightsPolicy.trafficErrorMessage(401).contains("Sign in"))
        assertTrue(RepositoryInsightsPolicy.trafficErrorMessage(500).contains("HTTP 500"))
    }
}
