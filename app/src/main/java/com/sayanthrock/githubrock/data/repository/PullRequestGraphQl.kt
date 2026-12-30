package com.sayanthrock.githubrock.data.repository

import java.util.Locale
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Real GitHub GraphQL mutations for pull-request draft state and auto-merge.
 * REST has no endpoint for either, so these use the official GraphQL fields
 * `convertPullRequestToDraft`, `markPullRequestReadyForReview`,
 * `enablePullRequestAutoMerge` and `disablePullRequestAutoMerge`.
 * Nothing here fakes a result: callers must check the mutation response and
 * GitHub's own errors (repository setting off, no write access, blocked PR)
 * are shown to the user as honest errors.
 */
object PullRequestGraphQl {

    /** Node ids come from GitHub REST (`node_id`); reject anything unexpected before inlining. */
    fun requireNodeId(nodeId: String): String {
        val id = nodeId.trim()
        check(id.isNotEmpty() && id.all { it.isLetterOrDigit() || it == '_' || it == '-' || it == '=' }) {
            "GitHub did not return a pull request id. Refresh and try again."
        }
        return id
    }

    fun draftMutation(nodeId: String, draft: Boolean): String {
        val id = requireNodeId(nodeId)
        val field = if (draft) "convertPullRequestToDraft" else "markPullRequestReadyForReview"
        return "mutation { $field(input: {pullRequestId: \"$id\"}) { pullRequest { isDraft } } }"
    }

    fun autoMergeMutation(nodeId: String, enabled: Boolean, method: String): String {
        val id = requireNodeId(nodeId)
        if (!enabled) {
            return "mutation { disablePullRequestAutoMerge(input: {pullRequestId: \"$id\"}) " +
                "{ pullRequest { autoMergeRequest { mergeMethod } } } }"
        }
        val mergeMethod = when (method.trim().lowercase(Locale.ROOT)) {
            "merge" -> "MERGE"
            "squash" -> "SQUASH"
            "rebase" -> "REBASE"
            else -> error("Use merge, squash, or rebase")
        }
        return "mutation { enablePullRequestAutoMerge(input: {pullRequestId: \"$id\", " +
            "mergeMethod: $mergeMethod}) { pullRequest { autoMergeRequest { mergeMethod } } } }"
    }

    /** Confirmed `isDraft` from the mutation response, or null when GitHub did not confirm. */
    fun draftFromResponse(data: JsonObject?, draft: Boolean): Boolean? {
        val field = if (draft) "convertPullRequestToDraft" else "markPullRequestReadyForReview"
        val pullRequest = (data?.get(field) as? JsonObject)?.get("pullRequest") as? JsonObject
        return pullRequest?.get("isDraft")?.jsonPrimitive?.booleanOrNull
    }

    /** Confirmed auto-merge on/off from the mutation response, or null when unconfirmed. */
    fun autoMergeEnabledFromResponse(data: JsonObject?, enabled: Boolean): Boolean? {
        val field = if (enabled) "enablePullRequestAutoMerge" else "disablePullRequestAutoMerge"
        val pullRequest = (data?.get(field) as? JsonObject)?.get("pullRequest") as? JsonObject ?: return null
        val request = pullRequest["autoMergeRequest"]
        return request != null && request !is JsonNull
    }

    /** Turns GitHub's GraphQL error into an honest, actionable message. Never hides the reason. */
    fun friendlyMutationError(raw: String?, action: String): String {
        val message = raw?.trim().orEmpty()
        val lower = message.lowercase(Locale.ROOT)
        return when {
            "auto-merge is not allowed" in lower || "auto merge is not allowed" in lower ->
                "Auto-merge is not allowed for this repository. A repository admin must turn on " +
                    "\"Allow auto-merge\" in the repository settings on GitHub first."
            "not authorized" in lower || "permission" in lower || "must have write" in lower ->
                "GitHub refused permission to $action. You need write access to this repository" +
                    if (message.isNotEmpty()) " ($message)" else "."
            message.isNotEmpty() -> "GitHub could not $action: $message"
            else -> "GitHub could not $action. Refresh and try again."
        }
    }
}
