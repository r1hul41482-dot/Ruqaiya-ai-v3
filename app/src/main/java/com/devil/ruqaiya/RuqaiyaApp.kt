package com.devil.ruqaiya

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class RuqaiyaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val f = java.io.File(getExternalFilesDir(null), "crash.txt")
                f.writeText("CRASH " + java.util.Date() + "\n" + android.util.Log.getStackTraceString(e))
            }
            prev?.uncaughtException(t, e)
        }
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return

            val wakeChannel = NotificationChannel(
                CHANNEL_WAKE_SERVICE,
                "Ruqaiya Always-On Voice",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Silent notification while Ruqaiya listens for Hey Ruqaiya"
                setSound(null, null)
                enableVibration(false)
            }

            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                "Ruqaiya Reminders & Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reminders, alarms, and Boss To-Do alerts"
            }

            val healthChannel = NotificationChannel(
                CHANNEL_HEALTH,
                "Ruqaiya Health & Water",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Water & wellness reminders for Boss Rubel"
            }

            nm.createNotificationChannel(wakeChannel)
            nm.createNotificationChannel(reminderChannel)
            nm.createNotificationChannel(healthChannel)
        }
    }

    companion object {
        const val CHANNEL_WAKE_SERVICE = "ruqaiya_wake_channel"
        const val CHANNEL_REMINDERS = "ruqaiya_reminder_channel"
        const val CHANNEL_HEALTH = "ruqaiya_health_channel"
    }
}
