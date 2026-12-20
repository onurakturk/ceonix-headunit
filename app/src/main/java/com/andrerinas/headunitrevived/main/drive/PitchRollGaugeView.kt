package com.andrerinas.headunitrevived.main.drive

import com.andrerinas.headunitrevived.utils.themeColor
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.andrerinas.headunitrevived.R
import com.andrerinas.headunitrevived.utils.Settings
import com.andrerinas.headunitrevived.utils.ThemeStyles
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The Drive screen's PITCH & ROLL inclinometer, after the design handoff in
 * `design-assets/Pitch & Roll göstergesi tasarımı/design_handoff_pitch_roll_card`: two segmented
 * arcs (pitch on the left, roll on the right) of 9 blocks of 5 deg each way that thicken outward
 * and fill from 0 - the G-FORCE page's language - with red past the warning threshold and a small
 * brake-orange marker outside the arc at each direction's maximum; a side-view car and a rear-view car
 * tilting against a dashed horizon; and the readouts in the bottom corners, each label carrying
 * that side's maxima.
 *
 * Everything is measured in the handoff's units - a 576 x 432 card with the gauge centred at
 * (288, 206) - and scaled by the view height, so the same drawing fits every screen. Angles follow
 * the handoff too: clockwise from 12 o'clock.
 *
 * The cars are Soft Depth's hatchbacks ([HatchbackPaths], 1.5.3, user's call: the same car on every
 * theme), and the title is a TextView in the top-left like every other card, since the top-right
 * holds the page dots.
 * Colours come from the theme tokens, so the light theme keeps working.
 *
 * Dumb: the card feeds eased values every frame.
 */
class PitchRollGaugeView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : View(context, attrs, defStyle) {

    /** Degrees, + nose up. */
    var pitch = 0f
        set(v) { field = v; invalidate() }

    /** Degrees, + right side down. */
    var roll = 0f
        set(v) { field = v; invalidate() }

    /** Per side: false until that side has a reading (pitch: one grade window travelled; roll: the
     *  mount learned). A side that is not ready is muted, level, unlit, with no number. */
    var pitchReady = false
        set(v) { field = v; invalidate() }

    var rollReady = false
        set(v) { field = v; invalidate() }

    // Highest tilt reached per direction, positive degrees; 0 hides the marker.
    var maxPitchUp = 0f; set(v) { field = v; invalidate() }
    var maxPitchDown = 0f; set(v) { field = v; invalidate() }
    var maxRollLeft = 0f; set(v) { field = v; invalidate() }
    var maxRollRight = 0f; set(v) { field = v; invalidate() }

    private val labelPitch = context.getString(R.string.drive_pitch)
    private val labelRoll = context.getString(R.string.drive_roll)
    private val maxLabel = context.getString(R.string.drive_max)
    private val noSignal = context.getString(R.string.ride_no_signal)

    // Read by PitchRollModern (the handoff styles' drawing).
    internal val pitchLabel get() = labelPitch
    internal val rollLabel get() = labelRoll
    internal val noSignalText get() = noSignal

    /** Handoff styles draw through [PitchRollModern]; Material keeps the code below, untouched. */
    private val uiStyle = ThemeStyles.gaugeStyle(context)
    private val modern: PitchRollModern? =
        if (uiStyle == Settings.UiStyle.MATERIAL) null else PitchRollModern(this, DriveStylePalette(context, uiStyle))

