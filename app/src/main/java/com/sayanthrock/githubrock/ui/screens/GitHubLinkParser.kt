package com.sayanthrock.githubrock.ui.screens

import java.net.URLDecoder
import java.nio.charset.StandardCharsets

sealed interface GitHubLinkTarget {
    val label: String
    data class Repository(val owner: String, val repo: String) : GitHubLinkTarget {
        override val label get() = "Open repository $owner/$repo"
    }
    data class Release(val owner: String, val repo: String, val tag: String) : GitHubLinkTarget {
        override val label get() = "Open release $tag · $owner/$repo"
    }
    data class IssueOrPull(val owner: String, val repo: String, val number: Int, val isPullRequest: Boolean, val url: String) : GitHubLinkTarget {
        override val label get() = "Open ${if (isPullRequest) "pull request" else "issue"} #$number · $owner/$repo"
    }
    data class Profile(val login: String) : GitHubLinkTarget {
        override val label get() = "Open profile @$login"
    }
}

private val ownerRegex = Regex("[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?")
private val repoRegex = Regex("[A-Za-z0-9._-]{1,100}")
private val reserved = setOf("search","explore","settings","notifications","login","join","marketplace","topics","trending","collections","events","sponsors","features","pricing","about","orgs","users","apps","new","import","codespaces","dashboard","pulls","issues")

fun parseGitHubLink(raw: String): GitHubLinkTarget? {
    var value = raw.trim().trim('<','>','"','\'')
    if (value.isBlank() || value.contains(' ')) return null
    if (value.startsWith("@")) {
        val login = value.drop(1)
        return if (ownerRegex.matches(login)) GitHubLinkTarget.Profile(login) else null
    }
    value = value.removePrefix("git@github.com:").removePrefix("ssh://git@github.com/")
    val isUrl = value.contains("github.com/", ignoreCase = true) || value.startsWith("github.com/", true)
    val path = if (isUrl) {
        val after = value.substringAfter("github.com/", "")
        if (after.isBlank()) return null
        after.substringBefore('?').substringBefore('#')
    } else value.substringBefore('?').substringBefore('#')
    val parts = path.split('/').filter { it.isNotBlank() }.map {
        runCatching { URLDecoder.decode(it, StandardCharsets.UTF_8.name()) }.getOrDefault(it)
    }
    if (parts.isEmpty()) return null
    if (parts.size == 1) {
        val login = parts[0]
        return if (isUrl && ownerRegex.matches(login) && login.lowercase() !in reserved) GitHubLinkTarget.Profile(login) else null
    }
    val owner = parts[0]
    val repo = parts[1].removeSuffix(".git")
    if (!ownerRegex.matches(owner) || owner.lowercase() in reserved || !repoRegex.matches(repo) || repo == "." || repo == "..") return null
    if (!isUrl && parts.size > 2) return null
    return when {
        parts.size >= 5 && parts[2] == "releases" && parts[3] == "tag" ->
            GitHubLinkTarget.Release(owner, repo, parts.drop(4).joinToString("/"))
        parts.size >= 4 && (parts[2] == "issues" || parts[2] == "pull") -> {
            val number = parts[3].toIntOrNull() ?: return GitHubLinkTarget.Repository(owner, repo)
            val kind = if (parts[2] == "pull") "pull" else "issues"
            GitHubLinkTarget.IssueOrPull(owner, repo, number, parts[2] == "pull", "https://github.com/$owner/$repo/$kind/$number")
        }
        else -> GitHubLinkTarget.Repository(owner, repo)
    }
}
