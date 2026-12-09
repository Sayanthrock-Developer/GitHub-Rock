package com.sayanthrock.githubrock.data.settings

import com.sayanthrock.githubrock.core.translation.GoogleTranslationService
import java.util.Locale

data class AppLanguage(
    val tag: String,
    val displayName: String,
    val nativeName: String = displayName,
    val englishName: String = displayName,
)

object AppLanguages {
    /**
     * Every language the app can genuinely translate into (see
     * [GoogleTranslationService.supportedLanguages]), named in the current
     * locale, in the language itself, and in English for search. Previously
     * this listed every device locale even though most could not be
     * translated, so selecting one changed nothing visible.
     */
    fun available(currentLocale: Locale = Locale.getDefault()): List<AppLanguage> {
        return GoogleTranslationService.supportedLanguages
            .map { language ->
                val locale = Locale.forLanguageTag(language.code)
                AppLanguage(
                    tag = language.code,
                    displayName = locale.getDisplayName(currentLocale)
                        .ifBlank { language.label }
                        .replaceFirstChar {
                            if (it.isLowerCase()) it.titlecase(currentLocale) else it.toString()
                        },
                    nativeName = locale.getDisplayName(locale).ifBlank { language.label },
                    englishName = language.label,
                )
            }
            .distinctBy { it.tag }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.englishName })
    }
}
