package com.sayanthrock.githubrock.core.network

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.add

/** Pure validation/formatting helpers for custom properties (unit tested). */
object CustomPropertyValidation {
    // GitHub: names may contain a-z A-Z 0-9 _ - $ #, max 75 chars, no spaces.
    private val nameRegex = Regex("^[A-Za-z0-9_\\-$#]{1,75}$")

    fun isValidName(name: String): Boolean = nameRegex.matches(name.trim())

    fun isValidValue(value: String): Boolean =
        value.length <= 75 && value.none { it == '"' || it.code < 0x20 || it.code > 0x7E }

    /** Parses comma/newline separated allowed values, de-duplicated, max 200. */
    fun parseAllowedValues(raw: String): List<String> =
        raw.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(200)

    /** Builds the JSON value for a property type from user text; null clears it. */
    fun valueElement(valueType: String, raw: String): JsonElement? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        return when (valueType) {
            "multi_select" -> buildJsonArray { parseAllowedValues(text).forEach { add(it) } }
            "true_false" -> JsonPrimitive(text.equals("true", ignoreCase = true))
            else -> JsonPrimitive(text)
        }
    }

    fun displayValue(element: JsonElement?): String = when (element) {
        null, JsonNull -> "—"
        is JsonArray -> element.joinToString(", ") { (it as? JsonPrimitive)?.content ?: it.toString() }
            .ifBlank { "—" }
        is JsonPrimitive -> element.content.ifBlank { "—" }
        else -> element.toString()
    }

    /** GitHub repository search qualifier for a custom property value. */
    fun searchQuery(org: String, propertyName: String, value: String): String {
        val v = value.trim()
        val qualifier = if (v.contains(' ')) "prop:$propertyName:\"$v\"" else "prop:$propertyName:$v"
        return "org:$org $qualifier"
    }

    fun typeLabel(valueType: String): String = when (valueType) {
        "string" -> "Text"
        "single_select" -> "Single select"
        "multi_select" -> "Multi select"
        "true_false" -> "True / false"
        "url" -> "URL"
        else -> valueType
    }
}
