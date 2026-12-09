package com.sayanthrock.githubrock.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.sayanthrock.githubrock.data.auth.GitLabUser
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

data class GitLabStoredAccount(
    val id: String,
    val username: String,
    val name: String?,
    val avatarUrl: String?,
    val tokens: StoredTokens
)

/**
 * Encrypted storage for connected GitLab accounts.
 *
 * Kept separate from the GitHub [TokenStore] so a GitLab session can never be
 * sent to the GitHub API (and vice versa), while both account lists can be
 * managed side by side in the account switcher.
 */
@Singleton
class GitLabAccountStore internal constructor(
    private val preferences: SharedPreferences
) {
    @Inject constructor(@ApplicationContext context: Context) : this(
        EncryptedSharedPreferences.create(
            context,
            "github_rock_gitlab_accounts",
            MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    )

    fun accounts(): List<GitLabStoredAccount> {
        val count = preferences.getInt(KEY_COUNT, 0)
        return (0 until count).mapNotNull { index -> readAccount(idAt(index)) }
    }

    fun activeAccountId(): String? =
        preferences.getString(KEY_ACTIVE_ID, null)?.takeIf { id -> accounts().any { it.id == id } }
            ?: accounts().firstOrNull()?.id

    fun activeAccount(): GitLabStoredAccount? = accounts().firstOrNull { it.id == activeAccountId() }

    fun addAccount(user: GitLabUser, tokens: StoredTokens): GitLabStoredAccount {
        val username = user.username.trim().removePrefix("@")
        require(username.isNotBlank()) { "GitLab username is missing." }
        val id = username.lowercase()
        val account = GitLabStoredAccount(id, username, user.name, user.avatarUrl, tokens)
        if (accounts().none { it.id == id }) {
            val count = preferences.getInt(KEY_COUNT, 0)
            preferences.edit().putInt(KEY_COUNT, count + 1).putString(KEY_ID_PREFIX + count, id).apply()
        }
        writeAccount(account)
        preferences.edit().putString(KEY_ACTIVE_ID, id).apply()
        return account
    }

    fun switchAccount(accountId: String): Boolean {
        if (accounts().none { it.id == accountId }) return false
        preferences.edit().putString(KEY_ACTIVE_ID, accountId).apply()
        return true
    }

    fun updateTokens(accountId: String, tokens: StoredTokens): Boolean {
        val account = accounts().firstOrNull { it.id == accountId } ?: return false
        writeAccount(account.copy(tokens = tokens))
        return true
    }

    fun removeAccount(accountId: String): Boolean {
        val current = accounts()
        if (current.none { it.id == accountId }) return false
        val remaining = current.filterNot { it.id == accountId }
        val key = KEY_ACCOUNT_PREFIX + encoded(accountId)
        preferences.edit().apply {
            remove(key + SUFFIX_USERNAME)
            remove(key + SUFFIX_NAME)
            remove(key + SUFFIX_AVATAR)
            remove(key + SUFFIX_ACCESS)
            remove(key + SUFFIX_REFRESH)
            remove(key + SUFFIX_ACCESS_EXPIRY)
            remove(key + SUFFIX_REFRESH_EXPIRY)
            putInt(KEY_COUNT, remaining.size)
            for (i in current.indices) remove(KEY_ID_PREFIX + i)
            remaining.forEachIndexed { index, account -> putString(KEY_ID_PREFIX + index, account.id) }
            if (preferences.getString(KEY_ACTIVE_ID, null) == accountId) {
                if (remaining.isEmpty()) remove(KEY_ACTIVE_ID)
                else putString(KEY_ACTIVE_ID, remaining.first().id)
            }
        }.apply()
        return true
    }

    private fun writeAccount(account: GitLabStoredAccount) {
        val key = KEY_ACCOUNT_PREFIX + encoded(account.id)
        preferences.edit().apply {
            putString(key + SUFFIX_USERNAME, account.username)
            putString(key + SUFFIX_NAME, account.name)
            putString(key + SUFFIX_AVATAR, account.avatarUrl)
            putString(key + SUFFIX_ACCESS, account.tokens.accessToken)
            putString(key + SUFFIX_REFRESH, account.tokens.refreshToken)
            putLongOrRemove(key + SUFFIX_ACCESS_EXPIRY, account.tokens.accessExpiresAtEpochSeconds)
            putLongOrRemove(key + SUFFIX_REFRESH_EXPIRY, account.tokens.refreshExpiresAtEpochSeconds)
        }.apply()
    }

    private fun readAccount(id: String?): GitLabStoredAccount? {
        if (id.isNullOrBlank()) return null
        val key = KEY_ACCOUNT_PREFIX + encoded(id)
        val access = preferences.getString(key + SUFFIX_ACCESS, null) ?: return null
        val username = preferences.getString(key + SUFFIX_USERNAME, null) ?: return null
        return GitLabStoredAccount(
            id = id,
            username = username,
            name = preferences.getString(key + SUFFIX_NAME, null),
            avatarUrl = preferences.getString(key + SUFFIX_AVATAR, null),
            tokens = StoredTokens(
                accessToken = access,
                refreshToken = preferences.getString(key + SUFFIX_REFRESH, null),
                accessExpiresAtEpochSeconds = preferences.longOrNull(key + SUFFIX_ACCESS_EXPIRY),
                refreshExpiresAtEpochSeconds = preferences.longOrNull(key + SUFFIX_REFRESH_EXPIRY)
            )
        )
    }

    private fun idAt(index: Int): String? = preferences.getString(KEY_ID_PREFIX + index, null)

    private fun encoded(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun SharedPreferences.longOrNull(key: String): Long? =
        if (contains(key)) getLong(key, 0L) else null

    private fun SharedPreferences.Editor.putLongOrRemove(key: String, value: Long?) {
        if (value == null) remove(key) else putLong(key, value)
    }

    private companion object {
        const val KEY_COUNT = "gitlab_account_count"
        const val KEY_ACTIVE_ID = "gitlab_active_account_id"
        const val KEY_ID_PREFIX = "gitlab_account_id_"
        const val KEY_ACCOUNT_PREFIX = "gitlab_account_"
        const val SUFFIX_USERNAME = "_username"
        const val SUFFIX_NAME = "_name"
        const val SUFFIX_AVATAR = "_avatar"
        const val SUFFIX_ACCESS = "_access"
        const val SUFFIX_REFRESH = "_refresh"
        const val SUFFIX_ACCESS_EXPIRY = "_access_expiry"
        const val SUFFIX_REFRESH_EXPIRY = "_refresh_expiry"
    }
}
