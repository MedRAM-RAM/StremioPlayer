package com.stremio.player

import android.app.Application
import com.stremio.player.di.AppContainer

class StremioApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
