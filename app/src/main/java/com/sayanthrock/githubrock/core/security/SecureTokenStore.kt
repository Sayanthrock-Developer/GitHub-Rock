package com.sayanthrock.githubrock.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.sayanthrock.githubrock.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

data class StoredTokens(
    val accessToken: String,
    val refreshToken: String?,
    val accessExpiresAtEpochSeconds: Long?,
    val refreshExpiresAtEpochSeconds: Long?
)

data class StoredAccount(
    val id: String,
    val login: String?,
    val name: String?,
    val avatarUrl: String?,
    val tokens: StoredTokens
)

interface TokenStore {
    fun read(): StoredTokens?
    fun save(tokens: StoredTokens)
    /** Save only if [accountId] still exists; never writes into another account. */
    fun saveForAccount(accountId: String, tokens: StoredTokens): Boolean = false
    fun clear()
    fun accounts(): List<StoredAccount> = emptyList()
    fun activeAccountId(): String? = accounts().firstOrNull()?.id
    fun addAccount(tokens: StoredTokens, login: String? = null, name: String? = null, avatarUrl: String? = null, activate: Boolean = true): String = error("Multi-account storage is not supported")
    fun updateActiveAccount(login: String, name: String?, avatarUrl: String?) {}
    fun switchAccount(accountId: String): Boolean = false
    fun removeAccount(accountId: String): Boolean = false
    fun setActiveOrganization(login: String?) {}
    fun activeOrganization(): String? = null
    fun guestMode(): Boolean = false
    fun setGuestMode(guest: Boolean) {}
}

