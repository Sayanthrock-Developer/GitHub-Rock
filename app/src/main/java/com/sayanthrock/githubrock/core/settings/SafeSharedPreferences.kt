package com.sayanthrock.githubrock.core.settings

import android.content.SharedPreferences

/**
 * Typed SharedPreferences reads that never throw.
 *
 * A value written by an older build with a different type throws
 * ClassCastException from the typed getter, and an encrypted store whose
 * keyset no longer decrypts throws on every read. Either one during
 * startup/login used to close the app or leave screens dead; now the
 * caller simply gets its default (guest/login state) instead.
 */
fun SharedPreferences.safeGetBoolean(key: String, default: Boolean): Boolean =
    runCatching { getBoolean(key, default) }.getOrDefault(default)

fun SharedPreferences.safeGetString(key: String, default: String? = null): String? =
    runCatching { getString(key, default) }.getOrDefault(default)

fun SharedPreferences.safeGetInt(key: String, default: Int): Int =
    runCatching { getInt(key, default) }.getOrDefault(default)

fun SharedPreferences.safeGetLong(key: String, default: Long): Long =
    runCatching { getLong(key, default) }.getOrDefault(default)

fun SharedPreferences.safeGetStringSet(key: String, default: Set<String>? = null): Set<String>? =
    runCatching { getStringSet(key, default)?.toSet() }.getOrDefault(default)
