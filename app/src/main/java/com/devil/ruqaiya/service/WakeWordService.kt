package com.devil.ruqaiya.service

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.devil.ruqaiya.MainActivity
import com.devil.ruqaiya.RuqaiyaApp
import com.devil.ruqaiya.agent.VoiceAgent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

class WakeWordService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var voiceAgent: VoiceAgent? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val batteryMonitorHandler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        voiceAgent = VoiceAgent(this)
        acquirePartialWakeLock()
        startSilentForeground()
        startWakeWordRecognition()
        startBatteryGuardLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun acquirePartialWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Ruqaiya:WakeWordLock").apply {
            setReferenceCounted(false)
            runCatching { acquire(60 * 60 * 1000L) }
        }
    }

    private fun startSilentForeground() {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(this, RuqaiyaApp.CHANNEL_WAKE_SERVICE)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Ruqaiya sunche...")
            .setContentText("Hey Ruqaiya / Ruqaiya / Hey Boss bolle jege uthbe")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setOngoing(true)
            .setContentIntent(pi)
            .build()

        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        ServiceCompat.startForeground(this, FOREGROUND_ID, notif, fgType)
    }

    private fun startWakeWordRecognition() {
        voiceAgent?.startListening(
            continuous = true,
            onFinalResult = { heard ->
                val lower = heard.lowercase()
                val triggered = lower.contains("hey ruqaiya") ||
                    lower.contains("ruqaiya") ||
                    lower.contains("hey boss")
                if (triggered) {
                    voiceAgent?.playWakeDing()
                    voiceAgent?.speak("Haan Boss, bolo?")
                    val wakeIntent = Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra("WAKE_TRIGGERED", true)
                        putExtra("WAKE_COMMAND", heard)
                    }
                    runCatching { startActivity(wakeIntent) }
                    serviceScope.launch {
                        _wakeEvents.emit(heard)
                    }
                }
            }
        )
    }

    private fun startBatteryGuardLoop() {
        serviceScope.launch(Dispatchers.IO) {
            while (true) {
                delay(30_000L)
                val bm = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                val level = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
                val statusIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val plugged = statusIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
                if (level in 1..19 && plugged == 0) {
                    _batteryAutoOffEvents.emit(Unit)
                    stopSelf()
                    break
                }
            }
        }
    }

    override fun onDestroy() {
        batteryMonitorHandler.removeCallbacksAndMessages(null)
        voiceAgent?.release()
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val FOREGROUND_ID = 4023
        private val _wakeEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
        val wakeEvents: SharedFlow<String> = _wakeEvents

        private val _batteryAutoOffEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
        val batteryAutoOffEvents: SharedFlow<Unit> = _batteryAutoOffEvents

        fun start(context: Context) {
            val intent = Intent(context, WakeWordService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WakeWordService::class.java))
        }
    }
}
