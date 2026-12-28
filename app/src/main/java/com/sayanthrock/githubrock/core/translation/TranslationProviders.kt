// Selectable free translator providers; only providers verified working are listed.
package com.sayanthrock.githubrock.core.translation

import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Selectable free, no-key translation providers for the translator feature.
 *
 * Only providers verified with real HTTP requests on 2026-12-23 are listed:
 *  - [OnDevice] ML Kit (already in the app; offline after model download;
 *    covers en/hi/ta/te/kn but not Malayalam).
 *  - [Yandex] and [DuckDuckGo] via public Mozhi instances
 *    (translate.projectsegfau.lt, mozhi.aryak.me), which returned correct
 *    translations for en->ml/hi/ta/te/kn and ml->en in testing.
 *
 * Tested but NOT listed because they did not return a correct translation
 * from the test network: Google translate_a (HTTP 302 to a "sorry" page),
 * MyMemory (HTTP 429, free daily quota exhausted for the test IP),
 * LibreTranslate public instances (timeouts / HTTP 403) and Lingva
 * instances (Cloudflare / 502 / 503 / timeouts). The existing
 * [GoogleTranslationService] network path is unchanged for the rest of
 * the app; it is simply not offered as a selectable translator provider
 * until it can be re-verified.
 */
enum class TranslatorProvider(
    val id: String,
    val label: String,
    val description: String,
) {
    Auto(
        id = "auto",
        label = "Auto (recommended)",
        description = "On-device first when supported, then Yandex, then DuckDuckGo.",
    ),
    OnDevice(
        id = "on_device",
        label = "On-device (ML Kit)",
        description = "Free and offline after the language model downloads. " +
            "Does not support Malayalam, so Malayalam falls back to a network provider.",
    ),
    Yandex(
        id = "yandex",
        label = "Yandex (free)",
        description = "Free, no key, via a public Mozhi instance. Supports Malayalam.",
    ),
    DuckDuckGo(
        id = "duckduckgo",
        label = "DuckDuckGo (free)",
        description = "Free, no key, via a public Mozhi instance. Supports Malayalam.",
    ),
    ;

    companion object {
        fun fromStored(value: String?): TranslatorProvider =
            entries.firstOrNull { it.id == value || it.name == value } ?: Auto
    }
}

/** Persisted translator choices; every field is editable at any time. */
data class TranslatorSettings(
    val provider: TranslatorProvider = TranslatorProvider.Auto,
    val targetLanguage: String = "ml",
    val autoTranslate: Boolean = false,
) {
    val normalizedTargetLanguage: String
        get() = GoogleTranslationService.normalizeLanguageCode(targetLanguage)

    companion object {
        /** Target languages offered by the translator, in display order. */
        val targetLanguages: List<TranslationLanguage> = listOf(
            TranslationLanguage("ml", "Malayalam"),
            TranslationLanguage("en", "English"),
            TranslationLanguage("hi", "Hindi"),
            TranslationLanguage("ta", "Tamil"),
            TranslationLanguage("te", "Telugu"),
            TranslationLanguage("kn", "Kannada"),
        )

        fun isOfferedTarget(tag: String): Boolean =
            targetLanguages.any {
                it.code == GoogleTranslationService.normalizeLanguageCode(tag)
            }
    }
}

data class TranslatorResult(
    val text: String,
    val providerUsed: TranslatorProvider,
    val targetLanguage: String,
)

/**
 * Translates with the selected provider first, then falls back through the
 * remaining verified providers, so one provider being down, rate-limited or
 * not covering a language (ML Kit has no Malayalam) does not break the
 * feature. The provider that actually produced the result is reported in
 * [TranslatorResult.providerUsed].
 */
