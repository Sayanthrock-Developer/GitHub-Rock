package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.CreateReleaseRequest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** In-app release publishing: documented Create a release request fields. */
class ReleasePublishRequestTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }

    @Test
    fun publishImmediatelyEncodesDraftFalseTargetAndGeneratedNotes() {
        val encoded = json.encodeToString(
            CreateReleaseRequest(
                tagName = "v1.2.3",
                name = "Release 1.2.3",
                draft = false,
                prerelease = false,
                targetCommitish = "main",
                generateReleaseNotes = true
            )
        )
        assertTrue(encoded.contains("\"tag_name\":\"v1.2.3\""))
        assertTrue(encoded.contains("\"draft\":false"))
        assertTrue(encoded.contains("\"target_commitish\":\"main\""))
        assertTrue(encoded.contains("\"generate_release_notes\":true"))
    }

    @Test
    fun draftWithoutTargetOmitsTargetCommitish() {
        val encoded = json.encodeToString(CreateReleaseRequest(tagName = "v1.2.4"))
        assertTrue(encoded.contains("\"draft\":true"))
        assertTrue(encoded.contains("\"generate_release_notes\":false"))
        assertFalse(encoded.contains("target_commitish"))
    }
}
