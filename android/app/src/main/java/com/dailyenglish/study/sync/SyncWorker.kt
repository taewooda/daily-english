package com.dailyenglish.study.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.dailyenglish.study.data.AppDatabase
import com.dailyenglish.study.data.DataRepository
import com.dailyenglish.study.data.StudyItemEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class SyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val repository = DataRepository.getInstance(context)
    private val contentCrawler = ContentCrawler(context)
    private val apiService = createApiService()

    override suspend fun doWork(): Result {
        return try {
            var totalSaved = 0

            // 1. Local RSS crawling (BBC/VOA) - runs daily
            val crawledSaved = contentCrawler.crawlAndSave()
            totalSaved += crawledSaved
            Log.d("SyncWorker", "Local crawl saved $crawledSaved items")

            // 2. Backend sync - runs hourly (if configured)
            val backendSaved = syncWithBackend()
            totalSaved += backendSaved

            Log.d("SyncWorker", "Sync complete. Total saved: $totalSaved")
            Result.success()
        } catch (e: Exception) {
            Log.e("SyncWorker", "Sync failed", e)
            Result.retry()
        }
    }

    private suspend fun syncWithBackend(): Int {
        return try {
            val baseUrl = getBaseUrl()
            if (baseUrl.isNullOrEmpty() || baseUrl == "https://your-backend-domain.com/api/") {
                Log.d("SyncWorker", "Backend URL not configured, skipping backend sync")
                return 0
            }

            val response = apiService.getItems()
            if (response.isSuccessful) {
                response.body()?.let { items ->
                    repository.insertAll(items)
                    return@syncWithBackend items.size
                }
                0
            } else {
                Log.w("SyncWorker", "Backend sync failed: ${response.code()}")
                0
            }
        } catch (e: Exception) {
            Log.e("SyncWorker", "Backend sync error", e)
            0
        }
    }

    private fun getBaseUrl(): String {
        // Check if there's a configured base URL in shared preferences or config
        val prefs = applicationContext.getSharedPreferences("daily_english_prefs", Context.MODE_PRIVATE)
        return prefs.getString("backend_base_url", "https://your-backend-domain.com/api/") ?: ""
    }

    private fun createApiService(): ApiService {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

        val baseUrl = getBaseUrl()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ApiService::class.java)
    }

    companion object {
        const val WORK_NAME = "daily_english_sync"
        const val SYNC_INTERVAL_HOURS = 1L
    }
}

// Separate worker for daily crawling at 3 AM
class DailyCrawlWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val contentCrawler = ContentCrawler(context)

    override suspend fun doWork(): Result {
        return try {
            val saved = contentCrawler.crawlAndSave()
            Log.d("DailyCrawlWorker", "Daily crawl saved $saved items")
            Result.success()
        } catch (e: Exception) {
            Log.e("DailyCrawlWorker", "Daily crawl failed", e)
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "daily_english_crawl"
    }
}