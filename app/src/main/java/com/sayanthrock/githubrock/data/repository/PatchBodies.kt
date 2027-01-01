package com.sayanthrock.githubrock.data.repository

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * PATCH bodies that must send explicit JSON nulls to clear a field.
 * The shared Json config omits nulls, so typed requests with null
 * milestone/name/body would silently keep the old GitHub values.
 */
internal object PatchBodies {
    fun issueState(state: String): JsonObject = buildJsonObject { put("state", state) }

    fun issueMetadata(labels: List<String>, assignees: List<String>, milestone: Int?): JsonObject =
        buildJsonObject {
            put("labels", JsonArray(labels.map(::JsonPrimitive)))
            put("assignees", JsonArray(assignees.map(::JsonPrimitive)))
            if (milestone == null) put("milestone", JsonNull) else put("milestone", milestone)
        }

    fun label(name: String, color: String, description: String): JsonObject =
        buildJsonObject {
            put("name", name)
            put("color", color)
            if (description.isBlank()) put("description", JsonNull) else put("description", description)
        }

    fun milestone(title: String, state: String, description: String, dueOn: String?): JsonObject =
        buildJsonObject {
            put("title", title)
            put("state", state)
            if (description.isBlank()) put("description", JsonNull) else put("description", description)
            if (dueOn == null) put("due_on", JsonNull) else put("due_on", dueOn)
        }

    fun release(name: String, body: String, draft: Boolean, prerelease: Boolean): JsonObject =
        buildJsonObject {
            if (name.isBlank()) put("name", JsonNull) else put("name", name)
            if (body.isBlank()) put("body", JsonNull) else put("body", body)
            put("draft", draft)
            put("prerelease", prerelease)
        }
}
