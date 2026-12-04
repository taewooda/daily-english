package com.dailyenglish.study

import android.os.Bundle
import com.dailyenglish.study.plugin.DailyEnglishPlugin
import com.getcapacitor.BridgeActivity
import com.getcapacitor.Plugin

class MainActivity : BridgeActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerPlugin(DailyEnglishPlugin())
    }

    override fun createInstance(): Array<out Plugin> {
        return arrayOf(DailyEnglishPlugin())
    }
}