package com.andrerinas.headunitrevived.main.ride

import com.andrerinas.headunitrevived.utils.themeColor
import com.andrerinas.headunitrevived.utils.Settings
import com.andrerinas.headunitrevived.utils.ThemeStyles
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.andrerinas.headunitrevived.R
import kotlin.math.abs
import kotlin.math.min

/**
 * Longitudinal g meter: a vertical bar pinned at 0.0 in the middle, growing up under braking and
 * down under acceleration (see [BRAKE_UP]), with a scale reading down its side and thin markers
 * pinning the recorded maxima.
 *
 * There are deliberately no ACC / BRAKE captions and no panel behind the bar. Those words are five
 * characters in English and six in German or Russian, so they overran the panel on anything but a
 * short one; writing per-locale shrink-to-fit logic would have been effort spent protecting
 * information the card already carries, since the MAX ACC / MAX BRAKE rows beside it name both
 * directions. Dropping them made the surrounding panel pointless too, and the bar took the room.
 *
 * Everything is derived from the view's own box, so it fits whatever the card gives it - the same
 * approach as LeanGaugeView, and the reason it survives the Mi A3's ~142dp of card interior.
 * Colours are resolved inside [onDraw] and never cached, so a theme change repaints correctly.
 *
 * Dumb by design: [GForceCard] feeds it pre-smoothed values every frame. The long-press that
 * resets the maxima is wired by the card; the view only marks itself long-clickable.
 */
class GForceGaugeView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : View(context, attrs, defStyle) {

    /** Current longitudinal g: + accelerating, - braking. */
    var value: Float = 0f
        set(v) { field = v.coerceIn(-MAX_G, MAX_G); invalidate() }

