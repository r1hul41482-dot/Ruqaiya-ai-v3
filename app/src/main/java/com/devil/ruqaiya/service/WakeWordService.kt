package com.devil.ruqaiya.service

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.devil.ruqaiya.MainActivity
import com.devil.ruqaiya.RuqaiyaApp
import com.devil.ruqaiya.agent.AgentManager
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
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var voice: VoiceAgent? = null
    private var agent: AgentManager? = null
    private var commandMode = false
    private var busy = false
    private var lastWake = 0L
    private var bubble: TextView? = null
    private var wm: WindowManager? = null

    override fun onCreate() {
        super.onCreate()
        voice = VoiceAgent(this)
        agent = runCatching { AgentManager(application) }.getOrNull()
        runCatching { startForegroundNotif() }
        runCatching { showBubble() }
        runCatching { listenLoop() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "TALK_NOW") startCommandMode()
        return START_STICKY
    }
    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundNotif() {
        val pi = PendingIntent.getActivity(this, 101,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(this, RuqaiyaApp.CHANNEL_WAKE_SERVICE)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Ruqaiya sunche Boss")
            .setContentText("Hey Devil bolo, ba floating mic e chap dao")
            .setPriority(NotificationCompat.PRIORITY_LOW).setSilent(true)
            .setOngoing(true).setContentIntent(pi).build()
        val type = if (Build.VERSION.SDK_INT >= 30) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
        ServiceCompat.startForeground(this, 4023, notif, type)
    }

    private fun isWake(t: String): Boolean {
        val l = t.lowercase()
        return listOf("devil","debhil","debil","hey boss","ruqaiya","rukaiya").any { l.contains(it) }
    }

    private fun listenLoop() {
        voice?.startListening(continuous = true,
            onFinalResult = { heard -> onHeard(heard) },
            onPartial = { part ->
                if (!commandMode && !busy && isWake(part)) onHeard(part)
            })
    }

    private fun onHeard(heard: String) {
        if (busy) return
        val lower = heard.lowercase().trim()
        if (!commandMode) {
            if (!isWake(lower)) return
            if (System.currentTimeMillis() - lastWake < 3000) return
            lastWake = System.currentTimeMillis()
            val rest = lower.replace(Regex("hey devil|devil|hey boss|ruqaiya"), "").trim()
            if (rest.length > 3) runCommand(rest) else startCommandMode()
            return
        }
        if (lower.contains("stop") || lower.contains("bondho") || lower.contains("chup")) {
            commandMode = false; setBubble("🎤")
            voice?.speak("Thik ache Boss, dakle abar ashbo")
            return
        }
        runCommand(heard)
    }

    private fun startCommandMode() {
        commandMode = true; setBubble("🔴")
        voice?.playWakeDing()
        voice?.speak("Haan Boss, bolo?")
        scope.launch { delay(20000); if (commandMode && !busy) { commandMode = false; setBubble("🎤") } }
    }

    private fun runCommand(cmd: String) {
        busy = true; commandMode = true; setBubble("⏳")
        voice?.stopListening()
        Toast.makeText(this, "Boss: $cmd", Toast.LENGTH_SHORT).show()
        val a = agent
        if (a == null) { voice?.speak("Boss brain ready na"); resume(); return }
        a.sendChatOrCommand(cmd)
        scope.launch {
            delay(2500)
            var waited = 0
            while ((a.isThinking.value || a.voiceAgent.isSpeaking.value) && waited < 40000) {
                delay(500); waited += 500
            }
            delay(600)
            resume()
        }
    }

    private fun resume() {
        busy = false; setBubble("🔴")
        listenLoop()
        scope.launch { delay(25000); if (!busy) { commandMode = false; setBubble("🎤") } }
    }

    private fun bubbleBg(ring: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        colors = intArrayOf(0xFF1A0B14.toInt(), 0xFF000000.toInt())
        gradientType = GradientDrawable.RADIAL_GRADIENT; gradientRadius = 90f
        setStroke(6, ring)
    }
    private fun setBubble(t: String) {
        bubble?.text = if (t == "⏳") "⏳" else "🎤"
        bubble?.background = bubbleBg(when (t) {
            "🔴" -> 0xFFFF1744.toInt()
            "⏳" -> 0xFF22D3EE.toInt()
            else -> 0xFF7C3AED.toInt()
        })
    }

    private fun showBubble() {
        if (!Settings.canDrawOverlays(this)) return
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val tv = TextView(this).apply {
            text = "🎤"; textSize = 30f; gravity = Gravity.CENTER
            background = bubbleBg(0xFF7C3AED.toInt())
        }
        val type = if (Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val lp = WindowManager.LayoutParams(180, 180, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.END; x = 20; y = 420
        }
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; startX = lp.x; startY = lp.y; moved = false; true }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt(); val dy = (e.rawY - downY).toInt()
                    if (kotlin.math.abs(dx) + kotlin.math.abs(dy) > 24) moved = true
                    lp.x = startX - dx; lp.y = startY + dy
                    runCatching { wm?.updateViewLayout(tv, lp) }; true
                }
                MotionEvent.ACTION_UP -> { if (!moved) startCommandMode(); true }
                else -> false
            }
        }
        bubble = tv
        runCatching { wm?.addView(tv, lp) }
    }

    override fun onDestroy() {
        bubble?.let { runCatching { wm?.removeView(it) } }
        voice?.release(); scope.cancel(); super.onDestroy()
    }

    companion object {
        private val _wakeEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
        val wakeEvents: SharedFlow<String> = _wakeEvents
        private val _batteryAutoOffEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
        val batteryAutoOffEvents: SharedFlow<Unit> = _batteryAutoOffEvents
        fun start(context: Context) {
            runCatching {
                val i = Intent(context, WakeWordService::class.java)
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i)
            }
        }
        fun stop(context: Context) { context.stopService(Intent(context, WakeWordService::class.java)) }
    }
}
