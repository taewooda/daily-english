package com.dailyenglish.study.wallpaper

import android.service.wallpaper.WallpaperService
import com.dailyenglish.study.data.DataRepository

class DailyEnglishWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine {
        return DailyEnglishEngine()
    }
}