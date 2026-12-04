package com.dailyenglish.study

import android.os.Bundle
import com.dailyenglish.study.plugin.DailyEnglishPlugin
import com.getcapacitor.BridgeActivity

class MainActivity : BridgeActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerPlugin(DailyEnglishPlugin::class.java)
    }
}