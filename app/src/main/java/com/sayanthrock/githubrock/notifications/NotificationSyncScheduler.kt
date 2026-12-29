package com.sayanthrock.githubrock.notifications

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationSyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    // Lazy: this is injected into Application, before WorkManager is ready.
    private val workManager get() = WorkManager.getInstance(context)
    private val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Keep a periodic background check alive; the worker guards guest/off states. */
    fun ensureScheduled() {
        val request = PeriodicWorkRequestBuilder<NotificationSyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 1, TimeUnit.MINUTES)
            .addTag(TAG)
            .build()
        runCatching { workManager.enqueueUniquePeriodicWork(TAG, ExistingPeriodicWorkPolicy.KEEP, request) }
    }

    fun syncNow() {
        val request = OneTimeWorkRequestBuilder<NotificationSyncWorker>()
            .setConstraints(constraints)
            .addTag(TAG)
            .build()
        runCatching { workManager.enqueueUniqueWork("$TAG-now", ExistingWorkPolicy.REPLACE, request) }
    }

    fun cancel() {
        runCatching { workManager.cancelUniqueWork(TAG) }
        runCatching { workManager.cancelUniqueWork("$TAG-now") }
    }

    private companion object {
        const val TAG = "github-notification-sync"
    }
}
