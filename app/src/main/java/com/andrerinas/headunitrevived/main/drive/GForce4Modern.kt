package com.andrerinas.headunitrevived.main.drive

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import com.andrerinas.headunitrevived.utils.Settings
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The G-FORCE page under the handoff styles ("Drive G-Force", 1a-1c / 2a-2c): a 220 x 220 diagram
 * with BRK on top, ACC below, L / R either side, and to its right the combined g plus the four maxima.
 *  - Hairline: full-scale and half-scale rings (half dashed), a crosshair, a gold line from the centre
 *    to a gold dot.
 *  - Soft Depth: a capsule cross; each axis fills from the centre, braking (up) in brake orange.
 *  - Instrument: four arms of 10 segments, braking arm orange, the rest gold.
 * The scale is the app's own Drive full scale ([fullG], 0.5 g since 1.3.13), not the handoff's 1.0 g:
 * a car rarely exceeds half a g, and at 1.0 g the diagram barely moved. Arm sense is the view's: +
 * longitudinal is acceleration (down), + lateral lights the right arm (the felt force).
 */
internal class GForce4Modern(private val view: GForce4GaugeView, private val p: DriveStylePalette) {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val arm = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = p.labelFont; textAlign = Paint.Align.CENTER }
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = p.valueFont }
    private val unit = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = p.labelFont }
    private val cellV = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = p.valueFont }
    private val cellL = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = p.labelFont }
    private val rect = RectF()
    private val dash = DashPathEffect(floatArrayOf(3f, 5f), 0f)

    /** Labels scale with the card but never below this, so they stay readable on short screens. */
    private val minLabel = MIN_LABEL_DP * view.resources.displayMetrics.density

    private val centi = IntArray(5) { Int.MIN_VALUE }
    private val texts = arrayOfNulls<String>(5)

    fun draw(canvas: Canvas, w: Float, h: Float) {
        val u = min(w / CARD_W, h / CARD_H)
        if (u <= 0f) return
        val pad = 26f * u
        val top = 58f * u
        val avail = h - top - 18f * u
        val size = min(210f * u, avail)
        val dy = top + (avail - size) / 2f

        canvas.save()
        canvas.translate(pad, dy)
        canvas.scale(size / 220f, size / 220f)
        when (p.style) {
            Settings.UiStyle.SOFT_DEPTH -> drawCapsules(canvas)
            Settings.UiStyle.INSTRUMENT -> drawSegments(canvas)
            else -> drawRings(canvas)
        }
        drawArmLabels(canvas, size / 220f)
        canvas.restore()

        drawStats(canvas, pad + size + 22f * u, w - pad, top, h - 18f * u, u)
    }

    private fun gx() = (view.latArm / view.fullG).coerceIn(-1f, 1f)
    private fun gy() = (view.longG / view.fullG).coerceIn(-1f, 1f)

    private fun drawRings(canvas: Canvas) {
        line.pathEffect = null
        line.color = p.track; line.strokeWidth = 1.5f
        canvas.drawCircle(110f, 110f, 88f, line)
        line.color = p.tick; line.strokeWidth = 1f; line.pathEffect = dash
        canvas.drawCircle(110f, 110f, 44f, line)
        line.pathEffect = null
        line.color = p.track
        canvas.drawLine(110f, 22f, 110f, 198f, line)
        canvas.drawLine(22f, 110f, 198f, 110f, line)
        maxTicks(canvas, 6f, 2f)
        // The point stays on the 1.0 ring (= full scale); past it the dot turns the warning colour,
        // like the Material gauge's red last segment.
        val rx = view.latArm / view.fullG; val ry = view.longG / view.fullG
        val mag = hypot(rx, ry)
        val k = if (mag > 1f) 1f / mag else 1f
        val x = 110f + rx * k * 88f; val y = 110f + ry * k * 88f
        line.color = p.gold; line.strokeWidth = 2f
        canvas.drawLine(110f, 110f, x, y, line)
        fill.color = p.muted
        canvas.drawCircle(110f, 110f, 3f, fill)
        fill.color = p.card
        canvas.drawCircle(x, y, 12f, fill)
        fill.color = if (mag > 1f) p.warn else p.gold
        canvas.drawCircle(x, y, 8f, fill)
    }

    private fun drawCapsules(canvas: Canvas) {
        line.pathEffect = null
        line.color = p.track; line.strokeWidth = 2f
        canvas.drawCircle(110f, 110f, 88f, line)
        fill.color = p.track
        rect.set(97f, 22f, 123f, 198f); canvas.drawRoundRect(rect, 13f, 13f, fill)
        rect.set(22f, 97f, 198f, 123f); canvas.drawRoundRect(rect, 13f, 13f, fill)
        val gy = gy() * 88f; val gx = gx() * 88f
        if (abs(gy) > 0.5f) {
            fill.color = if (gy < 0f) p.brake else p.goldFill
            if (gy > 0f) rect.set(101f, 110f, 119f, 110f + gy) else rect.set(101f, 110f + gy, 119f, 110f)
            canvas.drawRoundRect(rect, 9f, 9f, fill)
        }
        if (abs(gx) > 0.5f) {
            fill.color = p.goldFill
            if (gx > 0f) rect.set(110f, 101f, 110f + gx, 119f) else rect.set(110f + gx, 101f, 110f, 119f)
            canvas.drawRoundRect(rect, 9f, 9f, fill)
        }
        maxTicks(canvas, 11f, 3f)
        fill.color = p.text
        canvas.drawCircle(110f, 110f, 5f, fill)
    }

    private fun drawSegments(canvas: Canvas) {
        line.color = p.track; line.strokeWidth = 1f; line.pathEffect = dash
        canvas.drawCircle(110f, 110f, 87f, line)
        line.pathEffect = null
        // The handoff draws this diagram in a 210 box (centre 105); shift it onto this view's 220 box
        // (centre 110) so the arms meet the centre square and the ring.
        canvas.save()
        canvas.translate(5f, 5f)
        val gy = gy(); val gx = gx()
        // Segment i (1 = next to the centre) lights at i/10 of full scale, less half a step.
        val step = (82f - 6f) / 9f
        for (i in 1..10) {
            val off = (i - 1) * step
            // up (brake)
            fill.color = if (gy < 0f && -gy >= i / 10f - 0.05f) p.brake else p.segmentOff
            rect.set(98f, 96f - off - 6f, 112f, 96f - off); canvas.drawRoundRect(rect, 1f, 1f, fill)
            // down (accel)
            fill.color = if (gy > 0f && gy >= i / 10f - 0.05f) p.goldFill else p.segmentOff
            rect.set(98f, 114f + off, 112f, 114f + off + 6f); canvas.drawRoundRect(rect, 1f, 1f, fill)
            // left
            fill.color = if (gx < 0f && -gx >= i / 10f - 0.05f) p.goldFill else p.segmentOff
            rect.set(96f - off - 6f, 98f, 96f - off, 112f); canvas.drawRoundRect(rect, 1f, 1f, fill)
            // right
            fill.color = if (gx > 0f && gx >= i / 10f - 0.05f) p.goldFill else p.segmentOff
            rect.set(114f + off, 98f, 114f + off + 6f, 112f); canvas.drawRoundRect(rect, 1f, 1f, fill)
        }
        // Peak hold: the segment at each recorded maximum gets a brake-orange outline, lit or not.
        line.color = p.brake; line.strokeWidth = 1.5f
        fun k(v: Float) = Math.round(v / view.fullG * 10f).coerceAtMost(10)
        k(view.maxBrake).let { if (it >= 1) { val off = (it - 1) * step; rect.set(98f, 96f - off - 6f, 112f, 96f - off); canvas.drawRoundRect(rect, 1f, 1f, line) } }
        k(view.maxAcc).let { if (it >= 1) { val off = (it - 1) * step; rect.set(98f, 114f + off, 112f, 114f + off + 6f); canvas.drawRoundRect(rect, 1f, 1f, line) } }
        k(view.maxLeftArm).let { if (it >= 1) { val off = (it - 1) * step; rect.set(96f - off - 6f, 98f, 96f - off, 112f); canvas.drawRoundRect(rect, 1f, 1f, line) } }
        k(view.maxRightArm).let { if (it >= 1) { val off = (it - 1) * step; rect.set(114f + off, 98f, 114f + off + 6f, 112f); canvas.drawRoundRect(rect, 1f, 1f, line) } }
        canvas.restore()
        fill.color = p.text
        rect.set(106f, 106f, 114f, 114f); canvas.drawRoundRect(rect, 1f, 1f, fill)
    }

    /**
     * Recorded maxima on the ring and capsule styles: brake-orange ticks across each arm, [half] long
     * either side of the axis, pinned to the 1.0 ring past full scale. Brake is up, the right arm is
     * [GForce4GaugeView.maxRightArm] - the same directions the live reading uses.
     */
    private fun maxTicks(canvas: Canvas, half: Float, width: Float) {
        line.pathEffect = null
        line.color = p.brake; line.strokeWidth = width
        fun d(v: Float) = (v / view.fullG).coerceAtMost(1f) * 88f
        if (view.maxBrake > 0f) { val y = 110f - d(view.maxBrake); canvas.drawLine(110f - half, y, 110f + half, y, line) }
        if (view.maxAcc > 0f) { val y = 110f + d(view.maxAcc); canvas.drawLine(110f - half, y, 110f + half, y, line) }
        if (view.maxLeftArm > 0f) { val x = 110f - d(view.maxLeftArm); canvas.drawLine(x, 110f - half, x, 110f + half, line) }
        if (view.maxRightArm > 0f) { val x = 110f + d(view.maxRightArm); canvas.drawLine(x, 110f - half, x, 110f + half, line) }
    }

    private fun drawArmLabels(canvas: Canvas, unitPx: Float) {
        arm.color = p.muted
        // This runs in the diagram's 220-unit space; [unitPx] turns the legibility floor into units.
        val base = max(if (p.monoLabels) 10f else 11f, minLabel / unitPx)
        arm.textSize = fitted(view.armBrakeText, base, ARM_TOP_W)
        canvas.drawText(view.armBrakeText, 110f, 12f, arm)
        arm.textSize = fitted(view.armAccText, base, ARM_TOP_W)
        canvas.drawText(view.armAccText, 110f, 218f, arm)
        arm.textSize = fitted(view.armLeftText, base, ARM_SIDE_W)
        canvas.drawText(view.armLeftText, 6f, 110f + arm.textSize * 0.36f, arm)
        arm.textSize = fitted(view.armRightText, base, ARM_SIDE_W)
        canvas.drawText(view.armRightText, 214f, 110f + arm.textSize * 0.36f, arm)
    }

    /** [base], or less if [s] would be wider than [maxW] at that size. */
    private fun fitted(s: String, base: Float, maxW: Float): Float {
        arm.textSize = base
        val tw = arm.measureText(s)
        return if (tw > maxW && tw > 0f) base * maxW / tw else base
    }

    private fun text(slot: Int, g: Float): String {
        val c = (g * 100f).roundToInt().coerceAtLeast(0)
        if (c != centi[slot] || texts[slot] == null) {
            centi[slot] = c
            texts[slot] = String.format(Locale.US, "%d.%02d", c / 100, c % 100)
        }
        return texts[slot]!!
    }

    private fun drawStats(canvas: Canvas, x0: Float, x1: Float, top: Float, bottom: Float, u: Float) {
        val wCol = x1 - x0
        if (wCol <= 0f) return
        val total = text(0, hypot(view.longG, view.latArm))
        val values = floatArrayOf(view.maxBrake, view.maxAcc, view.maxLeftArm, view.maxRightArm)
        val labels = view.cellLabelTexts
        val sd = p.style == Settings.UiStyle.SOFT_DEPTH
        val inst = p.style == Settings.UiStyle.INSTRUMENT

        big.textSize = (if (sd) 64f else 56f) * u
        big.letterSpacing = if (inst) -0.04f else if (sd) 0f else -0.03f
        unit.textSize = (if (sd) 22f else 20f) * u
        val tw = big.measureText(total) + 6f * u + unit.measureText(view.unitText)
        if (tw > wCol) { val k = wCol / tw; big.textSize *= k; unit.textSize *= k }

        val lab10 = max(10f * u, minLabel)
        val lab11 = max(11f * u, minLabel)

        // Block heights, then centre the whole column vertically.
        val totalLabelH = if (inst) max(12f * u, lab10 * 1.2f) else 0f
        val bigH = big.textSize
        val gridH = if (inst) 4f * 34f * u else if (sd) 2f * 52f * u + 8f * u else 2f * 46f * u + 12f * u + 14f * u
        val blockH = totalLabelH + bigH + 16f * u + gridH
        var y = top + ((bottom - top) - blockH) / 2f

        if (inst) {
            cellL.letterSpacing = 0f; cellL.color = p.muted
            fitLabel(view.totalLabelText, wCol, lab10)
            canvas.drawText(view.totalLabelText, x0, y + lab10, cellL)
            y += totalLabelH
        }
        big.color = p.text
        val bigBase = y + bigH * 0.86f
        canvas.drawText(total, x0, bigBase, big)
        unit.color = p.goldText
        canvas.drawText(view.unitText, x0 + big.measureText(total) + 6f * u, bigBase, unit)
        y += bigH + 16f * u

        when {
            inst -> {
                cellV.textSize = max(16f * u, minLabel * 1.3f)
                for (i in 0 until 4) {
                    line.color = p.divider; line.strokeWidth = 1f
                    canvas.drawLine(x0, y, x1, y, line)
                    val base = y + 22f * u
                    cellV.color = p.text
                    val v = text(i + 1, values[i])
                    cellL.color = p.muted
                    fitLabel(labels[i], wCol - cellV.measureText(v) - 6f * u, lab10)
                    canvas.drawText(labels[i], x0, base, cellL)
                    canvas.drawText(v, x1 - cellV.measureText(v), base, cellV)
                    y += 34f * u
                }
            }
            sd -> {
                val gap = 8f * u
                val cw = (wCol - gap) / 2f; val ch = 52f * u
                cellV.textSize = 24f * u; cellL.letterSpacing = 0.04f
                for (i in 0 until 4) {
                    val cx = x0 + (i % 2) * (cw + gap); val cy = y + (i / 2) * (ch + gap)
                    fill.color = p.inner
                    rect.set(cx, cy, cx + cw, cy + ch); canvas.drawRoundRect(rect, 14f * u, 14f * u, fill)
                    cellV.color = p.text
                    canvas.drawText(text(i + 1, values[i]), cx + 8f * u, cy + 28f * u, cellV)
                    cellL.color = p.muted
                    fitLabel(labels[i], cw - 12f * u, lab11)
                    canvas.drawText(labels[i], cx + 8f * u, cy + 44f * u, cellL)
                }
            }
            else -> {
                line.color = p.divider; line.strokeWidth = 1f
                canvas.drawLine(x0, y, x1, y, line)
                y += 14f * u
                val cw = (wCol - 14f * u) / 2f
                cellV.textSize = 22f * u; cellL.letterSpacing = 0.2f
                for (i in 0 until 4) {
                    val cx = x0 + (i % 2) * (cw + 14f * u); val cy = y + (i / 2) * (46f * u + 12f * u)
                    cellV.color = p.text
                    canvas.drawText(text(i + 1, values[i]), cx, cy + 22f * u, cellV)
                    cellL.color = p.muted
                    fitLabel(labels[i], cw, lab11)
                    canvas.drawText(labels[i], cx, cy + 40f * u, cellL)
                }
            }
        }
    }

    private fun fitLabel(s: String, maxW: Float, base: Float) {
        cellL.textSize = base
        val tw = cellL.measureText(s)
        if (tw > maxW && tw > 0f) cellL.textSize = base * maxW / tw
    }

    companion object {
        private const val CARD_W = 452f
        private const val CARD_H = 332f
        private const val MIN_LABEL_DP = 8.5f
        /** Widest an arm label may be, in diagram units: above/below the ring, and beside it. */
        private const val ARM_TOP_W = 90f
        private const val ARM_SIDE_W = 24f
    }
}
