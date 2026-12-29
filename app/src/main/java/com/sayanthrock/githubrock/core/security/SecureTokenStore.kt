package com.sayanthrock.githubrock.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.sayanthrock.githubrock.BuildConfig
import com.sayanthrock.githubrock.core.settings.safeGetBoolean
import com.sayanthrock.githubrock.core.settings.safeGetInt
import com.sayanthrock.githubrock.core.settings.safeGetLong
import com.sayanthrock.githubrock.core.settings.safeGetString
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
    val tokens: StoredTokens,
    /**
     * True after GitHub stopped accepting this session (expired/revoked).
     * The saved account itself is kept so the user can sign in again for
     * the same account; only explicit logout/remove deletes it.
     */
    val needsReauthentication: Boolean = false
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
    /** Keep the active account saved, but stop using its dead session. */
    fun markActiveAccountNeedsReauthentication(): Boolean = false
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
    private val lock = Any()
    private var cacheValid = false
    private var cachedAccounts: List<StoredAccount> = emptyList()
    private var cachedActiveAccountId: String? = null
    private var cachedActiveOrg: String? = null
    private var cachedGuestMode: Boolean? = null

    @Inject constructor(@ApplicationContext context: Context) : this(
        preferences = openEncryptedPrefs(context, "github_rock_secure_tokens"),
        configuredClientId = BuildConfig.GITHUB_CLIENT_ID.trim()
    )

    override fun read(): StoredTokens? =
        runCatching { activeAccount()?.takeUnless { it.needsReauthentication }?.tokens }.getOrNull()
    override fun save(tokens: StoredTokens) {
        synchronized(lock) {
            val active = activeAccountLocked()
            if (active == null) addAccountLocked(tokens, login = null, name = null, avatarUrl = null, activate = true)
            else {
                writeAccount(active.copy(tokens = tokens, needsReauthentication = false))
                invalidateCacheLocked()
            }
        }
    }
    override fun saveForAccount(accountId: String, tokens: StoredTokens): Boolean {
        synchronized(lock) {
            val account = accountsLocked().firstOrNull { it.id == accountId } ?: return false
            writeAccount(account.copy(tokens = tokens, needsReauthentication = false))
            invalidateCacheLocked()
            return true
        }
    }
    // Session writes use commit(), not apply(): apply() only schedules the
    // disk write, so logging in and then closing/killing the app could lose
    // the saved session and force a fresh login on the next open. These
    // writes are infrequent (sign-in, refresh, account switch), so the
    // synchronous write is the right trade for reliable auto-login.
    override fun clear() {
        synchronized(lock) {
            preferences.edit().clear().commit()
            invalidateCacheLocked()
        }
    }

    override fun accounts(): List<StoredAccount> = synchronized(lock) { accountsLocked() }

    override fun activeAccountId(): String? = synchronized(lock) { activeAccountIdLocked() }

    override fun addAccount(tokens: StoredTokens, login: String?, name: String?, avatarUrl: String?, activate: Boolean): String =
        synchronized(lock) { addAccountLocked(tokens, login, name, avatarUrl, activate) }

    override fun updateActiveAccount(login: String, name: String?, avatarUrl: String?) {
        synchronized(lock) {
            val active = activeAccountLocked() ?: return
            val normalized = login.trim().removePrefix("@").ifBlank { active.login ?: active.id }
            // If this login was already saved under another entry, drop the stale
            // duplicate so one-tap switching shows each account once.
            accountsLocked().filter { it.id != active.id && it.login.equals(normalized, ignoreCase = true) }
                .forEach { removeAccountLocked(it.id) }
            preferences.edit().apply {
                putAccount(active.copy(login = normalized, name = name, avatarUrl = avatarUrl, needsReauthentication = false))
                putString(KEY_ACTIVE_ID, active.id)
            }.commit()
            invalidateCacheLocked()
        }
    }

    override fun switchAccount(accountId: String): Boolean {
        synchronized(lock) {
            if (accountsLocked().none { it.id == accountId }) return false
            preferences.edit().putString(KEY_ACTIVE_ID, accountId).remove(KEY_ACTIVE_ORG).putBoolean(KEY_GUEST_MODE, false).commit()
            invalidateCacheLocked()
            return true
        }
    }

    override fun removeAccount(accountId: String): Boolean = synchronized(lock) { removeAccountLocked(accountId) }

    override fun markActiveAccountNeedsReauthentication(): Boolean {
        synchronized(lock) {
            val active = activeAccountLocked() ?: return false
            if (!active.needsReauthentication) {
                writeAccount(active.copy(needsReauthentication = true))
                invalidateCacheLocked()
            }
            return true
        }
    }

    override fun setActiveOrganization(login: String?) {
        synchronized(lock) {
            val cleaned = login?.trim()?.removePrefix("@")?.takeIf { it.isNotBlank() }
            preferences.edit().putString(KEY_ACTIVE_ORG, cleaned).commit()
            cachedActiveOrg = cleaned
        }
    }
    override fun activeOrganization(): String? = synchronized(lock) {
        cachedActiveOrg ?: preferences.safeGetString(KEY_ACTIVE_ORG, null).also { cachedActiveOrg = it }
    }
    override fun guestMode(): Boolean = synchronized(lock) {
        cachedGuestMode ?: preferences.safeGetBoolean(KEY_GUEST_MODE, false).also { cachedGuestMode = it }
    }
    override fun setGuestMode(guest: Boolean) {
        synchronized(lock) {
            preferences.edit().putBoolean(KEY_GUEST_MODE, guest).commit()
            cachedGuestMode = guest
        }
    }

    private fun invalidateCacheLocked() {
        cacheValid = false
        cachedAccounts = emptyList()
        cachedActiveAccountId = null
        cachedActiveOrg = null
        cachedGuestMode = null
    }

    private fun accountsLocked(): List<StoredAccount> {
        if (cacheValid) return cachedAccounts
        // Decrypt/type failures must degrade to guest/login, never crash:
        // every read below is safe-getter guarded, and the whole load is
        // still wrapped so one poisoned entry cannot kill startup.
        runCatching { migrateLegacyIfNeeded() }
        // Cap the stored count: a corrupt/huge account_count must not make
        // startup loop over thousands of decrypt attempts.
        val count = preferences.safeGetInt(KEY_COUNT, 0).coerceIn(0, MAX_ACCOUNTS)
        val loaded = (0 until count)
            .mapNotNull { index -> runCatching { readAccount(idAt(index)) }.getOrNull() }
            .distinctBy { it.id }
        val storedActiveId = preferences.safeGetString(KEY_ACTIVE_ID, null)
        cachedAccounts = loaded
        cachedActiveAccountId = storedActiveId?.takeIf { id -> loaded.any { it.id == id } } ?: loaded.firstOrNull()?.id
        cacheValid = true
        return loaded
    }

    private fun activeAccountIdLocked(): String? {
        accountsLocked()
        return cachedActiveAccountId
    }

    private fun activeAccountLocked(): StoredAccount? {
        val accounts = accountsLocked()
        val activeId = cachedActiveAccountId ?: return null
        return accounts.firstOrNull { it.id == activeId }
    }

    private fun addAccountLocked(tokens: StoredTokens, login: String?, name: String?, avatarUrl: String?, activate: Boolean): String {
        val existing = accountsLocked()
        val normalizedLogin = login?.trim()?.removePrefix("@").takeIf { !it.isNullOrBlank() }
        // Re-adding the same signed-in account must not create a duplicate entry.
        val sameToken = existing.firstOrNull { it.tokens.accessToken == tokens.accessToken }
        val sameLogin = normalizedLogin?.let { targetLogin ->
            existing.firstOrNull { it.login.equals(targetLogin, ignoreCase = true) }
        }
        val id = sameLogin?.id ?: normalizedLogin?.lowercase() ?: sameToken?.id
            ?: "account-${System.currentTimeMillis()}"
        val existingIndex = existing.indexOfFirst { it.id == id }
        val account = StoredAccount(id, normalizedLogin, name, avatarUrl, tokens)
        // One atomic commit for index + tokens + active/guest flags: dying
        // between separate writes could leave an indexed account with no
        // token, or a saved token that is not the active session.
        preferences.edit().apply {
            if (existingIndex < 0) {
                val count = preferences.safeGetInt(KEY_COUNT, 0).coerceIn(0, MAX_ACCOUNTS)
                putInt(KEY_COUNT, (count + 1).coerceAtMost(MAX_ACCOUNTS))
                putString(KEY_ID_PREFIX + count.coerceAtMost(MAX_ACCOUNTS - 1), id)
            }
            putAccount(account)
            if (activate) {
                putString(KEY_ACTIVE_ID, id)
                remove(KEY_ACTIVE_ORG)
                putBoolean(KEY_GUEST_MODE, false)
            }
        }.commit()
        invalidateCacheLocked()
        return id
    }

    private fun removeAccountLocked(accountId: String): Boolean {
        val current = accountsLocked()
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
            remove(KEY_ACCOUNT_PREFIX + encoded(accountId) + SUFFIX_NEEDS_REAUTH)
            putInt(KEY_COUNT, remaining.size)
            for (i in 0 until current.size) remove(KEY_ID_PREFIX + i)
            remaining.forEachIndexed { newIndex, account -> putString(KEY_ID_PREFIX + newIndex, account.id) }
            val activeId = preferences.safeGetString(KEY_ACTIVE_ID, null)
            if (activeId == accountId) {
                if (remaining.isEmpty()) remove(KEY_ACTIVE_ID) else putString(KEY_ACTIVE_ID, remaining.first().id)
                remove(KEY_ACTIVE_ORG)
            }
        }.commit()
        invalidateCacheLocked()
        return true
    }

    private fun activeAccount(): StoredAccount? = synchronized(lock) { activeAccountLocked() }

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
        putBoolean(key + SUFFIX_NEEDS_REAUTH, account.needsReauthentication)
        putString(KEY_CLIENT_ID, configuredClientId)
    }

    private fun readAccount(id: String?): StoredAccount? {
        if (id.isNullOrBlank()) return null
        val key = KEY_ACCOUNT_PREFIX + encoded(id)
        val access = preferences.safeGetString(key + SUFFIX_ACCESS, null) ?: return null
        val storedClientId = preferences.safeGetString(KEY_CLIENT_ID, null)
        if (!isStoredClientIdCompatible(storedClientId, configuredClientId)) return null
        return StoredAccount(
            id = id,
            login = preferences.safeGetString(key + SUFFIX_LOGIN, null),
            name = preferences.safeGetString(key + SUFFIX_NAME, null),
            avatarUrl = preferences.safeGetString(key + SUFFIX_AVATAR, null),
            tokens = StoredTokens(
                accessToken = access,
                refreshToken = preferences.safeGetString(key + SUFFIX_REFRESH, null),
                accessExpiresAtEpochSeconds = preferences.longOrNull(key + SUFFIX_ACCESS_EXPIRY),
                refreshExpiresAtEpochSeconds = preferences.longOrNull(key + SUFFIX_REFRESH_EXPIRY)
            ),
            needsReauthentication = preferences.safeGetBoolean(key + SUFFIX_NEEDS_REAUTH, false)
        )
    }

    private fun idAt(index: Int): String? = preferences.safeGetString(KEY_ID_PREFIX + index, null)

    private fun migrateLegacyIfNeeded() {
        if (preferences.safeGetInt(KEY_COUNT, 0) > 0) return
        val legacyAccess = preferences.safeGetString(LEGACY_ACCESS, null) ?: return
        val storedClientId = preferences.safeGetString(LEGACY_CLIENT_ID, null)
        if (!isStoredClientIdCompatible(storedClientId, configuredClientId)) {
            preferences.edit().clear().commit()
            return
        }
        val tokens = StoredTokens(
            accessToken = legacyAccess,
            refreshToken = preferences.safeGetString(LEGACY_REFRESH, null),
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
    private fun SharedPreferences.longOrNull(key: String): Long? = runCatching { if (contains(key)) safeGetLong(key, 0L) else null }.getOrNull()
    private fun SharedPreferences.Editor.putLongOrRemove(key: String, value: Long?) { if (value == null) remove(key) else putLong(key, value) }

    internal companion object {
        fun openEncryptedPrefs(context: Context, fileName: String): SharedPreferences {
            fun createOnce(): SharedPreferences {
                val masterKey = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                return EncryptedSharedPreferences.create(
                    context,
                    fileName,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            }
            return runCatching { createOnce() }.getOrElse {
                // Android Keystore can throw AEADBadTagException / KeyStoreException after backup restore or OS keyset drift.
                // Purge the unreadable encrypted file and retry once; if hardware Keystore still fails, keep secrets in RAM only.
                runCatching { context.deleteSharedPreferences(fileName) }
                runCatching { createOnce() }.getOrElse { VolatileInMemoryPreferences() }
            }
        }

        const val KEY_CLIENT_ID = "oauth_client_id"
        const val KEY_COUNT = "account_count"
        const val MAX_ACCOUNTS = 32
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
        const val SUFFIX_NEEDS_REAUTH = "_needs_reauth"
        const val LEGACY_ACCESS = "access_token"
        const val LEGACY_REFRESH = "refresh_token"
        const val LEGACY_ACCESS_EXPIRY = "access_expiry"
        const val LEGACY_REFRESH_EXPIRY = "refresh_expiry"
        const val LEGACY_CLIENT_ID = "oauth_client_id"
    }
}

internal class VolatileInMemoryPreferences : SharedPreferences {
    private val map = java.util.concurrent.ConcurrentHashMap<String, Any?>()
    override fun getAll(): MutableMap<String, *> = HashMap(map)
    override fun getString(key: String, defValue: String?): String? = map[key] as? String ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? = map[key] as? MutableSet<String> ?: defValues
    override fun getInt(key: String, defValue: Int): Int = map[key] as? Int ?: defValue
    override fun getLong(key: String, defValue: Long): Long = map[key] as? Long ?: defValue
    override fun getFloat(key: String, defValue: Float): Float = map[key] as? Float ?: defValue
    override fun getBoolean(key: String, defValue: Boolean): Boolean = map[key] as? Boolean ?: defValue
    override fun contains(key: String): Boolean = map.containsKey(key)
    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val pending = HashMap<String, Any?>()
        private var clearAll = false
        override fun putString(key: String, value: String?): SharedPreferences.Editor = apply { pending[key] = value }
        override fun putStringSet(key: String, values: MutableSet<String>?): SharedPreferences.Editor = apply { pending[key] = values }
        override fun putInt(key: String, value: Int): SharedPreferences.Editor = apply { pending[key] = value }
        override fun putLong(key: String, value: Long): SharedPreferences.Editor = apply { pending[key] = value }
        override fun putFloat(key: String, value: Float): SharedPreferences.Editor = apply { pending[key] = value }
        override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor = apply { pending[key] = value }
        override fun remove(key: String): SharedPreferences.Editor = apply { pending[key] = null }
        override fun clear(): SharedPreferences.Editor = apply { clearAll = true }
        override fun commit(): Boolean { apply(); return true }
        override fun apply() {
            if (clearAll) map.clear()
            pending.forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
        }
    }
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
}

internal fun isStoredClientIdCompatible(storedClientId: String?, configuredClientId: String): Boolean {
    val configured = configuredClientId.trim()
    // Backend-only builds have no embedded client id; their stored session must
    // still restore on the next launch instead of looking signed out.
    return configured.isBlank() || storedClientId == configured
}
