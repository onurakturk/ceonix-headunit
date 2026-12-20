package com.andrerinas.headunitrevived.main

import com.andrerinas.headunitrevived.utils.themeColor
import com.andrerinas.headunitrevived.utils.Settings
import com.andrerinas.headunitrevived.utils.ThemeStyles
import kotlin.math.abs
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.andrerinas.headunitrevived.R
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * LEAN gauge for the Ride dashboard — the visual centrepiece. A 180° arc where the top (12 o'clock)
 * is upright, the right side a right lean and the left a left lean, capped at ±[MAX_ANGLE]°. A filled
 * arc grows from the top toward the current lean, tick marks flank the track, amber markers pin the
 * recorded max-left / max-right angles, and a dot rides the current position.
 *
 * The whole gauge is authored in terms of a single radius derived from the view **width**, and the
 * view measures its own height to a 2:1 semicircle box. Every stroke, tick and dot is a fixed ratio
 * of that radius, so it scales crisply to any screen size without distortion.
 *
 * The view is "dumb" — [RideFragment] feeds pre-smoothed values every frame. Long-press handling
 * (reset maxes + re-zero) lives in the fragment; the view is only marked long-clickable.
 */
class LeanGaugeView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : View(context, attrs, defStyle) {

    /**
     * Which drawing the active interface style asks for. Read once: a style change recreates the
     * activity. Material is the original gauge, untouched; the handoff styles scale ±[MODERN_RANGE]° too.
     */
    private val gaugeStyle: Settings.UiStyle = ThemeStyles.gaugeStyle(context)
    private val range: Float = if (gaugeStyle == Settings.UiStyle.MATERIAL) MAX_ANGLE else MODERN_RANGE

    /** Current lean in degrees, negative = left, positive = right. */
    var lean: Float = 0f
        set(value) { field = value.coerceIn(-range, range); invalidate() }

    /** Recorded maxima (absolute degrees, ≥0). 0 hides the marker. */
    var maxLeft: Int = 0
        set(value) { field = value; invalidate() }
    var maxRight: Int = 0
        set(value) { field = value; invalidate() }

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    /** Recorded-maximum markers in the handoff styles: brake orange, as on the Drive Pitch & Roll card. */
    private val maxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val path = Path()

    init {
        isLongClickable = true
    }

    /** Largest non-distorted radius that fits the slot (half the width, or the full height). */
    private fun radiusFor(w: Float, h: Float) = min(w / 2f, h) * 0.86f

    /**
     * Y of the semicircle's base line (its flat diameter). The arc needs enough top headroom for the
     * stroke's rounded cap and the dot so the peak is never clipped ([minBase]). When the slot is
     * taller than the gauge needs (a wide-aspect screen where the radius is width-limited), the base
     * line is pushed down to vertically centre the arc + readout group instead of floating at the top.
     * The clamp keeps short slots (e.g. the Mi9T) at the original top-anchored position — the base line
     * only ever moves *down*, so no device's peak is clipped by this.
     */
    private fun baseYFor(w: Float, h: Float, r: Float): Float {
        val topPad = r * 0.10f * 0.5f + 6f * (r / 95f) + dp(2f)
        val minBase = r + topPad                       // original top-anchored position (peak in view)
        val maxBase = max(minBase, h - r * 0.02f)      // base line stays inside the box
        val centered = h / 2f + r * 0.35f              // centre of the arc + readout composition
        return centered.coerceIn(minBase, maxBase)
    }

    /**
     * Y the degree readout should centre on. For Material that is the gauge's base line (its floor);
     * the handoff styles put the number a little above the floor, inside the arc's opening.
     */
    fun baseLineY(): Float {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return h / 2f
        if (gaugeStyle == Settings.UiStyle.INSTRUMENT) return instrumentHorizonY(h)
        if (gaugeStyle != Settings.UiStyle.MATERIAL) {
            val r = modernRadius(w, h)
            return modernBase(h) - r * 0.30f
        }
        return baseYFor(w, h, radiusFor(w, h))
    }

    /** Map a lean angle to the arc's polar angle (deg): upright→90 (top), +right→0, −left→180. */
    private fun thetaOf(l: Float): Float = 90f - (l.coerceIn(-range, range) / range) * 90f

    // Handoff geometry (viewBox 400 x 220, centre (200,210), R 170): the arc's base sits ~2/3 down
    // the card and its top just under the LEAN label.
    private fun modernBase(h: Float) = h * 0.70f
    private fun modernRadius(w: Float, h: Float) = min(w * 0.40f, h * 0.52f)

    /**
     * Hairline (1a / 2a): a hairline track, a 3-unit gold progress arc that grows from the top
     * toward the lean, 13 ticks every 15° of arc (majors at 0 / ±45 / ±90) and a gold marker riding
     * the current position. Lean maps to arc rotation 90/[MODERN_RANGE], so ±[MODERN_RANGE]° reaches the arc's ends.
     */
    private fun drawHairline(canvas: Canvas, w: Float, h: Float) {
        val r = modernRadius(w, h)
        if (r <= 0f) return
        val cx = w / 2f
        val cy = modernBase(h)
        val u = r / 170f    // one handoff unit

        trackPaint.color = context.themeColor(R.attr.cx_surface_container_high)
        trackPaint.strokeWidth = max(2f * u, dp(1f))
        buildArc(180f, 0f, r, cx, cy)
        canvas.drawPath(path, trackPaint)

        tickPaint.color = ContextCompat.getColor(context, R.color.hl_tick)
        tickPaint.strokeWidth = max(1.5f * u, dp(1f))
        var a = 0
        while (a <= 180) {
            val major = a % 45 == 0
            val t = a.toFloat()
            val outer = r - 22f * u
            val inner = r - (if (major) 40f else 30f) * u
            canvas.drawLine(cx + outer * cosf(t), cy - outer * sinf(t),
                cx + inner * cosf(t), cy - inner * sinf(t), tickPaint)
            a += 15
        }

        val cur = thetaOf(lean)
        val gold = context.themeColor(R.attr.cx_gold_stroke)
        if (abs(lean) > 0.2f) {
            fillPaint.color = gold
            fillPaint.strokeWidth = max(3f * u, dp(1.5f))
            buildArc(90f, cur, r, cx, cy)
            canvas.drawPath(path, fillPaint)
        }

        // Recorded maxima: thin radial ticks across the track.
        maxPaint.color = context.themeColor(R.attr.cx_brake)
        maxPaint.strokeWidth = max(2f * u, dp(1f))
        drawModernMaxima(canvas, cx, cy, r + 8f * u, r - 14f * u)

        // Marker: gold disc with a ring in the card colour, so it reads cut out of the track.
        val mx = cx + r * cosf(cur); val my = cy - r * sinf(cur)
        dotPaint.color = ContextCompat.getColor(context, R.color.hl_card)
        canvas.drawCircle(mx, my, 12f * u, dotPaint)
        dotPaint.color = gold
        canvas.drawCircle(mx, my, 8f * u, dotPaint)
    }

    /**
     * Soft Depth (1b / 2b): an 18-unit track with a gold progress arc of the same weight growing
     * from the top, round caps, and only four ticks (±45 / ±90 of arc). No marker.
     */
    private fun drawSoftDepth(canvas: Canvas, w: Float, h: Float) {
        val r = modernRadius(w, h)
        if (r <= 0f) return
        val cx = w / 2f
        val cy = modernBase(h)
        val u = r / 170f

        trackPaint.color = ContextCompat.getColor(context, R.color.sd_track)
        trackPaint.strokeWidth = 18f * u
        buildArc(180f, 0f, r, cx, cy)
        canvas.drawPath(path, trackPaint)

        tickPaint.color = ContextCompat.getColor(context, R.color.sd_tick)
        tickPaint.strokeWidth = 3f * u
        for (t in floatArrayOf(0f, 45f, 135f, 180f)) {
            val outer = r - 32f * u; val inner = r - 40f * u
            canvas.drawLine(cx + outer * cosf(t), cy - outer * sinf(t),
                cx + inner * cosf(t), cy - inner * sinf(t), tickPaint)
        }

        if (abs(lean) > 0.2f) {
            fillPaint.color = context.themeColor(R.attr.cx_gold_stroke)
            fillPaint.strokeWidth = 18f * u
            buildArc(90f, thetaOf(lean), r, cx, cy)
            canvas.drawPath(path, fillPaint)
        }

        // Recorded maxima: a short rounded bar across the 18-unit track.
        maxPaint.color = context.themeColor(R.attr.cx_brake)
        maxPaint.strokeWidth = 4f * u
        drawModernMaxima(canvas, cx, cy, r + 9f * u, r - 9f * u)
    }

    // Instrument geometry, as fractions of the lean card (the gauge fills the card edge to edge).
    private fun instrumentHorizonY(h: Float) = h * 0.42f
    private fun instrumentScale(w: Float, h: Float) = min(w / 400f, h / 332f)

    /**
     * Instrument (1c / 2c): an artificial horizon - a dashed reference line and two gold segments
     * that rotate with the lean (1:1) - and below it a 13-tick ruler (-[MODERN_RANGE]...+[MODERN_RANGE]) with a sliding gold
     * marker. The number sits in the gap between the segments.
     */
    private fun drawInstrument(canvas: Canvas, w: Float, h: Float) {
        val s = instrumentScale(w, h)
        if (s <= 0f) return
        val cx = w / 2f
        val cy = instrumentHorizonY(h)
        val hair = dp(1f)

        tickPaint.color = ContextCompat.getColor(context, R.color.in_button_border)
        tickPaint.strokeWidth = hair
        tickPaint.strokeCap = Paint.Cap.BUTT
        tickPaint.pathEffect = dash ?: android.graphics.DashPathEffect(floatArrayOf(4f * s, 6f * s), 0f).also { dash = it }
        canvas.drawLine(cx - 160f * s, cy, cx + 160f * s, cy, tickPaint)
        tickPaint.pathEffect = null

        val gold = context.themeColor(R.attr.cx_gold_stroke)
        canvas.save()
        canvas.rotate(lean, cx, cy)
        fillPaint.color = gold
        fillPaint.strokeWidth = 3f * s
        canvas.drawLine(cx - 160f * s, cy, cx - 85f * s, cy, fillPaint)
        canvas.drawLine(cx + 85f * s, cy, cx + 160f * s, cy, fillPaint)
        canvas.restore()

        // Ruler: 13 ticks every 10 degrees, majors every 30, the centre one tallest.
        val left = 24f * s; val right = w - 24f * s
        val base = h - 66f * (h / 332f)
        val step = (right - left) / 12f
        val major = ContextCompat.getColor(context, R.color.in_tick_major)
        val minor = ContextCompat.getColor(context, R.color.in_segment_off)
        val centre = ContextCompat.getColor(context, R.color.in_tick_center)
        for (i in 0..12) {
            val x = left + i * step
            val isCentre = i == 6
            val isMajor = i % 3 == 0
            tickPaint.color = if (isCentre) centre else if (isMajor) major else minor
            tickPaint.strokeWidth = if (isMajor) 2f * s else max(1f * s, hair)
            val len = (if (isCentre) 20f else if (isMajor) 14f else 7f) * s
            canvas.drawLine(x, base, x, base - len, tickPaint)
        }
        // Recorded maxima: orange ticks on the ruler, as tall as the majors.
        maxPaint.color = context.themeColor(R.attr.cx_brake)
        maxPaint.strokeWidth = 2f * s
        maxPaint.strokeCap = Paint.Cap.BUTT
        if (maxRight > 0) { val x = left + (right - left) * (0.5f + (maxRight.coerceAtMost(range.toInt()) / range) * 0.5f); canvas.drawLine(x, base, x, base - 14f * s, maxPaint) }
        if (maxLeft > 0) { val x = left + (right - left) * (0.5f - (maxLeft.coerceAtMost(range.toInt()) / range) * 0.5f); canvas.drawLine(x, base, x, base - 14f * s, maxPaint) }
        maxPaint.strokeCap = Paint.Cap.ROUND
        tickPaint.strokeCap = Paint.Cap.ROUND
        val mx = left + (right - left) * (0.5f + (lean / range) * 0.5f)
        dotPaint.color = context.themeColor(R.attr.cx_gold_fill)
        markRect.set(mx - 6f * s, base + 2f * s, mx + 6f * s, base + 8f * s)
        canvas.drawRoundRect(markRect, 2f * s, 2f * s, dotPaint)
    }

    private var dash: android.graphics.DashPathEffect? = null
    private val markRect = android.graphics.RectF()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        when (gaugeStyle) {
            Settings.UiStyle.HAIRLINE -> { drawHairline(canvas, w, h); return }
            Settings.UiStyle.SOFT_DEPTH -> { drawSoftDepth(canvas, w, h); return }
            Settings.UiStyle.INSTRUMENT -> { drawInstrument(canvas, w, h); return }
            Settings.UiStyle.MATERIAL -> Unit
        }
        val r = radiusFor(w, h)
        if (r <= 0f) return
        val cx = w / 2f
        val scale = r / 95f       // handoff geometry was authored at r = 95
        val stroke = r * 0.10f
        val cy = baseYFor(w, h, r)

        val trackCol = context.themeColor(R.attr.cx_surface_container_high)
        val amber = context.themeColor(R.attr.cx_on_tertiary_cont)
        val outline = context.themeColor(R.attr.cx_outline)

        // Track arc (180° → 0°, over the top).
        trackPaint.color = trackCol
        trackPaint.strokeWidth = stroke
        buildArc(180f, 0f, r, cx, cy)
        canvas.drawPath(path, trackPaint)

        // Ticks every 15°, major every 45°.
        var a = 0
        while (a <= 180) {
            val major = a % 45 == 0
            val inner = if (major) 26f else 20f
            tickPaint.color = outline
            tickPaint.strokeWidth = (if (major) 3f else 2f) * scale
            val t = a.toFloat()
            canvas.drawLine(
                cx + (r - 14f * scale) * cosf(t), cy - (r - 14f * scale) * sinf(t),
                cx + (r - inner * scale) * cosf(t), cy - (r - inner * scale) * sinf(t),
                tickPaint
            )
            a += 15
        }

        // Fill arc from top (90°) to current lean.
        val cur = thetaOf(lean)
        fillPaint.color = amber
        fillPaint.strokeWidth = stroke
        buildArc(90f, cur, r, cx, cy)
        canvas.drawPath(path, fillPaint)

        // Max-lean markers (only when recorded), in the brake orange every other style uses.
        tickPaint.color = ContextCompat.getColor(context, R.color.tm_brake)
        tickPaint.strokeWidth = 4f * scale
        if (maxRight > 0) drawMarker(canvas, thetaOf(maxRight.toFloat()), r, scale, cx, cy)
        if (maxLeft > 0) drawMarker(canvas, thetaOf(-maxLeft.toFloat()), r, scale, cx, cy)

        // Current position dot.
        dotPaint.color = amber
        canvas.drawCircle(cx + r * cosf(cur), cy - r * sinf(cur), 6f * scale, dotPaint)
    }

    /** Radial max ticks for the arc styles, from [outer] to [inner] radius; pinned to the arc ends past the scale. */
    private fun drawModernMaxima(canvas: Canvas, cx: Float, cy: Float, outer: Float, inner: Float) {
        for (m in intArrayOf(maxRight, -maxLeft)) {
            if (m == 0) continue
            val t = thetaOf(m.toFloat())
            canvas.drawLine(cx + outer * cosf(t), cy - outer * sinf(t), cx + inner * cosf(t), cy - inner * sinf(t), maxPaint)
        }
    }

    private fun drawMarker(canvas: Canvas, theta: Float, r: Float, scale: Float, cx: Float, cy: Float) {
        canvas.drawLine(
            cx + (r - 8f * scale) * cosf(theta), cy - (r - 8f * scale) * sinf(theta),
            cx + (r - 30f * scale) * cosf(theta), cy - (r - 30f * scale) * sinf(theta),
            tickPaint
        )
    }

    /** Build a stroked arc into [path] by sampling, from thetaStart to thetaEnd (polar degrees). */
    private fun buildArc(thetaStart: Float, thetaEnd: Float, r: Float, cx: Float, cy: Float) {
        path.reset()
        val steps = max(2, (Math.abs(thetaStart - thetaEnd) / 2f).toInt())
        for (i in 0..steps) {
            val t = thetaStart + (thetaEnd - thetaStart) * (i.toFloat() / steps)
            val x = cx + r * cosf(t)
            val y = cy - r * sinf(t)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
    }

    private fun cosf(deg: Float) = cos(Math.toRadians(deg.toDouble())).toFloat()
    private fun sinf(deg: Float) = sin(Math.toRadians(deg.toDouble())).toFloat()
    private fun dp(v: Float) = v * resources.displayMetrics.density

    companion object {
        const val MAX_ANGLE = 45f

        /**
         * Full-scale lean of the handoff styles (Hairline / Soft Depth / Instrument). The handoff drew
         * ±60°; 1.3.29 brought it to Material's ±45° (user decision) so real 20-30° leans fill more of
         * the gauge. The drawings scale from this, so the arc ends and the ruler ends read ±45°.
         */
        const val MODERN_RANGE = 45f
    }
}
