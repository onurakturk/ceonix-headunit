package com.andrerinas.headunitrevived.main

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import androidx.appcompat.widget.AppCompatTextView
import com.andrerinas.headunitrevived.App
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.utils.AppLog
import com.andrerinas.headunitrevived.utils.themeColor

/**
 * "Android Auto connected" bubble on Ride and Drive (1.5.6).
 *
 * Since v1.0.92 a session that comes up while the rider is on a dashboard stays headless: the only
 * thing that changes is the Android Auto quick action turning gold, and riders did not notice it.
 * When the button turns gold on screen, a small bubble above it points at it for 10 s.
 *
 * - Only when this screen sees the change from "not connected" to "connected": opening Ride on a
 *   session that is already up shows nothing.
 * - Until the rider has used the button once: tapping the gold Android Auto button on Ride or Drive
 *   sets `aa-connected-hint-learned` and the bubble never comes back (1.5.7; 1.5.6 stopped after 3).
 *   [MAX_SHOWS] is only a ceiling for riders who never tap it. Both keys are device state, not in the backup.
 * - The popup is not focusable and watches outside touches: a tap anywhere closes it and still
 *   reaches what is under it, so tapping the Android Auto button closes the bubble and opens AA.
 */
class AaConnectedHint(private val context: Context) {

    private var popup: PopupWindow? = null
    private var anchor: View? = null
    private var lastConnected: Boolean? = null
    private val dismissRunnable = Runnable { dismiss() }

    /** Called with every render of the Android Auto button. */
    fun onConnectionState(button: View, connected: Boolean, onScreen: Boolean) {
        val previous = lastConnected
        lastConnected = connected
        if (!connected) {
            dismiss()
            return
        }
        if (previous != false) return // first look at this screen, or still connected
        if (!onScreen) return
        val settings = App.provide(context).settings
        if (settings.aaConnectedHintLearned || settings.aaConnectedHintShows >= MAX_SHOWS) return
        if (!button.isAttachedToWindow || button.width == 0) return
        show(button)
        settings.aaConnectedHintShows = settings.aaConnectedHintShows + 1
        AppLog.i("AaConnectedHint: shown (${settings.aaConnectedHintShows}/$MAX_SHOWS)")
    }

    /** The rider tapped the gold Android Auto button: they found it, the bubble is not needed any more. */
    fun markLearned() {
        dismiss()
        val settings = App.provide(context).settings
        if (settings.aaConnectedHintLearned) return
        settings.aaConnectedHintLearned = true
        AppLog.i("AaConnectedHint: learned after ${settings.aaConnectedHintShows} show(s), no more bubbles")
    }

    /** The screen's view is going away or the rider left it: forget it and close the bubble. */
    fun reset() {
        lastConnected = null
        dismiss()
    }

    fun dismiss() {
        anchor?.removeCallbacks(dismissRunnable)
        anchor = null
        popup?.dismiss()
        popup = null
    }

    private fun show(button: View) {
        dismiss()
        val bubble = PointerBubbleView(context).apply {
            setText(R.string.aa_connected_hint)
            setOnClickListener { dismiss() }
        }
        bubble.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val w = bubble.measuredWidth
        val h = bubble.measuredHeight

        val root = button.rootView
        val loc = IntArray(2)
        button.getLocationInWindow(loc)
        val margin = dp(8f).toInt()
        val centerX = loc[0] + button.width / 2
        val x = (centerX - w / 2).coerceIn(margin, (root.width - w - margin).coerceAtLeast(margin))
        val y = (loc[1] - h - dp(6f).toInt()).coerceAtLeast(0)
        bubble.arrowX = (centerX - x).toFloat()

        val window = PopupWindow(bubble, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, false).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            isTouchable = true
            setTouchInterceptor { _, event ->
                if (event.action == android.view.MotionEvent.ACTION_OUTSIDE) { this@AaConnectedHint.dismiss(); true } else false
            }
        }
        try {
            window.showAtLocation(root, Gravity.NO_GRAVITY, x, y)
        } catch (e: Exception) {
            AppLog.w("AaConnectedHint: could not show the bubble: ${e.message}")
            return
        }
        popup = window
        anchor = button
        button.postDelayed(dismissRunnable, SHOW_MS)
    }

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, context.resources.displayMetrics)

    companion object {
        const val MAX_SHOWS = 5
        const val SHOW_MS = 10_000L
    }
}

/**
 * Rounded bubble in the theme's gold with a downward arrow at [arrowX], the same pairing as the gold
 * Android Auto button it points at.
 */
class PointerBubbleView(context: Context) : AppCompatTextView(context) {

    var arrowX = 0f
        set(value) { field = value; invalidate() }

    private val dm = resources.displayMetrics
    private val arrowH = 9f * dm.density
    private val arrowHalf = 9f * dm.density
    private val radius = 14f * dm.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.themeColor(R.attr.cx_primary) }
    private val rect = RectF()
    private val path = Path()

    init {
        setTextColor(context.themeColor(R.attr.cx_on_primary))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        val ph = (16f * dm.density).toInt()
        val pv = (10f * dm.density).toInt()
        setPadding(ph, pv, ph, pv + arrowH.toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val bodyBottom = height - arrowH
        rect.set(0f, 0f, width.toFloat(), bodyBottom)
        path.reset()
        path.addRoundRect(rect, radius, radius, Path.Direction.CW)
        val ax = arrowX.coerceIn(radius + arrowHalf, width - radius - arrowHalf)
        path.moveTo(ax - arrowHalf, bodyBottom - 1f)
        path.lineTo(ax, height.toFloat())
        path.lineTo(ax + arrowHalf, bodyBottom - 1f)
        path.close()
        canvas.drawPath(path, fill)
        super.onDraw(canvas)
    }
}
