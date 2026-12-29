package com.sayanthrock.githubrock.updates

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Process
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import com.sayanthrock.githubrock.data.settings.AppPreferences
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Background check of every enabled tracked app (GitHub + Codeberg/Forgejo/Gitea via
 * [GitHubAppUpdateRepository.checkForUpdate]). Discovery only: it records the latest
 * release and notifies once per new version; downloading/installing need explicit taps.
 */
@HiltWorker
class UpdateCheckWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val dao: TrackedAppDao,
    private val updates: GitHubAppUpdateRepository,
    private val preferences: AppPreferences,
    private val notifications: UpdateNotificationManager
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val settings = preferences.scheduledUpdateChecks.first()
        // Periodic work is cancelled on disable; this guards an already-queued run.
        // A manual one-off check (KEY_MANUAL) always runs.
        val manual = inputData.getBoolean(KEY_MANUAL, false)
        if (!settings.enabled && !manual) return Result.success()
        // Do not compete with the user: hold periodic checks while GitHub
        // Rock is in the foreground and let WorkManager retry later.
        if (ScheduledUpdateCheckPolicy.shouldHoldBackgroundCheck(manual, isAppInForeground())) {
            return Result.retry()
        }
        val apps = dao.observeAll().first().filter { it.enabled && !it.permanentlyIgnored }
        if (apps.isEmpty()) return Result.success()

        refreshInstalledVersions()
        var transientFailures = 0
        var rateLimited = false
        val notified = preferences.notifiedUpdateKeys.first().toMutableSet()
        var notifiedChanged = false

        // Batch: one release request per distinct source in this run.
        for (result in updates.checkForUpdates(apps.map { it.id })) {
            result.fold(
                onSuccess = { check ->
                    val refreshed = check.trackedApp
                    if (ScheduledUpdateCheckPolicy.shouldNotify(refreshed, notified) &&
                        notifications.showUpdateAvailable(refreshed)
                    ) {
                        // Only mark notified when actually shown: if permission
                        // is granted later, this version must still notify.
                        notified += ScheduledUpdateCheckPolicy.notificationKey(refreshed)
                        notifiedChanged = true
                    }
                },
                onFailure = { error ->
                    when {
                        // Respect the limit: next period tries again.
                        ScheduledUpdateCheckPolicy.isRateLimit(error) -> rateLimited = true
                        ScheduledUpdateCheckPolicy.isTransient(error) -> transientFailures++
                        else -> Unit // no stable release / bad source: not retryable
                    }
                }
            )
        }
        if (notifiedChanged) {
            preferences.setNotifiedUpdateKeys(ScheduledUpdateCheckPolicy.pruneNotifiedKeys(notified))
        }
        return when {
            rateLimited -> Result.success()
            transientFailures > 0 && runAttemptCount < MAX_RETRIES -> Result.retry()
            else -> Result.success()
        }
    }

    /** Installed versions can change outside GitHub Rock; re-read before comparing. */
    private suspend fun refreshInstalledVersions() = withContext(Dispatchers.IO) {
        dao.observeAll().first().forEach { app ->
            val pkg = app.packageName?.takeIf(String::isNotBlank) ?: return@forEach
            val info = runCatching {
                @Suppress("DEPRECATION")
                val packageInfo = applicationContext.packageManager.getPackageInfo(pkg, 0)
                val code = if (Build.VERSION.SDK_INT >= 28) packageInfo.longVersionCode
                else @Suppress("DEPRECATION") packageInfo.versionCode.toLong()
                packageInfo.versionName to code
            }.getOrNull() ?: return@forEach
            updates.setInstalledVersion(app.id, pkg, info.first, info.second)
        }
    }

    private fun isAppInForeground(): Boolean {
        val manager = applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return false
        val pid = Process.myPid()
        return manager.runningAppProcesses.orEmpty().any {
            it.pid == pid &&
                it.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        }
    }

    companion object {
        const val KEY_MANUAL = "manual_update_check"
        private const val MAX_RETRIES = 2
    }
}
