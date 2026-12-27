package com.chilly.derootify

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class DeRootifyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "cleanup_resume",
                "Cleanup session recovery",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifies you to resume root-removal verification after a reboot."
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
