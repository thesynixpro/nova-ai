package com.novaai.app

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class NovaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@NovaApp)
            modules(appModule)
        }
    }
}
