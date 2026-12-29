package com.focusguard.app

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class DynamicIslandOverlay(
    private val context: Context,
    private val onExitFeedRequested: (() -> Unit)? = null
) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val prefs = PrefsManager(context)

    // Apple-style fluid spring/ease-out curve
    private val fluidEaseOut = PathInterpolator(0.22f, 1f, 0.36f, 1f)
    private val fluidEaseIn = PathInterpolator(0.4f, 0f, 1f, 1f)

    private var windowContainer: FrameLayout? = null
    private var pillCard: LinearLayout? = null
    private var compactRow: LinearLayout? = null
    private var expandedPanel: LinearLayout? = null

    private var dotGlowView: View? = null
    private var dotCoreView: View? = null
    private var platformLabel: TextView? = null
    private var countNumberText: TextView? = null
    private var quotaRingView: MiniRingProgressView? = null
    private var expandedSubtitle: TextView? = null

    private var isExpanded = false
    private var isHiding = false
    private var isAddedToWindow = false
    private var currentParams: WindowManager.LayoutParams? = null

    private val autoHideRunnable = Runnable { hide() }
    private val autoCollapseRunnable = Runnable { setExpanded(false) }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    private fun getStatusBarHeight(): Int {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) context.resources.getDimensionPixelSize(id) else dp(28)
    }

    private fun computeYOffset(): Int {
        // Position cleanly just below status bar / punch-hole + user configurable offset
        val extra = dp(prefs.islandTopOffsetDp)
        return (getStatusBarHeight() * 0.25f).toInt() + extra
    }

    fun showCounter(
        platform: String,
        platformCount: Int,
        totalCount: Int,
        dailyLimit: Int,
        accentColorHex: String,
        animateIncrement: Boolean = true,
        autoHideAfterMs: Long = 0L
    ) {
        if (!Settings.canDrawOverlays(context)) return

        mainHandler.post {
            mainHandler.removeCallbacks(autoHideRunnable)
            isHiding = false
            ensureViewBuilt()

            val pill = pillCard ?: return@post
            pill.animate().cancel()

            val ratio = if (dailyLimit > 0) (totalCount.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f) else 0f
            val isDanger = dailyLimit > 0 && totalCount >= dailyLimit
            val isWarning = dailyLimit > 0 && ratio >= 0.72f && !isDanger

            val accent = Color.parseColor(accentColorHex)
            val statusColor = when {
                isDanger -> Color.parseColor("#F43F5E")
                isWarning -> Color.parseColor("#F59E0B")
                else -> Color.parseColor("#10B981")
            }
            val borderColor = when {
                isDanger -> Color.parseColor("#99F43F5E")
                isWarning -> Color.parseColor("#88F59E0B")
                else -> Color.parseColor("#38FFFFFF")
            }

            applyPillSurface(borderColor)
            applyDotColors(accent)

            platformLabel?.text = platform
            val countStr = if (dailyLimit > 0) "$platformCount  •  $totalCount/$dailyLimit" else "$platformCount watched"
            countNumberText?.text = countStr
            countNumberText?.setTextColor(
                when {
                    isDanger -> Color.parseColor("#FDA4AF")
                    isWarning -> Color.parseColor("#FDE68A")
                    else -> Color.parseColor("#F8FAFC")
                }
            )

            quotaRingView?.visibility = if (dailyLimit > 0) View.VISIBLE else View.GONE
            if (dailyLimit > 0) {
                quotaRingView?.setProgressAnimated(ratio, statusColor)
            }

            expandedSubtitle?.text = if (dailyLimit > 0) {
                val left = (dailyLimit - totalCount).coerceAtLeast(0)
                if (left == 0) "Daily limit reached ($totalCount/$dailyLimit)"
                else "$left left in today's quota  •  Total $totalCount"
            } else {
                "Today: $totalCount short videos watched"
            }

            attachOrPulse(animateIncrement)

            if (autoHideAfterMs > 0L) {
                mainHandler.postDelayed(autoHideRunnable, autoHideAfterMs)
            }
        }
    }

    fun showAlert(message: String, accentColorHex: String = "#F43F5E", durationMs: Long = 2600L) {
        if (!Settings.canDrawOverlays(context)) return

        mainHandler.post {
            mainHandler.removeCallbacks(autoHideRunnable)
            mainHandler.removeCallbacks(autoCollapseRunnable)
            isHiding = false
            isExpanded = false
            ensureViewBuilt()

            expandedPanel?.visibility = View.GONE
            quotaRingView?.visibility = View.GONE

            val accent = Color.parseColor(accentColorHex)
            applyPillSurface(accent)
            applyDotColors(accent)

            platformLabel?.text = "FocusGuard"
            countNumberText?.text = message
            countNumberText?.setTextColor(Color.WHITE)

            attachOrPulse(animateIncrement = true)
            mainHandler.postDelayed(autoHideRunnable, durationMs)
        }
    }

    fun hide() {
        mainHandler.post {
            mainHandler.removeCallbacks(autoHideRunnable)
            mainHandler.removeCallbacks(autoCollapseRunnable)
            val container = windowContainer ?: return@post
            val pill = pillCard ?: return@post
            if (!isAddedToWindow || isHiding) return@post

            isHiding = true
            isExpanded = false
            pill.animate().cancel()
            pill.animate()
                .alpha(0f)
                .scaleX(0.76f)
                .scaleY(0.72f)
                .translationY(-dp(14).toFloat())
                .setDuration(200L)
                .setInterpolator(fluidEaseIn)
                .withEndAction {
                    if (isHiding) {
                        try {
                            if (isAddedToWindow) {
                                windowManager.removeViewImmediate(container)
                            }
                        } catch (_: Exception) {
                        } finally {
                            isAddedToWindow = false
                        }
                        expandedPanel?.visibility = View.GONE
                        isHiding = false
                    }
                }
                .start()
        }
    }

    private fun setExpanded(expand: Boolean) {
        mainHandler.removeCallbacks(autoCollapseRunnable)
        val panel = expandedPanel ?: return
        val pill = pillCard ?: return

        isExpanded = expand
        if (expand) {
            panel.visibility = View.VISIBLE
            panel.alpha = 0f
            panel.animate()
                .alpha(1f)
                .setDuration(190L)
                .setInterpolator(fluidEaseOut)
                .start()
            pill.animate()
                .scaleX(1.03f)
                .scaleY(1.03f)
                .setDuration(140L)
                .setInterpolator(fluidEaseOut)
                .withEndAction {
                    pill.animate().scaleX(1f).scaleY(1f).setDuration(140L).start()
                }
                .start()
            mainHandler.postDelayed(autoCollapseRunnable, 4200L)
        } else {
            panel.animate()
                .alpha(0f)
                .setDuration(130L)
                .withEndAction {
                    panel.visibility = View.GONE
                }
                .start()
        }
    }

    private fun ensureViewBuilt() {
        if (windowContainer != null) return

        val container = FrameLayout(context).apply {
            clipChildren = false
            clipToPadding = false
            setPadding(dp(10), dp(4), dp(10), dp(10))
        }

        val pill = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(14), dp(8), dp(14), dp(8))
            elevation = dp(14).toFloat()
            setOnClickListener {
                setExpanded(!isExpanded)
            }
        }

        // Top compact Dynamic Island row
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // Pulsing dot inside small glow halo
        val dotHolder = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply {
                marginEnd = dp(8)
            }
        }
        val glow = View(context).apply {
            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
        }
        val core = View(context).apply {
            layoutParams = FrameLayout.LayoutParams(dp(8), dp(8), Gravity.CENTER)
        }
        dotHolder.addView(glow)
        dotHolder.addView(core)

        val title = TextView(context).apply {
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            maxLines = 1
        }

        val divider = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(1), dp(12)).apply {
                marginStart = dp(9)
                marginEnd = dp(9)
            }
            setBackgroundColor(Color.parseColor("#2A3448"))
        }

        val countText = TextView(context).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            maxLines = 1
        }

        val ring = MiniRingProgressView(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                marginStart = dp(9)
            }
        }

        row.addView(dotHolder)
        row.addView(title)
        row.addView(divider)
        row.addView(countText)
        row.addView(ring)

        // Expanded Interactive Controls Panel (revealed smoothly on tap)
        val expanded = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = View.GONE
            setPadding(dp(2), dp(8), dp(2), dp(2))
        }

        val subText = TextView(context).apply {
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            maxLines = 1
            gravity = Gravity.CENTER
        }

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        }

        val exitBtn = createPillButton("Exit Feed", "#3F141F", "#FDA4AF") {
            setExpanded(false)
            onExitFeedRequested?.invoke()
            hide()
        }

        val openAppBtn = createPillButton("Dashboard", "#122620", "#34D399") {
            setExpanded(false)
            try {
                val intent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                isAddedToWindow = false
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(8)
            }
        }

        btnRow.addView(exitBtn)
        btnRow.addView(openAppBtn)

        expanded.addView(subText)
        expanded.addView(btnRow)

        pill.addView(row)
        pill.addView(expanded)
        container.addView(
            pill,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL
            )
        )

        windowContainer = container
        pillCard = pill
        compactRow = row
        expandedPanel = expanded
        dotGlowView = glow
        dotCoreView = core
        platformLabel = title
        countNumberText = countText
        quotaRingView = ring
        expandedSubtitle = subText
    }

    private fun createPillButton(label: String, bgHex: String, textHex: String, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(Color.parseColor(textHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setPadding(dp(12), dp(5), dp(12), dp(5))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(40).toFloat()
                setColor(Color.parseColor(bgHex))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun applyPillSurface(strokeColor: Int) {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(24).toFloat()
            setColor(Color.parseColor("#FA04060A"))
            setStroke(dp(1), strokeColor)
        }
        pillCard?.background = bg
    }

    private fun applyDotColors(color: Int) {
        val glowColor = Color.argb(65, Color.red(color), Color.green(color), Color.blue(color))
        dotGlowView?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(glowColor)
        }
        dotCoreView?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
    }

    private fun attachOrPulse(animateIncrement: Boolean) {
        val container = windowContainer ?: return
        val pill = pillCard ?: return
        val desiredY = computeYOffset()

        if (!isAddedToWindow) {
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = desiredY
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            currentParams = params
            try {
                pill.alpha = 0f
                pill.scaleX = 0.72f
                pill.scaleY = 0.72f
                pill.translationY = -dp(16).toFloat()
                windowManager.addView(container, params)
                isAddedToWindow = true
                pill.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .translationY(0f)
                    .setDuration(280L)
                    .setInterpolator(fluidEaseOut)
                    .start()
            } catch (_: Exception) {
                isAddedToWindow = false
            }
        } else {
            // Update vertical offset cleanly if user adjusted slider
            currentParams?.let { lp ->
                if (lp.y != desiredY) {
                    lp.y = desiredY
                    try {
                        windowManager.updateViewLayout(container, lp)
                    } catch (_: Exception) {
                    }
                }
            }

            pill.alpha = 1f
            pill.translationY = 0f
            if (animateIncrement) {
                // Smooth fluid Dynamic Island breath + number pop
                pill.animate()
                    .scaleX(1.055f)
                    .scaleY(1.055f)
                    .setDuration(110L)
                    .setInterpolator(fluidEaseOut)
                    .withEndAction {
                        pill.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(170L)
                            .setInterpolator(fluidEaseOut)
                            .start()
                    }
                    .start()

                countNumberText?.let { tv ->
                    tv.alpha = 0.45f
                    tv.translationY = dp(4).toFloat()
                    tv.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setDuration(180L)
                        .setInterpolator(fluidEaseOut)
                        .start()
                }
            }
        }
    }

    private class MiniRingProgressView(context: Context) : View(context) {
        private var progress: Float = 0f
        private var ringColor: Int = Color.parseColor("#10B981")
        private var animator: ValueAnimator? = null

        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#243044")
            strokeCap = Paint.Cap.ROUND
        }

        private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = ringColor
            strokeCap = Paint.Cap.ROUND
        }

        private val oval = RectF()

        fun setProgressAnimated(target: Float, color: Int) {
            ringColor = color
            progressPaint.color = color
            animator?.cancel()
            animator = ValueAnimator.ofFloat(progress, target.coerceIn(0f, 1f)).apply {
                duration = 280L
                addUpdateListener {
                    progress = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val stroke = width * 0.16f
            trackPaint.strokeWidth = stroke
            progressPaint.strokeWidth = stroke
            val half = stroke / 2f + 1f
            oval.set(half, half, width - half, height - half)
            canvas.drawArc(oval, -90f, 360f, false, trackPaint)
            canvas.drawArc(oval, -90f, 360f * progress, false, progressPaint)
        }
    }
}
