package com.saif.alarmtimer.clock

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.FloatingClockSettings
import com.saif.alarmtimer.util.TimeUtils
import java.time.LocalTime
import kotlin.math.abs

class FloatingClockController(
    private val context: Context,
    private val onClick: () -> Unit = {},
    private val onStop: () -> Unit = {}
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private var view: LinearLayout? = null
    private var timeView: TextView? = null
    private var suffixView: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private var currentSettings = FloatingClockSettings()

    private var initialX = 0
    private var initialY = 0
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var dragged = false
    private var longPressed = false

    private val longPressAction = Runnable {
        longPressed = true
        onStop()
    }

    fun canShow(): Boolean = Settings.canDrawOverlays(context)

    fun isVisible(): Boolean = view != null

    @SuppressLint("ClickableViewAccessibility")
    fun show(settings: FloatingClockSettings) {
        if (!canShow()) return
        currentSettings = settings

        if (view == null) {
            val container = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(context.dp(14), context.dp(7), context.dp(14), context.dp(7))
            }

            val time = TextView(context).apply {
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                includeFontPadding = false
                gravity = Gravity.CENTER
                letterSpacing = 0.03f
            }
            container.addView(time)
            timeView = time

            val suffix = TextView(context).apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                includeFontPadding = false
                gravity = Gravity.CENTER_VERTICAL
                setPadding(context.dp(5), 0, 0, 0)
                visibility = View.GONE
            }
            container.addView(suffix)
            suffixView = suffix

            container.setOnTouchListener(touchListener)
            view = container

            @Suppress("DEPRECATION")
            val layoutParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    (if (settings.showOnLockScreen) WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED else 0),
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = context.dp(16)
                y = context.dp(110)
            }
            params = layoutParams
            runCatching { windowManager.addView(container, layoutParams) }
                .onFailure {
                    view = null
                    timeView = null
                    suffixView = null
                }
        }
        applySettings(settings)
        render()
    }

    fun hide() {
        handler.removeCallbacks(longPressAction)
        val current = view ?: return
        runCatching { windowManager.removeView(current) }
        view = null
        timeView = null
        suffixView = null
        params = null
    }

    fun applySettings(settings: FloatingClockSettings) {
        currentSettings = settings
        val time = timeView ?: return
        val suffix = suffixView ?: return

        time.textSize = settings.fontSizeSp
        time.setTextColor(settings.fontColor.toInt())

        suffix.textSize = (settings.fontSizeSp * 0.55f).coerceAtLeast(10f)
        suffix.setTextColor(settings.fontColor.toInt())

        applyBackground()
        params?.let { p ->
            val showOnLock = settings.showOnLockScreen
            @Suppress("DEPRECATION")
            val hasFlag = (p.flags and WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED) != 0
            if (showOnLock != hasFlag) {
                @Suppress("DEPRECATION")
                p.flags = if (showOnLock) {
                    p.flags or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                } else {
                    p.flags and WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED.inv()
                }
                view?.let { v -> runCatching { windowManager.updateViewLayout(v, p) } }
            }
        }
    }

    fun render() {
        val time = timeView ?: return
        val suffix = suffixView ?: return
        val now = LocalTime.now()

        val formatted = TimeUtils.formatClock(now, currentSettings.is24Hour, currentSettings.showSeconds)
        if (time.text.toString() != formatted) {
            time.text = formatted
        }

        if (!currentSettings.is24Hour && currentSettings.showAmPm) {
            val suffixText = TimeUtils.clockSuffix(
                now,
                is24Hour = false,
                amLabel = context.getString(R.string.am_short),
                pmLabel = context.getString(R.string.pm_short)
            ) ?: ""
            if (suffix.text.toString() != suffixText) {
                suffix.text = suffixText
            }
            if (suffix.visibility != View.VISIBLE) {
                suffix.visibility = View.VISIBLE
            }
        } else {
            if (suffix.visibility != View.GONE) {
                suffix.visibility = View.GONE
            }
        }
    }

    private fun applyBackground() {
        val container = view ?: return
        val background = currentSettings.backgroundColor.toInt()
        val alpha = (currentSettings.backgroundAlpha.coerceIn(0f, 1f) * 255).toInt()
        container.background = GradientDrawable().apply {
            cornerRadius = context.dp(14).toFloat()
            setColor(ColorUtils.setAlphaComponent(background, alpha))
            setStroke(context.dp(1), ColorUtils.setAlphaComponent(Color.WHITE, 0x40))
        }
    }

    private val touchListener = View.OnTouchListener { touchView, event ->
        val layoutParams = params ?: return@OnTouchListener false
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                initialX = layoutParams.x
                initialY = layoutParams.y
                touchStartX = event.rawX
                touchStartY = event.rawY
                dragged = false
                longPressed = false
                handler.postDelayed(longPressAction, 550)
                true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - touchStartX
                val dy = event.rawY - touchStartY
                if (abs(dx) > 12 || abs(dy) > 12) {
                    dragged = true
                    handler.removeCallbacks(longPressAction)
                }
                if (dragged) {
                    layoutParams.x = initialX + dx.toInt()
                    layoutParams.y = initialY + dy.toInt()
                    runCatching { windowManager.updateViewLayout(view, layoutParams) }
                }
                true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressAction)
                if (!dragged && !longPressed && event.action == MotionEvent.ACTION_UP) {
                    touchView.performClick()
                    onClick()
                }
                true
            }
            else -> false
        }
    }
}

private fun Context.dp(value: Int): Int =
    (value * resources.displayMetrics.density).toInt()
