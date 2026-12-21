package com.suhas.dotisland.overlay

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

/** Lightweight, touchable Dynamic-Island-style overlay. It deliberately does not inspect window text. */
class DotIslandAccessibilityService : AccessibilityService() {
    private lateinit var windowManager: WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var island: LinearLayout? = null
    private var titleView: TextView? = null
    private var detailView: TextView? = null
    private var expanded = false
    private var batteryPercent = -1
    private var charging = false
    private var currentTitle = "DOT ISLAND"
    private var currentDetail = "Ready • Tap to expand"
    private var lastApp = ""
    private var receiverRegistered = false
    private var widthAnimator: ValueAnimator? = null
    private var notificationVisible = false

    private val updates = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    batteryPercent = if (level >= 0) (level * 100f / scale).roundToInt() else -1
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val wasCharging = charging
                    charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                    if (charging && !wasCharging && !notificationVisible) {
                        currentTitle = "CHARGING"
                        currentDetail = "Battery connected"
                        expandTemporarily(2600L)
                    } else if (!charging && wasCharging && !notificationVisible) {
                        currentTitle = "DOT ISLAND"
                        currentDetail = "Ready • Tap to expand"
                    }
                    renderText()
                }
                ACTION_NOTIFICATION_UPDATE -> {
                    val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().trim()
                    val detail = intent.getStringExtra(EXTRA_DETAIL).orEmpty().trim()
                    if (title.isNotEmpty()) {
                        currentTitle = title.take(32)
                        currentDetail = detail.ifEmpty { "Notification received" }.take(84)
                        notificationVisible = true
                        renderText()
                        expandTemporarily(4800L)
                    }
                }
                Intent.ACTION_SCREEN_OFF -> collapse()
                Intent.ACTION_SCREEN_ON -> renderText()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createIsland()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(ACTION_NOTIFICATION_UPDATE)
        }
        ContextCompat.registerReceiver(this, updates, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
        // Read the sticky battery snapshot without registering the same receiver twice.
        registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let {
            updates.onReceive(this, it)
        }
        instance = this
    }

    private fun createIsland() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(15), dp(8), dp(15), dp(8))
            background = rounded(AndroidColor.BLACK, 100f)
            elevation = dp(12).toFloat()
            isClickable = true
            isFocusable = false
            setOnClickListener { if (expanded) collapse() else expand() }
            setOnLongClickListener { collapse(); true }
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val glyph = TextView(this).apply {
            text = "●"
            textSize = 9f
            setTextColor(AndroidColor.WHITE)
            setPadding(0, 0, dp(8), 0)
        }
        titleView = TextView(this).apply {
            text = currentTitle
            textSize = 11f
            setTextColor(AndroidColor.WHITE)
            maxLines = 1
        }
        val battery = TextView(this).apply {
            textSize = 9f
            setTextColor(AndroidColor.LTGRAY)
            setPadding(dp(10), 0, 0, 0)
            tag = "battery"
        }
        top.addView(glyph)
        top.addView(titleView, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(battery)
        detailView = TextView(this).apply {
            text = currentDetail
            textSize = 10f
            setTextColor(0xFFB7B7BC.toInt())
            maxLines = 2
            visibility = View.GONE
            setPadding(0, dp(7), 0, 0)
        }
        root.addView(top)
        root.addView(detailView)
        island = root

        // Keep the capsule close to the display cutout, not below the whole status bar.
        val params = WindowManager.LayoutParams(
            dp(154), dp(38),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(6)
        }
        runCatching { windowManager.addView(root, params) }
        renderText()
        root.alpha = 0f
        root.animate().alpha(1f).setDuration(220L).start()
    }

    private fun expand() {
        expanded = true
        detailView?.visibility = View.VISIBLE
        animateWidth(dp(252), dp(66))
        renderText()
    }

    private fun collapse() {
        expanded = false
        detailView?.visibility = View.GONE
        animateWidth(dp(154), dp(38))
    }

    private fun expandTemporarily(durationMs: Long = 4800L) {
        expand()
        mainHandler.removeCallbacks(autoCollapse)
        mainHandler.postDelayed(autoCollapse, durationMs)
    }

    private val autoCollapse = Runnable {
        notificationVisible = false
        currentTitle = if (charging) "CHARGING" else "DOT ISLAND"
        currentDetail = if (charging) "Battery connected" else "Ready • Tap to expand"
        renderText()
        collapse()
    }

    private fun animateWidth(width: Int, height: Int) {
        val view = island ?: return
        val params = view.layoutParams as? WindowManager.LayoutParams ?: return
        val startW = params.width
        val startH = params.height
        widthAnimator?.cancel()
        widthAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 220L
            addUpdateListener { animator ->
                val fraction = animator.animatedValue as Float
                params.width = (startW + (width - startW) * fraction).toInt()
                params.height = (startH + (height - startH) * fraction).toInt()
                runCatching { windowManager.updateViewLayout(view, params) }
            }
            start()
        }
    }

    private fun renderText() {
        titleView?.text = currentTitle
        detailView?.text = currentDetail
        val batteryView = island?.findViewWithTag<TextView>("battery")
        batteryView?.text = if (batteryPercent >= 0) (if (charging) "⚡ " else "") + "$batteryPercent%" else ""
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString().orEmpty()
            if (pkg.isNotBlank() && pkg != packageName && pkg != lastApp) {
                lastApp = pkg
                // Package label is intentionally not queried; this keeps the service fast and private.
                if (currentTitle == "DOT ISLAND") currentDetail = "App changed • Tap to expand"
                renderText()
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        widthAnimator?.cancel()
        widthAnimator = null
        if (receiverRegistered) runCatching { unregisterReceiver(updates) }
        island?.let { runCatching { windowManager.removeView(it) } }
        island = null
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private fun rounded(color: Int, radius: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius.toInt()).toFloat()
        setStroke(dp(1), 0xFF333338.toInt())
    }

    companion object {
        const val ACTION_NOTIFICATION_UPDATE = "com.suhas.dotisland.NOTIFICATION_UPDATE"
        const val EXTRA_TITLE = "title"
        const val EXTRA_DETAIL = "detail"
        @Volatile var instance: DotIslandAccessibilityService? = null
            private set
    }
}
