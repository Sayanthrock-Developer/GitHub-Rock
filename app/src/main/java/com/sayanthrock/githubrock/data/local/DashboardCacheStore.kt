package com.sayanthrock.githubrock.data.local

import android.content.Context
import com.sayanthrock.githubrock.core.model.DashboardPayload
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Persists the latest connected dashboard snapshot per account (and optional
 * organization context) so returning launches and account switches render
 * immediately while fresh GitHub data loads in the background.
 */
@Singleton
class DashboardCacheStore internal constructor(
    private val cacheRoot: File,
    private val json: Json
) {
    @Inject constructor(
        @ApplicationContext context: Context,
        json: Json
    ) : this(File(context.filesDir, "dashboard_cache"), json)

    suspend fun read(accountId: String?, organization: String? = null): DashboardPayload? =
        withContext(Dispatchers.IO) {
            val file = cacheFile(accountId, organization) ?: return@withContext null
            if (!file.isFile) return@withContext null
            runCatching {
                json.decodeFromString(DashboardPayload.serializer(), file.readText())
            }.getOrNull()
        }

    suspend fun write(accountId: String?, organization: String? = null, payload: DashboardPayload) {
        withContext(Dispatchers.IO) {
            val file = cacheFile(accountId, organization) ?: return@withContext
            runCatching {
                file.parentFile?.mkdirs()
                val tmp = File(file.parentFile, "${file.name}.tmp")
                tmp.writeText(json.encodeToString(DashboardPayload.serializer(), payload))
                if (!tmp.renameTo(file)) {
                    file.writeText(tmp.readText())
                    tmp.delete()
                }
            }
        }
    }

    suspend fun clearAccount(accountId: String?) {
        withContext(Dispatchers.IO) {
            val dir = accountDir(accountId) ?: return@withContext
            runCatching { dir.deleteRecursively() }
        }
    }

    suspend fun clearAll() {
        withContext(Dispatchers.IO) {
            runCatching { cacheRoot.deleteRecursively() }
        }
    }

    private fun accountDir(accountId: String?): File? {
        val normalized = accountId?.trim()?.takeIf(String::isNotBlank) ?: return null
        return File(cacheRoot, sha256Hex(normalized))
    }

    private fun cacheFile(accountId: String?, organization: String?): File? {
        val dir = accountDir(accountId) ?: return null
        val orgKey = organization?.trim()?.removePrefix("@")?.lowercase()?.takeIf(String::isNotBlank) ?: "_personal"
        return File(dir, "${sha256Hex(orgKey)}.json")
    }

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
