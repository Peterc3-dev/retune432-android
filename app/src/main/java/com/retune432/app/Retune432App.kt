package com.retune432.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class Retune432App : Application() {

    companion object {
        const val CHANNEL_ID = "retune432_conversion"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Conversion Progress",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows progress during audio conversion"
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }
}
