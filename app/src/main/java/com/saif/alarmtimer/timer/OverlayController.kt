package com.saif.alarmtimer.timer

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.graphics.ColorUtils
import com.saif.alarmtimer.R
import com.saif.alarmtimer.data.OverlaySettings
import com.saif.alarmtimer.data.PomodoroStage
import com.saif.alarmtimer.data.TimerMode
import com.saif.alarmtimer.util.TimeUtils
import kotlin.math.abs

class OverlayController(
    private val context: Context,
    private val onToggle: () -> Unit,
    private val onStop: () -> Unit,
    private val onAlertTap: () -> Unit = onStop,
    private val initialYOffsetDp: Int = 56
) {

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    private var view: LinearLayout? = null
    private var timeView: TextView? = null
    private var badgeIconView: ImageView? = null
    private var badgeView: TextView? = null
    private var currentBadgeIconRes: Int = 0
    private var currentBadgeIconColor: Int = 0
    private var params: WindowManager.LayoutParams? = null
    private var currentSettings = OverlaySettings()
    private var paused = false
    private var isAutoTimer = false
    private var isAlerting = false
    private var timerMode = TimerMode.COUNTDOWN
    private var pomodoroStage = PomodoroStage.WORK
    private var pomodoroCycle = 1
    private var autoBadgeColor = 0xFF00E5FF.toInt()
    private var isTaskTimer = false
    private var taskBadgeColor = 0xFF3B82F6.toInt()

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
        isAutoTimer = state.isAuto
        isAlerting = state.isAlerting
        timerMode = state.mode
        pomodoroStage = state.pomodoroStage
        pomodoroCycle = state.pomodoroCycle
        autoBadgeColor = state.autoBadgeColor.toInt()

        if (view == null) {
            val container = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(context.dp(14), context.dp(7), context.dp(14), context.dp(7))
            }
            val iconSizePx = context.dp((settings.fontSizeSp * 0.95f).toInt().coerceAtLeast(16))
            val badgeIcon = ImageView(context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(iconSizePx, iconSizePx).apply {
                    marginEnd = context.dp(6)
                }
                visibility = View.GONE
            }
            container.addView(badgeIcon)
            badgeIconView = badgeIcon

            val badge = TextView(context).apply {
                textSize = (settings.fontSizeSp * 0.72f).coerceAtLeast(12f)
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                gravity = Gravity.CENTER
                includeFontPadding = false
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = context.dp(6)
                }
                visibility = View.GONE
            }
            container.addView(badge)
            badgeView = badge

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
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    (if (settings.showOnLockScreen) WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED else 0),
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.LEFT
                x = context.dp(16)
                y = context.dp(initialYOffsetDp)
            }
            params = layoutParams
            runCatching { windowManager.addView(container, layoutParams) }
                .onFailure { error ->
                    android.util.Log.e("OverlayController", "Failed to add overlay view", error)
                    AutoTimerLog.add(context, "Overlay error: ${error.javaClass.simpleName}")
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
        badgeIconView = null
        badgeView = null
        currentBadgeIconRes = 0
        currentBadgeIconColor = 0
        params = null
        isAutoTimer = false
        isAlerting = false
        paused = false
        timerMode = TimerMode.COUNTDOWN
    }

    fun applySettings(settings: OverlaySettings) {
        currentSettings = settings
        val iconSizePx = context.dp((settings.fontSizeSp * 0.95f).toInt().coerceAtLeast(16))
        badgeIconView?.let { iconView ->
            val lp = iconView.layoutParams as? LinearLayout.LayoutParams
            if (lp != null && (lp.width != iconSizePx || lp.height != iconSizePx)) {
                lp.width = iconSizePx
                lp.height = iconSizePx
                iconView.layoutParams = lp
            }
        }
        badgeView?.textSize = (settings.fontSizeSp * 0.72f).coerceAtLeast(12f)
        val time = timeView ?: return
        time.textSize = settings.fontSizeSp
        time.setTextColor(settings.fontColor.toInt())
        applyBackground()
        params?.let { p ->
            val showOnLock = settings.showOnLockScreen
            val hasFlag = (p.flags and WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED) != 0
            if (showOnLock != hasFlag) {
                p.flags = if (showOnLock) {
                    p.flags or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                } else {
                    p.flags and WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED.inv()
                }
                view?.let { v -> runCatching { windowManager.updateViewLayout(v, p) } }
            }
        }
    }

    @DrawableRes
    private fun resolveBadgeIcon(symbol: String): Int {
        val clean = symbol.replace("\uFE0F", "").trim()
        return when (clean) {
            "⚡" -> R.drawable.ic_badge_bolt
            "🔔" -> R.drawable.ic_badge_bell
            "⏱" -> R.drawable.ic_badge_timer
            "🔥", "🍅" -> R.drawable.ic_badge_fire
            "🎯" -> R.drawable.ic_badge_target
            "⭐" -> R.drawable.ic_badge_star
            "💬", "🗣" -> R.drawable.ic_badge_chat
            "📱" -> R.drawable.ic_badge_phone
            "📩" -> R.drawable.ic_badge_mail
            "🎮" -> R.drawable.ic_badge_game
            "🛒" -> R.drawable.ic_badge_cart
            "🚗" -> R.drawable.ic_badge_car
            "🍔" -> R.drawable.ic_badge_food
            "☕" -> R.drawable.ic_badge_coffee
            "🌴", "🌿" -> R.drawable.ic_badge_spa
            "💊", "🧪" -> R.drawable.ic_badge_med
            "🕌" -> R.drawable.ic_badge_mosque
            "📚", "📖" -> R.drawable.ic_badge_book
            "💼" -> R.drawable.ic_badge_work
            "❤" -> R.drawable.ic_badge_heart
            "✅" -> R.drawable.ic_badge_check
            "💻" -> R.drawable.ic_badge_laptop
            "🏋" -> R.drawable.ic_badge_fitness
            "🎨" -> R.drawable.ic_badge_palette
            "✍" -> R.drawable.ic_badge_edit
            "🎧" -> R.drawable.ic_badge_headphones
            "🧠" -> R.drawable.ic_badge_brain
            "⏰" -> R.drawable.ic_stat_alarm
            else -> R.drawable.ic_badge_timer
        }
    }

    fun render(state: TimerEngine.State) {
        val iconView = badgeIconView
        val badge = badgeView
        if (iconView != null && badge != null) {
            var iconRes = 0
            var badgeText = ""
            var badgeColor = Color.WHITE

            when {
                state.isAlerting -> {
                    iconRes = R.drawable.ic_stat_alarm
                    badgeColor = Color.WHITE
                }
                state.mode == TimerMode.POMODORO -> {
                    when (state.pomodoroStage) {
                        PomodoroStage.WORK -> {
                            iconRes = R.drawable.ic_badge_fire
                            badgeText = "${state.pomodoroCycle}"
                            badgeColor = 0xFFFF5252.toInt()
                        }
                        PomodoroStage.SHORT_BREAK -> {
                            iconRes = R.drawable.ic_badge_coffee
                            badgeColor = 0xFF00E676.toInt()
                        }
                        PomodoroStage.LONG_BREAK -> {
                            iconRes = R.drawable.ic_badge_spa
                            badgeColor = 0xFF448AFF.toInt()
                        }
                    }
                }
                state.isAuto -> {
                    iconRes = resolveBadgeIcon(state.autoBadgeSymbol.ifBlank { "⚡" })
                    badgeColor = state.autoBadgeColor.toInt()
                }
                state.taskId != null -> {
                    iconRes = resolveBadgeIcon(state.taskIcon.ifBlank { "📚" })
                    badgeColor = state.taskColor.toInt()
                }
            }

            val iconVis = if (iconRes != 0) View.VISIBLE else View.GONE
            if (iconView.visibility != iconVis) {
                iconView.visibility = iconVis
            }
            if (iconRes != 0 && (currentBadgeIconRes != iconRes || currentBadgeIconColor != badgeColor)) {
                currentBadgeIconRes = iconRes
                currentBadgeIconColor = badgeColor
                iconView.setImageResource(iconRes)
                iconView.setColorFilter(badgeColor, PorterDuff.Mode.SRC_IN)
            }

            val textVis = if (badgeText.isNotEmpty()) View.VISIBLE else View.GONE
            if (badge.text.toString() != badgeText) {
                badge.text = badgeText
            }
            if (badge.currentTextColor != badgeColor) {
                badge.setTextColor(badgeColor)
            }
            if (badge.visibility != textVis) {
                badge.visibility = textVis
            }
        }

        val time = timeView ?: return
        val formatted = when {
            state.isAlerting && state.mode == TimerMode.POMODORO -> "التالي"
            state.isAlerting -> "انتهى!"
            else -> TimeUtils.formatCompactDuration(state.displayMs)
        }
        if (time.text.toString() != formatted) {
            time.text = formatted
        }

        val isPaused = state.isActive && !state.running && !state.finished
        var backgroundNeedsUpdate = false
        if (isPaused != paused) {
            paused = isPaused
            backgroundNeedsUpdate = true
        }
        if (isAutoTimer != state.isAuto) {
            isAutoTimer = state.isAuto
            backgroundNeedsUpdate = true
        }
        if (isAlerting != state.isAlerting) {
            isAlerting = state.isAlerting
            backgroundNeedsUpdate = true
        }
        if (timerMode != state.mode) {
            timerMode = state.mode
            backgroundNeedsUpdate = true
        }
        if (pomodoroStage != state.pomodoroStage) {
            pomodoroStage = state.pomodoroStage
            backgroundNeedsUpdate = true
        }
        if (pomodoroCycle != state.pomodoroCycle) {
            pomodoroCycle = state.pomodoroCycle
            backgroundNeedsUpdate = true
        }
        val targetAutoColor = state.autoBadgeColor.toInt()
        if (autoBadgeColor != targetAutoColor) {
            autoBadgeColor = targetAutoColor
            backgroundNeedsUpdate = true
        }
        val targetIsTask = state.taskId != null
        val targetTaskColor = state.taskColor.toInt()
        if (isTaskTimer != targetIsTask || taskBadgeColor != targetTaskColor) {
            isTaskTimer = targetIsTask
            taskBadgeColor = targetTaskColor
            backgroundNeedsUpdate = true
        }

        if (backgroundNeedsUpdate) {
            applyBackground()
        }
    }

    private fun applyBackground() {
        val container = view ?: return
        val alpha = (currentSettings.backgroundAlpha.coerceIn(0.15f, 1f) * 255).toInt()
        val background = currentSettings.backgroundColor.toInt()
        container.background = GradientDrawable().apply {
            cornerRadius = context.dp(14).toFloat()
            when {
                isAlerting -> {
                    setColor(ColorUtils.setAlphaComponent(0xFFD32F2F.toInt(), 230))
                    setStroke(context.dp(2), 0xFFFF5252.toInt())
                }
                timerMode == TimerMode.POMODORO -> {
                    val stageColor = when (pomodoroStage) {
                        PomodoroStage.WORK -> 0xFFFF5252.toInt()
                        PomodoroStage.SHORT_BREAK -> 0xFF00E676.toInt()
                        PomodoroStage.LONG_BREAK -> 0xFF448AFF.toInt()
                    }
                    val blendedBg = ColorUtils.blendARGB(background, stageColor, 0.22f)
                    setColor(ColorUtils.setAlphaComponent(blendedBg, alpha))
                    val strokeColor = if (paused) 0xFFFFB300.toInt() else stageColor
                    setStroke(context.dp(2), strokeColor)
                }
                paused -> {
                    setColor(ColorUtils.setAlphaComponent(background, alpha))
                    setStroke(context.dp(2), 0xFFFFB300.toInt())
                }
                isAutoTimer -> {
                    val blendedBg = ColorUtils.blendARGB(background, autoBadgeColor, 0.14f)
                    setColor(ColorUtils.setAlphaComponent(blendedBg, alpha))
                    setStroke(context.dp(2), autoBadgeColor)
                }
                isTaskTimer -> {
                    val blendedBg = ColorUtils.blendARGB(background, taskBadgeColor, 0.16f)
                    setColor(ColorUtils.setAlphaComponent(blendedBg, alpha))
                    setStroke(context.dp(2), taskBadgeColor)
                }
                else -> {
                    setColor(ColorUtils.setAlphaComponent(background, alpha))
                    setStroke(context.dp(1), ColorUtils.setAlphaComponent(Color.WHITE, 0x40))
                }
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
                    if (isAlerting) {
                        onAlertTap()
                    } else if (!isAutoTimer) {
                        onToggle()
                    }
                }
                true
            }
            else -> false
        }
    }
}

private fun Context.dp(value: Int): Int =
    (value * resources.displayMetrics.density).toInt()
