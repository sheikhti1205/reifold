package dev.reifold.app

import android.app.Application
import dev.reifold.app.app.AppContainer

class ReiFoldApplication : Application() {

    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container.start()
    }
}
