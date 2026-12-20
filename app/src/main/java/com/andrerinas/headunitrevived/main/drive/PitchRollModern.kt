package com.andrerinas.headunitrevived.main.drive

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.PathParser
import com.andrerinas.headunitrevived.utils.Settings
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The Pitch & Roll page under the handoff styles ("Drive Pitch & Roll", 1a-1c / 2a-2c).
 *
 * Geometry is the handoff's 400 x 200 drawing, split by a centre divider with a dashed horizon at
 * y = 100. Left half: pitch around (115, 100) - the hatchback in profile, nose LEFT, rotated by
 * pitch, and a gold marker on the left arc that reaches the arc end at +-45 (it moves with the nose). Right half: roll
 * around (285, 100) - the hatchback from behind, rotated by roll, marker on the right arc, same +-45 full scale.
 * Arc ticks every 10 degrees of arc, majors at 0 / +-30 / +-60. Recorded maxima are short
 * brake-orange ticks; the rear light bar uses the same orange. The figures are the handoff's own
 * paths (assets/car_side_hatchback.svg, car_rear_hatchback.svg).
 *
 * The drawing sits under the card title (48 units down) and the readouts are anchored to the card's
 * bottom edge, all scaled from the handoff's ~452 x 332 card.
 */
internal class PitchRollModern(private val view: PitchRollGaugeView, private val p: DriveStylePalette) {

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val value = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = p.valueFont }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = p.labelFont }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = p.labelFont }
    private val dash = DashPathEffect(floatArrayOf(4f, 6f), 0f)
    private val rect = RectF()

    private val sideBody: Path get() = HatchbackPaths.sideBody
    private val sideWindows: Path get() = HatchbackPaths.sideWindows
    private val rearBody: Path get() = HatchbackPaths.rearBody
    private val rearWindow: Path get() = HatchbackPaths.rearWindow

    fun draw(canvas: Canvas, w: Float, h: Float) {
        val u = min(w / CARD_W, h / CARD_H)
        if (u <= 0f) return
        val left = (w - 400f * u) / 2f
        val top = 48f * u + view.tallCardShift(h, CARD_H * u)

        canvas.save()
        canvas.translate(left, top)
        canvas.scale(u, u)
        drawStage(canvas)
        canvas.restore()

        drawReadouts(canvas, w, h, u)
    }

    private fun drawStage(canvas: Canvas) {
        // Divider and dashed horizon
        line.pathEffect = null
        line.strokeWidth = 1f
        line.color = p.divider
        canvas.drawLine(200f, 20f, 200f, 180f, line)
        line.color = p.tick
        line.pathEffect = dash
        canvas.drawLine(30f, 100f, 370f, 100f, line)
        line.pathEffect = null

        // Arc ticks
        line.color = p.tick
        line.strokeWidth = p.tickWidth
        for (a in -60..60 step 10) {
            val major = a % 30 == 0
            tick(canvas, PITCH_CX, 180f, a.toFloat(), 90f, if (major) 12f else 6f)
            tick(canvas, ROLL_CX, 0f, a.toFloat(), 90f, if (major) 12f else 6f)
        }

        // Recorded maxima (brake orange)
        line.color = p.brake
        line.strokeWidth = 2f
        if (view.maxPitchUp > 0f) tick(canvas, PITCH_CX, 180f, arc(view.maxPitchUp), 101f, 12f)
        if (view.maxPitchDown > 0f) tick(canvas, PITCH_CX, 180f, -arc(view.maxPitchDown), 101f, 12f)
        if (view.maxRollRight > 0f) tick(canvas, ROLL_CX, 0f, arc(view.maxRollRight), 101f, 12f)
        if (view.maxRollLeft > 0f) tick(canvas, ROLL_CX, 0f, -arc(view.maxRollLeft), 101f, 12f)

        // Live markers (gold)
        line.color = p.gold
        line.strokeWidth = 3f
        if (view.pitchReady) tick(canvas, PITCH_CX, 180f, arc(view.pitch), 103f, 22f)
        if (view.rollReady) tick(canvas, ROLL_CX, 0f, arc(view.roll), 103f, 22f)

        // Cars
        canvas.save()
        canvas.rotate(if (view.pitchReady) view.pitch.coerceIn(-CLAMP, CLAMP) else 0f, PITCH_CX, CY)
        canvas.translate(230f, 0f)
        canvas.scale(-1f, 1f)
        drawSideCar(canvas)
        canvas.restore()

        canvas.save()
        canvas.rotate(if (view.rollReady) view.roll.coerceIn(-CLAMP, CLAMP) else 0f, ROLL_CX, CY)
        drawRearCar(canvas)
        canvas.restore()
    }

    /**
     * Arc angle for a tilt. The handoff drew the marker at twice the tilt, which put full scale at
     * +-30; every style shares Material's +-[FULL_SCALE] (project rule, 1.3.34), so the tilt is
     * stretched over the drawn +-60 arc and pinned at its ends past full scale.
     */
    private fun arc(deg: Float) = (deg * (ARC_END / FULL_SCALE)).coerceIn(-ARC_END, ARC_END)

    /**
     * A radial tick on an arc. [baseDeg] 180 = the left arc (pitch), 0 = the right arc (roll); the
     * tick runs inward from [outer] by [len], rotated by [rot] (SVG sense: positive is clockwise,
     * which on the left arc moves the tick up and on the right arc moves it down).
     */
    private fun tick(canvas: Canvas, cx: Float, baseDeg: Float, rot: Float, outer: Float, len: Float) {
        val dir = if (baseDeg == 180f) -1f else 1f
        canvas.save()
        canvas.rotate(rot, cx, CY)
        canvas.drawLine(cx + dir * outer, CY, cx + dir * (outer - len), CY, line)
        canvas.restore()
    }

    private fun drawSideCar(canvas: Canvas) {
        fill.color = p.bodyFill
        canvas.drawPath(sideBody, fill)
        if (p.bodyStroke != 0) {
            line.color = p.bodyStroke; line.strokeWidth = p.bodyStrokeWidth; line.strokeJoin = Paint.Join.ROUND
            canvas.drawPath(sideBody, line)
        }
        fill.color = p.window
        canvas.drawPath(sideWindows, fill)
        fill.color = p.gold
        rect.set(164f, 96.5f, 173f, 99.5f); canvas.drawRoundRect(rect, 1.5f, 1.5f, fill)      // headlight
        fill.color = p.brake
        rect.set(59f, 91f, 62f, 99f); canvas.drawRoundRect(rect, 1.5f, 1.5f, fill)            // taillight
        wheel(canvas, 82f); wheel(canvas, 151f)
    }

    private fun wheel(canvas: Canvas, x: Float) {
        fill.color = p.wheelFill
        canvas.drawCircle(x, 110f, 9.5f, fill)
        line.color = p.wheelStroke; line.strokeWidth = p.wheelStrokeWidth
        canvas.drawCircle(x, 110f, 9.5f, line)
    }

    private fun drawRearCar(canvas: Canvas) {
        fill.color = p.tyre
        rect.set(246f, 110f, 259f, 120f); canvas.drawRoundRect(rect, 2.5f, 2.5f, fill)
        rect.set(311f, 110f, 324f, 120f); canvas.drawRoundRect(rect, 2.5f, 2.5f, fill)
        fill.color = p.bodyFill
        canvas.drawPath(rearBody, fill)
        if (p.bodyStroke != 0) {
            line.color = p.bodyStroke; line.strokeWidth = p.bodyStrokeWidth; line.strokeJoin = Paint.Join.ROUND
            canvas.drawPath(rearBody, line)
        }
        fill.color = p.window
        canvas.drawPath(rearWindow, fill)
        fill.color = p.brake
        rect.set(246f, 96f, 324f, 99f); canvas.drawRoundRect(rect, 1.5f, 1.5f, fill)          // light bar
        fill.color = p.window
        rect.set(275f, 103f, 295f, 110f); canvas.drawRoundRect(rect, 1.5f, 1.5f, fill)        // plate
    }

    private fun drawReadouts(canvas: Canvas, w: Float, h: Float, u: Float) {
        val pad = 26f * u
        val bottom = h - 20f * u
        val sd = p.style == Settings.UiStyle.SOFT_DEPTH
        val mono = p.monoLabels
        value.textSize = (if (sd) 48f else 44f) * u
        value.letterSpacing = if (mono) -0.05f else if (sd) 0f else -0.03f
        val density = view.resources.displayMetrics.density
        label.textSize = max((if (sd) 16f else 13f) * u, MIN_LABEL_DP * density)
        label.letterSpacing = if (mono) 0f else if (sd) 0.16f else 0.24f
        small.textSize = max((if (sd) 12f else 11f) * u, MIN_SMALL_DP * density)
        small.letterSpacing = if (mono) 0f else if (sd) 0.1f else 0.2f

        val pitchVal = if (view.pitchReady) "${view.pitch.roundToInt()}°" else view.noSignalText
        val rollVal = if (view.rollReady) "${view.roll.roundToInt()}°" else view.noSignalText
        val gap = 10f * u
        val pm = view.pitchMaxText()
        val rm = view.rollMaxText()
        // Both halves share one row: shrink the labels together if they would meet in the middle.
        val need = label.measureText(view.pitchLabel) + small.measureText(pm) +
            label.measureText(view.rollLabel) + small.measureText(rm) + 3f * gap
        val room = w - 2f * pad
        if (need > room && need > 0f) { val k = room / need; label.textSize *= k; small.textSize *= k }
        val rowBase = bottom - label.descent()
        val valueBase = rowBase + label.ascent() - 6f * u - value.descent()

        // Left: value / PITCH  MAX ...
        value.color = p.text
        canvas.drawText(pitchVal, pad, valueBase, value)
        label.color = p.goldText
        canvas.drawText(view.pitchLabel, pad, rowBase, label)
        small.color = p.muted
        canvas.drawText(pm, pad + label.measureText(view.pitchLabel) + gap, rowBase, small)

        // Right: value / MAX ...  ROLL (mirrored)
        val rx = w - pad
        canvas.drawText(rollVal, rx - value.measureText(rollVal), valueBase, value)
        val rollW = label.measureText(view.rollLabel)
        label.color = p.goldText
        canvas.drawText(view.rollLabel, rx - rollW, rowBase, label)
        canvas.drawText(rm, rx - rollW - gap - small.measureText(rm), rowBase, small)
    }

    companion object {
        private const val CARD_W = 452f
        private const val CARD_H = 332f
        private const val PITCH_CX = 115f
        private const val ROLL_CX = 285f
        private const val CY = 100f
        private const val CLAMP = 45f
        /** Labels scale with the card but never below these, so they stay readable on short screens. */
        private const val MIN_LABEL_DP = 9f
        private const val MIN_SMALL_DP = 8.5f
        /** Full-scale tilt, the same in every style (Material's nine 5-degree blocks). */
        private const val FULL_SCALE = 45f
        /** Where the drawn arcs end, in arc degrees either side of the horizon. */
        private const val ARC_END = 60f
    }
}

