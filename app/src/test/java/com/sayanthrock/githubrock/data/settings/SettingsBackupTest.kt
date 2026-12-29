package com.sayanthrock.githubrock.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBackupTest {

    @Test
    fun roundTripKeepsAllowlistedTypedValues() {
        val json = SettingsBackup.encode(
            mapOf(
                "theme_mode" to SettingsBackupValue.Text("Dark"),
                "glow_animated" to SettingsBackupValue.Bool(false),
                "shape_scale" to SettingsBackupValue.FloatVal(0.5f),
                "scheduled_update_checks_interval_minutes" to SettingsBackupValue.IntVal(60),
                "favorite_repositories" to SettingsBackupValue.TextSet(
                    setOf("octocat/Hello-World")
                )
            ),
            exportedAtEpochMs = 1_700_000_000_000
        )
        val preview = SettingsBackup.decode(json)
        assertEquals(SettingsBackup.CURRENT_VERSION, preview.version)
        assertEquals(1_700_000_000_000, preview.exportedAtEpochMs)
        assertTrue(preview.skipped.isEmpty())
        val byKey = preview.entries.associateBy { it.key }
        assertEquals(SettingsBackupValue.Text("Dark"), byKey.getValue("theme_mode").value)
        assertEquals(SettingsBackupValue.Bool(false), byKey.getValue("glow_animated").value)
        assertEquals(SettingsBackupValue.FloatVal(0.5f), byKey.getValue("shape_scale").value)
        assertEquals(
            SettingsBackupValue.IntVal(60),
            byKey.getValue("scheduled_update_checks_interval_minutes").value
        )
        assertEquals(
            SettingsBackupValue.TextSet(setOf("octocat/Hello-World")),
            byKey.getValue("favorite_repositories").value
        )
    }

    @Test
    fun encodeDropsExcludedAndUnknownKeys() {
        val json = SettingsBackup.encode(
            mapOf(
                "theme_mode" to SettingsBackupValue.Text("Light"),
                "biometric_lock" to SettingsBackupValue.Bool(true),
                "forge_hosts" to SettingsBackupValue.TextSet(setOf("git.example.com")),
                "repository_search_history" to SettingsBackupValue.Text("secret query"),
                "comment_draft_issue:octocat/repo#1" to SettingsBackupValue.Text("draft"),
                "workflow_monitor_run" to SettingsBackupValue.IntVal(42),
                "notification_seen_ids" to SettingsBackupValue.TextSet(setOf("1")),
                "notified_update_keys" to SettingsBackupValue.TextSet(setOf("k")),
                "downloads_export_folder_uri" to SettingsBackupValue.Text("content://tree/x"),
                "download_mirror_custom_prefix" to SettingsBackupValue.Text("https://evil.example/"),
                "download_mirror_prefix" to SettingsBackupValue.Text("https://evil.example/"),
                "some_future_key" to SettingsBackupValue.Text("x")
            ),
            exportedAtEpochMs = 1
        )
        assertTrue(json.contains("theme_mode"))
        listOf(
            "biometric_lock", "forge_hosts", "repository_search_history",
            "comment_draft_", "workflow_monitor_", "notification_seen_ids",
            "notified_update_keys", "downloads_export_folder_uri",
            "download_mirror_custom_prefix", "download_mirror_prefix",
            "some_future_key", "evil.example", "secret query"
        ).forEach { forbidden -> assertFalse(forbidden, json.contains(forbidden)) }
    }

    @Test
    fun decodeSkipsExcludedUnknownAndInvalidEntries() {
        val preview = SettingsBackup.decode(
            """
            {
              "format": "github-rock-settings",
              "version": 1,
              "settings": {
                "theme_mode": "Dark",
                "biometric_lock": false,
                "forge_hosts": ["git.example.com"],
                "unknown_key": "x",
                "glow_animated": "yes",
                "shape_scale": 99.0,
                "navigation_items": "home,downloads,profile",
                "download_mirror_selection": "custom",
                "favorite_repositories": ["not-a-repo"]
              }
            }
            """.trimIndent()
        )
        val keys = preview.entries.map { it.key }
        assertEquals(listOf("navigation_items", "theme_mode"), keys.sorted())
        val skipped = preview.skipped.joinToString("\n")
        listOf(
            "biometric_lock", "forge_hosts", "unknown_key", "glow_animated",
            "shape_scale", "download_mirror_selection", "favorite_repositories"
        ).forEach { assertTrue(it, skipped.contains(it)) }
    }

    @Test
    fun decodeRejectsWrongFormatVersionAndGarbage() {
        assertThrows(SettingsBackupException::class.java) {
            SettingsBackup.decode("not json")
        }
        assertThrows(SettingsBackupException::class.java) {
            SettingsBackup.decode("""{"format":"other","version":1,"settings":{"theme_mode":"Dark"}}""")
        }
        assertThrows(SettingsBackupException::class.java) {
            SettingsBackup.decode(
                """{"format":"github-rock-settings","version":99,"settings":{"theme_mode":"Dark"}}"""
            )
        }
        assertThrows(SettingsBackupException::class.java) {
            SettingsBackup.decode(
                """{"format":"github-rock-settings","version":1,"settings":{"biometric_lock":true}}"""
            )
        }
    }

    @Test
    fun decodeNormalizesNavigationAndAccentValues() {
        val preview = SettingsBackup.decode(
            """
            {
              "format": "github-rock-settings",
              "version": 1,
              "settings": {
                "navigation_items": "downloads,downloads,unknown,home",
                "custom_accent_hex": "ff8800",
                "start_tab": "downloads"
              }
            }
            """.trimIndent()
        )
        val byKey = preview.entries.associateBy { it.key }
        assertEquals(
            SettingsBackupValue.Text("downloads,home,repositories"),
            byKey.getValue("navigation_items").value
        )
        assertEquals(
            SettingsBackupValue.Text("#FF8800"),
            byKey.getValue("custom_accent_hex").value
        )
    }

    @Test
    fun allowlistNeverContainsExcludedKeys() {
        SettingsBackup.specs.forEach { spec ->
            assertFalse(spec.key, SettingsBackup.isExcluded(spec.key))
        }
        assertEquals(
            SettingsBackup.specs.size,
            SettingsBackup.specs.map { it.key }.distinct().size
        )
    }
}
