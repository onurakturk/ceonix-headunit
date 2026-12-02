package com.andrerinas.headunitrevived.main

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.utils.AppLog
import com.andrerinas.headunitrevived.utils.themeColor
import kotlin.math.hypot

/**
 * The locked screen of [RideLock]: a transparent window over one of our activities that swallows
 * every touch. It draws nothing until it has something to say.
 *
 * Unlocking takes two steps so that rain cannot do it: a touch shows a big lock button in the middle
 * for [REVEAL_MS], and holding that button for [HOLD_MS] unlocks. A drop resting elsewhere does not
 * get in the way; a second touch on the button itself cancels the hold.
 *
 * A separate window rather than a view, so it also covers open dialogs. Not focusable: the activity
 * keeps window focus, so Android Auto, immersive mode and the hardware keys do not notice it.
 * Going back is blocked through the activity's dispatcher instead.
 */
@SuppressLint("ViewConstructor")
class RideLockOverlay private constructor(private val activity: Activity) : View(activity) {

    private val density = resources.displayMetrics.density
    private val radius = resources.getDimension(R.dimen.exit_action_icon) / 2f
    private val ringWidth = radius * 0.11f
    private val labelSize = resources.getDimension(R.dimen.exit_action_label)

    private val surface = context.themeColor(R.attr.cx_surface_container_high)
    private val onSurface = context.themeColor(R.attr.cx_on_surface)
    private val accent = context.themeColor(R.attr.cx_primary)
    private val outline = context.themeColor(R.attr.cx_outline)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ringWidth
        strokeCap = Paint.Cap.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = labelSize
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val lockIcon: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_m3_lock)
        ?.let { DrawableCompat.wrap(it.mutate()) }
    private val lockedText = context.getString(R.string.ride_lock_locked)
    private val holdText = context.getString(R.string.ride_lock_hold)
    private val oval = RectF()

    private var buttonAlpha = 0f
    private var pillAlpha = 0f
    private var buttonAnim: ValueAnimator? = null
    private var pillAnim: ValueAnimator? = null

    /** Whether a touch on the button counts. Set at once, ahead of the fade. */
    private var revealed = false
    private var holdPointer = -1
    private var holdAnim: ValueAnimator? = null
    private var holdProgress = 0f

    private var unansweredReveals = 0
    private var lastRevealAt = 0L

    private val hideButton = Runnable { setRevealed(false) }
    private val hidePill = Runnable { pillAnim = fade(pillAnim, pillAlpha, 0f) { pillAlpha = it } }

    private val backBlocker = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            AppLog.i("LOCK: back ignored")
        }
    }

    fun detach() {
        backBlocker.remove()
        removeCallbacks(hideButton)
        removeCallbacks(hidePill)
        removeCallbacks(unlock)
        buttonAnim?.cancel()
        pillAnim?.cancel()
        holdAnim?.cancel()
        try {
            activity.windowManager.removeViewImmediate(this)
        } catch (e: Exception) {
            AppLog.w("LOCK: overlay removal failed: ${e.message}")
        }
    }

    private fun announce() {
        pillAnim = fade(pillAnim, 0f, 1f) { pillAlpha = it }
        postDelayed(hidePill, PILL_MS)
    }

    // --- touch ---------------------------------------------------------------------------------

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = event.actionIndex
                val x = event.getX(i)
                val y = event.getY(i)
                when {
                    !revealed -> revealFor(x, y)
                    !onButton(x, y) -> Unit
                    holdPointer == -1 -> startHold(event.getPointerId(i))
                    else -> cancelHold()
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val i = event.findPointerIndex(holdPointer)
                if (holdPointer != -1 && (i < 0 || !onButton(event.getX(i), event.getY(i)))) cancelHold()
            }
            MotionEvent.ACTION_POINTER_UP ->
                if (event.getPointerId(event.actionIndex) == holdPointer) cancelHold()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> cancelHold()
        }
        return true
    }

    private fun onButton(x: Float, y: Float) = distanceFromCentre(x, y) <= radius * HIT_FACTOR

    private fun distanceFromCentre(x: Float, y: Float) = hypot(x - width / 2f, y - height / 2f)

    /**
     * In steady rain the button would pop up over the map all the time. Once it has come up a few
     * times with nobody using it, only a touch near the middle brings it up.
     */
    private fun revealFor(x: Float, y: Float) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRevealAt > RAIN_FORGET_MS) unansweredReveals = 0
        if (unansweredReveals >= RAIN_REVEALS && distanceFromCentre(x, y) > radius * RAIN_ZONE_FACTOR) {
            // Still raining: keep remembering.
            lastRevealAt = now
            return
        }
        unansweredReveals++
        lastRevealAt = now
        setRevealed(true)
    }

    private fun setRevealed(show: Boolean) {
        removeCallbacks(hideButton)
        if (show) postDelayed(hideButton, REVEAL_MS)
        if (revealed == show) return
        revealed = show
        if (!show) stopHoldAnimation()
        buttonAnim = fade(buttonAnim, buttonAlpha, if (show) 1f else 0f) { buttonAlpha = it }
    }

    private fun startHold(pointer: Int) {
        holdPointer = pointer
        removeCallbacks(hideButton)
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        holdAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = HOLD_MS
            interpolator = null
            addUpdateListener {
                holdProgress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        // A callback of its own: a device with animations switched off would finish at once.
        postDelayed(unlock, HOLD_MS)
    }

    private val unlock = Runnable {
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        RideLock.unlockByHand()
    }

    private fun cancelHold() {
        if (holdPointer == -1) return
        stopHoldAnimation()
        // Released too early: leave the button up for another try.
        if (revealed) setRevealed(true)
    }

    private fun stopHoldAnimation() {
        holdPointer = -1
        removeCallbacks(unlock)
        holdAnim?.cancel()
        holdAnim = null
        holdProgress = 0f
        invalidate()
    }

    private fun fade(running: ValueAnimator?, from: Float, to: Float, set: (Float) -> Unit): ValueAnimator {
        running?.cancel()
        return ValueAnimator.ofFloat(from, to).apply {
            duration = FADE_MS
            addUpdateListener {
                set(it.animatedValue as Float)
                invalidate()
            }
            start()
        }
    }

    // --- drawing -------------------------------------------------------------------------------

    override fun onDraw(canvas: Canvas) {
        if (buttonAlpha > 0f) drawButton(canvas)
        if (pillAlpha > 0f) drawPill(canvas, lockedText, height * 0.04f + labelSize * 1.2f, pillAlpha)
    }

    private fun drawButton(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val a = (buttonAlpha * 255).toInt()

        fill.color = surface
        fill.alpha = a
        canvas.drawCircle(cx, cy, radius, fill)

        oval.set(cx - radius, cy - radius, cx + radius, cy + radius)
        oval.inset(ringWidth / 2f, ringWidth / 2f)
        ring.color = outline
        ring.alpha = a / 2
        canvas.drawOval(oval, ring)
        if (holdProgress > 0f) {
            ring.color = accent
            ring.alpha = a
            canvas.drawArc(oval, -90f, 360f * holdProgress, false, ring)
        }

        lockIcon?.let {
            val half = (radius * 0.42f).toInt()
            it.setBounds(cx.toInt() - half, cy.toInt() - half, cx.toInt() + half, cy.toInt() + half)
            DrawableCompat.setTint(it, accent)
            it.alpha = a
            it.draw(canvas)
        }
        drawPill(canvas, holdText, cy + radius + labelSize * 1.6f, buttonAlpha)
    }

    /** A label on its own ground, readable over any map. */
    private fun drawPill(canvas: Canvas, label: String, centreY: Float, alpha: Float) {
        val a = (alpha * 255).toInt()
        val padH = labelSize * 0.9f
        val halfH = labelSize * 1.05f
        // Long translations shrink rather than run off a narrow screen.
        text.textSize = labelSize
        val room = width * 0.9f - 2 * padH
        val measured = text.measureText(label)
        if (measured > room) text.textSize = labelSize * room / measured
        val halfW = text.measureText(label) / 2f + padH
        val cx = width / 2f
        fill.color = surface
        fill.alpha = a
        oval.set(cx - halfW, centreY - halfH, cx + halfW, centreY + halfH)
        canvas.drawRoundRect(oval, halfH, halfH, fill)
        text.color = onSurface
        text.alpha = a
        canvas.drawText(label, cx, centreY - (text.ascent() + text.descent()) / 2f, text)
    }

    companion object {
        private const val REVEAL_MS = 3_000L
        private const val HOLD_MS = 500L
        private const val PILL_MS = 2_000L
        private const val FADE_MS = 150L

        /** Gloves are wide: the button reacts a little beyond its edge. */
        private const val HIT_FACTOR = 1.25f

        private const val RAIN_REVEALS = 3
        private const val RAIN_ZONE_FACTOR = 1.5f
        private const val RAIN_FORGET_MS = 30_000L

        fun attach(activity: Activity): RideLockOverlay? {
            val view = RideLockOverlay(activity)
            return try {
                activity.windowManager.addView(view, windowParams())
                // Last in, first asked: ahead of any fragment's own back handling.
                (activity as? ComponentActivity)?.onBackPressedDispatcher?.addCallback(view.backBlocker)
                view.announce()
                view
            } catch (e: Exception) {
                AppLog.w("LOCK: overlay could not be shown: ${e.message}")
                null
            }
        }

        private fun windowParams() = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            title = "CEONIX screen lock"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) fitInsetsTypes = 0
        }
    }
}