/**
 * The hatchback figures from the handoff (assets/car_side_hatchback.svg, car_rear_hatchback.svg), in
 * the handoff's 400 x 200 stage units: the side view around (115, 100) as drawn before its mirror,
 * the rear view around (285, 100). Shared by every style's Pitch & Roll page - Material included,
 * since 1.5.3 - so the car is the same on every theme. Never mutated, so one instance is enough.
 */
internal object HatchbackPaths {
    val sideBody: Path = PathParser.createPathFromPathData(
        "M60 107 L60 93 Q60 90 61.5 88 L66 80 Q68 77 73 77 L118 77 Q125 77 131 81 L146 91 L167 94 " +
            "Q175 95.5 175 101 L175 106 Q175 110 171 110 L63 110 Q60 110 60 107 Z")
    val sideWindows: Path = PathParser.createPathFromPathData(
        "M66.5 89 L70 82.5 Q71 80.5 74 80.5 L98 80.5 L98 89 Z M101 80.5 L117 80.5 Q123 80.5 128 83.5 L137.5 89 L101 89 Z")
    val rearBody: Path = PathParser.createPathFromPathData(
        "M241 111 L241 98 Q241 93 246 92 L258 90 L262 76 Q263.5 72 268 72 L302 72 Q306.5 72 308 76 " +
            "L312 90 L324 92 Q329 93 329 98 L329 111 Q329 115 325 115 L245 115 Q241 115 241 111 Z")
    val rearWindow: Path = PathParser.createPathFromPathData(
        "M264.5 88 L267 77.5 Q267.6 75.5 270 75.5 L300 75.5 Q302.4 75.5 303 77.5 L305.5 88 Z")

    /** Pivots the figures rotate about, in the same stage units. */
    const val SIDE_CX = 115f
    const val REAR_CX = 285f
    const val CY = 100f
}
