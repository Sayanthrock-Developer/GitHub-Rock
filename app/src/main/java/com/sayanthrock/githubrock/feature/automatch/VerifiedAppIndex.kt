package com.sayanthrock.githubrock.feature.automatch

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Coordinator hook: if Features 1-6 ship a verified index, implement this
 *  and pass it to AutoMatchRepository; F-Droid/IzzyOnDroid remain fallbacks. */
fun interface VerifiedIndexProvider {
    suspend fun entries(): List<VerifiedIndexEntry>
}

/**
 * F-Droid + IzzyOnDroid index-v1 metadata (packageName -> sourceCode URL).
 * NOTE: index-v1.json is the unsigned form; it is used only to *suggest*
 * matches that the user must confirm, never to auto-trust/install.
 * Responses are cached in filesDir for 24h; failures degrade to cache/empty.
 */
class FdroidIndexProvider(private val context: Context) : VerifiedIndexProvider {

    override suspend fun entries(): List<VerifiedIndexEntry> = withContext(Dispatchers.IO) {
        val fdroid = load("fdroid", "https://f-droid.org/repo/index-v1.json", IndexSource.FDROID)
        val izzy = load("izzy", "https://apt.izzysoft.de/fdroid/repo/index-v1.json", IndexSource.IZZYONDROID)
        (fdroid + izzy).distinctBy { it.packageName.lowercase() + "|" + (it.sourceRepoUrl ?: "") }
    }

    private fun load(name: String, url: String, source: IndexSource): List<VerifiedIndexEntry> {
        val cache = File(context.filesDir, "automatch-$name-index.json")
        val fresh = cache.isFile && System.currentTimeMillis() - cache.lastModified() < 24 * 60 * 60 * 1000L
        val text = if (fresh) runCatching { cache.readText() }.getOrNull()
            else fetch(url)?.also { runCatching { cache.writeText(it) } }
                ?: runCatching { cache.readText() }.getOrNull()
        return text?.let { parseIndexV1(it, source) } ?: emptyList()
    }

    private fun fetch(url: String): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000; readTimeout = 30_000
            setRequestProperty("User-Agent", "GitHub-Rock")
        }
        try {
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } finally { conn.disconnect() }
    }.getOrNull()

    companion object {
        /** Pure parser for index-v1 shape: {apps:[{packageName,name,sourceCode,...}],
         *  packages:{pkg:[{versionName, signer?}]}} — tolerant of missing fields. */
        fun parseIndexV1(json: String, source: IndexSource): List<VerifiedIndexEntry> = runCatching {
            val root = JSONObject(json)
            val apps = root.optJSONArray("apps") ?: return emptyList()
            val packages = root.optJSONObject("packages")
            buildList {
                for (i in 0 until apps.length()) {
                    val app = apps.optJSONObject(i) ?: continue
                    val pkg = app.optString("packageName").takeIf { it.isNotBlank() } ?: continue
                    val latest = packages?.optJSONArray(pkg)?.optJSONObject(0)
                    add(VerifiedIndexEntry(
                        packageName = pkg,
                        appName = app.optString("name").takeIf { it.isNotBlank() },
                        sourceRepoUrl = app.optString("sourceCode").takeIf { it.isNotBlank() }
                            ?: app.optString("webSite").takeIf { it.isNotBlank() },
                        source = source,
                        signerSha256 = latest?.optString("signer")?.takeIf { it.isNotBlank() },
                        latestVersionName = latest?.optString("versionName")?.takeIf { it.isNotBlank() }
                    ))
                }
            }
        }.getOrDefault(emptyList())
    }
}
