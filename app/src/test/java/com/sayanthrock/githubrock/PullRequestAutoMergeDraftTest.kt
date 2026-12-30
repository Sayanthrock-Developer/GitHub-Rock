package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.PullRequestDetail
import com.sayanthrock.githubrock.core.model.PullRequestSummary
import com.sayanthrock.githubrock.data.repository.PullRequestGraphQl
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PullRequestAutoMergeDraftTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun summaryDecodesNodeIdAndAutoMerge() {
        val pull = json.decodeFromString<PullRequestSummary>(
            """
            {
              "id": 1,
              "node_id": "PR_kwDOExample123",
              "number": 7,
              "title": "Add thing",
              "state": "open",
              "draft": false,
              "user": { "login": "octocat" },
              "auto_merge": { "enabled_by": { "login": "octocat" }, "merge_method": "squash" }
            }
            """.trimIndent()
        )
        assertEquals("PR_kwDOExample123", pull.nodeId)
        assertEquals("squash", pull.autoMerge?.mergeMethod)

        val off = json.decodeFromString<PullRequestSummary>(
            """{"id":2,"number":8,"title":"Other","state":"open","draft":true,"user":{"login":"octocat"},"auto_merge":null}"""
        )
        assertTrue(off.draft)
        assertNull(off.autoMerge)
    }

    @Test
    fun detailDecodesNodeIdDraftAndAutoMerge() {
        val detail = json.decodeFromString<PullRequestDetail>(
            """
            {
              "id": 1, "node_id": "PR_kwDOExample123", "number": 7, "title": "Add thing",
              "state": "open", "draft": true, "user": { "login": "octocat" },
              "head": { "label": "octocat:feature", "ref": "feature", "sha": "abc" },
              "base": { "label": "octocat:main", "ref": "main", "sha": "def" },
              "auto_merge": null
            }
            """.trimIndent()
        )
        assertEquals("PR_kwDOExample123", detail.nodeId)
        assertTrue(detail.draft)
        assertNull(detail.autoMerge)
    }

    @Test
    fun draftMutationsUseOfficialGraphQlFields() {
        assertTrue(
            PullRequestGraphQl.draftMutation("PR_1", draft = true)
                .contains("convertPullRequestToDraft(input: {pullRequestId: \"PR_1\"})")
        )
        assertTrue(
            PullRequestGraphQl.draftMutation("PR_1", draft = false)
                .contains("markPullRequestReadyForReview(input: {pullRequestId: \"PR_1\"})")
        )
    }

    @Test
    fun autoMergeMutationsUseOfficialGraphQlFieldsAndMethod() {
        val enable = PullRequestGraphQl.autoMergeMutation("PR_1", enabled = true, method = "squash")
        assertTrue(enable.contains("enablePullRequestAutoMerge"))
        assertTrue(enable.contains("mergeMethod: SQUASH"))
        val disable = PullRequestGraphQl.autoMergeMutation("PR_1", enabled = false, method = "merge")
        assertTrue(disable.contains("disablePullRequestAutoMerge"))
        assertFalse(disable.contains("enablePullRequestAutoMerge"))
    }

    @Test
    fun unsafeNodeIdIsRejected() {
        try {
            PullRequestGraphQl.draftMutation("PR_1\"} evil", draft = true)
            fail("Unsafe node id must be rejected")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message!!.contains("pull request id"))
        }
    }

    @Test
    fun mutationResponsesAreConfirmedFromGitHubData() {
        val draftData: JsonObject = buildJsonObject {
            putJsonObject("convertPullRequestToDraft") {
                putJsonObject("pullRequest") { put("isDraft", true) }
            }
        }
        assertEquals(true, PullRequestGraphQl.draftFromResponse(draftData, draft = true))
        assertNull(PullRequestGraphQl.draftFromResponse(null, draft = true))

        val autoMergeData: JsonObject = buildJsonObject {
            putJsonObject("enablePullRequestAutoMerge") {
                putJsonObject("pullRequest") {
                    putJsonObject("autoMergeRequest") { put("mergeMethod", "MERGE") }
                }
            }
        }
        assertEquals(true, PullRequestGraphQl.autoMergeEnabledFromResponse(autoMergeData, enabled = true))

        val disabledData: JsonObject = buildJsonObject {
            putJsonObject("disablePullRequestAutoMerge") {
                putJsonObject("pullRequest") { put("autoMergeRequest", null as String?) }
            }
        }
        assertEquals(false, PullRequestGraphQl.autoMergeEnabledFromResponse(disabledData, enabled = false))
    }

    @Test
    fun repositorySettingOffIsAnHonestError() {
        val message = PullRequestGraphQl.friendlyMutationError(
            "Auto-merge is not allowed for this repository",
            "turn on auto-merge"
        )
        assertTrue(message.contains("Allow auto-merge"))
        assertTrue(message.contains("repository settings"))

        val permission = PullRequestGraphQl.friendlyMutationError(
            "Resource not accessible by integration",
            "turn on auto-merge"
        )
        assertTrue(permission.contains("Resource not accessible"))
    }
}
