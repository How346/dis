package com.focusguard.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.LinearLayout
import android.widget.TextView

class DynamicIslandOverlay(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var rootPill: LinearLayout? = null
    private var dotView: View? = null
    private var titleText: TextView? = null
    private var badgeText: TextView? = null
    private var isShowing = false
    private var isHiding = false

    private val autoHideRunnable = Runnable {
        hide()
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    fun showCounter(
        platform: String,
        platformCount: Int,
        totalCount: Int,
        dailyLimit: Int,
        accentColorHex: String,
        autoHideAfterMs: Long = 0L
    ) {
        if (!Settings.canDrawOverlays(context)) return

        mainHandler.post {
            mainHandler.removeCallbacks(autoHideRunnable)
            isHiding = false
            ensurePillCreated()
            rootPill?.animate()?.cancel()

            val ratio = if (dailyLimit > 0) totalCount.toFloat() / dailyLimit.toFloat() else 0f
            val borderColor = when {
                dailyLimit > 0 && totalCount >= dailyLimit -> Color.parseColor("#F43F5E")
                dailyLimit > 0 && ratio >= 0.7f -> Color.parseColor("#F59E0B")
                else -> Color.parseColor("#2A3548")
            }

            val badgeBgColor = when {
                dailyLimit > 0 && totalCount >= dailyLimit -> Color.parseColor("#45101A")
                dailyLimit > 0 && ratio >= 0.7f -> Color.parseColor("#3E2B0A")
                else -> Color.parseColor("#162133")
            }

            val badgeTextColor = when {
                dailyLimit > 0 && totalCount >= dailyLimit -> Color.parseColor("#FDA4AF")
                dailyLimit > 0 && ratio >= 0.7f -> Color.parseColor("#FCD34D")
                else -> Color.parseColor("#34D399")
            }

            updatePillBackground(borderColor)
            updateDotColor(Color.parseColor(accentColorHex))

            titleText?.text = platform
            badgeText?.text = if (dailyLimit > 0) {
                "$platformCount watched  •  $totalCount/$dailyLimit"
            } else {
                "$platformCount watched"
            }
            badgeText?.setTextColor(badgeTextColor)
            updateBadgeBackground(badgeBgColor)

            attachOrPulse()

            if (autoHideAfterMs > 0L) {
                mainHandler.postDelayed(autoHideRunnable, autoHideAfterMs)
            }
        }
    }

    fun showAlert(message: String, accentColorHex: String = "#F43F5E", durationMs: Long = 2600L) {
        if (!Settings.canDrawOverlays(context)) return

        mainHandler.post {
            mainHandler.removeCallbacks(autoHideRunnable)
            isHiding = false
            ensurePillCreated()
            rootPill?.animate()?.cancel()

            val accent = Color.parseColor(accentColorHex)
            updatePillBackground(accent)
            updateDotColor(accent)

            titleText?.text = "FocusGuard"
            badgeText?.text = message
            badgeText?.setTextColor(Color.WHITE)
            updateBadgeBackground(Color.parseColor("#1E293B"))

            attachOrPulse()
            mainHandler.postDelayed(autoHideRunnable, durationMs)
        }
    }

    fun hide() {
        mainHandler.post {
            mainHandler.removeCallbacks(autoHideRunnable)
            val pill = rootPill ?: return@post
            if (!isShowing || isHiding) return@post

            isHiding = true
            pill.animate().cancel()
            pill.animate()
                .alpha(0f)
                .scaleX(0.84f)
                .scaleY(0.84f)
                .setDuration(160L)
                .withEndAction {
                    if (isHiding) {
                        try {
                            if (isShowing) {
                                windowManager.removeView(pill)
                                isShowing = false
                            }
                        } catch (_: Exception) {
                            isShowing = false
                        }
                        isHiding = false
                    }
                }
                .start()
        }
    }

    private fun ensurePillCreated() {
        if (rootPill != null) return

        val pill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(8), dp(12), dp(8))
            elevation = dp(16).toFloat()
            setOnClickListener {
                try {
                    val intent = Intent(context, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    context.startActivity(intent)
                } catch (_: Exception) {
                }
            }
        }

        val dot = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(9), dp(9)).apply {
                marginEnd = dp(9)
            }
        }

        val title = TextView(context).apply {
            setTextColor(Color.parseColor("#F8FAFC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            maxLines = 1
        }

        val badge = TextView(context).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setPadding(dp(9), dp(3), dp(9), dp(3))
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(10)
            }
        }

        pill.addView(dot)
        pill.addView(title)
        pill.addView(badge)

        rootPill = pill
        dotView = dot
        titleText = title
        badgeText = badge
    }

    private fun updatePillBackground(strokeColor: Int) {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(50).toFloat()
            setColor(Color.parseColor("#F505070B"))
            setStroke(dp(1), strokeColor)
        }
        rootPill?.background = bg
    }

    private fun updateDotColor(color: Int) {
        val dotBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
        dotView?.background = dotBg
    }

    private fun updateBadgeBackground(color: Int) {
        val badgeBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(40).toFloat()
            setColor(color)
        }
        badgeText?.background = badgeBg
    }

    private fun attachOrPulse() {
        val pill = rootPill ?: return
        pill.alpha = 1f
        if (!isShowing) {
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
                y = dp(10)
            }
            try {
                pill.alpha = 0f
                pill.scaleX = 0.78f
                pill.scaleY = 0.78f
                windowManager.addView(pill, params)
                isShowing = true
                pill.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(230L)
                    .setInterpolator(OvershootInterpolator(1.2f))
                    .start()
            } catch (_: Exception) {
                isShowing = false
            }
        } else {
            pill.scaleX = 1f
            pill.scaleY = 1f
            pill.animate()
                .scaleX(1.07f)
                .scaleY(1.07f)
                .setDuration(100L)
                .withEndAction {
                    pill.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(130L)
                        .start()
                }
                .start()
        }
    }
}
