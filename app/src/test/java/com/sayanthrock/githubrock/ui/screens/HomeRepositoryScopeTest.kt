package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Owner
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeRepositoryScopeTest {
    private fun repo(owner: String, private: Boolean = false) = GitHubRepositoryModel(
        id = owner.hashCode().toLong(), name = "r", fullName = "$owner/r",
        owner = Owner(owner), private = private
    )

    @Test
    fun myIncludesOwnAndOrgPublicExcludesBoth() {
        val orgs = listOf("Sayanthrock-Developer")
        assertTrue(isHomeMyRepository(repo("SayanthRock"), "sayanthrock", orgs))
        assertTrue(isHomeMyRepository(repo("Sayanthrock-Developer"), "SayanthRock", orgs))
        assertFalse(isHomeMyRepository(repo("octocat"), "SayanthRock", orgs))
        assertFalse(isHomePublicRepository(repo("SayanthRock"), "SayanthRock", orgs))
        assertFalse(isHomePublicRepository(repo("Sayanthrock-Developer"), "SayanthRock", orgs))
        assertTrue(isHomePublicRepository(repo("octocat"), "SayanthRock", orgs))
        assertFalse(isHomePublicRepository(repo("octocat", private = true), "SayanthRock", orgs))
    }
}
