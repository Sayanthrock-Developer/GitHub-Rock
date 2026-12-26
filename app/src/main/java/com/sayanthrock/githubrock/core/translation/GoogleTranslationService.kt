package com.sayanthrock.githubrock.core.translation

import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class TranslationLanguage(
    val code: String,
    val label: String,
)

/** Clear, user-facing translation failure (network, timeout, rate limit…). */
class TranslationException(
    message: String,
    cause: Throwable? = null,
    val retryable: Boolean = false,
) : Exception(message, cause)

/**
 * Translation for UI text and content (release notes, README, descriptions).
 *
 * ML Kit on-device translation is used first when both languages are supported
 * by it (works offline once its model is downloaded). Languages ML Kit does
 * not cover — including Malayalam — and ML Kit model-download/network
 * failures fall back to Google Translate over the network with timeouts,
 * bounded retries and an in-memory cache, so a network problem surfaces as a
 * clear retryable error instead of a hang or a broken screen.
 */
@Singleton
class GoogleTranslationService @Inject constructor() {
    private val translators = ConcurrentHashMap<String, Translator>()
    private val cache = ConcurrentHashMap<String, String>()
    private val languageIdentifier by lazy { LanguageIdentification.getClient() }

    suspend fun detectLanguage(text: String): String? {
        if (text.isBlank()) return null
        return try {
            val code = withTimeoutOrNull(DETECT_TIMEOUT_MS) {
                awaitTask<String> { success, failure ->
                    languageIdentifier.identifyLanguage(text.take(2_000))
                        .addOnSuccessListener { value -> success(value) }
                        .addOnFailureListener { error -> failure(error) }
                }
            }
            code?.takeUnless { it == "und" }?.let { normalizeLanguageCode(it) }
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            null
        }
    }

    suspend fun translate(
        text: String,
        targetLanguage: String,
        sourceLanguage: String? = null,
    ): String {
        if (text.isBlank() || targetLanguage.isBlank()) return text
        val target = normalizeLanguageCode(targetLanguage)
        if (!isSupported(target)) {
            throw TranslationException("Translation to this language is not supported yet.")
        }
        val source = sourceLanguage?.let { normalizeLanguageCode(it) } ?: detectLanguage(text)
        if (source != null && source.equals(target, ignoreCase = true)) return text

        val cacheKey = "${source ?: "auto"}->$target:${text.hashCode()}:${text.length}"
        cache[cacheKey]?.let { return it }

        val translated = buildString {
            for (chunk in chunkText(text)) append(translateChunk(chunk, target, source))
        }
        if (cache.size > MAX_CACHE_ENTRIES) cache.clear()
        cache[cacheKey] = translated
        return translated
    }

    /**
     * On-device ML Kit translation only, with no network fallback.
     *
     * Returns null when ML Kit does not cover this language pair (for
     * example Malayalam), so callers such as [TranslatorService] can fall
     * back to another provider. Throws [TranslationException] when ML Kit
     * covers the pair but the model download or translation fails.
     */
    suspend fun translateOnDevice(
        text: String,
        targetLanguage: String,
        sourceLanguage: String,
    ): String? {
        if (text.isBlank()) return text
        val mlSource = resolveMlKitLanguage(sourceLanguage) ?: return null
        val mlTarget = resolveMlKitLanguage(targetLanguage) ?: return null
        if (mlSource == mlTarget) return text
        return buildString {
            for (chunk in chunkText(text)) {
                append(
                    if (chunk.isBlank()) chunk
                    else translateWithMlKit(chunk, mlSource, mlTarget),
                )
            }
        }
    }

    /** True when ML Kit on-device translation covers both languages. */
    fun isOnDeviceSupported(sourceLanguage: String, targetLanguage: String): Boolean {
        val mlSource = resolveMlKitLanguage(sourceLanguage) ?: return false
        val mlTarget = resolveMlKitLanguage(targetLanguage) ?: return false
        return mlSource != mlTarget
    }

    private suspend fun translateChunk(text: String, target: String, source: String?): String {
        if (text.isBlank()) return text
        // On-device first when ML Kit covers both sides; any failure (model
        // download needs network, timeout, …) falls through to the network.
        if (source != null) {
            val mlSource = resolveMlKitLanguage(source)
            val mlTarget = resolveMlKitLanguage(target)
            if (mlSource != null && mlTarget != null && mlSource != mlTarget) {
                try {
                    return translateWithMlKit(text, mlSource, mlTarget)
                } catch (failure: CancellationException) {
                    throw failure
                } catch (failure: Exception) {
                    // Fall through to network translation below.
                }
            }
        }
        return translateOverNetwork(text, target, source ?: "auto")
    }

