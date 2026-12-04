package com.dailyenglish.study.plugin

import android.content.Context
import android.content.Intent
import android.app.WallpaperManager
import com.dailyenglish.study.data.DataRepository
import com.dailyenglish.study.data.StudyItemEntity
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import kotlin.properties.Delegates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@CapacitorPlugin(name = "DailyEnglishPlugin")
class DailyEnglishPlugin : Plugin() {

    private val repository: DataRepository by lazy { DataRepository.getInstance(context) as DataRepository }
    private val scope = CoroutineScope(Dispatchers.IO)

    @PluginMethod
    fun getCurrentItem(call: PluginCall) {
        scope.launch {
            val item = repository.getRandomItem()
            mainHandler {
                if (item != null) {
                    call.resolve(itemToJSObject(item))
                } else {
                    call.reject("No items available")
                }
            }
        }
    }

    @PluginMethod
    fun refreshNow(call: PluginCall) {
        // Trigger immediate sync - could broadcast to SyncWorker
        // For now, just return current random item
        scope.launch {
            val item = repository.getRandomItem()
            mainHandler {
                if (item != null) {
                    call.resolve(itemToJSObject(item))
                } else {
                    call.reject("No items available")
                }
            }
        }
    }

    @PluginMethod
    fun openApp(call: PluginCall) {
        val intent = Intent(context, com.dailyenglish.study.MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        call.resolve()
    }

    @PluginMethod
    fun setAsWallpaper(call: PluginCall) {
        val wallpaperManager = WallpaperManager.getInstance(context)
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
        intent.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
            android.content.ComponentName(context, com.dailyenglish.study.wallpaper.DailyEnglishWallpaperService::class.java))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        call.resolve()
    }

    @PluginMethod
    fun isWallpaperActive(call: PluginCall) {
        val wallpaperManager = WallpaperManager.getInstance(context)
        val currentWallpaper = wallpaperManager.wallpaperInfo
        val isActive = currentWallpaper?.packageName == context.packageName &&
            currentWallpaper?.serviceName == "com.dailyenglish.study.wallpaper.DailyEnglishWallpaperService"
        val result = JSObject().put("active", isActive)
        call.resolve(result)
    }

    @PluginMethod
    fun setBackendUrl(call: PluginCall) {
        val url = call.getString("url") ?: ""
        val prefs = context.getSharedPreferences("daily_english_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("backend_base_url", url).apply()
        call.resolve(JSObject().put("success", true))
    }

    @PluginMethod
    fun getBackendUrl(call: PluginCall) {
        val prefs = context.getSharedPreferences("daily_english_prefs", Context.MODE_PRIVATE)
        val url = prefs.getString("backend_base_url", "https://your-backend-domain.com/api/") ?: ""
        call.resolve(JSObject().put("url", url))
    }

    @PluginMethod
    fun triggerCrawlNow(call: PluginCall) {
        scope.launch {
            val crawler = com.dailyenglish.study.sync.ContentCrawler(context)
            val saved = crawler.crawlAndSave()
            mainHandler {
                call.resolve(JSObject().put("saved", saved))
            }
        }
    }

    private fun itemToJSObject(item: StudyItemEntity): JSObject {
        return JSObject().apply {
            put("id", item.id)
            put("english", item.english)
            put("korean", item.korean)
            put("category", item.category)
            put("word", item.word)
            put("meaning", item.meaning)
            put("example_sentence", item.example_sentence)
            put("is_saved", item.is_saved)
            put("learned_on", item.learned_on)
            put("reviewed_at", item.reviewed_at)
        }
    }

    private fun mainHandler(action: () -> Unit) {
        bridge?.activity?.runOnUiThread(action)
    }
}