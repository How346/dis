package com.focusguard.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class BlockScreenOverlay(
    private val context: Context,
    private val onGoHome: () -> Unit
) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val easeOut = PathInterpolator(0.22f, 1f, 0.36f, 1f)

    private var rootView: LinearLayout? = null
    private var isShowing = false
    private var breathAnimator: ValueAnimator? = null
    private var countdownRunnable: Runnable? = null

    private val quotes = listOf(
        "Your future self is built by what you resist right now.",
        "Deep focus beats endless scrolling every single time.",
        "One focused hour today saves three anxious hours tomorrow.",
        "Protect your attention - it is your highest-value asset."
    )

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    fun show(
        appName: String,
        title: String,
        subtitle: String,
        badgeLabel: String = "FOCUSGUARD SHIELD",
        accentHex: String = "#10B981",
        allowSecondaryAction: Boolean = false,
        secondaryLabel: String = "Allow 2 min Break",
        onPrimaryAction: (() -> Unit)? = null,
        onSecondaryAction: (() -> Unit)? = null
    ) {
        if (!Settings.canDrawOverlays(context)) {
            (onPrimaryAction ?: onGoHome).invoke()
            return
        }

        mainHandler.post {
            dismissImmediate()

            val accentColor = Color.parseColor(accentHex)
            val container = createBaseContainer {
                dismiss()
                (onPrimaryAction ?: onGoHome).invoke()
            }

            val badge = TextView(context).apply {
                text = badgeLabel
                setTextColor(accentColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                letterSpacing = 0.14f
                setPadding(dp(14), dp(6), dp(14), dp(6))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(50).toFloat()
                    setColor(Color.argb(36, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
                    setStroke(dp(1), Color.argb(120, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
                }
            }

            val titleTv = TextView(context).apply {
                text = title
                setTextColor(Color.parseColor("#F8FAFC"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 25f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(0, dp(22), 0, dp(8))
            }

            val appSubTv = TextView(context).apply {
                text = "$appName  •  $subtitle"
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                gravity = Gravity.CENTER
            }

            val quoteCard = TextView(context).apply {
                val quote = quotes[((System.currentTimeMillis() / 1000L) % quotes.size).toInt()]
                text = "“$quote”"
                setTextColor(Color.parseColor("#CBD5E1"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                gravity = Gravity.CENTER
                setPadding(dp(18), dp(16), dp(18), dp(16))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(18).toFloat()
                    setColor(Color.parseColor("#0F1523"))
                    setStroke(dp(1), Color.parseColor("#222D42"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(26)
                    bottomMargin = dp(30)
                }
            }

            val primaryBtn = TextView(context).apply {
                text = "Back to Study"
                setTextColor(Color.parseColor("#042616"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(24), dp(15), dp(24), dp(15))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(16).toFloat()
                    setColor(accentColor)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                setOnClickListener {
                    dismiss()
                    (onPrimaryAction ?: onGoHome).invoke()
                }
            }

            container.addView(badge)
            container.addView(titleTv)
            container.addView(appSubTv)
            container.addView(quoteCard)
            container.addView(primaryBtn)

            if (allowSecondaryAction && onSecondaryAction != null) {
                val secBtn = TextView(context).apply {
                    text = secondaryLabel
                    setTextColor(Color.parseColor("#94A3B8"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    gravity = Gravity.CENTER
                    setPadding(dp(16), dp(14), dp(16), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp(10)
                    }
                    setOnClickListener {
                        dismiss()
                        onSecondaryAction()
                    }
                }
                container.addView(secBtn)
            }

            attachContainer(container)
        }
    }

    // Regain-Style 5-Second Mindful Breathing Pause Intervention
    fun showMindfulPause(
        appName: String,
        onStayFocused: () -> Unit,
        onContinueFor5Min: () -> Unit
    ) {
        if (!Settings.canDrawOverlays(context)) return

        mainHandler.post {
            dismissImmediate()

            val container = createBaseContainer {
                dismiss()
                onStayFocused()
            }

            val badge = TextView(context).apply {
                text = "MINDFUL PAUSE"
                setTextColor(Color.parseColor("#38BDF8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                letterSpacing = 0.16f
                setPadding(dp(14), dp(6), dp(14), dp(6))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(50).toFloat()
                    setColor(Color.parseColor("#1D38BDF8"))
                    setStroke(dp(1), Color.parseColor("#6638BDF8"))
                }
            }

            // Animated Breathing Orb
            val orbHolder = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(140), dp(140)).apply {
                    topMargin = dp(26)
                    bottomMargin = dp(20)
                }
            }

            val outerHalo = View(context).apply {
                layoutParams = FrameLayout.LayoutParams(dp(110), dp(110), Gravity.CENTER)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#2A6366F1"))
                }
            }

            val innerOrb = View(context).apply {
                layoutParams = FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#6366F1"))
                }
            }

            val breathLabel = TextView(context).apply {
                text = "Breathe in..."
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER
                )
            }

            orbHolder.addView(outerHalo)
            orbHolder.addView(innerOrb)
            orbHolder.addView(breathLabel)

            val questionTv = TextView(context).apply {
                text = "Do you really need $appName right now?"
                setTextColor(Color.parseColor("#F8FAFC"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(8), 0, dp(8), dp(8))
            }

            val subTv = TextView(context).apply {
                text = "Take one calm breath before deciding."
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(28))
            }

            val stayBtn = TextView(context).apply {
                text = "Close $appName & Stay Focused"
                setTextColor(Color.parseColor("#042616"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(22), dp(15), dp(22), dp(15))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#10B981"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                setOnClickListener {
                    dismiss()
                    onStayFocused()
                }
            }

            var secondsRemaining = 5
            val openBtn = TextView(context).apply {
                text = "Wait ${secondsRemaining}s to open..."
                setTextColor(Color.parseColor("#64748B"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                gravity = Gravity.CENTER
                isEnabled = false
                setPadding(dp(16), dp(14), dp(16), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(12)
                }
                setOnClickListener {
                    if (isEnabled) {
                        dismiss()
                        onContinueFor5Min()
                    }
                }
            }

            container.addView(badge)
            container.addView(orbHolder)
            container.addView(questionTv)
            container.addView(subTv)
            container.addView(stayBtn)
            container.addView(openBtn)

            attachContainer(container)

            // Smooth breathing animation
            breathAnimator = ValueAnimator.ofFloat(0.85f, 1.25f).apply {
                duration = 2500L
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                addUpdateListener { anim ->
                    val s = anim.animatedValue as Float
                    outerHalo.scaleX = s
                    outerHalo.scaleY = s
                    innerOrb.scaleX = 0.9f + (s - 0.85f) * 0.45f
                    innerOrb.scaleY = 0.9f + (s - 0.85f) * 0.45f
                    breathLabel.text = if (s > 1.05f) "Breathe out..." else "Breathe in..."
                }
                start()
            }

            // 5-second unlock countdown
            val ticker = object : Runnable {
                override fun run() {
                    if (!isShowing) return
                    secondsRemaining--
                    if (secondsRemaining <= 0) {
                        openBtn.text = "Open $appName for 5 mins"
                        openBtn.setTextColor(Color.parseColor("#CBD5E1"))
                        openBtn.isEnabled = true
                    } else {
                        openBtn.text = "Wait ${secondsRemaining}s to open..."
                        mainHandler.postDelayed(this, 1000L)
                    }
                }
            }
            countdownRunnable = ticker
            mainHandler.postDelayed(ticker, 1000L)
        }
    }

    private fun createBaseContainer(onBack: () -> Unit): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            isFocusable = true
            isFocusableInTouchMode = true
            setOnKeyListener { _, keyCode, event ->
                if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    onBack()
                    true
                } else {
                    false
                }
            }
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#F705070D"))
            setPadding(dp(28), dp(40), dp(28), dp(40))
        }
    }

    private fun attachContainer(container: LinearLayout) {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        try {
            container.alpha = 0f
            windowManager.addView(container, params)
            rootView = container
            isShowing = true
            container.requestFocus()
            container.animate()
                .alpha(1f)
                .setDuration(220L)
                .setInterpolator(easeOut)
                .start()
        } catch (_: Exception) {
            isShowing = false
            onGoHome()
        }
    }

    fun dismiss() {
        mainHandler.post {
            stopAnimations()
            val view = rootView ?: return@post
            if (!isShowing) return@post
            isShowing = false
            view.animate()
                .alpha(0f)
                .setDuration(150L)
                .withEndAction {
                    try {
                        windowManager.removeViewImmediate(view)
                    } catch (_: Exception) {
                    }
                    if (rootView === view) rootView = null
                }
                .start()
        }
    }

    private fun stopAnimations() {
        breathAnimator?.cancel()
        breathAnimator = null
        countdownRunnable?.let { mainHandler.removeCallbacks(it) }
        countdownRunnable = null
    }

    private fun dismissImmediate() {
        stopAnimations()
        val view = rootView ?: return
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: Exception) {
        }
        rootView = null
        isShowing = false
    }
}
