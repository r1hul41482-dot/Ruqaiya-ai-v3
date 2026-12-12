package com.devil.ruqaiya.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class RuqaiyaAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var cursorView: CyanCursorOverlayView? = null
    private var windowManager: WindowManager? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Privacy rule: never monitor passively; never touch password fields.
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        removeCyanCursor()
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun showCyanCursor(x: Float, y: Float) {
        handler.post {
            val wm = windowManager ?: return@post
            if (cursorView == null) {
                cursorView = CyanCursorOverlayView(this)
                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    this.x = (x - 28).toInt()
                    this.y = (y - 28).toInt()
                }
                runCatching { wm.addView(cursorView, params) }
            } else {
                val lp = cursorView?.layoutParams as? WindowManager.LayoutParams ?: return@post
                lp.x = (x - 28).toInt()
                lp.y = (y - 28).toInt()
                runCatching { wm.updateViewLayout(cursorView, lp) }
            }
            handler.removeCallbacks(hideCursorRunnable)
            handler.postDelayed(hideCursorRunnable, 1800L)
        }
    }

    private val hideCursorRunnable = Runnable { removeCyanCursor() }

    private fun removeCyanCursor() {
        handler.post {
            val view = cursorView ?: return@post
            runCatching { windowManager?.removeViewImmediate(view) }
            cursorView = null
        }
    }

    fun tapAt(x: Float, y: Float) {
        showCyanCursor(x, y)
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun scrollForward() {
        val dm = resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val startY = dm.heightPixels * 0.72f
        val endY = dm.heightPixels * 0.28f
        showCyanCursor(cx, startY)
        val path = Path().apply {
            moveTo(cx, startY)
            lineTo(cx, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 280L)
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    /**
     * Explicit command flow:
     * "WhatsApp kholo Khan Baba ke search koro" -> Launch WhatsApp -> Tap search_view -> Type contact name ONLY.
     * Never captures password nodes and NEVER auto-sends without Boss confirmation.
     */
    fun openWhatsAppAndSearchName(contactName: String): Boolean {
        val launch = packageManager.getLaunchIntentForPackage("com.whatsapp") ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)

        handler.postDelayed({
            val root = rootInActiveWindow ?: return@postDelayed
            val searchNode = findNodeByIdsOrDesc(
                root,
                listOf("com.whatsapp:id/menuitem_search", "com.whatsapp:id/search_icon", "Search")
            )
            if (searchNode != null) {
                val rect = android.graphics.Rect()
                searchNode.getBoundsInScreen(rect)
                showCyanCursor(rect.centerX().toFloat(), rect.centerY().toFloat())
                searchNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            handler.postDelayed({
                val activeRoot = rootInActiveWindow ?: return@postDelayed
                val editNode = findEditableSafeNode(activeRoot)
                if (editNode != null) {
                    val rect = android.graphics.Rect()
                    editNode.getBoundsInScreen(rect)
                    showCyanCursor(rect.centerX().toFloat(), rect.centerY().toFloat())
                    val args = Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, contactName)
                    }
                    editNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                }
            }, 900L)
        }, 1200L)
        return true
    }

    fun tapWhatsAppSend(tries: Int = 3) {
        handler.postDelayed({
            val root = rootInActiveWindow
            val sendNode = root?.let {
                findNodeByIdsOrDesc(it, listOf("com.whatsapp:id/send", "Send"))
            }
            if (sendNode != null) {
                val rect = android.graphics.Rect()
                sendNode.getBoundsInScreen(rect)
                showCyanCursor(rect.centerX().toFloat(), rect.centerY().toFloat())
                sendNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            } else if (tries > 1) {
                tapWhatsAppSend(tries - 1)
            }
        }, 1600L)
    }

    fun tapFirstYouTubeVideo(tries: Int = 4) {
        handler.postDelayed({
            val root = rootInActiveWindow
            var clicked = false
            if (root != null && root.packageName?.toString() == "com.google.android.youtube") {
                val queue = ArrayDeque<AccessibilityNodeInfo>()
                queue.add(root)
                while (queue.isNotEmpty() && !clicked) {
                    val node = queue.removeFirst()
                    val desc = node.contentDescription?.toString().orEmpty()
                    val rect = android.graphics.Rect()
                    node.getBoundsInScreen(rect)
                    val looksLikeVideo = desc.length > 15 &&
                        (desc.contains("views", true) || desc.contains("ago", true) || desc.contains("minutes", true))
                    if (node.isClickable && looksLikeVideo && rect.top > 250) {
                        showCyanCursor(rect.centerX().toFloat(), rect.centerY().toFloat())
                        clicked = node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        if (!clicked) tapAt(rect.centerX().toFloat(), rect.centerY().toFloat())
                        clicked = true
                    }
                    for (i in 0 until node.childCount) {
                        node.getChild(i)?.let { queue.add(it) }
                    }
                }
            }
            if (!clicked && tries > 1) tapFirstYouTubeVideo(tries - 1)
        }, 2200L)
    }

    
    fun clickByText(target: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val nodes = root.findAccessibilityNodeInfosByText(target)
        for (n in nodes) {
            var cur: android.view.accessibility.AccessibilityNodeInfo? = n
            while (cur != null) {
                if (cur.isClickable && cur.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)) return true
                cur = cur.parent
            }
            val r = android.graphics.Rect(); n.getBoundsInScreen(r)
            if (r.width() > 0) { tapAt(r.centerX().toFloat(), r.centerY().toFloat()); return true }
        }
        return false
    }

    fun typeText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val node = findEditableSafeNode(root) ?: return false
        node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_FOCUS)
        val args = android.os.Bundle()
        args.putCharSequence(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        return node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun pressBack() = performGlobalAction(GLOBAL_ACTION_BACK)
    fun pressHome() = performGlobalAction(GLOBAL_ACTION_HOME)

    fun readScreenText(): String {
        val root = rootInActiveWindow ?: return ""
        val seen = linkedSetOf<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty() && seen.size < 40) {
            val node = queue.removeFirst()
            if (!node.isPassword) {
                val t = node.text?.toString()?.trim().orEmpty()
                val d = node.contentDescription?.toString()?.trim().orEmpty()
                if (t.length in 2..80) seen.add(t)
                if (d.length in 2..80) seen.add(d)
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return seen.joinToString(", ")
    }

    private fun findNodeByIdsOrDesc(
        root: AccessibilityNodeInfo,
        targets: List<String>
    ): AccessibilityNodeInfo? {
        for (target in targets) {
            if (target.contains(":id/")) {
                val byId = root.findAccessibilityNodeInfosByViewId(target)
                if (!byId.isNullOrEmpty()) return byId.first()
            }
        }
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (!node.isPassword) {
                val desc = node.contentDescription?.toString().orEmpty()
                val text = node.text?.toString().orEmpty()
                if (targets.any { t ->
                        desc.contains(t, ignoreCase = true) || text.contains(t, ignoreCase = true)
                    }
                ) {
                    return node
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun findEditableSafeNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isEditable && !node.isPassword) {
                return node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private class CyanCursorOverlayView(context: Context) : View(context) {
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#22D3EE")
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#AA22D3EE")
            style = Paint.Style.FILL
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            setMeasuredDimension(56, 56)
        }

        override fun onDraw(canvas: Canvas) {
            canvas.drawCircle(28f, 28f, 22f, ringPaint)
            canvas.drawCircle(28f, 28f, 9f, dotPaint)
        }
    }

    companion object {
        @Volatile
        var instance: RuqaiyaAccessibilityService? = null
            private set

        fun isEnabled(context: Context): Boolean {
            if (instance != null) return true
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabledServices.contains(context.packageName)
        }

        fun openAccessibilitySettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
