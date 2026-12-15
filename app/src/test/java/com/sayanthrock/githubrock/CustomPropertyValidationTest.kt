package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.network.CustomPropertyValidation
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomPropertyValidationTest {
    @Test fun namesFollowGitHubRules() {
        assertTrue(CustomPropertyValidation.isValidName("team-owner_1"))
        assertFalse(CustomPropertyValidation.isValidName("has space"))
        assertFalse(CustomPropertyValidation.isValidName(""))
        assertFalse(CustomPropertyValidation.isValidName("x".repeat(76)))
    }

    @Test fun allowedValuesParsedAndDeduped() {
        assertEquals(
            listOf("prod", "staging"),
            CustomPropertyValidation.parseAllowedValues("prod, staging\nprod")
        )
    }

    @Test fun searchQueryUsesPropQualifier() {
        assertEquals(
            "org:acme prop:environment:prod",
            CustomPropertyValidation.searchQuery("acme", "environment", "prod")
        )
        assertEquals(
            "org:acme prop:team:\"core team\"",
            CustomPropertyValidation.searchQuery("acme", "team", "core team")
        )
    }

    @Test fun displayValueHandlesNullAndText() {
        assertEquals("—", CustomPropertyValidation.displayValue(null))
        assertEquals("prod", CustomPropertyValidation.displayValue(JsonPrimitive("prod")))
    }
}
