package com.sayanthrock.githubrock.core.translation

import android.content.Context
import android.text.TextUtils
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Runtime UI translation: [tr] returns the selected-language version of a UI
 * string, translating once via [GoogleTranslationService] and caching the
 * result in memory and on disk, so repeat visits and restarts are instant
 * and work offline. While a translation is loading — or if the network
 * fails — the original English is shown, so screens never break; a later
 * visit retries after a cooldown.
 */
class UiTranslator(
    private val service: GoogleTranslationService,
    val targetLanguage: String?,
    context: Context,
    private val scope: CoroutineScope,
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cache = mutableStateMapOf<String, String>()
    private val inFlight = mutableSetOf<String>()
    private val failedAt = mutableMapOf<String, Long>()
    private val concurrencyGate = Semaphore(4)

    val isActive: Boolean = targetLanguage?.takeIf { it.isNotBlank() }?.let { tag ->
        GoogleTranslationService.normalizeLanguageCode(tag) != "en" &&
            GoogleTranslationService.isSupported(tag)
    } ?: false

    init {
        val activeLanguage = targetLanguage?.takeIf { isActive && it.isNotBlank() }
        if (activeLanguage != null) {
            scope.launch {
                val restored = withContext(Dispatchers.IO) {
                    val prefix = "$activeLanguage|"
                    prefs.all.entries.asSequence()
                        .filter { it.key.startsWith(prefix) }
                        .take(MAX_PERSISTED_ENTRIES)
                        .mapNotNull { (key, value) ->
                            (value as? String)?.let { key.removePrefix(prefix) to it }
                        }
                        .toMap()
                }
                if (restored.isNotEmpty()) {
                    restored.forEach { (source, translated) ->
                        cache.putIfAbsent(source, translated)
                    }
                }
            }
        }
    }

    fun cached(text: String): String? = cache[text]

    fun request(text: String) {
        val activeLanguage = targetLanguage?.takeIf { isActive && it.isNotBlank() } ?: return
        if (!shouldTranslate(text)) return
        synchronized(inFlight) {
            if (text in cache || text in inFlight) return
            val lastFailure = failedAt[text]
            if (lastFailure != null && System.currentTimeMillis() - lastFailure < FAILURE_COOLDOWN_MS) return
            inFlight += text
        }
        scope.launch {
            try {
                val result = concurrencyGate.withPermit {
                    runCatching {
                        service.translate(text, activeLanguage, sourceLanguage = "en")
                    }
                }
                result.onSuccess { translated ->
                    if (translated.isNotBlank() && translated != text) {
                        cache[text] = translated
                        prefs.edit().putString("$activeLanguage|$text", translated).apply()
                    } else {
                        cache[text] = text
                    }
                }.onFailure {
                    // Keep showing English; retry on a later visit.
                    synchronized(inFlight) { failedAt[text] = System.currentTimeMillis() }
                }
            } finally {
                synchronized(inFlight) { inFlight -= text }
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "ui_translation_cache"
        private const val MAX_PERSISTED_ENTRIES = 2_000
        private const val FAILURE_COOLDOWN_MS = 60_000L

        /** Skips strings that must never be machine-translated. */
        fun shouldTranslate(text: String): Boolean {
            val trimmed = text.trim()
            if (trimmed.length < 2) return false
            if (!trimmed.any { it.isLetter() }) return false
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return false
            if (trimmed.contains('@') && !trimmed.contains(' ')) return false
            if (trimmed in NEVER_TRANSLATE) return false
            return true
        }

        private val NEVER_TRANSLATE = setOf("GitHub Rock", "GITHUB ROCK", "GR", "GitHub", "GitLab")
    }
}

val LocalUiTranslator = staticCompositionLocalOf<UiTranslator?> { null }

/** Translated UI string for the selected app language (English while loading). */
@Composable
fun tr(text: String): String {
    val translator = LocalUiTranslator.current
    val translated = translator?.cached(text)
    // Unconditional hook, before any early return: the effect used to run
    // only while a translation was missing, so it appeared/disappeared as
    // strings loaded and changed hook order inside nav items and chips.
    LaunchedEffect(translator, text) {
        if (translator != null && translator.isActive &&
            UiTranslator.shouldTranslate(text) && translator.cached(text) == null
        ) {
            translator.request(text)
        }
    }
    if (translator == null || !translator.isActive || !UiTranslator.shouldTranslate(text)) return text
    return translated ?: text
}

/**
 * Provides [tr] for [languageTag] (null = follow system) and flips layout
 * direction for RTL languages.
 */
@Composable
fun ProvideUiTranslation(
    languageTag: String?,
    service: GoogleTranslationService,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locales = LocalConfiguration.current.locales
    val systemLocale = remember(locales) { if (locales.isEmpty) Locale.getDefault() else locales[0] }
    val effectiveTag = languageTag?.takeIf { it.isNotBlank() }
        ?: systemLocale.toLanguageTag()
    val translator = remember(effectiveTag, service) {
        UiTranslator(service, effectiveTag, context.applicationContext, scope)
    }
    val layoutDirection = remember(effectiveTag) {
        if (TextUtils.getLayoutDirectionFromLocale(Locale.forLanguageTag(effectiveTag)) ==
            android.view.View.LAYOUT_DIRECTION_RTL
        ) {
            LayoutDirection.Rtl
        } else {
            LayoutDirection.Ltr
        }
    }
    CompositionLocalProvider(
        LocalUiTranslator provides translator,
        LocalLayoutDirection provides layoutDirection,
        content = content,
    )
}
