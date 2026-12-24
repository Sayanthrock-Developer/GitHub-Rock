package com.sayanthrock.githubrock.updates

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.sayanthrock.githubrock.data.settings.AppPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

@Singleton
class UpdateCheckScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: AppPreferences
) {
    // Lazy: may be injected into Application before WorkManager is ready.
    private val workManager get() = WorkManager.getInstance(context)

    /** Call on app start and whenever the settings change. */
    suspend fun syncFromPreferences() = apply(preferences.scheduledUpdateChecks.first())

    fun apply(settings: ScheduledUpdateCheckSettings) {
        if (!settings.enabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(
            settings.normalizedIntervalMinutes.toLong(), TimeUnit.MINUTES
        )
            .setConstraints(ScheduledUpdateCheckPolicy.constraints(settings))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .addTag(WORK_NAME)
            .build()
        // UPDATE so interval/Wi-Fi changes take effect without duplicating work.
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** Manual one-off background check; the in-screen Check All stays untouched. */
    suspend fun checkNow() {
        val settings = preferences.scheduledUpdateChecks.first()
        val request = OneTimeWorkRequestBuilder<UpdateCheckWorker>()
            .setInputData(workDataOf(UpdateCheckWorker.KEY_MANUAL to true))
            .setConstraints(ScheduledUpdateCheckPolicy.constraints(settings.copy(enabled = true)))
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .addTag(WORK_NAME)
            .build()
        workManager.enqueueUniqueWork("$WORK_NAME-now", ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel() {
        workManager.cancelUniqueWork(WORK_NAME)
        workManager.cancelUniqueWork("$WORK_NAME-now")
    }

    companion object {
        const val WORK_NAME = "github-rock-scheduled-update-checks"
    }
}