    private suspend fun translateWithMlKit(text: String, sourceCode: String, targetCode: String): String {
        val key = "$sourceCode->$targetCode"
        val translator = translators.getOrPut(key) {
            Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(sourceCode)
                    .setTargetLanguage(targetCode)
                    .build(),
            )
        }
        // Model download is the usual network failure point: bound it so the
        // caller can fall back / show retry instead of hanging forever.
        withTimeoutOrNull(MODEL_DOWNLOAD_TIMEOUT_MS) {
            awaitTask<Unit> { success, failure ->
                translator.downloadModelIfNeeded()
                    .addOnSuccessListener { success(Unit) }
                    .addOnFailureListener { error -> failure(error) }
            }
        } ?: throw TranslationException(NETWORK_MESSAGE, retryable = true)
        return withTimeoutOrNull(TRANSLATE_TIMEOUT_MS) {
            awaitTask<String> { success, failure ->
                translator.translate(text)
                    .addOnSuccessListener { value -> success(value) }
                    .addOnFailureListener { error -> failure(error) }
            }
        } ?: throw TranslationException(NETWORK_MESSAGE, retryable = true)
    }

    private suspend fun translateOverNetwork(text: String, target: String, source: String): String =
        withContext(Dispatchers.IO) {
            var lastFailure: TranslationException? = null
            for (attempt in 0 until MAX_NETWORK_ATTEMPTS) {
                try {
                    return@withContext requestNetworkTranslation(text, target, source)
                } catch (failure: CancellationException) {
                    throw failure
                } catch (failure: TranslationException) {
                    lastFailure = failure
                    if (!failure.retryable) throw failure
                } catch (failure: UnknownHostException) {
                    throw TranslationException(NETWORK_MESSAGE, failure)
                } catch (failure: SocketTimeoutException) {
                    lastFailure = TranslationException(TIMEOUT_MESSAGE, failure, retryable = true)
                } catch (failure: IOException) {
                    lastFailure = TranslationException(NETWORK_MESSAGE, failure, retryable = true)
                }
                if (attempt < MAX_NETWORK_ATTEMPTS - 1) delay(RETRY_DELAY_MS * (attempt + 1))
            }
            throw lastFailure ?: TranslationException(NETWORK_MESSAGE)
        }

    private fun requestNetworkTranslation(text: String, target: String, source: String): String {
        val query = "client=gtx&sl=${encode(source)}&tl=${encode(target)}&dt=t&q=${encode(text)}"
        val connection = (URL("$NETWORK_ENDPOINT?$query").openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("User-Agent", "GitHub-Rock")
            setRequestProperty("Accept", "application/json")
        }
        try {
            when (val status = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> Unit
                429 -> throw TranslationException(RATE_LIMIT_MESSAGE, retryable = true)
                in 500..599 -> throw TranslationException(NETWORK_MESSAGE, retryable = true)
                else -> throw TranslationException("Translation failed (HTTP $status). Please try again.")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return parseNetworkTranslation(body)
                ?: throw TranslationException("Translation returned an empty result. Please try again.")
        } finally {
            connection.disconnect()
        }
    }

    internal fun parseNetworkTranslation(body: String): String? {
        val root = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(body) }.getOrNull()
            as? kotlinx.serialization.json.JsonArray ?: return null
        val segments = root.firstOrNull() as? kotlinx.serialization.json.JsonArray ?: return null
        val result = buildString {
            segments.forEach { segment ->
                val pair = segment as? kotlinx.serialization.json.JsonArray ?: return@forEach
                val text = (pair.firstOrNull() as? kotlinx.serialization.json.JsonPrimitive)
                    ?.takeIf { it.isString }
                    ?.content
                if (text != null) append(text)
            }
        }
        return result.takeIf { it.isNotBlank() }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun resolveMlKitLanguage(tag: String): String? {
        val normalized = normalizeLanguageCode(tag)
        return TranslateLanguage.fromLanguageTag(normalized)
            ?: TranslateLanguage.fromLanguageTag(normalized.substringBefore('-'))
    }

    fun close() {
        translators.values.forEach { it.close() }
        translators.clear()
        cache.clear()
        languageIdentifier.close()
    }

    private suspend fun <T> awaitTask(
        register: (success: (T) -> Unit, failure: (Exception) -> Unit) -> Unit,
    ): T = suspendCancellableCoroutine { continuation ->
        register(
            { value -> if (continuation.isActive) continuation.resume(value) },
            { error -> if (continuation.isActive) continuation.resumeWithException(error) },
        )
    }

    companion object {
        const val NETWORK_MESSAGE =
            "Translation needs an internet connection. Check your network and try again."
        const val TIMEOUT_MESSAGE =
            "Translation timed out. Check your network and try again."
        const val RATE_LIMIT_MESSAGE =
            "Translation is busy right now (rate limit). Please try again in a moment."

        private const val NETWORK_ENDPOINT = "https://translate.googleapis.com/translate_a/single"
        private const val DETECT_TIMEOUT_MS = 5_000L
        private const val MODEL_DOWNLOAD_TIMEOUT_MS = 30_000L
        private const val TRANSLATE_TIMEOUT_MS = 20_000L
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val MAX_NETWORK_ATTEMPTS = 3
        private const val RETRY_DELAY_MS = 600L
        private const val MAX_CACHE_ENTRIES = 1_000
        private const val MAX_CHUNK_CHARS = 1_500

        /** Normalises BCP-47 / legacy tags to the codes translation accepts. */
        fun normalizeLanguageCode(tag: String): String {
            val lower = tag.trim().replace('_', '-').lowercase(Locale.ROOT)
            return when {
                lower == "zh-tw" || lower == "zh-hk" || lower == "zh-hant" -> "zh-TW"
                lower.startsWith("zh") -> "zh-CN"
                lower == "iw" || lower.startsWith("iw-") -> "he"
                lower == "jw" || lower.startsWith("jw-") -> "jv"
                lower == "fil" || lower.startsWith("fil-") -> "tl"
                lower == "in" || lower.startsWith("in-") -> "id"
                lower == "nb" || lower == "nn" ||
                    lower.startsWith("nb-") || lower.startsWith("nn-") -> "no"
                else -> lower.substringBefore('-')
            }
        }

        fun isSupported(tag: String): Boolean =
            supportedLanguages.any { it.code == normalizeLanguageCode(tag) }

        /** Splits long text on paragraph/sentence boundaries, keeping separators. */
        fun chunkText(text: String, maxChars: Int = MAX_CHUNK_CHARS): List<String> {
            if (text.length <= maxChars) return listOf(text)
            val chunks = mutableListOf<String>()
            var remaining = text
            while (remaining.length > maxChars) {
                val window = remaining.take(maxChars)
                val splitAt = listOf(
                    window.lastIndexOf("\n\n"),
                    window.lastIndexOf(". "),
                    window.lastIndexOf('\n'),
                    window.lastIndexOf(' '),
                ).filter { it > maxChars / 3 }.maxOrNull()?.plus(1) ?: maxChars
                chunks += remaining.take(splitAt)
                remaining = remaining.drop(splitAt)
            }
            if (remaining.isNotEmpty()) chunks += remaining
            return chunks
        }

        /**
         * Every language translation genuinely supports (ML Kit on-device
         * where available, otherwise network translation), including
         * Malayalam. Keep codes aligned with [normalizeLanguageCode].
         */
        val supportedLanguages = listOf(
            TranslationLanguage("af", "Afrikaans"),
            TranslationLanguage("sq", "Albanian"),
            TranslationLanguage("am", "Amharic"),
            TranslationLanguage("ar", "Arabic"),
            TranslationLanguage("hy", "Armenian"),
            TranslationLanguage("as", "Assamese"),
            TranslationLanguage("az", "Azerbaijani"),
            TranslationLanguage("eu", "Basque"),
            TranslationLanguage("be", "Belarusian"),
            TranslationLanguage("bn", "Bengali"),
            TranslationLanguage("bs", "Bosnian"),
            TranslationLanguage("bg", "Bulgarian"),
            TranslationLanguage("ca", "Catalan"),
            TranslationLanguage("ceb", "Cebuano"),
            TranslationLanguage("zh-CN", "Chinese (Simplified)"),
            TranslationLanguage("zh-TW", "Chinese (Traditional)"),
            TranslationLanguage("co", "Corsican"),
            TranslationLanguage("hr", "Croatian"),
            TranslationLanguage("cs", "Czech"),
            TranslationLanguage("da", "Danish"),
            TranslationLanguage("nl", "Dutch"),
            TranslationLanguage("en", "English"),
            TranslationLanguage("eo", "Esperanto"),
            TranslationLanguage("et", "Estonian"),
            TranslationLanguage("tl", "Filipino"),
            TranslationLanguage("fi", "Finnish"),
            TranslationLanguage("fr", "French"),
            TranslationLanguage("fy", "Frisian"),
            TranslationLanguage("gl", "Galician"),
            TranslationLanguage("ka", "Georgian"),
            TranslationLanguage("de", "German"),
            TranslationLanguage("el", "Greek"),
            TranslationLanguage("gu", "Gujarati"),
            TranslationLanguage("ht", "Haitian Creole"),
            TranslationLanguage("ha", "Hausa"),
            TranslationLanguage("haw", "Hawaiian"),
            TranslationLanguage("he", "Hebrew"),
            TranslationLanguage("hi", "Hindi"),
            TranslationLanguage("hmn", "Hmong"),
            TranslationLanguage("hu", "Hungarian"),
            TranslationLanguage("is", "Icelandic"),
            TranslationLanguage("ig", "Igbo"),
            TranslationLanguage("id", "Indonesian"),
            TranslationLanguage("ga", "Irish"),
            TranslationLanguage("it", "Italian"),
            TranslationLanguage("ja", "Japanese"),
            TranslationLanguage("jv", "Javanese"),
            TranslationLanguage("kn", "Kannada"),
            TranslationLanguage("kk", "Kazakh"),
            TranslationLanguage("km", "Khmer"),
            TranslationLanguage("ko", "Korean"),
            TranslationLanguage("ku", "Kurdish"),
            TranslationLanguage("ky", "Kyrgyz"),
            TranslationLanguage("lo", "Lao"),
            TranslationLanguage("la", "Latin"),
            TranslationLanguage("lv", "Latvian"),
            TranslationLanguage("lt", "Lithuanian"),
            TranslationLanguage("lb", "Luxembourgish"),
            TranslationLanguage("mk", "Macedonian"),
            TranslationLanguage("mg", "Malagasy"),
            TranslationLanguage("ms", "Malay"),
            TranslationLanguage("ml", "Malayalam"),
            TranslationLanguage("mt", "Maltese"),
            TranslationLanguage("mi", "Maori"),
            TranslationLanguage("mr", "Marathi"),
            TranslationLanguage("mn", "Mongolian"),
            TranslationLanguage("my", "Myanmar (Burmese)"),
            TranslationLanguage("ne", "Nepali"),
            TranslationLanguage("no", "Norwegian"),
            TranslationLanguage("ny", "Nyanja (Chichewa)"),
            TranslationLanguage("or", "Odia (Oriya)"),
            TranslationLanguage("ps", "Pashto"),
            TranslationLanguage("fa", "Persian"),
            TranslationLanguage("pl", "Polish"),
            TranslationLanguage("pt", "Portuguese"),
            TranslationLanguage("pa", "Punjabi"),
            TranslationLanguage("ro", "Romanian"),
            TranslationLanguage("ru", "Russian"),
            TranslationLanguage("sm", "Samoan"),
            TranslationLanguage("gd", "Scots Gaelic"),
            TranslationLanguage("sr", "Serbian"),
            TranslationLanguage("st", "Sesotho"),
            TranslationLanguage("sn", "Shona"),
            TranslationLanguage("sd", "Sindhi"),
            TranslationLanguage("si", "Sinhala"),
            TranslationLanguage("sk", "Slovak"),
            TranslationLanguage("sl", "Slovenian"),
            TranslationLanguage("so", "Somali"),
            TranslationLanguage("es", "Spanish"),
            TranslationLanguage("su", "Sundanese"),
            TranslationLanguage("sw", "Swahili"),
            TranslationLanguage("sv", "Swedish"),
            TranslationLanguage("tg", "Tajik"),
            TranslationLanguage("ta", "Tamil"),
            TranslationLanguage("te", "Telugu"),
            TranslationLanguage("th", "Thai"),
            TranslationLanguage("tr", "Turkish"),
            TranslationLanguage("uk", "Ukrainian"),
            TranslationLanguage("ur", "Urdu"),
            TranslationLanguage("uz", "Uzbek"),
            TranslationLanguage("vi", "Vietnamese"),
            TranslationLanguage("cy", "Welsh"),
            TranslationLanguage("xh", "Xhosa"),
            TranslationLanguage("yi", "Yiddish"),
            TranslationLanguage("yo", "Yoruba"),
            TranslationLanguage("zu", "Zulu"),
        )
    }
}
