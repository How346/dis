package com.focusguard.app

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

    private val quotes = listOf(
        "Your future self is built by what you resist right now.",
        "Deep focus beats endless scrolling every single time.",
        "One focused hour today saves three anxious hours tomorrow.",
        "Protect your attention—it is your highest-value asset."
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
        allowSnooze: Boolean,
        onSnooze2Min: (() -> Unit)? = null
    ) {
        if (!Settings.canDrawOverlays(context)) {
            onGoHome()
            return
        }

        mainHandler.post {
            dismissImmediate()

            val container = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                isFocusable = true
                isFocusableInTouchMode = true
                setOnKeyListener { _, keyCode, event ->
                    if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                        dismiss()
                        onGoHome()
                        true
                    } else {
                        false
                    }
                }
                gravity = Gravity.CENTER
                setBackgroundColor(Color.parseColor("#F505070C"))
                setPadding(dp(28), dp(40), dp(28), dp(40))
            }

            val badge = TextView(context).apply {
                text = "FOCUSGUARD SHIELD"
                setTextColor(Color.parseColor("#10B981"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                letterSpacing = 0.14f
                setPadding(dp(14), dp(6), dp(14), dp(6))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(50).toFloat()
                    setColor(Color.parseColor("#1A10B981"))
                    setStroke(dp(1), Color.parseColor("#5510B981"))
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
                text = "\u201C$quote\u201D"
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
                    setColor(Color.parseColor("#10B981"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                setOnClickListener {
                    dismiss()
                    onGoHome()
                }
            }

            container.addView(badge)
            container.addView(titleTv)
            container.addView(appSubTv)
            container.addView(quoteCard)
            container.addView(primaryBtn)

            if (allowSnooze && onSnooze2Min != null) {
                val snoozeBtn = TextView(context).apply {
                    text = "Allow 2 min Break"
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
                        onSnooze2Min()
                    }
                }
                container.addView(snoozeBtn)
            }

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
    }

    fun dismiss() {
        mainHandler.post {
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

    private fun dismissImmediate() {
        val view = rootView ?: return
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: Exception) {
        }
        rootView = null
        isShowing = false
    }
}