@Singleton
class KeystoreTokenStore internal constructor(
    private val preferences: SharedPreferences,
    private val configuredClientId: String
) : TokenStore {
    @Inject constructor(@ApplicationContext context: Context) : this(
        preferences = EncryptedSharedPreferences.create(
            context,
            "github_rock_secure_tokens",
            MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        ),
        configuredClientId = BuildConfig.GITHUB_CLIENT_ID.trim()
    )

    override fun read(): StoredTokens? = activeAccount()?.tokens
    override fun save(tokens: StoredTokens) {
        val active = activeAccount()
        if (active == null) addAccount(tokens) else writeAccount(active.copy(tokens = tokens))
    }
    override fun saveForAccount(accountId: String, tokens: StoredTokens): Boolean {
        val account = accounts().firstOrNull { it.id == accountId } ?: return false
        writeAccount(account.copy(tokens = tokens))
        return true
    }
    // Session writes use commit(), not apply(): apply() only schedules the
    // disk write, so logging in and then closing/killing the app could lose
    // the saved session and force a fresh login on the next open. These
    // writes are infrequent (sign-in, refresh, account switch), so the
    // synchronous write is the right trade for reliable auto-login.
    override fun clear() { preferences.edit().clear().commit() }

    override fun accounts(): List<StoredAccount> {
        migrateLegacyIfNeeded()
        val count = preferences.getInt(KEY_COUNT, 0)
        return (0 until count).mapNotNull { index -> readAccount(idAt(index)) }
    }

    override fun activeAccountId(): String? {
        migrateLegacyIfNeeded()
        return preferences.getString(KEY_ACTIVE_ID, null)?.takeIf { id -> accounts().any { it.id == id } } ?: accounts().firstOrNull()?.id
    }

    override fun addAccount(tokens: StoredTokens, login: String?, name: String?, avatarUrl: String?, activate: Boolean): String {
        migrateLegacyIfNeeded()
        val normalizedLogin = login?.trim()?.removePrefix("@").takeIf { !it.isNullOrBlank() }
        // Re-adding the same signed-in account must not create a duplicate entry.
        val sameToken = accounts().firstOrNull { it.tokens.accessToken == tokens.accessToken }
        val sameLogin = normalizedLogin?.let { login ->
            accounts().firstOrNull { it.login.equals(login, ignoreCase = true) }
        }
        val id = sameLogin?.id ?: normalizedLogin?.lowercase() ?: sameToken?.id
            ?: "account-${System.currentTimeMillis()}"
        val existingIndex = accounts().indexOfFirst { it.id == id }
        val account = StoredAccount(id, normalizedLogin, name, avatarUrl, tokens)
        // One atomic commit for index + tokens + active/guest flags: dying
        // between separate writes could leave an indexed account with no
        // token, or a saved token that is not the active session.
        preferences.edit().apply {
            if (existingIndex < 0) {
                val count = preferences.getInt(KEY_COUNT, 0)
                putInt(KEY_COUNT, count + 1)
                putString(KEY_ID_PREFIX + count, id)
            }
            putAccount(account)
            if (activate) {
                putString(KEY_ACTIVE_ID, id)
                remove(KEY_ACTIVE_ORG)
                putBoolean(KEY_GUEST_MODE, false)
            }
        }.commit()
        return id
    }

    override fun updateActiveAccount(login: String, name: String?, avatarUrl: String?) {
        val active = activeAccount() ?: return
        val normalized = login.trim().removePrefix("@").ifBlank { active.login ?: active.id }
        // If this login was already saved under another entry, drop the stale
        // duplicate so one-tap switching shows each account once.
        accounts().filter { it.id != active.id && it.login.equals(normalized, ignoreCase = true) }
            .forEach { removeAccount(it.id) }
        preferences.edit().apply {
            putAccount(active.copy(login = normalized, name = name, avatarUrl = avatarUrl))
            putString(KEY_ACTIVE_ID, active.id)
        }.commit()
    }

    override fun switchAccount(accountId: String): Boolean {
        if (accounts().none { it.id == accountId }) return false
        preferences.edit().putString(KEY_ACTIVE_ID, accountId).remove(KEY_ACTIVE_ORG).putBoolean(KEY_GUEST_MODE, false).commit()
        return true
    }

    override fun removeAccount(accountId: String): Boolean {
        val current = accounts()
        if (current.none { it.id == accountId }) return false
        val remaining = current.filterNot { it.id == accountId }
        preferences.edit().apply {
            remove(KEY_ACCOUNT_PREFIX + encoded(accountId) + SUFFIX_LOGIN)
            remove(KEY_ACCOUNT_PREFIX + encoded(accountId) + SUFFIX_NAME)
            remove(KEY_ACCOUNT_PREFIX + encoded(accountId) + SUFFIX_AVATAR)
            remove(KEY_ACCOUNT_PREFIX + encoded(accountId) + SUFFIX_ACCESS)
            remove(KEY_ACCOUNT_PREFIX + encoded(accountId) + SUFFIX_REFRESH)
            remove(KEY_ACCOUNT_PREFIX + encoded(accountId) + SUFFIX_ACCESS_EXPIRY)
            remove(KEY_ACCOUNT_PREFIX + encoded(accountId) + SUFFIX_REFRESH_EXPIRY)
            putInt(KEY_COUNT, remaining.size)
            for (i in 0 until current.size) remove(KEY_ID_PREFIX + i)
            remaining.forEachIndexed { newIndex, account -> putString(KEY_ID_PREFIX + newIndex, account.id) }
            val activeId = preferences.getString(KEY_ACTIVE_ID, null)
            if (activeId == accountId) {
                if (remaining.isEmpty()) remove(KEY_ACTIVE_ID) else putString(KEY_ACTIVE_ID, remaining.first().id)
                remove(KEY_ACTIVE_ORG)
            }
        }.commit()
        return true
    }

    override fun setActiveOrganization(login: String?) {
        preferences.edit().putString(KEY_ACTIVE_ORG, login?.trim()?.removePrefix("@")?.takeIf { it.isNotBlank() }).commit()
    }
    override fun activeOrganization(): String? = preferences.getString(KEY_ACTIVE_ORG, null)
    override fun guestMode(): Boolean = preferences.getBoolean(KEY_GUEST_MODE, false)
    override fun setGuestMode(guest: Boolean) { preferences.edit().putBoolean(KEY_GUEST_MODE, guest).commit() }

    private fun activeAccount(): StoredAccount? = accounts().firstOrNull { it.id == activeAccountId() }

    private fun writeAccount(account: StoredAccount) {
        preferences.edit().apply { putAccount(account) }.commit()
    }

    private fun SharedPreferences.Editor.putAccount(account: StoredAccount) {
        val key = KEY_ACCOUNT_PREFIX + encoded(account.id)
        putString(key + SUFFIX_LOGIN, account.login)
        putString(key + SUFFIX_NAME, account.name)
        putString(key + SUFFIX_AVATAR, account.avatarUrl)
        putString(key + SUFFIX_ACCESS, account.tokens.accessToken)
        putString(key + SUFFIX_REFRESH, account.tokens.refreshToken)
        putLongOrRemove(key + SUFFIX_ACCESS_EXPIRY, account.tokens.accessExpiresAtEpochSeconds)
        putLongOrRemove(key + SUFFIX_REFRESH_EXPIRY, account.tokens.refreshExpiresAtEpochSeconds)
        putString(KEY_CLIENT_ID, configuredClientId)
    }

    private fun readAccount(id: String?): StoredAccount? {
        if (id.isNullOrBlank()) return null
        val key = KEY_ACCOUNT_PREFIX + encoded(id)
        val access = preferences.getString(key + SUFFIX_ACCESS, null) ?: return null
        val storedClientId = preferences.getString(KEY_CLIENT_ID, null)
        if (!isStoredClientIdCompatible(storedClientId, configuredClientId)) return null
        return StoredAccount(
            id = id,
            login = preferences.getString(key + SUFFIX_LOGIN, null),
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

    private fun migrateLegacyIfNeeded() {
        if (preferences.getInt(KEY_COUNT, 0) > 0) return
        val legacyAccess = preferences.getString(LEGACY_ACCESS, null) ?: return
        val storedClientId = preferences.getString(LEGACY_CLIENT_ID, null)
        if (!isStoredClientIdCompatible(storedClientId, configuredClientId)) {
            preferences.edit().clear().commit()
            return
        }
        val tokens = StoredTokens(
            accessToken = legacyAccess,
            refreshToken = preferences.getString(LEGACY_REFRESH, null),
            accessExpiresAtEpochSeconds = preferences.longOrNull(LEGACY_ACCESS_EXPIRY),
            refreshExpiresAtEpochSeconds = preferences.longOrNull(LEGACY_REFRESH_EXPIRY)
        )
        val account = "legacy-account"
        // Atomic: index, active id, migrated tokens and legacy-key removal
        // land together, so a kill mid-migration cannot strand the session.
        // KEY_CLIENT_ID is rewritten by putAccount, so it is not removed.
        preferences.edit().apply {
            putInt(KEY_COUNT, 1)
            putString(KEY_ID_PREFIX + 0, account)
            putString(KEY_ACTIVE_ID, account)
            remove(LEGACY_ACCESS)
            remove(LEGACY_REFRESH)
            remove(LEGACY_ACCESS_EXPIRY)
            remove(LEGACY_REFRESH_EXPIRY)
            putAccount(StoredAccount(account, null, null, null, tokens))
        }.commit()
    }

    private fun encoded(value: String): String = Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))
    private fun SharedPreferences.longOrNull(key: String): Long? = if (contains(key)) getLong(key, 0L) else null
    private fun SharedPreferences.Editor.putLongOrRemove(key: String, value: Long?) { if (value == null) remove(key) else putLong(key, value) }

    private companion object {
        const val KEY_CLIENT_ID = "oauth_client_id"
        const val KEY_COUNT = "account_count"
        const val KEY_ACTIVE_ID = "active_account_id"
        const val KEY_ACTIVE_ORG = "active_organization"
        const val KEY_GUEST_MODE = "guest_mode"
        const val KEY_ID_PREFIX = "account_id_"
        const val KEY_ACCOUNT_PREFIX = "account_"
        const val SUFFIX_LOGIN = "_login"
        const val SUFFIX_NAME = "_name"
        const val SUFFIX_AVATAR = "_avatar"
        const val SUFFIX_ACCESS = "_access"
        const val SUFFIX_REFRESH = "_refresh"
        const val SUFFIX_ACCESS_EXPIRY = "_access_expiry"
        const val SUFFIX_REFRESH_EXPIRY = "_refresh_expiry"
        const val LEGACY_ACCESS = "access_token"
        const val LEGACY_REFRESH = "refresh_token"
        const val LEGACY_ACCESS_EXPIRY = "access_expiry"
        const val LEGACY_REFRESH_EXPIRY = "refresh_expiry"
        const val LEGACY_CLIENT_ID = "oauth_client_id"
    }
}

internal fun isStoredClientIdCompatible(storedClientId: String?, configuredClientId: String): Boolean {
    val configured = configuredClientId.trim()
    // Backend-only builds have no embedded client id; their stored session must
    // still restore on the next launch instead of looking signed out.
    return configured.isBlank() || storedClientId == configured
}
