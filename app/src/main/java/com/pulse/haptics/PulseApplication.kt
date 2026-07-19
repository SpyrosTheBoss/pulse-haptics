package com.pulse.haptics

import android.app.Application
import androidx.work.Configuration
import com.pulse.haptics.di.ServiceLocator
import java.util.concurrent.Executors

class PulseApplication : Application(), Configuration.Provider {
    lateinit var locator: ServiceLocator
        private set

    override fun onCreate() {
        super.onCreate()
        locator = ServiceLocator(this)
    }

    // Background haptic pre-analysis decodes a whole song into memory per job; capping
    // WorkManager to a single worker thread keeps it from running several of those
    // concurrently and starving/OOM-pressuring whatever song is actively playing.
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setExecutor(Executors.newFixedThreadPool(1))
            .build()
}
