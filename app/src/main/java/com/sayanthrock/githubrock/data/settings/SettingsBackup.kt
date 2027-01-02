package com.sayanthrock.githubrock.data.settings

import com.sayanthrock.githubrock.core.copilot.CopilotModelChoice
import com.sayanthrock.githubrock.core.download.DownloadMirror
import com.sayanthrock.githubrock.core.translation.TranslatorProvider
import com.sayanthrock.githubrock.core.translation.TranslatorSettings
import com.sayanthrock.githubrock.updates.ScheduledUpdateCheckSettings
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/** A single typed setting value carried by a backup file. */
sealed interface SettingsBackupValue {
    data class Bool(val value: Boolean) : SettingsBackupValue
    data class Text(val value: String) : SettingsBackupValue
    data class FloatVal(val value: Float) : SettingsBackupValue
    data class IntVal(val value: Int) : SettingsBackupValue
    data class TextSet(val value: Set<String>) : SettingsBackupValue
}

enum class SettingsBackupKind { BOOLEAN, STRING, FLOAT, INT, STRING_SET }

/** One allowlisted setting: its stored key, preview label, type and validator. */
class SettingsBackupSpec(
    val key: String,
    val label: String,
    val kind: SettingsBackupKind,
    val validate: (SettingsBackupValue) -> SettingsBackupValue?
)

data class SettingsBackupEntry(
    val key: String,
    val label: String,
    val kind: SettingsBackupKind,
    val value: SettingsBackupValue
) {
    /** Short human-readable value for the import preview. */
    val displayValue: String
        get() = when (val v = value) {
            is SettingsBackupValue.Bool -> if (v.value) "On" else "Off"
            is SettingsBackupValue.Text -> v.value.ifBlank { "(empty)" }
            is SettingsBackupValue.FloatVal -> v.value.toString()
            is SettingsBackupValue.IntVal -> v.value.toString()
            is SettingsBackupValue.TextSet ->
                if (v.value.isEmpty()) "(none)"
                else v.value.sorted().joinToString(", ").take(160)
        }
}

data class SettingsBackupPreview(
    val version: Int,
    val exportedAtEpochMs: Long?,
    val entries: List<SettingsBackupEntry>,
    /** Keys present in the file that will NOT be applied, with the reason. */
    val skipped: List<String>
)

class SettingsBackupException(message: String) : Exception(message)

/**
 * Versioned JSON backup of user settings, allowlist only.
 *
 * A backup never contains secrets: GitHub/forge tokens live in separate
 * encrypted stores and are not read here. Device-local or sensitive state is
 * excluded on purpose and must be set again on the new phone:
 *  - comment drafts and workflow-monitor state (unsent, device-local),
 *  - notification seen ids / notified update keys (dedupe state),
 *  - the downloads export folder URI (a SAF grant that does not transfer),
 *  - repository search history (private queries),
 *  - biometric lock (a security toggle only the phone owner may switch),
 *  - forge hosts (an imported file must not point the app at a new host
 *    where the user might later enter a token),
 *  - custom download-mirror prefixes (an imported file must not redirect
 *    downloads; built-in mirror choices are kept, custom ones are skipped).
 * Import is type-checked per key; unknown, excluded or invalid entries are
 * reported in [SettingsBackupPreview.skipped] and never applied.
 */
object SettingsBackup {
    const val FORMAT = "github-rock-settings"
    const val CURRENT_VERSION = 1
    const val MAX_BACKUP_CHARS = 1_000_000

    /** Key prefixes that are always excluded, even if a file contains them. */
    val excludedPrefixes: List<String> = listOf("comment_draft_", "workflow_monitor_")

    /** Exact keys that are always excluded, even if a file contains them. */
    val excludedKeys: Set<String> = setOf(
        "notification_seen_ids",
        "notified_update_keys",
        "downloads_export_folder_uri",
        "repository_search_history",
        "biometric_lock",
        "forge_hosts",
        "download_mirror_prefix",
        "download_mirror_custom_prefix",
        "background_image_path"
    )

