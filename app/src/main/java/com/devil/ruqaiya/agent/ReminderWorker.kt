package com.devil.ruqaiya.agent

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.devil.ruqaiya.MainActivity
import com.devil.ruqaiya.RuqaiyaApp
import com.devil.ruqaiya.data.DataStoreManager
import com.devil.ruqaiya.service.WakeWordService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE) ?: "Boss Rubel Reminder"
        val body = inputData.getString(KEY_BODY) ?: "Ruqaiya mone koray dicche Boss!"
        val isHealth = inputData.getBoolean(KEY_IS_HEALTH, false)

        postNotification(
            applicationContext,
            channelId = if (isHealth) RuqaiyaApp.CHANNEL_HEALTH else RuqaiyaApp.CHANNEL_REMINDERS,
            notifId = (System.currentTimeMillis() % 100000).toInt(),
            title = title,
            body = body
        )
        return Result.success()
    }

    companion object {
        const val KEY_TITLE = "reminder_title"
        const val KEY_BODY = "reminder_body"
        const val KEY_IS_HEALTH = "is_health"

        fun scheduleOneTimeReminder(context: Context, title: String, delayMinutes: Long) {
            val data = Data.Builder()
                .putString(KEY_TITLE, "Reminder: $title")
                .putString(KEY_BODY, "Boss Rubel, tumi eta mone korte bolsila!")
                .putBoolean(KEY_IS_HEALTH, false)
                .build()

            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delayMinutes.coerceAtLeast(1L), TimeUnit.MINUTES)
                .setInputData(data)
                .build()

            WorkManager.getInstance(context).enqueue(request)
        }

        fun scheduleWaterReminderEvery2Hours(context: Context) {
            val data = Data.Builder()
                .putString(KEY_TITLE, "Water Reminder Boss!")
                .putString(KEY_BODY, "2 ghonta hoise — Ek glass pani khao Boss Rubel!")
                .putBoolean(KEY_IS_HEALTH, true)
                .build()

            val request = PeriodicWorkRequestBuilder<ReminderWorker>(2, TimeUnit.HOURS)
                .setInputData(data)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "ruqaiya_water_2h",
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun postNotification(
            context: Context,
            channelId: String,
            notifId: Int,
            title: String,
            body: String
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            val tapIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingTap = PendingIntent.getActivity(
                context,
                notifId,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notif = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingTap)
                .build()

            runCatching {
                NotificationManagerCompat.from(context).notify(notifId, notif)
            }
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val label = intent.getStringExtra("alarm_label") ?: "Boss Alarm!"
        ReminderWorker.postNotification(
            context,
            RuqaiyaApp.CHANNEL_REMINDERS,
            9001,
            "Alarm: $label",
            "Otho Boss Rubel! Somoy hoye gese — Ruqaiya dakche."
        )
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val snapshot = DataStoreManager(context).getSnapshotOnce()
                if (snapshot.wakeWordServiceOn && (snapshot.agentToggles[19] == true || snapshot.agentToggles[2] == true)) {
                    WakeWordService.start(context)
                }
            }
            pendingResult.finish()
        }
    }
}
