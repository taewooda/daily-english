package com.dailyenglish.study.wallpaper

import android.service.wallpaper.WallpaperService

class DailyEnglishWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine {
        return DailyEnglishEngine(this)
    }
}