    // The MAX rows, rebuilt only when a rounded maximum changes.
    private var pitchMax: String? = null
    private var rollMax: String? = null
    private var cachedPitchUp = Int.MIN_VALUE; private var cachedPitchDown = Int.MIN_VALUE
    private var cachedRollLeft = Int.MIN_VALUE; private var cachedRollRight = Int.MIN_VALUE

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val lightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val tyrePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private val dirPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }

    private val block = RectF()

    private val largeScreen = resources.configuration.smallestScreenWidthDp >= LARGE_SCREEN_SW_DP

    /**
     * How far down to move the arcs and cars on a card taller than the drawing: half the spare
     * height, so they sit in the middle instead of hanging under the title (the readouts stay on
     * the bottom edge). Tablets only - on phones this is always 0, so nothing there can move.
     */
    internal fun tallCardShift(cardH: Float, drawingH: Float): Float =
        if (largeScreen) ((cardH - drawingH) / 2f).coerceAtLeast(0f) else 0f

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        modern?.let { it.draw(canvas, w, h); return }
        val u = min(h / CARD_H, w / CARD_W)
        val cx = w / 2f
        val cy = CENTER_Y * u + tallCardShift(h, CARD_H * u)

        val gold = context.themeColor(R.attr.cx_primary)
        val warn = context.themeColor(R.attr.cx_warn)
        val outline = context.themeColor(R.attr.cx_outline)
        val onSurface = context.themeColor(R.attr.cx_on_surface)
        val variant = context.themeColor(R.attr.cx_on_surface_variant)
        val cardBg = context.themeColor(R.attr.cx_surface_container)
        val brake = ContextCompat.getColor(context, R.color.tm_brake)

        val pc = pitch.coerceIn(-CLAMP, CLAMP)
        val rc = roll.coerceIn(-CLAMP, CLAMP)
        val pitchWarn = pitchReady && abs(pitch) >= PITCH_WARN
        val rollWarn = rollReady && abs(roll) >= ROLL_WARN

        // Segmented arcs, the G-FORCE page's language: 9 blocks of 5 deg each way, thickening
        // outward, filling from 0. Pitch is the left arc (270, nose up turns clockwise = up), roll
        // the right (90, right side down turns clockwise = down).
        val up = if (pitchReady) pc else 0f
        val rl = if (rollReady) rc else 0f
        for (i in 1..SEGMENTS) {
            val centre = 5f * i - 2.5f
            segment(canvas, cx, cy, 270f + centre, i, up >= centre, centre >= PITCH_WARN, gold, warn, onSurface, u)
            segment(canvas, cx, cy, 270f - centre, i, -up >= centre, centre >= PITCH_WARN, gold, warn, onSurface, u)
            segment(canvas, cx, cy, 90f + centre, i, rl >= centre, centre >= ROLL_WARN, gold, warn, onSurface, u)
            segment(canvas, cx, cy, 90f - centre, i, -rl >= centre, centre >= ROLL_WARN, gold, warn, onSurface, u)
        }

        // Zero markers at 9 and 3 o'clock.
        markPaint.color = onSurface
        markPaint.alpha = 230
        radial(canvas, cx, cy, 270f, 4f, 182f, 26f, u)
        radial(canvas, cx, cy, 90f, 4f, 182f, 26f, u)

        // Maxima, just outside the arc, in the brake orange every style uses for maxima.
        maxMark(canvas, cx, cy, 270f, maxPitchUp, 1f, brake, u)
        maxMark(canvas, cx, cy, 270f, maxPitchDown, -1f, brake, u)
        maxMark(canvas, cx, cy, 90f, maxRollRight, 1f, brake, u)
        maxMark(canvas, cx, cy, 90f, maxRollLeft, -1f, brake, u)

        // Flat ground, dashed, and the divider between the two halves.
        linePaint.color = outline
        linePaint.alpha = 90
        linePaint.strokeWidth = 2f * u
        linePaint.pathEffect = dash(u)
        canvas.drawLine(cx - 150f * u, cy, cx + 150f * u, cy, linePaint)
        linePaint.pathEffect = null
        linePaint.alpha = 60
        canvas.drawLine(cx, cy - 110f * u, cx, cy + 110f * u, linePaint)

        // Cars: Soft Depth's hatchbacks (HatchbackPaths), each muted until its own side has a reading.
        carPaints(pitchReady, gold, brake, cardBg)
        drawSideCar(canvas, cx - 78f * u, cy, if (pitchReady) pc else 0f, u)
        carPaints(rollReady, gold, brake, cardBg)
        drawRearCar(canvas, cx + 78f * u, cy, if (rollReady) rc else 0f, u)

        // Readouts: the value, then the label with this side's maxima beside it.
        val p = pitch.roundToInt()
        val rr = roll.roundToInt()
        val pitchText = if (!pitchReady) noSignal else (if (p > 0) "+" else "") + p + "°"
        val rollText = if (!rollReady) noSignal else abs(rr).toString() + "°"
        val side = 30f * u
        val maxRow = w * 0.47f - side
        val muted = withAlpha(variant, 170)
        readout(canvas, side, h - 20f * u, false, pitchText, labelPitch, pitchMaxText(),
            if (pitchWarn) warn else onSurface, gold, muted, maxRow, u)
        readout(canvas, w - side, h - 20f * u, true, rollText, labelRoll, rollMaxText(),
            if (rollWarn) warn else onSurface, gold, muted, maxRow, u)
    }

    /**
     * One radial block at [deg] (clockwise from 12): 11 wide along the arc, outer edge at 180,
     * 8 + (i-1)*2 thick. Lit blocks go from soft to full gold outward, red past the threshold;
     * unlit ones stay faintly visible as the scale.
     */
    private fun segment(
        canvas: Canvas, cx: Float, cy: Float, deg: Float, i: Int, lit: Boolean, beyondWarn: Boolean,
        gold: Int, warn: Int, onSurface: Int, u: Float
    ) {
        when {
            !lit -> { markPaint.color = onSurface; markPaint.alpha = 18 }
            beyondWarn -> { markPaint.color = warn; markPaint.alpha = 255 }
            else -> {
                markPaint.color = gold
                markPaint.alpha = ((0.4f + 0.067f * i).coerceAtMost(1f) * 255f).roundToInt()
            }
        }
        radial(canvas, cx, cy, deg, 11f, 180f, 8f + (i - 1) * 2f, u)
    }

    /** The maximum for one direction ([sign] picks which side of [base]); hidden below half a degree. */
    private fun maxMark(
        canvas: Canvas, cx: Float, cy: Float, base: Float, max: Float, sign: Float, brake: Int, u: Float
    ) {
        if (max < 0.5f) return
        markPaint.color = brake
        markPaint.alpha = 255
        radial(canvas, cx, cy, base + sign * max.coerceAtMost(CLAMP), 4f, 196f, 12f, u)
    }

    /** A rounded block across the radius at [deg]: [width] wide, from [outer] inward by [length]. */
    private fun radial(canvas: Canvas, cx: Float, cy: Float, deg: Float, width: Float, outer: Float, length: Float, u: Float) {
        canvas.save()
        canvas.rotate(deg, cx, cy)
        block.set(cx - width / 2f * u, cy - outer * u, cx + width / 2f * u, cy - (outer - length) * u)
        canvas.drawRoundRect(block, 2f * u, 2f * u, markPaint)
        canvas.restore()
    }

    internal fun pitchMaxText(): String {
        val a = maxPitchUp.roundToInt(); val b = maxPitchDown.roundToInt()
        if (a != cachedPitchUp || b != cachedPitchDown || pitchMax == null) {
            cachedPitchUp = a; cachedPitchDown = b
            pitchMax = "$maxLabel ↑$a° ↓$b°"
        }
        return pitchMax!!
    }

    internal fun rollMaxText(): String {
        val a = maxRollLeft.roundToInt(); val b = maxRollRight.roundToInt()
        if (a != cachedRollLeft || b != cachedRollRight || rollMax == null) {
            cachedRollLeft = a; cachedRollRight = b
            rollMax = "$maxLabel ←$a° →$b°"
        }
        return rollMax!!
    }

    private fun withAlpha(c: Int, a: Int) =
        android.graphics.Color.argb(a, android.graphics.Color.red(c), android.graphics.Color.green(c), android.graphics.Color.blue(c))

    /**
     * Soft Depth's car colours: a solid grey body (sd_tick), dark tyres, and the window, plate and
     * the ring around each wheel cut out in the card's own colour. Gold headlight, brake-orange tail
     * lights. A side that is not ready yet is faded.
     */
    private fun carPaints(ready: Boolean, gold: Int, brake: Int, cardBg: Int) {
        val a = if (ready) 255 else 110
        bodyPaint.color = ContextCompat.getColor(context, R.color.sd_tick); bodyPaint.alpha = a
        tyrePaint.color = ContextCompat.getColor(context, R.color.sd_car_wheel); tyrePaint.alpha = a
        cutPaint.color = cardBg
        ringPaint.color = cardBg
        goldCol = withAlpha(gold, a)
        brakeCol = withAlpha(brake, a)
        lightPaint.color = goldCol
    }

    // The car's light colours for the side being drawn, alpha already applied by [carPaints].
    private var goldCol = 0
    private var brakeCol = 0

    /**
     * Soft Depth's hatchback in profile, nose left, rotated about its own pivot. The figure is in the
     * handoff's 400 x 200 stage units, so it is scaled by [CAR_SCALE] to match this card's units.
     */
    private fun drawSideCar(canvas: Canvas, x: Float, y: Float, deg: Float, u: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(deg)           // clockwise: the car faces left, so nose up is clockwise
        canvas.scale(CAR_SCALE * u, CAR_SCALE * u)
        canvas.translate(HatchbackPaths.SIDE_CX, -HatchbackPaths.CY)
        canvas.scale(-1f, 1f)        // the figure is drawn nose right; mirror it to face left
        canvas.drawPath(HatchbackPaths.sideBody, bodyPaint)
        canvas.drawPath(HatchbackPaths.sideWindows, cutPaint)
        block.set(164f, 96.5f, 173f, 99.5f); canvas.drawRoundRect(block, 1.5f, 1.5f, lightPaint)   // headlight
        lightPaint.color = brakeCol
        block.set(59f, 91f, 62f, 99f); canvas.drawRoundRect(block, 1.5f, 1.5f, lightPaint)         // taillight
        lightPaint.color = goldCol
        ringPaint.strokeWidth = 3f
        for (wx in SIDE_WHEELS) {
            canvas.drawCircle(wx, 110f, 9.5f, tyrePaint)
            canvas.drawCircle(wx, 110f, 9.5f, ringPaint)
        }
        canvas.restore()
    }

    /** Soft Depth's hatchback from behind: tyres, body, rear screen, brake-orange light bar, plate. */
    private fun drawRearCar(canvas: Canvas, x: Float, y: Float, deg: Float, u: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(deg)           // clockwise: right side down
        canvas.scale(CAR_SCALE * u, CAR_SCALE * u)
        canvas.translate(-HatchbackPaths.REAR_CX, -HatchbackPaths.CY)
        block.set(246f, 110f, 259f, 120f); canvas.drawRoundRect(block, 2.5f, 2.5f, tyrePaint)
        block.set(311f, 110f, 324f, 120f); canvas.drawRoundRect(block, 2.5f, 2.5f, tyrePaint)
        canvas.drawPath(HatchbackPaths.rearBody, bodyPaint)
        canvas.drawPath(HatchbackPaths.rearWindow, cutPaint)
        lightPaint.color = brakeCol
        block.set(246f, 96f, 324f, 99f); canvas.drawRoundRect(block, 1.5f, 1.5f, lightPaint)       // light bar
        lightPaint.color = goldCol
        block.set(275f, 103f, 295f, 110f); canvas.drawRoundRect(block, 1.5f, 1.5f, cutPaint)       // plate
        canvas.restore()
    }

    /**
     * Value over a label row, anchored at a bottom corner. The row is "LABEL MAX ..." on the left
     * and mirrored ("MAX ... LABEL") on the right, and shrinks as a whole when a translation is too
     * long for its half of the card.
     */
    private fun readout(
        canvas: Canvas, x: Float, bottom: Float, alignRight: Boolean,
        value: String, label: String, dir: String,
        valueCol: Int, labelCol: Int, dirCol: Int, maxRow: Float, u: Float
    ) {
        labelPaint.textSize = 22f * u
        labelPaint.letterSpacing = 3f / 22f
        dirPaint.textSize = 15f * u
        dirPaint.letterSpacing = 1f / 15f
        val gap = 10f * u
        val dirW = if (dir.isEmpty()) 0f else dirPaint.measureText(dir) + gap
        val rowW = labelPaint.measureText(label) + dirW
        if (rowW > maxRow && maxRow > 0f) {
            val k = maxRow / rowW
            labelPaint.textSize *= k
            dirPaint.textSize *= k
        }
        val labelW = labelPaint.measureText(label)
        val dirTextW = if (dir.isEmpty()) 0f else dirPaint.measureText(dir)
        val g = if (dir.isEmpty()) 0f else gap * (labelPaint.textSize / (22f * u))

        val rowBaseline = bottom - labelPaint.descent()
        labelPaint.color = labelCol
        dirPaint.color = dirCol
        if (!alignRight) {
            canvas.drawText(label, x, rowBaseline, labelPaint)
            if (dir.isNotEmpty()) canvas.drawText(dir, x + labelW + g, rowBaseline, dirPaint)
        } else {
            canvas.drawText(label, x - labelW, rowBaseline, labelPaint)
            if (dir.isNotEmpty()) canvas.drawText(dir, x - labelW - g - dirTextW, rowBaseline, dirPaint)
        }

        valuePaint.textSize = 52f * u
        valuePaint.color = valueCol
        val valueBaseline = rowBaseline + labelPaint.ascent() - 6f * u - valuePaint.descent()
        val vx = if (alignRight) x - valuePaint.measureText(value) else x
        canvas.drawText(value, vx, valueBaseline, valuePaint)
    }

    private var dashFor = -1f
    private var dashEffect: DashPathEffect? = null
    private fun dash(u: Float): DashPathEffect {
        if (u != dashFor || dashEffect == null) {
            dashFor = u
            dashEffect = DashPathEffect(floatArrayOf(8f * u, 6f * u), 0f)
        }
        return dashEffect!!
    }

    companion object {
        // The handoff's card, in its own pixels.
        private const val CARD_W = 576f
        private const val CARD_H = 432f
        private const val CENTER_Y = 206f
        /** Android's own tablet line; the Nexus 7 is exactly 600, the phones are under 400. */
        private const val LARGE_SCREEN_SW_DP = 600

        private const val CLAMP = 45f

        /** Fixed for now (user decision); the handoff suggests making them settings later. */
        private const val PITCH_WARN = 15f
        private const val ROLL_WARN = 20f

        /** Blocks per direction, 5 deg each, to the 45 deg clamp. */
        private const val SEGMENTS = 9
        /** Soft Depth's wheel centres along the figure (stage units). */
        private val SIDE_WHEELS = floatArrayOf(82f, 151f)

        /**
         * Stage units (HatchbackPaths, 400 x 200) to this card's units (576 x 432): keeps the cars
         * the size the old Material silhouettes were, clear of the arcs and the divider.
         */
        private const val CAR_SCALE = 1.1f
    }
}
