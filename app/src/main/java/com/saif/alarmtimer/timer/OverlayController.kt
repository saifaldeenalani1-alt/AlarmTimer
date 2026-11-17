package com.saif.alarmtimer.timer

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
import com.saif.alarmtimer.data.OverlaySettings
import com.saif.alarmtimer.util.TimeUtils
import kotlin.math.abs

class OverlayController(
    private val context: Context,
    private val onToggle: () -> Unit,
    private val onStop: () -> Unit
) {

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    private var view: LinearLayout? = null
    private var timeView: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private var currentSettings = OverlaySettings()
    private var paused = false

    private var initialX = 0
    private var initialY = 0
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var dragged = false
    private var longPressed = false

    private val longPressAction = Runnable {
        longPressed = true
        view?.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        onStop()
    }

    fun canShow(): Boolean = Settings.canDrawOverlays(context)

    @SuppressLint("ClickableViewAccessibility")
    fun show(settings: OverlaySettings, state: TimerEngine.State) {
        if (!canShow()) return
        currentSettings = settings
        if (view == null) {
            val container = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(context.dp(16), context.dp(8), context.dp(16), context.dp(8))
            }
            val time = TextView(context).apply {
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                includeFontPadding = false
                gravity = Gravity.CENTER
                letterSpacing = 0.03f
            }
            container.addView(time)
            container.setOnTouchListener(touchListener)
            timeView = time
            view = container

            val layoutParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = context.dp(24)
                y = context.dp(160)
            }
            params = layoutParams
            runCatching { windowManager.addView(container, layoutParams) }
                .onFailure {
                    view = null
                    timeView = null
                }
        }
        applySettings(settings)
        render(state)
    }

    fun hide() {
        handler.removeCallbacks(longPressAction)
        val current = view ?: return
        runCatching { windowManager.removeView(current) }
        view = null
        timeView = null
        params = null
    }

    fun applySettings(settings: OverlaySettings) {
        currentSettings = settings
        val time = timeView ?: return
        time.textSize = settings.fontSizeSp
        time.setTextColor(settings.fontColor.toInt())
        applyBackground()
    }

    fun render(state: TimerEngine.State) {
        val time = timeView ?: return
        val formatted = TimeUtils.formatCompactDuration(state.displayMs)
        if (time.text.toString() != formatted) {
            time.text = formatted
        }
        val isPaused = state.isActive && !state.running && !state.finished
        if (isPaused != paused) {
            paused = isPaused
            applyBackground()
        }
    }

    private fun applyBackground() {
        val container = view ?: return
        val alpha = (currentSettings.backgroundAlpha.coerceIn(0.15f, 1f) * 255).toInt()
        val background = currentSettings.backgroundColor.toInt()
        container.background = GradientDrawable().apply {
            cornerRadius = context.dp(14).toFloat()
            setColor(ColorUtils.setAlphaComponent(background, alpha))
            if (paused) {
                setStroke(context.dp(2), 0xFFFFB300.toInt())
            } else {
                setStroke(context.dp(1), ColorUtils.setAlphaComponent(Color.WHITE, 0x40))
            }
        }
    }

    fun isVisible(): Boolean = view != null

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
                    onToggle()
                }
                true
            }
            else -> false
        }
    }
}

private fun Context.dp(value: Int): Int =
    (value * resources.displayMetrics.density).toInt()
