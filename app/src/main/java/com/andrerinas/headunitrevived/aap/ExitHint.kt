package com.andrerinas.headunitrevived.aap

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.util.AttributeSet
import android.view.Surface
import android.view.View
import android.view.WindowInsets
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.utils.Settings
import com.andrerinas.headunitrevived.utils.themeColor

/**
 * "How to leave Android Auto" card (v1.3.62). Riders could not find the Exit menu: it opens with
 * the system Back (gesture or key), and the old one-off toast was easy to miss and taught the
 * hardest way (two fingers).
 *
 * Shown 8 s after the first video frame (past Android Auto's own "connecting" splash, v1.3.64)
 * of a projection screen until the rider has opened the Exit menu once,
 * and at most [MAX_SHOWS] times. The picture follows the phone's navigation:
 * - gesture navigation: Back works from either side edge in any rotation, so both arrows;
 * - on-screen buttons: the bar is hidden in full screen, so swipe it in from its edge (which in
 *   landscape is left or right depending on the rotation) and tap Back;
 * - hardware keys: press Back.
 */
object ExitHint {

    const val MAX_SHOWS = 3

    enum class Kind { GESTURE, NAV_BAR, KEY }
    enum class Side { LEFT, RIGHT, BOTTOM }

    fun shouldShow(settings: Settings): Boolean =
        !settings.exitMenuOpened && settings.exitHintShows < MAX_SHOWS

    fun kind(context: Context): Kind {
        if (Build.VERSION.SDK_INT >= 29) {
            val mode = try {
                android.provider.Settings.Secure.getInt(context.contentResolver, "navigation_mode", -1)
            } catch (_: Exception) { -1 }
            if (mode == 2) return Kind.GESTURE
        }
        return if (hasOnScreenNavBar()) Kind.NAV_BAR else Kind.KEY
    }

    /** Where the (hidden) navigation bar would appear right now. */
    fun navBarSide(activity: Activity): Side {
        if (Build.VERSION.SDK_INT >= 30) {
            val insets = activity.window.decorView.rootWindowInsets
                ?.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
            if (insets != null) {
                if (insets.left > 0) return Side.LEFT
                if (insets.right > 0) return Side.RIGHT
                if (insets.bottom > 0) return Side.BOTTOM
            }
        }
        // Older Android: phones put the bar on the side in landscape, tablets keep it at the bottom.
        val config = activity.resources.configuration
        if (config.smallestScreenWidthDp >= 600 || config.orientation != Configuration.ORIENTATION_LANDSCAPE) {
            return Side.BOTTOM
        }
        @Suppress("DEPRECATION")
        return when (activity.windowManager.defaultDisplay.rotation) {
            Surface.ROTATION_270 -> Side.LEFT
            else -> Side.RIGHT
        }
    }

    fun messageRes(kind: Kind): Int = when (kind) {
        Kind.GESTURE -> R.string.exit_hint_gesture
        Kind.NAV_BAR -> R.string.exit_hint_nav_bar
        Kind.KEY -> R.string.exit_hint_key
    }

    private fun hasOnScreenNavBar(): Boolean {
        val res = Resources.getSystem()
        val id = res.getIdentifier("config_showNavigationBar", "bool", "android")
        return if (id > 0) res.getBoolean(id) else true
    }
}

/** Landscape screen outline with arrows showing where to swipe or press. */
class ExitHintView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var kind: ExitHint.Kind = ExitHint.Kind.GESTURE
        set(value) { field = value; invalidate() }
    var side: ExitHint.Side = ExitHint.Side.RIGHT
        set(value) { field = value; invalidate() }

    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val barFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val screen = RectF()
    private val strip = RectF()
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val d = resources.displayMetrics.density

        outline.color = context.themeColor(R.attr.cx_on_surface_variant)
        outline.strokeWidth = maxOf(2f * d, h * 0.025f)
        accent.color = context.themeColor(R.attr.cx_primary)
        accent.strokeWidth = maxOf(3f * d, h * 0.045f)
        barFill.color = context.themeColor(R.attr.cx_primary)
        barFill.alpha = 70

        // A 2:1 landscape screen, centred, as large as the view allows.
        val sh = minOf(h * 0.9f, w * 0.45f)
        val sw = sh * 2f
        screen.set((w - sw) / 2f, (h - sh) / 2f, (w + sw) / 2f, (h + sh) / 2f)
        val r = sh * 0.12f
        canvas.drawRoundRect(screen, r, r, outline)

        val arrow = sh * 0.32f
        val cy = screen.centerY()
        when (kind) {
            ExitHint.Kind.GESTURE -> {
                inwardArrow(canvas, screen.left + sh * 0.06f, cy, arrow, +1f)
                inwardArrow(canvas, screen.right - sh * 0.06f, cy, arrow, -1f)
            }
            ExitHint.Kind.NAV_BAR -> {
                val t = sh * 0.2f
                when (side) {
                    ExitHint.Side.LEFT -> strip.set(screen.left, screen.top, screen.left + t, screen.bottom)
                    ExitHint.Side.RIGHT -> strip.set(screen.right - t, screen.top, screen.right, screen.bottom)
                    ExitHint.Side.BOTTOM -> strip.set(screen.left, screen.bottom - t, screen.right, screen.bottom)
                }
                canvas.drawRoundRect(strip, r * 0.6f, r * 0.6f, barFill)
                backTriangle(canvas, strip.centerX(), strip.centerY(), t * 0.32f)
                when (side) {
                    ExitHint.Side.LEFT -> inwardArrow(canvas, strip.right + sh * 0.06f, cy, arrow, +1f)
                    ExitHint.Side.RIGHT -> inwardArrow(canvas, strip.left - sh * 0.06f, cy, arrow, -1f)
                    ExitHint.Side.BOTTOM -> upArrow(canvas, screen.centerX(), strip.top - sh * 0.06f, arrow)
                }
            }
            ExitHint.Kind.KEY -> backTriangle(canvas, screen.centerX(), cy, sh * 0.2f)
        }
    }

    /** Horizontal arrow starting at [x], pointing towards the centre ([dir] +1 right, -1 left). */
    private fun inwardArrow(canvas: Canvas, x: Float, y: Float, len: Float, dir: Float) {
        val tip = x + dir * len
        canvas.drawLine(x, y, tip, y, accent)
        val head = len * 0.35f
        path.reset()
        path.moveTo(tip - dir * head, y - head)
        path.lineTo(tip, y)
        path.lineTo(tip - dir * head, y + head)
        canvas.drawPath(path, accent)
    }

    private fun upArrow(canvas: Canvas, x: Float, y: Float, len: Float) {
        val tip = y - len
        canvas.drawLine(x, y, x, tip, accent)
        val head = len * 0.35f
        path.reset()
        path.moveTo(x - head, tip + head)
        path.lineTo(x, tip)
        path.lineTo(x + head, tip + head)
        canvas.drawPath(path, accent)
    }

    /** The Back key's left-pointing triangle. */
    private fun backTriangle(canvas: Canvas, cx: Float, cy: Float, size: Float) {
        path.reset()
        path.moveTo(cx + size * 0.6f, cy - size)
        path.lineTo(cx - size * 0.8f, cy)
        path.lineTo(cx + size * 0.6f, cy + size)
        path.close()
        canvas.drawPath(path, accent)
    }
}