    private val json = Json { prettyPrint = true }

    private fun bool(key: String, label: String) =
        SettingsBackupSpec(key, label, SettingsBackupKind.BOOLEAN) { it as? SettingsBackupValue.Bool }

    private fun text(
        key: String,
        label: String,
        maxLength: Int = 500,
        normalize: (String) -> String? = { it }
    ) = SettingsBackupSpec(key, label, SettingsBackupKind.STRING) validate@{ value ->
        val raw = (value as? SettingsBackupValue.Text)?.value ?: return@validate null
        if (raw.length > maxLength) return@validate null
        normalize(raw)?.let { SettingsBackupValue.Text(it) }
    }

    private fun <E : Enum<E>> enumText(key: String, label: String, entries: List<E>) =
        text(key, label) { raw -> raw.takeIf { candidate -> entries.any { it.name == candidate } } }

    private fun floatIn(key: String, label: String, min: Float, max: Float) =
        SettingsBackupSpec(key, label, SettingsBackupKind.FLOAT) validate@{ value ->
            val raw = (value as? SettingsBackupValue.FloatVal)?.value
                ?: return@validate null
            if (!raw.isFinite() || raw < min || raw > max) null
            else SettingsBackupValue.FloatVal(raw)
        }

    private fun repoSet(key: String, label: String) =
        SettingsBackupSpec(key, label, SettingsBackupKind.STRING_SET) validate@{ value ->
            val raw = (value as? SettingsBackupValue.TextSet)?.value
                ?: return@validate null
            if (raw.size > 500) return@validate null
            val cleaned = raw.map(String::trim).filter { REPO_FULL_NAME.matches(it) }.toSet()
            // Reject the whole entry rather than silently dropping names the
            // user expected to restore; the preview reports it as skipped.
            if (cleaned.size != raw.size) null else SettingsBackupValue.TextSet(cleaned)
        }

    private val REPO_FULL_NAME = Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")
    private val LANGUAGE_TAG = Regex("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})*")

