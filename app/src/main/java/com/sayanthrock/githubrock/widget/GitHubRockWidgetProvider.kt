package com.sayanthrock.githubrock.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.widget.RemoteViews
import com.sayanthrock.githubrock.R
import com.sayanthrock.githubrock.core.security.KeystoreTokenStore
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray

internal data class WidgetSummary(
    val signedIn: Boolean,
    val unreadNotifications: Int?,
    val activeDownloads: Int,
    val completedDownloads: Int,
    val latestDownload: String?
)

internal fun widgetNotificationText(summary: WidgetSummary): String = when {
    !summary.signedIn -> "Sign in to see notifications"
    summary.unreadNotifications == null -> "Notifications unavailable"
    summary.unreadNotifications == 0 -> "No unread notifications"
    summary.unreadNotifications == 1 -> "1 unread notification"
    else -> "${summary.unreadNotifications} unread notifications"
}

internal fun widgetDownloadText(summary: WidgetSummary): String = when {
    summary.activeDownloads > 0 ->
        "${summary.activeDownloads} downloading" +
            if (summary.completedDownloads > 0) " \u2022 ${summary.completedDownloads} ready" else ""
    summary.completedDownloads > 0 -> "${summary.completedDownloads} downloads ready"
    summary.latestDownload != null -> "Latest: ${summary.latestDownload}"
    else -> "No downloads yet"
}

/**
 * Home-screen widget with real unread-notification and download state plus
 * quick shortcuts. Updates are battery-conscious: the system refreshes at
 * most every 30 minutes (see widget info) or when the user taps refresh.
 */
class GitHubRockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        Thread {
            try {
                val summary = loadSummary(context)
                appWidgetIds.forEach { id ->
                    appWidgetManager.updateAppWidget(id, buildViews(context, summary))
                }
            } finally {
                pendingResult.finish()
            }
        }.start()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, GitHubRockWidgetProvider::class.java))
            if (ids.isNotEmpty()) onUpdate(context, manager, ids)
        }
    }

    private fun buildViews(context: Context, summary: WidgetSummary): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_github_rock)
        views.setTextViewText(R.id.widget_notifications, widgetNotificationText(summary))
        views.setTextViewText(R.id.widget_downloads, widgetDownloadText(summary))
        views.setOnClickPendingIntent(R.id.widget_notifications, deepLink(context, "notifications", 1))
        views.setOnClickPendingIntent(R.id.widget_downloads, deepLink(context, "downloads", 2))
        views.setOnClickPendingIntent(R.id.shortcut_home, deepLink(context, "home", 3))
        views.setOnClickPendingIntent(R.id.shortcut_repos, deepLink(context, "repositories", 4))
        views.setOnClickPendingIntent(R.id.shortcut_builds, deepLink(context, "builds", 5))
        views.setOnClickPendingIntent(R.id.shortcut_downloads, deepLink(context, "downloads", 6))
        views.setOnClickPendingIntent(R.id.shortcut_profile, deepLink(context, "profile", 7))
        val refreshIntent = Intent(context, GitHubRockWidgetProvider::class.java).setAction(ACTION_REFRESH)
        views.setOnClickPendingIntent(
            R.id.widget_refresh,
            PendingIntent.getBroadcast(
                context, 8, refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        return views
    }

    private fun deepLink(context: Context, host: String, requestCode: Int): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("githubrock://$host")).apply {
            setPackage(context.packageName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun loadSummary(context: Context): WidgetSummary {
        val tokenStore = runCatching { KeystoreTokenStore(context) }.getOrNull()
        val token = tokenStore?.read()?.accessToken?.takeIf { it.isNotBlank() }
        val signedIn = token != null && tokenStore?.guestMode() != true
        val unread = if (signedIn && token != null) {
            fetchUnreadCount(token)?.also { cacheUnread(context, it) } ?: cachedUnread(context)
        } else {
            null
        }
        val downloads = loadDownloads(context)
        return WidgetSummary(
            signedIn = signedIn,
            unreadNotifications = unread,
            activeDownloads = downloads.first,
            completedDownloads = downloads.second,
            latestDownload = downloads.third
        )
    }

    private fun fetchUnreadCount(token: String): Int? = runCatching {
        val connection = URL("https://api.github.com/notifications?all=false&per_page=50")
            .openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            connection.setRequestProperty("User-Agent", "GitHub-Rock-Widget")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val array = JSONArray(body)
            (0 until array.length()).count { array.optJSONObject(it)?.optBoolean("unread") == true }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    private fun cacheUnread(context: Context, count: Int) {
        context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_UNREAD, count).apply()
    }

    private fun cachedUnread(context: Context): Int? {
        val prefs = context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
        return if (prefs.contains(KEY_UNREAD)) prefs.getInt(KEY_UNREAD, 0) else null
    }

    /** Returns active count, completed count and latest file name from the downloads table. */
    private fun loadDownloads(context: Context): Triple<Int, Int, String?> = runCatching {
        val file = context.getDatabasePath("github-rock.db")
        if (!file.exists()) return@runCatching Triple(0, 0, null)
        val database = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            var active = 0
            var completed = 0
            database.rawQuery("SELECT status, COUNT(*) FROM downloads GROUP BY status", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val count = cursor.getInt(1)
                    when (cursor.getString(0)) {
                        "queued", "downloading", "retrying" -> active += count
                        "completed", "installable" -> completed += count
                    }
                }
            }
            var latest: String? = null
            database.rawQuery(
                "SELECT fileName FROM downloads ORDER BY createdAt DESC LIMIT 1", null
            ).use { cursor ->
                if (cursor.moveToFirst()) latest = cursor.getString(0)
            }
            Triple(active, completed, latest)
        } finally {
            database.close()
        }
    }.getOrDefault(Triple(0, 0, null))

    companion object {
        const val ACTION_REFRESH = "com.sayanthrock.githubrock.widget.REFRESH"
        private const val CACHE_PREFS = "github_rock_widget"
        private const val KEY_UNREAD = "unread_notifications"
    }
}
