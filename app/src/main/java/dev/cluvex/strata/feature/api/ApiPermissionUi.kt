package dev.cluvex.strata.feature.api

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import dev.cluvex.strata.R
import dev.cluvex.strata.core.api.ApiPermissionBroker
import java.util.concurrent.atomic.AtomicBoolean

private fun Context.dp(value: Int): Int =
    (value * resources.displayMetrics.density + 0.5f).toInt()

internal class PermissionCard(val view: View, val cleanup: () -> Unit)

internal fun buildPermissionCard(
    context: Context,
    label: String,
    packageName: String,
    operation: String,
    timeoutSeconds: Int,
    onResult: (Boolean, Boolean) -> Unit,
): PermissionCard {
    val done = AtomicBoolean(false)
    val handler = Handler(Looper.getMainLooper())
    lateinit var countdown: Runnable
    fun finish(allow: Boolean, remember: Boolean = false) {
        if (!done.compareAndSet(false, true)) return
        handler.removeCallbacks(countdown)
        onResult(allow, remember)
    }
    val cleanup = {
        done.set(true)
        handler.removeCallbacks(countdown)
    }

    val container = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(context.dp(24), context.dp(24), context.dp(24), context.dp(20))
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#1C1C1E"))
            cornerRadius = context.dp(28).toFloat()
        }
    }
    val title = TextView(context).apply {
        text = "Strata · " + context.getString(R.string.api_request_title)
        setTextColor(Color.WHITE)
        textSize = 20f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val message = TextView(context).apply {
        text = context.getString(R.string.api_request_message, label, packageName, operation)
        setTextColor(Color.parseColor("#F2F2F2"))
        textSize = 16f
        setLineSpacing(0f, 1.15f)
        setPadding(0, context.dp(12), 0, 0)
    }
    val remaining = TextView(context).apply {
        setTextColor(Color.parseColor("#B3B3B3"))
        textSize = 12f
        setPadding(0, context.dp(14), 0, context.dp(18))
    }
    fun button(text: String, filled: Boolean, action: () -> Unit): TextView = TextView(context).apply {
        this.text = text
        gravity = Gravity.CENTER
        textSize = 16f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setTextColor(if (filled) Color.parseColor("#1D1D1D") else Color.WHITE)
        setPadding(0, context.dp(14), 0, context.dp(14))
        isClickable = true
        background = GradientDrawable().apply {
            cornerRadius = context.dp(20).toFloat()
            if (filled) setColor(Color.parseColor("#A9C7FF")) else {
                setColor(Color.parseColor("#1C1C1E"))
                setStroke(context.dp(1), Color.parseColor("#5A5A5A"))
            }
        }
        setOnClickListener { action() }
    }
    val allowOnce = button(context.getString(R.string.api_request_allow_once), true) { finish(true, false) }
    val allowAlways = button(context.getString(R.string.api_request_allow_always), true) { finish(true, true) }
    val deny = button(context.getString(R.string.common_cancel), false) { finish(false, false) }
    val matchWidth = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    container.addView(title, matchWidth)
    container.addView(message, matchWidth)
    container.addView(remaining, matchWidth)
    container.addView(allowOnce, matchWidth)
    container.addView(allowAlways, LinearLayout.LayoutParams(matchWidth).apply { topMargin = context.dp(10) })
    container.addView(deny, LinearLayout.LayoutParams(matchWidth).apply { topMargin = context.dp(10) })

    var secondsLeft = timeoutSeconds
    countdown = object : Runnable {
        override fun run() {
            if (done.get()) return
            if (secondsLeft <= 0) {
                finish(false, false)
                return
            }
            remaining.text = context.getString(R.string.api_request_countdown, secondsLeft)
            secondsLeft--
            handler.postDelayed(this, 1000L)
        }
    }
    countdown.run()
    val frame = FrameLayout(context).apply {
        setBackgroundColor(Color.parseColor("#73000000"))
        isClickable = true
        setOnClickListener { }
        addView(
            container,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM,
            ).apply {
                setMargins(context.dp(16), 0, context.dp(16), context.dp(24))
            },
        )
    }
    frame.alpha = 0f
    container.alpha = 1f
    container.scaleX = 1f
    container.scaleY = 1f
    container.translationY = context.resources.displayMetrics.heightPixels.toFloat()
    frame.post {
        if (done.get()) return@post
        val interpolator = DecelerateInterpolator(1.6f)
        frame.animate().alpha(1f).setDuration(180L).setInterpolator(interpolator).start()
        container.animate()
            .translationY(0f)
            .setDuration(320L)
            .setInterpolator(interpolator)
            .start()
    }
    return PermissionCard(frame, cleanup)
}

/**
 * Hosts the permission prompt as a system overlay so it stays above the
 * calling app and the calling app regains focus when the overlay disappears.
 * Returns false when the overlay permission is unavailable.
 */
object ApiPermissionOverlay {

    private var currentView: View? = null
    private var cleanup: (() -> Unit)? = null
    private var previousRequestId: String? = null
    private var manager: WindowManager? = null

    @Suppress("DEPRECATION")
    fun show(
        context: Context,
        requestId: String,
        label: String,
        packageName: String,
        operation: String,
        timeoutSeconds: Int,
        onResult: (Boolean, Boolean) -> Unit,
    ): Boolean {
        if (Build.VERSION.SDK_INT < 23 || !Settings.canDrawOverlays(context)) return false
        val app = context.applicationContext
        val handler = Handler(Looper.getMainLooper())
        handler.post {
            dismiss()
            val card = buildPermissionCard(app, label, packageName, operation, timeoutSeconds) { allow, remember ->
                if (previousRequestId == requestId) {
                    previousRequestId = null
                    cleanup = null
                }
                dismiss(cancelCurrent = false)
                onResult(allow, remember)
            }
            val wm = app.getSystemService(WindowManager::class.java)
            if (wm == null) {
                card.cleanup()
                onResult(false, false)
                return@post
            }
            val type = if (Build.VERSION.SDK_INT >= 26) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT,
            ).apply { gravity = Gravity.BOTTOM }
            runCatching {
                wm.addView(card.view, params)
                currentView = card.view
                cleanup = card.cleanup
                previousRequestId = requestId
                manager = wm
            }.onFailure {
                card.cleanup()
                onResult(false, false)
            }
        }
        return true
    }

    fun dismiss(cancelCurrent: Boolean = true) {
        cleanup?.invoke()
        cleanup = null
        val view = currentView
        val wm = manager
        currentView = null
        manager = null
        if (view != null && wm != null) runCatching { wm.removeView(view) }
        if (cancelCurrent) {
            previousRequestId?.let { ApiPermissionBroker.cancel(it) }
        }
        previousRequestId = null
    }
}