@Singleton
class TranslatorService @Inject constructor(
    private val googleTranslationService: GoogleTranslationService,
) {
    suspend fun translate(
        text: String,
        settings: TranslatorSettings,
        sourceLanguage: String? = null,
    ): TranslatorResult {
        val target = settings.normalizedTargetLanguage
        if (text.isBlank()) {
            return TranslatorResult(text, settings.provider, target)
        }
        val source = sourceLanguage
            ?.let { GoogleTranslationService.normalizeLanguageCode(it) }
            ?: googleTranslationService.detectLanguage(text)
        if (source != null && source.equals(target, ignoreCase = true)) {
            return TranslatorResult(text, settings.provider, target)
        }

        var lastFailure: TranslationException? = null
        for (provider in fallbackChain(settings.provider)) {
            try {
                val translated = translateWith(provider, text, target, source)
                if (!translated.isNullOrBlank()) {
                    return TranslatorResult(translated, provider, target)
                }
                // Null means "this provider cannot do this pair" (for
                // example ML Kit with Malayalam): try the next provider.
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: TranslationException) {
                lastFailure = failure
            }
        }
        throw lastFailure ?: TranslationException(
            "Translation is not available for this language pair right now.",
            retryable = true,
        )
    }

    private suspend fun translateWith(
        provider: TranslatorProvider,
        text: String,
        target: String,
        source: String?,
    ): String? = when (provider) {
        TranslatorProvider.Auto -> null // Expanded by fallbackChain().
        TranslatorProvider.OnDevice ->
            if (source == null) {
                null
            } else {
                googleTranslationService.translateOnDevice(text, target, source)
            }
        TranslatorProvider.Yandex ->
            translateViaMozhi(engine = "yandex", text = text, target = target, source = source)
        TranslatorProvider.DuckDuckGo ->
            translateViaMozhi(engine = "duckduckgo", text = text, target = target, source = source)
    }

    private suspend fun translateViaMozhi(
        engine: String,
        text: String,
        target: String,
        source: String?,
    ): String = withContext(Dispatchers.IO) {
        // GET URLs must stay short, so chunk more conservatively than the
        // existing network path.
        buildString {
            for (chunk in GoogleTranslationService.chunkText(text, maxChars = MOZHI_CHUNK_CHARS)) {
                append(requestMozhiChunk(engine, chunk, target, source ?: "auto"))
            }
        }
    }

    private fun requestMozhiChunk(
        engine: String,
        text: String,
        target: String,
        source: String,
    ): String {
        if (text.isBlank()) return text
        var lastFailure: TranslationException? = null
        // Two independently hosted public instances, both verified working;
        // if one is down the other is tried before giving up on this engine.
        for (baseUrl in MOZHI_INSTANCES) {
            try {
                return requestMozhiInstance(baseUrl, engine, text, target, source)
            } catch (failure: TranslationException) {
                lastFailure = failure
                if (!failure.retryable) throw failure
            }
        }
        throw lastFailure ?: TranslationException(
            GoogleTranslationService.NETWORK_MESSAGE,
            retryable = true,
        )
    }

    private fun requestMozhiInstance(
        baseUrl: String,
        engine: String,
        text: String,
        target: String,
        source: String,
    ): String {
        val query = "engine=${encode(engine)}&from=${encode(source)}" +
            "&to=${encode(target)}&text=${encode(text)}"
        val connection = (URL("$baseUrl/api/translate?$query")
            .openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("User-Agent", "GitHub-Rock")
            setRequestProperty("Accept", "application/json")
        }
        try {
            when (val status = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> Unit
                429 -> throw TranslationException(
                    GoogleTranslationService.RATE_LIMIT_MESSAGE,
                    retryable = true,
                )
                in 500..599 -> throw TranslationException(
                    GoogleTranslationService.NETWORK_MESSAGE,
                    retryable = true,
                )
                else -> throw TranslationException(
                    "Translation failed (HTTP $status). Please try again.",
                    retryable = true,
                )
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val translated = runCatching { JSONObject(body).optString("translated-text") }
                .getOrElse { failure ->
                    throw TranslationException(
                        "Translation returned an invalid response. Please try again.",
                        failure,
                        retryable = true,
                    )
                }
            if (translated.isBlank() || translated.startsWith("MYMEMORY WARNING")) {
                throw TranslationException(
                    "Translation returned an empty result. Please try again.",
                    retryable = true,
                )
            }
            return translated
        } catch (failure: TranslationException) {
            throw failure
        } catch (failure: UnknownHostException) {
            throw TranslationException(GoogleTranslationService.NETWORK_MESSAGE, failure, retryable = true)
        } catch (failure: SocketTimeoutException) {
            throw TranslationException(GoogleTranslationService.TIMEOUT_MESSAGE, failure, retryable = true)
        } catch (failure: IOException) {
            throw TranslationException(GoogleTranslationService.NETWORK_MESSAGE, failure, retryable = true)
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val MOZHI_CHUNK_CHARS = 800

        /** Public Mozhi instances verified returning correct translations. */
        val MOZHI_INSTANCES: List<String> = listOf(
            "https://translate.projectsegfau.lt",
            "https://mozhi.aryak.me",
        )

        /**
         * Selected provider first, then the other verified providers in a
         * fixed order. [TranslatorProvider.Auto] is the plain fixed order:
         * on-device, Yandex, DuckDuckGo.
         */
        fun fallbackChain(selected: TranslatorProvider): List<TranslatorProvider> {
            val fixed = listOf(
                TranslatorProvider.OnDevice,
                TranslatorProvider.Yandex,
                TranslatorProvider.DuckDuckGo,
            )
            return if (selected == TranslatorProvider.Auto) {
                fixed
            } else {
                listOf(selected) + fixed.filter { it != selected }
            }
        }
    }
}
