package com.sayanthrock.githubrock.core.util

import android.content.Context
import java.io.File
import java.util.Locale

data class AppCacheSummary(
    val totalBytes: Long,
    val cacheBytes: Long,
    val codeCacheBytes: Long
)

/**
 * Measures and clears app-local cache directories (`cacheDir`, `codeCacheDir`,
 * and the offline repository snapshots in `filesDir/offline-cache`) without
 * touching encrypted credentials, preferences, database records, or
 * downloaded APK files stored in `filesDir/downloads`.
 */
object AppCacheManager {
    fun measure(context: Context): AppCacheSummary {
        val cacheBytes = directorySize(context.cacheDir) +
            directorySize(File(context.filesDir, OFFLINE_CACHE_DIRECTORY))
        val codeCacheBytes = directorySize(context.codeCacheDir)
        return AppCacheSummary(
            totalBytes = cacheBytes + codeCacheBytes,
            cacheBytes = cacheBytes,
            codeCacheBytes = codeCacheBytes
        )
    }

    fun clearCache(context: Context): AppCacheSummary {
        val before = measure(context)
        clearDirectoryContents(context.cacheDir)
        clearDirectoryContents(context.codeCacheDir)
        clearDirectoryContents(File(context.filesDir, OFFLINE_CACHE_DIRECTORY))
        val after = measure(context)
        return AppCacheSummary(
            totalBytes = (before.totalBytes - after.totalBytes).coerceAtLeast(0L),
            cacheBytes = (before.cacheBytes - after.cacheBytes).coerceAtLeast(0L),
            codeCacheBytes = (before.codeCacheBytes - after.codeCacheBytes).coerceAtLeast(0L)
        )
    }

    internal fun directorySize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { directorySize(it) } ?: 0L
    }

    internal fun clearDirectoryContents(dir: File?) {
        if (dir == null || !dir.exists() || !dir.isDirectory) return
        dir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
    }

    // Same directory OfflineRepositoryCache writes snapshots to.
    private const val OFFLINE_CACHE_DIRECTORY = "offline-cache"

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L).toDouble()
        return when {
            safe >= 1024 * 1024 * 1024 -> String.format(Locale.US, "%.1f GB", safe / (1024 * 1024 * 1024))
            safe >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", safe / (1024 * 1024))
            safe >= 1024 -> String.format(Locale.US, "%.1f KB", safe / 1024)
            else -> "${safe.toLong()} B"
        }
    }
}
