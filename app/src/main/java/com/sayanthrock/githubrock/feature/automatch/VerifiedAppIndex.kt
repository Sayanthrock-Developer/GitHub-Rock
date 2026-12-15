package com.sayanthrock.githubrock.feature.automatch

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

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
        // kotlinx.serialization (not org.json) so this parser also runs in
        // local JVM unit tests, where android.jar org.json is a stub that
        // throws "not mocked" (no testImplementation org.json, no
        // returnDefaultValues in app/build.gradle.kts).
        fun parseIndexV1(json: String, source: IndexSource): List<VerifiedIndexEntry> = runCatching {
            val root = Json.parseToJsonElement(json) as? JsonObject ?: return emptyList()
            val apps = root["apps"] as? JsonArray ?: return emptyList()
            val packages = root["packages"] as? JsonObject
            fun JsonObject?.str(key: String): String? =
                (this?.get(key) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            buildList {
                for (element in apps) {
                    val app = element as? JsonObject ?: continue
                    val pkg = app.str("packageName") ?: continue
                    val latest = (packages?.get(pkg) as? JsonArray)
                        ?.firstOrNull() as? JsonObject
                    add(VerifiedIndexEntry(
                        packageName = pkg,
                        appName = app.str("name"),
                        sourceRepoUrl = app.str("sourceCode") ?: app.str("webSite"),
                        source = source,
                        signerSha256 = latest.str("signer"),
                        latestVersionName = latest.str("versionName")
                    ))
                }
            }
        }.getOrDefault(emptyList())
    }
}
