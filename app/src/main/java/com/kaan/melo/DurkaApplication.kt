package com.kaan.melo

import android.app.Application
import com.kaan.melo.core.di.AppContainer
import timber.log.Timber

class DurkaApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree())
        Timber.i("Durka application initialized")
    }
}
