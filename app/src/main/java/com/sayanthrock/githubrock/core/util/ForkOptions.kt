package com.sayanthrock.githubrock.core.util

import retrofit2.HttpException

/** Pure helpers for the Fork options sheet: validation, clone commands, errors. */
object ForkOptions {
    private val namePattern = Regex("^[A-Za-z0-9._-]+$")

    fun isValidRepositoryName(name: String): Boolean {
        val trimmed = name.trim()
        return trimmed.isNotEmpty() && trimmed != "." && trimmed != ".." &&
            !trimmed.endsWith(".git", ignoreCase = true) && namePattern.matches(trimmed)
    }

    fun httpsCloneUrl(fullName: String, cloneUrl: String): String =
        cloneUrl.takeIf(String::isNotBlank) ?: "https://github.com/$fullName.git"

    fun sshCloneUrl(fullName: String, sshUrl: String): String =
        sshUrl.takeIf(String::isNotBlank) ?: "git@github.com:$fullName.git"

    fun cliCloneCommand(fullName: String): String = "gh repo clone $fullName"

    fun friendlyError(error: Throwable, action: String): String {
        val code = (error as? HttpException)?.code()
        return when (code) {
            401 -> "Sign in with GitHub first. Guest mode cannot $action."
            403 -> "GitHub refused this. You may not have permission to $action, or forking is disabled for this repository."
            404 -> "Repository not found, or it is private and your account cannot access it."
            409 -> "Sync conflict: your fork has changes that conflict with upstream. Resolve them on GitHub, then sync again."
            422 -> "GitHub could not $action. The name may already exist for that owner, or a private repository cannot be forked there."
            else -> error.message?.takeIf(String::isNotBlank) ?: "Unable to $action. Try again."
        }
    }
}
