package com.dailyenglish.study

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.WorkManagerProvider
import androidx.work.PeriodicWorkRequest
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.Constraints
import androidx.work.NetworkType
import com.dailyenglish.study.sync.SyncWorker
import com.dailyenglish.study.sync.DailyCrawlWorker
import java.util.concurrent.TimeUnit

class DailyEnglishApplication : Application(), WorkManagerProvider {
    override fun onCreate() {
        super.onCreate()
        schedulePeriodicSync()
        scheduleDailyCrawl()
    }

    private fun schedulePeriodicSync() {
        val syncRequest = PeriodicWorkRequest.Builder(SyncWorker::class.java, SyncWorker.SYNC_INTERVAL_HOURS, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build())
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            SyncWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            syncRequest
        )
    }

    private fun scheduleDailyCrawl() {
        // Calculate delay until next 3 AM
        val now = System.currentTimeMillis()
        val calendar = java.util.Calendar.getInstance().apply {
            timeInMillis = now
            set(java.util.Calendar.HOUR_OF_DAY, 3)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            if (timeInMillis <= now) {
                add(java.util.Calendar.DAY_OF_MONTH, 1)
            }
        }

        val initialDelay = calendar.timeInMillis - now

        val crawlRequest = PeriodicWorkRequest.Builder(DailyCrawlWorker::class.java, 24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build())
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            DailyCrawlWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            crawlRequest
        )
    }

    override fun getWorkManagerConfiguration(): Configuration {
        return Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.DEBUG)
            .build()
    }
}