    /**
     * Recorded maxima as positive magnitudes. 0 hides the marker.
     *
     * Deliberately NOT clamped to [MAX_G]: a rider can and does exceed full-scale deflection, and
     * the figure must survive for the MAX boxes to report it. Only the marker is pinned to the top
     * of the scale when it is drawn, since there is nowhere past that to draw it.
     */
    var maxAcc: Float = 0f
        set(v) { field = v.coerceAtLeast(0f); invalidate() }
    var maxBrake: Float = 0f
        set(v) { field = v.coerceAtLeast(0f); invalidate() }

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val zeroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val scalePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.LEFT }

    private val rect = RectF()

    /** Which drawing the active interface style asks for. Read once; a style change recreates the view. */
    private val gaugeStyle: Settings.UiStyle = ThemeStyles.gaugeStyle(context)
    private val styleFont: Typeface? = when (gaugeStyle) {
        Settings.UiStyle.HAIRLINE -> font(R.font.outfit_light)
        Settings.UiStyle.INSTRUMENT -> font(R.font.jbmono_regular)
        else -> null
    }

    init {
        isLongClickable = true
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        when (gaugeStyle) {
            Settings.UiStyle.HAIRLINE -> { drawHairline(canvas, w, h); return }
            Settings.UiStyle.SOFT_DEPTH -> { drawSoftDepth(canvas, w, h); return }
            Settings.UiStyle.INSTRUMENT -> { drawInstrument(canvas, w, h); return }
            Settings.UiStyle.MATERIAL -> Unit
        }

        val gold = context.themeColor(R.attr.cx_primary)
        val trackCol = context.themeColor(R.attr.cx_surface_container_high)
        val muted = context.themeColor(R.attr.cx_on_surface_variant)
        val amber = context.themeColor(R.attr.cx_on_tertiary_cont)

        // The scale strip is sized to the text it has to hold; the bar takes everything else.
        scalePaint.textSize = (h * 0.075f).coerceIn(dp(8f), dp(12f))
        val scaleW = scalePaint.measureText(WIDEST_SCALE_LABEL) + dp(10f)
        // The bar is left-aligned and takes every pixel the scale does not need, which is what
        // dropping the captions and the panel bought us.
        // A small left inset so the max markers and the zero line, which overhang the bar on both
        // sides, are not clipped against the view edge.
        val barLeft = dp(4f)
        val barW = (w - scaleW - barLeft - dp(6f)).coerceAtLeast(dp(12f))
        val corner = dp(6f)

        // With no captions to leave room for, the bar runs the full height of the slot - inset just
        // enough that the end scale labels, which centre on the extremes, still fit inside the card.
        val endPad = scalePaint.textSize * 0.6f
        val top = endPad
        val bottom = h - endPad
        if (bottom <= top) return
        val mid = (top + bottom) / 2f
        val span = (bottom - top) / 2f

        // Which way the bar grows. The fill, the markers and the scale all read their sign from
        // here, so they can never drift apart.
        val dirSign = if (BRAKE_UP) -1f else 1f

        trackPaint.color = trackCol
        rect.set(barLeft, top, barLeft + barW, bottom)
        canvas.drawRoundRect(rect, corner, corner, trackPaint)

        // Fill from the zero line toward the reading.
        val travel = dirSign * (value / MAX_G) * span
        if (abs(travel) > 0.5f) {
            // Past the warning threshold the fill turns amber, so hard braking and a hard launch
            // announce themselves without the rider having to read the number.
            fillPaint.color = if (abs(value) > G_WARN) amber else gold
            if (travel > 0f) rect.set(barLeft, mid - travel, barLeft + barW, mid)
            else rect.set(barLeft, mid, barLeft + barW, mid - travel)
            canvas.drawRoundRect(rect, corner, corner, fillPaint)
        }

        // Recorded maxima, pinned across the bar, in the brake orange the other styles use for
        // their max markers (tm_brake, not Material's own sunset tone), so every theme marks a
        // maximum the same way. Same colour as the lean gauge's markers.
        markerPaint.color = ContextCompat.getColor(context, R.color.tm_brake)
        markerPaint.strokeWidth = dp(2.5f)
        val overhang = dp(3f)
        if (maxAcc > 0f) drawMarker(canvas, mid - dirSign * (maxAcc / MAX_G).coerceAtMost(1f) * span, barLeft, barW, overhang)
        if (maxBrake > 0f) drawMarker(canvas, mid + dirSign * (maxBrake / MAX_G).coerceAtMost(1f) * span, barLeft, barW, overhang)

        // Zero line, dashed, so the anchor point is unmistakable.
        zeroPaint.color = muted
        zeroPaint.strokeWidth = dp(1.5f)
        zeroPaint.pathEffect = DashPathEffect(floatArrayOf(dp(3f), dp(3f)), 0f)
        canvas.drawLine(barLeft - dp(4f), mid, barLeft + barW + dp(4f), mid, zeroPaint)

        // Scale, in the strip beside the bar.
        scalePaint.color = muted
        val scaleX = barLeft + barW + dp(6f)
        for (i in SCALE_VALUES.indices) {
            val y = mid - dirSign * (SCALE_VALUES[i] / MAX_G) * span
            canvas.drawText(SCALE_LABELS[i], scaleX, y + scalePaint.textSize * 0.35f, scalePaint)
        }
    }

    /**
     * Hairline (design handoff 1a/2a): a 3dp track, a short zero tick and a thin scale. The fill is
     * gold while accelerating and brake-orange while braking; the direction is still [BRAKE_UP].
     * Recorded maxima are thin brake-orange lines across the bar, as on the Material bar.
     */
    private fun drawHairline(canvas: Canvas, w: Float, h: Float) {
        val track = context.themeColor(R.attr.cx_surface_container_high)
        val muted = context.themeColor(R.attr.cx_outline)
        val zeroCol = ContextCompat.getColor(context, R.color.hl_icon)
        scalePaint.typeface = styleFont
        scalePaint.textSize = (h * 0.07f).coerceIn(dp(8f), dp(11f))
        val endPad = scalePaint.textSize * 0.6f
        val top = endPad
        val bottom = h - endPad
        if (bottom <= top) return
        val mid = (top + bottom) / 2f
        val span = (bottom - top) / 2f
        val dirSign = if (BRAKE_UP) -1f else 1f

        val barW = dp(3f)
        val barLeft = dp(5f)
        trackPaint.color = track
        rect.set(barLeft, top, barLeft + barW, bottom)
        canvas.drawRoundRect(rect, barW / 2f, barW / 2f, trackPaint)

        val travel = dirSign * (value / MAX_G) * span
        if (abs(travel) > 0.5f) {
            fillPaint.color = context.themeColor(if (value >= 0f) R.attr.cx_gold_stroke else R.attr.cx_brake)
            if (travel > 0f) rect.set(barLeft, mid - travel, barLeft + barW, mid)
            else rect.set(barLeft, mid, barLeft + barW, mid - travel)
            canvas.drawRoundRect(rect, barW / 2f, barW / 2f, fillPaint)
        }

        zeroPaint.pathEffect = null
        zeroPaint.color = muted
        zeroPaint.strokeWidth = dp(1f)
        canvas.drawLine(barLeft - dp(4f), mid, barLeft + barW + dp(4f), mid, zeroPaint)

        markerPaint.color = context.themeColor(R.attr.cx_brake)
        markerPaint.strokeWidth = dp(2f)
        if (maxAcc > 0f) drawMarker(canvas, mid - dirSign * (maxAcc / MAX_G).coerceAtMost(1f) * span, barLeft, barW, dp(4f))
        if (maxBrake > 0f) drawMarker(canvas, mid + dirSign * (maxBrake / MAX_G).coerceAtMost(1f) * span, barLeft, barW, dp(4f))

        val scaleX = barLeft + barW + dp(8f)
        for (i in SCALE_VALUES.indices) {
            val y = mid - dirSign * (SCALE_VALUES[i] / MAX_G) * span
            scalePaint.color = if (SCALE_VALUES[i] == 0f) zeroCol else muted
            val label = if (SCALE_VALUES[i] == 0f) "0" else SCALE_LABELS[i]
            canvas.drawText(label, scaleX, y + scalePaint.textSize * 0.35f, scalePaint)
        }
    }

    /**
     * Soft Depth (1b / 2b): a capsule track filling the view width, the fill inset inside it and
     * rounded, a 2-unit zero line across. Gold accelerating, brake-orange braking; [BRAKE_UP].
     */
    private fun drawSoftDepth(canvas: Canvas, w: Float, h: Float) {
        val dirSign = if (BRAKE_UP) -1f else 1f
        trackPaint.color = ContextCompat.getColor(context, R.color.sd_inner)
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, w / 2f, w / 2f, trackPaint)
        val inset = w * (6f / 52f)
        val mid = h / 2f
        val span = mid - inset
        val travel = dirSign * (value / MAX_G) * span
        if (abs(travel) > 0.5f) {
            fillPaint.color = context.themeColor(if (value >= 0f) R.attr.cx_gold_fill else R.attr.cx_brake)
            if (travel > 0f) rect.set(inset, mid - travel, w - inset, mid)
            else rect.set(inset, mid, w - inset, mid - travel)
            val rr = min((w - 2f * inset) / 2f, abs(travel) / 2f)
            canvas.drawRoundRect(rect, rr, rr, fillPaint)
        }
        zeroPaint.pathEffect = null
        zeroPaint.color = ContextCompat.getColor(context, R.color.sd_tick)
        zeroPaint.strokeWidth = dp(1.5f)
        canvas.drawLine(0f, mid, w, mid, zeroPaint)

        // Recorded maxima: rounded brake-orange lines across the capsule's inner width.
        markerPaint.color = context.themeColor(R.attr.cx_brake)
        markerPaint.strokeWidth = dp(3f)
        if (maxAcc > 0f) { val y = mid - dirSign * (maxAcc / MAX_G).coerceAtMost(1f) * span; canvas.drawLine(inset, y, w - inset, y, markerPaint) }
        if (maxBrake > 0f) { val y = mid + dirSign * (maxBrake / MAX_G).coerceAtMost(1f) * span; canvas.drawLine(inset, y, w - inset, y, markerPaint) }
    }

    /**
     * Instrument (1c / 2c): a 20-segment ladder, 0.1 g per segment, ten each way with a gap at zero,
     * and a monospace scale beside it. A segment lights once the reading is within 0.05 g of its
     * level. Braking lights the upper half (in brake orange), accelerating the lower half in gold.
     */
    private fun drawInstrument(canvas: Canvas, w: Float, h: Float) {
        scalePaint.typeface = styleFont
        scalePaint.textSize = dp(9f)
        val labelW = scalePaint.measureText("1.0")
        val colW = (w - labelW - dp(8f)).coerceAtLeast(dp(10f))
        val gapZero = dp(4.5f)
        val segH = (h * 0.026f).coerceAtLeast(dp(3f))
        val step = (h - gapZero - segH) / 19f
        val off = ContextCompat.getColor(context, R.color.in_g_segment_off)
        val gold = context.themeColor(R.attr.cx_gold_fill)
        val brake = context.themeColor(R.attr.cx_brake)
        val upIsBrake = BRAKE_UP
        for (i in 0 until 20) {
            val upper = i < 10
            val level = if (upper) (10 - i) / 10f else (i - 9) / 10f
            val upperOn = if (upIsBrake) value < 0f && -value >= level - 0.05f else value > 0f && value >= level - 0.05f
            val lowerOn = if (upIsBrake) value > 0f && value >= level - 0.05f else value < 0f && -value >= level - 0.05f
            val on = if (upper) upperOn else lowerOn
            val onColor = if (upper == upIsBrake) brake else gold
            fillPaint.color = if (on) onColor else off
            val y = i * step + (if (upper) 0f else gapZero)
            rect.set(0f, y, colW, y + segH)
            canvas.drawRoundRect(rect, dp(1.5f), dp(1.5f), fillPaint)
        }
        // Peak hold: the segment at each recorded maximum gets a brake-orange outline, lit or not.
        markerPaint.color = brake
        markerPaint.strokeWidth = dp(1.5f)
        val accUpper = !upIsBrake
        for ((mx, upperSide) in arrayOf(maxAcc to accUpper, maxBrake to upIsBrake)) {
            val k = Math.round(mx * 10f).coerceAtMost(10)
            if (k < 1) continue
            val i = if (upperSide) 10 - k else 9 + k
            val y = i * step + (if (upperSide) 0f else gapZero)
            // Inset by half the stroke: a stroke is centred on the rect edge, so an outline drawn
            // on the segment's own bounds lost its left half (and the top one its upper half)
            // against the view edge.
            val hs = markerPaint.strokeWidth / 2f
            rect.set(hs, y + hs, colW - hs, y + segH - hs)
            canvas.drawRoundRect(rect, dp(1.5f), dp(1.5f), markerPaint)
        }
        val x = colW + dp(8f)
        val lab = ContextCompat.getColor(context, R.color.in_label)
        val ys = floatArrayOf(segH, h / 4f, h / 2f, h * 3f / 4f, h - segH)
        val txt = arrayOf("1.0", "0.5", "0", "0.5", "1.0")
        for (k in 0 until 5) {
            scalePaint.color = if (k == 2) gold else lab
            canvas.drawText(txt[k], x, ys[k] + scalePaint.textSize * 0.35f, scalePaint)
        }
    }

    private fun font(id: Int): Typeface? = try { ResourcesCompat.getFont(context, id) } catch (_: Exception) { null }

    private fun drawMarker(canvas: Canvas, y: Float, barLeft: Float, barW: Float, overhang: Float) {
        canvas.drawLine(barLeft - overhang, y, barLeft + barW + overhang, y, markerPaint)
    }

    private fun dp(v: Float) = v * resources.displayMetrics.density

    companion object {
        /**
         * Full-scale deflection. Dropped from 1.5 to 1.0 in 1.2.11: a ride log showed the real
         * peaks at +1.2 / -0.67 g but almost everything below 0.5, so the top third of the scale
         * was dead space and the bar barely moved. Values past this pin the bar at the end - the
         * MAX boxes still report the true figure.
         */
        const val MAX_G = 1.0f

        /** Above this the fill turns amber: the bike is near the limit of grip. */
        private const val G_WARN = 0.7f

        /**
         * Which way the bar grows. Braking up / acceleration down is the inertial convention - the
         * way a g-meter ball or a pendulum actually moves - and on a motorcycle it lines up with
         * weight transfer: bar up means the forks are diving, bar down means the rear is squatting.
         * So the gauge shows the bike stance the rider already feels, not just a number.
         *
         * Deliberately NOT GForceEstimator.G_SIGN. That one is the field escape hatch for a sensor
         * whose direction turns out inverted; keeping the two apart means a real sign fault stays
         * diagnosable instead of being tangled up with a presentation choice.
         */
        private const val BRAKE_UP = true

        private const val WIDEST_SCALE_LABEL = "1.0"

        private val SCALE_VALUES = floatArrayOf(1.0f, 0.5f, 0f, -0.5f, -1.0f)

        // Unsigned on purpose: a rider says "one g of braking", not "minus one g", and the headline
        // readout is unsigned too. Direction is carried by the MAX ACC / MAX BRAKE rows.
        private val SCALE_LABELS = arrayOf("1.0", "0.5", "0.0", "0.5", "1.0")
    }
}
