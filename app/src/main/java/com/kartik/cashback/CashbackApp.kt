package com.kartik.cashback

import android.app.Application
import com.kartik.cashback.data.AppContainer

class CashbackApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