    private fun normalizeHex(raw: String): String? {
        val digits = raw.trim().removePrefix("#")
        if (digits.length != 6 && digits.length != 8) return null
        if (!digits.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        return "#${digits.uppercase()}"
    }

    /** Every setting a backup may carry. Anything not listed is excluded. */
    val specs: List<SettingsBackupSpec> = listOf(
        // Language and appearance
        text("app_language_tag", "App language") { it.trim().takeIf(LANGUAGE_TAG::matches) },
        enumText("theme_mode", "Theme mode", ThemeMode.entries),
        enumText("surface_style", "Surface style", RockSurfaceStyle.entries),
        enumText("shape_preset", "Shape preset", RockShapePreset.entries),
        floatIn("shape_scale", "Shape scale", 0.08f, 1f),
        floatIn("surface_opacity", "Surface opacity", 0.55f, 1f),
        floatIn("surface_border", "Surface border", 0f, 1f),
        floatIn("surface_elevation", "Surface elevation", 0f, 12f),
        floatIn("surface_blur", "Surface blur", 0f, 24f),
        floatIn("surface_contrast", "Surface contrast", 0.85f, 1.15f),
        floatIn("background_depth", "Background depth", 0f, 0.30f),
        enumText("theme_style", "Theme style", ThemeStyle.entries),
        enumText("glass_blur", "Glass blur", GlassBlur.entries),
        enumText("display_background_style", "Background style", DisplayBackgroundStyle.entries),
        floatIn("background_image_dim", "Background image dim", 0f, 0.85f),
        floatIn("background_image_blur", "Background image blur", 0f, 24f),
        enumText("background_image_fit", "Background image fit", BackgroundImageFit.entries),
        enumText("background_image_position", "Background image position", BackgroundImagePosition.entries),
        bool("glow_animated", "Animated glow"),
        enumText("accent_color", "Accent color", AccentColor.entries),
        text("custom_accent_hex", "Custom accent color") { raw ->
            if (raw.isBlank()) "" else normalizeHex(raw)
        },
        text("recent_accent_colors", "Recent accent colors") { raw ->
            raw.split('\u001F').mapNotNull(::normalizeHex).distinct().take(8)
                .joinToString("\u001F")
        },
        enumText("display_size", "Display size", DisplaySize.entries),
        text("display_refresh_rate", "Display refresh rate") { raw ->
            DisplayRefreshRate.fromStored(raw).storageKey
        },
        enumText("font_size", "Font size", FontSize.entries),
        enumText("font_weight", "Font weight", FontWeightStyle.entries),
        enumText("font_family", "Font family", AppFontFamily.entries),
        enumText("loading_style", "Loading style", LoadingStyle.entries),
        text("loading_style_by_location", "Loading style by screen") { raw ->
            val decoded = LoadingLocationStyles.decode(raw)
            if (raw.isNotBlank() && decoded.isEmpty()) null
            else LoadingLocationStyles.encode(decoded)
        },
        enumText("animation_style", "Animation style", AnimationStyle.entries),
        floatIn("animation_speed", "Animation speed", 0.5f, 1.5f),
        enumText("code_color_style", "Code color style", CodeColorStyle.entries),
        enumText("log_display_style", "Log display style", LogDisplayStyle.entries),
        bool("dynamic_color", "Dynamic color"),
        bool("true_black", "True black"),
        bool("show_images", "Show images"),
        bool("compact_cards", "Compact cards"),
        bool("reduce_motion", "Reduce motion"),
        // Remote images
        bool("remote_images_all", "Remote images"),
        enumText("remote_images_avatars", "Avatar images", RemoteImageOverride.entries),
        enumText("remote_images_repository_artwork", "Repository artwork", RemoteImageOverride.entries),
        enumText("remote_images_profile_repository", "Profile repository images", RemoteImageOverride.entries),
        enumText("remote_images_network", "Remote image network", RemoteImageNetworkPolicy.entries),
        enumText("remote_images_quality", "Remote image quality", RemoteImageQuality.entries),
        bool("remote_images_cache", "Cache remote images"),
        enumText("remote_images_shape", "Remote image shape", RemoteImageShape.entries),
        enumText("remote_images_size", "Remote image size", RemoteImageSize.entries),
        enumText("remote_images_placeholder", "Remote image placeholder", RemoteImagePlaceholder.entries),
        enumText("remote_images_animation", "Remote image animation", RemoteImageAnimation.entries),
        // Navigation
        enumText("navigation_bar_style", "Navigation bar style", NavigationBarStyle.entries),
        text("navigation_items", "Navigation items") { raw ->
            NavigationItems.encode(raw.split(','))
        },
        text("start_tab", "Start tab") { raw ->
            raw.trim().takeIf { it in NavigationItems.available }
        },
        // Repository lists (names only, no credentials)
        repoSet("favorite_repositories", "Favorite repositories"),
        repoSet("hidden_repositories", "Hidden repositories"),
        // Builds and feature toggles
        bool("workflow_preview", "Workflow preview"),
        bool("workflow_step_details", "Workflow step details"),
        bool("status_colors", "Status colors"),
        bool("actions_controls", "Actions controls"),
        bool("repository_manager", "Repository manager"),
        bool("file_tools", "File tools"),
        text("copilot_model_choice", "Copilot model choice") { raw ->
            raw.takeIf { candidate -> CopilotModelChoice.entries.any { it.storedValue == candidate } }
        },
        // Notifications and downloads
        bool("notifications_enabled", "App notifications"),
        bool("downloads_wifi_only", "Downloads on Wi-Fi only"),
        bool("downloads_save_to_public_folder", "Save downloads to public folder"),
        bool("delete_apk_after_install", "Delete APK after install"),
        bool("pending_updates_badge", "Pending updates badge"),
        bool("hide_non_installed_apps", "Hide non-installed apps"),
        // Scheduled update checks
        bool("scheduled_update_checks_enabled", "Scheduled update checks"),
        SettingsBackupSpec(
            "scheduled_update_checks_interval_minutes",
            "Update check interval (minutes)",
            SettingsBackupKind.INT
        ) validate@{ value ->
            val raw = (value as? SettingsBackupValue.IntVal)?.value
                ?: return@validate null
            if (raw in ScheduledUpdateCheckSettings.ALLOWED_INTERVALS_MINUTES) {
                SettingsBackupValue.IntVal(raw)
            } else null
        },
        SettingsBackupSpec(
            "scheduled_update_checks_interval_hours",
            "Update check interval (hours, legacy)",
            SettingsBackupKind.INT
        ) validate@{ value ->
            val raw = (value as? SettingsBackupValue.IntVal)?.value
                ?: return@validate null
            if (raw in 1..48) SettingsBackupValue.IntVal(raw) else null
        },
        bool("scheduled_update_checks_wifi_only", "Update checks on Wi-Fi only"),
        // Download mirror: built-in choices only, never a custom prefix.
        bool("download_mirror_enabled", "Download mirror"),
        text("download_mirror_selection", "Download mirror selection") { raw ->
            raw.trim().takeIf { candidate ->
                candidate == DownloadMirror.DIRECT_ID ||
                    candidate == DownloadMirror.PICK_FASTEST_ID ||
                    DownloadMirror.presetById(candidate) != null
            }
        },
        text("download_mirror_fastest", "Fastest download mirror") { raw ->
            raw.trim().takeIf { candidate ->
                candidate == DownloadMirror.DIRECT_ID ||
                    DownloadMirror.presetById(candidate) != null
            }
        },
        // Translator
        text("translator_provider", "Translator provider") { raw ->
            raw.takeIf { candidate -> TranslatorProvider.entries.any { it.id == candidate } }
        },
        text("translator_target_language", "Translator target language") { raw ->
            raw.trim().lowercase().takeIf { TranslatorSettings.isOfferedTarget(it) }
        },
        bool("translator_auto_translate", "Auto-translate"),
        text("whats_new_translation_language", "What's New language") { raw ->
            raw.trim().takeIf(LANGUAGE_TAG::matches)
        }
    )

    private val specsByKey: Map<String, SettingsBackupSpec> = specs.associateBy { it.key }

    fun isExcluded(key: String): Boolean =
        key in excludedKeys || excludedPrefixes.any { key.startsWith(it) }

    fun specFor(key: String): SettingsBackupSpec? = specsByKey[key]

    /**
     * Encodes already-read setting values. Only allowlisted, valid values are
     * written; anything else in [values] is dropped, never dumped raw.
     */
    fun encode(values: Map<String, SettingsBackupValue>, exportedAtEpochMs: Long): String {
        val settings = buildJsonObject {
            values.keys.sorted().forEach { key ->
                val spec = specsByKey[key] ?: return@forEach
                val valid = spec.validate(values.getValue(key)) ?: return@forEach
                put(key, valid.toJson())
            }
        }
        val root = buildJsonObject {
            put("format", FORMAT)
            put("version", CURRENT_VERSION)
            put("exportedAtEpochMs", exportedAtEpochMs)
            put("settings", settings)
        }
        return json.encodeToString(JsonObject.serializer(), root)
    }

    /**
     * Parses and type-checks a backup file into a preview. Nothing is applied
     * here; the caller shows the preview and only imports after confirmation.
     */
    fun decode(text: String): SettingsBackupPreview {
        if (text.length > MAX_BACKUP_CHARS) {
            throw SettingsBackupException("This file is too large to be a settings backup.")
        }
        val root = try {
            json.parseToJsonElement(text)
        } catch (_: Exception) {
            throw SettingsBackupException("This file is not a valid settings backup.")
        } as? JsonObject
            ?: throw SettingsBackupException("This file is not a valid settings backup.")
        val format = (root["format"] as? JsonPrimitive)
            ?.takeIf { it.isString }?.content
        if (format != FORMAT) {
            throw SettingsBackupException("This file is not a GitHub Rock settings backup.")
        }
        val version = (root["version"] as? JsonPrimitive)
            ?.takeIf { !it.isString }?.intOrNull
            ?: throw SettingsBackupException("This backup has no version.")
        if (version < 1 || version > CURRENT_VERSION) {
            throw SettingsBackupException(
                "Backup version $version is not supported by this app version."
            )
        }
        val settings = root["settings"] as? JsonObject
            ?: throw SettingsBackupException("This backup contains no settings.")
        val exportedAt = (root["exportedAtEpochMs"] as? JsonPrimitive)
            ?.takeIf { !it.isString }?.content?.toLongOrNull()

        val entries = mutableListOf<SettingsBackupEntry>()
        val skipped = mutableListOf<String>()
        settings.keys.sorted().forEach { key ->
            val spec = specsByKey[key]
            when {
                isExcluded(key) -> skipped += "$key (not included in backups)"
                spec == null -> skipped += "$key (unknown setting)"
                else -> {
                    val parsed = settings.getValue(key).toBackupValue(spec.kind)
                    val valid = parsed?.let(spec.validate)
                    if (valid == null) {
                        skipped += "$key (invalid value)"
                    } else {
                        entries += SettingsBackupEntry(key, spec.label, spec.kind, valid)
                    }
                }
            }
        }
        if (entries.isEmpty()) {
            throw SettingsBackupException("This backup contains no settings that can be restored.")
        }
        return SettingsBackupPreview(version, exportedAt, entries, skipped)
    }

    private fun SettingsBackupValue.toJson(): JsonElement = when (this) {
        is SettingsBackupValue.Bool -> JsonPrimitive(value)
        is SettingsBackupValue.Text -> JsonPrimitive(value)
        is SettingsBackupValue.FloatVal -> JsonPrimitive(value)
        is SettingsBackupValue.IntVal -> JsonPrimitive(value)
        is SettingsBackupValue.TextSet -> buildJsonArray {
            value.sorted().forEach { add(JsonPrimitive(it)) }
        }
    }

    /** Strict per-kind conversion: a JSON string never becomes a bool/number. */
    private fun JsonElement.toBackupValue(kind: SettingsBackupKind): SettingsBackupValue? =
        when (kind) {
            SettingsBackupKind.BOOLEAN -> (this as? JsonPrimitive)
                ?.takeIf { !it.isString }?.booleanOrNull
                ?.let { SettingsBackupValue.Bool(it) }
            SettingsBackupKind.STRING -> (this as? JsonPrimitive)
                ?.takeIf { it.isString }
                ?.let { SettingsBackupValue.Text(it.content) }
            SettingsBackupKind.FLOAT -> (this as? JsonPrimitive)
                ?.takeIf { !it.isString }?.doubleOrNull
                ?.takeIf { it.isFinite() }
                ?.let { SettingsBackupValue.FloatVal(it.toFloat()) }
            SettingsBackupKind.INT -> (this as? JsonPrimitive)
                ?.takeIf { !it.isString }?.intOrNull
                ?.let { SettingsBackupValue.IntVal(it) }
            SettingsBackupKind.STRING_SET -> (this as? JsonArray)?.let { array ->
                val items = array.map { element ->
                    (element as? JsonPrimitive)?.takeIf { it.isString }?.content
                        ?: return@let null
                }
                SettingsBackupValue.TextSet(items.toSet())
            }
        }
}
