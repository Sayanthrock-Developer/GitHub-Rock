package com.sayanthrock.githubrock.core.download

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Real probe result for one mirror. [millis] is measured, never estimated. */
data class MirrorProbeResult(val id: String, val millis: Long?) {
    val isUp: Boolean get() = millis != null
    fun label(isFastest: Boolean): String = when {
        millis == null -> "(down)"
        isFastest -> "$millis ms from you · fastest"
        else -> "$millis ms from you"
    }
}

/**
 * Times mirrors with a lightweight ranged GET of a small public GitHub file.
 * A plain client is used on purpose: no Authorization/Cookie can ever be sent
 * to a mirror, and redirects are followed only to https targets by OkHttp's
 * default same-protocol handling plus [MirrorSafeDownloadInterceptor].
 */
object MirrorProbe {
    const val PROBE_ORIGINAL_URL = "https://raw.githubusercontent.com/hunshcn/gh-proxy/master/README.md"
    private const val JSDELIVR_PROBE_URL = "https://fastly.jsdelivr.net/gh/hunshcn/gh-proxy@master/README.md"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .addNetworkInterceptor(MirrorSafeDownloadInterceptor())
            .build()
    }

    /** Probe URL for a selection id, or null when it cannot be probed. */
    fun probeUrl(id: String, customPrefix: String): String? = when (id) {
        DownloadMirror.DIRECT_ID -> PROBE_ORIGINAL_URL
        DownloadMirror.CUSTOM_ID -> {
            if (DownloadMirror.validatePrefix(customPrefix) != null) null
            else if (DownloadMirror.URL_PLACEHOLDER in customPrefix) {
                customPrefix.trim().replace(DownloadMirror.URL_PLACEHOLDER, PROBE_ORIGINAL_URL)
            } else customPrefix.trim().trimEnd('/') + "/" + PROBE_ORIGINAL_URL
        }
        "fastly_jsdelivr_net" -> JSDELIVR_PROBE_URL
        else -> DownloadMirror.presetById(id)?.prefix?.let { it + PROBE_ORIGINAL_URL }
    }

    suspend fun probe(id: String, customPrefix: String): MirrorProbeResult = withContext(Dispatchers.IO) {
        val url = probeUrl(id, customPrefix) ?: return@withContext MirrorProbeResult(id, null)
        val started = System.nanoTime()
        val millis = runCatching {
            val request = Request.Builder().url(url)
                .header("User-Agent", "GitHub-Rock/1.0")
                .header("Range", "bytes=0-0")
                .build()
            client.newCall(request).execute().use { response ->
                val type = response.body?.contentType()?.toString()?.lowercase().orEmpty()
                // An HTML page is a proxy error/home page, not the file: down.
                if ((response.code == 200 || response.code == 206) && !type.contains("text/html")) {
                    (System.nanoTime() - started) / 1_000_000
                } else null
            }
        }.getOrNull()
        MirrorProbeResult(id, millis)
    }

    /** Times Direct + every community mirror (+ Custom when valid) in parallel. */
    suspend fun probeAll(customPrefix: String): List<MirrorProbeResult> = coroutineScope {
        val ids = buildList {
            add(DownloadMirror.DIRECT_ID)
            addAll(DownloadMirror.communityPresets.map { it.id })
            if (DownloadMirror.validatePrefix(customPrefix) == null) add(DownloadMirror.CUSTOM_ID)
        }
        ids.map { async { probe(it, customPrefix) } }.awaitAll()
    }

    /** Fastest usable id from real results; jsDelivr cannot serve release assets. */
    fun fastestId(results: List<MirrorProbeResult>): String? = results
        .asSequence()
        .filter { it.isUp && it.id != "fastly_jsdelivr_net" }
        .mapNotNull { result -> result.millis?.let { result.id to it } }
        .minByOrNull { it.second }
        ?.first
}
