package com.trailpack.app

import android.app.Application
import com.trailpack.app.work.HoldExpiryWorker
import com.trailpack.app.work.NotificationHelper

// Runs once when the app process starts
class TrailPackApp : Application() {

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)
        // Releases unpaid holds every 15 minutes, even when the app is closed
        HoldExpiryWorker.schedule(this)
    }
}
