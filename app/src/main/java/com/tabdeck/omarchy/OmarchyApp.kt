package com.tabdeck.omarchy

import android.app.Application
import com.tabdeck.omarchy.data.AppContainer

/** Application entry point and manual dependency container holder. */
class OmarchyApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
