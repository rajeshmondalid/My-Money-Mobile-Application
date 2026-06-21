package com.hyprdevs.mymoney

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
class MyMoneyApp : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            
            val channels = listOf(
                NotificationChannel("general_updates", "General Updates", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel("transaction_alerts", "Transaction Alerts", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel("budget_alerts", "Budget Alerts", NotificationManager.IMPORTANCE_DEFAULT)
            )
            
            notificationManager.createNotificationChannels(channels)
        }
    }
}
