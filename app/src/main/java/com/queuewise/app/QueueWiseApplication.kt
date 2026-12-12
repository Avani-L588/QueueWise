package com.queuewise.app

import android.app.Application
import com.queuewise.app.data.QueueRepositoryProvider

/**
 * Application entry point that wires the local Room database repository once on startup.
 */
class QueueWiseApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        QueueRepositoryProvider.initialize(this)
    }
}
