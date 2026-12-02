package com.example

import android.app.Application
import com.example.data.StarPulseRepository

class AkashApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        StarPulseRepository.initContext(this)
        com.example.util.NotificationHelper.initNotificationChannels(this)
    }
}
