package dev.reifold.app

import android.app.Application
import dev.reifold.app.app.AppContainer
import dev.reifold.app.reminder.Notifications

class ReiFoldApplication : Application() {

    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        Notifications.ensureChannel(this)
        container.start()
    }
}
