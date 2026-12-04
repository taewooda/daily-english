package com.dailyenglish.study

import android.app.Application
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.WorkManagerProvider
import com.dailyenglish.study.sync.SyncWorker
import androidx.work.PeriodicWorkRequest
import androidx.work.ExistingPeriodicWorkPolicy
import java.util.concurrent.TimeUnit

class DailyEnglishApplication : Application(), WorkManagerProvider {
    override fun onCreate() {
        super.onCreate()
        schedulePeriodicSync()
    }

    private fun schedulePeriodicSync() {
        val syncRequest = PeriodicWorkRequest.Builder(SyncWorker::class.java, SyncWorker.SYNC_INTERVAL_HOURS, TimeUnit.HOURS)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            SyncWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            syncRequest
        )
    }

    override fun getWorkManagerConfiguration(): Configuration {
        return Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.DEBUG)
            .build()
    }
}