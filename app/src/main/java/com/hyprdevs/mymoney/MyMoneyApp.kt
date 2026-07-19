package com.hyprdevs.mymoney

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.hyprdevs.mymoney.utils.NotificationReceiver
import java.util.Calendar

class MyMoneyApp : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        scheduleDailyReminder()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            
            val channels = listOf(
                NotificationChannel("daily_reminder", "Daily Reminders", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel("general_updates", "General Updates", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel("transaction_alerts", "Transaction Alerts", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel("budget_alerts", "Budget Alerts", NotificationManager.IMPORTANCE_DEFAULT)
            )
            
            notificationManager.createNotificationChannels(channels)
        }
    }

    private fun scheduleDailyReminder() {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, NotificationReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            this, 
            0, 
            intent, 
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 20) // 8:00 PM
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (before(Calendar.getInstance())) {
                add(Calendar.DATE, 1)
            }
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            calendar.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }
}
