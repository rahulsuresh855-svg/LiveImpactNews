package com.liveimpact.news.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.liveimpact.news.LiveImpactApp
import com.liveimpact.news.domain.ImpactLevel
import java.util.concurrent.TimeUnit

class NewsSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (LiveSyncForegroundService.isRunning.value) {
            return Result.success()
        }
        val app = applicationContext as LiveImpactApp
        val storage = app.storage
        val repository = app.repository
        val result = repository.fetchLiveNews()

        if (result.fromCacheOnly) {
            return Result.retry()
        }

        if (storage.isHighImpactAlertsEnabled()) {
            val notified = storage.getNotifiedIds()
            val freshHighImpact = result.articles
                .filter { it.impactLevel == ImpactLevel.HIGH && !notified.contains(it.id) }
                .take(2)

            freshHighImpact.forEach { article ->
                NotificationHelper.showHighImpactAlert(applicationContext, article)
            }
            storage.markNotified(freshHighImpact.map { it.id })
        }

        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "live_impact_news_periodic_sync"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<NewsSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
