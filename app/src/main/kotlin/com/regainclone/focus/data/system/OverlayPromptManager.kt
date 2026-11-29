package com.regainclone.focus.data.system

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.graphics.toColorInt

class OverlayPromptManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activeOverlayView: View? = null
    private var activeToastView: View? = null
    private var toastDismissRunnable: Runnable? = null
    private var breathingAnimator: ValueAnimator? = null
    private var countdownRunnable: Runnable? = null

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun showBriefToastBanner(message: String) {
        mainHandler.post {
            if (!canDrawOverlays()) {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                return@post
            }
            dismissToastBannerInternal()

            val pill = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), dp(10), dp(18), dp(10))
                background = GradientDrawable().apply {
                    setColor("#EE121720".toColorInt())
                    cornerRadius = dp(24).toFloat()
                    setStroke(dp(1), "#34D399".toColorInt())
                }
            }

            val dot = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor("#34D399".toColorInt())
                }
            }
            pill.addView(dot, LinearLayout.LayoutParams(dp(8), dp(8)).apply {
                marginEnd = dp(10)
            })

            val label = TextView(context).apply {
                text = message
                setTextColor("#F8FAFC".toColorInt())
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            pill.addView(label)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = dp(48)
            }

            runCatching {
                windowManager.addView(pill, params)
                activeToastView = pill
                val dismissAction = Runnable { dismissToastBannerInternal() }
                toastDismissRunnable = dismissAction
                mainHandler.postDelayed(dismissAction, 2400L)
            }
        }
    }

    fun showMindfulPauseOverlay(
        appName: String,
        pauseDurationSeconds: Int = 10,
        relapseRiskScore: Int = 0,
        onStayFocused: () -> Unit,
        onOpenFiveMinutes: () -> Unit
    ) {
        val initialSeconds = pauseDurationSeconds.coerceIn(10, 60)
        mainHandler.post {
            if (!canDrawOverlays()) {
                onStayFocused()
                return@post
            }
            dismissOverlayInternal()

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor("#F20A0D12".toColorInt())
                setPadding(dp(28), dp(40), dp(28), dp(40))
            }

            val badge = TextView(context).apply {
                text = if (relapseRiskScore >= 40) {
                    "MINDFUL PAUSE • RELAPSE RISK $relapseRiskScore%"
                } else {
                    "MINDFUL PAUSE"
                }
                setTextColor((if (relapseRiskScore >= 40) "#FBBF24" else "#34D399").toColorInt())
                textSize = 12f
                letterSpacing = 0.16f
                typeface = Typeface.DEFAULT_BOLD
            }
            root.addView(badge, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(20) })

            val breathingCircle = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor("#2634D399".toColorInt())
                    setStroke(dp(3), "#34D399".toColorInt())
                }
            }
            root.addView(breathingCircle, LinearLayout.LayoutParams(dp(140), dp(140)).apply {
                bottomMargin = dp(24)
            })

            val nudgeTitle = TextView(context).apply {
                text = "Pause before opening $appName"
                setTextColor("#F8FAFC".toColorInt())
                textSize = 22f
                gravity = Gravity.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }
            root.addView(nudgeTitle, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) })

            val companionMessage = TextView(context).apply {
                text = "Take one deep breath. Your focus companion is cheering for your streak."
                setTextColor("#94A3B8".toColorInt())
                textSize = 15f
                gravity = Gravity.CENTER
            }
            root.addView(companionMessage, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(18) })

            val countdownText = TextView(context).apply {
                text = "Inhale... ${initialSeconds}s"
                setTextColor("#34D399".toColorInt())
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
            }
            root.addView(countdownText, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(28) })

            val stayFocusedBtn = Button(context).apply {
                text = "Stay Focused"
                isAllCaps = false
                textSize = 16f
                setTextColor("#052E1E".toColorInt())
                background = GradientDrawable().apply {
                    setColor("#34D399".toColorInt())
                    cornerRadius = dp(16).toFloat()
                }
                minimumHeight = dp(52)
                setOnClickListener {
                    dismissOverlayInternal()
                    onStayFocused()
                }
            }
            root.addView(stayFocusedBtn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(52)
            ).apply { bottomMargin = dp(12) })

            val openFiveBtn = Button(context).apply {
                text = "Open for 5 Min (${initialSeconds}s)"
                isAllCaps = false
                isEnabled = false
                alpha = 0.5f
                textSize = 15f
                setTextColor("#F8FAFC".toColorInt())
                background = GradientDrawable().apply {
                    setColor("#1A212E".toColorInt())
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(1), "#334155".toColorInt())
                }
                minimumHeight = dp(50)
                setOnClickListener {
                    dismissOverlayInternal()
                    onOpenFiveMinutes()
                }
            }
            root.addView(openFiveBtn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(50)
            ))

            breathingAnimator = ValueAnimator.ofFloat(0.84f, 1.18f).apply {
                duration = 3200L
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { anim ->
                    val s = anim.animatedValue as Float
                    breathingCircle.scaleX = s
                    breathingCircle.scaleY = s
                }
                start()
            }

            var secondsLeft = initialSeconds
            val ticker = object : Runnable {
                override fun run() {
                    if (activeOverlayView == null) return
                    if (secondsLeft <= 0) {
                        countdownText.text = "Mindful pause complete"
                        openFiveBtn.isEnabled = true
                        openFiveBtn.alpha = 1.0f
                        openFiveBtn.text = "Open for 5 Min"
                    } else {
                        val mod = secondsLeft % 9
                        val phase = if (mod > 5) "Inhale slowly" else if (mod > 2) "Hold" else "Exhale"
                        countdownText.text = "$phase... ${secondsLeft}s"
                        openFiveBtn.text = "Open for 5 Min (${secondsLeft}s)"
                        secondsLeft--
                        mainHandler.postDelayed(this, 1000L)
                    }
                }
            }
            countdownRunnable = ticker

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )

            runCatching {
                windowManager.addView(root, params)
                activeOverlayView = root
                mainHandler.post(ticker)
            }
        }
    }

    fun showHardBlockOverlay(
        title: String,
        reason: String,
        onReturnToFocus: () -> Unit
    ) {
        mainHandler.post {
            if (!canDrawOverlays()) {
                onReturnToFocus()
                return@post
            }
            dismissOverlayInternal()

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor("#F50A0D12".toColorInt())
                setPadding(dp(28), dp(40), dp(28), dp(40))
            }

            val badge = TextView(context).apply {
                text = "EXAM FOCUSSER SHIELD ACTIVE"
                setTextColor("#F87171".toColorInt())
                textSize = 12f
                letterSpacing = 0.16f
                typeface = Typeface.DEFAULT_BOLD
            }
            root.addView(badge, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) })

            val titleView = TextView(context).apply {
                text = title
                setTextColor("#F8FAFC".toColorInt())
                textSize = 23f
                gravity = Gravity.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }
            root.addView(titleView, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) })

            val reasonView = TextView(context).apply {
                text = reason
                setTextColor("#94A3B8".toColorInt())
                textSize = 15f
                gravity = Gravity.CENTER
            }
            root.addView(reasonView, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(28) })

            val btn = Button(context).apply {
                text = "Return to Focus"
                isAllCaps = false
                textSize = 16f
                setTextColor("#052E1E".toColorInt())
                background = GradientDrawable().apply {
                    setColor("#34D399".toColorInt())
                    cornerRadius = dp(16).toFloat()
                }
                minimumHeight = dp(52)
                setOnClickListener {
                    dismissOverlayInternal()
                    onReturnToFocus()
                }
            }
            root.addView(btn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(52)
            ))

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )

            runCatching {
                windowManager.addView(root, params)
                activeOverlayView = root
            }
        }
    }

    fun dismissAll() {
        mainHandler.post {
            dismissOverlayInternal()
            dismissToastBannerInternal()
        }
    }

    private fun dismissOverlayInternal() {
        countdownRunnable?.let { mainHandler.removeCallbacks(it) }
        countdownRunnable = null
        breathingAnimator?.cancel()
        breathingAnimator = null
        activeOverlayView?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        activeOverlayView = null
    }

    private fun dismissToastBannerInternal() {
        toastDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        toastDismissRunnable = null
        activeToastView?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        activeToastView = null
    }

    private fun dp(value: Int): Int {
        return (value * context.resources.displayMetrics.density).toInt()
    }
}

